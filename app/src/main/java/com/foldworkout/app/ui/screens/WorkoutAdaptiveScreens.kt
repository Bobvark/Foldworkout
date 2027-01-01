package com.foldworkout.app.ui.screens

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.domain.model.CardioInterval
import com.foldworkout.app.domain.model.CardioPhase
import com.foldworkout.app.domain.model.CircuitExercisePlan
import com.foldworkout.app.domain.model.WorkoutIntensity
import com.foldworkout.app.service.CardioTimerState
import com.foldworkout.app.service.HoldTimerAudioHelper
import com.foldworkout.app.ui.components.BlacklistDialog
import com.foldworkout.app.ui.components.CantPairDialog
import com.foldworkout.app.ui.components.ExerciseMediaCard
import com.foldworkout.app.ui.components.ExercisePickerDialog
import com.foldworkout.app.ui.components.SkipInjuryDialog
import com.foldworkout.app.ui.viewmodel.ActiveSessionState
import com.foldworkout.app.ui.viewmodel.WorkoutStage
import com.foldworkout.app.ui.viewmodel.WorkoutViewModel
import java.util.Locale

@Composable
fun WorkoutAdaptiveRoot(
    session: ActiveSessionState,
    cardioTimer: CardioTimerState,
    windowSizeClass: WindowSizeClass,
    viewModel: WorkoutViewModel,
    modifier: Modifier = Modifier
) {
    var showCantPairDialog by remember { mutableStateOf(false) }
    var showSkipDialog by remember { mutableStateOf(false) }
    var showBlacklistDialog by remember { mutableStateOf(false) }
    var showDoneForTodayDialog by remember { mutableStateOf(false) }
    var pickerTarget by remember { mutableStateOf<Pair<Char, Int>?>(null) }

    val baselines by viewModel.baselines.collectAsState()
    val watchBpm by viewModel.watchHeartRateBpm.collectAsState()
    val currentExercise = session.currentExercise

    if (pickerTarget != null) {
        val (targetCircuit, targetIdx) = pickerTarget!!
        val targetList = if (targetCircuit == 'A') session.circuitA else session.circuitB
        val targetName = targetList.getOrNull(targetIdx)?.exerciseName.orEmpty()
        val todayEpoch = java.time.LocalDate.now().toEpochDay()
        val available = baselines.filter {
            !it.isBlacklisted && (it.skipUntilEpochDay ?: 0L) <= todayEpoch && it.muscleGroup != "Cardio"
        }
        ExercisePickerDialog(
            currentExerciseName = targetName,
            availableExercises = available,
            onDismiss = { pickerTarget = null },
            onSelectExercise = { chosen ->
                pickerTarget = null
                viewModel.replaceExerciseAt(targetCircuit, targetIdx, chosen)
            }
        )
    }

    if (showCantPairDialog && currentExercise != null) {
        CantPairDialog(
            currentExercise = currentExercise.exerciseName,
            circuitExercises = session.activeExercises,
            onDismiss = { showCantPairDialog = false },
            onConfirmPair = { other ->
                showCantPairDialog = false
                viewModel.markCantPair(currentExercise.exerciseName, other)
            }
        )
    }
    if (showSkipDialog && currentExercise != null) {
        SkipInjuryDialog(
            exerciseName = currentExercise.exerciseName,
            onDismiss = { showSkipDialog = false },
            onConfirmSkip = { weeks ->
                showSkipDialog = false
                viewModel.skipExerciseForWeeks(currentExercise.exerciseName, weeks)
            }
        )
    }
    if (showBlacklistDialog && currentExercise != null) {
        BlacklistDialog(
            exerciseName = currentExercise.exerciseName,
            onDismiss = { showBlacklistDialog = false },
            onConfirmBlacklist = {
                showBlacklistDialog = false
                viewModel.blacklistExercise(currentExercise.exerciseName)
            }
        )
    }
    if (showDoneForTodayDialog) {
        AlertDialog(
            onDismissRequest = { showDoneForTodayDialog = false },
            title = { Text("Done for Today?") },
            text = {
                Text("Save only the sets you've completed so far, skip cardio, and prepare tomorrow's workout?")
            },
            confirmButton = {
                Button(onClick = {
                    showDoneForTodayDialog = false
                    viewModel.finishWorkout(cardioCompleted = false)
                }) { Text("Finish & Save") }
            },
            dismissButton = {
                TextButton(onClick = { showDoneForTodayDialog = false }) { Text("Keep Going") }
            }
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isUltraCompactHeight = maxHeight < 340.dp
        val isExpandedWidth = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded || maxWidth >= 600.dp

        when {
            session.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            // 20% Split-Screen Cardio Strip (Ultra-Compact Height)
            isUltraCompactHeight && (session.stage == WorkoutStage.CARDIO_ACTIVE || session.stage == WorkoutStage.CARDIO_READY) -> {
                SplitScreenCardioStrip(
                    session = session,
                    cardioTimer = cardioTimer,
                    onStart = { viewModel.startCardioTimer() },
                    onTogglePause = { viewModel.toggleCardioPause() },
                    onNext = { viewModel.nextCardioInterval() },
                    onSkipCardio = { viewModel.skipCardioAndFinish() }
                )
            }

            session.stage == WorkoutStage.INTENSITY_PICKER -> {
                IntensityPickerScreen(
                    onSelect = { viewModel.generateWorkoutForIntensity(it) }
                )
            }

            session.stage == WorkoutStage.FINISHED -> {
                WorkoutFinishedScreen(
                    session = session,
                    onStartNext = { viewModel.startNextSessionNow() }
                )
            }

            session.stage == WorkoutStage.CARDIO_READY || session.stage == WorkoutStage.CARDIO_ACTIVE -> {
                if (isExpandedWidth) {
                    ExpandedCardioTwoPane(
                        session = session,
                        cardioTimer = cardioTimer,
                        watchBpm = watchBpm,
                        onStart = { viewModel.startCardioTimer() },
                        onTogglePause = { viewModel.toggleCardioPause() },
                        onNext = { viewModel.nextCardioInterval() },
                        onReroll = { viewModel.rerollCardioMachine() },
                        onQuitEarly = { viewModel.quitCardioEarlyAndSave() },
                        onSkipCardio = { viewModel.skipCardioAndFinish() },
                        onFinishWorkout = { viewModel.finishWorkout(cardioCompleted = true) }
                    )
                } else {
                    CompactCardioScreen(
                        session = session,
                        cardioTimer = cardioTimer,
                        watchBpm = watchBpm,
                        onStart = { viewModel.startCardioTimer() },
                        onTogglePause = { viewModel.toggleCardioPause() },
                        onNext = { viewModel.nextCardioInterval() },
                        onReroll = { viewModel.rerollCardioMachine() },
                        onQuitEarly = { viewModel.quitCardioEarlyAndSave() },
                        onSkipCardio = { viewModel.skipCardioAndFinish() },
                        onFinishWorkout = { viewModel.finishWorkout(cardioCompleted = true) }
                    )
                }
            }

            isExpandedWidth -> {
                    ExpandedStrengthTwoPane(
                    session = session,
                    viewModel = viewModel,
                    watchBpm = watchBpm,
                    onCantPairClick = { showCantPairDialog = true },
                    onSkipClick = { showSkipDialog = true },
                    onBlacklistClick = { showBlacklistDialog = true },
                    onDoneForToday = { showDoneForTodayDialog = true },
                    onLongPressExercise = { circuit, idx -> pickerTarget = circuit to idx }
                )
            }

            else -> {
                CompactStrengthCoverScreen(
                    session = session,
                    viewModel = viewModel,
                    watchBpm = watchBpm,
                    onCantPairClick = { showCantPairDialog = true },
                    onSkipClick = { showSkipDialog = true },
                    onBlacklistClick = { showBlacklistDialog = true },
                    onDoneForToday = { showDoneForTodayDialog = true },
                    onLongPressExercise = { pickerTarget = session.activeCircuit to session.currentExerciseIndex }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactStrengthCoverScreen(
    session: ActiveSessionState,
    viewModel: WorkoutViewModel,
    watchBpm: Long?,
    onCantPairClick: () -> Unit,
    onSkipClick: () -> Unit,
    onBlacklistClick: () -> Unit,
    onDoneForToday: () -> Unit,
    onLongPressExercise: () -> Unit
) {
    val exercise = session.currentExercise ?: return
    val media = remember(exercise.exerciseName) { viewModel.getMediaForExercise(exercise.exerciseName) }
    val baseline = viewModel.getBaselineForExercise(exercise.exerciseName)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Sticky Round Indicator
        StickyRoundBanner(session = session, watchBpm = watchBpm)

        Spacer(modifier = Modifier.height(8.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = exercise.exerciseName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.combinedClickable(
                    onClick = {},
                    onLongClick = onLongPressExercise
                )
            )
            Text(
                text = "${exercise.muscleGroup} • ${exercise.equipment} • Hold name to swap" +
                    (baseline?.let { " • Best ${formatWeight(it.maxWeightLbs)} lb" } ?: ""),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ExerciseMediaCard(
                exerciseName = exercise.exerciseName,
                media = media,
                compactHeight = true,
                gifHeight = 120.dp
            )

            // Big thumb-friendly Weight & Reps arrows
            WeightAndRepControls(
                exercise = exercise,
                onAdjustWeight = { viewModel.adjustWeight(it) },
                onSetWeightDirect = { viewModel.setWeightDirect(it) },
                onAdjustReps = { viewModel.adjustReps(it) },
                onSetRepsDirect = { viewModel.setRepsDirect(it) },
                onAdjustDuration = { viewModel.adjustDuration(it) }
            )

            // Compact Quick Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onCantPairClick,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Can't Pair", fontSize = 11.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onSkipClick,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Healing, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Postpone", fontSize = 11.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = onBlacklistClick,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Don't Have", fontSize = 11.sp, maxLines = 1)
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onDoneForToday,
                modifier = Modifier.height(54.dp),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Text("Done\nToday", fontSize = 11.sp, lineHeight = 13.sp)
            }
            Button(
                onClick = { viewModel.completeCurrentSet() },
                modifier = Modifier
                    .weight(1f)
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Done Set", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ExpandedStrengthTwoPane(
    session: ActiveSessionState,
    viewModel: WorkoutViewModel,
    watchBpm: Long?,
    onCantPairClick: () -> Unit,
    onSkipClick: () -> Unit,
    onBlacklistClick: () -> Unit,
    onDoneForToday: () -> Unit,
    onLongPressExercise: (Char, Int) -> Unit
) {
    val exercise = session.currentExercise ?: return
    val media = remember(exercise.exerciseName) { viewModel.getMediaForExercise(exercise.exerciseName) }
    val baseline = viewModel.getBaselineForExercise(exercise.exerciseName)
    var circuitBExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left Pane: Active Circuit (3 exercises) + Collapsible Circuit B Preview
        Column(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StickyRoundBanner(session = session, watchBpm = watchBpm)

            Text(
                text = "Circuit ${session.activeCircuit} (Round ${session.currentRound}/3) • Hold to swap",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            session.activeExercises.forEachIndexed { idx, item ->
                val isSelected = idx == session.currentExerciseIndex
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { viewModel.selectExerciseInActiveCircuit(idx) },
                            onLongClick = { onLongPressExercise(session.activeCircuit, idx) }
                        ),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${session.activeCircuit}${idx + 1}. ${item.exerciseName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${item.muscleGroup} • ${item.equipment}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = when {
                                item.isTimeBased -> "${item.durationSeconds}s"
                                item.isBodyweight && item.weightLbs == 0.0 -> "${item.reps} reps"
                                else -> "${formatWeight(item.weightLbs)} lb × ${item.reps}"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // Collapsible Circuit B Preview (when on Circuit A)
            if (session.activeCircuit == 'A' && session.circuitB.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { circuitBExpanded = !circuitBExpanded },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Up Next: Circuit B (3 exercises)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Icon(
                                imageVector = if (circuitBExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = "Toggle Circuit B preview"
                            )
                        }
                        AnimatedVisibility(visible = circuitBExpanded) {
                            Column(
                                modifier = Modifier.padding(top = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                session.circuitB.forEachIndexed { idx, bItem ->
                                    Text(
                                        text = "B${idx + 1}. ${bItem.exerciseName} (${formatWeight(bItem.weightLbs)} lb × ${bItem.reps})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right Pane: Scrollable Exercise Details + Pinned Done Set button at bottom
        Column(
            modifier = Modifier
                .weight(0.55f)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = exercise.exerciseName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                if (baseline != null) {
                    BaselineSummaryRow(baseline)
                }

                ExerciseMediaCard(
                    exerciseName = exercise.exerciseName,
                    media = media,
                    compactHeight = false,
                    gifHeight = 150.dp
                )

                WeightAndRepControls(
                    exercise = exercise,
                    onAdjustWeight = { viewModel.adjustWeight(it) },
                    onSetWeightDirect = { viewModel.setWeightDirect(it) },
                    onAdjustReps = { viewModel.adjustReps(it) },
                    onSetRepsDirect = { viewModel.setRepsDirect(it) },
                    onAdjustDuration = { viewModel.adjustDuration(it) }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(onClick = onCantPairClick, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Can't Pair", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = onSkipClick, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Healing, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Postpone 4 Wks", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(onClick = onBlacklistClick, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Don't Have", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDoneForToday,
                    modifier = Modifier.height(54.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Done for Today")
                }
                Button(
                    onClick = { viewModel.completeCurrentSet() },
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Done Set", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun StickyRoundBanner(session: ActiveSessionState, watchBpm: Long? = null) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Circuit ${session.activeCircuit} • Round ${session.currentRound}/3",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = (watchBpm?.let { "♥ $it BPM • " } ?: "") + "Lift ${session.currentExerciseIndex + 1}/3 (${session.planSource})",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (watchBpm != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { session.completedSetsCount / 18f },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun BaselineSummaryRow(baseline: ExerciseBaselineEntity) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AssistChip(
            onClick = {},
            label = { Text("Last: ${formatWeight(baseline.lastWeightLbs)} lb") }
        )
        AssistChip(
            onClick = {},
            label = { Text("Max: ${formatWeight(baseline.maxWeightLbs)} lb") }
        )
        AssistChip(
            onClick = {},
            label = { Text("Avg: ${baseline.averageReps} reps") }
        )
    }
}

@Composable
private fun WeightAndRepControls(
    exercise: CircuitExercisePlan,
    onAdjustWeight: (Double) -> Unit,
    onSetWeightDirect: (Double) -> Unit,
    onAdjustReps: (Int) -> Unit,
    onSetRepsDirect: (Int) -> Unit,
    onAdjustDuration: (Int) -> Unit
) {
    var showWeightInput by remember { mutableStateOf(false) }
    var showRepsInput by remember { mutableStateOf(false) }

    if (showWeightInput) {
        var text by remember(exercise.exerciseName) {
            mutableStateOf(if (exercise.weightLbs > 0.0) formatWeight(exercise.weightLbs) else "")
        }
        AlertDialog(
            onDismissRequest = { showWeightInput = false },
            title = { Text("Enter Weight (lbs)") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Weight in lbs (0 for bodyweight)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = text.trim().toDoubleOrNull()
                    if (parsed != null) onSetWeightDirect(parsed)
                    showWeightInput = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showWeightInput = false }) { Text("Cancel") }
            }
        )
    }

    if (showRepsInput) {
        var text by remember(exercise.exerciseName) {
            mutableStateOf(exercise.reps.toString())
        }
        AlertDialog(
            onDismissRequest = { showRepsInput = false },
            title = { Text("Enter Reps") },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Target reps") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = text.trim().toIntOrNull()
                    if (parsed != null) onSetRepsDirect(parsed)
                    showRepsInput = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showRepsInput = false }) { Text("Cancel") }
            }
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Weight Card (3 rows: ±2.5, ±5, ±10 + tap weight to type directly)
        Surface(
            modifier = Modifier.weight(1.1f),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("WEIGHT (TAP TO TYPE)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    modifier = Modifier
                        .clickable { showWeightInput = true }
                        .padding(vertical = 4.dp, horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (exercise.weightLbs <= 0.0) "BW" else "${formatWeight(exercise.weightLbs)} lb",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Type weight",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onAdjustWeight(-2.5) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) { Text("-2.5", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                    FilledTonalButton(
                        onClick = { onAdjustWeight(2.5) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) { Text("+2.5", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onAdjustWeight(-5.0) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) { Text("-5", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                    FilledTonalButton(
                        onClick = { onAdjustWeight(5.0) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) { Text("+5", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onAdjustWeight(-10.0) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) { Text("-10", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                    FilledTonalButton(
                        onClick = { onAdjustWeight(10.0) },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) { Text("+10", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
                }
            }
        }

        // Reps OR Hold Timer Card
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            if (exercise.isTimeBased) {
                val context = LocalContext.current
                val audioHelper = remember(context) { HoldTimerAudioHelper(context) }
                DisposableEffect(audioHelper) {
                    onDispose { audioHelper.release() }
                }

                val targetSec = exercise.durationSeconds.coerceAtLeast(10)
                var remainingSec by remember(exercise.exerciseName, targetSec) { mutableIntStateOf(targetSec) }
                var leadInSec by remember(exercise.exerciseName) { mutableIntStateOf(0) }
                var isTimerRunning by remember(exercise.exerciseName) { mutableStateOf(false) }

                LaunchedEffect(isTimerRunning, exercise.exerciseName) {
                    if (isTimerRunning) {
                        // 5-second get-into-position lead-in: voice says 5, (4,3,2 silent), 1, Go!
                        while (leadInSec > 0) {
                            audioHelper.playLeadInTick(leadInSec)
                            kotlinx.coroutines.delay(1000L)
                            leadInSec -= 1
                        }
                        if (remainingSec == targetSec) {
                            audioHelper.playGoSignal()
                        }
                        while (remainingSec > 0) {
                            kotlinx.coroutines.delay(1000L)
                            remainingSec -= 1
                            if (remainingSec in 1..3) {
                                audioHelper.playCountdownTick(remainingSec)
                            }
                        }
                        isTimerRunning = false
                        audioHelper.playDoneSignal()
                    }
                }

                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (leadInSec > 0 && isTimerRunning) "GET READY" else "HOLD TIMER",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (leadInSec > 0 && isTimerRunning) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (leadInSec > 0 && isTimerRunning) "$leadInSec" else formatSeconds(remainingSec),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                isTimerRunning = false
                                leadInSec = 0
                                onAdjustDuration(-5)
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("-5s", fontSize = 12.sp, maxLines = 1) }
                        FilledTonalButton(
                            onClick = {
                                isTimerRunning = false
                                leadInSec = 0
                                onAdjustDuration(5)
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) { Text("+5s", fontSize = 12.sp, maxLines = 1) }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Button(
                            onClick = {
                                if (!isTimerRunning) {
                                    if (remainingSec <= 0) remainingSec = targetSec
                                    if (remainingSec == targetSec) leadInSec = 5
                                }
                                isTimerRunning = !isTimerRunning
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                if (isTimerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isTimerRunning) "Pause" else "Start",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(if (isTimerRunning) "Pause" else "Start", fontSize = 12.sp, maxLines = 1)
                        }
                        FilledTonalButton(
                            onClick = {
                                isTimerRunning = false
                                leadInSec = 0
                                remainingSec = targetSec
                            },
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reset timer", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("REPS (TAP TO TYPE)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier
                            .clickable { showRepsInput = true }
                            .padding(vertical = 4.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${exercise.reps}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Type reps",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onAdjustReps(-1) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).height(54.dp)
                        ) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Decrease reps", modifier = Modifier.size(22.dp))
                        }
                        FilledTonalButton(
                            onClick = { onAdjustReps(1) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            modifier = Modifier.weight(1f).height(54.dp)
                        ) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Increase reps", modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitScreenCardioStrip(
    session: ActiveSessionState,
    cardioTimer: CardioTimerState,
    onStart: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onSkipCardio: () -> Unit
) {
    val interval = cardioTimer.currentInterval ?: session.cardioPlan.intervals.firstOrNull()
    val remaining = if (cardioTimer.isActive) cardioTimer.remainingSeconds else (interval?.durationSeconds ?: 0)
    val phase = interval?.phase ?: CardioPhase.WARM_UP

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .padding(8.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                PhaseBadge(phase)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatSeconds(remaining),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.ExtraBold
                )
                if (interval != null) {
                    Text(
                        text = buildCueLine(interval),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!cardioTimer.isActive) {
                    Button(onClick = onStart) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Start")
                    }
                } else {
                    FilledTonalButton(onClick = onTogglePause) {
                        Icon(
                            if (cardioTimer.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = "Pause or Resume"
                        )
                    }
                    FilledTonalButton(onClick = onNext) {
                        Icon(Icons.Default.SkipNext, contentDescription = "Next Interval")
                    }
                }
                TextButton(
                    onClick = onSkipCardio,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Skip Cardio", fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun CompactCardioScreen(
    session: ActiveSessionState,
    cardioTimer: CardioTimerState,
    watchBpm: Long?,
    onStart: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onReroll: () -> Unit,
    onQuitEarly: () -> Unit,
    onSkipCardio: () -> Unit,
    onFinishWorkout: () -> Unit
) {
    val interval = cardioTimer.currentInterval ?: session.cardioPlan.intervals.firstOrNull()
    val remaining = if (cardioTimer.isActive) cardioTimer.remainingSeconds else (interval?.durationSeconds ?: 0)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Cardio Finisher",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (!cardioTimer.isActive) {
                    IconButton(onClick = onReroll) {
                        Icon(Icons.Default.Refresh, contentDescription = "Pick another machine")
                    }
                }
            }

            Text(
                text = session.cardioPlan.machineName + (watchBpm?.let { " • ♥ $it BPM" } ?: ""),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            if (session.cardioPlan.kneeFriendlyNote.isNotBlank()) {
                Text(
                    text = session.cardioPlan.kneeFriendlyNote,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }

        // Big Timer Card
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (interval != null) {
                    PhaseBadge(interval.phase)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = interval.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (cardioTimer.isCompleted) "DONE!" else formatSeconds(remaining),
                    style = MaterialTheme.typography.displayLarge,
                    fontWeight = FontWeight.ExtraBold
                )
                if (interval != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = buildCueLine(interval),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (cardioTimer.isCompleted) {
                Button(
                    onClick = onFinishWorkout,
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Text("Finish Workout & Generate Next")
                }
            } else if (!cardioTimer.isActive) {
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Start Cardio Timer")
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onTogglePause,
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) {
                        Icon(
                            if (cardioTimer.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = null
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (cardioTimer.isRunning) "Pause" else "Resume")
                    }
                    FilledTonalButton(
                        onClick = onNext,
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) {
                        Icon(Icons.Default.SkipNext, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Next")
                    }
                }
            }

            if (cardioTimer.isActive && !cardioTimer.isCompleted) {
                FilledTonalButton(
                    onClick = onQuitEarly,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Quit Early & Save Progress (${formatSeconds(cardioTimer.totalElapsedSeconds)})")
                }
            }

            OutlinedButton(
                onClick = onSkipCardio,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Skip Cardio & Finish Workout")
            }
        }
    }
}

@Composable
private fun ExpandedCardioTwoPane(
    session: ActiveSessionState,
    cardioTimer: CardioTimerState,
    watchBpm: Long?,
    onStart: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onReroll: () -> Unit,
    onQuitEarly: () -> Unit,
    onSkipCardio: () -> Unit,
    onFinishWorkout: () -> Unit
) {
    val interval = cardioTimer.currentInterval ?: session.cardioPlan.intervals.firstOrNull()
    val remaining = if (cardioTimer.isActive) cardioTimer.remainingSeconds else (interval?.durationSeconds ?: 0)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Left Pane: Big Countdown Timer & Controls
        Column(
            modifier = Modifier
                .weight(0.45f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = session.cardioPlan.machineName + (watchBpm?.let { " • ♥ $it BPM" } ?: ""),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (!cardioTimer.isActive) {
                        IconButton(onClick = onReroll) {
                            Icon(Icons.Default.Refresh, contentDescription = "Pick another machine")
                        }
                    }
                }
                if (session.cardioPlan.kneeFriendlyNote.isNotBlank()) {
                    Text(
                        text = session.cardioPlan.kneeFriendlyNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (interval != null) {
                        PhaseBadge(interval.phase)
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(interval.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (cardioTimer.isCompleted) "DONE!" else formatSeconds(remaining),
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (interval != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = buildCueLine(interval),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (cardioTimer.isCompleted) {
                    Button(onClick = onFinishWorkout, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                        Text("Finish Workout & Generate Next")
                    }
                } else if (!cardioTimer.isActive) {
                    Button(onClick = onStart, modifier = Modifier.fillMaxWidth().height(54.dp)) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Start Cardio Timer")
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onTogglePause, modifier = Modifier.weight(1f).height(52.dp)) {
                            Icon(
                                if (cardioTimer.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (cardioTimer.isRunning) "Pause" else "Resume")
                        }
                        FilledTonalButton(onClick = onNext, modifier = Modifier.weight(1f).height(52.dp)) {
                            Icon(Icons.Default.SkipNext, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Next")
                        }
                    }
                }
                if (cardioTimer.isActive && !cardioTimer.isCompleted) {
                    FilledTonalButton(
                        onClick = onQuitEarly,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Quit Early & Save Progress (${formatSeconds(cardioTimer.totalElapsedSeconds)})")
                    }
                }
                OutlinedButton(
                    onClick = onSkipCardio,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Skip Cardio")
                }
            }
        }

        // Right Pane: Full Interval Schedule
        Column(
            modifier = Modifier
                .weight(0.55f)
                .fillMaxHeight()
        ) {
            Text(
                text = "Interval Schedule (${formatSeconds(session.cardioPlan.totalDurationSeconds)} total)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                itemsIndexed(session.cardioPlan.intervals) { idx, item ->
                    val isCurrent = cardioTimer.isActive && idx == cardioTimer.currentIndex
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isCurrent) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${idx + 1}. ${item.label}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = buildCueLine(item),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatSeconds(item.durationSeconds),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkoutFinishedScreen(
    session: ActiveSessionState,
    onStartNext: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
            Text(
                text = "Workout Complete!",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            if (session.isGeneratingNextWorkout) {
                CircularProgressIndicator()
                Text("Uploading stats...")
            } else {
                Text(
                    text = session.statusMessage ?: "Workout saved, stats uploaded & watch closed.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Button(onClick = onStartNext) {
                    Text("Start Another Workout")
                }
            }
        }
    }
}

@Composable
private fun IntensityPickerScreen(
    onSelect: (WorkoutIntensity) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 520.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "How are you feeling today?",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Pick today's workout intensity before we build your circuits:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            WorkoutIntensity.entries.forEach { level ->
                val accent = when (level) {
                    WorkoutIntensity.EASY -> Color(0xFF38BDF8)
                    WorkoutIntensity.MEDIUM -> Color(0xFF4ADE80)
                    WorkoutIntensity.HARD -> Color(0xFFF97316)
                }
                Surface(
                    onClick = { onSelect(level) },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = level.title,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = level.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = "Start ${level.title}",
                            tint = accent,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhaseBadge(phase: CardioPhase) {
    val bg = when (phase) {
        CardioPhase.SPRINT -> Color(0xFFDC2626)
        CardioPhase.CLIMB -> Color(0xFFD97706)
        CardioPhase.JOG -> Color(0xFF0284C7)
        CardioPhase.WALK -> Color(0xFF16A34A)
        CardioPhase.WARM_UP -> Color(0xFF4F46E5)
        CardioPhase.RECOVERY -> Color(0xFF0D9488)
        CardioPhase.COOL_DOWN -> Color(0xFF475569)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(
            text = phase.badgeText,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

private fun buildCueLine(interval: CardioInterval): String {
    return listOfNotNull(
        interval.speedCue.takeIf { it.isNotBlank() },
        interval.inclineCue.takeIf { it.isNotBlank() }?.let { "Inc $it" },
        interval.resistanceCue.takeIf { it.isNotBlank() }?.let { "Res $it" }
    ).joinToString(" • ").ifBlank { interval.phase.badgeText }
}

private fun formatSeconds(totalSeconds: Int): String {
    val mins = (totalSeconds.coerceAtLeast(0)) / 60
    val secs = (totalSeconds.coerceAtLeast(0)) % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

private fun formatWeight(lbs: Double): String {
    return if (lbs % 1.0 == 0.0) lbs.toInt().toString() else String.format(Locale.US, "%.1f", lbs)
}
