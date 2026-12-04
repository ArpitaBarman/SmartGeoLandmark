package edu.bracu.cse489.smartlandmarks.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VisitDao {
    @Query("SELECT * FROM visits ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<VisitEntity>>

    @Insert
    suspend fun insert(item: VisitEntity): Long

    @Query("SELECT * FROM visits WHERE localId = :localId LIMIT 1")
    suspend fun getById(localId: Long): VisitEntity?

    @Query("SELECT * FROM visits WHERE status IN ('QUEUED', 'PENDING') ORDER BY createdAt ASC")
    suspend fun getUnfinished(): List<VisitEntity>

    @Query("UPDATE visits SET status = 'PENDING', jobId = :jobId, error = NULL WHERE localId = :localId")
    suspend fun markPending(localId: Long, jobId: Int)

    @Query("UPDATE visits SET status = 'DONE', distanceMeters = :distance, error = NULL WHERE localId = :localId")
    suspend fun markDone(localId: Long, distance: Double?)

    @Query("UPDATE visits SET status = 'FAILED', error = :message WHERE localId = :localId")
    suspend fun markFailed(localId: Long, message: String)

    @Query("UPDATE visits SET error = :message WHERE localId = :localId")
    suspend fun setTransientError(localId: Long, message: String?)
}
