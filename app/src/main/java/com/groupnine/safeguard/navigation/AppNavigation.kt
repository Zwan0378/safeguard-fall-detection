package com.groupnine.safeguard.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.firebase.auth.FirebaseAuth
import com.groupnine.safeguard.data.ActiveUser
import com.groupnine.safeguard.data.User
import com.groupnine.safeguard.data.auth.AuthRepository
import com.groupnine.safeguard.session.Session
import com.groupnine.safeguard.ui.components.SafeGuardBottomNav
import com.groupnine.safeguard.ui.components.SafeGuardTopBar
import com.groupnine.safeguard.ui.screens.CarerScanQRScreen
import com.groupnine.safeguard.ui.screens.ForHelpScreen
import com.groupnine.safeguard.ui.screens.SpeedometerScreen
import com.groupnine.safeguard.ui.screens.ChangePasswordScreen
import com.groupnine.safeguard.ui.screens.DashboardScreen
import com.groupnine.safeguard.ui.screens.EditProfileScreen
import com.groupnine.safeguard.ui.screens.EmergencyHistoryScreen
import com.groupnine.safeguard.ui.screens.EmergencyPromptScreen
import com.groupnine.safeguard.ui.screens.EmergencyReportingScreen
import com.groupnine.safeguard.ui.screens.ForgotPasswordScreen
import com.groupnine.safeguard.ui.screens.HowToPairScreen
import com.groupnine.safeguard.ui.screens.LoginScreen
import com.groupnine.safeguard.ui.screens.ManageCarersScreen
import com.groupnine.safeguard.ui.screens.ManageSeniorsScreen
import com.groupnine.safeguard.ui.screens.ProfileScreen
import com.groupnine.safeguard.ui.screens.SeniorQRDisplayScreen
import com.groupnine.safeguard.ui.screens.SignUpScreen

object Routes {
    const val LOGIN = "login"
    const val SIGNUP = "signup"
    const val FORGOT_PASSWORD = "forgot_password"
    const val DASHBOARD = "dashboard"
    const val PROFILE = "profile"
    const val EDIT_PROFILE = "edit_profile"
    const val CHANGE_PASSWORD = "change_password"
    const val EMERGENCY_REPORTING = "emergency_reporting"
    const val EMERGENCY_PROMPT = "emergency_prompt"
    const val EMERGENCY_HISTORY = "emergency_history"
    const val HOW_TO_PAIR = "how_to_pair"
    const val SENIOR_QR_DISPLAY = "senior_qr_display"
    const val CARER_SCAN_QR = "carer_scan_qr"
    const val MANAGE_SENIORS = "manage_seniors"
    const val MANAGE_CARERS = "manage_carers"
    const val FOR_HELP = "for_help"
    const val SPEEDOMETER = "speedometer"
}

private val bottomNavScreens = setOf(
    Routes.DASHBOARD,
    Routes.PROFILE,
    Routes.EMERGENCY_PROMPT
)

private val topBarOnlyScreens = setOf(
    Routes.EDIT_PROFILE,
    Routes.CHANGE_PASSWORD,
    Routes.SENIOR_QR_DISPLAY,
    Routes.CARER_SCAN_QR,
    Routes.HOW_TO_PAIR,
    Routes.MANAGE_SENIORS,
    Routes.MANAGE_CARERS,
    Routes.EMERGENCY_HISTORY,
    Routes.FOR_HELP,
    Routes.SPEEDOMETER
)

private val topBarScreens = setOf(
    Routes.DASHBOARD,
    Routes.PROFILE,
    Routes.EMERGENCY_PROMPT
) + topBarOnlyScreens

@Composable
fun SafeGuardApp() {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.LOGIN

    // If Firebase has a persisted user, skip login screen on app launch.
    val startDestination = remember {
        if (FirebaseAuth.getInstance().currentUser != null) Routes.DASHBOARD
        else Routes.LOGIN
    }

    // Session is in-memory only and is lost across process death.
    // When auto-resuming a Firebase session, refetch the profile from Firestore
    // and rebuild the in-memory Session so Dashboard / Profile show the right user.
    LaunchedEffect(Unit) {
        val firebaseUser = FirebaseAuth.getInstance().currentUser
        if (firebaseUser != null && Session.currentUser.value == null) {
            val profile = AuthRepository().fetchUserProfile(firebaseUser.uid)
            profile?.let { Session.login(it.toActiveUser()) }
        }
    }

    val showBottomNav = currentRoute in bottomNavScreens
    val showTopBar = currentRoute in topBarScreens

    Scaffold(
        topBar = {
            if (showTopBar) {
                SafeGuardTopBar()
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = startDestination,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                composable(Routes.LOGIN) {
                    LoginScreen(navController = navController)
                }
                composable(Routes.SIGNUP) {
                    SignUpScreen(navController = navController)
                }
                composable(Routes.FORGOT_PASSWORD) {
                    ForgotPasswordScreen(navController = navController)
                }
                composable(Routes.DASHBOARD) {
                    DashboardScreen(navController = navController)
                }
                composable(Routes.PROFILE) {
                    ProfileScreen(navController = navController)
                }
                composable(Routes.EDIT_PROFILE) {
                    EditProfileScreen(navController = navController)
                }
                composable(Routes.CHANGE_PASSWORD) {
                    ChangePasswordScreen(navController = navController)
                }
                composable(Routes.EMERGENCY_REPORTING) {
                    EmergencyReportingScreen(navController = navController)
                }
                composable(Routes.EMERGENCY_PROMPT) {
                    EmergencyPromptScreen(navController = navController)
                }
                composable(Routes.EMERGENCY_HISTORY) {
                    EmergencyHistoryScreen(navController = navController)
                }
                composable(Routes.HOW_TO_PAIR) {
                    HowToPairScreen(navController = navController)
                }
                composable(Routes.SENIOR_QR_DISPLAY) {
                    SeniorQRDisplayScreen(navController = navController)
                }
                composable(Routes.CARER_SCAN_QR) {
                    CarerScanQRScreen(navController = navController)
                }
                composable(Routes.MANAGE_SENIORS) {
                    ManageSeniorsScreen(navController = navController)
                }
                composable(Routes.MANAGE_CARERS) {
                    ManageCarersScreen(navController = navController)
                }
                composable(Routes.FOR_HELP) {
                    ForHelpScreen(navController = navController)
                }
                composable(Routes.SPEEDOMETER) {
                    SpeedometerScreen(navController = navController)
                }
            }

            if (showBottomNav) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 4.dp)
                ) {
                    SafeGuardBottomNav(navController = navController, currentRoute = currentRoute)
                }
            }
        }
    }
}