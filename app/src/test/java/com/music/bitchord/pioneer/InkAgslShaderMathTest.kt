package com.music.bitchord.pioneer

import com.music.bitchord.pioneer.graphics.HalftoneDotShape
import com.music.bitchord.pioneer.graphics.InkAgslShaders
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InkAgslShaderMathTest {

    @Test
    fun `bayer 2x2 matches canonical ordered dither matrix`() {
        val expected = arrayOf(
            intArrayOf(0, 2),
            intArrayOf(3, 1),
        )
        for (y in 0 until 2) {
            for (x in 0 until 2) {
                assertEquals(
                    "Mismatch at ($x, $y)",
                    expected[y][x],
                    InkAgslShaders.bayerIndex(x, y, 2),
                )
                val threshold = InkAgslShaders.bayerThreshold(x, y, 2)
                assertEquals((expected[y][x] + 0.5f) / 4f, threshold, 1e-6f)
                assertTrue(threshold > 0f && threshold < 1f)
            }
        }
    }

    @Test
    fun `bayer 4x4 matches canonical 16-entry ordered dither matrix`() {
        val expected = arrayOf(
            intArrayOf(0, 8, 2, 10),
            intArrayOf(12, 4, 14, 6),
            intArrayOf(3, 11, 1, 9),
            intArrayOf(15, 7, 13, 5),
        )
        for (y in 0 until 4) {
            for (x in 0 until 4) {
                assertEquals(
                    "Mismatch at ($x, $y)",
                    expected[y][x],
                    InkAgslShaders.bayerIndex(x, y, 4),
                )
                val threshold = InkAgslShaders.bayerThreshold(x, y, 4)
                assertEquals((expected[y][x] + 0.5f) / 16f, threshold, 1e-6f)
                assertTrue(threshold > 0f && threshold < 1f)
            }
        }
    }

    @Test
    fun `bayer 8x8 covers all 64 unique ranks and matches canonical rows`() {
        val seen = mutableSetOf<Int>()
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val idx = InkAgslShaders.bayerIndex(x, y, 8)
                assertTrue("Index out of bounds at ($x, $y): $idx", idx in 0..63)
                seen += idx
                val threshold = InkAgslShaders.bayerThreshold(x, y, 8)
                assertTrue(threshold > 0f && threshold < 1f)
            }
        }
        assertEquals(64, seen.size)

        val expectedRow0 = intArrayOf(0, 32, 8, 40, 2, 34, 10, 42)
        val expectedRow1 = intArrayOf(48, 16, 56, 24, 50, 18, 58, 26)
        for (x in 0 until 8) {
            assertEquals(expectedRow0[x], InkAgslShaders.bayerIndex(x, 0, 8))
            assertEquals(expectedRow1[x], InkAgslShaders.bayerIndex(x, 1, 8))
        }
    }

    @Test
    fun `bayer wraps periodically across tile boundaries and negative coordinates`() {
        for (dim in listOf(2, 4, 8)) {
            for (y in 0 until dim) {
                for (x in 0 until dim) {
                    val base = InkAgslShaders.bayerIndex(x, y, dim)
                    assertEquals(base, InkAgslShaders.bayerIndex(x + dim, y + dim * 2, dim))
                    assertEquals(base, InkAgslShaders.bayerIndex(x - dim, y - dim, dim))
                }
            }
        }
    }

    @Test
    fun `halftone circle and diamond masks obey bounds and distinct corner geometry`() {
        for (shape in HalftoneDotShape.entries) {
            assertEquals(0f, InkAgslShaders.halftoneMask(0f, 0f, 0f, shape), 1e-6f)
            assertEquals(1f, InkAgslShaders.halftoneMask(0.5f, 0.5f, 1f, shape), 1e-6f)

            val centerMid = InkAgslShaders.halftoneMask(0f, 0f, 0.35f, shape, cellSize = 8f)
            val cornerMid = InkAgslShaders.halftoneMask(0.45f, 0.45f, 0.35f, shape, cellSize = 8f)
            assertTrue("Center should be lit before corner for $shape", centerMid > cornerMid)
            assertEquals(1f, centerMid, 1e-4f)
            assertEquals(0f, cornerMid, 1e-4f)
        }

        // At diagonal offset (0.32, 0.32): circle dist = 0.4525 (ratio 0.640 of 0.707),
        // diamond dist = 0.640 (ratio 0.640 of 1.0). Compare against axis offset (0.45, 0.0):
        // circle dist = 0.45 (ratio 0.636), diamond dist = 0.45 (ratio 0.45) -> diamond covers axis farther!
        val luma = 0.30f // sqrt(0.30) = 0.5477 -> circle radius 0.387, diamond radius 0.548
        val circleAxis = InkAgslShaders.halftoneMask(0.45f, 0f, luma, HalftoneDotShape.CIRCLE, cellSize = 16f)
        val diamondAxis = InkAgslShaders.halftoneMask(0.45f, 0f, luma, HalftoneDotShape.DIAMOND, cellSize = 16f)
        assertTrue(
            "Diamond tip along axis should remain lit where circle has already fallen off",
            diamondAxis > circleAxis,
        )
    }

    @Test
    fun `top-left diagonal reveal coverage obeys endpoints and diagonal monotonicity`() {
        assertEquals(0f, InkAgslShaders.diagonalRevealCoverage(0f, 0f, 0f), 1e-6f)
        assertEquals(0f, InkAgslShaders.diagonalRevealCoverage(1f, 1f, 0f), 1e-6f)
        assertEquals(1f, InkAgslShaders.diagonalRevealCoverage(0f, 0f, 1f), 1e-6f)
        assertEquals(1f, InkAgslShaders.diagonalRevealCoverage(1f, 1f, 1f), 1e-6f)

        val topLeft = InkAgslShaders.diagonalRevealCoverage(0f, 0f, 0.5f)
        val center = InkAgslShaders.diagonalRevealCoverage(0.5f, 0.5f, 0.5f)
        val bottomRight = InkAgslShaders.diagonalRevealCoverage(1f, 1f, 0.5f)
        assertEquals(1f, topLeft, 1e-6f)
        assertTrue("Center should be mid-wave at progress=0.5 ($center)", center in 0.01f..0.99f)
        assertEquals(0f, bottomRight, 1e-6f)
        assertTrue(topLeft > center && center > bottomRight)
    }

    @Test
    fun `whirlpool reveal is a non-displacing polar log-spiral mask that vanishes at completion`() {
        // Endpoints: completely masked at 0.0, completely revealed (no mask) at 1.0
        for (y in listOf(0.1f, 0.5f, 0.9f)) {
            for (x in listOf(0.1f, 0.5f, 0.9f)) {
                assertEquals(0f, InkAgslShaders.whirlpoolRevealCoverage(x, y, 0f), 1e-6f)
                assertEquals(1f, InkAgslShaders.whirlpoolRevealCoverage(x, y, 1f), 1e-6f)
                assertEquals(
                    1f,
                    InkAgslShaders.whirlpoolRevealMask(x, y, progress = 1f, patternThreshold = 0.99f),
                    0f,
                )
            }
        }

        // At intermediate progress, spiral arms vary across angle at a fixed radius (polar theta dependence)
        // and rotate/recede as progress advances.
        val angles = (0 until 12).map { i ->
            val a = i * (Math.PI * 2.0 / 12.0)
            val ux = (0.5 + 0.28 * kotlin.math.cos(a)).toFloat()
            val uy = (0.5 + 0.28 * kotlin.math.sin(a)).toFloat()
            InkAgslShaders.whirlpoolRevealCoverage(ux, uy, 0.45f)
        }
        assertTrue(
            "Spiral arms should modulate coverage around a ring at mid-progress",
            angles.max() - angles.min() > 0.15f,
        )

        // Quantized mask strictly snaps to binary 0 or 1 against the Bayer threshold.
        for (dim in listOf(2, 4, 8)) {
            val thresh = InkAgslShaders.bayerThreshold(1, 1, dim)
            val mask = InkAgslShaders.whirlpoolRevealMask(0.35f, 0.65f, progress = 0.45f, patternThreshold = thresh)
            assertTrue("Quantized whirlpool mask must be 0 or 1, got $mask", mask == 0f || mask == 1f)
        }
    }

    @Test
    fun `ordered quantization produces crisp discrete levels for 2x2, 4x4, and 8x8 even at low intensity`() {
        assertEquals(2, InkAgslShaders.quantizeLevels(1.0f))
        assertEquals(2, InkAgslShaders.quantizeLevels(0.85f))
        assertEquals(2, InkAgslShaders.quantizeLevels(0.75f))
        val lowLevels = InkAgslShaders.quantizeLevels(0.40f)
        assertTrue("Low intensity (40%) should use >2 discrete dither levels, got $lowLevels", lowLevels in 4..6)
        val veryLowLevels = InkAgslShaders.quantizeLevels(0.10f)
        assertTrue("Very low intensity should use up to 8 levels, got $veryLowLevels", veryLowLevels in 6..8)

        val step = 1f / (lowLevels - 1)
        for (dim in listOf(2, 4, 8)) {
            val uniqueValues = mutableSetOf<Float>()
            for (y in 0 until dim) {
                for (x in 0 until dim) {
                    val thresh = InkAgslShaders.bayerThreshold(x, y, dim)
                    val q = InkAgslShaders.quantizeTone(tone = 0.37f, threshold = thresh, levels = lowLevels)
                    val nearestStep = kotlin.math.round(q / step) * step
                    assertEquals(
                        "Quantized tone must snap strictly to discrete level grid ($dim x $dim)",
                        nearestStep,
                        q,
                        1e-5f,
                    )
                    uniqueValues += q
                }
            }
            assertEquals("Mid-tone should dither cleanly across two adjacent quantized levels", 2, uniqueValues.size)
            // Pure endpoints remain solid 0 or 1 without stray speckles.
            assertEquals(0f, InkAgslShaders.quantizeTone(0f, InkAgslShaders.bayerThreshold(0, 0, dim), lowLevels), 1e-6f)
            assertEquals(1f, InkAgslShaders.quantizeTone(1f, InkAgslShaders.bayerThreshold(dim - 1, dim - 1, dim), lowLevels), 1e-6f)
        }
    }

    @Test
    fun `hybrid edge tone forms crisp radial ramp for micro-Bayer quantization`() {
        assertEquals(0f, InkAgslShaders.hybridEdgeTone(dotDistNorm = 0f, tone = 0f), 1e-6f)
        assertEquals(1f, InkAgslShaders.hybridEdgeTone(dotDistNorm = 1f, tone = 1f), 1e-6f)
        val center = InkAgslShaders.hybridEdgeTone(dotDistNorm = 0f, tone = 0.45f)
        val edge = InkAgslShaders.hybridEdgeTone(dotDistNorm = 0.67f, tone = 0.45f)
        val corner = InkAgslShaders.hybridEdgeTone(dotDistNorm = 1f, tone = 0.45f)
        assertTrue("Center ($center) >= edge ($edge) >= corner ($corner)", center >= edge && edge >= corner)
        assertTrue("Dot edge should sit in partial tone range for Bayer stippling ($edge)", edge in 0.05f..0.95f)
    }

    @Test
    fun `adjustLuma preserves identity at neutral settings and clamps extremes`() {
        assertEquals(0.42f, InkAgslShaders.adjustLuma(0.42f, contrast = 1f, threshold = 0.5f), 1e-6f)
        assertEquals(0f, InkAgslShaders.adjustLuma(0.1f, contrast = 3f, threshold = 0.8f), 1e-6f)
        assertEquals(1f, InkAgslShaders.adjustLuma(0.9f, contrast = 3f, threshold = 0.2f), 1e-6f)
    }

    @Test
    fun `AGSL shader source declares all required uniforms, avoids Adreno hazards, and uses non-displacing mask`() {
        val src = InkAgslShaders.INK_FILTER_AND_REVEAL_AGSL
        val requiredDeclarations = listOf(
            "uniform shader content;",
            "uniform float2 uResolution;",
            "uniform float uMode;",
            "uniform float uBayerSize;",
            "uniform float uDotShape;",
            "uniform float uDotScale;",
            "uniform float uContrast;",
            "uniform float uThreshold;",
            "uniform float3 uColorPrimary;",
            "uniform float3 uColorBackground;",
            "uniform float uIntensity;",
            "uniform float uRevealStyle;",
            "uniform float uProgress;",
            "uniform float uPreserveSourceColor;",
            "uniform float uAudioEnergy;",
            "half4 main(float2",
        )
        for (decl in requiredDeclarations) {
            assertTrue("Missing required AGSL declaration: $decl", src.contains(decl))
        }

        // Verify ZERO bitwise operators (allow logical && and ||, forbid &, |, ^, <<, >>).
        val withoutLogicalOps = src.replace("&&", " ").replace("||", " ")
        assertFalse("AGSL source must not contain bitwise '&'", withoutLogicalOps.contains("&"))
        assertFalse("AGSL source must not contain bitwise '|'", withoutLogicalOps.contains("|"))
        assertFalse("AGSL source must not contain bitwise '^'", withoutLogicalOps.contains("^"))
        assertFalse("AGSL source must not contain bit-shift '<<'", withoutLogicalOps.contains("<<"))
        assertFalse("AGSL source must not contain bit-shift '>>'", withoutLogicalOps.contains(">>"))

        // Verify zero atan() singularity usage and zero whirlpool coordinate displacement.
        assertFalse("AGSL source should avoid atan() singularities", src.contains("atan("))
        assertFalse("Whirlpool must not warp sample coordinates", src.contains("warpedUv"))
        assertTrue("Shader must sample source at unwarped fragCoord", src.contains("content.eval(fragCoord)"))
        assertTrue("Reveal mask must force masked pixels to uColorBackground", src.contains("mix(uColorBackground, outRgb, revealMask)"))
        assertTrue(
            "Dynamic Art without explicit palette must bypass duotoneMix via uPreserveSourceColor",
            src.contains("uPreserveSourceColor >= 0.5 ? 0.0"),
        )
    }

    @Test
    fun `blue noise IGN threshold stays in unit interval and varies across neighbors`() {
        val values = mutableSetOf<Float>()
        for (y in 0 until 8) {
            for (x in 0 until 8) {
                val t = InkAgslShaders.blueNoiseThreshold(x, y)
                assertTrue("IGN threshold must be in [0, 1), got $t", t >= 0f && t < 1f)
                values += t
            }
        }
        assertTrue("Blue noise threshold must produce diverse spatial thresholds", values.size > 48)
    }

    @Test
    fun `CRT scanline factor and tone modulate periodically along Y`() {
        val peak = InkAgslShaders.crtScanlineFactor(fragY = 2f, scanPitch = 4f)
        val trough = InkAgslShaders.crtScanlineFactor(fragY = 0f, scanPitch = 4f)
        assertTrue("Scanline center ($peak) should exceed scanline gap ($trough)", peak > trough)
        assertEquals(peak, InkAgslShaders.crtScanlineFactor(fragY = 6f, scanPitch = 4f), 1e-5f)
        assertTrue(InkAgslShaders.crtScanlineTone(0.8f, 2f, 4f) in 0f..1f)
    }

    @Test
    fun `Y2K chrome tone produces bounded specular ridges`() {
        assertEquals(0f, InkAgslShaders.y2kChromeTone(0f), 0.02f)
        val mid = InkAgslShaders.y2kChromeTone(0.2f)
        val dip = InkAgslShaders.y2kChromeTone(0.4f)
        assertTrue("Chrome curve should stay bounded in [0, 1]", mid in 0f..1f && dip in 0f..1f)
        assertTrue("Chrome curve should oscillate into bright specular ridge", mid > dip)
    }

    @Test
    fun `CRT raster and radial dissolve reveals obey endpoints and spatial ordering`() {
        for (y in listOf(0.1f, 0.5f, 0.9f)) {
            for (x in listOf(0.1f, 0.5f, 0.9f)) {
                assertEquals(0f, InkAgslShaders.crtRasterRevealCoverage(x, y, 0f), 1e-6f)
                assertEquals(1f, InkAgslShaders.crtRasterRevealCoverage(x, y, 1f), 1e-6f)
                assertEquals(0f, InkAgslShaders.radialDissolveRevealCoverage(x, y, 0f), 1e-6f)
                assertEquals(1f, InkAgslShaders.radialDissolveRevealCoverage(x, y, 1f), 1e-6f)
            }
        }

        val rasterTop = InkAgslShaders.crtRasterRevealCoverage(0.5f, 0.1f, 0.5f)
        val rasterBottom = InkAgslShaders.crtRasterRevealCoverage(0.5f, 0.9f, 0.5f)
        assertTrue("CRT raster sweeps top ($rasterTop) before bottom ($rasterBottom)", rasterTop > rasterBottom)

        val radialCenter = InkAgslShaders.radialDissolveRevealCoverage(0.5f, 0.5f, 0.5f)
        val radialCorner = InkAgslShaders.radialDissolveRevealCoverage(0.95f, 0.95f, 0.5f)
        assertTrue("Radial dissolve reveals center ($radialCenter) before corner ($radialCorner)", radialCenter > radialCorner)
    }

    @Test
    fun `audio energy modulation is bit-exact identity at zero and bounded when active`() {
        assertEquals(4f, InkAgslShaders.applyAudioEnergyToDotScale(4f, 0f), 0f)
        assertEquals(4f, InkAgslShaders.applyAudioEnergyToDotScale(4f, 0.0005f), 0f)
        assertEquals(5f, InkAgslShaders.applyAudioEnergyToDotScale(4f, 1f), 1e-6f)

        assertEquals(1f, InkAgslShaders.crtScanlineGlowFactor(0f), 0f)
        assertEquals(1.18f, InkAgslShaders.crtScanlineGlowFactor(1f), 1e-6f)
    }
}
