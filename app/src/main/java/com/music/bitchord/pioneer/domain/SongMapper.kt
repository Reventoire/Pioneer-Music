package com.music.bitchord.pioneer.domain

import com.music.bitchord.data.model.ArtistRef
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import java.util.Locale

/**
 * Losslessly converts a BitChord [Song] into a source-agnostic [PioneerTrack].
 *
 * Inspects [Song.localUri] and [SourceRegistry.parseTrackKey] (`src:<configId>::<trackId>`)
 * to classify [TrackOrigin] while preserving multi-artist [ArtistRef] credits,
 * `albumId`/`albumName`, [Song.durationMillis], `sourceQuality`/`sourceHiRes`,
 * `localUri`/`localPath`, and `queueEntryId` metadata.
 */
fun Song.toPioneerTrack(
    sourceLookup: (String) -> SourceConfig? = SourceRegistry::config,
): PioneerTrack {
    val origin = resolveOrigin(sourceLookup)

    val mappedArtists: List<TrackArtist> = when {
        artists.isNotEmpty() -> artists.map { TrackArtist(name = it.name, id = it.browseId) }
        artist.isNotBlank() -> listOf(TrackArtist(name = artist, id = artistId))
        else -> emptyList()
    }

    val album = if (albumName != null || albumId != null) {
        TrackAlbum(title = albumName.orEmpty(), id = albumId)
    } else {
        null
    }

    val resolvedLocalUri = localUri ?: (origin as? TrackOrigin.Local)?.uri
    val resolvedLocalPath = localPath ?: (origin as? TrackOrigin.Local)?.path

    return PioneerTrack(
        id = videoId,
        title = title,
        artists = mappedArtists,
        album = album,
        durationMs = durationMillis(),
        artworkUrl = thumbnailUrl,
        origin = origin,
        qualityHint = AudioQualityHint.fromSourceQuality(sourceQuality, sourceHiRes),
        isExplicit = isExplicit,
        isVideo = isVideo,
        localUri = resolvedLocalUri,
        localPath = resolvedLocalPath,
        queueEntryId = queueEntryId,
        queueContext = TrackQueueContext(
            queueTier = queueTier,
            setVideoId = setVideoId,
            radioName = radioName,
            isVideoOrigin = isVideoOrigin,
            downloadFormat = downloadFormat,
            localDateAddedSeconds = localDateAddedSeconds,
            localDateModifiedSeconds = localDateModifiedSeconds,
            trackNumber = trackNumber,
            playbackSource = playbackSource,
            playbackSourceType = playbackSourceType,
            playbackSourceId = playbackSourceId,
            feedbackToken = feedbackToken,
            rawDurationText = durationText,
            rawArtistDisplay = artist,
            rawArtistId = artistId,
            hasExplicitArtistRefs = artists.isNotEmpty(),
        ),
    )
}

/**
 * Losslessly converts a [PioneerTrack] back into a BitChord [Song] so existing
 * `:sharedUi` components, `QueueCoordinator`, and `DownloadService` keep working
 * unchanged.
 */
fun PioneerTrack.toSong(): Song {
    val canonicalVideoId = when (val src = origin) {
        is TrackOrigin.YouTubeMusic -> id.ifBlank { src.videoId }
        is TrackOrigin.Addon -> SourceRegistry.trackKey(src.configId, src.trackId)
        is TrackOrigin.JsModule -> SourceRegistry.trackKey(src.configId, src.trackId)
        is TrackOrigin.JioSaavn -> if (src.configId != null) {
            SourceRegistry.trackKey(src.configId, src.trackId)
        } else {
            id.ifBlank { src.trackId }
        }
        is TrackOrigin.Local -> id.ifBlank { src.uri }
    }

    val resolvedDurationText = queueContext.rawDurationText?.takeIf {
        it.durationMillis() == durationMs
    } ?: formatDurationMs(durationMs)

    val resolvedArtistRefs = when (queueContext.hasExplicitArtistRefs) {
        false -> emptyList()
        true, null -> artists.map { ArtistRef(name = it.name, browseId = it.id) }
    }

    val resolvedArtistId = if (queueContext.hasExplicitArtistRefs != null) {
        queueContext.rawArtistId
    } else {
        queueContext.rawArtistId ?: artists.firstOrNull()?.id
    }

    val resolvedArtistDisplay = queueContext.rawArtistDisplay
        ?: artists.joinToString(", ") { it.name }

    val resolvedLocalUri = localUri ?: (origin as? TrackOrigin.Local)?.uri
    val resolvedLocalPath = localPath ?: (origin as? TrackOrigin.Local)?.path

    return Song(
        videoId = canonicalVideoId,
        title = title,
        artist = resolvedArtistDisplay,
        thumbnailUrl = artworkUrl,
        durationText = resolvedDurationText,
        artistId = resolvedArtistId,
        artists = resolvedArtistRefs,
        albumId = album?.id,
        albumName = album?.title?.ifBlank { null },
        isVideo = isVideo,
        isVideoOrigin = queueContext.isVideoOrigin ?: isVideo,
        setVideoId = queueContext.setVideoId,
        queueTier = queueContext.queueTier,
        queueEntryId = queueEntryId,
        radioName = queueContext.radioName,
        localUri = resolvedLocalUri,
        downloadFormat = queueContext.downloadFormat,
        localPath = resolvedLocalPath,
        localDateAddedSeconds = queueContext.localDateAddedSeconds,
        localDateModifiedSeconds = queueContext.localDateModifiedSeconds,
        trackNumber = queueContext.trackNumber,
        sourceQuality = qualityHint?.toSourceQualityLabel(),
        sourceHiRes = qualityHint?.isHiRes ?: false,
        isExplicit = isExplicit,
        playbackSource = queueContext.playbackSource,
        playbackSourceType = queueContext.playbackSourceType,
        playbackSourceId = queueContext.playbackSourceId,
        feedbackToken = queueContext.feedbackToken,
    )
}

private fun Song.resolveOrigin(sourceLookup: (String) -> SourceConfig?): TrackOrigin {
    val explicitLocalUri = localUri?.takeIf { it.isNotBlank() }
    if (explicitLocalUri != null) {
        return TrackOrigin.Local(uri = explicitLocalUri, path = localPath)
    }
    if (videoId.startsWith("content://") || videoId.startsWith("file://")) {
        return TrackOrigin.Local(uri = videoId, path = localPath)
    }

    val parsed = SourceRegistry.parseTrackKey(videoId)
    if (parsed != null) {
        val (configId, trackId) = parsed
        val config = sourceLookup(configId)
        return when (config?.kind) {
            SourceKind.ADDON -> TrackOrigin.Addon(
                configId = configId,
                trackId = trackId,
                providerName = config.displayName,
            )
            SourceKind.CUSTOM_MODULE, SourceKind.MODULE -> TrackOrigin.JsModule(
                configId = configId,
                trackId = trackId,
                providerName = config.displayName,
            )
            SourceKind.JIOSAAVN -> TrackOrigin.JioSaavn(
                trackId = trackId,
                configId = configId,
            )
            SourceKind.YOUTUBE -> TrackOrigin.YouTubeMusic(videoId = trackId)
            null -> TrackOrigin.Addon(
                configId = configId,
                trackId = trackId,
                providerName = configId,
            )
        }
    }

    return TrackOrigin.YouTubeMusic(videoId = videoId)
}

/** Formats a positive millisecond duration as `M:SS` or `H:MM:SS` matching [durationMillis]. */
internal fun formatDurationMs(durationMs: Long): String? {
    if (durationMs <= 0L) return null
    val totalSeconds = durationMs / 1_000L
    if (totalSeconds <= 0L) return null
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(Locale.ROOT, hours, minutes, seconds)
    } else {
        "%d:%02d".format(Locale.ROOT, minutes, seconds)
    }
}
