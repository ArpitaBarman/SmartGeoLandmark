package edu.bracu.cse489.smartlandmarks.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LandmarkDao {
    @Query("SELECT * FROM landmarks WHERE isActive = 1 ORDER BY title COLLATE NOCASE")
    fun observeActiveLandmarks(): Flow<List<LandmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<LandmarkEntity>)

    @Query("DELETE FROM landmarks")
    suspend fun clearAll()

    @Query("DELETE FROM landmarks WHERE id = :id")
    suspend fun deleteById(id: Int)
}
