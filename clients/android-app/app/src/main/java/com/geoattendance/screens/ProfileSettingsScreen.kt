package com.geoattendance.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController

@Composable
fun ProfileSettingsScreen(navController: NavHostController) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val authRepository = remember { com.geoattendance.repository.AuthRepository(context) }
    val currentUser by authRepository.currentUser.collectAsState()
    
    val gradientBackground = Brush.verticalGradient(
        colors = listOf(
            Color(0xFF1976D2),
            Color(0xFF42A5F5),
            Color(0xFF90CAF9)
        )
    )
    
    // Fetch current user data when screen loads
    LaunchedEffect(Unit) {
        authRepository.fetchCurrentUser()
    }
    
    // Debug log for user data
    LaunchedEffect(currentUser) {
        android.util.Log.d("ProfileSettings", "Current user data: $currentUser")
        currentUser?.let { user ->
            android.util.Log.d("ProfileSettings", "Face enrolled: ${user.faceEnrolled}")
            android.util.Log.d("ProfileSettings", "Face embeddings size: ${user.faceEmbeddings?.size}")
            android.util.Log.d("ProfileSettings", "Latitude: ${user.latitude}")
            android.util.Log.d("ProfileSettings", "Longitude: ${user.longitude}")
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
                    onClick = { navController.navigateUp() }
                ) {
                    Icon(
                        imageVector = Icons.Default.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                
                Text(
                    text = "User Profile",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                
                IconButton(
                    onClick = { 
                        // Navigate back to login screen
                        val intent = android.content.Intent(context, com.geoattendance.ui.RoleBasedLoginActivity::class.java)
                        intent.flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                        context.startActivity(intent)
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.Logout,
                        contentDescription = "Logout",
                        tint = Color.White
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // User Profile Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White.copy(alpha = 0.95f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Profile Picture
                    Box(
                        modifier = Modifier
                            .size(100.dp)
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
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = "Profile Picture",
                            tint = Color.White,
                            modifier = Modifier.size(50.dp)
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    Text(
                        text = currentUser?.let { "${it.firstName} ${it.lastName}" } ?: "Loading...",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    
                    Text(
                        text = currentUser?.email ?: "Loading...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray
                    )
                    
                    Text(
                        text = "Role: ${when (currentUser?.role) {
                            "system_administrator" -> "System Administrator"
                            "super_user" -> "Super User"
                            "manager" -> "Manager"
                            "general_user" -> "Employee"
                            else -> "Employee"
                        }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Personal Information Card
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
                        text = "Personal Information",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    InfoRow("User ID", currentUser?.id ?: "Loading...")
                    InfoRow("First Name", currentUser?.firstName ?: "Loading...")
                    InfoRow("Last Name", currentUser?.lastName ?: "Loading...")
                    InfoRow("Email", currentUser?.email ?: "Loading...")
                    InfoRow("Status", currentUser?.status ?: "Loading...")
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Location Information Card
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
                        text = "Location Information",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    InfoRow("Latitude", currentUser?.latitude?.toString() ?: "Not set")
                    InfoRow("Longitude", currentUser?.longitude?.toString() ?: "Not set")
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Face Recognition Card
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
                        text = "Face Recognition",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                    
                    Spacer(modifier = Modifier.height(12.dp))
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (currentUser?.faceEnrolled == true) Icons.Default.CheckCircle else Icons.Default.Cancel,
                            contentDescription = null,
                            tint = if (currentUser?.faceEnrolled == true) Color.Green else Color.Red,
                            modifier = Modifier.size(24.dp)
                        )
                        
                        Spacer(modifier = Modifier.width(12.dp))
                        
                        Text(
                            text = if (currentUser?.faceEnrolled == true) "Face Enrolled" else "Face Not Enrolled",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (currentUser?.faceEnrolled == true) Color.Green else Color.Red
                        )
                    }
                    
                    if (currentUser?.faceEnrolled == true) {
                        Spacer(modifier = Modifier.height(8.dp))
                        
                        // Face Embedding Information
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
                                Text(
                                    text = "Face Embedding Data",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                                
                                Spacer(modifier = Modifier.height(4.dp))
                                
                                // Get face embeddings directly from user data
                                val embeddings = currentUser?.faceEmbeddings ?: emptyList()
                                
                                // Debug information
                                Text(
                                    text = "Debug: Face enrolled = ${currentUser?.faceEnrolled}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Red
                                )
                                
                                Text(
                                    text = "Debug: Embeddings null = ${currentUser?.faceEmbeddings == null}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Red
                                )
                                
                                // Show embedding dimensions
                                val embeddingSize = embeddings.size
                                Text(
                                    text = "Dimensions: $embeddingSize",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.Gray
                                )
                                
                                // Show first 10 embedding values
                                if (embeddings.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val sampleValues = embeddings.take(10).joinToString(", ") { "%.4f".format(it) }
                                    Text(
                                        text = "First 10 Values: $sampleValues",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.Gray
                                    )
                                    
                                    // Show last embedding value
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val lastValue = "%.4f".format(embeddings.last())
                                    Text(
                                        text = "Last Value: $lastValue",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.Gray
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "No embedding data available",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.Red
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

@Composable
fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = Color.Black,
            modifier = Modifier.width(100.dp)
        )
        
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.Gray
        )
    }
} 