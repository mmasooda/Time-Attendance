package com.geoattendance.repository

import android.content.Context
import android.util.Log
import com.geoattendance.network.ApiService
import com.geoattendance.network.RetrofitClient
import com.geoattendance.data.model.FaceVerificationResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File

class FaceRepository(private val apiService: ApiService) {
    
    companion object {
        private const val TAG = "FaceRepository"
    }
    
    /**
     * Verify face using the face service
     */
    suspend fun verifyFace(imageFile: File, knownEmbeddings: String): Result<Float> {
        return try {
            withContext(Dispatchers.IO) {
                Log.d(TAG, "Starting face verification")
                
                val requestBody = imageFile.asRequestBody("image/*".toMediaTypeOrNull())
                val imagePart = MultipartBody.Part.createFormData("file", imageFile.name, requestBody)
                
                val embeddingsBody = okhttp3.RequestBody.create("text/plain".toMediaTypeOrNull(), knownEmbeddings)
                
                val response = apiService.verifyFace("Bearer token", imagePart, embeddingsBody)
                
                if (response.isSuccessful) {
                    val verificationResult = response.body()
                    if (verificationResult != null && verificationResult.success) {
                        val confidence = verificationResult.data?.verificationResult?.confidence ?: 0.0
                        val similarity = (confidence * 100).toFloat()
                        Log.d(TAG, "Face verification successful. Similarity: $similarity")
                        Result.success(similarity)
                    } else {
                        Log.e(TAG, "Face verification failed: ${verificationResult?.message}")
                        Result.failure(Exception(verificationResult?.message ?: "Verification failed"))
                    }
                } else {
                    Log.e(TAG, "Face verification API error: ${response.code()}")
                    Result.failure(Exception("API error: ${response.code()}"))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error during face verification: ${e.message}")
            Result.failure(e)
        }
    }
    

} 