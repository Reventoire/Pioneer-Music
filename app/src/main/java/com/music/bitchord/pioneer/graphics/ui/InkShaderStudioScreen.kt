package com.music.bitchord.pioneer.graphics.ui

import android.graphics.Color as AndroidColor
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import com.music.bitchord.ui.theme.LocalDuotoneTheme
import com.music.bitchord.ui.theme.LocalUiShapeStyle
import com.music.bitchord.ui.theme.adaptiveCircleShape
import com.music.bitchord.ui.theme.adaptivePillShape
import com.music.bitchord.ui.theme.adaptiveShape
import com.music.bitchord.ui.theme.drawDitherFill
import com.music.bitchord.ui.theme.uiShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.music.bitchord.pioneer.graphics.BayerMatrixSize
import com.music.bitchord.pioneer.graphics.HalftoneDotShape
import com.music.bitchord.pioneer.graphics.InkAgslShaders
import com.music.bitchord.pioneer.graphics.InkColorMode
import com.music.bitchord.pioneer.graphics.InkDuotonePreset
import com.music.bitchord.pioneer.graphics.InkDuotonePresets
import com.music.bitchord.pioneer.graphics.InkRevealStyle
import com.music.bitchord.pioneer.graphics.InkSavedPreset
import com.music.bitchord.pioneer.graphics.InkSettingsStore
import com.music.bitchord.pioneer.graphics.InkShaderCapabilities
import com.music.bitchord.pioneer.graphics.InkShaderMode
import com.music.bitchord.pioneer.graphics.InkSurface
import com.music.bitchord.pioneer.graphics.InkUniformConfig
import com.music.bitchord.pioneer.graphics.InkVisualState
import com.music.bitchord.pioneer.graphics.highRefreshSurface
import com.music.bitchord.pioneer.graphics.inkSurface
import com.music.bitchord.pioneer.graphics.styleLabel
import com.music.bitchord.ui.components.IosSwitch
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.SfIcons
import com.music.bitchord.ui.screens.GROUP_INSET
import com.music.bitchord.ui.screens.ICON_GAP
import com.music.bitchord.ui.screens.ICON_SIZE
import com.music.bitchord.ui.screens.ROW_INSET
import com.music.bitchord.ui.screens.RowDivider
import com.music.bitchord.ui.screens.SegmentedControl
import com.music.bitchord.ui.screens.SettingsGroup
import com.music.bitchord.ui.screens.SettingsPageTitle
import com.music.bitchord.ui.screens.SettingsRow
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private const val MIN_REVEAL_DURATION_MS = 200
private const val MAX_REVEAL_DURATION_MS = 1200

private val RevealStyleOptions = listOf(
    InkRevealStyle.TOP_LEFT_FILL,
    InkRevealStyle.WHIRLPOOL,
    InkRevealStyle.CRT_RASTER,
    InkRevealStyle.RADIAL_DISSOLVE,
    InkRevealStyle.NONE,
)

private enum class CustomColorTarget {
    INK,
    PAPER,
}

/**
 * Interactive live GPU studio for Pioneer-Music's AGSL INK Shader Suite.
 *
 * Lets the user inspect Bayer dithering, halftone dot matrices, duotone color
 * styles & themes (including a live HSV + Hex custom picker), and procedural
 * cover reveal animations in real time at 165Hz while keeping the live
 * preview pinned as a scroll-linked picture-in-picture card at the top of the
 * viewport.
 */
@Composable
fun InkShaderStudioScreen(
    contentPadding: PaddingValues,
    currentArtworkUrl: String? = null,
    modifier: Modifier = Modifier,
) {
    val state by InkSettingsStore.state.collectAsStateWithLifecycle()
    val savedPresets by InkSettingsStore.savedPresets.collectAsStateWithLifecycle()
    val agslSupported = remember { InkShaderCapabilities.isAgslSupported() }
    val haptics = rememberHaptics()
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }

    var replayToken by remember { mutableIntStateOf(0) }
    var showCustomPicker by remember { mutableStateOf(state.colorMode == InkColorMode.CUSTOM) }
    var showResetConfirmation by remember { mutableStateOf(false) }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var newPresetName by remember { mutableStateOf("") }

    LaunchedEffect(state.colorMode) {
        if (state.colorMode != InkColorMode.CUSTOM) {
            showCustomPicker = false
        }
    }

    val controlsAlpha by animateFloatAsState(
        targetValue = if (state.enabled) 1f else 0.42f,
        animationSpec = tween(220),
        label = "inkStudioControlsAlpha",
    )

    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val topInsetDp = contentPadding.calculateTopPadding()
    val bottomInsetDp = contentPadding.calculateBottomPadding()
    val startInsetDp = contentPadding.calculateStartPadding(layoutDirection)
    val endInsetDp = contentPadding.calculateEndPadding(layoutDirection)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val maxWidthPx = with(density) { maxWidth.toPx() }
        val horizontalInsetPx = with(density) { GROUP_INSET.toPx() }
        val topInsetPx = with(density) { topInsetDp.toPx() }

        val heroWidthPx = (maxWidthPx - horizontalInsetPx * 2f).coerceAtLeast(1f)
        val heroHeightPx = heroWidthPx * (10f / 16f)
        val heroHeightDp = with(density) { heroHeightPx.toDp() }
        val pipWidthPx = minOf(with(density) { 156.dp.toPx() }, heroWidthPx * 0.46f)
        val pipHeightPx = pipWidthPx * (10f / 16f)
        val collapseDistancePx = (heroHeightPx * 0.72f).coerceAtLeast(1f)

        var titleHeightPx by remember { mutableFloatStateOf(with(density) { 60.dp.toPx() }) }

        fun collapseProgress(scrollPx: Float): Float {
            val raw = ((scrollPx - titleHeightPx) / collapseDistancePx).coerceIn(0f, 1f)
            return raw * raw * (3f - 2f * raw)
        }

        val isCollapsed by remember {
            derivedStateOf { collapseProgress(scrollState.value.toFloat()) > 0.35f }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(
                    start = startInsetDp,
                    top = topInsetDp,
                    end = endInsetDp,
                    bottom = bottomInsetDp,
                ),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { titleHeightPx = it.height.toFloat() },
            ) {
                SettingsPageTitle("INK Shader Studio")
            }

            // Reserves the hero preview's resting slot so scrolling content sits directly below it.
            Spacer(Modifier.height(heroHeightDp))

            SettingsGroup(
                topSpacing = 18.dp,
                footer = if (agslSupported) {
                    "Runs entirely on the GPU via Android RuntimeShader with zero CPU pixel loops."
                } else {
                    "AGSL RuntimeShader requires Android 13 (API 33+) on hardware-accelerated GPUs. Surfaces gracefully fall back to raw artwork on this device."
                },
            ) {
                SettingsRow(
                    icon = SfIcons.AutoAwesome,
                    title = "Enable INK Shaders",
                    subtitle = if (state.enabled) state.activeModeDescription() else "Shaders bypassed across all surfaces",
                    trailing = {
                        IosSwitch(
                            checked = state.enabled,
                            onCheckedChange = { checked ->
                                haptics.play(if (checked) Haptic.ToggleOn else Haptic.ToggleOff)
                                InkSettingsStore.update { it.copy(enabled = checked) }
                            },
                        )
                    },
                    onClick = {
                        val next = !state.enabled
                        haptics.play(if (next) Haptic.ToggleOn else Haptic.ToggleOff)
                        InkSettingsStore.update { it.copy(enabled = next) }
                    },
                )
            }

            Column(modifier = Modifier.graphicsLayer { alpha = controlsAlpha }) {
                // ---- Filter Mode & Pattern Details ----
                SettingsGroup(
                    header = "Filter Mode",
                    footer = when (state.mode) {
                        InkShaderMode.BYPASS -> "Pass-through mode renders untouched source artwork."
                        InkShaderMode.BAYER_DITHER -> "Ordered Bayer threshold matrix for crisp retro-print stippling."
                        InkShaderMode.HALFTONE_DOT -> "Procedural dot matrix scaled continuously by local luminance."
                        InkShaderMode.HYBRID -> "Blends ordered Bayer dither micro-texture with halftone dot clusters."
                        InkShaderMode.SCANLINE_CRT -> "Horizontal CRT scanlines with RGB phosphor grille and Bayer dithering."
                        InkShaderMode.BLUE_NOISE_GRAIN -> "High-frequency interleaved gradient noise for organic film stippling."
                        InkShaderMode.Y2K_CHROME -> "Liquid-metal Y2K chrome specular curves quantized onto a dither grid."
                    },
                ) {
                    val modeOptions = remember {
                        listOf(
                            InkShaderMode.BYPASS to "Bypass",
                            InkShaderMode.BAYER_DITHER to "Bayer",
                            InkShaderMode.HALFTONE_DOT to "Halftone",
                            InkShaderMode.HYBRID to "Hybrid",
                            InkShaderMode.SCANLINE_CRT to "CRT",
                            InkShaderMode.BLUE_NOISE_GRAIN to "Blue Noise",
                            InkShaderMode.Y2K_CHROME to "Y2K Chrome",
                        )
                    }
                    StippleDitherChipRow(
                        labels = modeOptions.map { it.second },
                        selectedIndex = modeOptions.indexOfFirst { it.first == state.mode }.coerceAtLeast(0),
                        enabled = state.enabled,
                        onSelect = { idx ->
                            val nextMode = modeOptions[idx].first
                            haptics.play(Haptic.Select)
                            InkSettingsStore.update { it.copy(mode = nextMode) }
                        },
                    )

                    val showBayer = state.mode == InkShaderMode.BAYER_DITHER ||
                        state.mode == InkShaderMode.HYBRID ||
                        state.mode == InkShaderMode.SCANLINE_CRT ||
                        state.mode == InkShaderMode.Y2K_CHROME
                    val showDotShape = state.mode == InkShaderMode.HALFTONE_DOT || state.mode == InkShaderMode.HYBRID

                    AnimatedVisibility(
                        visible = showBayer,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column {
                            RowDivider()
                            PatternSelectorRow(
                                icon = SfIcons.Apps,
                                title = "Bayer Matrix",
                                value = "${state.bayerSize.dimension}×${state.bayerSize.dimension}",
                                options = listOf("2×2", "4×4", "8×8"),
                                selectedIndex = BayerMatrixSize.entries.indexOf(state.bayerSize),
                                enabled = state.enabled,
                                onSelect = { idx ->
                                    InkSettingsStore.update { it.copy(bayerSize = BayerMatrixSize.entries[idx]) }
                                },
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showDotShape,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column {
                            RowDivider()
                            PatternSelectorRow(
                                icon = SfIcons.RadioButtonChecked,
                                title = "Halftone Dot Shape",
                                value = if (state.dotShape == HalftoneDotShape.CIRCLE) "Circle" else "Diamond",
                                options = listOf("Circle", "Diamond"),
                                selectedIndex = HalftoneDotShape.entries.indexOf(state.dotShape),
                                enabled = state.enabled,
                                onSelect = { idx ->
                                    InkSettingsStore.update { it.copy(dotShape = HalftoneDotShape.entries[idx]) }
                                },
                            )
                        }
                    }
                }

                // ---- Active Cover Reveal ----
                SettingsGroup(
                    header = "Active Cover Reveal",
                    footer = "Shader-driven loading transitions driven by a normalized uProgress uniform at 165Hz.",
                ) {
                    StippleDitherChipRow(
                        labels = listOf("Top-Left", "Whirlpool", "CRT Raster", "Radial", "None"),
                        selectedIndex = RevealStyleOptions.indexOf(state.revealStyle).coerceAtLeast(0),
                        enabled = state.enabled,
                        onSelect = { idx ->
                            val chosen = RevealStyleOptions[idx]
                            haptics.play(Haptic.Select)
                            InkSettingsStore.update { it.copy(revealStyle = chosen) }
                            if (chosen != InkRevealStyle.NONE) {
                                replayToken++
                            }
                        },
                    )

                    RowDivider()
                    InkUniformSliderRow(
                        icon = SfIcons.FrameRate,
                        title = "Reveal Duration",
                        value = "${state.revealDurationMs} ms",
                        sliderValue = state.revealDurationMs.toFloat(),
                        onSliderValue = { raw ->
                            val snapped = ((raw / 10f).roundToInt() * 10)
                                .coerceIn(MIN_REVEAL_DURATION_MS, MAX_REVEAL_DURATION_MS)
                            InkSettingsStore.update { it.copy(revealDurationMs = snapped) }
                        },
                        valueRange = MIN_REVEAL_DURATION_MS.toFloat()..MAX_REVEAL_DURATION_MS.toFloat(),
                        enabled = state.enabled && state.revealStyle != InkRevealStyle.NONE,
                    )
                }

                // ---- Live Uniform Sliders ----
                SettingsGroup(
                    header = "Shader Uniforms",
                    footer = "Adjusts primitive GPU uniforms live while preserving cached RuntimeShader instances.",
                ) {
                    InkUniformSliderRow(
                        icon = SfIcons.Apps,
                        title = "Dot / Cell Scale",
                        subtitle = "uDotScale",
                        value = String.format(Locale.US, "%.1f px", state.dotScale),
                        sliderValue = state.dotScale,
                        onSliderValue = { v ->
                            InkSettingsStore.update { it.copy(dotScale = v) }
                        },
                        valueRange = InkUniformConfig.MIN_DOT_SCALE..InkUniformConfig.MAX_DOT_SCALE,
                        enabled = state.enabled,
                    )
                    RowDivider()
                    InkUniformSliderRow(
                        icon = SfIcons.Gradient,
                        title = "Contrast",
                        subtitle = "uContrast",
                        value = String.format(Locale.US, "%.2f×", state.contrast),
                        sliderValue = state.contrast,
                        onSliderValue = { v ->
                            InkSettingsStore.update { it.copy(contrast = v) }
                        },
                        valueRange = InkUniformConfig.MIN_CONTRAST..InkUniformConfig.MAX_CONTRAST,
                        enabled = state.enabled,
                    )
                    RowDivider()
                    InkUniformSliderRow(
                        icon = SfIcons.Tune,
                        title = "Threshold",
                        subtitle = "uThreshold",
                        value = String.format(Locale.US, "%.2f", state.threshold),
                        sliderValue = state.threshold,
                        onSliderValue = { v ->
                            InkSettingsStore.update { it.copy(threshold = v) }
                        },
                        valueRange = InkUniformConfig.MIN_THRESHOLD..InkUniformConfig.MAX_THRESHOLD,
                        enabled = state.enabled,
                    )
                    RowDivider()
                    InkUniformSliderRow(
                        icon = SfIcons.BlurOn,
                        title = "Intensity",
                        subtitle = "uIntensity",
                        value = "${(state.intensity * 100f).roundToInt()}%",
                        sliderValue = state.intensity,
                        onSliderValue = { v ->
                            InkSettingsStore.update { it.copy(intensity = v) }
                        },
                        valueRange = InkUniformConfig.MIN_INTENSITY..InkUniformConfig.MAX_INTENSITY,
                        enabled = state.enabled,
                    )
                    RowDivider()
                    SettingsRow(
                        icon = SfIcons.AutoAwesome,
                        title = "Audio-Reactive Pulse",
                        subtitle = "Subtle uAudioEnergy modulation on player & cover shaders",
                        enabled = state.enabled,
                        trailing = {
                            IosSwitch(
                                checked = state.audioReactive,
                                enabled = state.enabled,
                                onCheckedChange = { checked ->
                                    haptics.play(if (checked) Haptic.ToggleOn else Haptic.ToggleOff)
                                    InkSettingsStore.update { it.copy(audioReactive = checked) }
                                },
                            )
                        },
                        onClick = {
                            val next = !state.audioReactive
                            haptics.play(if (next) Haptic.ToggleOn else Haptic.ToggleOff)
                            InkSettingsStore.update { it.copy(audioReactive = next) }
                        },
                    )
                }

                // ---- Saved Presets ----
                SavedInkPresetsSection(
                    savedPresets = savedPresets,
                    enabled = state.enabled,
                    onSaveCurrent = {
                        haptics.play(Haptic.Select)
                        newPresetName = ""
                        showSavePresetDialog = true
                    },
                    onApplyPreset = { preset ->
                        haptics.play(Haptic.Select)
                        InkSettingsStore.applySavedPreset(preset.id)
                        replayToken++
                    },
                    onDeletePreset = { preset ->
                        haptics.play(Haptic.Select)
                        InkSettingsStore.deleteSavedPreset(preset.id)
                    },
                )

                // ---- Duotone Color Theme (Styles + Themes + Live Custom Picker) ----
                DuotoneColorThemeSection(
                    state = state,
                    showCustomPicker = showCustomPicker,
                    onSelectStyle = { colorMode ->
                        haptics.play(Haptic.Select)
                        showCustomPicker = false
                        InkSettingsStore.update { it.copy(colorMode = colorMode) }
                    },
                    onSelectTheme = { preset ->
                        haptics.play(Haptic.Select)
                        showCustomPicker = false
                        InkSettingsStore.update {
                            it.copy(
                                colorMode = InkColorMode.THEME,
                                themeId = preset.id,
                            )
                        }
                    },
                    onTapCustom = {
                        haptics.play(Haptic.Select)
                        if (state.colorMode != InkColorMode.CUSTOM) {
                            InkSettingsStore.update { it.copy(colorMode = InkColorMode.CUSTOM) }
                            showCustomPicker = true
                        } else {
                            showCustomPicker = !showCustomPicker
                        }
                    },
                    onUpdateCustomColors = { primaryArgb, backgroundArgb ->
                        InkSettingsStore.update {
                            it.copy(
                                colorMode = InkColorMode.CUSTOM,
                                customPrimaryArgb = primaryArgb,
                                customBackgroundArgb = backgroundArgb,
                            )
                        }
                    },
                )

                // ---- Per-Surface Toggles ----
                SettingsGroup(
                    header = "Target Surfaces",
                    footer = "Control where INK shaders are applied across the player and browsing surfaces.",
                ) {
                    SettingsRow(
                        icon = SfIcons.Album,
                        title = "Album & Track Covers",
                        subtitle = "Now Playing artwork, cards & detail covers",
                        enabled = state.enabled,
                        trailing = {
                            IosSwitch(
                                checked = state.applyToCovers,
                                enabled = state.enabled,
                                onCheckedChange = { checked ->
                                    haptics.play(if (checked) Haptic.ToggleOn else Haptic.ToggleOff)
                                    InkSettingsStore.update { it.copy(applyToCovers = checked) }
                                },
                            )
                        },
                        onClick = {
                            val next = !state.applyToCovers
                            haptics.play(if (next) Haptic.ToggleOn else Haptic.ToggleOff)
                            InkSettingsStore.update { it.copy(applyToCovers = next) }
                        },
                    )
                    RowDivider()
                    SettingsRow(
                        icon = SfIcons.Artist,
                        title = "Artist Profiles",
                        subtitle = "Artist detail headers & hero avatars",
                        enabled = state.enabled,
                        trailing = {
                            IosSwitch(
                                checked = state.applyToArtistHeaders,
                                enabled = state.enabled,
                                onCheckedChange = { checked ->
                                    haptics.play(if (checked) Haptic.ToggleOn else Haptic.ToggleOff)
                                    InkSettingsStore.update { it.copy(applyToArtistHeaders = checked) }
                                },
                            )
                        },
                        onClick = {
                            val next = !state.applyToArtistHeaders
                            haptics.play(if (next) Haptic.ToggleOn else Haptic.ToggleOff)
                            InkSettingsStore.update { it.copy(applyToArtistHeaders = next) }
                        },
                    )
                    RowDivider()
                    SettingsRow(
                        icon = SfIcons.Fullscreen,
                        title = "Player Background",
                        subtitle = "Full-screen Now Playing ambient backdrop",
                        enabled = state.enabled,
                        trailing = {
                            IosSwitch(
                                checked = state.applyToPlayerBackground,
                                enabled = state.enabled,
                                onCheckedChange = { checked ->
                                    haptics.play(if (checked) Haptic.ToggleOn else Haptic.ToggleOff)
                                    InkSettingsStore.update { it.copy(applyToPlayerBackground = checked) }
                                },
                            )
                        },
                        onClick = {
                            val next = !state.applyToPlayerBackground
                            haptics.play(if (next) Haptic.ToggleOn else Haptic.ToggleOff)
                            InkSettingsStore.update { it.copy(applyToPlayerBackground = next) }
                        },
                    )
                }
            }

            // ---- Reset to Defaults ----
            SettingsGroup(
                footer = "Restores all INK shader modes, uniform sliders, reveal style, target surfaces, and duotone colors.",
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            haptics.play(Haptic.Select)
                            showResetConfirmation = true
                        }
                        .padding(horizontal = ROW_INSET, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = SfIcons.Revert,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Reset to defaults",
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }

            Spacer(
                Modifier
                    .height(24.dp)
                    .navigationBarsPadding(),
            )
        }

        // ---- Sticky Scroll-Linked Live Preview / PiP Overlay ----
        Layout(
            content = {
                LiveInkPreviewCard(
                    state = state,
                    currentArtworkUrl = currentArtworkUrl,
                    agslSupported = agslSupported,
                    replayToken = replayToken,
                    heroWidthPx = heroWidthPx,
                    heroHeightPx = heroHeightPx,
                    pipWidthPx = pipWidthPx,
                    collapseProgressProvider = { collapseProgress(scrollState.value.toFloat()) },
                    isCollapsed = isCollapsed,
                    onReplayReveal = {
                        haptics.play(Haptic.Select)
                        replayToken++
                    },
                    onTapPip = {
                        haptics.play(Haptic.Select)
                        coroutineScope.launch { scrollState.animateScrollTo(0) }
                    },
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val scroll = scrollState.value.toFloat()
            val t = collapseProgress(scroll)
            val curW = lerpFloat(heroWidthPx, pipWidthPx, t).roundToInt().coerceAtLeast(1)
            val curH = lerpFloat(heroHeightPx, pipHeightPx, t).roundToInt().coerceAtLeast(1)
            val curX = lerpFloat(
                horizontalInsetPx,
                maxWidthPx - horizontalInsetPx - pipWidthPx,
                t,
            ).roundToInt()
            val curY = if (scroll <= titleHeightPx) {
                (topInsetPx + titleHeightPx - scroll).roundToInt()
            } else {
                topInsetPx.roundToInt()
            }

            val placeable = measurables[0].measure(Constraints.fixed(curW, curH))
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.placeRelative(curX, curY)
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = GROUP_INSET)
                .padding(bottom = bottomInsetDp + 8.dp)
                .navigationBarsPadding(),
        ) { snackbarData ->
            Snackbar(snackbarData = snackbarData)
        }
    }

    if (showResetConfirmation) {
        AlertDialog(
            onDismissRequest = { showResetConfirmation = false },
            title = { Text("Reset INK Shader Studio?") },
            text = {
                Text("This will restore all shader modes, uniforms, reveal animations, target surfaces, and duotone colors to defaults.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val previousState = state
                        showResetConfirmation = false
                        showCustomPicker = false
                        InkSettingsStore.resetDefaults()
                        replayToken++
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            val result = snackbarHostState.showSnackbar(
                                message = "INK shader settings reset to defaults",
                                actionLabel = "Undo",
                                duration = SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed) {
                                InkSettingsStore.update { previousState }
                                showCustomPicker = previousState.colorMode == InkColorMode.CUSTOM
                            }
                        }
                    },
                ) {
                    Text(
                        text = "Reset",
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmation = false }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save INK Preset") },
            text = {
                OutlinedTextField(
                    value = newPresetName,
                    onValueChange = { newPresetName = it.take(32) },
                    singleLine = true,
                    label = { Text("Preset Name") },
                    placeholder = { Text("e.g. Cyber CRT 4x4") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val saved = InkSettingsStore.savePreset(newPresetName, state)
                        showSavePresetDialog = false
                        coroutineScope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                message = "Saved preset \"${saved.name}\"",
                                duration = SnackbarDuration.Short,
                            )
                        }
                    },
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSavePresetDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun DuotoneColorThemeSection(
    state: InkVisualState,
    showCustomPicker: Boolean,
    onSelectStyle: (InkColorMode) -> Unit,
    onSelectTheme: (InkDuotonePreset) -> Unit,
    onTapCustom: () -> Unit,
    onUpdateCustomColors: (primaryArgb: Int, backgroundArgb: Int) -> Unit,
) {
    val activeThemeId = remember(state.colorMode, state.themeId) {
        if (state.colorMode == InkColorMode.THEME) {
            InkDuotonePresets.theme(state.themeId).id
        } else {
            null
        }
    }

    SettingsGroup(
        header = "Duotone Color Theme",
        footer = "Choose a tonal style or a curated ink theme. Exactly one option is active across both rows.",
    ) {
        Column(
            modifier = Modifier.padding(top = 12.dp, bottom = 14.dp),
        ) {
            Text(
                text = "Styles",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ROW_INSET),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = ROW_INSET),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                DuotoneSwatchChip(
                    label = "Dynamic Art",
                    primaryColor = Color(0xFFF6D379),
                    backgroundColor = Color(0xFF1A243B),
                    accentColor = Color(0xFFC75B39),
                    isDynamic = true,
                    selected = state.colorMode == InkColorMode.DYNAMIC_PALETTE,
                    enabled = state.enabled,
                    onClick = { onSelectStyle(InkColorMode.DYNAMIC_PALETTE) },
                )
                DuotoneSwatchChip(
                    label = "AMOLED Ink",
                    primaryColor = Color(InkDuotonePresets.AmoledInk.primaryArgb),
                    backgroundColor = Color(InkDuotonePresets.AmoledInk.backgroundArgb),
                    selected = state.colorMode == InkColorMode.MONO_DARK,
                    enabled = state.enabled,
                    onClick = { onSelectStyle(InkColorMode.MONO_DARK) },
                )
                DuotoneSwatchChip(
                    label = "Daylight",
                    primaryColor = Color(InkDuotonePresets.Daylight.primaryArgb),
                    backgroundColor = Color(InkDuotonePresets.Daylight.backgroundArgb),
                    selected = state.colorMode == InkColorMode.MONO_DAYLIGHT,
                    enabled = state.enabled,
                    onClick = { onSelectStyle(InkColorMode.MONO_DAYLIGHT) },
                )
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = ROW_INSET),
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outline,
            )
            Spacer(Modifier.height(12.dp))

            Text(
                text = "Themes",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = ROW_INSET),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = ROW_INSET),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InkDuotonePresets.Themes.forEach { preset ->
                    DuotoneSwatchChip(
                        label = preset.name,
                        primaryColor = Color(preset.primaryArgb),
                        backgroundColor = Color(preset.backgroundArgb),
                        selected = activeThemeId == preset.id,
                        enabled = state.enabled,
                        onClick = { onSelectTheme(preset) },
                    )
                }
                DuotoneSwatchChip(
                    label = "Custom",
                    primaryColor = Color(state.customPrimaryArgb),
                    backgroundColor = Color(state.customBackgroundArgb),
                    isCustom = true,
                    selected = state.colorMode == InkColorMode.CUSTOM,
                    enabled = state.enabled,
                    onClick = onTapCustom,
                )
            }
        }

        AnimatedVisibility(
            visible = showCustomPicker && state.colorMode == InkColorMode.CUSTOM,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Column {
                RowDivider()
                CustomDuotoneColorPicker(
                    primaryArgb = state.customPrimaryArgb,
                    backgroundArgb = state.customBackgroundArgb,
                    enabled = state.enabled,
                    onColorsChange = onUpdateCustomColors,
                )
            }
        }
    }
}

@Composable
private fun DuotoneSwatchChip(
    label: String,
    primaryColor: Color,
    backgroundColor: Color,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    accentColor: Color? = null,
    isDynamic: Boolean = false,
    isCustom: Boolean = false,
) {
    val cardShape = adaptiveShape(14.dp)
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    }

    Column(
        modifier = Modifier
            .width(102.dp)
            .clip(cardShape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                } else {
                    MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
                },
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = borderColor,
                shape = cardShape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(8.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        val previewShape = adaptiveShape(9.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(previewShape)
                .background(
                    if (isDynamic && accentColor != null) {
                        Brush.linearGradient(listOf(backgroundColor, accentColor, primaryColor))
                    } else {
                        Brush.linearGradient(listOf(backgroundColor, backgroundColor))
                    },
                )
                .border(0.5.dp, Color.White.copy(alpha = 0.16f), previewShape),
        ) {
            if (isDynamic) {
                Icon(
                    imageVector = SfIcons.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(18.dp),
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cellPx = 3.dp.toPx().coerceAtLeast(2f)
                    val gridCols = (size.width / cellPx).toInt().coerceAtLeast(1)
                    val gridRows = (size.height / cellPx).toInt().coerceAtLeast(1)
                    for (r in 0 until gridRows) {
                        for (c in 0 until gridCols) {
                            val tone = (c.toFloat() / gridCols.toFloat()) * 0.78f + 0.12f
                            if (tone > InkAgslShaders.bayerThreshold(c, r, 4)) {
                                drawRect(
                                    color = primaryColor.copy(alpha = 0.28f),
                                    topLeft = Offset(c * cellPx, r * cellPx),
                                    size = Size(cellPx, cellPx),
                                )
                            }
                        }
                    }
                    val cols = 5
                    val rows = 3
                    val dx = size.width / (cols + 1)
                    val dy = size.height / (rows + 1)
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            val t = (c + r) / (cols + rows - 2f)
                            val dotRadius = (1.5f + t * 3.4f).dp.toPx()
                            drawCircle(
                                color = primaryColor,
                                radius = dotRadius,
                                center = Offset(dx * (c + 1), dy * (r + 1)),
                            )
                        }
                    }
                }
            }

            if (isCustom && !selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(4.dp)
                        .size(16.dp)
                        .clip(adaptiveCircleShape())
                        .background(Color.Black.copy(alpha = 0.58f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SfIcons.Pencil,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(10.dp),
                    )
                }
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .size(18.dp)
                        .clip(adaptiveCircleShape())
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = SfIcons.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(11.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (!isDynamic) {
                val swatchShape = adaptiveCircleShape()
                // Dual-color swatch indicator showing both ink (primary) and paper (background)
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(swatchShape)
                        .background(backgroundColor)
                        .border(0.75.dp, Color.White.copy(alpha = 0.25f), swatchShape),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(7.dp)
                            .clip(swatchShape)
                            .background(primaryColor),
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CustomDuotoneColorPicker(
    primaryArgb: Int,
    backgroundArgb: Int,
    enabled: Boolean,
    onColorsChange: (primaryArgb: Int, backgroundArgb: Int) -> Unit,
) {
    var target by remember { mutableStateOf(CustomColorTarget.INK) }
    val activeArgb = if (target == CustomColorTarget.INK) primaryArgb else backgroundArgb

    val initialHsv = remember(activeArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(activeArgb, it) }
    }
    var hue by remember(target) { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember(target) { mutableFloatStateOf(initialHsv[1]) }
    var value by remember(target) { mutableFloatStateOf(initialHsv[2]) }

    // Sync HSV sliders whenever the target or external ARGB changes (e.g. Swap or Hex edit)
    LaunchedEffect(activeArgb, target) {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(activeArgb, hsv)
        if (hsv[1] > 0.001f && hsv[2] > 0.001f) {
            hue = hsv[0]
        }
        sat = hsv[1]
        value = hsv[2]
    }

    var hexText by remember(target) { mutableStateOf(formatRgbHex(activeArgb)) }
    LaunchedEffect(activeArgb, target) {
        val formatted = formatRgbHex(activeArgb)
        if (!hexText.equals(formatted, ignoreCase = true)) {
            hexText = formatted
        }
    }

    val focusManager = LocalFocusManager.current

    fun emitHsv(newHue: Float, newSat: Float, newValue: Float) {
        val clampedHue = newHue.coerceIn(0f, 360f)
        val clampedSat = newSat.coerceIn(0f, 1f)
        val clampedVal = newValue.coerceIn(0f, 1f)
        hue = clampedHue
        sat = clampedSat
        value = clampedVal
        val nextArgb = AndroidColor.HSVToColor(floatArrayOf(clampedHue, clampedSat, clampedVal))
        if (target == CustomColorTarget.INK) {
            onColorsChange(nextArgb, backgroundArgb)
        } else {
            onColorsChange(primaryArgb, nextArgb)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = ROW_INSET, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CustomTargetPill(
                label = "Ink",
                color = Color(primaryArgb),
                hex = "#${formatRgbHex(primaryArgb)}",
                selected = target == CustomColorTarget.INK,
                enabled = enabled,
                onClick = { target = CustomColorTarget.INK },
                modifier = Modifier.weight(1f),
            )
            CustomTargetPill(
                label = "Paper",
                color = Color(backgroundArgb),
                hex = "#${formatRgbHex(backgroundArgb)}",
                selected = target == CustomColorTarget.PAPER,
                enabled = enabled,
                onClick = { target = CustomColorTarget.PAPER },
                modifier = Modifier.weight(1f),
            )
            val swapShape = adaptiveShape(10.dp)
            Box(
                modifier = Modifier
                    .clip(swapShape)
                    .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f))
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        shape = swapShape,
                    )
                    .clickable(enabled = enabled) {
                        onColorsChange(backgroundArgb, primaryArgb)
                    }
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = SfIcons.Reorder,
                    contentDescription = "Swap ink and paper colors",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        // 2D Saturation × Value Pad
        val padShape = adaptiveShape(12.dp)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(148.dp)
                .clip(padShape)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), padShape)
                .pointerInput(enabled, target) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        val h = size.height.toFloat().coerceAtLeast(1f)
                        emitHsv(
                            hue,
                            (down.position.x / w).coerceIn(0f, 1f),
                            1f - (down.position.y / h).coerceIn(0f, 1f),
                        )
                        drag(down.id) { change ->
                            change.consume()
                            emitHsv(
                                hue,
                                (change.position.x / w).coerceIn(0f, 1f),
                                1f - (change.position.y / h).coerceIn(0f, 1f),
                            )
                        }
                    }
                },
        ) {
            val pureHue = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f)
            drawRect(brush = Brush.horizontalGradient(listOf(Color.White, pureHue)))
            drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))

            val cx = sat.coerceIn(0f, 1f) * size.width
            val cy = (1f - value.coerceIn(0f, 1f)) * size.height
            drawCircle(
                color = Color.Black.copy(alpha = 0.55f),
                radius = 9.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 2.5.dp.toPx()),
            )
            drawCircle(
                color = Color.White,
                radius = 7.5.dp.toPx(),
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx()),
            )
        }

        // Hue Spectrum Bar
        val hueShape = adaptivePillShape()
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(hueShape)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f), hueShape)
                .pointerInput(enabled, target) {
                    if (!enabled) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        val w = size.width.toFloat().coerceAtLeast(1f)
                        emitHsv(
                            ((down.position.x / w).coerceIn(0f, 1f) * 360f).coerceAtMost(359.9f),
                            sat,
                            value,
                        )
                        drag(down.id) { change ->
                            change.consume()
                            emitHsv(
                                ((change.position.x / w).coerceIn(0f, 1f) * 360f).coerceAtMost(359.9f),
                                sat,
                                value,
                            )
                        }
                    }
                },
        ) {
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color(0xFFFF0000),
                        Color(0xFFFFFF00),
                        Color(0xFF00FF00),
                        Color(0xFF00FFFF),
                        Color(0xFF0000FF),
                        Color(0xFFFF00FF),
                        Color(0xFFFF0000),
                    ),
                ),
            )
            val thumbX = (hue.coerceIn(0f, 360f) / 360f) * size.width
            val thumbY = size.height / 2f
            val thumbR = size.height * 0.44f
            drawCircle(
                color = Color.hsv(hue.coerceIn(0f, 360f), 1f, 1f),
                radius = thumbR,
                center = Offset(thumbX, thumbY),
            )
            drawCircle(
                color = Color.White,
                radius = thumbR,
                center = Offset(thumbX, thumbY),
                style = Stroke(width = 2.2.dp.toPx()),
            )
        }

        // Hex input + Live Ink-on-Paper preview pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = hexText,
                onValueChange = { raw ->
                    val filtered = raw
                        .uppercase(Locale.ROOT)
                        .filter { it in '0'..'9' || it in 'A'..'F' }
                        .take(6)
                    hexText = filtered
                    if (filtered.length == 6) {
                        val parsed = filtered.toIntOrNull(16)
                        if (parsed != null) {
                            val nextArgb = (0xFF000000.toInt() or parsed)
                            if (target == CustomColorTarget.INK) {
                                onColorsChange(nextArgb, backgroundArgb)
                            } else {
                                onColorsChange(primaryArgb, nextArgb)
                            }
                        }
                    }
                },
                enabled = enabled,
                singleLine = true,
                label = { Text(if (target == CustomColorTarget.INK) "Ink Hex" else "Paper Hex") },
                prefix = {
                    Text(
                        text = "#",
                        fontFamily = FontFamily.Monospace,
                    )
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = { focusManager.clearFocus() },
                ),
                modifier = Modifier.weight(1f),
            )

            val previewPillShape = adaptiveShape(10.dp)
            Box(
                modifier = Modifier
                    .height(48.dp)
                    .clip(previewPillShape)
                    .background(Color(backgroundArgb))
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), previewPillShape)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Aa · Ink",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(primaryArgb),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun CustomTargetPill(
    label: String,
    color: Color,
    hex: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = adaptiveShape(10.dp)
    Row(
        modifier = modifier
            .clip(shape)
            .background(
                if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
                },
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                },
                shape = shape,
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val dotShape = adaptiveCircleShape()
        Box(
            modifier = Modifier
                .size(20.dp)
                .clip(dotShape)
                .background(color)
                .border(1.dp, Color.White.copy(alpha = 0.3f), dotShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
            )
            Text(
                text = hex,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LiveInkPreviewCard(
    state: InkVisualState,
    currentArtworkUrl: String?,
    agslSupported: Boolean,
    replayToken: Int,
    heroWidthPx: Float,
    heroHeightPx: Float,
    pipWidthPx: Float,
    collapseProgressProvider: () -> Float,
    isCollapsed: Boolean,
    onReplayReveal: () -> Unit,
    onTapPip: () -> Unit,
) {
    val density = LocalDensity.current
    val shapeStyle = LocalUiShapeStyle.current
    val cardCornerPx = with(density) { 20.dp.toPx() }
    val pipCornerPx = with(density) { 14.dp.toPx() }
    val pipShadowPx = with(density) { 16.dp.toPx() }
    val heroBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    val pipBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    val borderStrokePx = with(density) { 1.25.dp.toPx() }
    val canReplay = state.enabled && state.revealStyle != InkRevealStyle.NONE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .highRefreshSurface(active = true)
            .graphicsLayer {
                val t = collapseProgressProvider()
                val corner = lerpFloat(cardCornerPx, pipCornerPx, t)
                shape = uiShape(shapeStyle, with(density) { corner.toDp() })
                clip = true
                shadowElevation = lerpFloat(0f, pipShadowPx, t)
            }
            .background(Color(0xFF0A0A0D))
            .drawWithContent {
                drawContent()
                val t = collapseProgressProvider()
                val corner = lerpFloat(cardCornerPx, pipCornerPx, t)
                val borderColor = if (t > 0.35f) pipBorderColor else heroBorderColor
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = borderStrokePx),
                )
            }
            .clickable(enabled = isCollapsed, onClick = onTapPip),
    ) {
        // Keep the filtered surface measured at constant hero dimensions and scale it
        // smoothly via graphicsLayer so scrolling never triggers RenderEffect reallocation.
        Layout(
            content = {
                LiveInkFilteredSurface(
                    state = state,
                    currentArtworkUrl = currentArtworkUrl,
                    replayToken = replayToken,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            transformOrigin = TransformOrigin(0f, 0f)
                            val t = collapseProgressProvider()
                            val scale = lerpFloat(1f, pipWidthPx / heroWidthPx, t)
                            scaleX = scale
                            scaleY = scale
                        },
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, constraints ->
            val placeable = measurables[0].measure(
                Constraints.fixed(
                    heroWidthPx.roundToInt().coerceAtLeast(1),
                    heroHeightPx.roundToInt().coerceAtLeast(1),
                ),
            )
            layout(constraints.maxWidth, constraints.maxHeight) {
                placeable.place(0, 0)
            }
        }

        // Top capability badge (fades out cleanly when collapsing to PiP)
        val badgeShape = adaptivePillShape()
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
                .graphicsLayer {
                    alpha = (1f - collapseProgressProvider() * 2.4f).coerceIn(0f, 1f)
                }
                .clip(badgeShape)
                .background(Color.Black.copy(alpha = 0.64f))
                .border(0.5.dp, Color.White.copy(alpha = 0.16f), badgeShape)
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(adaptiveCircleShape())
                    .background(if (agslSupported) Color(0xFF34D399) else Color(0xFFFBBF24)),
            )
            Text(
                text = if (agslSupported) {
                    "AGSL GPU · API ${Build.VERSION.SDK_INT}"
                } else {
                    "Software Fallback (API < 33)"
                },
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
            )
        }

        // Bottom live status + Replay Reveal action bar (fades out in PiP mode)
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = (1f - collapseProgressProvider() * 2.4f).coerceIn(0f, 1f)
                }
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f)),
                    ),
                )
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (currentArtworkUrl.isNullOrBlank()) "Reference Calibration Art" else "Now Playing Artwork",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state.activeModeDescription(),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(10.dp))

            Row(
                modifier = Modifier
                    .clip(adaptivePillShape())
                    .background(
                        if (canReplay) {
                            Color.White.copy(alpha = 0.92f)
                        } else {
                            Color.White.copy(alpha = 0.22f)
                        },
                    )
                    .clickable(enabled = canReplay && !isCollapsed, onClick = onReplayReveal)
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = SfIcons.Cached,
                    contentDescription = "Replay Reveal",
                    tint = if (canReplay) Color(0xFF0A0A0D) else Color.White.copy(alpha = 0.65f),
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = "Replay Reveal",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (canReplay) Color(0xFF0A0A0D) else Color.White.copy(alpha = 0.65f),
                    maxLines = 1,
                )
            }
        }

        // Compact PiP return-to-top pill (fades in once collapsed)
        val pipPillShape = adaptivePillShape()
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(6.dp)
                .graphicsLayer {
                    alpha = ((collapseProgressProvider() - 0.5f) * 2f).coerceIn(0f, 1f)
                }
                .clip(pipPillShape)
                .background(Color.Black.copy(alpha = 0.68f))
                .border(0.5.dp, Color.White.copy(alpha = 0.2f), pipPillShape)
                .padding(horizontal = 7.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                imageVector = SfIcons.ArrowBack,
                contentDescription = "Scroll to top",
                tint = Color.White,
                modifier = Modifier
                    .size(10.dp)
                    .rotate(90f),
            )
            Text(
                text = "Top",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun LiveInkFilteredSurface(
    state: InkVisualState,
    currentArtworkUrl: String?,
    replayToken: Int,
    modifier: Modifier = Modifier,
) {
    val previewProgress = remember { Animatable(1f) }
    var artworkFailed by remember(currentArtworkUrl) { mutableStateOf(false) }

    LaunchedEffect(replayToken, state.revealStyle) {
        if (replayToken == 0 || state.revealStyle == InkRevealStyle.NONE) {
            previewProgress.snapTo(1f)
            return@LaunchedEffect
        }
        val durationMs = state.revealDurationMs.coerceIn(MIN_REVEAL_DURATION_MS, MAX_REVEAL_DURATION_MS)
        previewProgress.snapTo(0f)
        previewProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = durationMs,
                easing = FastOutSlowInEasing,
            ),
        )
    }

    Box(
        modifier = modifier
            .highRefreshSurface(active = true)
            .inkSurface(
                surface = InkSurface.COVER,
                stateOverride = state,
                revealProgressOverride = previewProgress.value,
            ),
    ) {
        ReferenceStudioArtwork(modifier = Modifier.fillMaxSize())
        if (!currentArtworkUrl.isNullOrBlank() && !artworkFailed) {
            AsyncImage(
                model = currentArtworkUrl,
                contentDescription = "Live INK shader preview artwork",
                contentScale = ContentScale.Crop,
                onError = { artworkFailed = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * High-contrast multi-tone geometric calibration canvas shown when no track
 * artwork is active (or while network artwork loads). Designed with smooth
 * luminance ramps, crisp diagonal bars, and concentric rings so Bayer
 * dithering, halftone dots, threshold, and whirlpool reveals are immediately
 * legible.
 */
@Composable
private fun ReferenceStudioArtwork(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w * 0.56f, h * 0.46f)
        val radius = minOf(w, h) * 0.46f

        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF0E1018),
                    Color(0xFF283558),
                    Color(0xFFC75B39),
                    Color(0xFFF6D379),
                ),
                start = Offset(0f, h),
                end = Offset(w, 0f),
            ),
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFFFF),
                    Color(0xFFFFB86C),
                    Color(0xFFE04F5F),
                    Color(0x0011131C),
                ),
                center = center,
                radius = radius * 1.15f,
            ),
            radius = radius * 1.15f,
            center = center,
        )

        val ringStrokes = listOf(0.88f to 3f, 0.62f to 2.5f, 0.36f to 2f)
        for ((factor, strokeDp) in ringStrokes) {
            drawCircle(
                color = Color(0xFF090A0F).copy(alpha = 0.72f),
                radius = radius * factor,
                center = center,
                style = Stroke(width = strokeDp.dp.toPx()),
            )
        }

        val ridge = Path().apply {
            moveTo(0f, h * 0.92f)
            lineTo(w * 0.28f, h * 0.30f)
            lineTo(w * 0.58f, h * 0.96f)
            close()
        }
        drawPath(
            path = ridge,
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFF1E2230), Color(0xFF07080C)),
                startY = h * 0.30f,
                endY = h,
            ),
        )

        val steps = 6
        val stripW = w * 0.24f
        val stepW = stripW / steps
        val stripH = h * 0.08f
        val stripLeft = w - stripW - w * 0.05f
        val stripTop = h * 0.09f
        for (i in 0 until steps) {
            val luma = i / (steps - 1).toFloat()
            drawRect(
                color = Color(luma, luma, luma, 1f),
                topLeft = Offset(stripLeft + i * stepW, stripTop),
                size = Size(stepW, stripH),
            )
        }
    }
}

@Composable
private fun PatternSelectorRow(
    icon: ImageVector,
    title: String,
    value: String,
    options: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    Column(
        modifier = Modifier.padding(
            start = ROW_INSET,
            end = ROW_INSET,
            top = 12.dp,
            bottom = 14.dp,
        ),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
            Spacer(Modifier.width(ICON_GAP))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        SegmentedControl(
            options = options,
            selectedIndex = selectedIndex,
            onSelect = onSelect,
            enabled = enabled,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InkUniformSliderRow(
    icon: ImageVector,
    title: String,
    value: String,
    sliderValue: Float,
    onSliderValue: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    subtitle: String? = null,
) {
    val colors = SliderDefaults.colors(
        thumbColor = MaterialTheme.colorScheme.primary,
        activeTrackColor = MaterialTheme.colorScheme.primary,
        inactiveTrackColor = MaterialTheme.colorScheme.outline,
        disabledThumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        disabledActiveTrackColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
        disabledInactiveTrackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
    )
    Column(
        modifier = Modifier
            .alpha(if (enabled) 1f else 0.5f)
            .padding(start = ROW_INSET, end = ROW_INSET, top = 12.dp, bottom = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(ICON_SIZE),
            )
            Spacer(Modifier.width(ICON_GAP))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
        }
        Slider(
            value = sliderValue.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onSliderValue,
            valueRange = valueRange,
            enabled = enabled,
            colors = colors,
            track = { sliderState ->
                SliderDefaults.Track(
                    sliderState = sliderState,
                    colors = colors,
                    enabled = enabled,
                    drawStopIndicator = null,
                    drawTick = { _, _ -> },
                )
            },
            modifier = Modifier.padding(start = ICON_SIZE + ICON_GAP),
        )
    }
}

private fun formatRgbHex(argb: Int): String =
    String.format(Locale.US, "%06X", argb and 0x00FFFFFF)

private fun lerpFloat(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

private fun InkVisualState.activeModeDescription(): String {
    if (!enabled || mode == InkShaderMode.BYPASS) return "Bypass · Raw Artwork"
    val pct = (intensity * 100f).roundToInt()
    val modePart = when (mode) {
        InkShaderMode.BYPASS -> "Bypass · Raw Artwork"
        InkShaderMode.BAYER_DITHER -> "Bayer ${bayerSize.dimension}×${bayerSize.dimension} · $pct%"
        InkShaderMode.HALFTONE_DOT -> {
            val shapeName = if (dotShape == HalftoneDotShape.CIRCLE) "Circle" else "Diamond"
            "Halftone $shapeName · $pct%"
        }
        InkShaderMode.HYBRID -> "Hybrid ${bayerSize.dimension}×${bayerSize.dimension} · $pct%"
        InkShaderMode.SCANLINE_CRT -> "CRT Scanline ${bayerSize.dimension}×${bayerSize.dimension} · $pct%"
        InkShaderMode.BLUE_NOISE_GRAIN -> "Blue Noise · $pct%"
        InkShaderMode.Y2K_CHROME -> "Y2K Chrome ${bayerSize.dimension}×${bayerSize.dimension} · $pct%"
    }
    return "$modePart · ${styleLabel()}"
}

@Composable
private fun StippleDitherChipRow(
    labels: List<String>,
    selectedIndex: Int,
    enabled: Boolean,
    onSelect: (Int) -> Unit,
) {
    val chipShape = adaptivePillShape()
    val duotone = LocalDuotoneTheme.current
    val primary = if (duotone.isCustomTheme) duotone.primary else MaterialTheme.colorScheme.primary
    val onPrimary = if (duotone.isCustomTheme) duotone.background else MaterialTheme.colorScheme.onPrimary
    val surfaceBg = if (duotone.isCustomTheme) duotone.background else MaterialTheme.colorScheme.background
    val outline = MaterialTheme.colorScheme.outline
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = ROW_INSET, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            Box {
                if (selected) {
                    Canvas(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer {
                                val shadowOffset = 2.5.dp.toPx()
                                translationX = shadowOffset
                                translationY = shadowOffset
                            }
                            .clip(chipShape),
                    ) {
                        drawDitherFill(
                            inkColor = primary,
                            paperColor = surfaceBg,
                            tone = 0.5f,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(if (selected) primary else surfaceBg)
                        .border(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) primary else outline.copy(alpha = 0.55f),
                            shape = chipShape,
                        )
                        .clickable(enabled = enabled) { onSelect(idx) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) onPrimary else MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedInkPresetsSection(
    savedPresets: List<InkSavedPreset>,
    enabled: Boolean,
    onSaveCurrent: () -> Unit,
    onApplyPreset: (InkSavedPreset) -> Unit,
    onDeletePreset: (InkSavedPreset) -> Unit,
) {
    val chipShape = adaptiveShape(12.dp)
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline

    SettingsGroup(
        header = "Saved Presets",
        footer = "Save your favorite shader mode, palette, and uniform combinations for one-tap recall.",
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = ROW_INSET, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .clip(chipShape)
                    .background(primary.copy(alpha = 0.14f))
                    .border(1.5.dp, primary, chipShape)
                    .clickable(enabled = enabled, onClick = onSaveCurrent)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "+ Save Current",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = primary,
                    maxLines = 1,
                )
            }

            savedPresets.forEach { preset ->
                Row(
                    modifier = Modifier
                        .clip(chipShape)
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.65f))
                        .border(1.dp, outline.copy(alpha = 0.55f), chipShape)
                        .clickable(enabled = enabled) { onApplyPreset(preset) }
                        .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Column {
                        Text(
                            text = preset.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                        )
                        Text(
                            text = preset.state.activeModeDescription(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(adaptiveCircleShape())
                            .background(outline.copy(alpha = 0.25f))
                            .clickable(enabled = enabled) { onDeletePreset(preset) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "×",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                }
            }
        }
    }
}
