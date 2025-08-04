package com.geoattendance.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.location.Location
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.geoattendance.GeoAttendanceApplication
import com.geoattendance.ui.theme.GeoAttendanceTheme
import com.geoattendance.utils.FaceRecognitionHelper
import com.geoattendance.utils.LocationHelper
import com.geoattendance.viewmodel.AttendanceViewModel
import com.geoattendance.viewmodel.AttendanceViewModelFactory
import com.geoattendance.viewmodel.AuthViewModel
import com.geoattendance.viewmodel.AuthViewModelFactory
import com.google.android.gms.location.*
import kotlinx.coroutines.launch

class AttendanceActivity : ComponentActivity() {
    
    private val authViewModel: AuthViewModel by viewModels {
        AuthViewModelFactory((application as GeoAttendanceApplication).authRepository)
    }
    
    private val attendanceViewModel: AttendanceViewModel by viewModels {
        AttendanceViewModelFactory((application as GeoAttendanceApplication).authRepository)
    }
    
    private lateinit var faceRecognitionHelper: FaceRecognitionHelper
    private lateinit var locationHelper: LocationHelper
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    
    private var currentStep by mutableStateOf(0)
    private var isProcessing by mutableStateOf(false)
    private var error by mutableStateOf<String?>(null)
    private var success by mutableStateOf<String?>(null)
    private var currentLocation by mutableStateOf<Location?>(null)
    private var isLocationValid by mutableStateOf(false)
    private var locationStatus by mutableStateOf("Checking location...")
    
    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineLocationGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseLocationGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        
        if (fineLocationGranted || coarseLocationGranted) {
            getCurrentLocation()
        } else {
            locationStatus = "Location permission denied"
            isLocationValid = false
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        faceRecognitionHelper = FaceRecognitionHelper(this)
        locationHelper = LocationHelper(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        
        setContent {
            GeoAttendanceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AttendanceScreen(
                        authViewModel = authViewModel,
                        attendanceViewModel = attendanceViewModel,
                        currentStep = currentStep,
                        isProcessing = isProcessing,
                        error = error,
                        success = success,
                        currentLocation = currentLocation,
                        isLocationValid = isLocationValid,
                        locationStatus = locationStatus,
                        onStartCheckIn = {
                            startCheckInProcess()
                        },
                        onStartCheckOut = {
                            startCheckOutProcess()
                        },
                        onFaceVerification = { bitmap ->
                            performFaceVerification(bitmap)
                        },
                        onBack = { finish() },
                        onClearError = { error = null }
                    )
                }
            }
        }
        
        // Request location permissions
        requestLocationPermissions()
    }
    
    private fun requestLocationPermissions() {
        when {
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED -> {
                getCurrentLocation()
            }
            else -> {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            }
        }
    }
    
    private fun getCurrentLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            locationStatus = "Location permission required"
            return
        }
        
        locationStatus = "Getting location..."
        
        fusedLocationClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                currentLocation = location
                validateLocation(location)
            } else {
                // Request fresh location
                val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 10000)
                    .setWaitForAccurateLocation(false)
                    .setMinUpdateIntervalMillis(5000)
                    .setMaxUpdateDelayMillis(15000)
                    .build()
                
                val locationCallback = object : LocationCallback() {
                    override fun onLocationResult(locationResult: LocationResult) {
                        locationResult.lastLocation?.let { loc ->
                            currentLocation = loc
                            validateLocation(loc)
                            fusedLocationClient.removeLocationUpdates(this)
                        }
                    }
                }
                
                fusedLocationClient.requestLocationUpdates(locationRequest, locationCallback, mainLooper)
            }
        }.addOnFailureListener { exception ->
            Log.e("AttendanceActivity", "Failed to get location", exception)
            locationStatus = "Failed to get location"
            isLocationValid = false
        }
    }
    
    private fun validateLocation(location: Location) {
        lifecycleScope.launch {
            try {
                val isValid = locationHelper.validateGeofence(location.latitude, location.longitude, false)
                isLocationValid = isValid
                locationStatus = if (isValid) {
                    "Location validated"
                } else {
                    "Location not valid for attendance"
                }
                
                Log.d("AttendanceActivity", "Location: ${location.latitude}, ${location.longitude}, Valid: $isValid")
                
            } catch (e: Exception) {
                Log.e("AttendanceActivity", "Location validation error", e)
                locationStatus = "Unable to validate location"
                isLocationValid = false
            }
        }
    }
    
    private fun startCheckInProcess() {
        if (!isLocationValid) {
            error = "Location not valid for check-in. Please move to a valid location."
            return
        }
        
        currentStep = 1
        error = null
        success = null
    }
    
    private fun startCheckOutProcess() {
        if (!isLocationValid) {
            error = "Location not valid for check-out. Please move to a valid location."
            return
        }
        
        currentStep = 1
        error = null
        success = null
    }
    
    private fun performFaceVerification(bitmap: Bitmap) {
        lifecycleScope.launch {
            try {
                isProcessing = true
                error = null
                
                // Extract face embedding from captured image
                val capturedEmbedding = faceRecognitionHelper.extractFaceEmbedding(bitmap)
                
                if (capturedEmbedding != null) {
                    // Get current user's stored face embeddings
                    val currentUser = authViewModel.uiState.value.currentUser
                    if (currentUser?.faceEmbeddings != null) {
                        // Compare with stored embeddings
                        val similarity = faceRecognitionHelper.compareFaceEmbeddings(
                            capturedEmbedding,
                            currentUser.faceEmbeddings
                        )
                        
                        if (similarity > 0.75f) { // Threshold for face match
                            // Face verification successful
                            currentStep = 2
                            
                            // Submit attendance
                            submitAttendance()
                        } else {
                            error = "Face verification failed. Please try again."
                            currentStep = 0
                        }
                    } else {
                        error = "No face data found for current user"
                        currentStep = 0
                    }
                } else {
                    error = "No face detected. Please position your face in the camera."
                    currentStep = 0
                }
            } catch (e: Exception) {
                Log.e("AttendanceActivity", "Face verification error", e)
                error = "Face verification error: ${e.message}"
                currentStep = 0
            } finally {
                isProcessing = false
            }
        }
    }
    
    private fun submitAttendance() {
        lifecycleScope.launch {
            try {
                isProcessing = true
                
                val currentUser = authViewModel.uiState.value.currentUser
                if (currentUser != null && currentLocation != null) {
                    val result = attendanceViewModel.submitAttendance(
                        employeeId = currentUser.id,
                        latitude = currentLocation!!.latitude,
                        longitude = currentLocation!!.longitude,
                        timestamp = System.currentTimeMillis()
                    )
                    
                    if (result.isSuccess) {
                        success = "Attendance submitted successfully!"
                        currentStep = 3
                    } else {
                        error = "Failed to submit attendance: ${result.exceptionOrNull()?.message}"
                        currentStep = 0
                    }
                } else {
                    error = "User or location data not available"
                    currentStep = 0
                }
            } catch (e: Exception) {
                Log.e("AttendanceActivity", "Attendance submission error", e)
                error = "Attendance submission error: ${e.message}"
                currentStep = 0
            } finally {
                isProcessing = false
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        faceRecognitionHelper.close()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    authViewModel: AuthViewModel,
    attendanceViewModel: AttendanceViewModel,
    currentStep: Int,
    isProcessing: Boolean,
    error: String?,
    success: String?,
    currentLocation: Location?,
    isLocationValid: Boolean,
    locationStatus: String,
    onStartCheckIn: () -> Unit,
    onStartCheckOut: () -> Unit,
    onFaceVerification: (Bitmap) -> Unit,
    onBack: () -> Unit,
    onClearError: () -> Unit
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val attendanceState by attendanceViewModel.uiState.collectAsStateWithLifecycle()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Top App Bar
        TopAppBar(
            title = { Text("Attendance") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
            }
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // User Info Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Default.Person,
                    contentDescription = "User",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = "Welcome, ${authState.currentUser?.firstName ?: "User"}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )
                
                Text(
                    text = "ID: ${authState.currentUser?.employeeCode ?: ""}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Location Status Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isLocationValid) Color(0xFFE8F5E8) else Color(0xFFFFEBEE)
            )
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = "Location",
                    tint = if (isLocationValid) Color(0xFF4CAF50) else Color(0xFFF44336)
                )
                
                Spacer(modifier = Modifier.width(12.dp))
                
                Column {
                    Text(
                        text = "Location Status",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium
                    )
                    
                    Text(
                        text = locationStatus,
                        fontSize = 14.sp,
                        color = if (isLocationValid) Color(0xFF4CAF50) else Color(0xFFF44336)
                    )
                    
                    currentLocation?.let { location ->
                        Text(
                            text = "Lat: ${location.latitude}, Lng: ${location.longitude}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Error Display
        error?.let { errorMessage ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Error,
                        contentDescription = "Error",
                        tint = Color(0xFFD32F2F)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = errorMessage,
                        color = Color(0xFFD32F2F),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onClearError) {
                        Icon(Icons.Default.Close, contentDescription = "Close")
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
        
        // Success Display
        success?.let { successMessage ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E8))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = Color(0xFF4CAF50)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = successMessage,
                        color = Color(0xFF4CAF50),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
        
        // Step-based content
        when (currentStep) {
            0 -> {
                // Initial state - Show check-in/out options
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Select Action",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    // Check-in Button
                    Button(
                        onClick = onStartCheckIn,
                        enabled = isLocationValid && !isProcessing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                    ) {
                        Icon(Icons.Default.Login, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Check In", fontSize = 16.sp)
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    // Check-out Button
                    Button(
                        onClick = onStartCheckOut,
                        enabled = isLocationValid && !isProcessing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336))
                    ) {
                        Icon(Icons.Default.Logout, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Check Out", fontSize = 16.sp)
                    }
                    
                    if (!isLocationValid) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Please move to a valid location to proceed",
                            fontSize = 14.sp,
                            color = Color(0xFFF44336),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            
            1 -> {
                // Face verification step
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Face Verification",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = "Please look at the camera for face verification",
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    // Camera preview for face verification
                    CameraPreview(
                        onImageCaptured = { bitmap ->
                            onFaceVerification(bitmap)
                        },
                        onError = { exception ->
                            // Handle camera error
                        }
                    )
                    
                    if (isProcessing) {
                        Spacer(modifier = Modifier.height(16.dp))
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Verifying face...",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            
            2 -> {
                // Processing step
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(64.dp)
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = "Submitting attendance...",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = "Please wait while we process your attendance",
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            3 -> {
                // Success step
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Success",
                        tint = Color(0xFF4CAF50),
                        modifier = Modifier.size(80.dp)
                    )
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = "Attendance Submitted Successfully!",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        color = Color(0xFF4CAF50)
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Text(
                        text = "Your attendance has been recorded",
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    Button(
                        onClick = onBack,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Done", fontSize = 16.sp)
                    }
                }
            }
        }
    }
}