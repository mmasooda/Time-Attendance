package com.geoattendance.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.annotations.SerializedName

@Entity(tableName = "attendance_records")
data class AttendanceRecord(
    @PrimaryKey
    val id: String,
    @SerializedName("employee_id")
    @ColumnInfo(name = "employee_id")
    val employeeId: String,
    @SerializedName("project_id")
    @ColumnInfo(name = "project_id")
    val projectId: String?,
    @SerializedName("office_id")
    @ColumnInfo(name = "office_id")
    val officeId: String?,
    @SerializedName("timestamp_in")
    @ColumnInfo(name = "timestamp_in")
    val timestampIn: String,
    @SerializedName("timestamp_out")
    @ColumnInfo(name = "timestamp_out")
    val timestampOut: String?,
    @SerializedName("location_in")
    @ColumnInfo(name = "location_in")
    val locationIn: String, // JSON string of location
    @SerializedName("location_out")
    @ColumnInfo(name = "location_out")
    val locationOut: String?,
    @SerializedName("verification_method")
    @ColumnInfo(name = "verification_method")
    val verificationMethod: String,
    @SerializedName("verified_by")
    @ColumnInfo(name = "verified_by")
    val verifiedBy: String?,
    val status: String,
    @SerializedName("face_confidence")
    @ColumnInfo(name = "face_confidence")
    val faceConfidence: Float?,
    val notes: String?,
    @SerializedName("created_at")
    @ColumnInfo(name = "created_at")
    val createdAt: String,
    val synced: Boolean = false // For offline support
)

data class Location(
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float
)

data class CheckInRequest(
    @SerializedName("employee_id")
    val employeeId: String,
    @SerializedName("project_id")
    val projectId: String?,
    @SerializedName("office_id")
    val officeId: String?,
    val location: Location,
    @SerializedName("face_embedding")
    val faceEmbedding: FloatArray?,
    @SerializedName("verification_method")
    val verificationMethod: String
)

data class CheckOutRequest(
    @SerializedName("attendance_id")
    val attendanceId: String,
    val location: Location
)

data class GeofenceValidationRequest(
    val latitude: Double,
    val longitude: Double,
    @SerializedName("project_id")
    val projectId: String?,
    @SerializedName("office_id")
    val officeId: String?
)

data class GeofenceValidationResponse(
    @SerializedName("is_valid")
    val isValid: Boolean,
    val distance: Float?,
    val message: String?
)