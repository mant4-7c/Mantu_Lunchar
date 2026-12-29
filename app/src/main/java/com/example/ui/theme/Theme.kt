package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Composable
fun FormaLauncherTheme(
    themeMode: String = "DARK",
    accentHex: String = "#3B82F6",
    fontScale: Float = 1.0f,
    cornerRadiusDp: Int = 18,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        "LIGHT" -> false
        "DARK" -> true
        else -> isSystemInDarkTheme()
    }

    val accent = parseHexColorOrDefault(accentHex, if (useDark) ElectricCobalt else DeepCobalt)

    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.22f),
            onPrimaryContainer = IceInk,
            secondary = CyanPulse,
            onSecondary = ObsidianBg,
            secondaryContainer = CyanPulse.copy(alpha = 0.18f),
            onSecondaryContainer = IceInk,
            background = ObsidianBg,
            onBackground = IceInk,
            surface = ObsidianSurface,
            onSurface = IceInk,
            surfaceVariant = ObsidianSurfaceVariant,
            onSurfaceVariant = SlateMuted,
            outline = ObsidianBorder,
            outlineVariant = ObsidianBorder.copy(alpha = 0.5f),
            error = StatusError,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = accent,
            onPrimary = Color.White,
            primaryContainer = accent.copy(alpha = 0.14f),
            onPrimaryContainer = CharcoalInk,
            secondary = DeepTeal,
            onSecondary = Color.White,
            secondaryContainer = DeepTeal.copy(alpha = 0.12f),
            onSecondaryContainer = CharcoalInk,
            background = AlabasterBg,
            onBackground = CharcoalInk,
            surface = AlabasterSurface,
            onSurface = CharcoalInk,
            surfaceVariant = AlabasterSurfaceVariant,
            onSurfaceVariant = GraphiteMuted,
            outline = AlabasterBorder,
            outlineVariant = AlabasterBorder.copy(alpha = 0.6f),
            error = StatusError,
            onError = Color.White
        )
    }

    val radius = cornerRadiusDp.coerceIn(4, 28)
    val shapes = Shapes(
        small = RoundedCornerShape((radius * 0.55f).dp),
        medium = RoundedCornerShape(radius.dp),
        large = RoundedCornerShape((radius * 1.25f).coerceAtMost(32f).dp)
    )

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !useDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildFormaTypography(fontScale),
        shapes = shapes,
        content = content
    )
}
