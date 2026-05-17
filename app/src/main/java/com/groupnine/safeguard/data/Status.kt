package com.groupnine.safeguard.data

import androidx.compose.ui.graphics.Color

enum class Status(val description: String, val colour: Color) {
    SAFE("Safe", Color(0xFF4CAF50)),
    ALERT("Alert", Color(0xFFEF5350));
}