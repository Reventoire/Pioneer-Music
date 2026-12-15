package com.music.bitchord.pioneer.domain

import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceStream
import com.music.bitchord.data.sources.StreamFormat
import com.music.bitchord.data.sources.addon.AddonNotFound
import com.music.bitchord.data.sources.addon.AddonUnavailable
import kotlinx.coroutines.TimeoutCancellationException
import org.schabi.newpipe.extractor.exceptions.AccountTerminatedException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.UnsupportedContentInCountryException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import javax.net.ssl.SSLException

/**
 * Playable stream URL and metadata produced by [TrackStreamResolver].
 *
 * Bridges BitChord's [SourceStream] / [StreamFormat] and InnerTubeX/NewPipe
 * YouTube URLs behind a single immutable domain model.
 */
data class ResolvedStream(
    val uri: String,
    val headers: Map<String, String> = emptyMap(),
    val expiresAtMs: Long? = null,
    val codec: String? = null,
    val bitrateKbps: Int? = null,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val isLossless: Boolean = false,
    val sourceKind: SourceKind? = null,
    val sourceConfigId: String? = null,
    val sourceDisplayName: String = "",
    val belowRequest: Boolean = false,
    val durationSec: Int? = null,
    val kbpsInferred: Boolean = false,
) {
    val isLocal: Boolean
        get() = sourceKind == null && (uri.startsWith("content://") || uri.startsWith("file://"))

    val isDolbyAtmos: Boolean
        get() = toStreamFormat().isDolbyAtmos

    fun isExpired(nowMs: Long = System.currentTimeMillis(), safetyMarginMs: Long = 0L): Boolean =
        expiresAtMs != null && nowMs + safetyMarginMs >= expiresAtMs

    fun toStreamFormat(): StreamFormat = StreamFormat(
        codec = codec,
        kbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        kbpsInferred = kbpsInferred,
    )

    fun toSourceStream(): SourceStream = SourceStream(
        url = uri,
        format = toStreamFormat(),
        headers = headers,
        belowRequest = belowRequest,
        durationSec = durationSec,
        sourceConfigId = sourceConfigId,
    )

    companion object {
        fun fromSourceStream(
            stream: SourceStream,
            sourceKind: SourceKind?,
            sourceDisplayName: String,
            expiresAtMs: Long? = null,
        ): ResolvedStream = ResolvedStream(
            uri = stream.url,
            headers = stream.headers,
            expiresAtMs = expiresAtMs,
            codec = stream.format.codec,
            bitrateKbps = stream.format.kbps,
            sampleRateHz = stream.format.sampleRateHz,
            bitDepth = stream.format.bitDepth,
            isLossless = stream.format.isLossless == true,
            sourceKind = sourceKind,
            sourceConfigId = stream.sourceConfigId,
            sourceDisplayName = sourceDisplayName,
            belowRequest = stream.belowRequest,
            durationSec = stream.durationSec,
            kbpsInferred = stream.format.kbpsInferred,
        )
    }
}

/**
 * Structured failure taxonomy for stream resolution, used for deterministic
 * failover decisions and structured `TrackLog` diagnostics.
 */
enum class StreamFailureReason {
    EXPIRED_URL,
    GEO_BLOCKED,
    HTTP_403_429,
    UNREACHABLE,
    NOT_FOUND,
    TIMEOUT,
    UNKNOWN,
}

/**
 * Typed [IOException] thrown or wrapped in [Result.failure] when a stream
 * cannot be resolved. Extending [IOException] allows seamless propagation
 * through ExoPlayer's `ResolvingDataSource.Resolver`.
 */
class StreamResolutionException(
    val reason: StreamFailureReason,
    message: String,
    val trackId: String? = null,
    val sourceKind: SourceKind? = null,
    val sourceConfigId: String? = null,
    cause: Throwable? = null,
) : IOException(message, cause)

/**
 * Policy governing how [TrackStreamResolver] walks providers, handles lossless
 * upgrades, fails over on transient/upstream errors, and bounds wait times.
 */
data class StreamResolutionPolicy(
    val providerPriority: List<SourceKind> = DEFAULT_PROVIDER_PRIORITY,
    val allowFallbackToYouTube: Boolean = true,
    val preferLosslessWhenAvailable: Boolean = true,
    val perSourceTimeoutMs: Long = DEFAULT_PER_SOURCE_TIMEOUT_MS,
    val totalTimeoutMs: Long = DEFAULT_TOTAL_TIMEOUT_MS,
    val retryableFailures: Set<StreamFailureReason> = DEFAULT_RETRYABLE_FAILURES,
) {
    init {
        require(perSourceTimeoutMs > 0L) { "perSourceTimeoutMs must be > 0, was $perSourceTimeoutMs" }
        require(totalTimeoutMs > 0L) { "totalTimeoutMs must be > 0, was $totalTimeoutMs" }
    }

    companion object {
        val DEFAULT_PROVIDER_PRIORITY: List<SourceKind> = listOf(
            SourceKind.ADDON,
            SourceKind.CUSTOM_MODULE,
            SourceKind.MODULE,
            SourceKind.JIOSAAVN,
            SourceKind.YOUTUBE,
        )

        val DEFAULT_RETRYABLE_FAILURES: Set<StreamFailureReason> = setOf(
            StreamFailureReason.EXPIRED_URL,
            StreamFailureReason.GEO_BLOCKED,
            StreamFailureReason.HTTP_403_429,
            StreamFailureReason.UNREACHABLE,
            StreamFailureReason.NOT_FOUND,
            StreamFailureReason.TIMEOUT,
            StreamFailureReason.UNKNOWN,
        )

        const val DEFAULT_PER_SOURCE_TIMEOUT_MS: Long = 20_000L
        const val DEFAULT_TOTAL_TIMEOUT_MS: Long = 120_000L

        val Default: StreamResolutionPolicy = StreamResolutionPolicy()
    }
}

/**
 * Maps an exception thrown by InnerTubeX, NewPipe, AddonClient, or OkHttp into
 * a structured [StreamFailureReason].
 */
fun classifyStreamFailure(error: Throwable): StreamFailureReason {
    if (error is StreamResolutionException) return error.reason
    if (error is TimeoutCancellationException || error is SocketTimeoutException) {
        return StreamFailureReason.TIMEOUT
    }
    if (error is GeographicRestrictionException || error is UnsupportedContentInCountryException) {
        return StreamFailureReason.GEO_BLOCKED
    }
    if (error is ReCaptchaException) {
        return StreamFailureReason.HTTP_403_429
    }
    if (error is AddonNotFound || error is PrivateContentException || error is AccountTerminatedException) {
        return StreamFailureReason.NOT_FOUND
    }
    if (error is UnknownHostException ||
        error is ConnectException ||
        error is NoRouteToHostException ||
        error is SSLException
    ) {
        return StreamFailureReason.UNREACHABLE
    }

    val message = buildString {
        var current: Throwable? = error
        var depth = 0
        while (current != null && depth < 4) {
            current.message?.let { append(it).append(' ') }
            current = current.cause
            depth++
        }
    }.lowercase(Locale.ROOT)

    return when {
        "timed out" in message || "timeout" in message -> StreamFailureReason.TIMEOUT
        "geo" in message || "country" in message || "region" in message -> StreamFailureReason.GEO_BLOCKED
        "expired" in message || "410" in message || "gone" in message || "url expired" in message ->
            StreamFailureReason.EXPIRED_URL
        "403" in message || "429" in message || "forbidden" in message ||
            "too many requests" in message || "rate limit" in message || "recaptcha" in message ->
            StreamFailureReason.HTTP_403_429
        "404" in message || "not found" in message || "no stream" in message ||
            "no enabled source" in message || "no youtube" in message ->
            StreamFailureReason.NOT_FOUND
        error is AddonUnavailable || error is InterruptedIOException ||
            "unreachable" in message || "500" in message || "502" in message ||
            "503" in message || "504" in message || "connection refused" in message ||
            "failed to connect" in message || "unable to resolve host" in message ->
            StreamFailureReason.UNREACHABLE
        else -> StreamFailureReason.UNKNOWN
    }
}
