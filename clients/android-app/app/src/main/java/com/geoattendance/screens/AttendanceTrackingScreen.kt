package com.geoattendance.screens

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.Rect
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.core.app.ActivityCompat
import androidx.navigation.NavHostController
import com.google.android.gms.location.*
import kotlin.math.roundToInt
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.atan2
import kotlin.math.pow
import com.geoattendance.repository.LocationAnalysisRepository
import com.geoattendance.network.RetrofitClient
import com.geoattendance.repository.AuthRepository
import com.geoattendance.data.model.ApiUser
import com.geoattendance.AttendanceDataManager
import android.content.Context
import android.widget.Toast
import android.util.Log
import kotlin.math.abs



@Composable
fun AttendanceTrackingScreen(navController: NavHostController) {
    val gradientBackground = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF1976D2),
            Color(0xFF42A5F5),
            Color(0xFF90CAF9)
        )
    )
    
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    
    var selectedDate by remember { mutableStateOf("Today") }
    var showManualEntryDialog by remember { mutableStateOf(false) }
    var isCheckedIn by remember { mutableStateOf(false) }
    var checkInTime by remember { mutableStateOf<String?>(null) }
    var isVerified by remember { mutableStateOf(AttendanceDataManager.isVerified) }

    
    // Repositories
    val authRepository = remember { AuthRepository(context) }
    
    // Function to set verification status (can be called from face verification)
    fun setVerificationStatus(verified: Boolean) {
        isVerified = verified
    }
    
    // Location states
    var currentLatitude by remember { mutableStateOf(0.0) }
    var currentLongitude by remember { mutableStateOf(0.0) }
    var storedLatitude by remember { mutableStateOf(0.0) }
    var storedLongitude by remember { mutableStateOf(0.0) }
    var distance by remember { mutableStateOf(0.0) }
    var isLocationEnabled by remember { mutableStateOf(false) }
    var isWithinRange by remember { mutableStateOf(false) }
    
    // API services
    val locationAnalysisRepository = remember { LocationAnalysisRepository(RetrofitClient.create()) }
    
    // Location services
    val fusedLocationClient = remember { LocationServices.getFusedLocationProviderClient(context) }
    
    // Location callback
    val locationCallback = remember {
        object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let { location ->
                    currentLatitude = location.latitude
                    currentLongitude = location.longitude
                    isLocationEnabled = true
                    
                    // Calculate distance using Haversine formula
                    if (storedLatitude != 0.0 && storedLongitude != 0.0) {
                        distance = calculateHaversineDistance(
                            storedLatitude, storedLongitude,
                            currentLatitude, currentLongitude
                        )
                        isWithinRange = distance <= 100 // 100 meters range
                    }
                }
            }
        }
    }
    
    // Permission launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            // Start location tracking when permission granted
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000)
                    .setWaitForAccurateLocation(false)
                    .setMinUpdateIntervalMillis(3000)
                    .build()
                
                fusedLocationClient.requestLocationUpdates(
                    locationRequest,
                    locationCallback,
                    Looper.getMainLooper()
                )
            }
        } else {
            Toast.makeText(context, "Location permission required for check-in", Toast.LENGTH_LONG).show()
        }
    }
    
    // Use real-time data from MainActivity
    val attendanceRecords = remember { mutableStateListOf<AttendanceRecord>() }
    
    // Observe shared verification status
    LaunchedEffect(Unit) {
        isVerified = AttendanceDataManager.isVerified
    }
    
    // Initialize with sample data
    LaunchedEffect(Unit) {
        if (attendanceRecords.isEmpty()) {
            attendanceRecords.addAll(
                listOf(
                    AttendanceRecord("EMP001", "John Doe", "Main Office", "08:30 AM", "05:30 PM", "On Time", "Face Recognition", 0.95),
                    AttendanceRecord("EMP002", "Jane Smith", "Downtown Site", "08:45 AM", null, "Late", "Face Recognition", 0.88),
                    AttendanceRecord("EMP003", "Mike Johnson", "Main Office", "08:15 AM", "05:45 PM", "On Time", "Manager Assisted", null)
                )
            )
        }
        
        // Fetch stored location from API
        try {
            val authToken = context.getSharedPreferences("auth_prefs", Context.MODE_PRIVATE)
                .getString("access_token", null)
            
            if (authToken != null) {
                val result = locationAnalysisRepository.getUserStoredLocation(authToken)
                if (result.isSuccess) {
                    val userLocation = result.getOrNull()
                    userLocation?.let {
                        val lat = it.latitude?.toDoubleOrNull()
                        val lng = it.longitude?.toDoubleOrNull()
                        storedLatitude = lat ?: 0.0
                        storedLongitude = lng ?: 0.0
                    }
                }
            }
        } catch (e: Exception) {
            // Use default location if API fails
            storedLatitude = 25.2048 // Default Dubai coordinates
            storedLongitude = 55.2708
        }
        
        // Start location tracking
        if (ActivityCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000)
                .setWaitForAccurateLocation(false)
                .setMinUpdateIntervalMillis(3000)
                .build()
            
            fusedLocationClient.requestLocationUpdates(
                locationRequest,
                locationCallback,
                Looper.getMainLooper()
            )
        } else {
            permissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    
    // Cleanup location updates
    DisposableEffect(Unit) {
        onDispose {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }
    
    // Calculate real-time stats
    val liveStats = remember {
        derivedStateOf {
            val total = attendanceRecords.size + 3 // Add some base employees
            val checkedIn = attendanceRecords.count { it.checkOutTime == null } + 2
            val checkedOut = attendanceRecords.count { it.checkOutTime != null } + 1
            val onTime = attendanceRecords.count { it.status == "On Time" } + 2
            val late = attendanceRecords.count { it.status == "Late" } + 1
            
            LiveStats(
                totalEmployees = total,
                checkedIn = checkedIn,
                checkedOut = checkedOut,
                onTime = onTime,
                late = late
            )
        }
    }
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(gradientBackground)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { 
                        navController.navigate("dashboard") {
                            popUpTo("dashboard") { inclusive = true }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                
                Text(
                    text = "Attendance Tracking",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                
                IconButton(
                    onClick = { showManualEntryDialog = true }
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Manual Entry",
                        tint = Color.White
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Location Status Card
            LocationStatusCard(
                isLocationEnabled = isLocationEnabled,
                distance = distance,
                isWithinRange = isWithinRange
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Face Verification Button - Only show when not checked in
            if (!isCheckedIn) {
                FaceVerificationButton(
                    onFaceVerification = {
                        // Navigate to face verification screen
                        navController.navigate("face_verification")
                    }
                )
                
                Spacer(modifier = Modifier.height(16.dp))
            }
            

            
            // Check-in/Check-out Button
            CheckInOutButton(
                isCheckedIn = isCheckedIn,
                checkInTime = checkInTime,
                isWithinRange = isWithinRange,
                isVerified = isVerified,
                onCheckIn = { time ->
                    if (isWithinRange) {
                        isCheckedIn = true
                        checkInTime = time
                        // Add to attendance records
                        val status = if (time > "08:30") "Late" else "On Time"
                        val record = AttendanceRecord(
                            employeeCode = "EMP" + (attendanceRecords.size + 1).toString().padStart(3, '0'),
                            employeeName = "Current User",
                            location = "Main Office",
                            checkInTime = time,
                            checkOutTime = null,
                            status = status,
                            verificationMethod = "Manual",
                            faceConfidence = null
                        )
                        attendanceRecords.add(0, record)
                        Toast.makeText(context, "Checked in at $time - $status", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "You must be within 100m of your registered location to check-in", Toast.LENGTH_LONG).show()
                    }
                },
                onCheckOut = { time ->
                    isCheckedIn = false
                    // Reset verification status on checkout
                    isVerified = false
                    AttendanceDataManager.setVerificationStatus(false)
                    
                    // Update the last record with check-out time
                    if (attendanceRecords.isNotEmpty()) {
                        val lastRecord = attendanceRecords.first()
                        val updatedRecord = AttendanceRecord(
                            employeeCode = lastRecord.employeeCode,
                            employeeName = lastRecord.employeeName,
                            location = lastRecord.location,
                            checkInTime = lastRecord.checkInTime,
                            checkOutTime = time,
                            status = lastRecord.status,
                            verificationMethod = lastRecord.verificationMethod,
                            faceConfidence = lastRecord.faceConfidence
                        )
                        attendanceRecords[0] = updatedRecord
                    }
                    Toast.makeText(context, "Checked out at $time", Toast.LENGTH_SHORT).show()
                    checkInTime = null
                }
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Live Statistics
            LiveStatisticsCards(liveStats.value)
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Date Filter
            DateFilterCard(selectedDate) { selectedDate = it }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Attendance Records
            AttendanceRecordsList(attendanceRecords)
        }
        
        // Manual Entry Dialog
        if (showManualEntryDialog) {
            ManualEntryDialog(
                onDismiss = { showManualEntryDialog = false },
                onAdd = { /* TODO: Add manual entry */ }
            )
        }
        

    }
}

@Composable
fun FaceVerificationButton(
    onFaceVerification: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2196F3)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Face,
                contentDescription = "Face Verification",
                tint = Color.White,
                modifier = Modifier.size(48.dp)
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "Face Verification",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            Spacer(modifier = Modifier.height(4.dp))
            
            Text(
                text = "Verify your identity using face recognition",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Button(
                onClick = onFaceVerification,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = "Start Face Verification",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF2196F3)
                )
            }
        }
    }
}

@Composable
fun LocationStatusCard(
    isLocationEnabled: Boolean,
    distance: Double,
    isWithinRange: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = when {
                !isLocationEnabled -> Color(0xFFFFEBEE) // Red
                isWithinRange -> Color(0xFFE8F5E8) // Green
                else -> Color(0xFFFFF3E0) // Orange
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = when {
                        !isLocationEnabled -> Icons.Default.LocationOff
                        isWithinRange -> Icons.Default.LocationOn
                        else -> Icons.Default.Warning
                    },
                    contentDescription = "Location Status",
                    tint = when {
                        !isLocationEnabled -> Color(0xFFD32F2F)
                        isWithinRange -> Color(0xFF2E7D32)
                        else -> Color(0xFFF57C00)
                    },
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        !isLocationEnabled -> "Location Disabled"
                        isWithinRange -> "Within Range (${distance.roundToInt()}m)"
                        else -> "Out of Range (${distance.roundToInt()}m)"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = when {
                        !isLocationEnabled -> Color(0xFFD32F2F)
                        isWithinRange -> Color(0xFF2E7D32)
                        else -> Color(0xFFF57C00)
                    }
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when {
                    !isLocationEnabled -> "Please enable location services"
                    isWithinRange -> "✅ You can check-in (within 100m)"
                    else -> "❌ You must be within 100m to check-in"
                },
                style = MaterialTheme.typography.bodySmall,
                color = when {
                    !isLocationEnabled -> Color(0xFFD32F2F)
                    isWithinRange -> Color(0xFF2E7D32)
                    else -> Color(0xFFF57C00)
                }
            )
        }
    }
}

@Composable
fun CheckInOutButton(
    isCheckedIn: Boolean,
    checkInTime: String?,
    isWithinRange: Boolean,
    isVerified: Boolean,
    onCheckIn: (String) -> Unit,
    onCheckOut: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                !isWithinRange -> Color(0xFF9E9E9E) // Gray when out of range
                isCheckedIn -> Color(0xFFFF5722) // Red when checked in
                else -> Color(0xFF4CAF50) // Green when checked out
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Verification Checkbox
            if (!isCheckedIn) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isVerified) Color(0xFFE8F5E8) else Color(0xFFF5F5F5)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isVerified,
                            onCheckedChange = { /* Auto-controlled by face verification */ },
                            colors = CheckboxDefaults.colors(
                                checkedColor = Color.Green,
                                uncheckedColor = Color.Gray
                            )
                        )
                        
                        Spacer(modifier = Modifier.width(8.dp))
                        
                        Column {
                            Text(
                                text = if (isVerified) "✅ VERIFIED" else "⏳ Pending Verification",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isVerified) Color.Green else Color.Gray
                            )
                            
                            Text(
                                text = if (isVerified) 
                                    "Face verified - You can check in" 
                                else 
                                    "Complete face verification to check in",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isVerified) Color.Green else Color.Gray
                            )
                        }
                    }
                }
                
                Spacer(modifier = Modifier.height(12.dp))
            }
            
            Icon(
                imageVector = if (isCheckedIn) Icons.Default.Logout else Icons.Default.Login,
                contentDescription = if (isCheckedIn) "Check Out" else "Check In",
                tint = Color.White,
                modifier = Modifier.size(48.dp)
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = if (isCheckedIn) "Check Out" else "Check In",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            
            if (isCheckedIn && checkInTime != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Checked in at: $checkInTime",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
            
            if (!isWithinRange && !isCheckedIn) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Location out of range",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Button(
                onClick = {
                    val currentTime = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
                    if (!isCheckedIn) {
                        onCheckIn(currentTime)
                    } else {
                        onCheckOut(currentTime)
                    }
                },
                enabled = (isWithinRange && isVerified) || isCheckedIn, // Enable if within range AND verified, or already checked in
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.White,
                    disabledContainerColor = Color.White.copy(alpha = 0.5f)
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = if (isCheckedIn) "Check Out Now" else "Check In Now",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (isCheckedIn) Color(0xFFFF5722) else Color(0xFF4CAF50)
                )
            }
        }
    }
}

@Composable
fun LiveStatisticsCards(stats: LiveStats) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                title = "Total",
                value = stats.totalEmployees.toString(),
                icon = Icons.Default.People,
                color = Color(0xFF1976D2),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = "Checked In",
                value = stats.checkedIn.toString(),
                icon = Icons.Default.Login,
                color = Color.Green,
                modifier = Modifier.weight(1f)
            )
        }
        
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatCard(
                title = "Checked Out",
                value = stats.checkedOut.toString(),
                icon = Icons.Default.Logout,
                color = Color(0xFF2196F3),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                title = "On Time",
                value = stats.onTime.toString(),
                icon = Icons.Default.CheckCircle,
                color = Color.Green,
                modifier = Modifier.weight(1f)
            )
        }
        
        StatCard(
            title = "Late",
            value = stats.late.toString(),
            icon = Icons.Default.Schedule,
            color = Color(0xFFFF9800),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun StatCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.95f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(32.dp)
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = Color.Gray
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateFilterCard(selectedDate: String, onDateSelected: (String) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.95f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Date Filter",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedDate == "Today",
                    onClick = { onDateSelected("Today") },
                    label = { Text("Today") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedDate == "Yesterday",
                    onClick = { onDateSelected("Yesterday") },
                    label = { Text("Yesterday") },
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = selectedDate == "This Week",
                    onClick = { onDateSelected("This Week") },
                    label = { Text("This Week") },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun AttendanceRecordsList(records: List<AttendanceRecord>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White.copy(alpha = 0.95f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Recent Attendance",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
            
            Spacer(modifier = Modifier.height(12.dp))
            
            // Table Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Date",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Check In",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Check Out",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Hours",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    modifier = Modifier.weight(0.8f)
                )
                Text(
                    text = "Status",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.Black,
                    modifier = Modifier.weight(1f)
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Divider
            Divider(color = Color.Gray.copy(alpha = 0.3f), thickness = 1.dp)
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Table Rows
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                records.forEach { record ->
                    AttendanceTableRow(record = record)
                }
            }
        }
    }
}

@Composable
fun AttendanceTableRow(record: AttendanceRecord) {
    val checkInTime = record.checkInTime
    val checkOutTime = record.checkOutTime ?: "-"
    
    // Calculate hours between check-in and check-out
    val hours = if (record.checkOutTime != null) {
        try {
            val inTime = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).parse(checkInTime)
            val outTime = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).parse(record.checkOutTime)
            if (inTime != null && outTime != null) {
                val diffMillis = outTime.time - inTime.time
                val hours = diffMillis / (1000 * 60 * 60)
                val minutes = (diffMillis % (1000 * 60 * 60)) / (1000 * 60)
                "${hours}h ${minutes}m"
            } else {
                "-"
            }
        } catch (e: Exception) {
            "-"
        }
    } else {
        "-"
    }
    
    // Get current date
    val currentDate = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(java.util.Date())
    val date = currentDate
    
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = date,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Black,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = checkInTime,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Black,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = checkOutTime,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Black,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = hours,
            style = MaterialTheme.typography.bodySmall,
            color = Color.Black,
            modifier = Modifier.weight(0.8f)
        )
        AttendanceStatusChip(status = record.status, modifier = Modifier.weight(1f))
    }
}

@Composable
fun AttendanceRecordCard(record: AttendanceRecord) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFF5F5F5)
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Avatar
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFF1976D2),
                                        Color(0xFF0D47A1)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = record.employeeName.first().toString(),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    
                    Spacer(modifier = Modifier.width(12.dp))
                    
                    // Employee Info
                    Column {
                        Text(
                            text = record.employeeName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                        Text(
                            text = record.employeeCode,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                }
                
                // Status Chip
                AttendanceStatusChip(status = record.status)
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            // Time and Location
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Check In: ${record.checkInTime}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Black
                    )
                    if (record.checkOutTime != null) {
                        Text(
                            text = "Check Out: ${record.checkOutTime}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Black
                        )
                    }
                }
                
                Column(
                    horizontalAlignment = Alignment.End
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = record.location,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                    
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Face,
                            contentDescription = null,
                            tint = Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = record.verificationMethod,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                        if (record.faceConfidence != null) {
                            Text(
                                text = " (${(record.faceConfidence * 100).toInt()}%)",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Gray
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AttendanceStatusChip(status: String, modifier: Modifier = Modifier) {
    val (backgroundColor, textColor) = when (status) {
        "On Time" -> Color(0xFFE8F5E8) to Color.Green
        "Late" -> Color(0xFFFFF3E0) to Color(0xFFFF9800)
        "Early Departure" -> Color(0xFFFFEBEE) to Color.Red
        else -> Color(0xFFF5F5F5) to Color.Gray
    }
    
    Surface(
        color = backgroundColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Text(
            text = status,
            color = textColor,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualEntryDialog(
    onDismiss: () -> Unit,
    onAdd: () -> Unit
) {
    var employeeId by remember { mutableStateOf("") }
    var entryType by remember { mutableStateOf("Check In") }
    var timestamp by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manual Attendance Entry") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TextField(
                    value = employeeId,
                    onValueChange = { employeeId = it },
                    label = { Text("Employee ID") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                ExposedDropdownMenuBox(
                    expanded = false,
                    onExpandedChange = { },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextField(
                        value = entryType,
                        onValueChange = { },
                        readOnly = true,
                        label = { Text("Entry Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = false) },
                        modifier = Modifier.menuAnchor()
                    )
                }
                
                TextField(
                    value = timestamp,
                    onValueChange = { timestamp = it },
                    label = { Text("Timestamp") },
                    modifier = Modifier.fillMaxWidth()
                )
                
                TextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onAdd()
                    onDismiss()
                }
            ) {
                Text("Record Entry")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}







data class AttendanceRecord(
    val employeeCode: String,
    val employeeName: String,
    val location: String,
    val checkInTime: String,
    val checkOutTime: String?,
    val status: String,
    val verificationMethod: String,
    val faceConfidence: Double?
)

data class LiveStats(
    val totalEmployees: Int,
    val checkedIn: Int,
    val checkedOut: Int,
    val onTime: Int,
    val late: Int
) 