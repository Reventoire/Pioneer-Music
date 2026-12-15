package com.music.bitchord.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.NerdStats
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.theme.adaptivePillShape
import com.music.bitchord.ui.theme.adaptiveShape
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * INK-Music "Five Looks" player presentation modes, adapted for Pioneer Music.
 *
 * Cycling through these lets the listener switch between:
 * - [INK_MINIMAL]: Clean monochrome high-contrast focus
 * - [ARTWORK_FOCUS]: Artwork-forward layout with minimal chrome
 * - [STIPPLE_DITHER]: Stipple Bayer 4x4 ordered-dithered E-ink surface
 * - [CLICKWHEEL]: Classic rotary clickwheel scrubber & cardinal transport
 * - [SIGNAL_STUDIO]: Audiophile telemetry deck with inline signal-path readout
 */
enum class InkPlayerLook(
    val shortLabel: String,
    val description: String,
    val icon: ImageVector,
) {
    INK_MINIMAL("Minimal", "Clean high-contrast E-ink layout", Icons.Rounded.Visibility),
    ARTWORK_FOCUS("Artwork", "Cover-forward minimal chrome", Icons.Rounded.Album),
    STIPPLE_DITHER("Stipple", "Bayer 4x4 ordered-dithered surface", Icons.Rounded.Grain),
    CLICKWHEEL("Wheel", "Tactile rotary clickwheel scrubber", Icons.Rounded.RadioButtonChecked),
    SIGNAL_STUDIO("Studio", "Live signal-path telemetry deck", Icons.Rounded.GraphicEq),
    ;

    fun next(): InkPlayerLook {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

/**
 * Compact pill button that cycles through the 5 [InkPlayerLook] modes.
 */
@Composable
internal fun InkLookSwitcherPill(
    look: InkPlayerLook,
    onCycleLook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberHaptics()
    val contrast = LocalPlayerContrastTheme.current
    val shape = adaptivePillShape()
    val borderColor by animateColorAsState(
        targetValue = if (look == InkPlayerLook.STIPPLE_DITHER || look == InkPlayerLook.CLICKWHEEL) {
            contrast.ink
        } else {
            contrast.ink.copy(alpha = 0.55f)
        },
        animationSpec = tween(180),
        label = "lookPillBorder",
    )

    Row(
        modifier = modifier
            .clip(shape)
            .background(contrast.paper)
            .border(1.dp, borderColor, shape)
            .clickable(role = Role.Button) {
                haptics.play(Haptic.Select)
                onCycleLook()
            }
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .semantics { contentDescription = "Switch player look: ${look.shortLabel}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(
            imageVector = look.icon,
            contentDescription = null,
            tint = contrast.ink,
            modifier = Modifier.size(14.dp),
        )
        DitherScrambleText(
            text = look.shortLabel,
            trigger = look,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp,
            ),
            color = contrast.ink,
            maxLines = 1,
            durationMillis = 380,
        )
    }
}

/**
 * Stipple Bayer 4x4 animated wave/radial dithered backdrop overlay for [InkPlayerLook.STIPPLE_DITHER].
 * Draws an ordered-dithered texture with zero transparency in its paper/ink cells.
 */
@Composable
internal fun StippleDitherBackdrop(
    modifier: Modifier = Modifier,
) {
    val contrast = LocalPlayerContrastTheme.current
    DitherAnimatedWaveBackground(
        modifier = modifier,
        inkColor = contrast.ink,
        paperColor = contrast.paper,
        inkStrength = 0.28f,
        cellSize = 4.dp,
        baseTone = 0.14f,
        waveAmplitude = 0.30f,
        animated = true,
    )
}

/**
 * Compact inline Signal Path telemetry strip shown in [InkPlayerLook.SIGNAL_STUDIO].
 * Clicking it opens [SignalPathSheet].
 */
@Composable
internal fun StudioSignalTelemetryStrip(
    onOpenSignalPath: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val nerdStats by NerdStats.current.collectAsStateWithLifecycle()
    val outputFormat by PlayerPlatform.host.outputFormat.collectAsStateWithLifecycle()
    val outputs = rememberAudioOutputs()
    val activeOutput = outputs.firstOrNull { it.isActive }
    val contrast = LocalPlayerContrastTheme.current
    val shape = adaptiveShape(12.dp)
    val haptics = rememberHaptics()

    val codec = nerdStats?.mimeType?.let(::signalCodecLabel) ?: "STREAM"
    val rate = nerdStats?.sampleRateHz?.let { String.format(Locale.ROOT, "%.1f kHz", it / 1000f) }
    val depth = nerdStats?.bitDepth?.takeIf { nerdStats?.isLossless == true }?.let { "${it}-bit" }
    val route = when (activeOutput?.kind) {
        AudioOutputKind.USB -> if (outputFormat.bitPerfect) "USB DAC · Bit-Perfect" else "USB DAC"
        AudioOutputKind.BLUETOOTH -> activeOutput.name.ifBlank { "Bluetooth" }
        AudioOutputKind.WIRED -> "Wired"
        AudioOutputKind.HDMI -> "HDMI"
        else -> "Android Mixer"
    }

    val summary = listOfNotNull(codec, depth, rate, route).joinToString(" · ")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(contrast.paper)
            .border(1.dp, contrast.ink.copy(alpha = 0.7f), shape)
            .clickable(role = Role.Button) {
                haptics.play(Haptic.Tap)
                onOpenSignalPath()
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = contrast.accentInk,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = summary,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Medium,
                ),
                color = contrast.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .clip(adaptivePillShape())
                .background(contrast.paper)
                .border(1.dp, contrast.accentInk, adaptivePillShape())
                .padding(horizontal = 8.dp, vertical = 2.dp),
        ) {
            Text(
                text = "SIGNAL PATH →",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                ),
                color = contrast.accentInk,
            )
        }
    }
}

/**
 * INK-Music classic tactile rotary clickwheel scrubber + cardinal transport controls.
 *
 * Dragging around the outer ring scrubs [shown] smoothly using continuous angular delta
 * (handling ±π wrap-around). Tapping the cardinal ring zones triggers Previous, Next,
 * Cycle Look, or Play/Pause; tapping the center disc triggers Play/Pause.
 */
@Composable
internal fun InkClickwheelScrubber(
    shown: () -> Float,
    durationMs: Long,
    isPlaying: Boolean,
    isLoading: Boolean,
    previousEnabled: Boolean,
    nextEnabled: Boolean,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenSignalPath: () -> Unit,
    modifier: Modifier = Modifier,
    wheelSize: Dp = 212.dp,
) {
    val contrast = LocalPlayerContrastTheme.current
    val haptics = rememberHaptics()
    val progress = shown().coerceIn(0f, 1f)
    var scrubFraction by remember { mutableFloatStateOf(progress) }
    var isDragging by remember { mutableFloatStateOf(0f) } // 1f while dragging
    var lastAngle by remember { mutableFloatStateOf(0f) }
    var hapticAccum by remember { mutableFloatStateOf(0f) }

    val displayProgress = if (isDragging > 0.5f) scrubFraction else progress

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Time & progress readout above the wheel (switches to high-contrast preview pill while scrubbing)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = formatTime((displayProgress * durationMs).toLong()),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = contrast.ink,
            )
            if (isDragging > 0.5f) {
                Box(
                    modifier = Modifier
                        .clip(adaptivePillShape())
                        .background(contrast.ink)
                        .border(1.dp, contrast.ink, adaptivePillShape())
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "${formatTime((displayProgress * durationMs).toLong())} / ${formatTime(durationMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.4.sp,
                        ),
                        color = contrast.paper,
                    )
                }
            } else {
                Text(
                    text = "ROTARY SCRUB",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                    ),
                    color = contrast.inkMuted,
                )
            }
            Text(
                text = "-" + formatTime((durationMs - (displayProgress * durationMs).toLong()).coerceAtLeast(0L)),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = contrast.ink,
            )
        }

        Spacer(Modifier.height(10.dp))

        Box(
            modifier = Modifier.size(wheelSize),
            contentAlignment = Alignment.Center,
        ) {
            // Outer rotary ring with tick marks, progress arc, and rotary drag gesture
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
                    .background(contrast.paper)
                    .border(2.dp, contrast.ink, CircleShape)
                    .pointerInput(durationMs) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        detectDragGestures(
                            onDragStart = { offset ->
                                isDragging = 1f
                                scrubFraction = shown().coerceIn(0f, 1f)
                                lastAngle = atan2(offset.y - cy, offset.x - cx)
                                hapticAccum = 0f
                            },
                            onDragEnd = {
                                isDragging = 0f
                                onScrubFinished()
                            },
                            onDragCancel = {
                                isDragging = 0f
                                onScrubFinished()
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val angle = atan2(change.position.y - cy, change.position.x - cx)
                                var delta = angle - lastAngle
                                if (delta > PI) delta -= (2.0 * PI).toFloat()
                                if (delta < -PI) delta += (2.0 * PI).toFloat()
                                lastAngle = angle

                                // One full revolution = 45% of track for comfortable precision
                                val fractionDelta = (delta / (2f * PI.toFloat())) * 0.45f
                                val nextFraction = (scrubFraction + fractionDelta).coerceIn(0f, 1f)
                                val actualDelta = kotlin.math.abs(nextFraction - scrubFraction)
                                scrubFraction = nextFraction
                                onScrub(scrubFraction)

                                hapticAccum += actualDelta
                                if (hapticAccum >= 0.02f) {
                                    hapticAccum = 0f
                                    haptics.play(Haptic.Select)
                                }
                            },
                        )
                    },
            ) {
                val strokeWidth = 5.dp.toPx()
                val ringRadius = size.minDimension / 2f - 10.dp.toPx()
                val center = Offset(size.width / 2f, size.height / 2f)

                // Subtle perimeter tick marks (36 ticks)
                val tickCount = 36
                for (i in 0 until tickCount) {
                    val theta = (i * (2.0 * PI / tickCount) - PI / 2.0).toFloat()
                    val innerR = ringRadius - if (i % 3 == 0) 7.dp.toPx() else 4.dp.toPx()
                    val outerR = ringRadius - 1.dp.toPx()
                    drawLine(
                        color = contrast.ink.copy(alpha = if (i % 3 == 0) 0.55f else 0.22f),
                        start = Offset(center.x + innerR * cos(theta), center.y + innerR * sin(theta)),
                        end = Offset(center.x + outerR * cos(theta), center.y + outerR * sin(theta)),
                        strokeWidth = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }

                // Active progress arc around the wheel
                drawArc(
                    color = contrast.ink,
                    startAngle = -90f,
                    sweepAngle = displayProgress * 360f,
                    useCenter = false,
                    topLeft = Offset(center.x - ringRadius, center.y - ringRadius),
                    size = Size(ringRadius * 2f, ringRadius * 2f),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }

            // Cardinal Top: Signal Path quick trigger
            Text(
                text = "SIGNAL",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                ),
                color = contrast.ink,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 16.dp)
                    .clip(adaptivePillShape())
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptics.play(Haptic.Tap)
                        onOpenSignalPath()
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )

            // Cardinal Left: Previous
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                tint = if (previousEnabled) contrast.ink else contrast.inkMuted.copy(alpha = 0.4f),
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 14.dp)
                    .size(28.dp)
                    .clickable(
                        enabled = previousEnabled,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptics.play(Haptic.SkipPrevious)
                        onPrevious()
                    },
            )

            // Cardinal Right: Next
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = if (nextEnabled) contrast.ink else contrast.inkMuted.copy(alpha = 0.4f),
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp)
                    .size(28.dp)
                    .clickable(
                        enabled = nextEnabled,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptics.play(Haptic.SkipNext)
                        onNext()
                    },
            )

            // Cardinal Bottom: Play/Pause glyph indicator
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = contrast.inkMuted,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp)
                    .size(20.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptics.play(Haptic.Tap)
                        onPlayPause()
                    },
            )

            // Center tactile disc (Play/Pause)
            val centerSize = wheelSize * 0.40f
            DitherShadowButton(
                onClick = {
                    haptics.play(Haptic.Tap)
                    onPlayPause()
                },
                depth = 3.dp,
                shape = CircleShape,
                modifier = Modifier.size(centerSize),
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = contrast.ink,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(26.dp),
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = contrast.ink,
                        modifier = Modifier.size(32.dp),
                    )
                }
            }
        }
    }
}

internal fun signalCodecLabel(mimeType: String?): String? = when {
    mimeType == null -> null
    mimeType.endsWith("opus") -> "Opus"
    mimeType.endsWith("mp4a-latm") -> "AAC"
    mimeType.endsWith("vorbis") -> "Vorbis"
    mimeType.endsWith("mpeg") -> "MP3"
    mimeType.endsWith("flac") -> "FLAC"
    mimeType.endsWith("alac") -> "ALAC"
    mimeType.startsWith("audio/dsd") -> "DSD"
    else -> mimeType.substringAfter('/').uppercase(Locale.ROOT)
}
