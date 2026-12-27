package com.foldworkout.app.domain.logic

import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.data.local.entity.WorkoutLogEntity
import java.time.LocalDate

object MockSeedGenerator {

    fun generateMockSeed(): Pair<List<ExerciseBaselineEntity>, List<WorkoutLogEntity>> {
        val today = LocalDate.now().toString()
        val baselines = listOf(
            // Chest (Barbell, Dumbbell, FID Bench, Pacific Fitness Machine)
            ExerciseBaselineEntity("Barbell Bench Press", "Chest", "Barbell", 110.0, 110.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Pause Bench Press", "Chest", "Barbell", 110.0, 110.0, 10, 9, lastPerformedDate = today),
            ExerciseBaselineEntity("Barbell Incline Bench Press", "Chest", "Barbell", 85.0, 90.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Incline Bench Press", "Chest", "Dumbbell", 35.0, 35.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Incline Fly", "Chest", "Dumbbell", 25.0, 25.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Squeeze Press", "Chest", "Dumbbell", 25.0, 35.0, 9, 9, lastPerformedDate = today),
            ExerciseBaselineEntity("Machine Bench Press", "Chest", "Machine", 90.0, 90.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Machine Fly", "Chest", "Machine", 80.0, 90.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Decline Push Up", "Chest", "Bodyweight", 0.0, 0.0, 10, 10, isBodyweight = true, lastPerformedDate = today),
            ExerciseBaselineEntity("Rotation Push Up", "Chest", "Bodyweight", 0.0, 0.0, 8, 8, isBodyweight = true, lastPerformedDate = today),

            // Back (Mikolo Pull-Up Bar, Landmine, Barbell, Dumbbell, Pacific Fitness Lat/Row)
            ExerciseBaselineEntity("Lat Pulldown", "Back", "Cable", 90.0, 100.0, 9, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Wide Grip Lat Pulldown", "Back", "Cable", 80.0, 80.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Cable Row", "Back", "Cable", 85.0, 100.0, 12, 11, lastPerformedDate = today),
            ExerciseBaselineEntity("Bent Over Barbell Row", "Back", "Barbell", 110.0, 110.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Reverse Grip Barbell Bent Over Row", "Back", "Barbell", 80.0, 80.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("Pendlay Row", "Back", "Barbell", 70.0, 70.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Row", "Back", "Dumbbell", 35.0, 35.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Renegade Row", "Back", "Dumbbell", 25.0, 25.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Landmine Row", "Back", "Landmine", 75.0, 75.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Single Arm Landmine Row", "Back", "Landmine", 40.0, 40.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Pull Up", "Back", "Bodyweight", 0.0, 0.0, 8, 8, isBodyweight = true, lastPerformedDate = today),
            ExerciseBaselineEntity("Wide Grip Pull Up", "Back", "Bodyweight", 0.0, 0.0, 4, 4, isBodyweight = true, lastPerformedDate = today),
            ExerciseBaselineEntity("Straight-Arm Pulldown", "Back", "Cable", 50.0, 50.0, 10, 10, lastPerformedDate = today),

            // Legs (Mikolo Rack, Barbell, Dumbbell, Pacific Fitness Leg Extension)
            ExerciseBaselineEntity("Back Squat", "Legs", "Barbell", 100.0, 120.0, 10, 9, lastPerformedDate = today),
            ExerciseBaselineEntity("Pause Back Squat", "Legs", "Barbell", 100.0, 100.0, 8, 9, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Goblet Squat", "Legs", "Dumbbell", 35.0, 35.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Romanian Deadlift", "Legs", "Barbell", 105.0, 105.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Sumo Deadlift", "Legs", "Barbell", 110.0, 110.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Romanian Deadlift to Bent Over Row", "Legs", "Dumbbell", 25.0, 25.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Lunge", "Legs", "Dumbbell", 20.0, 25.0, 8, 7, lastPerformedDate = today),
            ExerciseBaselineEntity("Barbell Step Up", "Legs", "Barbell", 40.0, 50.0, 4, 4, lastPerformedDate = today),
            ExerciseBaselineEntity("Leg Extension", "Legs", "Machine", 40.0, 40.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("Standing Barbell Calf Raise", "Legs", "Barbell", 150.0, 150.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("Wall Sit", "Legs", "Bodyweight", 0.0, 0.0, 1, 1, isBodyweight = true, isTimeBased = true, defaultDurationSec = 30, lastPerformedDate = today),

            // Shoulders & Multi-Muscle Complex Lifts
            ExerciseBaselineEntity("Thruster", "Shoulders", "Dumbbell", 35.0, 35.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Push Press", "Shoulders", "Barbell", 50.0, 50.0, 10, 11, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Snatch", "Shoulders", "Dumbbell", 25.0, 25.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Sumo Deadlift High Pull", "Shoulders", "Barbell", 65.0, 65.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Shoulder Press", "Shoulders", "Dumbbell", 25.0, 25.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Standing Hammer Curl To Front Press", "Shoulders", "Dumbbell", 25.0, 25.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Arnold Dumbbell Press", "Shoulders", "Dumbbell", 15.0, 15.0, 10, 9, lastPerformedDate = today),
            ExerciseBaselineEntity("Landmine Press", "Shoulders", "Landmine", 75.0, 75.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Single Arm Landmine Press", "Shoulders", "Landmine", 50.0, 50.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Front Plate Raise", "Shoulders", "Plate", 25.0, 25.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Lateral Raise", "Shoulders", "Dumbbell", 12.0, 12.0, 14, 14, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Bent Over Reverse Fly", "Shoulders", "Dumbbell", 12.0, 12.0, 12, 12, lastPerformedDate = today),

            // Arms
            ExerciseBaselineEntity("EZ-Bar Curl", "Arms", "EZ-Bar", 45.0, 50.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Incline EZ-Bar Curl", "Arms", "EZ-Bar", 40.0, 40.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("EZ-Bar Overhead Tricep Extension", "Arms", "EZ-Bar", 40.0, 40.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("EZ-Bar Reverse Grip Curl", "Arms", "EZ-Bar", 30.0, 30.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("Hammer Curls", "Arms", "Dumbbell", 20.0, 25.0, 12, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Bicep Curl", "Arms", "Dumbbell", 25.0, 25.0, 8, 9, lastPerformedDate = today),
            ExerciseBaselineEntity("Barbell Curl", "Arms", "Barbell", 45.0, 45.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Tricep Extension", "Arms", "Dumbbell", 20.0, 25.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Skullcrusher", "Arms", "Dumbbell", 15.0, 15.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Bench Dip", "Arms", "Bodyweight", 0.0, 0.0, 12, 12, isBodyweight = true, lastPerformedDate = today),

            // Core (Decline/Incline Sit-Up Bench, Pull-Up Bar, Landmine, Dumbbell)
            ExerciseBaselineEntity("Sit Up", "Core", "Bodyweight", 0.0, 0.0, 12, 12, isBodyweight = true, lastPerformedDate = today),
            ExerciseBaselineEntity("Hanging Knee Raise", "Core", "Bodyweight", 0.0, 0.0, 10, 10, isBodyweight = true, lastPerformedDate = today),
            ExerciseBaselineEntity("Hanging Leg Raise", "Core", "Bodyweight", 0.0, 0.0, 8, 8, isBodyweight = true, lastPerformedDate = today),
            ExerciseBaselineEntity("Landmine Core Rotation", "Core", "Landmine", 30.0, 30.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("Landmine Press and Catch", "Shoulders", "Landmine", 35.0, 35.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Meadow Landmine Row", "Back", "Landmine", 35.0, 35.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Zercher Squat", "Legs", "Barbell", 40.0, 40.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Single Leg Romanian Deadlift", "Legs", "Dumbbell", 25.0, 25.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Romanian Deadlift to Shrug", "Legs", "Dumbbell", 30.0, 30.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Romanian Deadlift to Calf Raise", "Legs", "Dumbbell", 25.0, 25.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Calf Raise to High Pull", "Shoulders", "Dumbbell", 25.0, 25.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Seated Hammer Curl To Front Press", "Shoulders", "Dumbbell", 25.0, 25.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Cuban Shoulder Rotations", "Shoulders", "Dumbbell", 12.0, 12.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Around the Worlds", "Shoulders", "Dumbbell", 12.0, 12.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Zottman Curl", "Arms", "Dumbbell", 20.0, 20.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Waiter Curls", "Arms", "Dumbbell", 20.0, 20.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Tate Press", "Arms", "Dumbbell", 12.0, 12.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("EZ-Bar Pull Over", "Back", "EZ-Bar", 30.0, 30.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("Single Arm Floor Press", "Chest", "Dumbbell", 35.0, 35.0, 10, 10, lastPerformedDate = today),
            ExerciseBaselineEntity("Single Arm Lat Pulldown", "Back", "Cable", 50.0, 50.0, 8, 8, lastPerformedDate = today),
            ExerciseBaselineEntity("Dumbbell Halo To Oblique Crunch", "Core", "Dumbbell", 12.0, 12.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("Jump Squat", "Legs", "Bodyweight", 0.0, 0.0, 10, 10, isBodyweight = true, lastPerformedDate = today),
            ExerciseBaselineEntity("Lateral Bound", "Legs", "Bodyweight", 0.0, 0.0, 12, 12, isBodyweight = true, lastPerformedDate = today),
            ExerciseBaselineEntity("Mountain Climber", "Core", "Bodyweight", 0.0, 0.0, 14, 14, isBodyweight = true, lastPerformedDate = today),
            ExerciseBaselineEntity("Burpee", "Full Body", "Bodyweight", 0.0, 0.0, 8, 8, isBodyweight = true, lastPerformedDate = today),
            ExerciseBaselineEntity("Plank With Dumbbell Pull Through", "Core", "Dumbbell", 15.0, 15.0, 14, 14, lastPerformedDate = today),
            ExerciseBaselineEntity("Russian Twist", "Core", "Plate", 10.0, 10.0, 12, 12, lastPerformedDate = today),
            ExerciseBaselineEntity("Plank", "Core", "Bodyweight", 0.0, 0.0, 1, 1, isBodyweight = true, isTimeBased = true, defaultDurationSec = 60, lastPerformedDate = today)
        )
        val logs = baselines.map {
            WorkoutLogEntity(
                date = today,
                exerciseName = it.exerciseName,
                reps = it.targetReps,
                weightLbs = it.lastWeightLbs,
                durationSeconds = it.defaultDurationSec,
                circuitLabel = "FitbodSeed",
                roundNumber = 1
            )
        }
        return baselines to logs
    }
}
