package com.geoattendance.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.geoattendance.data.repository.AuthRepository
import com.geoattendance.data.repository.AttendanceRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.*

data class AttendanceUiState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val success: String? = null,
    val attendanceRecords: List<AttendanceRecord> = emptyList(),
    val currentAttendance: AttendanceRecord? = null
)

class AttendanceViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(AttendanceUiState())
    val uiState: StateFlow<AttendanceUiState> = _uiState.asStateFlow()
    
    fun submitAttendance(
        employeeId: String,
        latitude: Double,
        longitude: Double,
        timestamp: Long
    ): Result<String> {
        return try {
            viewModelScope.launch {
                _uiState.value = _uiState.value.copy(isLoading = true, error = null)
                
                // Create attendance record
                val attendanceRecord = AttendanceRecord(
                    id = UUID.randomUUID().toString(),
                    employeeId = employeeId,
                    timestampIn = timestamp.toString(),
                    timestampOut = null,
                    latitude = latitude,
                    longitude = longitude,
                    status = "on_time",
                    verificationMethod = "face",
                    createdAt = Date().toString()
                )
                
                // Submit to backend (you can implement this in AuthRepository)
                val result = authRepository.submitAttendance(attendanceRecord)
                
                if (result.isSuccess) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        success = "Attendance submitted successfully",
                        currentAttendance = attendanceRecord
                    )
                } else {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        error = result.exceptionOrNull()?.message ?: "Failed to submit attendance"
                    )
                }
            }
            
            Result.success("Attendance submitted")
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    fun loadAttendanceHistory(employeeId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            
            try {
                // Load attendance history from backend
                val records = authRepository.getAttendanceHistory(employeeId)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    attendanceRecords = records
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = "Failed to load attendance history: ${e.message}"
                )
            }
        }
    }
    
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
    
    fun clearSuccess() {
        _uiState.value = _uiState.value.copy(success = null)
    }
}

class AttendanceViewModelFactory(
    private val authRepository: AuthRepository
) : androidx.lifecycle.ViewModelProvider.Factory {
    
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AttendanceViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AttendanceViewModel(authRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}