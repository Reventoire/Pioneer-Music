package com.music.bitchord.pioneer.shell

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.KeyedMix
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.pioneer.context.ContextProfile
import com.music.bitchord.pioneer.context.icon
import com.music.bitchord.pioneer.context.label
import com.music.bitchord.pioneer.graphics.InkSurface
import com.music.bitchord.pioneer.graphics.inkSurface
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.contextClick
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.screens.ReplayYearBadge
import com.music.bitchord.ui.screens.StippleDitherButton
import com.music.bitchord.ui.theme.LocalDuotoneTheme
import com.music.bitchord.ui.theme.LocalIsAmoled
import com.music.bitchord.ui.theme.adaptiveCircleShape
import com.music.bitchord.ui.theme.adaptivePillShape
import com.music.bitchord.ui.theme.adaptiveShape
import com.music.bitchord.ui.theme.drawDitherFill

private val PINNED_GRID_SPACING = 10.dp
private const val HOME_CARD_LABEL_HEIGHT_DP = 46f
private const val HOME_CARD_MIN_SQUARE_DP = 56f
private const val NARROW_GRID_WIDTH_THRESHOLD_DP = 360f
private const val WIDE_GRID_WIDTH_THRESHOLD_DP = 520f

/**
 * Unified card model for [PinnedHomeScreen]: user-pinned items sit first, followed by
 * BitChord's native "For You" suggestions filling any remaining slots (or the entire grid).
 */
@Immutable
sealed interface HomeGridEntry {
    val key: String
    val title: String
    val subtitle: String
    val thumbnailUrl: String?
    val isPinned: Boolean

    @Immutable
    data class Pinned(val item: PinnedCardItem) : HomeGridEntry {
        override val key: String get() = "pinned:${item.browseId}"
        override val title: String get() = item.title
        override val subtitle: String get() = item.subtitle
        override val thumbnailUrl: String? get() = item.thumbnailUrl
        override val isPinned: Boolean get() = true
    }

    @Immutable
    data class ForYou(
        val item: ShelfItem,
        val shelfTitle: String,
    ) : HomeGridEntry {
        override val key: String get() = "foryou:${item.browseId ?: item.videoId ?: item.title}"
        override val title: String get() = item.title
        override val subtitle: String get() = item.subtitle.ifBlank { shelfTitle }
        override val thumbnailUrl: String? get() = item.thumbnailUrl
        override val isPinned: Boolean get() = false
    }
}

/**
 * Combines [pinnedItems] at the start with deduplicated "For You" suggestions from [homeShelves]
 * and [mixes] so the Home grid is always homogeneously populated.
 */
internal fun buildHomeGridEntries(
    pinnedItems: List<PinnedCardItem>,
    homeShelves: List<HomeShelf>,
    mixes: List<KeyedMix>,
): List<HomeGridEntry> {
    val entries = ArrayList<HomeGridEntry>(pinnedItems.size + 18)
    val seenBrowseIds = HashSet<String>()
    val seenVideoIds = HashSet<String>()

    for (pinned in pinnedItems) {
        entries += HomeGridEntry.Pinned(pinned)
        if (pinned.browseId.isNotBlank()) {
            seenBrowseIds += pinned.browseId
            seenBrowseIds += pinned.browseId.removePrefix("VL")
        }
    }

    fun tryAddForYou(item: ShelfItem, shelfTitle: String) {
        if (item.title.isBlank()) return
        val browseId = item.browseId?.takeIf { it.isNotBlank() }
        val videoId = item.videoId?.takeIf { it.isNotBlank() }
        if (browseId == null && videoId == null) return
        if (browseId != null) {
            val normalized = browseId.removePrefix("VL")
            if (browseId in seenBrowseIds || normalized in seenBrowseIds) return
            seenBrowseIds += browseId
            seenBrowseIds += normalized
        }
        if (videoId != null && !seenVideoIds.add(videoId)) return
        entries += HomeGridEntry.ForYou(item = item, shelfTitle = shelfTitle)
    }

    for (shelf in homeShelves) {
        for (item in shelf.items) {
            tryAddForYou(item, shelf.title)
        }
    }
    for (mix in mixes) {
        tryAddForYou(mix.item, "Mixed for you")
    }
    return entries
}

/**
 * Computes a strictly square (1:1 cover) homogeneous grid geometry bounded inside
 * `[availableWidthDp] x [availableHeightDp]` for [targetRows] (`2` or `3`) rows per page.
 */
internal fun computeSquareHomeGridLayout(
    availableWidthDp: Float,
    availableHeightDp: Float,
    targetRows: Int,
    horizontalMarginDp: Float = 16f,
    spacingDp: Float = 12f,
    labelHeightDp: Float = HOME_CARD_LABEL_HEIGHT_DP,
): PinnedGridSpec {
    val safeWidth = if (availableWidthDp.isFinite()) availableWidthDp.coerceAtLeast(0f) else 0f
    val safeHeight = if (availableHeightDp.isFinite()) availableHeightDp.coerceAtLeast(0f) else 0f
    val safeMargin = if (horizontalMarginDp.isFinite()) horizontalMarginDp.coerceAtLeast(0f) else 0f
    val safeSpacing = if (spacingDp.isFinite()) spacingDp.coerceAtLeast(0f) else 0f
    val rows = targetRows.coerceIn(2, 4)

    val columns = when {
        safeWidth < NARROW_GRID_WIDTH_THRESHOLD_DP -> 2
        rows >= 3 -> 3
        safeWidth >= WIDE_GRID_WIDTH_THRESHOLD_DP -> 3
        else -> 2
    }

    val innerWidth = (safeWidth - 2f * safeMargin).coerceAtLeast(0f)
    val maxSquareByWidth = ((innerWidth - safeSpacing * (columns - 1)) / columns).coerceAtLeast(0f)
    val maxCardHeightByHeight = ((safeHeight - safeSpacing * (rows - 1)) / rows).coerceAtLeast(0f)
    val maxSquareByHeight = (maxCardHeightByHeight - labelHeightDp).coerceAtLeast(HOME_CARD_MIN_SQUARE_DP)
    val squareSizeDp = minOf(maxSquareByWidth, maxSquareByHeight).coerceAtLeast(0f)
    val cardHeightDp = (squareSizeDp + labelHeightDp).coerceAtMost(maxCardHeightByHeight.coerceAtLeast(squareSizeDp))

    return PinnedGridSpec(
        columns = columns,
        rows = rows,
        maxVisibleItems = columns * rows,
        cardWidthDp = squareSizeDp,
        cardHeightDp = cardHeightDp,
    )
}

/**
 * Center hub (`Page 1`) of Pioneer-Music: a strictly non-scrolling, single-viewport Home grid.
 *
 * Displays the wordmark + optional [replayYear] pill, a compact First-Glance quick-resume bar
 * when [currentSong] is active/last-played, and a homogeneous square-card grid (2 or 3 rows per
 * page via [homeGridRows]) with pinned items first and native "For You" suggestions filling the
 * remaining slots.
 */
@Composable
fun PinnedHomeScreen(
    pinnedItems: List<PinnedCardItem>,
    homeShelves: List<HomeShelf> = emptyList(),
    mixes: List<KeyedMix> = emptyList(),
    homeGridRows: Int = 2,
    currentSong: Song?,
    isPlaying: Boolean,
    signedIn: Boolean,
    contentPadding: PaddingValues,
    onPinnedClick: (PinnedCardItem) -> Unit,
    onPinnedLongPress: (PinnedCardItem) -> Unit,
    onForYouClick: (ShelfItem, String) -> Unit = { _, _ -> },
    onForYouLongPress: (ShelfItem) -> Unit = {},
    onResumeCurrentOrQuickPlay: () -> Unit,
    onBrowseLibrary: () -> Unit,
    onSignIn: () -> Unit,
    replayYear: ReplayYearBadge? = null,
    activeContextProfile: ContextProfile? = null,
    isContextPrewarmed: Boolean = false,
    isContextPrewarming: Boolean = false,
    onPlayContextProfile: (ContextProfile) -> Unit = {},
    onOpenContextProfiles: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val topInset = contentPadding.calculateTopPadding()
    val bottomInset = contentPadding.calculateBottomPadding()
    val gridEntries = remember(pinnedItems, homeShelves, mixes) {
        buildHomeGridEntries(pinnedItems, homeShelves, mixes)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = topInset, bottom = bottomInset),
    ) {
        if (activeContextProfile != null) {
            ActiveContextProfileCard(
                profile = activeContextProfile,
                isPrewarmed = isContextPrewarmed,
                isPrewarming = isContextPrewarming,
                onPlay = { onPlayContextProfile(activeContextProfile) },
                onClick = onOpenContextProfiles,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = PAGE_GUTTER)
                    .padding(bottom = 12.dp),
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            if (gridEntries.isEmpty()) {
                PinnedEmptyState(
                    signedIn = signedIn,
                    onBrowseLibrary = onBrowseLibrary,
                    onSignIn = onSignIn,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = PAGE_GUTTER),
                )
            } else {
                val widthDp = maxWidth.value
                val heightDp = maxHeight.value

                val gridSpec = remember(widthDp, heightDp, homeGridRows) {
                    val verticalRows = if (homeGridRows >= 3) 4 else homeGridRows
                    computeSquareHomeGridLayout(
                        availableWidthDp = widthDp,
                        availableHeightDp = heightDp,
                        targetRows = verticalRows,
                        horizontalMarginDp = PAGE_GUTTER.value,
                        spacingDp = PINNED_GRID_SPACING.value,
                    )
                }

                val rows = remember(gridEntries, gridSpec.columns) {
                    gridEntries.chunked(gridSpec.columns)
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = PAGE_GUTTER),
                    verticalArrangement = Arrangement.spacedBy(PINNED_GRID_SPACING),
                    contentPadding = PaddingValues(bottom = 8.dp),
                ) {
                    items(
                        items = rows,
                        key = { rowItems -> rowItems.firstOrNull()?.key ?: "" },
                    ) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(PINNED_GRID_SPACING),
                        ) {
                            rowItems.forEach { entry ->
                                HomeGridCard(
                                    entry = entry,
                                    artHeight = gridSpec.cardWidthDp.dp,
                                    onClick = {
                                        when (entry) {
                                            is HomeGridEntry.Pinned -> onPinnedClick(entry.item)
                                            is HomeGridEntry.ForYou -> onForYouClick(entry.item, entry.shelfTitle)
                                        }
                                    },
                                    onLongPress = {
                                        when (entry) {
                                            is HomeGridEntry.Pinned -> onPinnedLongPress(entry.item)
                                            is HomeGridEntry.ForYou -> onForYouLongPress(entry.item)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(gridSpec.cardHeightDp.dp),
                                )
                            }
                            repeat(gridSpec.columns - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveContextProfileCard(
    profile: ContextProfile,
    isPrewarmed: Boolean,
    isPrewarming: Boolean,
    onPlay: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val duotone = LocalDuotoneTheme.current
    val isAmoled = LocalIsAmoled.current
    val shape = adaptiveShape(18.dp)
    val pillShape = adaptivePillShape()
    val ink = if (duotone.isCustomTheme) duotone.primary else MaterialTheme.colorScheme.primary
    val paper = when {
        duotone.isCustomTheme -> duotone.background
        isAmoled -> Color.Black
        else -> MaterialTheme.colorScheme.surface
    }
    val containerColor = paper
    val contentColor = if (duotone.isCustomTheme) duotone.primary else MaterialTheme.colorScheme.onBackground
    val mutedContentColor = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .padding(end = 3.dp, bottom = 3.dp)
            .drawBehind {
                val shadowOffset = 3.dp.toPx()
                drawDitherFill(
                    inkColor = ink,
                    paperColor = paper,
                    tone = 0.42f,
                    cellSize = 2.dp,
                    topLeft = Offset(shadowOffset, shadowOffset),
                    size = size,
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(containerColor)
                .border(1.5.dp, ink, shape)
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(adaptiveShape(12.dp))
                    .background(paper)
                    .border(1.dp, ink.copy(alpha = 0.7f), adaptiveShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = profile.endpointType.icon(),
                    contentDescription = profile.endpointType.label(),
                    tint = ink,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = profile.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    val statusLabel = when {
                        isPrewarming -> "Warming…"
                        isPrewarmed -> "Pre-warmed"
                        else -> profile.endpointType.label()
                    }
                    Row(
                        modifier = Modifier
                            .clip(pillShape)
                            .background(paper)
                            .border(1.dp, ink.copy(alpha = 0.55f), pillShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        if (isPrewarmed || isPrewarming) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = ink,
                                modifier = Modifier.size(11.dp),
                            )
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = ink,
                            maxLines = 1,
                        )
                    }
                }

                val targetLine = profile.targetTitle.takeIf { it.isNotBlank() }
                    ?: profile.deviceName.takeIf { it.isNotBlank() }
                    ?: "Tap to configure mix"
                Text(
                    text = targetLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = mutedContentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            StippleDitherButton(
                onClick = onPlay,
                primary = true,
                shape = adaptiveShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play ${profile.name}",
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "Play",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun HomeGridPage(
    items: List<HomeGridEntry>,
    gridSpec: PinnedGridSpec,
    onPinnedClick: (PinnedCardItem) -> Unit,
    onPinnedLongPress: (PinnedCardItem) -> Unit,
    onForYouClick: (ShelfItem, String) -> Unit,
    onForYouLongPress: (ShelfItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = remember(items, gridSpec.columns) {
        items.chunked(gridSpec.columns)
    }
    Column(
        modifier = modifier.padding(horizontal = PAGE_GUTTER),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(PINNED_GRID_SPACING, Alignment.CenterVertically),
    ) {
        rows.forEach { rowItems ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(PINNED_GRID_SPACING),
            ) {
                rowItems.forEach { entry ->
                    HomeGridCard(
                        entry = entry,
                        artHeight = gridSpec.cardWidthDp.dp,
                        onClick = {
                            when (entry) {
                                is HomeGridEntry.Pinned -> onPinnedClick(entry.item)
                                is HomeGridEntry.ForYou -> onForYouClick(entry.item, entry.shelfTitle)
                            }
                        },
                        onLongPress = {
                            when (entry) {
                                is HomeGridEntry.Pinned -> onPinnedLongPress(entry.item)
                                is HomeGridEntry.ForYou -> onForYouLongPress(entry.item)
                            }
                        },
                        modifier = Modifier
                            .width(gridSpec.cardWidthDp.dp)
                            .height(gridSpec.cardHeightDp.dp),
                    )
                }
                repeat(gridSpec.columns - rowItems.size) {
                    Spacer(Modifier.width(gridSpec.cardWidthDp.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeGridCard(
    entry: HomeGridEntry,
    artHeight: Dp,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = adaptiveShape(16.dp)
    val isAmoled = LocalIsAmoled.current
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (isAmoled) Color.Black else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .then(
                if (isAmoled) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, shape)
                else Modifier.thumbnailBorder(shape),
            )
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
            .contextClick(onLongPress),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(artHeight)
                .background(if (isAmoled) Color.Black else MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            if (!entry.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = entry.thumbnailUrl.artworkAt(CARD_ART_PX),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .inkSurface(InkSurface.COVER, revealKey = null),
                )
            } else {
                Icon(
                    imageVector = BitChordIcons.TabLibrary,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (entry.isPinned) {
                    Icon(
                        imageVector = BitChordIcons.Pin,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (entry.subtitle.isNotBlank()) {
                Text(
                    text = entry.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun PinnedEmptyState(
    signedIn: Boolean,
    onBrowseLibrary: () -> Unit,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = adaptiveShape(22.dp)
    val isAmoled = LocalIsAmoled.current
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (isAmoled) Color.Black else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .then(
                    if (isAmoled) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, shape)
                    else Modifier.thumbnailBorder(shape),
                )
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(adaptiveCircleShape())
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = BitChordIcons.Pin,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp),
                )
            }
            Text(
                text = "Pin your essentials",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "Long-press any playlist, album, artist, or mix to pin it here for instant one-tap launch.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StippleDitherButton(
                    onClick = onBrowseLibrary,
                    primary = true,
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Open Library",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (!signedIn) {
                    StippleDitherButton(
                        onClick = onSignIn,
                        primary = false,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "Sign in",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
