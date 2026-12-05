package com.ciflix.app.ui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CifliXTypographyTest {

    @Test
    fun `arabic font family bundles all four official IBM Plex Sans Arabic weights`() {
        val fonts = (CifliXArabicFontFamily as List<*>).filterIsInstance<Font>()
        assertEquals(4, fonts.size)

        val weights = fonts.map { it.weight }.toSet()
        assertEquals(
            setOf(
                FontWeight.Normal,
                FontWeight.Medium,
                FontWeight.SemiBold,
                FontWeight.Bold
            ),
            weights
        )
    }

    @Test
    fun `every material3 typography slot enforces CifliXArabicFontFamily without system fallback`() {
        val slots = listOf(
            CifliXTypography.displayLarge,
            CifliXTypography.displayMedium,
            CifliXTypography.displaySmall,
            CifliXTypography.headlineLarge,
            CifliXTypography.headlineMedium,
            CifliXTypography.headlineSmall,
            CifliXTypography.titleLarge,
            CifliXTypography.titleMedium,
            CifliXTypography.titleSmall,
            CifliXTypography.bodyLarge,
            CifliXTypography.bodyMedium,
            CifliXTypography.bodySmall,
            CifliXTypography.labelLarge,
            CifliXTypography.labelMedium,
            CifliXTypography.labelSmall
        )

        slots.forEach { style ->
            assertEquals(CifliXArabicFontFamily, style.fontFamily)
            assertNotEquals(FontFamily.Default, style.fontFamily)
            assertNotEquals(FontFamily.SansSerif, style.fontFamily)
            assertEquals(0.sp, style.letterSpacing)
            assertTrue(style.lineHeight > style.fontSize)
        }
    }
}
