package com.music.bitchord.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.NerdStats
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.theme.LocalDuotoneTheme
import com.music.bitchord.ui.theme.adaptiveCircleShape
import com.music.bitchord.ui.theme.adaptivePillShape
import com.music.bitchord.ui.theme.adaptiveShape
import com.music.bitchord.ui.theme.adaptiveTopShape
import com.music.bitchord.ui.theme.drawDitherFill
import com.music.bitchord.ui.utils.containSheetGestures
import java.util.Locale
import kotlin.math.roundToInt

/**
 * High-contrast Signal Path modal harmonized with [LocalDuotoneTheme].
 *
 * Displays active stream codec, sample rate, bit depth, bitrate, EQ state,
 * and audio output routing (Android Mixer vs USB DAC / Bluetooth), with quick
 * actions to open the output picker or full audio pipeline inspector.
 */
@Composable
internal fun SignalPathSheet(
    onDismiss: () -> Unit,
    onOpenAudioOutput: () -> Unit,
    onOpenAudioPipeline: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val nerdStats by NerdStats.current.collectAsStateWithLifecycle()
    val outputFormat by PlayerPlatform.host.outputFormat.collectAsStateWithLifecycle()
    val outputs = rememberAudioOutputs()
    val activeOutput = outputs.firstOrNull { it.isActive }
    val preferUsbDac by PlayerSettings.preferUsbDac.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()

    var drag by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(0) }
    val offset by animateFloatAsState(
        targetValue = drag,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "signalPathOffset",
    )
    val scrimAlpha = if (height > 0) (1f - offset / height).coerceIn(0f, 1f) else 1f
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }

    val dismissOnRelease = {
        if (height > 0 && drag > height * 0.25f) onDismiss() else drag = 0f
    }

    val sheetShape = adaptiveTopShape(24.dp)
    val duotone = LocalDuotoneTheme.current
    val contrast = LocalPlayerContrastTheme.current
    val sheetBg = if (duotone.isCustomTheme) duotone.background else contrast.paper
    val sheetInk = if (duotone.isCustomTheme) duotone.primary else contrast.ink
    val sheetMuted = sheetInk.copy(alpha = 0.72f)
    val sheetHairline = sheetInk.copy(alpha = 0.22f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .containSheetGestures()
            .background(Color.Black.copy(alpha = 0.72f * scrimAlpha))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        AnimatedVisibility(
            visible = shown,
            enter = slideInVertically(tween(240, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(180)) { it },
        ) {
            Column(
                modifier = Modifier
                    .heightIn(max = 600.dp)
                    .widthIn(max = DRAWER_MAX_WIDTH)
                    .fillMaxWidth()
                    .onSizeChanged { height = it.height }
                    .offset { IntOffset(0, offset.roundToInt()) }
                    .clip(sheetShape)
                    .background(sheetBg)
                    .border(1.5.dp, sheetInk, sheetShape)
                    .clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() },
                        onClick = {},
                    )
                    .pointerInput(height) {
                        detectVerticalDragGestures(
                            onDragEnd = dismissOnRelease,
                            onDragCancel = { drag = 0f },
                        ) { _, delta ->
                            drag = (drag + delta).coerceAtLeast(0f)
                        }
                    }
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 10.dp, bottom = 22.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                // Drag handle
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 12.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(adaptiveCircleShape())
                        .background(sheetInk.copy(alpha = 0.45f)),
                )

                // Header with animated Bayer 4x4 wave/radial dither field
                val headerShape = adaptiveShape(14.dp)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(headerShape)
                        .border(1.dp, sheetInk, headerShape),
                ) {
                    DitherAnimatedWaveBackground(
                        modifier = Modifier.matchParentSize(),
                        inkColor = sheetInk,
                        paperColor = sheetBg,
                        inkStrength = 0.24f,
                        cellSize = 3.dp,
                        baseTone = 0.14f,
                        waveAmplitude = 0.34f,
                        animated = true,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "SIGNAL PATH",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = 1.2.sp,
                                ),
                                color = sheetInk,
                            )
                            Text(
                                text = when {
                                    outputFormat.bitPerfect -> "Bit-Perfect Direct Path"
                                    outputFormat.dacLimited -> "DAC-Matched Output Path"
                                    else -> "Active Playback Chain"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = sheetMuted,
                            )
                        }
                        IconButton(
                            onClick = {
                                haptics.play(Haptic.Tap)
                                onDismiss()
                            },
                            modifier = Modifier
                                .size(34.dp)
                                .clip(adaptiveCircleShape())
                                .background(sheetBg)
                                .border(1.dp, sheetInk, adaptiveCircleShape()),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close",
                                tint = sheetInk,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = sheetHairline, thickness = 1.dp)
                Spacer(Modifier.height(14.dp))

                // Stage 1: Active Stream
                val codec = nerdStats?.mimeType?.let(::signalCodecLabel)
                    ?: nerdStats?.mimeType
                    ?: "—"
                val container = nerdStats?.container
                val codecText = if (container != null) "$codec ($container)" else codec
                val sampleRateText = nerdStats?.sampleRateHz?.let {
                    NerdStats.megahertzLabel(it) ?: String.format(Locale.ROOT, "%.1f kHz", it / 1000f)
                } ?: nerdStats?.claimed?.sampleRateHz?.let {
                    NerdStats.megahertzLabel(it) ?: String.format(Locale.ROOT, "%.1f kHz", it / 1000f)
                } ?: "—"
                val bitDepthText = if (nerdStats?.isLossless == true) {
                    nerdStats?.bitDepth?.let { "$it-bit" }
                        ?: nerdStats?.claimed?.bitDepth?.let { "$it-bit" }
                        ?: "—"
                } else {
                    "— (Lossy)"
                }
                val bitrateText = nerdStats?.bitrateKbps?.let { "$it kbps" } ?: "—"
                val channelsText = when (nerdStats?.channels) {
                    1 -> "Mono"
                    2 -> "Stereo"
                    null -> "—"
                    else -> "${nerdStats?.channels} ch"
                }

                SignalStageHeader(icon = Icons.Rounded.Memory, title = "SOURCE STREAM", ink = sheetInk)
                Spacer(Modifier.height(8.dp))
                SignalSpecCard(ink = sheetInk, paper = sheetBg) {
                    SignalSpecRow("Codec", codecText, ink = sheetInk, muted = sheetMuted)
                    SignalSpecRow("Sample Rate", sampleRateText, ink = sheetInk, muted = sheetMuted)
                    SignalSpecRow("Bit Depth", bitDepthText, ink = sheetInk, muted = sheetMuted)
                    SignalSpecRow("Bitrate", bitrateText, ink = sheetInk, muted = sheetMuted)
                    SignalSpecRow("Channels", channelsText, ink = sheetInk, muted = sheetMuted)
                    nerdStats?.sourceName?.let { SignalSpecRow("Source", it, ink = sheetInk, muted = sheetMuted) }
                }

                Spacer(Modifier.height(14.dp))

                // Stage 2: EQ / DSP State
                val eqStatus = when {
                    outputFormat.bitPerfect -> "Bypassed (Bit-Perfect)"
                    else -> "Android AudioTrack / DSP"
                }
                val eqDetail = when {
                    outputFormat.bitPerfect -> "All EQ & normalization bypassed"
                    preferUsbDac -> "USB DAC exclusive preferred"
                    else -> "System / app EQ stage active when enabled"
                }
                SignalStageHeader(icon = Icons.Rounded.Tune, title = "EQ & PROCESSING", ink = sheetInk)
                Spacer(Modifier.height(8.dp))
                SignalSpecCard(ink = sheetInk, paper = sheetBg) {
                    SignalSpecRow("EQ State", eqStatus, ink = sheetInk, muted = sheetMuted)
                    SignalSpecRow("Processing", eqDetail, ink = sheetInk, muted = sheetMuted)
                }

                Spacer(Modifier.height(14.dp))

                // Stage 3: Audio Output Routing
                val routeKind = when (activeOutput?.kind) {
                    AudioOutputKind.USB -> if (outputFormat.bitPerfect) "USB DAC (Bit-Perfect)" else "USB DAC"
                    AudioOutputKind.BLUETOOTH -> "Bluetooth"
                    AudioOutputKind.WIRED -> "Wired Headphones (Android Mixer)"
                    AudioOutputKind.HDMI -> "HDMI Output (Android Mixer)"
                    AudioOutputKind.OTHER -> "External Output"
                    AudioOutputKind.PHONE, null -> "Android Mixer (Device Speaker)"
                }
                val routeIcon = when (activeOutput?.kind) {
                    AudioOutputKind.USB -> Icons.Rounded.Usb
                    AudioOutputKind.BLUETOOTH -> Icons.Rounded.Bluetooth
                    AudioOutputKind.WIRED -> Icons.Rounded.Headphones
                    AudioOutputKind.OTHER -> Icons.Rounded.Speaker
                    else -> Icons.Rounded.PhoneAndroid
                }
                val deviceName = activeOutput?.name?.takeIf { it.isNotBlank() } ?: routeKind
                val negotiatedText = outputFormat.summary.takeIf { it.isNotBlank() } ?: "Standard PCM"

                SignalStageHeader(icon = routeIcon, title = "AUDIO OUTPUT ROUTING", ink = sheetInk)
                Spacer(Modifier.height(8.dp))
                SignalSpecCard(ink = sheetInk, paper = sheetBg) {
                    SignalSpecRow("Routing", routeKind, ink = sheetInk, muted = sheetMuted)
                    SignalSpecRow("Device", deviceName, ink = sheetInk, muted = sheetMuted)
                    SignalSpecRow("Output Format", negotiatedText, ink = sheetInk, muted = sheetMuted)
                }

                Spacer(Modifier.height(16.dp))

                // Footer action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MonoActionPill(
                        label = "Output Device",
                        icon = Icons.Rounded.Headphones,
                        ink = sheetInk,
                        paper = sheetBg,
                        onClick = {
                            haptics.play(Haptic.Select)
                            onDismiss()
                            onOpenAudioOutput()
                        },
                        modifier = Modifier.weight(1f),
                    )
                    MonoActionPill(
                        label = "Full Pipeline",
                        icon = Icons.Rounded.GraphicEq,
                        ink = sheetInk,
                        paper = sheetBg,
                        onClick = {
                            haptics.play(Haptic.Select)
                            onDismiss()
                            onOpenAudioPipeline()
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SignalStageHeader(
    icon: ImageVector,
    title: String,
    ink: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.9.sp,
            ),
            color = ink,
        )
    }
}

@Composable
private fun SignalSpecCard(
    ink: Color,
    paper: Color,
    content: @Composable () -> Unit,
) {
    val shape = adaptiveShape(14.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(paper)
            .border(1.dp, ink.copy(alpha = 0.30f), shape)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        content()
    }
}

@Composable
private fun SignalSpecRow(
    label: String,
    value: String,
    ink: Color,
    muted: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = muted,
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            ),
            color = ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MonoActionPill(
    label: String,
    icon: ImageVector,
    ink: Color,
    paper: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = adaptivePillShape()
    Row(
        modifier = modifier
            .clip(shape)
            .background(ink)
            .border(1.dp, ink, shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = paper,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = paper,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
