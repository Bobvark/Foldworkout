package com.foldworkout.app.domain.logic

import android.content.Context
import com.foldworkout.app.domain.model.ExerciseMediaEntry
import com.foldworkout.app.domain.model.ExerciseMediaManifest
import kotlinx.serialization.json.Json

class MediaManifestRepository(context: Context) {

    private val json = Json { ignoreUnknownKeys = true }
    private val manifest: ExerciseMediaManifest = runCatching {
        context.assets.open("exercise_media_map.json").bufferedReader().use { reader ->
            json.decodeFromString<ExerciseMediaManifest>(reader.readText())
        }
    }.getOrDefault(ExerciseMediaManifest())

    fun hasMedia(exerciseName: String): Boolean {
        return !getMediaForExercise(exerciseName).asset.isNullOrBlank()
    }

    fun getMediaForExercise(exerciseName: String): ExerciseMediaEntry {
        manifest.exercises[exerciseName]?.let { return it }
        // Case-insensitive match
        manifest.exercises.entries.firstOrNull {
            it.key.equals(exerciseName, ignoreCase = true)
        }?.value?.let { return it }

        // Default step-by-step form cues fallback
        return ExerciseMediaEntry(
            asset = null,
            cues = defaultCuesFor(exerciseName)
        )
    }

    private fun defaultCuesFor(name: String): List<String> {
        val lower = name.lowercase()
        return when {
            lower.contains("press") -> listOf(
                "Brace core and set shoulder blades stable.",
                "Lower weight with a 2-second controlled eccentric.",
                "Press smoothly without locking joints aggressively."
            )
            lower.contains("row") || lower.contains("pull") -> listOf(
                "Initiate the pull by depressing and retracting shoulder blades.",
                "Drive elbows back smoothly without using torso momentum.",
                "Control the return to a full stretch."
            )
            lower.contains("squat") || lower.contains("lunge") -> listOf(
                "Keep chest proud, core braced, and knees tracking over toes.",
                "Control the descent to comfortable depth.",
                "Drive evenly through mid-foot and heel to stand."
            )
            lower.contains("curl") -> listOf(
                "Pin elbows at your sides and keep wrists neutral.",
                "Curl smoothly without swinging shoulders.",
                "Lower under control for 2 seconds."
            )
            else -> listOf(
                "Set stable posture and brace your core before starting.",
                "Move through a controlled range of motion.",
                "Breathe out on exertion and maintain steady tempo."
            )
        }
    }
}
