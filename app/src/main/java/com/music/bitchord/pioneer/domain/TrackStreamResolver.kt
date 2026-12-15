package com.music.bitchord.pioneer.domain

import com.music.bitchord.data.sources.StreamRequest

/**
 * Unified, source-agnostic stream resolution facade.
 *
 * Designed as pure Kotlin with zero Android UI dependencies so the contract can
 * be promoted cleanly into `:shared` once stable.
 */
interface TrackStreamResolver {

    /**
     * Resolves [track] into a playable [ResolvedStream] following [policy]'s
     * provider priority, lossless upgrade rules, and failover behavior.
     */
    suspend fun resolve(
        track: PioneerTrack,
        request: StreamRequest = StreamRequest.Best,
        policy: StreamResolutionPolicy = StreamResolutionPolicy.Default,
    ): Result<ResolvedStream>

    /**
     * Resolves a playback URI (`bitchord://watch?v=...`, `bitchord://source?...`,
     * or direct/local URI) into a playable [ResolvedStream].
     *
     * Accepts raw [uri] and optional [cacheKey] strings so the contract stays
     * pure Kotlin and testable on the JVM without Android `Uri` framework stubs.
     */
    suspend fun resolveUri(
        uri: String,
        cacheKey: String? = null,
        policy: StreamResolutionPolicy = StreamResolutionPolicy.Default,
    ): Result<ResolvedStream>

    /**
     * Pre-warms up to [maxBytesPerTrack] bytes of each track in [tracks] into
     * the backing audio cache. Returns a map of `track.id -> warmed`.
     */
    suspend fun prefetch(
        tracks: List<PioneerTrack>,
        maxBytesPerTrack: Long = DEFAULT_PREFETCH_BYTES,
    ): Map<String, Boolean>

    companion object {
        /** Default warm-up head size (1 MiB, aligned with `AudioCache.PRELOAD_BYTES`). */
        const val DEFAULT_PREFETCH_BYTES: Long = 1L * 1024 * 1024
    }
}
