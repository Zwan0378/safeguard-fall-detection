package com.groupnine.safeguard.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.groupnine.safeguard.ScreenPreview
import com.groupnine.safeguard.ui.theme.GradientEnd
import com.groupnine.safeguard.ui.theme.GradientStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val FALL_THRESHOLD = 20f   // m/s² — same as SensorService
private const val MAX_DISPLAY = 35f      // cap the gauge at 35 m/s²

@Preview
@Composable
fun SpeedometerScreenPreview() {
    ScreenPreview(false) { SpeedometerScreen(rememberNavController()) }
}

@Composable
fun SpeedometerScreen(navController: NavController) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var magnitude by remember { mutableFloatStateOf(9.8f) }  // ~gravity at rest
    var isFallDetected by remember { mutableStateOf(false) }
    var isSimulating by remember { mutableStateOf(false) }

    // Smoothed needle value using Animatable
    val needleValue = remember { Animatable(9.8f) }

    // Update needle whenever raw magnitude changes
    LaunchedEffect(magnitude) {
        needleValue.animateTo(
            targetValue = magnitude.coerceIn(0f, MAX_DISPLAY),
            animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing)
        )
    }

    // Register accelerometer listener
    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val m = sqrt(x * x + y * y + z * z)
                magnitude = m
                if (m > FALL_THRESHOLD && !isSimulating) {
                    isFallDetected = true
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        accelerometer?.let {
            sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
        }

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(bottom = 110.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Back + title row
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .shadow(3.dp, CircleShape)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .clickable { navController.popBackStack() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Text(
            text = "Fall Detection",
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Real-time accelerometer monitoring",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Speedometer gauge
        SpeedometerGauge(
            value = needleValue.value,
            maxValue = MAX_DISPLAY,
            fallThreshold = FALL_THRESHOLD,
            isFallDetected = isFallDetected
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Numeric readout
        Text(
            text = "%.1f m/s²".format(magnitude),
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = if (isFallDetected) Color(0xFFEF4444) else MaterialTheme.colorScheme.primary
        )

        Text(
            text = if (isFallDetected) "FALL DETECTED" else if (magnitude > FALL_THRESHOLD * 0.8f) "HIGH IMPACT" else "NORMAL",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.sp,
            color = when {
                isFallDetected -> Color(0xFFEF4444)
                magnitude > FALL_THRESHOLD * 0.8f -> Color(0xFFF59E0B)
                else -> Color(0xFF22C55E)
            }
        )

        if (isFallDetected) {
            Spacer(modifier = Modifier.height(12.dp))
            FallAlertBanner { isFallDetected = false }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Stats cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StatCard(
                label = "Threshold",
                value = "%.0f m/s²".format(FALL_THRESHOLD),
                modifier = Modifier.weight(1f)
            )
            StatCard(
                label = "Current",
                value = "%.1f m/s²".format(magnitude),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Simulation button
        SimulationButton(
            isSimulating = isSimulating,
            onClick = {
                if (!isSimulating) {
                    isSimulating = true
                    scope.launch {
                        // Ramp up to simulate a fall impact
                        repeat(20) { i ->
                            magnitude = 9.8f + (i * 1.3f)
                            delay(60)
                        }
                        magnitude = 28f  // peak impact
                        isFallDetected = true
                        delay(800)
                        // Ramp back down
                        repeat(15) { i ->
                            magnitude = 28f - (i * 1.2f)
                            delay(80)
                        }
                        magnitude = 9.8f
                        isSimulating = false
                    }
                }
            }
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Simulation mode only — no alert is sent to carers.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
    }
}

@Composable
private fun SpeedometerGauge(
    value: Float,
    maxValue: Float,
    fallThreshold: Float,
    isFallDetected: Boolean
) {
    val safeColor = Color(0xFF22C55E)
    val warnColor = Color(0xFFF59E0B)
    val dangerColor = Color(0xFFEF4444)
    val trackColor = MaterialTheme.colorScheme.surfaceContainerLow
    val needleColor = if (isFallDetected) dangerColor else MaterialTheme.colorScheme.onSurface

    val infiniteTransition = rememberInfiniteTransition(label = "fall_glow")
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.6f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_alpha"
    )

    Canvas(modifier = Modifier.size(260.dp)) {
        val cx = size.width / 2
        val cy = size.height / 2
        val radius = size.minDimension / 2f - 20.dp.toPx()
        val strokeW = 22.dp.toPx()
        val arcRect = androidx.compose.ui.geometry.Rect(
            Offset(cx - radius, cy - radius),
            Size(radius * 2, radius * 2)
        )

        // Gauge spans 240° (from 150° to 30° clockwise)
        val startAngle = 150f
        val sweepAngle = 240f

        // Track arc (background)
        drawArc(
            color = trackColor,
            startAngle = startAngle,
            sweepAngle = sweepAngle,
            useCenter = false,
            topLeft = arcRect.topLeft,
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )

        // Safe zone: 0 → threshold (green)
        val safeFraction = (fallThreshold / maxValue).coerceIn(0f, 1f)
        drawArc(
            color = safeColor,
            startAngle = startAngle,
            sweepAngle = sweepAngle * safeFraction,
            useCenter = false,
            topLeft = arcRect.topLeft,
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )

        // Warning zone: threshold → 90% (amber)
        val warnStart = startAngle + sweepAngle * safeFraction
        val warnFraction = ((maxValue * 0.9f - fallThreshold) / maxValue).coerceIn(0f, 1f)
        drawArc(
            color = warnColor,
            startAngle = warnStart,
            sweepAngle = sweepAngle * warnFraction,
            useCenter = false,
            topLeft = arcRect.topLeft,
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )

        // Danger zone: 90% → max (red)
        val dangerStart = warnStart + sweepAngle * warnFraction
        val dangerFraction = 0.1f
        drawArc(
            color = dangerColor,
            startAngle = dangerStart,
            sweepAngle = sweepAngle * dangerFraction,
            useCenter = false,
            topLeft = arcRect.topLeft,
            size = Size(radius * 2, radius * 2),
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
        )

        // Needle
        val needleFraction = (value / maxValue).coerceIn(0f, 1f)
        val needleAngleDeg = startAngle + sweepAngle * needleFraction
        val needleAngleRad = (needleAngleDeg - 90f) * (PI / 180f).toFloat()
        val needleLength = radius - strokeW - 8.dp.toPx()
        val needleTip = Offset(
            cx + needleLength * cos(needleAngleRad),
            cy + needleLength * sin(needleAngleRad)
        )

        if (isFallDetected) {
            drawCircle(
                color = dangerColor.copy(alpha = glowAlpha * 0.3f),
                radius = 18.dp.toPx(),
                center = Offset(cx, cy)
            )
        }

        drawLine(
            color = needleColor,
            start = Offset(cx, cy),
            end = needleTip,
            strokeWidth = 4.dp.toPx(),
            cap = StrokeCap.Round
        )

        // Center cap
        drawCircle(
            color = needleColor,
            radius = 8.dp.toPx(),
            center = Offset(cx, cy)
        )

        // Threshold tick mark
        val tickAngleDeg = startAngle + sweepAngle * safeFraction
        val tickAngleRad = (tickAngleDeg - 90f) * (PI / 180f).toFloat()
        val outerR = radius + strokeW / 2 + 4.dp.toPx()
        val innerR = radius - strokeW / 2 - 4.dp.toPx()
        drawLine(
            color = Color.White,
            start = Offset(cx + innerR * cos(tickAngleRad), cy + innerR * sin(tickAngleRad)),
            end = Offset(cx + outerR * cos(tickAngleRad), cy + outerR * sin(tickAngleRad)),
            strokeWidth = 3.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun FallAlertBanner(onDismiss: () -> Unit) {
    val infiniteTransition = rememberInfiniteTransition(label = "banner_pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "banner_alpha"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFEF4444).copy(alpha = alpha))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = "Fall Detected!",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Dismiss",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                modifier = Modifier.clickable { onDismiss() }
            )
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SimulationButton(isSimulating: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (isSimulating)
                    SolidColor(MaterialTheme.colorScheme.surfaceContainerLow)
                else
                    Brush.linearGradient(colors = listOf(GradientStart, GradientEnd))
            )
            .clickable(enabled = !isSimulating, onClick = onClick)
            .padding(vertical = 16.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = if (isSimulating) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isSimulating) "Simulating Fall..." else "Simulate Fall",
                color = if (isSimulating) MaterialTheme.colorScheme.onSurfaceVariant else Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
