package com.hacebeats.studio.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.ViewTimeline
import androidx.compose.ui.graphics.vector.ImageVector

enum class HaceBeatsDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    SEQUENCER(
        route = "sequencer",
        label = "Secuenciador",
        icon = Icons.Rounded.GridView
    ),
    PIANO_ROLL(
        route = "piano_roll",
        label = "Piano Roll",
        icon = Icons.Rounded.Piano
    ),
    TIMELINE(
        route = "timeline",
        label = "Timeline",
        icon = Icons.Rounded.ViewTimeline
    ),
    CLOUD_SOUNDS(
        route = "cloud_sounds",
        label = "Nube",
        icon = Icons.Rounded.CloudDownload
    ),
    EXPORT(
        route = "export",
        label = "Exportar",
        icon = Icons.Rounded.FileUpload
    )
}
