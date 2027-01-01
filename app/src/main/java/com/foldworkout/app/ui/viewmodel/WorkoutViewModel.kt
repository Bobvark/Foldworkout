package com.foldworkout.app.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.health.connect.client.records.ExerciseSessionRecord
import com.foldworkout.app.FoldWorkoutApp
import com.foldworkout.app.data.ai.ApiKeyStore
import com.foldworkout.app.data.ai.LlmWorkoutService
import com.foldworkout.app.data.backup.BackupManager
import com.foldworkout.app.data.backup.BackupReminderWorker
import com.foldworkout.app.data.health.HealthConnectManager
import com.foldworkout.app.data.health.WatchVitalsSnapshot
import com.foldworkout.app.data.sync.DailySyncWorker
import com.foldworkout.app.data.sync.ServerSyncClient
import com.foldworkout.app.data.local.entity.AppSettingsEntity
import com.foldworkout.app.data.local.entity.ConflictPairEntity
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.data.local.entity.PlannedWorkoutEntity
import com.foldworkout.app.data.local.entity.WorkoutAlarmEntity
import com.foldworkout.app.data.local.entity.WorkoutLogEntity
import com.foldworkout.app.domain.logic.CardioGenerator
import com.foldworkout.app.domain.logic.ExerciseClassifier
import com.foldworkout.app.domain.logic.FitbodCsvImporter
import com.foldworkout.app.domain.logic.MediaManifestRepository
import com.foldworkout.app.domain.logic.MockSeedGenerator
import com.foldworkout.app.domain.logic.RoastGenerator
import com.foldworkout.app.domain.logic.WorkoutGenerator
import com.foldworkout.app.domain.model.CardioPlan
import com.foldworkout.app.domain.model.CircuitExercisePlan
import com.foldworkout.app.domain.model.WorkoutIntensity
import com.foldworkout.app.domain.model.ExerciseMediaEntry
import com.foldworkout.app.service.CardioTimerService
import com.foldworkout.app.service.CardioTimerState
import com.foldworkout.app.service.CardioTimerStateHolder
import com.foldworkout.app.service.MediaControlHelper
import com.foldworkout.app.service.PhoneWearSyncManager
import com.foldworkout.app.service.WearActionBus
import com.foldworkout.app.service.WorkoutAlarmReceiver
import com.foldworkout.app.service.WorkoutAlarmScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate

enum class WorkoutStage {
    INTENSITY_PICKER,
    STRENGTH,
    CARDIO_READY,
    CARDIO_ACTIVE,
    FINISHED
}

data class ActiveSessionState(
    val isLoading: Boolean = true,
    val circuitA: List<CircuitExercisePlan> = emptyList(),
    val circuitB: List<CircuitExercisePlan> = emptyList(),
    val cardioPlan: CardioPlan = CardioGenerator.generateRandomPlan(),
    val activeCircuit: Char = 'A',
    val currentRound: Int = 1,
    val currentExerciseIndex: Int = 0,
    val stage: WorkoutStage = WorkoutStage.STRENGTH,
    val planSource: String = "LOCAL",
    val statusMessage: String? = null,
    val isGeneratingNextWorkout: Boolean = false,
    val nextWorkoutSetupItems: List<String> = emptyList()
) {
    val activeExercises: List<CircuitExercisePlan>
        get() = if (activeCircuit == 'A') circuitA else circuitB

    val currentExercise: CircuitExercisePlan?
        get() = activeExercises.getOrNull(currentExerciseIndex)

    val completedSetsCount: Int
        get() {
            val circuitOffset = if (activeCircuit == 'B') 9 else 0
            val roundOffset = (currentRound - 1) * 3
            return (circuitOffset + roundOffset + currentExerciseIndex).coerceIn(0, 18)
        }
}

class WorkoutViewModel(application: Application) : AndroidViewModel(application) {

    private val db = (application as FoldWorkoutApp).database
    private val json = Json { ignoreUnknownKeys = true }
    private val mediaRepo = MediaManifestRepository(application)
    private val backupManager = BackupManager(application, db)
    private val apiKeyStore = ApiKeyStore(application)
    private val llmService = LlmWorkoutService()
    private val healthConnectManager = HealthConnectManager(application)
    private val serverSyncClient = ServerSyncClient(application, db)
    private var sessionStartInstant: Instant = Instant.now()

    private val _session = MutableStateFlow(ActiveSessionState())
    val session: StateFlow<ActiveSessionState> = _session.asStateFlow()

    val cardioTimerState: StateFlow<CardioTimerState> = CardioTimerStateHolder.state

    val baselines: StateFlow<List<ExerciseBaselineEntity>> = db.exerciseBaselineDao()
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentLogs: StateFlow<List<WorkoutLogEntity>> = db.workoutLogDao()
        .observeRecent(200)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conflicts: StateFlow<List<ConflictPairEntity>> = db.conflictDao()
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettingsEntity?> = db.appSettingsDao()
        .observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val alarms: StateFlow<List<WorkoutAlarmEntity>> = db.workoutAlarmDao()
        .observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _geminiKey = MutableStateFlow(apiKeyStore.getGeminiKey())
    val geminiKey: StateFlow<String> = _geminiKey.asStateFlow()

    private val _claudeKey = MutableStateFlow(apiKeyStore.getClaudeKey())
    val claudeKey: StateFlow<String> = _claudeKey.asStateFlow()

    private val _serverUrl = MutableStateFlow(apiKeyStore.getServerUrl())
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private val _serverToken = MutableStateFlow(apiKeyStore.getServerToken())
    val serverToken: StateFlow<String> = _serverToken.asStateFlow()

    private val _healthConnectAvailable = MutableStateFlow(healthConnectManager.isAvailable())
    val healthConnectAvailable: StateFlow<Boolean> = _healthConnectAvailable.asStateFlow()

    private val _healthConnectGranted = MutableStateFlow(false)
    val healthConnectGranted: StateFlow<Boolean> = _healthConnectGranted.asStateFlow()

    private val _watchHeartRateBpm = MutableStateFlow<Long?>(null)
    val watchHeartRateBpm: StateFlow<Long?> = _watchHeartRateBpm.asStateFlow()

    private val _watchVitals = MutableStateFlow(WatchVitalsSnapshot())
    val watchVitals: StateFlow<WatchVitalsSnapshot> = _watchVitals.asStateFlow()

    data class SetHistoryEntry(
        val circuit: Char,
        val round: Int,
        val exerciseIndex: Int,
        val stage: WorkoutStage,
        val insertedLogId: Long
    )

    private val setHistoryStack = mutableListOf<SetHistoryEntry>()
    private val _canStepBack = MutableStateFlow(false)
    val canStepBack: StateFlow<Boolean> = _canStepBack.asStateFlow()

    init {
        viewModelScope.launch {
            initializeAppData()
            refreshHealthConnectStatus()
            DailySyncWorker.scheduleIfConfigured(getApplication(), _serverUrl.value)
        }
        viewModelScope.launch {
            while (true) {
                if (_healthConnectGranted.value) {
                    val snap = healthConnectManager.readVitalsSnapshot()
                    _watchVitals.value = snap
                    _watchHeartRateBpm.value = snap.latestBpm
                }
                delay(60_000L)
            }
        }
        viewModelScope.launch {
            _session.collect { state ->
                if (!state.isLoading) {
                    PhoneWearSyncManager.pushState(getApplication(), state)
                }
            }
        }
        viewModelScope.launch {
            WearActionBus.actions.collect { action ->
                when (action) {
                    "WEIGHT_MINUS_5" -> adjustWeight(-5.0)
                    "WEIGHT_PLUS_5" -> adjustWeight(5.0)
                    "REPS_MINUS_1" -> adjustReps(-1)
                    "REPS_PLUS_1" -> adjustReps(1)
                    "DONE_SET" -> completeCurrentSet()
                    "CARDIO_START" -> startCardioTimer()
                    "CARDIO_TOGGLE_PAUSE" -> toggleCardioPause()
                    "CARDIO_NEXT" -> nextCardioInterval()
                    "CARDIO_QUIT_EARLY" -> quitCardioEarlyAndSave()
                    "CARDIO_SKIP" -> skipCardioAndFinish()
                    "CARDIO_FINISH" -> finishWorkout(cardioCompleted = true)
                    "REQUEST_SYNC" -> PhoneWearSyncManager.pushState(getApplication(), _session.value)
                }
            }
        }
    }

    fun refreshHealthConnectStatus() {
        viewModelScope.launch {
            _healthConnectAvailable.value = healthConnectManager.isAvailable()
            _healthConnectGranted.value = healthConnectManager.hasAllPermissions()
            if (_healthConnectGranted.value) {
                val snap = healthConnectManager.readVitalsSnapshot()
                _watchVitals.value = snap
                _watchHeartRateBpm.value = snap.latestBpm
            }
        }
    }

    private suspend fun initializeAppData() {
        val existingSettings = db.appSettingsDao().get()
        if (existingSettings == null) {
            db.appSettingsDao().upsert(AppSettingsEntity())
        }
        val (seedBaselines, seedLogs) = MockSeedGenerator.generateMockSeed()
        if (db.exerciseBaselineDao().count() == 0) {
            db.exerciseBaselineDao().upsertAll(seedBaselines)
            db.workoutLogDao().insertAll(seedLogs)
            val s = db.appSettingsDao().get() ?: AppSettingsEntity()
            db.appSettingsDao().upsert(s.copy(csvSeeded = true))
        } else {
            seedBaselines.forEach { seed ->
                if (db.exerciseBaselineDao().getByName(seed.exerciseName) == null) {
                    db.exerciseBaselineDao().upsert(seed)
                }
            }
            if (existingSettings?.csvSeeded == false) {
                db.appSettingsDao().upsert(existingSettings.copy(csvSeeded = true))
            }
        }
        loadOrCreateSession()
    }

    private suspend fun loadOrCreateSession() {
        val planned = db.plannedWorkoutDao().getCurrent()
        if (planned != null) {
            val a = runCatching {
                json.decodeFromString(ListSerializer(CircuitExercisePlan.serializer()), planned.circuitAJson)
            }.getOrDefault(emptyList()).map { normalizeTimed(it) }
            val b = runCatching {
                json.decodeFromString(ListSerializer(CircuitExercisePlan.serializer()), planned.circuitBJson)
            }.getOrDefault(emptyList()).map { normalizeTimed(it) }
            val c = runCatching {
                json.decodeFromString(CardioPlan.serializer(), planned.cardioJson)
            }.getOrElse { CardioGenerator.generateRandomPlan() }

            if (a.isNotEmpty() && b.isNotEmpty()) {
                _session.value = ActiveSessionState(
                    isLoading = false,
                    circuitA = a,
                    circuitB = b,
                    cardioPlan = c,
                    planSource = planned.source
                )
                return
            }
        }
        _session.value = ActiveSessionState(
            isLoading = false,
            stage = WorkoutStage.INTENSITY_PICKER
        )
    }

    fun generateWorkoutForIntensity(intensity: WorkoutIntensity) {
        viewModelScope.launch {
            _session.value = _session.value.copy(
                isLoading = true,
                statusMessage = "Building ${intensity.title} workout..."
            )
            sessionStartInstant = Instant.now()
            val appSettings = db.appSettingsDao().get() ?: AppSettingsEntity()
            val baseCardioSec = appSettings.cardioTargetSeconds
            val adjustedCardioSec = when (intensity) {
                WorkoutIntensity.EASY -> (baseCardioSec * 0.75).toInt().coerceAtLeast(300)
                WorkoutIntensity.MEDIUM -> baseCardioSec
                WorkoutIntensity.HARD -> (baseCardioSec * 1.15).toInt().coerceAtMost(1800)
            }

            val provider = appSettings.aiProvider
            val key = if (provider.equals("CLAUDE", ignoreCase = true)) {
                apiKeyStore.getClaudeKey()
            } else {
                apiKeyStore.getGeminiKey()
            }

            val sinceDate = LocalDate.now().minusDays(14).toString()
            val twoWeekLogs = db.workoutLogDao().getLogsSince(sinceDate)
            val allBaselines = db.exerciseBaselineDao().getAll()
            val allConflicts = db.conflictDao().getAll()

            val aiResult = if (key.isNotBlank()) {
                llmService.generateNextWorkout(
                    provider = provider,
                    apiKey = key,
                    recentLogs = twoWeekLogs,
                    baselines = allBaselines,
                    conflicts = allConflicts,
                    targetCardioSeconds = adjustedCardioSec,
                    intensity = intensity
                )
            } else {
                Result.failure(IllegalStateException("No API key"))
            }

            if (aiResult.isSuccess) {
                val next = aiResult.getOrThrow()
                val normA = next.circuitA.map { normalizeTimed(it) }
                val normB = next.circuitB.map { normalizeTimed(it) }
                persistPlannedWorkout(normA, normB, next.cardio, "AI_${provider}_${intensity.name}")
                CardioTimerStateHolder.reset()
                _session.value = ActiveSessionState(
                    isLoading = false,
                    circuitA = normA,
                    circuitB = normB,
                    cardioPlan = next.cardio,
                    stage = WorkoutStage.STRENGTH,
                    planSource = "AI_${provider}_${intensity.name}",
                    statusMessage = "${intensity.title} workout ready!"
                )
            } else {
                val todayEpoch = LocalDate.now().toEpochDay()
                val available = db.exerciseBaselineDao().getAvailableStrengthExercises(todayEpoch)
                val lastDoneMap = buildRealLastDoneMap(includeCurrentSession = true)
                val recentMuscles = twoWeekLogs
                    .filter { it.date == twoWeekLogs.maxOfOrNull { l -> l.date } && (it.circuitLabel == "A" || it.circuitLabel == "B") }
                    .mapNotNull { log -> allBaselines.firstOrNull { it.exerciseName == log.exerciseName }?.muscleGroup }
                    .toSet()
                val (a, b) = WorkoutGenerator.generateCircuits(
                    available = available,
                    conflicts = allConflicts,
                    recentlyWorkedMuscles = recentMuscles,
                    lastPerformedDateByExercise = lastDoneMap,
                    mediaFilter = { mediaRepo.hasMedia(it) },
                    intensity = intensity
                )
                val cardio = CardioGenerator.generateRandomPlan(targetDurationSeconds = adjustedCardioSec)
                persistPlannedWorkout(a, b, cardio, "LOCAL_${intensity.name}")
                CardioTimerStateHolder.reset()
                _session.value = ActiveSessionState(
                    isLoading = false,
                    circuitA = a,
                    circuitB = b,
                    cardioPlan = cardio,
                    stage = WorkoutStage.STRENGTH,
                    planSource = "LOCAL_${intensity.name}",
                    statusMessage = "${intensity.title} workout ready!"
                )
            }
            PhoneWearSyncManager.pushState(getApplication(), _session.value)
        }
    }

    private fun normalizeTimed(plan: CircuitExercisePlan): CircuitExercisePlan {
        val timed = plan.isTimeBased || ExerciseClassifier.isTimeBasedExercise(plan.exerciseName)
        return if (timed && plan.durationSeconds <= 0) {
            plan.copy(isTimeBased = true, durationSeconds = 60)
        } else if (timed) {
            plan.copy(isTimeBased = true)
        } else {
            plan
        }
    }

    fun regenerateLocalSession() {
        viewModelScope.launch {
            sessionStartInstant = Instant.now()
            val todayEpoch = LocalDate.now().toEpochDay()
            val available = db.exerciseBaselineDao().getAvailableStrengthExercises(todayEpoch)
            val allConflicts = db.conflictDao().getAll()
            val currentMuscles = (_session.value.circuitA + _session.value.circuitB)
                .map { it.muscleGroup }
                .toSet()
            val lastDoneMap = buildRealLastDoneMap(includeCurrentSession = true)
            val (a, b) = WorkoutGenerator.generateCircuits(
                available = available,
                conflicts = allConflicts,
                recentlyWorkedMuscles = currentMuscles,
                lastPerformedDateByExercise = lastDoneMap,
                mediaFilter = { mediaRepo.hasMedia(it) }
            )
            val targetCardioSec = db.appSettingsDao().get()?.cardioTargetSeconds ?: 600
            val cardio = CardioGenerator.generateRandomPlan(targetDurationSeconds = targetCardioSec)

            persistPlannedWorkout(a, b, cardio, "LOCAL")
            CardioTimerStateHolder.reset()
            _session.value = ActiveSessionState(
                isLoading = false,
                circuitA = a,
                circuitB = b,
                cardioPlan = cardio,
                planSource = "LOCAL"
            )
        }
    }

    private suspend fun buildRealLastDoneMap(includeCurrentSession: Boolean): Map<String, String> {
        val map = db.workoutLogDao().getAll()
            .filter { it.circuitLabel == "A" || it.circuitLabel == "B" }
            .groupBy { it.exerciseName }
            .mapValues { (_, list) -> list.maxOf { it.date } }
            .toMutableMap()
        if (includeCurrentSession) {
            val today = LocalDate.now().toString()
            (_session.value.circuitA + _session.value.circuitB).forEach {
                map[it.exerciseName] = today
            }
        }
        return map
    }

    private suspend fun persistPlannedWorkout(
        circuitA: List<CircuitExercisePlan>,
        circuitB: List<CircuitExercisePlan>,
        cardio: CardioPlan,
        source: String
    ) {
        db.plannedWorkoutDao().upsert(
            PlannedWorkoutEntity(
                id = 1,
                generatedAtEpochMs = System.currentTimeMillis(),
                circuitAJson = json.encodeToString(ListSerializer(CircuitExercisePlan.serializer()), circuitA),
                circuitBJson = json.encodeToString(ListSerializer(CircuitExercisePlan.serializer()), circuitB),
                cardioJson = json.encodeToString(CardioPlan.serializer(), cardio),
                source = source
            )
        )
    }

    fun getMediaForExercise(name: String): ExerciseMediaEntry = mediaRepo.getMediaForExercise(name)

    fun getBaselineForExercise(name: String): ExerciseBaselineEntity? {
        return baselines.value.firstOrNull { it.exerciseName == name }
    }

    fun selectExerciseInActiveCircuit(index: Int) {
        val state = _session.value
        if (index in state.activeExercises.indices) {
            _session.value = state.copy(currentExerciseIndex = index)
        }
    }

    fun adjustWeight(deltaLbs: Double) {
        val current = _session.value.currentExercise ?: return
        setWeightDirect(current.weightLbs + deltaLbs)
    }

    fun setWeightDirect(weightLbs: Double) {
        val state = _session.value
        val current = state.currentExercise ?: return
        val newWeight = weightLbs.coerceAtLeast(0.0)
        val updated = current.copy(weightLbs = newWeight, isBodyweight = newWeight == 0.0)

        updateExerciseInSession(state.activeCircuit, state.currentExerciseIndex, updated)
        viewModelScope.launch {
            db.exerciseBaselineDao().updateWeightAndReps(
                name = updated.exerciseName,
                weightLbs = newWeight,
                reps = updated.reps
            )
        }
    }

    fun adjustReps(delta: Int) {
        val current = _session.value.currentExercise ?: return
        setRepsDirect(current.reps + delta)
    }

    fun setRepsDirect(reps: Int) {
        val state = _session.value
        val current = state.currentExercise ?: return
        val newReps = reps.coerceAtLeast(1)
        val updated = current.copy(reps = newReps)

        updateExerciseInSession(state.activeCircuit, state.currentExerciseIndex, updated)
        viewModelScope.launch {
            db.exerciseBaselineDao().updateWeightAndReps(
                name = updated.exerciseName,
                weightLbs = updated.weightLbs,
                reps = newReps
            )
        }
    }

    fun adjustDuration(deltaSeconds: Int) {
        val state = _session.value
        val current = state.currentExercise ?: return
        val newDuration = (current.durationSeconds + deltaSeconds).coerceAtLeast(10)
        val updated = current.copy(isTimeBased = true, durationSeconds = newDuration)

        updateExerciseInSession(state.activeCircuit, state.currentExerciseIndex, updated)
        viewModelScope.launch {
            db.exerciseBaselineDao().updateDuration(
                name = updated.exerciseName,
                durationSec = newDuration
            )
        }
    }

    private fun updateExerciseInSession(circuit: Char, index: Int, updated: CircuitExercisePlan) {
        val state = _session.value
        if (circuit == 'A') {
            val list = state.circuitA.toMutableList()
            if (index in list.indices) list[index] = updated
            _session.value = state.copy(circuitA = list)
        } else {
            val list = state.circuitB.toMutableList()
            if (index in list.indices) list[index] = updated
            _session.value = state.copy(circuitB = list)
        }
    }

    fun completeCurrentSet() {
        val state = _session.value
        val current = state.currentExercise ?: return
        val today = LocalDate.now().toString()

        viewModelScope.launch {
            val logId = db.workoutLogDao().insert(
                WorkoutLogEntity(
                    date = today,
                    exerciseName = current.exerciseName,
                    reps = current.reps,
                    weightLbs = current.weightLbs,
                    durationSeconds = current.durationSeconds,
                    circuitLabel = state.activeCircuit.toString(),
                    roundNumber = state.currentRound
                )
            )
            setHistoryStack.add(
                SetHistoryEntry(
                    circuit = state.activeCircuit,
                    round = state.currentRound,
                    exerciseIndex = state.currentExerciseIndex,
                    stage = state.stage,
                    insertedLogId = logId
                )
            )
            _canStepBack.value = setHistoryStack.isNotEmpty()
            db.exerciseBaselineDao().updateWeightAndReps(
                name = current.exerciseName,
                weightLbs = current.weightLbs,
                reps = current.reps
            )
        }

        // Advance rotation: A1 -> A2 -> A3, Round 1 -> 2 -> 3, then Circuit B Round 1 -> 2 -> 3
        val nextIndex = state.currentExerciseIndex + 1
        when {
            nextIndex < state.activeExercises.size -> {
                _session.value = state.copy(currentExerciseIndex = nextIndex)
            }
            state.currentRound < 3 -> {
                _session.value = state.copy(
                    currentRound = state.currentRound + 1,
                    currentExerciseIndex = 0
                )
            }
            state.activeCircuit == 'A' && state.circuitB.isNotEmpty() -> {
                _session.value = state.copy(
                    activeCircuit = 'B',
                    currentRound = 1,
                    currentExerciseIndex = 0
                )
            }
            else -> {
                _session.value = state.copy(stage = WorkoutStage.CARDIO_READY)
            }
        }
    }

    fun stepBackSet() {
        if (setHistoryStack.isEmpty()) return
        val prev = setHistoryStack.removeAt(setHistoryStack.lastIndex)
        _canStepBack.value = setHistoryStack.isNotEmpty()
        viewModelScope.launch {
            db.workoutLogDao().deleteById(prev.insertedLogId)
        }
        _session.value = _session.value.copy(
            activeCircuit = prev.circuit,
            currentRound = prev.round,
            currentExerciseIndex = prev.exerciseIndex,
            stage = prev.stage,
            statusMessage = "Stepped back to ${prev.circuit}${prev.exerciseIndex + 1} (Round ${prev.round}/3)"
        )
    }

    fun markCantPair(firstExercise: String, secondExercise: String) {
        if (firstExercise == secondExercise) return
        viewModelScope.launch {
            db.conflictDao().insert(ConflictPairEntity.normalized(firstExercise, secondExercise))
            swapExerciseOut(secondExercise, "Saved conflict pair & swapped $secondExercise")
        }
    }

    fun blacklistExercise(exerciseName: String) {
        viewModelScope.launch {
            db.exerciseBaselineDao().setBlacklisted(exerciseName, true)
            swapExerciseOut(exerciseName, "Blacklisted $exerciseName")
        }
    }

    fun skipExerciseForWeeks(exerciseName: String, weeks: Int) {
        val skipUntil = LocalDate.now().plusWeeks(weeks.toLong()).toEpochDay()
        viewModelScope.launch {
            db.exerciseBaselineDao().setSkipUntil(exerciseName, skipUntil)
            swapExerciseOut(exerciseName, "Postponed $exerciseName for $weeks wk(s)")
        }
    }

    fun replaceExerciseAt(circuit: Char, index: Int, replacement: ExerciseBaselineEntity) {
        val plan = with(WorkoutGenerator) { replacement.toPlan() }
        updateExerciseInSession(circuit, index, plan)
        val state = _session.value
        _session.value = state.copy(statusMessage = "Swapped to ${replacement.exerciseName}")
        viewModelScope.launch {
            persistPlannedWorkout(state.circuitA, state.circuitB, state.cardioPlan, state.planSource)
        }
    }

    private suspend fun swapExerciseOut(targetName: String, message: String) {
        val state = _session.value
        val todayEpoch = LocalDate.now().toEpochDay()
        val available = db.exerciseBaselineDao().getAvailableStrengthExercises(todayEpoch)
        val allConflicts = db.conflictDao().getAll()

        val inA = state.circuitA.indexOfFirst { it.exerciseName == targetName }
        val inB = state.circuitB.indexOfFirst { it.exerciseName == targetName }

        if (inA >= 0) {
            val replacement = WorkoutGenerator.pickReplacementExercise(
                available = available,
                currentCircuitNames = state.circuitA.map { it.exerciseName },
                otherCircuitNames = state.circuitB.map { it.exerciseName },
                conflicts = allConflicts,
                preferredMuscleGroup = state.circuitA[inA].muscleGroup
            )
            if (replacement != null) {
                val updated = state.circuitA.toMutableList().apply { set(inA, replacement) }
                _session.value = state.copy(circuitA = updated, statusMessage = message)
            }
        } else if (inB >= 0) {
            val replacement = WorkoutGenerator.pickReplacementExercise(
                available = available,
                currentCircuitNames = state.circuitB.map { it.exerciseName },
                otherCircuitNames = state.circuitA.map { it.exerciseName },
                conflicts = allConflicts,
                preferredMuscleGroup = state.circuitB[inB].muscleGroup
            )
            if (replacement != null) {
                val updated = state.circuitB.toMutableList().apply { set(inB, replacement) }
                _session.value = state.copy(circuitB = updated, statusMessage = message)
            }
        }
    }

    fun rerollCardioMachine() {
        val current = _session.value.cardioPlan.machineName
        val targetSec = settings.value?.cardioTargetSeconds ?: 600
        var next = CardioGenerator.generateRandomPlan(targetDurationSeconds = targetSec)
        repeat(4) {
            if (next.machineName == current) {
                next = CardioGenerator.generateRandomPlan(targetDurationSeconds = targetSec)
            }
        }
        _session.value = _session.value.copy(cardioPlan = next)
    }

    fun startCardioTimer() {
        val s = settings.value ?: AppSettingsEntity()
        val plan = _session.value.cardioPlan
        CardioTimerService.start(
            context = getApplication(),
            plan = plan,
            ttsEnabled = s.ttsEnabled,
            beepsEnabled = s.beepCuesEnabled
        )
        _session.value = _session.value.copy(stage = WorkoutStage.CARDIO_ACTIVE)
    }

    fun toggleCardioPause() {
        CardioTimerService.sendAction(getApplication(), CardioTimerService.ACTION_TOGGLE_PAUSE)
    }

    fun nextCardioInterval() {
        CardioTimerService.sendAction(getApplication(), CardioTimerService.ACTION_NEXT)
    }

    fun skipCardioAndFinish() {
        CardioTimerService.sendAction(getApplication(), CardioTimerService.ACTION_SKIP)
        finishWorkout(cardioCompleted = false, cardioElapsedOverride = 0)
    }

    fun quitCardioEarlyAndSave() {
        val elapsed = cardioTimerState.value.totalElapsedSeconds.coerceAtLeast(60)
        CardioTimerService.sendAction(getApplication(), CardioTimerService.ACTION_SKIP)
        finishWorkout(cardioCompleted = false, cardioElapsedOverride = elapsed)
    }

    fun finishWorkout(cardioCompleted: Boolean = true, cardioElapsedOverride: Int? = null) {
        val state = _session.value
        val today = LocalDate.now().toString()
        val endInstant = Instant.now()

        viewModelScope.launch {
            _session.value = state.copy(
                stage = WorkoutStage.FINISHED,
                isGeneratingNextWorkout = true,
                statusMessage = "Saving workout & preparing next session..."
            )

            val currentSettings = db.appSettingsDao().get() ?: AppSettingsEntity()
            val loggedCardioSeconds = when {
                cardioCompleted -> cardioTimerState.value.totalElapsedSeconds.takeIf { it > 0 }
                    ?: state.cardioPlan.totalDurationSeconds
                (cardioElapsedOverride ?: 0) > 0 -> cardioElapsedOverride!!
                else -> 0
            }

            var nextCardioTarget = currentSettings.cardioTargetSeconds
            if (loggedCardioSeconds > 0) {
                db.workoutLogDao().insert(
                    WorkoutLogEntity(
                        date = today,
                        exerciseName = state.cardioPlan.machineName,
                        reps = 0,
                        weightLbs = 0.0,
                        durationSeconds = loggedCardioSeconds,
                        circuitLabel = if (cardioCompleted) "Cardio" else "Cardio (Quit Early)",
                        roundNumber = 1
                    )
                )
                // Adaptive progression: remember how far the user made it and nudge +60s next time
                nextCardioTarget = (loggedCardioSeconds + 60).coerceIn(300, 1800)
                db.appSettingsDao().upsert(currentSettings.copy(cardioTargetSeconds = nextCardioTarget))
            }

            // Sync workout to Google Health / Samsung Health via Health Connect
            if (_healthConnectGranted.value) {
                val exType = if (loggedCardioSeconds > 0 && state.cardioPlan.machineName.contains("Punching Bag", true)) {
                    ExerciseSessionRecord.EXERCISE_TYPE_BOXING
                } else {
                    ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING
                }
                healthConnectManager.writeExerciseSession(
                    title = "4Lifting (${state.cardioPlan.machineName})",
                    startTime = sessionStartInstant,
                    endTime = endInstant,
                    exerciseType = exType
                )
            }

            // Auto-push workout, baselines & watch vitals to Companion Web Server if configured
            val url = apiKeyStore.getServerUrl()
            val token = apiKeyStore.getServerToken()
            var uploadMsg = "Workout saved!"
            if (url.isNotBlank()) {
                val snap = if (_healthConnectGranted.value) healthConnectManager.readVitalsSnapshot() else _watchVitals.value
                val pushRes = serverSyncClient.pushToServer(url, token, snap)
                uploadMsg = if (pushRes.isSuccess) {
                    "Stats uploaded to server & watch closed."
                } else {
                    "Saved locally (server upload failed: ${pushRes.exceptionOrNull()?.message})."
                }
            } else {
                uploadMsg = "Workout saved & watch closed."
            }

            // Close watch app and clear current planned workout so tomorrow prompts Easy / Med / Hard
            PhoneWearSyncManager.closeWatchApp(getApplication())
            db.plannedWorkoutDao().deleteAll()

            _session.value = _session.value.copy(
                isGeneratingNextWorkout = false,
                nextWorkoutSetupItems = emptyList(),
                statusMessage = uploadMsg
            )
        }
    }

    fun startNextSessionNow() {
        viewModelScope.launch {
            CardioTimerStateHolder.reset()
            _session.value = ActiveSessionState(
                isLoading = false,
                stage = WorkoutStage.INTENSITY_PICKER
            )
        }
    }

    private fun buildSetupChecklist(exercises: List<CircuitExercisePlan>): List<String> {
        return exercises
            .filter { !it.isBodyweight && it.weightLbs > 0.0 }
            .map { ex ->
                val weightStr = if (ex.weightLbs % 1.0 == 0.0) {
                    "${ex.weightLbs.toInt()} lb"
                } else {
                    "${ex.weightLbs} lb"
                }
                val equipLabel = when (ex.equipment) {
                    "Barbell" -> "Straight Bar"
                    "Dumbbell" -> "Dumbbells"
                    "EZ-Bar" -> "EZ-Bar"
                    "Landmine" -> "Landmine"
                    "Cable" -> "Cable Stack"
                    "Machine" -> "Machine Stack"
                    "Plate" -> "Plate"
                    else -> ex.equipment
                }
                "$weightStr $equipLabel (${ex.exerciseName})"
            }
            .distinct()
    }

    fun importFitbodCsv(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { stream ->
                        FitbodCsvImporter.parseCsv(stream)
                    } ?: error("Could not open CSV file")
                }
            }
            result.onSuccess { (logs, importedBaselines) ->
                db.workoutLogDao().insertAll(logs)
                db.exerciseBaselineDao().upsertAll(importedBaselines)
                val cur = db.appSettingsDao().get() ?: AppSettingsEntity()
                db.appSettingsDao().upsert(cur.copy(csvSeeded = true))
                regenerateLocalSession()
                _session.value = _session.value.copy(
                    statusMessage = "Imported ${logs.size} logs & ${importedBaselines.size} exercises"
                )
            }.onFailure { err ->
                _session.value = _session.value.copy(statusMessage = "CSV import failed: ${err.message}")
            }
        }
    }

    fun exportBackup(uri: Uri, asZip: Boolean) {
        viewModelScope.launch {
            backupManager.exportToUri(uri, asZip)
                .onSuccess { count ->
                    _session.value = _session.value.copy(statusMessage = "Backup exported ($count records)")
                }
                .onFailure { err ->
                    _session.value = _session.value.copy(statusMessage = "Backup failed: ${err.message}")
                }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            backupManager.importFromUri(uri)
                .onSuccess { count ->
                    loadOrCreateSession()
                    _session.value = _session.value.copy(statusMessage = "Restored $count records")
                }
                .onFailure { err ->
                    _session.value = _session.value.copy(statusMessage = "Restore failed: ${err.message}")
                }
        }
    }

    fun updateSettings(
        aiProvider: String? = null,
        monthlyBackupReminder: Boolean? = null,
        ttsEnabled: Boolean? = null,
        beepCuesEnabled: Boolean? = null,
        preferredMusicPackage: String? = null
    ) {
        viewModelScope.launch {
            val cur = db.appSettingsDao().get() ?: AppSettingsEntity()
            val updated = cur.copy(
                aiProvider = aiProvider ?: cur.aiProvider,
                monthlyBackupReminder = monthlyBackupReminder ?: cur.monthlyBackupReminder,
                ttsEnabled = ttsEnabled ?: cur.ttsEnabled,
                beepCuesEnabled = beepCuesEnabled ?: cur.beepCuesEnabled,
                preferredMusicPackage = preferredMusicPackage ?: cur.preferredMusicPackage
            )
            db.appSettingsDao().upsert(updated)
            if (monthlyBackupReminder != null) {
                BackupReminderWorker.setEnabled(getApplication(), monthlyBackupReminder)
            }
        }
    }

    fun playOrPauseMusic() {
        val pkg = settings.value?.preferredMusicPackage.orEmpty()
        MediaControlHelper.playOrPause(getApplication(), pkg)
    }

    fun nextMusicTrack() {
        MediaControlHelper.nextTrack(getApplication())
    }

    fun saveGeminiKey(key: String) {
        apiKeyStore.setGeminiKey(key)
        _geminiKey.value = key.trim()
    }

    fun saveClaudeKey(key: String) {
        apiKeyStore.setClaudeKey(key)
        _claudeKey.value = key.trim()
    }

    fun saveServerConfig(url: String, token: String) {
        apiKeyStore.setServerUrl(url)
        apiKeyStore.setServerToken(token)
        _serverUrl.value = apiKeyStore.getServerUrl()
        _serverToken.value = apiKeyStore.getServerToken()
        DailySyncWorker.scheduleIfConfigured(getApplication(), _serverUrl.value)
        _session.value = _session.value.copy(statusMessage = "Saved companion server config (daily backup enabled)")
    }

    fun syncWithCompanionServer() {
        val url = _serverUrl.value
        val token = _serverToken.value
        if (url.isBlank()) {
            _session.value = _session.value.copy(statusMessage = "Enter your Companion Server URL first")
            return
        }
        viewModelScope.launch {
            val isFreshInstall = db.workoutLogDao().count() == 0
            val snap = if (_healthConnectGranted.value) healthConnectManager.readVitalsSnapshot() else _watchVitals.value
            if (isFreshInstall) {
                val pullRes = serverSyncClient.pullFromServer(url, token)
                val pushRes = if (pullRes.isSuccess) serverSyncClient.pushToServer(url, token, snap) else Result.success(Unit)
                val msg = when {
                    pullRes.isSuccess && pushRes.isSuccess -> "Restored & synced with server (${pullRes.getOrDefault(0)} items)"
                    pullRes.isFailure -> "Server restore failed: ${pullRes.exceptionOrNull()?.message}"
                    else -> "Server push failed: ${pushRes.exceptionOrNull()?.message}"
                }
                _session.value = _session.value.copy(statusMessage = msg)
            } else {
                val pushRes = serverSyncClient.pushToServer(url, token, snap)
                val pullRes = serverSyncClient.pullFromServer(url, token)
                val msg = when {
                    pushRes.isSuccess && pullRes.isSuccess -> "Synced with server (pulled ${pullRes.getOrDefault(0)} items)"
                    pushRes.isFailure -> "Server push failed: ${pushRes.exceptionOrNull()?.message}"
                    else -> "Server pull failed: ${pullRes.exceptionOrNull()?.message}"
                }
                _session.value = _session.value.copy(statusMessage = msg)
            }
        }
    }

    fun restoreFromServer() {
        val url = _serverUrl.value
        val token = _serverToken.value
        if (url.isBlank()) {
            _session.value = _session.value.copy(statusMessage = "Enter your Companion Server URL first")
            return
        }
        viewModelScope.launch {
            val pullRes = serverSyncClient.pullFromServer(url, token)
            val msg = if (pullRes.isSuccess) {
                "Restored ${pullRes.getOrDefault(0)} items (weights, logs, rules, alarms) from server"
            } else {
                "Server restore failed: ${pullRes.exceptionOrNull()?.message}"
            }
            _session.value = _session.value.copy(statusMessage = msg)
        }
    }

    fun removeConflict(id: Long) {
        viewModelScope.launch { db.conflictDao().deleteById(id) }
    }

    fun unblacklistExercise(name: String) {
        viewModelScope.launch { db.exerciseBaselineDao().setBlacklisted(name, false) }
    }

    fun clearInjurySkip(name: String) {
        viewModelScope.launch { db.exerciseBaselineDao().setSkipUntil(name, null) }
    }

    fun clearStatusMessage() {
        _session.value = _session.value.copy(statusMessage = null)
    }

    fun addWorkoutAlarm(hour: Int, minute: Int, daysCsv: String, label: String) {
        viewModelScope.launch {
            val entity = WorkoutAlarmEntity(
                hour = hour,
                minute = minute,
                daysCsv = daysCsv,
                label = label.ifBlank { "Morning Workout" },
                enabled = true
            )
            val id = db.workoutAlarmDao().upsert(entity)
            WorkoutAlarmScheduler.schedule(getApplication(), entity.copy(id = id))
        }
    }

    fun toggleWorkoutAlarm(alarm: WorkoutAlarmEntity, enabled: Boolean) {
        viewModelScope.launch {
            val updated = alarm.copy(enabled = enabled)
            db.workoutAlarmDao().upsert(updated)
            WorkoutAlarmScheduler.schedule(getApplication(), updated)
        }
    }

    fun deleteWorkoutAlarm(id: Long) {
        viewModelScope.launch {
            WorkoutAlarmScheduler.cancel(getApplication(), id)
            db.workoutAlarmDao().deleteById(id)
        }
    }

    fun getRandomRoastPreview(): String = RoastGenerator.randomRoast()
}
