package com.foldworkout.app.domain.logic

import com.foldworkout.app.data.local.entity.ConflictPairEntity
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.domain.model.CircuitExercisePlan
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
        random: Random = Random.Default
    ): Pair<List<CircuitExercisePlan>, List<CircuitExercisePlan>> {
        val conflictSet = toConflictSet(conflicts)
        val withMedia = if (mediaFilter != null) {
            available.filter { mediaFilter(it.exerciseName) }.ifEmpty { available }
        } else {
            available
        }
        // Shuffle first for randomness within the same novelty tier, then sort unseen -> oldest -> newest
        val pool = withMedia
            .shuffled(random)
            .sortedBy { ex -> lastPerformedDateByExercise[ex.exerciseName] ?: "" }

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

        return circuitA.map { it.toPlan() } to circuitB.map { it.toPlan() }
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

    fun ExerciseBaselineEntity.toPlan(): CircuitExercisePlan {
        val timed = isTimeBased || ExerciseClassifier.isTimeBasedExercise(exerciseName)
        val duration = if (timed) {
            if (defaultDurationSec > 0) defaultDurationSec else 60
        } else {
            defaultDurationSec
        }
        return CircuitExercisePlan(
            exerciseName = exerciseName,
            muscleGroup = muscleGroup,
            equipment = equipment,
            weightLbs = lastWeightLbs,
            reps = targetReps.coerceAtLeast(1),
            isBodyweight = isBodyweight,
            isTimeBased = timed,
            durationSeconds = duration
        )
    }
}
