package com.geoattendance.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.geoattendance.data.model.Employee
import com.geoattendance.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EmployeeManagementViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {
    
    private val _employees = MutableStateFlow<List<Employee>>(emptyList())
    val employees: StateFlow<List<Employee>> = _employees.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    
    init {
        loadEmployees()
    }
    
    fun loadEmployees() {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            try {
                // Get current user token
                val token = authRepository.getAuthToken()
                if (token != null) {
                    val result = authRepository.getEmployees(token)
                    if (result.isSuccess) {
                        _employees.value = result.getOrNull() ?: emptyList()
                    } else {
                        _error.value = result.exceptionOrNull()?.message ?: "Failed to load employees"
                    }
                } else {
                    _error.value = "Authentication required"
                }
            } catch (e: Exception) {
                _error.value = e.message ?: "Unknown error occurred"
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun addEmployee(employee: Employee) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            try {
                // This would call the API to add employee
                // For now, just reload the list
                loadEmployees()
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to add employee"
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun editEmployee(employee: Employee) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            try {
                // This would call the API to edit employee
                // For now, just reload the list
                loadEmployees()
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to edit employee"
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun deleteEmployee(employeeId: String) {
        viewModelScope.launch {
            _isLoading.value = true
            _error.value = null
            
            try {
                // This would call the API to delete employee
                // For now, just reload the list
                loadEmployees()
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to delete employee"
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    fun startFaceEnrollment(employeeId: String) {
        // This would navigate to face enrollment
        // Implementation depends on navigation setup
    }
    
    fun clearError() {
        _error.value = null
    }
}

class EmployeeManagementViewModelFactory(
    private val authRepository: AuthRepository
) : ViewModelProvider.Factory {
    
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(EmployeeManagementViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return EmployeeManagementViewModel(authRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}