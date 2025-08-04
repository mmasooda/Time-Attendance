package com.geoattendance.data.model

import com.google.gson.annotations.SerializedName

data class AttendanceRecord(
    @SerializedName("id")
    val id: Int,
    
    @SerializedName("employee_id")
    val employeeId: Int,
    
    @SerializedName("employee_code")
    val employeeCode: String,
    
    @SerializedName("employee_name")
    val employeeName: String,
    
    @SerializedName("check_in_time")
    val checkInTime: String,
    
    @SerializedName("check_out_time")
    val checkOutTime: String?,
    
    @SerializedName("location")
    val location: String,
    
    @SerializedName("status")
    val status: String,
    
    @SerializedName("verification_method")
    val verificationMethod: String,
    
    @SerializedName("face_confidence")
    val faceConfidence: Double?,
    
    @SerializedName("latitude")
    val latitude: Double?,
    
    @SerializedName("longitude")
    val longitude: Double?,
    
    @SerializedName("date")
    val date: String,
    
    @SerializedName("created_at")
    val createdAt: String
)

data class AttendanceStats(
    @SerializedName("total_employees")
    val totalEmployees: Int,
    
    @SerializedName("checked_in")
    val checkedIn: Int,
    
    @SerializedName("checked_out")
    val checkedOut: Int,
    
    @SerializedName("on_time")
    val onTime: Int,
    
    @SerializedName("late")
    val late: Int
)

data class AttendanceListResponse(
    val success: Boolean,
    val message: String,
    val records: List<AttendanceRecord>,
    val stats: AttendanceStats
) 