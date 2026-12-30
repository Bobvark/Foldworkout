package com.foldworkout.app.data.sync

import android.content.Context
import com.foldworkout.app.data.health.WatchVitalsSnapshot
import com.foldworkout.app.data.local.AppDatabase
import com.foldworkout.app.data.local.entity.AppSettingsEntity
import com.foldworkout.app.data.local.entity.ConflictPairEntity
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.data.local.entity.WorkoutAlarmEntity
import com.foldworkout.app.data.local.entity.WorkoutLogEntity
import com.foldworkout.app.service.WorkoutAlarmScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate
import java.util.concurrent.TimeUnit

@Serializable
data class SyncBaselineDto(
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
data class SyncLogDto(
    val date: String,
    val exerciseName: String,
    val reps: Int,
    val weightLbs: Double,
    val durationSeconds: Int = 0,
    val circuitLabel: String = "",
    val roundNumber: Int = 0
)

@Serializable
data class SyncConflictDto(
    val exerciseA: String,
    val exerciseB: String
)

@Serializable
data class SyncAlarmDto(
    val hour: Int,
    val minute: Int,
    val daysCsv: String,
    val label: String,
    val enabled: Boolean
)

@Serializable
data class SyncHrSampleDto(
    val timestampIso: String,
    val bpm: Long
)

@Serializable
data class SyncVitalsDto(
    val date: String,
    val latestBpm: Long? = null,
    val restingBpm: Long? = null,
    val steps: Long = 0,
    val calories: Long = 0,
    val hrSamples: List<SyncHrSampleDto> = emptyList()
)

@Serializable
data class SyncPushPayload(
    val baselines: List<SyncBaselineDto>,
    val logs: List<SyncLogDto>,
    val conflicts: List<SyncConflictDto>,
    val alarms: List<SyncAlarmDto>,
    val cardioTargetSeconds: Int,
    val vitals: SyncVitalsDto? = null
)

@Serializable
data class SyncPullResponse(
    val baselines: List<SyncBaselineDto> = emptyList(),
    val conflicts: List<SyncConflictDto> = emptyList(),
    val alarms: List<SyncAlarmDto> = emptyList(),
    val logs: List<SyncLogDto> = emptyList(),
    val cardioTargetSeconds: Int? = null
)

class ServerSyncClient(
    private val context: Context,
    private val db: AppDatabase
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun pushToServer(
        serverUrl: String,
        token: String,
        vitals: WatchVitalsSnapshot? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(serverUrl.isNotBlank()) { "Server URL is blank" }
            val baselines = db.exerciseBaselineDao().getAll().map {
                SyncBaselineDto(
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
                SyncLogDto(
                    date = it.date,
                    exerciseName = it.exerciseName,
                    reps = it.reps,
                    weightLbs = it.weightLbs,
                    durationSeconds = it.durationSeconds,
                    circuitLabel = it.circuitLabel,
                    roundNumber = it.roundNumber
                )
            }
            val conflicts = db.conflictDao().getAll().map {
                SyncConflictDto(it.exerciseA, it.exerciseB)
            }
            val alarms = db.workoutAlarmDao().getAllEnabled().map {
                SyncAlarmDto(it.hour, it.minute, it.daysCsv, it.label, it.enabled)
            }
            val cardioSec = db.appSettingsDao().get()?.cardioTargetSeconds ?: 600
            val vitalsDto = vitals?.let { v ->
                SyncVitalsDto(
                    date = LocalDate.now().toString(),
                    latestBpm = v.latestBpm,
                    restingBpm = v.restingBpm,
                    steps = v.todaySteps,
                    calories = v.todayCalories,
                    hrSamples = v.recentHrSamples.map { (ts, bpm) -> SyncHrSampleDto(ts, bpm) }
                )
            }

            val body = json.encodeToString(
                SyncPushPayload.serializer(),
                SyncPushPayload(baselines, logs, conflicts, alarms, cardioSec, vitalsDto)
            )
            val builder = Request.Builder()
                .url("${serverUrl.trimEnd('/')}/api/sync/workout")
                .post(body.toRequestBody("application/json".toMediaType()))
            if (token.isNotBlank()) {
                builder.addHeader("Authorization", "Bearer $token")
            }
            client.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) error("Server push failed: HTTP ${resp.code}")
            }
        }
    }

    suspend fun pullFromServer(serverUrl: String, token: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(serverUrl.isNotBlank()) { "Server URL is blank" }
            val builder = Request.Builder()
                .url("${serverUrl.trimEnd('/')}/api/sync/pull")
                .get()
            if (token.isNotBlank()) {
                builder.addHeader("Authorization", "Bearer $token")
            }
            val pulled = client.newCall(builder.build()).execute().use { resp ->
                val str = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Server pull failed: HTTP ${resp.code}")
                json.decodeFromString(SyncPullResponse.serializer(), str)
            }

            if (pulled.baselines.isNotEmpty()) {
                db.exerciseBaselineDao().upsertAll(
                    pulled.baselines.map {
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
            }

            db.conflictDao().deleteAll()
            if (pulled.conflicts.isNotEmpty()) {
                db.conflictDao().insertAll(
                    pulled.conflicts.map { ConflictPairEntity.normalized(it.exerciseA, it.exerciseB) }
                )
            }

            var restoredLogs = 0
            if (pulled.logs.isNotEmpty()) {
                val existingKeys = db.workoutLogDao().getAll().mapTo(HashSet()) {
                    "${it.date}|${it.exerciseName}|${it.circuitLabel}|${it.roundNumber}|${it.weightLbs}|${it.reps}|${it.durationSeconds}"
                }
                val toInsert = pulled.logs.mapNotNull { l ->
                    val key = "${l.date}|${l.exerciseName}|${l.circuitLabel}|${l.roundNumber}|${l.weightLbs}|${l.reps}|${l.durationSeconds}"
                    if (existingKeys.add(key)) {
                        WorkoutLogEntity(
                            date = l.date,
                            exerciseName = l.exerciseName,
                            reps = l.reps,
                            weightLbs = l.weightLbs,
                            durationSeconds = l.durationSeconds,
                            circuitLabel = l.circuitLabel,
                            roundNumber = l.roundNumber
                        )
                    } else null
                }
                if (toInsert.isNotEmpty()) {
                    db.workoutLogDao().insertAll(toInsert)
                    restoredLogs = toInsert.size
                }
            }

            var restoredAlarms = 0
            if (pulled.alarms.isNotEmpty() && db.workoutAlarmDao().getAll().isEmpty()) {
                for (al in pulled.alarms) {
                    val entity = WorkoutAlarmEntity(
                        hour = al.hour,
                        minute = al.minute,
                        daysCsv = al.daysCsv,
                        label = al.label,
                        enabled = al.enabled
                    )
                    val id = db.workoutAlarmDao().upsert(entity)
                    WorkoutAlarmScheduler.schedule(context, entity.copy(id = id))
                    restoredAlarms++
                }
            }

            pulled.cardioTargetSeconds?.let { targetSec ->
                val current = db.appSettingsDao().get() ?: AppSettingsEntity()
                db.appSettingsDao().upsert(current.copy(cardioTargetSeconds = targetSec))
            }

            pulled.baselines.size + pulled.conflicts.size + restoredLogs + restoredAlarms
        }
    }
}
