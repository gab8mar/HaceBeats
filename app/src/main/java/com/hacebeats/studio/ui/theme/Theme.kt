package com.hacebeats.studio.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val MatrixColorScheme = darkColorScheme(
    primary = MatrixGreen,
    onPrimary = MatrixBlack,
    primaryContainer = MatrixGreenContainer,
    onPrimaryContainer = MatrixWhite,
    secondary = MatrixGreenDark,
    onSecondary = MatrixBlack,
    background = MatrixBlack,
    onBackground = MatrixWhite,
    surface = MatrixSurface,
    onSurface = MatrixWhite,
    surfaceVariant = MatrixSurfaceElevated,
    onSurfaceVariant = MatrixTextSecondary,
    outline = MatrixBorder,
    error = MatrixDanger,
    onError = MatrixWhite
)

@Composable
fun HaceBeatsTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MatrixColorScheme,
        typography = HaceBeatsTypography,
        content = content
    )
}
