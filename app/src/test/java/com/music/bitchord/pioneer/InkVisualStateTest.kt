package com.music.bitchord.pioneer

import android.content.SharedPreferences
import com.music.bitchord.pioneer.graphics.BayerMatrixSize
import com.music.bitchord.pioneer.graphics.HalftoneDotShape
import com.music.bitchord.pioneer.graphics.InkColorMode
import com.music.bitchord.pioneer.graphics.InkDuotonePresets
import com.music.bitchord.pioneer.graphics.InkRevealStyle
import com.music.bitchord.pioneer.graphics.InkSettingsStore
import com.music.bitchord.pioneer.graphics.InkShaderMode
import com.music.bitchord.pioneer.graphics.InkSurface
import com.music.bitchord.pioneer.graphics.InkUniformConfig
import com.music.bitchord.pioneer.graphics.InkVisualState
import com.music.bitchord.pioneer.graphics.statusLabel
import com.music.bitchord.pioneer.graphics.styleLabel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InkVisualStateTest {

    @After
    fun tearDown() {
        InkSettingsStore.resetDefaults()
        InkSettingsStore.clearSavedPresets()
    }

    @Test
    fun `surface gating respects master switch, shader mode, intensity, and per-surface toggles`() {
        val defaults = InkVisualState()
        assertTrue(defaults.isEnabledFor(InkSurface.COVER))
        assertTrue(defaults.isEnabledFor(InkSurface.ARTIST_HEADER))
        assertTrue(defaults.isEnabledFor(InkSurface.PLAYER_BACKGROUND))

        val disabledMaster = defaults.copy(enabled = false)
        assertFalse(disabledMaster.isEnabledFor(InkSurface.COVER))
        assertFalse(disabledMaster.isEnabledFor(InkSurface.ARTIST_HEADER))
        assertFalse(disabledMaster.isEnabledFor(InkSurface.PLAYER_BACKGROUND))

        val bypass = defaults.copy(mode = InkShaderMode.BYPASS)
        assertFalse(bypass.isEnabledFor(InkSurface.COVER))

        val zeroIntensity = defaults.copy(intensity = 0f)
        assertFalse(zeroIntensity.isEnabledFor(InkSurface.COVER))

        val selective = defaults.copy(
            applyToCovers = true,
            applyToArtistHeaders = false,
            applyToPlayerBackground = false,
        )
        assertTrue(selective.isEnabledFor(InkSurface.COVER))
        assertFalse(selective.isEnabledFor(InkSurface.ARTIST_HEADER))
        assertFalse(selective.isEnabledFor(InkSurface.PLAYER_BACKGROUND))
    }

    @Test
    fun `duotone color resolution handles all 5 color modes accurately`() {
        val dynamicPrimary = 0xFFE53935.toInt()
        val dynamicBg = 0xFF1B090A.toInt()
        val customPrimary = 0xFFAA00FF.toInt()
        val customBg = 0xFF120020.toInt()

        // 1. DYNAMIC_PALETTE
        val dynamicState = InkVisualState(
            colorMode = InkColorMode.DYNAMIC_PALETTE,
            customPrimaryArgb = customPrimary,
            customBackgroundArgb = customBg,
        )
        assertEquals(
            dynamicPrimary to dynamicBg,
            dynamicState.resolveDuotoneColors(dynamicPrimary, dynamicBg),
        )
        assertEquals(
            InkDuotonePresets.AmoledInk.primaryArgb to InkDuotonePresets.AmoledInk.backgroundArgb,
            dynamicState.resolveDuotoneColors(null, null),
        )

        // 2. MONO_DARK (never uses custom colors)
        val monoDark = InkVisualState(
            colorMode = InkColorMode.MONO_DARK,
            customPrimaryArgb = customPrimary,
            customBackgroundArgb = customBg,
        )
        assertEquals(
            InkDuotonePresets.AmoledInk.primaryArgb to InkDuotonePresets.AmoledInk.backgroundArgb,
            monoDark.resolveDuotoneColors(dynamicPrimary, dynamicBg),
        )

        // 3. MONO_DAYLIGHT (never uses custom colors)
        val monoDaylight = InkVisualState(
            colorMode = InkColorMode.MONO_DAYLIGHT,
            customPrimaryArgb = customPrimary,
            customBackgroundArgb = customBg,
        )
        assertEquals(
            InkDuotonePresets.Daylight.primaryArgb to InkDuotonePresets.Daylight.backgroundArgb,
            monoDaylight.resolveDuotoneColors(dynamicPrimary, dynamicBg),
        )

        // 4. THEME (resolves from themeId across all 4 curated themes)
        for (theme in InkDuotonePresets.Themes) {
            val themed = InkVisualState(
                colorMode = InkColorMode.THEME,
                themeId = theme.id,
                customPrimaryArgb = customPrimary,
                customBackgroundArgb = customBg,
            )
            assertEquals(
                theme.primaryArgb to theme.backgroundArgb,
                themed.resolveDuotoneColors(dynamicPrimary, dynamicBg),
            )
        }

        // 5. CUSTOM
        val custom = InkVisualState(
            colorMode = InkColorMode.CUSTOM,
            customPrimaryArgb = customPrimary,
            customBackgroundArgb = customBg,
        )
        assertEquals(
            customPrimary to customBg,
            custom.resolveDuotoneColors(dynamicPrimary, dynamicBg),
        )
    }

    @Test
    fun `duotone presets expose ordered lowercase themes and compatibility list`() {
        val expectedIds = listOf(
            "phosphor",
            "amber",
            "cobalt",
            "vermilion",
            "cyber_cyan",
            "acid_lime",
            "hyper_magenta",
            "gameboy_olive",
            "crt_lavender",
            "solaris_orange",
            "ice_blueprint",
            "infrared",
        )
        assertEquals(expectedIds, InkDuotonePresets.Themes.map { it.id })
        assertEquals("phosphor", InkDuotonePresets.theme("PHOSPHOR").id)
        assertEquals("cobalt", InkDuotonePresets.theme("cobalt_risograph").id)
        assertEquals("cyber_cyan", InkDuotonePresets.theme("CYBER_CYAN").id)
        assertEquals("phosphor", InkDuotonePresets.theme("unknown_id").id)

        val presets = InkDuotonePresets.All
        assertEquals(expectedIds.size + 2, presets.size)
        assertEquals(presets.size, presets.map { it.id }.toSet().size)
        for (preset in presets) {
            assertTrue(preset.id.isNotBlank())
            assertTrue(preset.name.isNotBlank())
            assertNotEquals(
                "Preset ${preset.name} must have contrasting primary and background",
                preset.primaryArgb,
                preset.backgroundArgb,
            )
        }
    }

    @Test
    fun `styleLabel and statusLabel reflect active duotone style and shader mode`() {
        assertEquals("Dynamic Art", InkVisualState(colorMode = InkColorMode.DYNAMIC_PALETTE).styleLabel())
        assertEquals("AMOLED Ink", InkVisualState(colorMode = InkColorMode.MONO_DARK).styleLabel())
        assertEquals("Daylight", InkVisualState(colorMode = InkColorMode.MONO_DAYLIGHT).styleLabel())
        assertEquals("Cobalt", InkVisualState(colorMode = InkColorMode.THEME, themeId = "cobalt").styleLabel())
        assertEquals("Custom", InkVisualState(colorMode = InkColorMode.CUSTOM).styleLabel())

        assertEquals("Off", InkVisualState(enabled = false).statusLabel())
        assertEquals("Off", InkVisualState(mode = InkShaderMode.BYPASS).statusLabel())
        assertEquals("Bayer 4×4 · 85%", InkVisualState().statusLabel())
        assertEquals("Halftone · 40%", InkVisualState(mode = InkShaderMode.HALFTONE_DOT, intensity = 0.40f).statusLabel())
        assertEquals(
            "Hybrid 2×2 · 60%",
            InkVisualState(mode = InkShaderMode.HYBRID, bayerSize = BayerMatrixSize.MATRIX_2X2, intensity = 0.60f).statusLabel(),
        )
    }

    @Test
    fun `clamped sanitizes out-of-range and non-finite uniforms, themeId, and reveal duration`() {
        val dirty = InkVisualState(
            dotScale = 999f,
            contrast = Float.NaN,
            threshold = -2f,
            intensity = Float.POSITIVE_INFINITY,
            themeId = "amber_print",
            revealDurationMs = 50,
        )
        val clean = dirty.clamped()
        assertEquals(InkUniformConfig.MAX_DOT_SCALE, clean.dotScale, 0f)
        assertEquals(InkVisualState.DEFAULT_CONTRAST, clean.contrast, 0f)
        assertEquals(InkUniformConfig.MIN_THRESHOLD, clean.threshold, 0f)
        assertEquals(InkVisualState.DEFAULT_INTENSITY, clean.intensity, 0f)
        assertEquals("amber", clean.themeId)
        assertEquals(InkVisualState.MIN_REVEAL_DURATION_MS, clean.revealDurationMs)

        val tooLong = InkVisualState(revealDurationMs = 5000).clamped()
        assertEquals(InkVisualState.MAX_REVEAL_DURATION_MS, tooLong.revealDurationMs)
    }

    @Test
    fun `toUniformConfig reflects enabled flag and clamps safely`() {
        val enabled = InkVisualState(
            enabled = true,
            mode = InkShaderMode.HYBRID,
            bayerSize = BayerMatrixSize.MATRIX_8X8,
            dotScale = 6f,
            contrast = 1.4f,
            threshold = 0.45f,
            intensity = 0.9f,
        ).toUniformConfig()
        assertTrue(enabled.isActive)
        assertTrue(enabled.isValid)
        assertEquals(InkShaderMode.HYBRID, enabled.mode)
        assertEquals(BayerMatrixSize.MATRIX_8X8, enabled.bayerSize)

        val disabled = InkVisualState(enabled = false, mode = InkShaderMode.HYBRID).toUniformConfig()
        assertFalse(disabled.isActive)
        assertEquals(InkShaderMode.BYPASS, disabled.mode)
        assertEquals(0f, disabled.intensity, 0f)
    }

    @Test
    fun `InkSettingsStore supports update clamping and resetDefaults before init`() {
        InkSettingsStore.resetDefaults()
        assertEquals(InkVisualState(), InkSettingsStore.state.value)

        InkSettingsStore.update {
            it.copy(
                mode = InkShaderMode.HALFTONE_DOT,
                dotShape = HalftoneDotShape.DIAMOND,
                dotScale = 64f,
                colorMode = InkColorMode.THEME,
                themeId = "vermilion",
                revealStyle = InkRevealStyle.WHIRLPOOL,
                revealDurationMs = 2000,
            )
        }
        val updated = InkSettingsStore.state.value
        assertEquals(InkShaderMode.HALFTONE_DOT, updated.mode)
        assertEquals(HalftoneDotShape.DIAMOND, updated.dotShape)
        assertEquals(InkUniformConfig.MAX_DOT_SCALE, updated.dotScale, 0f)
        assertEquals(InkColorMode.THEME, updated.colorMode)
        assertEquals("vermilion", updated.themeId)
        assertEquals(InkRevealStyle.WHIRLPOOL, updated.revealStyle)
        assertEquals(InkVisualState.MAX_REVEAL_DURATION_MS, updated.revealDurationMs)

        InkSettingsStore.resetDefaults()
        assertEquals(InkVisualState(), InkSettingsStore.state.value)
    }

    @Test
    fun `InkSettingsStore migrates legacy Phase 2_0 stored values and persists themeId`() {
        // Legacy user tapped AMOLED Ink (saved as CUSTOM + AmoledInk colors without theme_id)
        val legacyAmoledPrefs = InMemorySharedPreferences(
            mutableMapOf(
                "color_mode" to "CUSTOM",
                "custom_primary_argb" to InkDuotonePresets.AmoledInk.primaryArgb,
                "custom_background_argb" to InkDuotonePresets.AmoledInk.backgroundArgb,
            ),
        )
        val migratedAmoled = InkSettingsStore.readFrom(legacyAmoledPrefs)
        assertEquals(InkColorMode.MONO_DARK, migratedAmoled.colorMode)

        // Legacy user tapped Daylight (saved as CUSTOM + Daylight colors without theme_id)
        val legacyDaylightPrefs = InMemorySharedPreferences(
            mutableMapOf(
                "color_mode" to "CUSTOM",
                "custom_primary_argb" to InkDuotonePresets.Daylight.primaryArgb,
                "custom_background_argb" to InkDuotonePresets.Daylight.backgroundArgb,
            ),
        )
        val migratedDaylight = InkSettingsStore.readFrom(legacyDaylightPrefs)
        assertEquals(InkColorMode.MONO_DAYLIGHT, migratedDaylight.colorMode)

        // Legacy user tapped Amber preset (saved as CUSTOM + Amber colors without theme_id)
        val amber = InkDuotonePresets.theme("amber")
        val legacyAmberPrefs = InMemorySharedPreferences(
            mutableMapOf(
                "color_mode" to "CUSTOM",
                "custom_primary_argb" to amber.primaryArgb,
                "custom_background_argb" to amber.backgroundArgb,
            ),
        )
        val migratedAmber = InkSettingsStore.readFrom(legacyAmberPrefs)
        assertEquals(InkColorMode.THEME, migratedAmber.colorMode)
        assertEquals("amber", migratedAmber.themeId)

        // Arbitrary user custom colors stay CUSTOM
        val customPrefs = InMemorySharedPreferences(
            mutableMapOf(
                "color_mode" to "CUSTOM",
                "custom_primary_argb" to 0xFF123456.toInt(),
                "custom_background_argb" to 0xFF654321.toInt(),
            ),
        )
        val keptCustom = InkSettingsStore.readFrom(customPrefs)
        assertEquals(InkColorMode.CUSTOM, keptCustom.colorMode)
        assertEquals(0xFF123456.toInt(), keptCustom.customPrimaryArgb)
        assertEquals(0xFF654321.toInt(), keptCustom.customBackgroundArgb)
        assertEquals("phosphor", keptCustom.themeId)

        // Explicit THEME + legacy theme_id normalizes cleanly
        val legacyIdPrefs = InMemorySharedPreferences(
            mutableMapOf(
                "color_mode" to "THEME",
                "theme_id" to "cobalt_risograph",
            ),
        )
        val migratedThemeId = InkSettingsStore.readFrom(legacyIdPrefs)
        assertEquals(InkColorMode.THEME, migratedThemeId.colorMode)
        assertEquals("cobalt", migratedThemeId.themeId)
        assertFalse(InkVisualState().audioReactive)
    }

    @Test
    fun `audioReactive and saved presets persist and round-trip cleanly`() {
        val state = InkVisualState(
            mode = InkShaderMode.SCANLINE_CRT,
            colorMode = InkColorMode.THEME,
            themeId = "cyber_cyan",
            audioReactive = true,
            dotScale = 6f,
        )
        val saved = InkSettingsStore.savePreset("Cyber CRT", state)
        assertEquals(1, InkSettingsStore.savedPresets.value.size)
        assertTrue(saved.state.audioReactive)

        val encoded = InkSettingsStore.encodeSavedPresets(InkSettingsStore.savedPresets.value)
        val decoded = InkSettingsStore.decodeSavedPresets(encoded)
        assertEquals(1, decoded.size)
        assertEquals("Cyber CRT", decoded.first().name)
        assertEquals(InkShaderMode.SCANLINE_CRT, decoded.first().state.mode)
        assertEquals("cyber_cyan", decoded.first().state.themeId)
        assertTrue(decoded.first().state.audioReactive)

        InkSettingsStore.update { InkVisualState(mode = InkShaderMode.BYPASS, audioReactive = false) }
        assertTrue(InkSettingsStore.applySavedPreset(saved.id))
        assertEquals(InkShaderMode.SCANLINE_CRT, InkSettingsStore.state.value.mode)
        assertTrue(InkSettingsStore.state.value.audioReactive)

        InkSettingsStore.deleteSavedPreset(saved.id)
        assertTrue(InkSettingsStore.savedPresets.value.isEmpty())
    }

    private class InMemorySharedPreferences(
        private val data: MutableMap<String, Any?> = mutableMapOf(),
    ) : SharedPreferences {
        override fun getAll(): MutableMap<String, *> = data
        override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? = defValues
        override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = throw UnsupportedOperationException()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
    }
}
