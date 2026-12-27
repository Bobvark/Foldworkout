package com.foldworkout.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "workout_alarms")
data class WorkoutAlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val hour: Int,
    val minute: Int,
    val daysCsv: String = "1,2,3,4,5", // 1=Mon .. 7=Sun
    val label: String = "Morning Workout",
    val enabled: Boolean = true
)
