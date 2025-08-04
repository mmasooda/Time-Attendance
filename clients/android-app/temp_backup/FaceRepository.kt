package com.geoattendance.data.repository

import android.content.Context
import android.util.Log
import com.geoattendance.data.local.FaceDataDao
import com.geoattendance.data.model.FaceData
import com.geoattendance.data.model.FaceEnrollmentData
import com.geoattendance.data.model.FaceVerificationResult
import com.geoattendance.utils.FaceRecognitionHelper
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.flow.Flow
import java.util.*

class FaceRepository(
    private val faceDataDao: FaceDataDao,
    private val context: Context
) {
    private val gson = Gson()
    private val faceRecognitionHelper = FaceRecognitionHelper(context)
    
    companion object {
        private const val TAG = "FaceRepository"
        private const val MIN_ENROLLMENT_IMAGES = 3
        private const val MAX_ENROLLMENT_IMAGES = 5
    }
    
    /**
     * Save face enrollment data for a user
     */
    suspend fun saveFaceEnrollmentData(enrollmentData: FaceEnrollmentData): Result<Boolean> {
        return try {
            Log.d(TAG, "Saving face enrollment data for user: ${enrollmentData.userId}")
            
            // Clear existing face data for user
            faceDataDao.deleteAllFaceDataForUser(enrollmentData.userId)
            
            val faceDataList = mutableListOf<FaceData>()
            val poseTypes = listOf("front", "left", "right", "up", "down")
            
            enrollmentData.embeddings.forEachIndexed { index, embedding ->
                val embeddingJson = gson.toJson(embedding.toList())
                val poseType = if (index < poseTypes.size) poseTypes[index] else "extra_${index}"
                val confidence = if (index < enrollmentData.confidenceScores.size) 
                    enrollmentData.confidenceScores[index] else 0.8f
                
                val faceData = FaceData(
                    id = UUID.randomUUID().toString(),
                    userId = enrollmentData.userId,
                    embeddingData = embeddingJson,
                    poseType = poseType,
                    confidenceScore = confidence,
                    createdAt = System.currentTimeMillis(),
                    isPrimary = index == 0 // First image is primary
                )
                
                faceDataList.add(faceData)
            }
            
            // Save all face data
            faceDataDao.insertMultipleFaceData(faceDataList)
            
            Log.d(TAG, "Successfully saved ${faceDataList.size} face embeddings for user: ${enrollmentData.userId}")
            Result.success(true)
            
        } catch (e: Exception) {
            Log.e(TAG, "Error saving face enrollment data: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * Get stored face embeddings for a user
     */
    suspend fun getUserFaceEmbeddings(userId: String): List<FloatArray> {
        return try {
            val faceDataList = faceDataDao.getFaceDataByUserId(userId)
            val embeddings = mutableListOf<FloatArray>()
            
            faceDataList.forEach { faceData ->
                try {
                    val embeddingList: List<Float> = gson.fromJson(
                        faceData.embeddingData,
                        object : TypeToken<List<Float>>() {}.type
                    )
                    embeddings.add(embeddingList.toFloatArray())
                } catch (e: Exception) {
                    Log.w(TAG, "Error parsing embedding for face data: ${faceData.id}")
                }
            }
            
            Log.d(TAG, "Retrieved ${embeddings.size} face embeddings for user: $userId")
            embeddings
            
        } catch (e: Exception) {
            Log.e(TAG, "Error retrieving face embeddings: ${e.message}")
            emptyList()
        }
    }
    
    /**
     * Check if user has completed face enrollment
     */
    suspend fun isUserEnrolled(userId: String): Boolean {
        return try {
            val count = faceDataDao.getFaceDataCountForUser(userId)
            val isEnrolled = count >= MIN_ENROLLMENT_IMAGES
            Log.d(TAG, "User $userId enrollment status: $isEnrolled (${count} images)")
            isEnrolled
        } catch (e: Exception) {
            Log.e(TAG, "Error checking enrollment status: ${e.message}")
            false
        }
    }
    
    /**
     * Verify face against stored user data
     */
    suspend fun verifyFace(userId: String, capturedEmbedding: FloatArray): FaceVerificationResult {
        return try {
            Log.d(TAG, "Verifying face for user: $userId")
            
            val storedEmbeddings = getUserFaceEmbeddings(userId)
            
            if (storedEmbeddings.isEmpty()) {
                Log.w(TAG, "No stored embeddings found for user: $userId")
                return FaceVerificationResult(
                    isMatch = false,
                    confidence = 0f,
                    matchedFaceId = null
                )
            }
            
            val (isMatch, confidence) = faceRecognitionHelper.verifyFace(capturedEmbedding, storedEmbeddings)
            
            val result = FaceVerificationResult(
                isMatch = isMatch,
                confidence = confidence,
                matchedFaceId = if (isMatch) userId else null
            )
            
            Log.d(TAG, "Face verification result - Match: $isMatch, Confidence: $confidence")
            result
            
        } catch (e: Exception) {
            Log.e(TAG, "Error during face verification: ${e.message}")
            FaceVerificationResult(
                isMatch = false,
                confidence = 0f,
                matchedFaceId = null
            )
        }
    }
    
    /**
     * Get face data flow for a user (for UI updates)
     */
    fun getUserFaceDataFlow(userId: String): Flow<List<FaceData>> {
        return faceDataDao.getFaceDataByUserIdFlow(userId)
    }
    
    /**
     * Delete all face data for a user
     */
    suspend fun deleteUserFaceData(userId: String): Result<Boolean> {
        return try {
            faceDataDao.deleteAllFaceDataForUser(userId)
            Log.d(TAG, "Deleted all face data for user: $userId")
            Result.success(true)
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting face data: ${e.message}")
            Result.failure(e)
        }
    }
    
    /**
     * Get enrollment progress for a user
     */
    suspend fun getEnrollmentProgress(userId: String): Pair<Int, Int> {
        return try {
            val currentCount = faceDataDao.getFaceDataCountForUser(userId)
            Pair(currentCount, MAX_ENROLLMENT_IMAGES)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting enrollment progress: ${e.message}")
            Pair(0, MAX_ENROLLMENT_IMAGES)
        }
    }
    
    fun close() {
        faceRecognitionHelper.close()
    }
}