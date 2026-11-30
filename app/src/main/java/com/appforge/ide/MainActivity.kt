package com.appforge.ide

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val colorScheme = darkColorScheme(
            primary = Color(0xFF38BDF8),
            secondary = Color(0xFF10B981),
            background = Color(0xFF090D16),
            surface = Color(0xFF111827),
            onPrimary = Color(0xFF090D16),
            onSecondary = Color(0xFF090D16),
            onBackground = Color(0xFFF8FAFC),
            onSurface = Color(0xFFF8FAFC)
        )
        setContent {
            val appState = remember { AppState(applicationContext) }
            MaterialTheme(colorScheme = colorScheme) {
                AppForgeRoot(state = appState)
            }
        }
    }
}
