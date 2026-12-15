package com.music.bitchord.pioneer.graphics

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Immutable
import java.io.File

/**
 * Rendering modes supported by the Phase 2 AGSL ink/dither shader pipeline.
 *
 * Devices below API 33 ([Build.VERSION_CODES.TIRAMISU]) or running on emulated
 * GL drivers automatically resolve to [BYPASS].
 */
@Immutable
enum class InkShaderMode {
    BYPASS,
    BAYER_DITHER,
    HALFTONE_DOT,
    HYBRID,
    SCANLINE_CRT,
    BLUE_NOISE_GRAIN,
    Y2K_CHROME;

    /** Numeric mode identifier passed to the AGSL `uMode` uniform. */
    val shaderModeId: Float
        get() = when (this) {
            BYPASS -> 0f
            BAYER_DITHER -> 1f
            HALFTONE_DOT -> 2f
            HYBRID -> 3f
            SCANLINE_CRT -> 4f
            BLUE_NOISE_GRAIN -> 5f
            Y2K_CHROME -> 6f
        }
}

/**
 * Ordered dithering matrix dimensions for [InkShaderMode.BAYER_DITHER] and
 * [InkShaderMode.HYBRID] AGSL passes.
 */
@Immutable
enum class BayerMatrixSize(val dimension: Int) {
    MATRIX_2X2(2),
    MATRIX_4X4(4),
    MATRIX_8X8(8),
}

/**
 * Immutable uniform configuration contract for Phase 2 AGSL ink/halftone
 * `RuntimeShader` passes.
 *
 * Uniform ranges:
 * - [dotScale]: pixel cell size for halftone dots (`1.0f..32.0f`, default `4.0f`).
 * - [contrast]: luma contrast multiplier (`0.25f..3.0f`, default `1.0f`).
 * - [threshold]: binarization / halftone midpoint (`0.0f..1.0f`, default `0.5f`).
 * - [intensity]: dry/wet blend factor (`0.0f..1.0f`, default `1.0f`; `0.0f` disables effect).
 */
@Immutable
data class InkUniformConfig(
    val mode: InkShaderMode = InkShaderMode.BYPASS,
    val bayerSize: BayerMatrixSize = BayerMatrixSize.MATRIX_4X4,
    val dotScale: Float = DEFAULT_DOT_SCALE,
    val contrast: Float = DEFAULT_CONTRAST,
    val threshold: Float = DEFAULT_THRESHOLD,
    val intensity: Float = DEFAULT_INTENSITY,
) {
    /** Whether this configuration requests a visible non-bypass shader pass. */
    val isActive: Boolean
        get() = mode != InkShaderMode.BYPASS && intensity.isFinite() && intensity > 0f

    /** Whether every float uniform is finite and within its documented AGSL bounds. */
    val isValid: Boolean
        get() = dotScale.isFinite() && dotScale in MIN_DOT_SCALE..MAX_DOT_SCALE &&
            contrast.isFinite() && contrast in MIN_CONTRAST..MAX_CONTRAST &&
            threshold.isFinite() && threshold in MIN_THRESHOLD..MAX_THRESHOLD &&
            intensity.isFinite() && intensity in MIN_INTENSITY..MAX_INTENSITY

    /**
     * Returns a copy whose float uniforms are finite and clamped to their
     * documented AGSL ranges (replacing `NaN` or infinite values with defaults).
     */
    fun clamped(): InkUniformConfig = copy(
        dotScale = sanitizeFloat(dotScale, DEFAULT_DOT_SCALE, MIN_DOT_SCALE, MAX_DOT_SCALE),
        contrast = sanitizeFloat(contrast, DEFAULT_CONTRAST, MIN_CONTRAST, MAX_CONTRAST),
        threshold = sanitizeFloat(threshold, DEFAULT_THRESHOLD, MIN_THRESHOLD, MAX_THRESHOLD),
        intensity = sanitizeFloat(intensity, DEFAULT_INTENSITY, MIN_INTENSITY, MAX_INTENSITY),
    )

    companion object {
        const val MIN_DOT_SCALE = 1.0f
        const val MAX_DOT_SCALE = 32.0f
        const val DEFAULT_DOT_SCALE = 4.0f

        const val MIN_CONTRAST = 0.25f
        const val MAX_CONTRAST = 3.0f
        const val DEFAULT_CONTRAST = 1.0f

        const val MIN_THRESHOLD = 0.0f
        const val MAX_THRESHOLD = 1.0f
        const val DEFAULT_THRESHOLD = 0.5f

        const val MIN_INTENSITY = 0.0f
        const val MAX_INTENSITY = 1.0f
        const val DEFAULT_INTENSITY = 1.0f

        val Bypass = InkUniformConfig(
            mode = InkShaderMode.BYPASS,
            intensity = 0.0f,
        )

        /**
         * Anchors pattern cells in physical device pixels (`>= 1f`) with a density-aware factor
         * and integer pixel snapping so cells never smear bilinearly across subpixel boundaries.
         */
        fun resolveDeviceCellSizePx(dotScale: Float, density: Float): Float {
            val safeDotScale = sanitizeFloat(dotScale, DEFAULT_DOT_SCALE, MIN_DOT_SCALE, MAX_DOT_SCALE)
            val densityFactor = if (density.isFinite() && density > 0f) {
                (density / 2.5f).coerceIn(1.0f, 1.6f)
            } else {
                1.0f
            }
            return kotlin.math.round(safeDotScale * densityFactor).coerceAtLeast(1.0f)
        }

        private fun sanitizeFloat(value: Float, default: Float, min: Float, max: Float): Float =
            if (value.isFinite()) value.coerceIn(min, max) else default
    }
}

/**
 * Pure capability decision helper for AGSL (`android.graphics.RuntimeShader`)
 * support, decoupled from Android runtime globals for deterministic unit tests.
 */
internal fun isAgslSupported(sdkInt: Int, isEmulatedGpu: Boolean): Boolean =
    sdkInt >= Build.VERSION_CODES.TIRAMISU && !isEmulatedGpu

/**
 * Runtime AGSL capability probe isolating API 33+ (`Build.VERSION_CODES.TIRAMISU`)
 * shader availability while preserving `minSdk = 26` compatibility.
 */
object InkShaderCapabilities {

    /** First Android API level providing `android.graphics.RuntimeShader` (AGSL). */
    const val MIN_AGSL_API_LEVEL: Int = Build.VERSION_CODES.TIRAMISU

    private val EMULATED_EGL_LIB_DIRS = listOf(
        "/vendor/lib64",
        "/vendor/lib",
        "/system/lib64",
        "/system/lib",
    )

    /**
     * Matches `BitChordApplication.emulatedGpu`: probes the on-disk AOSP EGL
     * translator (`libEGL_emulation.so`) rather than spoofable build properties.
     */
    private val emulatedGpu: Boolean by lazy {
        EMULATED_EGL_LIB_DIRS.any { dir -> File("$dir/egl/libEGL_emulation.so").exists() }
    }

    /** Returns `true` only on API 33+ devices backed by a real (non-emulated) GPU driver. */
    fun isAgslSupported(): Boolean =
        isAgslSupported(sdkInt = Build.VERSION.SDK_INT, isEmulatedGpu = emulatedGpu)

    /** Context-accepting overload for call sites wired from Android components. */
    fun isAgslSupported(@Suppress("UNUSED_PARAMETER") context: Context): Boolean =
        isAgslSupported()

    /** Resolves [requested] to [InkShaderMode.BYPASS] whenever AGSL is unavailable. */
    fun resolveMode(
        requested: InkShaderMode,
        agslSupported: Boolean = isAgslSupported(),
    ): InkShaderMode = if (agslSupported) requested else InkShaderMode.BYPASS
}
