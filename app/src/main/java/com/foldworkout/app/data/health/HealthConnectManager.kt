package com.foldworkout.app.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

data class WatchVitalsSnapshot(
    val latestBpm: Long? = null,
    val restingBpm: Long? = null,
    val todaySteps: Long = 0L,
    val todayCalories: Long = 0L,
    val recentHrSamples: List<Pair<String, Long>> = emptyList()
)

class HealthConnectManager(private val context: Context) {

    companion object {
        val PERMISSIONS = setOf(
            HealthPermission.getReadPermission(HeartRateRecord::class),
            HealthPermission.getReadPermission(RestingHeartRateRecord::class),
            HealthPermission.getReadPermission(StepsRecord::class),
            HealthPermission.getReadPermission(TotalCaloriesBurnedRecord::class),
            HealthPermission.getWritePermission(ExerciseSessionRecord::class)
        )
    }

    fun isAvailable(): Boolean {
        return HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    }

    private fun clientOrNull(): HealthConnectClient? {
        return if (isAvailable()) HealthConnectClient.getOrCreate(context) else null
    }

    suspend fun hasAllPermissions(): Boolean {
        val client = clientOrNull() ?: return false
        return runCatching {
            val granted = client.permissionController.getGrantedPermissions()
            // At minimum, heart rate + exercise write, or all permissions
            granted.contains(HealthPermission.getReadPermission(HeartRateRecord::class)) &&
                granted.contains(HealthPermission.getWritePermission(ExerciseSessionRecord::class))
        }.getOrDefault(false)
    }

    suspend fun readLatestHeartRateBpm(): Long? {
        val client = clientOrNull() ?: return null
        if (!hasAllPermissions()) return null
        return runCatching {
            val now = Instant.now()
            val start = now.minusSeconds(15 * 60)
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(start, now)
                )
            )
            response.records
                .flatMap { it.samples }
                .maxByOrNull { it.time }
                ?.beatsPerMinute
        }.getOrNull()
    }

    suspend fun readVitalsSnapshot(): WatchVitalsSnapshot {
        val client = clientOrNull() ?: return WatchVitalsSnapshot()
        if (!hasAllPermissions()) return WatchVitalsSnapshot()

        val now = Instant.now()
        val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()

        val hrSamples = runCatching {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = HeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(now.minusSeconds(6 * 3600), now)
                )
            ).records.flatMap { it.samples }.sortedBy { it.time }
        }.getOrDefault(emptyList())

        val restingBpm = runCatching {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = RestingHeartRateRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(now.minusSeconds(7 * 86400), now)
                )
            ).records.maxByOrNull { it.time }?.beatsPerMinute
        }.getOrNull()

        val steps = runCatching {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = StepsRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(startOfDay, now)
                )
            ).records.sumOf { it.count }
        }.getOrDefault(0L)

        val calories = runCatching {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = TotalCaloriesBurnedRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(startOfDay, now)
                )
            ).records.sumOf { it.energy.inKilocalories }.toLong()
        }.getOrDefault(0L)

        return WatchVitalsSnapshot(
            latestBpm = hrSamples.lastOrNull()?.beatsPerMinute,
            restingBpm = restingBpm,
            todaySteps = steps,
            todayCalories = calories,
            recentHrSamples = hrSamples.takeLast(40).map { it.time.toString() to it.beatsPerMinute }
        )
    }

    suspend fun writeExerciseSession(
        title: String,
        startTime: Instant,
        endTime: Instant,
        exerciseType: Int = ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING
    ): Result<Unit> {
        val client = clientOrNull() ?: return Result.failure(IllegalStateException("Health Connect unavailable"))
        if (!hasAllPermissions()) return Result.failure(IllegalStateException("Health Connect permissions not granted"))
        return runCatching {
            val offset = ZoneOffset.systemDefault().rules.getOffset(startTime)
            val record = ExerciseSessionRecord(
                startTime = startTime,
                startZoneOffset = offset,
                endTime = if (endTime.isAfter(startTime)) endTime else startTime.plusSeconds(60),
                endZoneOffset = offset,
                exerciseType = exerciseType,
                title = title
            )
            client.insertRecords(listOf(record))
            Unit
        }
    }
}
