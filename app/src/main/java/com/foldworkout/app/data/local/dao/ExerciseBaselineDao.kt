package com.foldworkout.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseBaselineDao {
    @Query("SELECT * FROM exercise_baselines ORDER BY exerciseName ASC")
    fun observeAll(): Flow<List<ExerciseBaselineEntity>>

    @Query("SELECT * FROM exercise_baselines ORDER BY exerciseName ASC")
    suspend fun getAll(): List<ExerciseBaselineEntity>

    @Query(
        "SELECT * FROM exercise_baselines " +
            "WHERE isBlacklisted = 0 " +
            "AND (skipUntilEpochDay IS NULL OR skipUntilEpochDay <= :todayEpochDay) " +
            "AND muscleGroup != 'Cardio' " +
            "ORDER BY exerciseName ASC"
    )
    suspend fun getAvailableStrengthExercises(todayEpochDay: Long): List<ExerciseBaselineEntity>

    @Query("SELECT * FROM exercise_baselines WHERE exerciseName = :name LIMIT 1")
    suspend fun getByName(name: String): ExerciseBaselineEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: ExerciseBaselineEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ExerciseBaselineEntity>)

    @Query("UPDATE exercise_baselines SET lastWeightLbs = :weightLbs, maxWeightLbs = CASE WHEN :weightLbs > maxWeightLbs THEN :weightLbs ELSE maxWeightLbs END, targetReps = :reps WHERE exerciseName = :name")
    suspend fun updateWeightAndReps(name: String, weightLbs: Double, reps: Int)

    @Query("UPDATE exercise_baselines SET defaultDurationSec = :durationSec, isTimeBased = 1 WHERE exerciseName = :name")
    suspend fun updateDuration(name: String, durationSec: Int)

    @Query("UPDATE exercise_baselines SET isBlacklisted = :blacklisted WHERE exerciseName = :name")
    suspend fun setBlacklisted(name: String, blacklisted: Boolean)

    @Query("UPDATE exercise_baselines SET skipUntilEpochDay = :skipUntilEpochDay WHERE exerciseName = :name")
    suspend fun setSkipUntil(name: String, skipUntilEpochDay: Long?)

    @Query("SELECT COUNT(*) FROM exercise_baselines")
    suspend fun count(): Int

    @Query("DELETE FROM exercise_baselines")
    suspend fun deleteAll()
}
