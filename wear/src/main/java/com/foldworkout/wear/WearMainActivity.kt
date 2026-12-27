package com.foldworkout.wear

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import java.util.Locale

class WearMainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                WearWorkoutScreen()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        WearActionSender.pullLatestState(this)
    }
}

@Composable
private fun WearWorkoutScreen() {
    val context = LocalContext.current
    val state by WearWorkoutStore.state.collectAsState()

    LaunchedEffect(Unit) {
        WearActionSender.pullLatestState(context)
    }

    Scaffold(
        timeText = { TimeText() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B0F19))
                .padding(horizontal = 14.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Exercise Name & Round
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

            // Weight -5 / +5 Row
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

            // Reps -1 / +1 Row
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
                    text = if (state.isTimeBased) "${state.durationSeconds}s" else "${state.reps} reps",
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

            Spacer(modifier = Modifier.height(2.dp))

            // Done Set Button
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
}

private fun formatWearWeight(lbs: Double): String {
    return if (lbs % 1.0 == 0.0) lbs.toInt().toString() else String.format(Locale.US, "%.1f", lbs)
}
