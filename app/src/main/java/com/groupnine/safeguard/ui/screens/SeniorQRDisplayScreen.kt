package com.groupnine.safeguard.ui.screens

import androidmads.library.qrgenearator.QRGContents
import androidmads.library.qrgenearator.QRGEncoder
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.lifecycle.viewmodel.compose.viewModel
import com.groupnine.safeguard.ui.viewmodel.SeniorPairingViewModel
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.groupnine.safeguard.ScreenPreview
import com.groupnine.safeguard.session.Session
import com.groupnine.safeguard.ui.theme.Primary

@Preview
@Composable
fun SeniorQRDisplayScreenPreview() {
    ScreenPreview(false) { SeniorQRDisplayScreen(rememberNavController()) }
}

/**
 * Screen shown to the SENIOR when they want to pair with a Carer.
 * Displays the senior's QR code and pairing code for a Carer to scan.
 */
@Composable
fun SeniorQRDisplayScreen(navController: NavController, vm: SeniorPairingViewModel = viewModel()) {
    val pairingCode by vm.pairingCode.collectAsState()
    val isGenerating by vm.isGenerating.collectAsState()
    val displayCode = pairingCode ?: "Generating..."
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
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

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Pair with Carer",
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                lineHeight = 32.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Show this QR code to your Carer so they can scan it and complete the pairing.",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                            RoundedCornerShape(8.dp)
                        )
                        .padding(16.dp)
                ) {
                    // QR area — kept light on both modes for scannability
                    Box(
                        modifier = Modifier
                            .size(220.dp)
                            .background(Color.White),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isGenerating) {
                            Text(
                                text = "Generating...",
                                color = Color.Gray,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            QRCodeDisplay(displayCode)
                            QrCornerDecorations(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "SAFE GUARD",
                                color = Color.Black.copy(alpha = 0.6f),
                                fontSize = 10.sp,
                                letterSpacing = 3.sp,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 12.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "PAIRING CODE",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 2.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Valid for 10 minutes",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
                            CircleShape
                        )
                        .clickable { vm.refresh() }
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = if (isGenerating) "..." else displayCode,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        letterSpacing = 2.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(36.dp)
                )
                Column {
                    Text(
                        text = "Code Privacy",
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Only distribute this code to carers you know. Your location may be shared to carers who you have added with this code.",
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        fontSize = 13.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
fun QRCodeDisplay(message: String) {
    val dimension = with(LocalDensity.current) { 140.dp.roundToPx() }
    val qrgEncoder = QRGEncoder(message, null, QRGContents.Type.TEXT, dimension)
    qrgEncoder.setColorBlack(android.graphics.Color.BLACK)
    qrgEncoder.setColorWhite(android.graphics.Color.WHITE)
    val bitmap = qrgEncoder.getBitmap(0)

    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "QR Code"
    )
}

@Composable
private fun BoxScope.QrCornerDecorations(
    cornerSize: Dp = 28.dp,
    thickness: Dp = 3.dp,
    color: Color
) {
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .size(cornerSize)
    ) {
        Box(Modifier.fillMaxWidth().height(thickness).background(color))
        Box(Modifier.width(thickness).fillMaxHeight().background(color))
    }
    Box(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .size(cornerSize)
    ) {
        Box(Modifier.fillMaxWidth().height(thickness).background(color))
        Box(
            Modifier.align(Alignment.TopEnd).width(thickness).fillMaxHeight().background(color)
        )
    }
    Box(
        modifier = Modifier
            .align(Alignment.BottomStart)
            .size(cornerSize)
    ) {
        Box(
            Modifier.align(Alignment.BottomStart).fillMaxWidth().height(thickness).background(color)
        )
        Box(Modifier.width(thickness).fillMaxHeight().background(color))
    }
    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .size(cornerSize)
    ) {
        Box(
            Modifier.align(Alignment.BottomEnd).fillMaxWidth().height(thickness).background(color)
        )
        Box(
            Modifier.align(Alignment.TopEnd).width(thickness).fillMaxHeight().background(color)
        )
    }
}