package com.foldworkout.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.foldworkout.app.data.local.entity.WorkoutAlarmEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkoutAlarmDao {
    @Query("SELECT * FROM workout_alarms ORDER BY hour ASC, minute ASC")
    fun observeAll(): Flow<List<WorkoutAlarmEntity>>

    @Query("SELECT * FROM workout_alarms ORDER BY hour ASC, minute ASC")
    suspend fun getAll(): List<WorkoutAlarmEntity>

    @Query("SELECT * FROM workout_alarms WHERE enabled = 1")
    suspend fun getAllEnabled(): List<WorkoutAlarmEntity>

    @Query("SELECT * FROM workout_alarms WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): WorkoutAlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(alarm: WorkoutAlarmEntity): Long

    @Query("DELETE FROM workout_alarms WHERE id = :id")
    suspend fun deleteById(id: Long)
}
