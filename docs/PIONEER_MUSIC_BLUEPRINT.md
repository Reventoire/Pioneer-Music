# Pioneer-Music: Master Architecture & Design Blueprint

## 1. Core Vision & Product Pillars

* **Zero-Attrition UX:** Eliminate splash screens, onboarding wizards, and nested menus. Open directly into playable, high-signal surfaces.
* **First-Glance Ready Content:** Immediate visual hierarchy prioritizing active context, queued tracks, and quick-resume mixes within thumb reach.
* **Swipe-First Ergonomics:** Gesture-driven navigation across the entire app, paired with strict directional locking and edge-inset arbitration to prevent gesture conflicts.
* **High-Refresh Motion (165Hz+):** Frame-paced animations targeting ≤6.06ms per frame (e.g., OnePlus 15) with zero main-thread stalls or per-frame allocations.
* **INK-Inspired Visual Identity:** Customizable GPU-driven dither and halftone dot shaders across cover art, artist profiles, and animated player canvases.
* **Unified YTM + Addon Backend:** Source-agnostic playback engine blending YouTube Music with modular third-party addon providers.

---

## 2. Lineage & Feature Synthesis

| Source Project | Inherited Foundation & Concepts |
| --- | --- |
| **BitChord (Base Fork)** | Core Android playback service, Media3/ExoPlayer integration, base UI architecture, and foundational YTM client plumbing. |
| **Mochy Music** | Fluid gesture navigation patterns, minimal chrome, rapid queue/library transitions, and responsive touch feedback. |
| **INK Music** | High-contrast monochrome/duotone aesthetics, dither and halftone dot shaders, kinetic typography, and stylized animated canvases. |

---

## 3. Visual System & 165Hz Shader Pipeline

### 3.1 INK Dither & Dot Filter Engine (AGSL / `RuntimeShader`)

* **Target Surfaces:** Album/track covers, artist profile headers/avatars, and full-screen animated player backgrounds.
* **Filter Modes:**
  * **Ordered Bayer Dithering:** Configurable matrix size (2×2, 4×4, 8×8) for crisp retro-print stippling.
  * **Halftone Dot Matrix:** Procedural circular/diamond dot grid scaled by luminance values.
  * **Hybrid / Bypass:** Blend factor (`0.0` to `1.0`) allowing per-surface toggles between pure INK styling, subtle texture overlay, and raw cover art.
* **User Customization Uniforms:**
  * `uDotScale` (pitch/density of dots or dither cells)
  * `uContrast` & `uThreshold` (black/white crush curve)
  * `uColorPrimary` & `uColorBackground` (dynamic palette extraction from album art or user-locked duotone theme)
  * `uIntensity` (effect mix ratio)

### 3.2 Active Loading Cover Animations

Shader-driven procedural reveal transitions driven by a normalized `uProgress` (`0.0 → 1.0`) uniform:

* **Top-Left Fill-In:** Diagonal wave sweep (`uv.x + uv.y`) quantized against the dither/dot threshold matrix so pixels snap into crisp formation from top-left to bottom-right.
* **Whirlpool Reveal:** Polar coordinate transformation (`r, theta`) applying angular vortex twist proportional to `(1.0 - uProgress)` that locks into the static dot/dither grid upon completion.
* **Extensible Transition Registry:** Modular shader uniform interface allowing additional reveal styles to be added without changing UI components.

### 3.3 165Hz Performance Discipline

* **Frame Budget:** ≤6.06ms per frame.
* **GPU Offload:** All dither, halftone, and reveal effects run strictly on GPU via `RenderEffect` / `ShaderBrush`—zero CPU bitmap pixel loops.
* **Allocation-Free Loops:** Cache `RuntimeShader` instances per viewport/component; update only primitive uniforms (`setFloatUniform`) inside `withFrameNanos` / Compose animation ticks.
* **Surface Frame Hints:** Explicitly request `FrameRateCategory.High` on active animated player canvases and scroll containers.

---

## 4. Interaction Model & Gesture Conflict Arbitration

### 4.1 Primary Gesture Map

* **Horizontal Swipes (Content & Hubs):** Switch top-level first-glance views (*Now/Context*, *Library*, *Search/Explore*) and cycle track cards.
* **Vertical Pulls (Player Sheet):** Seamless physics-driven expansion/collapse between Mini-Player and Full Now-Playing Canvas.
* **Edge Zones:** Dedicated `WindowInsets.systemGestures` exclusion buffers on left/right screen edges so Android predictive back gestures never collide with horizontal pagers or swipe-to-queue actions.

### 4.2 Conflict Resolution Rules

* **Strict Axis Locking:** Custom `AwaitEachGesture` pointer detectors sample initial touch slop (`~6–8dp`) and lock strictly to horizontal (`|dx| > |dy| * 1.5`) or vertical (`|dy| > |dx| * 1.5`), consuming events exclusively until pointer release.
* **Nested Scroll Interop:** Explicit `NestedScrollConnection` handoff between vertical track lists and the draggable player sheet so upward/downward flings never stutter mid-transition.

---

## 5. Context-Aware Pre-Warming & Audio Routing

### 5.1 Device-to-Profile Mapping

Bind specific audio output endpoints (`BluetoothDevice` MAC address, `AudioDeviceInfo` product name/type, or wired/USB DAC state) to user-configured **Context Profiles**:

* *Example — Car Bluetooth:* Auto-elevates *Driving Mix*, enables crossfade, boosts UI contrast/touch target scale.
* *Example — Gym Speaker / Earbuds:* Auto-elevates *Workout Playlist*, applies bass-forward EQ preset, disables sleep timer.

### 5.2 Background Pre-Warming Pipeline

1. **Trigger:** Lightweight system listener on `BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED` / `BluetoothDevice.ACTION_ACL_CONNECTED` and `AudioDeviceCallback`.
2. **Expedited Prep (`WorkManager` / Foreground Media Prep):**
   * Resolves stream URLs for the mapped profile's top 3 tracks.
   * Prefetches initial audio byte ranges (`ExoPlayer` `CacheDataSource`) for zero-latency start.
   * Decodes cover thumbnails and warms shader palettes into memory.
3. **First-Glance Surface Takeover:** Opening Pioneer-Music while connected pins the active device profile card to the top slot for instant one-tap (or optional auto-resume) playback.

---

## 6. Modular Backend Architecture (YTM + Addons)

### 6.1 Domain Normalization Layer

* **`MediaItem` / `Track` Unified Model:** UI, queue manager, and shader pipeline interact exclusively with normalized domain models—completely agnostic to whether audio originates from YTM or a third-party addon.
* **Provider Priority & Fallback Chain:** Configurable resolution order (e.g., *Primary Addon → YTM Stream → Fallback Addon*) with automatic silent failover on expired URLs, geo-blocks, or HTTP 403/429 errors.

### 6.2 Addon Interface Contract

Clean plugin boundary isolating external sources:

* `search(query, filters)` → Normalized metadata results
* `resolveStream(trackId)` → Direct playable URI, headers, expiration TTL, and bitrate/codec metadata
* `getArtistProfile(artistId)` / `getPlaylist(playlistId)` → Structured collections ready for cover shader rendering

---

## 7. Minimal & Customizable Player UI

* **Default Minimal State:** Full-bleed or framed INK-filtered artwork/canvas, high-contrast track/artist typography, gesture-scrubbable progress bar, and core play/pause/skip controls.
* **Modular Overlay Toggles:** User-configurable slots for synced lyrics, audio codec/bitrate pill, source badge (YTM vs. Addon), repeat/shuffle toggles, and active Bluetooth profile indicator.
* **Theme Engine:** Dynamic cover-art duotone extraction, pure AMOLED dark mode, high-contrast daylight ink mode, and custom accent overrides.

---

## 8. Suggested Implementation Phases

1. **Phase 1 — Fork Cleanup & Core Engine:** Strip legacy BitChord bloat, establish unified `Track`/`StreamResolver` domain layer, and verify 165Hz Compose baseline.
2. **Phase 2 — AGSL Shader Suite:** Implement Bayer dither, halftone dot, top-left fill, and whirlpool reveal shaders with live uniform customization controls.
3. **Phase 3 — Gesture & Navigation Shell:** Build the swipe-first first-glance home, vertical player sheet, and strict axis-locked gesture arbiter.
4. **Phase 4 — Bluetooth Context & Pre-Warming:** Implement device-profile storage, connection receivers, and `CacheDataSource` audio/cover prefetching.
5. **Phase 5 — Addon Runtime & Polish:** Finalize external addon contract, fallback resilience, and per-surface UI customization presets.

---

## 9. BitChord v1.10 Codebase Alignment & Incremental Strategy

### 9.1 Module Preservation Strategy

* **Keep all existing BitChord modules intact:** `:shared`, `:sharedUi`, `:tv`, and `:wearos` remain untouched in [`settings.gradle.kts`](../settings.gradle.kts) alongside `web/` and `backend/`.
* **Incremental evolution in `:app`:** New Pioneer-Music abstractions, feature flags, AGSL shader pipelines, gesture shells, and Bluetooth pre-warming live in `:app` behind clean adapters and feature flags so existing multiplatform, TV, and Wear OS builds stay green throughout all phases.
* **Fast phone-only iteration:** Local phone builds can skip Wear APK bundling via `-Pbitchord.bundleWear=false` (defined in [`app/build.gradle.kts`](../app/build.gradle.kts#L564-L577)).

### 9.2 Blueprint-to-Codebase Mapping

| Blueprint Pillar | Existing BitChord Anchor(s) | Architectural Notes & Gaps |
| --- | --- | --- |
| **Zero-Attrition UX** | [`MainActivity.kt`](../app/src/main/java/com/music/bitchord/MainActivity.kt#L842-L847) (`onboardingComplete`), [`MainActivity.kt`](../app/src/main/java/com/music/bitchord/MainActivity.kt#L5657-L5670), [`OnboardingScreen.kt`](../app/src/main/java/com/music/bitchord/ui/onboarding/OnboardingScreen.kt), [`AppSettings.kt`](../app/src/main/java/com/music/bitchord/data/settings/AppSettings.kt#L478), [`BitChordApplication.kt`](../app/src/main/java/com/music/bitchord/BitChordApplication.kt#L67-L218) | First launch gates behind a 2-page `OnboardingScreen` (Listen Together name + Google sign-in), and `BitChordApplication.onCreate()` blocks on `backgroundInit.join()` plus several synchronous initializers. |
| **165Hz Motion & AGSL Shader Pipeline** | [`BitChordApplication.kt`](../app/src/main/java/com/music/bitchord/BitChordApplication.kt#L101) (`ComposeUiFlags.isAdaptiveRefreshRateEnabled = false`), [`DisplayRefreshRates.kt`](../app/src/main/java/com/music/bitchord/ui/performance/DisplayRefreshRates.kt), [`MainActivity.kt`](../app/src/main/java/com/music/bitchord/MainActivity.kt#L518-L531) (`applyPerformanceMode`), [`MeshGradient.kt`](../sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/player/MeshGradient.kt), [`ArtworkPalette.kt`](../sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/theme/ArtworkPalette.kt), [`app/build.gradle.kts`](../app/build.gradle.kts#L88-L89) | `DisplayRefreshRates` already accepts 50–240Hz, but `AppSettings` defaults `highPerformanceMode = false` and `DEFAULT_PERFORMANCE_REFRESH_RATE = 120`. AGSL `RuntimeShader` requires API 33+, whereas `minSdk` is `26` (`compileSdk = 37`, `targetSdk = 36`), requiring an API 33+ runtime gate and graceful fallback. |
| **Gestures & Navigation** | [`AppNavigator.kt`](../app/src/main/java/com/music/bitchord/ui/navigation/AppNavigator.kt), [`PlayerSheetMotion.kt`](../app/src/main/java/com/music/bitchord/ui/player/PlayerSheetMotion.kt), [`SheetGestureGuard.kt`](../sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/utils/SheetGestureGuard.kt), [`HomeScreen.kt`](../sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/HomeScreen.kt), [`LibraryScreen.kt`](../sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/LibraryScreen.kt), [`ExploreScreen.kt`](../sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/ExploreScreen.kt), [`SearchScreen.kt`](../sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/SearchScreen.kt) | Existing player sheet already manages custom spring physics and M3 nested-scroll touch guarding; Phase 3 unifies top-level horizontal navigation with strict axis-locking and `WindowInsets.systemGestures` edge exclusion. |
| **Context-Aware Bluetooth Pre-Warming** | [`BluetoothAudioTracker.kt`](../app/src/main/java/com/music/bitchord/playback/audio/bluetooth/BluetoothAudioTracker.kt), [`AudioRouting.kt`](../app/src/main/java/com/music/bitchord/playback/AudioRouting.kt), [`AudioCache.kt`](../app/src/main/java/com/music/bitchord/playback/AudioCache.kt), [`AndroidManifest.xml`](../app/src/main/AndroidManifest.xml#L31-L39) | `BluetoothAudioTracker` already monitors `BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED` and codec negotiation, `AudioCache` already wraps Media3 `SimpleCache` / `CacheDataSource` / `CacheWriter` range preloading, and `WorkManager` is configured for lazy on-demand init in `AndroidManifest.xml` (L670–679). |
| **Unified YTM + Addon Backend** | [`Models.kt`](../shared/src/commonMain/kotlin/com/music/bitchord/data/model/Models.kt) (`Song`, `ArtistRef`, `QueueTier`), [`StreamResolver.kt`](../shared/src/jvmSharedMain/kotlin/com/music/bitchord/data/innertube/StreamResolver.kt), [`MusicSource.kt`](../app/src/main/java/com/music/bitchord/data/sources/MusicSource.kt), [`SourceKind.kt`](../app/src/main/java/com/music/bitchord/data/sources/SourceKind.kt), [`SourceRegistry.kt`](../app/src/main/java/com/music/bitchord/data/sources/SourceRegistry.kt), [`SourceResolver.kt`](../app/src/main/java/com/music/bitchord/data/sources/SourceResolver.kt), [`AddonSource.kt`](../app/src/main/java/com/music/bitchord/data/sources/AddonSource.kt), [`ModuleSource.kt`](../app/src/main/java/com/music/bitchord/data/sources/ModuleSource.kt), [`YouTubeSource.kt`](../app/src/main/java/com/music/bitchord/data/sources/YouTubeSource.kt), [`JioSaavnSource.kt`](../app/src/main/java/com/music/bitchord/data/sources/JioSaavnSource.kt), [`AddonModels.kt`](../app/src/main/java/com/music/bitchord/data/sources/addon/AddonModels.kt), [`PlaybackService.kt`](../app/src/main/java/com/music/bitchord/playback/PlaybackService.kt#L1543-L1860) | BitChord packs non-YouTube track identity inside `Song.videoId` (`src:<configId>::<trackId>`) and uses `bitchord://watch?v=...` / `bitchord://source?...` URIs inside `PlaybackService`. Phase 1 wraps these behind a source-agnostic `PioneerTrack` + `TrackStreamResolver` facade while preserving cache keys and queue compatibility. |
