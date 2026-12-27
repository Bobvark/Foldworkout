package com.foldworkout.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.foldworkout.app.service.PhoneWearSyncManager
import com.foldworkout.app.ui.screens.HistoryScreen
import com.foldworkout.app.ui.screens.SettingsScreen
import com.foldworkout.app.ui.screens.WorkoutAdaptiveRoot
import com.foldworkout.app.ui.theme.FoldWorkoutTheme
import com.foldworkout.app.ui.viewmodel.WorkoutStage
import com.foldworkout.app.ui.viewmodel.WorkoutViewModel

class MainActivity : ComponentActivity() {

    private val requestNotificationPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onResume() {
        super.onResume()
        PhoneWearSyncManager.openWatchApp(this)
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        setContent {
            FoldWorkoutTheme {
                val windowSizeClass = calculateWindowSizeClass(this)
                val vm: WorkoutViewModel = viewModel()
                val session by vm.session.collectAsState()
                val cardioTimer by vm.cardioTimerState.collectAsState()
                val canStepBack by vm.canStepBack.collectAsState()
                val navController = rememberNavController()
                val snackbarHostState = remember { SnackbarHostState() }
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route ?: "workout"

                LaunchedEffect(session.statusMessage) {
                    val msg = session.statusMessage
                    if (!msg.isNullOrBlank() && session.stage != WorkoutStage.FINISHED) {
                        snackbarHostState.showSnackbar(msg)
                        vm.clearStatusMessage()
                    }
                }

                BoxWithConstraints {
                    val hideBottomBar = maxHeight < 340.dp
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!hideBottomBar) {
                                Column {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        tonalElevation = 2.dp,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 4.dp),
                                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.MusicNote,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = "Music Player",
                                                    style = MaterialTheme.typography.labelLarge
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                FilledTonalIconButton(
                                                    onClick = { vm.playOrPauseMusic() },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.PlayArrow,
                                                        contentDescription = "Play or Pause Music",
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                                FilledTonalIconButton(
                                                    onClick = { vm.nextMusicTrack() },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.SkipNext,
                                                        contentDescription = "Next Track",
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    NavigationBar {
                                    NavigationBarItem(
                                        selected = currentRoute == "workout",
                                        onClick = { navController.navigate("workout") { launchSingleTop = true } },
                                        icon = { Icon(Icons.Default.FitnessCenter, contentDescription = "Workout") },
                                        label = { Text("Workout") }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == "history",
                                        onClick = { navController.navigate("history") { launchSingleTop = true } },
                                        icon = { Icon(Icons.Default.History, contentDescription = "History") },
                                        label = { Text("History") }
                                    )
                                    NavigationBarItem(
                                        selected = currentRoute == "settings",
                                        onClick = { navController.navigate("settings") { launchSingleTop = true } },
                                        icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                                        label = { Text("Settings") }
                                    )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = "workout",
                            modifier = Modifier.padding(innerPadding)
                        ) {
                            composable("workout") {
                                BackHandler(enabled = canStepBack && session.stage != WorkoutStage.CARDIO_ACTIVE) {
                                    vm.stepBackSet()
                                }
                                WorkoutAdaptiveRoot(
                                    session = session,
                                    cardioTimer = cardioTimer,
                                    windowSizeClass = windowSizeClass,
                                    viewModel = vm
                                )
                            }
                            composable("history") {
                                HistoryScreen(viewModel = vm)
                            }
                            composable("settings") {
                                SettingsScreen(viewModel = vm)
                            }
                        }
                    }
                }
            }
        }
    }
}
