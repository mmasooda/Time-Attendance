package com.geoattendance.network

import com.geoattendance.data.model.*
import retrofit2.Response
import retrofit2.http.*

interface ApiService {
    
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<ApiResponse<LoginResponse>>
    
    @POST("auth/login/employee")
    suspend fun loginEnrolledEmployee(@Body request: LoginRequest): Response<ApiResponse<LoginResponse>>
    
    @POST("auth/refresh")
    suspend fun refreshToken(@Header("Authorization") token: String): Response<ApiResponse<LoginResponse>>
    
    @GET("auth/me")
    suspend fun getCurrentUser(@Header("Authorization") token: String): Response<ApiResponse<Employee>>
    
    @POST("auth/logout")
    suspend fun logout(@Header("Authorization") token: String): Response<ApiResponse<Any>>
    
    @GET("employees")
    suspend fun getEmployees(@Header("Authorization") token: String): Response<ApiResponse<List<Employee>>>
    
    @GET("api/employees/enrolled")
    suspend fun getEnrolledEmployees(@Header("Authorization") token: String): Response<ApiResponse<List<Employee>>>
    
    @GET("employees/{id}")
    suspend fun getEmployee(
        @Header("Authorization") token: String,
        @Path("id") id: String
    ): Response<ApiResponse<Employee>>
    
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
        @Query("employee_id") employeeId: String? = null,
        @Query("start_date") startDate: String? = null,
        @Query("end_date") endDate: String? = null
    ): Response<ApiResponse<List<AttendanceRecord>>>
    
    @POST("geofences/validate")
    suspend fun validateGeofence(
        @Header("Authorization") token: String,
        @Body request: GeofenceValidationRequest
    ): Response<ApiResponse<GeofenceValidationResponse>>
    
    @POST("face/verify")
    suspend fun verifyFace(
        @Header("Authorization") token: String,
        @Body request: Map<String, Any>
    ): Response<ApiResponse<Map<String, Any>>>
    
    @POST("api/employees/enroll")
    suspend fun enrollEmployee(@Body request: com.geoattendance.data.repository.EnrollmentRequest): Response<ApiResponse<com.geoattendance.data.repository.EnrollmentResponse>>
}