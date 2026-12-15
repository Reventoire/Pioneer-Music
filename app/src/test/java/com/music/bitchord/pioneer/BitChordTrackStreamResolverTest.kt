package com.music.bitchord.pioneer

import com.music.bitchord.data.model.Song
import com.music.bitchord.data.sources.MusicSource
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceHealth
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.data.sources.SourceResolver
import com.music.bitchord.data.sources.SourceStream
import com.music.bitchord.data.sources.StreamFormat
import com.music.bitchord.data.sources.StreamRequest
import com.music.bitchord.data.sources.TrackMatcher
import com.music.bitchord.data.sources.addon.AddonNotFound
import com.music.bitchord.data.sources.addon.AddonUnavailable
import com.music.bitchord.pioneer.domain.BitChordTrackStreamResolver
import com.music.bitchord.pioneer.domain.PioneerTrack
import com.music.bitchord.pioneer.domain.StreamFailureReason
import com.music.bitchord.pioneer.domain.StreamResolutionException
import com.music.bitchord.pioneer.domain.StreamResolutionPolicy
import com.music.bitchord.pioneer.domain.TrackArtist
import com.music.bitchord.pioneer.domain.TrackOrigin
import com.music.bitchord.pioneer.domain.classifyStreamFailure
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class BitChordTrackStreamResolverTest {

    private class FakeMusicSource(
        override val configId: String,
        override val kind: SourceKind,
        override val displayName: String,
        private val onSearch: suspend (String, StreamRequest?, TrackMatcher.Target?) -> List<Song> = { _, _, _ -> emptyList() },
        private val onStream: suspend (String, StreamRequest) -> SourceStream? = { _, _ -> null },
    ) : MusicSource {
        var searchCalls = 0
        var streamCalls = 0

        override suspend fun health(): SourceHealth = SourceHealth.Ok()

        override suspend fun search(
            query: String,
            limit: Int,
            waitForAll: Boolean,
            request: StreamRequest?,
            target: TrackMatcher.Target?,
        ): List<Song> {
            searchCalls++
            return onSearch(query, request, target).take(limit)
        }

        override suspend fun stream(trackId: String, request: StreamRequest): SourceStream? {
            streamCalls++
            return onStream(trackId, request)
        }
    }

    private fun matchingSong(configId: String, trackId: String, title: String = "Midnight City", artist: String = "M83") =
        Song(
            videoId = SourceRegistry.trackKey(configId, trackId),
            title = title,
            artist = artist,
            thumbnailUrl = null,
            durationText = "4:03",
        )

    private fun ytTrack(videoId: String = "yt123", title: String = "Midnight City", artist: String = "M83") =
        PioneerTrack(
            id = videoId,
            title = title,
            artists = listOf(TrackArtist(artist)),
            durationMs = 243_000L,
            origin = TrackOrigin.YouTubeMusic(videoId),
        )

    // ── Priority Order (Addon -> JioSaavn -> YouTube) ────────────────────

    @Test
    fun `follows default priority chain Addon then JioSaavn then YouTube`() = runTest {
        val addon = FakeMusicSource(
            configId = "addon-1",
            kind = SourceKind.ADDON,
            displayName = "HiFi Addon",
            onSearch = { _, _, _ -> listOf(matchingSong("addon-1", "a-1")) },
            onStream = { _, _ ->
                SourceStream(
                    url = "https://cdn.addon.example/track.flac",
                    format = StreamFormat(codec = "flac", bitDepth = 24, sampleRateHz = 96_000),
                )
            },
        )
        val jio = FakeMusicSource(
            configId = "jio-1",
            kind = SourceKind.JIOSAAVN,
            displayName = "JioSaavn",
            onSearch = { _, _, _ -> listOf(matchingSong("jio-1", "j-1")) },
            onStream = { _, _ ->
                SourceStream(
                    url = "https://aac.saavncdn.com/track_320.mp4",
                    format = StreamFormat(codec = "mp4", kbps = 320),
                )
            },
        )
        val youtube = FakeMusicSource(configId = "yt-1", kind = SourceKind.YOUTUBE, displayName = "YouTube Music")
        var ytCalled = false

        val resolver = BitChordTrackStreamResolver(
            activeSources = { listOf(addon, jio, youtube) },
            resolveYouTubeUrl = { ytCalled = true; "https://rr1.googlevideo.com/videoplayback" },
            youtubeHeadersFor = { mapOf("User-Agent" to "YT-Test") },
        )

        val resolved = resolver.resolve(ytTrack(), StreamRequest.Lossless).getOrThrow()

        assertEquals("https://cdn.addon.example/track.flac", resolved.uri)
        assertEquals(SourceKind.ADDON, resolved.sourceKind)
        assertEquals("addon-1", resolved.sourceConfigId)
        assertTrue(resolved.isLossless)
        assertEquals(24, resolved.bitDepth)
        assertEquals(96_000, resolved.sampleRateHz)
        assertEquals(0, jio.searchCalls)
        assertFalse(ytCalled)
    }

    @Test
    fun `falls over from Addon miss to JioSaavn and then to YouTube when both miss`() = runTest {
        val emptyAddon = FakeMusicSource("addon-1", SourceKind.ADDON, "Empty Addon")
        val jio = FakeMusicSource(
            configId = "jio-1",
            kind = SourceKind.JIOSAAVN,
            displayName = "JioSaavn",
            onSearch = { _, _, _ -> listOf(matchingSong("jio-1", "j-1")) },
            onStream = { _, _ ->
                SourceStream(
                    url = "https://aac.saavncdn.com/track_320.mp4",
                    format = StreamFormat(codec = "mp4", kbps = 320),
                )
            },
        )
        val youtube = FakeMusicSource("yt-1", SourceKind.YOUTUBE, "YouTube Music")

        val resolverWithJio = BitChordTrackStreamResolver(
            activeSources = { listOf(emptyAddon, jio, youtube) },
            resolveYouTubeUrl = { "https://rr1.googlevideo.com/yt" },
            youtubeHeadersFor = { mapOf("User-Agent" to "YT-UA") },
        )
        val jioResult = resolverWithJio.resolve(ytTrack(), StreamRequest.Best).getOrThrow()
        assertEquals(SourceKind.JIOSAAVN, jioResult.sourceKind)
        assertEquals("https://aac.saavncdn.com/track_320.mp4", jioResult.uri)

        val emptyJio = FakeMusicSource("jio-1", SourceKind.JIOSAAVN, "JioSaavn")
        val resolverToYt = BitChordTrackStreamResolver(
            activeSources = { listOf(emptyAddon, emptyJio, youtube) },
            resolveYouTubeUrl = { "https://rr1.googlevideo.com/yt" },
            youtubeHeadersFor = { mapOf("User-Agent" to "YT-UA") },
        )
        val ytResult = resolverToYt.resolve(ytTrack(), StreamRequest.Best).getOrThrow()
        assertEquals(SourceKind.YOUTUBE, ytResult.sourceKind)
        assertEquals("https://rr1.googlevideo.com/yt", ytResult.uri)
        assertEquals(mapOf("User-Agent" to "YT-UA"), ytResult.headers)
    }

    @Test
    fun `respects custom StreamResolutionPolicy providerPriority ordering`() = runTest {
        val addon = FakeMusicSource(
            configId = "addon-1",
            kind = SourceKind.ADDON,
            displayName = "Addon",
            onSearch = { _, _, _ -> listOf(matchingSong("addon-1", "a-1")) },
            onStream = { _, _ -> SourceStream("https://addon.example/1.flac", StreamFormat(codec = "flac")) },
        )
        val jio = FakeMusicSource(
            configId = "jio-1",
            kind = SourceKind.JIOSAAVN,
            displayName = "JioSaavn",
            onSearch = { _, _, _ -> listOf(matchingSong("jio-1", "j-1")) },
            onStream = { _, _ -> SourceStream("https://saavn.example/1.mp4", StreamFormat(codec = "mp4", kbps = 320)) },
        )
        val youtube = FakeMusicSource("yt-1", SourceKind.YOUTUBE, "YouTube")

        val resolver = BitChordTrackStreamResolver(
            activeSources = { listOf(addon, jio, youtube) },
        )
        val policy = StreamResolutionPolicy(
            providerPriority = listOf(SourceKind.JIOSAAVN, SourceKind.ADDON, SourceKind.YOUTUBE),
            preferLosslessWhenAvailable = false,
        )

        val resolved = resolver.resolve(ytTrack(), StreamRequest.Best, policy).getOrThrow()
        assertEquals(SourceKind.JIOSAAVN, resolved.sourceKind)
        assertEquals("https://saavn.example/1.mp4", resolved.uri)
        assertEquals(0, addon.searchCalls)
    }

    // ── Lossless Upgrade Rules ───────────────────────────────────────────

    @Test
    fun `upgrades pinned JioSaavn track to higher-ranked lossless Addon when Lossless requested`() = runTest {
        val addon = FakeMusicSource(
            configId = "addon-1",
            kind = SourceKind.ADDON,
            displayName = "FLAC Addon",
            onSearch = { _, _, _ -> listOf(matchingSong("addon-1", "flac-1")) },
            onStream = { _, _ ->
                SourceStream(
                    url = "https://addon.example/master.flac",
                    format = StreamFormat(codec = "flac", bitDepth = 16, sampleRateHz = 44_100),
                )
            },
        )
        val jio = FakeMusicSource(
            configId = "jio-1",
            kind = SourceKind.JIOSAAVN,
            displayName = "JioSaavn",
            onStream = { _, _ ->
                SourceStream("https://saavn.example/320.mp4", StreamFormat(codec = "mp4", kbps = 320))
            },
        )

        val resolver = BitChordTrackStreamResolver(activeSources = { listOf(addon, jio) })
        val jioTrack = PioneerTrack(
            id = SourceRegistry.trackKey("jio-1", "j-42"),
            title = "Midnight City",
            artists = listOf(TrackArtist("M83")),
            durationMs = 243_000L,
            origin = TrackOrigin.JioSaavn(trackId = "j-42", configId = "jio-1"),
        )

        val resolved = resolver.resolve(jioTrack, StreamRequest.Lossless).getOrThrow()

        assertEquals(SourceKind.ADDON, resolved.sourceKind)
        assertTrue(resolved.isLossless)
        assertEquals("https://addon.example/master.flac", resolved.uri)
        assertEquals(0, jio.streamCalls)
    }

    @Test
    fun `prefers lossless second addon over lossy first addon when Lossless requested`() = runTest {
        val lossyAddon = FakeMusicSource(
            configId = "addon-lossy",
            kind = SourceKind.ADDON,
            displayName = "Lossy Addon",
            onSearch = { _, _, _ -> listOf(matchingSong("addon-lossy", "mp3-1")) },
            onStream = { _, _ ->
                SourceStream("https://lossy.example/track.mp3", StreamFormat(codec = "mp3", kbps = 128))
            },
        )
        val flacAddon = FakeMusicSource(
            configId = "addon-flac",
            kind = SourceKind.ADDON,
            displayName = "FLAC Addon",
            onSearch = { _, _, _ -> listOf(matchingSong("addon-flac", "flac-1")) },
            onStream = { _, _ ->
                SourceStream(
                    "https://flac.example/track.flac",
                    StreamFormat(codec = "flac", bitDepth = 24, sampleRateHz = 192_000),
                )
            },
        )
        val youtube = FakeMusicSource("yt-1", SourceKind.YOUTUBE, "YouTube")

        val resolver = BitChordTrackStreamResolver(activeSources = { listOf(lossyAddon, flacAddon, youtube) })

        val resolved = resolver.resolve(ytTrack(), StreamRequest.Lossless).getOrThrow()

        assertEquals("addon-flac", resolved.sourceConfigId)
        assertTrue(resolved.isLossless)
        assertFalse(resolved.belowRequest)
    }

    @Test
    fun `keeps lossy settle-for marked belowRequest when no lossless source answers`() = runTest {
        val lossyAddon = FakeMusicSource(
            configId = "addon-lossy",
            kind = SourceKind.ADDON,
            displayName = "Lossy Addon",
            onSearch = { _, _, _ -> listOf(matchingSong("addon-lossy", "aac-1")) },
            onStream = { _, _ ->
                SourceStream("https://lossy.example/track_320.mp4", StreamFormat(codec = "mp4", kbps = 320))
            },
        )
        val youtube = FakeMusicSource("yt-1", SourceKind.YOUTUBE, "YouTube")

        val resolver = BitChordTrackStreamResolver(
            activeSources = { listOf(lossyAddon, youtube) },
            resolveYouTubeUrl = { error("YouTube should not be called when settle-for exists") },
        )

        val resolved = resolver.resolve(ytTrack(), StreamRequest.Lossless).getOrThrow()

        assertEquals("https://lossy.example/track_320.mp4", resolved.uri)
        assertTrue(resolved.belowRequest)
        assertFalse(resolved.isLossless)
    }

    // ── Silent Failover on Upstream Errors ───────────────────────────────

    @Test
    fun `silently fails over on HTTP 403 and 429, geo-block, expired URL, unreachable, and timeout`() = runTest {
        val failures: List<Pair<String, suspend () -> Nothing>> = listOf(
            "HTTP 403" to { throw IOException("HTTP 403 Forbidden from CDN") },
            "HTTP 429" to { throw AddonUnavailable("HTTP 429 Too Many Requests") },
            "ReCaptcha" to { throw ReCaptchaException("Challenge", "https://example.com") },
            "GeoBlocked" to { throw GeographicRestrictionException("Not available in your country") },
            "ExpiredUrl" to { throw IOException("410 Gone: signed URL expired") },
            "Unreachable" to { throw UnknownHostException("addon.invalid") },
            "Timeout" to {
                delay(500L)
                throw AssertionError("Should have timed out")
            },
        )

        for ((label, failAction) in failures) {
            val failingAddon = FakeMusicSource(
                configId = "addon-bad",
                kind = SourceKind.ADDON,
                displayName = "Failing ($label)",
                onSearch = { _, _, _ -> failAction() },
            )
            val fallbackJio = FakeMusicSource(
                configId = "jio-1",
                kind = SourceKind.JIOSAAVN,
                displayName = "JioSaavn",
                onSearch = { _, _, _ -> listOf(matchingSong("jio-1", "j-ok")) },
                onStream = { _, _ ->
                    SourceStream("https://saavn.example/ok.mp4", StreamFormat(codec = "mp4", kbps = 320))
                },
            )
            val youtube = FakeMusicSource("yt-1", SourceKind.YOUTUBE, "YouTube")

            val resolver = BitChordTrackStreamResolver(
                activeSources = { listOf(failingAddon, fallbackJio, youtube) },
            )
            val policy = StreamResolutionPolicy.Default.copy(perSourceTimeoutMs = 50L)

            val resolved = resolver.resolve(ytTrack(), StreamRequest.Best, policy).getOrThrow()
            assertEquals("Expected failover for $label", SourceKind.JIOSAAVN, resolved.sourceKind)
            assertEquals("https://saavn.example/ok.mp4", resolved.uri)
        }
    }

    @Test
    fun `stops failover when failure reason is excluded from policy retryableFailures`() = runTest {
        val geoBlockedAddon = FakeMusicSource(
            configId = "addon-geo",
            kind = SourceKind.ADDON,
            displayName = "Geo Addon",
            onSearch = { _, _, _ -> throw GeographicRestrictionException("Region blocked") },
        )
        val fallbackJio = FakeMusicSource(
            configId = "jio-1",
            kind = SourceKind.JIOSAAVN,
            displayName = "JioSaavn",
            onSearch = { _, _, _ -> listOf(matchingSong("jio-1", "j-ok")) },
            onStream = { _, _ -> SourceStream("https://saavn.example/ok.mp4", StreamFormat(codec = "mp4", kbps = 320)) },
        )
        val youtube = FakeMusicSource("yt-1", SourceKind.YOUTUBE, "YouTube")

        val resolver = BitChordTrackStreamResolver(
            activeSources = { listOf(geoBlockedAddon, fallbackJio, youtube) },
        )
        val policy = StreamResolutionPolicy(
            retryableFailures = StreamResolutionPolicy.DEFAULT_RETRYABLE_FAILURES - StreamFailureReason.GEO_BLOCKED,
        )

        val result = resolver.resolve(ytTrack(), StreamRequest.Best, policy)
        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as StreamResolutionException
        assertEquals(StreamFailureReason.GEO_BLOCKED, ex.reason)
        assertEquals(0, fallbackJio.searchCalls)
    }

    // ── Strict Picked-Addon Semantics (MIX_PARAM) ────────────────────────

    @Test
    fun `strict picked-addon track respects stereoOnly and never falls back to YouTube`() = runTest {
        var recordedStereoOnly: Boolean? = null
        val pickedAddon = FakeMusicSource(
            configId = "addon-picked",
            kind = SourceKind.ADDON,
            displayName = "Picked Addon",
        )
        val youtube = FakeMusicSource(
            configId = "yt-1",
            kind = SourceKind.YOUTUBE,
            displayName = "YouTube",
            onSearch = { _, _, _ -> listOf(matchingSong("yt-1", "yt-row")) },
            onStream = { _, _ -> SourceStream("https://rr1.googlevideo.com/never", StreamFormat(codec = "opus")) },
        )

        // 1. Pinned addon succeeds -> stereoOnly=true forwarded.
        val okResolver = BitChordTrackStreamResolver(
            activeSources = { listOf(pickedAddon, youtube) },
            streamFromSource = { source, _, _, stereoOnly ->
                if (source.configId == "addon-picked") {
                    recordedStereoOnly = stereoOnly
                    SourceStream("https://addon.example/stereo.flac", StreamFormat(codec = "flac"))
                } else {
                    null
                }
            },
        )
        val pickedTrack = PioneerTrack(
            id = SourceRegistry.trackKey("addon-picked", "trk-1"),
            title = "Midnight City",
            artists = listOf(TrackArtist("M83")),
            durationMs = 243_000L,
            origin = TrackOrigin.Addon(
                configId = "addon-picked",
                trackId = "trk-1",
                providerName = "Picked Addon",
                pickedMix = SourceResolver.MIX_STEREO,
            ),
        )

        val ok = okResolver.resolve(pickedTrack, StreamRequest.Lossless).getOrThrow()
        assertEquals("https://addon.example/stereo.flac", ok.uri)
        assertEquals(true, recordedStereoOnly)
        assertEquals(0, youtube.searchCalls)

        // 2. Pinned addon fails -> MUST NOT fall back to YouTube even with allowFallbackToYouTube = true!
        val failResolver = BitChordTrackStreamResolver(
            activeSources = { listOf(pickedAddon, youtube) },
            streamFromSource = { _, _, _, _ -> throw AddonNotFound() },
            resolveYouTubeUrl = { error("Picked addon must never call YouTube") },
        )

        val failed = failResolver.resolve(
            pickedTrack,
            StreamRequest.Lossless,
            StreamResolutionPolicy(allowFallbackToYouTube = true),
        )
        assertTrue(failed.isFailure)
        val ex = failed.exceptionOrNull() as StreamResolutionException
        assertEquals(StreamFailureReason.NOT_FOUND, ex.reason)
        assertEquals(0, youtube.searchCalls)
        assertEquals(0, youtube.streamCalls)
    }

    @Test
    fun `resolveUri on bitchord source with MIX_PARAM enforces strict picked-addon semantics`() = runTest {
        val pickedAddon = FakeMusicSource("addon-picked", SourceKind.ADDON, "Picked Addon")
        val youtube = FakeMusicSource(
            configId = "yt-1",
            kind = SourceKind.YOUTUBE,
            displayName = "YouTube",
            onSearch = { _, _, _ -> listOf(matchingSong("yt-1", "yt-row")) },
            onStream = { _, _ -> SourceStream("https://rr1.googlevideo.com/never") },
        )
        val configs = mapOf(
            "addon-picked" to SourceConfig(id = "addon-picked", kind = SourceKind.ADDON, label = "Picked Addon"),
            "yt-1" to SourceConfig(id = "yt-1", kind = SourceKind.YOUTUBE, label = "YouTube"),
        )

        val resolver = BitChordTrackStreamResolver(
            activeSources = { listOf(pickedAddon, youtube) },
            sourceConfigLookup = configs::get,
            currentRequest = { StreamRequest.Lossless },
            streamFromSource = { _, _, _, _ -> throw IOException("HTTP 403 Forbidden") },
        )

        val uri = "bitchord://source?s=addon-picked&t=trk-9&mix=stereo&n=Midnight+City&a=M83&d=243"
        val result = resolver.resolveUri(uri)

        assertTrue(result.isFailure)
        val ex = result.exceptionOrNull() as StreamResolutionException
        assertEquals(StreamFailureReason.HTTP_403_429, ex.reason)
        assertEquals(0, youtube.searchCalls)
    }

    // ── AudioCache.heldByYouTube Cache Guard & Watch URI Flows ───────────

    @Test
    fun `heldByYouTube cache guard forces YouTube resolution and skips substitutes`() = runTest {
        val addon = FakeMusicSource(
            configId = "addon-1",
            kind = SourceKind.ADDON,
            displayName = "FLAC Addon",
            onSearch = { _, _, _ -> listOf(matchingSong("addon-1", "a-1")) },
            onStream = { _, _ -> SourceStream("https://addon.example/a.flac", StreamFormat(codec = "flac")) },
        )
        val youtube = FakeMusicSource("yt-1", SourceKind.YOUTUBE, "YouTube")
        var heldCallbackFired = false
        var choiceSubstituted: Boolean? = null

        val resolver = BitChordTrackStreamResolver(
            activeSources = { listOf(addon, youtube) },
            canSubstituteForYouTube = { true },
            isHeldByYouTube = { key -> key == "yt123#alt" || key == "yt123" },
            resolveYouTubeUrl = { "https://rr1.googlevideo.com/continuation" },
            youtubeHeadersFor = { mapOf("User-Agent" to "Android-Client") },
            onChoiceResolved = { _, _, sub -> choiceSubstituted = sub },
            onWatchCacheHeldByYouTube = { _, _ -> heldCallbackFired = true },
        )

        val watchResult = resolver.resolveUri(
            uri = "bitchord://watch?v=yt123&n=Midnight+City&a=M83&d=243",
            cacheKey = "yt123#alt",
        ).getOrThrow()

        assertEquals(SourceKind.YOUTUBE, watchResult.sourceKind)
        assertEquals("https://rr1.googlevideo.com/continuation", watchResult.uri)
        assertEquals(mapOf("User-Agent" to "Android-Client"), watchResult.headers)
        assertEquals(0, addon.searchCalls)
        assertTrue(heldCallbackFired)
        assertEquals(false, choiceSubstituted)

        // Domain-level resolve(track) also respects heldByYouTube guard.
        val trackResult = resolver.resolve(ytTrack("yt123"), StreamRequest.Lossless).getOrThrow()
        assertEquals(SourceKind.YOUTUBE, trackResult.sourceKind)
        assertEquals(0, addon.searchCalls)
    }

    @Test
    fun `direct_youtube and automix_opus watch URIs bypass substitutes and attach YouTube headers`() = runTest {
        val addon = FakeMusicSource(
            configId = "addon-1",
            kind = SourceKind.ADDON,
            displayName = "Addon",
            onSearch = { _, _, _ -> error("Addon must not be queried") },
        )
        var directResetCalled = false
        var gateAwaited = false

        val resolver = BitChordTrackStreamResolver(
            activeSources = { listOf(addon) },
            canSubstituteForYouTube = { true },
            isHeldByYouTube = { false },
            resolveYouTubeUrl = { videoId -> "https://rr1.googlevideo.com/$videoId" },
            youtubeHeadersFor = { mapOf("User-Agent" to "YT-Direct") },
            awaitGate = { gateAwaited = true },
            onDirectYouTubeRequested = { directResetCalled = true },
        )

        // Direct YouTube rollback
        val direct = resolver.resolveUri("bitchord://watch?v=abc999&direct_youtube=1").getOrThrow()
        assertEquals("https://rr1.googlevideo.com/abc999", direct.uri)
        assertEquals(mapOf("User-Agent" to "YT-Direct"), direct.headers)
        assertTrue(directResetCalled)
        assertTrue(gateAwaited)

        // Automix Opus read must skip DirectSourceGate as well as substitutes
        gateAwaited = false
        val opus = resolver.resolveUri("bitchord://watch?v=abc999&automix_opus=1").getOrThrow()
        assertEquals("https://rr1.googlevideo.com/abc999", opus.uri)
        assertFalse(gateAwaited)
    }

    @Test
    fun `source URI with direct_youtube=1 uses youtubeFallback and attaches YouTube headers`() = runTest {
        val resolver = BitChordTrackStreamResolver(
            resolveYouTubeFallback = { target ->
                assertEquals("Midnight City", target.title)
                assertEquals("M83", target.artist)
                SourceStream(url = "https://rr2.googlevideo.com/fallback", format = StreamFormat(codec = "opus"))
            },
            youtubeHeadersFor = { mapOf("User-Agent" to "YT-Fallback") },
        )

        val resolved = resolver.resolveUri(
            "bitchord://source?s=addon-1&t=trk-1&n=Midnight+City&a=M83&direct_youtube=1",
        ).getOrThrow()

        assertEquals(SourceKind.YOUTUBE, resolved.sourceKind)
        assertEquals("YouTube", resolved.sourceDisplayName)
        assertEquals("https://rr2.googlevideo.com/fallback", resolved.uri)
        assertEquals(mapOf("User-Agent" to "YT-Fallback"), resolved.headers)
    }

    // ── Local Tracks, Prefetch & Failure Classification ──────────────────

    @Test
    fun `local tracks resolve directly without querying remote sources`() = runTest {
        val addon = FakeMusicSource("addon-1", SourceKind.ADDON, "Addon", onSearch = { _, _, _ -> error("No remote search") })
        val resolver = BitChordTrackStreamResolver(activeSources = { listOf(addon) })

        val localTrack = PioneerTrack(
            id = "content://media/external/audio/media/7",
            title = "Local Track",
            artists = listOf(TrackArtist("Local Artist")),
            origin = TrackOrigin.Local("content://media/external/audio/media/7", "/sdcard/Music/a.flac"),
        )

        val resolved = resolver.resolve(localTrack).getOrThrow()
        assertEquals("content://media/external/audio/media/7", resolved.uri)
        assertTrue(resolved.isLocal)
        assertEquals("Local", resolved.sourceDisplayName)
    }

    @Test
    fun `prefetch delegates per track and isolates individual failures`() = runTest {
        val t1 = ytTrack("v1")
        val t2 = ytTrack("v2")
        val t3 = ytTrack("v3")
        val seenBytes = mutableMapOf<String, Long>()

        val resolver = BitChordTrackStreamResolver(
            prefetchTrack = { track, bytes ->
                seenBytes[track.id] = bytes
                when (track.id) {
                    "v1" -> true
                    "v2" -> throw IOException("Transient cache write error")
                    else -> false
                }
            },
        )

        val report = resolver.prefetch(listOf(t1, t2, t3), maxBytesPerTrack = 512_000L)

        assertEquals(mapOf("v1" to true, "v2" to false, "v3" to false), report)
        assertEquals(512_000L, seenBytes["v1"])
        assertEquals(512_000L, seenBytes["v2"])
    }

    @Test
    fun `classifyStreamFailure maps exceptions into StreamFailureReason taxonomy`() {
        assertEquals(StreamFailureReason.TIMEOUT, classifyStreamFailure(SocketTimeoutException("read timed out")))
        assertEquals(StreamFailureReason.GEO_BLOCKED, classifyStreamFailure(GeographicRestrictionException("blocked")))
        assertEquals(StreamFailureReason.HTTP_403_429, classifyStreamFailure(ReCaptchaException("429", "https://yt")))
        assertEquals(StreamFailureReason.HTTP_403_429, classifyStreamFailure(IOException("HTTP 403 Forbidden")))
        assertEquals(StreamFailureReason.EXPIRED_URL, classifyStreamFailure(IOException("HTTP 410 Gone: expired")))
        assertEquals(StreamFailureReason.NOT_FOUND, classifyStreamFailure(AddonNotFound()))
        assertEquals(StreamFailureReason.UNREACHABLE, classifyStreamFailure(ConnectException("Connection refused")))
        assertEquals(StreamFailureReason.UNREACHABLE, classifyStreamFailure(AddonUnavailable("503 Unavailable")))
        assertEquals(StreamFailureReason.UNKNOWN, classifyStreamFailure(IllegalStateException("unexpected")))
    }
}
