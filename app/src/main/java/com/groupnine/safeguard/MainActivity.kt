package com.groupnine.safeguard

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.groupnine.safeguard.data.PreferencesRepository
import com.groupnine.safeguard.data.local.AppDatabase
import com.groupnine.safeguard.location.LocationHelper
import com.groupnine.safeguard.navigation.Routes
import com.groupnine.safeguard.navigation.SafeGuardApp
import com.groupnine.safeguard.session.Session
import com.groupnine.safeguard.ui.theme.SafeGuardTheme

class MainActivity : ComponentActivity() {
    private lateinit var navController: NavHostController
    private var pendingDestination: String? = null

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        createSosAlertsChannel()
        createEmergencyPromptChannel()

        setShowWhenLocked(true)
        setTurnScreenOn(true)

        handleIntent(intent)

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
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.POST_NOTIFICATIONS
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
                this.navController = rememberNavController()
                SafeGuardApp(this.navController)

                LaunchedEffect(this.navController) {
                    tryNavigate(null)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val destination = intent?.getStringExtra("navigate_to")
        if (destination != null) {
            pendingDestination = destination
            tryNavigate(intent)
        }
    }

    private fun tryNavigate(intent: Intent?) {
        val destination = pendingDestination ?: return
        if (!::navController.isInitialized) return

        when (destination) {
            "emergency_prompt" -> {
                navController.navigate(Routes.EMERGENCY_PROMPT) {
                    launchSingleTop = true
                    popUpTo(navController.graph.startDestinationId)
                }
            }
            "emergency_reporting" -> {
                navController.navigate(Routes.EMERGENCY_REPORTING) {
                    launchSingleTop = true
                    val uid = intent?.getStringExtra("senior_uid")
                    if (uid != null) Session.setReport(uid)
                    popUpTo(navController.graph.startDestinationId)
                }
            }
        }

        pendingDestination = null
    }

    private fun createSosAlertsChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "sos_alerts",
                "SOS Alerts",
                NotificationManager.IMPORTANCE_HIGH
            )

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun createEmergencyPromptChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "emergency_channel",
                "Emergency Broadcast",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }

            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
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