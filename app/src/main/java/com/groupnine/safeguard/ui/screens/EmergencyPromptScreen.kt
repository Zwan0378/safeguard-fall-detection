package com.groupnine.safeguard.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.groupnine.safeguard.ScreenPreview
import com.groupnine.safeguard.sensor.EmergencySessionManager


@Preview
@Composable
fun EmergencyPromptScreenPreview() {
    ScreenPreview(false) { EmergencyPromptScreen(rememberNavController()) }
}

@Composable
fun EmergencyPromptScreen(navController: NavController) {
    val state by EmergencySessionManager.state.collectAsState()

    // ===== Hold-to-cancel state =====
    // 0f = no progress, 1f = held for the full second → fires cancel.
    val holdProgress = remember { Animatable(0f) }
    var isPressed by remember { mutableStateOf(false) }
    val canCancel = !state.cancelled

    // Drives the progress bar based on press / release.
    LaunchedEffect(isPressed, canCancel) {
        if (!canCancel) {
            // Already cancelled — snap progress back to zero and stop.
            holdProgress.snapTo(0f)
            return@LaunchedEffect
        }
        if (isPressed) {
            // Animate from wherever we are up to 1f. If progress is partial (user released
            // mid-drain then pressed again), the remaining duration is proportional, so
            // the total time the user must actively hold always sums to ~1 second.
            val remainingMs = ((1f - holdProgress.value) * 1000).toInt().coerceAtLeast(50)
            holdProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = remainingMs, easing = LinearEasing)
            )
            // Reaching this line means the animation completed without being cancelled —
            // the user genuinely held for the full second.
            if (holdProgress.value >= 1f) {
                EmergencySessionManager.cancel()
                navController.popBackStack()
            }
        } else {
            // Released before completion — smoothly drain back to 0 over 200ms.
            holdProgress.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 200, easing = LinearEasing)
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(bottom = 110.dp)
    ) {
        // Show a back button only when the alert has been cancelled — at that point
        // there is nothing left to guard against accidental dismissal.
        if (state.cancelled) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .clickable { navController.popBackStack() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        } else {
            // Top breathing room (no back button — user must Hold-to-Cancel to exit
            // this screen, preventing accidental dismissal of an active emergency).
            Spacer(modifier = Modifier.height(80.dp))
        }

        // Header: pill + title + description
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Security,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Safety Protocol Active",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (state.cancelled) "Alert Cancelled" else "Calling for Help",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                lineHeight = 32.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = if (state.cancelled) {
                    "You have cancelled the emergency alert."
                } else {
                    "Your emergency contacts will be notified with your location unless you cancel."
                },
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        // Flexible space — symmetric around the countdown circle
        Spacer(modifier = Modifier.weight(1f))

        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            CountdownCircle(
                countdown = state.remainingSeconds,
                isCancelled = state.cancelled,
                isSent = state.triggerFinalAction
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // Bottom action: Hold-to-cancel button (full-width pill)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(2.dp, CircleShape)
                    .clip(CircleShape) // clips the progress fill to the pill shape
                    .background(MaterialTheme.colorScheme.surface)
                    .drawBehind {
                        // Paint a light-blue rectangle from the left edge whose width
                        // tracks holdProgress (0f..1f). Clipped to pill by .clip() above.
                        val progress = holdProgress.value
                        if (progress > 0f) {
                            drawRect(
                                color = Color(0xFFBBDEFB), // Material Light Blue 100
                                size = Size(width = size.width * progress, height = size.height)
                            )
                        }
                    }
                    .border(2.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .pointerInput(canCancel) {
                        if (!canCancel) return@pointerInput
                        awaitEachGesture {
                            awaitFirstDown()
                            isPressed = true
                            try {
                                waitForUpOrCancellation()
                            } finally {
                                isPressed = false
                            }
                        }
                    }
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (state.cancelled) "Cancelled" else "Cancel Alert",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Pull the Cancel button up from the bottom padding so it doesn't feel stranded.
        Spacer(modifier = Modifier.weight(0.4f))
    }
}

@Composable
private fun CountdownCircle(
    countdown: Int,
    isCancelled: Boolean,
    isSent: Boolean
) {
    val transition = rememberInfiniteTransition(label = "wavy_rings")

    val ring1Scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1_scale"
    )
    val ring1Alpha by transition.animateFloat(
        initialValue = 0.8f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring1_alpha"
    )
    val ring2Scale by transition.animateFloat(
        initialValue = 1.25f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing, delayMillis = 1000),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2_scale"
    )
    val ring2Alpha by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing, delayMillis = 1000),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring2_alpha"
    )

    val emergencyRed = Color(0xFFEF4444)
    val disabledGray = MaterialTheme.colorScheme.outline

    Box(
        modifier = Modifier.size(280.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!isCancelled) {
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .scale(ring1Scale)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        color = emergencyRed.copy(alpha = ring1Alpha),
                        shape = CircleShape
                    )
            )
            Box(
                modifier = Modifier
                    .size(200.dp)
                    .scale(ring2Scale)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        color = emergencyRed.copy(alpha = ring2Alpha),
                        shape = CircleShape
                    )
            )
        }

        Box(
            modifier = Modifier
                .size(200.dp)
                .shadow(12.dp, CircleShape)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .border(
                    width = 4.dp,
                    color = if (isCancelled) disabledGray else emergencyRed,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    isCancelled -> {
                        Text(
                            text = "\u2014",
                            color = disabledGray,
                            fontSize = 72.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 76.sp
                        )
                        Text(
                            text = "SECONDS",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.sp
                        )
                    }
                    isSent -> {
                        Text(
                            text = "SOS",
                            color = emergencyRed,
                            fontSize = 52.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 56.sp,
                            letterSpacing = 2.sp
                        )
                        Text(
                            text = "SENT",
                            color = emergencyRed,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 4.sp
                        )
                    }
                    else -> {
                        Text(
                            text = countdown.toString(),
                            color = emergencyRed,
                            fontSize = 72.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 76.sp
                        )
                        Text(
                            text = "SECONDS",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }
    }
}