package com.foldworkout.wear

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import kotlinx.coroutines.delay
import java.util.Locale

class WearMainActivity : ComponentActivity() {
    companion object {
        private const val PHONE_IDLE_TIMEOUT_MS = 20L * 60L * 1000L
        private const val HEARTBEAT_INTERVAL_MS = 60L * 1000L
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WearWorkoutStore.markActive()
        setContent {
            MaterialTheme {
                WearWorkoutScreen(
                    onPhoneTimeout = {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                        finishAndRemoveTask()
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WearWorkoutStore.markActive()
        WearActionSender.pullLatestState(this)
    }

    override fun onDestroy() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onDestroy()
    }
}

@Composable
private fun WearWorkoutScreen(onPhoneTimeout: () -> Unit) {
    val context = LocalContext.current
    val state by WearWorkoutStore.state.collectAsState()
    val shouldClose by WearWorkoutStore.shouldClose.collectAsState()

    LaunchedEffect(shouldClose) {
        if (shouldClose) {
            onPhoneTimeout()
        }
    }

    LaunchedEffect(Unit) {
        WearActionSender.pullLatestState(context)
        while (true) {
            delay(60_000L)
            WearActionSender.sendAction(context, "REQUEST_SYNC")
            val idleMs = System.currentTimeMillis() - WearWorkoutStore.lastPhoneContactAtMs
            if (idleMs >= 20L * 60L * 1000L) {
                onPhoneTimeout()
                break
            }
        }
    }

    val isCardio = state.cardioIsActive || state.stage == "CARDIO_READY" || state.stage == "CARDIO_ACTIVE"

    Scaffold(
        timeText = { TimeText() }
    ) {
        if (isCardio) {
            WearCardioContent(
                state = state,
                onStart = { WearActionSender.sendAction(context, "CARDIO_START") },
                onTogglePause = { WearActionSender.sendAction(context, "CARDIO_TOGGLE_PAUSE") },
                onNext = { WearActionSender.sendAction(context, "CARDIO_NEXT") },
                onQuitEarly = { WearActionSender.sendAction(context, "CARDIO_QUIT_EARLY") },
                onSkip = { WearActionSender.sendAction(context, "CARDIO_SKIP") },
                onFinish = { WearActionSender.sendAction(context, "CARDIO_FINISH") }
            )
        } else {
            WearStrengthContent(state = state)
        }
    }
}

@Composable
private fun WearStrengthContent(state: WearWorkoutState) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F19))
            .padding(horizontal = 14.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = state.roundLabel,
                fontSize = 10.sp,
                color = Color(0xFF4ADE80),
                maxLines = 1
            )
            Text(
                text = state.exerciseName,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (state.isTimeBased) {
            val targetSec = state.durationSeconds.coerceAtLeast(15)
            var remainingSec by remember(state.exerciseName, state.roundLabel, targetSec) {
                mutableIntStateOf(targetSec)
            }
            var timerRunning by remember(state.exerciseName, state.roundLabel, targetSec) {
                mutableStateOf(false)
            }

            LaunchedEffect(timerRunning, remainingSec) {
                if (timerRunning && remainingSec > 0) {
                    delay(1000L)
                    remainingSec -= 1
                } else if (timerRunning && remainingSec <= 0) {
                    timerRunning = false
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (remainingSec == 0) "DONE!" else String.format(Locale.US, "%02d:%02d", remainingSec / 60, remainingSec % 60),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (remainingSec == 0) Color(0xFF4ADE80) else if (timerRunning) Color(0xFF38BDF8) else Color.White
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            if (remainingSec == 0) remainingSec = targetSec
                            timerRunning = !timerRunning
                        },
                        modifier = Modifier.height(38.dp),
                        shape = RoundedCornerShape(19.dp),
                        colors = ButtonDefaults.primaryButtonColors(
                            backgroundColor = if (timerRunning) Color(0xFFF59E0B) else Color(0xFF38BDF8),
                            contentColor = Color(0xFF0B0F19)
                        )
                    ) {
                        Text(
                            text = if (timerRunning) "Stop" else if (remainingSec < targetSec && remainingSec > 0) "Resume" else "Start",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        )
                    }
                    if (!timerRunning && remainingSec < targetSec) {
                        Button(
                            onClick = { remainingSec = targetSec },
                            modifier = Modifier.height(38.dp),
                            shape = RoundedCornerShape(19.dp),
                            colors = ButtonDefaults.secondaryButtonColors()
                        ) {
                            Text("Reset", fontSize = 12.sp, modifier = Modifier.padding(horizontal = 6.dp))
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { WearActionSender.sendAction(context, "WEIGHT_MINUS_5") },
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.secondaryButtonColors()
                ) {
                    Text("-5", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = if (state.weightLbs <= 0.0) "BW" else "${formatWearWeight(state.weightLbs)} lb",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Button(
                    onClick = { WearActionSender.sendAction(context, "WEIGHT_PLUS_5") },
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.secondaryButtonColors()
                ) {
                    Text("+5", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { WearActionSender.sendAction(context, "REPS_MINUS_1") },
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.secondaryButtonColors()
                ) {
                    Text("-1", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Text(
                    text = "${state.reps} reps",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF94A3B8)
                )

                Button(
                    onClick = { WearActionSender.sendAction(context, "REPS_PLUS_1") },
                    modifier = Modifier.size(40.dp),
                    shape = CircleShape,
                    colors = ButtonDefaults.secondaryButtonColors()
                ) {
                    Text("+1", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        Button(
            onClick = { WearActionSender.sendAction(context, "DONE_SET") },
            modifier = Modifier
                .fillMaxWidth(0.82f)
                .height(40.dp),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.primaryButtonColors(
                backgroundColor = Color(0xFF4ADE80),
                contentColor = Color(0xFF052E16)
            )
        ) {
            Text(
                text = "Done Set",
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun WearCardioContent(
    state: WearWorkoutState,
    onStart: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onQuitEarly: () -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit
) {
    val phaseBg = when (state.cardioPhase) {
        "SPRINT" -> Color(0xFFDC2626)
        "CLIMB" -> Color(0xFFD97706)
        "JOG" -> Color(0xFF0284C7)
        "WALK" -> Color(0xFF16A34A)
        "WARM UP" -> Color(0xFF4F46E5)
        "RECOVERY" -> Color(0xFF0D9488)
        else -> Color(0xFF475569)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F19))
            .padding(horizontal = 14.dp, vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = state.cardioMachine,
                fontSize = 11.sp,
                color = Color(0xFF94A3B8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (state.cardioPhase.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(phaseBg)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = state.cardioPhase,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = if (state.cardioIsCompleted) "DONE!" else formatWearSeconds(state.cardioRemainingSec),
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
            if (state.cardioCue.isNotBlank()) {
                Text(
                    text = state.cardioCue,
                    fontSize = 11.sp,
                    color = Color(0xFF38BDF8),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (state.cardioLabel.isNotBlank()) {
                Text(
                    text = state.cardioLabel,
                    fontSize = 11.sp,
                    color = Color(0xFFCBD5E1),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (state.cardioIsCompleted) {
            Button(
                onClick = onFinish,
                modifier = Modifier.fillMaxWidth(0.82f).height(40.dp),
                shape = RoundedCornerShape(20.dp),
                colors = ButtonDefaults.primaryButtonColors(
                    backgroundColor = Color(0xFF4ADE80),
                    contentColor = Color(0xFF052E16)
                )
            ) {
                Text("Finish", fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        } else if (!state.cardioIsActive) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                Button(
                    onClick = onStart,
                    modifier = Modifier.weight(1f).height(38.dp),
                    shape = RoundedCornerShape(19.dp),
                    colors = ButtonDefaults.primaryButtonColors(
                        backgroundColor = Color(0xFF4ADE80),
                        contentColor = Color(0xFF052E16)
                    )
                ) {
                    Text("Start", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onSkip,
                    modifier = Modifier.height(38.dp),
                    shape = RoundedCornerShape(19.dp),
                    colors = ButtonDefaults.secondaryButtonColors()
                ) {
                    Text("Skip", fontSize = 11.sp)
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
            ) {
                Button(
                    onClick = onTogglePause,
                    modifier = Modifier.weight(1f).height(36.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.primaryButtonColors(
                        backgroundColor = Color(0xFF4ADE80),
                        contentColor = Color(0xFF052E16)
                    )
                ) {
                    Text(if (state.cardioIsRunning) "Pause" else "Go", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onNext,
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.secondaryButtonColors()
                ) {
                    Text("Next", fontSize = 11.sp)
                }
                Button(
                    onClick = onQuitEarly,
                    modifier = Modifier.height(36.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.secondaryButtonColors()
                ) {
                    Text("Quit", fontSize = 11.sp, color = Color(0xFFF87171))
                }
            }
        }
    }
}

private fun formatWearWeight(lbs: Double): String {
    return if (lbs % 1.0 == 0.0) lbs.toInt().toString() else String.format(Locale.US, "%.1f", lbs)
}

private fun formatWearSeconds(totalSeconds: Int): String {
    val mins = totalSeconds.coerceAtLeast(0) / 60
    val secs = totalSeconds.coerceAtLeast(0) % 60
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}
