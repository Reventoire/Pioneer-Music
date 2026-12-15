package com.music.bitchord.pioneer

import com.music.bitchord.data.model.ArtistRef
import com.music.bitchord.data.model.PlaybackSourceType
import com.music.bitchord.data.model.QueueTier
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.pioneer.domain.AudioQualityHint
import com.music.bitchord.pioneer.domain.AudioQualityTier
import com.music.bitchord.pioneer.domain.PioneerTrack
import com.music.bitchord.pioneer.domain.TrackAlbum
import com.music.bitchord.pioneer.domain.TrackArtist
import com.music.bitchord.pioneer.domain.TrackOrigin
import com.music.bitchord.pioneer.domain.toPioneerTrack
import com.music.bitchord.pioneer.domain.toSong
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SongMapperTest {

    private val addonConfig = SourceConfig(
        id = "addon-1",
        kind = SourceKind.ADDON,
        label = "Tidal Lossless",
        baseUrl = "https://addon.example.com",
    )

    private val jsModuleConfig = SourceConfig(
        id = "mod-1",
        kind = SourceKind.CUSTOM_MODULE,
        label = "Custom JS",
        baseUrl = "https://modules.example.com/index.json",
    )

    private val legacyModuleConfig = SourceConfig(
        id = "mod-legacy",
        kind = SourceKind.MODULE,
        label = "Legacy JS",
        baseUrl = "https://legacy.example.com/index.json",
    )

    private val jioSaavnConfig = SourceConfig(
        id = "jio-1",
        kind = SourceKind.JIOSAAVN,
        label = "JioSaavn",
    )

    private val configsById: Map<String, SourceConfig> = listOf(
        addonConfig,
        jsModuleConfig,
        legacyModuleConfig,
        jioSaavnConfig,
    ).associateBy { it.id }

    private fun lookup(id: String): SourceConfig? = configsById[id]

    @Test
    fun `round-trips YouTube Music track with multi-artist refs, album, duration, and queueEntryId`() {
        val original = Song(
            videoId = "dQw4w9WgXcQ",
            title = "Get Lucky",
            artist = "Daft Punk, Pharrell Williams & Nile Rodgers",
            thumbnailUrl = "https://lh3.googleusercontent.com/cover=w544-h544",
            durationText = "6:09",
            artistId = "UC_daft",
            artists = listOf(
                ArtistRef("Daft Punk", "UC_daft"),
                ArtistRef("Pharrell Williams", "UC_pharrell"),
                ArtistRef("Nile Rodgers", null),
            ),
            albumId = "MPREb_ram",
            albumName = "Random Access Memories",
            isVideo = false,
            isVideoOrigin = false,
            setVideoId = "set-99",
            queueTier = QueueTier.USER_QUEUE,
            queueEntryId = "qe-abc-123",
            radioName = "French House Radio",
            isExplicit = false,
            playbackSource = "Random Access Memories",
            playbackSourceType = PlaybackSourceType.BROWSE,
            playbackSourceId = "MPREb_ram",
            feedbackToken = "fb-token-1",
        )

        val track = original.toPioneerTrack(::lookup)

        assertEquals("dQw4w9WgXcQ", track.id)
        assertEquals(TrackOrigin.YouTubeMusic("dQw4w9WgXcQ"), track.origin)
        assertEquals(369_000L, track.durationMs)
        assertEquals(
            listOf(
                TrackArtist("Daft Punk", "UC_daft"),
                TrackArtist("Pharrell Williams", "UC_pharrell"),
                TrackArtist("Nile Rodgers", null),
            ),
            track.artists,
        )
        assertEquals(TrackAlbum("Random Access Memories", "MPREb_ram"), track.album)
        assertEquals("qe-abc-123", track.queueEntryId)
        assertNull(track.qualityHint)

        val restored = track.toSong()
        assertEquals(original, restored)
        assertEquals(369_000L, restored.durationMillis())
    }

    @Test
    fun `round-trips YouTube track without explicit ArtistRef list`() {
        val original = Song(
            videoId = "ytSolo001",
            title = "Midnight City",
            artist = "M83",
            thumbnailUrl = "https://i.ytimg.com/vi/ytSolo001/hqdefault.jpg",
            durationText = "4:03",
            artistId = "UC_m83",
            artists = emptyList(),
        )

        val track = original.toPioneerTrack(::lookup)

        assertEquals(listOf(TrackArtist("M83", "UC_m83")), track.artists)
        assertEquals("M83", track.artistDisplay)

        val restored = track.toSong()
        assertEquals(original, restored)
        assertTrue(restored.artists.isEmpty())
    }

    @Test
    fun `round-trips Addon hi-res lossless track using SourceRegistry trackKey`() {
        val key = SourceRegistry.trackKey(addonConfig.id, "tidal-987654")
        val original = Song(
            videoId = key,
            title = "Instant Crush",
            artist = "Daft Punk",
            thumbnailUrl = "https://resources.tidal.com/images/cover.jpg",
            durationText = "5:37",
            albumName = "Random Access Memories",
            sourceQuality = "LOSSLESS",
            sourceHiRes = true,
            isExplicit = false,
            queueEntryId = "qe-addon-1",
        )

        val track = original.toPioneerTrack(::lookup)

        assertEquals(key, track.id)
        assertEquals(
            TrackOrigin.Addon(
                configId = "addon-1",
                trackId = "tidal-987654",
                providerName = "Tidal Lossless",
            ),
            track.origin,
        )
        assertEquals(AudioQualityTier.LOSSLESS, track.qualityHint?.tier)
        assertTrue(track.qualityHint?.isLossless == true)
        assertTrue(track.qualityHint?.isHiRes == true)
        assertEquals(337_000L, track.durationMs)
        assertEquals("qe-addon-1", track.queueEntryId)

        val restored = track.toSong()
        assertEquals(original, restored)
        assertEquals(key, restored.videoId)
        assertEquals("LOSSLESS", restored.sourceQuality)
        assertTrue(restored.sourceHiRes)
    }

    @Test
    fun `round-trips Addon Dolby Atmos quality hint`() {
        val key = SourceRegistry.trackKey(addonConfig.id, "atmos-42")
        val original = Song(
            videoId = key,
            title = "Blinding Lights",
            artist = "The Weeknd",
            thumbnailUrl = null,
            durationText = "3:20",
            sourceQuality = "DOLBY",
            sourceHiRes = false,
        )

        val track = original.toPioneerTrack(::lookup)

        assertEquals(AudioQualityTier.DOLBY_ATMOS, track.qualityHint?.tier)
        assertTrue(track.qualityHint?.isDolbyAtmos == true)
        assertFalse(track.qualityHint?.isLossless == true)
        assertEquals(original, track.toSong())
    }

    @Test
    fun `round-trips JS Module tracks for both CUSTOM_MODULE and MODULE kinds`() {
        for (cfg in listOf(jsModuleConfig, legacyModuleConfig)) {
            val key = SourceRegistry.trackKey(cfg.id, "qobuz::112233")
            val original = Song(
                videoId = key,
                title = "Teardrop",
                artist = "Massive Attack",
                thumbnailUrl = null,
                durationText = "5:30",
                sourceQuality = "LOSSLESS",
            )

            val track = original.toPioneerTrack(::lookup)
            assertEquals(
                TrackOrigin.JsModule(
                    configId = cfg.id,
                    trackId = "qobuz::112233",
                    providerName = cfg.displayName,
                ),
                track.origin,
            )
            assertEquals(original, track.toSong())
        }
    }

    @Test
    fun `round-trips JioSaavn track preserving source key and HIGH quality`() {
        val key = SourceRegistry.trackKey(jioSaavnConfig.id, "saavn-xyz-9")
        val original = Song(
            videoId = key,
            title = "Kesariya",
            artist = "Arijit Singh",
            thumbnailUrl = "https://c.saavncdn.com/cover_500x500.jpg",
            durationText = "4:28",
            albumName = "Brahmastra",
            sourceQuality = "HIGH",
            isExplicit = false,
            queueEntryId = "qe-jio-7",
        )

        val track = original.toPioneerTrack(::lookup)

        assertEquals(TrackOrigin.JioSaavn(trackId = "saavn-xyz-9", configId = "jio-1"), track.origin)
        assertEquals(AudioQualityTier.HIGH, track.qualityHint?.tier)
        assertEquals(268_000L, track.durationMs)
        assertEquals(original, track.toSong())
    }

    @Test
    fun `round-trips local device track with localUri, localPath, and file metadata`() {
        val original = Song(
            videoId = "content://media/external/audio/media/42",
            title = "Time",
            artist = "Pink Floyd",
            thumbnailUrl = null,
            durationText = "6:53",
            albumName = "The Dark Side of the Moon",
            localUri = "content://media/external/audio/media/42",
            localPath = "/storage/emulated/0/Music/Pink Floyd/04 Time.flac",
            downloadFormat = "FLAC · 24-bit",
            localDateAddedSeconds = 1_700_000_000L,
            localDateModifiedSeconds = 1_700_000_500L,
            trackNumber = 4,
            queueEntryId = "qe-local-4",
        )

        val track = original.toPioneerTrack(::lookup)

        assertEquals(
            TrackOrigin.Local(
                uri = "content://media/external/audio/media/42",
                path = "/storage/emulated/0/Music/Pink Floyd/04 Time.flac",
            ),
            track.origin,
        )
        assertEquals("content://media/external/audio/media/42", track.localUri)
        assertEquals("/storage/emulated/0/Music/Pink Floyd/04 Time.flac", track.localPath)
        assertEquals(413_000L, track.durationMs)

        val restored = track.toSong()
        assertEquals(original, restored)
    }

    @Test
    fun `unknown source config id still preserves src trackKey through round-trip`() {
        val key = SourceRegistry.trackKey("removed-addon", "trk-55")
        val original = Song(
            videoId = key,
            title = "Orphan Track",
            artist = "Artist",
            thumbnailUrl = null,
            durationText = "2:15",
        )

        val track = original.toPioneerTrack { null }

        assertEquals(
            TrackOrigin.Addon(configId = "removed-addon", trackId = "trk-55", providerName = "removed-addon"),
            track.origin,
        )
        assertEquals(original, track.toSong())
    }

    @Test
    fun `directly constructed PioneerTrack maps cleanly to Song with formatted duration and multi-artist refs`() {
        val track = PioneerTrack(
            id = "",
            title = "Long Mix",
            artists = listOf(
                TrackArtist("Artist One", "UC_1"),
                TrackArtist("Artist Two", "UC_2"),
            ),
            album = TrackAlbum("Live Album", "MPREb_live"),
            durationMs = 3_725_000L, // 1:02:05
            artworkUrl = "https://example.com/art.jpg",
            origin = TrackOrigin.Addon(
                configId = "addon-1",
                trackId = "mix-1",
                providerName = "Tidal Lossless",
            ),
            qualityHint = AudioQualityHint(tier = AudioQualityTier.LOSSLESS, isHiRes = true),
            isExplicit = true,
            queueEntryId = "qe-direct-1",
        )

        val song = track.toSong()

        assertEquals(SourceRegistry.trackKey("addon-1", "mix-1"), song.videoId)
        assertEquals("Artist One, Artist Two", song.artist)
        assertEquals("UC_1", song.artistId)
        assertEquals(
            listOf(ArtistRef("Artist One", "UC_1"), ArtistRef("Artist Two", "UC_2")),
            song.artists,
        )
        assertEquals("MPREb_live", song.albumId)
        assertEquals("Live Album", song.albumName)
        assertEquals("1:02:05", song.durationText)
        assertEquals(3_725_000L, song.durationMillis())
        assertEquals("LOSSLESS", song.sourceQuality)
        assertTrue(song.sourceHiRes)
        assertEquals("qe-direct-1", song.queueEntryId)
    }

    @Test
    fun `albumId without albumName round-trips without inventing blank albumName`() {
        val original = Song(
            videoId = "ytAlbumOnlyId",
            title = "Track",
            artist = "Artist",
            thumbnailUrl = null,
            albumId = "MPREb_only_id",
            albumName = null,
        )

        val track = original.toPioneerTrack(::lookup)
        assertEquals(TrackAlbum("", "MPREb_only_id"), track.album)

        val restored = track.toSong()
        assertEquals("MPREb_only_id", restored.albumId)
        assertNull(restored.albumName)
        assertEquals(original, restored)
    }
}
