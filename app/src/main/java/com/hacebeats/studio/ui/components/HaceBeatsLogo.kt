package com.hacebeats.studio.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hacebeats.studio.ui.theme.MatrixBlack
import com.hacebeats.studio.ui.theme.MatrixGreen
import com.hacebeats.studio.ui.theme.MatrixGreenDark
import com.hacebeats.studio.ui.theme.MatrixSurface
import com.hacebeats.studio.ui.theme.MatrixWhite

/**
 * Logo vectorial de HaceBeats: teclado piano MIDI geométrico en negro/verde/blanco
 * con símbolo Play centrado en verde terminal.
 */
@Composable
fun HaceBeatsLogo(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height

        // Base del teclado MIDI
        drawRoundRect(
            color = MatrixSurface,
            topLeft = Offset(w * 0.04f, h * 0.14f),
            size = Size(w * 0.92f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f)
        )
        drawRoundRect(
            color = MatrixGreenDark,
            topLeft = Offset(w * 0.04f, h * 0.14f),
            size = Size(w * 0.92f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.08f, w * 0.08f),
            style = Stroke(width = w * 0.035f)
        )

        // 5 teclas blancas
        val keyAreaLeft = w * 0.08f
        val keyAreaWidth = w * 0.84f
        val gap = keyAreaWidth * 0.03f
        val whiteWidth = (keyAreaWidth - gap * 4f) / 5f
        val keyTop = h * 0.19f
        val whiteHeight = h * 0.62f

        for (i in 0 until 5) {
            val left = keyAreaLeft + i * (whiteWidth + gap)
            drawRect(
                color = MatrixWhite,
                topLeft = Offset(left, keyTop),
                size = Size(whiteWidth, whiteHeight)
            )
        }

        // Teclas negras sostenidas (entre 0-1, 1-2, 3-4)
        val blackWidth = whiteWidth * 0.62f
        val blackHeight = whiteHeight * 0.56f
        listOf(0, 1, 3).forEach { idx ->
            val left = keyAreaLeft + idx * (whiteWidth + gap) + whiteWidth - (blackWidth * 0.45f)
            drawRect(
                color = MatrixBlack,
                topLeft = Offset(left, keyTop),
                size = Size(blackWidth, blackHeight)
            )
            drawRect(
                color = MatrixGreenDark,
                topLeft = Offset(left, keyTop),
                size = Size(blackWidth, blackHeight),
                style = Stroke(width = w * 0.02f)
            )
        }

        // Emblema circular central oscuro
        val center = Offset(w * 0.5f, h * 0.5f)
        val badgeRadius = w * 0.25f
        drawCircle(
            color = MatrixBlack,
            radius = badgeRadius,
            center = center
        )
        drawCircle(
            color = MatrixGreen,
            radius = badgeRadius,
            center = center,
            style = Stroke(width = w * 0.045f)
        )

        // Triángulo Play centrado
        val playPath = Path().apply {
            moveTo(center.x - badgeRadius * 0.30f, center.y - badgeRadius * 0.46f)
            lineTo(center.x + badgeRadius * 0.52f, center.y)
            lineTo(center.x - badgeRadius * 0.30f, center.y + badgeRadius * 0.46f)
            close()
        }
        drawPath(path = playPath, color = MatrixGreen)
    }
}
