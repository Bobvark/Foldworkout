package com.foldworkout.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "workout_logs",
    indices = [Index(value = ["date"]), Index(value = ["exerciseName"])]
)
data class WorkoutLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val exerciseName: String,
    val reps: Int,
    val weightLbs: Double,
    val durationSeconds: Int = 0,
    val distanceMeters: Double = 0.0,
    val incline: Double = 0.0,
    val resistance: Double = 0.0,
    val isWarmup: Boolean = false,
    val circuitLabel: String = "",
    val roundNumber: Int = 0
)
