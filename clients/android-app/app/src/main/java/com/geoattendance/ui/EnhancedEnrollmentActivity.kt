package com.geoattendance.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.geoattendance.GeoAttendanceApplication
import com.geoattendance.data.repository.AuthRepository
import com.geoattendance.ui.theme.GeoAttendanceTheme
import com.geoattendance.utils.FaceRecognitionHelper
import kotlinx.coroutines.launch
import java.util.*

class EnhancedEnrollmentActivity : ComponentActivity() {
    
    private lateinit var faceRecognitionHelper: FaceRecognitionHelper
    private lateinit var authRepository: AuthRepository
    private val capturedImages = mutableListOf<String>() // Base64 encoded images
    private val capturedEmbeddings = mutableListOf<FloatArray>()
    
    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (!isGranted) {
            // Handle permission denied
            Log.w("EnhancedEnrollment", "Camera permission denied")
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        faceRecognitionHelper = FaceRecognitionHelper(this)
        
        // Initialize auth repository
        val app = application as GeoAttendanceApplication
        authRepository = app.authRepository
        
        // Request camera permission
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) 
            != PackageManager.PERMISSION_GRANTED) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
        
        setContent {
            GeoAttendanceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    EnhancedEnrollmentScreen(
                        onBack = { finish() },
                        onEnrollmentSubmit = { enrollmentData ->
                            submitEnrollment(enrollmentData)
                        },
                        onProcessFaceImage = { bitmap, callback ->
                            processFaceImage(bitmap, callback)
                        }
                    )
                }
            }
        }
    }
    
    private fun processFaceImage(bitmap: Bitmap, callback: (Boolean, Float) -> Unit) {
        try {
            // Detect face and check liveness
            val faceConfidence = faceRecognitionHelper.detectFace(bitmap)
            
            if (faceConfidence >= 0.6f) {
                // Check liveness detection
                val isLive = faceRecognitionHelper.detectLiveness(bitmap)
                
                if (isLive) {
                    // Extract face embedding
                    val embedding = faceRecognitionHelper.extractEmbedding(bitmap)
                    
                    if (embedding != null && embedding.isNotEmpty()) {
                        // Convert bitmap to base64
                        val base64Image = bitmapToBase64(bitmap)
                        
                        capturedImages.add(base64Image)
                        capturedEmbeddings.add(embedding)
                        
                        Log.d("EnhancedEnrollment", "Captured face image ${capturedImages.size} with confidence: $faceConfidence")
                        callback(true, faceConfidence)
                    } else {
                        Log.w("EnhancedEnrollment", "Failed to extract face embedding")
                        callback(false, 0f)
                    }
                } else {
                    Log.w("EnhancedEnrollment", "Liveness check failed")
                    callback(false, 0f)
                }
            } else {
                Log.w("EnhancedEnrollment", "Face confidence too low: $faceConfidence")
                callback(false, faceConfidence)
            }
        } catch (e: Exception) {
            Log.e("EnhancedEnrollment", "Face processing error: ${e.message}")
            callback(false, 0f)
        }
    }
    
    private fun bitmapToBase64(bitmap: Bitmap): String {
        val outputStream = java.io.ByteArrayOutputStream()
        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, outputStream)
        val byteArray = outputStream.toByteArray()
        return android.util.Base64.encodeToString(byteArray, android.util.Base64.DEFAULT)
    }
    
    private fun submitEnrollment(enrollmentData: EnrollmentFormData) {
        lifecycleScope.launch {
            try {
                val result = authRepository.enrollEmployee(
                    firstName = enrollmentData.firstName,
                    lastName = enrollmentData.lastName,
                    email = enrollmentData.email,
                    phone = enrollmentData.phone,
                    employeeCode = enrollmentData.employeeCode,
                    status = enrollmentData.status,
                    role = enrollmentData.role,
                    attachmentType = enrollmentData.attachmentType,
                    attachmentId = enrollmentData.attachmentId,
                    managerId = enrollmentData.managerId,
                    faceImages = capturedImages
                )
                
                if (result.isSuccess) {
                    Log.d("EnhancedEnrollment", "Enrollment successful")
                    // Show success message and finish
                    runOnUiThread {
                        // You can show a success dialog here
                        finish()
                    }
                } else {
                    Log.e("EnhancedEnrollment", "Enrollment failed: ${result.exceptionOrNull()?.message}")
                    // Show error message
                }
            } catch (e: Exception) {
                Log.e("EnhancedEnrollment", "Enrollment error: ${e.message}")
                // Show error message
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        faceRecognitionHelper.close()
    }
}

data class EnrollmentFormData(
    val firstName: String,
    val lastName: String,
    val email: String,
    val phone: String,
    val employeeCode: String = "",
    val status: String = "",
    val role: String = "",
    val attachmentType: String = "",
    val attachmentId: String = "",
    val managerId: String = ""
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EnhancedEnrollmentScreen(
    onBack: () -> Unit,
    onEnrollmentSubmit: (EnrollmentFormData) -> Unit,
    onProcessFaceImage: (Bitmap, (Boolean, Float) -> Unit) -> Unit
) {
    var enrollmentStep by remember { mutableStateOf(0) }
    var enrollmentData by remember { mutableStateOf(EnrollmentFormData("", "", "", "")) }
    var capturedImages by remember { mutableStateOf(0) }
    val totalImages = 5
    
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        TopAppBar(
            title = { Text("Employee Enrollment") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
            }
        )
        
        when (enrollmentStep) {
            0 -> PersonalInfoForm(
                enrollmentData = enrollmentData,
                onDataChange = { enrollmentData = it },
                onNext = { enrollmentStep = 1 }
            )
            1 -> FaceCaptureScreen(
                capturedImages = capturedImages,
                totalImages = totalImages,
                onImageCaptured = {
                    capturedImages++
                    if (capturedImages >= totalImages) {
                        enrollmentStep = 2
                    }
                },
                onProcessFaceImage = onProcessFaceImage
            )
            2 -> EnrollmentCompletionScreen(
                enrollmentData = enrollmentData,
                onSubmit = {
                    onEnrollmentSubmit(enrollmentData)
                    enrollmentStep = 3
                }
            )
            3 -> EnrollmentSuccessScreen(
                onFinish = onBack
            )
        }
    }
}

@Composable
fun PersonalInfoForm(
    enrollmentData: EnrollmentFormData,
    onDataChange: (EnrollmentFormData) -> Unit,
    onNext: () -> Unit
) {
    var firstNameError by remember { mutableStateOf("") }
    var lastNameError by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf("") }
    var phoneError by remember { mutableStateOf("") }
    
    fun validateForm(): Boolean {
        var isValid = true
        
        // Validate first name
        if (enrollmentData.firstName.trim().isEmpty()) {
            firstNameError = "First name is required"
            isValid = false
        } else {
            firstNameError = ""
        }
        
        // Validate last name
        if (enrollmentData.lastName.trim().isEmpty()) {
            lastNameError = "Last name is required"
            isValid = false
        } else {
            lastNameError = ""
        }
        
        // Validate email
        if (enrollmentData.email.trim().isEmpty()) {
            emailError = "Email is required"
            isValid = false
        } else if (!Patterns.EMAIL_ADDRESS.matcher(enrollmentData.email).matches()) {
            emailError = "Please enter a valid email address"
            isValid = false
        } else {
            emailError = ""
        }
        
        // Validate phone
        if (enrollmentData.phone.trim().isEmpty()) {
            phoneError = "Phone number is required"
            isValid = false
        } else {
            phoneError = ""
        }
        
        return isValid
    }
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Personal Information",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        
        // Required Fields Section
        Text(
            text = "Required Fields",
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary
        )
        
        // First Name
        OutlinedTextField(
            value = enrollmentData.firstName,
            onValueChange = { 
                onDataChange(enrollmentData.copy(firstName = it))
                if (firstNameError.isNotEmpty()) firstNameError = ""
            },
            label = { Text("First Name *") },
            isError = firstNameError.isNotEmpty(),
            supportingText = if (firstNameError.isNotEmpty()) {
                { Text(firstNameError, color = MaterialTheme.colorScheme.error) }
            } else null,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = {
                Icon(Icons.Default.Person, contentDescription = null)
            }
        )
        
        // Last Name
        OutlinedTextField(
            value = enrollmentData.lastName,
            onValueChange = { 
                onDataChange(enrollmentData.copy(lastName = it))
                if (lastNameError.isNotEmpty()) lastNameError = ""
            },
            label = { Text("Last Name *") },
            isError = lastNameError.isNotEmpty(),
            supportingText = if (lastNameError.isNotEmpty()) {
                { Text(lastNameError, color = MaterialTheme.colorScheme.error) }
            } else null,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = {
                Icon(Icons.Default.Person, contentDescription = null)
            }
        )
        
        // Email
        OutlinedTextField(
            value = enrollmentData.email,
            onValueChange = { 
                onDataChange(enrollmentData.copy(email = it))
                if (emailError.isNotEmpty()) emailError = ""
            },
            label = { Text("Email Address *") },
            isError = emailError.isNotEmpty(),
            supportingText = if (emailError.isNotEmpty()) {
                { Text(emailError, color = MaterialTheme.colorScheme.error) }
            } else null,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            leadingIcon = {
                Icon(Icons.Default.Email, contentDescription = null)
            }
        )
        
        // Phone
        OutlinedTextField(
            value = enrollmentData.phone,
            onValueChange = { 
                onDataChange(enrollmentData.copy(phone = it))
                if (phoneError.isNotEmpty()) phoneError = ""
            },
            label = { Text("Phone *") },
            isError = phoneError.isNotEmpty(),
            supportingText = if (phoneError.isNotEmpty()) {
                { Text(phoneError, color = MaterialTheme.colorScheme.error) }
            } else null,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            leadingIcon = {
                Icon(Icons.Default.Phone, contentDescription = null)
            }
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Optional Fields Section
        Text(
            text = "Optional Fields",
            fontSize = 18.sp,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.secondary
        )
        
        // Employee Code
        OutlinedTextField(
            value = enrollmentData.employeeCode,
            onValueChange = { 
                onDataChange(enrollmentData.copy(employeeCode = it))
            },
            label = { Text("Employee Code") },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = {
                Icon(Icons.Default.Badge, contentDescription = null)
            }
        )
        
        // Status Dropdown
        var statusExpanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(
            expanded = statusExpanded,
            onExpandedChange = { statusExpanded = !statusExpanded }
        ) {
            OutlinedTextField(
                value = enrollmentData.status,
                onValueChange = { },
                readOnly = true,
                label = { Text("Status") },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(),
                leadingIcon = {
                    Icon(Icons.Default.Info, contentDescription = null)
                },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusExpanded)
                }
            )
            ExposedDropdownMenu(
                expanded = statusExpanded,
                onDismissRequest = { statusExpanded = false }
            ) {
                listOf("", "unregistered", "active", "inactive").forEach { status ->
                    DropdownMenuItem(
                        text = { Text(if (status.isEmpty()) "Select Status" else status.capitalize()) },
                        onClick = {
                            onDataChange(enrollmentData.copy(status = status))
                            statusExpanded = false
                        }
                    )
                }
            }
        }
        
        // Role Dropdown
        var roleExpanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(
            expanded = roleExpanded,
            onExpandedChange = { roleExpanded = !roleExpanded }
        ) {
            OutlinedTextField(
                value = enrollmentData.role,
                onValueChange = { },
                readOnly = true,
                label = { Text("Role") },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(),
                leadingIcon = {
                    Icon(Icons.Default.Group, contentDescription = null)
                },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleExpanded)
                }
            )
            ExposedDropdownMenu(
                expanded = roleExpanded,
                onDismissRequest = { roleExpanded = false }
            ) {
                listOf("", "general_user", "manager", "super_user").forEach { role ->
                    DropdownMenuItem(
                        text = { Text(if (role.isEmpty()) "Select Role" else role.replace("_", " ").capitalize()) },
                        onClick = {
                            onDataChange(enrollmentData.copy(role = role))
                            roleExpanded = false
                        }
                    )
                }
            }
        }
        
        // Attachment Type Dropdown
        var attachmentTypeExpanded by remember { mutableStateOf(false) }
        ExposedDropdownMenuBox(
            expanded = attachmentTypeExpanded,
            onExpandedChange = { attachmentTypeExpanded = !attachmentTypeExpanded }
        ) {
            OutlinedTextField(
                value = enrollmentData.attachmentType,
                onValueChange = { },
                readOnly = true,
                label = { Text("Attachment Type") },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(),
                leadingIcon = {
                    Icon(Icons.Default.Business, contentDescription = null)
                },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = attachmentTypeExpanded)
                }
            )
            ExposedDropdownMenu(
                expanded = attachmentTypeExpanded,
                onDismissRequest = { attachmentTypeExpanded = false }
            ) {
                listOf("", "office", "project").forEach { type ->
                    DropdownMenuItem(
                        text = { Text(if (type.isEmpty()) "Select Attachment Type" else type.capitalize()) },
                        onClick = {
                            onDataChange(enrollmentData.copy(attachmentType = type))
                            attachmentTypeExpanded = false
                        }
                    )
                }
            }
        }
        
        // Attachment ID
        OutlinedTextField(
            value = enrollmentData.attachmentId,
            onValueChange = { 
                onDataChange(enrollmentData.copy(attachmentId = it))
            },
            label = { Text("Attachment ID (UUID)") },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = {
                Icon(Icons.Default.Link, contentDescription = null)
            }
        )
        
        // Manager ID
        OutlinedTextField(
            value = enrollmentData.managerId,
            onValueChange = { 
                onDataChange(enrollmentData.copy(managerId = it))
            },
            label = { Text("Manager ID (UUID)") },
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = {
                Icon(Icons.Default.SupervisorAccount, contentDescription = null)
            }
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Button(
            onClick = {
                if (validateForm()) {
                    onNext()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Start Face Enrollment", fontSize = 16.sp)
            Spacer(modifier = Modifier.width(8.dp))
            Icon(Icons.Default.CameraAlt, contentDescription = null)
        }
    }
}

@Composable
fun FaceCaptureScreen(
    capturedImages: Int,
    totalImages: Int,
    onImageCaptured: () -> Unit,
    onProcessFaceImage: (Bitmap, (Boolean, Float) -> Unit) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Face Capture",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = "Image ${capturedImages + 1} of $totalImages",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        LinearProgressIndicator(
            progress = capturedImages.toFloat() / totalImages,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Camera Preview
        CameraPreview(
            onImageCaptured = { bitmap ->
                onProcessFaceImage(bitmap) { success, confidence ->
                    if (success) {
                        onImageCaptured()
                    }
                }
            },
            onError = { exception ->
                Log.e("FaceCapture", "Camera error: ${exception.message}")
            }
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        val instructions = when (capturedImages) {
            0 -> "Look straight ahead"
            1 -> "Turn your head slightly left"
            2 -> "Turn your head slightly right"
            3 -> "Tilt your head slightly up"
            4 -> "Tilt your head slightly down"
            else -> "Complete!"
        }
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = instructions,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = "Ensure good lighting and keep your face centered",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun EnrollmentCompletionScreen(
    enrollmentData: EnrollmentFormData,
    onSubmit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.CheckCircle,
            contentDescription = "Ready",
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Ready to Submit",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Enrollment Summary:",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )
                
                Text("Name: ${enrollmentData.firstName} ${enrollmentData.lastName}")
                Text("Email: ${enrollmentData.email}")
                Text("Face Images: 5 captured")
                Text("Status: Ready for submission")
            }
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        Button(
            onClick = onSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Submit Enrollment", fontSize = 16.sp)
        }
    }
}

@Composable
fun EnrollmentSuccessScreen(
    onFinish: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Default.Check,
            contentDescription = "Success",
            modifier = Modifier.size(80.dp),
            tint = Color(0xFF4CAF50)
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Enrollment Completed Successfully!",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            color = Color(0xFF4CAF50)
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Your account has been created successfully!",
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                
                Text(
                    text = "You can now log in and use the attendance system with face recognition.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        Button(
            onClick = onFinish,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Done", fontSize = 16.sp)
        }
    }
}