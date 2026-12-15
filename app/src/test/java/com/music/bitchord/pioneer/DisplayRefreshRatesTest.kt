package com.music.bitchord.pioneer

import com.music.bitchord.ui.performance.DisplayModeSpec
import com.music.bitchord.ui.performance.REFRESH_RATE_AUTO_MAX
import com.music.bitchord.ui.performance.bestDisplayModeForRefreshRate
import com.music.bitchord.ui.performance.highestSupportedRefreshRate
import com.music.bitchord.ui.performance.highestSupportedRefreshRateFrom
import com.music.bitchord.ui.performance.resolvePerformanceRefreshRate
import com.music.bitchord.ui.performance.resolvePerformanceRefreshRateFrom
import com.music.bitchord.ui.performance.selectBestDisplayModeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DisplayRefreshRatesTest {

    @Test
    fun `auto max sentinel constant is zero`() {
        assertEquals(0, REFRESH_RATE_AUTO_MAX)
    }

    @Test
    fun `highestSupportedRefreshRateFrom selects peak valid rate across 60 to 240Hz panels`() {
        assertEquals(60, highestSupportedRefreshRateFrom(listOf(60f)))
        assertEquals(90, highestSupportedRefreshRateFrom(listOf(60f, 90f)))
        assertEquals(120, highestSupportedRefreshRateFrom(listOf(60f, 90f, 120f)))
        assertEquals(144, highestSupportedRefreshRateFrom(listOf(60f, 120f, 144f)))
        assertEquals(165, highestSupportedRefreshRateFrom(listOf(60f, 90f, 120f, 144f, 165f)))
        assertEquals(240, highestSupportedRefreshRateFrom(listOf(60f, 120f, 165f, 240f)))
    }

    @Test
    fun `highestSupportedRefreshRateFrom filters out-of-range and non-finite rates`() {
        assertEquals(
            165,
            highestSupportedRefreshRateFrom(
                listOf(24f, 30f, 49.4f, 59.94f, 164.8f, 241f, 360f, Float.NaN, Float.POSITIVE_INFINITY),
            ),
        )
        assertEquals(60, highestSupportedRefreshRateFrom(listOf(24f, 30f, 300f, Float.NaN)))
        assertEquals(90, highestSupportedRefreshRateFrom(emptyList(), fallbackHz = 90))
        assertEquals(50, highestSupportedRefreshRateFrom(emptyList(), fallbackHz = 30))
    }

    @Test
    fun `selectBestDisplayModeId selects exact matching rate at active resolution`() {
        val modes = listOf(
            DisplayModeSpec(modeId = 1, physicalWidth = 1440, physicalHeight = 3168, refreshRate = 60f),
            DisplayModeSpec(modeId = 2, physicalWidth = 1440, physicalHeight = 3168, refreshRate = 90f),
            DisplayModeSpec(modeId = 3, physicalWidth = 1440, physicalHeight = 3168, refreshRate = 120f),
            DisplayModeSpec(modeId = 4, physicalWidth = 1440, physicalHeight = 3168, refreshRate = 144f),
            DisplayModeSpec(modeId = 5, physicalWidth = 1440, physicalHeight = 3168, refreshRate = 165f),
            DisplayModeSpec(modeId = 6, physicalWidth = 1440, physicalHeight = 3168, refreshRate = 240f),
        )

        assertEquals(1, selectBestDisplayModeId(modes, 1440, 3168, targetHz = 60))
        assertEquals(2, selectBestDisplayModeId(modes, 1440, 3168, targetHz = 90))
        assertEquals(3, selectBestDisplayModeId(modes, 1440, 3168, targetHz = 120))
        assertEquals(4, selectBestDisplayModeId(modes, 1440, 3168, targetHz = 144))
        assertEquals(5, selectBestDisplayModeId(modes, 1440, 3168, targetHz = 165))
        assertEquals(6, selectBestDisplayModeId(modes, 1440, 3168, targetHz = 240))
    }

    @Test
    fun `selectBestDisplayModeId strictly preserves physical resolution`() {
        // 1080p offers 165Hz, while active 1440p caps at 120Hz: must NOT switch down to 1080p.
        val modes = listOf(
            DisplayModeSpec(modeId = 10, physicalWidth = 1080, physicalHeight = 2376, refreshRate = 60f),
            DisplayModeSpec(modeId = 11, physicalWidth = 1080, physicalHeight = 2376, refreshRate = 165f),
            DisplayModeSpec(modeId = 20, physicalWidth = 1440, physicalHeight = 3168, refreshRate = 60f),
            DisplayModeSpec(modeId = 21, physicalWidth = 1440, physicalHeight = 3168, refreshRate = 120f),
        )

        assertEquals(21, selectBestDisplayModeId(modes, 1440, 3168, targetHz = 165))
        assertEquals(11, selectBestDisplayModeId(modes, 1080, 2376, targetHz = 165))
        assertNull(selectBestDisplayModeId(modes, 1280, 2800, targetHz = 120))
    }

    @Test
    fun `selectBestDisplayModeId breaks equidistant ties in favor of higher refresh rate`() {
        val modes = listOf(
            DisplayModeSpec(modeId = 1, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 60f),
            DisplayModeSpec(modeId = 2, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 120f),
        )
        // 90Hz is equidistant (30Hz) from 60Hz and 120Hz -> 120Hz must win regardless of list order.
        assertEquals(2, selectBestDisplayModeId(modes, 1080, 2400, targetHz = 90))
        assertEquals(2, selectBestDisplayModeId(modes.reversed(), 1080, 2400, targetHz = 90))

        val highModes = listOf(
            DisplayModeSpec(modeId = 3, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 90f),
            DisplayModeSpec(modeId = 4, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 120f),
        )
        assertEquals(4, selectBestDisplayModeId(highModes, 1080, 2400, targetHz = 105))
    }

    @Test
    fun `selectBestDisplayModeId ignores out-of-range and invalid modes or dimensions`() {
        val modes = listOf(
            DisplayModeSpec(modeId = 1, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 24f),
            DisplayModeSpec(modeId = 2, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 30f),
            DisplayModeSpec(modeId = 3, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 300f),
            DisplayModeSpec(modeId = 4, physicalWidth = 1080, physicalHeight = 2400, refreshRate = Float.NaN),
        )
        assertNull(selectBestDisplayModeId(modes, 1080, 2400, targetHz = 60))

        val validModes = listOf(
            DisplayModeSpec(modeId = 5, physicalWidth = 1080, physicalHeight = 2400, refreshRate = 120f),
        )
        assertNull(selectBestDisplayModeId(validModes, 0, 2400, targetHz = 120))
        assertNull(selectBestDisplayModeId(validModes, 1080, 0, targetHz = 120))
        assertNull(selectBestDisplayModeId(validModes, 1080, 2400, targetHz = 0))
    }

    @Test
    fun `resolvePerformanceRefreshRateFrom maps AUTO_MAX to peak rate and preserves closest match for explicit rates`() {
        val rates165 = listOf(60, 90, 120, 144, 165)
        assertEquals(165, resolvePerformanceRefreshRateFrom(rates165, REFRESH_RATE_AUTO_MAX))
        assertEquals(60, resolvePerformanceRefreshRateFrom(rates165, 60))
        assertEquals(120, resolvePerformanceRefreshRateFrom(rates165, 120))
        assertEquals(144, resolvePerformanceRefreshRateFrom(rates165, 144))
        assertEquals(165, resolvePerformanceRefreshRateFrom(rates165, 165))
        assertEquals(165, resolvePerformanceRefreshRateFrom(rates165, 240))

        val rates120 = listOf(60, 120)
        assertEquals(120, resolvePerformanceRefreshRateFrom(rates120, REFRESH_RATE_AUTO_MAX))
        assertEquals(120, resolvePerformanceRefreshRateFrom(rates120, 144))
        assertEquals(60, resolvePerformanceRefreshRateFrom(rates120, 75))
    }

    @Test
    fun `null Display extensions return safe fallbacks`() {
        val display: android.view.Display? = null
        assertEquals(60, display.highestSupportedRefreshRate())
        assertEquals(60, display.resolvePerformanceRefreshRate(REFRESH_RATE_AUTO_MAX))
        assertEquals(60, display.resolvePerformanceRefreshRate(165))
        assertNull(display.bestDisplayModeForRefreshRate(165))
        assertNull(display.bestDisplayModeForRefreshRate(REFRESH_RATE_AUTO_MAX))
    }
}
