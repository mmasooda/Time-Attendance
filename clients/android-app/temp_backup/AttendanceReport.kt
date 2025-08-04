package com.geoattendance.data.model

data class AttendanceReport(
    val id: String,
    val employeeId: String,
    val employeeCode: String,
    val employeeName: String,
    val date: String,
    val checkInTime: String?,
    val checkOutTime: String?,
    val duration: String?,
    val status: String,
    val location: String?,
    val faceVerified: Boolean,
    val geofenceValid: Boolean,
    val createdAt: String
) 