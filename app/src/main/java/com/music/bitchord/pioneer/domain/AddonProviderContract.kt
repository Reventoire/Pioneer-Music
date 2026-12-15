package com.music.bitchord.pioneer.domain

import com.music.bitchord.data.sources.StreamRequest

/**
 * Capabilities an addon provider may advertise via its manifest.
 */
enum class AddonCapability {
    SEARCH,
    STREAM,
    ARTIST_PROFILE,
    PLAYLIST,
}

/**
 * Normalized descriptor of an external addon provider.
 *
 * Phase 5 mapping from BitChord's existing addon stack:
 * - [com.music.bitchord.data.sources.addon.AddonManifest.id] -> [id]
 * - [com.music.bitchord.data.sources.addon.AddonManifest.displayName] -> [displayName]
 * - [com.music.bitchord.data.sources.addon.AddonManifest.version] -> [version]
 * - [com.music.bitchord.data.sources.addon.AddonManifest.resources] -> [capabilities]
 * - [com.music.bitchord.data.sources.addon.AddonManifest.downloadsAllowed] -> [supportsDownloads]
 */
data class AddonProviderDescriptor(
    val id: String,
    val displayName: String,
    val version: String = "",
    val capabilities: Set<AddonCapability> = setOf(AddonCapability.SEARCH, AddonCapability.STREAM),
    val supportsLossless: Boolean = true,
    val supportsDownloads: Boolean = true,
)

/**
 * Normalized search options passed across the [AddonProviderContract] boundary.
 */
data class AddonSearchFilters(
    val limit: Int = 25,
    val titleHint: String? = null,
    val artistHint: String? = null,
    val request: StreamRequest? = null,
    val preferLossless: Boolean = false,
)

/**
 * Normalized page of search hits returned by an addon provider.
 */
data class AddonSearchPage(
    val tracks: List<PioneerTrack>,
    val nextCursor: String? = null,
)

/**
 * Normalized artist profile returned by Phase 5 extended addon endpoints
 * (`GET /artist/{artistId}`).
 */
data class AddonArtistProfile(
    val id: String,
    val name: String,
    val bio: String? = null,
    val artworkUrl: String? = null,
    val monthlyListeners: String? = null,
    val topTracks: List<PioneerTrack> = emptyList(),
    val albums: List<TrackAlbum> = emptyList(),
)

/**
 * Normalized playlist payload returned by Phase 5 extended addon endpoints
 * (`GET /playlist/{playlistId}`).
 */
data class AddonPlaylist(
    val id: String,
    val title: String,
    val description: String? = null,
    val authorName: String? = null,
    val artworkUrl: String? = null,
    val tracks: List<PioneerTrack> = emptyList(),
    val nextCursor: String? = null,
)

/**
 * Plugin boundary contract preview for external audio catalogue addons (Phase 5).
 *
 * Isolates Pioneer-Music's domain layer from transport- and wire-specific
 * addon details (`AddonManifest`, `AddonTrack`, `AddonStream`, HTTP query params).
 *
 * ### Planned Phase 5 Mapping (`AddonSource` + `AddonClient`)
 * 1. [descriptor] is derived from `SourceConfig` + `AddonClient.manifest()` (`/manifest.json`).
 * 2. [search] delegates to `AddonClient.search(query, tier, title, artist)` (`/search`) and maps
 *    each `AddonTrack` into a [PioneerTrack] with [TrackOrigin.Addon].
 * 3. [resolveStream] delegates to `AddonClient.stream(trackId, tier, stereoOnly)` (`/stream/{id}`),
 *    preserving codec/rate validation, `StreamContainer.declare(...)`, and `streamURL` row fallback,
 *    and maps the result to [ResolvedStream].
 * 4. [getArtistProfile] and [getPlaylist] map to optional Phase 5 `/artist/{id}` and
 *    `/playlist/{id}` endpoints when declared in `AddonManifest.resources`, defaulting to an
 *    explicit [UnsupportedOperationException] failure for v1 search+stream addons.
 */
interface AddonProviderContract {

    val descriptor: AddonProviderDescriptor

    suspend fun search(
        query: String,
        filters: AddonSearchFilters = AddonSearchFilters(),
    ): Result<AddonSearchPage>

    suspend fun resolveStream(
        trackId: String,
        request: StreamRequest = StreamRequest.Lossless,
        stereoOnly: Boolean = false,
    ): Result<ResolvedStream>

    suspend fun getArtistProfile(artistId: String): Result<AddonArtistProfile> =
        Result.failure(
            UnsupportedOperationException("${descriptor.displayName} does not support artist profiles"),
        )

    suspend fun getPlaylist(
        playlistId: String,
        cursor: String? = null,
    ): Result<AddonPlaylist> =
        Result.failure(
            UnsupportedOperationException("${descriptor.displayName} does not support playlists"),
        )
}
