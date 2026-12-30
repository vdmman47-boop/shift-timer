package com.example.ui.theme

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
data class ShiftPalette(
    val work: Color,
    val workBright: Color,
    val workContainer: Color,
    val onWorkContainer: Color,
    val rest: Color,
    val restBright: Color,
    val restContainer: Color,
    val onRestContainer: Color,
    val offShift: Color,
    val offShiftContainer: Color,
    val preShift: Color,
    val preShiftContainer: Color,
    val shiftEnd: Color,
    val shiftEndContainer: Color,
    val dialTrack: Color,
    val dialFaceInner: Color,
    val dialFaceOuter: Color,
    val surfaceElevated: Color,
    val textMuted: Color,
    val isDark: Boolean,
)

private val DarkShiftPalette = ShiftPalette(
    work = WorkTealDark,
    workBright = WorkTealBright,
    workContainer = WorkTealContainerDark,
    onWorkContainer = Color(0xFF99F6E4),
    rest = RestAmberDark,
    restBright = RestAmberBright,
    restContainer = RestAmberContainerDark,
    onRestContainer = Color(0xFFFDE68A),
    offShift = ShiftOffDark,
    offShiftContainer = ShiftOffContainerDark,
    preShift = PreShiftSkyDark,
    preShiftContainer = PreShiftContainerDark,
    shiftEnd = ShiftEndCoralDark,
    shiftEndContainer = ShiftEndContainerDark,
    dialTrack = Color(0xFF1A2837),
    dialFaceInner = Color(0xFF0E1721),
    dialFaceOuter = Color(0xFF162332),
    surfaceElevated = NightSurfaceElevated,
    textMuted = NightOnSurfaceMuted,
    isDark = true,
)

private val LightShiftPalette = ShiftPalette(
    work = WorkTealLight,
    workBright = WorkTealDark,
    workContainer = WorkTealContainerLight,
    onWorkContainer = Color(0xFF115E59),
    rest = RestAmberLight,
    restBright = RestAmberDark,
    restContainer = RestAmberContainerLight,
    onRestContainer = Color(0xFF92400E),
    offShift = ShiftOffLight,
    offShiftContainer = ShiftOffContainerLight,
    preShift = PreShiftSkyLight,
    preShiftContainer = PreShiftContainerLight,
    shiftEnd = ShiftEndCoralLight,
    shiftEndContainer = ShiftEndContainerLight,
    dialTrack = Color(0xFFDCE5EE),
    dialFaceInner = Color(0xFFFFFFFF),
    dialFaceOuter = Color(0xFFF1F5F9),
    surfaceElevated = LightSurfaceElevated,
    textMuted = LightOnSurfaceMuted,
    isDark = false,
)

val LocalShiftPalette = staticCompositionLocalOf { DarkShiftPalette }

private val DarkColorScheme = darkColorScheme(
    primary = WorkTealDark,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = WorkTealContainerDark,
    onPrimaryContainer = Color(0xFF99F6E4),
    secondary = RestAmberDark,
    onSecondary = Color(0xFF3B1F02),
    secondaryContainer = RestAmberContainerDark,
    onSecondaryContainer = Color(0xFFFDE68A),
    tertiary = PreShiftSkyDark,
    background = NightBackground,
    onBackground = NightOnBackground,
    surface = NightSurface,
    onSurface = NightOnSurface,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightOnSurfaceMuted,
    outline = NightOutline,
    outlineVariant = Color(0xFF1E2E3F),
    error = ShiftEndCoralDark,
)

private val LightColorScheme = lightColorScheme(
    primary = WorkTealLight,
    onPrimary = Color.White,
    primaryContainer = WorkTealContainerLight,
    onPrimaryContainer = Color(0xFF115E59),
    secondary = RestAmberLight,
    onSecondary = Color.White,
    secondaryContainer = RestAmberContainerLight,
    onSecondaryContainer = Color(0xFF92400E),
    tertiary = PreShiftSkyLight,
    background = LightBackground,
    onBackground = LightOnBackground,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceMuted,
    outline = LightOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = ShiftEndCoralLight,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ShiftClockTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val shiftPalette = if (darkTheme) DarkShiftPalette else LightShiftPalette

    CompositionLocalProvider(LocalShiftPalette provides shiftPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}

object ShiftTheme {
    val palette: ShiftPalette
        @Composable get() = LocalShiftPalette.current
}
