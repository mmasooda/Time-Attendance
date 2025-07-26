package com.geoattendance.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Rect
import android.graphics.YuvImage
import android.util.Log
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.geoattendance.utils.FaceRecognitionHelper
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import java.io.ByteArrayOutputStream
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

@Composable
fun CameraPreview(
    onImageCaptured: (Bitmap) -> Unit,
    onError: (Exception) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var cameraExecutor by remember { mutableStateOf<ExecutorService?>(null) }
    var faceDetected by remember { mutableStateOf(false) }
    var faceConfidence by remember { mutableStateOf(0f) }
    
    val faceRecognitionHelper = remember { FaceRecognitionHelper(context) }
    
    DisposableEffect(Unit) {
        cameraExecutor = Executors.newSingleThreadExecutor()
        onDispose {
            cameraExecutor?.shutdown()
            faceRecognitionHelper.close()
        }
    }
    
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Face detection status
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (faceDetected) 
                    MaterialTheme.colorScheme.primaryContainer 
                else 
                    MaterialTheme.colorScheme.errorContainer
            )
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (faceDetected) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (faceDetected) 
                        MaterialTheme.colorScheme.primary 
                    else 
                        MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (faceDetected) 
                        "Face Detected (${(faceConfidence * 100).toInt()}%)" 
                    else 
                        "Position your face in the frame",
                    color = if (faceDetected) 
                        MaterialTheme.colorScheme.primary 
                    else 
                        MaterialTheme.colorScheme.error
                )
            }
        }
        
        Box(
            modifier = Modifier
                .size(300.dp)
                .clip(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        previewView = this
                        setupCameraWithFaceDetection(
                            ctx, 
                            lifecycleOwner, 
                            this,
                            faceRecognitionHelper,
                            onFaceDetected = { detected, confidence ->
                                faceDetected = detected
                                faceConfidence = confidence
                            }
                        ) { capture ->
                            imageCapture = capture
                        }
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            
            // Face detection overlay
            Card(
                modifier = Modifier
                    .size(200.dp)
                    .align(Alignment.Center),
                colors = CardDefaults.cardColors(
                    containerColor = if (faceDetected)
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    else
                        MaterialTheme.colorScheme.error.copy(alpha = 0.1f)
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    if (faceDetected) {
                        Icon(
                            Icons.Default.Face,
                            contentDescription = "Face detected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        )
                    }
                }
            }
        }
        
        // Capture button - only enabled when face is detected
        Button(
            onClick = {
                imageCapture?.let { capture ->
                    cameraExecutor?.let { executor ->
                        captureImage(capture, executor, onImageCaptured, onError)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth(0.6f),
            enabled = faceDetected
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (faceDetected) "Capture Face" else "Position Face First"
                )
            }
        }
    }
}

private fun setupCameraWithFaceDetection(
    context: Context,
    lifecycleOwner: LifecycleOwner,
    previewView: PreviewView,
    faceRecognitionHelper: FaceRecognitionHelper,
    onFaceDetected: (Boolean, Float) -> Unit,
    onImageCaptureReady: (ImageCapture) -> Unit
) {
    val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
    
    cameraProviderFuture.addListener({
        try {
            val cameraProvider = cameraProviderFuture.get()
            
            // Preview use case
            val preview = Preview.Builder()
                .build()
                .also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
            
            // Image capture use case
            val imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()
            
            // Image analysis for real-time face detection
            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { analyzer ->
                    analyzer.setAnalyzer(ContextCompat.getMainExecutor(context)) { imageProxy ->
                        try {
                            // Convert ImageProxy to Bitmap for face detection
                            val bitmap = imageProxyToBitmap(imageProxy)
                            if (bitmap != null) {
                                // Perform face detection
                                val faceConfidence = faceRecognitionHelper.detectFace(bitmap)
                                val faceDetected = faceConfidence > 0.7f
                                
                                // Update UI on main thread
                                onFaceDetected(faceDetected, faceConfidence)
                            }
                        } catch (e: Exception) {
                            // Handle face detection error
                            onFaceDetected(false, 0f)
                        } finally {
                            imageProxy.close()
                        }
                    }
                }
            
            // Select front camera for selfie
            val cameraSelector = CameraSelector.DEFAULT_FRONT_CAMERA
            
            // Unbind use cases before rebinding
            cameraProvider.unbindAll()
            
            // Bind use cases to camera
            cameraProvider.bindToLifecycle(
                lifecycleOwner,
                cameraSelector,
                preview,
                imageCapture,
                imageAnalyzer
            )
            
            onImageCaptureReady(imageCapture)
            
        } catch (exc: Exception) {
            // Handle camera setup error
            onFaceDetected(false, 0f)
        }
    }, ContextCompat.getMainExecutor(context))
}

private fun imageProxyToBitmap(imageProxy: ImageProxy): Bitmap? {
    return try {
        // Handle different image formats
        when (imageProxy.format) {
            ImageFormat.YUV_420_888 -> {
                // Convert YUV to RGB
                val yBuffer = imageProxy.planes[0].buffer
                val uBuffer = imageProxy.planes[1].buffer
                val vBuffer = imageProxy.planes[2].buffer

                val ySize = yBuffer.remaining()
                val uSize = uBuffer.remaining()
                val vSize = vBuffer.remaining()

                val nv21 = ByteArray(ySize + uSize + vSize)
                yBuffer.get(nv21, 0, ySize)
                vBuffer.get(nv21, ySize, vSize)
                uBuffer.get(nv21, ySize + vSize, uSize)

                val yuvImage = YuvImage(nv21, ImageFormat.NV21, imageProxy.width, imageProxy.height, null)
                val out = ByteArrayOutputStream()
                yuvImage.compressToJpeg(Rect(0, 0, imageProxy.width, imageProxy.height), 100, out)
                val imageBytes = out.toByteArray()
                BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            }
            else -> {
                // For other formats, try direct conversion
                val buffer = imageProxy.planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }
    } catch (e: Exception) {
        Log.e("CameraPreview", "Error converting ImageProxy to Bitmap: ${e.message}")
        null
    }
}

private fun captureImage(
    imageCapture: ImageCapture,
    executor: ExecutorService,
    onImageCaptured: (Bitmap) -> Unit,
    onError: (Exception) -> Unit
) {
    try {
        // Create a temporary file for the image
        val tempFile = kotlin.io.createTempFile("face_capture", ".jpg")
        val outputFileOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
        
        imageCapture.takePicture(
            outputFileOptions,
            executor,
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    try {
                        val bitmap = BitmapFactory.decodeFile(tempFile.absolutePath)
                        if (bitmap != null) {
                            onImageCaptured(bitmap)
                        } else {
                            onError(Exception("Failed to decode captured image"))
                        }
                        // Clean up temp file
                        tempFile.delete()
                    } catch (e: Exception) {
                        onError(e)
                    }
                }
                
                override fun onError(exception: ImageCaptureException) {
                    tempFile.delete()
                    onError(exception)
                }
            }
        )
    } catch (e: Exception) {
        onError(e)
    }
}