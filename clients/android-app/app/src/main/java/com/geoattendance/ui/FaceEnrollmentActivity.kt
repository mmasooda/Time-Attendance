package com.geoattendance.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.graphics.Bitmap
import android.util.Log
import com.geoattendance.GeoAttendanceApplication
import com.geoattendance.data.repository.FaceRepository
import com.geoattendance.ui.theme.GeoAttendanceTheme
import com.geoattendance.utils.FaceRecognitionHelper

class FaceEnrollmentActivity : ComponentActivity() {
    
    private lateinit var faceRecognitionHelper: FaceRecognitionHelper
    private lateinit var faceRepository: FaceRepository
    private val capturedEmbeddings = mutableListOf<FloatArray>()
    private val confidenceScores = mutableListOf<Float>()
    private val poseTypes = listOf("front", "left", "right", "up", "down")
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        faceRecognitionHelper = FaceRecognitionHelper(this)
        
        // Initialize face repository
        val app = application as GeoAttendanceApplication
        faceRepository = app.faceRepository
        
        setContent {
            GeoAttendanceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FaceEnrollmentScreen(
                        onBack = { finish() },
                        onProcessFaceImage = { bitmap, poseIndex, callback ->
                            processFaceImage(bitmap, poseIndex, callback)
                        },
                        onEnrollmentComplete = { 
                            saveFaceEnrollmentData()
                        }
                    )
                }
            }
        }
    }
    
    private fun processFaceImage(bitmap: Bitmap, poseIndex: Int, callback: (Boolean, Float) -> Unit) {
        try {
            // First detect if face is present
            val faceConfidence = faceRecognitionHelper.detectFace(bitmap)
            
            if (faceConfidence >= 0.6f) {
                // Extract face embedding
                val embedding = faceRecognitionHelper.extractEmbedding(bitmap)
                
                if (embedding != null && embedding.isNotEmpty()) {
                    // Check liveness
                    val isLive = faceRecognitionHelper.detectLiveness(bitmap)
                    
                    if (isLive) {
                        capturedEmbeddings.add(embedding)
                        confidenceScores.add(faceConfidence)
                        
                        Log.d("FaceEnrollment", "Captured face ${poseIndex + 1} with confidence: $faceConfidence")
                        callback(true, faceConfidence)
                    } else {
                        Log.w("FaceEnrollment", "Liveness check failed")
                        callback(false, 0f)
                    }
                } else {
                    Log.w("FaceEnrollment", "Failed to extract face embedding")
                    callback(false, 0f)
                }
            } else {
                Log.w("FaceEnrollment", "Face confidence too low: $faceConfidence")
                callback(false, faceConfidence)
            }
        } catch (e: Exception) {
            Log.e("FaceEnrollment", "Face processing error: ${e.message}")
            callback(false, 0f)
        }
    }
    
    private fun saveFaceEnrollmentData() {
        try {
            // Get current user ID (you might need to get this from AuthRepository)
            val userId = getCurrentUserId()
            
            if (userId != null && capturedEmbeddings.isNotEmpty()) {
                val enrollmentData = com.geoattendance.data.model.FaceEnrollmentData(
                    userId = userId,
                    embeddings = capturedEmbeddings,
                    poseTypes = poseTypes.take(capturedEmbeddings.size),
                    confidenceScores = confidenceScores,
                    enrollmentComplete = true
                )
                
                // Save in background thread
                Thread {
                    try {
                        kotlinx.coroutines.runBlocking {
                            val result = faceRepository.saveFaceEnrollmentData(enrollmentData)
                            
                            runOnUiThread {
                                if (result.isSuccess) {
                                    Log.d("FaceEnrollment", "Face enrollment saved successfully")
                                    // Show success message and finish
                                    finish()
                                } else {
                                    Log.e("FaceEnrollment", "Failed to save face enrollment")
                                    // Show error message
                                }
                            }
                        }
                    } catch (e: Exception) {
                        Log.e("FaceEnrollment", "Error saving face enrollment: ${e.message}")
                        runOnUiThread {
                            // Show error message
                        }
                    }
                }.start()
            } else {
                Log.e("FaceEnrollment", "No user ID or captured embeddings")
            }
        } catch (e: Exception) {
            Log.e("FaceEnrollment", "Error in saveFaceEnrollmentData: ${e.message}")
        }
    }
    
    private fun getCurrentUserId(): String? {
        // This should get the current user ID from your auth system
        // For now, return a placeholder - you'll need to integrate with AuthRepository
        return "current_user_id" // TODO: Get from AuthRepository
    }
    
    override fun onDestroy() {
        super.onDestroy()
        faceRecognitionHelper.close()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaceEnrollmentScreen(
    onBack: () -> Unit,
    onProcessFaceImage: (Bitmap, Int, (Boolean, Float) -> Unit) -> Unit,
    onEnrollmentComplete: () -> Unit
) {
    var enrollmentStep by remember { mutableStateOf(0) }
    var capturedImages by remember { mutableStateOf(0) }
    val totalImages = 5
    val poseTypes = listOf("front", "left", "right", "up", "down")
    
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        TopAppBar(
            title = { Text("Face Enrollment") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
            }
        )
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            when (enrollmentStep) {
                0 -> EnrollmentInstructions(
                    onStart = { enrollmentStep = 1 }
                )
                1 -> CameraCapture(
                    capturedImages = capturedImages,
                    totalImages = totalImages,
                    onImageCaptured = {
                        capturedImages++
                        if (capturedImages >= totalImages) {
                            enrollmentStep = 2
                        }
                    },
                    onProcessFaceImage = onProcessFaceImage,
                    currentPose = if (capturedImages < poseTypes.size) poseTypes[capturedImages] else "extra"
                )
                2 -> EnrollmentComplete(
                    onFinish = {
                        onEnrollmentComplete()
                        onBack()
                    }
                )
            }
        }
    }
}

@Composable
fun EnrollmentInstructions(onStart: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Icon(
            Icons.Default.CameraAlt,
            contentDescription = "Camera",
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        
        Text(
            text = "Face Enrollment",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Instructions:",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )
                
                Text("• Look directly at the camera")
                Text("• Ensure good lighting on your face")
                Text("• Remove glasses if possible")
                Text("• Keep your face centered in the frame")
                Text("• We'll capture 5 images from different angles")
            }
        }
        
        Button(
            onClick = onStart,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
        ) {
            Text("Start Enrollment", fontSize = 16.sp)
        }
    }
}

@Composable
fun CameraCapture(
    capturedImages: Int,
    totalImages: Int,
    onImageCaptured: () -> Unit,
    onProcessFaceImage: (Bitmap, Int, (Boolean, Float) -> Unit) -> Unit,
    currentPose: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Text(
            text = "Capturing Face Images",
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )
        
        Text(
            text = "Image ${capturedImages + 1} of $totalImages",
            fontSize = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        
        LinearProgressIndicator(
            progress = capturedImages.toFloat() / totalImages,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
        )
        
        // Real Camera Preview
        CameraPreview(
            onImageCaptured = { bitmap ->
                // Process the captured face image
                onProcessFaceImage(bitmap, capturedImages) { success, confidence ->
                    if (success) {
                        onImageCaptured()
                    }
                }
            },
            onError = { exception ->
                // Handle camera error
                println("Camera error: ${exception.message}")
            }
        )
        
        val instructions = when (capturedImages) {
            0 -> "Look straight ahead"
            1 -> "Turn your head slightly left"
            2 -> "Turn your head slightly right"
            3 -> "Tilt your head slightly up"
            4 -> "Tilt your head slightly down"
            else -> "Complete!"
        }
        
        Text(
            text = instructions,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        
        Button(
            onClick = onImageCaptured,
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape),
            enabled = capturedImages < totalImages
        ) {
            Icon(
                Icons.Default.CameraAlt,
                contentDescription = "Capture",
                modifier = Modifier.size(32.dp)
            )
        }
    }
}

@Composable
fun EnrollmentComplete(onFinish: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        Icon(
            Icons.Default.Check,
            contentDescription = "Complete",
            modifier = Modifier.size(80.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        
        Text(
            text = "Enrollment Complete!",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Your face has been successfully enrolled!",
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                
                Text(
                    text = "You can now use face recognition for attendance check-in and check-out.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        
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