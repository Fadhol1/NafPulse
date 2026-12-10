package com.naufal.nafpulse.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val NafPulseDarkColorScheme = darkColorScheme(
    primary = EmeraldUp,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = SlateElevated,
    onPrimaryContainer = TextPrimary,
    secondary = AmberAccent,
    onSecondary = Color(0xFF1E1B18),
    tertiary = SkyInfo,
    background = NavyBackground,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondary,
    error = CoralDown,
    onError = Color.White,
    outline = SlateBorder
)

@Composable
fun NafPulseTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = NavyBackground.toArgb()
            window.navigationBarColor = NavyBackground.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = false
        }
    }

    MaterialTheme(
        colorScheme = NafPulseDarkColorScheme,
        typography = NafPulseTypography,
        content = content
    )
}
