<div align="center">

<img src="docs/brand/readme/hero-banner.svg" alt="Pioneer Music — AMOLED Dither Audio Engine" width="100%" />

<br/>
<br/>

![Platform](https://img.shields.io/badge/ANDROID-API%2034%2B-000000?style=for-the-badge&labelColor=111111&color=F2F2EE&logo=android&logoColor=000000)
![Refresh](https://img.shields.io/badge/DISPLAY-165HZ%20PACE-000000?style=for-the-badge&labelColor=111111&color=00F5FF)
![Shaders](https://img.shields.io/badge/SHADERS-AGSL%20DITHER-000000?style=for-the-badge&labelColor=111111&color=C6FF00)
![Audio](https://img.shields.io/badge/DAC-BIT--PERFECT%20USB-000000?style=for-the-badge&labelColor=111111&color=FFB648)
![License](https://img.shields.io/badge/LICENSE-GPLv3-000000?style=for-the-badge&labelColor=111111&color=FFFFFF)

<br/>

[**`[ INTERFACE ]`**](#interface) · [**`[ SHADERS ]`**](#shaders) · [**`[ AUDIO & DSP ]`**](#audio) · [**`[ ARCHITECTURE ]`**](#architecture) · [**`[ BUILD ]`**](#build) · [**`[ CREDITS ]`**](#credits) · [**`[ LEGAL ]`**](#legal)

</div>

<br/>

> [!NOTE]
> **Pioneer-Music** is an independent, GPLv3-licensed Android music client that fuses **INK-Music's** pure `#000000` AMOLED ordered-dither aesthetic, GPU AGSL shaders, and rotary clickwheel controls with **BitChord's** Media3/ExoPlayer engine, YouTube Music backend, pluggable addon sources, and 12-provider synced lyrics. It is not affiliated with or endorsed by Google LLC or YouTube.

<br/>

<img src="docs/brand/readme/dither-divider.svg" alt="Dither divider" width="100%" />

<div align="center">
<h2><a id="interface"></a><code>01 // LIVE INTERFACE</code></h2>
<p><sub>Pure <code>#000000</code> OLED surfaces · zero blur · Space Grotesk typography · Bayer 4×4 stipple controls</sub></p>

<table>
  <tr>
    <td align="center" width="25%">
      <img src="docs/brand/screenshots/home.png" alt="Pioneer Home Screen" width="100%" /><br/>
      <sub><code>01 // PIONEER HOME</code></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/brand/screenshots/discover.png" alt="Discover Hub" width="100%" /><br/>
      <sub><code>02 // DISCOVER HUB</code></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/brand/screenshots/equalizer.png" alt="Equalizer and AutoEQ" width="100%" /><br/>
      <sub><code>03 // EQUALIZER + AUTOEQ</code></sub>
    </td>
    <td align="center" width="25%">
      <img src="docs/brand/screenshots/shader-studio.png" alt="INK Shader Studio" width="100%" /><br/>
      <sub><code>04 // INK SHADER STUDIO</code></sub>
    </td>
  </tr>
</table>

</div>

<br/>

<img src="docs/brand/readme/dither-divider.svg" alt="Dither divider" width="100%" />

<div align="center">
<h2><a id="shaders"></a><code>02 // VISUAL SYSTEM &amp; CAPABILITY MATRIX</code></h2>
</div>

<table>
  <tr>
    <td width="50%" valign="top">

### `01 // AGSL DITHER & SHADER STUDIO`
- **6 Real-Time GPU Modes:** Ordered **Bayer** (`2×2`, `4×4`, `8×8`), **Halftone Dot** (`Circle` / `Diamond`), **Hybrid** blend, **CRT Scanline** (phosphor triad + scanline raster), **Blue-Noise Grain** (interleaved gradient noise), and **Y2K Chrome**.
- **GPU Reveal Transitions:** `Top-Left Fill`, `Whirlpool`, `CRT Raster`, and `Radial Dissolve` animated via cached `RuntimeShader` uniforms (`0.0 → 1.0`).
- **Dynamic Art + Material Matching:** Preserves **100% of original artwork colors** on album art while applying HSL tonal Material 3 color matching across UI chrome and controls.
- **Custom Presets & Studio Tuning:** Save, apply, and manage user presets alongside live `uDotScale`, `uContrast`, `uThreshold`, `uIntensity`, and optional audio-reactive pulse controls.

    </td>
    <td width="50%" valign="top">

### `02 // AMOLED STIPPLE UI & FIVE-LOOKS PLAYER`
- **Zero-Blur OLED Architecture:** Pure `#000000` AMOLED surfaces across dark mode with global **`UiShapeStyle`** geometry (`Soft`, `Squircle`, `Square`) and **Space Grotesk** (`Normal` & `Bold`) typography.
- **Stipple Ordered-Dither Controls:** Custom Bayer 4×4 switches, sliders, search pills, segmented controls, and solid-face buttons with crisp `1.5dp` borders and offset dithered drop-shadows.
- **Five-Looks Player & Clickwheel:** Switch between `Ink Minimal`, `Artwork Focus`, `Stipple Dither`, `Clickwheel` (rotary scrubber with haptic tick detents + floating timestamp pill), and `Signal Studio`.
- **Gesture-Driven Shell:** Horizontal swipe shell (`Home ↔ Discover ↔ Library`), 4-row vertical `1:1` pinned + For You Home grid, inline mini-player, and animated `DitherScrambleText`.

    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">

### <a id="audio"></a><code>03 // AUDIOPHILE DSP &amp; CONTEXT PROFILES</code>
- **Signal Path Modal:** Tap the player badge (or `SIGNAL PATH →` in Signal Studio) to inspect active stream codec, sample rate, bit depth, bitrate, EQ state, and Android mixer / USB DAC routing.
- **Bit-Perfect USB Exclusive Output:** Passes lossless PCM streams directly to external USB DACs at native sample rate and bit depth.
- **Equalizer & AutoEQ `.txt` Importer:** Built-in dynamic Tone Pad + 7-band graphic EQ (`60 Hz – 14 kHz`), curated targets (`Harman Over-Ear`, `Harman In-Ear`, `Studio Flat`, `Bass Boost`, `Vocal Clarity`, `Late Night`), and an in-app importer for **AutoEQ `GraphicEQ` & `ParametricEQ` `.txt`** files.
- **Context Profiles & Pre-Warming:** Bind Bluetooth devices, wired headsets, or USB DACs to playlists/EQ presets for automatic profile switching and WorkManager `CacheDataSource` track + artwork pre-warming.

    </td>
    <td width="50%" valign="top">

### `04 // UNIFIED STREAMING, LYRICS & ECOSYSTEM`
- **Unified YTM + Addons:** `TrackStreamResolver` normalizes YouTube Music alongside pluggable third-party addon sources with prioritized lossless failover and per-addon health diagnostic badges.
- **Gapless, Crossfade & AutoMix:** Gapless playback, adjustable `0–12s` crossfade, tempo-matched AutoMix transitions, skip silence, playback speed (`0.5×–2.0×`), and sleep timer.
- **12-Provider Word-Synced Lyrics:** Syllable/word-level synced lyrics sourced across `lrc.red`, `BiniLyrics`, `BetterLyrics`, `PaxSenix`, `LyricsPlus`, `SimpMusic`, `Unison`, `Megalobiz`, `KuGou`, `LRCLIB`, `Musixmatch`, and `Genius`.
- **Accounts & Sync:** Google / YTM channel switching, Spotify library & playlist import, local folder scanning, offline downloads with embedded metadata, Discord Rich Presence, Last.fm / ListenBrainz scrobbling, Listen Together sync parties, and Google Drive backup.

    </td>
  </tr>
</table>

<br/>

<div align="center">
<img src="docs/brand/readme/palette-strip.svg" alt="Pioneer Music Duotone and Y2K Palettes" width="100%" />
</div>

<br/>

<img src="docs/brand/readme/dither-divider.svg" alt="Dither divider" width="100%" />

<div align="center">
<h2><a id="architecture"></a><code>03 // ARCHITECTURE &amp; MODULE GRAPH</code></h2>
</div>

```mermaid
flowchart LR
    subgraph APP[":app · Android Client (API 34+)"]
        SHELL["Swipe Shell & Pinned Home<br/>CornerNavigationBubbles · Space Grotesk"]
        SHADERS["AGSL Shader Pipeline<br/>InkAgslShaders · InkShaderStudioScreen"]
        CTX["Context Profiles & Pre-Warming<br/>AudioContextMonitor · ContextPrewarmWorker"]
        DSP["Audio & DSP Graph<br/>Media3/ExoPlayer · USB DAC · AutoEQ"]
    end

    subgraph SHARED_UI[":sharedUi · Pure Compose UI"]
        THEME["DuotoneTheme & Material Matching<br/>LocalDuotoneTheme · UiShapeStyle"]
        PLAYER["Five-Looks Now Playing<br/>InkLooksAndWheel · SignalPathSheet · Stipple"]
    end

    subgraph SHARED[":shared · Domain & Providers"]
        STREAM["TrackStreamResolver<br/>InnerTube + Pluggable Addons"]
        LYRICS["12-Provider Synced Lyrics<br/>Cache · Translation · Scrobbling"]
    end

    SHELL --> THEME
    SHADERS --> PLAYER
    CTX --> STREAM
    DSP --> PLAYER
    PLAYER --> THEME
    APP --> STREAM
    STREAM --> LYRICS
```

See [docs/PIONEER_MUSIC_BLUEPRINT.md](docs/PIONEER_MUSIC_BLUEPRINT.md) for detailed design invariants and gesture arbitration rules.

<br/>

<img src="docs/brand/readme/dither-divider.svg" alt="Dither divider" width="100%" />

<div align="center">
<h2><a id="build"></a><code>04 // BUILD, TEST &amp; CONFIGURATION</code></h2>
</div>

### Requirements
- **JDK:** 17
- **Android SDK:** `compileSdk 37` / `targetSdk 36` (`minSdk 26`; **Android 13 / API 33+** required for GPU AGSL `RuntimeShader`, **Android 14 / API 34+** recommended)

### Build APKs (Phone-Only)
Pass `-Pbitchord.bundleWear=false` when building the mobile APK without bundling Wear OS assets:

```powershell
# PowerShell (Windows) — Recommended R8-optimized Benchmark APK (arm64-v8a / universal)
.\gradlew :app:assembleDevBenchmark "-Pbitchord.bundleWear=false"

# Debug APK
.\gradlew :app:assembleDevDebug "-Pbitchord.bundleWear=false"

# Unit test verification (:sharedUi + Pioneer suite)
.\gradlew :sharedUi:jvmTest :app:testDevDebugUnitTest --tests "com.music.bitchord.pioneer.*" "-Pbitchord.bundleWear=false"
```

```bash
# macOS / Linux
./gradlew :app:assembleDevBenchmark -Pbitchord.bundleWear=false
```

### Optional `local.properties` / Environment Keys
| Key | Purpose | Default |
| --- | --- | --- |
| `UPDATE_RELEASE_API_URL` | Optional GitHub Releases API endpoint for in-app update checks | `""` *(disabled)* |
| `PIONEER_PROJECT_URL` | Optional repository URL linked from Settings & Discord RPC | `""` *(omitted)* |
| `LISTEN_TOGETHER_SERVER` | Listen Together sync server base URL | Configured default |
| `ADDON_AUTH_SERVER` | Addon attestation server URL | Configured default |
| `LASTFM_API_KEY` / `LASTFM_SECRET` | Local Last.fm API credentials | `""` |

<br/>

<img src="docs/brand/readme/dither-divider.svg" alt="Dither divider" width="100%" />

<div align="center">
<h2><a id="credits"></a><code>05 // LINEAGE &amp; OPEN-SOURCE CREDITS</code></h2>

<table>
  <tr>
    <th>Component</th>
    <th>Upstream / Reference</th>
  </tr>
  <tr>
    <td><strong>Playback, YTM &amp; Addon Foundation</strong></td>
    <td><a href="https://github.com/kushagrasinghx/BitChord">BitChord</a></td>
  </tr>
  <tr>
    <td><strong>Pure-Black Dither, Clickwheel &amp; Signal Path Aesthetic</strong></td>
    <td>INK-Music</td>
  </tr>
  <tr>
    <td><strong>Ordered Bayer Stipple UI Component Patterns</strong></td>
    <td>Stipple</td>
  </tr>
  <tr>
    <td><strong>Swipe-First Navigation &amp; Physics Reference</strong></td>
    <td>Mochy Music</td>
  </tr>
  <tr>
    <td><strong>Bit-Perfect USB DAC Passthrough Reference</strong></td>
    <td><a href="https://github.com/mornyeapp/Mornye">Mornye</a></td>
  </tr>
  <tr>
    <td><strong>Synced Lyrics Animation &amp; Providers</strong></td>
    <td><a href="https://github.com/binimum/am-lyrics">binimum</a> · lrc.red · BiniLyrics · BetterLyrics · PaxSenix · LyricsPlus · SimpMusic · Unison · Megalobiz · KuGou · LRCLIB · Musixmatch · Genius</td>
  </tr>
</table>

<p>
<a href="CONTRIBUTING.md"><strong>Contributing Guide</strong></a> ·
<a href="CODE_OF_CONDUCT.md"><strong>Code of Conduct</strong></a> ·
<a href="MAINTAINERS.md"><strong>Maintainers</strong></a> ·
<a href="docs/PIONEER_MUSIC_BLUEPRINT.md"><strong>Architecture Blueprint</strong></a>
</p>

</div>

<br/>

<img src="docs/brand/readme/dither-divider.svg" alt="Dither divider" width="100%" />

<div align="center">
<h2><a id="legal"></a><code>06 // DISCLAIMER &amp; LICENSE</code></h2>

<p>
Pioneer-Music is an independent, community-driven third-party audio player and client. It is <strong>not</strong> associated with Google LLC, YouTube Music, Spotify, Discord, or any of their parent companies.
</p>

</div>

- **No Media Hosting:** Pioneer-Music does not host, upload, or store copyrighted music files. It scans local device storage and streams media directly from public or user-authenticated APIs and user-configured addons.
- **Fair Use & Compliance:** Provided for personal and educational use. Users are responsible for complying with applicable copyright laws and third-party Terms of Service.
- **GPLv3 Copyleft License:** Licensed under the **GNU General Public License v3.0 (GPLv3)** — see [LICENSE](LICENSE) for full terms. Any redistribution must include corresponding source code under the same license.
