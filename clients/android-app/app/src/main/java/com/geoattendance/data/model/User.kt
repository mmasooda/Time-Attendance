package com.geoattendance.data.model

import com.google.gson.annotations.SerializedName

data class User(
    @SerializedName("id")
    val id: String,
    
    @SerializedName("email")
    val email: String,
    
    @SerializedName("password")
    val password: String,
    
    @SerializedName("role")
    val role: String,
    
    @SerializedName("first_name")
    val firstName: String,
    
    @SerializedName("last_name")
    val lastName: String,
    
    @SerializedName("phone")
    val phone: String?,
    
    @SerializedName("employee_code")
    val employeeCode: String?,
    
    @SerializedName("department")
    val department: String?,
    
    @SerializedName("position")
    val position: String?,
    
    @SerializedName("status")
    val status: String,
    
    @SerializedName("two_factor_enabled")
    val twoFactorEnabled: Boolean = false,
    
    @SerializedName("face_enrolled")
    val faceEnrolled: Boolean = false,
    
    @SerializedName("created_at")
    val createdAt: String,
    
    @SerializedName("updated_at")
    val updatedAt: String
) 