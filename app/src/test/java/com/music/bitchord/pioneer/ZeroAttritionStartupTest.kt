package com.music.bitchord.pioneer

import com.music.bitchord.BitChordApplication
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.performance.REFRESH_RATE_AUTO_MAX
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Pure JVM unit tests for Phase 1 zero-attrition startup defaults, feature flags,
 * and automatic high-refresh-rate preference resolution.
 */
class ZeroAttritionStartupTest {

    @Test
    fun `pioneer flags have expected phase 4 defaults`() {
        assertTrue(PioneerFlags.skipOnboarding)
        assertTrue(PioneerFlags.autoHighRefreshRate)
        assertTrue(PioneerFlags.useUnifiedResolverFacade)
        assertTrue(PioneerFlags.enableInkShaders)
        assertTrue(PioneerFlags.enableSwipeShell)
        assertTrue(PioneerFlags.enableContextPrewarming)
    }

    @Test
    fun `pioneer config exposes expected identity and frame budget constants`() {
        assertEquals("Pioneer Music", PioneerConfig.APP_NAME)
        assertEquals("com.dev.pioneermusic", PioneerConfig.DEV_APPLICATION_ID)
        assertEquals(6.06f, PioneerConfig.TARGET_FRAME_BUDGET_MS, 0.0001f)
        assertEquals(165, PioneerConfig.TARGET_REFRESH_HZ)
    }

    @Test
    fun `fresh install skips onboarding when skipOnboarding flag is enabled`() {
        assertTrue(AppSettings.resolveInitialOnboardingComplete(stored = null, skipOnboarding = true))
    }

    @Test
    fun `fresh install requires onboarding when skipOnboarding flag is disabled`() {
        assertFalse(AppSettings.resolveInitialOnboardingComplete(stored = null, skipOnboarding = false))
    }

    @Test
    fun `explicit stored onboarding preference is preserved regardless of flag`() {
        assertFalse(AppSettings.resolveInitialOnboardingComplete(stored = false, skipOnboarding = true))
        assertTrue(AppSettings.resolveInitialOnboardingComplete(stored = true, skipOnboarding = false))
        assertTrue(AppSettings.resolveInitialOnboardingComplete(stored = true, skipOnboarding = true))
        assertFalse(AppSettings.resolveInitialOnboardingComplete(stored = false, skipOnboarding = false))
    }

    @Test
    fun `onboarding default parameter follows live PioneerFlags skipOnboarding`() {
        val original = PioneerFlags.skipOnboarding
        try {
            PioneerFlags.skipOnboarding = true
            assertTrue(AppSettings.resolveInitialOnboardingComplete(stored = null))

            PioneerFlags.skipOnboarding = false
            assertFalse(AppSettings.resolveInitialOnboardingComplete(stored = null))
        } finally {
            PioneerFlags.skipOnboarding = original
        }
    }

    @Test
    fun `high performance mode defaults to autoHighRefreshRate on fresh install`() {
        assertTrue(AppSettings.resolveInitialHighPerformanceMode(stored = null, autoHighRefreshRate = true))
        assertFalse(AppSettings.resolveInitialHighPerformanceMode(stored = null, autoHighRefreshRate = false))
    }

    @Test
    fun `explicit stored high performance mode overrides default flag`() {
        assertFalse(AppSettings.resolveInitialHighPerformanceMode(stored = false, autoHighRefreshRate = true))
        assertTrue(AppSettings.resolveInitialHighPerformanceMode(stored = true, autoHighRefreshRate = false))
    }

    @Test
    fun `fresh install refresh rate defaults to auto max when autoHighRefreshRate is enabled`() {
        assertEquals(
            REFRESH_RATE_AUTO_MAX,
            AppSettings.resolveInitialPerformanceRefreshRate(stored = null, autoHighRefreshRate = true),
        )
        assertEquals(
            120,
            AppSettings.resolveInitialPerformanceRefreshRate(stored = null, autoHighRefreshRate = false),
        )
    }

    @Test
    fun `explicit refresh rates in supported range and auto sentinel are preserved`() {
        val validRates = listOf(REFRESH_RATE_AUTO_MAX, 50, 60, 90, 120, 144, 165, 240)
        for (rate in validRates) {
            assertEquals(
                rate,
                AppSettings.resolveInitialPerformanceRefreshRate(stored = rate, autoHighRefreshRate = true),
            )
            assertEquals(
                rate,
                AppSettings.resolveInitialPerformanceRefreshRate(stored = rate, autoHighRefreshRate = false),
            )
            assertEquals(
                rate,
                AppSettings.normalizePerformanceRefreshRate(rate, autoHighRefreshRate = true),
            )
            assertEquals(
                rate,
                AppSettings.normalizePerformanceRefreshRate(rate, autoHighRefreshRate = false),
            )
        }
    }

    @Test
    fun `out of range refresh rates normalize to policy fallback`() {
        val invalidRates = listOf(-10, -1, 1, 49, 241, 360)
        for (rate in invalidRates) {
            assertEquals(
                REFRESH_RATE_AUTO_MAX,
                AppSettings.normalizePerformanceRefreshRate(rate, autoHighRefreshRate = true),
            )
            assertEquals(
                120,
                AppSettings.normalizePerformanceRefreshRate(rate, autoHighRefreshRate = false),
            )
        }
    }

    @Test
    fun `high refresh default helpers follow live PioneerFlags autoHighRefreshRate`() {
        val original = PioneerFlags.autoHighRefreshRate
        try {
            PioneerFlags.autoHighRefreshRate = true
            assertTrue(AppSettings.resolveInitialHighPerformanceMode(stored = null))
            assertEquals(
                REFRESH_RATE_AUTO_MAX,
                AppSettings.resolveInitialPerformanceRefreshRate(stored = null),
            )

            PioneerFlags.autoHighRefreshRate = false
            assertFalse(AppSettings.resolveInitialHighPerformanceMode(stored = null))
            assertEquals(
                120,
                AppSettings.resolveInitialPerformanceRefreshRate(stored = null),
            )
        } finally {
            PioneerFlags.autoHighRefreshRate = original
        }
    }

    @Test
    fun `application onCreate does not block main thread with backgroundInit join`() {
        val candidates = listOf(
            File("src/main/java/com/music/bitchord/BitChordApplication.kt"),
            File("app/src/main/java/com/music/bitchord/BitChordApplication.kt"),
        )
        val appFile = candidates.firstOrNull { it.isFile }
        assertTrue("Expected BitChordApplication.kt to exist", appFile != null)
        val source = appFile!!.readText()
        assertFalse(
            "BitChordApplication.onCreate must not call backgroundInit.join() on the main thread",
            source.contains("backgroundInit.join()"),
        )
        assertTrue(
            "BitChordApplication should expose awaitBackgroundInit() for non-blocking startup",
            BitChordApplication.Companion::class.java.declaredMethods.any { it.name == "awaitBackgroundInit" },
        )
    }
}
