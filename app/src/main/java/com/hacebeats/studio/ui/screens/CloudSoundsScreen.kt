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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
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

private data class SoundPackItem(
    val id: String,
    val name: String,
    val format: String,
    val category: String,
    val sizeMb: String,
    val sha256Preview: String
)

private val DefaultCatalogPreview = listOf(
    SoundPackItem("pack_808", "Trap & Reggaeton 808 Kit", "ZIP / WAV", "Baterías", "6.4 MB", "sha256:9f4c...a21e"),
    SoundPackItem("sf_piano", "Matrix Grand & Rhodes", "SF2", "Pianos", "11.2 MB", "sha256:3b81...77c0"),
    SoundPackItem("sf_synth", "Cyber Leads & Pads", "SF3", "Sintetizadores", "4.8 MB", "sha256:e10a...4d92"),
    SoundPackItem("pack_fx", "Risers, Chops & Vinyl FX", "ZIP / WAV", "Efectos", "3.9 MB", "sha256:5c12...8b04")
)

@Composable
fun CloudSoundsScreen(modifier: Modifier = Modifier) {
    val cachedPacks = remember {
        mutableStateMapOf(
            "pack_808" to true,
            "sf_piano" to false,
            "sf_synth" to false,
            "pack_fx" to false
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MatrixBlack)
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "SONIDOS EN NUBE GRATUITA (catalog.json)",
            style = MaterialTheme.typography.labelLarge,
            color = MatrixGreen
        )
        Text(
            text = "Descarga bajo demanda de SoundFonts (.sf2/.sf3) y muestras WAV con verificación SHA-256 sin backend propio.",
            style = MaterialTheme.typography.bodySmall,
            color = MatrixTextSecondary
        )

        DefaultCatalogPreview.forEach { pack ->
            val isCached = cachedPacks[pack.id] == true
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MatrixSurface)
                    .border(1.dp, if (isCached) MatrixGreenDark else MatrixBorder, RoundedCornerShape(8.dp))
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
                            text = "${pack.category} • ${pack.sizeMb}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MatrixTextSecondary
                        )
                        Text(
                            text = pack.sha256Preview,
                            style = MaterialTheme.typography.labelSmall,
                            color = MatrixTextSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isCached) MatrixSurfaceElevated else MatrixGreenContainer)
                            .border(
                                1.dp,
                                if (isCached) MatrixBorder else MatrixGreen,
                                RoundedCornerShape(6.dp)
                            )
                            .clickable { cachedPacks[pack.id] = !isCached }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = if (isCached) "EN CACHÉ (LIBERAR)" else "DESCARGAR",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isCached) MatrixTextSecondary else MatrixGreen
                        )
                    }
                }
            }
        }
    }
}
