package com.hacebeats.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.hacebeats.studio.audio.NativeAudioBridge
import com.hacebeats.studio.ui.theme.MatrixAmber
import com.hacebeats.studio.ui.theme.MatrixBlack
import com.hacebeats.studio.ui.theme.MatrixBorder
import com.hacebeats.studio.ui.theme.MatrixGreen
import com.hacebeats.studio.ui.theme.MatrixGreenContainer
import com.hacebeats.studio.ui.theme.MatrixGreenDark
import com.hacebeats.studio.ui.theme.MatrixSurface
import com.hacebeats.studio.ui.theme.MatrixSurfaceElevated
import com.hacebeats.studio.ui.theme.MatrixTextSecondary
import com.hacebeats.studio.ui.theme.MatrixWhite
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class DrumPadDef(val id: Int, val label: String, val shortCode: String)

private val DrumPads = listOf(
    DrumPadDef(0, "KICK 808", "PAD 1"),
    DrumPadDef(1, "SNARE", "PAD 2"),
    DrumPadDef(2, "HI-HAT", "PAD 3"),
    DrumPadDef(3, "CLAP", "PAD 4")
)

private data class ChannelUiState(
    val name: String,
    val tag: String,
    val drumId: Int?,
    val previewMidiNote: Int?,
    val steps: MutableList<Boolean>,
    var muted: Boolean = false,
    var solo: Boolean = false
)

@Composable
fun SequencerScreen(modifier: Modifier = Modifier) {
    var stepCount by remember { mutableIntStateOf(16) }
    val scope = rememberCoroutineScope()
    val channels = remember {
        mutableStateListOf(
            ChannelUiState("Kick 808", "DRM", drumId = 0, previewMidiNote = null, steps = MutableList(32) { it % 4 == 0 }),
            ChannelUiState("Snare", "DRM", drumId = 1, previewMidiNote = null, steps = MutableList(32) { it % 8 == 4 }),
            ChannelUiState("Hi-Hat", "DRM", drumId = 2, previewMidiNote = null, steps = MutableList(32) { it % 2 == 0 }),
            ChannelUiState("Bass Sub", "SYN", drumId = null, previewMidiNote = 48, steps = MutableList(32) { it == 0 || it == 6 || it == 10 })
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
        // Pads táctiles en tiempo real (Oboe C++17)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "PADS TÁCTILES EN VIVO (OBOE LOW-LATENCY)",
                style = MaterialTheme.typography.labelLarge,
                color = MatrixGreen
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DrumPads.forEach { pad ->
                    LiveDrumPad(
                        pad = pad,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Cabecera de patrón y selector 16/32 steps
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CHANNEL RACK // PATRÓN 01",
                    style = MaterialTheme.typography.labelLarge,
                    color = MatrixGreen
                )
                Text(
                    text = "Toca el canal para preescuchar o arma los pasos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MatrixTextSecondary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(16, 32).forEach { count ->
                    val selected = stepCount == count
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) MatrixGreenContainer else MatrixSurface)
                            .border(
                                1.dp,
                                if (selected) MatrixGreen else MatrixBorder,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { stepCount = count }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "${count}P",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) MatrixGreen else MatrixTextSecondary
                        )
                    }
                }
            }
        }

        // Lista de canales
        channels.forEachIndexed { channelIdx, channel ->
            ChannelRackRow(
                channel = channel,
                stepCount = stepCount,
                onPreviewChannel = {
                    if (channel.drumId != null) {
                        NativeAudioBridge.triggerDrum(channel.drumId, 0.95f)
                    } else if (channel.previewMidiNote != null) {
                        val note = channel.previewMidiNote
                        NativeAudioBridge.noteOn(note, 0.85f, program = 1)
                        scope.launch {
                            delay(220L)
                            NativeAudioBridge.noteOff(note)
                        }
                    }
                },
                onToggleStep = { stepIdx ->
                    val updated = channel.steps.toMutableList()
                    val enabling = !updated[stepIdx]
                    updated[stepIdx] = enabling
                    channels[channelIdx] = channel.copy(steps = updated)
                    if (enabling && channel.drumId != null) {
                        NativeAudioBridge.triggerDrum(channel.drumId, 0.7f)
                    }
                },
                onToggleMute = {
                    channels[channelIdx] = channel.copy(muted = !channel.muted)
                },
                onToggleSolo = {
                    channels[channelIdx] = channel.copy(solo = !channel.solo)
                }
            )
        }
    }
}

@Composable
private fun LiveDrumPad(
    pad: DrumPadDef,
    modifier: Modifier = Modifier
) {
    var pressed by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .height(62.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) MatrixGreen else MatrixSurface)
            .border(1.5.dp, if (pressed) MatrixWhite else MatrixGreenDark, RoundedCornerShape(8.dp))
            .pointerInput(pad.id) {
                awaitPointerEventScope {
                    while (true) {
                        awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        NativeAudioBridge.triggerDrum(pad.id, 1.0f)
                        waitForUpOrCancellation()
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = pad.shortCode,
                style = MaterialTheme.typography.labelSmall,
                color = if (pressed) MatrixBlack else MatrixTextSecondary
            )
            Text(
                text = pad.label,
                style = MaterialTheme.typography.labelMedium,
                color = if (pressed) MatrixBlack else MatrixWhite
            )
        }
    }
}

@Composable
private fun ChannelRackRow(
    channel: ChannelUiState,
    stepCount: Int,
    onPreviewChannel: () -> Unit,
    onToggleStep: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSolo: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MatrixSurface)
            .border(1.dp, MatrixBorder, RoundedCornerShape(8.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClick = onPreviewChannel)
                    .padding(vertical = 2.dp, horizontal = 2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(MatrixSurfaceElevated)
                        .border(1.dp, MatrixGreenDark, RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = channel.tag,
                        style = MaterialTheme.typography.labelSmall,
                        color = MatrixGreen
                    )
                }
                Text(
                    text = channel.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (channel.muted) MatrixTextSecondary else MatrixWhite
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CompactToggleChip(
                    label = "M",
                    active = channel.muted,
                    activeColor = MatrixAmber,
                    onClick = onToggleMute
                )
                CompactToggleChip(
                    label = "S",
                    active = channel.solo,
                    activeColor = MatrixGreen,
                    onClick = onToggleSolo
                )
            }
        }

        // Rejilla de pasos por grupos de 4 (estilo FL Studio)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (step in 0 until stepCount) {
                val active = channel.steps[step]
                val isGroupStart = step % 4 == 0
                val groupTint = (step / 4) % 2 == 0
                val bgColor = when {
                    active -> MatrixGreen
                    groupTint -> MatrixSurfaceElevated
                    else -> MatrixBlack
                }
                val borderColor = if (active) MatrixWhite else if (isGroupStart) MatrixGreenDark else MatrixBorder

                Box(
                    modifier = Modifier
                        .size(width = 28.dp, height = 38.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(bgColor)
                        .border(1.dp, borderColor, RoundedCornerShape(4.dp))
                        .clickable { onToggleStep(step) },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        text = "${step + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (active) MatrixBlack else MatrixTextSecondary,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
                if ((step + 1) % 4 == 0 && step < stepCount - 1) {
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }
        }
    }
}

@Composable
private fun CompactToggleChip(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(width = 28.dp, height = 24.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (active) activeColor.copy(alpha = 0.2f) else MatrixSurfaceElevated)
            .border(1.dp, if (active) activeColor else MatrixBorder, RoundedCornerShape(4.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) activeColor else MatrixTextSecondary
        )
    }
}
