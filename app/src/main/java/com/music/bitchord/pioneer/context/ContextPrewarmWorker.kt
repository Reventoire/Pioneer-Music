package com.music.bitchord.pioneer.context

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import com.music.bitchord.R
import com.music.bitchord.data.DebugLog
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.pioneer.domain.BitChordTrackStreamResolver
import com.music.bitchord.pioneer.domain.TrackStreamResolver
import com.music.bitchord.pioneer.domain.toPioneerTrack
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/**
 * Expedited [CoroutineWorker] that pre-warms the top tracks and artwork thumbnails
 * for a matched [ContextProfile] so playback starts instantaneously on device connect.
 */
class ContextPrewarmWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val profileId = inputData.getString(KEY_PROFILE_ID).orEmpty()
        val browseId = inputData.getString(KEY_TARGET_BROWSE_ID)?.takeIf { it.isNotBlank() }
        val profileThumbUrl = inputData.getString(KEY_TARGET_THUMBNAIL_URL)?.takeIf { it.isNotBlank() }

        AudioContextMonitor.setPrewarming(active = true, profileId = profileId)
        try {
            val imageLoader = SingletonImageLoader.get(applicationContext)
            if (profileThumbUrl != null) {
                warmArtwork(imageLoader, profileThumbUrl)
            }

            if (browseId != null) {
                val songs = YtMusicRepository.browseSongs(browseId)
                    .getOrNull()
                    ?.songs
                    .orEmpty()
                    .take(TOP_TRACK_COUNT)

                if (songs.isNotEmpty()) {
                    val pioneerTracks = songs.map { it.toPioneerTrack() }
                    val resolver: TrackStreamResolver = BitChordTrackStreamResolver()

                    coroutineScope {
                        val artJobs = songs.mapNotNull { song ->
                            song.thumbnailUrl?.takeIf { it.isNotBlank() }?.let { url ->
                                async { warmArtwork(imageLoader, url) }
                            }
                        }
                        val streamJobs = pioneerTracks.map { track ->
                            async {
                                runCatching { resolver.resolve(track) }
                            }
                        }
                        artJobs.awaitAll()
                        streamJobs.awaitAll()
                    }

                    runCatching {
                        resolver.prefetch(
                            tracks = pioneerTracks,
                            maxBytesPerTrack = TrackStreamResolver.DEFAULT_PREFETCH_BYTES,
                        )
                    }
                }
            }

            if (profileId.isNotBlank()) {
                AudioContextMonitor.markPrewarmed(profileId)
            }
            return Result.success()
        } catch (t: Throwable) {
            DebugLog.w(TAG, "Context prewarm failed for profile=$profileId: ${t.message}")
            return Result.success()
        } finally {
            AudioContextMonitor.setPrewarming(active = false, profileId = profileId)
        }
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        ensureNotificationChannel(applicationContext)
        val notification: Notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_logo)
            .setContentTitle(applicationContext.getString(R.string.app_name))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setOngoing(true)
            .build()
        return ForegroundInfo(NOTIFICATION_ID, notification)
    }

    private suspend fun warmArtwork(imageLoader: coil3.ImageLoader, url: String) {
        runCatching {
            val request = ImageRequest.Builder(applicationContext)
                .data(url)
                .build()
            imageLoader.execute(request)
        }
    }

    private fun ensureNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Context Pre-warming",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val TAG = "ContextPrewarmWorker"
        private const val UNIQUE_WORK_NAME = "pioneer_context_prewarm"
        private const val CHANNEL_ID = "pioneer_context_prewarm"
        private const val NOTIFICATION_ID = 42091
        private const val TOP_TRACK_COUNT = 3

        const val KEY_PROFILE_ID = "profile_id"
        const val KEY_TARGET_BROWSE_ID = "target_browse_id"
        const val KEY_TARGET_THUMBNAIL_URL = "target_thumbnail_url"

        /**
         * Enqueues an expedited [ContextPrewarmWorker] for [profile], replacing any
         * previously queued pre-warm work.
         */
        fun enqueue(context: Context, profile: ContextProfile) {
            val appContext = context.applicationContext ?: context
            val request = OneTimeWorkRequestBuilder<ContextPrewarmWorker>()
                .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                .setInputData(
                    workDataOf(
                        KEY_PROFILE_ID to profile.id,
                        KEY_TARGET_BROWSE_ID to profile.targetBrowseId,
                        KEY_TARGET_THUMBNAIL_URL to profile.targetThumbnailUrl,
                    ),
                )
                .build()

            WorkManager.getInstance(appContext).enqueueUniqueWork(
                UNIQUE_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }
    }
}
