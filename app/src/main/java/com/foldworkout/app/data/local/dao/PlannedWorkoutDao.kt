package com.foldworkout.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.foldworkout.app.data.local.entity.PlannedWorkoutEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PlannedWorkoutDao {
    @Query("SELECT * FROM planned_workouts WHERE id = 1 LIMIT 1")
    fun observeCurrent(): Flow<PlannedWorkoutEntity?>

    @Query("SELECT * FROM planned_workouts WHERE id = 1 LIMIT 1")
    suspend fun getCurrent(): PlannedWorkoutEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(plan: PlannedWorkoutEntity)

    @Query("DELETE FROM planned_workouts")
    suspend fun deleteAll()
}
