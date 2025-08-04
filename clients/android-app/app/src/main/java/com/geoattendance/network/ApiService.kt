package com.geoattendance.network

import com.geoattendance.data.model.*
import retrofit2.Response
import retrofit2.http.*
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Multipart

interface ApiService {
    
    // Authentication
    @POST("auth/login")
    suspend fun login(@Body loginRequest: LoginRequest): Response<ApiResponse<LoginResponse>>
    
    @POST("auth/refresh")
    suspend fun refreshToken(@Body refreshToken: String): Response<ApiResponse<LoginResponse>>
    
    @POST("auth/2fa/verify")
    suspend fun verify2FA(@Header("Authorization") token: String, @Body twoFactorRequest: TwoFactorRequest): Response<ApiResponse<LoginResponse>>
    
    @GET("auth/me")
    suspend fun getCurrentUser(@Header("Authorization") token: String): Response<ApiResponse<ApiUser>>
    
    @POST("auth/logout")
    suspend fun logout(@Header("Authorization") token: String): Response<ApiResponse<Any>>
    
    @POST("auth/register")
    suspend fun registerUser(@Body registrationRequest: UserRegistrationRequest): Response<ApiResponse<ApiUser>>
    
    // Employee endpoints - corrected
    @GET("api/employees")
    suspend fun getEmployees(@Header("Authorization") token: String): Response<ApiResponse<EmployeesResponse>>
    
    @GET("api/employees/enrolled")
    suspend fun getEnrolledEmployees(@Header("Authorization") token: String): Response<ApiResponse<EmployeesResponse>>
    
    @GET("api/employees/{id}")
    suspend fun getEmployee(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): Response<ApiResponse<ApiEmployee>>
    
    @POST("api/employees/enroll")
    suspend fun createEmployee(@Header("Authorization") token: String, @Body employee: ApiEmployee): Response<ApiResponse<EmployeesResponse>>
    
    @PATCH("api/employees/{id}")
    suspend fun updateEmployee(@Header("Authorization") token: String, @Path("id") id: String, @Body employee: ApiEmployee): Response<ApiResponse<EmployeesResponse>>
    
    @DELETE("api/employees/{id}")
    suspend fun deleteEmployee(@Header("Authorization") token: String, @Path("id") id: String): Response<ApiResponse<EmployeesResponse>>
    
    // Attendance endpoints - need to be implemented in backend
    @POST("attendance/checkin")
    suspend fun checkIn(
        @Header("Authorization") token: String,
        @Body request: CheckInRequest
    ): Response<ApiResponse<AttendanceRecord>>
    
    @POST("attendance/checkout")
    suspend fun checkOut(
        @Header("Authorization") token: String,
        @Body request: CheckOutRequest
    ): Response<ApiResponse<AttendanceRecord>>
    
    @GET("attendance/records")
    suspend fun getAttendanceRecords(
        @Header("Authorization") token: String,
        @Query("date") date: String? = null,
        @Query("employee_id") employeeId: String? = null
    ): Response<ApiResponse<List<AttendanceRecord>>>
    
    // Geofences - These endpoints need to be implemented in backend
    @GET("geofences")
    suspend fun getGeofences(@Header("Authorization") token: String): Response<ApiResponse<List<Geofence>>>
    
    @POST("geofences")
    suspend fun createGeofence(@Header("Authorization") token: String, @Body geofence: Geofence): Response<ApiResponse<List<Geofence>>>
    
    @PUT("geofences/{id}")
    suspend fun updateGeofence(@Header("Authorization") token: String, @Path("id") id: Int, @Body geofence: Geofence): Response<ApiResponse<List<Geofence>>>
    
    @DELETE("geofences/{id}")
    suspend fun deleteGeofence(@Header("Authorization") token: String, @Path("id") id: Int): Response<ApiResponse<List<Geofence>>>
    
    // Reports - These endpoints need to be implemented in backend
    @GET("reports/attendance")
    suspend fun getAttendanceReport(
        @Header("Authorization") token: String,
        @Query("start_date") startDate: String,
        @Query("end_date") endDate: String,
        @Query("employee_id") employeeId: String? = null
    ): Response<ApiResponse<Map<String, Any>>>
    
    @GET("reports/punctuality")
    suspend fun getPunctualityReport(
        @Header("Authorization") token: String,
        @Query("date") date: String
    ): Response<ApiResponse<Map<String, Any>>>
    
    // Face Recognition endpoints
    @Multipart
    @POST("face/analyze")
    suspend fun analyzeFace(
        @Header("Authorization") token: String,
        @Part file: MultipartBody.Part
    ): Response<ApiResponse<FaceAnalysisResponse>>
    
    @Multipart
    @POST("face/verify")
    suspend fun verifyFace(
        @Header("Authorization") token: String,
        @Part file: MultipartBody.Part,
        @Part("known_embeddings") knownEmbeddings: RequestBody
    ): Response<ApiResponse<FaceVerificationResponse>>
    
    // Location Analysis endpoints
    @GET("auth/me")
    suspend fun getUserLocation(@Header("Authorization") token: String): Response<ApiResponse<UserLocationResponse>>
}

data class CheckInRequest(
    val employeeId: String,
    val projectId: String?,
    val officeId: String?,
    val location: Location,
    val faceEmbedding: FloatArray?,
    val verificationMethod: String
)

data class UserRegistrationRequest(
    val firstName: String,
    val lastName: String,
    val email: String,
    val phone: String,
    val employeeCode: String,
    val password: String,
    val role: String,
    val attachmentType: String,
    val faceEmbeddings: String? = null,
    val latitude: String? = null,
    val longitude: String? = null
)

data class CheckOutRequest(
    val attendanceId: String,
    val location: Location
)

data class Location(
    val latitude: Double,
    val longitude: Double,
    val address: String?
)

data class Geofence(
    val id: Int? = null,
    val name: String,
    val description: String,
    val type: String,
    val radius: Int,
    val latitude: Double,
    val longitude: Double,
    val status: String
)

data class UserLocationResponse(
    val id: String,
    val email: String,
    val firstName: String,
    val lastName: String,
    val employeeCode: String,
    val latitude: String?,
    val longitude: String?,
    val faceEnrolled: Boolean,
    val status: String
) 