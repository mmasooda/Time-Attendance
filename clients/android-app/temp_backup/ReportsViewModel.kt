package com.geoattendance.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.geoattendance.data.model.AttendanceReport
import com.geoattendance.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class ReportsViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {
    
    private val _reports = MutableStateFlow<List<AttendanceReport>>(emptyList())
    val reports: StateFlow<List<AttendanceReport>> = _reports.asStateFlow()
    
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()
    
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()
    
    fun loadReports() {
        viewModelScope.launch {
            try {
                _isLoading.value = true
                _error.value = null
                
                // Simulate API call - replace with actual API call
                val mockReports = generateMockReports()
                _reports.value = mockReports
                
            } catch (e: Exception) {
                _error.value = e.message ?: "Failed to load reports"
            } finally {
                _isLoading.value = false
            }
        }
    }
    
    private fun generateMockReports(): List<AttendanceReport> {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
        val dateOnlyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val now = Date()
        
        return listOf(
            AttendanceReport(
                id = "ATT001",
                employeeId = "EMP001",
                employeeCode = "EMP001",
                employeeName = "John Doe",
                date = dateOnlyFormat.format(now),
                checkInTime = dateFormat.format(now),
                checkOutTime = dateFormat.format(Date(now.time + 8 * 60 * 60 * 1000)), // 8 hours later
                duration = "8h 0m",
                status = "on_time",
                location = "25.2048, 55.2708",
                faceVerified = true,
                geofenceValid = true,
                createdAt = dateFormat.format(now)
            ),
            AttendanceReport(
                id = "ATT002",
                employeeId = "EMP002",
                employeeCode = "EMP002",
                employeeName = "Jane Smith",
                date = dateOnlyFormat.format(Date(now.time - 24 * 60 * 60 * 1000)), // Yesterday
                checkInTime = dateFormat.format(Date(now.time - 24 * 60 * 60 * 1000)),
                checkOutTime = dateFormat.format(Date(now.time - 24 * 60 * 60 * 1000 + 7 * 60 * 60 * 1000)),
                duration = "7h 0m",
                status = "late",
                location = "25.2048, 55.2708",
                faceVerified = false,
                geofenceValid = true,
                createdAt = dateFormat.format(Date(now.time - 24 * 60 * 60 * 1000))
            ),
            AttendanceReport(
                id = "ATT003",
                employeeId = "EMP003",
                employeeCode = "EMP003",
                employeeName = "Mike Johnson",
                date = dateOnlyFormat.format(Date(now.time - 2 * 24 * 60 * 60 * 1000)), // 2 days ago
                checkInTime = dateFormat.format(Date(now.time - 2 * 24 * 60 * 60 * 1000)),
                checkOutTime = null,
                duration = "4h 30m",
                status = "early_leave",
                location = "25.2048, 55.2708",
                faceVerified = true,
                geofenceValid = true,
                createdAt = dateFormat.format(Date(now.time - 2 * 24 * 60 * 60 * 1000))
            ),
            AttendanceReport(
                id = "ATT004",
                employeeId = "EMP004",
                employeeCode = "EMP004",
                employeeName = "Sarah Wilson",
                date = dateOnlyFormat.format(Date(now.time - 3 * 24 * 60 * 60 * 1000)), // 3 days ago
                checkInTime = dateFormat.format(Date(now.time - 3 * 24 * 60 * 60 * 1000)),
                checkOutTime = dateFormat.format(Date(now.time - 3 * 24 * 60 * 60 * 1000 + 8 * 60 * 60 * 1000)),
                duration = "8h 0m",
                status = "on_time",
                location = "25.2048, 55.2708",
                faceVerified = false,
                geofenceValid = true,
                createdAt = dateFormat.format(Date(now.time - 3 * 24 * 60 * 60 * 1000))
            ),
            AttendanceReport(
                id = "ATT005",
                employeeId = "EMP005",
                employeeCode = "EMP005",
                employeeName = "David Brown",
                date = dateOnlyFormat.format(Date(now.time - 4 * 24 * 60 * 60 * 1000)), // 4 days ago
                checkInTime = dateFormat.format(Date(now.time - 4 * 24 * 60 * 60 * 1000)),
                checkOutTime = dateFormat.format(Date(now.time - 4 * 24 * 60 * 60 * 1000 + 6 * 60 * 60 * 1000)),
                duration = "6h 0m",
                status = "late",
                location = "25.2048, 55.2708",
                faceVerified = true,
                geofenceValid = false,
                createdAt = dateFormat.format(Date(now.time - 4 * 24 * 60 * 60 * 1000))
            )
        )
    }
}

class ReportsViewModelFactory(
    private val authRepository: AuthRepository
) : ViewModelProvider.Factory {
    
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ReportsViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ReportsViewModel(authRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
} 