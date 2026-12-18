package com.foldworkout.app.domain.logic

import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.data.local.entity.WorkoutLogEntity
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.math.roundToInt

data class CsvImportResult(
    val logsInserted: Int,
    val exercisesSeeded: Int
)

object FitbodCsvImporter {

    private const val KG_TO_LBS = 2.20462

    fun roundToHalfPound(lbs: Double): Double {
        if (lbs <= 0.0) return 0.0
        return (lbs * 2.0).roundToInt() / 2.0
    }

    fun parseCsv(inputStream: InputStream): Pair<List<WorkoutLogEntity>, List<ExerciseBaselineEntity>> {
        val reader = BufferedReader(InputStreamReader(inputStream))
        val logs = mutableListOf<WorkoutLogEntity>()

        var headerSkipped = false
        reader.forEachLine { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEachLine
            if (!headerSkipped && line.lowercase().startsWith("date,")) {
                headerSkipped = true
                return@forEachLine
            }
            headerSkipped = true

            val cols = splitCsvLine(line)
            if (cols.size < 2) return@forEachLine

            val date = cols.getOrNull(0)?.trim().orEmpty()
            val exerciseName = cols.getOrNull(1)?.trim().orEmpty()
            if (date.isEmpty() || exerciseName.isEmpty()) return@forEachLine

            val reps = cols.getOrNull(2)?.trim()?.toDoubleOrNull()?.roundToInt() ?: 0
            val weightKg = cols.getOrNull(3)?.trim()?.toDoubleOrNull() ?: 0.0
            val weightLbs = roundToHalfPound(weightKg * KG_TO_LBS)
            val durationSec = cols.getOrNull(4)?.trim()?.toDoubleOrNull()?.roundToInt() ?: 0
            val distanceMeters = cols.getOrNull(5)?.trim()?.toDoubleOrNull() ?: 0.0
            val incline = cols.getOrNull(6)?.trim()?.toDoubleOrNull() ?: 0.0
            val resistance = cols.getOrNull(7)?.trim()?.toDoubleOrNull() ?: 0.0
            val isWarmup = cols.getOrNull(8)?.trim()?.equals("true", ignoreCase = true) ?: false

            logs.add(
                WorkoutLogEntity(
                    date = date,
                    exerciseName = exerciseName,
                    reps = reps,
                    weightLbs = weightLbs,
                    durationSeconds = durationSec,
                    distanceMeters = distanceMeters,
                    incline = incline,
                    resistance = resistance,
                    isWarmup = isWarmup,
                    circuitLabel = "Imported",
                    roundNumber = 0
                )
            )
        }

        val baselines = buildBaselinesFromLogs(logs)
        return logs to baselines
    }

    fun buildBaselinesFromLogs(logs: List<WorkoutLogEntity>): List<ExerciseBaselineEntity> {
        val grouped = logs.groupBy { it.exerciseName }
        return grouped.map { (name, entries) ->
            // Sort most recent first by ISO date
            val sorted = entries.sortedByDescending { it.date }
            val workingEntries = sorted.filter { !it.isWarmup }
            val source = workingEntries.ifEmpty { sorted }

            val mostRecentNonZeroWeight = source.firstOrNull { it.weightLbs > 0.0 }?.weightLbs ?: 0.0
            val maxWeight = source.maxOfOrNull { it.weightLbs } ?: 0.0

            val repEntries = source.map { it.reps }.filter { it > 0 }
            val lastReps = repEntries.firstOrNull() ?: 10
            val avgReps = if (repEntries.isNotEmpty()) repEntries.average().roundToInt() else 10

            val timeEntries = source.map { it.durationSeconds }.filter { it > 0 }
            val isTimeBased = repEntries.isEmpty() && timeEntries.isNotEmpty()
            val defaultDuration = timeEntries.firstOrNull() ?: 0

            val muscleGroup = ExerciseClassifier.inferMuscleGroup(name)
            val equipment = ExerciseClassifier.inferEquipment(name)
            val isBodyweight = maxWeight == 0.0 && equipment == "Bodyweight"

            ExerciseBaselineEntity(
                exerciseName = name,
                muscleGroup = muscleGroup,
                equipment = equipment,
                lastWeightLbs = mostRecentNonZeroWeight,
                maxWeightLbs = maxWeight,
                targetReps = lastReps,
                averageReps = avgReps,
                isBodyweight = isBodyweight,
                isTimeBased = isTimeBased,
                defaultDurationSec = defaultDuration,
                lastPerformedDate = sorted.firstOrNull()?.date
            )
        }.sortedBy { it.exerciseName }
    }

    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        for (ch in line) {
            when {
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result.add(current.toString())
                    current.clear()
                }
                else -> current.append(ch)
            }
        }
        result.add(current.toString())
        return result
    }
}
