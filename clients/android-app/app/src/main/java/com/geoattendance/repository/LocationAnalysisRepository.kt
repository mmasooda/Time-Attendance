package com.geoattendance.repository

import com.geoattendance.network.ApiService
import com.geoattendance.network.UserLocationResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocationAnalysisRepository(private val apiService: ApiService) {
    
    suspend fun getUserStoredLocation(authToken: String): Result<UserLocationResponse> = withContext(Dispatchers.IO) {
        try {
            val response = apiService.getUserLocation("Bearer $authToken")
            if (response.isSuccessful && response.body()?.success == true) {
                Result.success(response.body()?.data!!)
            } else {
                Result.failure(Exception("Failed to fetch user location: ${response.message()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
} 