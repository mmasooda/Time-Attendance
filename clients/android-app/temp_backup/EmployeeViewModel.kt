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

data class EmployeeUiState(
    val isLoading: Boolean = false,
    val enrolledEmployees: List<Employee> = emptyList(),
    val error: String? = null
)

class EmployeeViewModel(private val authRepository: AuthRepository) : ViewModel() {
    
    private val _uiState = MutableStateFlow(EmployeeUiState())
    val uiState: StateFlow<EmployeeUiState> = _uiState.asStateFlow()
    
    fun loadEnrolledEmployees() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            authRepository.getEnrolledEmployees()
                .onSuccess { employees ->
                    // Filter to only show employees with face enrollment completed
                    val enrolledEmployees = employees.filter { employee ->
                        employee.faceEmbeddings != null && employee.faceEmbeddings.isNotEmpty()
                    }
                    
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        enrolledEmployees = enrolledEmployees,
                        error = null
                    )
                }
                .onFailure { exception ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = exception.message ?: "Failed to load enrolled employees"
                    )
                }
        }
    }
    
    fun refreshEmployees() {
        loadEnrolledEmployees()
    }
    
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}

class EmployeeViewModelFactory(private val authRepository: AuthRepository) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(EmployeeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return EmployeeViewModel(authRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}