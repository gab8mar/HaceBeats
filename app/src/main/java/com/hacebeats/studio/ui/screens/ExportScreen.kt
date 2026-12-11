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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.hacebeats.studio.ui.theme.MatrixSurface
import com.hacebeats.studio.ui.theme.MatrixSurfaceElevated
import com.hacebeats.studio.ui.theme.MatrixTextSecondary
import com.hacebeats.studio.ui.theme.MatrixWhite

@Composable
fun ExportScreen(modifier: Modifier = Modifier) {
    var selectedBitrate by remember { mutableIntStateOf(192) }
    var statusMessage by remember { mutableStateOf("Listo para renderizado offline a MP3 (LAME en Fase 6)") }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MatrixBlack)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "EXPORTAR MP3 & COMPARTIR",
            style = MaterialTheme.typography.labelLarge,
            color = MatrixGreen
        )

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
                text = "Calidad de codificación LAME MP3",
                style = MaterialTheme.typography.titleMedium,
                color = MatrixWhite
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(128, 192, 320).forEach { bitrate ->
                    val selected = selectedBitrate == bitrate
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (selected) MatrixGreenContainer else MatrixSurfaceElevated)
                            .border(
                                1.dp,
                                if (selected) MatrixGreen else MatrixBorder,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { selectedBitrate = bitrate }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$bitrate kbps",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) MatrixGreen else MatrixTextSecondary
                        )
                    }
                }
            }

            Text(
                text = "Destino local: Music/HaceBeats/mi_beat_${selectedBitrate}k.mp3",
                style = MaterialTheme.typography.labelMedium,
                color = MatrixTextSecondary
            )
        }

        // Acción directa WhatsApp (RFD-001 Sección 3.6)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixGreen)
                .clickable {
                    statusMessage = "Vista previa: envío directo a WhatsApp configurado (${selectedBitrate} kbps)."
                }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "RENDERIZAR Y COMPARTIR POR WHATSAPP",
                style = MaterialTheme.typography.labelLarge,
                color = MatrixBlack
            )
        }

        // Respaldo selector estándar Android
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixSurface)
                .border(1.dp, MatrixGreen, RoundedCornerShape(8.dp))
                .clickable {
                    statusMessage = "Vista previa: selector estándar FileProvider listo (${selectedBitrate} kbps)."
                }
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "COMPARTIR CON SELECTOR ANDROID",
                style = MaterialTheme.typography.labelLarge,
                color = MatrixGreen
            )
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
                text = statusMessage,
                style = MaterialTheme.typography.labelMedium,
                color = MatrixWhite
            )
        }
    }
}
