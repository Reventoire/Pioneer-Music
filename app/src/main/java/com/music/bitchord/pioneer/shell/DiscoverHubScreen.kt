package com.music.bitchord.pioneer.shell

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import coil3.compose.AsyncImage
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.KeyedMix
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchHistoryEntity
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.pioneer.graphics.InkSurface
import com.music.bitchord.pioneer.graphics.inkSurface
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.retry
import com.music.bitchord.sharedui.resources.search_hint
import com.music.bitchord.ui.components.MessageState
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.PullToRefresh
import com.music.bitchord.ui.components.SHELF_CARD_WIDTH
import com.music.bitchord.ui.components.ShelfRow
import com.music.bitchord.ui.components.ShimmerBox
import com.music.bitchord.ui.components.SignInBanner
import com.music.bitchord.ui.components.contextClick
import com.music.bitchord.ui.components.longPressMenuClickable
import com.music.bitchord.ui.components.thumbnailBorder
import com.music.bitchord.ui.screens.MOOD_CARD_ASPECT
import com.music.bitchord.ui.screens.MoodGenrePlaylistsScreen
import com.music.bitchord.ui.screens.MoodGenreSleeve
import com.music.bitchord.ui.screens.SearchScreen
import com.music.bitchord.ui.theme.LocalDuotoneTheme
import com.music.bitchord.ui.theme.LocalIsAmoled
import com.music.bitchord.ui.theme.adaptiveShape
import com.music.bitchord.ui.theme.drawDitherFill
import org.jetbrains.compose.resources.stringResource

private val MOOD_SPACING = 12.dp
private val MOOD_MIN_CARD_WIDTH = 220.dp
private const val MOOD_MAX_COLUMNS = 6

/**
 * Left hub (`Page 0`) of Pioneer-Music: unifies **Search**, **Radio & Mixes**, and
 * **Explore Moods & Genres** into a single cohesive discovery page.
 *
 * - When [query] is non-blank or [searchActive] is `true`, delegates to [SearchScreen] with full
 *   typeahead, history, filters, and [sourceSwitcher].
 * - When browsing and [selectedMoodGenre] is non-null, renders [MoodGenrePlaylistsScreen].
 * - Otherwise renders a unified feed containing an inline Search trigger, horizontal **Radio & Mixes**
 *   carousel, and **Explore Moods & Genres** grid.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverHubScreen(
    // ---- Search state & callbacks ----
    query: String,
    onQueryChange: (String) -> Unit,
    searchActive: Boolean = false,
    onActivateSearch: (() -> Unit)? = null,
    filter: SearchFilter,
    currentSong: Song?,
    isPlaying: Boolean,
    onFilterChange: (SearchFilter) -> Unit,
    results: UiState<List<SearchResult>>?,
    loadingMore: Boolean,
    onLoadMore: () -> Unit,
    searchListState: LazyListState,
    scrollResetTrigger: Int,
    focusRequested: Boolean,
    onFocusHandled: () -> Unit,
    onSongClick: (List<Song>, Int) -> Unit,
    onSongLongPress: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onTopResultPlay: (Song) -> Unit,
    onTopResultPlaylist: (Song) -> Unit,
    onBrowseClick: (BrowseItem) -> Unit,
    onBrowseLongPress: ((BrowseItem) -> Unit)? = null,
    history: List<SearchHistoryEntity>,
    suggestions: List<String>,
    typeaheadResults: List<SearchResult>,
    onSubmit: () -> Unit,
    onSuggestionClick: (String) -> Unit,
    onHistoryClick: (SearchHistoryEntity) -> Unit,
    onHistoryRemove: (String) -> Unit,
    onHistoryClear: () -> Unit,
    onTypeaheadLongPress: ((Song) -> Unit)? = null,
    showSearchField: Boolean = true,
    searchingLibrary: Boolean = false,
    searchingAddons: Boolean = false,
    addonResults: UiState<List<Song>>? = null,
    isBlocked: (Song) -> Boolean = { false },
    onBlockedSongClick: (Song) -> Unit = {},
    addonHistory: List<String> = emptyList(),
    onAddonHistoryClick: (String) -> Unit = {},
    onAddonHistoryRemove: (String) -> Unit = {},
    onAddonHistoryClear: () -> Unit = {},
    libraryResults: UiState<List<Song>>? = null,
    onLibrarySongClick: (List<Song>, Int) -> Unit = onSongClick,
    sourceSwitcher: (@Composable () -> Unit)? = null,
    // ---- Radio / Mixes state & callbacks ----
    mixesState: UiState<List<KeyedMix>>,
    signedIn: Boolean,
    onMixClick: (ShelfItem) -> Unit,
    onMixLongPress: ((ShelfItem) -> Unit)? = null,
    onMixRetry: () -> Unit,
    onSignIn: () -> Unit,
    // ---- Explore state & callbacks ----
    exploreState: UiState<List<MoodGenreSection>>,
    selectedMoodGenre: MoodGenre?,
    moodGenreShelves: UiState<List<HomeShelf>>,
    onCategoryClick: (MoodGenre) -> Unit,
    onMoodGenreItemClick: (ShelfItem) -> Unit,
    onExploreRetry: () -> Unit,
    onMoodGenreRetry: () -> Unit,
    // ---- Shared container state ----
    listState: LazyListState,
    pullState: PullToRefreshState,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    contentPadding: PaddingValues,
    topPadding: Dp,
    moodGenreListState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier,
) {
    when {
        query.isNotBlank() || searchActive -> {
            SearchScreen(
                query = query,
                onQueryChange = onQueryChange,
                filter = filter,
                currentSong = currentSong,
                isPlaying = isPlaying,
                onFilterChange = onFilterChange,
                results = results,
                loadingMore = loadingMore,
                onLoadMore = onLoadMore,
                listState = searchListState,
                scrollResetTrigger = scrollResetTrigger,
                focusRequested = focusRequested,
                onFocusHandled = onFocusHandled,
                onSongClick = onSongClick,
                onSongLongPress = onSongLongPress,
                onSongSwipe = onSongSwipe,
                onTopResultPlay = onTopResultPlay,
                onTopResultPlaylist = onTopResultPlaylist,
                onBrowseClick = onBrowseClick,
                onBrowseLongPress = onBrowseLongPress,
                history = history,
                suggestions = suggestions,
                typeaheadResults = typeaheadResults,
                onSubmit = onSubmit,
                onSuggestionClick = onSuggestionClick,
                onHistoryClick = onHistoryClick,
                onHistoryRemove = onHistoryRemove,
                onHistoryClear = onHistoryClear,
                onTypeaheadLongPress = onTypeaheadLongPress,
                modifier = modifier,
                contentPadding = contentPadding,
                topPadding = topPadding,
                showField = showSearchField,
                searchingLibrary = searchingLibrary,
                searchingAddons = searchingAddons,
                addonResults = addonResults,
                isBlocked = isBlocked,
                onBlockedSongClick = onBlockedSongClick,
                addonHistory = addonHistory,
                onAddonHistoryClick = onAddonHistoryClick,
                onAddonHistoryRemove = onAddonHistoryRemove,
                onAddonHistoryClear = onAddonHistoryClear,
                libraryResults = libraryResults,
                onLibrarySongClick = onLibrarySongClick,
                sourceSwitcher = sourceSwitcher,
            )
        }

        selectedMoodGenre != null -> {
            MoodGenrePlaylistsScreen(
                title = selectedMoodGenre.title,
                state = moodGenreShelves,
                listState = moodGenreListState,
                onItemClick = onMoodGenreItemClick,
                onRetry = onMoodGenreRetry,
                contentPadding = contentPadding,
                modifier = modifier,
            )
        }

        else -> {
            PullToRefresh(
                refreshing = refreshing,
                onRefresh = onRefresh,
                state = pullState,
                modifier = modifier,
            ) {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val moodColumns = remember(maxWidth) {
                        val row = maxWidth - PAGE_GUTTER * 2
                        ((row + MOOD_SPACING) / (MOOD_MIN_CARD_WIDTH + MOOD_SPACING))
                            .toInt()
                            .coerceIn(2, MOOD_MAX_COLUMNS)
                    }
                    val moodRows = remember(exploreState, moodColumns) {
                        (exploreState as? UiState.Success)?.data
                            ?.flatMap(MoodGenreSection::items)
                            ?.distinctBy { it.browseId to it.params }
                            ?.chunked(moodColumns)
                            .orEmpty()
                    }
                    val mixItems = remember(mixesState) {
                        (mixesState as? UiState.Success)?.data
                            ?.map { it.item }
                            ?.distinctBy { it.browseId ?: it.title }
                            .orEmpty()
                    }

                    val moodCardShape = adaptiveShape(18.dp)
                    LazyColumn(
                        state = listState,
                        contentPadding = contentPadding,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (onActivateSearch != null) {
                            item(key = "discover-search-pill") {
                                DiscoverSearchPill(
                                    placeholder = stringResource(Res.string.search_hint),
                                    onClick = onActivateSearch,
                                    modifier = Modifier
                                        .padding(horizontal = PAGE_GUTTER)
                                        .padding(bottom = 18.dp),
                                )
                            }
                        }

                        item(key = "radio-header") {
                            DiscoverSectionHeader(
                                title = "Radio & Mixes",
                                subtitle = "Personalized stations for you",
                            )
                        }

                        if (!signedIn) {
                            item(key = "radio-signin") {
                                SignInBanner(
                                    onSignIn = onSignIn,
                                    modifier = Modifier.padding(bottom = 16.dp),
                                )
                            }
                        } else {
                            when (mixesState) {
                                is UiState.Loading -> item(key = "radio-loading") {
                                    MixesLoadingRow()
                                }
                                is UiState.Error -> item(key = "radio-error") {
                                    MessageState(
                                        message = mixesState.message,
                                        actionLabel = stringResource(Res.string.retry),
                                        onAction = onMixRetry,
                                    )
                                }
                                is UiState.Success -> {
                                    if (mixItems.isNotEmpty()) {
                                        item(key = "radio-shelf") {
                                            ShelfRow(
                                                contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
                                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                                modifier = Modifier.padding(bottom = 22.dp),
                                            ) {
                                                items(
                                                    items = mixItems,
                                                    key = { it.browseId ?: it.title },
                                                ) { item ->
                                                    DiscoverMixCard(
                                                        item = item,
                                                        onClick = { onMixClick(item) },
                                                        onLongPress = onMixLongPress?.let { handler ->
                                                            { handler(item) }
                                                        },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "explore-header") {
                            DiscoverSectionHeader(
                                title = "Explore Moods & Genres",
                                subtitle = "Pick a vibe or chart",
                            )
                        }

                        when (exploreState) {
                            is UiState.Loading -> item(key = "explore-loading") {
                                ExploreGridSkeleton(columns = moodColumns)
                            }
                            is UiState.Error -> item(key = "explore-error") {
                                MessageState(
                                    message = exploreState.message,
                                    actionLabel = stringResource(Res.string.retry),
                                    onAction = onExploreRetry,
                                )
                            }
                            is UiState.Success -> {
                                items(
                                    items = moodRows,
                                    key = { row -> row.first().let { "${it.browseId}|${it.params}" } },
                                ) { row ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(MOOD_SPACING),
                                        modifier = Modifier
                                            .padding(horizontal = PAGE_GUTTER)
                                            .padding(bottom = MOOD_SPACING),
                                    ) {
                                        row.forEach { category ->
                                            MoodGenreSleeve(
                                                item = category,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(MOOD_CARD_ASPECT)
                                                    .clip(moodCardShape)
                                                    .clickable { onCategoryClick(category) },
                                            )
                                        }
                                        repeat(moodColumns - row.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverSearchPill(
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val duotone = LocalDuotoneTheme.current
    val isAmoled = LocalIsAmoled.current
    val shape = adaptiveShape(14.dp)
    val ink = if (duotone.isCustomTheme) duotone.primary else MaterialTheme.colorScheme.primary
    val paper = when {
        duotone.isCustomTheme -> duotone.background
        isAmoled -> Color.Black
        else -> MaterialTheme.colorScheme.surface
    }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val shiftPx = if (pressed) 2f else 0f

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(end = 3.dp, bottom = 3.dp)
            .drawBehind {
                val shadowOffset = 3.dp.toPx()
                drawDitherFill(
                    inkColor = ink,
                    paperColor = paper,
                    tone = 0.45f,
                    cellSize = 2.dp,
                    topLeft = Offset(shadowOffset, shadowOffset),
                    size = size,
                )
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(46.dp)
                .offset { IntOffset(shiftPx.roundToInt(), shiftPx.roundToInt()) }
                .clip(shape)
                .background(paper)
                .border(1.5.dp, ink, shape)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick,
                )
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = if (duotone.isCustomTheme) ink else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = if (duotone.isCustomTheme) ink.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DiscoverSectionHeader(
    title: String,
    subtitle: String = "",
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PAGE_GUTTER, vertical = 10.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DiscoverMixCard(
    item: ShelfItem,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val artShape = adaptiveShape(12.dp)
    Column(
        modifier = modifier
            .width(SHELF_CARD_WIDTH)
            .longPressMenuClickable(onClick = onClick, onLongClick = onLongPress)
            .contextClick(onLongPress),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(artShape)
                .thumbnailBorder(artShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            AsyncImage(
                model = item.thumbnailUrl.artworkAt(CARD_ART_PX),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .inkSurface(InkSurface.COVER, revealKey = null),
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = item.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.subtitle.isNotBlank()) {
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MixesLoadingRow() {
    val cardShape = adaptiveShape(12.dp)
    val lineShape = adaptiveShape(6.dp)
    ShelfRow(
        contentPadding = PaddingValues(horizontal = PAGE_GUTTER),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.padding(bottom = 22.dp),
    ) {
        items(4) {
            Column(Modifier.width(SHELF_CARD_WIDTH)) {
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    shape = cardShape,
                )
                Spacer(Modifier.height(10.dp))
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth(0.78f)
                        .height(14.dp),
                    shape = lineShape,
                )
            }
        }
    }
}

@Composable
private fun ExploreGridSkeleton(columns: Int) {
    val cardShape = adaptiveShape(18.dp)
    Column(Modifier.padding(horizontal = PAGE_GUTTER)) {
        repeat(4) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MOOD_SPACING),
                modifier = Modifier.padding(bottom = MOOD_SPACING),
            ) {
                repeat(columns) {
                    ShimmerBox(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(MOOD_CARD_ASPECT),
                        shape = cardShape,
                    )
                }
            }
        }
    }
}
