package com.music.bitchord.pioneer.shell

import androidx.compose.runtime.Immutable
import com.music.bitchord.data.model.BrowseType
import kotlin.math.ceil

/**
 * Top-level pages of the Pioneer-Music 3-hub horizontal swipe shell, centered on [HOME].
 */
enum class PioneerHub(val pageIndex: Int) {
    DISCOVER(0),
    HOME(1),
    LIBRARY(2);

    /** Hub immediately to the left of this page, or `null` at the left edge. */
    val leftAdjacent: PioneerHub?
        get() = when (this) {
            DISCOVER -> null
            HOME -> DISCOVER
            LIBRARY -> HOME
        }

    /** Hub immediately to the right of this page, or `null` at the right edge. */
    val rightAdjacent: PioneerHub?
        get() = when (this) {
            DISCOVER -> HOME
            HOME -> LIBRARY
            LIBRARY -> null
        }

    companion object {
        val Default: PioneerHub = HOME

        fun fromIndex(index: Int): PioneerHub =
            entries.firstOrNull { it.pageIndex == index } ?: Default
    }
}

/**
 * Display metadata for a user-pinned collection (playlist, album, artist, mix, or local folder)
 * rendered on [PinnedHomeScreen].
 */
@Immutable
data class PinnedCardItem(
    val browseId: String,
    val title: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null,
    val type: BrowseType = BrowseType.PLAYLIST,
)

/**
 * Viewport-fitted grid geometry computed by [computePinnedGridLayout] so [PinnedHomeScreen]
 * fills all available space without overflowing or scrolling vertically.
 */
@Immutable
data class PinnedGridSpec(
    val columns: Int,
    val rows: Int,
    val maxVisibleItems: Int,
    val cardWidthDp: Float,
    val cardHeightDp: Float,
)

private const val NARROW_WIDTH_THRESHOLD_DP = 360f
private const val MAX_GRID_ROWS = 3

/**
 * Solves an adaptive 2- or 3-column grid geometry strictly bounded inside
 * `[availableWidthDp] x [availableHeightDp]` so [PinnedHomeScreen] never overflows or scrolls.
 *
 * - Chooses **2 columns** for `<= 4` items or narrow (`< 360dp`) widths.
 * - Chooses **3 columns** for `>= 5` items when width `>= 360dp`.
 * - Fits up to `3` rows respecting [minCardHeightDp] and [availableHeightDp].
 */
fun computePinnedGridLayout(
    availableWidthDp: Float,
    availableHeightDp: Float,
    itemCount: Int,
    horizontalMarginDp: Float = 16f,
    spacingDp: Float = 12f,
    minCardHeightDp: Float = 128f,
): PinnedGridSpec {
    val safeWidth = if (availableWidthDp.isFinite()) availableWidthDp.coerceAtLeast(0f) else 0f
    val safeHeight = if (availableHeightDp.isFinite()) availableHeightDp.coerceAtLeast(0f) else 0f
    val safeMargin = if (horizontalMarginDp.isFinite()) horizontalMarginDp.coerceAtLeast(0f) else 0f
    val safeSpacing = if (spacingDp.isFinite()) spacingDp.coerceAtLeast(0f) else 0f
    val safeMinHeight = if (minCardHeightDp.isFinite()) minCardHeightDp.coerceAtLeast(1f) else 128f

    val columns = if (safeWidth < NARROW_WIDTH_THRESHOLD_DP || itemCount <= 4) 2 else 3
    val innerWidth = (safeWidth - 2f * safeMargin).coerceAtLeast(0f)
    val cardWidthDp = ((innerWidth - safeSpacing * (columns - 1)) / columns).coerceAtLeast(0f)

    if (itemCount <= 0 || safeHeight <= 0f) {
        return PinnedGridSpec(
            columns = columns,
            rows = 1,
            maxVisibleItems = columns,
            cardWidthDp = cardWidthDp,
            cardHeightDp = safeHeight,
        )
    }

    val maxRowsByHeight = ((safeHeight + safeSpacing) / (safeMinHeight + safeSpacing))
        .toInt()
        .coerceIn(1, MAX_GRID_ROWS)
    val neededRows = ceil(itemCount / columns.toDouble())
        .toInt()
        .coerceIn(1, MAX_GRID_ROWS)
    val rows = minOf(neededRows, maxRowsByHeight).coerceAtLeast(1)

    val cardHeightDp = ((safeHeight - safeSpacing * (rows - 1)) / rows).coerceAtLeast(0f)
    return PinnedGridSpec(
        columns = columns,
        rows = rows,
        maxVisibleItems = columns * rows,
        cardWidthDp = cardWidthDp,
        cardHeightDp = cardHeightDp,
    )
}
