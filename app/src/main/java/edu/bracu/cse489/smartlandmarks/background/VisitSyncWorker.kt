package edu.bracu.cse489.smartlandmarks.background

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import edu.bracu.cse489.smartlandmarks.SmartLandmarksApplication
import edu.bracu.cse489.smartlandmarks.data.VisitSyncResult

class VisitSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val localId = inputData.getLong(KEY_VISIT_LOCAL_ID, -1L)
        if (localId <= 0L) return Result.failure()

        val application = applicationContext as? SmartLandmarksApplication
            ?: return Result.retry()

        return when (application.container.repository.syncVisit(localId)) {
            VisitSyncResult.Success -> Result.success()
            VisitSyncResult.Retry -> Result.retry()
            VisitSyncResult.PermanentFailure -> Result.failure()
        }
    }

    companion object {
        const val KEY_VISIT_LOCAL_ID = "visit_local_id"
    }
}
