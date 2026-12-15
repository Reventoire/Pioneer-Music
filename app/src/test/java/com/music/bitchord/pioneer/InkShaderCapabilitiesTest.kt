package com.music.bitchord.pioneer

import com.music.bitchord.pioneer.graphics.BayerMatrixSize
import com.music.bitchord.pioneer.graphics.InkShaderCapabilities
import com.music.bitchord.pioneer.graphics.InkShaderMode
import com.music.bitchord.pioneer.graphics.InkUniformConfig
import com.music.bitchord.pioneer.graphics.isAgslSupported
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InkShaderCapabilitiesTest {

    @Test
    fun `isAgslSupported requires API 33 or higher and real GPU`() {
        // Below TIRAMISU (API 33): always unsupported regardless of GPU.
        assertFalse(isAgslSupported(sdkInt = 26, isEmulatedGpu = false))
        assertFalse(isAgslSupported(sdkInt = 26, isEmulatedGpu = true))
        assertFalse(isAgslSupported(sdkInt = 32, isEmulatedGpu = false))
        assertFalse(isAgslSupported(sdkInt = 32, isEmulatedGpu = true))

        // API 33+ (TIRAMISU, Android 13) and API 35 (VANILLA_ICE_CREAM, Android 15):
        // supported on real hardware, disabled on emulated EGL translator.
        assertTrue(isAgslSupported(sdkInt = 33, isEmulatedGpu = false))
        assertFalse(isAgslSupported(sdkInt = 33, isEmulatedGpu = true))
        assertTrue(isAgslSupported(sdkInt = 35, isEmulatedGpu = false))
        assertFalse(isAgslSupported(sdkInt = 35, isEmulatedGpu = true))
    }

    @Test
    fun `min AGSL API level matches Android 13 TIRAMISU`() {
        assertEquals(33, InkShaderCapabilities.MIN_AGSL_API_LEVEL)
    }

    @Test
    fun `resolveMode degrades to BYPASS when AGSL is unavailable`() {
        for (mode in InkShaderMode.entries) {
            assertEquals(
                InkShaderMode.BYPASS,
                InkShaderCapabilities.resolveMode(mode, agslSupported = false),
            )
            assertEquals(
                mode,
                InkShaderCapabilities.resolveMode(mode, agslSupported = true),
            )
        }
        assertEquals(0f, InkShaderMode.BYPASS.shaderModeId, 0f)
        assertEquals(1f, InkShaderMode.BAYER_DITHER.shaderModeId, 0f)
        assertEquals(2f, InkShaderMode.HALFTONE_DOT.shaderModeId, 0f)
        assertEquals(3f, InkShaderMode.HYBRID.shaderModeId, 0f)
        assertEquals(4f, InkShaderMode.SCANLINE_CRT.shaderModeId, 0f)
        assertEquals(5f, InkShaderMode.BLUE_NOISE_GRAIN.shaderModeId, 0f)
        assertEquals(6f, InkShaderMode.Y2K_CHROME.shaderModeId, 0f)
    }

    @Test
    fun `bayer matrix sizes expose expected dimensions`() {
        assertEquals(2, BayerMatrixSize.MATRIX_2X2.dimension)
        assertEquals(4, BayerMatrixSize.MATRIX_4X4.dimension)
        assertEquals(8, BayerMatrixSize.MATRIX_8X8.dimension)
    }

    @Test
    fun `InkUniformConfig defaults and Bypass preset are valid and inactive`() {
        val defaultConfig = InkUniformConfig()
        assertEquals(InkShaderMode.BYPASS, defaultConfig.mode)
        assertEquals(BayerMatrixSize.MATRIX_4X4, defaultConfig.bayerSize)
        assertTrue(defaultConfig.isValid)
        assertFalse(defaultConfig.isActive)

        assertEquals(InkShaderMode.BYPASS, InkUniformConfig.Bypass.mode)
        assertEquals(0.0f, InkUniformConfig.Bypass.intensity, 0.0f)
        assertTrue(InkUniformConfig.Bypass.isValid)
        assertFalse(InkUniformConfig.Bypass.isActive)

        val activeConfig = InkUniformConfig(mode = InkShaderMode.BAYER_DITHER, intensity = 0.75f)
        assertTrue(activeConfig.isValid)
        assertTrue(activeConfig.isActive)

        val zeroIntensity = InkUniformConfig(mode = InkShaderMode.HALFTONE_DOT, intensity = 0.0f)
        assertTrue(zeroIntensity.isValid)
        assertFalse(zeroIntensity.isActive)
    }

    @Test
    fun `InkUniformConfig detects out-of-range values and clamps cleanly`() {
        val outOfBounds = InkUniformConfig(
            mode = InkShaderMode.HYBRID,
            bayerSize = BayerMatrixSize.MATRIX_8X8,
            dotScale = 128.0f,
            contrast = -0.5f,
            threshold = 1.5f,
            intensity = 2.0f,
        )
        assertFalse(outOfBounds.isValid)

        val clamped = outOfBounds.clamped()
        assertTrue(clamped.isValid)
        assertEquals(InkShaderMode.HYBRID, clamped.mode)
        assertEquals(BayerMatrixSize.MATRIX_8X8, clamped.bayerSize)
        assertEquals(InkUniformConfig.MAX_DOT_SCALE, clamped.dotScale, 0.0f)
        assertEquals(InkUniformConfig.MIN_CONTRAST, clamped.contrast, 0.0f)
        assertEquals(InkUniformConfig.MAX_THRESHOLD, clamped.threshold, 0.0f)
        assertEquals(InkUniformConfig.MAX_INTENSITY, clamped.intensity, 0.0f)
    }

    @Test
    fun `InkUniformConfig clamps non-finite values back to safe defaults`() {
        val nonFinite = InkUniformConfig(
            mode = InkShaderMode.BAYER_DITHER,
            dotScale = Float.NaN,
            contrast = Float.POSITIVE_INFINITY,
            threshold = Float.NEGATIVE_INFINITY,
            intensity = Float.NaN,
        )
        assertFalse(nonFinite.isValid)
        assertFalse(nonFinite.isActive)

        val sanitized = nonFinite.clamped()
        assertTrue(sanitized.isValid)
        assertTrue(sanitized.isActive)
        assertEquals(InkUniformConfig.DEFAULT_DOT_SCALE, sanitized.dotScale, 0.0f)
        assertEquals(InkUniformConfig.DEFAULT_CONTRAST, sanitized.contrast, 0.0f)
        assertEquals(InkUniformConfig.DEFAULT_THRESHOLD, sanitized.threshold, 0.0f)
        assertEquals(InkUniformConfig.DEFAULT_INTENSITY, sanitized.intensity, 0.0f)
    }

    @Test
    fun `resolveDeviceCellSizePx anchors cells in integer device pixels and never drops below 1 px`() {
        assertEquals(1f, InkUniformConfig.resolveDeviceCellSizePx(0.25f, 1.0f), 0f)
        assertEquals(1f, InkUniformConfig.resolveDeviceCellSizePx(-5.0f, 1.0f), 0f)
        assertEquals(InkUniformConfig.DEFAULT_DOT_SCALE, InkUniformConfig.resolveDeviceCellSizePx(Float.NaN, 0f), 0f)
        assertEquals(4f, InkUniformConfig.resolveDeviceCellSizePx(4.0f, 1.0f), 0f)
        assertEquals(5f, InkUniformConfig.resolveDeviceCellSizePx(4.0f, 3.0f), 0f)
        assertEquals(6f, InkUniformConfig.resolveDeviceCellSizePx(4.0f, 3.5f), 0f)
        assertTrue(InkUniformConfig.resolveDeviceCellSizePx(1.0f, 3.5f) >= 1f)
    }
}
