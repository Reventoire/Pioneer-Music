package com.music.bitchord.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Active duotone ink/paper palette for Stipple Bayer 4x4 dithered controls and player surfaces.
 */
@Immutable
data class DuotonePalette(
    val primary: Color,
    val background: Color,
    val isCustomTheme: Boolean = false,
)

val LocalDuotoneTheme = staticCompositionLocalOf {
    DuotonePalette(
        primary = Color.White,
        background = Color.Black,
        isCustomTheme = false,
    )
}

/** Normalized 4x4 Bayer ordered-dither threshold matrix in `(0, 1)`. */
val BAYER_4X4_THRESHOLDS = floatArrayOf(
    0.5f / 16f, 8.5f / 16f, 2.5f / 16f, 10.5f / 16f,
    12.5f / 16f, 4.5f / 16f, 14.5f / 16f, 6.5f / 16f,
    3.5f / 16f, 11.5f / 16f, 1.5f / 16f, 9.5f / 16f,
    15.5f / 16f, 7.5f / 16f, 13.5f / 16f, 5.5f / 16f,
)

/**
 * Draws a uniform-tone Bayer 4x4 ordered-dithered fill over [paperColor] using [inkColor] cells.
 */
fun DrawScope.drawDitherFill(
    inkColor: Color,
    paperColor: Color,
    tone: Float = 0.5f,
    cellSize: Dp = 2.5.dp,
    topLeft: Offset = Offset.Zero,
    size: Size = this.size,
) {
    drawDitherFill(
        inkColor = inkColor,
        paperColor = paperColor,
        cellSize = cellSize,
        topLeft = topLeft,
        size = size,
    ) { _, _ -> tone }
}

/**
 * Draws a spatially varying Bayer 4x4 ordered-dithered fill over [paperColor] using [inkColor]
 * cells, sampling [toneAt] at normalized `(nx, ny)` coordinates in `0f..1f`.
 */
inline fun DrawScope.drawDitherFill(
    inkColor: Color,
    paperColor: Color,
    cellSize: Dp = 2.5.dp,
    topLeft: Offset = Offset.Zero,
    size: Size = this.size,
    crossinline toneAt: (nx: Float, ny: Float) -> Float,
) {
    if (size.width <= 0f || size.height <= 0f) return
    val cellPx = cellSize.toPx().coerceAtLeast(2f)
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
            val threshold = BAYER_4X4_THRESHOLDS[bayerRow or (col and 3)]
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
 * Material 3 tonal color roles derived from the active artwork's dominant hue and chroma.
 */
@Immutable
data class MaterialMatchedPalette(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val isAchromaticSeed: Boolean = false,
)

/**
 * Computes Material-style tonal UI colors from [artworkColors] while keeping OLED black
 * backgrounds intact when [isAmoled] is true and enforcing WCAG >= 4.5:1 contrast for
 * [MaterialMatchedPalette.primary] against [MaterialMatchedPalette.background].
 */
fun matchMaterialPaletteFromArtwork(
    artworkColors: List<Color>,
    darkTheme: Boolean,
    isAmoled: Boolean,
): MaterialMatchedPalette {
    var bestHue = 0f
    var bestSat = 0f
    var bestScore = -1f

    for (color in artworkColors) {
        val (h, s, l) = colorToHsl(color)
        val score = s * (1f - abs(l - 0.5f) * 0.65f)
        if (score > bestScore) {
            bestScore = score
            bestHue = h
            bestSat = s
        }
    }

    if (bestScore < 0.08f || artworkColors.isEmpty()) {
        return if (darkTheme) {
            val bg = if (isAmoled) Color.Black else Color(0xFF121215)
            val surf = if (isAmoled) Color.Black else Color(0xFF1B1B1F)
            val surfVar = if (isAmoled) Color(0xFF0E0E10) else Color(0xFF27272C)
            MaterialMatchedPalette(
                primary = Color.White,
                onPrimary = Color.Black,
                primaryContainer = Color(0xFF2A2A30),
                onPrimaryContainer = Color(0xFFF2F2F5),
                secondary = Color(0xFFD0D0D8),
                background = bg,
                surface = surf,
                surfaceVariant = surfVar,
                onSurfaceVariant = Color(0xFF9A9AA2),
                outline = Color(if (isAmoled) 0xFF262629 else 0xFF34343B),
                isAchromaticSeed = true,
            )
        } else {
            MaterialMatchedPalette(
                primary = Color.Black,
                onPrimary = Color.White,
                primaryContainer = Color(0xFFE6E6EC),
                onPrimaryContainer = Color(0xFF141418),
                secondary = Color(0xFF3E3E46),
                background = Color.White,
                surface = Color(0xFFF7F7F9),
                surfaceVariant = Color(0xFFEEEEF2),
                onSurfaceVariant = Color(0xFF6E6E73),
                outline = Color(0xFFE0E0E6),
                isAchromaticSeed = true,
            )
        }
    }

    val chroma = bestSat.coerceIn(0.45f, 0.88f)
    return if (darkTheme) {
        val bg = if (isAmoled) Color.Black else hslToColor(bestHue, (chroma * 0.22f).coerceAtMost(0.18f), 0.06f)
        val surf = if (isAmoled) Color.Black else hslToColor(bestHue, (chroma * 0.20f).coerceAtMost(0.16f), 0.09f)
        val surfVar = if (isAmoled) {
            hslToColor(bestHue, (chroma * 0.25f).coerceAtMost(0.20f), 0.08f)
        } else {
            hslToColor(bestHue, (chroma * 0.22f).coerceAtMost(0.20f), 0.15f)
        }
        val primary = ensureContrast(
            hue = bestHue,
            sat = chroma.coerceIn(0.55f, 0.85f),
            initialLightness = 0.78f,
            against = bg,
            moveLighter = true,
        )
        MaterialMatchedPalette(
            primary = primary,
            onPrimary = hslToColor(bestHue, (chroma * 0.65f).coerceAtMost(0.55f), 0.14f),
            primaryContainer = hslToColor(bestHue, (chroma * 0.55f).coerceAtMost(0.50f), 0.24f),
            onPrimaryContainer = hslToColor(bestHue, (chroma * 0.45f).coerceAtMost(0.45f), 0.90f),
            secondary = hslToColor((bestHue + 28f) % 360f, (chroma * 0.60f).coerceAtMost(0.65f), 0.74f),
            background = bg,
            surface = surf,
            surfaceVariant = surfVar,
            onSurfaceVariant = hslToColor(bestHue, (chroma * 0.20f).coerceAtMost(0.18f), 0.70f),
            outline = hslToColor(bestHue, (chroma * 0.35f).coerceAtMost(0.30f), if (isAmoled) 0.22f else 0.28f),
            isAchromaticSeed = false,
        )
    } else {
        val bg = hslToColor(bestHue, (chroma * 0.14f).coerceAtMost(0.10f), 0.985f)
        val primary = ensureContrast(
            hue = bestHue,
            sat = chroma.coerceIn(0.58f, 0.88f),
            initialLightness = 0.38f,
            against = bg,
            moveLighter = false,
        )
        MaterialMatchedPalette(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = hslToColor(bestHue, (chroma * 0.45f).coerceAtMost(0.45f), 0.90f),
            onPrimaryContainer = hslToColor(bestHue, (chroma * 0.65f).coerceAtMost(0.55f), 0.14f),
            secondary = hslToColor((bestHue + 28f) % 360f, (chroma * 0.55f).coerceAtMost(0.60f), 0.44f),
            background = bg,
            surface = hslToColor(bestHue, (chroma * 0.18f).coerceAtMost(0.12f), 0.96f),
            surfaceVariant = hslToColor(bestHue, (chroma * 0.22f).coerceAtMost(0.16f), 0.91f),
            onSurfaceVariant = hslToColor(bestHue, (chroma * 0.20f).coerceAtMost(0.18f), 0.42f),
            outline = hslToColor(bestHue, (chroma * 0.25f).coerceAtMost(0.22f), 0.78f),
            isAchromaticSeed = false,
        )
    }
}

private fun ensureContrast(
    hue: Float,
    sat: Float,
    initialLightness: Float,
    against: Color,
    moveLighter: Boolean,
    minContrast: Float = 4.5f,
): Color {
    var l = initialLightness
    var candidate = hslToColor(hue, sat, l)
    repeat(12) {
        if (wcagContrastRatio(candidate, against) >= minContrast) return candidate
        l = if (moveLighter) (l + 0.03f).coerceAtMost(0.96f) else (l - 0.03f).coerceAtLeast(0.10f)
        candidate = hslToColor(hue, sat, l)
    }
    return candidate
}

fun wcagContrastRatio(a: Color, b: Color): Float {
    val la = a.luminance()
    val lb = b.luminance()
    val hi = max(la, lb)
    val lo = min(la, lb)
    return (hi + 0.05f) / (lo + 0.05f)
}

internal fun colorToHsl(color: Color): Triple<Float, Float, Float> {
    val r = color.red
    val g = color.green
    val b = color.blue
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val l = (maxC + minC) * 0.5f
    val d = maxC - minC
    if (d <= 1e-5f) return Triple(0f, 0f, l)
    val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
    val rawHue = when (maxC) {
        r -> (g - b) / d + (if (g < b) 6f else 0f)
        g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    }
    return Triple((rawHue * 60f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

internal fun hslToColor(hue: Float, sat: Float, light: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = sat.coerceIn(0f, 1f)
    val l = light.coerceIn(0f, 1f)
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c * 0.5f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f,
    )
}
