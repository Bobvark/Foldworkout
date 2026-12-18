package com.foldworkout.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.foldworkout.app.data.local.entity.WorkoutLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutLogDao {
    @Query("SELECT * FROM workout_logs ORDER BY date DESC, id DESC")
    fun observeAll(): Flow<List<WorkoutLogEntity>>

    @Query("SELECT * FROM workout_logs ORDER BY date DESC, id DESC LIMIT :limit")
    fun observeRecent(limit: Int = 200): Flow<List<WorkoutLogEntity>>

    @Query("SELECT * FROM workout_logs ORDER BY date DESC, id DESC")
    suspend fun getAll(): List<WorkoutLogEntity>

    @Query("SELECT * FROM workout_logs WHERE date >= :sinceDate ORDER BY date DESC, id DESC")
    suspend fun getLogsSince(sinceDate: String): List<WorkoutLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: WorkoutLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<WorkoutLogEntity>)

    @Query("SELECT COUNT(*) FROM workout_logs")
    suspend fun count(): Int

    @Query("DELETE FROM workout_logs WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM workout_logs")
    suspend fun deleteAll()
}
