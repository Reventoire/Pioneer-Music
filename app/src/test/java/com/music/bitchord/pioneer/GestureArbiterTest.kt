package com.music.bitchord.pioneer

import com.music.bitchord.pioneer.gesture.AXIS_LOCK_BIAS
import com.music.bitchord.pioneer.gesture.DEFAULT_TOUCH_SLOP_DP
import com.music.bitchord.pioneer.gesture.GestureAxis
import com.music.bitchord.pioneer.gesture.classifyGestureAxis
import com.music.bitchord.pioneer.gesture.computeSystemGestureHorizontalInsetsPx
import com.music.bitchord.pioneer.gesture.isInSystemGestureEdgeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureArbiterTest {

    @Test
    fun `constants match Phase 3 blueprint specification`() {
        assertEquals(1.5f, AXIS_LOCK_BIAS, 0.0001f)
        assertEquals(7f, DEFAULT_TOUCH_SLOP_DP, 0.0001f)
    }

    @Test
    fun `classifyGestureAxis stays UNDECIDED below touch slop`() {
        val slop = 21f
        assertEquals(GestureAxis.UNDECIDED, classifyGestureAxis(0f, 0f, slop))
        assertEquals(GestureAxis.UNDECIDED, classifyGestureAxis(20.9f, 0f, slop))
        assertEquals(GestureAxis.UNDECIDED, classifyGestureAxis(0f, -20.9f, slop))
        // hypot(14, 14) = 19.79 < 21
        assertEquals(GestureAxis.UNDECIDED, classifyGestureAxis(14f, 14f, slop))
        // Non-finite deltas never lock
        assertEquals(GestureAxis.UNDECIDED, classifyGestureAxis(Float.NaN, 30f, slop))
        assertEquals(GestureAxis.UNDECIDED, classifyGestureAxis(30f, Float.POSITIVE_INFINITY, slop))
    }

    @Test
    fun `classifyGestureAxis locks HORIZONTAL or VERTICAL cleanly under 1_5x bias`() {
        val slop = 20f
        // |dx| = 24 > |dy| * 1.5 (15) -> HORIZONTAL
        assertEquals(GestureAxis.HORIZONTAL, classifyGestureAxis(24f, 10f, slop))
        assertEquals(GestureAxis.HORIZONTAL, classifyGestureAxis(-24f, -10f, slop))

        // |dy| = 24 > |dx| * 1.5 (15) -> VERTICAL
        assertEquals(GestureAxis.VERTICAL, classifyGestureAxis(10f, 24f, slop))
        assertEquals(GestureAxis.VERTICAL, classifyGestureAxis(-10f, -24f, slop))
    }

    @Test
    fun `classifyGestureAxis holds ambiguous diagonal up to 1_5x slop then picks dominant`() {
        val slop = 20f
        // hypot(18, 16) = 24.08 >= 20, < 30 (1.5 * 20), and 18 <= 16 * 1.5 -> UNDECIDED
        assertEquals(GestureAxis.UNDECIDED, classifyGestureAxis(18f, 16f, slop))
        // hypot(16, 18) = 24.08 >= 20, < 30 -> UNDECIDED
        assertEquals(GestureAxis.UNDECIDED, classifyGestureAxis(16f, 18f, slop))

        // Once distance >= 1.5 * slop (30f), resolves to dominant axis
        // hypot(24, 20) = 31.24 >= 30 -> HORIZONTAL
        assertEquals(GestureAxis.HORIZONTAL, classifyGestureAxis(24f, 20f, slop))
        // hypot(20, 24) = 31.24 >= 30 -> VERTICAL
        assertEquals(GestureAxis.VERTICAL, classifyGestureAxis(20f, 24f, slop))
        // Exact 45 deg past 1.5 * slop -> HORIZONTAL cleanly (never stuck UNDECIDED)
        assertEquals(GestureAxis.HORIZONTAL, classifyGestureAxis(22f, 22f, slop))
    }

    @Test
    fun `isInSystemGestureEdgeZone detects left and right edges and clamps invalid bounds`() {
        val width = 1080f
        val left = 84f
        val right = 84f

        // Left edge zone: [0, 84)
        assertTrue(isInSystemGestureEdgeZone(0f, width, left, right))
        assertTrue(isInSystemGestureEdgeZone(83.9f, width, left, right))
        assertFalse(isInSystemGestureEdgeZone(84f, width, left, right))

        // Center safe zone
        assertFalse(isInSystemGestureEdgeZone(540f, width, left, right))

        // Right edge zone: (996, 1080]
        assertFalse(isInSystemGestureEdgeZone(996f, width, left, right))
        assertTrue(isInSystemGestureEdgeZone(996.1f, width, left, right))
        assertTrue(isInSystemGestureEdgeZone(1080f, width, left, right))

        // Zero or negative viewport width returns false safely
        assertFalse(isInSystemGestureEdgeZone(10f, 0f, left, right))
        assertFalse(isInSystemGestureEdgeZone(10f, -100f, left, right))

        // Negative insets clamp to 0
        assertFalse(isInSystemGestureEdgeZone(0f, width, -24f, -24f))
        assertFalse(isInSystemGestureEdgeZone(width, width, -24f, -24f))

        // Asymmetric / RTL insets (e.g. wider right edge inset)
        assertFalse(isInSystemGestureEdgeZone(30f, width, 24f, 120f))
        assertTrue(isInSystemGestureEdgeZone(965f, width, 24f, 120f))

        // Oversized insets clamp to viewport width safely
        assertTrue(isInSystemGestureEdgeZone(500f, 600f, 900f, 900f))
    }

    @Test
    fun `computeSystemGestureHorizontalInsetsPx adds buffer only to active edge insets`() {
        // 3-button nav: 0 insets stay 0 even with buffer
        assertEquals(0 to 0, computeSystemGestureHorizontalInsetsPx(0, 0, 12))

        // Gesture nav: both edges get buffer
        assertEquals(84 to 84, computeSystemGestureHorizontalInsetsPx(72, 72, 12))

        // Asymmetric / RTL cutout + gesture inset
        assertEquals(108 to 84, computeSystemGestureHorizontalInsetsPx(96, 72, 12))

        // Negative buffer clamps to 0
        assertEquals(72 to 72, computeSystemGestureHorizontalInsetsPx(72, 72, -10))
    }
}
