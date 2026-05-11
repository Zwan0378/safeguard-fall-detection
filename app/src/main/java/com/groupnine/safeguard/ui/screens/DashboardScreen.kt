package com.groupnine.safeguard.ui.screens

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.groupnine.safeguard.ScreenPreview
import com.groupnine.safeguard.data.ActiveUser
import com.groupnine.safeguard.data.Status
import com.groupnine.safeguard.data.User
import com.groupnine.safeguard.session.Session
import com.groupnine.safeguard.ui.theme.GradientEnd
import com.groupnine.safeguard.ui.theme.GradientStart

@Preview
@Composable
fun SeniorModeContentPreview() {
    val user = ActiveUser("Arthur Miller")
    user.addCarer(User("Sarah Jennings", Status.ACTIVE))
    Session.login(user)

    ScreenPreview(false) { DashboardScreen(rememberNavController()) }
}

@Preview
@Composable
fun CarerModeContentPreview() {
    val user = ActiveUser("Sarah Jennings")
    user.addSenior(User("Elena Rossi", Status.ACTIVE, 82))
    user.addSenior(User("John Doe", Status.LOW_BATTERY, 12))
    user.addSenior(User("Maria Lopez", Status.ALERT, 97))
    Session.login(user)

    ScreenPreview(false) { DashboardScreen(rememberNavController()) }
}

@Composable
fun DashboardScreen(navController: NavController) {
    var seniorMode by rememberSaveable {
        mutableStateOf(Session.currentUser.value?.let { !it.isCarer() } ?: true)
    }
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
                    onClick = { seniorMode = true }
                )
                ModeToggleButton(
                    text = "Carer Mode",
                    isActive = !seniorMode,
                    onClick = { seniorMode = false }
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