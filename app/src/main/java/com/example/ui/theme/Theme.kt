package com.example.ui.theme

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

@Immutable
data class LobsterExtendedColors(
    val mint: Color,
    val mintContainer: Color,
    val cyan: Color,
    val cyanContainer: Color,
    val amber: Color,
    val amberContainer: Color,
    val cardBorder: Color,
    val terminalBg: Color,
    val terminalText: Color,
    val isDark: Boolean
)

val LocalLobsterColors = staticCompositionLocalOf {
    LobsterExtendedColors(
        mint = SeafoamMint,
        mintContainer = SeafoamContainer,
        cyan = TideCyan,
        cyanContainer = TideContainer,
        amber = AmberShell,
        amberContainer = AmberContainer,
        cardBorder = ReefBorder,
        terminalBg = Color(0xFF070A0F),
        terminalText = SeafoamMint,
        isDark = true
    )
}

private val ReefDarkColorScheme = darkColorScheme(
    primary = LobsterCoral,
    onPrimary = Color.White,
    primaryContainer = LobsterCoralContainer,
    onPrimaryContainer = LobsterCoralSoft,
    secondary = SeafoamMint,
    onSecondary = Color(0xFF042216),
    secondaryContainer = SeafoamContainer,
    onSecondaryContainer = SeafoamMint,
    tertiary = TideCyan,
    onTertiary = Color(0xFF061E2B),
    tertiaryContainer = TideContainer,
    onTertiaryContainer = TideCyan,
    background = AbyssBg,
    onBackground = SandText,
    surface = ReefSurface,
    onSurface = SandText,
    surfaceVariant = ReefElevated,
    onSurfaceVariant = SandMuted,
    surfaceContainerLow = ReefSurface,
    surfaceContainer = ReefElevated,
    surfaceContainerHigh = ReefHighest,
    outline = ReefBorder,
    outlineVariant = Color(0xFF1F2A3B),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF2B0808)
)

private val TidalLightColorScheme = lightColorScheme(
    primary = LobsterCoralPressed,
    onPrimary = Color.White,
    primaryContainer = DaylightCoralContainer,
    onPrimaryContainer = Color(0xFF6B1807),
    secondary = DaylightMintDark,
    onSecondary = Color.White,
    secondaryContainer = DaylightMintContainer,
    onSecondaryContainer = Color(0xFF054B31),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF075985),
    background = DaylightBg,
    onBackground = DaylightText,
    surface = DaylightSurface,
    onSurface = DaylightText,
    surfaceVariant = DaylightElevated,
    onSurfaceVariant = DaylightMuted,
    surfaceContainerLow = DaylightSurface,
    surfaceContainer = DaylightElevated,
    surfaceContainerHigh = Color(0xFFE2E8F0),
    outline = DaylightBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    onError = Color.White
)

private val LobsterShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class AppThemeMode {
    REEF_DARK,
    TIDAL_LIGHT,
    SYSTEM
}

@Composable
fun LobsterTheme(
    themeMode: AppThemeMode = AppThemeMode.REEF_DARK,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        AppThemeMode.REEF_DARK -> true
        AppThemeMode.TIDAL_LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) ReefDarkColorScheme else TidalLightColorScheme
    val extendedColors = if (useDark) {
        LobsterExtendedColors(
            mint = SeafoamMint,
            mintContainer = SeafoamContainer,
            cyan = TideCyan,
            cyanContainer = TideContainer,
            amber = AmberShell,
            amberContainer = AmberContainer,
            cardBorder = ReefBorder,
            terminalBg = Color(0xFF070A0F),
            terminalText = SeafoamMint,
            isDark = true
        )
    } else {
        LobsterExtendedColors(
            mint = DaylightMintDark,
            mintContainer = DaylightMintContainer,
            cyan = Color(0xFF0284C7),
            cyanContainer = Color(0xFFE0F2FE),
            amber = Color(0xFFB45309),
            amberContainer = Color(0xFFFEF3C7),
            cardBorder = DaylightBorder,
            terminalBg = Color(0xFF0F172A),
            terminalText = SeafoamMint,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalLobsterColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LobsterTypography,
            shapes = LobsterShapes,
            content = content
        )
    }
}
