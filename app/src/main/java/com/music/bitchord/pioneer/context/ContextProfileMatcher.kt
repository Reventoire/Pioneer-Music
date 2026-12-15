package com.music.bitchord.pioneer.context

/**
 * Pure matching logic that resolves the best enabled [ContextProfile] for a connected [AudioEndpoint].
 *
 * Priority order:
 * 1. Exact MAC address match (case-insensitive, trimmed).
 * 2. Case-insensitive device product name match (trimmed).
 * 3. Endpoint type fallback for generic profiles configured without a MAC address or device name.
 */
object ContextProfileMatcher {

    /** Describes which matching tier selected a [ContextProfile]. */
    enum class MatchReason {
        MAC_ADDRESS,
        DEVICE_NAME,
        ENDPOINT_TYPE,
    }

    /** Result of matching an [AudioEndpoint] against configured [ContextProfile]s. */
    data class MatchResult(
        val profile: ContextProfile,
        val reason: MatchReason,
    )

    /**
     * Returns the highest-priority enabled [ContextProfile] matching [endpoint], or `null` if none match.
     */
    fun match(
        endpoint: AudioEndpoint?,
        profiles: List<ContextProfile>,
    ): ContextProfile? = matchWithReason(endpoint, profiles)?.profile

    /**
     * Returns the highest-priority enabled [ContextProfile] matching [endpoint] along with its
     * [MatchReason], or `null` if no enabled profile matches.
     */
    fun matchWithReason(
        endpoint: AudioEndpoint?,
        profiles: List<ContextProfile>,
    ): MatchResult? {
        if (endpoint == null) return null
        val enabledProfiles = profiles.filter { it.enabled }
        if (enabledProfiles.isEmpty()) return null

        // 1. Exact MAC address match (highest priority).
        val endpointMac = endpoint.macAddress?.trim()?.takeIf { it.isNotEmpty() }
        if (endpointMac != null) {
            val macMatches = enabledProfiles.filter { profile ->
                val profileMac = profile.macAddress?.trim()?.takeIf { it.isNotEmpty() }
                profileMac != null && profileMac.equals(endpointMac, ignoreCase = true)
            }
            if (macMatches.isNotEmpty()) {
                val chosen = macMatches.firstOrNull { it.endpointType == endpoint.type }
                    ?: macMatches.first()
                return MatchResult(chosen, MatchReason.MAC_ADDRESS)
            }
        }

        // 2. Case-insensitive device product name match.
        val endpointName = endpoint.name.trim()
        if (endpointName.isNotEmpty()) {
            val nameMatches = enabledProfiles.filter { profile ->
                val profileName = profile.deviceName.trim()
                profileName.isNotEmpty() && profileName.equals(endpointName, ignoreCase = true)
            }
            if (nameMatches.isNotEmpty()) {
                val chosen = nameMatches.firstOrNull { it.endpointType == endpoint.type }
                    ?: nameMatches.first()
                return MatchResult(chosen, MatchReason.DEVICE_NAME)
            }
        }

        // 3. Endpoint type fallback (only profiles with no specific MAC or device name configured).
        val typeFallback = enabledProfiles.firstOrNull { profile ->
            profile.endpointType == endpoint.type &&
                profile.macAddress.isNullOrBlank() &&
                profile.deviceName.isBlank()
        }
        if (typeFallback != null) {
            return MatchResult(typeFallback, MatchReason.ENDPOINT_TYPE)
        }

        return null
    }
}
