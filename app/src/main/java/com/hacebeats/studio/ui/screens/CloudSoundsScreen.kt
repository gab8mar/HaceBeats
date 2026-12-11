package com.hacebeats.studio.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.hacebeats.studio.data.db.CloudPackEntity
import com.hacebeats.studio.ui.theme.MatrixBlack
import com.hacebeats.studio.ui.theme.MatrixBorder
import com.hacebeats.studio.ui.theme.MatrixGreen
import com.hacebeats.studio.ui.theme.MatrixGreenContainer
import com.hacebeats.studio.ui.theme.MatrixGreenDark
import com.hacebeats.studio.ui.theme.MatrixSurface
import com.hacebeats.studio.ui.theme.MatrixSurfaceElevated
import com.hacebeats.studio.ui.theme.MatrixTextSecondary
import com.hacebeats.studio.ui.theme.MatrixWhite

@Composable
fun CloudSoundsScreen(
    packs: List<CloudPackEntity>,
    onSyncCatalog: () -> Unit,
    onToggleDownload: (CloudPackEntity) -> Unit,
    onImportLocalSf2: (Uri) -> Unit,
    modifier: Modifier = Modifier
) {
    val sf2Picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportLocalSf2(uri)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MatrixBlack)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SONIDOS EN NUBE GRATUITA",
                    style = MaterialTheme.typography.labelLarge,
                    color = MatrixGreen
                )
                Text(
                    text = "Catálogo catalog.json con verificación SHA-256 sin backend propio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MatrixTextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(MatrixGreenContainer)
                    .border(1.dp, MatrixGreen, RoundedCornerShape(6.dp))
                    .clickable(onClick = onSyncCatalog)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "SINCRONIZAR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MatrixGreen
                )
            }
        }

        // Opción directa para cargar cualquier banco SoundFont .sf2 local del dispositivo
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(MatrixSurfaceElevated)
                .border(1.dp, MatrixGreenDark, RoundedCornerShape(8.dp))
                .clickable { sf2Picker.launch(arrayOf("*/*")) }
                .padding(10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "+ CARGAR SOUNDFONT (.SF2) LOCAL EN EL MOTOR OBOE",
                style = MaterialTheme.typography.labelMedium,
                color = MatrixGreen
            )
        }

        packs.forEach { pack ->
            val sizeMb = String.format("%.1f MB", pack.sizeBytes / (1024.0 * 1024.0))
            val shaShort = if (pack.sha256.length > 12) {
                "sha256:${pack.sha256.take(6)}...${pack.sha256.takeLast(4)}"
            } else {
                "sha256:${pack.sha256}"
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MatrixSurface)
                    .border(
                        1.dp,
                        if (pack.isDownloaded) MatrixGreenDark else MatrixBorder,
                        RoundedCornerShape(8.dp)
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = pack.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MatrixWhite
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(MatrixSurfaceElevated)
                            .border(1.dp, MatrixBorder, RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = pack.format,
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
                    Column {
                        Text(
                            text = "${pack.category} • $sizeMb",
                            style = MaterialTheme.typography.bodySmall,
                            color = MatrixTextSecondary
                        )
                        Text(
                            text = shaShort,
                            style = MaterialTheme.typography.labelSmall,
                            color = MatrixTextSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (pack.isDownloaded) MatrixSurfaceElevated else MatrixGreenContainer)
                            .border(
                                1.dp,
                                if (pack.isDownloaded) MatrixBorder else MatrixGreen,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { onToggleDownload(pack) }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = if (pack.isDownloaded) "EN CACHÉ (LIBERAR)" else "DESCARGAR",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (pack.isDownloaded) MatrixTextSecondary else MatrixGreen
                        )
                    }
                }
            }
        }
    }
}
