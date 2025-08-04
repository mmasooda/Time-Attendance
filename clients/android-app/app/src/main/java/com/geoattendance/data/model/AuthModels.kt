package com.geoattendance.data.model

import com.google.gson.annotations.SerializedName

data class LoginRequest(
    val email: String,
    val password: String
)

data class LoginResponse(
    @SerializedName("accessToken")
    val accessToken: String,
    @SerializedName("refreshToken")
    val refreshToken: String,
    val user: ApiUser
) {
    // Provide token property for backward compatibility
    val token: String get() = accessToken
}

data class ApiUser(
    val id: String,
    val email: String,
    val role: String,
    @SerializedName("firstName")
    val firstName: String,
    @SerializedName("lastName")
    val lastName: String,
    val status: String,
    @SerializedName("faceEnrolled")
    val faceEnrolled: Boolean,
    @SerializedName("twoFactorEnabled")
    val twoFactorEnabled: Boolean = false,
    val latitude: Double?,
    val longitude: Double?,
    @SerializedName("faceEmbeddings")
    val faceEmbeddings: List<Float>? // Array of face embeddings
)

data class ApiResponse<T>(
    val success: Boolean,
    val data: T?,
    val message: String?
) 