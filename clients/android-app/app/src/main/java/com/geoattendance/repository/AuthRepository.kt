package com.geoattendance.repository

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.geoattendance.data.model.LoginRequest
import com.geoattendance.data.model.LoginResponse
import com.geoattendance.data.model.ApiResponse
import com.geoattendance.data.model.TwoFactorRequest
import com.geoattendance.network.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

class AuthRepository(private val context: Context) {
    
    private val prefs: SharedPreferences = context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
    private val apiService = RetrofitClient.create()
    
    private val _authToken = MutableStateFlow<String?>(getStoredToken())
    val authToken: StateFlow<String?> = _authToken.asStateFlow()
    
    private val _refreshToken = MutableStateFlow<String?>(getStoredRefreshToken())
    val refreshToken: StateFlow<String?> = _refreshToken.asStateFlow()
    
    private val _currentUser = MutableStateFlow<com.geoattendance.data.model.ApiUser?>(null)
    val currentUser: StateFlow<com.geoattendance.data.model.ApiUser?> = _currentUser.asStateFlow()
    
    private val _isOfflineMode = MutableStateFlow(false)
    val isOfflineMode: StateFlow<Boolean> = _isOfflineMode.asStateFlow()
    
    private val _requires2FA = MutableStateFlow(false)
    val requires2FA: StateFlow<Boolean> = _requires2FA.asStateFlow()
    
    private val _loginAttempts = MutableStateFlow(0)
    val loginAttempts: StateFlow<Int> = _loginAttempts.asStateFlow()
    
    companion object {
        private const val MAX_LOGIN_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MINUTES = 15
        private const val TOKEN_REFRESH_THRESHOLD_MINUTES = 5
    }
    
    suspend fun login(email: String, password: String): Result<LoginResponse> {
        return withContext(Dispatchers.IO) {
            try {
                // Check for account lockout
                if (isAccountLocked(email)) {
                    return@withContext Result.failure(Exception("Account temporarily locked. Please try again in ${getRemainingLockoutTime(email)} minutes."))
                }
                
                // Check for rate limiting
                if (isRateLimited()) {
                    return@withContext Result.failure(Exception("Too many login attempts. Please wait before trying again."))
                }
                
                val loginRequest = LoginRequest(email, password)
                val response = apiService.login(loginRequest)
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            // Clear failed attempts on successful login
                            clearFailedAttempts(email)
                            
                            // Store tokens securely
                            storeTokens(apiResponse.data.accessToken, apiResponse.data.refreshToken)
                            _authToken.value = apiResponse.data.accessToken
                            _refreshToken.value = apiResponse.data.refreshToken
                            _currentUser.value = apiResponse.data.user
                            
                            // Check if 2FA is required
                            if (apiResponse.data.user.role in listOf("administrator", "manager") && !apiResponse.data.user.twoFactorEnabled) {
                                _requires2FA.value = true
                            }
                            
                            // Store user data for offline mode
                            storeUserDataForOffline(apiResponse.data.user)
                            
                            Result.success(apiResponse.data)
                        } else {
                            recordFailedAttempt(email)
                            Result.failure(Exception(apiResponse.message ?: "Login failed"))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    recordFailedAttempt(email)
                    when (response.code()) {
                        401 -> Result.failure(Exception("Invalid credentials"))
                        423 -> Result.failure(Exception("Account locked due to multiple failed attempts"))
                        429 -> Result.failure(Exception("Too many login attempts. Please wait before trying again."))
                        else -> Result.failure(Exception("Login failed: ${response.code()}"))
                    }
                }
            } catch (e: Exception) {
                recordFailedAttempt(email)
                Result.failure(e)
            }
        }
    }
    
    suspend fun verify2FA(otp: String): Result<LoginResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val token = getStoredToken()
                if (token == null) {
                    return@withContext Result.failure(Exception("No active session"))
                }
                
                val twoFactorRequest = TwoFactorRequest(otp)
                val response = apiService.verify2FA("Bearer $token", twoFactorRequest)
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            _requires2FA.value = false
                            storeTokens(apiResponse.data.accessToken, apiResponse.data.refreshToken)
                            _authToken.value = apiResponse.data.accessToken
                            _refreshToken.value = apiResponse.data.refreshToken
                            Result.success(apiResponse.data)
                        } else {
                            Result.failure(Exception(apiResponse.message ?: "2FA verification failed"))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    Result.failure(Exception("2FA verification failed: ${response.code()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
    
    suspend fun refreshToken(): Result<LoginResponse> {
        return withContext(Dispatchers.IO) {
            try {
                val refreshToken = getStoredRefreshToken()
                if (refreshToken == null) {
                    return@withContext Result.failure(Exception("No refresh token available"))
                }
                
                val response = apiService.refreshToken(refreshToken)
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            storeTokens(apiResponse.data.accessToken, apiResponse.data.refreshToken)
                            _authToken.value = apiResponse.data.accessToken
                            _refreshToken.value = apiResponse.data.refreshToken
                            Result.success(apiResponse.data)
                        } else {
                            // Refresh token expired, need to login again
                            clearTokens()
                            _authToken.value = null
                            _refreshToken.value = null
                            _currentUser.value = null
                            Result.failure(Exception("Session expired. Please login again."))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    clearTokens()
                    _authToken.value = null
                    _refreshToken.value = null
                    _currentUser.value = null
                    Result.failure(Exception("Token refresh failed: ${response.code()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
    
    suspend fun logout(): Result<Unit> {
        return withContext(Dispatchers.IO) {
            try {
                val token = getStoredToken()
                if (token != null) {
                    apiService.logout("Bearer $token")
                }
                clearTokens()
                _authToken.value = null
                _refreshToken.value = null
                _currentUser.value = null
                _requires2FA.value = false
                Result.success(Unit)
            } catch (e: Exception) {
                // Even if logout fails, clear local data
                clearTokens()
                _authToken.value = null
                _refreshToken.value = null
                _currentUser.value = null
                _requires2FA.value = false
                Result.success(Unit)
            }
        }
    }
    
    suspend fun fetchCurrentUser(): Result<com.geoattendance.data.model.ApiUser> {
        return withContext(Dispatchers.IO) {
            try {
                val token = getStoredToken()
                if (token == null) {
                    return@withContext Result.failure(Exception("No token available"))
                }
                
                // Check if token needs refresh
                if (shouldRefreshToken()) {
                    val refreshResult = refreshToken()
                    if (refreshResult.isFailure) {
                        return@withContext Result.failure(refreshResult.exceptionOrNull() ?: Exception("Token refresh failed"))
                    }
                }
                
                val response = apiService.getCurrentUser("Bearer ${getStoredToken()}")
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            _currentUser.value = apiResponse.data
                            storeUserDataForOffline(apiResponse.data)
                            Result.success(apiResponse.data)
                        } else {
                            Result.failure(Exception(apiResponse.message ?: "Failed to fetch user data"))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    Result.failure(Exception("Failed to fetch user data: ${response.code()}"))
                }
            } catch (e: Exception) {
                // Try offline mode if network fails
                val offlineUser = getOfflineUserData()
                if (offlineUser != null) {
                    _isOfflineMode.value = true
                    _currentUser.value = offlineUser
                    Result.success(offlineUser)
                } else {
                    Result.failure(e)
                }
            }
        }
    }
    
    // Offline mode support
    fun enableOfflineMode() {
        _isOfflineMode.value = true
    }
    
    fun disableOfflineMode() {
        _isOfflineMode.value = false
    }
    
    // Brute force protection
    private fun recordFailedAttempt(email: String) {
        val attempts = getFailedAttempts(email) + 1
        _loginAttempts.value = attempts
        
        val editor = prefs.edit()
        editor.putInt("failed_attempts_$email", attempts)
        editor.putLong("last_failed_attempt_$email", System.currentTimeMillis())
        
        if (attempts >= MAX_LOGIN_ATTEMPTS) {
            val lockoutTime = System.currentTimeMillis() + TimeUnit.MINUTES.toMillis(LOCKOUT_DURATION_MINUTES.toLong())
            editor.putLong("lockout_until_$email", lockoutTime)
        }
        editor.apply()
    }
    
    private fun clearFailedAttempts(email: String) {
        val editor = prefs.edit()
        editor.remove("failed_attempts_$email")
        editor.remove("last_failed_attempt_$email")
        editor.remove("lockout_until_$email")
        editor.apply()
        _loginAttempts.value = 0
    }
    
    private fun getFailedAttempts(email: String): Int {
        return prefs.getInt("failed_attempts_$email", 0)
    }
    
    private fun isAccountLocked(email: String): Boolean {
        val lockoutUntil = prefs.getLong("lockout_until_$email", 0)
        return System.currentTimeMillis() < lockoutUntil
    }
    
    private fun getRemainingLockoutTime(email: String): Int {
        val lockoutUntil = prefs.getLong("lockout_until_$email", 0)
        val remaining = lockoutUntil - System.currentTimeMillis()
        return (remaining / TimeUnit.MINUTES.toMillis(1)).toInt()
    }
    
    private fun isRateLimited(): Boolean {
        val lastAttempt = prefs.getLong("last_failed_attempt_global", 0)
        val timeSinceLastAttempt = System.currentTimeMillis() - lastAttempt
        return timeSinceLastAttempt < TimeUnit.MINUTES.toMillis(1) // 1 minute cooldown
    }
    
    // Token management
    private fun storeTokens(accessToken: String, refreshToken: String) {
        val editor = prefs.edit()
        editor.putString("access_token", accessToken)
        editor.putString("refresh_token", refreshToken)
        editor.putLong("token_created_at", System.currentTimeMillis())
        editor.apply()
    }
    
    private fun getStoredToken(): String? {
        return prefs.getString("access_token", null)
    }
    
    private fun getStoredRefreshToken(): String? {
        return prefs.getString("refresh_token", null)
    }
    
    private fun clearTokens() {
        val editor = prefs.edit()
        editor.remove("access_token")
        editor.remove("refresh_token")
        editor.remove("token_created_at")
        editor.apply()
    }
    
    private fun shouldRefreshToken(): Boolean {
        val tokenCreatedAt = prefs.getLong("token_created_at", 0)
        val tokenAge = System.currentTimeMillis() - tokenCreatedAt
        return tokenAge > TimeUnit.MINUTES.toMillis(TOKEN_REFRESH_THRESHOLD_MINUTES.toLong())
    }
    
    // Offline data storage
    private fun storeUserDataForOffline(user: com.geoattendance.data.model.ApiUser) {
        val editor = prefs.edit()
        editor.putString("offline_user_data", user.toString()) // You might want to use JSON serialization here
        editor.putLong("offline_data_timestamp", System.currentTimeMillis())
        editor.apply()
    }
    
    private fun getOfflineUserData(): com.geoattendance.data.model.ApiUser? {
        val userData = prefs.getString("offline_user_data", null)
        return if (userData != null) {
            // Parse user data from stored string (implement proper JSON parsing)
            null // Placeholder - implement proper parsing
        } else null
    }
    
    fun getAccessToken(): String? {
        return _authToken.value
    }
    
    fun isLoggedIn(): Boolean {
        return _authToken.value != null
    }
    
    fun isOfflineModeActive(): Boolean {
        return _isOfflineMode.value
    }
    
    fun requiresTwoFactor(): Boolean {
        return _requires2FA.value
    }
} 