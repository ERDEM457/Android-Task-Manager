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
data class TelemetryColors(
    val cpuAccent: Color,
    val cpuContainer: Color,
    val ramAccent: Color,
    val ramContainer: Color,
    val warningAccent: Color,
    val warningContainer: Color,
    val criticalAccent: Color,
    val criticalContainer: Color,
    val activePulse: Color,
    val cardBorder: Color,
    val gridLine: Color,
)

private val DarkTelemetryColors = TelemetryColors(
    cpuAccent = CyanElectric,
    cpuContainer = CyanContainerDark,
    ramAccent = EmeraldMint,
    ramContainer = EmeraldContainerDark,
    warningAccent = AmberSignal,
    warningContainer = AmberContainerDark,
    criticalAccent = CoralAlert,
    criticalContainer = CoralContainerDark,
    activePulse = EmeraldMint,
    cardBorder = ObsidianOutline,
    gridLine = ObsidianOutlineVariant,
)

private val LightTelemetryColors = TelemetryColors(
    cpuAccent = CyanDeep,
    cpuContainer = CyanContainerLight,
    ramAccent = EmeraldDeep,
    ramContainer = EmeraldContainerLight,
    warningAccent = AmberDeep,
    warningContainer = AmberContainerLight,
    criticalAccent = CoralDeep,
    criticalContainer = CoralContainerLight,
    activePulse = EmeraldDeep,
    cardBorder = PlatinumOutline,
    gridLine = PlatinumOutlineVariant,
)

val LocalTelemetryColors = staticCompositionLocalOf { DarkTelemetryColors }

private val DarkColorScheme = darkColorScheme(
    primary = CyanElectric,
    onPrimary = ObsidianBackground,
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = CyanOnContainerDark,
    secondary = EmeraldMint,
    onSecondary = ObsidianBackground,
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = EmeraldOnContainerDark,
    tertiary = AmberSignal,
    onTertiary = ObsidianBackground,
    tertiaryContainer = AmberContainerDark,
    onTertiaryContainer = AmberOnContainerDark,
    error = CoralAlert,
    onError = Color.White,
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralOnContainerDark,
    background = ObsidianBackground,
    onBackground = SlateInkLight,
    surface = ObsidianSurface,
    onSurface = SlateInkLight,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = SlateMutedDark,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
)

private val LightColorScheme = lightColorScheme(
    primary = CyanDeep,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = CyanOnContainerLight,
    secondary = EmeraldDeep,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = EmeraldOnContainerLight,
    tertiary = AmberDeep,
    onTertiary = Color.White,
    tertiaryContainer = AmberContainerLight,
    onTertiaryContainer = AmberOnContainerLight,
    error = CoralDeep,
    onError = Color.White,
    errorContainer = CoralContainerLight,
    onErrorContainer = CoralOnContainerLight,
    background = PlatinumBackground,
    onBackground = InkDark,
    surface = PlatinumSurface,
    onSurface = InkDark,
    surfaceVariant = PlatinumSurfaceHigh,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = PlatinumSurface,
    surfaceContainerLow = PlatinumBackground,
    surfaceContainer = PlatinumSurfaceHigh,
    surfaceContainerHigh = PlatinumSurfaceHighest,
    outline = PlatinumOutline,
    outlineVariant = PlatinumOutlineVariant,
)

val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun TaskManagerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val telemetryColors = if (darkTheme) DarkTelemetryColors else LightTelemetryColors

    CompositionLocalProvider(LocalTelemetryColors provides telemetryColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content,
        )
    }
}
