package com.music.bitchord.pioneer

import com.music.bitchord.pioneer.graphics.InkRevealRegistry
import com.music.bitchord.pioneer.graphics.InkRevealStyle
import com.music.bitchord.pioneer.graphics.InkRevealTransition
import com.music.bitchord.pioneer.graphics.SimpleInkRevealTransition
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InkRevealRegistryTest {

    @After
    fun tearDown() {
        InkRevealRegistry.resetToBuiltIns()
    }

    @Test
    fun `built-in reveal transitions are pre-registered with exact shader code IDs`() {
        val all = InkRevealRegistry.all()
        assertEquals(5, all.size)

        val none = InkRevealRegistry.findByStyle(InkRevealStyle.NONE)
        val topLeft = InkRevealRegistry.findByStyle(InkRevealStyle.TOP_LEFT_FILL)
        val whirlpool = InkRevealRegistry.findByStyle(InkRevealStyle.WHIRLPOOL)
        val crtRaster = InkRevealRegistry.findByStyle(InkRevealStyle.CRT_RASTER)
        val radialDissolve = InkRevealRegistry.findByStyle(InkRevealStyle.RADIAL_DISSOLVE)

        assertNotNull(none)
        assertNotNull(topLeft)
        assertNotNull(whirlpool)
        assertNotNull(crtRaster)
        assertNotNull(radialDissolve)

        assertEquals(0f, none!!.shaderCodeId, 0f)
        assertEquals(1f, topLeft!!.shaderCodeId, 0f)
        assertEquals(2f, whirlpool!!.shaderCodeId, 0f)
        assertEquals(3f, crtRaster!!.shaderCodeId, 0f)
        assertEquals(4f, radialDissolve!!.shaderCodeId, 0f)

        assertEquals(none, InkRevealRegistry.findById("none"))
        assertEquals(topLeft, InkRevealRegistry.findById("top_left_fill"))
        assertEquals(whirlpool, InkRevealRegistry.findById("whirlpool"))
        assertEquals(crtRaster, InkRevealRegistry.findById("crt_raster"))
        assertEquals(radialDissolve, InkRevealRegistry.findById("radial_dissolve"))
        assertNull(InkRevealRegistry.findById("non_existent"))
    }

    @Test
    fun `custom reveal transition can be registered and replaced by id`() {
        val custom = SimpleInkRevealTransition(
            id = "radial_iris",
            style = InkRevealStyle.WHIRLPOOL,
            displayName = "Radial Iris",
            shaderCodeId = 5f,
        )
        InkRevealRegistry.register(custom)

        assertEquals(6, InkRevealRegistry.all().size)
        assertEquals(custom, InkRevealRegistry.findById("radial_iris"))
        assertEquals(5f, InkRevealRegistry.findById("radial_iris")!!.shaderCodeId, 0f)

        val updated = custom.copy(displayName = "Radial Iris v2", shaderCodeId = 6f)
        InkRevealRegistry.register(updated)

        assertEquals(6, InkRevealRegistry.all().size)
        assertEquals("Radial Iris v2", InkRevealRegistry.findById("radial_iris")!!.displayName)
        assertEquals(6f, InkRevealRegistry.findById("radial_iris")!!.shaderCodeId, 0f)
    }

    @Test
    fun `register rejects blank ids and non-finite or negative shader codes`() {
        val invalidBlank = object : InkRevealTransition {
            override val id = "   "
            override val style = InkRevealStyle.NONE
            override val displayName = "Invalid"
            override val shaderCodeId = 5f
        }
        val invalidNaN = SimpleInkRevealTransition("bad_nan", InkRevealStyle.NONE, "NaN", Float.NaN)
        val invalidNeg = SimpleInkRevealTransition("bad_neg", InkRevealStyle.NONE, "Neg", -1f)

        assertTrue(runCatching { InkRevealRegistry.register(invalidBlank) }.isFailure)
        assertTrue(runCatching { InkRevealRegistry.register(invalidNaN) }.isFailure)
        assertTrue(runCatching { InkRevealRegistry.register(invalidNeg) }.isFailure)
    }
}
