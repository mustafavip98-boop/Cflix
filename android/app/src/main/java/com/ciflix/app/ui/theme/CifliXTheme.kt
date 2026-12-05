package com.ciflix.app.ui.theme

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.ciflix.app.R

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

/**
 * Bundled offline IBM Plex Sans Arabic font family (SIL Open Font License 1.1).
 * Covers Regular (400), Medium (500), SemiBold (600), and Bold (700) without any
 * dependency on device system fonts or runtime font downloads.
 */
val CifliXArabicFontFamily: FontFamily = FontFamily(
    Font(resId = R.font.ibm_plex_sans_arabic_regular, weight = FontWeight.Normal),
    Font(resId = R.font.ibm_plex_sans_arabic_medium, weight = FontWeight.Medium),
    Font(resId = R.font.ibm_plex_sans_arabic_semibold, weight = FontWeight.SemiBold),
    Font(resId = R.font.ibm_plex_sans_arabic_bold, weight = FontWeight.Bold)
)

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

val CifliXTypography: Typography = Typography(
    displayLarge = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 46.sp,
        letterSpacing = 0.sp,
        color = CifliXTextPrimary
    ),
    displayMedium = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 42.sp,
        letterSpacing = 0.sp,
        color = CifliXTextPrimary
    ),
    displaySmall = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 38.sp,
        letterSpacing = 0.sp,
        color = CifliXTextPrimary
    ),
    headlineLarge = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp,
        color = CifliXTextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 31.sp,
        letterSpacing = 0.sp,
        color = CifliXTextPrimary
    ),
    headlineSmall = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
        color = CifliXTextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.sp,
        color = CifliXTextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
        color = CifliXTextPrimary
    ),
    titleSmall = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
        color = CifliXTextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
        color = CifliXTextSecondary
    ),
    bodySmall = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp
    ),
    labelLarge = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp
    ),
    labelMedium = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = CifliXArabicFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp
    )
)

@Composable
fun CifliXTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CifliXDarkColorScheme,
        typography = CifliXTypography
    ) {
        CompositionLocalProvider(
            LocalTextStyle provides CifliXTypography.bodyLarge,
            content = content
        )
    }
}
