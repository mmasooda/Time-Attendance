package com.geoattendance.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.geoattendance.GeoAttendanceApplication
import com.geoattendance.data.model.AttendanceRecord
import com.geoattendance.ui.theme.GeoAttendanceTheme
import com.geoattendance.viewmodel.AttendanceViewModel
import com.geoattendance.viewmodel.AttendanceViewModelFactory
import com.geoattendance.viewmodel.AuthViewModel
import com.geoattendance.viewmodel.AuthViewModelFactory
import java.text.SimpleDateFormat
import java.util.*

class AttendanceActivity : ComponentActivity() {
    
    private val authViewModel: AuthViewModel by viewModels {
        AuthViewModelFactory((application as GeoAttendanceApplication).authRepository)
    }
    
    private val attendanceViewModel: AttendanceViewModel by viewModels {
        AttendanceViewModelFactory((application as GeoAttendanceApplication).attendanceRepository)
    }
    
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            attendanceViewModel.initializeLocation()
        }
    }
    
    private val faceVerificationLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            // Face verification successful, proceed with check-in
            attendanceViewModel.checkIn()
        }
        // If result is not OK, face verification failed or was cancelled
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        requestPermissions()
        
        setContent {
            GeoAttendanceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AttendanceScreen(
                        authViewModel = authViewModel,
                        attendanceViewModel = attendanceViewModel,
                        onLogout = {
                            startActivity(Intent(this@AttendanceActivity, LoginActivity::class.java))
                            finish()
                        },
                        onFaceEnrollment = {
                            startActivity(Intent(this@AttendanceActivity, FaceEnrollmentActivity::class.java))
                        },
                        onSettings = {
                            startActivity(Intent(this@AttendanceActivity, SettingsActivity::class.java))
                        },
                        onStartFaceVerification = {
                            startFaceVerificationForCheckIn()
                        }
                    )
                }
            }
        }
    }
    
    private fun requestPermissions() {
        val permissions = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
            Manifest.permission.CAMERA
        )
        
        val permissionsToRequest = permissions.filter {
            ActivityCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        
        if (permissionsToRequest.isNotEmpty()) {
            permissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else {
            attendanceViewModel.initializeLocation()
        }
    }
    
    private fun startFaceVerificationForCheckIn() {
        val intent = Intent(this, FaceVerificationActivity::class.java)
        intent.putExtra("verification_type", "check_in")
        faceVerificationLauncher.launch(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttendanceScreen(
    authViewModel: AuthViewModel,
    attendanceViewModel: AttendanceViewModel,
    onLogout: () -> Unit,
    onFaceEnrollment: () -> Unit,
    onSettings: () -> Unit,
    onStartFaceVerification: () -> Unit
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    val attendanceState by attendanceViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    
    LaunchedEffect(authState.isAuthenticated) {
        if (!authState.isAuthenticated) {
            onLogout()
        }
    }
    
    LaunchedEffect(authState.currentUser) {
        authState.currentUser?.let { user ->
            attendanceViewModel.setCurrentEmployee(user.id)
            attendanceViewModel.initializeLocation()
        }
    }
    
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        TopAppBar(
            title = { Text("Geo-Attendance") },
            actions = {
                IconButton(onClick = onSettings) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                }
                IconButton(onClick = onFaceEnrollment) {
                    Icon(Icons.Default.Face, contentDescription = "Face Enrollment")
                }
                IconButton(onClick = { 
                    context.startActivity(Intent(context, FaceRecognitionTestActivity::class.java))
                }) {
                    Icon(Icons.Default.BugReport, contentDescription = "Face Test")
                }
                IconButton(onClick = { authViewModel.logout() }) {
                    Icon(Icons.Default.ExitToApp, contentDescription = "Logout")
                }
            }
        )
        
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                UserInfoCard(
                    user = authState.currentUser,
                    currentLocation = attendanceState.currentLocation
                )
            }
            
            item {
                AttendanceActionCard(
                    isCheckedIn = attendanceState.activeAttendance != null,
                    isLoading = attendanceState.isLoading,
                    locationValid = attendanceState.isLocationValid,
                    onCheckIn = onStartFaceVerification,
                    onCheckOut = { attendanceViewModel.checkOut() }
                )
            }
            
            item {
                Text(
                    text = "Recent Attendance",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
            
            items(attendanceState.attendanceRecords) { record ->
                AttendanceRecordCard(record = record)
            }
        }
    }
    
    if (attendanceState.error != null) {
        LaunchedEffect(attendanceState.error) {
            // Show error snackbar or dialog
        }
    }
}

@Composable
fun UserInfoCard(
    user: com.geoattendance.data.model.Employee?,
    currentLocation: String?
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "Welcome, ${user?.fullName ?: "User"}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium
            )
            
            if (user?.employeeCode != null) {
                Text(
                    text = "ID: ${user.employeeCode}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            
            if (currentLocation != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    Icon(
                        Icons.Default.LocationOn,
                        contentDescription = "Location",
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = currentLocation,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AttendanceActionCard(
    isCheckedIn: Boolean,
    isLoading: Boolean,
    locationValid: Boolean,
    onCheckIn: () -> Unit,
    onCheckOut: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isCheckedIn) "You are checked in" else "Ready to check in",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 16.dp)
            )
            
            if (!locationValid) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    Icon(
                        Icons.Default.Warning,
                        contentDescription = "Warning",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Location not valid for attendance",
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
            
            Button(
                onClick = if (isCheckedIn) onCheckOut else onCheckIn,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                enabled = !isLoading && locationValid
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (isCheckedIn) Icons.Default.ExitToApp else Icons.Default.Login,
                            contentDescription = if (isCheckedIn) "Check Out" else "Check In",
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (isCheckedIn) "Check Out" else "Check In",
                            fontSize = 16.sp,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AttendanceRecordCard(record: AttendanceRecord) {
    val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Check In",
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = record.status.uppercase(),
                    fontSize = 12.sp,
                    color = when (record.status) {
                        "on_time" -> MaterialTheme.colorScheme.primary
                        "late" -> MaterialTheme.colorScheme.error
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            
            Text(
                text = try {
                    dateFormat.format(Date(record.timestampIn.toLong()))
                } catch (e: Exception) {
                    record.timestampIn
                },
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            
            if (record.timestampOut != null) {
                Text(
                    text = "Check Out: ${try {
                        dateFormat.format(Date(record.timestampOut.toLong()))
                    } catch (e: Exception) {
                        record.timestampOut
                    }}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            
            Text(
                text = "Method: ${record.verificationMethod.replace("_", " ").uppercase()}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}