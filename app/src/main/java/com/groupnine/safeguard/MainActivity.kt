package com.groupnine.safeguard

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.groupnine.safeguard.navigation.SafeGuardApp
import com.groupnine.safeguard.ui.theme.SafeGuardTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        setContent {
            // Global Dark Mode state — survives rotation / config changes.
            val darkModeState = rememberSaveable(
                saver = Saver(
                    save = { it.value },
                    restore = { mutableStateOf(it) }
                )
            ) { mutableStateOf(false) }

            SafeGuardTheme(darkModeState = darkModeState) {
                SafeGuardApp()
            }
        }
    }
}

@Composable
fun ScreenPreview(darkMode: Boolean = false, screen: @Composable () -> Unit) {
    val darkModeState = rememberSaveable(
        saver = Saver(
            save = { it.value },
            restore = { mutableStateOf(it) }
        )
    ) { mutableStateOf(darkMode) }

    SafeGuardTheme(darkModeState = darkModeState) { screen() }
}