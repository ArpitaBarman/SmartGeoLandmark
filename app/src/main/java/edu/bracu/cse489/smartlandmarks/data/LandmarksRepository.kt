package edu.bracu.cse489.smartlandmarks.data

import android.content.Context
import androidx.room.withTransaction
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import edu.bracu.cse489.smartlandmarks.background.VisitSyncWorker
import edu.bracu.cse489.smartlandmarks.shared.ApiException
import edu.bracu.cse489.smartlandmarks.shared.SmartLandmarksApi
import edu.bracu.cse489.smartlandmarks.shared.UploadImage
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

class LandmarksRepository(
    context: Context,
    private val database: AppDatabase,
    private val api: SmartLandmarksApi,
) {
    private val landmarkDao = database.landmarkDao()
    private val visitDao = database.visitDao()
    private val workManager = WorkManager.getInstance(context)

    val landmarks: Flow<List<LandmarkEntity>> = landmarkDao.observeActiveLandmarks()
    val visits: Flow<List<VisitEntity>> = visitDao.observeAll()

    suspend fun refreshLandmarks(): Int {
        val remote = api.getLandmarks()
        val now = System.currentTimeMillis()
        val entities = remote
    		.mapNotNull { it.toEntityOrNull(now) }
    		.filter { it.isActive }

        database.withTransaction {
            landmarkDao.clearAll()
            landmarkDao.insertAll(entities)
        }
        return entities.size
    }

    suspend fun createLandmark(
        title: String,
        lat: Double,
        lon: Double,
        image: UploadImage,
    ): Int? {
        val response = api.createLandmark(title, lat, lon, image)
        refreshLandmarks()
        return response.id.toIntOrNull()
    }

    suspend fun deleteLandmark(id: Int) {
        api.deleteLandmark(id)
        landmarkDao.deleteById(id)
    }

    suspend fun restoreLandmark(id: Int) {
        api.restoreLandmark(id)
        refreshLandmarks()
    }

    suspend fun queueVisit(
        landmark: LandmarkEntity,
        userLat: Double,
        userLon: Double,
    ): Long {
        val localId = visitDao.insert(
            VisitEntity(
                landmarkId = landmark.id,
                landmarkTitle = landmark.title,
                createdAt = System.currentTimeMillis(),
                userLat = userLat,
                userLon = userLon,
                status = VisitStatus.QUEUED,
            )
        )
        enqueueVisitWorker(localId)
        return localId
    }

    suspend fun resumePendingVisits() {
        visitDao.getUnfinished().forEach { visit ->
            enqueueVisitWorker(visit.localId)
        }
    }

    suspend fun syncVisit(localId: Long): VisitSyncResult {
        var visit = visitDao.getById(localId) ?: return VisitSyncResult.PermanentFailure
        if (visit.status == VisitStatus.DONE) return VisitSyncResult.Success
        if (visit.status == VisitStatus.FAILED) return VisitSyncResult.PermanentFailure

        try {
            var jobId = visit.jobId
            if (jobId == null) {
                val queued = api.visitLandmark(
                    landmarkId = visit.landmarkId,
                    userLat = visit.userLat,
                    userLon = visit.userLon,
                )
                jobId = queued.jobId
                visitDao.markPending(localId, jobId)
                visit = visit.copy(status = VisitStatus.PENDING, jobId = jobId, error = null)
            }

            repeat(MAX_POLLS_PER_WORK_RUN) {
                val state = api.getJobStatus(jobId)
                when (state.status.lowercase()) {
                    "done" -> {
                        visitDao.markDone(localId, state.distance)
                        runCatching { refreshLandmarks() }
                        return VisitSyncResult.Success
                    }
                    "failed" -> {
                        val message = state.error ?: "Visit job failed"
                        visitDao.markFailed(localId, message)
                        return VisitSyncResult.PermanentFailure
                    }
                    "pending" -> {
                        visitDao.setTransientError(localId, null)
                        delay(POLL_DELAY_MS)
                    }
                    else -> {
                        visitDao.setTransientError(localId, "Unknown server status: ${state.status}")
                        delay(POLL_DELAY_MS)
                    }
                }
            }

            return VisitSyncResult.Retry
        } catch (e: ApiException) {
            val message = e.message.ifBlank { "API request failed" }
            return if (e.statusCode in 400..499) {
                visitDao.markFailed(localId, message)
                VisitSyncResult.PermanentFailure
            } else {
                visitDao.setTransientError(localId, message)
                VisitSyncResult.Retry
            }
        } catch (e: Exception) {
            visitDao.setTransientError(localId, e.message ?: "Network error; will retry")
            return VisitSyncResult.Retry
        }
    }

    private fun enqueueVisitWorker(localId: Long) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<VisitSyncWorker>()
            .setInputData(
                Data.Builder()
                    .putLong(VisitSyncWorker.KEY_VISIT_LOCAL_ID, localId)
                    .build()
            )
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                10,
                TimeUnit.SECONDS,
            )
            .build()

        workManager.enqueueUniqueWork(
            "visit-sync-$localId",
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    companion object {
        private const val MAX_POLLS_PER_WORK_RUN = 15
        private const val POLL_DELAY_MS = 2_000L
    }
}

enum class VisitSyncResult {
    Success,
    Retry,
    PermanentFailure,
}
