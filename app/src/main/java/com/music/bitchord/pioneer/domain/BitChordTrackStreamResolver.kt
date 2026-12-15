package com.music.bitchord.pioneer.domain

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.sources.AddonSource
import com.music.bitchord.data.sources.MusicSource
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.SourceResolver
import com.music.bitchord.data.sources.SourceStream
import com.music.bitchord.data.sources.StreamFormat
import com.music.bitchord.data.sources.StreamRequest
import com.music.bitchord.data.sources.TrackMatcher
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.DIRECT_YOUTUBE_PARAMETER
import com.music.bitchord.playback.smart.AutomixAnalysisSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Android [Uri] convenience overload for [TrackStreamResolver.resolveUri].
 */
suspend fun TrackStreamResolver.resolveUri(
    uri: Uri,
    cacheKey: String? = null,
    policy: StreamResolutionPolicy = StreamResolutionPolicy.Default,
): Result<ResolvedStream> = resolveUri(
    uri = uri.toString(),
    cacheKey = cacheKey,
    policy = policy,
)

/**
 * BitChord-backed implementation of [TrackStreamResolver].
 *
 * Bridges [SourceRegistry], [SourceResolver], InnerTubeX/NewPipe [StreamResolver],
 * and [AudioCache] behind the unified [TrackStreamResolver] facade while keeping
 * `bitchord://watch?v=...` and `bitchord://source?...` cache keys untouched.
 *
 * All external collaborators are injectable so unit tests can deterministically
 * verify priority ordering, lossless upgrades, silent failover on HTTP 403/429,
 * geo-blocks, expired URLs, unreachable servers, strict picked-addon semantics
 * (`MIX_PARAM`), and `AudioCache.heldByYouTube` cache guards without network calls.
 */
@OptIn(UnstableApi::class)
class BitChordTrackStreamResolver(
    private val activeSources: () -> List<MusicSource> = SourceRegistry::activeForPlayback,
    private val sourceConfigLookup: (String) -> SourceConfig? = SourceRegistry::config,
    private val currentRequest: () -> StreamRequest = SourceResolver::requestForNow,
    private val canSubstituteForYouTube: () -> Boolean = SourceResolver::canSubstituteForYouTube,
    private val isHeldByYouTube: (String?) -> Boolean = { key -> AudioCache.heldByYouTube(key) },
    private val resolveYouTubeUrl: suspend (String) -> String = { videoId -> StreamResolver.resolve(videoId) },
    private val youtubeHeadersFor: (String) -> Map<String, String> = { url -> StreamResolver.mediaHeadersFor(url) },
    private val streamFromSource: suspend (MusicSource, String, StreamRequest, Boolean) -> SourceStream? =
        { source, trackId, request, stereoOnly ->
            if (source is AddonSource) {
                source.stream(trackId, request, stereoOnly = stereoOnly)
            } else {
                source.stream(trackId, request)
            }
        },
    private val resolveSourceViaLegacy: (suspend (configId: String, trackId: String, target: TrackMatcher.Target, pickedMix: String?) -> SourceStream?)? = null,
    private val resolveYouTubeFallback: suspend (TrackMatcher.Target) -> SourceStream? = { target ->
        SourceResolver.youtubeFallback(target)
    },
    private val resolveWatchWithPriority: (suspend (videoId: String, target: TrackMatcher.Target) -> WatchPriorityResult?)? = null,
    private val forcedUpgradeLookup: (String) -> SourceStream? = { null },
    private val isAuditioningUpgrade: (String) -> Boolean = { false },
    private val cachedChoiceLookup: (String) -> Pair<SourceStream, Boolean>? = { null },
    private val awaitGate: suspend (mediaId: String) -> Unit = {},
    private val onDirectYouTubeRequested: (videoId: String) -> Unit = {},
    private val onChoiceResolved: (videoId: String, stream: ResolvedStream, substituted: Boolean) -> Unit = { _, _, _ -> },
    private val onSourceResolved: (mediaId: String?, trackParam: String?, stream: ResolvedStream, isUpgradeAudition: Boolean) -> Unit = { _, _, _, _ -> },
    private val onWatchCacheHeldByYouTube: (videoId: String, uri: String) -> Unit = { _, _ -> },
    private val onCachedChoiceReused: (videoId: String, uri: String, stream: SourceStream, isSubstitute: Boolean) -> Unit = { _, _, _, _ -> },
    private val prefetchTrack: suspend (PioneerTrack, Long) -> Boolean = ::defaultPrefetchTrack,
) : TrackStreamResolver {

    /**
     * Outcome of a playback-service-owned watch priority race (e.g.
     * `PlaybackService.resolveWithModulePriority`).
     */
    sealed interface WatchPriorityResult {
        data class Substitute(val stream: SourceStream) : WatchPriorityResult
        data class YouTube(val url: String) : WatchPriorityResult
    }

    override suspend fun resolve(
        track: PioneerTrack,
        request: StreamRequest,
        policy: StreamResolutionPolicy,
    ): Result<ResolvedStream> = try {
        withTimeout(policy.totalTimeoutMs) {
            resolveTrackInternal(track, request, policy)
        }
    } catch (e: TimeoutCancellationException) {
        Result.failure(
            StreamResolutionException(
                reason = StreamFailureReason.TIMEOUT,
                message = "Stream resolution timed out for '${track.title.ifBlank { track.id }}'",
                trackId = track.id,
                cause = e,
            ),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: StreamResolutionException) {
        Result.failure(e)
    } catch (e: Exception) {
        Result.failure(
            StreamResolutionException(
                reason = classifyStreamFailure(e),
                message = e.message ?: "Stream resolution failed for '${track.title.ifBlank { track.id }}'",
                trackId = track.id,
                cause = e,
            ),
        )
    }

    override suspend fun resolveUri(
        uri: String,
        cacheKey: String?,
        policy: StreamResolutionPolicy,
    ): Result<ResolvedStream> {
        val parsed = PioneerUriParser.parse(uri)
        if (parsed.scheme == "file" || parsed.scheme == "content") {
            return Result.success(
                ResolvedStream(
                    uri = uri,
                    sourceKind = null,
                    sourceDisplayName = "Local",
                ),
            )
        }
        if (parsed.scheme != "bitchord") {
            return Result.success(
                ResolvedStream(
                    uri = uri,
                    sourceKind = null,
                    sourceDisplayName = "Direct",
                ),
            )
        }

        return when {
            parsed.authority == "source" -> resolveSourceUri(uri, parsed, policy)
            parsed.query["v"] != null -> resolveWatchUri(uri, parsed, cacheKey, policy)
            else -> Result.success(
                ResolvedStream(
                    uri = uri,
                    sourceKind = null,
                    sourceDisplayName = "Direct",
                ),
            )
        }
    }

    override suspend fun prefetch(
        tracks: List<PioneerTrack>,
        maxBytesPerTrack: Long,
    ): Map<String, Boolean> {
        if (tracks.isEmpty()) return emptyMap()
        val results = LinkedHashMap<String, Boolean>(tracks.size)
        for (track in tracks) {
            val key = track.id
            if (key.isBlank()) continue
            val warmed = if (maxBytesPerTrack <= 0L) {
                false
            } else {
                try {
                    prefetchTrack(track, maxBytesPerTrack)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    TrackLog.d(TAG, "prefetch skipped for $key: ${e.message}", about = key)
                    false
                }
            }
            results[key] = warmed
        }
        return results
    }

    // ── Track resolution ─────────────────────────────────────────────────

    private suspend fun resolveTrackInternal(
        track: PioneerTrack,
        request: StreamRequest,
        policy: StreamResolutionPolicy,
    ): Result<ResolvedStream> {
        val origin = track.origin
        if (origin is TrackOrigin.Local) {
            val localUri = origin.uri.ifBlank { track.localUri.orEmpty() }
            if (localUri.isBlank()) {
                return Result.failure(
                    StreamResolutionException(
                        reason = StreamFailureReason.NOT_FOUND,
                        message = "Local track '${track.title}' has no URI",
                        trackId = track.id,
                    ),
                )
            }
            return Result.success(
                ResolvedStream(
                    uri = localUri,
                    codec = track.qualityHint?.codec,
                    bitrateKbps = track.qualityHint?.bitrateKbps,
                    sampleRateHz = track.qualityHint?.sampleRateHz,
                    bitDepth = track.qualityHint?.bitDepth,
                    isLossless = track.qualityHint?.isLossless == true,
                    sourceKind = null,
                    sourceConfigId = null,
                    sourceDisplayName = "Local",
                ),
            )
        }

        val ordered = orderedActiveSources(policy)
        val target = track.toMatcherTarget()

        return when (origin) {
            is TrackOrigin.Addon -> resolveSourceBackedTrack(
                track = track,
                configId = origin.configId,
                trackId = origin.trackId,
                pickedMix = origin.pickedMix,
                target = target,
                ordered = ordered,
                request = request,
                policy = policy,
            )
            is TrackOrigin.JsModule -> resolveSourceBackedTrack(
                track = track,
                configId = origin.configId,
                trackId = origin.trackId,
                pickedMix = null,
                target = target,
                ordered = ordered,
                request = request,
                policy = policy,
            )
            is TrackOrigin.JioSaavn -> {
                val jioConfigId = origin.configId
                    ?: ordered.firstOrNull { it.kind == SourceKind.JIOSAAVN }?.configId
                resolveSourceBackedTrack(
                    track = track,
                    configId = jioConfigId,
                    trackId = origin.trackId,
                    pickedMix = null,
                    target = target,
                    ordered = ordered,
                    request = request,
                    policy = policy,
                )
            }
            is TrackOrigin.YouTubeMusic -> resolveYouTubeTrack(
                track = track,
                videoId = origin.videoId,
                target = target,
                ordered = ordered,
                request = request,
                policy = policy,
            )
            is TrackOrigin.Local -> error("unreachable")
        }
    }

    private suspend fun resolveSourceBackedTrack(
        track: PioneerTrack,
        configId: String?,
        trackId: String,
        pickedMix: String?,
        target: TrackMatcher.Target,
        ordered: List<MusicSource>,
        request: StreamRequest,
        policy: StreamResolutionPolicy,
    ): Result<ResolvedStream> {
        val isPickedAddon = pickedMix != null
        val pinned = configId?.let { id -> ordered.firstOrNull { it.configId == id } }
        var lastError: StreamResolutionException? = null

        // 1. Lossless upgrade path: only when lossless is requested, preferred by policy,
        //    the pinned source cannot serve lossless, and this is NOT a strict picked addon row.
        val wantsLossless = request is StreamRequest.Lossless && policy.preferLosslessWhenAvailable
        if (!isPickedAddon && wantsLossless && pinned?.kind?.canServeLossless != true) {
            val higherRanked = rankedAbove(configId, ordered).filter { it.kind.canServeLossless }
            for (candidate in higherRanked) {
                when (val attempt = matchAndStreamFrom(candidate, target, request, policy, track.id)) {
                    is SourceAttempt.Hit -> {
                        if (attempt.stream.isLossless || attempt.stream.isDolbyAtmos) {
                            TrackLog.d(
                                TAG,
                                "lossless upgrade: '${track.title}' served by ${candidate.displayName}",
                                about = track.id,
                            )
                            return Result.success(attempt.stream)
                        }
                    }
                    is SourceAttempt.Failed -> {
                        lastError = attempt.error
                        if (attempt.error.reason !in policy.retryableFailures) {
                            return Result.failure(attempt.error)
                        }
                    }
                    SourceAttempt.Miss -> Unit
                }
            }
        }

        // 2. Pinned source itself.
        if (pinned != null) {
            val stereoOnly = pickedMix == SourceResolver.MIX_STEREO
            when (val attempt = directStreamFrom(pinned, trackId, request, stereoOnly, policy, track.id)) {
                is SourceAttempt.Hit -> return Result.success(attempt.stream)
                is SourceAttempt.Failed -> {
                    lastError = attempt.error
                    if (attempt.error.reason !in policy.retryableFailures) {
                        return Result.failure(attempt.error)
                    }
                }
                SourceAttempt.Miss -> Unit
            }
        }

        // 3. Fallback chain.
        //    Strict picked-addon semantics (MIX_PARAM): NEVER fall back to YouTube!
        val allowYouTube = !isPickedAddon && policy.allowFallbackToYouTube
        val fallbacks = ordered.filterNot { source ->
            source.configId == configId || (!allowYouTube && source.kind == SourceKind.YOUTUBE)
        }
        val fallbackResult = walkSourcesForTarget(
            sources = fallbacks,
            target = target,
            request = request,
            policy = policy,
            trackId = track.id,
            existingError = lastError,
        )
        if (fallbackResult != null) return fallbackResult

        return Result.failure(
            lastError ?: StreamResolutionException(
                reason = StreamFailureReason.NOT_FOUND,
                message = "No enabled source could serve '${track.title.ifBlank { track.id }}'",
                trackId = track.id,
                sourceConfigId = configId,
            ),
        )
    }

    private suspend fun resolveYouTubeTrack(
        track: PioneerTrack,
        videoId: String,
        target: TrackMatcher.Target,
        ordered: List<MusicSource>,
        request: StreamRequest,
        policy: StreamResolutionPolicy,
    ): Result<ResolvedStream> {
        var lastError: StreamResolutionException? = null

        // Cache guard: if the cache entry already holds YouTube bytes, never substitute another source.
        val heldByYouTube = isHeldByYouTube(videoId)
        val allowSubstitutes = !heldByYouTube && !track.isVideo && target.title.isNotBlank()

        if (allowSubstitutes) {
            val youtubeIndex = ordered.indexOfFirst { it.kind == SourceKind.YOUTUBE }
            val candidates = when {
                youtubeIndex > 0 -> ordered.take(youtubeIndex)
                youtubeIndex == 0 -> emptyList()
                else -> ordered.filterNot { it.kind == SourceKind.YOUTUBE }
            }
            val substituteResult = walkSourcesForTarget(
                sources = candidates,
                target = target,
                request = request,
                policy = policy,
                trackId = videoId,
                existingError = null,
            )
            if (substituteResult != null) {
                if (substituteResult.isSuccess) return substituteResult
                val failure = substituteResult.exceptionOrNull() as? StreamResolutionException
                if (failure != null) {
                    lastError = failure
                    if (failure.reason !in policy.retryableFailures) {
                        return substituteResult
                    }
                }
            }
        }

        if (!policy.allowFallbackToYouTube) {
            return Result.failure(
                lastError ?: StreamResolutionException(
                    reason = StreamFailureReason.NOT_FOUND,
                    message = "No higher-priority source could serve '${track.title.ifBlank { videoId }}' and YouTube fallback is disabled",
                    trackId = videoId,
                ),
            )
        }

        return resolveYouTubeDirectly(videoId, policy)
    }

    // ── URI resolution (PlaybackService ResolvingDataSource seam) ────────

    private suspend fun resolveSourceUri(
        uri: String,
        parsed: PioneerUriParser.ParsedUri,
        policy: StreamResolutionPolicy,
    ): Result<ResolvedStream> {
        val configId = parsed.query["s"]
        val trackId = parsed.query["t"]
        val pickedMix = parsed.query[SourceResolver.MIX_PARAM]
        val directYouTube = parsed.query[DIRECT_YOUTUBE_PARAMETER] == "1"
        val target = targetFromQuery(parsed.query)
        val fullMediaId = if (configId != null && trackId != null) {
            SourceRegistry.trackKey(configId, trackId)
        } else {
            null
        }

        fullMediaId?.let { awaitGate(it) }

        return try {
            withTimeout(policy.totalTimeoutMs) {
                if (directYouTube) {
                    val stream = resolveYouTubeFallback(target)
                        ?: return@withTimeout Result.failure(
                            StreamResolutionException(
                                reason = StreamFailureReason.NOT_FOUND,
                                message = "No YouTube audio fallback matched ${parsed.query["n"]}",
                                trackId = fullMediaId ?: trackId,
                                sourceKind = SourceKind.YOUTUBE,
                            ),
                        )
                    val headers = youtubeHeadersFor(stream.url)
                    val resolved = ResolvedStream.fromSourceStream(
                        stream = stream.copy(headers = headers),
                        sourceKind = SourceKind.YOUTUBE,
                        sourceDisplayName = "YouTube",
                    )
                    onSourceResolved(fullMediaId, trackId, resolved, false)
                    return@withTimeout Result.success(resolved)
                }

                if (configId == null || trackId == null) {
                    return@withTimeout Result.failure(
                        StreamResolutionException(
                            reason = StreamFailureReason.NOT_FOUND,
                            message = "Malformed source URI missing s/t parameters: $uri",
                        ),
                    )
                }

                // When wired to PlaybackService's legacy SourceResolver bridge, delegate to
                // SourceResolver.resolve to preserve exact race/upgrade semantics.
                val legacyBridge = resolveSourceViaLegacy
                if (legacyBridge != null) {
                    val stream = legacyBridge(configId, trackId, target, pickedMix)
                        ?: return@withTimeout Result.failure(
                            StreamResolutionException(
                                reason = StreamFailureReason.NOT_FOUND,
                                message = "No enabled source could serve ${parsed.query["n"]}",
                                trackId = fullMediaId,
                                sourceConfigId = configId,
                            ),
                        )
                    val winningConfigId = stream.sourceConfigId ?: configId
                    val winningConfig = sourceConfigLookup(winningConfigId)
                    val sourceName = winningConfig?.displayName ?: "Source"
                    val resolved = ResolvedStream.fromSourceStream(
                        stream = stream,
                        sourceKind = winningConfig?.kind,
                        sourceDisplayName = sourceName,
                    )
                    onSourceResolved(fullMediaId, trackId, resolved, false)
                    return@withTimeout Result.success(resolved)
                }

                // Pure-domain resolution path (used directly in unit tests and non-service callers).
                val config = sourceConfigLookup(configId)
                val origin = when (config?.kind) {
                    SourceKind.CUSTOM_MODULE, SourceKind.MODULE ->
                        TrackOrigin.JsModule(configId, trackId, config.displayName)
                    SourceKind.JIOSAAVN ->
                        TrackOrigin.JioSaavn(trackId = trackId, configId = configId)
                    else ->
                        TrackOrigin.Addon(
                            configId = configId,
                            trackId = trackId,
                            providerName = config?.displayName ?: configId,
                            pickedMix = pickedMix,
                        )
                }
                val canonicalId = fullMediaId ?: SourceRegistry.trackKey(configId, trackId)
                val syntheticTrack = PioneerTrack(
                    id = canonicalId,
                    title = target.title,
                    artists = target.artist.takeIf { it.isNotBlank() }
                        ?.let { listOf(TrackArtist(it)) } ?: emptyList(),
                    album = target.album?.let { TrackAlbum(it) },
                    durationMs = (target.durationSec ?: 0) * 1_000L,
                    origin = origin,
                    isExplicit = target.isExplicit,
                    isVideo = target.isVideo,
                )
                resolveTrackInternal(syntheticTrack, currentRequest(), policy).onSuccess { resolved ->
                    onSourceResolved(canonicalId, trackId, resolved, false)
                }
            }
        } catch (e: TimeoutCancellationException) {
            Result.failure(
                StreamResolutionException(
                    reason = StreamFailureReason.TIMEOUT,
                    message = "Source resolution timed out for ${parsed.query["n"] ?: fullMediaId}",
                    trackId = fullMediaId,
                    sourceConfigId = configId,
                    cause = e,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: StreamResolutionException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(
                StreamResolutionException(
                    reason = classifyStreamFailure(e),
                    message = e.message ?: "Source resolution failed for ${parsed.query["n"] ?: fullMediaId}",
                    trackId = fullMediaId,
                    sourceConfigId = configId,
                    cause = e,
                ),
            )
        }
    }

    private suspend fun resolveWatchUri(
        uri: String,
        parsed: PioneerUriParser.ParsedUri,
        cacheKey: String?,
        policy: StreamResolutionPolicy,
    ): Result<ResolvedStream> {
        val videoId = parsed.query["v"] ?: return Result.failure(
            StreamResolutionException(
                reason = StreamFailureReason.NOT_FOUND,
                message = "Watch URI missing videoId: $uri",
            ),
        )
        val analysisRead = AutomixAnalysisSource.requestsYouTubeOpus(
            parsed.query[AutomixAnalysisSource.OPUS_QUERY_PARAMETER],
        )
        if (!analysisRead) awaitGate(videoId)

        // 1. Explicit rollback to original YouTube version.
        if (parsed.query[DIRECT_YOUTUBE_PARAMETER] == "1") {
            onDirectYouTubeRequested(videoId)
            return resolveYouTubeDirectly(videoId, policy, timeoutMessage = "Direct YouTube resolution timed out for $videoId")
                .onSuccess { resolved ->
                    onSourceResolved(videoId, null, resolved, false)
                    TrackLog.d(TAG, "serving original YouTube version for $videoId", about = videoId)
                }
        }

        // 2. Automix analysis-only YouTube Opus read.
        if (analysisRead) {
            return resolveYouTubeDirectly(videoId, policy, timeoutMessage = "Automix Opus resolution timed out for $videoId")
                .onSuccess { resolved ->
                    onSourceResolved(videoId, null, resolved, false)
                }
        }

        // 3. Forced upgraded stream (QualityUpgrade swap or audition).
        forcedUpgradeLookup(uri)?.let { upgraded ->
            val auditioning = isAuditioningUpgrade(videoId)
            val cfg = upgraded.sourceConfigId?.let(sourceConfigLookup)
            val sourceName = cfg?.displayName ?: "Upgrade"
            val resolved = ResolvedStream.fromSourceStream(
                stream = upgraded,
                sourceKind = cfg?.kind,
                sourceDisplayName = sourceName,
            )
            onSourceResolved(videoId, null, resolved, auditioning)
            return Result.success(resolved)
        }

        // 4. Cached stream choice already filling this cache entry.
        cachedChoiceLookup(videoId)?.let { (serving, isSubstitute) ->
            val cfg = serving.sourceConfigId?.let(sourceConfigLookup)
            val sourceName = cfg?.displayName ?: if (isSubstitute) "Module" else "YouTube"
            val resolved = ResolvedStream.fromSourceStream(
                stream = serving,
                sourceKind = cfg?.kind ?: if (isSubstitute) null else SourceKind.YOUTUBE,
                sourceDisplayName = sourceName,
            )
            onCachedChoiceReused(videoId, uri, serving, isSubstitute)
            onSourceResolved(videoId, null, resolved, false)
            return Result.success(resolved)
        }

        // 5. No source ranked above YouTube -> plain YouTube resolve.
        if (!canSubstituteForYouTube()) {
            return resolveYouTubeDirectly(videoId, policy, timeoutMessage = "Stream resolution timed out for $videoId")
                .onSuccess { resolved ->
                    onSourceResolved(videoId, null, resolved, false)
                    onChoiceResolved(videoId, resolved, false)
                }
        }

        // 6. AudioCache.heldByYouTube cache guard: never splice another source into a partial YouTube WebM.
        val effectiveCacheKey = cacheKey ?: videoId
        if (isHeldByYouTube(effectiveCacheKey)) {
            return resolveYouTubeDirectly(videoId, policy, timeoutMessage = "Stream resolution timed out for $videoId")
                .onSuccess { resolved ->
                    onSourceResolved(videoId, null, resolved, false)
                    onChoiceResolved(videoId, resolved, false)
                    onWatchCacheHeldByYouTube(videoId, uri)
                }
        }

        // 7. Priority resolution (service race bridge when supplied, else domain priority walk).
        val target = targetFromQuery(parsed.query)
        val priorityBridge = resolveWatchWithPriority
        if (priorityBridge != null) {
            return try {
                when (val won = priorityBridge(videoId, target)) {
                    is WatchPriorityResult.Substitute -> {
                        val cfg = won.stream.sourceConfigId?.let(sourceConfigLookup)
                        val sourceName = cfg?.displayName ?: "Module"
                        val resolved = ResolvedStream.fromSourceStream(
                            stream = won.stream,
                            sourceKind = cfg?.kind,
                            sourceDisplayName = sourceName,
                        )
                        onSourceResolved(videoId, null, resolved, false)
                        onChoiceResolved(videoId, resolved, true)
                        Result.success(resolved)
                    }
                    is WatchPriorityResult.YouTube -> {
                        val headers = youtubeHeadersFor(won.url)
                        val resolved = ResolvedStream(
                            uri = won.url,
                            headers = headers,
                            sourceKind = SourceKind.YOUTUBE,
                            sourceDisplayName = "YouTube",
                        )
                        onSourceResolved(videoId, null, resolved, false)
                        onChoiceResolved(videoId, resolved, false)
                        Result.success(resolved)
                    }
                    null -> Result.failure(
                        StreamResolutionException(
                            reason = StreamFailureReason.NOT_FOUND,
                            message = "No stream resolved for $videoId",
                            trackId = videoId,
                        ),
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(
                    StreamResolutionException(
                        reason = classifyStreamFailure(e),
                        message = e.message ?: "Stream resolution failed for $videoId",
                        trackId = videoId,
                        cause = e,
                    ),
                )
            }
        }

        // Pure domain priority walk for watch URIs when no PlaybackService race bridge is attached.
        val syntheticTrack = PioneerTrack(
            id = videoId,
            title = target.title,
            artists = target.artist.takeIf { it.isNotBlank() }
                ?.let { listOf(TrackArtist(it)) } ?: emptyList(),
            album = target.album?.let { TrackAlbum(it) },
            durationMs = (target.durationSec ?: 0) * 1_000L,
            origin = TrackOrigin.YouTubeMusic(videoId),
            isExplicit = target.isExplicit,
            isVideo = target.isVideo,
        )
        return resolve(syntheticTrack, currentRequest(), policy).onSuccess { resolved ->
            val substituted = resolved.sourceKind != SourceKind.YOUTUBE
            onSourceResolved(videoId, null, resolved, false)
            onChoiceResolved(videoId, resolved, substituted)
        }
    }

    // ── Source walking & failover helpers ────────────────────────────────

    private sealed interface SourceAttempt {
        data class Hit(val stream: ResolvedStream) : SourceAttempt
        data object Miss : SourceAttempt
        data class Failed(val error: StreamResolutionException) : SourceAttempt
    }

    private suspend fun walkSourcesForTarget(
        sources: List<MusicSource>,
        target: TrackMatcher.Target,
        request: StreamRequest,
        policy: StreamResolutionPolicy,
        trackId: String,
        existingError: StreamResolutionException?,
    ): Result<ResolvedStream>? {
        val wantsLossless = request is StreamRequest.Lossless && policy.preferLosslessWhenAvailable
        var settleFor: ResolvedStream? = null
        var lastError: StreamResolutionException? = existingError

        for (source in sources) {
            when (val attempt = matchAndStreamFrom(source, target, request, policy, trackId)) {
                is SourceAttempt.Hit -> {
                    val stream = attempt.stream
                    if (!wantsLossless || stream.isLossless || stream.isDolbyAtmos) {
                        return Result.success(stream)
                    }
                    // Lossy answer when lossless was requested: keep the best settle-for
                    // and continue checking remaining sources for a genuinely lossless copy.
                    val below = stream.copy(belowRequest = true)
                    if (settleFor == null || isBetterFormat(below.toStreamFormat(), settleFor.toStreamFormat())) {
                        settleFor = below
                    }
                }
                is SourceAttempt.Failed -> {
                    lastError = attempt.error
                    TrackLog.w(
                        TAG,
                        "${source.displayName} failed (${attempt.error.reason}) for '$trackId': ${attempt.error.message}",
                        about = trackId,
                    )
                    if (attempt.error.reason !in policy.retryableFailures) {
                        return Result.failure(attempt.error)
                    }
                }
                SourceAttempt.Miss -> Unit
            }
        }

        if (settleFor != null) return Result.success(settleFor)
        return lastError?.let { Result.failure(it) }
    }

    private suspend fun directStreamFrom(
        source: MusicSource,
        sourceTrackId: String,
        request: StreamRequest,
        stereoOnly: Boolean,
        policy: StreamResolutionPolicy,
        logTrackId: String,
    ): SourceAttempt = try {
        val raw = withTimeout(policy.perSourceTimeoutMs) {
            streamFromSource(source, sourceTrackId, request, stereoOnly)
        }
        if (raw == null) {
            SourceAttempt.Miss
        } else {
            val headers = if (source.kind == SourceKind.YOUTUBE && raw.headers.isEmpty()) {
                youtubeHeadersFor(raw.url)
            } else {
                raw.headers
            }
            SourceAttempt.Hit(
                ResolvedStream.fromSourceStream(
                    stream = raw.copy(sourceConfigId = source.configId, headers = headers),
                    sourceKind = source.kind,
                    sourceDisplayName = source.displayName,
                ),
            )
        }
    } catch (e: TimeoutCancellationException) {
        SourceAttempt.Failed(
            StreamResolutionException(
                reason = StreamFailureReason.TIMEOUT,
                message = "${source.displayName} timed out after ${policy.perSourceTimeoutMs}ms",
                trackId = logTrackId,
                sourceKind = source.kind,
                sourceConfigId = source.configId,
                cause = e,
            ),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        SourceAttempt.Failed(
            StreamResolutionException(
                reason = classifyStreamFailure(e),
                message = e.message ?: "${source.displayName} failed",
                trackId = logTrackId,
                sourceKind = source.kind,
                sourceConfigId = source.configId,
                cause = e,
            ),
        )
    }

    private suspend fun matchAndStreamFrom(
        source: MusicSource,
        target: TrackMatcher.Target,
        request: StreamRequest,
        policy: StreamResolutionPolicy,
        logTrackId: String,
    ): SourceAttempt {
        val queries = TrackMatcher.queries(target)
        if (queries.isEmpty()) return SourceAttempt.Miss

        val wantsLossless = request is StreamRequest.Lossless && policy.preferLosslessWhenAvailable
        var lastError: StreamResolutionException? = null

        for (query in queries) {
            val candidates = try {
                withTimeout(policy.perSourceTimeoutMs) {
                    source.search(query = query, limit = 15, request = request, target = target)
                }
            } catch (e: TimeoutCancellationException) {
                return SourceAttempt.Failed(
                    StreamResolutionException(
                        reason = StreamFailureReason.TIMEOUT,
                        message = "${source.displayName} search timed out",
                        trackId = logTrackId,
                        sourceKind = source.kind,
                        sourceConfigId = source.configId,
                        cause = e,
                    ),
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                return SourceAttempt.Failed(
                    StreamResolutionException(
                        reason = classifyStreamFailure(e),
                        message = e.message ?: "${source.displayName} search failed",
                        trackId = logTrackId,
                        sourceKind = source.kind,
                        sourceConfigId = source.configId,
                        cause = e,
                    ),
                )
            }

            val matches = TrackMatcher.ranked(candidates, target)
            if (matches.isEmpty()) continue

            var settleFor: ResolvedStream? = null
            for (match in matches.take(MAX_MATCH_STREAM_ATTEMPTS)) {
                val matchTrackId = SourceRegistry.parseTrackKey(match.videoId)?.second ?: match.videoId
                when (val attempt = directStreamFrom(source, matchTrackId, request, false, policy, logTrackId)) {
                    is SourceAttempt.Hit -> {
                        val stream = attempt.stream
                        val satisfies = !wantsLossless ||
                            stream.isLossless ||
                            stream.isDolbyAtmos ||
                            (stream.codec == null && stream.bitrateKbps == null)
                        if (satisfies) return SourceAttempt.Hit(stream)
                        val below = stream.copy(belowRequest = true)
                        if (settleFor == null || isBetterFormat(below.toStreamFormat(), settleFor.toStreamFormat())) {
                            settleFor = below
                        }
                    }
                    is SourceAttempt.Failed -> {
                        lastError = attempt.error
                        if (attempt.error.reason !in policy.retryableFailures) {
                            return attempt
                        }
                    }
                    SourceAttempt.Miss -> Unit
                }
            }

            if (settleFor != null) return SourceAttempt.Hit(settleFor)
            if (lastError != null) return SourceAttempt.Failed(lastError)
        }

        return lastError?.let { SourceAttempt.Failed(it) } ?: SourceAttempt.Miss
    }

    private suspend fun resolveYouTubeDirectly(
        videoId: String,
        policy: StreamResolutionPolicy,
        timeoutMessage: String = "Stream resolution timed out for $videoId",
    ): Result<ResolvedStream> = try {
        val streamUrl = withTimeout(policy.totalTimeoutMs) {
            resolveYouTubeUrl(videoId)
        }
        val headers = youtubeHeadersFor(streamUrl)
        Result.success(
            ResolvedStream(
                uri = streamUrl,
                headers = headers,
                sourceKind = SourceKind.YOUTUBE,
                sourceDisplayName = "YouTube",
            ),
        )
    } catch (e: TimeoutCancellationException) {
        Result.failure(
            StreamResolutionException(
                reason = StreamFailureReason.TIMEOUT,
                message = timeoutMessage,
                trackId = videoId,
                sourceKind = SourceKind.YOUTUBE,
                cause = e,
            ),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(
            StreamResolutionException(
                reason = classifyStreamFailure(e),
                message = e.message ?: "YouTube resolution failed for $videoId",
                trackId = videoId,
                sourceKind = SourceKind.YOUTUBE,
                cause = e,
            ),
        )
    }

    private fun orderedActiveSources(policy: StreamResolutionPolicy): List<MusicSource> {
        val priorityIndex = policy.providerPriority
            .withIndex()
            .associate { (index, kind) -> kind to index }
        return activeSources()
            .filter { it.kind in priorityIndex }
            .sortedBy { priorityIndex.getValue(it.kind) }
    }

    private fun rankedAbove(configId: String?, ordered: List<MusicSource>): List<MusicSource> {
        if (configId == null) return ordered
        val idx = ordered.indexOfFirst { it.configId == configId }
        return if (idx < 0) ordered else ordered.take(idx)
    }

    private fun PioneerTrack.toMatcherTarget(): TrackMatcher.Target = TrackMatcher.Target(
        title = title,
        artist = artistDisplay,
        durationSec = (durationMs / 1_000L).toInt().takeIf { it > 0 },
        album = album?.title?.takeIf { it.isNotBlank() },
        isExplicit = isExplicit,
        isVideo = isVideo,
    )

    private fun targetFromQuery(query: Map<String, String>): TrackMatcher.Target = TrackMatcher.Target(
        title = query["n"].orEmpty(),
        artist = query["a"].orEmpty(),
        durationSec = query["d"]?.toIntOrNull(),
        album = query["l"]?.takeIf { it.isNotBlank() },
        isExplicit = query["e"]?.let { it == "1" },
        isVideo = query["m"] == "1",
    )

    private fun isBetterFormat(candidate: StreamFormat, current: StreamFormat): Boolean {
        if (candidate.isDolbyAtmos != current.isDolbyAtmos) return candidate.isDolbyAtmos
        if (candidate.isLossless != current.isLossless) return candidate.isLossless == true
        if (candidate.isLossless == true) {
            val depth = (candidate.bitDepth ?: 0).compareTo(current.bitDepth ?: 0)
            if (depth != 0) return depth > 0
            val rate = (candidate.sampleRateHz ?: 0).compareTo(current.sampleRateHz ?: 0)
            if (rate != 0) return rate > 0
        }
        return (candidate.kbps ?: 0) > (current.kbps ?: 0)
    }

    companion object {
        private const val TAG = "BitChord"
        private const val MAX_MATCH_STREAM_ATTEMPTS = 3

        @OptIn(UnstableApi::class)
        private suspend fun defaultPrefetchTrack(track: PioneerTrack, maxBytes: Long): Boolean {
            if (maxBytes <= 0L) return false
            val uriString = when (val origin = track.origin) {
                is TrackOrigin.Local -> return origin.uri.isNotBlank()
                is TrackOrigin.YouTubeMusic -> "bitchord://watch?v=${origin.videoId}"
                is TrackOrigin.Addon -> SourceRegistry.trackUri(origin.configId, origin.trackId)
                is TrackOrigin.JsModule -> SourceRegistry.trackUri(origin.configId, origin.trackId)
                is TrackOrigin.JioSaavn -> {
                    val cfgId = origin.configId ?: return false
                    SourceRegistry.trackUri(cfgId, origin.trackId)
                }
            }
            val uri = Uri.parse(uriString) ?: return false
            return runCatching {
                if (AudioCache.cachedPrefixBytes(uri) < maxBytes) {
                    AudioCache.warmRange(uri, 0L, maxBytes)
                }
                true
            }.getOrDefault(false)
        }
    }
}

/**
 * Pure-Kotlin URI parser for `bitchord://watch?v=...` and `bitchord://source?...`
 * URIs so [BitChordTrackStreamResolver.resolveUri] works identically on Android
 * and in plain JVM unit tests without Robolectric.
 */
internal object PioneerUriParser {
    data class ParsedUri(
        val scheme: String?,
        val authority: String?,
        val query: Map<String, String>,
    )

    fun parse(raw: String): ParsedUri {
        val withoutFragment = raw.substringBefore('#')
        val schemeSplit = withoutFragment.indexOf("://")
        val scheme = if (schemeSplit > 0) withoutFragment.substring(0, schemeSplit).lowercase() else null
        val afterScheme = if (schemeSplit >= 0) withoutFragment.substring(schemeSplit + 3) else withoutFragment
        val querySplit = afterScheme.indexOf('?')
        val authorityAndPath = if (querySplit >= 0) afterScheme.substring(0, querySplit) else afterScheme
        val authority = authorityAndPath.substringBefore('/').takeIf { it.isNotEmpty() }
        val queryPart = if (querySplit >= 0) afterScheme.substring(querySplit + 1) else ""

        val params = LinkedHashMap<String, String>()
        if (queryPart.isNotEmpty()) {
            for (pair in queryPart.split('&')) {
                if (pair.isEmpty()) continue
                val eq = pair.indexOf('=')
                val rawKey = if (eq >= 0) pair.substring(0, eq) else pair
                val rawVal = if (eq >= 0) pair.substring(eq + 1) else ""
                val key = decodeComponent(rawKey)
                val value = decodeComponent(rawVal)
                if (key.isNotEmpty() && key !in params) {
                    params[key] = value
                }
            }
        }
        return ParsedUri(scheme = scheme, authority = authority, query = params)
    }

    private fun decodeComponent(value: String): String = runCatching {
        URLDecoder.decode(value, StandardCharsets.UTF_8.name())
    }.getOrDefault(value)
}
