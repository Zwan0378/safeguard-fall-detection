package com.groupnine.safeguard.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color

/**
 * Global "is dark mode on" state. Any composable can read or toggle this
 * via LocalDarkMode.current.
 */
val LocalDarkMode = compositionLocalOf<MutableState<Boolean>> {
    error("LocalDarkMode not provided — wrap your composables in SafeGuardTheme")
}

private val LightColors = lightColorScheme(
    primary = PrimaryContainer,
    onPrimary = OnPrimary,
    primaryContainer = LightInfoContainer,
    onPrimaryContainer = LightOnInfoContainer,
    secondary = Secondary,
    onSecondary = OnPrimary,
    secondaryContainer = SecondaryContainer,
    onSecondaryContainer = OnSecondaryContainer,
    tertiary = Tertiary,
    onTertiary = OnPrimary,
    tertiaryContainer = TertiaryContainer,
    onTertiaryContainer = OnPrimary,
    error = Error,
    onError = OnPrimary,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnError,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceVariant,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = SurfaceContainerHigh,
    surfaceContainerHighest = SurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    inverseSurface = InverseSurface,
    inverseOnSurface = InverseOnSurface
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4D9BFF),
    onPrimary = Color(0xFF001A41),
    primaryContainer = DarkInfoContainer,
    onPrimaryContainer = DarkOnInfoContainer,
    secondary = Color(0xFFB3C6F4),
    onSecondary = Color(0xFF1E2F52),
    secondaryContainer = Color(0xFF33466C),
    onSecondaryContainer = Color(0xFFD8E2FF),
    tertiary = Color(0xFFFFB595),
    onTertiary = Color(0xFF351000),
    tertiaryContainer = Color(0xFF5C2210),
    onTertiaryContainer = Color(0xFFFFC9B2),
    error = DarkOnError,
    onError = Color(0xFF690005),
    errorContainer = DarkErrorContainer,
    onErrorContainer = Color(0xFFFFB4AB),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurfaceVariant,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = Color(0xFF2F3440),
    surfaceContainerHighest = Color(0xFF353B47),
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    inverseSurface = Color(0xFFE1E2E6),
    inverseOnSurface = Color(0xFF2E3134)
)

@Composable
fun SafeGuardTheme(
    darkModeState: MutableState<Boolean> = mutableStateOf(false),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkModeState.value) DarkColors else LightColors

    CompositionLocalProvider(LocalDarkMode provides darkModeState) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}