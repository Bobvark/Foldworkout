package com.foldworkout.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.foldworkout.app.data.local.entity.ExerciseBaselineEntity
import com.foldworkout.app.domain.model.CircuitExercisePlan

@Composable
fun CantPairDialog(
    currentExercise: String,
    circuitExercises: List<CircuitExercisePlan>,
    onDismiss: () -> Unit,
    onConfirmPair: (otherExercise: String) -> Unit
) {
    val others = circuitExercises.filter { it.exerciseName != currentExercise }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Can't Pair With...") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Select the exercise in this circuit that shares equipment or racks with $currentExercise. They will never be paired again, and one will be swapped immediately.",
                    style = MaterialTheme.typography.bodyMedium
                )
                others.forEach { other ->
                    OutlinedButton(
                        onClick = { onConfirmPair(other.exerciseName) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(other.exerciseName)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SkipInjuryDialog(
    exerciseName: String,
    onDismiss: () -> Unit,
    onConfirmSkip: (weeks: Int) -> Unit
) {
    var selectedWeeks by remember { mutableIntStateOf(4) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Postpone Exercise") },
        text = {
            Column {
                Text(
                    "Postpone $exerciseName (e.g. soreness or injury) for:",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..6).forEach { wk ->
                        FilterChip(
                            selected = selectedWeeks == wk,
                            onClick = { selectedWeeks = wk },
                            label = { Text("$wk wk${if (wk > 1) "s" else ""}") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirmSkip(selectedWeeks) }) {
                Text("Postpone $selectedWeeks wk${if (selectedWeeks > 1) "s" else ""}")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ExercisePickerDialog(
    currentExerciseName: String,
    availableExercises: List<ExerciseBaselineEntity>,
    onDismiss: () -> Unit,
    onSelectExercise: (ExerciseBaselineEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedMuscle by remember { mutableStateOf("All") }
    val muscles = listOf("All", "Chest", "Back", "Legs", "Shoulders", "Arms", "Core")

    val filtered = remember(query, selectedMuscle, availableExercises) {
        availableExercises.filter { ex ->
            ex.exerciseName != currentExerciseName &&
                (selectedMuscle == "All" || ex.muscleGroup.equals(selectedMuscle, ignoreCase = true)) &&
                (query.isBlank() || ex.exerciseName.contains(query, ignoreCase = true))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pick New Exercise") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Replacing: $currentExerciseName",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search exercises...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    muscles.forEach { muscle ->
                        FilterChip(
                            selected = selectedMuscle == muscle,
                            onClick = { selectedMuscle = muscle },
                            label = { Text(muscle) }
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 300.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filtered, key = { it.exerciseName }) { ex ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectExercise(ex) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ex.exerciseName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${ex.muscleGroup} • ${ex.equipment}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (ex.lastWeightLbs > 0.0) "${ex.lastWeightLbs} lb" else "BW",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun BlacklistDialog(
    exerciseName: String,
    onDismiss: () -> Unit,
    onConfirmBlacklist: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Don't Have / Never Show") },
        text = {
            Text("Permanently blacklist $exerciseName and swap it out for another lift?")
        },
        confirmButton = {
            Button(
                onClick = onConfirmBlacklist,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Blacklist")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
