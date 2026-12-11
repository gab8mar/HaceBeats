package com.hacebeats.studio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.hacebeats.studio.ui.components.StudioBottomNav
import com.hacebeats.studio.ui.components.StudioTopBar
import com.hacebeats.studio.ui.navigation.HaceBeatsDestination
import com.hacebeats.studio.ui.screens.CloudSoundsScreen
import com.hacebeats.studio.ui.screens.ExportScreen
import com.hacebeats.studio.ui.screens.PianoRollScreen
import com.hacebeats.studio.ui.screens.SequencerScreen
import com.hacebeats.studio.ui.screens.TimelineRemixScreen
import com.hacebeats.studio.ui.theme.MatrixBlack
import com.hacebeats.studio.ui.theme.MatrixBorder
import com.hacebeats.studio.ui.theme.MatrixGreen
import com.hacebeats.studio.ui.theme.MatrixGreenContainer
import com.hacebeats.studio.ui.theme.MatrixWhite

@Composable
fun HaceBeatsApp(studioViewModel: StudioViewModel = viewModel()) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val currentDestination = HaceBeatsDestination.entries.find { it.route == currentRoute }
        ?: HaceBeatsDestination.SEQUENCER

    val uiState by studioViewModel.uiState.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> studioViewModel.onEngineLifecycleStart()
                Lifecycle.Event.ON_STOP -> studioViewModel.onEngineLifecycleStop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MatrixBlack,
        topBar = {
            Column {
                StudioTopBar(
                    bpm = uiState.project.bpm,
                    isPlaying = uiState.isPlaying,
                    isRecording = uiState.isRecordingPiano,
                    engineInfo = uiState.engineInfo,
                    onBpmChange = studioViewModel::updateBpm,
                    onTogglePlay = studioViewModel::togglePlay,
                    onToggleRecord = studioViewModel::togglePianoRecord
                )
                uiState.statusBanner?.let { banner ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MatrixGreenContainer)
                            .border(0.5.dp, MatrixBorder)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.labelMedium,
                            color = MatrixWhite,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "OK",
                            style = MaterialTheme.typography.labelMedium,
                            color = MatrixGreen,
                            modifier = Modifier
                                .clickable { studioViewModel.clearStatusBanner() }
                                .padding(start = 8.dp)
                        )
                    }
                }
            }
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
                SequencerScreen(
                    channels = uiState.channels,
                    stepCount = uiState.project.stepCount,
                    swing = uiState.project.swing,
                    currentStep = uiState.currentStep,
                    onStepCountChange = studioViewModel::updateStepCount,
                    onSwingChange = studioViewModel::updateSwing,
                    onToggleStep = studioViewModel::toggleChannelStep,
                    onToggleMute = studioViewModel::toggleChannelMute,
                    onToggleSolo = studioViewModel::toggleChannelSolo,
                    onPreviewChannel = studioViewModel::previewChannel
                )
            }
            composable(HaceBeatsDestination.PIANO_ROLL.route) {
                PianoRollScreen(
                    midiNotes = uiState.midiNotes,
                    stepCount = uiState.project.stepCount,
                    selectedProgram = uiState.project.selectedProgram,
                    currentStep = uiState.currentStep,
                    isRecordingPiano = uiState.isRecordingPiano,
                    onSelectProgram = studioViewModel::updateSelectedProgram,
                    onToggleRecord = studioViewModel::togglePianoRecord,
                    onToggleNote = studioViewModel::toggleMidiGridNote,
                    onPianoKeyDown = studioViewModel::onPianoKeyDown,
                    onPianoKeyUp = studioViewModel::onPianoKeyUp
                )
            }
            composable(HaceBeatsDestination.TIMELINE.route) {
                TimelineRemixScreen(
                    audioTracks = uiState.audioTracks,
                    isRecordingVocal = uiState.isRecordingVocal,
                    dspParams = uiState.dspParams,
                    onToggleVocalRecord = studioViewModel::toggleVocalRecording,
                    onConvertVocalToMidi = studioViewModel::convertLastVocalToMidi,
                    onRenderSynthVoice = studioViewModel::renderSynthVoiceFromLastVocal,
                    onUpdateDspParams = studioViewModel::updateDspParams,
                    onImportAudioForRemix = studioViewModel::importLocalAudioForRemix,
                    onApplyRemixTransform = studioViewModel::applyRemixTransform,
                    onToggleTrackMute = studioViewModel::toggleTrackMute,
                    onDeleteTrack = studioViewModel::deleteTrack
                )
            }
            composable(HaceBeatsDestination.CLOUD_SOUNDS.route) {
                CloudSoundsScreen(
                    packs = uiState.cloudPacks,
                    onSyncCatalog = studioViewModel::syncCloudCatalog,
                    onToggleDownload = studioViewModel::toggleCloudPackDownload,
                    onImportLocalSf2 = studioViewModel::loadSoundFontFromUri
                )
            }
            composable(HaceBeatsDestination.EXPORT.route) {
                ExportScreen(
                    performanceProfile = uiState.performanceProfile,
                    isExporting = uiState.isExporting,
                    exportStatus = uiState.exportStatus,
                    lastExportedPath = uiState.lastExportedPath,
                    audioTrackCount = uiState.audioTracks.size,
                    onExportAndShare = studioViewModel::exportAndShareMp3
                )
            }
        }
    }
}
