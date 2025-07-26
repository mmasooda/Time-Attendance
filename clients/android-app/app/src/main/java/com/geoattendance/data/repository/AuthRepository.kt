package com.geoattendance.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.geoattendance.data.model.Employee
import com.geoattendance.data.model.LoginRequest
import com.geoattendance.data.model.LoginResponse
import com.geoattendance.network.ApiService
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "auth_prefs")

class AuthRepository(
    private val apiService: ApiService,
    private val context: Context
) {
    companion object {
        private val TOKEN_KEY = stringPreferencesKey("auth_token")
        private val REFRESH_TOKEN_KEY = stringPreferencesKey("refresh_token")
        private val USER_ID_KEY = stringPreferencesKey("user_id")
        private val USER_NAME_KEY = stringPreferencesKey("user_name")
        private val USER_EMAIL_KEY = stringPreferencesKey("user_email")
    }
    
    val authToken: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[TOKEN_KEY]
    }
    
    val currentUser: Flow<Employee?> = context.dataStore.data.map { preferences ->
        val token = preferences[TOKEN_KEY]
        val id = preferences[USER_ID_KEY]
        val name = preferences[USER_NAME_KEY]
        val email = preferences[USER_EMAIL_KEY]
        
        // Only return user if we have both token and user data
        if (token != null && id != null && name != null) {
            Employee(
                id = id,
                employeeCode = "",
                firstName = name.split(" ").firstOrNull() ?: "",
                lastName = name.split(" ").drop(1).joinToString(" "),
                email = email,
                phone = null,
                status = "active",
                profilePicture = null,
                faceEmbeddings = null,
                managerId = null,
                createdAt = "",
                updatedAt = ""
            )
        } else null
    }
    
    suspend fun login(email: String, password: String): Result<LoginResponse> {
        return try {
            val response = apiService.login(LoginRequest(email, password))
            if (response.isSuccessful && response.body()?.success == true) {
                val loginResponse = response.body()!!.data!!
                saveAuthData(loginResponse)
                Result.success(loginResponse)
            } else {
                val errorMessage = response.body()?.message ?: response.message() ?: "Login failed"
                Result.failure(Exception(errorMessage))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun loginEnrolledEmployee(email: String, password: String): Result<LoginResponse> {
        return try {
            // Call specific endpoint for enrolled employee login
            val response = apiService.loginEnrolledEmployee(LoginRequest(email, password))
            if (response.isSuccessful && response.body()?.success == true) {
                val loginResponse = response.body()!!.data!!
                // Verify that the user has completed face enrollment
                if (loginResponse.user.faceEnrolled) {
                    saveAuthData(loginResponse)
                    Result.success(loginResponse)
                } else {
                    Result.failure(Exception("Face enrollment not completed. Please complete enrollment first."))
                }
            } else {
                val errorMessage = response.body()?.message ?: response.message() ?: "Employee login failed"
                Result.failure(Exception(errorMessage))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun loginAdmin(email: String, password: String): Result<LoginResponse> {
        return try {
            // Use the regular login endpoint but validate admin credentials
            val response = apiService.login(LoginRequest(email, password))
            if (response.isSuccessful && response.body()?.success == true) {
                val loginResponse = response.body()!!.data!!
                // For admin, we save the token and proceed
                saveAuthData(loginResponse)
                Result.success(loginResponse)
            } else {
                val errorMessage = response.body()?.message ?: response.message() ?: "Administrator login failed"
                Result.failure(Exception(errorMessage))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun getEnrolledEmployees(): Result<List<Employee>> {
        return try {
            val token = getAuthToken()
            if (token != null) {
                val response = apiService.getEnrolledEmployees("Bearer $token")
                if (response.isSuccessful && response.body()?.success == true) {
                    val employees = response.body()!!.data!!
                    Result.success(employees)
                } else {
                    val errorMessage = response.body()?.message ?: response.message() ?: "Failed to fetch employees"
                    Result.failure(Exception(errorMessage))
                }
            } else {
                Result.failure(Exception("No authentication token available"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun logout() {
        try {
            val token = getAuthToken()
            if (token != null) {
                apiService.logout("Bearer $token")
            }
        } catch (e: Exception) {
            // Ignore network errors during logout
        } finally {
            clearAuthData()
        }
    }
    
    suspend fun refreshToken(): Result<String> {
        return try {
            val refreshToken = getRefreshToken()
            if (refreshToken != null) {
                val response = apiService.refreshToken("Bearer $refreshToken")
                if (response.isSuccessful && response.body()?.success == true) {
                    val loginResponse = response.body()!!.data!!
                    saveAuthData(loginResponse)
                    Result.success(loginResponse.token)
                } else {
                    clearAuthData()
                    Result.failure(Exception("Token refresh failed"))
                }
            } else {
                Result.failure(Exception("No refresh token available"))
            }
        } catch (e: Exception) {
            clearAuthData()
            Result.failure(e)
        }
    }
    
    private suspend fun saveAuthData(loginResponse: LoginResponse) {
        context.dataStore.edit { preferences ->
            preferences[TOKEN_KEY] = loginResponse.token
            preferences[REFRESH_TOKEN_KEY] = loginResponse.refreshToken
            preferences[USER_ID_KEY] = loginResponse.user.id
            preferences[USER_NAME_KEY] = "${loginResponse.user.firstName} ${loginResponse.user.lastName}"
            preferences[USER_EMAIL_KEY] = loginResponse.user.email
        }
    }
    
    private suspend fun clearAuthData() {
        context.dataStore.edit { preferences ->
            preferences.clear()
        }
    }
    
    private suspend fun getAuthToken(): String? {
        return try {
            val preferences = context.dataStore.data.first()
            preferences[TOKEN_KEY]
        } catch (e: Exception) {
            null
        }
    }
    
    private suspend fun getRefreshToken(): String? {
        return try {
            val preferences = context.dataStore.data.first()
            preferences[REFRESH_TOKEN_KEY]
        } catch (e: Exception) {
            null
        }
    }
    
    suspend fun enrollEmployee(
        firstName: String,
        lastName: String,
        email: String,
        phone: String,
        employeeCode: String = "",
        status: String = "",
        role: String = "employee",
        attachmentType: String = "",
        attachmentId: String = "",
        managerId: String = "",
        faceImages: List<String>
    ): Result<EnrollmentResponse> {
        return try {
            val enrollmentRequest = EnrollmentRequest(
                first_name = firstName,
                last_name = lastName,
                email = email,
                phone = phone,
                employee_code = if (employeeCode.isNotEmpty()) employeeCode else null,
                status = if (status.isNotEmpty()) status else null,
                role = if (role.isNotEmpty()) role else "employee",
                attachment_type = if (attachmentType.isNotEmpty()) attachmentType else null,
                attachment_id = if (attachmentId.isNotEmpty()) attachmentId else null,
                manager_id = if (managerId.isNotEmpty()) managerId else null,
                face_images = faceImages
            )
            
            val response = apiService.enrollEmployee(enrollmentRequest)
            if (response.isSuccessful && response.body()?.success == true) {
                val enrollmentResponse = response.body()!!.data!!
                Result.success(enrollmentResponse)
            } else {
                val errorMessage = response.body()?.message ?: response.message() ?: "Enrollment failed"
                Result.failure(Exception(errorMessage))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

data class EnrollmentRequest(
    val first_name: String,
    val last_name: String,
    val email: String,
    val phone: String,
    val employee_code: String? = null,
    val status: String? = null,
    val role: String = "employee",
    val attachment_type: String? = null,
    val attachment_id: String? = null,
    val manager_id: String? = null,
    val face_images: List<String>
)

data class EnrollmentResponse(
    val employee_id: String,
    val employee_code: String,
    val first_name: String,
    val last_name: String,
    val email: String,
    val status: String,
    val face_enrolled: Boolean,
    val embeddings_count: Int,
    val enrolled_at: String
)