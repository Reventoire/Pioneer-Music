package com.music.bitchord.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.ui.theme.DuotonePalette
import com.music.bitchord.ui.theme.LocalDuotoneTheme
import com.music.bitchord.ui.theme.adaptiveShape
import kotlin.math.PI
import kotlin.math.absoluteValue
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-contrast, zero-transparency palette for all player controls, timebars, text, and lyrics
 * over dithered/halftoned backgrounds.
 */
@Immutable
data class PlayerContrastTheme(
    val paper: Color = Color(0xFF060608),
    val ink: Color = Color.White,
    val inkMuted: Color = Color(0xFFC8C8D2),
    val accentInk: Color = Color.White,
    val isDarkPaper: Boolean = true,
)

val LocalPlayerContrastTheme = staticCompositionLocalOf { PlayerContrastTheme() }

/**
 * Derives a 100% opaque, maximum-contrast [PlayerContrastTheme] from [background] and an optional
 * [accent] color, or directly from [duotone] when `duotone.isCustomTheme` is true, keeping
 * [paper] and [ink] strictly opaque with zero transparency.
 */
fun resolvePlayerContrastTheme(
    background: Color,
    accent: Color? = null,
    duotone: DuotonePalette? = null,
): PlayerContrastTheme {
    if (duotone != null && duotone.isCustomTheme) {
        val paper = duotone.background.copy(alpha = 1f)
        val ink = duotone.primary.copy(alpha = 1f)
        val dark = paper.luminance() < 0.45f
        val inkMuted = lerp(ink, paper, 0.28f).copy(alpha = 1f)
        return PlayerContrastTheme(
            paper = paper,
            ink = ink,
            inkMuted = inkMuted,
            accentInk = ink,
            isDarkPaper = dark,
        )
    }
    val dark = background.luminance() < 0.45f
    val paper = if (dark) Color(0xFF060608) else Color(0xFFFAFAFC)
    val ink = if (dark) Color.White else Color.Black
    val inkMuted = if (dark) Color(0xFFC8C8D2) else Color(0xFF3A3A44)
    val accentInk = invertHueForContrast(accent ?: background, onDarkPaper = dark)
    return PlayerContrastTheme(
        paper = paper,
        ink = ink,
        inkMuted = inkMuted,
        accentInk = accentInk,
        isDarkPaper = dark,
    )
}

private fun invertHueForContrast(source: Color, onDarkPaper: Boolean): Color {
    val r = source.red
    val g = source.green
    val b = source.blue
    val cMax = max(r, max(g, b))
    val cMin = min(r, min(g, b))
    val delta = cMax - cMin
    if (delta < 0.08f) {
        return if (onDarkPaper) Color.White else Color.Black
    }
    var hue = when (cMax) {
        r -> ((g - b) / delta) % 6f
        g -> (b - r) / delta + 2f
        else -> (r - g) / delta + 4f
    } * 60f
    if (hue < 0f) hue += 360f
    val invertedHue = (hue + 180f) % 360f
    val sat = if (onDarkPaper) 0.55f else 0.72f
    val value = if (onDarkPaper) 0.98f else 0.48f
    return hsvToColor(invertedHue, sat, value)
}

private fun hsvToColor(h: Float, s: Float, v: Float): Color {
    val c = v * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = v - c
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(r1 + m, g1 + m, b1 + m, 1f)
}

/** Standard 4x4 Bayer ordered-dither threshold matrix normalized to (0, 1). */
private val BAYER_4X4 = floatArrayOf(
    0.5f / 16f, 8.5f / 16f, 2.5f / 16f, 10.5f / 16f,
    12.5f / 16f, 4.5f / 16f, 14.5f / 16f, 6.5f / 16f,
    3.5f / 16f, 11.5f / 16f, 1.5f / 16f, 9.5f / 16f,
    15.5f / 16f, 7.5f / 16f, 13.5f / 16f, 5.5f / 16f,
)

/**
 * Draws a crisp Bayer 4x4 ordered-dithered rectangle over [paperColor] using [inkColor] cells.
 * Allocation-free and fast enough for 165Hz frame pacing.
 */
internal inline fun DrawScope.drawBayerDitherRect(
    topLeft: Offset,
    size: Size,
    cellPx: Float,
    inkColor: Color,
    paperColor: Color,
    crossinline toneAt: (nx: Float, ny: Float) -> Float,
) {
    if (size.width <= 0f || size.height <= 0f || cellPx <= 0f) return
    drawRect(color = paperColor, topLeft = topLeft, size = size)
    val cols = ceil(size.width / cellPx).toInt().coerceAtLeast(1)
    val rows = ceil(size.height / cellPx).toInt().coerceAtLeast(1)
    val invCols = 1f / cols
    val invRows = 1f / rows
    for (row in 0 until rows) {
        val py = topLeft.y + row * cellPx
        val ch = min(cellPx, topLeft.y + size.height - py)
        if (ch <= 0f) continue
        val ny = (row + 0.5f) * invRows
        val bayerRow = (row and 3) shl 2
        for (col in 0 until cols) {
            val px = topLeft.x + col * cellPx
            val cw = min(cellPx, topLeft.x + size.width - px)
            if (cw <= 0f) continue
            val nx = (col + 0.5f) * invCols
            val threshold = BAYER_4X4[bayerRow or (col and 3)]
            if (toneAt(nx, ny) > threshold) {
                drawRect(
                    color = inkColor,
                    topLeft = Offset(px, py),
                    size = Size(cw, ch),
                )
            }
        }
    }
}

/**
 * Stipple-inspired tactile button with a solid opaque [paper] face, crisp [ink] border, and an
 * offset Bayer 4x4 dithered shadow behind it.
 */
@Composable
internal fun DitherShadowButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    highlighted: Boolean = false,
    depth: Dp = 4.dp,
    shape: Shape = adaptiveShape(14.dp),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    content: @Composable BoxScope.() -> Unit,
) {
    val contrast = LocalPlayerContrastTheme.current
    val pressed by interactionSource.collectIsPressedAsState()
    val sink by animateFloatAsState(
        targetValue = if (pressed && enabled) 1f else 0f,
        animationSpec = tween(durationMillis = 90),
        label = "ditherBtnSink",
    )
    val faceFill = if (highlighted) contrast.ink else contrast.paper
    val borderColor = contrast.ink
    val shadowInk = contrast.ink
    val shadowPaper = contrast.paper

    Box(
        modifier = modifier
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            ),
    ) {
        // Offset Bayer 4x4 dithered drop-shadow
        Box(
            Modifier
                .matchParentSize()
                .padding(start = depth, top = depth)
                .clip(shape)
                .drawBehind {
                    val cell = 2.5.dp.toPx().coerceAtLeast(2f)
                    drawBayerDitherRect(
                        topLeft = Offset.Zero,
                        size = size,
                        cellPx = cell,
                        inkColor = shadowInk,
                        paperColor = shadowPaper,
                    ) { _, _ -> if (enabled) 0.58f else 0.22f }
                },
        )
        // Solid opaque face that sinks into the shadow on press
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(end = depth, bottom = depth)
                .offset {
                    val px = (sink * depth.toPx()).roundToInt()
                    IntOffset(px, px)
                }
                .clip(shape)
                .background(faceFill)
                .border(1.5.dp, borderColor, shape),
            contentAlignment = Alignment.Center,
            content = content,
        )
    }
}

/**
 * Helper for Stipple-style Bayer wave tone used inside [ThinSlider] when rendering the
 * dithered timebar.
 */
internal fun stippleBarWaveTone(nx: Float, ny: Float, phase: Float, active: Boolean): Float {
    if (!active) return 0.92f
    val wave = sin((nx * 6f - phase * 2f) * PI.toFloat())
    return (0.70f + 0.26f * (0.5f + 0.5f * wave) + 0.04f * (1f - ny)).coerceIn(0f, 1f)
}

private const val DEFAULT_SCRAMBLE_CHARSET = "abcdefghijklmnopqrstuvwxyz0123456789#%&*"
private const val SCRAMBLES_PER_SECOND = 30f
private const val MIN_SCRAMBLE_TICKS = 8

/**
 * Computes [text] with unsettled letters replaced by deterministic characters from [charset].
 * The first `floor(progress * letters)` non-whitespace characters are settled in reading order.
 */
internal fun scrambleText(
    text: String,
    progress: Float,
    tick: Int,
    charset: String = DEFAULT_SCRAMBLE_CHARSET,
): String {
    if (charset.isEmpty() || progress >= 1f || text.isEmpty()) return text
    val letters = text.count { !it.isWhitespace() }
    val settled = floor(progress.coerceIn(0f, 1f) * letters).toInt()
    var seen = 0
    return buildString(text.length) {
        text.forEachIndexed { index, char ->
            if (char.isWhitespace()) {
                append(char)
            } else {
                append(
                    if (seen < settled) {
                        char
                    } else {
                        val h = ((index * 73856093) xor (tick * 19349663)).absoluteValue
                        charset[h % charset.length]
                    },
                )
                seen++
            }
        }
    }
}

/**
 * Remembers a Stipple-inspired scrambled string for [text] that flickers through random glyphs
 * and settles left-to-right whenever [trigger] changes.
 */
@Composable
internal fun rememberScrambledText(
    text: String,
    trigger: Any? = text,
    durationMillis: Int = 460,
    charset: String = DEFAULT_SCRAMBLE_CHARSET,
): String {
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val timeline = remember { Animatable(1f) }
    LaunchedEffect(trigger, text, durationMillis, reduceAnimation) {
        if (reduceAnimation || text.isEmpty()) {
            timeline.snapTo(1f)
        } else {
            timeline.snapTo(0f)
            timeline.animateTo(1f, tween(durationMillis = durationMillis, easing = LinearEasing))
        }
    }
    val ticks = (durationMillis / 1000f * SCRAMBLES_PER_SECOND).toInt().coerceAtLeast(MIN_SCRAMBLE_TICKS)
    val shown by remember(text, charset, ticks) {
        derivedStateOf {
            val p = timeline.value.coerceIn(0f, 1f)
            scrambleText(text, p, (p * ticks).toInt(), charset)
        }
    }
    return shown
}

/**
 * Stipple-inspired text that flickers through random characters and settles left-to-right into
 * [text] whenever [trigger] changes. Measures as the final [text] so layout never shifts.
 */
@Composable
internal fun DitherScrambleText(
    text: String,
    modifier: Modifier = Modifier,
    trigger: Any? = text,
    style: TextStyle = LocalTextStyle.current,
    color: Color = LocalPlayerContrastTheme.current.ink,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    durationMillis: Int = 460,
    charset: String = DEFAULT_SCRAMBLE_CHARSET,
) {
    val shown = rememberScrambledText(
        text = text,
        trigger = trigger,
        durationMillis = durationMillis,
        charset = charset,
    )
    Box(modifier) {
        Text(
            text = text,
            style = style,
            color = Color.Transparent,
            maxLines = maxLines,
            overflow = overflow,
        )
        Text(
            text = shown,
            style = style,
            color = color,
            maxLines = maxLines,
            overflow = overflow,
            modifier = Modifier
                .matchParentSize()
                .clipToBounds()
                .clearAndSetSemantics { }
                .wrapContentSize(Alignment.TopStart, unbounded = maxLines == 1),
        )
    }
}

/**
 * Animated Bayer 4x4 wave + radial ordered-dither field inspired by Stipple's `DitherBackground`.
 * Uses 100% opaque [paperColor] and [inkColor] cells (blending [inkColor] towards [paperColor]
 * by [inkStrength] for subtle backdrop readability without transparency).
 */
@Composable
internal fun DitherAnimatedWaveBackground(
    modifier: Modifier = Modifier,
    inkColor: Color = LocalPlayerContrastTheme.current.ink,
    paperColor: Color = LocalPlayerContrastTheme.current.paper,
    inkStrength: Float = 0.30f,
    cellSize: Dp = 3.5.dp,
    baseTone: Float = 0.16f,
    waveAmplitude: Float = 0.28f,
    animated: Boolean = true,
) {
    val reduceAnimation by PlayerSettings.reduceAnimation.collectAsStateWithLifecycle()
    val shouldAnimate = animated && !reduceAnimation
    val phase = if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "ditherWaveBg")
        val anim by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 6000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "ditherWavePhase",
        )
        anim
    } else {
        0.25f
    }
    val cellInk = lerp(paperColor.copy(alpha = 1f), inkColor.copy(alpha = 1f), inkStrength.coerceIn(0f, 1f))
    val solidPaper = paperColor.copy(alpha = 1f)

    Box(
        modifier = modifier.drawBehind {
            val cellPx = cellSize.toPx().coerceAtLeast(2.5f)
            drawBayerDitherRect(
                topLeft = Offset.Zero,
                size = size,
                cellPx = cellPx,
                inkColor = cellInk,
                paperColor = solidPaper,
            ) { nx, ny ->
                val dx = nx - 0.5f
                val dy = ny - 0.5f
                val dist = sqrt(dx * dx + dy * dy)
                val radial = 0.5f + 0.5f * sin((dist * 9f - phase * 2f) * PI.toFloat())
                val diag = 0.5f + 0.5f * sin((nx * 3.5f + ny * 2.5f + phase * 2f) * PI.toFloat())
                val edge = kotlin.math.abs(ny - 0.5f) * 2f
                (baseTone + waveAmplitude * (0.55f * radial + 0.45f * diag) + 0.14f * edge).coerceIn(0f, 1f)
            }
        },
    )
}
