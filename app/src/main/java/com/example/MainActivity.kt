package com.example

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import com.example.ui.AppContent
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.UcuyNotesTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = getSharedPreferences("ucuy_prefs", Context.MODE_PRIVATE)
        val initialMode = ThemeMode.entries.firstOrNull {
            it.name == prefs.getString("theme_mode", ThemeMode.SYSTEM.name)
        } ?: ThemeMode.SYSTEM

        setContent {
            var themeMode by remember { mutableStateOf(initialMode) }

            UcuyNotesTheme(themeMode = themeMode) {
                AppContent(
                    themeMode = themeMode,
                    onThemeModeChange = { nextMode ->
                        themeMode = nextMode
                        prefs.edit { putString("theme_mode", nextMode.name) }
                    }
                )
            }
        }
    }
}
