package edu.bracu.cse489.smartlandmarks.shared

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class LandmarkDto(
    val id: Int? = null,
    val title: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val image: String? = null,
    @SerialName("is_active") val isActive: Int? = null,
    @SerialName("visit_count") val visitCount: Int? = null,
    @SerialName("avg_distance") val avgDistance: Double? = null,
    val score: Double? = null,
)

@Serializable
data class VisitRequest(
    @SerialName("landmark_id") val landmarkId: Int,
    @SerialName("user_lat") val userLat: Double,
    @SerialName("user_lon") val userLon: Double,
)

@Serializable
data class VisitJobDto(
    @SerialName("job_id") val jobId: Int,
    val status: String,
    val distance: Double? = null,
    val error: String? = null,
)

@Serializable
data class CreateLandmarkResponse(
    val id: String,
)

@Serializable
data class StatusResponse(
    val status: String,
)

@Serializable
data class ErrorResponse(
    val error: String,
)

data class UploadImage(
    val bytes: ByteArray,
    val fileName: String,
    val mimeType: String,
)
