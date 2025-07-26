package com.geoattendance.ui

import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.geoattendance.ui.theme.GeoAttendanceTheme
import com.geoattendance.utils.FaceRecognitionHelper

class FaceRecognitionTestActivity : ComponentActivity() {
    
    private lateinit var faceRecognitionHelper: FaceRecognitionHelper
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        faceRecognitionHelper = FaceRecognitionHelper(this)
        
        setContent {
            GeoAttendanceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FaceRecognitionTestScreen(
                        onTestFaceDetection = { bitmap, callback ->
                            testFaceDetection(bitmap, callback)
                        },
                        onBack = { finish() }
                    )
                }
            }
        }
    }
    
    private fun testFaceDetection(bitmap: Bitmap, callback: (TestResult) -> Unit) {
        try {
            val startTime = System.currentTimeMillis()
            
            // Test face detection
            val faceConfidence = faceRecognitionHelper.detectFace(bitmap)
            val detectionTime = System.currentTimeMillis() - startTime
            
            // Test face embedding extraction
            val embeddingStartTime = System.currentTimeMillis()
            val embedding = faceRecognitionHelper.extractEmbedding(bitmap)
            val embeddingTime = System.currentTimeMillis() - embeddingStartTime
            
            // Test liveness detection
            val livenessStartTime = System.currentTimeMillis()
            val isLive = faceRecognitionHelper.detectLiveness(bitmap)
            val livenessTime = System.currentTimeMillis() - livenessStartTime
            
            val result = TestResult(
                faceDetected = faceConfidence > 0.6f,
                faceConfidence = faceConfidence,
                detectionTime = detectionTime,
                embeddingExtracted = embedding != null,
                embeddingSize = embedding?.size ?: 0,
                embeddingTime = embeddingTime,
                livenessDetected = isLive,
                livenessTime = livenessTime,
                totalTime = System.currentTimeMillis() - startTime
            )
            
            Log.d("FaceRecognitionTest", "Test completed: $result")
            callback(result)
            
        } catch (e: Exception) {
            Log.e("FaceRecognitionTest", "Test error: ${e.message}")
            callback(
                TestResult(
                    faceDetected = false,
                    faceConfidence = 0f,
                    detectionTime = 0,
                    embeddingExtracted = false,
                    embeddingSize = 0,
                    embeddingTime = 0,
                    livenessDetected = false,
                    livenessTime = 0,
                    totalTime = 0,
                    error = e.message
                )
            )
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        faceRecognitionHelper.close()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaceRecognitionTestScreen(
    onTestFaceDetection: (Bitmap, (TestResult) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    var testResults by remember { mutableStateOf<List<TestResult>>(emptyList()) }
    var isTestingInProgress by remember { mutableStateOf(false) }
    
    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        TopAppBar(
            title = { Text("Face Recognition Test") },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
            }
        )
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Face Recognition Test",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    Text(
                        text = "This test will capture your face and analyze the detection performance.",
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            // Camera Preview for testing
            CameraPreview(
                onImageCaptured = { bitmap ->
                    if (!isTestingInProgress) {
                        isTestingInProgress = true
                        onTestFaceDetection(bitmap) { result ->
                            testResults = testResults + result
                            isTestingInProgress = false
                        }
                    }
                },
                onError = { exception ->
                    Log.e("FaceRecognitionTest", "Camera error: ${exception.message}")
                    isTestingInProgress = false
                }
            )
            
            Spacer(modifier = Modifier.height(16.dp))
            
            Button(
                onClick = { /* Camera will auto-capture */ },
                modifier = Modifier.fillMaxWidth(),
                enabled = !isTestingInProgress
            ) {
                if (isTestingInProgress) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Testing...")
                } else {
                    Icon(Icons.Default.CameraAlt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Run Test")
                }
            }
            
            Spacer(modifier = Modifier.height(16.dp))
            
            if (testResults.isNotEmpty()) {
                Text(
                    text = "Test Results (${testResults.size})",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(testResults.reversed()) { result ->
                        TestResultCard(result = result)
                    }
                }
            }
        }
    }
}

@Composable
fun TestResultCard(result: TestResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (result.error == null && result.faceDetected) 
                MaterialTheme.colorScheme.primaryContainer 
            else 
                MaterialTheme.colorScheme.errorContainer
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
                Text(
                    text = if (result.error == null) "Test Result" else "Test Failed",
                    fontWeight = FontWeight.Medium
                )
                Icon(
                    if (result.error == null && result.faceDetected) 
                        Icons.Default.CheckCircle 
                    else 
                        Icons.Default.Error,
                    contentDescription = null,
                    tint = if (result.error == null && result.faceDetected) 
                        MaterialTheme.colorScheme.primary 
                    else 
                        MaterialTheme.colorScheme.error
                )
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            if (result.error != null) {
                Text(
                    text = "Error: ${result.error}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Face Detection: ${if (result.faceDetected) "✓" else "✗"} (${(result.faceConfidence * 100).toInt()}%)",
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Embedding: ${if (result.embeddingExtracted) "✓" else "✗"} (${result.embeddingSize} dims)",
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Liveness: ${if (result.livenessDetected) "✓" else "✗"}",
                        fontSize = 12.sp
                    )
                    Text(
                        text = "Performance: ${result.detectionTime}ms detection, ${result.embeddingTime}ms embedding, ${result.totalTime}ms total",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

data class TestResult(
    val faceDetected: Boolean,
    val faceConfidence: Float,
    val detectionTime: Long,
    val embeddingExtracted: Boolean,
    val embeddingSize: Int,
    val embeddingTime: Long,
    val livenessDetected: Boolean,
    val livenessTime: Long,
    val totalTime: Long,
    val error: String? = null
)