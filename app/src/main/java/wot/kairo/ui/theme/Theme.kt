package wot.kairo.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import wot.kairo.data.local.ThemeMode

@Immutable
data class KairoLiquidTokens(
    val isDark: Boolean,
    val glassFill: Color,
    val glassDockFill: Color,
    val glassBorder: Color,
    val glassSheen: Color,
    val segmentFill: Color,
    val segmentSelectedFill: Color,
    val spotlightScrimBase: Color,
    val goldAccent: Color,
    val mintAccent: Color
)

private val DarkLiquidTokens = KairoLiquidTokens(
    isDark = true,
    glassFill = CharcoalGlass.copy(alpha = 0.78f),
    glassDockFill = CharcoalGlass.copy(alpha = 0.88f),
    glassBorder = GlassBorderDark,
    glassSheen = GlassSheenDark,
    segmentFill = CharcoalGlass.copy(alpha = 0.62f),
    segmentSelectedFill = WarmCoral.copy(alpha = 0.16f),
    spotlightScrimBase = InkCanvas,
    goldAccent = CinemaGold,
    mintAccent = StatusMint
)

private val LightLiquidTokens = KairoLiquidTokens(
    isDark = false,
    glassFill = LightSurface.copy(alpha = 0.86f),
    glassDockFill = LightSurface.copy(alpha = 0.94f),
    glassBorder = GlassBorderLight,
    glassSheen = GlassSheenLight,
    segmentFill = LightSurface.copy(alpha = 0.88f),
    segmentSelectedFill = LightCoralAccent.copy(alpha = 0.12f),
    spotlightScrimBase = Color(0xFF10151E),
    goldAccent = Color(0xFFB68320),
    mintAccent = Color(0xFF288563)
)

val LocalKairoLiquid = staticCompositionLocalOf { DarkLiquidTokens }
val LocalReducedMotion = staticCompositionLocalOf { false }

private val KairoDarkColorScheme = darkColorScheme(
    primary = WarmCoral,
    onPrimary = OnWarmCoral,
    primaryContainer = WarmCoralMuted,
    onPrimaryContainer = SoftFrost,
    secondary = MutedSlate,
    onSecondary = InkCanvas,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = SoftFrost,
    tertiary = CinemaGold,
    onTertiary = InkCanvas,
    background = InkCanvas,
    onBackground = SoftFrost,
    surface = InkSurface,
    onSurface = SoftFrost,
    surfaceVariant = CharcoalGlass,
    onSurfaceVariant = MutedSlate,
    outline = GlassBorderDark,
    outlineVariant = Color(0x1AF2F5F6),
    error = StatusRose,
    onError = InkCanvas,
    errorContainer = Color(0x33E67F84),
    onErrorContainer = SoftFrost
)

private val KairoLightColorScheme = lightColorScheme(
    primary = LightCoralAccent,
    onPrimary = OnLightCoral,
    primaryContainer = LightCoralContainer,
    onPrimaryContainer = LightInkText,
    secondary = LightMutedText,
    onSecondary = LightSurface,
    secondaryContainer = LightElevated,
    onSecondaryContainer = LightInkText,
    tertiary = Color(0xFFB68320),
    onTertiary = LightSurface,
    background = LightCanvas,
    onBackground = LightInkText,
    surface = LightSurface,
    onSurface = LightInkText,
    surfaceVariant = LightCharcoalGlass,
    onSurfaceVariant = LightMutedText,
    outline = GlassBorderLight,
    outlineVariant = Color(0x16121924),
    error = StatusRoseLight,
    onError = LightSurface,
    errorContainer = Color(0x22B9434B),
    onErrorContainer = LightInkText
)

private val KairoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KairoTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (useDark) KairoDarkColorScheme else KairoLightColorScheme
    val liquidTokens = if (useDark) DarkLiquidTokens else LightLiquidTokens

    CompositionLocalProvider(
        LocalKairoLiquid provides liquidTokens,
        LocalReducedMotion provides reducedMotion
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KairoTypography,
            shapes = KairoShapes,
            content = content
        )
    }
}
