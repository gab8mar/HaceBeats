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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.hacebeats.studio.data.db.MidiNoteEntity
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

private data class PianoKeyDef(
    val note: String,
    val midiNote: Int,
    val isSharp: Boolean,
    val inMinorScale: Boolean
)

private data class InstrumentProgramDef(val programId: Int, val label: String)

private val InstrumentPrograms = listOf(
    InstrumentProgramDef(0, "Grand Piano"),
    InstrumentProgramDef(1, "Sub Bass"),
    InstrumentProgramDef(2, "Matrix Lead"),
    InstrumentProgramDef(3, "SF2 Bank")
)

private val PianoOctaveKeys = listOf(
    PianoKeyDef("C5", 72, isSharp = false, inMinorScale = true),
    PianoKeyDef("B4", 71, isSharp = false, inMinorScale = false),
    PianoKeyDef("A#4", 70, isSharp = true, inMinorScale = true),
    PianoKeyDef("A4", 69, isSharp = false, inMinorScale = false),
    PianoKeyDef("G#4", 68, isSharp = true, inMinorScale = true),
    PianoKeyDef("G4", 67, isSharp = false, inMinorScale = true),
    PianoKeyDef("F#4", 66, isSharp = true, inMinorScale = false),
    PianoKeyDef("F4", 65, isSharp = false, inMinorScale = true),
    PianoKeyDef("E4", 64, isSharp = false, inMinorScale = false),
    PianoKeyDef("D#4", 63, isSharp = true, inMinorScale = true),
    PianoKeyDef("D4", 62, isSharp = false, inMinorScale = true),
    PianoKeyDef("C#4", 61, isSharp = true, inMinorScale = false),
    PianoKeyDef("C4", 60, isSharp = false, inMinorScale = true)
)

@Composable
fun PianoRollScreen(
    midiNotes: List<MidiNoteEntity>,
    stepCount: Int,
    selectedProgram: Int,
    currentStep: Int,
    isRecordingPiano: Boolean,
    onSelectProgram: (Int) -> Unit,
    onToggleRecord: () -> Unit,
    onToggleNote: (Int, Int) -> Unit,
    onPianoKeyDown: (Int) -> Unit,
    onPianoKeyUp: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var scaleGuideEnabled by remember { mutableStateOf(true) }
    val activeSet = remember(midiNotes) {
        midiNotes.map { Pair(it.midiNote, it.startStep) }.toSet()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MatrixBlack)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Cabecera + Botón dedicado RECORD PIANO
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PIANO ROLL // GRABACIÓN EN VIVO",
                    style = MaterialTheme.typography.labelLarge,
                    color = MatrixGreen
                )
                Text(
                    text = if (isRecordingPiano) {
                        "GRABANDO: Toca teclas para anotar y guardar pista"
                    } else {
                        "Presiona REC y toca el teclado para grabar pista"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isRecordingPiano) MatrixDanger else MatrixTextSecondary
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (isRecordingPiano) MatrixDanger else MatrixSurface)
                        .border(1.dp, MatrixDanger, RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleRecord)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isRecordingPiano) MatrixWhite else MatrixDanger)
                    )
                    Text(
                        text = if (isRecordingPiano) "GUARDAR PISTA" else "REC PIANO",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isRecordingPiano) MatrixWhite else MatrixDanger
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
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (scaleGuideEnabled) "ESC ON" else "ESC OFF",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (scaleGuideEnabled) MatrixGreen else MatrixTextSecondary
                    )
                }
            }
        }

        // Selector de instrumento MIDI / SoundFont
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            InstrumentPrograms.forEach { prog ->
                val selected = selectedProgram == prog.programId
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) MatrixGreenContainer else MatrixSurface)
                        .border(
                            1.dp,
                            if (selected) MatrixGreen else MatrixBorder,
                            RoundedCornerShape(6.dp)
                        )
                        .clickable { onSelectProgram(prog.programId) }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = prog.label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (selected) MatrixGreen else MatrixTextSecondary
                    )
                }
            }
        }

        // Rejilla Piano Roll vertical con teclado táctil y playhead sincronizado
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixSurface)
                .border(1.dp, if (isRecordingPiano) MatrixDanger else MatrixBorder, RoundedCornerShape(8.dp))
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
                    LivePianoKey(
                        keyDef = keyDef,
                        onDown = { onPianoKeyDown(keyDef.midiNote) },
                        onUp = { onPianoKeyUp(keyDef.midiNote) }
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(horizontalScroll)
                    ) {
                        for (col in 0 until stepCount) {
                            val isSelected = activeSet.contains(Pair(keyDef.midiNote, col))
                            val isPlayhead = col == currentStep
                            val cellBg = when {
                                isSelected && isPlayhead -> MatrixWhite
                                isSelected -> MatrixGreen
                                isPlayhead -> MatrixGreenContainer
                                scaleGuideEnabled && keyDef.inMinorScale -> MatrixSurfaceElevated
                                else -> MatrixBlack
                            }
                            val cellBorder = if (isPlayhead) {
                                MatrixGreen
                            } else if (col % 4 == 0) {
                                MatrixGreenDark
                            } else {
                                MatrixBorder
                            }

                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(34.dp)
                                    .background(cellBg)
                                    .border(0.5.dp, cellBorder)
                                    .clickable { onToggleNote(keyDef.midiNote, col) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LivePianoKey(
    keyDef: PianoKeyDef,
    onDown: () -> Unit,
    onUp: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }

    val bgColor = when {
        pressed -> MatrixGreen
        keyDef.isSharp -> MatrixBlack
        else -> MatrixWhite
    }
    val textColor = when {
        pressed -> MatrixBlack
        keyDef.isSharp -> MatrixGreen
        else -> MatrixBlack
    }

    Box(
        modifier = Modifier
            .width(68.dp)
            .height(34.dp)
            .background(bgColor)
            .border(0.5.dp, MatrixBorder)
            .pointerInput(keyDef.midiNote) {
                awaitPointerEventScope {
                    while (true) {
                        awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        onDown()
                        waitForUpOrCancellation()
                        pressed = false
                        onUp()
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Text(
            text = keyDef.note,
            style = MaterialTheme.typography.labelMedium,
            color = textColor,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}
