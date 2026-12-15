package com.music.bitchord.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DuotoneThemeTest {

    @Test
    fun `amoled dynamic matching keeps pure black background and high contrast primary`() {
        val matched = matchMaterialPaletteFromArtwork(
            artworkColors = listOf(Color(0xFF2874F0), Color(0xFF0A1931)),
            darkTheme = true,
            isAmoled = true,
        )
        assertFalse(matched.isAchromaticSeed)
        assertEquals(Color.Black, matched.background)
        assertEquals(Color.Black, matched.surface)
        assertTrue(
            "Primary must achieve >= 4.5:1 WCAG contrast on AMOLED black",
            wcagContrastRatio(matched.primary, matched.background) >= 4.5f,
        )
        val (hue, _, _) = colorToHsl(matched.primary)
        assertTrue("Blue artwork seed should keep blue-family hue (~200-240), got $hue", hue in 195f..245f)
    }

    @Test
    fun `light dynamic matching preserves light paper and high contrast primary`() {
        val matched = matchMaterialPaletteFromArtwork(
            artworkColors = listOf(Color(0xFFE53935), Color(0xFF3E0A0A)),
            darkTheme = false,
            isAmoled = false,
        )
        assertFalse(matched.isAchromaticSeed)
        assertTrue(
            "Primary must achieve >= 4.5:1 WCAG contrast on light paper",
            wcagContrastRatio(matched.primary, matched.background) >= 4.5f,
        )
        val (hue, _, _) = colorToHsl(matched.primary)
        assertTrue("Red artwork seed should keep red-family hue, got $hue", hue < 25f || hue > 335f)
    }

    @Test
    fun `achromatic artwork falls back cleanly to monochrome high contrast`() {
        val matched = matchMaterialPaletteFromArtwork(
            artworkColors = listOf(Color(0xFF101010), Color(0xFFE0E0E0)),
            darkTheme = true,
            isAmoled = true,
        )
        assertTrue(matched.isAchromaticSeed)
        assertEquals(Color.White, matched.primary)
        assertEquals(Color.Black, matched.background)
    }
}
