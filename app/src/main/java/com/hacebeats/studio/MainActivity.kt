package com.hacebeats.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import com.hacebeats.studio.ui.HaceBeatsApp
import com.hacebeats.studio.ui.theme.HaceBeatsTheme
import com.hacebeats.studio.ui.theme.MatrixBlack
import com.hacebeats.studio.ui.theme.MatrixSurface

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(MatrixBlack.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(MatrixSurface.toArgb())
        )
        setContent {
            HaceBeatsTheme {
                HaceBeatsApp()
            }
        }
    }
}
