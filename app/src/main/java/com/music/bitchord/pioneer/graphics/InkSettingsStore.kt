package com.music.bitchord.pioneer.graphics

import android.content.Context
import android.content.SharedPreferences
import java.nio.charset.StandardCharsets
import java.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet

/**
 * Reactive persistence store for [InkVisualState], backed by `SharedPreferences`.
 *
 * Safe to read and mutate in JVM unit tests even before [init] is called.
 */
object InkSettingsStore {

    private const val PREFS_NAME = "pioneer_ink_visuals"

    private const val KEY_ENABLED = "enabled"
    private const val KEY_MODE = "mode"
    private const val KEY_BAYER_SIZE = "bayer_size"
    private const val KEY_DOT_SHAPE = "dot_shape"
    private const val KEY_DOT_SCALE = "dot_scale"
    private const val KEY_CONTRAST = "contrast"
    private const val KEY_THRESHOLD = "threshold"
    private const val KEY_INTENSITY = "intensity"
    private const val KEY_COLOR_MODE = "color_mode"
    private const val KEY_THEME_ID = "theme_id"
    private const val KEY_CUSTOM_PRIMARY = "custom_primary_argb"
    private const val KEY_CUSTOM_BACKGROUND = "custom_background_argb"
    private const val KEY_REVEAL_STYLE = "reveal_style"
    private const val KEY_REVEAL_DURATION_MS = "reveal_duration_ms"
    private const val KEY_APPLY_COVERS = "apply_to_covers"
    private const val KEY_APPLY_ARTIST_HEADERS = "apply_to_artist_headers"
    private const val KEY_APPLY_PLAYER_BG = "apply_to_player_background"
    private const val KEY_AUDIO_REACTIVE = "audio_reactive"
    private const val KEY_SAVED_PRESETS = "saved_presets"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val _state = MutableStateFlow(InkVisualState())
    val state: StateFlow<InkVisualState> = _state.asStateFlow()

    private val _savedPresets = MutableStateFlow<List<InkSavedPreset>>(emptyList())
    val savedPresets: StateFlow<List<InkSavedPreset>> = _savedPresets.asStateFlow()

    /**
     * Binds the store to application [SharedPreferences] and loads persisted INK settings.
     */
    fun init(context: Context) {
        val appContext = context.applicationContext ?: context
        val sharedPrefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = sharedPrefs
        if (sharedPrefs != null) {
            _state.value = readFrom(sharedPrefs)
            _savedPresets.value = readSavedPresetsFrom(sharedPrefs)
        }
    }

    /**
     * Atomically transforms the current [InkVisualState], clamps out-of-range values,
     * and persists the result asynchronously.
     */
    fun update(transform: (InkVisualState) -> InkVisualState) {
        val updated = _state.updateAndGet { current -> transform(current).clamped() }
        persist(updated)
    }

    /**
     * Restores the default [InkVisualState] and persists the reset.
     */
    fun resetDefaults() {
        val defaults = InkVisualState()
        _state.value = defaults
        persist(defaults)
    }

    internal fun readFrom(p: SharedPreferences): InkVisualState {
        val defaults = InkVisualState()
        val rawColorMode = parseEnum(p.getString(KEY_COLOR_MODE, null), defaults.colorMode)
        val rawThemeId = p.getString(KEY_THEME_ID, null)
        val customPrimary = p.getInt(KEY_CUSTOM_PRIMARY, defaults.customPrimaryArgb)
        val customBackground = p.getInt(KEY_CUSTOM_BACKGROUND, defaults.customBackgroundArgb)

        val (migratedColorMode, migratedThemeId) = migrateColorSelection(
            rawColorMode = rawColorMode,
            rawThemeId = rawThemeId,
            customPrimaryArgb = customPrimary,
            customBackgroundArgb = customBackground,
            defaultThemeId = defaults.themeId,
        )

        return InkVisualState(
            enabled = p.getBoolean(KEY_ENABLED, defaults.enabled),
            mode = parseEnum(p.getString(KEY_MODE, null), defaults.mode),
            bayerSize = parseEnum(p.getString(KEY_BAYER_SIZE, null), defaults.bayerSize),
            dotShape = parseEnum(p.getString(KEY_DOT_SHAPE, null), defaults.dotShape),
            dotScale = p.getFloat(KEY_DOT_SCALE, defaults.dotScale),
            contrast = p.getFloat(KEY_CONTRAST, defaults.contrast),
            threshold = p.getFloat(KEY_THRESHOLD, defaults.threshold),
            intensity = p.getFloat(KEY_INTENSITY, defaults.intensity),
            colorMode = migratedColorMode,
            themeId = migratedThemeId,
            customPrimaryArgb = customPrimary,
            customBackgroundArgb = customBackground,
            revealStyle = parseEnum(p.getString(KEY_REVEAL_STYLE, null), defaults.revealStyle),
            revealDurationMs = p.getInt(KEY_REVEAL_DURATION_MS, defaults.revealDurationMs),
            applyToCovers = p.getBoolean(KEY_APPLY_COVERS, defaults.applyToCovers),
            applyToArtistHeaders = p.getBoolean(KEY_APPLY_ARTIST_HEADERS, defaults.applyToArtistHeaders),
            applyToPlayerBackground = p.getBoolean(KEY_APPLY_PLAYER_BG, defaults.applyToPlayerBackground),
            audioReactive = p.getBoolean(KEY_AUDIO_REACTIVE, defaults.audioReactive),
        ).clamped()
    }

    /**
     * Migrates Phase 2.0 `CUSTOM` preset swatches (`AmoledInk`, `Daylight`, or curated themes)
     * onto the Phase 2.1 `MONO_DARK` / `MONO_DAYLIGHT` / `THEME` + `themeId` model when `theme_id`
     * was not yet stored.
     */
    internal fun migrateColorSelection(
        rawColorMode: InkColorMode,
        rawThemeId: String?,
        customPrimaryArgb: Int,
        customBackgroundArgb: Int,
        defaultThemeId: String = InkVisualState.DEFAULT_THEME_ID,
    ): Pair<InkColorMode, String> {
        if (rawThemeId == null && rawColorMode == InkColorMode.CUSTOM) {
            if (customPrimaryArgb == InkDuotonePresets.AmoledInk.primaryArgb &&
                customBackgroundArgb == InkDuotonePresets.AmoledInk.backgroundArgb
            ) {
                return InkColorMode.MONO_DARK to defaultThemeId
            }
            if (customPrimaryArgb == InkDuotonePresets.Daylight.primaryArgb &&
                customBackgroundArgb == InkDuotonePresets.Daylight.backgroundArgb
            ) {
                return InkColorMode.MONO_DAYLIGHT to defaultThemeId
            }
            val matchedTheme = InkDuotonePresets.Themes.firstOrNull {
                it.primaryArgb == customPrimaryArgb && it.backgroundArgb == customBackgroundArgb
            }
            if (matchedTheme != null) {
                return InkColorMode.THEME to matchedTheme.id
            }
        }
        val normalizedTheme = InkDuotonePresets.theme(rawThemeId ?: defaultThemeId).id
        return rawColorMode to normalizedTheme
    }

    private fun persist(value: InkVisualState) {
        val p = prefs ?: return
        p.edit()
            .putBoolean(KEY_ENABLED, value.enabled)
            .putString(KEY_MODE, value.mode.name)
            .putString(KEY_BAYER_SIZE, value.bayerSize.name)
            .putString(KEY_DOT_SHAPE, value.dotShape.name)
            .putFloat(KEY_DOT_SCALE, value.dotScale)
            .putFloat(KEY_CONTRAST, value.contrast)
            .putFloat(KEY_THRESHOLD, value.threshold)
            .putFloat(KEY_INTENSITY, value.intensity)
            .putString(KEY_COLOR_MODE, value.colorMode.name)
            .putString(KEY_THEME_ID, value.themeId)
            .putInt(KEY_CUSTOM_PRIMARY, value.customPrimaryArgb)
            .putInt(KEY_CUSTOM_BACKGROUND, value.customBackgroundArgb)
            .putString(KEY_REVEAL_STYLE, value.revealStyle.name)
            .putInt(KEY_REVEAL_DURATION_MS, value.revealDurationMs)
            .putBoolean(KEY_APPLY_COVERS, value.applyToCovers)
            .putBoolean(KEY_APPLY_ARTIST_HEADERS, value.applyToArtistHeaders)
            .putBoolean(KEY_APPLY_PLAYER_BG, value.applyToPlayerBackground)
            .putBoolean(KEY_AUDIO_REACTIVE, value.audioReactive)
            .apply()
    }

    /**
     * Saves [state] as a named user preset, updating any existing preset with the same trimmed name.
     */
    fun savePreset(name: String, state: InkVisualState = _state.value): InkSavedPreset {
        val cleanName = name.trim().ifEmpty { "Custom Preset ${_savedPresets.value.size + 1}" }
        val cleanState = state.clamped()
        val id = "preset_${System.currentTimeMillis()}_${cleanName.hashCode().toUInt()}"
        val created = InkSavedPreset(id = id, name = cleanName, state = cleanState)
        val updated = _savedPresets.updateAndGet { current ->
            current.filterNot { it.name.equals(cleanName, ignoreCase = true) } + created
        }
        persistSavedPresets(updated)
        return created
    }

    /**
     * Applies a previously saved preset by [id], if present.
     */
    fun applySavedPreset(id: String): Boolean {
        val preset = _savedPresets.value.firstOrNull { it.id == id } ?: return false
        update { preset.state }
        return true
    }

    /**
     * Removes a previously saved preset by [id].
     */
    fun deleteSavedPreset(id: String) {
        val updated = _savedPresets.updateAndGet { current -> current.filterNot { it.id == id } }
        persistSavedPresets(updated)
    }

    internal fun clearSavedPresets() {
        _savedPresets.value = emptyList()
        persistSavedPresets(emptyList())
    }

    internal fun readSavedPresetsFrom(p: SharedPreferences): List<InkSavedPreset> =
        decodeSavedPresets(p.getString(KEY_SAVED_PRESETS, null))

    private fun persistSavedPresets(presets: List<InkSavedPreset>) {
        val p = prefs ?: return
        p.edit().putString(KEY_SAVED_PRESETS, encodeSavedPresets(presets)).apply()
    }

    internal fun encodeSavedPresets(presets: List<InkSavedPreset>): String {
        val encoder = Base64.getUrlEncoder().withoutPadding()
        return presets.joinToString(separator = "\n") { preset ->
            val idB64 = encoder.encodeToString(preset.id.toByteArray(StandardCharsets.UTF_8))
            val nameB64 = encoder.encodeToString(preset.name.toByteArray(StandardCharsets.UTF_8))
            val themeB64 = encoder.encodeToString(preset.state.themeId.toByteArray(StandardCharsets.UTF_8))
            val s = preset.state.clamped()
            listOf(
                idB64,
                nameB64,
                s.enabled.toString(),
                s.mode.name,
                s.bayerSize.name,
                s.dotShape.name,
                s.dotScale.toString(),
                s.contrast.toString(),
                s.threshold.toString(),
                s.intensity.toString(),
                s.colorMode.name,
                themeB64,
                s.customPrimaryArgb.toString(),
                s.customBackgroundArgb.toString(),
                s.revealStyle.name,
                s.revealDurationMs.toString(),
                s.applyToCovers.toString(),
                s.applyToArtistHeaders.toString(),
                s.applyToPlayerBackground.toString(),
                s.audioReactive.toString(),
            ).joinToString(separator = "|")
        }
    }

    internal fun decodeSavedPresets(raw: String?): List<InkSavedPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        val decoder = Base64.getUrlDecoder()
        val defaults = InkVisualState()
        return raw.lineSequence().mapNotNull { line ->
            if (line.isBlank()) return@mapNotNull null
            val parts = line.split('|')
            if (parts.size < 19) return@mapNotNull null
            runCatching {
                val id = String(decoder.decode(parts[0]), StandardCharsets.UTF_8)
                val name = String(decoder.decode(parts[1]), StandardCharsets.UTF_8)
                val themeId = String(decoder.decode(parts[11]), StandardCharsets.UTF_8)
                val state = InkVisualState(
                    enabled = parts[2].toBooleanStrictOrNull() ?: defaults.enabled,
                    mode = parseEnum(parts[3], defaults.mode),
                    bayerSize = parseEnum(parts[4], defaults.bayerSize),
                    dotShape = parseEnum(parts[5], defaults.dotShape),
                    dotScale = parts[6].toFloatOrNull() ?: defaults.dotScale,
                    contrast = parts[7].toFloatOrNull() ?: defaults.contrast,
                    threshold = parts[8].toFloatOrNull() ?: defaults.threshold,
                    intensity = parts[9].toFloatOrNull() ?: defaults.intensity,
                    colorMode = parseEnum(parts[10], defaults.colorMode),
                    themeId = themeId,
                    customPrimaryArgb = parts[12].toIntOrNull() ?: defaults.customPrimaryArgb,
                    customBackgroundArgb = parts[13].toIntOrNull() ?: defaults.customBackgroundArgb,
                    revealStyle = parseEnum(parts[14], defaults.revealStyle),
                    revealDurationMs = parts[15].toIntOrNull() ?: defaults.revealDurationMs,
                    applyToCovers = parts[16].toBooleanStrictOrNull() ?: defaults.applyToCovers,
                    applyToArtistHeaders = parts[17].toBooleanStrictOrNull() ?: defaults.applyToArtistHeaders,
                    applyToPlayerBackground = parts[18].toBooleanStrictOrNull() ?: defaults.applyToPlayerBackground,
                    audioReactive = parts.getOrNull(19)?.toBooleanStrictOrNull() ?: defaults.audioReactive,
                ).clamped()
                InkSavedPreset(id = id, name = name, state = state)
            }.getOrNull()
        }.toList()
    }

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw.isNullOrBlank()) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }
}
