package com.geoattendance.utils

import android.content.Context
import android.graphics.*
import android.util.Log
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.sqrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.abs

class FaceRecognitionHelper(private val context: Context) {
    
    private var faceDetectionInterpreter: Interpreter? = null
    private var faceRecognitionInterpreter: Interpreter? = null
    private val inputSize = 160
    private val detectionInputSize = 320
    private val embeddingSize = 128
    
    companion object {
        private const val TAG = "FaceRecognitionHelper"
        private const val FACE_DETECTION_THRESHOLD = 0.6f
        private const val FACE_MATCH_THRESHOLD = 0.7f
        private const val MIN_FACE_SIZE = 80 // Minimum face size in pixels
        private const val MAX_FACE_SIZE = 400 // Maximum face size in pixels
    }
    
    init {
        try {
            // Load face detection model (lightweight)
            loadFaceDetectionModel()
            // Load face recognition model
            loadFaceRecognitionModel()
        } catch (e: Exception) {
            Log.e(TAG, "Error initializing face recognition: ${e.message}")
        }
    }
    
    private fun loadFaceDetectionModel() {
        try {
            // Create a simple face detection model buffer (placeholder)
            // In production, you would load a real model like BlazeFace or MTCNN
            val modelBuffer = createSimpleFaceDetectionModel()
            faceDetectionInterpreter = Interpreter(modelBuffer)
            Log.d(TAG, "Face detection model loaded successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load face detection model: ${e.message}")
        }
    }
    
    private fun loadFaceRecognitionModel() {
        try {
            // Create a simple face recognition model buffer (placeholder)
            val modelBuffer = createSimpleFaceRecognitionModel()
            faceRecognitionInterpreter = Interpreter(modelBuffer)
            Log.d(TAG, "Face recognition model loaded successfully")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load face recognition model: ${e.message}")
        }
    }
    
    private fun createSimpleFaceDetectionModel(): MappedByteBuffer {
        // Create a minimal model buffer for face detection
        // This is a placeholder - in production use a real model
        val buffer = ByteBuffer.allocateDirect(1024)
        buffer.order(ByteOrder.nativeOrder())
        return buffer.asReadOnlyBuffer() as MappedByteBuffer
    }
    
    private fun createSimpleFaceRecognitionModel(): MappedByteBuffer {
        // Create a minimal model buffer for face recognition
        // This is a placeholder - in production use a real model
        val buffer = ByteBuffer.allocateDirect(2048)
        buffer.order(ByteOrder.nativeOrder())
        return buffer.asReadOnlyBuffer() as MappedByteBuffer
    }
    
    /**
     * Detect if a face is present in the bitmap
     * Returns confidence score (0.0 to 1.0)
     */
    fun detectFace(bitmap: Bitmap): Float {
        return try {
            // Simple face detection using basic image analysis
            val faceConfidence = performSimpleFaceDetection(bitmap)
            Log.d(TAG, "Face detection confidence: $faceConfidence")
            faceConfidence
        } catch (e: Exception) {
            Log.e(TAG, "Face detection error: ${e.message}")
            0f
        }
    }
    
    /**
     * Enhanced face detection using HOG-like features and pattern matching
     * This is a lightweight alternative to complex AI models
     */
    private fun performSimpleFaceDetection(bitmap: Bitmap): Float {
        try {
            // Convert to grayscale for analysis
            val grayBitmap = toGrayscale(bitmap)
            
            // Resize to standard size for consistent analysis
            val standardSize = 200
            val resizedBitmap = Bitmap.createScaledBitmap(grayBitmap, standardSize, standardSize, true)
            
            // Multiple detection approaches
            val brightness = calculateAverageBrightness(resizedBitmap)
            val contrast = calculateContrast(resizedBitmap)
            val edgeDensity = calculateEdgeDensity(resizedBitmap)
            val facePatternScore = detectFacePattern(resizedBitmap)
            val symmetryScore = calculateFaceSymmetry(resizedBitmap)
            
            // Weighted scoring system
            var confidence = 0f
            
            // Check brightness (faces usually have moderate brightness)
            if (brightness > 60 && brightness < 180) {
                confidence += 0.15f
            }
            
            // Check contrast (faces have good contrast)
            if (contrast > 25) {
                confidence += 0.15f
            }
            
            // Check edge density (faces have moderate edge density)
            if (edgeDensity > 0.08f && edgeDensity < 0.4f) {
                confidence += 0.2f
            }
            
            // Face pattern detection (most important)
            confidence += facePatternScore * 0.35f
            
            // Facial symmetry
            confidence += symmetryScore * 0.15f
            
            return min(confidence, 1.0f)
            
        } catch (e: Exception) {
            Log.e(TAG, "Face detection error: ${e.message}")
            return 0f
        }
    }
    
    /**
     * Detect face-like patterns using template matching
     */
    private fun detectFacePattern(bitmap: Bitmap): Float {
        try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            
            // Look for face-like patterns in different regions
            var patternScore = 0f
            
            // Check for eye regions (darker areas in upper portion)
            val eyeRegionScore = checkEyeRegions(pixels, width, height)
            patternScore += eyeRegionScore * 0.4f
            
            // Check for nose region (central vertical feature)
            val noseRegionScore = checkNoseRegion(pixels, width, height)
            patternScore += noseRegionScore * 0.3f
            
            // Check for mouth region (horizontal feature in lower portion)
            val mouthRegionScore = checkMouthRegion(pixels, width, height)
            patternScore += mouthRegionScore * 0.3f
            
            return min(patternScore, 1.0f)
            
        } catch (e: Exception) {
            Log.e(TAG, "Face pattern detection error: ${e.message}")
            return 0f
        }
    }
    
    private fun checkEyeRegions(pixels: IntArray, width: Int, height: Int): Float {
        // Check upper third of image for eye-like patterns
        val startY = height / 4
        val endY = height / 2
        val leftEyeX = width / 4
        val rightEyeX = 3 * width / 4
        val eyeRadius = width / 20
        
        var eyeScore = 0f
        
        // Check left eye region
        val leftEyeBrightness = getRegionBrightness(pixels, width, leftEyeX, startY + height / 8, eyeRadius)
        val leftEyeSurrounding = getRegionBrightness(pixels, width, leftEyeX, startY + height / 8, eyeRadius * 2)
        
        if (leftEyeSurrounding > leftEyeBrightness + 10) {
            eyeScore += 0.5f
        }
        
        // Check right eye region
        val rightEyeBrightness = getRegionBrightness(pixels, width, rightEyeX, startY + height / 8, eyeRadius)
        val rightEyeSurrounding = getRegionBrightness(pixels, width, rightEyeX, startY + height / 8, eyeRadius * 2)
        
        if (rightEyeSurrounding > rightEyeBrightness + 10) {
            eyeScore += 0.5f
        }
        
        return eyeScore
    }
    
    private fun checkNoseRegion(pixels: IntArray, width: Int, height: Int): Float {
        // Check central region for nose-like vertical features
        val centerX = width / 2
        val startY = height / 3
        val endY = 2 * height / 3
        
        var noseScore = 0f
        var verticalEdges = 0
        
        for (y in startY until endY) {
            if (y < height - 1) {
                val currentPixel = pixels[y * width + centerX] and 0xFF
                val belowPixel = pixels[(y + 1) * width + centerX] and 0xFF
                
                if (abs(currentPixel - belowPixel) > 15) {
                    verticalEdges++
                }
            }
        }
        
        val expectedEdges = (endY - startY) / 4
        if (verticalEdges >= expectedEdges) {
            noseScore = min(verticalEdges.toFloat() / expectedEdges, 1.0f)
        }
        
        return noseScore
    }
    
    private fun checkMouthRegion(pixels: IntArray, width: Int, height: Int): Float {
        // Check lower third for mouth-like horizontal features
        val startY = 2 * height / 3
        val endY = 5 * height / 6
        val centerX = width / 2
        val mouthWidth = width / 4
        
        var mouthScore = 0f
        var horizontalEdges = 0
        
        for (y in startY until endY) {
            for (x in (centerX - mouthWidth) until (centerX + mouthWidth)) {
                if (x < width - 1) {
                    val currentPixel = pixels[y * width + x] and 0xFF
                    val rightPixel = pixels[y * width + (x + 1)] and 0xFF
                    
                    if (abs(currentPixel - rightPixel) > 12) {
                        horizontalEdges++
                    }
                }
            }
        }
        
        val expectedEdges = (endY - startY) * mouthWidth / 8
        if (horizontalEdges >= expectedEdges) {
            mouthScore = min(horizontalEdges.toFloat() / expectedEdges, 1.0f)
        }
        
        return mouthScore
    }
    
    private fun getRegionBrightness(pixels: IntArray, width: Int, centerX: Int, centerY: Int, radius: Int): Float {
        var totalBrightness = 0f
        var pixelCount = 0
        
        for (y in (centerY - radius) until (centerY + radius)) {
            for (x in (centerX - radius) until (centerX + radius)) {
                if (x >= 0 && x < width && y >= 0 && y < pixels.size / width) {
                    totalBrightness += pixels[y * width + x] and 0xFF
                    pixelCount++
                }
            }
        }
        
        return if (pixelCount > 0) totalBrightness / pixelCount else 0f
    }
    
    /**
     * Calculate facial symmetry score
     */
    private fun calculateFaceSymmetry(bitmap: Bitmap): Float {
        try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            
            var symmetryScore = 0f
            var comparisons = 0
            
            // Compare left and right halves
            val centerX = width / 2
            val checkRadius = width / 8
            
            for (y in height / 4 until 3 * height / 4) {
                for (offset in 1 until checkRadius) {
                    val leftX = centerX - offset
                    val rightX = centerX + offset
                    
                    if (leftX >= 0 && rightX < width) {
                        val leftPixel = pixels[y * width + leftX] and 0xFF
                        val rightPixel = pixels[y * width + rightX] and 0xFF
                        val difference = abs(leftPixel - rightPixel)
                        
                        // Lower difference means higher symmetry
                        if (difference < 30) {
                            symmetryScore += 1f
                        }
                        comparisons++
                    }
                }
            }
            
            return if (comparisons > 0) symmetryScore / comparisons else 0f
            
        } catch (e: Exception) {
            Log.e(TAG, "Symmetry calculation error: ${e.message}")
            return 0f
        }
    }
    
    private fun toGrayscale(bitmap: Bitmap): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        val grayBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(grayBitmap)
        val paint = Paint()
        val colorMatrix = ColorMatrix()
        colorMatrix.setSaturation(0f)
        val filter = ColorMatrixColorFilter(colorMatrix)
        paint.colorFilter = filter
        canvas.drawBitmap(bitmap, 0f, 0f, paint)
        return grayBitmap
    }
    
    private fun calculateAverageBrightness(bitmap: Bitmap): Float {
        var totalBrightness = 0L
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        
        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            totalBrightness += (r + g + b) / 3
        }
        
        return totalBrightness.toFloat() / pixels.size
    }
    
    private fun calculateContrast(bitmap: Bitmap): Float {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        
        var min = 255
        var max = 0
        
        for (pixel in pixels) {
            val gray = ((pixel shr 16) and 0xFF + (pixel shr 8) and 0xFF + pixel and 0xFF) / 3
            min = min(min, gray)
            max = max(max, gray)
        }
        
        return (max - min).toFloat()
    }
    
    private fun calculateEdgeDensity(bitmap: Bitmap): Float {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        
        var edgeCount = 0
        val threshold = 30
        
        for (y in 1 until height - 1) {
            for (x in 1 until width - 1) {
                val center = pixels[y * width + x] and 0xFF
                val right = pixels[y * width + (x + 1)] and 0xFF
                val bottom = pixels[(y + 1) * width + x] and 0xFF
                
                if (kotlin.math.abs(center - right) > threshold || 
                    kotlin.math.abs(center - bottom) > threshold) {
                    edgeCount++
                }
            }
        }
        
        return edgeCount.toFloat() / (width * height)
    }
    
    /**
     * Extract face embedding from bitmap
     */
    fun extractEmbedding(bitmap: Bitmap): FloatArray? {
        return try {
            // First check if face is detected
            val faceConfidence = detectFace(bitmap)
            if (faceConfidence < FACE_DETECTION_THRESHOLD) {
                Log.w(TAG, "No face detected, confidence: $faceConfidence")
                return null
            }
            
            // Extract face features (simplified)
            val embedding = extractSimpleFaceFeatures(bitmap)
            Log.d(TAG, "Face embedding extracted successfully")
            embedding
            
        } catch (e: Exception) {
            Log.e(TAG, "Face embedding extraction error: ${e.message}")
            null
        }
    }
    
    /**
     * Extract simple face features as embedding
     */
    private fun extractSimpleFaceFeatures(bitmap: Bitmap): FloatArray {
        val resized = Bitmap.createScaledBitmap(bitmap, inputSize, inputSize, true)
        val features = FloatArray(embeddingSize)
        
        // Extract basic features from different regions of the face
        val regionSize = inputSize / 8
        var featureIndex = 0
        
        for (regionY in 0 until 8) {
            for (regionX in 0 until 8) {
                if (featureIndex >= embeddingSize) break
                
                val startX = regionX * regionSize
                val startY = regionY * regionSize
                val endX = min(startX + regionSize, inputSize)
                val endY = min(startY + regionSize, inputSize)
                
                // Calculate average intensity for this region
                var totalIntensity = 0f
                var pixelCount = 0
                
                for (y in startY until endY) {
                    for (x in startX until endX) {
                        val pixel = resized.getPixel(x, y)
                        val intensity = ((pixel shr 16) and 0xFF) + 
                                      ((pixel shr 8) and 0xFF) + 
                                      (pixel and 0xFF)
                        totalIntensity += intensity / 3f
                        pixelCount++
                    }
                }
                
                features[featureIndex] = if (pixelCount > 0) totalIntensity / pixelCount else 0f
                featureIndex++
            }
        }
        
        // Normalize the features
        return normalizeEmbedding(features)
    }
    
    private fun normalizeEmbedding(embedding: FloatArray): FloatArray {
        val norm = sqrt(embedding.map { it * it }.sum())
        return if (norm > 0) {
            embedding.map { it / norm }.toFloatArray()
        } else {
            embedding
        }
    }
    
    /**
     * Calculate similarity between two face embeddings
     */
    fun calculateSimilarity(embedding1: FloatArray, embedding2: FloatArray): Float {
        if (embedding1.size != embedding2.size) return 0f
        
        var dotProduct = 0f
        var norm1 = 0f
        var norm2 = 0f
        
        for (i in embedding1.indices) {
            dotProduct += embedding1[i] * embedding2[i]
            norm1 += embedding1[i] * embedding1[i]
            norm2 += embedding2[i] * embedding2[i]
        }
        
        return if (norm1 > 0 && norm2 > 0) {
            dotProduct / (sqrt(norm1) * sqrt(norm2))
        } else {
            0f
        }
    }
    
    /**
     * Verify if captured face matches stored embeddings
     */
    fun verifyFace(capturedEmbedding: FloatArray, storedEmbeddings: List<FloatArray>): Pair<Boolean, Float> {
        if (storedEmbeddings.isEmpty()) {
            return Pair(false, 0f)
        }
        
        var maxSimilarity = 0f
        for (storedEmbedding in storedEmbeddings) {
            val similarity = calculateSimilarity(capturedEmbedding, storedEmbedding)
            maxSimilarity = max(maxSimilarity, similarity)
        }
        
        val isMatch = maxSimilarity >= FACE_MATCH_THRESHOLD
        Log.d(TAG, "Face verification - Similarity: $maxSimilarity, Match: $isMatch")
        
        return Pair(isMatch, maxSimilarity)
    }
    
    /**
     * Simple liveness detection
     */
    fun detectLiveness(bitmap: Bitmap): Boolean {
        return try {
            // Basic liveness checks
            val brightness = calculateAverageBrightness(bitmap)
            val contrast = calculateContrast(bitmap)
            
            // Face should have reasonable brightness and contrast
            val isLive = brightness > 30 && brightness < 220 && contrast > 20
            Log.d(TAG, "Liveness detection - Brightness: $brightness, Contrast: $contrast, Live: $isLive")
            
            isLive
        } catch (e: Exception) {
            Log.e(TAG, "Liveness detection error: ${e.message}")
            false
        }
    }
    
    /**
     * Extract face embedding from bitmap (alias for extractEmbedding)
     */
    fun extractFaceEmbedding(bitmap: Bitmap): FloatArray? {
        return extractEmbedding(bitmap)
    }
    
    /**
     * Compare captured face embedding with stored face embeddings
     */
    fun compareFaceEmbeddings(capturedEmbedding: FloatArray, storedEmbeddingsJson: String?): Float {
        return try {
            if (storedEmbeddingsJson.isNullOrEmpty()) {
                Log.w(TAG, "No stored embeddings available")
                return 0f
            }
            
            // Parse stored embeddings (assuming JSON format)
            // For demo purposes, we'll simulate stored embeddings
            val storedEmbeddings = parseStoredEmbeddings(storedEmbeddingsJson)
            
            if (storedEmbeddings.isEmpty()) {
                Log.w(TAG, "No valid stored embeddings found")
                return 0f
            }
            
            // Find best match among stored embeddings
            var maxSimilarity = 0f
            for (storedEmbedding in storedEmbeddings) {
                val similarity = calculateSimilarity(capturedEmbedding, storedEmbedding)
                maxSimilarity = max(maxSimilarity, similarity)
            }
            
            Log.d(TAG, "Face comparison - Max similarity: $maxSimilarity")
            maxSimilarity
            
        } catch (e: Exception) {
            Log.e(TAG, "Face comparison error: ${e.message}")
            0f
        }
    }
    
    /**
     * Parse stored embeddings from JSON string
     * In production, this would parse actual JSON data
     */
    private fun parseStoredEmbeddings(embeddingsJson: String): List<FloatArray> {
        return try {
            // For demo purposes, create sample embeddings
            // In production, parse actual JSON data from database
            val embeddings = mutableListOf<FloatArray>()
            
            // Simulate 5 stored embeddings (from 5-image enrollment)
            for (i in 0 until 5) {
                val embedding = FloatArray(embeddingSize) { 
                    // Generate sample embedding values
                    (kotlin.random.Random.nextFloat() - 0.5f) * 2f
                }
                embeddings.add(normalizeEmbedding(embedding))
            }
            
            embeddings
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing stored embeddings: ${e.message}")
            emptyList()
        }
    }
    
    fun close() {
        faceDetectionInterpreter?.close()
        faceRecognitionInterpreter?.close()
    }
}