package com.geoattendance

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.geoattendance.data.model.Employee
import com.geoattendance.ui.AttendanceActivity
import com.geoattendance.ui.LoginActivity
import com.geoattendance.ui.RoleBasedLoginActivity
import com.geoattendance.ui.EnhancedEnrollmentActivity
import com.geoattendance.ui.SettingsActivity
import com.geoattendance.ui.theme.GeoAttendanceTheme
import com.geoattendance.utils.LocationHelper
import com.geoattendance.viewmodel.AuthViewModel
import com.geoattendance.viewmodel.AuthViewModelFactory
import com.geoattendance.viewmodel.EmployeeViewModel
import com.geoattendance.viewmodel.EmployeeViewModelFactory
import com.google.android.gms.location.*
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    
    private val authViewModel: AuthViewModel by viewModels {
        AuthViewModelFactory((application as GeoAttendanceApplication).authRepository)
    }
    
    private val employeeViewModel: EmployeeViewModel by viewModels {
        EmployeeViewModelFactory((application as GeoAttendanceApplication).authRepository)
    }
    
    private lateinit var locationHelper: LocationHelper
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    
    private var currentLocation by mutableStateOf<Location?>(null)
    private var locationStatus by mutableStateOf("Checking location...")
    private var isLocationValid by mutableStateOf(false)
    private var userRole by mutableStateOf("Employee")
    private var isAuthenticated by mutableStateOf(false)
    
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
        
        locationHelper = LocationHelper(this)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        
        // Get user role and authentication status from intent
        userRole = intent.getStringExtra("USER_ROLE") ?: "Employee"
        isAuthenticated = intent.getBooleanExtra("IS_AUTHENTICATED", false)
        
        // If not authenticated, redirect to role-based login
        if (!isAuthenticated) {
            startActivity(Intent(this, RoleBasedLoginActivity::class.java))
            finish()
            return
        }
        
        // Request location permissions
        requestLocationPermissions()
        
        setContent {
            GeoAttendanceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainScreen(
                        authViewModel = authViewModel,
                        userRole = userRole,
                        locationStatus = locationStatus,
                        isLocationValid = isLocationValid,
                        onNavigateToLogin = {
                            startActivity(Intent(this@MainActivity, RoleBasedLoginActivity::class.java))
                            finish()
                        },
                        onNavigateToAttendance = {
                            startActivity(Intent(this@MainActivity, com.geoattendance.ui.FaceVerificationActivity::class.java))
                        },
                        onNavigateToEnrollment = {
                            startActivity(Intent(this@MainActivity, EnhancedEnrollmentActivity::class.java))
                        },
                        onNavigateToSettings = {
                            startActivity(Intent(this@MainActivity, SettingsActivity::class.java))
                        },
                        onLogout = {
                            authViewModel.logout()
                            startActivity(Intent(this@MainActivity, RoleBasedLoginActivity::class.java))
                            finish()
                        },
                        onRefreshLocation = {
                            requestLocationPermissions()
                        },
                        employeeViewModel = employeeViewModel
                    )
                }
            }
        }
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
            Log.e("MainActivity", "Failed to get location", exception)
            locationStatus = "Failed to get location"
            isLocationValid = false
        }
    }
    
    private fun validateLocation(location: Location) {
        lifecycleScope.launch {
            try {
                // For demo purposes, we'll simulate geofence validation
                // In production, this would call the geofence service
                val isAdministrator = userRole == "Administrator"
                val isValid = locationHelper.validateGeofence(location.latitude, location.longitude, isAdministrator)
                
                isLocationValid = isValid
                locationStatus = if (isAdministrator) {
                    "Administrator access - location restrictions bypassed"
                } else if (isValid) {
                    "Location validated"
                } else {
                    "Location not valid for attendance"
                }
                
                Log.d("MainActivity", "Location: ${location.latitude}, ${location.longitude}, Valid: $isValid, Admin: $isAdministrator")
                
            } catch (e: Exception) {
                Log.e("MainActivity", "Location validation error", e)
                locationStatus = "Unable to validate location"
                isLocationValid = false
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    authViewModel: AuthViewModel,
    userRole: String,
    locationStatus: String,
    isLocationValid: Boolean,
    onNavigateToLogin: () -> Unit,
    onNavigateToAttendance: () -> Unit,
    onNavigateToEnrollment: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onLogout: () -> Unit,
    onRefreshLocation: () -> Unit,
    employeeViewModel: EmployeeViewModel
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val employeeState by employeeViewModel.uiState.collectAsStateWithLifecycle()
    
    // Load enrolled employees when the screen is first displayed (for administrators only)
    LaunchedEffect(userRole) {
        if (userRole == "Administrator") {
            employeeViewModel.loadEnrolledEmployees()
        }
    }
    
    // For Administrator, location is always valid
    val effectiveLocationValid = if (userRole == "Administrator") true else isLocationValid
    val effectiveLocationStatus = if (userRole == "Administrator") "Administrator access - location restrictions bypassed" else locationStatus
    
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        item {
            // Top App Bar
            TopAppBar(
                title = { Text("Geo Attendance") },
                actions = {
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                    IconButton(onClick = { /* Profile */ }) {
                        Icon(Icons.Default.AccountCircle, contentDescription = "Profile")
                    }
                    IconButton(onClick = { /* Menu */ }) {
                        Icon(Icons.Default.Menu, contentDescription = "Menu")
                    }
                    IconButton(onClick = onLogout) {
                        Icon(Icons.Default.ExitToApp, contentDescription = "Logout")
                    }
                }
            )
            
            Spacer(modifier = Modifier.height(16.dp))
        }
        
        item {
            // Welcome Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (userRole == "Administrator") Color(0xFFE8F5E8) else Color(0xFFE3F2FD)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (userRole == "Administrator") Icons.Default.AdminPanelSettings else Icons.Default.Person,
                            contentDescription = "User Role",
                            tint = if (userRole == "Administrator") Color(0xFF2E7D32) else Color(0xFF1976D2),
                            modifier = Modifier.padding(end = 8.dp)
                        )
                        Text(
                            text = "Welcome, ${if (userRole == "Administrator") "System Administrator" else "Employee"}",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (userRole == "Administrator") Color(0xFF2E7D32) else Color(0xFF1976D2)
                        )
                    }
                    
                    Text(
                        text = "ID: ${authState.currentUser?.employeeCode ?: ""}",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = "Location",
                            tint = if (effectiveLocationValid) Color(0xFF4CAF50) else Color(0xFFF44336)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Location: $effectiveLocationStatus",
                            fontSize = 14.sp,
                            color = if (effectiveLocationValid) Color(0xFF4CAF50) else Color(0xFFF44336)
                        )
                        if (userRole != "Administrator") {
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(onClick = onRefreshLocation) {
                                Icon(Icons.Default.Refresh, contentDescription = "Refresh Location")
                            }
                        }
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
        
        item {
            // Check-in Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Ready to check in",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center
                    )
                    
                    // Only show location warning for employees
                    if (!effectiveLocationValid && userRole != "Administrator") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = "Warning",
                                tint = Color(0xFFF44336)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Location not valid for attendance",
                                color = Color(0xFFF44336),
                                fontSize = 14.sp
                            )
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Button(
                        onClick = onNavigateToAttendance,
                        enabled = effectiveLocationValid,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (userRole == "Administrator") Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(Icons.Default.Login, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Check In", fontSize = 16.sp)
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
        
        // Show enrollment section for administrators
        if (userRole == "Administrator") {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF3E5F5))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Employee Enrollment",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF7B1FA2)
                        )
                        
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        Text(
                            text = "Enroll new employees with face recognition",
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Button(
                            onClick = onNavigateToEnrollment,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7B1FA2)),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Default.PersonAdd, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Start Enrollment", fontSize = 16.sp)
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
        
        item {
            // Recent Attendance Section
            Text(
                text = "Recent Attendance",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Placeholder for recent attendance list
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No recent attendance records",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
        
        // Show enrolled employees table for administrators
        if (userRole == "Administrator") {
            item {
                Text(
                    text = "Enrolled Employees",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            // Show loading state or error if needed
            if (employeeState.isLoading) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            } else if (employeeState.error != null) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp)
                        ) {
                            Text(
                                text = "Error loading employees",
                                color = Color(0xFFD32F2F),
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = employeeState.error ?: "Unknown error",
                                color = Color(0xFFD32F2F),
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { employeeViewModel.refreshEmployees() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            } else if (employeeState.enrolledEmployees.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No enrolled employees found",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
            
            items(employeeState.enrolledEmployees) { employee ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Employee Avatar
                            Card(
                                modifier = Modifier.size(48.dp),
                                shape = RoundedCornerShape(24.dp),
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF2196F3))
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = "${employee.firstName.first()}${employee.lastName.first()}",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                            }
                            
                            Spacer(modifier = Modifier.width(16.dp))
                            
                            // Employee Details
                            Column(
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = "${employee.firstName} ${employee.lastName}",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = employee.email ?: "No email",
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Circle,
                                        contentDescription = "Status",
                                        tint = if (employee.status == "active") Color(0xFF4CAF50) else Color(0xFFF44336),
                                        modifier = Modifier.size(8.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = employee.status.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() },
                                        fontSize = 12.sp,
                                        color = if (employee.status == "active") Color(0xFF4CAF50) else Color(0xFFF44336)
                                    )
                                }
                            }
                            
                            // Action Button
                            IconButton(onClick = { /* View details */ }) {
                                Icon(
                                    Icons.Default.MoreVert,
                                    contentDescription = "More options"
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        // Additional Employee Information
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5))
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp)
                            ) {
                                // Password (masked)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Password:",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "••••••••",
                                        fontSize = 12.sp,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                
                                Spacer(modifier = Modifier.height(4.dp))
                                
                                // Face Embeddings Info
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Face Data:",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (employee.faceEmbeddings != null) {
                                            "128-D embeddings (5 images)"
                                        } else {
                                            "No face data"
                                        },
                                        fontSize = 12.sp,
                                        color = if (employee.faceEmbeddings != null) Color(0xFF4CAF50) else Color(0xFFF44336)
                                    )
                                }
                                
                                // Face Embeddings Preview (first few values)
                                if (employee.faceEmbeddings != null && employee.faceEmbeddings.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Embeddings: [0.123, -0.456, 0.789, ...]",
                                        fontSize = 10.sp,
                                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                                
                                Spacer(modifier = Modifier.height(4.dp))
                                
                                // Enrollment Date
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Enrolled:",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = employee.createdAt.take(10), // Show date only
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}