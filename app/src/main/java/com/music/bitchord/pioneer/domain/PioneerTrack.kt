package com.music.bitchord.pioneer.domain

import com.music.bitchord.data.model.PlaybackSourceType
import com.music.bitchord.data.model.QueueTier

/**
 * Credited artist on a [PioneerTrack].
 *
 * Mirrors [com.music.bitchord.data.model.ArtistRef] without coupling the domain
 * layer to YouTube-specific naming (`browseId`).
 */
data class TrackArtist(
    val name: String,
    val id: String? = null,
)

/**
 * Album metadata attached to a [PioneerTrack].
 */
data class TrackAlbum(
    val title: String,
    val id: String? = null,
)

/**
 * Coarse quality tier advertised by a catalogue before stream resolution.
 */
enum class AudioQualityTier {
    LOW,
    HIGH,
    LOSSLESS,
    DOLBY_ATMOS,
    UNKNOWN,
}

/**
 * Quality hint advertised by a track's source catalogue prior to resolving a stream URL.
 *
 * Preserves BitChord's `sourceQuality` (`LOSSLESS`, `HIGH`, `LOW`, `DOLBY`) and
 * `sourceHiRes` flags while leaving room for richer codec/rate metadata.
 */
data class AudioQualityHint(
    val tier: AudioQualityTier = AudioQualityTier.UNKNOWN,
    val isHiRes: Boolean = false,
    val rawLabel: String? = null,
    val codec: String? = null,
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
) {
    val isLossless: Boolean get() = tier == AudioQualityTier.LOSSLESS

    val isDolbyAtmos: Boolean get() = tier == AudioQualityTier.DOLBY_ATMOS

    /** Converts back to BitChord's `Song.sourceQuality` string (`LOSSLESS`, `HIGH`, `LOW`, `DOLBY`). */
    fun toSourceQualityLabel(): String? = rawLabel?.takeIf { it.isNotBlank() } ?: when (tier) {
        AudioQualityTier.LOSSLESS -> "LOSSLESS"
        AudioQualityTier.HIGH -> "HIGH"
        AudioQualityTier.LOW -> "LOW"
        AudioQualityTier.DOLBY_ATMOS -> "DOLBY"
        AudioQualityTier.UNKNOWN -> null
    }

    companion object {
        fun fromSourceQuality(sourceQuality: String?, isHiRes: Boolean = false): AudioQualityHint? {
            if (sourceQuality.isNullOrBlank() && !isHiRes) return null
            val tier = when (sourceQuality?.trim()?.uppercase()) {
                "LOSSLESS" -> AudioQualityTier.LOSSLESS
                "HIGH" -> AudioQualityTier.HIGH
                "LOW" -> AudioQualityTier.LOW
                "DOLBY" -> AudioQualityTier.DOLBY_ATMOS
                else -> AudioQualityTier.UNKNOWN
            }
            return AudioQualityHint(
                tier = tier,
                isHiRes = isHiRes,
                rawLabel = sourceQuality,
            )
        }
    }
}

/**
 * Where a [PioneerTrack] originated.
 *
 * Each subtype carries only the source-native identity needed to resolve or
 * reconstruct the track without leaking provider-specific wire conventions into
 * callers.
 */
sealed interface TrackOrigin {
    data class YouTubeMusic(
        val videoId: String,
    ) : TrackOrigin

    data class Addon(
        val configId: String,
        val trackId: String,
        val providerName: String,
        val pickedMix: String? = null,
    ) : TrackOrigin

    data class JsModule(
        val configId: String,
        val trackId: String,
        val providerName: String,
    ) : TrackOrigin

    data class JioSaavn(
        val trackId: String,
        val configId: String? = null,
    ) : TrackOrigin

    data class Local(
        val uri: String,
        val path: String? = null,
    ) : TrackOrigin
}

/**
 * Queue and legacy BitChord metadata carried alongside [PioneerTrack] so
 * bidirectional mapping with [com.music.bitchord.data.model.Song] is lossless.
 */
data class TrackQueueContext(
    val queueTier: QueueTier = QueueTier.CONTEXT,
    val setVideoId: String? = null,
    val radioName: String? = null,
    val isVideoOrigin: Boolean? = null,
    val downloadFormat: String? = null,
    val localDateAddedSeconds: Long? = null,
    val localDateModifiedSeconds: Long? = null,
    val trackNumber: Int? = null,
    val playbackSource: String? = null,
    val playbackSourceType: PlaybackSourceType? = null,
    val playbackSourceId: String? = null,
    val feedbackToken: String? = null,
    internal val rawDurationText: String? = null,
    internal val rawArtistDisplay: String? = null,
    internal val rawArtistId: String? = null,
    internal val hasExplicitArtistRefs: Boolean? = null,
)

/**
 * Immutable, source-agnostic track representation for Pioneer-Music.
 *
 * [id] is the canonical track key (matching `Song.videoId` when mapped) so
 * existing queue identity, history, likes, downloads, and `AudioCache` keys
 * remain 100% compatible across the BitChord v1.10 fork.
 */
data class PioneerTrack(
    val id: String,
    val title: String,
    val artists: List<TrackArtist>,
    val album: TrackAlbum? = null,
    val durationMs: Long = 0L,
    val artworkUrl: String? = null,
    val origin: TrackOrigin,
    val qualityHint: AudioQualityHint? = null,
    val isExplicit: Boolean? = null,
    val isVideo: Boolean = false,
    val localUri: String? = null,
    val localPath: String? = null,
    val queueEntryId: String? = null,
    val queueContext: TrackQueueContext = TrackQueueContext(),
) {
    /** Display-ready artist byline, preserving original credit formatting when known. */
    val artistDisplay: String
        get() = queueContext.rawArtistDisplay
            ?: artists.joinToString(", ") { it.name }
}
