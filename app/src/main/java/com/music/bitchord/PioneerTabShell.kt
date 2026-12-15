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

private const val SCROLL_TO_TOP_DURATION_MS = 550

/** Number of items above which we treat a list as "far" and do a bounded jump near the top. */
private const val FAR_LIST_THRESHOLD = 15


internal fun String?.isDeviceFolder(): Boolean =
    this != null && startsWith("local:") &&
        !startsWith(Downloads.PLAYLIST_PREFIX) && !startsWith(LocalGroups.PREFIX) &&
        !startsWith(OfflinePlaylists.PREFIX)

/**
 * Whether [videoId] is the track playing, and is known to be playing YouTube's
 * own copy — which decides whether the player menu leads with "Revert to
 * original" or with "Upgrade quality".
 *
 * See [QualityUpgrade.isKnownToBePlayingYouTubesOwn] for why "known" is doing
 * real work here: an unresolved track playing off the disk cache is judged by
 * the origin its cache entry was tagged with, and keeps the revert on offer
 * only when the entry has none.
 */

internal const val TAB_HOME = 0
internal const val TAB_EXPLORE = 1
internal const val TAB_RADIO = 2
internal const val TAB_LIBRARY = 3
internal const val TAB_SEARCH = 4

internal fun tabToPioneerHub(tab: Int): PioneerHub = when (tab) {
    TAB_EXPLORE, TAB_RADIO, TAB_SEARCH -> PioneerHub.DISCOVER
    TAB_LIBRARY -> PioneerHub.LIBRARY
    else -> PioneerHub.HOME
}

internal fun pioneerHubToTab(hub: PioneerHub): Int = when (hub) {
    PioneerHub.DISCOVER -> TAB_EXPLORE
    PioneerHub.HOME -> TAB_HOME
    PioneerHub.LIBRARY -> TAB_LIBRARY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RoutePageContent(
    pageRoute: AppRoute,
    viewModel: MainViewModel,
    navigator: AppNavigator,
    player: PlayerState,
    listPadding: PaddingValues,
    windowWidth: Dp,
    signedIn: Boolean,
    account: Account?,
    selectedChannelName: String?,
    historyState: UiState<List<Song>>,
    historyListState: LazyListState,
    libraryShowAllGridState: LazyGridState,
    moodsGridState: LazyGridState,
    replay: ReplayState,
    setReplayPeriod: (ReplayPeriod) -> Unit,
    replayListState: LazyListState,
    replayLandingPage: ReplayStoryPage,
    driveAlerts: DriveBackupAlerts,
    activeJamInviteCode: String?,
    activeJamInviteServer: String?,
    historyLabel: String,
    replayLabel: String,
    playFrom: (List<Song>, Int, QueueSource) -> Unit,
    playRadio: (Song, QueueSource) -> Unit,
    onSongLongPressFromHistory: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onLibraryItemClick: (ShelfItem) -> Unit,
    onBrowseLongPress: (ShelfItem) -> Unit,
    onNewPlaylist: () -> Unit,
    playMood: (TopPickMood, String) -> Unit,
    onOpenReplayStory: (ReplayStoryPage) -> Unit,
    onShareReplay: () -> Unit,
    onOpenReplayFromSettings: () -> Unit,
    openByName: (String?, String, String?, BrowseType, String?) -> Unit,
    onSignIn: () -> Unit,
    onOpenSpotifyLogin: () -> Unit,
    onOpenSpotifyCanvasAuth: () -> Unit,
    onOpenDiscordLogin: () -> Unit,
    onOpenDiscordDialog: (DiscordDialog) -> Unit,
    onOpenAccountSelector: () -> Unit,
    onOpenListenBrainzLogin: () -> Unit,
    onOpenLastfmLogin: () -> Unit,
    onEditSource: (SourceConfig) -> Unit,
    onChooseSourceQuality: (SourceConfig) -> Unit,
    onEditWebDav: () -> Unit,
    onEditSmb: () -> Unit,
    onConfirmJioSaavn: () -> Unit,
    onJamInviteHandled: () -> Unit,
    onEditPartyServer: () -> Unit,
    onConfirmBitPerfect: (BitPerfectMode) -> Unit,
    onConfirmFixedVolume: () -> Unit,
    onLyricsSources: () -> Unit,
    onTranslationLanguage: () -> Unit,
    onAppLanguage: () -> Unit,
    onEditSignatureApi: () -> Unit,
    contextProfileTargets: List<PinnedCardItem>,
    onPlayContextProfile: (ContextProfile) -> Unit,
) {
    val context = LocalContext.current
    when (pageRoute) {
        AppRoute.History -> HistoryScreen(
            state = historyState,
            listState = historyListState,
            currentSong = player.song,
            isPlaying = player.isPlaying,
            onSongClick = { songs, index ->
                playFrom(songs, index, QueueSource(historyLabel, PlaybackSourceType.HISTORY))
            },
            onSongLongPress = onSongLongPressFromHistory,
            onSongSwipe = onSongSwipe,
            onRetry = viewModel::loadHistory,
            contentPadding = listPadding,
        )
        is AppRoute.LibraryShowAll -> LibraryGridPage(
            shelf = pageRoute.shelf,
            gridState = libraryShowAllGridState,
            onItemClick = onLibraryItemClick,
            onItemLongPress = onBrowseLongPress,
            onNewPlaylist = if (pageRoute.shelf.title == YtMusicRepository.PLAYLISTS_SHELF) {
                onNewPlaylist
            } else {
                null
            },
            contentPadding = listPadding,
        )
        AppRoute.Moods -> MoodGridPage(
            gridState = moodsGridState,
            onClick = playMood,
            contentPadding = listPadding,
        )
        AppRoute.Replay -> ReplayScreen(
            state = replay,
            holder = account?.name.orEmpty(),
            onPeriodChange = setReplayPeriod,
            onOpenStory = onOpenReplayStory,
            onPlaySong = { song ->
                playRadio(song, QueueSource(replayLabel, PlaybackSourceType.REPLAY))
            },
            onOpenArtist = { id, name -> openByName(id, name, null, BrowseType.ARTIST, null) },
            onOpenAlbum = { id, title, artist, art -> openByName(id, title, artist, BrowseType.ALBUM, art) },
            onShare = onShareReplay,
            contentPadding = listPadding,
            listState = replayListState,
            landingPage = replayLandingPage,
        )
        AppRoute.Spotify -> SpotifyLibraryScreen(
            onOpenPlaylist = { playlist ->
                viewModel.openDetail(
                    browseId = SPOTIFY_PAGE_PREFIX + playlist.id,
                    title = playlist.name,
                    subtitle = playlist.owner ?: context.getString(R.string.spotify),
                    thumbnailUrl = playlist.imageUrl,
                    type = BrowseType.PLAYLIST,
                )
            },
            onOpenLogin = onOpenSpotifyLogin,
            onOpenTokenSetup = onOpenSpotifyCanvasAuth,
            contentPadding = listPadding,
        )
        AppRoute.Discord -> DiscordScreen(
            song = player.song,
            positionMs = player.position.positionMs,
            durationMs = player.durationMs,
            onOpenLogin = onOpenDiscordLogin,
            onOpenDialog = onOpenDiscordDialog,
            contentPadding = listPadding,
        )
        AppRoute.AccountScrobbling -> AccountAndScrobblingScreen(
            signedIn = signedIn,
            account = account,
            channelName = selectedChannelName,
            onSignIn = onSignIn,
            onSwitchChannel = onOpenAccountSelector,
            onSignOut = { viewModel.signOut() },
            onOpenListenBrainzLogin = onOpenListenBrainzLogin,
            onOpenLastfmLogin = onOpenLastfmLogin,
            onOpenDiscord = { navigator.push(AppRoute.Discord) },
            onOpenSpotify = { navigator.push(AppRoute.Spotify) },
            contentPadding = listPadding,
        )
        AppRoute.Sources -> SourcesScreen(
            contentPadding = listPadding,
            onEditSource = onEditSource,
            onChooseSourceQuality = onChooseSourceQuality,
            onEditWebDav = onEditWebDav,
            onEditSmb = onEditSmb,
            onConfirmJioSaavn = onConfirmJioSaavn,
        )
        AppRoute.Downloads -> DownloadManagerPage(
            onCleared = { navigator.pop() },
            contentPadding = listPadding,
        )
        AppRoute.WearOs -> WearOsScreen(contentPadding = listPadding)
        AppRoute.DriveBackup -> DriveBackupScreen(
            contentPadding = listPadding,
            onOpenDevices = { navigator.push(AppRoute.DriveDevices) },
            onConfirmDisconnect = { driveAlerts.disconnect = true },
            onConfirmRemove = { driveAlerts.remove = it },
            onRename = { driveAlerts.renaming = it },
        )
        AppRoute.DriveDevices -> DriveDevicesScreen(
            contentPadding = listPadding,
            onConfirmRestore = { driveAlerts.restore = it },
            onDone = { navigator.pop() },
        )
        AppRoute.ListenTogether -> ListenTogetherScreen(
            signedIn = signedIn,
            inviteCode = activeJamInviteCode,
            inviteServer = activeJamInviteServer,
            onInviteHandled = onJamInviteHandled,
            onSignIn = onSignIn,
            contentPadding = listPadding,
            onEditServer = onEditPartyServer,
        )
        AppRoute.Equalizer -> EqualizerScreen(
            contentPadding = listPadding,
            onOpenPresets = { navigator.push(AppRoute.EqualizerPresets) },
        )
        AppRoute.InkVisuals -> InkShaderStudioScreen(
            contentPadding = listPadding,
            currentArtworkUrl = player.song?.thumbnailUrl,
        )
        AppRoute.ContextProfiles -> ContextProfilesScreen(
            contentPadding = listPadding,
            availableTargets = contextProfileTargets,
            onPlayProfile = onPlayContextProfile,
        )
        AppRoute.EqualizerPresets -> EqualizerPresetPage(
            onChosen = { navigator.pop() },
            contentPadding = listPadding,
        )
        is AppRoute.SettingsChoice -> SettingsChoicePage(
            choice = pageRoute.choice,
            onChosen = { navigator.pop() },
            onConfirmBitPerfect = onConfirmBitPerfect,
            contentPadding = listPadding,
        )
        AppRoute.Settings, is AppRoute.SettingsSection -> SettingsScreen(
            section = (pageRoute as? AppRoute.SettingsSection)?.category,
            onOpenSection = { navigator.push(AppRoute.SettingsSection(it)) },
            onOpenChoice = { navigator.push(AppRoute.SettingsChoice(it)) },
            windowWidth = windowWidth,
            signedIn = signedIn,
            account = account,
            onSignIn = onSignIn,
            onSignOut = { viewModel.signOut() },
            onAccountScrobbling = { navigator.push(AppRoute.AccountScrobbling) },
            onEqualizer = { navigator.push(AppRoute.Equalizer) },
            onInkVisuals = { navigator.push(AppRoute.InkVisuals) },
            onContextProfiles = { navigator.push(AppRoute.ContextProfiles) },
            onOpenReplay = onOpenReplayFromSettings,
            onDriveBackup = { navigator.push(AppRoute.DriveBackup) },
            onLyricsSources = onLyricsSources,
            onTranslationLanguage = onTranslationLanguage,
            onSources = { navigator.push(AppRoute.Sources) },
            onListenTogether = { navigator.push(AppRoute.ListenTogether) },
            onWearOs = { navigator.push(AppRoute.WearOs) },
            onSpotifyCanvasAuth = onOpenSpotifyCanvasAuth,
            onAppLanguage = onAppLanguage,
            onEditSignatureApi = onEditSignatureApi,
            onConfirmBitPerfect = onConfirmBitPerfect,
            onConfirmFixedVolume = onConfirmFixedVolume,
            contentPadding = listPadding,
        )
        is AppRoute.ArtistShelf -> Unit
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MainTabShellHost(
    swipeShell: Boolean,
    activeTab: Int,
    pagerState: PagerState,
    playerSheetNestedScroll: NestedScrollConnection,
    viewModel: MainViewModel,
    navigator: AppNavigator,
    visibleHomeState: UiState<List<HomeShelf>>,
    homeListState: LazyListState,
    exploreListState: LazyListState,
    moodGenreListState: LazyListState,
    libraryListState: LazyListState,
    searchListState: LazyListState,
    mixesListState: LazyListState,
    discoverListState: LazyListState,
    homePull: PullToRefreshState,
    explorePull: PullToRefreshState,
    libraryPull: PullToRefreshState,
    mixesPull: PullToRefreshState,
    player: PlayerState,
    controller: MediaController?,
    discoverSearchActive: Boolean,
    searchFocusRequested: Boolean,
    onActivateSearch: () -> Unit,
    onSearchFocusHandled: () -> Unit,
    onSearchSourceChange: (SearchSource) -> Unit,
    addonCeiling: AudioQuality,
    searchLabel: String,
    exploreLabel: String,
    radioLabel: String,
    homeLabel: String,
    listPadding: PaddingValues,
    resolvedPinnedCards: List<PinnedCardItem>,
    quickResumeSong: Song?,
    lastPlayedSnapshot: LastPlayed.Snapshot?,
    deviceReleaseItems: List<ShelfItem>,
    localPlaylistItems: List<ShelfItem>,
    replayCards: List<ReplayHeroCard>,
    replayLoading: Boolean,
    replayMemberSince: String?,
    replayYearBadge: ReplayYearBadge?,
    hideRecents: Boolean,
    hideTopPicks: Boolean,
    hideHomeMoods: Boolean,
    artworkMotion: Boolean,
    shelfSong: (ShelfItem) -> Song?,
    playFrom: (List<Song>, Int, QueueSource) -> Unit,
    playRadio: (Song, QueueSource) -> Unit,
    openSongMenu: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onSetPlaylistTarget: (Song) -> Unit,
    onSetBlockedAddonSong: (Song) -> Unit,
    openBrowseMenu: (BrowseTarget) -> Unit,
    downloadIdFor: (String?) -> String?,
    onShelfLongPress: (ShelfItem) -> Unit,
    onBrowseLongPress: (ShelfItem) -> Unit,
    onLibraryItemClick: (ShelfItem) -> Unit,
    onNewPlaylist: () -> Unit,
    onImportSpotifyPlaylist: () -> Unit,
    onOpenReplay: (ReplayStoryPage) -> Unit,
    onPlayContextProfile: (ContextProfile) -> Unit,
    onSignIn: () -> Unit,
    openTopPick: ((TopPick, String) -> Unit)?,
    playMood: ((TopPickMood, String) -> Unit)?,
    togglePlayPause: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val signedIn by viewModel.signedIn.collectAsStateWithLifecycle()
    val account by viewModel.account.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val searchLoadingMore by viewModel.searchLoadingMore.collectAsStateWithLifecycle()
    val searchScrollReset by viewModel.searchScrollReset.collectAsStateWithLifecycle()
    val searchHistory by viewModel.searchHistory.collectAsStateWithLifecycle()
    val searchSuggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val typeaheadResults by viewModel.typeaheadResults.collectAsStateWithLifecycle()
    val searchSource by viewModel.searchSource.collectAsStateWithLifecycle()
    val libraryResults by viewModel.libraryResults.collectAsStateWithLifecycle()
    val addonResults by viewModel.addonResults.collectAsStateWithLifecycle()
    val addonSearchHistory by viewModel.addonSearchHistory.collectAsStateWithLifecycle()
    val mixesState by viewModel.mixes.collectAsStateWithLifecycle()
    val exploreState by viewModel.explore.collectAsStateWithLifecycle()
    val selectedMoodGenre by viewModel.selectedMoodGenre.collectAsStateWithLifecycle()
    val moodGenreShelves by viewModel.moodGenreShelves.collectAsStateWithLifecycle()
    val libraryState by viewModel.library.collectAsStateWithLifecycle()
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val topPicks by viewModel.topPicks.collectAsStateWithLifecycle()
    val topPicksLoading by viewModel.topPicksLoading.collectAsStateWithLifecycle()
    val homeLoadingMore by viewModel.homeLoadingMore.collectAsStateWithLifecycle()
    val homeRecentlyPlayedLoading by viewModel.homeRecentlyPlayedLoading.collectAsStateWithLifecycle()

    val searchCallbacks = MainTabSearchCallbacks(
        onSongClick = { songs, index ->
            songs.getOrNull(index)?.let { song ->
                viewModel.recordEntity(SearchHistoryEntity(
                    id = song.videoId,
                    title = song.title,
                    subtitle = song.artist.ifEmpty { "" },
                    artworkUrl = song.thumbnailUrl,
                    entityType = EntityType.TRACK,
                ))
                playRadio(song, QueueSource(searchLabel, PlaybackSourceType.SEARCH))
            }
        },
        onSongLongPress = openSongMenu,
        onSongSwipe = onSongSwipe,
        onTopResultPlay = { song ->
            viewModel.recordEntity(SearchHistoryEntity(
                id = song.videoId,
                title = song.title,
                subtitle = song.artist.ifEmpty { "" },
                artworkUrl = song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
            playRadio(song, QueueSource(searchLabel, PlaybackSourceType.SEARCH))
        },
        onTopResultPlaylist = { song ->
            viewModel.recordEntity(SearchHistoryEntity(
                id = song.videoId,
                title = song.title,
                subtitle = song.artist.ifEmpty { "" },
                artworkUrl = song.thumbnailUrl,
                entityType = EntityType.TRACK,
            ))
            viewModel.loadPlaylists()
            onSetPlaylistTarget(song)
        },
        onBrowseClick = { item ->
            viewModel.recordEntity(SearchHistoryEntity(
                id = item.browseId ?: "",
                title = item.title,
                subtitle = item.subtitle.ifBlank { "" },
                artworkUrl = item.thumbnailUrl,
                entityType = when (item.type) {
                    BrowseType.ALBUM -> EntityType.ALBUM
                    BrowseType.ARTIST -> EntityType.ARTIST
                    BrowseType.PLAYLIST -> EntityType.PLAYLIST
                    BrowseType.OTHER -> EntityType.OTHER
                },
            ))
            viewModel.openDetail(
                browseId = item.browseId,
                title = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                type = item.type,
            )
        },
        onBrowseLongPress = { item ->
            if (item.type != BrowseType.ARTIST) {
                openBrowseMenu(
                    BrowseTarget(
                        browseId = item.browseId,
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                        type = item.type,
                        downloadId = downloadIdFor(item.browseId),
                    ),
                )
            }
        },
        onHistoryClick = { entity ->
            when (entity.entityType) {
                EntityType.TRACK -> playRadio(
                    Song(
                        videoId = entity.id,
                        title = entity.title,
                        artist = entity.subtitle,
                        thumbnailUrl = entity.artworkUrl,
                    ),
                    QueueSource(entity.title, PlaybackSourceType.SEARCH),
                )
                EntityType.ALBUM, EntityType.ARTIST, EntityType.PLAYLIST, EntityType.OTHER -> {
                    viewModel.openDetail(
                        browseId = entity.id,
                        title = entity.title,
                        subtitle = entity.subtitle,
                        thumbnailUrl = entity.artworkUrl,
                    )
                }
            }
        },
        isBlocked = { song ->
            val configId = SourceRegistry.parseTrackKey(song.videoId)?.first
            !SourceRegistry.permitsForPlayback(configId, addonCeiling)
        },
        onBlockedSongClick = onSetBlockedAddonSong,
        onLibrarySongClick = { songs, index ->
            playFrom(
                songs,
                index,
                if (searchSource == SearchSource.ADDONS) {
                    QueueSource(
                        context.getString(R.string.search_source_addons),
                        PlaybackSourceType.BROWSE,
                        "addons:search",
                    )
                } else {
                    QueueSource(
                        context.getString(R.string.local_music),
                        PlaybackSourceType.BROWSE,
                        "local:all",
                    )
                },
            )
        },
        sourceSwitcher = {
            SegmentedControl(
                options = listOf(
                    stringResource(R.string.search_source_youtube),
                    stringResource(R.string.library),
                    stringResource(R.string.search_source_addons),
                ),
                selectedIndex = searchSource.ordinal,
                onSelect = { index -> onSearchSourceChange(SearchSource.entries[index]) },
            )
        },
    )
    val onMoodGenreItemClick: (ShelfItem) -> Unit = { item ->
        val category = selectedMoodGenre
        item.videoId?.let { videoId ->
            playRadio(
                Song(
                    videoId = videoId,
                    title = item.title,
                    artist = InnertubeParser.artistFromSubtitle(item.subtitle),
                    thumbnailUrl = item.thumbnailUrl,
                    isVideo = item.isVideo,
                ),
                QueueSource(
                    category?.title ?: exploreLabel,
                    PlaybackSourceType.EXPLORE,
                    category?.browseId,
                ),
            )
        } ?: item.browseId?.let { browseId ->
            viewModel.openDetail(
                browseId = browseId,
                title = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
            )
        }
    }
    val libraryTabContent: @Composable () -> Unit = {
        LibraryScreen(
            signedIn = signedIn,
            state = libraryState,
            listState = libraryListState,
            onShelfItemClick = onLibraryItemClick,
            onShelfItemLongPress = onBrowseLongPress,
            onNewPlaylist = onNewPlaylist,
            onImportSpotifyPlaylist = onImportSpotifyPlaylist,
            onShowAll = { shelf -> navigator.push(AppRoute.LibraryShowAll(shelf)) },
            replay = {
                LibraryReplayEntry(
                    cards = replayCards,
                    loading = replayLoading,
                    holder = account?.name.orEmpty(),
                    memberSince = replayMemberSince,
                    onOpenReplay = onOpenReplay,
                )
            },
            onSignIn = onSignIn,
            onRetry = viewModel::loadLibrary,
            refreshing = MainViewModel.Feed.LIBRARY in refreshing,
            onRefresh = { viewModel.refresh(MainViewModel.Feed.LIBRARY) },
            pullState = libraryPull,
            contentPadding = listPadding,
            links = libraryLinks(),
            deviceItems = deviceReleaseItems + localPlaylistItems,
            showTitle = !swipeShell,
        )
    }

    if (swipeShell) {
        PioneerHubPager(
            pagerState = pagerState,
            playerSheetNestedScroll = playerSheetNestedScroll,
            viewModel = viewModel,
            query = query,
            discoverSearchActive = discoverSearchActive,
            onActivateSearch = onActivateSearch,
            filter = filter,
            player = player,
            results = results,
            searchLoadingMore = searchLoadingMore,
            searchListState = searchListState,
            searchScrollReset = searchScrollReset,
            searchFocusRequested = searchFocusRequested,
            onSearchFocusHandled = onSearchFocusHandled,
            searchHistory = searchHistory,
            searchSuggestions = searchSuggestions,
            typeaheadResults = typeaheadResults,
            searchSource = searchSource,
            addonResults = addonResults,
            addonSearchHistory = addonSearchHistory,
            libraryResults = libraryResults,
            searchCallbacks = searchCallbacks,
            mixesState = mixesState,
            signedIn = signedIn,
            onShelfLongPress = onShelfLongPress,
            onSignIn = onSignIn,
            exploreState = exploreState,
            selectedMoodGenre = selectedMoodGenre,
            moodGenreShelves = moodGenreShelves,
            onMoodGenreItemClick = onMoodGenreItemClick,
            discoverListState = discoverListState,
            moodGenreListState = moodGenreListState,
            explorePull = explorePull,
            refreshing = refreshing,
            listPadding = listPadding,
            resolvedPinnedCards = resolvedPinnedCards,
            quickResumeSong = quickResumeSong,
            onPinnedLongPress = { card ->
                openBrowseMenu(
                    BrowseTarget(
                        browseId = card.browseId,
                        title = card.title,
                        subtitle = card.subtitle,
                        thumbnailUrl = card.thumbnailUrl,
                        type = card.type,
                        downloadId = downloadIdFor(card.browseId),
                    ),
                )
            },
            onResumeCurrentOrQuickPlay = {
                val c = controller
                if (player.song != null || (c != null && c.mediaItemCount > 0)) {
                    togglePlayPause()
                } else {
                    lastPlayedSnapshot?.takeIf { it.songs.isNotEmpty() }?.let { snap ->
                        val current = snap.songs.getOrNull(snap.index)
                        playFrom(
                            snap.songs,
                            snap.index,
                            QueueSource(
                                title = current?.playbackSource ?: homeLabel,
                                type = current?.playbackSourceType ?: PlaybackSourceType.HOME,
                                id = current?.playbackSourceId,
                            ),
                        )
                    }
                }
            },
            onBrowseLibrary = {
                scope.launch {
                    pagerState.animateScrollToPage(PioneerHub.LIBRARY.pageIndex)
                }
            },
            replayYearBadge = replayYearBadge,
            onPlayContextProfile = onPlayContextProfile,
            onOpenContextProfiles = { navigator.push(AppRoute.ContextProfiles) },
            libraryTabContent = libraryTabContent,
        )
    } else {
        LegacyTabShell(
            activeTab = activeTab,
            viewModel = viewModel,
            visibleHomeState = visibleHomeState,
            homeListState = homeListState,
            player = player,
            signedIn = signedIn,
            onSignIn = onSignIn,
            shelfSong = shelfSong,
            playRadio = playRadio,
            onShelfLongPress = onShelfLongPress,
            refreshing = refreshing,
            homePull = homePull,
            listPadding = listPadding,
            homeLoadingMore = homeLoadingMore,
            homeRecentlyPlayedLoading = homeRecentlyPlayedLoading && !hideRecents,
            topPicks = topPicks,
            topPicksLoading = topPicksLoading,
            accountName = account?.name,
            openTopPick = openTopPick,
            playMood = playMood,
            onMoodsShowAll = { navigator.push(AppRoute.Moods) },
            artworkMotion = artworkMotion,
            replayYearBadge = replayYearBadge,
            selectedMoodGenre = selectedMoodGenre,
            moodGenreShelves = moodGenreShelves,
            moodGenreListState = moodGenreListState,
            onMoodGenreItemClick = onMoodGenreItemClick,
            exploreState = exploreState,
            exploreListState = exploreListState,
            explorePull = explorePull,
            query = query,
            filter = filter,
            results = results,
            searchLoadingMore = searchLoadingMore,
            searchListState = searchListState,
            searchScrollReset = searchScrollReset,
            searchFocusRequested = searchFocusRequested,
            onSearchFocusHandled = onSearchFocusHandled,
            searchCallbacks = searchCallbacks,
            searchHistory = searchHistory,
            searchSuggestions = searchSuggestions,
            typeaheadResults = typeaheadResults,
            searchSource = searchSource,
            libraryResults = libraryResults,
            addonResults = addonResults,
            addonSearchHistory = addonSearchHistory,
            radioLabel = radioLabel,
            mixesState = mixesState,
            mixesListState = mixesListState,
            mixesPull = mixesPull,
            libraryTabContent = libraryTabContent,
        )
    }
}

@Immutable
internal data class MainTabSearchCallbacks(
    val onSongClick: (List<Song>, Int) -> Unit,
    val onSongLongPress: (Song) -> Unit,
    val onSongSwipe: (Song) -> Unit,
    val onTopResultPlay: (Song) -> Unit,
    val onTopResultPlaylist: (Song) -> Unit,
    val onBrowseClick: (BrowseItem) -> Unit,
    val onBrowseLongPress: (BrowseItem) -> Unit,
    val onHistoryClick: (SearchHistoryEntity) -> Unit,
    val isBlocked: (Song) -> Boolean,
    val onBlockedSongClick: (Song) -> Unit,
    val onLibrarySongClick: (List<Song>, Int) -> Unit,
    val sourceSwitcher: @Composable () -> Unit,
)


@Composable
internal fun DetailPageContent(
    page: DetailPage,
    detail: DetailPage?,
    detailActiveShelf: HomeShelf?,
    pageDetailListState: LazyListState,
    viewModel: MainViewModel,
    navigator: AppNavigator,
    player: PlayerState,
    listPadding: PaddingValues,
    savedCollections: Map<String, SavedCollection>,
    localFolderStates: MutableMap<String, LocalFolderState>,
    folderSortOf: (String) -> LocalMusicSort,
    folderViewTypeOf: (String) -> LibraryViewType,
    webdavUrl: String,
    offlinePlaylistGroups: List<LocalGroup>,
    reorderTarget: UserPlaylist?,
    reorderEntries: UiState<List<Song>>,
    reorderSaving: Boolean,
    detailSearching: Boolean,
    signedIn: Boolean,
    releaseLibrary: Map<String, LibraryState>,
    songSort: SongSort,
    refusedByHost: () -> Boolean,
    playFrom: (List<Song>, Int, QueueSource, Boolean, String?) -> Unit,
    playRadio: (Song, QueueSource) -> Unit,
    shelfSong: (ShelfItem) -> Song?,
    onShelfLongPress: (ShelfItem) -> Unit,
    openSongMenu: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    openBrowseMenu: (BrowseTarget) -> Unit,
    downloadFromCache: (List<Song>) -> Unit,
    removeFromCache: (List<Song>) -> Unit,
    uploadToWebDav: (List<Song>) -> Unit,
    onCreateOfflinePlaylist: () -> Unit,
    onDetailSearchingChange: (Boolean) -> Unit,
    onReorderTargetChange: (UserPlaylist?) -> Unit,
    onReorderEntriesChange: (UiState<List<Song>>) -> Unit,
    onReorderSavingChange: (Boolean) -> Unit,
    showQueueNotice: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val folder = if (page.browseId.isDeviceFolder()) {
        val isDownloads = page.browseId == "local:downloads"
        val isCache = page.browseId == CACHE_FOLDER_BROWSE_ID
        val isDevice = page.browseId == "local:all"
        val folderSongs = (page.songs as? UiState.Success)?.data.orEmpty()
        val downloadCollections = remember(folderSongs, savedCollections, isDownloads) {
            if (isDownloads) Downloads.collectionsAmong(folderSongs) else emptyList()
        }
        LocalFolder(
            state = localFolderStates.getOrPut(page.browseId) { LocalFolderState() },
            sort = folderSortOf(page.browseId),
            viewType = folderViewTypeOf(page.browseId),
            collections = downloadCollections,
            selectable = isDownloads || isCache,
            onOpenGroup = viewModel::openLocalGroup,
            onGroupLongPress = { group ->
                openBrowseMenu(
                    BrowseTarget(
                        browseId = group.browseId,
                        title = group.title,
                        subtitle = group.subtitle,
                        thumbnailUrl = group.thumbnailUrl,
                        type = group.type,
                        songs = group.songs,
                        downloadId = group.downloadId,
                    ),
                )
            },
            onDelete = if (isDownloads) {
                { selected ->
                    scope.launch {
                        selected.forEach { song -> Downloads.delete(context, song.videoId) }
                    }
                }
            } else {
                null
            },
            onUpload = if (isDownloads &&
                com.music.bitchord.data.webdav.WebDavConfig.isConfigured(webdavUrl)
            ) {
                { selected -> uploadToWebDav(selected) }
            } else {
                null
            },
            onDownload = if (isCache) downloadFromCache else null,
            onRemoveFromCache = if (isCache) removeFromCache else null,
            tabs = if (isDevice) LocalFolderTab.DEVICE else LocalFolderTab.BASIC,
            playlists = if (isDevice) offlinePlaylistGroups else emptyList(),
            onCreatePlaylist = if (isDevice) onCreateOfflinePlaylist else null,
        )
    } else {
        null
    }
    val withAlbum: (Song) -> Song = { song ->
        if (page.type == BrowseType.ALBUM) {
            song.copy(albumName = song.albumName ?: page.title)
        } else {
            song
        }
    }
    fun playDetailSongs(songs: List<Song>, index: Int) {
        if (ListenTogether.state.value.controlsLocked) {
            refusedByHost()
            return
        }
        val source = QueueSource(
            page.title,
            PlaybackSourceType.BROWSE,
            page.browseId,
        )
        val selected = songs.getOrNull(index)
        val pageKeys = (page.songs as? UiState.Success)?.data.orEmpty().map { it.contextEntryKey() }
        val pageSongKeys = pageKeys.toHashSet()
        val useBounded =
            (page.type == BrowseType.ALBUM || page.type == BrowseType.PLAYLIST) &&
                selected?.contextEntryKey()?.let(pageSongKeys::contains) == true &&
                inPageOrder(songs.map { it.contextEntryKey() }, pageKeys) &&
                !CastController.state.value.casting
        val latestPage = if (useBounded) viewModel.takePlaybackContext(page.browseId) else null
        val latestSongs = latestPage
            ?.let { (it.songs as? UiState.Success)?.data.orEmpty() }
            ?.map(withAlbum)
            ?.takeIf { it.isNotEmpty() }
        val queue = latestSongs ?: songs.map(withAlbum)
        if (queue.isEmpty()) return
        val queueIndex = selected?.let { tapped ->
            queue.indexOfFirst { it.contextEntryKey() == tapped.contextEntryKey() }
        }?.takeIf { it >= 0 } ?: index
        playFrom(
            queue,
            queueIndex.coerceIn(queue.indices),
            source,
            useBounded,
            latestPage?.continuation ?: page.continuation,
        )
    }
    val reordering = reorderTarget?.takeIf { it.browseId == page.browseId }
    DetailScreen(
        page = page,
        currentSong = player.song,
        isPlaying = player.isPlaying,
        listState = pageDetailListState,
        activeShelf = detailActiveShelf,
        onActiveShelfChange = { shelf ->
            if (shelf != null) navigator.push(AppRoute.ArtistShelf(page.browseId, shelf))
            else navigator.pop()
        },
        onSongClick = ::playDetailSongs,
        onSongLongPress = { openSongMenu(withAlbum(it)) },
        onSongSwipe = { onSongSwipe(withAlbum(it)) },
        onPlay = { songs ->
            if (songs.isNotEmpty()) {
                QueueShuffle.disableForNextQueue()
                playDetailSongs(songs, 0)
            }
        },
        onShuffle = { songs ->
            if (songs.isNotEmpty()) {
                QueueShuffle.enableForNextQueue()
                playDetailSongs(songs, songs.indices.random())
            }
        },
        onSectionItemClick = { item ->
            val video = shelfSong(item)?.takeIf { item.browseId == null }
            if (video != null) {
                playRadio(video, QueueSource(page.title, PlaybackSourceType.BROWSE, page.browseId))
            } else {
                item.browseId?.let { id ->
                    viewModel.openDetail(
                        browseId = id,
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                        type = BrowseType.ALBUM,
                    )
                }
            }
        },
        onSectionItemLongPress = onShelfLongPress,
        searching = detailSearching && page.browseId == detail?.browseId,
        onSearchingChange = onDetailSearchingChange,
        onArtistClick = { id, name ->
            viewModel.openDetail(id, name, "Artist", null, BrowseType.ARTIST)
        },
        onAddSuggested = { song -> viewModel.addSuggestedSong(page.browseId, song) },
        onToggleLibrary = if (signedIn) {
            { viewModel.toggleLibrary(page.browseId) }
        } else {
            null
        },
        onToggleSubscription = if (signedIn) {
            { viewModel.toggleSubscription(page.browseId) }
        } else {
            null
        },
        releaseLibrary = releaseLibrary,
        onLoadReleaseLibrary = viewModel::loadReleaseLibrary,
        onToggleReleaseLibrary = if (signedIn) viewModel::toggleReleaseLibrary else null,
        songSort = songSort,
        folder = folder,
        contentPadding = listPadding,
        reorder = if (reordering != null) {
            { palette ->
                ReorderPlaylistPage(
                    playlist = reordering,
                    entries = reorderEntries,
                    saving = reorderSaving,
                    palette = palette,
                    contentPadding = PaddingValues(bottom = listPadding.calculateBottomPadding()),
                    onClose = { onReorderTargetChange(null) },
                    onSave = { reordered ->
                        val original = (reorderEntries as? UiState.Success)?.data.orEmpty()
                        onReorderSavingChange(true)
                        viewModel.reorderPlaylist(reordering, original, reordered) { saved ->
                            onReorderSavingChange(false)
                            showQueueNotice(
                                context.getString(
                                    if (saved) R.string.playlist_reordered else R.string.reorder_failed,
                                ),
                            )
                            if (saved && reorderTarget == reordering) onReorderTargetChange(null)
                        }
                    },
                )
            }
        } else {
            null
        },
    )
}


@Composable
internal fun rememberResolvedPinnedCards(
    pinnedPlaylists: List<String>,
    libraryState: UiState<LibraryPage>,
    mixesState: UiState<List<KeyedMix>>,
    homeState: UiState<List<HomeShelf>>,
    downloadedReleases: List<SavedCollection>,
    deviceReleaseItems: List<ShelfItem>,
    localPlaylistItems: List<ShelfItem>,
    browseTypeOf: (String) -> BrowseType,
): List<PinnedCardItem> {
    val pinnedMetaEntries by PinnedItemMetadataStore.entries.collectAsStateWithLifecycle()
    return remember(
        pinnedPlaylists,
        pinnedMetaEntries,
        libraryState,
        mixesState,
        homeState,
        downloadedReleases,
        deviceReleaseItems,
        localPlaylistItems,
    ) {
        val libShelves = (libraryState as? UiState.Success)?.data?.shelves.orEmpty()
        val mixesList = (mixesState as? UiState.Success)?.data.orEmpty()
        val homeShelves = (homeState as? UiState.Success)?.data.orEmpty()
        val localDownloads = (deviceReleaseItems + localPlaylistItems).mapNotNull { item ->
            val id = item.browseId ?: return@mapNotNull null
            PinnedCardItem(
                browseId = id,
                title = item.title,
                subtitle = item.subtitle,
                thumbnailUrl = item.thumbnailUrl,
                type = browseTypeOf(id),
            )
        } + downloadedReleases.map { release ->
            PinnedCardItem(
                browseId = release.id,
                title = release.title,
                subtitle = release.subtitle,
                thumbnailUrl = release.thumbnailUrl,
                type = if (release.playlist) BrowseType.PLAYLIST else BrowseType.ALBUM,
            )
        }
        PinnedItemMetadataStore.resolvePinnedCards(
            pinnedIds = pinnedPlaylists,
            libraryShelves = libShelves,
            mixes = mixesList,
            homeShelves = homeShelves,
            downloads = localDownloads,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PioneerHubPager(
    pagerState: PagerState,
    playerSheetNestedScroll: NestedScrollConnection,
    viewModel: MainViewModel,
    query: String,
    discoverSearchActive: Boolean,
    onActivateSearch: () -> Unit,
    filter: SearchFilter,
    player: PlayerState,
    results: UiState<List<SearchResult>>?,
    searchLoadingMore: Boolean,
    searchListState: LazyListState,
    searchScrollReset: Int,
    searchFocusRequested: Boolean,
    onSearchFocusHandled: () -> Unit,
    searchHistory: List<SearchHistoryEntity>,
    searchSuggestions: List<String>,
    typeaheadResults: List<SearchResult>,
    searchSource: SearchSource,
    addonResults: UiState<List<Song>>?,
    addonSearchHistory: List<String>,
    libraryResults: UiState<List<Song>>?,
    searchCallbacks: MainTabSearchCallbacks,
    mixesState: UiState<List<KeyedMix>>,
    signedIn: Boolean,
    onShelfLongPress: (ShelfItem) -> Unit,
    onSignIn: () -> Unit,
    exploreState: UiState<List<MoodGenreSection>>,
    selectedMoodGenre: MoodGenre?,
    moodGenreShelves: UiState<List<HomeShelf>>,
    onMoodGenreItemClick: (ShelfItem) -> Unit,
    discoverListState: LazyListState,
    moodGenreListState: LazyListState,
    explorePull: PullToRefreshState,
    refreshing: Set<MainViewModel.Feed>,
    listPadding: PaddingValues,
    resolvedPinnedCards: List<PinnedCardItem>,
    quickResumeSong: Song?,
    onPinnedLongPress: (PinnedCardItem) -> Unit,
    onResumeCurrentOrQuickPlay: () -> Unit,
    onBrowseLibrary: () -> Unit,
    replayYearBadge: ReplayYearBadge?,
    onPlayContextProfile: (ContextProfile) -> Unit,
    onOpenContextProfiles: () -> Unit,
    libraryTabContent: @Composable () -> Unit,
) {
    val activeContextProfile by AudioContextMonitor.activeProfile.collectAsStateWithLifecycle()
    val contextIsPrewarming by AudioContextMonitor.isPrewarming.collectAsStateWithLifecycle()
    val contextPrewarmedIds by AudioContextMonitor.prewarmedProfileIds.collectAsStateWithLifecycle()

    HorizontalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        modifier = Modifier
            .fillMaxSize()
            .highRefreshSurface(active = pagerState.isScrollInProgress)
            .systemGestureEdgeExclusion()
            .nestedScroll(playerSheetNestedScroll),
    ) { page ->
        when (PioneerHub.fromIndex(page)) {
            PioneerHub.DISCOVER -> DiscoverHubScreen(
                query = query,
                onQueryChange = viewModel::onQueryChange,
                searchActive = discoverSearchActive,
                onActivateSearch = onActivateSearch,
                filter = filter,
                currentSong = player.song,
                isPlaying = player.isPlaying,
                onFilterChange = viewModel::onFilterChange,
                results = results,
                loadingMore = searchLoadingMore,
                onLoadMore = viewModel::loadMoreSearchResults,
                searchListState = searchListState,
                scrollResetTrigger = searchScrollReset,
                focusRequested = searchFocusRequested,
                onFocusHandled = onSearchFocusHandled,
                onSongClick = searchCallbacks.onSongClick,
                onSongLongPress = searchCallbacks.onSongLongPress,
                onSongSwipe = searchCallbacks.onSongSwipe,
                onTopResultPlay = searchCallbacks.onTopResultPlay,
                onTopResultPlaylist = searchCallbacks.onTopResultPlaylist,
                onBrowseClick = searchCallbacks.onBrowseClick,
                onBrowseLongPress = searchCallbacks.onBrowseLongPress,
                history = searchHistory,
                suggestions = searchSuggestions,
                typeaheadResults = typeaheadResults,
                onSubmit = viewModel::submitSearch,
                onSuggestionClick = viewModel::searchFor,
                onHistoryClick = searchCallbacks.onHistoryClick,
                onHistoryRemove = viewModel::removeSearch,
                onHistoryClear = viewModel::clearSearchHistory,
                onTypeaheadLongPress = searchCallbacks.onSongLongPress,
                showSearchField = true,
                searchingLibrary = searchSource == SearchSource.LIBRARY,
                searchingAddons = searchSource == SearchSource.ADDONS,
                addonResults = addonResults,
                isBlocked = searchCallbacks.isBlocked,
                onBlockedSongClick = searchCallbacks.onBlockedSongClick,
                addonHistory = addonSearchHistory,
                onAddonHistoryClick = { term ->
                    viewModel.onQueryChange(term)
                    viewModel.submitSearch()
                },
                onAddonHistoryRemove = viewModel::removeAddonSearch,
                onAddonHistoryClear = viewModel::clearAddonSearchHistory,
                libraryResults = libraryResults,
                onLibrarySongClick = searchCallbacks.onLibrarySongClick,
                sourceSwitcher = searchCallbacks.sourceSwitcher,
                mixesState = mixesState,
                signedIn = signedIn,
                onMixClick = { item ->
                    item.browseId?.let { browseId ->
                        viewModel.openDetail(
                            browseId = browseId,
                            title = item.title,
                            subtitle = item.subtitle,
                            thumbnailUrl = item.thumbnailUrl,
                        )
                    }
                },
                onMixLongPress = onShelfLongPress,
                onMixRetry = viewModel::loadMixes,
                onSignIn = onSignIn,
                exploreState = exploreState,
                selectedMoodGenre = selectedMoodGenre,
                moodGenreShelves = moodGenreShelves,
                onCategoryClick = viewModel::openMoodGenre,
                onMoodGenreItemClick = onMoodGenreItemClick,
                onExploreRetry = viewModel::loadExplore,
                onMoodGenreRetry = { selectedMoodGenre?.let(viewModel::openMoodGenre) },
                listState = discoverListState,
                moodGenreListState = moodGenreListState,
                pullState = explorePull,
                refreshing = MainViewModel.Feed.EXPLORE in refreshing ||
                    MainViewModel.Feed.MIXES in refreshing,
                onRefresh = {
                    viewModel.refresh(MainViewModel.Feed.EXPLORE)
                    if (signedIn) viewModel.refresh(MainViewModel.Feed.MIXES)
                },
                contentPadding = listPadding,
                topPadding = topBarHeight() + 4.dp,
            )
            PioneerHub.HOME -> PinnedHomeScreen(
                pinnedItems = resolvedPinnedCards,
                currentSong = quickResumeSong,
                isPlaying = player.isPlaying,
                signedIn = signedIn,
                contentPadding = listPadding,
                onPinnedClick = { card ->
                    viewModel.openDetail(
                        browseId = card.browseId,
                        title = card.title,
                        subtitle = card.subtitle,
                        thumbnailUrl = card.thumbnailUrl,
                        type = card.type,
                    )
                },
                onPinnedLongPress = onPinnedLongPress,
                onResumeCurrentOrQuickPlay = onResumeCurrentOrQuickPlay,
                onBrowseLibrary = onBrowseLibrary,
                onSignIn = onSignIn,
                replayYear = replayYearBadge,
                activeContextProfile = activeContextProfile,
                isContextPrewarmed = activeContextProfile?.id in contextPrewarmedIds,
                isContextPrewarming = activeContextProfile != null && contextIsPrewarming,
                onPlayContextProfile = onPlayContextProfile,
                onOpenContextProfiles = onOpenContextProfiles,
            )
            PioneerHub.LIBRARY -> libraryTabContent()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LegacyTabShell(
    activeTab: Int,
    viewModel: MainViewModel,
    visibleHomeState: UiState<List<HomeShelf>>,
    homeListState: LazyListState,
    player: PlayerState,
    signedIn: Boolean,
    onSignIn: () -> Unit,
    shelfSong: (ShelfItem) -> Song?,
    playRadio: (Song, QueueSource) -> Unit,
    onShelfLongPress: (ShelfItem) -> Unit,
    refreshing: Set<MainViewModel.Feed>,
    homePull: PullToRefreshState,
    listPadding: PaddingValues,
    homeLoadingMore: Boolean,
    homeRecentlyPlayedLoading: Boolean,
    topPicks: List<TopPick>?,
    topPicksLoading: Boolean,
    accountName: String?,
    openTopPick: ((TopPick, String) -> Unit)?,
    playMood: ((TopPickMood, String) -> Unit)?,
    onMoodsShowAll: () -> Unit,
    artworkMotion: Boolean,
    replayYearBadge: ReplayYearBadge?,
    selectedMoodGenre: MoodGenre?,
    moodGenreShelves: UiState<List<HomeShelf>>,
    moodGenreListState: LazyListState,
    onMoodGenreItemClick: (ShelfItem) -> Unit,
    exploreState: UiState<List<MoodGenreSection>>,
    exploreListState: LazyListState,
    explorePull: PullToRefreshState,
    query: String,
    filter: SearchFilter,
    results: UiState<List<SearchResult>>?,
    searchLoadingMore: Boolean,
    searchListState: LazyListState,
    searchScrollReset: Int,
    searchFocusRequested: Boolean,
    onSearchFocusHandled: () -> Unit,
    searchCallbacks: MainTabSearchCallbacks,
    searchHistory: List<SearchHistoryEntity>,
    searchSuggestions: List<String>,
    typeaheadResults: List<SearchResult>,
    searchSource: SearchSource,
    libraryResults: UiState<List<Song>>?,
    addonResults: UiState<List<Song>>?,
    addonSearchHistory: List<String>,
    radioLabel: String,
    mixesState: UiState<List<KeyedMix>>,
    mixesListState: LazyListState,
    mixesPull: PullToRefreshState,
    libraryTabContent: @Composable () -> Unit,
) {
    when (activeTab) {
        TAB_HOME -> HomeScreen(
            state = visibleHomeState,
            listState = homeListState,
            currentSong = player.song,
            isPlaying = player.isPlaying,
            title = stringResource(R.string.listen_now),
            signedIn = signedIn,
            onSignIn = onSignIn,
            onItemClick = { item, shelfTitle ->
                val song = shelfSong(item)
                val browseId = item.browseId
                when {
                    song != null -> playRadio(
                        song,
                        QueueSource(shelfTitle, PlaybackSourceType.HOME),
                    )
                    browseId != null -> viewModel.openDetail(
                        browseId = browseId,
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                    )
                }
            },
            onItemLongPress = onShelfLongPress,
            onRetry = viewModel::loadHome,
            refreshing = MainViewModel.Feed.HOME in refreshing,
            onRefresh = { viewModel.refresh(MainViewModel.Feed.HOME) },
            pullState = homePull,
            contentPadding = listPadding,
            onLoadMore = viewModel::loadMoreHome,
            loadingMore = homeLoadingMore,
            recentlyPlayedLoading = homeRecentlyPlayedLoading,
            topPicks = topPicks,
            topPicksLoading = topPicksLoading,
            listenerName = accountName,
            onTopPickClick = openTopPick,
            onMoodClick = playMood,
            onMoodsShowAll = onMoodsShowAll,
            artworkMotion = artworkMotion,
            replayYear = replayYearBadge,
            onTopPickLongPress = { pick ->
                pick.browseId?.let { browseId ->
                    onShelfLongPress(
                        ShelfItem(
                            title = pick.title,
                            subtitle = pick.artistName.orEmpty(),
                            thumbnailUrl = pick.images.firstOrNull(),
                            videoId = null,
                            browseId = browseId,
                        ),
                    )
                }
            },
        )
        TAB_EXPLORE -> selectedMoodGenre?.let { category ->
            MoodGenrePlaylistsScreen(
                title = category.title,
                state = moodGenreShelves,
                listState = moodGenreListState,
                onItemClick = onMoodGenreItemClick,
                onRetry = { viewModel.openMoodGenre(category) },
                contentPadding = listPadding,
            )
        } ?: ExploreScreen(
            state = exploreState,
            listState = exploreListState,
            onCategoryClick = viewModel::openMoodGenre,
            onRetry = viewModel::loadExplore,
            refreshing = MainViewModel.Feed.EXPLORE in refreshing,
            onRefresh = { viewModel.refresh(MainViewModel.Feed.EXPLORE) },
            pullState = explorePull,
            contentPadding = listPadding,
        )
        TAB_SEARCH -> SearchScreen(
            query = query,
            onQueryChange = viewModel::onQueryChange,
            filter = filter,
            currentSong = player.song,
            isPlaying = player.isPlaying,
            onFilterChange = viewModel::onFilterChange,
            results = results,
            loadingMore = searchLoadingMore,
            onLoadMore = viewModel::loadMoreSearchResults,
            listState = searchListState,
            scrollResetTrigger = searchScrollReset,
            focusRequested = searchFocusRequested,
            onFocusHandled = onSearchFocusHandled,
            onSongClick = searchCallbacks.onSongClick,
            onSongLongPress = searchCallbacks.onSongLongPress,
            onSongSwipe = searchCallbacks.onSongSwipe,
            onTopResultPlay = searchCallbacks.onTopResultPlay,
            onTopResultPlaylist = searchCallbacks.onTopResultPlaylist,
            onBrowseClick = searchCallbacks.onBrowseClick,
            onBrowseLongPress = searchCallbacks.onBrowseLongPress,
            history = searchHistory,
            suggestions = searchSuggestions,
            typeaheadResults = typeaheadResults,
            onSubmit = viewModel::submitSearch,
            onSuggestionClick = viewModel::searchFor,
            onHistoryClick = searchCallbacks.onHistoryClick,
            onHistoryRemove = viewModel::removeSearch,
            onHistoryClear = viewModel::clearSearchHistory,
            onTypeaheadLongPress = searchCallbacks.onSongLongPress,
            contentPadding = listPadding,
            topPadding = topBarHeight() + 4.dp,
            showField = false,
            sourceSwitcher = searchCallbacks.sourceSwitcher,
            searchingLibrary = searchSource == SearchSource.LIBRARY,
            libraryResults = libraryResults,
            searchingAddons = searchSource == SearchSource.ADDONS,
            addonResults = addonResults,
            isBlocked = searchCallbacks.isBlocked,
            onBlockedSongClick = searchCallbacks.onBlockedSongClick,
            addonHistory = addonSearchHistory,
            onAddonHistoryClick = { term ->
                viewModel.onQueryChange(term)
                viewModel.submitSearch()
            },
            onAddonHistoryRemove = viewModel::removeAddonSearch,
            onAddonHistoryClear = viewModel::clearAddonSearchHistory,
            onLibrarySongClick = searchCallbacks.onLibrarySongClick,
        )
        TAB_RADIO -> MixesScreen(
            title = radioLabel,
            state = mixesState,
            signedIn = signedIn,
            listState = mixesListState,
            onItemClick = { item ->
                item.browseId?.let { browseId ->
                    viewModel.openDetail(
                        browseId = browseId,
                        title = item.title,
                        subtitle = item.subtitle,
                        thumbnailUrl = item.thumbnailUrl,
                    )
                }
            },
            onItemLongPress = onShelfLongPress,
            onRetry = viewModel::loadMixes,
            onSignIn = onSignIn,
            refreshing = MainViewModel.Feed.MIXES in refreshing,
            onRefresh = { viewModel.refresh(MainViewModel.Feed.MIXES) },
            pullState = mixesPull,
            contentPadding = listPadding,
        )
        else -> libraryTabContent()
    }
}

@Composable
internal fun BoxScope.SwipeShellBottomChrome(
    pagerState: PagerState,
    showNavigationBubbles: Boolean,
    hazeState: HazeState,
    queueNotice: QueueActionNotice?,
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    animationsActive: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    controlsLocked: Boolean,
    onBlockedControl: () -> Unit,
    dock: PlayerDock?,
    pull: MiniPlayerPull?,
    autoMixArtwork: (@Composable (String?, Modifier) -> Unit)?,
    onBarsHeight: (Int) -> Unit,
    onSelectHub: (PioneerHub) -> Unit,
) {
    val activePagerHub = PioneerHub.fromIndex(pagerState.currentPage)
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .onSizeChanged { onBarsHeight(it.height) },
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = FLOATING_BAR_MAX_WIDTH)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                QueueActionNoticeHost(queueNotice)
            }
            song?.let { current ->
                MiniPlayer(
                    song = current,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    animationsActive = animationsActive,
                    hazeState = hazeState,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onExpand = onExpand,
                    controlsLocked = controlsLocked,
                    onBlockedControl = onBlockedControl,
                    dock = dock,
                    pull = pull,
                    modifier = Modifier
                        .widthIn(max = FLOATING_BAR_MAX_WIDTH)
                        .fillMaxWidth(),
                    autoMixArtwork = autoMixArtwork,
                )
                Spacer(Modifier.height(4.dp))
            }
            if (showNavigationBubbles) {
                CornerNavigationBubbles(
                    leftHub = activePagerHub.leftAdjacent,
                    rightHub = activePagerHub.rightAdjacent,
                    pagerOffsetFraction = pagerState.currentPageOffsetFraction,
                    hazeState = hazeState,
                    onSelectHub = onSelectHub,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun BoxScope.LegacyBottomChrome(
    glassActive: Boolean,
    tabs: List<BottomTab>,
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    onActiveTabTap: () -> Unit,
    navBarScroll: FloatingTabBarScrollConnection,
    hazeState: HazeState,
    queueNotice: QueueActionNotice?,
    song: Song?,
    isPlaying: Boolean,
    isLoading: Boolean,
    animationsActive: Boolean,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onExpand: () -> Unit,
    controlsLocked: Boolean,
    onBlockedControl: () -> Unit,
    dock: PlayerDock?,
    pull: MiniPlayerPull?,
    autoMixArtwork: (@Composable (String?, Modifier) -> Unit)?,
    onBarsHeight: (Int) -> Unit,
) {
    if (glassActive) {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = FLOATING_BAR_MAX_WIDTH)
                .fillMaxWidth()
                .onSizeChanged { onBarsHeight(it.height) },
        ) {
            QueueActionNoticeHost(queueNotice)
            GlassNavBar(
                tabs = tabs,
                selectedIndex = selectedTab,
                onTabSelected = onTabSelected,
                scrollConnection = navBarScroll,
                song = song,
                isPlaying = isPlaying,
                isLoading = isLoading,
                animationsActive = animationsActive,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onPrevious = onPrevious,
                onExpand = onExpand,
                controlsLocked = controlsLocked,
                onBlockedControl = onBlockedControl,
                dock = dock,
                pull = pull,
                modifier = Modifier.fillMaxWidth(),
                onActiveTabTap = onActiveTabTap,
                autoMixArtwork = autoMixArtwork,
            )
        }
    } else {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = FLOATING_BAR_MAX_WIDTH)
                .fillMaxWidth()
                .onSizeChanged { onBarsHeight(it.height) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            QueueActionNoticeHost(queueNotice)
            song?.let { current ->
                MiniPlayer(
                    song = current,
                    isPlaying = isPlaying,
                    isLoading = isLoading,
                    animationsActive = animationsActive,
                    hazeState = hazeState,
                    onPlayPause = onPlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onExpand = onExpand,
                    controlsLocked = controlsLocked,
                    onBlockedControl = onBlockedControl,
                    dock = dock,
                    pull = pull,
                    modifier = Modifier.fillMaxWidth(),
                    autoMixArtwork = autoMixArtwork,
                )
                Spacer(Modifier.height(8.dp))
            }
            FloatingBottomBar(
                tabs = tabs,
                selectedIndex = selectedTab,
                hazeState = hazeState,
                onTabSelected = onTabSelected,
                onActiveTabTap = onActiveTabTap,
            )
        }
    }
}

/**
 * Smoothly scroll a LazyList back to the top with eased deceleration.
 *
 * For near lists (≤ FAR_LIST_THRESHOLD items above), animates the full estimated distance then
 * finishes at exactly index 0. For far lists, does a bounded jump near the top first, then
 * animates the remaining short distance — avoiding long-distance scroll inconsistencies.
 */
internal suspend fun LazyListState.scrollToTopEased() {
    val firstIndex = this.firstVisibleItemIndex
    val scrollOffset = this.firstVisibleItemScrollOffset
    if (firstIndex == 0 && scrollOffset == 0) return // already at top

    val visibleItems = this.layoutInfo.visibleItemsInfo
    if (visibleItems.isEmpty()) return // empty list guard

    val avgHeight: Float = visibleItems.sumOf { it.size }.toFloat() / visibleItems.size
    val estimatedDistance: Float = avgHeight * firstIndex + scrollOffset

    if (firstIndex > FAR_LIST_THRESHOLD) {
        // Far list: jump to a bounded index near the top, then animate the remainder.
        val targetIndex = firstIndex - FAR_LIST_THRESHOLD.coerceAtMost(firstIndex)
        this.scrollToItem(targetIndex)
        kotlinx.coroutines.delay(16L) // layout settle after scrollToItem
        val remainingOffset: Float = this.firstVisibleItemScrollOffset.toFloat() +
            visibleItems.getOrNull(0)?.size?.toFloat().orZero()
        if (remainingOffset > 0) {
            this.animateScrollBy(
                value = -remainingOffset,
                animationSpec = tween(SCROLL_TO_TOP_DURATION_MS, easing = FastOutSlowInEasing),
            )
        }
    } else {
        // Near distance: animate the full estimated distance.
        if (estimatedDistance > 0) {
            this.animateScrollBy(
                value = -estimatedDistance,
                animationSpec = tween(SCROLL_TO_TOP_DURATION_MS, easing = FastOutSlowInEasing),
            )
        }
    }
    // Finish at exactly index 0 with a short settling scroll.
    if (this.firstVisibleItemIndex != 0 || this.firstVisibleItemScrollOffset != 0) {
        this.animateScrollToItem(0)
    }
}


internal fun Float?.orZero(): Float = this ?: 0f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MainDestinationContentHost(
    targetDestination: AppDestination,
    swipeShell: Boolean,
    selectedTab: Int,
    hazeState: HazeState,
    glassActive: Boolean,
    glassSamplesBackdrop: Boolean,
    appBackdrop: LayerBackdrop,
    navBarScroll: FloatingTabBarScrollConnection,
    detailStack: List<DetailPage>,
    detailListStates: MutableMap<String, LazyListState>,
    pageKeysSeen: MutableSet<String>,
    pageStates: SaveableStateHolder,
    artworkMotion: Boolean,
    viewModel: MainViewModel,
    navigator: AppNavigator,
    player: PlayerState,
    listPadding: PaddingValues,
    windowWidth: Dp,
    signedIn: Boolean,
    account: Account?,
    selectedChannelName: String?,
    historyState: UiState<List<Song>>,
    historyListState: LazyListState,
    libraryShowAllGridState: LazyGridState,
    moodsGridState: LazyGridState,
    replay: ReplayState,
    setReplayPeriod: (ReplayPeriod) -> Unit,
    replayListState: LazyListState,
    replayLandingPage: ReplayStoryPage,
    driveAlerts: DriveBackupAlerts,
    activeJamInviteCode: String?,
    activeJamInviteServer: String?,
    historyLabel: String,
    replayLabel: String,
    playFrom: (List<Song>, Int, QueueSource, Boolean, String?) -> Unit,
    playRadio: (Song, QueueSource) -> Unit,
    onSongLongPressFromHistory: (Song) -> Unit,
    onSongSwipe: (Song) -> Unit,
    onLibraryItemClick: (ShelfItem) -> Unit,
    onBrowseLongPress: (ShelfItem) -> Unit,
    onNewPlaylist: () -> Unit,
    playMood: (TopPickMood, String) -> Unit,
    onOpenReplayStory: (ReplayStoryPage) -> Unit,
    onShareReplay: () -> Unit,
    onOpenReplayFromSettings: () -> Unit,
    openByName: (String?, String, String?, BrowseType, String?) -> Unit,
    onSignInFromSettings: () -> Unit,
    dialogs: BitChordDialogStates,
    onJamInviteHandled: () -> Unit,
    resolvedPinnedCards: List<PinnedCardItem>,
    mixesState: UiState<List<KeyedMix>>,
    visibleHomeState: UiState<List<HomeShelf>>,
    onPlayContextProfile: (ContextProfile) -> Unit,
    detail: DetailPage?,
    detailActiveShelf: HomeShelf?,
    savedCollections: Map<String, SavedCollection>,
    localFolderStates: MutableMap<String, LocalFolderState>,
    folderSortOf: (String) -> LocalMusicSort,
    folderViewTypeOf: (String) -> LibraryViewType,
    webdavUrl: String,
    offlinePlaylistGroups: List<LocalGroup>,
    reorderTarget: UserPlaylist?,
    reorderEntries: UiState<List<Song>>,
    reorderSaving: Boolean,
    detailSearching: Boolean,
    releaseLibrary: Map<String, LibraryState>,
    songSort: SongSort,
    refusedByHost: () -> Boolean,
    shelfSong: (ShelfItem) -> Song?,
    onShelfLongPress: (ShelfItem) -> Unit,
    openSongMenu: (Song) -> Unit,
    openBrowseMenu: (BrowseTarget) -> Unit,
    downloadFromCache: (List<Song>) -> Unit,
    removeFromCache: (List<Song>) -> Unit,
    uploadToWebDav: (List<Song>) -> Unit,
    onCreateOfflinePlaylist: () -> Unit,
    onDetailSearchingChange: (Boolean) -> Unit,
    onReorderTargetChange: (UserPlaylist?) -> Unit,
    onReorderEntriesChange: (UiState<List<Song>>) -> Unit,
    onReorderSavingChange: (Boolean) -> Unit,
    showQueueNotice: (String) -> Unit,
    pagerState: PagerState,
    playerSheetNestedScroll: NestedScrollConnection,
    homeListState: LazyListState,
    exploreListState: LazyListState,
    moodGenreListState: LazyListState,
    libraryListState: LazyListState,
    searchListState: LazyListState,
    mixesListState: LazyListState,
    discoverListState: LazyListState,
    homePull: PullToRefreshState,
    explorePull: PullToRefreshState,
    libraryPull: PullToRefreshState,
    mixesPull: PullToRefreshState,
    controller: MediaController?,
    discoverSearchActive: Boolean,
    searchFocusRequested: Boolean,
    onActivateSearch: () -> Unit,
    onSearchFocusHandled: () -> Unit,
    onSearchSourceChange: (SearchSource) -> Unit,
    addonCeiling: AudioQuality,
    searchLabel: String,
    exploreLabel: String,
    radioLabel: String,
    homeLabel: String,
    quickResumeSong: Song?,
    lastPlayedSnapshot: LastPlayed.Snapshot?,
    deviceReleaseItems: List<ShelfItem>,
    localPlaylistItems: List<ShelfItem>,
    replayCards: List<ReplayHeroCard>,
    replayLoading: Boolean,
    replayMemberSince: String?,
    replayYearBadge: ReplayYearBadge?,
    hideRecents: Boolean,
    hideTopPicks: Boolean,
    hideHomeMoods: Boolean,
    onSetPlaylistTarget: (Song) -> Unit,
    downloadIdFor: (String?) -> String?,
    onImportSpotifyPlaylist: () -> Unit,
    onOpenReplayFromTab: (ReplayStoryPage) -> Unit,
    onSignInFromTab: () -> Unit,
    openTopPick: ((TopPick, String) -> Unit)?,
    playMoodInHome: ((TopPickMood, String) -> Unit)?,
    togglePlayPause: () -> Unit,
) {
    val isAmoled = LocalIsAmoled.current
    AnimatedContent(
        targetState = targetDestination,
        contentKey = { destination ->
            if (swipeShell && destination is AppDestination.Tab) {
                "pioneer_hub_shell"
            } else {
                destination.key
            }
        },
        transitionSpec = {
            val initial = initialState
            val target = targetState
            val tabSwap = initial is AppDestination.Tab && target is AppDestination.Tab
            val libraryTab = AppDestination.Tab(TAB_LIBRARY)
            fun AppDestination.isShowAll() =
                (this as? AppDestination.Route)?.entry?.route is AppRoute.LibraryShowAll
            val libraryShowAllSwap = (initial.isShowAll() && target == libraryTab) ||
                (target.isShowAll() && initial == libraryTab)
            if (tabSwap || libraryShowAllSwap) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                fadeIn(tween(180)) togetherWith fadeOut(tween(180))
            }
        },
        modifier = Modifier
            .then(if (glassActive && !isAmoled) Modifier.hazeSource(hazeState) else Modifier)
            .then(
                if (glassActive) {
                    Modifier
                        .then(
                            if (glassSamplesBackdrop) {
                                Modifier.layerBackdrop(appBackdrop)
                            } else {
                                Modifier
                            },
                        )
                        .then(if (!swipeShell) Modifier.nestedScroll(navBarScroll) else Modifier)
                } else {
                    Modifier
                },
            ),
        label = "content",
    ) { destination ->
        val key = destination.key
        val pageRoute = (destination as? AppDestination.Route)?.entry?.route
        val live = (destination as? AppDestination.Release)?.let { release ->
            detailStack.lastOrNull()?.takeIf { it.browseId == release.browseId }
        }
        val held = remember(key) { mutableStateOf(live) }
        if (live != null) held.value = live
        val page = held.value
        val pageDetailListState = remember(key) {
            detailListStates.getOrPut(key) { LazyListState() }
        }
        val pageContent: @Composable () -> Unit = {
            if (pageRoute != null) {
                RoutePageContent(
                    pageRoute = pageRoute,
                    viewModel = viewModel,
                    navigator = navigator,
                    player = player,
                    listPadding = listPadding,
                    windowWidth = windowWidth,
                    signedIn = signedIn,
                    account = account,
                    selectedChannelName = selectedChannelName,
                    historyState = historyState,
                    historyListState = historyListState,
                    libraryShowAllGridState = libraryShowAllGridState,
                    moodsGridState = moodsGridState,
                    replay = replay,
                    setReplayPeriod = setReplayPeriod,
                    replayListState = replayListState,
                    replayLandingPage = replayLandingPage,
                    driveAlerts = driveAlerts,
                    activeJamInviteCode = activeJamInviteCode,
                    activeJamInviteServer = activeJamInviteServer,
                    historyLabel = historyLabel,
                    replayLabel = replayLabel,
                    playFrom = { songs, index, source -> playFrom(songs, index, source, false, null) },
                    playRadio = playRadio,
                    onSongLongPressFromHistory = onSongLongPressFromHistory,
                    onSongSwipe = onSongSwipe,
                    onLibraryItemClick = onLibraryItemClick,
                    onBrowseLongPress = onBrowseLongPress,
                    onNewPlaylist = onNewPlaylist,
                    playMood = playMood,
                    onOpenReplayStory = onOpenReplayStory,
                    onShareReplay = onShareReplay,
                    onOpenReplayFromSettings = onOpenReplayFromSettings,
                    openByName = { id, title, subtitle, type, thumb ->
                        openByName(id, title, subtitle, type, thumb)
                    },
                    onSignIn = onSignInFromSettings,
                    onOpenSpotifyLogin = { dialogs.showSpotifyLogin = true },
                    onOpenSpotifyCanvasAuth = { dialogs.showSpotifyCanvasAuth = true },
                    onOpenDiscordLogin = { dialogs.showDiscordLogin = true },
                    onOpenDiscordDialog = { dialogs.discordDialog = it },
                    onOpenAccountSelector = {
                        viewModel.loadChannels()
                        dialogs.showAccountSelector = true
                    },
                    onOpenListenBrainzLogin = { dialogs.showListenBrainzLogin = true },
                    onOpenLastfmLogin = { dialogs.showLastfmLogin = true },
                    onEditSource = { dialogs.editingSource = it },
                    onChooseSourceQuality = { dialogs.choosingSourceQuality = it },
                    onEditWebDav = { dialogs.showWebDavEditor = true },
                    onEditSmb = { dialogs.showSmbEditor = true },
                    onConfirmJioSaavn = { dialogs.confirmJioSaavn = true },
                    onJamInviteHandled = onJamInviteHandled,
                    onEditPartyServer = { dialogs.editingPartyServer = true },
                    onConfirmBitPerfect = { dialogs.confirmBitPerfect = it },
                    onConfirmFixedVolume = { dialogs.confirmFixedVolume = true },
                    onLyricsSources = { dialogs.showLyricsSources = true },
                    onTranslationLanguage = { dialogs.showTranslationLanguage = true },
                    onAppLanguage = { dialogs.showAppLanguage = true },
                    onEditSignatureApi = { dialogs.editingSignatureApi = true },
                    contextProfileTargets = remember(resolvedPinnedCards, mixesState, visibleHomeState) {
                        buildContextProfileTargets(resolvedPinnedCards, mixesState, visibleHomeState)
                    },
                    onPlayContextProfile = onPlayContextProfile,
                )
            } else if (page != null) {
                DetailPageContent(
                    page = page,
                    detail = detail,
                    detailActiveShelf = detailActiveShelf,
                    pageDetailListState = pageDetailListState,
                    viewModel = viewModel,
                    navigator = navigator,
                    player = player,
                    listPadding = listPadding,
                    savedCollections = savedCollections,
                    localFolderStates = localFolderStates,
                    folderSortOf = folderSortOf,
                    folderViewTypeOf = folderViewTypeOf,
                    webdavUrl = webdavUrl,
                    offlinePlaylistGroups = offlinePlaylistGroups,
                    reorderTarget = reorderTarget,
                    reorderEntries = reorderEntries,
                    reorderSaving = reorderSaving,
                    detailSearching = detailSearching,
                    signedIn = signedIn,
                    releaseLibrary = releaseLibrary,
                    songSort = songSort,
                    refusedByHost = refusedByHost,
                    playFrom = playFrom,
                    playRadio = playRadio,
                    shelfSong = shelfSong,
                    onShelfLongPress = onShelfLongPress,
                    openSongMenu = openSongMenu,
                    onSongSwipe = onSongSwipe,
                    openBrowseMenu = openBrowseMenu,
                    downloadFromCache = downloadFromCache,
                    removeFromCache = removeFromCache,
                    uploadToWebDav = uploadToWebDav,
                    onCreateOfflinePlaylist = onCreateOfflinePlaylist,
                    onDetailSearchingChange = onDetailSearchingChange,
                    onReorderTargetChange = onReorderTargetChange,
                    onReorderEntriesChange = onReorderEntriesChange,
                    onReorderSavingChange = onReorderSavingChange,
                    showQueueNotice = showQueueNotice,
                )
            } else {
                MainTabShellHost(
                    swipeShell = swipeShell,
                    activeTab = (destination as? AppDestination.Tab)?.index ?: selectedTab,
                    pagerState = pagerState,
                    playerSheetNestedScroll = playerSheetNestedScroll,
                    viewModel = viewModel,
                    navigator = navigator,
                    visibleHomeState = visibleHomeState,
                    homeListState = homeListState,
                    exploreListState = exploreListState,
                    moodGenreListState = moodGenreListState,
                    libraryListState = libraryListState,
                    searchListState = searchListState,
                    mixesListState = mixesListState,
                    discoverListState = discoverListState,
                    homePull = homePull,
                    explorePull = explorePull,
                    libraryPull = libraryPull,
                    mixesPull = mixesPull,
                    player = player,
                    controller = controller,
                    discoverSearchActive = discoverSearchActive,
                    searchFocusRequested = searchFocusRequested,
                    onActivateSearch = onActivateSearch,
                    onSearchFocusHandled = onSearchFocusHandled,
                    onSearchSourceChange = onSearchSourceChange,
                    addonCeiling = addonCeiling,
                    searchLabel = searchLabel,
                    exploreLabel = exploreLabel,
                    radioLabel = radioLabel,
                    homeLabel = homeLabel,
                    listPadding = listPadding,
                    resolvedPinnedCards = resolvedPinnedCards,
                    quickResumeSong = quickResumeSong,
                    lastPlayedSnapshot = lastPlayedSnapshot,
                    deviceReleaseItems = deviceReleaseItems,
                    localPlaylistItems = localPlaylistItems,
                    replayCards = replayCards,
                    replayLoading = replayLoading,
                    replayMemberSince = replayMemberSince,
                    replayYearBadge = replayYearBadge,
                    hideRecents = hideRecents,
                    hideTopPicks = hideTopPicks,
                    hideHomeMoods = hideHomeMoods,
                    artworkMotion = artworkMotion,
                    shelfSong = shelfSong,
                    playFrom = { songs, index, source -> playFrom(songs, index, source, false, null) },
                    playRadio = playRadio,
                    openSongMenu = openSongMenu,
                    onSongSwipe = onSongSwipe,
                    onSetPlaylistTarget = onSetPlaylistTarget,
                    onSetBlockedAddonSong = { dialogs.blockedAddonSong = it },
                    openBrowseMenu = openBrowseMenu,
                    downloadIdFor = downloadIdFor,
                    onShelfLongPress = onShelfLongPress,
                    onBrowseLongPress = onBrowseLongPress,
                    onLibraryItemClick = onLibraryItemClick,
                    onNewPlaylist = onNewPlaylist,
                    onImportSpotifyPlaylist = onImportSpotifyPlaylist,
                    onOpenReplay = onOpenReplayFromTab,
                    onPlayContextProfile = onPlayContextProfile,
                    onSignIn = onSignInFromTab,
                    openTopPick = openTopPick,
                    playMood = playMoodInHome,
                    togglePlayPause = togglePlayPause,
                )
            }
        }
        val barsMotion = artworkMotion && transition.targetState == EnterExitState.Visible
        CompositionLocalProvider(LocalPlayingBarsMotion provides barsMotion) {
            if (destination is AppDestination.Tab) {
                pageContent()
            } else {
                pageKeysSeen += key
                pageStates.SaveableStateProvider(key, pageContent)
            }
        }
    }
}

private fun buildContextProfileTargets(
    resolvedPinnedCards: List<PinnedCardItem>,
    mixesState: UiState<List<KeyedMix>>,
    visibleHomeState: UiState<List<HomeShelf>>,
): List<PinnedCardItem> {
    val shelves = (visibleHomeState as? UiState.Success)?.data.orEmpty()
    val mixes = (mixesState as? UiState.Success)?.data.orEmpty()
    return buildList {
        addAll(resolvedPinnedCards)
        val seen = mapTo(HashSet()) { it.browseId }
        mixes.forEach { mix ->
            val bid = mix.item.browseId?.takeIf { it.isNotBlank() } ?: return@forEach
            if (seen.add(bid)) {
                add(
                    PinnedCardItem(
                        browseId = bid,
                        title = mix.item.title,
                        subtitle = mix.item.subtitle,
                        thumbnailUrl = mix.item.thumbnailUrl,
                        type = BrowseType.PLAYLIST,
                    ),
                )
            }
        }
        shelves.forEach { shelf ->
            shelf.items.forEach { item ->
                val bid = item.browseId?.takeIf { it.isNotBlank() } ?: return@forEach
                if (seen.add(bid)) {
                    add(
                        PinnedCardItem(
                            browseId = bid,
                            title = item.title,
                            subtitle = item.subtitle,
                            thumbnailUrl = item.thumbnailUrl,
                            type = BrowseType.PLAYLIST,
                        ),
                    )
                }
            }
        }
    }
}

