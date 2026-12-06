package com.example.transportschedule.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Фирменные цвета: тёмно-синий «петербургский» и цвета видов транспорта. */
object Brand {
    val Navy = Color(0xFF16254D)
    val Blue = Color(0xFF2A4EA8)
    val Gradient = Brush.linearGradient(listOf(Navy, Blue))

    val Bus = Color(0xFF2F6FED)
    val Trolley = Color(0xFF14A06B)
    val Tram = Color(0xFFEF5A2B)
    val Other = Color(0xFF6B7280)

    val Soon = Color(0xFFD93636)
    val Medium = Color(0xFFE59A0B)
    val Later = Color(0xFF1F9D55)
    val Amber = Color(0xFFFFC53D)
}

fun typeColor(type: String): Color = when (type.uppercase()) {
    "BUS" -> Brand.Bus
    "TROLLEY" -> Brand.Trolley
    "TRAM" -> Brand.Tram
    else -> Brand.Other
}

private val Light = lightColorScheme(
    primary = Color(0xFF22407A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FF),
    onPrimaryContainer = Color(0xFF0B1F4D),
    secondary = Color(0xFF0E9AA7),
    tertiary = Color(0xFFF2A900),
    background = Color(0xFFF2F4FA),
    onBackground = Color(0xFF121826),
    surface = Color.White,
    onSurface = Color(0xFF121826),
    surfaceVariant = Color(0xFFE6EAF3),
    onSurfaceVariant = Color(0xFF4B5567),
    outline = Color(0xFF8892A6),
    outlineVariant = Color(0xFFD0D6E4)
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8AB4FF),
    onPrimary = Color(0xFF0B1F4D),
    primaryContainer = Color(0xFF223763),
    onPrimaryContainer = Color(0xFFDCE6FF),
    secondary = Color(0xFF55D0DC),
    tertiary = Color(0xFFFFC53D),
    background = Color(0xFF0C1220),
    onBackground = Color(0xFFE6EAF5),
    surface = Color(0xFF16203A),
    onSurface = Color(0xFFE6EAF5),
    surfaceVariant = Color(0xFF222D4A),
    onSurfaceVariant = Color(0xFFA9B3C9),
    outline = Color(0xFF6F7A94),
    outlineVariant = Color(0xFF2E3A5A)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, letterSpacing = (-0.3).sp),
    headlineSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 24.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 20.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 16.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 16.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 14.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontSize = 12.sp, letterSpacing = 0.2.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun TransportTheme(dark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
