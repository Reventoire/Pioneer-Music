package com.music.bitchord.pioneer.graphics

import androidx.compose.runtime.Immutable

/**
 * Geometric cell shape used by [InkShaderMode.HALFTONE_DOT] and [InkShaderMode.HYBRID].
 */
@Immutable
enum class HalftoneDotShape {
    CIRCLE,
    DIAMOND;

    /** Numeric shape identifier passed to the AGSL `uDotShape` uniform. */
    val shaderShapeId: Float
        get() = when (this) {
            CIRCLE -> 0f
            DIAMOND -> 1f
        }
}

/**
 * Built-in GPU cover reveal transitions driven by the AGSL `uProgress` uniform (`0f..1f`).
 */
@Immutable
enum class InkRevealStyle {
    NONE,
    TOP_LEFT_FILL,
    WHIRLPOOL,
    CRT_RASTER,
    RADIAL_DISSOLVE,
}

/**
 * Duotone color resolution strategy applied by the INK shader pipeline.
 */
@Immutable
enum class InkColorMode {
    DYNAMIC_PALETTE,
    MONO_DARK,
    MONO_DAYLIGHT,
    THEME,
    CUSTOM,
}

/**
 * Target UI surfaces that can independently opt in or out of INK AGSL styling.
 */
@Immutable
enum class InkSurface {
    COVER,
    ARTIST_HEADER,
    PLAYER_BACKGROUND,
}

/**
 * Named duotone color pair selectable in the INK Shader Studio.
 */
@Immutable
data class InkDuotonePreset(
    val id: String,
    val name: String,
    val primaryArgb: Int,
    val backgroundArgb: Int,
)

/**
 * Curated duotone ink palettes optimized for AMOLED contrast and daylight legibility.
 */
object InkDuotonePresets {
    val AmoledInk = InkDuotonePreset(
        id = "amoled_ink",
        name = "AMOLED Ink",
        primaryArgb = 0xFFF2F2EE.toInt(),
        backgroundArgb = 0xFF0A0A0D.toInt(),
    )
    val Daylight = InkDuotonePreset(
        id = "daylight",
        name = "Daylight",
        primaryArgb = 0xFF141418.toInt(),
        backgroundArgb = 0xFFF4F1EA.toInt(),
    )

    val Themes: List<InkDuotonePreset> = listOf(
        InkDuotonePreset(
            id = "phosphor",
            name = "Phosphor",
            primaryArgb = 0xFF5CF28B.toInt(),
            backgroundArgb = 0xFF05140B.toInt(),
        ),
        InkDuotonePreset(
            id = "amber",
            name = "Amber",
            primaryArgb = 0xFFFFB648.toInt(),
            backgroundArgb = 0xFF180E05.toInt(),
        ),
        InkDuotonePreset(
            id = "cobalt",
            name = "Cobalt",
            primaryArgb = 0xFF5E9EFF.toInt(),
            backgroundArgb = 0xFF070F24.toInt(),
        ),
        InkDuotonePreset(
            id = "vermilion",
            name = "Vermilion",
            primaryArgb = 0xFFFF5A4E.toInt(),
            backgroundArgb = 0xFF1A0908.toInt(),
        ),
        InkDuotonePreset(
            id = "cyber_cyan",
            name = "Cyber Cyan",
            primaryArgb = 0xFF00F5FF.toInt(),
            backgroundArgb = 0xFF04141A.toInt(),
        ),
        InkDuotonePreset(
            id = "acid_lime",
            name = "Acid Lime",
            primaryArgb = 0xFFC6FF00.toInt(),
            backgroundArgb = 0xFF0D1604.toInt(),
        ),
        InkDuotonePreset(
            id = "hyper_magenta",
            name = "Hyper Magenta",
            primaryArgb = 0xFFFF2EE6.toInt(),
            backgroundArgb = 0xFF190418.toInt(),
        ),
        InkDuotonePreset(
            id = "gameboy_olive",
            name = "GameBoy Olive",
            primaryArgb = 0xFF9BBC0F.toInt(),
            backgroundArgb = 0xFF0F380F.toInt(),
        ),
        InkDuotonePreset(
            id = "crt_lavender",
            name = "CRT Lavender",
            primaryArgb = 0xFFC9A7FF.toInt(),
            backgroundArgb = 0xFF120B1E.toInt(),
        ),
        InkDuotonePreset(
            id = "solaris_orange",
            name = "Solaris Orange",
            primaryArgb = 0xFFFF6E27.toInt(),
            backgroundArgb = 0xFF1B0A03.toInt(),
        ),
        InkDuotonePreset(
            id = "ice_blueprint",
            name = "Ice Blueprint",
            primaryArgb = 0xFF9CE3FF.toInt(),
            backgroundArgb = 0xFF06162A.toInt(),
        ),
        InkDuotonePreset(
            id = "infrared",
            name = "Infrared",
            primaryArgb = 0xFFFF1E56.toInt(),
            backgroundArgb = 0xFF140309.toInt(),
        ),
    )

    val All: List<InkDuotonePreset> = listOf(AmoledInk, Daylight) + Themes

    /**
     * Resolves a curated theme preset by [id] (case-insensitive, supporting legacy Phase 2.0 IDs),
     * falling back to the default Phosphor theme if unrecognized.
     */
    fun theme(id: String): InkDuotonePreset {
        val normalized = when (val lower = id.trim().lowercase()) {
            "phosphor_green" -> "phosphor"
            "amber_print" -> "amber"
            "cobalt_risograph" -> "cobalt"
            "vermilion_press" -> "vermilion"
            else -> lower
        }
        return Themes.firstOrNull { it.id == normalized } ?: Themes.first()
    }
}

/**
 * Full user-customizable state for the Phase 2 INK AGSL Shader Suite.
 */
@Immutable
data class InkVisualState(
    val enabled: Boolean = true,
    val mode: InkShaderMode = InkShaderMode.BAYER_DITHER,
    val bayerSize: BayerMatrixSize = BayerMatrixSize.MATRIX_4X4,
    val dotShape: HalftoneDotShape = HalftoneDotShape.CIRCLE,
    val dotScale: Float = DEFAULT_DOT_SCALE,
    val contrast: Float = DEFAULT_CONTRAST,
    val threshold: Float = DEFAULT_THRESHOLD,
    val intensity: Float = DEFAULT_INTENSITY,
    val colorMode: InkColorMode = InkColorMode.DYNAMIC_PALETTE,
    val themeId: String = DEFAULT_THEME_ID,
    val customPrimaryArgb: Int = DEFAULT_PRIMARY_ARGB,
    val customBackgroundArgb: Int = DEFAULT_BACKGROUND_ARGB,
    val revealStyle: InkRevealStyle = InkRevealStyle.TOP_LEFT_FILL,
    val revealDurationMs: Int = DEFAULT_REVEAL_DURATION_MS,
    val applyToCovers: Boolean = true,
    val applyToArtistHeaders: Boolean = true,
    val applyToPlayerBackground: Boolean = true,
    val audioReactive: Boolean = false,
) {
    /**
     * Returns `true` when the INK shader pass should run on [surface].
     */
    fun isEnabledFor(surface: InkSurface): Boolean {
        if (!enabled || mode == InkShaderMode.BYPASS || !intensity.isFinite() || intensity <= 0f) {
            return false
        }
        return when (surface) {
            InkSurface.COVER -> applyToCovers
            InkSurface.ARTIST_HEADER -> applyToArtistHeaders
            InkSurface.PLAYER_BACKGROUND -> applyToPlayerBackground
        }
    }

    /**
     * Projects this visual state onto the Phase 1 [InkUniformConfig] contract,
     * clamping every float uniform to safe AGSL ranges.
     */
    fun toUniformConfig(): InkUniformConfig = InkUniformConfig(
        mode = if (enabled) mode else InkShaderMode.BYPASS,
        bayerSize = bayerSize,
        dotScale = dotScale,
        contrast = contrast,
        threshold = threshold,
        intensity = if (enabled) intensity else 0f,
    ).clamped()

    /**
     * Resolves the `(primaryArgb, backgroundArgb)` duotone color pair for the active [colorMode],
     * falling back to [InkDuotonePresets.AmoledInk] when dynamic palette colors are unavailable.
     */
    fun resolveDuotoneColors(
        dynamicPrimaryArgb: Int?,
        dynamicBackgroundArgb: Int?,
    ): Pair<Int, Int> = when (colorMode) {
        InkColorMode.DYNAMIC_PALETTE -> {
            val primary = dynamicPrimaryArgb ?: InkDuotonePresets.AmoledInk.primaryArgb
            val background = dynamicBackgroundArgb ?: InkDuotonePresets.AmoledInk.backgroundArgb
            primary to background
        }
        InkColorMode.MONO_DARK -> {
            InkDuotonePresets.AmoledInk.primaryArgb to InkDuotonePresets.AmoledInk.backgroundArgb
        }
        InkColorMode.MONO_DAYLIGHT -> {
            InkDuotonePresets.Daylight.primaryArgb to InkDuotonePresets.Daylight.backgroundArgb
        }
        InkColorMode.THEME -> {
            val preset = InkDuotonePresets.theme(themeId)
            preset.primaryArgb to preset.backgroundArgb
        }
        InkColorMode.CUSTOM -> {
            customPrimaryArgb to customBackgroundArgb
        }
    }

    /**
     * Returns a copy with all numeric uniforms, theme IDs, and animation durations clamped to
     * safe finite ranges.
     */
    fun clamped(): InkVisualState = copy(
        dotScale = sanitizeFloat(
            dotScale,
            DEFAULT_DOT_SCALE,
            InkUniformConfig.MIN_DOT_SCALE,
            InkUniformConfig.MAX_DOT_SCALE,
        ),
        contrast = sanitizeFloat(
            contrast,
            DEFAULT_CONTRAST,
            InkUniformConfig.MIN_CONTRAST,
            InkUniformConfig.MAX_CONTRAST,
        ),
        threshold = sanitizeFloat(
            threshold,
            DEFAULT_THRESHOLD,
            InkUniformConfig.MIN_THRESHOLD,
            InkUniformConfig.MAX_THRESHOLD,
        ),
        intensity = sanitizeFloat(
            intensity,
            DEFAULT_INTENSITY,
            InkUniformConfig.MIN_INTENSITY,
            InkUniformConfig.MAX_INTENSITY,
        ),
        themeId = InkDuotonePresets.theme(themeId).id,
        revealDurationMs = revealDurationMs.coerceIn(MIN_REVEAL_DURATION_MS, MAX_REVEAL_DURATION_MS),
    )

    companion object {
        const val DEFAULT_DOT_SCALE = 4.0f
        const val DEFAULT_CONTRAST = 1.15f
        const val DEFAULT_THRESHOLD = 0.5f
        const val DEFAULT_INTENSITY = 0.85f
        const val DEFAULT_THEME_ID = "phosphor"
        const val DEFAULT_PRIMARY_ARGB = 0xFFF2F2EE.toInt()
        const val DEFAULT_BACKGROUND_ARGB = 0xFF0A0A0D.toInt()

        const val MIN_REVEAL_DURATION_MS = 200
        const val MAX_REVEAL_DURATION_MS = 1200
        const val DEFAULT_REVEAL_DURATION_MS = 520

        private fun sanitizeFloat(value: Float, default: Float, min: Float, max: Float): Float =
            if (value.isFinite()) value.coerceIn(min, max) else default
    }
}

/**
 * Human-readable label for the active duotone color style/theme.
 */
fun InkVisualState.styleLabel(): String = when (colorMode) {
    InkColorMode.DYNAMIC_PALETTE -> "Dynamic Art"
    InkColorMode.MONO_DARK -> InkDuotonePresets.AmoledInk.name
    InkColorMode.MONO_DAYLIGHT -> InkDuotonePresets.Daylight.name
    InkColorMode.THEME -> InkDuotonePresets.theme(themeId).name
    InkColorMode.CUSTOM -> "Custom"
}

/**
 * Concise status summary for Settings rows and preview captions.
 */
fun InkVisualState.statusLabel(): String {
    if (!enabled || mode == InkShaderMode.BYPASS) return "Off"
    val pct = (clamped().intensity * 100f).toInt()
    return when (mode) {
        InkShaderMode.BYPASS -> "Off"
        InkShaderMode.BAYER_DITHER -> "Bayer ${bayerSize.dimension}×${bayerSize.dimension} · $pct%"
        InkShaderMode.HALFTONE_DOT -> "Halftone · $pct%"
        InkShaderMode.HYBRID -> "Hybrid ${bayerSize.dimension}×${bayerSize.dimension} · $pct%"
        InkShaderMode.SCANLINE_CRT -> "CRT Scanline · $pct%"
        InkShaderMode.BLUE_NOISE_GRAIN -> "Blue Noise · $pct%"
        InkShaderMode.Y2K_CHROME -> "Y2K Chrome · $pct%"
    }
}

/**
 * User-saved custom INK Shader Studio preset persisted in [InkSettingsStore].
 */
@Immutable
data class InkSavedPreset(
    val id: String,
    val name: String,
    val state: InkVisualState,
)
