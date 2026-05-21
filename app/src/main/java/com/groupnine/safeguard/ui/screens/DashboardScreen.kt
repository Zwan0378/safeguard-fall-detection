package com.groupnine.safeguard.ui.screens

import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.groupnine.safeguard.ScreenPreview
import com.groupnine.safeguard.data.ActiveUser
import com.groupnine.safeguard.data.PreferencesRepository
import com.groupnine.safeguard.data.User
import com.groupnine.safeguard.data.local.AppDatabase
import com.groupnine.safeguard.session.Session
import com.groupnine.safeguard.ui.theme.GradientEnd
import com.groupnine.safeguard.ui.theme.GradientStart
import kotlinx.coroutines.launch

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Preview
@Composable
fun SeniorModeContentPreview() {
    val user = ActiveUser(uid = "1", name = "Arthur Miller")
    user.addCarer(User(uid = "2", name = "Sarah Jennings"))
    Session.login(user)

    ScreenPreview(false) { DashboardScreen(rememberNavController()) }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Preview
@Composable
fun CarerModeContentPreview() {
    val user = ActiveUser(uid = "3", name = "Sarah Jennings")
    user.addSenior(User(uid = "4", name = "Elena Rossi"))
    user.addSenior(User(uid = "5", name = "John Doe"))
    user.addSenior(User(uid = "6", name = "Maria Lopez"))
    Session.login(user)

    ScreenPreview(false) { DashboardScreen(rememberNavController()) }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
fun DashboardScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val prefsRepo = remember {
        PreferencesRepository(AppDatabase.getInstance(context).appPreferencesDao())
    }
    val prefs by prefsRepo.observePreferences().collectAsState(initial = null)
    val seniorMode = (prefs?.defaultDashboard ?: "Senior") == "Senior"
    val gradient = Brush.linearGradient(colors = listOf(GradientStart, GradientEnd))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(bottom = 100.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Mode Toggle — stays pinned at the top; scrolling happens inside
        // SeniorModeContent / CarerModeContent below.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(4.dp)
            ) {
                ModeToggleButton(
                    text = "Senior Mode",
                    isActive = seniorMode,
                    onClick = { coroutineScope.launch { prefsRepo.setDefaultDashboard("Senior") } }
                )
                ModeToggleButton(
                    text = "Carer Mode",
                    isActive = !seniorMode,
                    onClick = { coroutineScope.launch { prefsRepo.setDefaultDashboard("Carer") } }
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (seniorMode) {
            SeniorModeContent(navController = navController, gradient = gradient)
        } else {
            CarerModeContent(navController = navController)
        }
    }
}

@Composable
private fun ModeToggleButton(text: String, isActive: Boolean, onClick: () -> Unit) {
    val baseModifier = if (isActive) {
        Modifier
            .shadow(elevation = 2.dp, shape = RoundedCornerShape(50.dp))
            .clip(RoundedCornerShape(50.dp))
            .background(MaterialTheme.colorScheme.surface)
    } else {
        Modifier
            .clip(RoundedCornerShape(50.dp))
            .background(Color.Transparent)
    }
    Box(
        modifier = baseModifier
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isActive) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 14.sp
        )
    }
}