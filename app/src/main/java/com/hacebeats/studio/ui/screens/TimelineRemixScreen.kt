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
import com.hacebeats.studio.ui.theme.MatrixBlack
import com.hacebeats.studio.ui.theme.MatrixBorder
import com.hacebeats.studio.ui.theme.MatrixGreen
import com.hacebeats.studio.ui.theme.MatrixGreenContainer
import com.hacebeats.studio.ui.theme.MatrixGreenDark
import com.hacebeats.studio.ui.theme.MatrixSurface
import com.hacebeats.studio.ui.theme.MatrixSurfaceElevated
import com.hacebeats.studio.ui.theme.MatrixTextSecondary
import com.hacebeats.studio.ui.theme.MatrixWhite
import kotlin.math.roundToInt

private data class TimelineTrackUi(
    val title: String,
    val type: String,
    val activeBars: List<Boolean>
)

@Composable
fun TimelineRemixScreen(modifier: Modifier = Modifier) {
    var tempoScale by remember { mutableFloatStateOf(1.0f) }
    var pitchSemitones by remember { mutableIntStateOf(0) }
    var reverseEnabled by remember { mutableStateOf(false) }

    val tracks = remember {
        listOf(
            TimelineTrackUi("Track 1 • Batería", "PATRÓN", listOf(true, true, true, true)),
            TimelineTrackUi("Track 2 • Piano MIDI", "MIDI", listOf(false, true, true, true)),
            TimelineTrackUi("Track 3 • Voz / Tarareo", "VOZ", listOf(false, false, true, true)),
            TimelineTrackUi("Track 4 • Pista Remix", "CHOP", listOf(true, true, false, true))
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MatrixBlack)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "TIMELINE MULTIPISTA & REMIX",
            style = MaterialTheme.typography.labelLarge,
            color = MatrixGreen
        )

        // Playlist multipista (4 compases de vista previa)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixSurface)
                .border(1.dp, MatrixBorder, RoundedCornerShape(8.dp))
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tracks.forEach { track ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MatrixWhite
                        )
                        Text(
                            text = track.type,
                            style = MaterialTheme.typography.labelSmall,
                            color = MatrixGreen
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        track.activeBars.forEachIndexed { barIdx, hasClip ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (hasClip) MatrixGreenContainer else MatrixSurfaceElevated)
                                    .border(
                                        1.dp,
                                        if (hasClip) MatrixGreenDark else MatrixBorder,
                                        RoundedCornerShape(4.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (hasClip) "B${barIdx + 1}" else "-",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasClip) MatrixGreen else MatrixTextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Controles rápidos de deformación para Remix (Fase 5 DSP)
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

        // Nota de uso creativo (RFD-001 Sección 3.3)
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
