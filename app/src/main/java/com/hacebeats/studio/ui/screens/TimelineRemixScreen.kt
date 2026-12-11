package com.hacebeats.studio.ui.screens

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
import androidx.compose.ui.unit.dp
import com.hacebeats.studio.data.db.AudioTrackEntity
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
    onToggleTrackMute: (AudioTrackEntity) -> Unit,
    onDeleteTrack: (AudioTrackEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var tempoScale by remember { mutableFloatStateOf(1.0f) }
    var pitchSemitones by remember { mutableIntStateOf(0) }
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

        // Pistas MIDI base + Pistas de Audio reales guardadas en Room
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
                        text = "Sin pistas de audio grabadas aún. Presiona REC en el Piano Roll o barra superior para grabar tu interpretación y guardarla aquí.",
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

        // Controles de deformación Remix (se activan en DSP Fase 5)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixSurface)
                .border(1.dp, MatrixBorder, RoundedCornerShape(8.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "DEFORMACIÓN DE PISTA (REMIX / VOCAL)",
                style = MaterialTheme.typography.labelMedium,
                color = MatrixGreen
            )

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
                    text = "Modo Reversa / Chops",
                    style = MaterialTheme.typography.bodySmall,
                    color = MatrixTextSecondary
                )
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
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (reverseEnabled) "REVERSE ON" else "REVERSE OFF",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (reverseEnabled) MatrixGreen else MatrixTextSecondary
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
