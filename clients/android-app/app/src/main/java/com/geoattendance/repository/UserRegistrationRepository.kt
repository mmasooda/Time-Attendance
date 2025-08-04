package com.geoattendance.repository

import android.content.Context
import com.geoattendance.data.model.ApiUser
import com.geoattendance.network.ApiService
import com.geoattendance.network.RetrofitClient
import com.geoattendance.network.UserRegistrationRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UserRegistrationRepository(private val context: Context) {
    private val apiService = RetrofitClient.create()
    
    suspend fun registerUser(
        firstName: String,
        lastName: String,
        email: String,
        phone: String,
        employeeCode: String,
        password: String,
        role: String,
        attachmentType: String,
        faceEmbeddings: String? = null,
        latitude: String? = null,
        longitude: String? = null
    ): Result<ApiUser> = withContext(Dispatchers.IO) {
        try {
            // Debug log for request data
            android.util.Log.d("UserRegistrationRepository", "Request data:")
            android.util.Log.d("UserRegistrationRepository", "Email: $email")
            android.util.Log.d("UserRegistrationRepository", "Latitude: '$latitude'")
            android.util.Log.d("UserRegistrationRepository", "Longitude: '$longitude'")
            
            val request = UserRegistrationRequest(
                firstName = firstName,
                lastName = lastName,
                email = email,
                phone = phone,
                employeeCode = employeeCode,
                password = password,
                role = role,
                attachmentType = attachmentType,
                faceEmbeddings = faceEmbeddings,
                latitude = latitude,
                longitude = longitude
            )
            
            val response = apiService.registerUser(request)
            
            if (response.isSuccessful) {
                val apiResponse = response.body()
                if (apiResponse?.success == true && apiResponse.data != null) {
                    Result.success(apiResponse.data)
                } else {
                    Result.failure(Exception(apiResponse?.message ?: "Registration failed"))
                }
            } else {
                Result.failure(Exception("Registration failed: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
} 