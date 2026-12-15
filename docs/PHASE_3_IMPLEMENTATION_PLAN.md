# Pioneer-Music: Phase 3 Implementation Plan (Gesture & Navigation Shell)

**Scope:** Swipe-first 3-hub navigation shell centered on a non-scrolling Pinned Home viewport, unified Discover hub (Search + Radio/Mixes + Explore), corner floating navigation bubbles replacing the bottom tab bar, strict axis-locked gesture arbitration with `WindowInsets.systemGestures` edge exclusion, `NestedScrollConnection` player-sheet handoff, and the OnePlus 15 cold-start 165Hz attach fix.

---

## 1. Navigation & Shell Architecture (`com.music.bitchord.pioneer.shell`)

1. **3-Hub `HorizontalPager` Shell (`PioneerHubModel.kt`, `MainActivity.kt`):**
   - Gated by `PioneerFlags.enableSwipeShell = true` (retaining legacy 5-tab `AnimatedContent` fallback when `false`).
   - Three horizontal hubs centered on Home (`initialPage = PioneerHub.HOME.pageIndex`):
     - **Page 0 (`PioneerHub.DISCOVER`):** Unified `DiscoverHubScreen` combining top-bar Search (`SearchField`, history, typeahead, `sourceSwitcher`), **Radio & Mixes**, **Explore Moods & Genres**, and `MoodGenrePlaylistsScreen`.
     - **Page 1 (`PioneerHub.HOME`):** Non-scrolling `PinnedHomeScreen` displaying only pinned collections (`MAX_PINNED_PLAYLISTS = 9`) plus a compact First-Glance Quick-Resume bar.
     - **Page 2 (`PioneerHub.LIBRARY`):** Existing `LibraryScreen`.
   - Tab state (`selectedTab`) synchronizes bidirectionally with `pagerState.currentPage`, triggering hub data loads (`onExploreShown`, `onMixesShown`, `onHomeShown`, `onLibraryShown`) as each hub becomes active.
   - `BackHandler` unwinds `navigator` -> `detailStack` -> `selectedMoodGenre` -> active Discover search query -> returns from `DISCOVER` or `LIBRARY` back to `HOME`.

2. **Non-Scrolling Pinned Home (`PinnedHomeScreen.kt`, `PinnedItemMetadataStore.kt`):**
   - Zero vertical scroll: uses `BoxWithConstraints(Modifier.fillMaxSize())` within `PAGE_GUTTER` margins and top/bottom `contentPadding`.
   - `computePinnedGridLayout(...)` solves an adaptive **2-column** (`<= 4` items or `< 360dp` width) or **3-column** (`>= 5` items and `>= 360dp` width) grid strictly bounded by `availableHeightDp`; overflow pinned cards paginate horizontally via `HorizontalPager`.
   - `PinnedItemMetadataStore` (initialized in `BitChordApplication.onCreate()` right after `AppSettings.init(...)`, JVM-test-safe without Android `Context`) persists metadata for any pinned collection (`PLAYLIST`, `ALBUM`, `ARTIST`, `OTHER`) recorded via `BrowseActionsMenu` and resolves cards across library shelves, mixes, home shelves, and downloads.

3. **Corner Floating Navigation Bubbles (`CornerNavigationBubbles.kt`):**
   - Replaces `FloatingBottomBar` / `GlassNavBar` when `PioneerFlags.enableSwipeShell` is enabled.
   - Frosted `Alignment.BottomStart` and `Alignment.BottomEnd` corner bubbles render adjacent hub icons (`BitChordIcons.TabExplore`, `BitChordIcons.Home`, `BitChordIcons.TabLibrary`) with pager-offset-driven alpha/scale transitions and tap-to-animate navigation.
   - `MiniPlayer` floats centered above `CornerBubbleOverlayHeight` clearance, and `listPadding.bottom` accounts for both `MiniPlayer` and corner bubbles.

---

## 2. Gesture Conflict Arbitration & Edge Exclusion (`com.music.bitchord.pioneer.gesture`)

1. **Strict Axis Locking (`GestureArbiter.kt`):**
   - `AXIS_LOCK_BIAS = 1.5f`, `DEFAULT_TOUCH_SLOP_DP = 7f`, and `GestureAxis { UNDECIDED, HORIZONTAL, VERTICAL }`.
   - `classifyGestureAxis(dx, dy, slopPx, bias)` holds `UNDECIDED` below `slopPx`, locks `HORIZONTAL` when `|dx| > |dy| * 1.5`, locks `VERTICAL` when `|dy| > |dx| * 1.5`, and holds ambiguous diagonals up to `1.5 * slopPx` before resolving the dominant axis.
   - `Modifier.strictAxisGesture(...)` runs an `awaitEachGesture` detector with `VelocityTracker`, locking once past `~7dp` slop and consuming pointer events exclusively until release.

2. **System Gesture Edge Exclusion (`GestureArbiter.kt`, `MiniPlayer.kt`):**
   - `rememberSystemGestureHorizontalInsetsPx(extraBufferDp = 4.dp)` resolves left/right exclusion widths in pixels from `WindowInsets.systemGestures` via `LocalDensity` and `LocalLayoutDirection`.
   - `isInSystemGestureEdgeZone(downX, viewportWidthPx, leftInsetPx, rightInsetPx)` safely clamps bounds and detects touches inside left/right edge bands.
   - `Modifier.systemGestureEdgeExclusion(extraHorizontalBufferDp = 4.dp)` chains API 29+ `Modifier.systemGestureExclusion { ... }` (keeping the outer edge strips clear for OS predictive back) and an `Initial`-pass pointer guard that consumes horizontal drags originating in the edge zone so inner `HorizontalPager` / swipe detectors yield cleanly to Android predictive back while preserving edge taps and vertical scrolls.
   - `MiniPlayer.kt` (`miniPlayerGestures`) adopts `AXIS_LOCK_BIAS`, `classifyGestureAxis`, and `isInSystemGestureEdgeZone` so edge predictive back never fights mini-player track swipes.

3. **Nested Scroll Handoff (`PlayerSheetNestedScroll.kt`):**
   - `PlayerSheetNestedScrollHandler` implements `NestedScrollConnection` (`onPreScroll`, `onPostScroll`, `onPreFling`, `onPostFling`) as a pure JVM-testable state machine.
   - Pulling down past the top of an expanded sheet's vertical list (`UserInput`) transitions smoothly into sheet collapse, reclaiming upward reversals in `onPreScroll` before scrolling the list to prevent mid-transition stutter; dragging up from a collapsed state hands off to `MiniPlayerPull` (`PlayerSheetMotion`).
   - Inertial list flings (`SideEffect`) never accidentally trigger sheet expansion/collapse.

---

## 3. 165Hz Cold-Start Display Attach Fix (`MainActivity.kt`)

- Replaces the one-shot `LaunchedEffect(highPerformance, performanceRefreshRate, composeView)` with a `DisposableEffect` + `View.OnAttachStateChangeListener` that invokes `applyPerformanceMode` immediately when `composeView.isAttachedToWindow` and again in `onViewAttachedToWindow`.
- Inside `applyPerformanceMode`, falls back from `composeView.display` to `Activity.display` (API 30+) or `windowManager.defaultDisplay` so cold-start launches on OnePlus 15 never request `60Hz` before view attach and immediately negotiate `165Hz` (`preferredRefreshRate` + `preferredDisplayModeId`).
- Chains `Modifier.highRefreshSurface(active = pagerState.isScrollInProgress)` onto the 3-hub `HorizontalPager`.

---

## 4. Verification Plan

1. **JVM Unit Tests:**
   - `:shared:jvmTest` and `:sharedUi:jvmTest` (zero regressions; zero `android.*` imports in `:sharedUi`).
   - `:app:testDevDebugUnitTest --tests "com.music.bitchord.pioneer.*"` covering `GestureArbiterTest`, `PlayerSheetNestedScrollTest`, `PioneerHubShellTest`, and `ZeroAttritionStartupTest` (`PioneerFlags.enableSwipeShell == true`).
   - Full `:app:testDevDebugUnitTest -Pbitchord.bundleWear=false`.
2. **Release-Minified Build & Device Verification (OnePlus 15 `3B15BG0056F00000`):**
   - `:app:assembleDevBenchmark -Pbitchord.bundleWear=false`.
   - `adb install -r` + cold `am start -W` + `dumpsys window windows` confirming `preferredRefreshRate=165.0` and 165Hz `preferredDisplayModeId`.
