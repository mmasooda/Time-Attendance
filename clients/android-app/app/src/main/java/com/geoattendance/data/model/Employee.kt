package com.geoattendance.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.annotations.SerializedName

@Entity(tableName = "employees")
data class Employee(
    @PrimaryKey
    val id: String,
    @SerializedName("employee_code")
    @ColumnInfo(name = "employee_code")
    val employeeCode: String,
    @SerializedName("first_name")
    @ColumnInfo(name = "first_name")
    val firstName: String,
    @SerializedName("last_name")
    @ColumnInfo(name = "last_name")
    val lastName: String,
    val email: String?,
    val phone: String?,
    val status: String,
    @SerializedName("profile_picture")
    @ColumnInfo(name = "profile_picture")
    val profilePicture: String?,
    @SerializedName("face_embeddings")
    @ColumnInfo(name = "face_embeddings")
    val faceEmbeddings: String?, // JSON string of embeddings
    @SerializedName("manager_id")
    @ColumnInfo(name = "manager_id")
    val managerId: String?,
    @SerializedName("created_at")
    @ColumnInfo(name = "created_at")
    val createdAt: String,
    @SerializedName("updated_at")
    @ColumnInfo(name = "updated_at")
    val updatedAt: String
) {
    val fullName: String
        get() = "$firstName $lastName"
}

data class LoginRequest(
    val email: String,
    val password: String
)

data class LoginResponse(
    @SerializedName("accessToken")
    val token: String,
    @SerializedName("refreshToken")
    val refreshToken: String,
    val user: ApiUser
)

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
    val faceEnrolled: Boolean
)

data class ApiResponse<T>(
    val success: Boolean,
    val data: T?,
    val message: String?
)