package com.hacebeats.studio.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.hacebeats.studio.ui.theme.MatrixBlack
import com.hacebeats.studio.ui.theme.MatrixBorder
import com.hacebeats.studio.ui.theme.MatrixDanger
import com.hacebeats.studio.ui.theme.MatrixGreen
import com.hacebeats.studio.ui.theme.MatrixGreenContainer
import com.hacebeats.studio.ui.theme.MatrixSurface
import com.hacebeats.studio.ui.theme.MatrixSurfaceElevated
import com.hacebeats.studio.ui.theme.MatrixTextSecondary
import com.hacebeats.studio.ui.theme.MatrixWhite

@Composable
fun StudioTopBar(
    bpm: Int,
    isPlaying: Boolean,
    isRecording: Boolean,
    engineInfo: String,
    onBpmChange: (Int) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleRecord: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MatrixSurface)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                HaceBeatsLogo(size = 32.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "HaceBeats",
                        style = MaterialTheme.typography.titleMedium,
                        color = MatrixWhite,
                        maxLines = 1
                    )
                    Text(
                        text = engineInfo,
                        style = MaterialTheme.typography.labelSmall,
                        color = MatrixGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Control compacto de BPM
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MatrixSurfaceElevated)
                        .border(1.dp, MatrixBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 5.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Bajar BPM",
                        tint = MatrixTextSecondary,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onBpmChange((bpm - 2).coerceAtLeast(60)) }
                    )
                    Text(
                        text = "$bpm",
                        style = MaterialTheme.typography.labelLarge,
                        color = MatrixWhite,
                        modifier = Modifier.padding(horizontal = 5.dp)
                    )
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Subir BPM",
                        tint = MatrixTextSecondary,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onBpmChange((bpm + 2).coerceAtMost(200)) }
                    )
                }

                // Botón RECORD de piano en tiempo real
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isRecording) MatrixDanger else MatrixSurfaceElevated)
                        .border(1.dp, MatrixDanger, RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleRecord)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isRecording) MatrixWhite else MatrixDanger)
                    )
                    Text(
                        text = if (isRecording) "FIN" else "REC",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isRecording) MatrixWhite else MatrixDanger
                    )
                }

                // Botón maestro Play / Stop
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isPlaying) MatrixGreen else MatrixGreenContainer)
                        .border(1.dp, MatrixGreen, RoundedCornerShape(6.dp))
                        .clickable(onClick = onTogglePlay)
                        .padding(horizontal = 8.dp, vertical = 5.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Detener" else "Reproducir",
                        tint = if (isPlaying) MatrixBlack else MatrixGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MatrixBorder)
    }
}
