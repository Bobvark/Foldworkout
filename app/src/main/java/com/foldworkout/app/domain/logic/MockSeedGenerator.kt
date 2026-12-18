package com.foldworkout.app.domain.logic

import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.data.local.entity.WorkoutLogEntity
import java.time.LocalDate

object MockSeedGenerator {

    fun generateMockSeed(): Pair<List<ExerciseBaselineEntity>, List<WorkoutLogEntity>> {
        val today = LocalDate.now().toString()
        val baselines = listOf(
            ExerciseBaselineEntity("Barbell Bench Press", "Chest", "Barbell", 110.0, 115.0, 8, 9, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Incline Fly", "Chest", "Dumbbell", 25.0, 25.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Back Squat", "Legs", "Barbell", 115.0, 120.0, 8, 9, lastPerformedDate = today),
            ExerciseBaselineEntity("Romanian Deadlift", "Legs", "Barbell", 105.0, 105.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Lunge", "Legs", "Dumbbell", 20.0, 25.0, 8, 7, lastPerformedDate = today),
            ExerciseBaselineEntity("Lat Pulldown", "Back", "Cable", 95.0, 100.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Row", "Back", "Dumbbell", 35.0, 35.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Cable Row", "Back", "Cable", 90.0, 100.0, 12, 11, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Shoulder Press", "Shoulders", "Dumbbell", 25.0, 25.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Hammer Curls", "Arms", "Dumbbell", 20.0, 25.0, 12, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Tricep Extension", "Arms", "Dumbbell", 25.0, 25.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("Plank", "Core", "Bodyweight", 0.0, 0.0, 1, 1, isBodyweight = true, isTimeBased = true, defaultDurationSec = 60, lastPerformedDate = today)
        )
        val logs = baselines.map {
            WorkoutLogEntity(
                date = today,
                exerciseName = it.exerciseName,
                reps = it.targetReps,
                weightLbs = it.lastWeightLbs,
                durationSeconds = it.defaultDurationSec,
                circuitLabel = "MockSeed",
                roundNumber = 1
            )
        }
        return baselines to logs
    }
}
