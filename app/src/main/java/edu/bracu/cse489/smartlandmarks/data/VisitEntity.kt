package edu.bracu.cse489.smartlandmarks.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "visits")
data class VisitEntity(
    @PrimaryKey(autoGenerate = true) val localId: Long = 0,
    val landmarkId: Int,
    val landmarkTitle: String,
    val createdAt: Long,
    val userLat: Double,
    val userLon: Double,
    val status: String,
    val jobId: Int? = null,
    val distanceMeters: Double? = null,
    val error: String? = null,
)

object VisitStatus {
    const val QUEUED = "QUEUED"
    const val PENDING = "PENDING"
    const val DONE = "DONE"
    const val FAILED = "FAILED"
}
