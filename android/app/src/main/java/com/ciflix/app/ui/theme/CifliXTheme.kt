package com.ciflix.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val CifliXBlack = Color(0xFF000000)
val CifliXSurface = Color(0xFF0A0A0E)
val CifliXSurfaceElevated = Color(0xFF121218)
val CifliXSurfaceVariant = Color(0xFF1A1A23)
val CifliXCardBorder = Color(0xFF282834)
val CifliXAmber = Color(0xFFE5A93C)
val CifliXAmberSoft = Color(0xFF241B0B)
val CifliXOrange = Color(0xFFF97316)
val CifliXOnAmber = Color(0xFF140E00)
val CifliXTextPrimary = Color(0xFFF6F6FA)
val CifliXTextSecondary = Color(0xFFA1A7B5)
val CifliXTextMuted = Color(0xFF6B7280)
val CifliXError = Color(0xFFEF4444)
val CifliXSuccess = Color(0xFF22C55E)

private val CifliXDarkColorScheme = darkColorScheme(
    primary = CifliXAmber,
    onPrimary = CifliXOnAmber,
    primaryContainer = CifliXAmberSoft,
    onPrimaryContainer = CifliXAmber,
    secondary = CifliXOrange,
    onSecondary = Color.Black,
    background = CifliXBlack,
    onBackground = CifliXTextPrimary,
    surface = CifliXSurface,
    onSurface = CifliXTextPrimary,
    surfaceVariant = CifliXSurfaceVariant,
    onSurfaceVariant = CifliXTextSecondary,
    error = CifliXError,
    onError = Color.White,
    outline = CifliXCardBorder
)

private val CifliXTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.2).sp,
        color = CifliXTextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 31.sp,
        color = CifliXTextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 26.sp,
        color = CifliXTextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 23.sp,
        color = CifliXTextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        color = CifliXTextSecondary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun CifliXTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CifliXDarkColorScheme,
        typography = CifliXTypography,
        content = content
    )
}
