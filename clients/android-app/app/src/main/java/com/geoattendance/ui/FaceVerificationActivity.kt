package com.geoattendance.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.geoattendance.GeoAttendanceApplication
import com.geoattendance.ui.theme.GeoAttendanceTheme
import com.geoattendance.utils.FaceRecognitionHelper
import com.geoattendance.viewmodel.AuthViewModel
import com.geoattendance.viewmodel.AuthViewModelFactory
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class FaceVerificationActivity : ComponentActivity() {
    
    private val authViewModel: AuthViewModel by viewModels {
        AuthViewModelFactory((application as GeoAttendanceApplication).authRepository)
    }
    
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var faceRecognitionHelper: FaceRecognitionHelper
    private var cameraProvider: ProcessCameraProvider? = null
    
    private var isVerifying by mutableStateOf(false)
    private var verificationResult by mutableStateOf<String?>(null)
    private var isSuccess by mutableStateOf(false)
    
    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            startCamera()
        } else {
            verificationResult = "Camera permission required for face verification"
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        cameraExecutor = Executors.newSingleThreadExecutor()
        faceRecognitionHelper = FaceRecognitionHelper(this)
        
        setContent {
            GeoAttendanceTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    FaceVerificationScreen(
                        authViewModel = authViewModel,
                        isVerifying = isVerifying,
                        verificationResult = verificationResult,
                        isSuccess = isSuccess,
                        onStartVerification = {
                            requestCameraPermission()
                        },
                        onFinish = {
                            finish()
                        }
                    )
                }
            }
        }
    }
    
    private fun requestCameraPermission() {
        when {
            ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED -> {
                startCamera()
            }
            else -> {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }
    
    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        
        cameraProviderFuture.addListener({
            cameraProvider = cameraProviderFuture.get()
            bindCameraUseCases()
        }, ContextCompat.getMainExecutor(this))
    }
    
    private fun bindCameraUseCases() {
        val cameraProvider = cameraProvider ?: return
        
        val preview = Preview.Builder().build()
        val imageAnalyzer = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also {
                it.setAnalyzer(cameraExecutor, FaceAnalyzer { bitmap ->
                    if (!isVerifying) {
                        isVerifying = true
                        performFaceVerification(bitmap)
                    }
                })
            }
        
        val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
        
        try {
            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                this, cameraSelector, preview, imageAnalyzer
            )
        } catch (exc: Exception) {
            Log.e("FaceVerification", "Use case binding failed", exc)
            verificationResult = "Camera initialization failed"
        }
    }
    
    private fun performFaceVerification(bitmap: Bitmap) {
        lifecycleScope.launch {
            try {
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
                            isSuccess = true
                            verificationResult = "Successfully checked in!"
                            
                            // Stop camera after successful verification
                            cameraProvider?.unbindAll()
                            
                            // Auto-close after 2 seconds
                            kotlinx.coroutines.delay(2000)
                            finish()
                        } else {
                            verificationResult = "Face verification failed. Please try again."
                            isVerifying = false
                        }
                    } else {
                        verificationResult = "No face data found for current user"
                        isVerifying = false
                    }
                } else {
                    verificationResult = "No face detected. Please position your face in the camera."
                    isVerifying = false
                }
            } catch (e: Exception) {
                Log.e("FaceVerification", "Face verification error", e)
                verificationResult = "Face verification error: ${e.message}"
                isVerifying = false
            }
        }
    }
    
    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
        cameraProvider?.unbindAll()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaceVerificationScreen(
    authViewModel: AuthViewModel,
    isVerifying: Boolean,
    verificationResult: String?,
    isSuccess: Boolean,
    onStartVerification: () -> Unit,
    onFinish: () -> Unit
) {
    val authState by authViewModel.uiState.collectAsStateWithLifecycle()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top App Bar
        TopAppBar(
            title = { Text("Face Verification") },
            navigationIcon = {
                IconButton(onClick = onFinish) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                }
            }
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // User Info Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isSuccess) Color(0xFFE8F5E8) else Color(0xFFE3F2FD)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Face,
                    contentDescription = "Face Verification",
                    tint = if (isSuccess) Color(0xFF4CAF50) else Color(0xFF2196F3),
                    modifier = Modifier.size(48.dp)
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Text(
                    text = "Welcome, ${authState.currentUser?.firstName ?: "User"}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium
                )
                
                Text(
                    text = "Please look at the camera for face verification",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Camera Preview Area
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(400.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                if (verificationResult == null) {
                    // Camera preview placeholder
                    AndroidView(
                        factory = { context ->
                            PreviewView(context).apply {
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    
                    // Overlay with face detection guide
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (isVerifying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(48.dp),
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Verifying face...",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            Text(
                                text = "Position your face in the center",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    // Show verification result
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            if (isSuccess) Icons.Default.CheckCircle else Icons.Default.Error,
                            contentDescription = "Result",
                            tint = if (isSuccess) Color(0xFF4CAF50) else Color(0xFFF44336),
                            modifier = Modifier.size(64.dp)
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
                        Text(
                            text = verificationResult,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (isSuccess) Color(0xFF4CAF50) else Color(0xFFF44336),
                            textAlign = TextAlign.Center
                        )
                        
                        if (!isSuccess && !isVerifying) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Button(
                                onClick = onStartVerification,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3))
                            ) {
                                Text("Try Again")
                            }
                        }
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // Start Verification Button
        if (verificationResult == null && !isVerifying) {
            Button(
                onClick = onStartVerification,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
            ) {
                Icon(Icons.Default.CameraAlt, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Start Face Verification", fontSize = 16.sp)
            }
        }
        
        // Cancel Button
        if (!isSuccess) {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedButton(
                onClick = onFinish,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cancel")
            }
        }
    }
}

private class FaceAnalyzer(
    private val onFaceDetected: (Bitmap) -> Unit
) : ImageAnalysis.Analyzer {
    
    override fun analyze(image: ImageProxy) {
        val bitmap = imageProxyToBitmap(image)
        if (bitmap != null) {
            onFaceDetected(bitmap)
        }
        image.close()
    }
    
    private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
        return try {
            val yBuffer = image.planes[0].buffer
            val uBuffer = image.planes[1].buffer
            val vBuffer = image.planes[2].buffer
            
            val ySize = yBuffer.remaining()
            val uSize = uBuffer.remaining()
            val vSize = vBuffer.remaining()
            
            val nv21 = ByteArray(ySize + uSize + vSize)
            
            yBuffer.get(nv21, 0, ySize)
            vBuffer.get(nv21, ySize, vSize)
            uBuffer.get(nv21, ySize + vSize, uSize)
            
            val yuvImage = YuvImage(nv21, ImageFormat.NV21, image.width, image.height, null)
            val out = ByteArrayOutputStream()
            yuvImage.compressToJpeg(Rect(0, 0, image.width, image.height), 100, out)
            val imageBytes = out.toByteArray()
            BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
        } catch (e: Exception) {
            Log.e("FaceAnalyzer", "Error converting image", e)
            null
        }
    }
}