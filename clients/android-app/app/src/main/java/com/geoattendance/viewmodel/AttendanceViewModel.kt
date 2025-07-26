package com.geoattendance.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.geoattendance.data.model.AttendanceRecord
import com.geoattendance.data.model.Location
import com.geoattendance.data.repository.AttendanceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AttendanceUiState(
    val isLoading: Boolean = false,
    val attendanceRecords: List<AttendanceRecord> = emptyList(),
    val activeAttendance: AttendanceRecord? = null,
    val currentLocation: String? = null,
    val isLocationValid: Boolean = false,
    val error: String? = null
)

class AttendanceViewModel(
    private val attendanceRepository: AttendanceRepository
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(AttendanceUiState())
    val uiState: StateFlow<AttendanceUiState> = _uiState.asStateFlow()
    
    private var currentEmployeeId: String? = null
    private var currentLocationData: Location? = null
    
    init {
        loadAttendanceRecords()
    }
    
    fun initializeLocation() {
        // Initialize location tracking
        viewModelScope.launch {
            try {
                // Simulate getting current location
                val simulatedLocation = Location(37.7749, -122.4194, 10f) // San Francisco coordinates
                currentLocationData = simulatedLocation
                
                // Validate location against geofence
                validateLocation(simulatedLocation.latitude, simulatedLocation.longitude)
                
                _uiState.value = _uiState.value.copy(
                    currentLocation = "Current Location: Office Building (${simulatedLocation.latitude}, ${simulatedLocation.longitude})",
                    isLocationValid = true
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    currentLocation = "Location: Unable to determine",
                    isLocationValid = false,
                    error = "Location initialization failed: ${e.message}"
                )
            }
        }
    }
    
    fun setCurrentEmployee(employeeId: String) {
        currentEmployeeId = employeeId
        loadAttendanceRecords()
        checkActiveAttendance()
    }
    
    fun checkIn() {
        println("🔵 CheckIn button pressed!")
        
        val employeeId = currentEmployeeId
        if (employeeId == null) {
            println("❌ Employee ID is null!")
            _uiState.value = _uiState.value.copy(error = "Employee ID not set")
            return
        }
        
        val location = currentLocationData ?: Location(0.0, 0.0, 0f)
        println("🔵 Employee ID: $employeeId")
        println("🔵 Location: ${location.latitude}, ${location.longitude}")
        
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            println("🔵 Starting check-in process...")
            
            attendanceRepository.checkIn(
                employeeId = employeeId,
                projectId = null, // Would be determined based on location
                officeId = "office-1", // Would be determined based on location
                location = location,
                faceEmbedding = null, // Would come from face recognition
                verificationMethod = "face_mobile"
            ).onSuccess { record ->
                println("✅ Check-in successful: ${record.id}")
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    activeAttendance = record
                )
                loadAttendanceRecords()
            }.onFailure { exception ->
                println("❌ Check-in failed: ${exception.message}")
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Check-in failed"
                )
            }
        }
    }
    
    fun checkOut() {
        val activeAttendance = _uiState.value.activeAttendance ?: return
        val location = currentLocationData ?: Location(0.0, 0.0, 0f)
        
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, error = null)
            
            attendanceRepository.checkOut(
                attendanceId = activeAttendance.id,
                location = location
            ).onSuccess { record ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    activeAttendance = null
                )
                loadAttendanceRecords()
            }.onFailure { exception ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Check-out failed"
                )
            }
        }
    }
    
    fun validateLocation(latitude: Double, longitude: Double) {
        viewModelScope.launch {
            attendanceRepository.validateGeofence(
                latitude = latitude,
                longitude = longitude,
                projectId = null,
                officeId = "office-1"
            ).onSuccess { response ->
                _uiState.value = _uiState.value.copy(
                    isLocationValid = response.isValid,
                    currentLocation = if (response.isValid) {
                        "Location: Valid work area"
                    } else {
                        "Location: Outside work area (${response.distance?.toInt()}m away)"
                    }
                )
                currentLocationData = Location(latitude, longitude, 10f)
            }.onFailure { exception ->
                _uiState.value = _uiState.value.copy(
                    isLocationValid = false,
                    currentLocation = "Location: Unable to validate"
                )
            }
        }
    }
    
    private fun loadAttendanceRecords() {
        val employeeId = currentEmployeeId ?: return
        
        viewModelScope.launch {
            attendanceRepository.getAttendanceByEmployee(employeeId).collect { records ->
                _uiState.value = _uiState.value.copy(attendanceRecords = records)
            }
        }
    }
    
    private fun checkActiveAttendance() {
        val employeeId = currentEmployeeId ?: return
        
        viewModelScope.launch {
            val activeAttendance = attendanceRepository.getActiveAttendance(employeeId)
            _uiState.value = _uiState.value.copy(activeAttendance = activeAttendance)
        }
    }
    
    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
    
    fun syncOfflineRecords() {
        viewModelScope.launch {
            attendanceRepository.syncUnsyncedRecords()
                .onSuccess { syncedCount ->
                    // Show success message
                }
                .onFailure { exception ->
                    _uiState.value = _uiState.value.copy(
                        error = "Sync failed: ${exception.message}"
                    )
                }
        }
    }
}

class AttendanceViewModelFactory(
    private val attendanceRepository: AttendanceRepository
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AttendanceViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AttendanceViewModel(attendanceRepository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}