package com.groupnine.safeguard.data

import androidx.compose.ui.graphics.Color

enum class Status(val description: String, val colour: Color) {
    ACTIVE("Active", Color(0xFF4CAF50)),
    OFFLINE("Offline", Color(0xFF444444)),
    LOW_BATTERY("Low Battery", Color(0xFFFF9800)),
    ALERT("Alert", Color(0xFFEF5350));
}