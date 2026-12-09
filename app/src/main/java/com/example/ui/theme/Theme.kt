package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.local.ThemeMode

private val KairoDarkColorScheme = darkColorScheme(
    primary = KairoCoralAccent,
    onPrimary = KairoMidnightBg,
    primaryContainer = KairoCoralSubtle,
    onPrimaryContainer = KairoCoralAccent,
    secondary = KairoSecondaryText,
    onSecondary = KairoMidnightBg,
    secondaryContainer = KairoRaisedSurfaceHigh,
    onSecondaryContainer = KairoPrimaryText,
    tertiary = KairoCoralAccent,
    onTertiary = KairoMidnightBg,
    background = KairoMidnightBg,
    onBackground = KairoPrimaryText,
    surface = KairoMidnightBg,
    onSurface = KairoPrimaryText,
    surfaceVariant = KairoRaisedSurface,
    onSurfaceVariant = KairoSecondaryText,
    surfaceContainerLowest = KairoMidnightBg,
    surfaceContainerLow = KairoRaisedSurface,
    surfaceContainer = KairoRaisedSurface,
    surfaceContainerHigh = KairoRaisedSurfaceHigh,
    surfaceContainerHighest = KairoRaisedSurfaceHigh,
    outline = KairoOutlineDark,
    outlineVariant = KairoDividerDark,
    error = KairoCoralAccent,
    onError = KairoMidnightBg,
    errorContainer = KairoCoralSubtle,
    onErrorContainer = KairoPrimaryText
)

private val KairoLightColorScheme = lightColorScheme(
    primary = KairoLightCoralAccent,
    onPrimary = KairoLightSurface,
    primaryContainer = KairoLightCoralContainer,
    onPrimaryContainer = KairoLightPrimaryText,
    secondary = KairoLightSecondaryText,
    onSecondary = KairoLightSurface,
    secondaryContainer = KairoLightSurfaceVariant,
    onSecondaryContainer = KairoLightPrimaryText,
    tertiary = KairoLightCoralAccent,
    onTertiary = KairoLightSurface,
    background = KairoLightBg,
    onBackground = KairoLightPrimaryText,
    surface = KairoLightBg,
    onSurface = KairoLightPrimaryText,
    surfaceVariant = KairoLightSurface,
    onSurfaceVariant = KairoLightSecondaryText,
    surfaceContainerLowest = KairoLightSurface,
    surfaceContainerLow = KairoLightSurface,
    surfaceContainer = KairoLightSurface,
    surfaceContainerHigh = KairoLightSurfaceVariant,
    surfaceContainerHighest = KairoLightSurfaceVariant,
    outline = KairoLightOutline,
    outlineVariant = KairoLightOutline,
    error = KairoLightCoralAccent,
    onError = KairoLightSurface,
    errorContainer = KairoLightCoralContainer,
    onErrorContainer = KairoLightPrimaryText
)

val KairoShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

val LocalReducedMotion = staticCompositionLocalOf { false }

@Composable
fun KairoTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) KairoDarkColorScheme else KairoLightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalReducedMotion provides reducedMotion) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KairoTypography,
            shapes = KairoShapes,
            content = content
        )
    }
}
