package com.music.bitchord.pioneer

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import com.music.bitchord.pioneer.context.AudioEndpoint
import com.music.bitchord.pioneer.context.ContextProfile
import com.music.bitchord.pioneer.context.ContextProfileMatcher
import com.music.bitchord.pioneer.context.ContextProfileMatcher.MatchReason
import com.music.bitchord.pioneer.context.ContextProfileStore
import com.music.bitchord.pioneer.context.EndpointType
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.lang.reflect.Proxy

class ContextProfileTest {

    @Before
    fun setUp() {
        ContextProfileStore.clearForTest()
    }

    @After
    fun tearDown() {
        ContextProfileStore.clearForTest()
    }

    // ---- ContextProfileStore serialization & CRUD ----

    @Test
    fun `encodeProfiles and decodeProfiles round-trip all fields including nulls`() {
        val fullProfile = ContextProfile(
            id = "p-bt-1",
            name = "Commute Headphones",
            endpointType = EndpointType.BLUETOOTH,
            macAddress = "AA:BB:CC:DD:EE:FF",
            deviceName = "Sony WH-1000XM5",
            targetBrowseId = "VLPL123",
            targetTitle = "Focus Mix",
            targetSubtitle = "Updated daily",
            targetThumbnailUrl = "https://example.com/art.jpg",
            crossfadeSeconds = 6,
            eqPresetName = "Warm Bass",
            autoResume = true,
            enabled = true,
        )
        val minimalProfile = ContextProfile(
            id = "p-wired-1",
            name = "Desk Wired",
            endpointType = EndpointType.WIRED,
            macAddress = null,
            deviceName = "",
            targetBrowseId = null,
            targetTitle = "",
            targetSubtitle = "",
            targetThumbnailUrl = null,
            crossfadeSeconds = null,
            eqPresetName = null,
            autoResume = false,
            enabled = false,
        )

        val json = ContextProfileStore.encodeProfiles(listOf(fullProfile, minimalProfile))
        val decoded = ContextProfileStore.decodeProfiles(json)

        assertEquals(2, decoded.size)
        assertEquals(fullProfile, decoded[0])
        assertEquals(minimalProfile, decoded[1])
    }

    @Test
    fun `decodeProfiles returns empty list for blank or malformed json`() {
        assertTrue(ContextProfileStore.decodeProfiles(null).isEmpty())
        assertTrue(ContextProfileStore.decodeProfiles("").isEmpty())
        assertTrue(ContextProfileStore.decodeProfiles("not-json").isEmpty())
    }

    @Test
    fun `store upsert delete and init persist and restore across SharedPreferences`() {
        val backingMap = mutableMapOf<String, Any?>()
        val fakeContext = createFakeContext(backingMap)

        ContextProfileStore.init(fakeContext)
        assertTrue(ContextProfileStore.profiles.value.isEmpty())

        val first = ContextProfile(
            id = "p1",
            name = "Car BT",
            endpointType = EndpointType.BLUETOOTH,
            macAddress = "11:22:33:44:55:66",
            deviceName = "Mazda Connect",
            targetBrowseId = "RDCLAK5uy_test",
            targetTitle = "Drive Mix",
            targetSubtitle = "Playlist",
            crossfadeSeconds = 4,
            eqPresetName = "Car",
            autoResume = true,
            enabled = true,
        )
        val second = ContextProfile(
            id = "p2",
            name = "DAC",
            endpointType = EndpointType.USB_DAC,
            deviceName = "FiiO KA3",
            enabled = true,
        )

        ContextProfileStore.upsert(first)
        ContextProfileStore.upsert(second)
        assertEquals(listOf(first, second), ContextProfileStore.profiles.value)

        // Update existing profile in place.
        val updatedFirst = first.copy(crossfadeSeconds = 8, name = "Car Bluetooth")
        ContextProfileStore.upsert(updatedFirst)
        assertEquals(listOf(updatedFirst, second), ContextProfileStore.profiles.value)

        // Simulate process restart with same SharedPreferences backing map.
        ContextProfileStore.clearForTest()
        assertTrue(ContextProfileStore.profiles.value.isEmpty())
        ContextProfileStore.init(fakeContext)
        assertEquals(listOf(updatedFirst, second), ContextProfileStore.profiles.value)

        // Delete one profile and verify persistence.
        ContextProfileStore.delete("p1")
        assertEquals(listOf(second), ContextProfileStore.profiles.value)

        ContextProfileStore.clearForTest()
        ContextProfileStore.init(fakeContext)
        assertEquals(listOf(second), ContextProfileStore.profiles.value)
    }

    // ---- ContextProfileMatcher priority ----

    @Test
    fun `matcher prioritizes exact MAC over device name and endpoint type fallback`() {
        val typeFallback = ContextProfile(
            id = "type-bt",
            name = "Any Bluetooth",
            endpointType = EndpointType.BLUETOOTH,
            macAddress = null,
            deviceName = "",
        )
        val nameMatch = ContextProfile(
            id = "name-xm5",
            name = "XM5 by Name",
            endpointType = EndpointType.BLUETOOTH,
            macAddress = null,
            deviceName = "wh-1000xm5",
        )
        val macMatch = ContextProfile(
            id = "mac-xm5",
            name = "XM5 by MAC",
            endpointType = EndpointType.BLUETOOTH,
            macAddress = "AA:BB:CC:DD:EE:FF",
            deviceName = "Other Name",
        )

        val endpoint = AudioEndpoint(
            id = "ep-1",
            name = "WH-1000XM5",
            macAddress = "aa:bb:cc:dd:ee:ff",
            type = EndpointType.BLUETOOTH,
        )

        val result1 = ContextProfileMatcher.matchWithReason(
            endpoint,
            listOf(typeFallback, nameMatch, macMatch),
        )
        assertEquals("mac-xm5", result1?.profile?.id)
        assertEquals(MatchReason.MAC_ADDRESS, result1?.reason)

        // Without MAC match, falls back to case-insensitive device name match.
        val result2 = ContextProfileMatcher.matchWithReason(
            endpoint,
            listOf(typeFallback, nameMatch),
        )
        assertEquals("name-xm5", result2?.profile?.id)
        assertEquals(MatchReason.DEVICE_NAME, result2?.reason)

        // Without MAC or name match, falls back to generic endpoint type profile.
        val result3 = ContextProfileMatcher.matchWithReason(
            endpoint,
            listOf(typeFallback),
        )
        assertEquals("type-bt", result3?.profile?.id)
        assertEquals(MatchReason.ENDPOINT_TYPE, result3?.reason)
    }

    @Test
    fun `matcher ignores disabled profiles and non-generic profiles during type fallback`() {
        val disabledMac = ContextProfile(
            id = "disabled-mac",
            name = "Disabled",
            endpointType = EndpointType.BLUETOOTH,
            macAddress = "AA:BB:CC:DD:EE:FF",
            deviceName = "WH-1000XM5",
            enabled = false,
        )
        val otherDeviceSpecific = ContextProfile(
            id = "other-bt",
            name = "AirPods",
            endpointType = EndpointType.BLUETOOTH,
            macAddress = null,
            deviceName = "AirPods Pro",
            enabled = true,
        )
        val usbFallback = ContextProfile(
            id = "usb-fallback",
            name = "USB Fallback",
            endpointType = EndpointType.USB_DAC,
            macAddress = null,
            deviceName = "",
            enabled = true,
        )

        val endpoint = AudioEndpoint(
            id = "ep-1",
            name = "WH-1000XM5",
            macAddress = "AA:BB:CC:DD:EE:FF",
            type = EndpointType.BLUETOOTH,
        )

        assertNull(
            ContextProfileMatcher.match(
                endpoint,
                listOf(disabledMac, otherDeviceSpecific, usbFallback),
            ),
        )
    }

    @Test
    fun `matcher matches USB DAC and WIRED endpoints by name and type`() {
        val usbFallback = ContextProfile(
            id = "usb-generic",
            name = "Generic USB DAC",
            endpointType = EndpointType.USB_DAC,
        )
        val usbSpecific = ContextProfile(
            id = "usb-fiio",
            name = "FiiO KA3",
            endpointType = EndpointType.USB_DAC,
            deviceName = "FiiO KA3",
        )
        val wiredFallback = ContextProfile(
            id = "wired-generic",
            name = "Wired Headphones",
            endpointType = EndpointType.WIRED,
        )

        val fiioEndpoint = AudioEndpoint(
            id = "usb-1",
            name = "fiio ka3",
            type = EndpointType.USB_DAC,
        )
        val genericUsbEndpoint = AudioEndpoint(
            id = "usb-2",
            name = "Apple USB-C Dongle",
            type = EndpointType.USB_DAC,
        )
        val wiredEndpoint = AudioEndpoint(
            id = "wired-1",
            name = "Wired Headset",
            type = EndpointType.WIRED,
        )

        assertEquals(
            "usb-fiio",
            ContextProfileMatcher.match(fiioEndpoint, listOf(usbFallback, usbSpecific, wiredFallback))?.id,
        )
        assertEquals(
            "usb-generic",
            ContextProfileMatcher.match(genericUsbEndpoint, listOf(usbFallback, usbSpecific, wiredFallback))?.id,
        )
        assertEquals(
            "wired-generic",
            ContextProfileMatcher.match(wiredEndpoint, listOf(usbFallback, usbSpecific, wiredFallback))?.id,
        )
    }

    // ---- In-memory SharedPreferences + Context stub ----

    private fun createFakeContext(backingMap: MutableMap<String, Any?>): Context {
        val editor = Proxy.newProxyInstance(
            SharedPreferences.Editor::class.java.classLoader,
            arrayOf(SharedPreferences.Editor::class.java),
        ) { proxy, method, args ->
            when (method.name) {
                "putString" -> {
                    backingMap[args[0] as String] = args[1] as? String
                    proxy
                }
                "remove" -> {
                    backingMap.remove(args[0] as String)
                    proxy
                }
                "clear" -> {
                    backingMap.clear()
                    proxy
                }
                "commit" -> true
                "apply" -> Unit
                else -> proxy
            }
        } as SharedPreferences.Editor

        val prefs = Proxy.newProxyInstance(
            SharedPreferences::class.java.classLoader,
            arrayOf(SharedPreferences::class.java),
        ) { _, method, args ->
            when (method.name) {
                "getString" -> (backingMap[args[0] as String] as? String) ?: (args[1] as? String)
                "edit" -> editor
                "contains" -> backingMap.containsKey(args[0] as String)
                else -> null
            }
        } as SharedPreferences

        return object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
        }
    }
}
