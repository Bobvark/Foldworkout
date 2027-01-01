package com.foldworkout.app.data.ai

import com.foldworkout.app.data.local.entity.ConflictPairEntity
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.data.local.entity.WorkoutLogEntity
import com.foldworkout.app.domain.logic.CardioGenerator
import com.foldworkout.app.domain.model.CardioMachine
import com.foldworkout.app.domain.model.CardioPlan
import com.foldworkout.app.domain.model.CircuitExercisePlan
import com.foldworkout.app.domain.model.WorkoutIntensity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.time.LocalDate
import java.util.concurrent.TimeUnit

@Serializable
data class AiNextWorkoutResponse(
    val circuitA: List<CircuitExercisePlan>,
    val circuitB: List<CircuitExercisePlan>,
    val cardio: CardioPlan
)

class LlmWorkoutService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun generateNextWorkout(
        provider: String,
        apiKey: String,
        recentLogs: List<WorkoutLogEntity>,
        baselines: List<ExerciseBaselineEntity>,
        conflicts: List<ConflictPairEntity>,
        targetCardioSeconds: Int = 600,
        intensity: WorkoutIntensity = WorkoutIntensity.MEDIUM
    ): Result<AiNextWorkoutResponse> = withContext(Dispatchers.IO) {
        runCatching {
            require(apiKey.isNotBlank()) { "Missing API key for $provider" }
            val prompt = buildPrompt(recentLogs, baselines, conflicts, targetCardioSeconds, intensity)
            val rawText = if (provider.equals("CLAUDE", ignoreCase = true)) {
                callClaude(apiKey, prompt)
            } else {
                callGemini(apiKey, prompt)
            }
            val cleaned = extractJsonObject(rawText)
            val parsed = json.decodeFromString(AiNextWorkoutResponse.serializer(), cleaned)
            require(parsed.circuitA.size == 3 && parsed.circuitB.size == 3) {
                "AI response must contain 3 exercises in Circuit A and 3 in Circuit B"
            }
            parsed.copy(cardio = CardioGenerator.enforceKneeFriendlyRule(parsed.cardio))
        }
    }

    private fun buildPrompt(
        recentLogs: List<WorkoutLogEntity>,
        baselines: List<ExerciseBaselineEntity>,
        conflicts: List<ConflictPairEntity>,
        targetCardioSeconds: Int,
        intensity: WorkoutIntensity
    ): String {
        val today = LocalDate.now()
        val todayEpoch = today.toEpochDay()
        val blacklisted = baselines.filter { it.isBlacklisted }.map { it.exerciseName }
        val activeSkips = baselines.filter { (it.skipUntilEpochDay ?: 0L) > todayEpoch }
            .map { "${it.exerciseName} (until ${LocalDate.ofEpochDay(it.skipUntilEpochDay!!)})" }
        val realLogs = recentLogs.filter { it.circuitLabel == "A" || it.circuitLabel == "B" }
        val lastDoneByEx = realLogs.groupBy { it.exerciseName }
            .mapValues { (_, list) -> list.maxOf { it.date } }
        val sortedByNovelty = baselines.filter {
            !it.isBlacklisted && (it.skipUntilEpochDay ?: 0L) <= todayEpoch && it.muscleGroup != "Cardio"
        }.sortedBy { lastDoneByEx[it.exerciseName] ?: "" }

        val available = sortedByNovelty.take(60).map {
            buildJsonObject {
                put("name", JsonPrimitive(it.exerciseName))
                put("muscle", JsonPrimitive(it.muscleGroup))
                put("weightLbs", JsonPrimitive(it.lastWeightLbs))
                put("reps", JsonPrimitive(it.targetReps))
                put("lastDone", JsonPrimitive(lastDoneByEx[it.exerciseName] ?: "NEVER"))
            }
        }
        val compactLogs = recentLogs.take(40).map {
            buildJsonObject {
                put("date", JsonPrimitive(it.date))
                put("ex", JsonPrimitive(it.exerciseName))
                put("lbs", JsonPrimitive(it.weightLbs))
                put("reps", JsonPrimitive(it.reps))
            }
        }
        val conflictList = conflicts.map { "${it.exerciseA} <-> ${it.exerciseB}" }
        val latestDate = recentLogs.maxOfOrNull { it.date }
        val lastSessionExercises = recentLogs.filter { it.date == latestDate }.map { it.exerciseName }.toSet()
        val lastSessionMuscles = baselines
            .filter { it.exerciseName in lastSessionExercises && it.muscleGroup != "Cardio" }
            .map { it.muscleGroup }
            .distinct()

        val availableEquipment = listOf(
            "Mikolo Half Squat Rack with Pull-Up Bar & Landmine Attachment",
            "Olympic/Long Barbell & Weight Plates + EZ-Bar (Curl Bar) with Plates",
            "Adjustable Dumbbells (pair), 2 Plate-Loaded Dumbbell Handles, 2x 12 lb Dumbbells, 1x 20 lb & 1x 25 lb Single Dumbbells",
            "Flat/Incline/Decline Adjustable Bench + Decline/Incline Sit-Up Bench",
            "Pacific Fitness Multi-Gym (Lat Pulldown, Low Cable Row, Pec Deck/Fly, Machine Chest Press, Leg Extension)",
            "Resistance Bands, Dip Belt & Foam Roller",
            "Cardio: Precor Elliptical, Marcy Spin Bike, MaxiClimber XL, Rowing Machine, Bowflex Max Trainer, Sole Treadmill, Jump Rope, Everlast Punching Bag"
        )

        val intensityRule = when (intensity) {
            WorkoutIntensity.EASY -> "EASY / RECOVERY MODE (user is sick or sore): Lighten weights by ~15% (rounded to 2.5 lb), pick simple single-joint and bodyweight/core movements, and keep cardio gentle."
            WorkoutIntensity.MEDIUM -> "MEDIUM MODE (normal): Use standard baseline working weights and balanced exercise variety."
            WorkoutIntensity.HARD -> "HARD MODE (feeling great): Pick complex compound multi-muscle lifts (squats, deadlifts, presses, rows, pull-ups, landmine, thrusters, etc.) with slightly heavier weights (+2.5 to +5 lbs over baseline)."
        }

        val payload = buildJsonObject {
            put("today", JsonPrimitive(today.toString()))
            put("requestedIntensity", JsonPrimitive(intensity.name))
            put("userHomeGymEquipment", JsonArray(availableEquipment.map { JsonPrimitive(it) }))
            put("recentLogs2Weeks", JsonArray(compactLogs))
            put("avoidOrDeprioritizeMusclesWorkedLastSession", JsonArray(lastSessionMuscles.map { JsonPrimitive(it) }))
            put("availableExercises", JsonArray(available))
            put("conflictPairsNeverPairInSameCircuit", JsonArray(conflictList.map { JsonPrimitive(it) }))
            put("blacklistedExercises", JsonArray(blacklisted.map { JsonPrimitive(it) }))
            put("injurySkippedExercises", JsonArray(activeSkips.map { JsonPrimitive(it) }))
            put("cardioTargetDurationSeconds", JsonPrimitive(targetCardioSeconds))
            put("cardioMachines", JsonArray(CardioMachine.entries.map { JsonPrimitive(it.displayName) }))
        }

        return """
            You are an expert strength & conditioning coach. Generate the user's NEXT workout as STRICT JSON ONLY (no markdown fences, no commentary).
            Rules:
            0. INTENSITY MODE: $intensityRule
            1. Pick 3 exercises for circuitA and 3 exercises for circuitB from availableExercises.
            2. NOVELTY RULE: Prioritize exercises where lastDone is "NEVER" (or the oldest date) so the user cycles through all exercises before repeating any!
            3. NEVER put two exercises from conflictPairsNeverPairInSameCircuit in the same circuit.
            4. MUSCLE ROTATION RULE: Prioritize muscle groups NOT in avoidOrDeprioritizeMusclesWorkedLastSession so tomorrow hits fresh muscles.
            5. Use progressive overload or appropriate working weights (in lbs) and reps based on availableExercises and recentLogs2Weeks.
            6. Pick 1 cardio machine from cardioMachines and build a structured interval plan (WARM_UP -> intervals -> COOL_DOWN) totaling roughly cardioTargetDurationSeconds seconds so the user progresses gradually. For MaxiClimber XL, keep resistanceCue fixed at "5/10" and use Full Steps, Half Steps, and Short Steps at faster or slower paces in speedCue.
            7. KNEE-FRIENDLY RULE: If machineName is "Treadmill (with incline)", cap SPRINT/JOG intervals to <= 45 seconds paired with WALK/RECOVERY incline intervals.
            8. Output exact JSON schema:
            {
              "circuitA": [{"exerciseName":"...","muscleGroup":"...","equipment":"...","weightLbs":0.0,"reps":10,"isBodyweight":false,"isTimeBased":false,"durationSeconds":0}],
              "circuitB": [...3 items...],
              "cardio": {
                "machineName":"...",
                "totalDurationSeconds":1200,
                "kneeFriendlyNote":"...",
                "intervals":[{"label":"...","phase":"WARM_UP|SPRINT|JOG|WALK|CLIMB|RECOVERY|COOL_DOWN","durationSeconds":180,"speedCue":"...","inclineCue":"...","resistanceCue":"..."}]
              }
            }
            User Data:
            $payload
        """.trimIndent()
    }

    private fun callGemini(apiKey: String, prompt: String): String {
        val bodyJson = buildJsonObject {
            put("contents", buildJsonArray {
                add(buildJsonObject {
                    put("parts", buildJsonArray {
                        add(buildJsonObject { put("text", JsonPrimitive(prompt)) })
                    })
                })
            })
            put("generationConfig", buildJsonObject {
                put("responseMimeType", JsonPrimitive("application/json"))
            })
        }
        val models = listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.0-flash")
        var lastError = "Gemini unavailable"
        for (model in models) {
            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
                .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                val respStr = resp.body?.string().orEmpty()
                if (resp.isSuccessful) {
                    val root = json.parseToJsonElement(respStr).jsonObject
                    return root["candidates"]?.jsonArray
                        ?.firstOrNull()?.jsonObject
                        ?.get("content")?.jsonObject
                        ?.get("parts")?.jsonArray
                        ?.firstOrNull()?.jsonObject
                        ?.get("text")?.jsonPrimitive?.content
                        ?: error("Empty Gemini response")
                }
                lastError = "HTTP ${resp.code}"
                if (resp.code != 503 && resp.code != 429) {
                    error("Gemini API error ${resp.code}")
                }
                Thread.sleep(1000L)
            }
        }
        error("Gemini temporarily busy ($lastError)")
    }

    private fun callClaude(apiKey: String, prompt: String): String {
        val bodyJson = buildJsonObject {
            put("model", JsonPrimitive("claude-sonnet-4-20250514"))
            put("max_tokens", JsonPrimitive(2048))
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", JsonPrimitive("user"))
                    put("content", JsonPrimitive(prompt))
                })
            })
        }
        val req = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .addHeader("x-api-key", apiKey)
            .addHeader("anthropic-version", "2023-06-01")
            .addHeader("content-type", "application/json")
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        client.newCall(req).execute().use { resp ->
            val respStr = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) error("Claude API error ${resp.code}: $respStr")
            val root = json.parseToJsonElement(respStr).jsonObject
            return root["content"]?.jsonArray
                ?.firstOrNull()?.jsonObject
                ?.get("text")?.jsonPrimitive?.content
                ?: error("Empty Claude response")
        }
    }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return trimmed.substring(start, end + 1)
        }
        return trimmed
    }
}
