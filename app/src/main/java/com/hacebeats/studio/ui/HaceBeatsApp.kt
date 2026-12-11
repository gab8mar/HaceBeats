package com.hacebeats.studio.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
    val engineInfo = remember { NativeAudioBridge.getEngineInfo() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MatrixBlack,
        topBar = {
            StudioTopBar(
                bpm = bpm,
                isPlaying = isPlaying,
                engineInfo = engineInfo,
                onBpmChange = { bpm = it },
                onTogglePlay = { isPlaying = !isPlaying }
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
