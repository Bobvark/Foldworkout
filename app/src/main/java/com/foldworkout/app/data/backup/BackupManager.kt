package com.foldworkout.app.data.backup

import android.content.Context
import android.net.Uri
import com.foldworkout.app.data.local.AppDatabase
import com.foldworkout.app.data.local.entity.AppSettingsEntity
import com.foldworkout.app.data.local.entity.ConflictPairEntity
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.data.local.entity.PlannedWorkoutEntity
import com.foldworkout.app.data.local.entity.WorkoutLogEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupBaselineDto(
    val exerciseName: String,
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

@Serializable
data class BackupLogDto(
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

@Serializable
data class BackupConflictDto(
    val exerciseA: String,
    val exerciseB: String
)

@Serializable
data class BackupPlannedWorkoutDto(
    val generatedAtEpochMs: Long,
    val circuitAJson: String,
    val circuitBJson: String,
    val cardioJson: String,
    val source: String
)

@Serializable
data class BackupSettingsDto(
    val aiProvider: String = "GEMINI",
    val monthlyBackupReminder: Boolean = false,
    val ttsEnabled: Boolean = true,
    val beepCuesEnabled: Boolean = true,
    val lastBackupEpochMs: Long = 0L,
    val csvSeeded: Boolean = false,
    val cardioTargetSeconds: Int = 600
)

@Serializable
data class FullDatabaseBackup(
    val version: Int = 1,
    val exportedAtEpochMs: Long,
    val baselines: List<BackupBaselineDto>,
    val logs: List<BackupLogDto>,
    val conflicts: List<BackupConflictDto>,
    val plannedWorkout: BackupPlannedWorkoutDto? = null,
    val settings: BackupSettingsDto? = null
)

class BackupManager(
    private val context: Context,
    private val db: AppDatabase
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportToUri(uri: Uri, asZip: Boolean): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val baselines = db.exerciseBaselineDao().getAll().map {
                BackupBaselineDto(
                    exerciseName = it.exerciseName,
                    muscleGroup = it.muscleGroup,
                    equipment = it.equipment,
                    lastWeightLbs = it.lastWeightLbs,
                    maxWeightLbs = it.maxWeightLbs,
                    targetReps = it.targetReps,
                    averageReps = it.averageReps,
                    isBodyweight = it.isBodyweight,
                    isTimeBased = it.isTimeBased,
                    defaultDurationSec = it.defaultDurationSec,
                    isBlacklisted = it.isBlacklisted,
                    skipUntilEpochDay = it.skipUntilEpochDay,
                    lastPerformedDate = it.lastPerformedDate
                )
            }
            val logs = db.workoutLogDao().getAll().map {
                BackupLogDto(
                    date = it.date,
                    exerciseName = it.exerciseName,
                    reps = it.reps,
                    weightLbs = it.weightLbs,
                    durationSeconds = it.durationSeconds,
                    distanceMeters = it.distanceMeters,
                    incline = it.incline,
                    resistance = it.resistance,
                    isWarmup = it.isWarmup,
                    circuitLabel = it.circuitLabel,
                    roundNumber = it.roundNumber
                )
            }
            val conflicts = db.conflictDao().getAll().map {
                BackupConflictDto(it.exerciseA, it.exerciseB)
            }
            val planned = db.plannedWorkoutDao().getCurrent()?.let {
                BackupPlannedWorkoutDto(
                    generatedAtEpochMs = it.generatedAtEpochMs,
                    circuitAJson = it.circuitAJson,
                    circuitBJson = it.circuitBJson,
                    cardioJson = it.cardioJson,
                    source = it.source
                )
            }
            val settings = db.appSettingsDao().get()?.let {
                BackupSettingsDto(
                    aiProvider = it.aiProvider,
                    monthlyBackupReminder = it.monthlyBackupReminder,
                    ttsEnabled = it.ttsEnabled,
                    beepCuesEnabled = it.beepCuesEnabled,
                    lastBackupEpochMs = System.currentTimeMillis(),
                    csvSeeded = it.csvSeeded,
                    cardioTargetSeconds = it.cardioTargetSeconds
                )
            }

            val payload = FullDatabaseBackup(
                exportedAtEpochMs = System.currentTimeMillis(),
                baselines = baselines,
                logs = logs,
                conflicts = conflicts,
                plannedWorkout = planned,
                settings = settings
            )
            val jsonString = json.encodeToString(FullDatabaseBackup.serializer(), payload)

            context.contentResolver.openOutputStream(uri)?.use { out ->
                if (asZip) {
                    ZipOutputStream(out).use { zos ->
                        zos.putNextEntry(ZipEntry("fold_workout_backup.json"))
                        zos.write(jsonString.toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }
                } else {
                    out.write(jsonString.toByteArray(Charsets.UTF_8))
                }
            } ?: error("Unable to open output stream for backup")

            val currentSettings = db.appSettingsDao().get() ?: AppSettingsEntity()
            db.appSettingsDao().upsert(currentSettings.copy(lastBackupEpochMs = System.currentTimeMillis()))

            logs.size + baselines.size
        }
    }

    suspend fun importFromUri(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val rawJson = context.contentResolver.openInputStream(uri)?.use { input ->
                val bytes = input.readBytes()
                if (bytes.size >= 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
                    ZipInputStream(bytes.inputStream()).use { zis ->
                        var entry = zis.nextEntry
                        var extracted: String? = null
                        while (entry != null) {
                            if (entry.name.endsWith(".json", ignoreCase = true)) {
                                extracted = BufferedReader(InputStreamReader(zis)).readText()
                                break
                            }
                            entry = zis.nextEntry
                        }
                        extracted ?: error("No JSON backup found inside zip")
                    }
                } else {
                    bytes.toString(Charsets.UTF_8)
                }
            } ?: error("Unable to open backup file")

            val backup = json.decodeFromString(FullDatabaseBackup.serializer(), rawJson)

            db.exerciseBaselineDao().deleteAll()
            db.exerciseBaselineDao().upsertAll(
                backup.baselines.map {
                    ExerciseBaselineEntity(
                        exerciseName = it.exerciseName,
                        muscleGroup = it.muscleGroup,
                        equipment = it.equipment,
                        lastWeightLbs = it.lastWeightLbs,
                        maxWeightLbs = it.maxWeightLbs,
                        targetReps = it.targetReps,
                        averageReps = it.averageReps,
                        isBodyweight = it.isBodyweight,
                        isTimeBased = it.isTimeBased,
                        defaultDurationSec = it.defaultDurationSec,
                        isBlacklisted = it.isBlacklisted,
                        skipUntilEpochDay = it.skipUntilEpochDay,
                        lastPerformedDate = it.lastPerformedDate
                    )
                }
            )

            db.workoutLogDao().deleteAll()
            db.workoutLogDao().insertAll(
                backup.logs.map {
                    WorkoutLogEntity(
                        date = it.date,
                        exerciseName = it.exerciseName,
                        reps = it.reps,
                        weightLbs = it.weightLbs,
                        durationSeconds = it.durationSeconds,
                        distanceMeters = it.distanceMeters,
                        incline = it.incline,
                        resistance = it.resistance,
                        isWarmup = it.isWarmup,
                        circuitLabel = it.circuitLabel,
                        roundNumber = it.roundNumber
                    )
                }
            )

            db.conflictDao().deleteAll()
            db.conflictDao().insertAll(
                backup.conflicts.map { ConflictPairEntity.normalized(it.exerciseA, it.exerciseB) }
            )

            db.plannedWorkoutDao().deleteAll()
            backup.plannedWorkout?.let {
                db.plannedWorkoutDao().upsert(
                    PlannedWorkoutEntity(
                        id = 1,
                        generatedAtEpochMs = it.generatedAtEpochMs,
                        circuitAJson = it.circuitAJson,
                        circuitBJson = it.circuitBJson,
                        cardioJson = it.cardioJson,
                        source = it.source
                    )
                )
            }

            backup.settings?.let {
                db.appSettingsDao().upsert(
                    AppSettingsEntity(
                        id = 1,
                        aiProvider = it.aiProvider,
                        monthlyBackupReminder = it.monthlyBackupReminder,
                        ttsEnabled = it.ttsEnabled,
                        beepCuesEnabled = it.beepCuesEnabled,
                        lastBackupEpochMs = it.lastBackupEpochMs,
                        csvSeeded = it.csvSeeded,
                        cardioTargetSeconds = it.cardioTargetSeconds
                    )
                )
            }

            backup.logs.size + backup.baselines.size
        }
    }
}
