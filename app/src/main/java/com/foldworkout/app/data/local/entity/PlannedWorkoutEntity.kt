package com.foldworkout.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "planned_workouts")
data class PlannedWorkoutEntity(
    @PrimaryKey val id: Int = 1,
    val generatedAtEpochMs: Long,
    val circuitAJson: String,
    val circuitBJson: String,
    val cardioJson: String,
    val source: String = "LOCAL"
)
