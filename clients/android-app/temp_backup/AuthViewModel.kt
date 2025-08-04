package com.geoattendance.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.geoattendance.data.model.Employee
import com.geoattendance.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val isAuthenticated: Boolean = false,
    val currentUser: Employee? = null,
    val userRole: String = "Employee", // "Employee" or "Administrator"
    val error: String? = null
)

class AuthViewModel(private val authRepository: AuthRepository) : ViewModel() {
    
    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()
    
    init {
        viewModelScope.launch {
            combine(
                authRepository.authToken,
                authRepository.currentUser
            ) { token, user ->
                _uiState.value = _uiState.value.copy(
                    isAuthenticated = token != null && user != null,
                    currentUser = user
                )
            }.collect { /* Collect to activate the flow */ }
        }
    }
    
    fun login(email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            authRepository.login(email, password)
                .onSuccess { loginResponse ->
                    // Convert ApiUser to Employee for internal use
                    val employee = Employee(
                        id = loginResponse.user.id,
                        employeeCode = "",
                        firstName = loginResponse.user.firstName,
                        lastName = loginResponse.user.lastName,
                        email = loginResponse.user.email,
                        phone = null,
                        status = loginResponse.user.status,
                        profilePicture = null,
                        faceEmbeddings = null,
                        managerId = null,
                        createdAt = "",
                        updatedAt = ""
                    )
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isAuthenticated = true,
                        currentUser = employee,
                        error = null
                    )
                }
                .onFailure { exception ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = exception.message ?: "Login failed"
                    )
                }
        }
    }
    
    fun loginEmployee(email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            // Allow general user login (not just enrolled employees)
            authRepository.login(email, password)
                .onSuccess { loginResponse ->
                    // Convert ApiUser to Employee for internal use
                    val employee = Employee(
                        id = loginResponse.user.id,
                        employeeCode = "",
                        firstName = loginResponse.user.firstName,
                        lastName = loginResponse.user.lastName,
                        email = loginResponse.user.email,
                        phone = null,
                        status = loginResponse.user.status,
                        profilePicture = null,
                        faceEmbeddings = null,
                        managerId = null,
                        createdAt = "",
                        updatedAt = ""
                    )
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isAuthenticated = true,
                        currentUser = employee,
                        userRole = "Employee",
                        error = null
                    )
                }
                .onFailure { exception ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = exception.message ?: "Employee login failed. Please ensure you are enrolled."
                    )
                }
        }
    }
    
    fun loginAsAdmin(email: String, password: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            // Validate administrator credentials with backend
            if (email == "ta@gulfmarvel.com") {
                // Use the regular login endpoint but with admin credentials
                authRepository.loginAdmin(email, password)
                    .onSuccess { loginResponse ->
                        // Convert ApiUser to Employee for internal use
                        val adminEmployee = Employee(
                            id = loginResponse.user.id,
                            employeeCode = "ADMIN001",
                            firstName = loginResponse.user.firstName,
                            lastName = loginResponse.user.lastName,
                            email = loginResponse.user.email,
                            phone = null,
                            status = loginResponse.user.status,
                            profilePicture = null,
                            faceEmbeddings = null,
                            managerId = null,
                            createdAt = "",
                            updatedAt = ""
                        )
                        
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            isAuthenticated = true,
                            currentUser = adminEmployee,
                            userRole = "Administrator",
                            error = null
                        )
                    }
                    .onFailure { exception ->
                        _uiState.value = _uiState.value.copy(
                            isLoading = false,
                            error = exception.message ?: "Administrator login failed"
                        )
                    }
            } else {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Invalid administrator credentials"
                )
            }
        }
    }
    
    fun logout() {
        viewModelScope.launch {
            authRepository.logout()
            _uiState.value = AuthUiState()
        }
    }
    
    fun setError(message: String) {
        _uiState.value = _uiState.value.copy(error = message)
    }
    
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}

class AuthViewModelFactory(private val authRepository: AuthRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AuthViewModel(authRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}