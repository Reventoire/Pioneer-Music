# Pioneer-Music: Phase 1 Implementation Plan

**Base Repository:** BitChord v1.10 (`versionCode = 42`, `versionName = "1.10"`)  
**Scope:** Incremental phone-first Phase 1 evolution in `:app`, keeping `:shared`, `:sharedUi`, `:tv`, and `:wearos` (plus `web/` and `backend/`) intact and green.

---

## 1. Goals & Non-Goals (Scope Guardrails)

### Goals (In Scope for Phase 1)
1. **Fork Identity & Build Ergonomics:** Establish Pioneer-Music app naming, side-by-side `dev` installation (`com.dev.pioneermusic`), feature-flag gating (`PioneerFlags`), and fast phone-only build instructions (`-Pbitchord.bundleWear=false`).
2. **Zero-Attrition Launch Path:** Eliminate the blocking `OnboardingScreen` wizard on first run while keeping non-blocking YouTube Music sign-in and Listen Together profile setup accessible in Settings, and trim non-critical cold-start work in `BitChordApplication.onCreate()`.
3. **Unified Domain & Stream Resolver Facade:** Introduce a source-agnostic `PioneerTrack`, `TrackOrigin`, `ResolvedStream`, and `TrackStreamResolver` facade over BitChord's `SourceRegistry`, `SourceResolver`, and InnerTubeX/NewPipe `StreamResolver`, preserving `AudioCache` keys and `Song` compatibility.
4. **165Hz Compose Baseline & AGSL Readiness:** Default to the display's highest same-resolution refresh rate (e.g., 165Hz on OnePlus 15), add `Modifier.highRefreshSurface(...)` surface hints, and add an API 33+ (`Build.VERSION_CODES.TIRAMISU`) AGSL capability probe without raising `minSdk = 26`.
5. **Verification Baseline:** Add focused unit tests and define Gradle + `gfxinfo framestats` benchmark checks proving ≤ 6.06ms frame pacing and zero regressions across `:shared`, `:sharedUi`, and `:app`.

### Non-Goals (Out of Scope for Phase 1)
* Deleting or decoupling `:tv`, `:wearos`, `:shared`, `:sharedUi`, `web/`, or `backend/`.
* Package-renaming `com.music.bitchord` across existing shared modules (`:shared`, `:sharedUi`, `wearos/protocol`).
* Removing the 23 launcher `<activity-alias>` entries in [`app/src/main/AndroidManifest.xml`](../app/src/main/AndroidManifest.xml#L286-L606) (deferred until custom Pioneer-Music launcher icon assets are designed).
* Implementing AGSL dither/halftone/reveal shaders (Phase 2), swipe-first navigation shell (Phase 3), Bluetooth device profile pre-warming (Phase 4), or extended addon `getArtistProfile`/`getPlaylist` endpoints (Phase 5).

---

## 2. Workstream 1.1 — Fork Identity, Feature Flags & Build Ergonomics

### Target Files
* [`app/build.gradle.kts`](../app/build.gradle.kts)
* [`app/src/main/res/values/strings.xml`](../app/src/main/res/values/strings.xml)
* **New:** `app/src/main/java/com/music/bitchord/pioneer/PioneerConfig.kt`
* **New:** `app/src/main/java/com/music/bitchord/pioneer/PioneerFlags.kt`

### Planned Changes
1. **Preserve Module Compatibility (`namespace`):**
   * Keep `namespace = "com.music.bitchord"` in [`app/build.gradle.kts`](../app/build.gradle.kts#L72) during Phase 1 so R-class imports, `:shared`, `:sharedUi`, and `wearos/protocol` remain 100% compatible without churn.
2. **Side-by-Side Dev Identity & Naming:**
   * Update `dev` product flavor in [`app/build.gradle.kts`](../app/build.gradle.kts#L140-L145) to use `applicationId = "com.dev.pioneermusic"` and `resValue("string", "app_name", "Pioneer Music Dev")` so Pioneer dev/benchmark builds install side-by-side with stock BitChord (`com.music.bitchord` / `com.dev.bitchord`) without colliding on `FileProvider` authority (`${applicationId}.fileprovider` in [`AndroidManifest.xml`](../app/src/main/AndroidManifest.xml#L760-L768)).
   * Update default `app_name` in [`app/src/main/res/values/strings.xml`](../app/src/main/res/values/strings.xml#L2) (and verify `UPDATE_APK_PREFIX` in [`app/build.gradle.kts`](../app/build.gradle.kts#L111) once Pioneer release artifact naming is finalized).
   * Update `verifyDevInstall` in [`app/build.gradle.kts`](../app/build.gradle.kts#L501-L519) to target `com.dev.pioneermusic` when pre-verifying dev installs.
3. **Central Feature Flags & Constants (`PioneerConfig` / `PioneerFlags`):**
   * Create `PioneerFlags` (`object` backed by safe compile-time defaults + optional debug overrides) to gate incremental rollout across Phases 1–5:
     * `skipOnboarding: Boolean = true` (Phase 1)
     * `autoHighRefreshRate: Boolean = true` (Phase 1)
     * `useUnifiedResolverFacade: Boolean = true` (Phase 1)
     * `enableInkShaders: Boolean = false` (Phase 2)
     * `enableSwipeShell: Boolean = false` (Phase 3)
     * `enableContextPrewarming: Boolean = false` (Phase 4)
4. **Local Build Ergonomics (Documented Prerequisites):**
   * Ensure `local.properties` defines `sdk.dir=<Android SDK path>` (this worktree relies on `local.properties` or `ANDROID_HOME` / `ANDROID_SDK_ROOT` in [`settings.gradle.kts`](../settings.gradle.kts#L28-L42) to include `:app`, `:tv`, `:wearos`).
   * Use JDK 17 (`JavaVersion.VERSION_17` configured in [`app/build.gradle.kts`](../app/build.gradle.kts#L217-L220,L255-L259)).
   * Pass `-Pbitchord.bundleWear=false` during phone-only development so `BundleWearApk` ([`app/build.gradle.kts`](../app/build.gradle.kts#L564-L577)) skips rebuilding and embedding `:wearos` APKs on every phone build.

---

## 3. Workstream 1.2 — Zero-Attrition Launch & Cold-Start Hygiene

### Target Files
* [`app/src/main/java/com/music/bitchord/data/settings/AppSettings.kt`](../app/src/main/java/com/music/bitchord/data/settings/AppSettings.kt)
* [`app/src/main/java/com/music/bitchord/MainActivity.kt`](../app/src/main/java/com/music/bitchord/MainActivity.kt)
* [`app/src/main/java/com/music/bitchord/BitChordApplication.kt`](../app/src/main/java/com/music/bitchord/BitChordApplication.kt)

### Planned Changes
1. **Eliminate Blocking Onboarding Wizard:**
   * In `AppSettings.kt` (L478, L1114): when `PioneerFlags.skipOnboarding` is `true`, initialize `onboardingComplete.value` to `true` (or default `prefs.getBoolean(KEY_ONBOARDING_COMPLETE, PioneerFlags.skipOnboarding)`) so fresh installs never block on [`OnboardingScreen`](../app/src/main/java/com/music/bitchord/ui/onboarding/OnboardingScreen.kt).
   * In [`MainActivity.kt`](../app/src/main/java/com/music/bitchord/MainActivity.kt#L842-L847,L5657-L5670): guard the `AnimatedVisibility` / `OnboardingScreen` overlay with `!PioneerFlags.skipOnboarding`, and ensure `showUpdateDialog` gating at L5767 still fires cleanly.
   * Keep non-blocking entry points intact: users can still sign in to YouTube Music (`YtMusicLoginScreen`) and set their Listen Together name from Settings / Account screens without a launch gate.
2. **Cold-Start Audit & Non-Critical Deferral in `BitChordApplication.onCreate()`:**
   * Keep startup ordering invariants strictly preserved:
     * `AuthStore` must initialize before `backgroundInit` (`SourceRegistry.init(this)`, `AndroidStreamHooks.initInnerTubeX(this)`, `CanvasCache.init(this)`) because `AuthStore` and `SourceRegistry` share the `EncryptedPrefs` keystore master key ([`BitChordApplication.kt`](../app/src/main/java/com/music/bitchord/BitChordApplication.kt#L113-L130)).
     * `AudioCache.init(this)` ([L191](../app/src/main/java/com/music/bitchord/BitChordApplication.kt#L191)) and `OriginalVersion.init(this)` ([L174](../app/src/main/java/com/music/bitchord/BitChordApplication.kt#L174)) remain synchronous before `PlaybackService` or queue restoration can touch them.
   * Measure wall-clock timings around `onCreate()` blocks (using `SystemClock.elapsedRealtimeNanos()` in debug/benchmark builds) and offload non-critical post-UI services (`ArtistFacts.init`, `DriveBackup.init`, `AndroidPresence.install`, `initLastfm`, and `SpotifyToken.init`) onto an application-scoped `CoroutineScope(SupervisorJob() + Dispatchers.IO)` launched after `backgroundInit.join()` (or lazily on first access), reducing main-thread work before the first frame draws.

---

## 4. Workstream 1.3 — Unified `Track` & `StreamResolver` Domain Layer

### Package & Placement
* **Package:** `com.music.bitchord.pioneer.domain` inside `:app` (pure Kotlin interfaces/data models with zero Android UI dependencies, designed for future promotion to `:shared` once stable).

### New & Modified Files
* **New:** `app/src/main/java/com/music/bitchord/pioneer/domain/PioneerTrack.kt`
* **New:** `app/src/main/java/com/music/bitchord/pioneer/domain/ResolvedStream.kt`
* **New:** `app/src/main/java/com/music/bitchord/pioneer/domain/SongMapper.kt`
* **New:** `app/src/main/java/com/music/bitchord/pioneer/domain/TrackStreamResolver.kt`
* **New:** `app/src/main/java/com/music/bitchord/pioneer/domain/BitChordTrackStreamResolver.kt`
* **New:** `app/src/main/java/com/music/bitchord/pioneer/domain/AddonProviderContract.kt`
* **Modified:** [`app/src/main/java/com/music/bitchord/playback/PlaybackService.kt`](../app/src/main/java/com/music/bitchord/playback/PlaybackService.kt#L1543-L1860)

### Concrete Design
1. **`PioneerTrack` & `TrackOrigin` (`PioneerTrack.kt`):**
   * Immutable, source-agnostic track representation:
     * `id: String` (canonical track key; matches `Song.videoId` when mapped for queue/cache continuity)
     * `title: String`, `artists: List<TrackArtist>`, `album: TrackAlbum?`
     * `durationMs: Long`, `artworkUrl: String?`
     * `origin: TrackOrigin` (sealed interface):
       * `YouTubeMusic(val videoId: String)`
       * `Addon(val configId: String, val trackId: String, val providerName: String, val pickedMix: String? = null)`
       * `JsModule(val configId: String, val trackId: String, val providerName: String)`
       * `JioSaavn(val trackId: String)`
       * `Local(val uri: String, val path: String?)`
     * `qualityHint: AudioQualityHint?`, `isExplicit: Boolean?`, `isVideo: Boolean`, `localUri: String?`
2. **Lossless Mapping (`SongMapper.kt`):**
   * `Song.toPioneerTrack(sourceLookup: (String) -> SourceConfig? = SourceRegistry::config): PioneerTrack`: inspects `localUri` and `SourceRegistry.parseTrackKey(videoId)` (`src:<configId>::<trackId>`) to populate `TrackOrigin` without losing `ArtistRef`, `albumId`/`albumName`, `sourceQuality`, `sourceHiRes`, `durationMillis()`, or `queueEntryId` metadata.
   * `PioneerTrack.toSong(...)`: reconstructs `Song` cleanly via `SourceRegistry.trackKey(configId, trackId)` so existing `:sharedUi` components, `QueueCoordinator`, and `DownloadService` keep working unchanged.
3. **`ResolvedStream`, Policy & Failure Taxonomy (`ResolvedStream.kt`):**
   * `ResolvedStream`:
     * `uri: String`, `headers: Map<String, String>`
     * `expiresAtMs: Long?` (optional TTL timestamp for silent pre-expiry refresh)
     * `codec: String?`, `bitrateKbps: Int?`, `sampleRateHz: Int?`, `bitDepth: Int?`, `isLossless: Boolean`
     * `sourceKind: SourceKind`, `sourceConfigId: String?`, `sourceDisplayName: String`, `belowRequest: Boolean`
   * `StreamFailureReason`: `EXPIRED_URL`, `GEO_BLOCKED`, `HTTP_403_429`, `UNREACHABLE`, `NOT_FOUND`, `TIMEOUT`, `UNKNOWN`
   * `StreamResolutionPolicy`: configurable resolution order (`ProviderPriority` / `allowFallbackToYouTube` / `preferLosslessWhenAvailable` / `perSourceTimeoutMs`) aligned with [`SourceResolver`](../app/src/main/java/com/music/bitchord/data/sources/SourceResolver.kt) and [`StreamResolver`](../shared/src/jvmSharedMain/kotlin/com/music/bitchord/data/innertube/StreamResolver.kt).
4. **`TrackStreamResolver` & `BitChordTrackStreamResolver`:**
   * Interface methods:
     * `suspend fun resolve(track: PioneerTrack, request: StreamRequest, policy: StreamResolutionPolicy = StreamResolutionPolicy.Default): Result<ResolvedStream>`
     * `suspend fun resolveUri(uri: Uri): Result<ResolvedStream>` (entry point for ExoPlayer's `ResolvingDataSource.Resolver`)
     * `suspend fun prefetch(tracks: List<PioneerTrack>, maxBytesPerTrack: Long): Map<String, Boolean>` (clean delegation hook into [`AudioCache`](../app/src/main/java/com/music/bitchord/playback/AudioCache.kt) for Phase 4 pre-warming)
   * Implementation rules in `BitChordTrackStreamResolver`:
     * Preserve strict picked-addon semantics (`MIX_PARAM` / `isPickedAddonRow` in [`SourceResolver.kt`](../app/src/main/java/com/music/bitchord/data/sources/SourceResolver.kt#L138-L140)) so explicitly chosen addon rows do not silently fall back to YouTube.
     * Preserve `bitchord://watch?v=...` and `bitchord://source?...` URI cache keys in `AudioCache` so existing cached/offline songs remain valid.
     * Map InnerTubeX/NewPipe and HTTP 403/429/geo-block/timeout exceptions into `StreamFailureReason` for structured logging (`TrackLog`) and deterministic failover along the active source chain.
5. **`PlaybackService.kt` Wiring:**
   * Route the `ResolvingDataSource.Resolver` block ([`PlaybackService.kt`](../app/src/main/java/com/music/bitchord/playback/PlaybackService.kt#L1543-L1860)) through `BitChordTrackStreamResolver.resolveUri(dataSpec.uri)` when `PioneerFlags.useUnifiedResolverFacade` is enabled, keeping the legacy inline branch available behind the flag during Phase 1 validation.
6. **`AddonProviderContract` Preview Interface (`AddonProviderContract.kt`):**
   * Define the normalized boundary contract (`search(query, filters)`, `resolveStream(trackId, request)`, optional `getArtistProfile(artistId)` and `getPlaylist(playlistId)` returning `Result<...>`) and document how `AddonSource` + `AddonClient` map onto it in Phase 5.

---

## 5. Workstream 1.4 — 165Hz Compose Baseline & API 33+ Shader Readiness

### Target Files
* [`app/src/main/java/com/music/bitchord/ui/performance/DisplayRefreshRates.kt`](../app/src/main/java/com/music/bitchord/ui/performance/DisplayRefreshRates.kt)
* [`app/src/main/java/com/music/bitchord/data/settings/AppSettings.kt`](../app/src/main/java/com/music/bitchord/data/settings/AppSettings.kt)
* [`app/src/main/java/com/music/bitchord/MainActivity.kt`](../app/src/main/java/com/music/bitchord/MainActivity.kt#L518-L531)
* **New:** `app/src/main/java/com/music/bitchord/pioneer/graphics/FrameRateSurface.kt`
* **New:** `app/src/main/java/com/music/bitchord/pioneer/graphics/InkShaderCapabilities.kt`

### Planned Changes
1. **Maintain Compose Adaptive Frame-Rate Opt-Out:**
   * Keep `ComposeUiFlags.isAdaptiveRefreshRateEnabled = false` in [`BitChordApplication.kt`](../app/src/main/java/com/music/bitchord/BitChordApplication.kt#L101) so Compose does not execute per-frame `dispatchDraw` vote/stack-walk overhead on API 35+ devices.
2. **Max-Refresh Display Mode Selection (`DisplayRefreshRates.kt`):**
   * Keep `supportedPerformanceRefreshRates()` and `resolvePerformanceRefreshRate(preferred: Int)` intact.
   * Add `Display?.highestSupportedRefreshRate(): Int` (returning the maximum supported mode in `50..240`, e.g., `165` on OnePlus 15).
   * Add `Display?.bestDisplayModeForRefreshRate(targetHz: Int): Display.Mode?`: filters `supportedModes` strictly to modes matching the active `display.mode.physicalWidth` and `physicalHeight` (never altering screen resolution) and selects the mode closest to `targetHz`.
3. **High-Refresh Defaults (`AppSettings.kt` & `MainActivity.kt`):**
   * When `PioneerFlags.autoHighRefreshRate` is enabled:
     * Default `highPerformanceMode` to `true` on fresh installs ([`AppSettings.kt`](../app/src/main/java/com/music/bitchord/data/settings/AppSettings.kt#L481,L1115)), keeping user-saved toggles authoritative afterward.
     * Support a sentinel (`REFRESH_RATE_AUTO_MAX = 0` or dynamic display max resolution in `MainActivity.applyPerformanceMode`) so 144Hz/165Hz panels automatically request their peak refresh rate out of the box rather than capping at `DEFAULT_PERFORMANCE_REFRESH_RATE = 120`.
   * Update `MainActivity.applyPerformanceMode(enabled, refreshRate, composeView)` ([`MainActivity.kt`](../app/src/main/java/com/music/bitchord/MainActivity.kt#L518-L531)):
     * Set `window.attributes.preferredRefreshRate` and `preferredDisplayModeId` (via `bestDisplayModeForRefreshRate`, only when `modeId != currentModeId`).
     * On `Build.VERSION_CODES.VANILLA_ICE_CREAM` (API 35+): set `window.setFrameRatePowerSavingsBalanced(!enabled)` and `composeView.requestedFrameRate` (to `supportedRefreshRate.toFloat()` when enabled).
4. **Reusable Surface Frame-Rate Hint (`FrameRateSurface.kt`):**
   * Provide `Modifier.highRefreshSurface(active: Boolean = true)` for active animated player canvases and primary scroll containers:
     * Uses Compose Foundation / UI `requestedFrameRate(FrameRateCategory.High)` on supported Compose versions/API levels (or View-level `FrameRateCategory` hint bridge) with a clean zero-allocation modifier fallback when inactive or unsupported.
5. **AGSL Shader Capability Probe (`InkShaderCapabilities.kt`):**
   * Keep `minSdk = 26` in [`app/build.gradle.kts`](../app/build.gradle.kts#L88) untouched.
   * Expose `InkShaderCapabilities.isAgslSupported(context)` checking `Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU` (API 33+) and excluding known emulated GL drivers (matching `BitChordApplication.emulatedGpu` logic at [`BitChordApplication.kt`](../app/src/main/java/com/music/bitchord/BitChordApplication.kt#L305-L308)).
   * Define `InkShaderMode` (`BYPASS`, `BAYER_DITHER`, `HALFTONE_DOT`, `HYBRID`) and `InkUniformConfig` data class stub so Phase 2 can implement AGSL `RuntimeShader` pipelines directly against a stable configuration contract.

---

## 6. Workstream 1.5 — Verification Plan & Phase 1 Exit Criteria

### Automated Unit Tests to Add (`app/src/test/java/com/music/bitchord/pioneer/`)
1. **`SongMapperTest.kt`**
   * Round-trip conversion for YouTube Music tracks (`videoId`), Addon tracks (`src:<configId>::<trackId>`), JioSaavn tracks, and local device tracks (`localUri` / `localPath`).
   * Preserves multi-artist `ArtistRef` lists, `albumId`/`albumName`, `sourceQuality`, `sourceHiRes`, and `durationMillis()`.
2. **`BitChordTrackStreamResolverTest.kt`**
   * Verifies provider priority chain (*Addon → JioSaavn → YTM*) and lossless upgrade rules.
   * Verifies silent failover on `HTTP_403_429`, `GEO_BLOCKED`, `EXPIRED_URL`, and `UNREACHABLE`.
   * Verifies strict picked-addon rows (`MIX_PARAM`) never silently fall back to YouTube.
3. **`DisplayRefreshRatesTest.kt`**
   * Verifies 60 / 90 / 120 / 144 / 165 / 240Hz display mode selection and guarantees physical resolution (`physicalWidth` × `physicalHeight`) is preserved.
4. **`ZeroAttritionStartupTest.kt`**
   * Verifies `AppSettings.onboardingComplete` respects `PioneerFlags.skipOnboarding` on fresh preferences while preserving explicit stored user values.

### Verification Commands
Run after Phase 1 code changes (requires `local.properties` / `ANDROID_HOME` and JDK 17):
```powershell
# 1. Shared multiplatform unit tests (must remain 100% green)
./gradlew :shared:jvmTest :sharedUi:jvmTest

# 2. Phone app unit tests (fast, skips Wear APK bundling)
./gradlew :app:testDevDebugUnitTest -Pbitchord.bundleWear=false

# 3. Assemble Dev Debug & R8-optimized Dev Benchmark APKs
./gradlew :app:assembleDevDebug :app:assembleDevBenchmark -Pbitchord.bundleWear=false
```

### On-Device 165Hz & Cold-Start Profiling (Benchmark Build)
Using `devBenchmark` (`com.dev.pioneermusic.benchmark`, R8 enabled per [`app/build.gradle.kts`](../app/build.gradle.kts#L210-L215)):
```powershell
# Cold-start TTID check (no OnboardingScreen blocking)
adb shell am force-stop com.dev.pioneermusic.benchmark
adb shell am start -W -n com.dev.pioneermusic.benchmark/com.music.bitchord.MainActivity

# Reset & sample frame timings during home scroll + player sheet drag
adb shell dumpsys gfxinfo com.dev.pioneermusic.benchmark reset
# (interact with home feed and player sheet for 10s)
adb shell dumpsys gfxinfo com.dev.pioneermusic.benchmark framestats
```
* **Target:** 95th/99th percentile frame duration **≤ 6.06ms** on 165Hz hardware, zero `VerifyError` / R8 shrinking regressions.

### Phase 1 Exit Criteria Checklist

| Criterion | Verification Method |
| --- | --- |
| App launches straight to playable home surface on fresh install (zero onboarding/splash block) | `ZeroAttritionStartupTest` + cold-start `am start -W` check |
| `PioneerTrack` & `TrackStreamResolver` cleanly bridge YTM, Addons, JS Modules, JioSaavn, and local files | `SongMapperTest` + `BitChordTrackStreamResolverTest` + `PlaybackService` playback smoke test |
| Audio cache keys (`bitchord://watch?v=...`, `bitchord://source?...`) remain backward-compatible | Existing `AudioCache` playback & offline cache smoke test |
| 165Hz display mode selected without altering screen resolution; `FrameRateCategory.High` helper ready | `DisplayRefreshRatesTest` + `dumpsys gfxinfo ... framestats` (≤ 6.06ms budget) |
| AGSL capability check cleanly isolates API 33+ from `minSdk = 26` | Unit check + `InkShaderCapabilities` review |
| `:shared`, `:sharedUi`, `:tv`, `:wearos` remain intact and passing | `:shared:jvmTest :sharedUi:jvmTest` + `:app:assembleDevDebug` |
