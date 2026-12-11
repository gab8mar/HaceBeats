package com.hacebeats.studio.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.hacebeats.studio.data.db.AudioTrackEntity
import com.hacebeats.studio.ui.DspUiParams
import com.hacebeats.studio.ui.theme.MatrixAmber
import com.hacebeats.studio.ui.theme.MatrixBlack
import com.hacebeats.studio.ui.theme.MatrixBorder
import com.hacebeats.studio.ui.theme.MatrixDanger
import com.hacebeats.studio.ui.theme.MatrixGreen
import com.hacebeats.studio.ui.theme.MatrixGreenContainer
import com.hacebeats.studio.ui.theme.MatrixGreenDark
import com.hacebeats.studio.ui.theme.MatrixSurface
import com.hacebeats.studio.ui.theme.MatrixSurfaceElevated
import com.hacebeats.studio.ui.theme.MatrixTextSecondary
import com.hacebeats.studio.ui.theme.MatrixWhite
import kotlin.math.roundToInt

@Composable
fun TimelineRemixScreen(
    audioTracks: List<AudioTrackEntity>,
    isRecordingVocal: Boolean,
    dspParams: DspUiParams,
    onToggleVocalRecord: () -> Unit,
    onConvertVocalToMidi: () -> Unit,
    onRenderSynthVoice: () -> Unit,
    onUpdateDspParams: (DspUiParams) -> Unit,
    onImportAudioForRemix: (Uri) -> Unit,
    onApplyRemixTransform: (Float, Int, Float, Float, Boolean) -> Unit,
    onToggleTrackMute: (AudioTrackEntity) -> Unit,
    onDeleteTrack: (AudioTrackEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleVocalRecord()
        }
    }
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportAudioForRemix(uri)
    }

    var tempoScale by remember { mutableFloatStateOf(1.0f) }
    var pitchSemitones by remember { mutableIntStateOf(0) }
    var chopStart by remember { mutableFloatStateOf(0.0f) }
    var chopEnd by remember { mutableFloatStateOf(1.0f) }
    var reverseEnabled by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MatrixBlack)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "TIMELINE MULTIPISTA & PISTAS GUARDADAS",
            style = MaterialTheme.typography.labelLarge,
            color = MatrixGreen
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixSurface)
                .border(1.dp, MatrixBorder, RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TimelineStaticRow("Patrón 01 • Batería & Bajo", "RACK")
            TimelineStaticRow("Melodía • Piano Roll MIDI", "MIDI")

            if (audioTracks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(6.dp))
                        .background(MatrixSurfaceElevated)
                        .border(1.dp, MatrixBorder, RoundedCornerShape(6.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = "Sin pistas de audio aún. Usa REC PIANO o Grabar Voz abajo para añadir pistas al proyecto.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MatrixTextSecondary
                    )
                }
            } else {
                audioTracks.forEach { track ->
                    SavedAudioTrackRow(
                        track = track,
                        onToggleMute = { onToggleTrackMute(track) },
                        onDelete = { onDeleteTrack(track) }
                    )
                }
            }
        }

        // Estudio Vocal, Tarareo a MIDI (YIN) y Voz Sintética
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixSurface)
                .border(1.dp, MatrixBorder, RoundedCornerShape(8.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "VOZ, TARAREO A MIDI (YIN) & VOZ SINTÉTICA",
                style = MaterialTheme.typography.labelMedium,
                color = MatrixGreen
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isRecordingVocal) MatrixDanger else MatrixGreenContainer)
                        .border(
                            1.dp,
                            if (isRecordingVocal) MatrixWhite else MatrixGreen,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable {
                            val granted = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted || isRecordingVocal) {
                                onToggleVocalRecord()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (isRecordingVocal) "DETENER MIC" else "GRABAR VOZ",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isRecordingVocal) MatrixWhite else MatrixGreen
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MatrixSurfaceElevated)
                        .border(1.dp, MatrixGreenDark, RoundedCornerShape(6.dp))
                        .clickable(onClick = onConvertVocalToMidi)
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "TARAREO → MIDI",
                        style = MaterialTheme.typography.labelMedium,
                        color = MatrixWhite
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(6.dp))
                    .background(MatrixSurfaceElevated)
                    .border(1.dp, MatrixGreen, RoundedCornerShape(6.dp))
                    .clickable(onClick = onRenderSynthVoice)
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "GENERAR VOZ SINTÉTICA (VOCODER NO HUMANO)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MatrixGreen
                )
            }
        }

        // Cadena de Efectos DSP Gratuitos en C++17
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixSurface)
                .border(1.dp, MatrixBorder, RoundedCornerShape(8.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "EFECTOS DSP EN TIEMPO REAL (C++17)",
                style = MaterialTheme.typography.labelMedium,
                color = MatrixGreen
            )

            DspSliderRow("EQ Graves (120Hz)", dspParams.eqLowDb, -12f..12f, "${dspParams.eqLowDb.roundToInt()} dB") {
                onUpdateDspParams(dspParams.copy(eqLowDb = it))
            }
            DspSliderRow("EQ Agudos (6kHz)", dspParams.eqHighDb, -12f..12f, "${dspParams.eqHighDb.roundToInt()} dB") {
                onUpdateDspParams(dspParams.copy(eqHighDb = it))
            }
            DspSliderRow("Reverb Algorítmica", dspParams.reverbMix, 0f..0.8f, "${(dspParams.reverbMix * 100).roundToInt()}%") {
                onUpdateDspParams(dspParams.copy(reverbMix = it))
            }
            DspSliderRow("Delay Sync BPM", dspParams.delayMix, 0f..0.75f, "${(dspParams.delayMix * 100).roundToInt()}%") {
                onUpdateDspParams(dspParams.copy(delayMix = it))
            }
            DspSliderRow("Compresor Dinámico", dspParams.compAmount, 0f..1f, "${(dspParams.compAmount * 100).roundToInt()}%") {
                onUpdateDspParams(dspParams.copy(compAmount = it))
            }
            DspSliderRow("Bitcrusher / Dist", dspParams.bitcrushMix, 0f..1f, "${(dspParams.bitcrushMix * 100).roundToInt()}%") {
                onUpdateDspParams(dspParams.copy(bitcrushMix = it))
            }
        }

        // Deformación Remix (Fase 5 WSOLA)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixSurface)
                .border(1.dp, MatrixBorder, RoundedCornerShape(8.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DEFORMACIÓN DE PISTA (REMIX WSOLA)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MatrixGreen
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MatrixGreenContainer)
                        .border(1.dp, MatrixGreen, RoundedCornerShape(6.dp))
                        .clickable { audioPicker.launch(arrayOf("audio/*")) }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "+ IMPORTAR MP3/WAV",
                        style = MaterialTheme.typography.labelSmall,
                        color = MatrixGreen
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tempo: ${(tempoScale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = MatrixWhite
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RemixAdjustButton("-5%") { tempoScale = (tempoScale - 0.05f).coerceAtLeast(0.6f) }
                    RemixAdjustButton("100%") { tempoScale = 1.0f }
                    RemixAdjustButton("+5%") { tempoScale = (tempoScale + 0.05f).coerceAtMost(1.5f) }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tono (Pitch): ${if (pitchSemitones > 0) "+$pitchSemitones" else "$pitchSemitones"} st",
                    style = MaterialTheme.typography.labelLarge,
                    color = MatrixWhite
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RemixAdjustButton("-1 st") { pitchSemitones = (pitchSemitones - 1).coerceAtLeast(-12) }
                    RemixAdjustButton("0") { pitchSemitones = 0 }
                    RemixAdjustButton("+1 st") { pitchSemitones = (pitchSemitones + 1).coerceAtMost(12) }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Corte (Chop): ${(chopStart * 100).roundToInt()}% – ${(chopEnd * 100).roundToInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MatrixTextSecondary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RemixAdjustButton("0-50%") { chopStart = 0.0f; chopEnd = 0.5f }
                    RemixAdjustButton("25-75%") { chopStart = 0.25f; chopEnd = 0.75f }
                    RemixAdjustButton("100%") { chopStart = 0.0f; chopEnd = 1.0f }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (reverseEnabled) MatrixGreenContainer else MatrixSurfaceElevated)
                        .border(
                            1.dp,
                            if (reverseEnabled) MatrixGreen else MatrixBorder,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { reverseEnabled = !reverseEnabled }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (reverseEnabled) "REVERSE ON" else "REVERSE OFF",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (reverseEnabled) MatrixGreen else MatrixTextSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MatrixGreen)
                        .clickable {
                            onApplyRemixTransform(tempoScale, pitchSemitones, chopStart, chopEnd, reverseEnabled)
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "APLICAR REMIX WSOLA",
                        style = MaterialTheme.typography.labelMedium,
                        color = MatrixBlack
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixSurfaceElevated)
                .border(1.dp, MatrixBorder, RoundedCornerShape(8.dp))
                .padding(10.dp)
        ) {
            Text(
                text = "Nota creativa: La transformación de pistas importadas está orientada a práctica y creación derivativa. Verifica contar con derechos antes de distribuir obras protegidas.",
                style = MaterialTheme.typography.bodySmall,
                color = MatrixTextSecondary
            )
        }
    }
}

@Composable
private fun DspSliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueLabel: String,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodySmall, color = MatrixWhite)
            Text(text = valueLabel, style = MaterialTheme.typography.labelSmall, color = MatrixGreen)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MatrixGreen,
                activeTrackColor = MatrixGreenDark,
                inactiveTrackColor = MatrixSurfaceElevated
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}

@Composable
private fun TimelineStaticRow(title: String, tag: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(MatrixGreenContainer)
            .border(1.dp, MatrixGreenDark, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title, style = MaterialTheme.typography.bodySmall, color = MatrixWhite)
        Text(text = tag, style = MaterialTheme.typography.labelSmall, color = MatrixGreen)
    }
}

@Composable
private fun SavedAudioTrackRow(
    track: AudioTrackEntity,
    onToggleMute: () -> Unit,
    onDelete: () -> Unit
) {
    val secText = String.format("%.1fs", track.durationMs / 1000.0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(MatrixSurfaceElevated)
            .border(1.dp, if (track.muted) MatrixBorder else MatrixGreenDark, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.name,
                style = MaterialTheme.typography.bodySmall,
                color = if (track.muted) MatrixTextSecondary else MatrixWhite
            )
            Text(
                text = "${track.trackType} • $secText • WAV en proyecto",
                style = MaterialTheme.typography.labelSmall,
                color = MatrixGreen
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(if (track.muted) MatrixAmber.copy(alpha = 0.2f) else MatrixSurface)
                    .border(1.dp, if (track.muted) MatrixAmber else MatrixBorder, RoundedCornerShape(4.dp))
                    .clickable(onClick = onToggleMute)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (track.muted) "MUTE" else "ON",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (track.muted) MatrixAmber else MatrixGreen
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(MatrixSurface)
                    .border(1.dp, MatrixDanger, RoundedCornerShape(4.dp))
                    .clickable(onClick = onDelete)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "DEL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MatrixDanger
                )
            }
        }
    }
}

@Composable
private fun RemixAdjustButton(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(5.dp))
            .background(MatrixSurfaceElevated)
            .border(1.dp, MatrixBorder, RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MatrixGreen
        )
    }
}
