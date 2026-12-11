package com.hacebeats.studio.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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

private data class PianoKeyDef(val note: String, val isSharp: Boolean, val inMinorScale: Boolean)

private val PianoOctaveKeys = listOf(
    PianoKeyDef("C5", isSharp = false, inMinorScale = true),
    PianoKeyDef("B4", isSharp = false, inMinorScale = false),
    PianoKeyDef("A#4", isSharp = true, inMinorScale = true),
    PianoKeyDef("A4", isSharp = false, inMinorScale = false),
    PianoKeyDef("G#4", isSharp = true, inMinorScale = true),
    PianoKeyDef("G4", isSharp = false, inMinorScale = true),
    PianoKeyDef("F#4", isSharp = true, inMinorScale = false),
    PianoKeyDef("F4", isSharp = false, inMinorScale = true),
    PianoKeyDef("E4", isSharp = false, inMinorScale = false),
    PianoKeyDef("D#4", isSharp = true, inMinorScale = true),
    PianoKeyDef("D4", isSharp = false, inMinorScale = true),
    PianoKeyDef("C#4", isSharp = true, inMinorScale = false),
    PianoKeyDef("C4", isSharp = false, inMinorScale = true)
)

@Composable
fun PianoRollScreen(modifier: Modifier = Modifier) {
    var scaleGuideEnabled by remember { mutableStateOf(true) }
    var activeNotes by remember {
        mutableStateOf(
            setOf(
                Pair("C4", 0),
                Pair("D#4", 2),
                Pair("G4", 4),
                Pair("C5", 6),
                Pair("A#4", 8),
                Pair("G4", 10)
            )
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MatrixBlack)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "PIANO ROLL // GRAND PIANO SF2",
                    style = MaterialTheme.typography.labelLarge,
                    color = MatrixGreen
                )
                Text(
                    text = "Escala guía: Do Menor (C Minor) • 16 pasos",
                    style = MaterialTheme.typography.bodySmall,
                    color = MatrixTextSecondary
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (scaleGuideEnabled) MatrixGreenContainer else MatrixSurface)
                    .border(
                        1.dp,
                        if (scaleGuideEnabled) MatrixGreen else MatrixBorder,
                        RoundedCornerShape(6.dp)
                    )
                    .clickable { scaleGuideEnabled = !scaleGuideEnabled }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (scaleGuideEnabled) "ESCALA ON" else "ESCALA OFF",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (scaleGuideEnabled) MatrixGreen else MatrixTextSecondary
                )
            }
        }

        // Rejilla Piano Roll vertical con teclado MIDI fijo a la izquierda y celdas desplazables
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixSurface)
                .border(1.dp, MatrixBorder, RoundedCornerShape(8.dp))
                .verticalScroll(rememberScrollState())
        ) {
            val horizontalScroll = rememberScrollState()
            PianoOctaveKeys.forEach { keyDef ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Tecla de piano lateral
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(34.dp)
                            .background(if (keyDef.isSharp) MatrixBlack else MatrixWhite)
                            .border(0.5.dp, MatrixBorder),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(
                            text = keyDef.note,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (keyDef.isSharp) MatrixGreen else MatrixBlack,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }

                    // Celdas MIDI de tiempo
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(horizontalScroll)
                    ) {
                        for (col in 0 until 16) {
                            val coord = Pair(keyDef.note, col)
                            val isSelected = activeNotes.contains(coord)
                            val cellBg = when {
                                isSelected -> MatrixGreen
                                scaleGuideEnabled && keyDef.inMinorScale -> MatrixSurfaceElevated
                                else -> MatrixBlack
                            }
                            val cellBorder = if (col % 4 == 0) MatrixGreenDark else MatrixBorder

                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(34.dp)
                                    .background(cellBg)
                                    .border(0.5.dp, cellBorder)
                                    .clickable {
                                        activeNotes = if (isSelected) {
                                            activeNotes - coord
                                        } else {
                                            activeNotes + coord
                                        }
                                    }
                            )
                        }
                    }
                }
            }
        }
    }
}
