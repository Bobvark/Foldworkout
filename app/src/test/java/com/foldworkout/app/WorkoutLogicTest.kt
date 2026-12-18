package com.foldworkout.app

import com.foldworkout.app.data.local.entity.ConflictPairEntity
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.domain.logic.CardioGenerator
import com.foldworkout.app.domain.logic.FitbodCsvImporter
import com.foldworkout.app.domain.logic.WorkoutGenerator
import com.foldworkout.app.domain.model.CardioInterval
import com.foldworkout.app.domain.model.CardioMachine
import com.foldworkout.app.domain.model.CardioPhase
import com.foldworkout.app.domain.model.CardioPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WorkoutLogicTest {

    @Test
    fun fitbodCsvImporter_convertsKgToLbsAndDeduplicates() {
        val csv = """
            date,exercise_name,Reps,weight_kg,duration_seconds,distance_meters,Incline,Resistance,isWarmup
            2026-05-01,Barbell Bench Press,10,45.359237,,,,,false
            2026-05-15,Barbell Bench Press,8,49.8951607,,,,,false
            2026-05-15,Barbell Bench Press,12,0.0,,,,,true
        """.trimIndent()

        val (logs, baselines) = FitbodCsvImporter.parseCsv(csv.byteInputStream())
        assertEquals(3, logs.size)
        assertEquals(1, baselines.size)

        val bench = baselines.first()
        assertEquals(110.0, bench.lastWeightLbs, 0.5)
        assertEquals(110.0, bench.maxWeightLbs, 0.5)
        assertEquals(8, bench.targetReps)
        assertEquals(9, bench.averageReps)
    }

    @Test
    fun workoutGenerator_respectsConflictsBlacklistAndSkips() {
        val pool = listOf(
            ExerciseBaselineEntity("Back Squat", "Legs", "Barbell", 100.0, 100.0, 8, 8),
            ExerciseBaselineEntity("Bench Press", "Chest", "Barbell", 100.0, 100.0, 8, 8),
            ExerciseBaselineEntity("Dumbbell Row", "Back", "Dumbbell", 35.0, 35.0, 10, 10),
            ExerciseBaselineEntity("Lat Pulldown", "Back", "Cable", 90.0, 90.0, 10, 10),
            ExerciseBaselineEntity("Dumbbell Curl", "Arms", "Dumbbell", 20.0, 20.0, 10, 10),
            ExerciseBaselineEntity("Tricep Extension", "Arms", "Dumbbell", 20.0, 20.0, 10, 10),
            ExerciseBaselineEntity("Shoulder Press", "Shoulders", "Dumbbell", 25.0, 25.0, 10, 10)
        )
        val conflicts = listOf(ConflictPairEntity.normalized("Back Squat", "Bench Press"))

        repeat(10) { idx ->
            val (a, b) = WorkoutGenerator.generateCircuits(pool, conflicts, Random(idx))
            val namesA = a.map { it.exerciseName }
            val namesB = b.map { it.exerciseName }
            assertFalse(namesA.contains("Back Squat") && namesA.contains("Bench Press"))
            assertFalse(namesB.contains("Back Squat") && namesB.contains("Bench Press"))
        }
    }

    @Test
    fun cardioGenerator_enforcesTreadmillKneeFriendlyRule() {
        val generated = CardioGenerator.generatePlanForMachine(CardioMachine.TREADMILL)
        generated.intervals.filter {
            it.phase == CardioPhase.SPRINT || it.phase == CardioPhase.JOG
        }.forEach { burst ->
            assertTrue("Burst ${burst.label} exceeded 45s", burst.durationSeconds <= 45)
        }

        val badAiPlan = CardioPlan(
            machineName = CardioMachine.TREADMILL.displayName,
            totalDurationSeconds = 600,
            intervals = listOf(
                CardioInterval("Long Run", CardioPhase.JOG, 600, speedCue = "6.0 mph")
            )
        )
        val sanitized = CardioGenerator.enforceKneeFriendlyRule(badAiPlan)
        assertTrue(sanitized.intervals.any { it.phase == CardioPhase.WALK })
        assertTrue(sanitized.intervals.filter { it.phase == CardioPhase.JOG }.all { it.durationSeconds <= 45 })
    }
}
