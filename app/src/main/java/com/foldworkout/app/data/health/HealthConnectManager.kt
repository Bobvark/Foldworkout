package com.foldworkout.app.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.ZoneOffset

class HealthConnectManager(private val context: Context) {

    companion object {
        val PERMISSIONS = setOf(
            HealthPermission.getReadPermission(HeartRateRecord::class),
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
            client.permissionController.getGrantedPermissions().containsAll(PERMISSIONS)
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
