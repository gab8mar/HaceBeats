package com.hacebeats.studio.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hacebeats.studio.audio.NativeAudioBridge
import com.hacebeats.studio.ui.components.StudioBottomNav
import com.hacebeats.studio.ui.components.StudioTopBar
import com.hacebeats.studio.ui.navigation.HaceBeatsDestination
import com.hacebeats.studio.ui.screens.CloudSoundsScreen
import com.hacebeats.studio.ui.screens.ExportScreen
import com.hacebeats.studio.ui.screens.PianoRollScreen
import com.hacebeats.studio.ui.screens.SequencerScreen
import com.hacebeats.studio.ui.screens.TimelineRemixScreen
import com.hacebeats.studio.ui.theme.MatrixBlack

@Composable
fun HaceBeatsApp() {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentDestination = HaceBeatsDestination.entries.find { it.route == currentRoute }
        ?: HaceBeatsDestination.SEQUENCER

    var bpm by remember { mutableIntStateOf(128) }
    var isPlaying by remember { mutableStateOf(false) }
    var engineInfo by remember { mutableStateOf(NativeAudioBridge.getEngineInfo()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    NativeAudioBridge.startEngine()
                    engineInfo = NativeAudioBridge.getEngineInfo()
                }
                Lifecycle.Event.ON_STOP -> {
                    NativeAudioBridge.stopEngine()
                    engineInfo = NativeAudioBridge.getEngineInfo()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            NativeAudioBridge.stopEngine()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MatrixBlack,
        topBar = {
            StudioTopBar(
                bpm = bpm,
                isPlaying = isPlaying,
                engineInfo = engineInfo,
                onBpmChange = { bpm = it },
                onTogglePlay = {
                    isPlaying = !isPlaying
                    if (!isPlaying) {
                        NativeAudioBridge.allNotesOff()
                    } else if (!NativeAudioBridge.isRunning()) {
                        NativeAudioBridge.startEngine()
                        engineInfo = NativeAudioBridge.getEngineInfo()
                    }
                }
            )
        },
        bottomBar = {
            StudioBottomNav(
                currentDestination = currentDestination,
                onNavigate = { destination ->
                    navController.navigate(destination.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = HaceBeatsDestination.SEQUENCER.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(HaceBeatsDestination.SEQUENCER.route) {
                SequencerScreen()
            }
            composable(HaceBeatsDestination.PIANO_ROLL.route) {
                PianoRollScreen()
            }
            composable(HaceBeatsDestination.TIMELINE.route) {
                TimelineRemixScreen()
            }
            composable(HaceBeatsDestination.CLOUD_SOUNDS.route) {
                CloudSoundsScreen()
            }
            composable(HaceBeatsDestination.EXPORT.route) {
                ExportScreen()
            }
        }
    }
}
