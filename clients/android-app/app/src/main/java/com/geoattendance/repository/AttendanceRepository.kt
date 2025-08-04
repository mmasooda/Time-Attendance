package com.geoattendance.repository

import android.content.Context
import com.geoattendance.data.model.AttendanceRecord
import com.geoattendance.data.model.ApiResponse
import com.geoattendance.network.CheckInRequest
import com.geoattendance.network.CheckOutRequest
import com.geoattendance.network.Location
import com.geoattendance.network.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AttendanceRepository(private val context: Context) {
    
    private val authRepository = AuthRepository(context)
    private val apiService = RetrofitClient.create()
    
    suspend fun getAttendanceRecords(date: String? = null, employeeId: String? = null): Result<List<AttendanceRecord>> {
        return withContext(Dispatchers.IO) {
            try {
                val token = authRepository.getAccessToken()
                if (token == null) {
                    return@withContext Result.failure(Exception("Not authenticated"))
                }
                
                val response = apiService.getAttendanceRecords("Bearer $token", date, employeeId)
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            Result.success(apiResponse.data)
                        } else {
                            Result.failure(Exception(apiResponse.message ?: "Failed to fetch attendance"))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    Result.failure(Exception("Failed to fetch attendance: ${response.code()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
    
    suspend fun checkIn(
        employeeId: String,
        projectId: String? = null,
        officeId: String? = null,
        latitude: Double,
        longitude: Double,
        address: String? = null,
        verificationMethod: String,
        faceEmbedding: FloatArray? = null
    ): Result<AttendanceRecord> {
        return withContext(Dispatchers.IO) {
            try {
                val token = authRepository.getAccessToken()
                if (token == null) {
                    return@withContext Result.failure(Exception("Not authenticated"))
                }
                
                val location = Location(latitude, longitude, address)
                val checkInRequest = CheckInRequest(
                    employeeId = employeeId,
                    projectId = projectId,
                    officeId = officeId,
                    location = location,
                    faceEmbedding = faceEmbedding,
                    verificationMethod = verificationMethod
                )
                
                val response = apiService.checkIn("Bearer $token", checkInRequest)
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            Result.success(apiResponse.data)
                        } else {
                            Result.failure(Exception(apiResponse.message ?: "Check-in failed"))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    Result.failure(Exception("Check-in failed: ${response.code()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
    
    suspend fun checkOut(
        attendanceId: String,
        latitude: Double,
        longitude: Double,
        address: String? = null
    ): Result<AttendanceRecord> {
        return withContext(Dispatchers.IO) {
            try {
                val token = authRepository.getAccessToken()
                if (token == null) {
                    return@withContext Result.failure(Exception("Not authenticated"))
                }
                
                val location = Location(latitude, longitude, address)
                val checkOutRequest = CheckOutRequest(
                    attendanceId = attendanceId,
                    location = location
                )
                
                val response = apiService.checkOut("Bearer $token", checkOutRequest)
                
                if (response.isSuccessful) {
                    response.body()?.let { apiResponse ->
                        if (apiResponse.success && apiResponse.data != null) {
                            Result.success(apiResponse.data)
                        } else {
                            Result.failure(Exception(apiResponse.message ?: "Check-out failed"))
                        }
                    } ?: Result.failure(Exception("Empty response"))
                } else {
                    Result.failure(Exception("Check-out failed: ${response.code()}"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }
} 