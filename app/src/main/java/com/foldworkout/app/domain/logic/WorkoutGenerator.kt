package com.foldworkout.app.domain.logic

import com.foldworkout.app.data.local.entity.ConflictPairEntity
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.domain.model.CircuitExercisePlan
import com.foldworkout.app.domain.model.WorkoutIntensity
import kotlin.math.roundToInt
import kotlin.random.Random

object WorkoutGenerator {

    fun hasConflict(
        candidate: String,
        existing: List<String>,
        conflicts: Set<Pair<String, String>>
    ): Boolean {
        return existing.any { other ->
            val key = if (candidate <= other) candidate to other else other to candidate
            conflicts.contains(key)
        }
    }

    fun toConflictSet(pairs: List<ConflictPairEntity>): Set<Pair<String, String>> {
        return pairs.map {
            if (it.exerciseA <= it.exerciseB) it.exerciseA to it.exerciseB
            else it.exerciseB to it.exerciseA
        }.toSet()
    }

    fun generateCircuits(
        available: List<ExerciseBaselineEntity>,
        conflicts: List<ConflictPairEntity>,
        recentlyWorkedMuscles: Set<String> = emptySet(),
        lastPerformedDateByExercise: Map<String, String> = emptyMap(),
        mediaFilter: ((String) -> Boolean)? = null,
        intensity: WorkoutIntensity = WorkoutIntensity.MEDIUM,
        random: Random = Random.Default
    ): Pair<List<CircuitExercisePlan>, List<CircuitExercisePlan>> {
        val conflictSet = toConflictSet(conflicts)
        val withMedia = if (mediaFilter != null) {
            available.filter { mediaFilter(it.exerciseName) }.ifEmpty { available }
        } else {
            available
        }
        // Shuffle first for randomness within the same tier, then sort by intensity fit & novelty
        val pool = withMedia
            .shuffled(random)
            .sortedWith(
                compareBy<ExerciseBaselineEntity> { intensityRank(it, intensity) }
                    .thenBy { ex -> lastPerformedDateByExercise[ex.exerciseName] ?: "" }
            )

        val allMuscles = listOf("Chest", "Back", "Legs", "Shoulders", "Arms", "Core")
        val fresh = allMuscles.filter { m -> recentlyWorkedMuscles.none { it.equals(m, ignoreCase = true) } }.shuffled(random)
        val recent = allMuscles.filter { m -> recentlyWorkedMuscles.any { it.equals(m, ignoreCase = true) } }.shuffled(random)
        val ordered = fresh + recent

        val circuitAMuscles = ordered.take(3)
        val circuitBMuscles = ordered.drop(3).take(3).ifEmpty { ordered.take(3) }

        val circuitA = pickCircuit(
            pool = pool,
            excludeNames = emptySet(),
            conflictSet = conflictSet,
            preferredMuscles = circuitAMuscles
        )
        val usedInA = circuitA.map { it.exerciseName }.toSet()

        val circuitB = pickCircuit(
            pool = pool,
            excludeNames = usedInA,
            conflictSet = conflictSet,
            preferredMuscles = circuitBMuscles
        )

        return circuitA.map { it.toPlan(intensity) } to circuitB.map { it.toPlan(intensity) }
    }

    private fun intensityRank(ex: ExerciseBaselineEntity, intensity: WorkoutIntensity): Int {
        val nameLower = ex.exerciseName.lowercase()
        val isComplex = listOf(
            "squat", "deadlift", "clean", "snatch", "thruster", "landmine",
            "pull-up", "pull up", "chin-up", "chin up", "renegade", "turkish",
            "swing", "lunge", "burpee", "press", "row", "dip"
        ).any { nameLower.contains(it) }
        val isSimpleOrBw = ex.isBodyweight || ex.isTimeBased ||
            ex.equipment.contains("Bodyweight", true) ||
            ex.equipment.contains("Band", true) ||
            !isComplex

        return when (intensity) {
            WorkoutIntensity.EASY -> if (ex.isBodyweight || ex.isTimeBased) 0 else if (isSimpleOrBw) 1 else 2
            WorkoutIntensity.MEDIUM -> 0
            WorkoutIntensity.HARD -> if (isComplex && !ex.isBodyweight) 0 else if (isComplex) 1 else 2
        }
    }

    private fun pickCircuit(
        pool: List<ExerciseBaselineEntity>,
        excludeNames: Set<String>,
        conflictSet: Set<Pair<String, String>>,
        preferredMuscles: List<String>
    ): List<ExerciseBaselineEntity> {
        val chosen = mutableListOf<ExerciseBaselineEntity>()

        for (targetMuscle in preferredMuscles) {
            if (chosen.size >= 3) break
            val candidate = pool.firstOrNull { ex ->
                ex.exerciseName !in excludeNames &&
                    chosen.none { it.exerciseName == ex.exerciseName } &&
                    ex.muscleGroup.equals(targetMuscle, ignoreCase = true) &&
                    !hasConflict(ex.exerciseName, chosen.map { it.exerciseName }, conflictSet)
            }
            if (candidate != null) chosen.add(candidate)
        }

        // Fill remaining slots if preferred muscles were exhausted
        while (chosen.size < 3) {
            val fallback = pool.firstOrNull { ex ->
                ex.exerciseName !in excludeNames &&
                    chosen.none { it.exerciseName == ex.exerciseName } &&
                    !hasConflict(ex.exerciseName, chosen.map { it.exerciseName }, conflictSet)
            } ?: break
            chosen.add(fallback)
        }
        return chosen
    }

    fun pickReplacementExercise(
        available: List<ExerciseBaselineEntity>,
        currentCircuitNames: List<String>,
        otherCircuitNames: List<String>,
        conflicts: List<ConflictPairEntity>,
        preferredMuscleGroup: String? = null,
        random: Random = Random.Default
    ): CircuitExercisePlan? {
        val conflictSet = toConflictSet(conflicts)
        val excluded = (currentCircuitNames + otherCircuitNames).toSet()
        val candidates = available.filter { ex ->
            ex.exerciseName !in excluded &&
                !hasConflict(ex.exerciseName, currentCircuitNames, conflictSet)
        }.shuffled(random)

        val match = candidates.firstOrNull {
            preferredMuscleGroup != null && it.muscleGroup.equals(preferredMuscleGroup, ignoreCase = true)
        } ?: candidates.firstOrNull()

        return match?.toPlan()
    }

    fun ExerciseBaselineEntity.toPlan(intensity: WorkoutIntensity = WorkoutIntensity.MEDIUM): CircuitExercisePlan {
        val timed = isTimeBased || ExerciseClassifier.isTimeBasedExercise(exerciseName)
        val baseDuration = if (timed) {
            if (defaultDurationSec > 0) defaultDurationSec else 60
        } else {
            defaultDurationSec
        }
        val duration = when {
            !timed -> baseDuration
            intensity == WorkoutIntensity.EASY -> (baseDuration * 0.75).roundToInt().coerceAtLeast(20)
            intensity == WorkoutIntensity.HARD -> (baseDuration * 1.2).roundToInt().coerceAtMost(120)
            else -> baseDuration
        }
        val adjustedWeight = when {
            isBodyweight || lastWeightLbs <= 0.0 -> lastWeightLbs
            intensity == WorkoutIntensity.EASY -> ((lastWeightLbs * 0.85) / 2.5).roundToInt() * 2.5
            intensity == WorkoutIntensity.HARD -> {
                val bump = if (lastWeightLbs <= 20.0) 2.5 else 5.0
                lastWeightLbs + bump
            }
            else -> lastWeightLbs
        }.let { if (!isBodyweight && lastWeightLbs > 0.0) it.coerceAtLeast(5.0) else it }

        val adjustedReps = when {
            timed -> targetReps.coerceAtLeast(1)
            intensity == WorkoutIntensity.EASY -> (targetReps - 2).coerceAtLeast(6)
            intensity == WorkoutIntensity.HARD -> (targetReps + 1).coerceAtMost(20)
            else -> targetReps.coerceAtLeast(1)
        }
        return CircuitExercisePlan(
            exerciseName = exerciseName,
            muscleGroup = muscleGroup,
            equipment = equipment,
            weightLbs = adjustedWeight,
            reps = adjustedReps,
            isBodyweight = isBodyweight,
            isTimeBased = timed,
            durationSeconds = duration
        )
    }
}
