package com.geoattendance.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.google.gson.annotations.SerializedName

@Entity(tableName = "face_data")
data class FaceData(
    @PrimaryKey
    val id: String,
    @ColumnInfo(name = "user_id")
    val userId: String,
    @ColumnInfo(name = "embedding_data")
    val embeddingData: String, // JSON string of FloatArray
    @ColumnInfo(name = "pose_type")
    val poseType: String, // "front", "left", "right", "up", "down"
    @ColumnInfo(name = "confidence_score")
    val confidenceScore: Float,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "is_primary")
    val isPrimary: Boolean = false // Mark the best quality embedding
)

data class FaceEnrollmentData(
    val userId: String,
    val embeddings: List<FloatArray>,
    val poseTypes: List<String>,
    val confidenceScores: List<Float>,
    val enrollmentComplete: Boolean = false
)

data class FaceVerificationResult(
    val isMatch: Boolean,
    val confidence: Float,
    val matchedFaceId: String?,
    val verificationTime: Long = System.currentTimeMillis()
)