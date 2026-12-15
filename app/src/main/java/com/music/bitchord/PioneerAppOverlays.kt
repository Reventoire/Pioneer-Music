package com.music.bitchord

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Upgrade
import com.music.bitchord.data.listentogether.ServerConnectionState
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.music.bitchord.auth.DiscordLoginScreen
import com.music.bitchord.auth.SpotifyLoginScreen
import com.music.bitchord.auth.WebSessionMode
import com.music.bitchord.auth.YtMusicLoginScreen
import com.music.bitchord.data.AppUpdateChecker
import com.music.bitchord.data.LocalMediaRepository
import com.music.bitchord.data.listentogether.JamInviteLink
import com.music.bitchord.data.listentogether.ListenTogether
import com.music.bitchord.data.listentogether.partyQueueIndexOf
import com.music.bitchord.data.NerdStats
import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.innertube.InnertubeParser
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.LikeStatus
import com.music.bitchord.data.model.PlaybackSourceType
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.isUnresolvedSpotify
import com.music.bitchord.data.model.UiState
import com.music.bitchord.data.model.withoutVideos
import com.music.bitchord.data.model.UserPlaylist
import com.music.bitchord.data.model.EntityType
import com.music.bitchord.data.model.SearchHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import com.music.bitchord.data.model.durationMillis
import com.music.bitchord.data.scrobbling.LastFM
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.AudioQuality
import com.music.bitchord.data.settings.BitPerfectMode
import com.music.bitchord.ui.AddonBlockedAlert
import com.music.bitchord.data.settings.LibrarySort
import com.music.bitchord.data.settings.ThemeMode
import com.music.bitchord.ui.components.AccountProfileSelector
import com.music.bitchord.ui.components.DacVolumeHud
import com.music.bitchord.ui.components.DacVolumeKeys
import com.music.bitchord.ui.components.LocalPlayingBarsMotion
import com.music.bitchord.ui.components.handleDacVolumeKey
import com.music.bitchord.ui.components.VolumeHud
import com.music.bitchord.ui.navigation.AppDestination
import com.music.bitchord.ui.navigation.AppRoute
import com.music.bitchord.ui.screens.EqualizerPresetPage
import com.music.bitchord.ui.screens.SettingsChoicePage
import com.music.bitchord.ui.components.SpotifyImportAlert
import com.music.bitchord.ui.screens.WearOsScreen
import com.music.bitchord.ui.screens.DriveBackupScreen
import com.music.bitchord.ui.screens.DriveDevicesScreen
import com.music.bitchord.ui.screens.DriveBackupAlerts
import com.music.bitchord.ui.screens.DriveBackupAlertsHost
import com.music.bitchord.ui.screens.AccountAndScrobblingScreen
import com.music.bitchord.ui.screens.DiscordDialog
import com.music.bitchord.ui.screens.DiscordDialogHost
import com.music.bitchord.ui.screens.DiscordScreen
import com.music.bitchord.pioneer.context.AudioContextMonitor
import com.music.bitchord.pioneer.context.ContextProfile
import com.music.bitchord.pioneer.context.ContextProfilesScreen
import com.music.bitchord.pioneer.graphics.InkColorMode
import com.music.bitchord.pioneer.graphics.InkDuotonePresets
import com.music.bitchord.pioneer.graphics.InkSettingsStore
import com.music.bitchord.pioneer.graphics.InkSurface
import com.music.bitchord.pioneer.graphics.inkSurface
import com.music.bitchord.ui.theme.DuotonePalette
import com.music.bitchord.ui.theme.LocalDuotoneTheme
import com.music.bitchord.ui.theme.LocalIsAmoled
import com.music.bitchord.ui.theme.matchMaterialPaletteFromArtwork
import com.music.bitchord.ui.player.rememberArtworkColors
import androidx.compose.animation.animateColorAsState
import com.music.bitchord.pioneer.graphics.ui.InkShaderStudioScreen
import com.music.bitchord.ui.InkSurfaceDecorator
import com.music.bitchord.ui.InkSurfaceSlot
import com.music.bitchord.ui.LocalInkSurfaceDecorator
import com.music.bitchord.ui.screens.EqualizerScreen
import com.music.bitchord.ui.screens.HistoryScreen
import com.music.bitchord.ui.screens.LibraryReplayEntry
import com.music.bitchord.ui.screens.libraryDeviceItems
import com.music.bitchord.ui.screens.SPOTIFY_BROWSE_ID
import com.music.bitchord.ui.screens.libraryLinks
import com.music.bitchord.ui.screens.CACHE_FOLDER_BROWSE_ID
import com.music.bitchord.ui.screens.ListenTogetherScreen
import com.music.bitchord.ui.screens.PartyServerEditor
import com.music.bitchord.ui.screens.SignatureApiEditor
import com.music.bitchord.ui.screens.SettingsScreen
import com.music.bitchord.ui.screens.SourceEditorAlert
import com.music.bitchord.ui.screens.SourcesScreen
import com.music.bitchord.data.sources.TrackMatcher
import com.music.bitchord.ui.screens.SpotifyCanvasAuthScreen
import com.music.bitchord.ui.screens.SpotifyLibraryScreen
import com.music.bitchord.data.spotify.SPOTIFY_PAGE_PREFIX
import com.music.bitchord.playback.AudioCache
import com.music.bitchord.playback.LinkRequest
import com.music.bitchord.playback.MusicLink
import com.music.bitchord.playback.OriginalVersion
import com.music.bitchord.playback.PlayerDeepLink
import com.music.bitchord.playback.QueueBuilder
import com.music.bitchord.playback.QueueCoordinator
import com.music.bitchord.playback.QueueCoordinator.asQueueEntry
import com.music.bitchord.playback.QueueShuffle
import com.music.bitchord.playback.QueueSource
import com.music.bitchord.playback.cast.CastController
import com.music.bitchord.data.model.QueueTier
import com.music.bitchord.playback.autoplayEnabledFor
import com.music.bitchord.playback.autoplaySectionStart
import com.music.bitchord.playback.beginRadioQueue
import com.music.bitchord.playback.commitRadioQueue
import com.music.bitchord.playback.moveQueueEntryToUser
import com.music.bitchord.playback.replayFromHistory
import com.music.bitchord.playback.QueueScreenUndo
import com.music.bitchord.playback.removeQueueItemWithUndo
import com.music.bitchord.playback.removeQueueEntriesWithUndo
import com.music.bitchord.playback.clearUserQueueWithUndo
import com.music.bitchord.playback.undoQueueEdit
import com.music.bitchord.playback.fromAutoplay
import com.music.bitchord.playback.hasYouTubeOriginal
import com.music.bitchord.playback.loadAutoplayTracks
import com.music.bitchord.playback.playSongs
import com.music.bitchord.playback.BoundedQueuePlanner
import com.music.bitchord.playback.playBoundedContext
import com.music.bitchord.playback.contextEntryKey
import com.music.bitchord.playback.toMediaItem
import com.music.bitchord.playback.toSong
import com.music.bitchord.playback.toDirectYouTubeMediaItem
import com.music.bitchord.playback.toggleAutoplay
import com.music.bitchord.playback.toggleShuffle
import com.music.bitchord.playback.upgradeQuality
import com.music.bitchord.playback.revertToOriginal
import com.music.bitchord.playback.swapToVersion
import com.music.bitchord.playback.smart.VersionAudioAligner
import com.music.bitchord.download.DownloadSession
import com.music.bitchord.download.DownloadStore
import com.music.bitchord.download.MediaTagger
import com.music.bitchord.download.DownloadTarget
import com.music.bitchord.download.Downloads
import com.music.bitchord.ui.components.BrowseActionsMenu
import com.music.bitchord.ui.components.BrowseTarget
import com.music.bitchord.ui.components.ConfirmationAlert
import com.music.bitchord.ui.components.InfoAlert
import com.music.bitchord.ui.components.DownloadManagerPage
import com.music.bitchord.ui.components.PlaylistPickerSheet
import com.music.bitchord.ui.components.QueuePlaylistPicker
import com.music.bitchord.ui.components.ReorderPlaylistPage
import com.music.bitchord.ui.components.LongPressOrigin
import com.music.bitchord.ui.components.MenuAnchor
import com.music.bitchord.ui.components.menuAnchor
import com.music.bitchord.ui.components.IosMenuPopover
import com.music.bitchord.ui.components.SongActionsMenu
import com.music.bitchord.ui.components.HeldContextMenu
import com.music.bitchord.ui.components.HeldItem
import androidx.media3.session.MediaController
import com.music.bitchord.playback.QualityUpgrade
import com.music.bitchord.playback.rememberMediaController
import com.music.bitchord.playback.rememberPlayerState
import com.music.bitchord.playback.setQueueDragActive
import com.music.bitchord.ui.MainViewModel
import com.music.bitchord.ui.SearchSource
import com.music.bitchord.ui.components.BottomFadeScrim
import com.music.bitchord.ui.components.TopFadeBlur
import com.music.bitchord.ui.components.FloatingBarsTapGuard
import com.music.bitchord.ui.components.BottomTab
import com.music.bitchord.ui.components.FLOATING_BAR_MAX_WIDTH
import com.music.bitchord.ui.components.FloatingBottomBar
import com.music.bitchord.ui.components.GlassNavBar
import com.music.bitchord.ui.components.floatingtabbar.rememberFloatingTabBarScrollConnection
import com.music.bitchord.ui.components.FrostedTopBar
import com.music.bitchord.ui.components.LastfmLoginAlert
import com.music.bitchord.ui.components.LocalAppBackdrop
import com.music.bitchord.ui.components.LocalLiquidGlassEnabled
import com.music.bitchord.ui.components.backdrop.backdrops.LayerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.layerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberLayerBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.rememberSnapshotBackdrop
import com.music.bitchord.ui.components.backdrop.backdrops.snapshotBackdropSource
import com.music.bitchord.ui.components.isGlassSupported
import com.music.bitchord.data.sources.SourceConfig
import com.music.bitchord.data.sources.SourceKind
import com.music.bitchord.data.sources.SourceRegistry
import com.music.bitchord.ui.components.ChoiceAlert
import com.music.bitchord.ui.components.ListenBrainzTokenAlert
import com.music.bitchord.ui.components.MiniPlayer
import com.music.bitchord.ui.components.QueueActionNotice
import com.music.bitchord.ui.components.QueueActionNoticeHost
import com.music.bitchord.ui.components.TopBarAccountButton
import com.music.bitchord.ui.screens.SegmentedControl
import com.music.bitchord.ui.components.SearchField
import com.music.bitchord.sharedui.resources.Res as SharedRes
import com.music.bitchord.sharedui.resources.search_hint
import com.music.bitchord.sharedui.resources.search_addons_hint
import com.music.bitchord.sharedui.resources.search_library_hint
import com.music.bitchord.ui.components.TopBarDownloadButton
import com.music.bitchord.ui.components.optimizedHazeEffect
import com.music.bitchord.ui.components.topBarContentPadding
import com.music.bitchord.ui.components.topBarHeight
import com.music.bitchord.ui.components.floatingBarInsets
import com.music.bitchord.ui.components.NAV_BAR_LIFT
import androidx.compose.foundation.layout.windowInsetsPadding
import com.music.bitchord.ui.theme.LocalIsAmoled
import androidx.compose.foundation.border
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.lyrics.LyricsSource
import com.music.bitchord.ui.LyricsProviderState
import kotlinx.coroutines.CoroutineScope
import com.music.bitchord.ui.components.AppLanguageDialog
import com.music.bitchord.ui.components.TranslationLanguageDialog
import com.music.bitchord.ui.components.LyricsSourcesDialog
import com.music.bitchord.ui.components.ServerEditorHost
import com.music.bitchord.ui.components.UpdateAvailableDialog
import com.music.bitchord.ui.components.WebDavConflictAlert
import com.music.bitchord.ui.components.FieldConfig
import com.music.bitchord.ui.icons.BitChordIcons
import androidx.media3.common.Player
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.TopPicks
import com.music.bitchord.data.model.TopPick
import com.music.bitchord.data.model.TopPickKind
import com.music.bitchord.data.model.TopPickMood
import com.music.bitchord.ui.screens.MoodGridPage
import com.music.bitchord.ui.player.NowPlayingScreen
import com.music.bitchord.ui.player.rememberMiniAutoMixArtwork
import com.music.bitchord.ui.player.QueueBulkAction
import kotlinx.coroutines.CompletableDeferred
import com.music.bitchord.ui.player.MixViewRequest
import com.music.bitchord.ui.player.MusicVideoEngine
import com.music.bitchord.ui.player.PlayerSheetMotion
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import com.music.bitchord.ui.components.MiniPlayerPull
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.layout.onSizeChanged
import com.music.bitchord.ui.player.LocalPlayerDock
import com.music.bitchord.ui.player.PlayerDock
import com.music.bitchord.ui.screens.DetailScreen
import com.music.bitchord.ui.screens.sortedForDetail
import com.music.bitchord.ui.screens.ExploreScreen
import com.music.bitchord.ui.screens.LocalFolder
import com.music.bitchord.ui.screens.LocalFolderState
import com.music.bitchord.ui.screens.LocalFolderTab
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.graphics.vector.ImageVector
import com.music.bitchord.ui.screens.localizedLabel
import com.music.bitchord.data.LocalGroups
import com.music.bitchord.data.OfflinePlaylists
import com.music.bitchord.data.toGroup
import com.music.bitchord.data.settings.LibraryViewType
import com.music.bitchord.data.settings.LocalMusicSort
import com.music.bitchord.ui.screens.HomeScreen
import com.music.bitchord.ui.screens.MixesScreen
import com.music.bitchord.ui.screens.LibraryGridPage
import com.music.bitchord.ui.screens.LibraryScreen
import com.music.bitchord.ui.screens.MoodGenrePlaylistsScreen
import com.music.bitchord.ui.screens.SearchScreen
import com.music.bitchord.data.settings.SongSort
import com.music.bitchord.ui.onboarding.OnboardingScreen
import com.music.bitchord.ui.replay.ReplayScreen
import com.music.bitchord.ui.replay.cards
import com.music.bitchord.ui.replay.ReplayShareSheet
import com.music.bitchord.ui.replay.ReplayStories
import com.music.bitchord.ui.replay.ReplayStoryPage
import com.music.bitchord.ui.replay.rememberReplayState
import com.music.bitchord.ui.theme.BitChordTheme
import com.music.bitchord.ui.theme.rememberArtworkPalette
import com.music.bitchord.data.canvas.AppleArtistArtRepository
import com.music.bitchord.data.canvas.keyColors
import com.music.bitchord.ui.theme.SystemBarIcons
import com.music.bitchord.ui.utils.guardSheetFromContentTouches
import com.music.bitchord.ui.utils.rememberIosOverscrollFactory
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.platform.LocalFocusManager
import com.music.bitchord.data.LocalGroup
import com.music.bitchord.data.model.Account
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.DetailPage
import com.music.bitchord.data.model.KeyedMix
import com.music.bitchord.data.model.LibraryPage
import com.music.bitchord.data.model.LibraryState
import com.music.bitchord.data.model.MoodGenre
import com.music.bitchord.data.model.MoodGenreSection
import com.music.bitchord.data.stats.ReplayPeriod
import com.music.bitchord.download.SavedCollection
import com.music.bitchord.playback.LastPlayed
import com.music.bitchord.playback.PlayerState
import com.music.bitchord.ui.components.backdrop.backdrops.SnapshotBackdrop
import com.music.bitchord.pioneer.PioneerFlags
import com.music.bitchord.pioneer.gesture.rememberPlayerSheetNestedScrollConnection
import com.music.bitchord.pioneer.gesture.systemGestureEdgeExclusion
import com.music.bitchord.pioneer.graphics.highRefreshSurface
import com.music.bitchord.pioneer.shell.CornerBubbleOverlayHeight
import com.music.bitchord.pioneer.shell.CornerNavigationBubbles
import com.music.bitchord.pioneer.shell.DiscoverHubScreen
import com.music.bitchord.pioneer.shell.PinnedCardItem
import com.music.bitchord.pioneer.shell.PinnedHomeScreen
import com.music.bitchord.pioneer.shell.PinnedItemMetadataStore
import com.music.bitchord.pioneer.shell.PioneerHub
import com.music.bitchord.ui.components.floatingtabbar.FloatingTabBarScrollConnection
import com.music.bitchord.ui.navigation.AppNavigator
import com.music.bitchord.ui.replay.ReplayHeroCard
import com.music.bitchord.ui.replay.ReplayState
import com.music.bitchord.ui.replay.year.ReplayYear
import com.music.bitchord.ui.screens.ReplayYearBadge
import kotlinx.coroutines.flow.filterNotNull
import com.music.bitchord.ui.performance.REFRESH_RATE_AUTO_MAX
import com.music.bitchord.ui.performance.bestDisplayModeForRefreshRate
import com.music.bitchord.ui.performance.highestSupportedRefreshRate
import com.music.bitchord.ui.performance.resolvePerformanceRefreshRate
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import java.util.Locale

/** A full first screen of a native YouTube Music radio before AutoPlay tops it up. */
/** How much of an artist page's header scrolls away before the top fade begins. */

internal val explainedDownloadExclusions = java.util.Collections.synchronizedSet(mutableSetOf<String>())

/** UIKit's sheet curve: leaves at once, settles long — a sheet let go of, not pushed. */
internal val OnboardingDismissEasing = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

internal fun tween(durationMillis: Int) =
    androidx.compose.animation.core.tween<Float>(durationMillis)

@Composable
internal fun LibrarySort.localizedLabel(): String = when (this) {
    LibrarySort.DEFAULT -> stringResource(R.string.sort_default)
    LibrarySort.TITLE_ASC -> stringResource(R.string.sort_title_ascending)
    LibrarySort.TITLE_DESC -> stringResource(R.string.sort_title_descending)
}

/**
 * The track-list sort menu, styled after the account switcher: a full-screen
 * scrim to catch the dismissal tap, and the options on a frosted panel that
 * blurs the page behind it. Composed here in the main hierarchy rather than
 * as a popup window — which is exactly what lets the haze see the content it
 * is blurring.
 */
@Composable
internal fun FrostedSortMenu(
    hazeState: HazeState,
    selected: SongSort,
    offerTrackNumber: Boolean,
    onSelect: (SongSort) -> Unit,
    onFlipDateDirection: () -> Unit,
    onDismiss: () -> Unit,
) {
    FrostedMenuPanel(hazeState = hazeState, onDismiss = onDismiss) {
        // Date added is one row, Spotify-style: the arrow on it shows
        // the direction — up for newest first, down for oldest — and
        // tapping flips it, the rotation animating the flip. Up is
        // also where a fresh activation lands, newest first being the
        // point of the feature.
        val dateActive = selected == SongSort.DATE_ADDED_ASC ||
            selected == SongSort.DATE_ADDED_DESC
        val arrowRotation by animateFloatAsState(
            targetValue = if (selected == SongSort.DATE_ADDED_ASC) 180f else 0f,
            animationSpec = tween(durationMillis = 200),
            label = "dateAddedArrow",
        )
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button) { onFlipDateDirection() }
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.sort_date_added_toggle),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            if (dateActive) {
                Icon(
                    Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.rotate(arrowRotation),
                )
            }
        }
        SongSort.entries
            .filter { it != SongSort.DATE_ADDED_ASC && it != SongSort.DATE_ADDED_DESC }
            .filter { offerTrackNumber || it != SongSort.TRACK_NUMBER }
            .forEach { option ->
                FrostedMenuRow(
                    label = option.localizedLabel(),
                    checked = option == selected,
                    onClick = { onSelect(option) },
                )
            }
    }
}

/**
 * A device folder's menu, off the same button: list or grid for its tabs, then
 * its sort orders — the Files app's arrangement, view first and order under it.
 */
@Composable
internal fun FrostedFolderMenu(
    hazeState: HazeState,
    sort: LocalMusicSort,
    viewType: LibraryViewType,
    onSort: (LocalMusicSort) -> Unit,
    onToggleViewType: () -> Unit,
    onDismiss: () -> Unit,
) {
    FrostedMenuPanel(hazeState = hazeState, onDismiss = onDismiss) {
        val grid = viewType == LibraryViewType.GRID
        FrostedMenuRow(
            label = stringResource(if (grid) R.string.switch_to_list_view else R.string.switch_to_grid_view),
            checked = false,
            onClick = onToggleViewType,
            icon = if (grid) BitChordIcons.ListView else BitChordIcons.GridView,
        )
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 4.dp),
            thickness = 0.5.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
        )
        LocalMusicSort.entries.forEach { option ->
            FrostedMenuRow(
                label = option.localizedLabel(),
                checked = option == sort,
                onClick = { onSort(option) },
            )
        }
    }
}

/** The scrim and frosted panel both top-bar menus are drawn on. */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
internal fun FrostedMenuPanel(
    hazeState: HazeState,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val shape = MaterialTheme.shapes.extraLarge
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = .48f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.TopEnd,
    ) {
                val isAmoled = LocalIsAmoled.current
                val glassActive = LocalLiquidGlassEnabled.current && isGlassSupported()
                Surface(
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = shape,
                    modifier = Modifier
                        .padding(top = 56.dp, end = 20.dp)
                        .width(IntrinsicSize.Max)
                        .clip(shape)
                        .then(
                            if (isAmoled || reduceDynamicBlur || !glassActive) {
                                Modifier.background(if (isAmoled) Color.Black else MaterialTheme.colorScheme.surface)
                            } else {
                                Modifier.optimizedHazeEffect(
                                    state = hazeState,
                                    style = HazeMaterials.thin(MaterialTheme.colorScheme.surface),
                                )
                            },
                        )
                        .then(
                            if (isAmoled) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, shape)
                            else Modifier,
                        )
                        .clickable(onClick = {}),
                ) {
            Column(Modifier.padding(vertical = 8.dp), content = content)
        }
    }
}

/** One option on a frosted menu: its label, and a tick or [icon] at the end. */
@Composable
internal fun FrostedMenuRow(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        if (checked) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        } else if (icon != null) {
            Spacer(Modifier.width(16.dp))
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
internal fun SongSort.localizedLabel(): String = when (this) {
    SongSort.DEFAULT -> stringResource(R.string.sort_default)
    SongSort.TRACK_NUMBER -> stringResource(R.string.sort_track_number)
    SongSort.TITLE_ASC -> stringResource(R.string.sort_title_ascending)
    SongSort.TITLE_DESC -> stringResource(R.string.sort_title_descending)
    SongSort.DATE_ADDED_ASC -> stringResource(R.string.sort_date_added_oldest)
    SongSort.DATE_ADDED_DESC -> stringResource(R.string.sort_date_added)
}

/**
 * Whether this page id is one of the device folders — `local:downloads`,
 * `local:all` and the rest, the pages with Songs / Artists / Albums tabs.
 *
 * Asked rather than `startsWith("local:")` because that prefix covers unlike
 * pages: a folder, one downloaded playlist, and an album or artist grouped out
 * of a folder — the last two plain track listings that want the same chrome
 * every other release page gets. See [Downloads.PLAYLIST_PREFIX] and
 * [LocalGroups.PREFIX] for why they share a namespace at all.
 */

internal val PLAYER_PULL_FLING_VELOCITY = 400.dp

/** M3's own scrim strength, which the player's dim stands in for. */
internal const val PLAYER_SCRIM_ALPHA = 0.32f

/**
 * [content] in a recompose scope of its own, so state read inside it
 * recomposes it alone rather than everything it is written in.
 */
@Composable
internal fun Isolated(content: @Composable () -> Unit) = content()

/** Longer than the ⋯ menu's exit, so its panel keeps its frost on the way out. */
internal const val SNAPSHOT_RELEASE_DELAY_MS = 400L

/**
 * The player sheet's shape: square, as [RectangleShape] was, but reaching a
 * whole sheet's height above the sheet's top edge.
 *
 * The sheet's Surface clips its content to this shape, and on the way down to
 * the mini player the artwork travels ahead of the sheet carrying it — up
 * above the sheet's top edge, where a plain rectangle cut it off mid-air,
 * leaving only its lower part to arrive in the bar. Nothing else is drawn
 * outside the sheet (its background is transparent and it casts no shadow),
 * so at rest this is the rectangle it replaces.
 */
internal object PlayerSheetShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rectangle(Rect(0f, -size.height, size.width, size.height))
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReplayAndPlaylistOverlays(
    viewModel: MainViewModel,
    navigator: AppNavigator,
    hazeState: HazeState,
    pageBackdrop: SnapshotBackdrop,
    replay: ReplayState,
    replayYear: ReplayYear?,
    replayStory: ReplayStoryPage?,
    showReplayShare: Boolean,
    replaySharePage: ReplayStoryPage?,
    yearStoryOpen: Boolean,
    playerRaised: Boolean,
    detailBrowseId: String?,
    songActions: Song?,
    songMenuOrigin: HeldItem?,
    songMenuAnchor: Rect?,
    menuFromPlayer: Boolean,
    menuFromQueue: Boolean,
    queuePlaylistSongs: List<Song>?,
    queuePlaylistCompletion: CompletableDeferred<Boolean>?,
    playlistTarget: Song?,
    creatingPlaylist: Boolean,
    albumPlaylistTarget: BrowseTarget?,
    offlinePlaylistTarget: Song?,
    creatingOfflinePlaylist: Boolean,
    showSpotifyImportDialog: Boolean,
    browseActions: BrowseTarget?,
    browseMenuOrigin: HeldItem?,
    browseMenuAnchor: Rect?,
    browseRenameInSheet: Boolean,
    localPlaylists: List<com.music.bitchord.data.spotify.LocalPlaylist>,
    play: (List<Song>, Int) -> Unit,
    playSongsNext: (List<Song>) -> Unit,
    addSongsToQueue: (List<Song>) -> Unit,
    withBrowseSongs: (BrowseTarget, (List<Song>) -> Unit) -> Unit,
    startDownload: (List<Song>, DownloadTarget?) -> Unit,
    dismissPlayer: () -> Unit,
    showQueueNotice: (String) -> Unit,
    songMenuBody: @Composable (Song) -> Unit,
    onReplayStoryChange: (ReplayStoryPage?) -> Unit,
    onReplaySharePageChange: (ReplayStoryPage?) -> Unit,
    onShowReplayShareChange: (Boolean) -> Unit,
    onYearStoryOpenChange: (Boolean) -> Unit,
    onSongActionsChange: (Song?) -> Unit,
    onClearSongMenuState: () -> Unit,
    onClearQueuePlaylistIfSame: (CompletableDeferred<Boolean>?) -> Unit,
    onDismissPlaylistPicker: () -> Unit,
    onDismissAlbumPlaylistTarget: () -> Unit,
    onDismissOfflinePlaylistPicker: () -> Unit,
    onDismissSpotifyImport: () -> Unit,
    onBrowseActionsChange: (BrowseTarget?) -> Unit,
    onRenameInSheet: () -> Unit,
    onClearBrowseOverlayState: () -> Unit,
    onAlbumPlaylistTarget: (BrowseTarget) -> Unit,
    onStartReorder: (UserPlaylist) -> Unit,
) {
    val context = LocalContext.current
    val signedIn by viewModel.signedIn.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val playlistsLoading by viewModel.playlistsLoading.collectAsStateWithLifecycle()
    val offlinePlaylists by OfflinePlaylists.playlists.collectAsStateWithLifecycle()

    replayStory?.let { start ->
        replay.summary?.takeUnless { it.isEmpty }?.let { summary ->
            ReplayStories(
                summary = summary,
                start = start,
                onClose = { onReplayStoryChange(null) },
                onShare = { card ->
                    onReplaySharePageChange(card)
                    onShowReplayShareChange(true)
                },
                paused = showReplayShare,
            )
        }
    }

    if (showReplayShare) {
        replay.summary?.takeUnless { it.isEmpty }?.let { summary ->
            ModalBottomSheet(
                onDismissRequest = { onShowReplayShareChange(false) },
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                containerColor = MaterialTheme.colorScheme.background,
            ) {
                ReplayShareSheet(
                    summary = summary,
                    holder = account?.name.orEmpty(),
                    memberSince = replay.memberSince,
                    page = replaySharePage,
                    onDismiss = { onShowReplayShareChange(false) },
                )
            }
        }
    }

    com.music.bitchord.ui.replay.year.ReplayYearHost(
        year = replayYear,
        open = yearStoryOpen,
        onClose = { onYearStoryOpenChange(false) },
    )

    Isolated {
        HeldContextMenu(
            item = songActions?.takeUnless { menuFromPlayer && playerRaised },
            held = songMenuOrigin,
            hazeState = hazeState,
            onDismiss = { onSongActionsChange(null) },
            preview = if (menuFromQueue) {
                { song -> com.music.bitchord.ui.player.QueueSongPreview(song) }
            } else null,
            onPreviewClick = { song ->
                song.albumId?.let { id ->
                    onSongActionsChange(null)
                    dismissPlayer()
                    viewModel.openDetail(id, song.albumName ?: song.title, song.artist, song.thumbnailUrl, BrowseType.ALBUM)
                }
            },
        ) { song ->
            songMenuBody(song)
        }
        LaunchedEffect(playerRaised) {
            if (!playerRaised && menuFromPlayer) onSongActionsChange(null)
        }
        IosMenuPopover(
            item = songActions?.takeIf { songMenuOrigin == null && !(menuFromPlayer && playerRaised) },
            anchor = songMenuAnchor,
            onDismiss = { onSongActionsChange(null) },
            backdrop = pageBackdrop,
            hazeState = hazeState,
        ) { song ->
            songMenuBody(song)
        }
        LaunchedEffect(songActions == null) {
            if (songActions == null) onClearSongMenuState()
        }
    }

    queuePlaylistSongs?.let { targets ->
        val completion = queuePlaylistCompletion
        val finish: (Boolean) -> Unit = { completed ->
            completion?.complete(completed)
            onClearQueuePlaylistIfSame(completion)
        }
        key(completion) {
            QueuePlaylistPicker(
                songs = targets,
                viewModel = viewModel,
                onNotice = { message -> Toast.makeText(context, message, Toast.LENGTH_LONG).show() },
                onComplete = { finish(true) },
                onDismiss = { finish(false) },
            )
        }
    }

    if (playlistTarget != null || creatingPlaylist) {
        val target = playlistTarget
        PlaylistPickerSheet(
            playlists = playlists,
            loading = playlistsLoading,
            song = target,
            startCreating = target == null,
            onDismiss = onDismissPlaylistPicker,
            onAdd = { picked ->
                target?.let { song ->
                    viewModel.addToPlaylists(picked, song) { added, alreadyThere, failed ->
                        showQueueNotice(
                            when {
                                added > 1 -> context.resources.getQuantityString(
                                    R.plurals.added_to_playlists_notice, added, added,
                                )
                                added == 1 -> context.getString(R.string.song_added_to_playlist)
                                alreadyThere > 0 && failed == 0 ->
                                    context.getString(R.string.song_already_in_playlist)
                                else -> context.getString(R.string.failed)
                            },
                        )
                    }
                }
            },
            onCreate = { title, privacy ->
                viewModel.createPlaylist(title, privacy, target)
            },
        )
    }

    albumPlaylistTarget?.let { target ->
        PlaylistPickerSheet(
            playlists = playlists,
            loading = playlistsLoading,
            song = target.songs.firstOrNull(),
            headerTitle = target.title,
            onDismiss = onDismissAlbumPlaylistTarget,
            onAdd = { picked ->
                viewModel.addSongsToPlaylists(picked, target.songs) { added, alreadyThere, failed ->
                    showQueueNotice(
                        when {
                            added > 0 -> context.getString(R.string.song_added_to_playlist)
                            alreadyThere > 0 && failed == 0 -> context.getString(R.string.song_already_in_playlist)
                            else -> context.getString(R.string.failed)
                        },
                    )
                }
            },
            onCreate = { title, privacy ->
                viewModel.createPlaylistWithVideoIds(
                    title = title,
                    privacy = privacy,
                    videoIds = target.songs.map { it.videoId },
                    songs = target.songs,
                )
            },
        )
    }

    if (offlinePlaylistTarget != null || creatingOfflinePlaylist) {
        val target = offlinePlaylistTarget
        val choices = remember(offlinePlaylists) {
            offlinePlaylists.map { playlist ->
                UserPlaylist(
                    playlistId = playlist.id,
                    title = playlist.title,
                    subtitle = context.resources.getQuantityString(
                        R.plurals.song_count_plural,
                        playlist.songs.size,
                        playlist.songs.size,
                    ),
                    thumbnailUrl = playlist.songs.firstNotNullOfOrNull { it.thumbnailUrl }
                        .takeUnless { playlist.isLiked },
                )
            }
        }
        PlaylistPickerSheet(
            playlists = choices,
            loading = false,
            song = target,
            startCreating = target == null,
            offline = true,
            onDismiss = onDismissOfflinePlaylistPicker,
            onAdd = { picked ->
                target?.let { song ->
                    val result = OfflinePlaylists.add(picked.mapTo(HashSet()) { it.playlistId }, listOf(song))
                    showQueueNotice(
                        when {
                            result.added > 1 -> context.resources.getQuantityString(
                                R.plurals.added_to_playlists_notice, result.added, result.added,
                            )
                            result.added == 1 -> context.getString(R.string.song_added_to_playlist)
                            result.alreadyThere > 0 -> context.getString(R.string.song_already_in_playlist)
                            else -> context.getString(R.string.failed)
                        },
                    )
                }
            },
            onCreate = { title, _ ->
                OfflinePlaylists.create(title, listOfNotNull(target))
                if (target != null) showQueueNotice(context.getString(R.string.song_added_to_playlist))
            },
        )
    }

    if (showSpotifyImportDialog) {
        BackHandler { onDismissSpotifyImport() }
        SpotifyImportAlert(
            hazeState = hazeState,
            signedIn = signedIn,
            onImported = { title, privacy, songs ->
                viewModel.createPlaylistWithVideoIds(
                    title,
                    privacy,
                    songs.map { it.videoId },
                    songs,
                ) { browseId, pTitle, savedLocally ->
                    showQueueNotice(
                        context.getString(
                            if (savedLocally && signedIn) R.string.spotify_import_local_fallback
                            else R.string.spotify_import_done,
                            pTitle,
                        ),
                    )
                    browseId?.let { id ->
                        viewModel.openDetail(id, pTitle, "${songs.size} songs", songs.firstOrNull()?.thumbnailUrl)
                    }
                }
            },
            onDismiss = onDismissSpotifyImport,
        )
    }

    BrowseActionsOverlay(
        browseActions = browseActions,
        browseMenuOrigin = browseMenuOrigin,
        browseMenuAnchor = browseMenuAnchor,
        browseRenameInSheet = browseRenameInSheet,
        hazeState = hazeState,
        pageBackdrop = pageBackdrop,
        viewModel = viewModel,
        detailBrowseId = detailBrowseId,
        signedIn = signedIn,
        playlists = playlists,
        localPlaylists = localPlaylists,
        play = play,
        playSongsNext = playSongsNext,
        addSongsToQueue = addSongsToQueue,
        withBrowseSongs = withBrowseSongs,
        startDownload = startDownload,
        onDismiss = { onBrowseActionsChange(null) },
        onRenameInSheet = onRenameInSheet,
        onClearOverlayState = onClearBrowseOverlayState,
        onAlbumPlaylistTarget = onAlbumPlaylistTarget,
        onStartReorder = onStartReorder,
    )
}

@Composable
internal fun SettingsAndAuthOverlays(
    viewModel: MainViewModel,
    navigator: AppNavigator,
    hazeState: HazeState,
    onboardingShown: MutableTransitionState<Boolean>,
    onboardingComplete: Boolean,
    webSession: WebSessionMode?,
    dialogs: BitChordDialogStates,
    detail: DetailPage?,
    songSort: SongSort,
    folderSortOf: (String) -> LocalMusicSort,
    folderViewTypeOf: (String) -> LibraryViewType,
    listenBrainzToken: String,
    driveAlerts: DriveBackupAlerts,
    playerRaised: Boolean,
    songActionsOpen: Boolean,
    browseActionsOpen: Boolean,
    onWebSessionChange: (WebSessionMode?) -> Unit,
    onSignedInFromWeb: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val signedIn by viewModel.signedIn.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val googleAccounts by viewModel.googleAccounts.collectAsStateWithLifecycle()
    val activeAccountId by viewModel.activeAccountId.collectAsStateWithLifecycle()
    val activeProfileId by viewModel.activeProfileId.collectAsStateWithLifecycle()
    val updateNotice by viewModel.updateAvailable.collectAsStateWithLifecycle()

    if (!PioneerFlags.skipOnboarding) {
        AnimatedVisibility(
            visibleState = onboardingShown,
            enter = EnterTransition.None,
            exit = slideOutVertically(
                tween<IntOffset>(durationMillis = 560, easing = OnboardingDismissEasing),
            ) { it },
        ) {
            OnboardingScreen(
                signedIn = signedIn,
                initialName = remember {
                    ListenTogether.nickname().ifBlank { account?.name.orEmpty() }
                },
                onNameChosen = ListenTogether::setNickname,
                onSignIn = { onWebSessionChange(WebSessionMode.SIGN_IN) },
                onFinish = AppSettings::setOnboardingComplete,
            )
        }
    }

    webSession?.let { mode ->
        BackHandler { onWebSessionChange(null) }
        var captureRequest by remember(mode) { mutableIntStateOf(0) }
        var captureFailed by remember(mode) { mutableStateOf(false) }
        var pageReady by remember(mode) { mutableStateOf(false) }
        var confirmingProfile by remember(mode) { mutableStateOf(false) }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onWebSessionChange(null) }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = when (mode) {
                                WebSessionMode.SIGN_IN -> stringResource(R.string.sign_in_youtube_music)
                                WebSessionMode.SWITCH_CHANNEL -> stringResource(R.string.choose_profile)
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (pageReady) {
                            Text(
                                text = if (captureFailed) {
                                    stringResource(R.string.profile_unavailable)
                                } else {
                                    stringResource(R.string.switch_profile_hint)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                    }
                    if (pageReady) {
                        TextButton(onClick = {
                            captureFailed = false
                            confirmingProfile = true
                            captureRequest++
                        }, enabled = !confirmingProfile) {
                            Text(
                                if (confirmingProfile) stringResource(R.string.checking)
                                else stringResource(R.string.use_this_profile),
                            )
                        }
                    }
                }
                YtMusicLoginScreen(
                    mode = mode,
                    initialCookie = if (mode == WebSessionMode.SWITCH_CHANNEL) {
                        googleAccounts.firstOrNull { it.accountId == activeAccountId }?.cookie
                    } else null,
                    captureRequest = captureRequest,
                    onPageReady = { pageReady = it },
                    onCaptureUnavailable = {
                        confirmingProfile = false
                        captureFailed = true
                    },
                    onCaptured = { session ->
                        viewModel.onWebSession(session, mode) { accepted ->
                            confirmingProfile = false
                            if (accepted) {
                                onWebSessionChange(null)
                                if (mode == WebSessionMode.SIGN_IN) onSignedInFromWeb()
                            } else {
                                captureFailed = true
                            }
                        }
                    },
                )
            }
        }
    }

    with(dialogs) {
        val onShowUpdateDialogChange: (Boolean) -> Unit = { showUpdateDialog = it }
        val onShowLyricsSourcesChange: (Boolean) -> Unit = { showLyricsSources = it }
        val onSongSortMenuOpenChange: (Boolean) -> Unit = { songSortMenuOpen = it }
        val onFolderMenuOpenChange: (Boolean) -> Unit = { folderMenuOpen = it }
        val onShowAccountSelectorChange: (Boolean) -> Unit = { showAccountSelector = it }
        val onShowAppLanguageChange: (Boolean) -> Unit = { showAppLanguage = it }
        val onShowTranslationLanguageChange: (Boolean) -> Unit = { showTranslationLanguage = it }
        val onShowListenBrainzLoginChange: (Boolean) -> Unit = { showListenBrainzLogin = it }
        val onShowLastfmLoginChange: (Boolean) -> Unit = { showLastfmLogin = it }
        val onShowWebDavEditorChange: (Boolean) -> Unit = { showWebDavEditor = it }
        val onShowSmbEditorChange: (Boolean) -> Unit = { showSmbEditor = it }
        val onShowDiscordLoginChange: (Boolean) -> Unit = { showDiscordLogin = it }
        val onShowSpotifyLoginChange: (Boolean) -> Unit = { showSpotifyLogin = it }
        val onShowSpotifyCanvasAuthChange: (Boolean) -> Unit = { showSpotifyCanvasAuth = it }
        val onDiscordDialogChange: (DiscordDialog?) -> Unit = { discordDialog = it }
        val onEditingPartyServerChange: (Boolean) -> Unit = { editingPartyServer = it }
        val onEditingSignatureApiChange: (Boolean) -> Unit = { editingSignatureApi = it }
        val onEditingSourceChange: (SourceConfig?) -> Unit = { editingSource = it }
        val onChoosingSourceQualityChange: (SourceConfig?) -> Unit = { choosingSourceQuality = it }
        val onConfirmJioSaavnChange: (Boolean) -> Unit = { confirmJioSaavn = it }
        val onConfirmBitPerfectChange: (BitPerfectMode?) -> Unit = { confirmBitPerfect = it }
        val onConfirmFixedVolumeChange: (Boolean) -> Unit = { confirmFixedVolume = it }
        val onBlockedAddonSongChange: (Song?) -> Unit = { blockedAddonSong = it }
        val onAddonLeftOutOfDownloadChange: (Pair<String, SourceRegistry.DownloadExclusion>?) -> Unit = { addonLeftOutOfDownload = it }

    if (showUpdateDialog && (onboardingComplete || PioneerFlags.skipOnboarding)) {
        updateNotice?.let { update ->
            UpdateAvailableDialog(
                version = update.version,
                notes = update.notes,
                hazeState = hazeState,
                onDismiss = { onShowUpdateDialogChange(false) },
                onDownload = {
                    if (update.apkUrl != null) {
                        scope.launch { AppUpdateChecker.downloadApk(context) }
                    } else {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.releaseUrl)))
                        onShowUpdateDialogChange(false)
                    }
                },
                onCancelDownload = { AppUpdateChecker.cancelDownload() },
                onInstall = {
                    val ready = AppUpdateChecker.download.value as? AppUpdateChecker.DownloadState.Ready
                    ready?.let { AppUpdateChecker.installApk(context, it.file) }
                },
                onOpenReleasePage = {
                    AppUpdateChecker.resetDownload()
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.releaseUrl)))
                    onShowUpdateDialogChange(false)
                },
            )
        }
    }

    if (showLyricsSources) {
        BackHandler { onShowLyricsSourcesChange(false) }
        LyricsSourcesDialog(
            hazeState = hazeState,
            onDismiss = { onShowLyricsSourcesChange(false) },
        )
    }

    if (songSortMenuOpen) {
        BackHandler { onSongSortMenuOpenChange(false) }
        FrostedSortMenu(
            hazeState = hazeState,
            selected = songSort,
            offerTrackNumber = (detail?.songs as? UiState.Success)?.data
                .orEmpty()
                .any { it.trackNumber != null },
            onSelect = { option ->
                detail?.browseId?.let { AppSettings.setDetailSongSort(it, option) }
                onSongSortMenuOpenChange(false)
            },
            onFlipDateDirection = {
                detail?.browseId?.let { browseId ->
                    val next = when (songSort) {
                        SongSort.DATE_ADDED_DESC -> SongSort.DATE_ADDED_ASC
                        SongSort.DATE_ADDED_ASC -> SongSort.DATE_ADDED_DESC
                        else -> SongSort.DATE_ADDED_DESC
                    }
                    AppSettings.setDetailSongSort(browseId, next)
                }
            },
            onDismiss = { onSongSortMenuOpenChange(false) },
        )
    }

    val menuFolder = detail?.browseId?.takeIf { it.isDeviceFolder() }
    if (folderMenuOpen && menuFolder != null) {
        BackHandler { onFolderMenuOpenChange(false) }
        val downloadsFolder = menuFolder == "local:downloads"
        val viewType = folderViewTypeOf(menuFolder)
        FrostedFolderMenu(
            hazeState = hazeState,
            sort = folderSortOf(menuFolder),
            viewType = viewType,
            onSort = { option ->
                if (downloadsFolder) AppSettings.setDownloadedMusicSort(option)
                else AppSettings.setLocalMusicSort(option)
                onFolderMenuOpenChange(false)
            },
            onToggleViewType = {
                val next = if (viewType == LibraryViewType.GRID) LibraryViewType.LIST else LibraryViewType.GRID
                if (downloadsFolder) AppSettings.setDownloadedMusicViewType(next)
                else AppSettings.setLocalMusicViewType(next)
                onFolderMenuOpenChange(false)
            },
            onDismiss = { onFolderMenuOpenChange(false) },
        )
    }

    if (showAccountSelector) {
        BackHandler { onShowAccountSelectorChange(false) }
        AccountProfileSelector(
            accounts = googleAccounts,
            activeAccountId = activeAccountId,
            activeProfileId = activeProfileId,
            hazeState = hazeState,
            onSelect = { selected, profile -> viewModel.selectProfile(selected.accountId, profile.profileId) },
            onAddAccount = {
                onShowAccountSelectorChange(false)
                onWebSessionChange(WebSessionMode.SIGN_IN)
            },
            onRemoveAccount = { selected ->
                viewModel.removeAccount(selected.accountId)
                onShowAccountSelectorChange(false)
            },
            onOpenSettings = {
                onShowAccountSelectorChange(false)
                navigator.push(AppRoute.Settings)
            },
            onDismiss = { onShowAccountSelectorChange(false) },
        )
    }

    if (showAppLanguage) {
        BackHandler { onShowAppLanguageChange(false) }
        AppLanguageDialog(
            hazeState = hazeState,
            onDismiss = { onShowAppLanguageChange(false) },
        )
    }

    if (showTranslationLanguage) {
        BackHandler { onShowTranslationLanguageChange(false) }
        TranslationLanguageDialog(
            hazeState = hazeState,
            onDismiss = { onShowTranslationLanguageChange(false) },
        )
    }

    if (showListenBrainzLogin) {
        var tokenInput by remember { mutableStateOf(listenBrainzToken) }
        ListenBrainzTokenAlert(
            hazeState = hazeState,
            tokenInput = tokenInput,
            onTokenInputChange = { tokenInput = it },
            onSave = {
                AppSettings.setListenBrainzToken(tokenInput.trim())
                onShowListenBrainzLoginChange(false)
            },
            onDismiss = { onShowListenBrainzLoginChange(false) },
        )
    }

    if (showLastfmLogin) {
        var usernameInput by remember { mutableStateOf("") }
        var passwordInput by remember { mutableStateOf("") }
        var lastfmError by remember { mutableStateOf<String?>(null) }
        var lastfmLoading by remember { mutableStateOf(false) }
        LastfmLoginAlert(
            hazeState = hazeState,
            usernameInput = usernameInput,
            onUsernameInputChange = { usernameInput = it },
            passwordInput = passwordInput,
            onPasswordInputChange = { passwordInput = it },
            error = lastfmError,
            loading = lastfmLoading,
            onSignIn = {
                lastfmLoading = true
                lastfmError = null
                scope.launch {
                    try {
                        LastFM.initialize(
                            apiKey = AppSettings.lastfmApiKey.value,
                            secret = AppSettings.lastfmSecret.value,
                        )
                        LastFM.getMobileSession(usernameInput.trim(), passwordInput)
                            .onSuccess { auth ->
                                AppSettings.setLastfmSessionKey(auth.session.key)
                                AppSettings.setLastfmUsername(auth.session.name)
                                AppSettings.setLastfmEnabled(true)
                                onShowLastfmLoginChange(false)
                            }
                            .onFailure { e ->
                                lastfmError = e.message ?: context.getString(R.string.login_failed)
                            }
                    } catch (e: Exception) {
                        lastfmError = e.message ?: context.getString(R.string.login_failed)
                    } finally {
                        lastfmLoading = false
                    }
                }
            },
            onDismiss = { if (!lastfmLoading) onShowLastfmLoginChange(false) },
        )
    }

    if (showWebDavEditor) {
        BackHandler { onShowWebDavEditorChange(false) }
        ServerEditorHost(
            hazeState = hazeState,
            title = stringResource(R.string.webdav),
            description = stringResource(R.string.webdav_description),
            fields = listOf(
                FieldConfig(
                    initial = AppSettings.webdavUrl.value,
                    placeholder = stringResource(R.string.webdav_server_url_hint),
                    keyboardType = KeyboardType.Uri,
                ),
                FieldConfig(
                    initial = AppSettings.webdavUsername.value,
                    placeholder = stringResource(R.string.username),
                ),
                FieldConfig(
                    initial = AppSettings.webdavPassword.value,
                    placeholder = stringResource(R.string.password),
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                ),
            ),
            canSubmit = { it[0].isNotBlank() },
            testFailedRes = R.string.webdav_test_failed,
            onTest = { (url, username, password) ->
                com.music.bitchord.data.webdav.WebDavRepository.testConnection(
                    url.trim(),
                    username.trim(),
                    password,
                )
            },
            onSave = { (url, username, password) ->
                AppSettings.setWebDavUrl(url.trim())
                AppSettings.setWebDavUsername(username.trim())
                AppSettings.setWebDavPassword(password)
                onShowWebDavEditorChange(false)
            },
            onDismiss = { onShowWebDavEditorChange(false) },
        )
    }

    if (showSmbEditor) {
        BackHandler { onShowSmbEditorChange(false) }
        ServerEditorHost(
            hazeState = hazeState,
            title = stringResource(R.string.smb),
            description = stringResource(R.string.smb_description),
            fields = listOf(
                FieldConfig(
                    initial = AppSettings.smbHost.value,
                    placeholder = stringResource(R.string.smb_server_hint),
                    keyboardType = KeyboardType.Uri,
                ),
                FieldConfig(
                    initial = AppSettings.smbShare.value,
                    placeholder = stringResource(R.string.smb_share_hint),
                ),
                FieldConfig(
                    initial = AppSettings.smbBasePath.value,
                    placeholder = stringResource(R.string.smb_folder_hint),
                ),
                FieldConfig(
                    initial = AppSettings.smbUsername.value,
                    placeholder = stringResource(R.string.username),
                ),
                FieldConfig(
                    initial = AppSettings.smbPassword.value,
                    placeholder = stringResource(R.string.password),
                    keyboardType = KeyboardType.Password,
                    isPassword = true,
                ),
            ),
            canSubmit = { it[0].isNotBlank() && it[1].isNotBlank() },
            testFailedRes = R.string.smb_test_failed,
            onTest = { (host, share, folder, username, password) ->
                com.music.bitchord.data.smb.SmbRepository.testConnection(
                    host.trim(),
                    share.trim(),
                    folder.trim(),
                    username.trim(),
                    password,
                )
            },
            onSave = { (host, share, folder, username, password) ->
                AppSettings.setSmbHost(host.trim())
                AppSettings.setSmbShare(share.trim())
                AppSettings.setSmbBasePath(folder.trim())
                AppSettings.setSmbUsername(username.trim())
                AppSettings.setSmbPassword(password)
                onShowSmbEditorChange(false)
            },
            onDismiss = { onShowSmbEditorChange(false) },
        )
    }

    val uploadConflict by com.music.bitchord.data.webdav.WebDavUploads.conflict.collectAsStateWithLifecycle()
    uploadConflict?.let { req ->
        var applyToAll by remember(req) { mutableStateOf(false) }
        val answer: (com.music.bitchord.data.webdav.WebDavUploads.Choice) -> Unit = { choice ->
            req.answer.complete(
                com.music.bitchord.data.webdav.WebDavUploads.Resolution(choice, applyToAll),
            )
        }
        BackHandler { answer(com.music.bitchord.data.webdav.WebDavUploads.Choice.SKIP) }
        WebDavConflictAlert(
            hazeState = hazeState,
            fileName = req.fileName,
            showApplyToAll = req.remaining > 0,
            applyToAll = applyToAll,
            onApplyToAllChange = { applyToAll = it },
            onOverwrite = { answer(com.music.bitchord.data.webdav.WebDavUploads.Choice.OVERWRITE) },
            onKeepBoth = { answer(com.music.bitchord.data.webdav.WebDavUploads.Choice.KEEP_BOTH) },
            onSkip = { answer(com.music.bitchord.data.webdav.WebDavUploads.Choice.SKIP) },
            onDismiss = { answer(com.music.bitchord.data.webdav.WebDavUploads.Choice.SKIP) },
        )
    }

    if (showDiscordLogin) {
        BackHandler { onShowDiscordLoginChange(false) }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onShowDiscordLoginChange(false) }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Text(
                        "Sign in to Discord",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                DiscordLoginScreen(
                    onTokenCaptured = { token ->
                        AppSettings.setDiscordToken(token)
                        onShowDiscordLoginChange(false)
                    },
                )
            }
        }
    }

    if (showSpotifyLogin) {
        BackHandler { onShowSpotifyLoginChange(false) }
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { onShowSpotifyLoginChange(false) }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Text(
                        stringResource(R.string.spotify_sign_in),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                SpotifyLoginScreen(
                    modifier = Modifier.navigationBarsPadding(),
                    onConnected = { token ->
                        AppSettings.setSpotifySpdcToken(token)
                        onShowSpotifyLoginChange(false)
                    },
                )
            }
        }
    }

    if (showSpotifyCanvasAuth) {
        BackHandler { onShowSpotifyCanvasAuthChange(false) }
        SpotifyCanvasAuthScreen(
            onNavigateUp = { onShowSpotifyCanvasAuthChange(false) },
        )
    }

    discordDialog?.let { which ->
        DiscordDialogHost(
            which = which,
            hazeState = hazeState,
            onDismiss = { onDiscordDialogChange(null) },
        )
    }

    if (editingPartyServer) {
        PartyServerEditor(
            hazeState = hazeState,
            onDismiss = { onEditingPartyServerChange(false) },
        )
    }

    if (editingSignatureApi) {
        SignatureApiEditor(
            hazeState = hazeState,
            onDismiss = { onEditingSignatureApiChange(false) },
        )
    }

    editingSource?.let { config ->
        SourceEditorAlert(
            hazeState = hazeState,
            config = config,
            onDismiss = { onEditingSourceChange(null) },
            onSaved = { onEditingSourceChange(null) },
            onDelete = {
                SourceRegistry.remove(config.id)
                onEditingSourceChange(null)
            },
            scope = scope,
        )
    }

    choosingSourceQuality?.let { config ->
        ChoiceAlert(
            hazeState = hazeState,
            title = stringResource(R.string.audio_quality),
            message = null,
            options = config.qualityOptions,
            selected = config.activeQuality,
            label = { it?.label.orEmpty() },
            onSelect = { option ->
                SourceRegistry.config(config.id)?.let {
                    SourceRegistry.update(it.copy(pickedQuality = option?.value))
                }
                onChoosingSourceQualityChange(null)
            },
            onDismiss = { onChoosingSourceQualityChange(null) },
        )
    }

    if (confirmJioSaavn) {
        ConfirmationAlert(
            hazeState = hazeState,
            title = stringResource(R.string.enable_jiosaavn),
            description = stringResource(R.string.jiosaavn_mismatch_warning),
            confirmLabel = stringResource(R.string.enable_anyway),
            onConfirm = {
                SourceRegistry.configs.value
                    .firstOrNull { it.kind == SourceKind.JIOSAAVN }
                    ?.let { SourceRegistry.setEnabled(it.id, true) }
                onConfirmJioSaavnChange(false)
            },
            onDismiss = { onConfirmJioSaavnChange(false) },
        )
    }

    confirmBitPerfect?.let { mode ->
        ConfirmationAlert(
            hazeState = hazeState,
            title = stringResource(R.string.bit_perfect_confirm_title),
            description = stringResource(R.string.bit_perfect_confirm_message),
            confirmLabel = stringResource(R.string.enable),
            onConfirm = {
                AppSettings.setBitPerfectMode(mode)
                onConfirmBitPerfectChange(null)
            },
            onDismiss = { onConfirmBitPerfectChange(null) },
        )
    }

    DriveBackupAlertsHost(
        alerts = driveAlerts,
        hazeState = hazeState,
        onRestoreStarted = { if (navigator.visibleRoute() == AppRoute.DriveDevices) navigator.pop() },
    )

    if (confirmFixedVolume) {
        ConfirmationAlert(
            hazeState = hazeState,
            title = stringResource(R.string.usb_allow_fixed_volume_confirm_title),
            description = stringResource(R.string.usb_allow_fixed_volume_confirm_message),
            confirmLabel = stringResource(R.string.enable),
            onConfirm = {
                AppSettings.setUsbAllowFixedVolume(true)
                onConfirmFixedVolumeChange(false)
            },
            onDismiss = { onConfirmFixedVolumeChange(false) },
        )
    }

    DacVolumeHud(hazeState)

    blockedAddonSong?.let { song ->
        AddonBlockedAlert(
            hazeState = hazeState,
            song = song,
            onDismiss = { onBlockedAddonSongChange(null) },
        )
    }

    addonLeftOutOfDownload?.let { (addon, why) ->
        InfoAlert(
            hazeState = hazeState,
            title = stringResource(R.string.download_addon_left_out_title, addon),
            description = when (why) {
                SourceRegistry.DownloadExclusion.DOWNLOADS_NOT_ALLOWED ->
                    stringResource(R.string.download_addon_not_allowed, addon)
                SourceRegistry.DownloadExclusion.NEEDS_LOSSLESS_OUTPUT ->
                    stringResource(R.string.download_addon_needs_lossless_output, addon)
            },
            onDismiss = { onAddonLeftOutOfDownloadChange(null) },
            inOwnWindow = playerRaised || songActionsOpen || browseActionsOpen,
        )
    }
    }
}


@Composable
internal fun SongActionsMenuBody(
    heldSong: Song,
    fromPlayer: Boolean,
    fromQueue: Boolean,
    menuFromHistory: Boolean,
    detailBrowseId: String?,
    viewModel: MainViewModel,
    player: PlayerState,
    controller: MediaController?,
    partyState: com.music.bitchord.data.listentogether.ListenTogether.State,
    signedIn: Boolean,
    webdavUrl: String,
    localPlaylists: List<com.music.bitchord.data.spotify.LocalPlaylist>,
    likeStatusOf: (Song) -> LikeStatus,
    toggleLikeOf: (Song) -> Unit,
    playNext: (Song) -> Unit,
    addToQueue: (Song) -> Unit,
    startRadio: (Song) -> Unit,
    downloadFromCache: (List<Song>) -> Unit,
    downloadSong: (Song) -> Unit,
    uploadToWebDav: (List<Song>) -> Unit,
    removeFromCache: (List<Song>) -> Unit,
    dismissPlayer: () -> Unit,
    showQueueNotice: (String) -> Unit,
    switchToMusicOnly: suspend (Song, Boolean) -> Unit,
    switchToVideo: suspend (Song, Boolean) -> Unit,
    linksLoading: Boolean,
    missingVersions: List<String>,
    convertedFromVideo: Song?,
    convertedAudioId: String?,
    convertedFromAudio: Song?,
    convertedVideoId: String?,
    keepVideoId: String?,
    optimisticVersionSong: Song?,
    switchingAudioVersion: Boolean,
    pinnedToOriginal: Set<String>,
    qualityUpgradesInFlight: Set<String>,
    onKeepVideoId: (String?) -> Unit,
    onConvertedFromVideo: (Song?) -> Unit,
    onConvertedAudioId: (String?) -> Unit,
    onConvertedFromAudio: (Song?) -> Unit,
    onConvertedVideoId: (String?) -> Unit,
    onOptimisticVersionSong: (Song?) -> Unit,
    onClearSongActions: () -> Unit,
    onOpenPlaylistTarget: (Song) -> Unit,
    onOpenOfflinePlaylistTarget: (Song) -> Unit,
    onShowLyricsOffset: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val needsLinks = (!fromPlayer || fromQueue) && heldSong.localUri == null &&
        heldSong.videoId.isNotBlank() &&
        (heldSong.albumId == null || heldSong.artistId == null)
    var menuLinks by remember(heldSong.videoId) { mutableStateOf<Song?>(null) }
    var menuLinksLoading by remember(heldSong.videoId) { mutableStateOf(needsLinks) }
    LaunchedEffect(heldSong.videoId, needsLinks) {
        if (!needsLinks) return@LaunchedEffect
        menuLinksLoading = true
        menuLinks = YtMusicRepository.trackLinks(heldSong.videoId).getOrNull()
        menuLinksLoading = false
    }
    val song = menuLinks?.takeIf { needsLinks && it.videoId == heldSong.videoId }?.let { extra ->
        heldSong.copy(
            artistId = heldSong.artistId ?: extra.artistId,
            albumId = heldSong.albumId ?: extra.albumId,
            albumName = heldSong.albumName ?: extra.albumName,
        )
    } ?: heldSong
    val share: () -> Unit = {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.videoId}")
        }
        context.startActivity(Intent.createChooser(sendIntent, song.title))
        onClearSongActions()
    }
    val openPage: (String, String, String, BrowseType) -> Unit = { id, title, sub, type ->
        onClearSongActions()
        dismissPlayer()
        val art = song.thumbnailUrl.takeUnless { type == BrowseType.ARTIST }
        viewModel.openDetail(id, title, sub, art, type)
    }
    val versionEffectiveSong = optimisticVersionSong?.takeIf {
        it.videoId == convertedAudioId || it.videoId == convertedVideoId || it.videoId == keepVideoId ||
            it.videoId == YtMusicRepository.cachedAudioVersion(song.videoId)?.videoId ||
            it.videoId == YtMusicRepository.cachedVideoVersion(song.videoId)?.videoId
    } ?: song
    fun versionAlignmentPending(targetId: String): Boolean =
        AppSettings.smartVersionAlignment.value &&
            VersionAudioAligner.getCachedOffsetMs(song.videoId, targetId) == null &&
            YtMusicRepository.versionTimeMap(song.videoId, targetId) == null
    val menuIsAudioVersion = if (optimisticVersionSong != null) {
        !optimisticVersionSong.isVideo
    } else {
        !song.isVideo && convertedVideoId != song.videoId
    }
    val onToggleVersion: (() -> Unit)? = if (controller?.currentMediaItem?.mediaId == song.videoId) {
        toggle@{
            onClearSongActions()
            if (partyState.inParty) {
                showQueueNotice(context.getString(R.string.version_switch_in_party))
                return@toggle
            }
            if (switchingAudioVersion) return@toggle
            val c = controller
            val original = convertedFromVideo
            val originalAudio = convertedFromAudio
            when {
                original != null && (
                    convertedAudioId == song.videoId ||
                        convertedAudioId == versionEffectiveSong.videoId ||
                        convertedAudioId == optimisticVersionSong?.videoId
                    ) -> {
                    onKeepVideoId(original.videoId)
                    onConvertedFromVideo(null)
                    onConvertedAudioId(null)
                    if (!versionAlignmentPending(original.videoId)) onOptimisticVersionSong(original)
                    c.swapToVersion(original)
                }
                originalAudio != null && (
                    convertedVideoId == song.videoId ||
                        convertedVideoId == versionEffectiveSong.videoId ||
                        convertedVideoId == optimisticVersionSong?.videoId
                    ) -> {
                    onConvertedFromAudio(null)
                    onConvertedVideoId(null)
                    if (!versionAlignmentPending(originalAudio.videoId)) onOptimisticVersionSong(originalAudio)
                    c.swapToVersion(originalAudio)
                }
                versionEffectiveSong.isVideo || song.isVideo -> {
                    val cached = YtMusicRepository.cachedAudioVersion(song.videoId)
                        ?: YtMusicRepository.cachedAudioVersion(versionEffectiveSong.videoId)
                    if (cached != null && cached.videoId != song.videoId &&
                        !versionAlignmentPending(cached.videoId)
                    ) {
                        onOptimisticVersionSong(
                            cached.copy(
                                isVideoOrigin = true,
                                queueTier = song.queueTier,
                                queueEntryId = song.queueEntryId,
                                radioName = song.radioName,
                                playbackSource = song.playbackSource,
                                playbackSourceType = song.playbackSourceType,
                                playbackSourceId = song.playbackSourceId,
                            ),
                        )
                    }
                    scope.launch { switchToMusicOnly(song, false) }
                }
                else -> {
                    val cached = YtMusicRepository.cachedVideoVersion(song.videoId)
                        ?: YtMusicRepository.cachedVideoVersion(versionEffectiveSong.videoId)
                    if (cached != null && cached.videoId != song.videoId &&
                        !versionAlignmentPending(cached.videoId)
                    ) {
                        onOptimisticVersionSong(
                            cached.copy(
                                queueTier = song.queueTier,
                                queueEntryId = song.queueEntryId,
                                radioName = song.radioName,
                                playbackSource = song.playbackSource,
                                playbackSourceType = song.playbackSourceType,
                                playbackSourceId = song.playbackSourceId,
                            ),
                        )
                    }
                    scope.launch { switchToVideo(song, false) }
                }
            }
        }
    } else {
        null
    }
    LaunchedEffect(song.videoId) { viewModel.loadSongMenu(song.videoId) }
    val editable = viewModel.editablePlaylist(detailBrowseId)
        ?.takeIf { !fromPlayer && song.setVideoId != null }
    val automixOn by AppSettings.smartFadeEnabled.collectAsStateWithLifecycle()
    val cacheVersion by AudioCache.contentsChanged.collectAsStateWithLifecycle()
    val inCache by produceState(false, song.videoId, cacheVersion) {
        value = song.localUri == null &&
            withContext(Dispatchers.IO) { AudioCache.holds(song.videoId) }
    }
    SongActionsMenu(
        song = song,
        fromQueue = fromQueue,
        signedIn = signedIn,
        likeStatus = likeStatusOf(song),
        onPlayNext = { playNext(song); onClearSongActions() },
        onAddToQueue = { addToQueue(song); onClearSongActions() },
        onStartRadio = { startRadio(song); onClearSongActions() },
        onDownload = {
            if (!fromPlayer && detailBrowseId == CACHE_FOLDER_BROWSE_ID) {
                downloadFromCache(listOf(song))
            } else {
                downloadSong(song)
            }
        },
        onUploadToWebDav =
            if (com.music.bitchord.data.webdav.WebDavConfig.isConfigured(webdavUrl) &&
                com.music.bitchord.data.webdav.WebDavUploads.isUploadable(song)
            ) {
                {
                    onClearSongActions()
                    uploadToWebDav(listOf(song))
                }
            } else {
                null
            },
        onToggleLike = { toggleLikeOf(song) },
        onToggleDislike = {
            val previousStatus = viewModel.toggleDislike(song.videoId)
            if (
                previousStatus != null &&
                shouldSkipAfterDislike(
                    previousStatus = previousStatus,
                    targetVideoId = song.videoId,
                    currentVideoId = player.song?.videoId,
                )
            ) {
                controller?.seekToNextMediaItem()
            }
        },
        onAddToPlaylist = {
            onClearSongActions()
            if (song.localUri != null && (song.videoId.startsWith("content://") || song.videoId.startsWith("file://"))) {
                onOpenOfflinePlaylistTarget(song)
            } else {
                viewModel.loadPlaylists()
                onOpenPlaylistTarget(song)
            }
        },
        onRemoveFromPlaylist = editable?.let {
            {
                onClearSongActions()
                viewModel.removeFromPlaylist(it.browseId, song)
            }
        } ?: detailBrowseId
            ?.takeIf { !fromPlayer && song.localUri != null && OfflinePlaylists.isOfflinePlaylist(it) }
            ?.let { id ->
                {
                    onClearSongActions()
                    OfflinePlaylists.remove(id, song)
                }
            } ?: detailBrowseId
            ?.takeIf { id -> !fromPlayer && localPlaylists.any { it.browseId == id } }
            ?.let { id ->
                {
                    onClearSongActions()
                    com.music.bitchord.data.spotify.LocalPlaylistStore.removeSong(id, song)
                    viewModel.reloadLocalDetail(id)
                }
            },
        onRemoveFromCache = if (inCache) {
            {
                onClearSongActions()
                removeFromCache(listOf(song))
            }
        } else {
            null
        },
        onRemoveFromHistory = song.feedbackToken?.takeIf { menuFromHistory }?.let { token ->
            {
                onClearSongActions()
                viewModel.removeFromHistory(token, onFailure = {
                    Toast.makeText(context, R.string.remove_from_history_failed, Toast.LENGTH_SHORT).show()
                })
            }
        },
        onOpenAlbum = { id ->
            openPage(id, song.albumName ?: song.title, song.artist, BrowseType.ALBUM)
        },
        onOpenArtist = { id ->
            openPage(id, song.artist, context.getString(R.string.artist), BrowseType.ARTIST)
        },
        resolvingLinks = if (fromPlayer && !fromQueue) linksLoading else needsLinks && menuLinksLoading,
        showSleepTimer = fromPlayer && !fromQueue,
        onRollbackToOriginal = if (fromPlayer &&
            song.hasYouTubeOriginal() &&
            song.localUri == null &&
            song.videoId !in pinnedToOriginal &&
            !playingYouTubesOwn(song.videoId, controller) &&
            controller?.currentMediaItem?.mediaId == song.videoId
        ) {
            {
                controller?.revertToOriginal()
                onClearSongActions()
            }
        } else {
            null
        },
        onUpgradeQuality = if (fromPlayer &&
            (song.videoId in pinnedToOriginal || playingYouTubesOwn(song.videoId, controller)) &&
            song.localUri == null &&
            controller?.currentMediaItem?.mediaId == song.videoId
        ) {
            {
                controller.upgradeQuality()
                onClearSongActions()
            }
        } else {
            null
        },
        upgradeQualityInProgress = fromPlayer && song.videoId in qualityUpgradesInFlight,
        onToggleAudioVersion = onToggleVersion,
        isAudioVersion = menuIsAudioVersion,
        audioVersionMissing = song.videoId in missingVersions,
        onShare = share.takeIf { song.videoId.isNotBlank() },
        onCopyLog = if (fromPlayer && !fromQueue) {
            {
                onClearSongActions()
                scope.launch {
                    val text = TrackLog.forTrack(song, NerdStats.current.value)
                    clipboard.setText(AnnotatedString(text))
                    Toast.makeText(
                        context,
                        context.resources.getQuantityString(
                            R.plurals.log_copied_line_count,
                            text.lineSequence().count(),
                            text.lineSequence().count(),
                        ),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        } else {
            null
        },
        onLyricsOffset = if (fromPlayer && !fromQueue) {
            {
                onClearSongActions()
                onShowLyricsOffset()
            }
        } else {
            null
        },
        onAutomixOverview = if (fromPlayer && !fromQueue && automixOn) {
            {
                onClearSongActions()
                MixViewRequest.open = true
            }
        } else {
            null
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun NowPlayingModalOverlay(
    playerSong: Song,
    reducePlayerMotion: Boolean,
    reduceDynamicBlur: Boolean,
    playerSheetMotion: PlayerSheetMotion,
    playerDock: PlayerDock,
    activeDock: PlayerDock?,
    playerSheetNestedScroll: NestedScrollConnection,
    playerLiveCanvas: Boolean,
    playerBackdrop: SnapshotBackdrop,
    livePlayerBackdrop: LayerBackdrop,
    songActions: Song?,
    songMenuOrigin: HeldItem?,
    songMenuAnchor: Rect?,
    menuFromPlayer: Boolean,
    menuFromQueue: Boolean,
    viewModel: MainViewModel,
    dismissPlayer: () -> Unit,
    onShowNowPlayingChange: (Boolean) -> Unit,
    onDismissSongActions: () -> Unit,
    nowPlaying: @Composable (Song) -> Unit,
    songMenuBody: @Composable (Song) -> Unit,
) {
    val sheetDensity = LocalDensity.current
    val confirmSheetValue: (SheetValue) -> Boolean = { value ->
        if (value == SheetValue.Hidden && !reducePlayerMotion) {
            playerSheetMotion.close()
            false
        } else {
            true
        }
    }
    val nowPlayingSheetState = rememberSaveable(
        saver = SheetState.Saver(
            skipPartiallyExpanded = true,
            confirmValueChange = confirmSheetValue,
            density = sheetDensity,
            skipHiddenState = false,
        ),
    ) {
        SheetState(
            skipPartiallyExpanded = true,
            density = sheetDensity,
            initialValue = if (playerSheetMotion.holding) SheetValue.Expanded else SheetValue.Hidden,
            confirmValueChange = confirmSheetValue,
        )
    }
    DisposableEffect(nowPlayingSheetState) {
        playerSheetMotion.sheet = nowPlayingSheetState
        playerDock.sheetOffset = playerSheetMotion::position
        onDispose {
            playerDock.sheetOffset = null
            playerSheetMotion.onSheetGone()
        }
    }
    ModalBottomSheet(
        onDismissRequest = { onShowNowPlayingChange(false) },
        sheetState = nowPlayingSheetState,
        scrimColor = if (reducePlayerMotion) BottomSheetDefaults.ScrimColor else Color.Transparent,
        shape = PlayerSheetShape,
        containerColor = Color.Transparent,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
        sheetMaxWidth = Dp.Unspecified,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = reducePlayerMotion),
    ) {
        BackHandler(enabled = !reducePlayerMotion) { playerSheetMotion.close() }
        val sheetWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        DacVolumeKeys()
        DisposableEffect(sheetWindow, reducePlayerMotion) {
            if (!reducePlayerMotion) playerSheetMotion.attachWindow(sheetWindow)
            onDispose { }
        }
        val playerMenuHaze = remember { HazeState() }
        Box(
            Modifier
                .offset { IntOffset(0, playerSheetMotion.contentOffsetPx()) }
                .drawBehind {
                    val open = playerDock.openFraction()
                    if (!reducePlayerMotion && open > 0f && !(open >= 1f && playerDock.attached)) {
                        val top = playerSheetMotion.position().takeUnless { it.isNaN() } ?: 0f
                        drawRect(
                            color = Color.Black.copy(alpha = PLAYER_SCRIM_ALPHA * open),
                            topLeft = Offset(0f, -top.toInt().toFloat()),
                            size = Size(size.width, size.height),
                        )
                    }
                }
                .guardSheetFromContentTouches(nowPlayingSheetState)
                .nestedScroll(playerSheetNestedScroll)
                .onSizeChanged {
                    playerDock.sheetTravel = it.height.toFloat()
                    playerSheetMotion.laidOut = true
                },
        ) {
            val playerMenuUp = songActions != null && songMenuOrigin == null && menuFromPlayer
            LaunchedEffect(playerMenuUp, reduceDynamicBlur) {
                if (!playerMenuUp || reduceDynamicBlur) {
                    delay(SNAPSHOT_RELEASE_DELAY_MS)
                    playerBackdrop.release()
                }
            }
            val glassActive = LocalLiquidGlassEnabled.current && isGlassSupported()
            val isAmoled = LocalIsAmoled.current
            val captureBlur = glassActive && !reduceDynamicBlur && !isAmoled
            Box(
                when {
                    !captureBlur -> Modifier
                    playerLiveCanvas -> Modifier.layerBackdrop(livePlayerBackdrop)
                    else -> Modifier.snapshotBackdropSource(playerBackdrop)
                }.then(
                    if (!captureBlur) Modifier else Modifier.hazeSource(playerMenuHaze),
                ),
            ) {
                CompositionLocalProvider(LocalPlayerDock provides activeDock) {
                    nowPlaying(playerSong)
                }
            }
            IosMenuPopover(
                item = songActions?.takeIf { songMenuOrigin == null && menuFromPlayer },
                anchor = songMenuAnchor,
                onDismiss = onDismissSongActions,
                backdrop = if (playerLiveCanvas) livePlayerBackdrop else playerBackdrop,
            ) { song ->
                songMenuBody(song)
            }
            HeldContextMenu(
                item = songActions?.takeIf { menuFromPlayer },
                held = songMenuOrigin,
                hazeState = playerMenuHaze,
                inPlayerSheet = true,
                preview = if (menuFromQueue) {
                    { song -> com.music.bitchord.ui.player.QueueSongPreview(song) }
                } else null,
                onDismiss = onDismissSongActions,
                onPreviewClick = { song ->
                    song.albumId?.let { id ->
                        onDismissSongActions()
                        dismissPlayer()
                        viewModel.openDetail(id, song.albumName ?: song.title, song.artist, song.thumbnailUrl, BrowseType.ALBUM)
                    }
                },
            ) { song ->
                songMenuBody(song)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BrowseActionsOverlay(
    browseActions: BrowseTarget?,
    browseMenuOrigin: HeldItem?,
    browseMenuAnchor: Rect?,
    browseRenameInSheet: Boolean,
    hazeState: HazeState,
    pageBackdrop: SnapshotBackdrop,
    viewModel: MainViewModel,
    detailBrowseId: String?,
    signedIn: Boolean,
    playlists: List<UserPlaylist>,
    localPlaylists: List<com.music.bitchord.data.spotify.LocalPlaylist>,
    play: (List<Song>, Int) -> Unit,
    playSongsNext: (List<Song>) -> Unit,
    addSongsToQueue: (List<Song>) -> Unit,
    withBrowseSongs: (BrowseTarget, (List<Song>) -> Unit) -> Unit,
    startDownload: (List<Song>, DownloadTarget?) -> Unit,
    onDismiss: () -> Unit,
    onRenameInSheet: () -> Unit,
    onClearOverlayState: () -> Unit,
    onAlbumPlaylistTarget: (BrowseTarget) -> Unit,
    onStartReorder: (UserPlaylist) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val browseMenuBody: @Composable (BrowseTarget) -> Unit = { target ->
        val act: ((List<Song>) -> Unit) -> () -> Unit = { action ->
            {
                onDismiss()
                withBrowseSongs(target, action)
            }
        }
        LaunchedEffect(target.browseId) {
            viewModel.resolvePlaylistOwnership(target.browseId)
        }
        val ownedPlaylists by viewModel.playlistOwned.collectAsStateWithLifecycle()
        val playlist = target.browseId
            ?.takeIf { signedIn && ownedPlaylists[it] == true }
            ?.let { id -> playlists.firstOrNull { it.browseId == id } }
        val remote = target.browseId?.startsWith("local:") == false
        val downloadable = remote ||
            target.browseId?.startsWith("local:playlist:sp_local_") == true
        val pinnedPlaylists by AppSettings.pinnedPlaylists.collectAsStateWithLifecycle()
        val pinnableId = target.browseId?.takeIf { id ->
            id.isNotBlank() &&
                (target.type == BrowseType.PLAYLIST ||
                    target.type == BrowseType.ALBUM ||
                    target.type == BrowseType.ARTIST ||
                    target.type == BrowseType.OTHER) &&
                !id.startsWith(OfflinePlaylists.PREFIX) &&
                !id.startsWith(LocalGroups.PREFIX) &&
                !id.isDeviceFolder()
        }
        val offlineEditable = OfflinePlaylists.get(target.browseId)?.takeUnless { it.isLiked }
        val importEditable = localPlaylists.firstOrNull { it.browseId == target.browseId }
        BrowseActionsMenu(
            target = target.copy(
                playlist = playlist ?: offlineEditable?.let {
                    UserPlaylist(playlistId = it.id, title = it.title, subtitle = "", thumbnailUrl = null)
                } ?: importEditable?.let {
                    UserPlaylist(playlistId = it.id, title = it.title, subtitle = "", thumbnailUrl = null)
                },
            ),
            onRenameInSheet = onRenameInSheet,
            startRenaming = browseRenameInSheet,
            onPlayNext = act(playSongsNext),
            onAddToQueue = act(addSongsToQueue),
            onPlay = act { songs ->
                QueueShuffle.disableForNextQueue()
                play(songs, 0)
            }.takeIf { target.fromCard },
            onShuffle = act { songs ->
                QueueShuffle.enableForNextQueue()
                play(songs, songs.indices.random())
            }.takeIf { target.fromCard },
            onAddToPlaylists = if (target.type == BrowseType.ALBUM && target.browseId != null && signedIn) {
                {
                    onDismiss()
                    viewModel.loadPlaylists()
                    withBrowseSongs(target) { songs ->
                        if (songs.isNotEmpty()) onAlbumPlaylistTarget(target.copy(songs = songs))
                    }
                }
            } else {
                null
            },
            onOpen = target.browseId
                ?.takeIf { target.fromCard }
                ?.let { id ->
                    {
                        onDismiss()
                        viewModel.openDetail(
                            browseId = id,
                            title = target.title,
                            subtitle = target.subtitle,
                            thumbnailUrl = target.thumbnailUrl,
                            type = target.type,
                        )
                    }
                },
            onDownloadAll = act { songs ->
                startDownload(
                    songs,
                    target.browseId
                        ?.takeIf { target.type != BrowseType.ARTIST }
                        ?.let { id ->
                            DownloadTarget(
                                id = id,
                                title = target.title,
                                subtitle = target.subtitle,
                                thumbnailUrl = target.thumbnailUrl,
                                playlist = target.type == BrowseType.PLAYLIST,
                            )
                        },
                )
            }.takeIf { downloadable },
            onShare = target.browseId
                ?.takeIf { remote && (target.type == BrowseType.ALBUM || target.type == BrowseType.PLAYLIST) }
                ?.let { id ->
                    {
                        val url = if (target.type == BrowseType.PLAYLIST) {
                            "https://music.youtube.com/playlist?list=${id.removePrefix("VL")}"
                        } else {
                            "https://music.youtube.com/browse/$id"
                        }
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, url)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, target.title))
                        onDismiss()
                    }
                },
            isPinned = pinnableId != null && pinnableId in pinnedPlaylists,
            onTogglePin = pinnableId?.let { id ->
                {
                    val nowPinned = AppSettings.togglePinnedPlaylist(id)
                    if (nowPinned) {
                        PinnedItemMetadataStore.record(
                            PinnedCardItem(
                                browseId = id,
                                title = target.title,
                                subtitle = target.subtitle,
                                thumbnailUrl = target.thumbnailUrl,
                                type = target.type,
                            ),
                        )
                    } else if (id !in pinnedPlaylists) {
                        Toast.makeText(
                            context,
                            context.getString(
                                R.string.pinned_playlist_limit,
                                AppSettings.MAX_PINNED_PLAYLISTS,
                            ),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                    onDismiss()
                }
            },
            onRename = playlist?.let { p ->
                { name: String ->
                    onDismiss()
                    viewModel.renamePlaylist(p, name)
                }
            } ?: offlineEditable?.let { p ->
                { name: String ->
                    onDismiss()
                    OfflinePlaylists.rename(p.browseId, name)
                    viewModel.retitleDetail(p.browseId, name.trim())
                }
            } ?: importEditable?.let { p ->
                { name: String ->
                    onDismiss()
                    com.music.bitchord.data.spotify.LocalPlaylistStore.renamePlaylist(p.browseId, name.trim())
                    viewModel.retitleDetail(p.browseId, name.trim())
                }
            },
            onReorder = playlist?.let { p ->
                {
                    onDismiss()
                    if (detailBrowseId != p.browseId) {
                        viewModel.openDetail(
                            browseId = p.browseId,
                            title = p.title,
                            subtitle = p.subtitle,
                            thumbnailUrl = p.thumbnailUrl,
                            type = BrowseType.PLAYLIST,
                        )
                    }
                    onStartReorder(p)
                }
            },
            onDelete = playlist?.let { p ->
                {
                    onDismiss()
                    viewModel.deletePlaylist(p)
                }
            } ?: offlineEditable?.let { p ->
                {
                    onDismiss()
                    if (detailBrowseId == p.browseId) viewModel.closeDetail()
                    OfflinePlaylists.delete(p.browseId)
                }
            } ?: importEditable?.let { p ->
                {
                    onDismiss()
                    if (detailBrowseId == p.browseId) viewModel.closeDetail()
                    com.music.bitchord.data.spotify.LocalPlaylistStore.deletePlaylist(p.browseId)
                }
            },
            onDeleteDownload = target.downloadId?.let { id ->
                {
                    onDismiss()
                    scope.launch { Downloads.deleteCollection(context, id) }
                }
            },
        )
    }
    Isolated {
        browseActions?.takeIf { browseRenameInSheet }?.let { target ->
            ModalBottomSheet(
                onDismissRequest = onDismiss,
                containerColor = MaterialTheme.colorScheme.background,
            ) {
                browseMenuBody(target)
            }
        }
        HeldContextMenu(
            item = browseActions,
            held = browseMenuOrigin,
            hazeState = hazeState,
            onDismiss = onDismiss,
            onPreviewClick = { target ->
                target.browseId?.let { id ->
                    onDismiss()
                    viewModel.openDetail(
                        browseId = id,
                        title = target.title,
                        subtitle = target.subtitle,
                        thumbnailUrl = target.thumbnailUrl,
                        type = target.type,
                    )
                }
            },
        ) { target ->
            browseMenuBody(target)
        }
        IosMenuPopover(
            item = browseActions?.takeIf { browseMenuOrigin == null && !browseRenameInSheet },
            anchor = browseMenuAnchor,
            onDismiss = onDismiss,
            backdrop = pageBackdrop,
            hazeState = hazeState,
        ) { target ->
            browseMenuBody(target)
        }
        LaunchedEffect(browseActions == null) {
            if (browseActions == null) onClearOverlayState()
        }
    }
}


@Stable
internal class BitChordDialogStates {
    var showSpotifyCanvasAuth by mutableStateOf(false)
    var editingSource by mutableStateOf<SourceConfig?>(null)
    var choosingSourceQuality by mutableStateOf<SourceConfig?>(null)
    var confirmJioSaavn by mutableStateOf(false)
    var confirmBitPerfect by mutableStateOf<BitPerfectMode?>(null)
    var confirmFixedVolume by mutableStateOf(false)
    var blockedAddonSong by mutableStateOf<Song?>(null)
    var addonLeftOutOfDownload by mutableStateOf<Pair<String, SourceRegistry.DownloadExclusion>?>(null)
    var editingPartyServer by mutableStateOf(false)
    var editingSignatureApi by mutableStateOf(false)
    var showLyricsSources by mutableStateOf(false)
    var showAppLanguage by mutableStateOf(false)
    var showTranslationLanguage by mutableStateOf(false)
    var showAccountSelector by mutableStateOf(false)
    var showListenBrainzLogin by mutableStateOf(false)
    var showLastfmLogin by mutableStateOf(false)
    var showWebDavEditor by mutableStateOf(false)
    var showSmbEditor by mutableStateOf(false)
    var showDiscordLogin by mutableStateOf(false)
    var showSpotifyLogin by mutableStateOf(false)
    var discordDialog by mutableStateOf<DiscordDialog?>(null)
    var showUpdateDialog by mutableStateOf(false)
    var songSortMenuOpen by mutableStateOf(false)
    var folderMenuOpen by mutableStateOf(false)
}

/** Safely converts a nullable Float to non-null, defaulting to 0f for null. */
