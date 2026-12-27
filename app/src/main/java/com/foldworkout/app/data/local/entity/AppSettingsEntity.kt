package com.foldworkout.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val aiProvider: String = "GEMINI",
    val monthlyBackupReminder: Boolean = false,
    val ttsEnabled: Boolean = true,
    val beepCuesEnabled: Boolean = true,
    val lastBackupEpochMs: Long = 0L,
    val csvSeeded: Boolean = false,
    val cardioTargetSeconds: Int = 600,
    val preferredMusicPackage: String = ""
)
