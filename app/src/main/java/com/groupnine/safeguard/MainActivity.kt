package com.groupnine.safeguard

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.groupnine.safeguard.data.PreferencesRepository
import com.groupnine.safeguard.data.local.AppDatabase
import com.groupnine.safeguard.location.LocationHelper
import com.groupnine.safeguard.navigation.SafeGuardApp
import com.groupnine.safeguard.ui.theme.SafeGuardTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        val prefsRepo = PreferencesRepository(
            AppDatabase.getInstance(applicationContext).appPreferencesDao()
        )

        setContent {
            val context = LocalContext.current

            // Location permission launcher.
            // Android persists the user's choice automatically — we only re-prompt
            // if permission is currently denied.
            val locationPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { /* result ignored — user choice is persisted by the OS */ }

            // Request location permission once on app launch if not already granted.
            LaunchedEffect(Unit) {
                if (!LocationHelper.hasLocationPermission(context)) {
                    locationPermissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                        )
                    )
                }
            }

            // Global Dark Mode state — survives rotation/config changes via rememberSaveable.
            val darkModeState = rememberSaveable(
                saver = Saver(
                    save = { it.value },
                    restore = { mutableStateOf(it) }
                )
            ) { mutableStateOf(false) }

            var initialized by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                val prefs = prefsRepo.getPreferences()
                darkModeState.value = prefs.darkModeEnabled
                initialized = true
            }

            LaunchedEffect(darkModeState.value, initialized) {
                if (initialized) {
                    prefsRepo.setDarkMode(darkModeState.value)
                }
            }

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