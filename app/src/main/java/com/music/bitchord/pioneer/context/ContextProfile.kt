package com.music.bitchord.pioneer.context

import java.util.UUID

/**
 * Classification of an audio output endpoint that can trigger a [ContextProfile].
 */
enum class EndpointType {
    BLUETOOTH,
    USB_DAC,
    WIRED,
}

/**
 * Represents a currently connected or detected audio output device.
 */
data class AudioEndpoint(
    val id: String,
    val name: String,
    val macAddress: String? = null,
    val type: EndpointType,
)

/**
 * User-configured playback and audio profile bound to an audio endpoint (by MAC address,
 * device product name, or generic [EndpointType] fallback).
 */
data class ContextProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val endpointType: EndpointType,
    val macAddress: String? = null,
    val deviceName: String = "",
    val targetBrowseId: String? = null,
    val targetTitle: String = "",
    val targetSubtitle: String = "",
    val targetThumbnailUrl: String? = null,
    val crossfadeSeconds: Int? = null,
    val eqPresetName: String? = null,
    val autoResume: Boolean = false,
    val enabled: Boolean = true,
    val autoEqProfileId: String? = null,
)
