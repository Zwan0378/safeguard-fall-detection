package com.groupnine.safeguard.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.compose.CameraXViewfinder
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.VpnKey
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.google.mlkit.vision.common.InputImage
import com.groupnine.safeguard.ScreenPreview
import com.groupnine.safeguard.navigation.Routes
import com.groupnine.safeguard.scanner.QRScanner.scanner
import com.groupnine.safeguard.ui.viewmodel.CameraPreviewViewModel
import com.groupnine.safeguard.ui.viewmodel.CarerPairingViewModel

@Preview
@Composable
fun CarerScanQRScreenPreview() {
    ScreenPreview(false) { CarerScanQRScreen(rememberNavController()) }
}

/**
 * Screen shown to the CARER when they want to add a Senior.
 * Uses the camera to scan the senior's QR code, or allows manual 8-digit code entry.
 * The scanner area (top) stays dark for immersive scanning; the bottom card
 * adapts to light/dark theme.
 */
@Composable
fun CarerScanQRScreen(
    navController: NavController,
    viewModel: CameraPreviewViewModel = viewModel(),
    pairingVm: CarerPairingViewModel = viewModel()
) {
    var pairingCode by remember { mutableStateOf("") }
    var isPairing by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultSuccess by remember { mutableStateOf(false) }
    val darkBg = Color(0xFF05111E)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(darkBg)
    ) {
        // Camera backdrop gradient — always dark (immersive scanning)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            darkBg,
                            Color(0xFF0D2847),
                            Color(0xFF102E52),
                            Color(0xFF0D2847),
                            darkBg
                        )
                    )
                )
        )

        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Top area — back button + title
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                // Back button — dark translucent, light icon (stays readable over dark bg)
                Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .shadow(4.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = 0.2f),
                                shape = CircleShape
                            )
                            .clickable { navController.popBackStack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Scan Senior QR code",
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    lineHeight = 30.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Scanner Frame
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                ScannerFrame(viewModel, { pairingCode = it })
            }

            Spacer(modifier = Modifier.weight(1f))

            // ===== Bottom card — follows theme =====
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .shadow(
                        elevation = 24.dp,
                        shape = RoundedCornerShape(36.dp)
                    )
                    .clip(RoundedCornerShape(36.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Enter pairing code",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Use the code shown on the Senior's screen (e.g. AB-123-456)",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        lineHeight = 16.sp,
                        modifier = Modifier.widthIn(max = 280.dp)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    PillCodeInput(
                        value = pairingCode,
                        onValueChange = { if (it.length <= 10) pairingCode = it.uppercase() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 360.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Result message
                    resultMessage?.let { msg ->
                        Text(
                            text = msg,
                            fontSize = 13.sp,
                            color = if (resultSuccess) Color(0xFF2E7D32) else MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // PAIR button
                    val canPair = pairingCode.trim().isNotEmpty() && !isPairing
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 360.dp)
                            .shadow(
                                elevation = if (canPair) 10.dp else 0.dp,
                                shape = RoundedCornerShape(24.dp),
                                spotColor = MaterialTheme.colorScheme.primary
                            )
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                if (canPair) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                            )
                            .then(
                                if (canPair) Modifier.clickable {
                                    isPairing = true
                                    resultMessage = null
                                    pairingVm.pairWithSenior(pairingCode.trim()) { success, message ->
                                        isPairing = false
                                        resultSuccess = success
                                        resultMessage = message
                                        if (success) navController.popBackStack()
                                    }
                                } else Modifier
                            )
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Link,
                                contentDescription = null,
                                tint = if (canPair) MaterialTheme.colorScheme.onPrimary
                                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isPairing) "Pairing..." else "PAIR",
                                color = if (canPair) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Help link
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.clickable {
                            navController.navigate(Routes.HOW_TO_PAIR)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Where do I find the code?",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

// ==================== Camera =====================

@OptIn(ExperimentalGetImage::class)
@Composable
fun QRCameraPreview(
    viewModel: CameraPreviewViewModel,
    setPairingCode: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val permissionLauncher = rememberLauncherForActivityResult(contract = ActivityResultContracts.RequestPermission()) {}
    val hasPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    LaunchedEffect(Unit) {
        if (!hasPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (hasPermission) {
        val imageAnalysis = remember {
            ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
        }

        imageAnalysis.setAnalyzer(ContextCompat.getMainExecutor(context)) { imageProxy ->
            val mediaImage = imageProxy.image
            if (mediaImage == null) {
                imageProxy.close()
                return@setAnalyzer
            }

            val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)

            scanner.process(inputImage).addOnSuccessListener { barcodes ->
                for (barcode in barcodes) {
                    val value = barcode.rawValue ?: continue
                    val pattern = Regex("^[A-Z]{2}-\\d{3}-\\d{3}$")
                    if (!pattern.matches(value)) continue
                    setPairingCode.invoke(value)
                }
            }.addOnCompleteListener { imageProxy.close() }
        }

        val surfaceRequest by viewModel.surfaceRequest.collectAsStateWithLifecycle()
        LaunchedEffect(lifecycleOwner) {
            viewModel.bindToCamera(
                context.applicationContext,
                lifecycleOwner,
                imageAnalysis
            )
        }

        Box(
            modifier = Modifier
                .size(240.dp)
                .clip(RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center
        ) {
            surfaceRequest?.let { CameraXViewfinder(surfaceRequest = it) }
        }
    }
}

// ================= Scanner Frame =================

@Composable
private fun ScannerFrame(
    viewModel: CameraPreviewViewModel,
    setPairingCode: (String) -> Unit
) {
    val cornerColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = Modifier
            .size(240.dp)
            .border(
                width = 1.5.dp,
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        QRCameraPreview(viewModel, setPairingCode)

        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 4.dp.toPx()
            val armLength = 32.dp.toPx()
            val radius = 24.dp.toPx()
            val halfStroke = strokeWidth / 2f

            val stroke = Stroke(
                width = strokeWidth,
                cap = StrokeCap.Round
            )

            val w = size.width
            val h = size.height

            // Top-left
            val topLeft = Path().apply {
                moveTo(halfStroke + radius + armLength, halfStroke)
                lineTo(halfStroke + radius, halfStroke)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        offset = Offset(halfStroke, halfStroke),
                        size = Size(radius * 2, radius * 2)
                    ),
                    startAngleDegrees = 270f,
                    sweepAngleDegrees = -90f,
                    forceMoveTo = false
                )
                lineTo(halfStroke, halfStroke + radius + armLength)
            }
            drawPath(path = topLeft, color = cornerColor, style = stroke)

            // Top-right
            val topRight = Path().apply {
                moveTo(w - halfStroke - radius - armLength, halfStroke)
                lineTo(w - halfStroke - radius, halfStroke)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        offset = Offset(w - halfStroke - radius * 2, halfStroke),
                        size = Size(radius * 2, radius * 2)
                    ),
                    startAngleDegrees = 270f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(w - halfStroke, halfStroke + radius + armLength)
            }
            drawPath(path = topRight, color = cornerColor, style = stroke)

            // Bottom-left
            val bottomLeft = Path().apply {
                moveTo(halfStroke, h - halfStroke - radius - armLength)
                lineTo(halfStroke, h - halfStroke - radius)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        offset = Offset(halfStroke, h - halfStroke - radius * 2),
                        size = Size(radius * 2, radius * 2)
                    ),
                    startAngleDegrees = 180f,
                    sweepAngleDegrees = -90f,
                    forceMoveTo = false
                )
                lineTo(halfStroke + radius + armLength, h - halfStroke)
            }
            drawPath(path = bottomLeft, color = cornerColor, style = stroke)

            // Bottom-right
            val bottomRight = Path().apply {
                moveTo(w - halfStroke, h - halfStroke - radius - armLength)
                lineTo(w - halfStroke, h - halfStroke - radius)
                arcTo(
                    rect = androidx.compose.ui.geometry.Rect(
                        offset = Offset(w - halfStroke - radius * 2, h - halfStroke - radius * 2),
                        size = Size(radius * 2, radius * 2)
                    ),
                    startAngleDegrees = 0f,
                    sweepAngleDegrees = 90f,
                    forceMoveTo = false
                )
                lineTo(w - halfStroke - radius - armLength, h - halfStroke)
            }
            drawPath(path = bottomRight, color = cornerColor, style = stroke)
        }
    }
}

// ================= Pill Code Input =================

@Composable
private fun PillCodeInput(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val focused = value.isNotEmpty()

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(
                if (focused) MaterialTheme.colorScheme.surface
                else MaterialTheme.colorScheme.surfaceContainerLow
            )
            .border(
                width = 2.dp,
                color = if (focused) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                else Color.Transparent,
                shape = RoundedCornerShape(24.dp)
            )
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = "e.g. AB-123-456",
                        color = MaterialTheme.colorScheme.outline,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = TextStyle(
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp
                    ),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = Icons.Filled.VpnKey,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}