package com.hacebeats.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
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

private data class ChannelUiState(
    val name: String,
    val tag: String,
    val steps: MutableList<Boolean>,
    var muted: Boolean = false,
    var solo: Boolean = false
)

@Composable
fun SequencerScreen(modifier: Modifier = Modifier) {
    var stepCount by remember { mutableIntStateOf(16) }
    val channels = remember {
        mutableStateListOf(
            ChannelUiState("Kick 808", "DRM", MutableList(32) { it % 4 == 0 }),
            ChannelUiState("Snare", "DRM", MutableList(32) { it % 8 == 4 }),
            ChannelUiState("Hi-Hat", "DRM", MutableList(32) { it % 2 == 0 }),
            ChannelUiState("Bass Sub", "SF2", MutableList(32) { it == 0 || it == 6 || it == 10 })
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
                    text = "Toca los pasos para armar la base rítmica",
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
                onToggleStep = { stepIdx ->
                    val updated = channel.steps.toMutableList()
                    updated[stepIdx] = !updated[stepIdx]
                    channels[channelIdx] = channel.copy(steps = updated)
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
private fun ChannelRackRow(
    channel: ChannelUiState,
    stepCount: Int,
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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
    activeColor: androidx.compose.ui.graphics.Color,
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
