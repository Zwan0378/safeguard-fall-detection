package com.groupnine.safeguard.ui.theme

import androidx.compose.ui.graphics.Color

// ========================= Brand (same in both modes) =========================
val Primary = Color(0xFF00418F)
val PrimaryContainer = Color(0xFF0058BC)
val GradientStart = Color(0xFF0058BC)
val GradientEnd = Color(0xFF0070EB)

// ========================= LIGHT mode =========================
val LightBackground = Color(0xFFF8F9FD)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF2F3F7)    // input field bg / subtle container
val LightSurfaceContainer = Color(0xFFEDEEF2)
val LightOnSurface = Color(0xFF191C1F)          // primary text
val LightOnSurfaceVariant = Color(0xFF424753)   // secondary text
val LightOutline = Color(0xFF727784)            // hint / tertiary text
val LightOutlineVariant = Color(0xFFC2C6D5)     // dividers
val LightDivider = Color(0xFFF2F3F7)

// Accent containers (light)
val LightInfoContainer = Color(0xFFEAF2FF)      // light blue badge
val LightOnInfoContainer = Color(0xFF0058BC)
val LightErrorContainer = Color(0xFFFFDAD6)
val LightOnError = Color(0xFFBA1A1A)
val LightWarningContainer = Color(0xFFFFDBCD)
val LightOnWarning = Color(0xFF7C2E00)

// ========================= DARK mode =========================
val DarkBackground = Color(0xFF0F1419)
val DarkSurface = Color(0xFF1C2128)
val DarkSurfaceVariant = Color(0xFF2A2F36)
val DarkSurfaceContainer = Color(0xFF252A31)
val DarkOnSurface = Color(0xFFE8EAED)           // primary text (light on dark)
val DarkOnSurfaceVariant = Color(0xFF9AA0A6)    // secondary text
val DarkOutline = Color(0xFF80868B)
val DarkOutlineVariant = Color(0xFF3C4047)
val DarkDivider = Color(0xFF2A2F36)

// Accent containers (dark — muted / deeper)
val DarkInfoContainer = Color(0xFF1F3A5F)
val DarkOnInfoContainer = Color(0xFF7FB3FF)
val DarkErrorContainer = Color(0xFF5C1717)
val DarkOnError = Color(0xFFFF8A80)
val DarkWarningContainer = Color(0xFF5C2E10)
val DarkOnWarning = Color(0xFFFFB590)

// ========================= Keep these legacy names for compatibility =========================
// They alias to LIGHT colors so older files that haven't migrated yet still compile.
// Once all files migrate to MaterialTheme.colorScheme.*, these can be removed.
val OnPrimary = Color(0xFFFFFFFF)
val Surface = LightBackground
val SurfaceContainerLowest = Color(0xFFFFFFFF)
val SurfaceContainerLow = LightSurfaceVariant
val SurfaceContainer = LightSurfaceContainer
val SurfaceContainerHigh = Color(0xFFE7E8EC)
val SurfaceContainerHighest = Color(0xFFE1E2E6)
val OnSurface = LightOnSurface
val OnSurfaceVariant = LightOnSurfaceVariant
val Secondary = Color(0xFF4B5E86)
val SecondaryContainer = Color(0xFFBED2FF)
val OnSecondaryContainer = Color(0xFF475981)
val Tertiary = Color(0xFF782C00)
val TertiaryContainer = Color(0xFF9E3D00)
val TertiaryFixed = Color(0xFFFFDBCD)
val TertiaryFixedDim = Color(0xFFFFB595)
val OnTertiaryFixedVariant = Color(0xFF7C2E00)
val Error = Color(0xFFBA1A1A)
val ErrorContainer = Color(0xFFFFDAD6)
val Outline = LightOutline
val OutlineVariant = LightOutlineVariant
val InverseSurface = Color(0xFF2E3134)
val InverseOnSurface = Color(0xFFEFF1F5)
