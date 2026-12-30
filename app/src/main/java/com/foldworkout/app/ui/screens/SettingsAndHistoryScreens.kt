package com.foldworkout.app.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import com.foldworkout.app.data.health.HealthConnectManager
import com.foldworkout.app.service.MediaControlHelper
import com.foldworkout.app.service.RoastSpeakerService
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.foldworkout.app.data.local.entity.AppSettingsEntity
import com.foldworkout.app.ui.viewmodel.WorkoutViewModel
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: WorkoutViewModel,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsState()
    val currentSettings = settings ?: AppSettingsEntity()
    val geminiKey by viewModel.geminiKey.collectAsState()
    val claudeKey by viewModel.claudeKey.collectAsState()
    val serverUrl by viewModel.serverUrl.collectAsState()
    val serverToken by viewModel.serverToken.collectAsState()
    val conflicts by viewModel.conflicts.collectAsState()
    val baselines by viewModel.baselines.collectAsState()
    val hcAvailable by viewModel.healthConnectAvailable.collectAsState()
    val hcGranted by viewModel.healthConnectGranted.collectAsState()
    val watchBpm by viewModel.watchHeartRateBpm.collectAsState()
    val alarms by viewModel.alarms.collectAsState()
    var showAddAlarmDialog by remember { mutableStateOf(false) }
    var testRoastText by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val hcPermissionLauncher = rememberLauncherForActivityResult(
        contract = PermissionController.createRequestPermissionResultContract()
    ) { _ ->
        viewModel.refreshHealthConnectStatus()
    }

    var geminiInput by remember(geminiKey) { mutableStateOf(geminiKey) }
    var claudeInput by remember(claudeKey) { mutableStateOf(claudeKey) }
    var serverUrlInput by remember(serverUrl) { mutableStateOf(serverUrl) }
    var serverTokenInput by remember(serverToken) { mutableStateOf(serverToken) }
    var showServerToken by remember { mutableStateOf(false) }
    var showGemini by remember { mutableStateOf(false) }
    var showClaude by remember { mutableStateOf(false) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importFitbodCsv(uri)
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri, asZip = false)
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri, asZip = true)
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.importBackup(uri)
    }

    val todayEpoch = LocalDate.now().toEpochDay()
    val blacklisted = baselines.filter { it.isBlacklisted }
    val skipped = baselines.filter { (it.skipUntilEpochDay ?: 0L) > todayEpoch }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Data & Backup (SAF)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { csvLauncher.launch(arrayOf("text/*", "text/csv", "application/csv")) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Import Fitbod CSV")
            }
            OutlinedButton(
                onClick = { viewModel.regenerateLocalSession() },
                modifier = Modifier.weight(1f)
            ) {
                Text("New Local Workout")
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { exportJsonLauncher.launch("fold_workout_backup_${LocalDate.now()}.json") },
                modifier = Modifier.weight(1f)
            ) {
                Text("Export .JSON")
            }
            OutlinedButton(
                onClick = { exportZipLauncher.launch("fold_workout_backup_${LocalDate.now()}.zip") },
                modifier = Modifier.weight(1f)
            ) {
                Text("Export .ZIP")
            }
        }

        OutlinedButton(
            onClick = { importBackupLauncher.launch(arrayOf("application/json", "application/zip", "*/*")) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Restore Backup (.json or .zip)")
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Monthly Backup Reminder", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "WorkManager notification every 30 days",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = currentSettings.monthlyBackupReminder,
                onCheckedChange = { viewModel.updateSettings(monthlyBackupReminder = it) }
            )
        }

        HorizontalDivider()

        Text("Google Health & Samsung Health (Health Connect)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            text = when {
                !hcAvailable -> "Health Connect not available on this device."
                hcGranted -> "Connected • Syncs workouts to Google/Samsung Health" + (watchBpm?.let { " • Watch: $it BPM" } ?: "")
                else -> "Connect to sync workouts and read Pixel Watch heart rate."
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (hcAvailable && !hcGranted) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        runCatching {
                            hcPermissionLauncher.launch(HealthConnectManager.PERMISSIONS)
                        }.onFailure {
                            runCatching {
                                context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Connect Health Connect")
                }
                OutlinedButton(
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
                        }
                    }
                ) {
                    Text("Open Settings")
                }
            }
        } else if (hcGranted) {
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Manage Health Connect Permissions")
            }
        }

        HorizontalDivider()

        Text("Cardio Audio Cues", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Voice Announcements (TTS + Ducking)")
            Switch(
                checked = currentSettings.ttsEnabled,
                onCheckedChange = { viewModel.updateSettings(ttsEnabled = it) }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Countdown Beep Cues (3-2-1)")
            Switch(
                checked = currentSettings.beepCuesEnabled,
                onCheckedChange = { viewModel.updateSettings(beepCuesEnabled = it) }
            )
        }

        val installedMusicApps = remember(context) { MediaControlHelper.getInstalledMusicApps(context) }
        if (installedMusicApps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text("Preferred Music App", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                installedMusicApps.forEach { app ->
                    FilterChip(
                        selected = currentSettings.preferredMusicPackage == app.packageName,
                        onClick = { viewModel.updateSettings(preferredMusicPackage = app.packageName) },
                        label = { Text(app.label) }
                    )
                }
            }
        }

        HorizontalDivider()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Workout Alarms (Roast Mode)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Roasts you aloud if you haven't worked out yet when the alarm fires.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = { showAddAlarmDialog = true }) {
                Text("+ Alarm")
            }
        }

        OutlinedButton(
            onClick = {
                val roast = viewModel.getRandomRoastPreview()
                testRoastText = roast
                context.startService(
                    Intent(context, RoastSpeakerService::class.java).apply {
                        putExtra(RoastSpeakerService.EXTRA_ROAST_TEXT, roast)
                    }
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Alarm, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Test Random Roast (Speak Aloud)")
        }

        testRoastText?.let { roast ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Text(
                    text = roast,
                    modifier = Modifier.padding(12.dp),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        alarms.forEach { alarm ->
            val amPm = if (alarm.hour >= 12) "PM" else "AM"
            val h12 = when {
                alarm.hour == 0 -> 12
                alarm.hour > 12 -> alarm.hour - 12
                else -> alarm.hour
            }
            val timeStr = String.format(java.util.Locale.US, "%d:%02d %s", h12, alarm.minute, amPm)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("$timeStr • ${alarm.label}", fontWeight = FontWeight.Bold)
                        Text(
                            text = formatDaysCsv(alarm.daysCsv),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = alarm.enabled,
                        onCheckedChange = { viewModel.toggleWorkoutAlarm(alarm, it) }
                    )
                    IconButton(onClick = { viewModel.deleteWorkoutAlarm(alarm.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete alarm")
                    }
                }
            }
        }

        if (showAddAlarmDialog) {
            AddWorkoutAlarmDialog(
                onDismiss = { showAddAlarmDialog = false },
                onSave = { h, m, daysCsv, label ->
                    showAddAlarmDialog = false
                    viewModel.addWorkoutAlarm(h, m, daysCsv, label)
                }
            )
        }

        HorizontalDivider()

        Text("Post-Workout AI (BYOK)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = currentSettings.aiProvider == "GEMINI",
                onClick = { viewModel.updateSettings(aiProvider = "GEMINI") },
                label = { Text("Gemini") }
            )
            FilterChip(
                selected = currentSettings.aiProvider == "CLAUDE",
                onClick = { viewModel.updateSettings(aiProvider = "CLAUDE") },
                label = { Text("Claude") }
            )
        }

        OutlinedTextField(
            value = geminiInput,
            onValueChange = { geminiInput = it },
            label = { Text("Gemini API Key") },
            singleLine = true,
            visualTransformation = if (showGemini) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showGemini = !showGemini }) {
                    Icon(if (showGemini) Icons.Default.VisibilityOff else Icons.Default.Visibility, null)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { viewModel.saveGeminiKey(geminiInput) }) {
            Text("Save Gemini Key")
        }

        OutlinedTextField(
            value = claudeInput,
            onValueChange = { claudeInput = it },
            label = { Text("Claude API Key") },
            singleLine = true,
            visualTransformation = if (showClaude) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showClaude = !showClaude }) {
                    Icon(if (showClaude) Icons.Default.VisibilityOff else Icons.Default.Visibility, null)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Button(onClick = { viewModel.saveClaudeKey(claudeInput) }) {
            Text("Save Claude Key")
        }

        HorizontalDivider()

        Text("Companion Web Server", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Self-hosted dashboard for progress trends, conflict pairs, and weight edits.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(
            value = serverUrlInput,
            onValueChange = { serverUrlInput = it },
            label = { Text("Server URL (e.g. http://10.0.0.50:8000)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = serverTokenInput,
            onValueChange = { serverTokenInput = it },
            label = { Text("SYNC_API_TOKEN (optional)") },
            singleLine = true,
            visualTransformation = if (showServerToken) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                IconButton(onClick = { showServerToken = !showServerToken }) {
                    Icon(if (showServerToken) Icons.Default.VisibilityOff else Icons.Default.Visibility, null)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { viewModel.saveServerConfig(serverUrlInput, serverTokenInput) },
                modifier = Modifier.weight(1f)
            ) {
                Text("Save Server")
            }
            OutlinedButton(
                onClick = {
                    viewModel.saveServerConfig(serverUrlInput, serverTokenInput)
                    viewModel.syncWithCompanionServer()
                },
                modifier = Modifier.weight(1f)
            ) {
                Text("Sync Now")
            }
        }
        OutlinedButton(
            onClick = {
                viewModel.saveServerConfig(serverUrlInput, serverTokenInput)
                viewModel.restoreFromServer()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Restore Full Backup from Server (New Phone)")
        }

        HorizontalDivider()

        Text("Learned Rules & Exclusions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

        Text("Conflict Pairs (${conflicts.size})", style = MaterialTheme.typography.labelLarge)
        conflicts.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${pair.exerciseA}  ↔  ${pair.exerciseB}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                IconButton(onClick = { viewModel.removeConflict(pair.id) }) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove conflict")
                }
            }
        }

        Text("Blacklisted Exercises (${blacklisted.size})", style = MaterialTheme.typography.labelLarge)
        blacklisted.forEach { ex ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(ex.exerciseName, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                IconButton(onClick = { viewModel.unblacklistExercise(ex.exerciseName) }) {
                    Icon(Icons.Default.Restore, contentDescription = "Restore exercise")
                }
            }
        }

        Text("Active Injury Skips (${skipped.size})", style = MaterialTheme.typography.labelLarge)
        skipped.forEach { ex ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${ex.exerciseName} (until ${LocalDate.ofEpochDay(ex.skipUntilEpochDay!!)})",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall
                )
                IconButton(onClick = { viewModel.clearInjurySkip(ex.exerciseName) }) {
                    Icon(Icons.Default.Restore, contentDescription = "Clear injury skip")
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun HistoryScreen(
    viewModel: WorkoutViewModel,
    modifier: Modifier = Modifier
) {
    val logs by viewModel.recentLogs.collectAsState()
    val baselines by viewModel.baselines.collectAsState()
    var tab by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Recent Logs (${logs.size})") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Baselines (${baselines.size})") })
        }

        if (tab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(logs) { log ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.exerciseName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${log.date} • ${log.circuitLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = when {
                                    log.durationSeconds > 0 && log.reps == 0 -> "${log.durationSeconds}s"
                                    log.weightLbs > 0.0 -> "${log.weightLbs} lb × ${log.reps}"
                                    else -> "${log.reps} reps"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(baselines) { b ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(b.exerciseName, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${b.muscleGroup} • ${b.equipment}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Cur: ${b.lastWeightLbs} lb × ${b.targetReps}", fontWeight = FontWeight.Bold)
                                Text("Max: ${b.maxWeightLbs} lb", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddWorkoutAlarmDialog(
    onDismiss: () -> Unit,
    onSave: (hour: Int, minute: Int, daysCsv: String, label: String) -> Unit
) {
    var hour by remember { mutableIntStateOf(6) }
    var minute by remember { mutableIntStateOf(0) }
    var label by remember { mutableStateOf("Morning Workout") }
    var selectedDays by remember { mutableStateOf(setOf(1, 2, 3, 4, 5)) }
    val dayNames = listOf(1 to "M", 2 to "T", 3 to "W", 4 to "Th", 5 to "F", 6 to "Sa", 7 to "Su")

    val amPm = if (hour >= 12) "PM" else "AM"
    val h12 = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    val timeText = String.format(java.util.Locale.US, "%d:%02d %s", h12, minute, amPm)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Workout Alarm") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { hour = (hour + 23) % 24 }, modifier = Modifier.weight(1f)) {
                        Text("-1 Hr")
                    }
                    OutlinedButton(onClick = { hour = (hour + 1) % 24 }, modifier = Modifier.weight(1f)) {
                        Text("+1 Hr")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { minute = (minute + 55) % 60 }, modifier = Modifier.weight(1f)) {
                        Text("-5 Min")
                    }
                    OutlinedButton(onClick = { minute = (minute + 5) % 60 }, modifier = Modifier.weight(1f)) {
                        Text("+5 Min")
                    }
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Alarm Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dayNames.forEach { (num, name) ->
                        val active = num in selectedDays
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedDays = if (active && selectedDays.size > 1) {
                                    selectedDays - num
                                } else {
                                    selectedDays + num
                                }
                            },
                            label = { Text(name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val csv = selectedDays.sorted().joinToString(",")
                onSave(hour, minute, csv, label)
            }) {
                Text("Save Alarm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatDaysCsv(csv: String): String {
    val map = mapOf(1 to "Mon", 2 to "Tue", 3 to "Wed", 4 to "Thu", 5 to "Fri", 6 to "Sat", 7 to "Sun")
    val nums = csv.split(",").mapNotNull { it.trim().toIntOrNull() }.sorted()
    if (nums == listOf(1, 2, 3, 4, 5, 6, 7)) return "Every day"
    if (nums == listOf(1, 2, 3, 4, 5)) return "Weekdays"
    if (nums == listOf(6, 7)) return "Weekends"
    return nums.mapNotNull { map[it] }.joinToString(", ")
}
