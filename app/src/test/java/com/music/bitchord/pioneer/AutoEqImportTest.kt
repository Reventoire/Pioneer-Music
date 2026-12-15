package com.music.bitchord.pioneer

import com.music.bitchord.playback.EqLayout
import com.music.bitchord.pioneer.context.ContextProfile
import com.music.bitchord.pioneer.context.ContextProfileStore
import com.music.bitchord.pioneer.context.EndpointType
import com.music.bitchord.pioneer.dsp.AutoEqProfiles
import com.music.bitchord.pioneer.dsp.AutoEqSourceKind
import com.music.bitchord.pioneer.dsp.AutoEqTargetProfile
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AutoEqImportTest {

    @Before
    fun setUp() {
        AutoEqProfiles.clearCustomProfilesForTest()
        ContextProfileStore.clearForTest()
    }

    @After
    fun tearDown() {
        AutoEqProfiles.clearCustomProfilesForTest()
        ContextProfileStore.clearForTest()
    }

    @Test
    fun parseGraphicEqProjectsOntoSevenBands() {
        val raw = """
            GraphicEQ: 25 6.0; 60 4.0; 150 2.0; 400 0.0; 1000 -2.0; 2500 1.5; 6000 3.0; 14000 -1.5; 20000 -3.0
        """.trimIndent()

        val parsed = AutoEqProfiles.parseAutoEqTxt(raw, fallbackName = "Test Graphic")
        assertNotNull(parsed)
        parsed!!
        assertEquals(AutoEqSourceKind.GRAPHIC_EQ, parsed.sourceKind)
        assertEquals("Test Graphic", parsed.name)
        assertEquals(EqLayout.MANUAL_COUNT, parsed.bandsDb.size)
        assertEquals(4.0f, parsed.bandsDb[0], 0.1f)
        assertEquals(2.0f, parsed.bandsDb[1], 0.1f)
        assertEquals(0.0f, parsed.bandsDb[2], 0.1f)
        assertEquals(-2.0f, parsed.bandsDb[3], 0.1f)
        assertEquals(1.5f, parsed.bandsDb[4], 0.1f)
        assertEquals(3.0f, parsed.bandsDb[5], 0.1f)
        assertEquals(-1.5f, parsed.bandsDb[6], 0.1f)
    }

    @Test
    fun parseParametricEqEvaluatesPkLscHscAndSkipsOffFilters() {
        val raw = """
            Preamp: -4.5 dB
            Filter 1: ON LSC Fc 100 Hz Gain 5.0 dB Q 0.70
            Filter 2: ON PK Fc 1000 Hz Gain -4.0 dB Q 1.20
            Filter 3: ON HSC Fc 6000 Hz Gain 3.0 dB Q 0.70
            Filter 4: OFF PK Fc 2500 Hz Gain 10.0 dB Q 1.00
        """.trimIndent()

        val parsed = AutoEqProfiles.parseAutoEqTxt(raw, fallbackName = "HD 650")
        assertNotNull(parsed)
        parsed!!
        assertEquals(AutoEqSourceKind.PARAMETRIC_EQ, parsed.sourceKind)
        assertEquals(-4.5f, parsed.preampDb, 0.01f)
        assertEquals(EqLayout.MANUAL_COUNT, parsed.bandsDb.size)
        // Low shelf lifts 60 Hz positively
        assertTrue("Expected positive 60 Hz gain, got ${parsed.bandsDb[0]}", parsed.bandsDb[0] > 2.0f)
        // Peaking cut at 1000 Hz pulls 1000 Hz negative
        assertTrue("Expected negative 1000 Hz gain, got ${parsed.bandsDb[3]}", parsed.bandsDb[3] < -2.0f)
        // High shelf lifts 14000 Hz positively
        assertTrue("Expected positive 14000 Hz gain, got ${parsed.bandsDb[6]}", parsed.bandsDb[6] > 1.5f)
        // OFF filter at 2500 Hz must not inject +10 dB
        assertTrue("Expected OFF filter ignored at 2500 Hz, got ${parsed.bandsDb[4]}", parsed.bandsDb[4] < 2.0f)
    }

    @Test
    fun parseClampsToManualRangeDb() {
        val raw = "GraphicEQ: 60 25.0; 150 -25.0; 400 0.0; 1000 18.5; 2500 -18.5; 6000 0.0; 14000 12.0"
        val parsed = AutoEqProfiles.parseAutoEqTxt(raw)
        assertNotNull(parsed)
        parsed!!
        assertEquals(EqLayout.MANUAL_RANGE_DB, parsed.bandsDb[0], 0.01f)
        assertEquals(-EqLayout.MANUAL_RANGE_DB, parsed.bandsDb[1], 0.01f)
        assertEquals(EqLayout.MANUAL_RANGE_DB, parsed.bandsDb[3], 0.01f)
        assertEquals(-EqLayout.MANUAL_RANGE_DB, parsed.bandsDb[4], 0.01f)
    }

    @Test
    fun parseInvalidOrBlankReturnsNull() {
        assertNull(AutoEqProfiles.parseAutoEqTxt(""))
        assertNull(AutoEqProfiles.parseAutoEqTxt("   \n# comment only"))
        assertNull(AutoEqProfiles.parseAutoEqTxt("Filter 1: OFF PK Fc 1000 Hz Gain 3.0 dB Q 1.0"))
        assertNull(AutoEqProfiles.parseAutoEqTxt("GraphicEQ: not_a_number abc"))
    }

    @Test
    fun customProfilePersistenceRoundTrips() {
        val saved = AutoEqProfiles.saveCustomProfile(
            name = "Custom IEM",
            bandsDb = listOf(4.0f, 1.5f, -1.0f, 0.5f, 2.5f, 1.0f, -0.5f),
            id = "custom-iem-1",
        )
        assertEquals(1, AutoEqProfiles.customProfiles.value.size)

        val encoded = AutoEqProfiles.encodeCustomProfiles(AutoEqProfiles.customProfiles.value)
        val decoded = AutoEqProfiles.decodeCustomProfiles(encoded)
        assertEquals(listOf(saved), decoded)

        AutoEqProfiles.deleteCustomProfile("custom-iem-1")
        assertTrue(AutoEqProfiles.customProfiles.value.isEmpty())
    }

    @Test
    fun contextProfileAutoEqProfileIdRoundTrips() {
        val profile = ContextProfile(
            id = "ctx-dac-1",
            name = "FiiO USB DAC",
            endpointType = EndpointType.USB_DAC,
            deviceName = "FiiO KA17",
            autoEqProfileId = AutoEqTargetProfile.HARMAN_OVER_EAR.id,
        )

        val encoded = ContextProfileStore.encodeProfiles(listOf(profile))
        val decoded = ContextProfileStore.decodeProfiles(encoded)
        assertEquals(1, decoded.size)
        assertEquals(AutoEqTargetProfile.HARMAN_OVER_EAR.id, decoded[0].autoEqProfileId)
        assertEquals("FiiO USB DAC", decoded[0].name)
    }
}
