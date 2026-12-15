package com.music.bitchord.pioneer.graphics

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * AGSL (Android 13+ / API 33+ SkSL) shader source and deterministic Kotlin math mirrors
 * for the Pioneer-Music Phase 2.1 INK Dither, Halftone Dot, and Active Cover Reveal pipeline.
 *
 * Adreno / SkSL safety guarantees:
 * - Zero bitwise operators (`bayerThreshold` uses pure `floor`/`mod` recursive 2x2 quadrant math).
 * - Zero `atan(y, x)` singularities (Whirlpool uses complex 3-arm angular harmonics `(cos θ, sin θ)^3`).
 * - Premultiplied alpha in/out so Skia `RenderEffect.createRuntimeShaderEffect` preserves
 *   rounded-corner clips, circular avatars, and soft edges without haloing.
 */
object InkAgslShaders {

    const val UNIFORM_CONTENT = "content"
    const val UNIFORM_RESOLUTION = "uResolution"
    const val UNIFORM_MODE = "uMode"
    const val UNIFORM_BAYER_SIZE = "uBayerSize"
    const val UNIFORM_DOT_SHAPE = "uDotShape"
    const val UNIFORM_DOT_SCALE = "uDotScale"
    const val UNIFORM_CONTRAST = "uContrast"
    const val UNIFORM_THRESHOLD = "uThreshold"
    const val UNIFORM_COLOR_PRIMARY = "uColorPrimary"
    const val UNIFORM_COLOR_BACKGROUND = "uColorBackground"
    const val UNIFORM_INTENSITY = "uIntensity"
    const val UNIFORM_REVEAL_STYLE = "uRevealStyle"
    const val UNIFORM_PROGRESS = "uProgress"
    const val UNIFORM_PRESERVE_SOURCE_COLOR = "uPreserveSourceColor"
    const val UNIFORM_AUDIO_ENERGY = "uAudioEnergy"

    internal const val TOP_LEFT_BAND_WIDTH = 0.28f
    internal const val WHIRLPOOL_BAND_WIDTH = 0.30f
    internal const val WHIRLPOOL_MAX_RADIUS = 0.72f
    internal const val WHIRLPOOL_LOG_WINDING = 5.0f
    internal const val CRT_RASTER_BAND_WIDTH = 0.22f
    internal const val RADIAL_DISSOLVE_BAND_WIDTH = 0.26f
    internal const val HYBRID_EDGE_WIDTH = 0.32f
    internal const val CIRCLE_MAX_RADIUS = 0.70710678f // sqrt(0.5)
    internal const val DIAMOND_MAX_RADIUS = 1.0f

    /**
     * Unified GPU filter and reveal transition shader for API 33+ `RuntimeShader`.
     *
     * Uniform contracts:
     * - `content`: source render node shader (premultiplied alpha)
     * - `uResolution`: viewport size in pixels (`float2`)
     * - `uMode`: `0` = Bypass, `1` = Bayer Dither, `2` = Halftone Dot, `3` = Hybrid,
     *            `4` = Scanline CRT, `5` = Blue Noise Grain, `6` = Y2K Chrome
     * - `uBayerSize`: `2`, `4`, or `8`
     * - `uDotShape`: `0` = Circle, `1` = Diamond
     * - `uDotScale`: device-pixel cell pitch (`>= 1.0`)
     * - `uContrast`: contrast multiplier (`0.25..3.0`)
     * - `uThreshold`: luma midpoint (`0.0..1.0`)
     * - `uColorPrimary`: foreground ink RGB (`0.0..1.0`)
     * - `uColorBackground`: background paper/AMOLED RGB (`0.0..1.0`)
     * - `uIntensity`: quantization levels & duotone mix (`0.0..1.0`)
     * - `uRevealStyle`: `0` = None, `1` = Top-Left Fill-In, `2` = Whirlpool Spiral Mask,
     *                   `3` = CRT Raster Sweep, `4` = Radial Dissolve
     * - `uProgress`: normalized reveal progress (`0.0..1.0`)
     * - `uPreserveSourceColor`: `1.0` when Dynamic Art has no explicit palette and should preserve quantized source RGB, `0.0` for duotone
     */
    val INK_FILTER_AND_REVEAL_AGSL: String = """
        uniform shader content;
        uniform float2 uResolution;
        uniform float uMode;
        uniform float uBayerSize;
        uniform float uDotShape;
        uniform float uDotScale;
        uniform float uContrast;
        uniform float uThreshold;
        uniform float3 uColorPrimary;
        uniform float3 uColorBackground;
        uniform float uIntensity;
        uniform float uRevealStyle;
        uniform float uProgress;
        uniform float uPreserveSourceColor;
        uniform float uAudioEnergy;

        float bayer2x2(float x, float y) {
            return 2.0 * abs(x - y) + y;
        }

        float bayerThresholdValue(float2 cellCoord, float size) {
            float x0 = mod(cellCoord.x, 2.0);
            float y0 = mod(cellCoord.y, 2.0);
            float q0 = bayer2x2(x0, y0);
            if (size < 3.0) {
                return (q0 + 0.5) / 4.0;
            }
            float x1 = mod(floor(cellCoord.x * 0.5), 2.0);
            float y1 = mod(floor(cellCoord.y * 0.5), 2.0);
            float q1 = bayer2x2(x1, y1);
            if (size < 6.0) {
                return (4.0 * q0 + q1 + 0.5) / 16.0;
            }
            float x2 = mod(floor(cellCoord.x * 0.25), 2.0);
            float y2 = mod(floor(cellCoord.y * 0.25), 2.0);
            float q2 = bayer2x2(x2, y2);
            return (16.0 * q0 + 4.0 * q1 + q2 + 0.5) / 64.0;
        }

        float computeAdjustedLuma(float3 rgb) {
            float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
            return clamp((luma - uThreshold) * uContrast + 0.5, 0.0, 1.0);
        }

        float3 computeAdjustedRgb(float3 rgb) {
            return clamp((rgb - float3(uThreshold)) * uContrast + float3(0.5), float3(0.0, 0.0, 0.0), float3(1.0, 1.0, 1.0));
        }

        float quantizeLevels(float intensity) {
            if (intensity >= 0.75) {
                return 2.0;
            }
            float norm = clamp(intensity / 0.75, 0.0, 1.0);
            return 2.0 + floor((1.0 - norm) * 6.0 + 0.5);
        }

        float quantizeOrdered(float tone, float thresh, float levels) {
            float top = max(1.0, levels - 1.0);
            float pos = clamp(tone, 0.0, 1.0) * top;
            float base = floor(pos);
            float q = base >= top ? top : ((pos - base) > thresh ? base + 1.0 : base);
            return q / top;
        }

        float computeHalftoneMask(float2 localOffset, float adjustedLuma, float cellSize) {
            if (adjustedLuma <= 0.0001) {
                return 0.0;
            }
            if (adjustedLuma >= 0.9999) {
                return 1.0;
            }
            float dist = uDotShape < 0.5
                ? length(localOffset)
                : (abs(localOffset.x) + abs(localOffset.y));
            float maxRadius = uDotShape < 0.5 ? 0.70710678 : 1.0;
            float radius = sqrt(adjustedLuma) * maxRadius;
            float aa = min(0.08, 0.75 / cellSize);
            return 1.0 - smoothstep(radius - aa, radius + aa, dist);
        }

        float quantizeHalftone(float2 localOffset, float tone, float cellSize, float levels) {
            float clampedTone = clamp(tone, 0.0, 1.0);
            if (clampedTone <= 0.0001) {
                return 0.0;
            }
            if (clampedTone >= 0.9999) {
                return 1.0;
            }
            float top = max(1.0, levels - 1.0);
            float pos = clampedTone * top;
            float base = floor(pos);
            if (base >= top) {
                return 1.0;
            }
            float frac = pos - base;
            float stepMask = computeHalftoneMask(localOffset, frac, cellSize);
            return (base + stepMask) / top;
        }

        float computeHybridEdgeTone(float dotDistNorm, float tone) {
            float t = clamp(tone, 0.0, 1.0);
            float dotRadius = sqrt(t);
            float edgeVal = clamp(0.5 + (dotRadius - dotDistNorm) / 0.32, 0.0, 1.0);
            edgeVal = mix(edgeVal, 1.0, smoothstep(0.95, 1.0, t));
            return edgeVal * smoothstep(0.0, 0.05, t);
        }

        float ignThreshold(float2 coord) {
            return fract(52.9829189 * fract(dot(coord, float2(0.06711056, 0.00583715))));
        }

        float computeCrtScanlineFactor(float fragY, float scanPitch) {
            float pitch = max(2.0, scanPitch);
            float phase = fract(fragY / pitch);
            return 0.55 + 0.45 * cos((phase - 0.5) * 6.2831853);
        }

        float computeY2kChromeTone(float tone) {
            float t = clamp(tone, 0.0, 1.0);
            float s = abs(sin(t * 7.8539816));
            float ridge = mix(s, sqrt(max(s, 0.0001)), 0.4);
            return clamp(ridge * 0.85 + t * 0.22, 0.0, 1.0);
        }

        float3 sampleCellAverageRgb(float2 cellIdx, float cellSize, float2 safeRes, float3 fallbackRgb) {
            if (cellSize <= 1.5) {
                return fallbackRgb;
            }
            float2 cellOrigin = cellIdx * cellSize;
            float2 maxBound = max(safeRes - float2(0.5, 0.5), float2(0.5, 0.5));
            float2 minBound = float2(0.5, 0.5);
            half4 t0 = content.eval(clamp(cellOrigin + float2(0.25, 0.25) * cellSize, minBound, maxBound));
            half4 t1 = content.eval(clamp(cellOrigin + float2(0.75, 0.25) * cellSize, minBound, maxBound));
            half4 t2 = content.eval(clamp(cellOrigin + float2(0.25, 0.75) * cellSize, minBound, maxBound));
            half4 t3 = content.eval(clamp(cellOrigin + float2(0.75, 0.75) * cellSize, minBound, maxBound));
            float sumAlpha = float(t0.a + t1.a + t2.a + t3.a);
            if (sumAlpha <= 0.0001) {
                return fallbackRgb;
            }
            float3 sumPremulRgb = float3(t0.rgb + t1.rgb + t2.rgb + t3.rgb);
            return clamp(sumPremulRgb / sumAlpha, float3(0.0, 0.0, 0.0), float3(1.0, 1.0, 1.0));
        }

        half4 main(float2 fragCoord) {
            float2 safeRes = max(uResolution, float2(1.0, 1.0));
            float2 uv = clamp(fragCoord / safeRes, float2(0.0, 0.0), float2(1.0, 1.0));
            float progress = clamp(uProgress, 0.0, 1.0);
            bool revealActive = uRevealStyle >= 0.5 && progress < 0.999;

            half4 origPremul = content.eval(fragCoord);
            float origAlpha = float(origPremul.a);
            if (origAlpha <= 0.0001) {
                return half4(0.0, 0.0, 0.0, 0.0);
            }
            if (uRevealStyle >= 0.5 && progress <= 0.001) {
                return half4(half3(uColorBackground * origAlpha), half(origAlpha));
            }
            float3 origRgb = clamp(
                float3(origPremul.rgb) / origAlpha,
                float3(0.0, 0.0, 0.0),
                float3(1.0, 1.0, 1.0)
            );

            float audioEnergy = clamp(uAudioEnergy, 0.0, 1.0);
            float reactiveDotScale = audioEnergy > 0.001
                ? uDotScale * (1.0 + audioEnergy * 0.25)
                : uDotScale;
            float cellSize = max(1.0, floor(reactiveDotScale + 0.5));
            float activeCellSize = (uMode >= 2.5 && uMode < 3.5) ? max(4.0, cellSize) : cellSize;
            float2 scaledCoord = fragCoord / activeCellSize;
            float2 cellIdx = floor(scaledCoord);
            float2 localOffset = fract(scaledCoord) - float2(0.5, 0.5);

            float3 cellRgb = sampleCellAverageRgb(cellIdx, activeCellSize, safeRes, origRgb);
            float adjustedLuma = computeAdjustedLuma(cellRgb);
            float3 adjustedRgb = computeAdjustedRgb(cellRgb);

            float bayerThresh = bayerThresholdValue(cellIdx, uBayerSize);
            float ignThresh = ignThreshold(cellIdx);
            float dotDist = uDotShape < 0.5
                ? length(localOffset)
                : (abs(localOffset.x) + abs(localOffset.y));
            float maxDotRadius = uDotShape < 0.5 ? 0.70710678 : 1.0;
            float dotDistNorm = clamp(dotDist / maxDotRadius, 0.0, 1.0);
            float dotAreaThresh = clamp(dotDistNorm * dotDistNorm, 0.001, 0.999);

            float microPx = max(1.0, floor(activeCellSize / 6.0));
            float2 microIdx = floor(fragCoord / microPx);
            float microBayerThresh = bayerThresholdValue(microIdx, uBayerSize);

            float3 outRgb = origRgb;
            float intensity = clamp(uIntensity, 0.0, 1.0);
            if (uMode >= 0.5 && intensity > 0.0001) {
                float levels = quantizeLevels(intensity);
                float qLuma = 0.0;
                float3 qColor = float3(0.0, 0.0, 0.0);

                if (uMode < 1.5) {
                    qLuma = quantizeOrdered(adjustedLuma, bayerThresh, levels);
                    qColor = float3(
                        quantizeOrdered(adjustedRgb.r, bayerThresh, levels),
                        quantizeOrdered(adjustedRgb.g, bayerThresh, levels),
                        quantizeOrdered(adjustedRgb.b, bayerThresh, levels)
                    );
                } else if (uMode < 2.5) {
                    qLuma = quantizeHalftone(localOffset, adjustedLuma, activeCellSize, levels);
                    qColor = float3(
                        quantizeHalftone(localOffset, adjustedRgb.r, activeCellSize, levels),
                        quantizeHalftone(localOffset, adjustedRgb.g, activeCellSize, levels),
                        quantizeHalftone(localOffset, adjustedRgb.b, activeCellSize, levels)
                    );
                } else if (uMode < 3.5) {
                    qLuma = quantizeOrdered(computeHybridEdgeTone(dotDistNorm, adjustedLuma), microBayerThresh, levels);
                    qColor = float3(
                        quantizeOrdered(computeHybridEdgeTone(dotDistNorm, adjustedRgb.r), microBayerThresh, levels),
                        quantizeOrdered(computeHybridEdgeTone(dotDistNorm, adjustedRgb.g), microBayerThresh, levels),
                        quantizeOrdered(computeHybridEdgeTone(dotDistNorm, adjustedRgb.b), microBayerThresh, levels)
                    );
                } else if (uMode < 4.5) {
                    float scanGlow = audioEnergy > 0.001 ? (1.0 + audioEnergy * 0.18) : 1.0;
                    float scanFactor = clamp(
                        computeCrtScanlineFactor(fragCoord.y, max(2.0, activeCellSize)) * scanGlow,
                        0.0,
                        1.0
                    );
                    float triad = mod(floor(fragCoord.x / max(1.0, floor(activeCellSize * 0.5))), 3.0);
                    float3 grille = float3(
                        triad < 0.5 ? 1.12 : 0.88,
                        (triad >= 0.5 && triad < 1.5) ? 1.12 : 0.88,
                        triad >= 1.5 ? 1.12 : 0.88
                    );
                    qLuma = quantizeOrdered(clamp(adjustedLuma * scanFactor, 0.0, 1.0), bayerThresh, levels);
                    qColor = float3(
                        quantizeOrdered(clamp(adjustedRgb.r * scanFactor * grille.r, 0.0, 1.0), bayerThresh, levels),
                        quantizeOrdered(clamp(adjustedRgb.g * scanFactor * grille.g, 0.0, 1.0), bayerThresh, levels),
                        quantizeOrdered(clamp(adjustedRgb.b * scanFactor * grille.b, 0.0, 1.0), bayerThresh, levels)
                    );
                } else if (uMode < 5.5) {
                    qLuma = quantizeOrdered(adjustedLuma, ignThresh, levels);
                    qColor = float3(
                        quantizeOrdered(adjustedRgb.r, ignThresh, levels),
                        quantizeOrdered(adjustedRgb.g, ignThresh, levels),
                        quantizeOrdered(adjustedRgb.b, ignThresh, levels)
                    );
                } else {
                    float chromeLuma = computeY2kChromeTone(adjustedLuma);
                    qLuma = quantizeOrdered(chromeLuma, bayerThresh, levels);
                    qColor = float3(
                        quantizeOrdered(computeY2kChromeTone(adjustedRgb.r), bayerThresh, levels),
                        quantizeOrdered(computeY2kChromeTone(adjustedRgb.g), bayerThresh, levels),
                        quantizeOrdered(computeY2kChromeTone(adjustedRgb.b), bayerThresh, levels)
                    );
                }

                float3 duotoneRgb = mix(uColorBackground, uColorPrimary, qLuma);
                float duotoneMix = uPreserveSourceColor >= 0.5 ? 0.0 : smoothstep(0.0, 0.90, intensity);
                outRgb = mix(qColor, duotoneRgb, duotoneMix);
            }

            if (revealActive) {
                float patternThreshold = bayerThresh;
                if (uMode >= 1.5 && uMode < 2.5) {
                    patternThreshold = dotAreaThresh;
                } else if (uMode >= 2.5 && uMode < 3.5) {
                    patternThreshold = microBayerThresh;
                } else if (uMode >= 4.5 && uMode < 5.5) {
                    patternThreshold = ignThresh;
                }

                float revealCoverage = 1.0;
                if (uRevealStyle < 1.5) {
                    float diag = clamp((uv.x + uv.y) * 0.5, 0.0, 1.0);
                    float bandWidth = 0.28;
                    revealCoverage = clamp((progress * (1.0 + bandWidth) - diag) / bandWidth, 0.0, 1.0);
                } else if (uRevealStyle < 2.5) {
                    float2 centered = uv - float2(0.5, 0.5);
                    float r = length(centered);
                    float2 dir = r > 0.0001 ? (centered / r) : float2(1.0, 0.0);
                    float cos3 = dir.x * (dir.x * dir.x - 3.0 * dir.y * dir.y);
                    float sin3 = dir.y * (3.0 * dir.x * dir.x - dir.y * dir.y);
                    float logR = log(max(r, 0.004));
                    float spin = (1.0 - progress) * 6.2831853;
                    float phase = logR * 5.0 + spin;
                    float armWave = 0.5 + 0.5 * (cos3 * cos(phase) + sin3 * sin(phase));
                    float radialTerm = clamp(r / 0.72, 0.0, 1.0);
                    float spiralField = armWave * 0.60 + radialTerm * 0.40;
                    float band = 0.30;
                    revealCoverage = clamp((progress * (1.0 + band) - spiralField) / band, 0.0, 1.0);
                } else if (uRevealStyle < 3.5) {
                    float band = 0.22;
                    float rasterField = clamp(uv.y * 0.85 + abs(uv.x - 0.5) * 0.15, 0.0, 1.0);
                    revealCoverage = clamp((progress * (1.0 + band) - rasterField) / band, 0.0, 1.0);
                } else {
                    float band = 0.26;
                    float radialDist = clamp(length(uv - float2(0.5, 0.5)) / 0.70710678, 0.0, 1.0);
                    revealCoverage = clamp((progress * (1.0 + band) - radialDist) / band, 0.0, 1.0);
                }
                float revealMask = step(patternThreshold, revealCoverage);
                outRgb = mix(uColorBackground, outRgb, revealMask);
            }

            return half4(half3(outRgb * origAlpha), half(origAlpha));
        }
    """.trimIndent()

    // ---- Pure Kotlin Math Mirrors (Deterministic JVM Unit Testing) ----

    private fun floorMod2(value: Int): Int {
        val m = value % 2
        return if (m < 0) m + 2 else m
    }

    private fun floorDiv(value: Int, divisor: Int): Int =
        floor(value.toDouble() / divisor.toDouble()).toInt()

    private fun bayer2(x: Int, y: Int): Int = 2 * abs(x - y) + y

    /**
     * Pure non-bitwise recursive Bayer matrix integer index (`0 until dimension * dimension`)
     * mirroring `bayerThresholdValue` in [INK_FILTER_AND_REVEAL_AGSL].
     */
    fun bayerIndex(x: Int, y: Int, dimension: Int): Int {
        require(dimension == 2 || dimension == 4 || dimension == 8) {
            "Unsupported Bayer matrix dimension: $dimension (expected 2, 4, or 8)"
        }
        val q0 = bayer2(floorMod2(x), floorMod2(y))
        if (dimension == 2) return q0

        val q1 = bayer2(floorMod2(floorDiv(x, 2)), floorMod2(floorDiv(y, 2)))
        if (dimension == 4) return 4 * q0 + q1

        val q2 = bayer2(floorMod2(floorDiv(x, 4)), floorMod2(floorDiv(y, 4)))
        return 16 * q0 + 4 * q1 + q2
    }

    /**
     * Normalized Bayer ordered dither threshold strictly in `(0f, 1f)`, matching AGSL.
     */
    fun bayerThreshold(x: Int, y: Int, dimension: Int): Float {
        val total = (dimension * dimension).toFloat()
        return (bayerIndex(x, y, dimension) + 0.5f) / total
    }

    /**
     * Discrete quantization level count driven by [intensity] (`2` for >= 0.75f, up to `8` at low intensity),
     * mirroring `quantizeLevels` in AGSL.
     */
    fun quantizeLevels(intensity: Float): Int {
        val clamped = intensity.coerceIn(0f, 1f)
        if (clamped >= 0.75f) return 2
        val norm = (clamped / 0.75f).coerceIn(0f, 1f)
        return (2f + floor((1f - norm) * 6f + 0.5f)).toInt()
    }

    /**
     * Ordered quantization of [tone] onto [levels] discrete steps using [threshold],
     * mirroring `quantizeOrdered` in AGSL.
     */
    fun quantizeTone(tone: Float, threshold: Float, levels: Int): Float {
        val top = max(1, levels - 1).toFloat()
        val pos = tone.coerceIn(0f, 1f) * top
        val base = floor(pos)
        val q = if (base >= top) top else if ((pos - base) > threshold) base + 1f else base
        return q / top
    }

    /**
     * Contrast and threshold luma curve mirroring `computeAdjustedLuma` in AGSL.
     */
    fun adjustLuma(luma: Float, contrast: Float, threshold: Float): Float =
        ((luma - threshold) * contrast + 0.5f).coerceIn(0f, 1f)

    /**
     * Halftone cell coverage mask in `[0f, 1f]` mirroring `computeHalftoneMask` in AGSL.
     *
     * @param localX normalized horizontal offset from cell center in `[-0.5f, 0.5f]`
     * @param localY normalized vertical offset from cell center in `[-0.5f, 0.5f]`
     */
    fun halftoneMask(
        localX: Float,
        localY: Float,
        adjustedLuma: Float,
        dotShape: HalftoneDotShape,
        cellSize: Float = InkUniformConfig.DEFAULT_DOT_SCALE,
    ): Float {
        val luma = adjustedLuma.coerceIn(0f, 1f)
        if (luma <= 0.0001f) return 0f
        if (luma >= 0.9999f) return 1f
        val safeCell = max(1f, cellSize)
        val dist = when (dotShape) {
            HalftoneDotShape.CIRCLE -> hypot(localX.toDouble(), localY.toDouble()).toFloat()
            HalftoneDotShape.DIAMOND -> abs(localX) + abs(localY)
        }
        val maxRadius = when (dotShape) {
            HalftoneDotShape.CIRCLE -> CIRCLE_MAX_RADIUS
            HalftoneDotShape.DIAMOND -> DIAMOND_MAX_RADIUS
        }
        val radius = sqrt(luma) * maxRadius
        val aa = min(0.08f, 0.75f / safeCell)
        return 1f - smoothstep(radius - aa, radius + aa, dist)
    }

    /**
     * Hybrid halftone dot radial tone before micro-Bayer quantization,
     * mirroring `computeHybridEdgeTone` in AGSL.
     */
    fun hybridEdgeTone(dotDistNorm: Float, tone: Float): Float {
        val t = tone.coerceIn(0f, 1f)
        val dotRadius = sqrt(t)
        val rawEdge = (0.5f + (dotRadius - dotDistNorm.coerceIn(0f, 1f)) / HYBRID_EDGE_WIDTH).coerceIn(0f, 1f)
        val highBlend = smoothstep(0.95f, 1f, t)
        val edgeWithHigh = rawEdge * (1f - highBlend) + highBlend
        return edgeWithHigh * smoothstep(0f, 0.05f, t)
    }

    /**
     * Top-Left Fill-In diagonal wave coverage in `[0f, 1f]` before threshold quantization.
     */
    fun diagonalRevealCoverage(uvX: Float, uvY: Float, progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0.001f) return 0f
        if (p >= 0.999f) return 1f
        val diag = ((uvX.coerceIn(0f, 1f) + uvY.coerceIn(0f, 1f)) * 0.5f).coerceIn(0f, 1f)
        return ((p * (1f + TOP_LEFT_BAND_WIDTH) - diag) / TOP_LEFT_BAND_WIDTH).coerceIn(0f, 1f)
    }

    /**
     * Whirlpool Reveal polar log-spiral mask coverage in `[0f, 1f]` before dither threshold quantization.
     * Applies zero geometric displacement to source pixels; settles to `1f` (mask fully gone) at `progress >= 0.999f`.
     */
    fun whirlpoolRevealCoverage(uvX: Float, uvY: Float, progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0.001f) return 0f
        if (p >= 0.999f) return 1f
        val cx = uvX.coerceIn(0f, 1f) - 0.5f
        val cy = uvY.coerceIn(0f, 1f) - 0.5f
        val r = hypot(cx.toDouble(), cy.toDouble()).toFloat()
        val dx = if (r > 0.0001f) cx / r else 1f
        val dy = if (r > 0.0001f) cy / r else 0f
        val cos3 = dx * (dx * dx - 3f * dy * dy)
        val sin3 = dy * (3f * dx * dx - dy * dy)
        val logR = ln(max(r, 0.004f).toDouble()).toFloat()
        val spin = (1f - p) * 6.2831853f
        val phase = logR * WHIRLPOOL_LOG_WINDING + spin
        val armWave = 0.5f + 0.5f * (cos3 * cos(phase.toDouble()).toFloat() + sin3 * sin(phase.toDouble()).toFloat())
        val radialTerm = (r / WHIRLPOOL_MAX_RADIUS).coerceIn(0f, 1f)
        val spiralField = armWave * 0.60f + radialTerm * 0.40f
        return ((p * (1f + WHIRLPOOL_BAND_WIDTH) - spiralField) / WHIRLPOOL_BAND_WIDTH).coerceIn(0f, 1f)
    }

    /**
     * Quantized Whirlpool mask in `{0f, 1f}` against [patternThreshold] (`0f` = masked to background, `1f` = revealed).
     */
    fun whirlpoolRevealMask(uvX: Float, uvY: Float, progress: Float, patternThreshold: Float): Float {
        val coverage = whirlpoolRevealCoverage(uvX, uvY, progress)
        return if (coverage >= patternThreshold) 1f else 0f
    }

    /**
     * Interleaved Gradient Noise (IGN) blue-noise-like threshold in `[0f, 1f)`,
     * mirroring `ignThreshold` in AGSL.
     */
    fun blueNoiseThreshold(x: Int, y: Int): Float {
        val inner = (x * 0.06711056f + y * 0.00583715f)
        val fracInner = inner - floor(inner)
        val outer = 52.9829189f * fracInner
        return (outer - floor(outer)).coerceIn(0f, 0.999999f)
    }

    /**
     * CRT scanline brightness modulation factor in `[0.10f, 1.0f]`,
     * mirroring `computeCrtScanlineFactor` in AGSL.
     */
    fun crtScanlineFactor(fragY: Float, scanPitch: Float): Float {
        val pitch = max(2f, scanPitch)
        val div = fragY / pitch
        val phase = div - floor(div)
        return 0.55f + 0.45f * cos(((phase - 0.5f) * 6.2831853f).toDouble()).toFloat()
    }

    /**
     * Scanline-modulated tone in `[0f, 1f]` for [InkShaderMode.SCANLINE_CRT].
     */
    fun crtScanlineTone(tone: Float, fragY: Float, scanPitch: Float): Float =
        (tone.coerceIn(0f, 1f) * crtScanlineFactor(fragY, scanPitch)).coerceIn(0f, 1f)

    /**
     * High-contrast liquid metallic Y2K chrome tone curve in `[0f, 1f]`,
     * mirroring `computeY2kChromeTone` in AGSL.
     */
    fun y2kChromeTone(tone: Float): Float {
        val t = tone.coerceIn(0f, 1f)
        val s = abs(sin((t * 7.8539816f).toDouble()).toFloat())
        val ridge = s * 0.6f + sqrt(max(s, 0.0001f)) * 0.4f
        return (ridge * 0.85f + t * 0.22f).coerceIn(0f, 1f)
    }

    /**
     * CRT Raster top-to-bottom beam sweep coverage in `[0f, 1f]` before threshold quantization.
     */
    fun crtRasterRevealCoverage(uvX: Float, uvY: Float, progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0.001f) return 0f
        if (p >= 0.999f) return 1f
        val x = uvX.coerceIn(0f, 1f)
        val y = uvY.coerceIn(0f, 1f)
        val rasterField = (y * 0.85f + abs(x - 0.5f) * 0.15f).coerceIn(0f, 1f)
        return ((p * (1f + CRT_RASTER_BAND_WIDTH) - rasterField) / CRT_RASTER_BAND_WIDTH).coerceIn(0f, 1f)
    }

    /**
     * Radial Dissolve center-outward coverage in `[0f, 1f]` before threshold quantization.
     */
    fun radialDissolveRevealCoverage(uvX: Float, uvY: Float, progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        if (p <= 0.001f) return 0f
        if (p >= 0.999f) return 1f
        val cx = uvX.coerceIn(0f, 1f) - 0.5f
        val cy = uvY.coerceIn(0f, 1f) - 0.5f
        val radialDist = (hypot(cx.toDouble(), cy.toDouble()).toFloat() / CIRCLE_MAX_RADIUS).coerceIn(0f, 1f)
        return ((p * (1f + RADIAL_DISSOLVE_BAND_WIDTH) - radialDist) / RADIAL_DISSOLVE_BAND_WIDTH).coerceIn(0f, 1f)
    }

    /**
     * Audio-reactive dot scale modulation mirroring `reactiveDotScale` in AGSL.
     * Returns [dotScale] unchanged when [audioEnergy] <= 0.001f.
     */
    fun applyAudioEnergyToDotScale(dotScale: Float, audioEnergy: Float): Float {
        val e = audioEnergy.coerceIn(0f, 1f)
        return if (e > 0.001f) dotScale * (1f + e * 0.25f) else dotScale
    }

    /**
     * Audio-reactive CRT scanline glow multiplier mirroring `scanGlow` in AGSL.
     * Returns `1f` unchanged when [audioEnergy] <= 0.001f.
     */
    fun crtScanlineGlowFactor(audioEnergy: Float): Float {
        val e = audioEnergy.coerceIn(0f, 1f)
        return if (e > 0.001f) 1f + e * 0.18f else 1f
    }

    /**
     * Converts packed ARGB integer color into normalized `(r, g, b)` floats in `0f..1f`.
     */
    fun argbRed(argb: Int): Float = ((argb ushr 16) and 0xFF) / 255f
    fun argbGreen(argb: Int): Float = ((argb ushr 8) and 0xFF) / 255f
    fun argbBlue(argb: Int): Float = (argb and 0xFF) / 255f

    private fun smoothstep(edge0: Float, edge1: Float, x: Float): Float {
        val denom = edge1 - edge0
        if (abs(denom) < 1e-6f) return if (x >= edge1) 1f else 0f
        val t = ((x - edge0) / denom).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
