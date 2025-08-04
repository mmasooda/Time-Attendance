package com.geoattendance

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.os.Looper
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.geoattendance.repository.AuthRepository
import com.geoattendance.screens.*
import com.geoattendance.screens.LocationAnalysisScreen
import com.google.android.gms.location.*
import kotlinx.coroutines.delay

object AttendanceDataManager {
    private val _attendanceRecords = mutableStateListOf<AttendanceRecord>()
    val attendanceRecords: List<AttendanceRecord> get() = _attendanceRecords.toList()
    
    // Shared verification status
    private val _isVerified = mutableStateOf(false)
    val isVerified: Boolean get() = _isVerified.value
    
    fun addAttendanceRecord(record: AttendanceRecord) {
        _attendanceRecords.add(0, record) // Add to beginning
    }
    
    fun clearRecords() {
        _attendanceRecords.clear()
    }
    
    fun getRecords(): List<AttendanceRecord> {
        return _attendanceRecords.toList()
    }
    
    fun updateLastRecord(checkOutTime: String) {
        if (_attendanceRecords.isNotEmpty()) {
            val lastRecord = _attendanceRecords.first()
            val updatedRecord = AttendanceRecord(
                employeeCode = lastRecord.employeeCode,
                employeeName = lastRecord.employeeName,
                location = lastRecord.location,
                checkInTime = lastRecord.checkInTime,
                checkOutTime = checkOutTime,
                status = lastRecord.status,
                verificationMethod = lastRecord.verificationMethod,
                faceConfidence = lastRecord.faceConfidence
            )
            _attendanceRecords[0] = updatedRecord
        }
    }
    
    fun setVerificationStatus(verified: Boolean) {
        _isVerified.value = verified
    }
}

class MainActivity : ComponentActivity() {
    
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private lateinit var locationCallback: LocationCallback
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize location services
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        
        val userRole = intent.getStringExtra("user_role") ?: "Employee"
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    GeoAttendanceApp(userRole = userRole)
                }
            }
        }
    }
    
    @Composable
    fun GeoAttendanceApp(userRole: String) {
        val navController = rememberNavController()
        val context = LocalContext.current
        
        NavHost(navController = navController, startDestination = "dashboard") {
            composable("dashboard") {
                DashboardScreen(
                    userRole = userRole, 
                    navController = navController,
                    onLogout = {
                        // Navigate back to login screen
                        val intent = android.content.Intent(context, com.geoattendance.ui.RoleBasedLoginActivity::class.java)
                        intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                        context.startActivity(intent)
                    }
                )
            }
            composable("employees") {
                EmployeesManagementScreen(navController = navController)
            }
            composable("attendance") {
                AttendanceTrackingScreen(navController = navController)
            }
            composable("reports") {
                ReportsAnalyticsScreen(navController = navController)
            }
            composable("geofences") {
                GeofenceManagementScreen(navController = navController)
            }
            composable("face_verification") {
                FaceVerificationFlowScreen(navController = navController)
            }
            composable("face_analysis/{imagePath}") { backStackEntry ->
                val imagePath = backStackEntry.arguments?.getString("imagePath")
                FaceAnalysisScreen(
                    navController = navController,
                    imagePath = imagePath,
                    authToken = "your_auth_token_here" // This should come from your auth system
                )
            }
            composable("location_analysis") {
                LocationAnalysisScreen(navController = navController)
            }
            composable("profile") {
                ProfileSettingsScreen(navController = navController)
            }
        }
    }
    
    @Composable
    fun DashboardScreen(userRole: String, navController: NavHostController, onLogout: () -> Unit) {
        val context = LocalContext.current
        val authRepository = remember { AuthRepository(context) }
        val currentUser by authRepository.currentUser.collectAsState()
        
        // Fetch current user data when screen loads
        LaunchedEffect(Unit) {
            authRepository.fetchCurrentUser()
        }
        
        val gradientBackground = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1976D2), // Blue
                Color(0xFF42A5F5), // Light Blue
                Color(0xFF90CAF9)  // Lighter Blue
            )
        )
        
        var currentLocation by remember { mutableStateOf<Location?>(null) }
        var locationAddress by remember { mutableStateOf("Getting location...") }
        var isLocationEnabled by remember { mutableStateOf(false) }
        
        // Location permission state
        var hasLocationPermission by remember {
            mutableStateOf(
                ActivityCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            )
        }
        
        // Request location permission if not granted
        LaunchedEffect(Unit) {
            if (!hasLocationPermission) {
                ActivityCompat.requestPermissions(
                    context as MainActivity,
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    ),
                    1001
                )
            }
        }
        
        // Start location tracking
        LaunchedEffect(hasLocationPermission) {
            if (hasLocationPermission) {
                startLocationTracking { location ->
                    currentLocation = location
                    isLocationEnabled = true
                    locationAddress = "Lat: ${location.latitude}, Lng: ${location.longitude}"
                }
            }
        }
        
        // Update location every 2 seconds
        LaunchedEffect(Unit) {
            while (true) {
                delay(2000) // 2 seconds
                if (hasLocationPermission && isLocationEnabled) {
                    // Location will be updated via the callback
                }
            }
        }
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(gradientBackground)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(32.dp))
            
            // Welcome Header
            WelcomeHeader(userRole, currentUser)
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Real-time Location Card
            LocationCard(
                currentLocation = currentLocation,
                locationAddress = locationAddress,
                isLocationEnabled = isLocationEnabled,
                hasPermission = hasLocationPermission
            )
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Dashboard Cards
            DashboardCards(userRole)
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Navigation Menu
            NavigationMenu(userRole, navController)
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Logout button removed from dashboard
        }
    }
    
    @Composable
    fun LocationCard(
        currentLocation: Location?,
        locationAddress: String,
        isLocationEnabled: Boolean,
        hasPermission: Boolean
    ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = Color.White.copy(alpha = 0.95f)
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                ) {
                    Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = "Location",
                        tint = if (isLocationEnabled) Color.Green else Color.Gray,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Real-time Location",
                        style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                if (!hasPermission) {
                                    Text(
                        text = "Location permission required",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Red,
                        textAlign = TextAlign.Center
                    )
                } else if (!isLocationEnabled) {
                                    Text(
                        text = "Getting your location...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray,
                        textAlign = TextAlign.Center
                    )
                } else {
                    currentLocation?.let { location ->
                        // Location Data Display
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.Start
                        ) {
                            LocationDataRow("Latitude", "%.6f".format(location.latitude))
                            LocationDataRow("Longitude", "%.6f".format(location.longitude))
                            LocationDataRow("Accuracy", "%.1f meters".format(location.accuracy))
                            LocationDataRow("Speed", if (location.hasSpeed()) "%.1f m/s".format(location.speed) else "N/A")
                            LocationDataRow("Altitude", if (location.hasAltitude()) "%.1f m".format(location.altitude) else "N/A")
                            LocationDataRow("Address", locationAddress)
                            }
                            
                            Spacer(modifier = Modifier.height(8.dp))
                            
                        // Status indicator
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        color = Color.Green,
                                        shape = MaterialTheme.shapes.small
                                    )
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                text = "Location tracking active",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.Green
                            )
                        }
                    }
                }
            }
        }
    }
    
    @Composable
    fun LocationDataRow(label: String, value: String) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
                                Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = Color.Gray
            )
                            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                color = Color.Black
            )
        }
    }
    
    @Composable
    fun WelcomeHeader(userRole: String, currentUser: com.geoattendance.data.model.ApiUser?) {
        val userName = currentUser?.let { user ->
            "${user.firstName} ${user.lastName}"
        } ?: userRole
        
        val userRoleDisplay = currentUser?.let { user ->
            when (user.role) {
                "system_administrator" -> "Admin"
                "super_user" -> "Admin"
                "manager" -> "Manager"
                "general_user" -> "Employee"
                else -> "Employee"
            }
        } ?: userRole
        
        Text(
            text = "Welcome, $userName!",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        
        Text(
            text = "Role: $userRoleDisplay",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )
        
        Text(
            text = "Geo Attendance Dashboard",
            style = MaterialTheme.typography.bodyLarge,
            color = Color.White.copy(alpha = 0.9f),
            textAlign = TextAlign.Center
        )
    }
    
    @Composable
fun DashboardCards(userRole: String) {
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DashboardCard(
                title = "Attendance",
                value = "85%",
                icon = Icons.Default.Schedule,
                modifier = Modifier.weight(1f)
            )
            
            DashboardCard(
                title = "Present",
                value = "12",
                icon = Icons.Default.Person,
                modifier = Modifier.weight(1f)
            )
        }
        
                Spacer(modifier = Modifier.height(12.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            DashboardCard(
                title = "Late",
                value = "2",
                icon = Icons.Default.Warning,
                modifier = Modifier.weight(1f)
            )
            
            DashboardCard(
                title = "Absent",
                value = "1",
                icon = Icons.Default.Cancel,
                modifier = Modifier.weight(1f)
            )
        }
    }
    
    @Composable
    fun DashboardCard(
        title: String,
        value: String,
        icon: androidx.compose.ui.graphics.vector.ImageVector,
        modifier: Modifier = Modifier
    ) {
            Card(
            modifier = modifier,
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = Color.White.copy(alpha = 0.95f)
            ),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = Color(0xFF1976D2),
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
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.Gray
                )
            }
        }
    }
    
    @Composable
    fun NavigationMenu(userRole: String, navController: NavHostController) {
        val menuItems = if (userRole == "Admin") {
            listOf(
                NavigationItem("Employees", "employees", Icons.Default.People),
                NavigationItem("Attendance", "attendance", Icons.Default.Schedule),
                NavigationItem("Reports", "reports", Icons.Default.Assessment),
                NavigationItem("Geofences", "geofences", Icons.Default.LocationOn),
                NavigationItem("Location Analysis", "location_analysis", Icons.Default.Analytics),
                NavigationItem("Profile", "profile", Icons.Default.Person)
            )
        } else {
            listOf(
                NavigationItem("Attendance", "attendance", Icons.Default.Schedule),
                NavigationItem("Location Analysis", "location_analysis", Icons.Default.Analytics),
                NavigationItem("Profile", "profile", Icons.Default.Person)
            )
        }
        
                        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            menuItems.chunked(2).forEach { rowItems ->
                Row(
                                modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { item ->
                        NavigationCard(
                            item = item,
                            onClick = { navController.navigate(item.route) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    // Add empty space if odd number of items
                    if (rowItems.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
    
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun NavigationCard(
        item: NavigationItem,
        onClick: () -> Unit,
        modifier: Modifier = Modifier
    ) {
                Card(
            modifier = modifier.height(100.dp),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(
                containerColor = Color.White.copy(alpha = 0.95f)
            ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            onClick = onClick
                ) {
                    Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                    imageVector = item.icon,
                    contentDescription = item.title,
                    tint = Color(0xFF1976D2),
                            modifier = Modifier.size(32.dp)
                        )
                
                        Spacer(modifier = Modifier.height(8.dp))
                
            Text(
                    text = item.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = Color.Black,
                        textAlign = TextAlign.Center
                    )
                }
            }
    }
    
    @Composable
    fun LogoutButton(onLogout: () -> Unit) {
        Button(
            onClick = onLogout,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.Red.copy(alpha = 0.9f)
            ),
            shape = MaterialTheme.shapes.medium
        ) {
            Icon(
                imageVector = Icons.Default.Logout,
                contentDescription = "Logout",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Logout",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
    
    data class NavigationItem(
        val title: String,
        val route: String,
        val icon: androidx.compose.ui.graphics.vector.ImageVector
    )
    
    private fun startLocationTracking(onLocationUpdate: (Location) -> Unit) {
        if (ActivityCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000)
            .setWaitForAccurateLocation(false)
            .setMinUpdateIntervalMillis(1000)
            .setMaxUpdateDelayMillis(2000)
            .build()
        
        locationCallback = object : LocationCallback() {
            override fun onLocationResult(locationResult: LocationResult) {
                locationResult.lastLocation?.let { location ->
                    onLocationUpdate(location)
                }
            }
        }
        
        fusedLocationClient.requestLocationUpdates(
            locationRequest,
            locationCallback,
            Looper.getMainLooper()
        )
    }
    
    override fun onDestroy() {
        super.onDestroy()
        if (::locationCallback.isInitialized) {
            fusedLocationClient.removeLocationUpdates(locationCallback)
        }
    }
}