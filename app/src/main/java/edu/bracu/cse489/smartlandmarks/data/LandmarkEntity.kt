package edu.bracu.cse489.smartlandmarks.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import edu.bracu.cse489.smartlandmarks.shared.LandmarkDto

@Entity(tableName = "landmarks")
data class LandmarkEntity(
    @PrimaryKey val id: Int,
    val title: String,
    val lat: Double,
    val lon: Double,
    val image: String?,
    val isActive: Boolean,
    val visitCount: Int,
    val avgDistance: Double?,
    val score: Double,
    val updatedAt: Long,
)

fun LandmarkDto.toEntityOrNull(
    now: Long = System.currentTimeMillis()
): LandmarkEntity? {

    val safeId = id ?: return null

    val safeTitle = title
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?: return null

    val safeLat = lat
        ?.takeIf { it.isFinite() && it in -90.0..90.0 }
        ?: return null

    val safeLon = lon
        ?.takeIf { it.isFinite() && it in -180.0..180.0 }
        ?: return null

    return LandmarkEntity(
        id = safeId,
        title = safeTitle,
        lat = safeLat,
        lon = safeLon,
        image = image,
        isActive = (isActive ?: 1) != 0,
        visitCount = visitCount ?: 0,
        avgDistance = avgDistance,
        score = score ?: 0.0,
        updatedAt = now,
    )
}
