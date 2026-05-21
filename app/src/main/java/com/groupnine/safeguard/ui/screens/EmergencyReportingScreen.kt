package com.groupnine.safeguard.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Emergency
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import androidx.preference.PreferenceManager
import com.google.firebase.firestore.FirebaseFirestore
import com.groupnine.safeguard.ScreenPreview
import com.groupnine.safeguard.data.emergency.HospitalRepository
import com.groupnine.safeguard.data.emergency.NearbyHospital
import com.groupnine.safeguard.ui.viewmodel.IncidentViewModel
import kotlinx.coroutines.tasks.await
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.widget.Toast
import androidx.core.graphics.toColorInt
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri

@Preview
@Composable
fun EmergencyReportingScreenPreview() {
    ScreenPreview(false) { EmergencyReportingScreen(rememberNavController()) }
}

// Emergency red — fixed in both modes for safety semantics
private val EmergencyRed = Color(0xFFBA1A1A)
private val EmergencyRedContainer = Color(0xFFFFDAD6)

@Composable
fun EmergencyReportingScreen(
    navController: NavController,
    incidentViewModel: IncidentViewModel = viewModel()
) {
    val incidents by incidentViewModel.incidents.collectAsStateWithLifecycle()

    // Pick the most recent incident relevant to the current user.
    // In production, this could be replaced by a specific incidentId
    // passed via navigation argument.
    val incident = incidents.firstOrNull()
    val seniorName = incident?.seniorName ?: "Unknown"
    val location = parseLocation(incident?.location)
    val context = LocalContext.current

    var seniorPhoneNumber by remember { mutableStateOf<String?>(null) }
    var nearestHospital by remember { mutableStateOf<NearbyHospital?>(null) }
    var isHospitalLoading by remember { mutableStateOf(false) }

    LaunchedEffect(incident?.seniorUid) {
        seniorPhoneNumber = incident?.seniorUid?.let { findSeniorPhoneNumber(it) }
    }

    LaunchedEffect(incident?.location) {
        if (location == null) {
            nearestHospital = null
            isHospitalLoading = false
        } else {
            isHospitalLoading = true
            nearestHospital = HospitalRepository.findNearestHospital(
                latitude = location.latitude,
                longitude = location.longitude
            )
            isHospitalLoading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
    ) {
        // ===== Top Bar =====
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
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
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = "Emergency Alert",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ===== Red Alert Banner =====
        EmergencyBanner(
            triggeredAt = incident?.triggeredAt,
            modifier = Modifier.padding(horizontal = 16.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // ===== Map =====
        Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            MapSection(location = location)
        }

        // Patient card overlapping the map
        PatientCard(
            seniorName = seniorName,
            location = location,
            hospital = nearestHospital,
            isHospitalLoading = isHospitalLoading,
            onNavigatePatient = {
                location?.let {
                    openMapNavigation(
                        context = context,
                        latitude = it.latitude,
                        longitude = it.longitude,
                        label = seniorName
                    )
                }
            },
            onNavigateHospital = {
                nearestHospital?.let { hospital ->
                    openMapNavigation(
                        context = context,
                        latitude = hospital.latitude,
                        longitude = hospital.longitude,
                        label = hospital.name
                    )
                }
            },
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .offset(y = (-48).dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .offset(y = (-32).dp)
                .height(IntrinsicSize.Min)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            QuickActionCard(
                icon = Icons.Filled.Call,
                iconTint = MaterialTheme.colorScheme.primary,
                iconBgColor = MaterialTheme.colorScheme.primaryContainer,
                label = "Call Senior",
                labelColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                val phone = seniorPhoneNumber
                if (!phone.isNullOrBlank()) {
                    openPhoneDialer(context, phone)
                } else {
                    Toast.makeText(
                        context,
                        "No phone number available for this Senior",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            QuickActionCard(
                icon = Icons.Filled.Emergency,
                iconTint = EmergencyRed,
                iconBgColor = EmergencyRedContainer,
                label = "Alert First Responders",
                labelColor = EmergencyRed,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                openPhoneDialer(context, "000")
            }
        }

        Spacer(modifier = Modifier.height(96.dp))
    }
}

private fun parseLocation(locationString: String?): GeoPoint? {
    if (locationString.isNullOrBlank()) return null
    return try {
        val parts = locationString.split(",")
        if (parts.size != 2) return null
        val lat = parts[0].trim().toDouble()
        val lng = parts[1].trim().toDouble()
        GeoPoint(lat, lng)
    } catch (_: NumberFormatException) {
        null
    }
}

// ============= Emergency Banner =============

@Composable
private fun EmergencyBanner(
    triggeredAt: Long?,
    modifier: Modifier = Modifier
) {
    val subtitle = if (triggeredAt != null) {
        "Alert triggered at ${formatTimeOnly(triggeredAt)}"
    } else {
        "Alert triggered"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = EmergencyRed),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Warning,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Emergency",
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 13.sp
                )
            }

            PingingDot()
        }
    }
}

private fun formatTimeOnly(millis: Long): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.getDefault())
    return formatter.format(Date(millis))
}

@Composable
private fun PingingDot() {
    val transition = rememberInfiniteTransition(label = "ping")
    val scale by transition.animateFloat(
        initialValue = 1f,
        targetValue = 2.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scale"
    )
    val alpha by transition.animateFloat(
        initialValue = 0.75f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "alpha"
    )

    Box(
        modifier = Modifier.size(14.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = alpha))
        )
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

// ============= Map Section (real osmdroid map) =============

@Composable
private fun MapSection(location: GeoPoint?) {
    val context = LocalContext.current

    // Cache the marker bitmap so we don't redraw it on every recomposition.
    val redMarkerIcon = remember {
        BitmapDrawable(context.resources, createRedMarkerBitmap())
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        if (location != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    // Required osmdroid initialization
                    Configuration.getInstance().load(
                        ctx,
                        PreferenceManager.getDefaultSharedPreferences(ctx)
                    )
                    MapView(ctx).apply {
                        setTileSource(TileSourceFactory.MAPNIK)
                        setMultiTouchControls(true)
                        controller.setZoom(16.0)
                        controller.setCenter(location)

                        // Add red marker at the senior's location
                        val marker = Marker(this).apply {
                            position = location
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = redMarkerIcon
                            title = "Senior Location"
                        }
                        overlays.add(marker)
                    }
                },
                update = { mapView ->
                    mapView.controller.setCenter(location)
                }
            )
        } else {
            // No location data — show "Location unavailable" message
            LocationUnavailableOverlay()
        }
    }
}

@Composable
private fun LocationUnavailableOverlay() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Filled.LocationOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Location unavailable",
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Location was not captured when this alert was triggered.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp)
            )
        }
    }
}

private fun createRedMarkerBitmap(): Bitmap {
    val size = 64
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)

    // Outer red filled circle
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#EF4444".toColorInt()
        style = Paint.Style.FILL
    }
    canvas.drawCircle(size / 2f, size / 2f, size / 2.5f, fillPaint)

    // White border for contrast
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 5f
    }
    canvas.drawCircle(size / 2f, size / 2f, size / 2.5f, strokePaint)

    return bitmap
}

// ============= Patient Card =============

@Composable
private fun PatientCard(
    seniorName: String,
    location: GeoPoint?,
    hospital: NearbyHospital?,
    isHospitalLoading: Boolean,
    onNavigatePatient: () -> Unit,
    onNavigateHospital: () -> Unit,
    modifier: Modifier = Modifier
) {
    val locationText = if (location != null) {
        "%.4f, %.4f".format(location.latitude, location.longitude)
    } else {
        "Location unavailable"
    }

    val patientNavigationValue = if (location != null) "Open Maps" else "Unavailable"
    val hospitalLabel = hospital?.name ?: "Nearest Hospital"
    val hospitalValue = when {
        isHospitalLoading -> "Searching..."
        hospital != null -> {
            val distanceText = String.format(Locale.getDefault(), "%.1f", hospital.distanceKm)
            "${hospital.estimatedMinutes} mins · $distanceText km"
        }
        else -> "Unavailable"
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .shadow(2.dp, RoundedCornerShape(16.dp))
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .border(
                                2.dp,
                                MaterialTheme.colorScheme.surface,
                                RoundedCornerShape(16.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = seniorName,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = locationText,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "LIVE",
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "NAVIGATION STATS",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.5.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            NavigationRow(
                icon = Icons.Filled.DirectionsCar,
                label = "Me to Patient",
                value = patientNavigationValue,
                isPrimary = true,
                showExternalIcon = true,
                onClick = onNavigatePatient
            )

            Spacer(modifier = Modifier.height(10.dp))

            NavigationRow(
                icon = Icons.Filled.LocalHospital,
                label = hospitalLabel,
                value = hospitalValue,
                isPrimary = false,
                showExternalIcon = true,
                onClick = onNavigateHospital
            )
        }
    }
}

@Composable
private fun NavigationRow(
    icon: ImageVector,
    label: String,
    value: String,
    isPrimary: Boolean,
    showExternalIcon: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                MaterialTheme.colorScheme.surfaceContainerLow,
                RoundedCornerShape(16.dp)
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = label,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (isPrimary) {
            Box(
                modifier = Modifier
                    .shadow(2.dp, RoundedCornerShape(50.dp))
                    .clip(RoundedCornerShape(50.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Navigate",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (showExternalIcon) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50.dp))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.primary,
                        RoundedCornerShape(50.dp)
                    )
                    .clickable(onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Navigate",
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (showExternalIcon) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

// ============= Quick Action Card =============

@Composable
private fun QuickActionCard(
    icon: ImageVector,
    iconTint: Color,
    iconBgColor: Color,
    label: String,
    labelColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 14.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(iconBgColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                color = labelColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp
            )
        }
    }
}

private suspend fun findSeniorPhoneNumber(seniorUid: String): String? {
    return runCatching {
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(seniorUid)
            .get()
            .await()
            .getString("phoneNumber")
            ?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

private fun openPhoneDialer(context: Context, phoneNumber: String) {
    val intent = Intent(Intent.ACTION_DIAL).apply {
        data = "tel:$phoneNumber".toUri()
    }
    context.startActivity(intent)
}

private fun openMapNavigation(
    context: Context,
    latitude: Double,
    longitude: Double,
    label: String
) {
    val googleMapsIntent = Intent(
        Intent.ACTION_VIEW,
        "google.navigation:q=$latitude,$longitude&mode=d".toUri()
    ).apply {
        setPackage("com.google.android.apps.maps")
    }

    if (googleMapsIntent.resolveActivity(context.packageManager) != null) {
        context.startActivity(googleMapsIntent)
    } else {
        val fallbackIntent = Intent(
            Intent.ACTION_VIEW,
            "geo:$latitude,$longitude?q=$latitude,$longitude(${Uri.encode(label)})".toUri()
        )
        context.startActivity(fallbackIntent)
    }
}