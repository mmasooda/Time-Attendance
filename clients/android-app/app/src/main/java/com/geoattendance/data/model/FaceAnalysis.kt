package com.geoattendance.data.model

import com.google.gson.annotations.SerializedName

data class FaceAnalysisResponse(
    @SerializedName("faces_detected")
    val facesDetected: Int,
    @SerializedName("embeddings_count")
    val embeddingsCount: Int,
    @SerializedName("faces")
    val faces: List<DetectedFace>,
    @SerializedName("embeddings")
    val embeddings: List<List<Float>>,
    @SerializedName("analysis_summary")
    val analysisSummary: AnalysisSummary,
    @SerializedName("embedding_preview")
    val embeddingPreview: EmbeddingPreview?
)

data class DetectedFace(
    @SerializedName("face_id")
    val faceId: Int,
    @SerializedName("location")
    val location: FaceLocation,
    @SerializedName("confidence")
    val confidence: Double,
    @SerializedName("face_size")
    val faceSize: Int,
    @SerializedName("face_ratio")
    val faceRatio: Double
)

data class FaceLocation(
    @SerializedName("top")
    val top: Int,
    @SerializedName("right")
    val right: Int,
    @SerializedName("bottom")
    val bottom: Int,
    @SerializedName("left")
    val left: Int
)

data class AnalysisSummary(
    @SerializedName("total_faces")
    val totalFaces: Int,
    @SerializedName("total_embeddings")
    val totalEmbeddings: Int,
    @SerializedName("face_detection_success")
    val faceDetectionSuccess: Boolean,
    @SerializedName("embedding_extraction_success")
    val embeddingExtractionSuccess: Boolean
)

data class EmbeddingPreview(
    @SerializedName("first_10_values")
    val first10Values: List<Float>,
    @SerializedName("total_values")
    val totalValues: Int,
    @SerializedName("embedding_stats")
    val embeddingStats: EmbeddingStats
)

data class EmbeddingStats(
    @SerializedName("min_value")
    val minValue: Float,
    @SerializedName("max_value")
    val maxValue: Float,
    @SerializedName("mean_value")
    val meanValue: Float
)

data class FaceVerificationResponse(
    @SerializedName("verification_result")
    val verificationResult: VerificationResult,
    @SerializedName("threshold")
    val threshold: Double,
    @SerializedName("timestamp")
    val timestamp: String
)

data class VerificationResult(
    @SerializedName("match")
    val match: Boolean,
    @SerializedName("confidence")
    val confidence: Double,
    @SerializedName("distance")
    val distance: Double,
    @SerializedName("best_match_index")
    val bestMatchIndex: Int
) 