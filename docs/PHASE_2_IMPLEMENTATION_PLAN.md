# Pioneer-Music: Phase 2 Implementation Plan (AGSL Shader Suite)

**Scope:** GPU-driven INK dither, halftone dot, duotone theming, and active cover reveal transitions built on Android 13+ (API 33+) AGSL `RuntimeShader` and `RenderEffect`, preserving `minSdk = 26`, 165Hz frame budgets (≤ 6.06ms), and 100% multiplatform compatibility across `:shared`, `:sharedUi`, `:tv`, and `:wearos`.

---

## 1. Architecture Overview

Phase 2 splits cleanly across three decoupled layers:

1. **Core AGSL Engine (`:app` — `com.music.bitchord.pioneer.graphics`)**
   - `InkShaderCapabilities.kt` — API 33+ capability probe (`isAgslSupported()`), `InkShaderMode`, `BayerMatrixSize`, `InkUniformConfig` bounds, and device-pixel cell pitch resolution (`resolveDeviceCellSizePx`).
   - `InkShaderModels.kt` — `HalftoneDotShape`, `InkRevealStyle`, `InkColorMode` (`DYNAMIC_PALETTE`, `MONO_DARK`, `MONO_DAYLIGHT`, `THEME`, `CUSTOM`), `InkSurface`, `InkDuotonePreset`/`InkDuotonePresets` (`AmoledInk`, `Daylight`, `Themes`), and immutable `InkVisualState` (`themeId`, surface gating, duotone resolution, clamping, `styleLabel()`, `statusLabel()`).
   - `InkSettingsStore.kt` — Reactive `StateFlow<InkVisualState>` persisted to `SharedPreferences("pioneer_ink_visuals")` with Phase 2.0 → 2.1 `themeId` migration, safe for JVM unit tests before Android initialization.
   - `InkRevealRegistry.kt` — Extensible `InkRevealTransition` registry pre-registered with `NONE (0f)`, `TOP_LEFT_FILL (1f)`, and `WHIRLPOOL (2f)`.
   - `InkAgslShaders.kt` — Unified SkSL/AGSL source (`INK_FILTER_AND_REVEAL_AGSL`) implementing true device-pixel ordered multi-level quantization, Bayer-edged Hybrid dots, and mask-only reveals, plus deterministic Kotlin math mirrors for JVM verification.
   - `InkShaderModifier.kt` — `@Composable fun Modifier.inkSurface(...)` isolating `@RequiresApi(Build.VERSION_CODES.TIRAMISU)` `RuntimeShader` / `RenderEffect` wiring, `CompositingStrategy.Offscreen` for `AndroidView(TextureView)` hosts, and 165Hz allocation discipline.
   - `InkViewEffect.kt` — `@Composable fun rememberInkViewEffect(...)` / `InkViewEffectHandle` applying cached `RuntimeShader` `RenderEffect`s (with optional `RenderEffect.createChainEffect` composition and layout-size listeners) directly onto Android `View` / `TextureView` surfaces such as live Canvas video.
2. **Multiplatform Surface Hooks (`:sharedUi` + `:app`)**
   - `LocalInkSurfaceDecorator` (`sharedUi/.../AppUi.kt`) provides a zero-Android-dependency `CompositionLocal` no-op decorator for desktop/JVM builds and tests.
   - `MainActivity.kt` binds `LocalInkSurfaceDecorator` to `Modifier.inkSurface(...)` for covers (`NowPlayingScreen`, `Common.kt`, `HomeScreen`, `DetailScreen`), artist headers (`DetailScreen`), and full-screen player backgrounds (`NowPlayingScreen`).
   - `BitChordApplication.kt` initializes `InkSettingsStore.init(this)` on startup, with `PioneerFlags.enableInkShaders = true`.
3. **Interactive INK Shader Studio (`:app` — `com.music.bitchord.pioneer.graphics.ui`)**
   - `AppRoute.InkVisuals` (`AppNavigator.kt`) opened from Appearance settings (`SettingsSheet.kt`).
   - `InkShaderStudioScreen.kt` renders a live GPU preview card (with hardware capability pill and **Replay Reveal** trigger) alongside real-time uniform sliders, pattern pickers, reveal selectors, duotone presets, and per-surface toggles.

---

## 2. AGSL Shader Pipeline & Uniform Contract

All filtering and reveal animations execute in a single GPU pass (`InkAgslShaders.INK_FILTER_AND_REVEAL_AGSL`) using `PlatformRenderEffect.createRuntimeShaderEffect(shader, "content")`.

| Uniform | Type | Range / Encoding | Purpose |
| --- | --- | --- | --- |
| `content` | `shader` | Premultiplied `half4` | Source Compose render node input |
| `uResolution` | `float2` | `> (0, 0)` px | Viewport pixel dimensions |
| `uMode` | `float` | `0` Bypass, `1` Bayer, `2` Halftone, `3` Hybrid | Active filter mode |
| `uBayerSize` | `float` | `2`, `4`, `8` | Ordered Bayer matrix dimension |
| `uDotShape` | `float` | `0` Circle, `1` Diamond | Halftone distance metric |
| `uDotScale` | `float` | `>= 1.0` px | Device-pixel cell pitch (`round(dotScale * densityFactor)`) |
| `uContrast` | `float` | `0.25..3.0` | Rec.709 luma & channel contrast multiplier |
| `uThreshold` | `float` | `0.0..1.0` | Binarization / halftone midpoint |
| `uColorPrimary` | `float3` | `0.0..1.0` RGB | Foreground ink color |
| `uColorBackground` | `float3` | `0.0..1.0` RGB | Background AMOLED/paper color |
| `uIntensity` | `float` | `0.0..1.0` | Discrete quantization levels (`8 → 2`) & color-to-duotone mix |
| `uRevealStyle` | `float` | Registry `shaderCodeId` (`0`, `1`, `2`) | Active reveal transition |
| `uProgress` | `float` | `0.0..1.0` | Normalized reveal progress |

### Adreno / SkSL Safety Guarantees
- **No bitwise operators:** Exact 2×2, 4×4, and 8×8 Bayer matrices are computed via pure `floor`/`mod` recursive 2×2 quadrant arithmetic (`2.0 * abs(x - y) + y`).
- **No `atan(y, x)` singularities:** Whirlpool Reveal computes 3-arm polar log-spiral harmonics directly from normalized direction `(cos θ, sin θ)^3` without `atan()`.
- **True device-pixel quantization (zero translucent overlay):** Pattern cells snap to integer physical device pixels (`>= 1 px`), sample source artwork with alpha-weighted 4-tap cell box averaging (1 tap at `1 px`), and quantize both luma and RGB channels to `2..8` discrete dithered levels controlled by `uIntensity`. Hybrid renders Circle/Diamond halftone dots whose edges are micro-Bayer dithered.
- **Strict `smoothstep(edge0, edge1, x)` ordering:** Anti-aliased halftone edges use `1.0 - smoothstep(radius - aa, radius + aa, dist)` so `edge0 < edge1` always holds across GPU drivers.
- **Premultiplied alpha preservation:** Unpremultiplies source RGB safely before luminance/duotone processing and re-premultiplies on return so rounded corners, circular avatars, and soft fades render cleanly without haloing.

---

## 3. Active Cover Reveal Transitions

- **Top-Left Fill-In (`shaderCodeId = 1f`):** Non-displacing mask over the dithered output using diagonal sweep `(uv.x + uv.y) * 0.5` across a `0.28` band quantized against the active Bayer/halftone cell threshold, forcing unrevealed pixels to `uColorBackground`.
- **Whirlpool Reveal (`shaderCodeId = 2f`):** Non-displacing 3-arm polar `(r, θ)` logarithmic-spiral mask quantized against the active dither threshold; arms rotate and recede as `uProgress` advances `0 → 1` (forcing pixels inside spiral arms to `uColorBackground`) and vanish completely at `uProgress == 1.0`.
- **Extensible Registry (`InkRevealRegistry`):** Additional transitions can be registered via `InkRevealRegistry.register(transition)` without touching UI components.

---

## 4. 165Hz Performance Discipline (≤ 6.06ms Frame Budget)

- **Cached `RuntimeShader` per component:** Allocated once via `remember` inside `InkShaderController`; never re-compiled during animations or scrolling.
- **Primitive dirty-checking:** Every uniform is compared against cached primitive fields before calling `setFloatUniform`. During active reveal frames, only `uProgress` is uploaded.
- **Zero idle `RenderEffect` allocations:** When `uProgress >= 1f` and all uniforms match cached values, the existing `RenderEffect` instance is reused verbatim with zero native or Compose wrapper allocations.
- **Draw-phase animation reads:** `Animatable.value` is read inside `Modifier.graphicsLayer { ... }` so 165Hz reveals skip Compose recomposition on intermediate frames.
- **Scrolling ergonomics:** Fast-scrolling rows (`SongRow`, home feed tiles) pass `revealKey = null` so scrolling remains static-cached at 165Hz without re-triggering cover reveals on item recycle.
- **Surface frame hints & driver latch:** Chains `Modifier.highRefreshSurface(active = animating || surface == PLAYER_BACKGROUND)` and latches `inkShaderDriverFailed` inside `runCatching` so driver errors gracefully fall back without per-frame retries.

---

## 5. Verification Plan

1. **JVM Unit Tests (`:shared:jvmTest`, `:sharedUi:jvmTest`, `:app:testDevDebugUnitTest`):**
   - `InkAgslShaderMathTest` — Exact 2×2/4×4/8×8 Bayer matrices, multi-level ordered quantization across 2×2/4×4/8×8 at low intensity, Hybrid edge tones, circle/diamond halftone masks, top-left wave bounds, non-displacing whirlpool spiral mask (`progress == 1.0` clear), and AGSL source uniform/operator contract checks.
   - `InkRevealRegistryTest` — Built-in transitions and custom registration lifecycle.
   - `InkVisualStateTest` — Per-surface gating, 5-mode duotone resolution (`DYNAMIC_PALETTE`, `MONO_DARK`, `MONO_DAYLIGHT`, `THEME`, `CUSTOM`), clamping, UI labels, and `InkSettingsStore` update/reset/migration behavior.
   - `InkShaderCapabilitiesTest` — API 33+ capability gating, `InkUniformConfig` clamping, and device-pixel cell pitch resolution.
2. **APK Builds:** `:app:assembleDevDebug` and R8-minified `:app:assembleDevBenchmark` (`-Pbitchord.bundleWear=false`).

---

## 6. References

- **Stipple (`jantursky/stipple` fork):**
  - Fork URL: `https://github.com/Reventoire/stipple`
  - Local clone: `C:\Users\admin\Documents\Development\inspiration\stipple` (HEAD `4d75c3e`)
  - License: MIT License (`Copyright (c) 2026 Jan Tursky`) — license-compatible; concepts and math were adapted cleanly into Pioneer-Music's AGSL/Kotlin pipeline without vendoring external library dependencies.
  - Techniques borrowed:
    1. **Multi-level ordered quantization (`Quantize.kt`, `ShaderPainter.kt`):** Stepping tone values across `N` discrete ramp levels using `(position - floor(position)) > threshold` so lower-intensity dithers remain crisp and quantized instead of translucent overlays.
    2. **Device-pixel cell anchoring & opacity-weighted box sampling (`ImageDither.kt`, `ImageScale.kt`, `ShaderPainter.kt`):** Snapping cell coordinates to physical pixel cells (`floor(frag / cell)`) and averaging premultiplied RGB weighted by alpha within each cell so upscaled/small thumbnails retain sharp 1:1 dither edges.
    3. **Anti-aliased halftone cell coverage (`ShaderPainter.kt`, `PatternMaps.kt`):** Symmetric `1.0 - smoothstep(radius - aa, radius + aa, dist)` dot edges in cell pixel space.
