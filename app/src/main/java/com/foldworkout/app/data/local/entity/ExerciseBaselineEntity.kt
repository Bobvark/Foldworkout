package com.foldworkout.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "exercise_baselines")
data class ExerciseBaselineEntity(
    @PrimaryKey val exerciseName: String,
    val muscleGroup: String,
    val equipment: String,
    val lastWeightLbs: Double,
    val maxWeightLbs: Double,
    val targetReps: Int,
    val averageReps: Int,
    val isBodyweight: Boolean = false,
    val isTimeBased: Boolean = false,
    val defaultDurationSec: Int = 0,
    val isBlacklisted: Boolean = false,
    val skipUntilEpochDay: Long? = null,
    val lastPerformedDate: String? = null
)
