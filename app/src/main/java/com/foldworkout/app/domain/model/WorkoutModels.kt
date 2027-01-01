package com.foldworkout.app.domain.model

import kotlinx.serialization.Serializable

enum class WorkoutIntensity(val title: String, val subtitle: String) {
    EASY("Easy", "Sick / sore / light — lighter weights, simple & bodyweight moves"),
    MEDIUM("Medium", "Normal — standard baseline weights & full variety"),
    HARD("Hard", "Feeling great — complex multi-muscle lifts & heavier weights")
}

@Serializable
data class CircuitExercisePlan(
    val exerciseName: String,
    val muscleGroup: String,
    val equipment: String,
    val weightLbs: Double,
    val reps: Int,
    val isBodyweight: Boolean = false,
    val isTimeBased: Boolean = false,
    val durationSeconds: Int = 0
)

enum class CardioMachine(val displayName: String, val shortName: String) {
    PRECOR_ELLIPTICAL("Precor Elliptical (with incline)", "Precor Elliptical"),
    STATIONARY_BIKE("Stationary Bike", "Stationary Bike"),
    MAXICLIMBER_XL("MaxiClimber XL", "MaxiClimber XL"),
    ROWING_MACHINE("Rowing Machine", "Rowing Machine"),
    BOWFLEX_MAX_TRAINER("Bowflex Max Trainer (Stair Climber)", "Bowflex Max Trainer"),
    TREADMILL("Treadmill (with incline)", "Treadmill"),
    JUMP_ROPE("Jump Rope", "Jump Rope"),
    PUNCHING_BAG("Punching Bag", "Punching Bag")
}

@Serializable
enum class CardioPhase(val badgeText: String) {
    WARM_UP("WARM UP"),
    SPRINT("SPRINT"),
    JOG("JOG"),
    WALK("WALK"),
    CLIMB("CLIMB"),
    RECOVERY("RECOVERY"),
    COOL_DOWN("COOL DOWN")
}

@Serializable
data class CardioInterval(
    val label: String,
    val phase: CardioPhase,
    val durationSeconds: Int,
    val speedCue: String = "",
    val inclineCue: String = "",
    val resistanceCue: String = ""
)

@Serializable
data class CardioPlan(
    val machineName: String,
    val totalDurationSeconds: Int,
    val kneeFriendlyNote: String = "",
    val intervals: List<CardioInterval>
)

@Serializable
data class ExerciseMediaEntry(
    val asset: String? = null,
    val cues: List<String> = emptyList()
)

@Serializable
data class ExerciseMediaManifest(
    val exercises: Map<String, ExerciseMediaEntry> = emptyMap()
)
