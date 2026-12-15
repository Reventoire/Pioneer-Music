package com.music.bitchord.pioneer.dsp

import android.content.Context
import android.content.SharedPreferences
import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonParser
import com.grack.nanojson.JsonWriter
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.data.settings.EqualizerMode
import com.music.bitchord.playback.EqLayout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Curated 7-band AutoEQ headphone and speaker target curves mapped to
 * [EqLayout.MANUAL_BANDS_HZ] (`60, 150, 400, 1000, 2500, 6000, 14000 Hz`).
 *
 * Gains stay within ±[EqLayout.MANUAL_RANGE_DB] with modest peaks so
 * [com.music.bitchord.playback.EqCurve.preampDb] and the peak limiter
 * preserve headroom.
 */
enum class AutoEqTargetProfile(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val bandsDb: List<Float>,
) {
    HARMAN_OVER_EAR(
        id = "harman_over_ear",
        displayName = "Harman Over-Ear",
        subtitle = "2018 over-ear target · +4.5 dB sub-bass shelf, natural pinna gain",
        bandsDb = listOf(4.5f, 1.5f, -0.5f, 0f, 2.0f, 1.0f, -1.0f),
    ),
    HARMAN_IN_EAR(
        id = "harman_in_ear",
        displayName = "Harman In-Ear",
        subtitle = "2019 IEM target · +5.5 dB sub-bass, present upper-mids",
        bandsDb = listOf(5.5f, 2.0f, -1.0f, 0.5f, 3.0f, 1.5f, -0.5f),
    ),
    STUDIO_FLAT(
        id = "studio_flat",
        displayName = "Studio Flat",
        subtitle = "Neutral reference · 0 dB across all 7 bands",
        bandsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f),
    ),
    BASS_BOOST(
        id = "bass_boost",
        displayName = "Bass Boost",
        subtitle = "Warm low-end lift · +6 dB sub-bass without muddying mids",
        bandsDb = listOf(6.0f, 3.5f, 0.5f, 0f, 0f, 0.5f, 0f),
    ),
    VOCAL_CLARITY(
        id = "vocal_clarity",
        displayName = "Vocal Clarity",
        subtitle = "Forward presence · trims boominess, lifts 1–6 kHz",
        bandsDb = listOf(-2.5f, -1.0f, 0.5f, 3.0f, 3.5f, 1.5f, -0.5f),
    ),
    LATE_NIGHT(
        id = "late_night",
        displayName = "Late Night",
        subtitle = "Low-volume contour · gentle warmth with softened highs",
        bandsDb = listOf(2.5f, 1.0f, 0f, 1.5f, 1.0f, -1.5f, -3.5f),
    ),
}

/** Format detected in an imported AutoEQ `.txt` file. */
enum class AutoEqSourceKind {
    GRAPHIC_EQ,
    PARAMETRIC_EQ,
}

/** Result of parsing an AutoEQ `.txt` file and projecting it onto Pioneer's 7 bands. */
data class ParsedAutoEq(
    val name: String?,
    val bandsDb: List<Float>,
    val sourceKind: AutoEqSourceKind,
    val preampDb: Float = 0f,
)

/** User-imported or custom 7-band AutoEQ target profile. */
data class AutoEqCustomProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val bandsDb: List<Float>,
)

/**
 * Applies, matches, parses, and persists built-in and imported AutoEQ target
 * curves against [AppSettings.equalizerBands].
 */
object AutoEqProfiles {

    private const val PREFS_NAME = "pioneer_autoeq_profiles"
    private const val KEY_CUSTOM_PROFILES = "custom_profiles_v1"
    private const val SAMPLE_RATE_HZ = 48_000.0

    private const val FIELD_ID = "id"
    private const val FIELD_NAME = "name"
    private const val FIELD_BANDS = "bandsDb"

    @Volatile
    private var prefs: SharedPreferences? = null
    private val lock = Any()
    private val _customProfiles = MutableStateFlow<List<AutoEqCustomProfile>>(emptyList())

    /** Live list of user-imported [AutoEqCustomProfile]s. */
    val customProfiles: StateFlow<List<AutoEqCustomProfile>> = _customProfiles.asStateFlow()

    /**
     * Binds [SharedPreferences] and restores any persisted [AutoEqCustomProfile]s.
     * Safe to call multiple times or omit in JVM unit tests.
     */
    fun initCustomProfiles(context: Context) {
        val appContext = context.applicationContext ?: context
        val sp = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(lock) {
            prefs = sp
            val restored = decodeCustomProfiles(sp.getString(KEY_CUSTOM_PROFILES, null))
            if (restored.isNotEmpty()) {
                val current = _customProfiles.value
                if (current.isEmpty()) {
                    _customProfiles.value = restored
                } else {
                    val existingIds = current.mapTo(HashSet(current.size)) { it.id }
                    _customProfiles.value = current + restored.filterNot { it.id in existingIds }
                }
            }
        }
    }

    /**
     * Enables the built-in 7-band equalizer in manual mode and applies [profile]'s
     * target curve via [AppSettings.setEqualizerBands].
     */
    fun apply(profile: AutoEqTargetProfile) {
        AppSettings.setEqualizerEnabled(true)
        AppSettings.setEqualizerMode(EqualizerMode.MANUAL)
        AppSettings.setEqualizerBands(profile.bandsDb)
    }

    /**
     * Enables the built-in 7-band equalizer in manual mode and applies a custom
     * [AutoEqCustomProfile]'s 7-band curve via [AppSettings.setEqualizerBands].
     */
    fun applyCustom(profile: AutoEqCustomProfile) {
        AppSettings.setEqualizerEnabled(true)
        AppSettings.setEqualizerMode(EqualizerMode.MANUAL)
        AppSettings.setEqualizerBands(clampBands(profile.bandsDb))
    }

    /**
     * Applies either a built-in [AutoEqTargetProfile] or an imported [AutoEqCustomProfile]
     * matching [id]. Returns `true` if a matching profile was found and applied.
     */
    fun applyById(id: String): Boolean {
        val trimmed = id.trim()
        if (trimmed.isEmpty()) return false
        val builtIn = AutoEqTargetProfile.entries.firstOrNull {
            it.id.equals(trimmed, ignoreCase = true) || it.name.equals(trimmed, ignoreCase = true)
        }
        if (builtIn != null) {
            apply(builtIn)
            return true
        }
        val custom = _customProfiles.value.firstOrNull { it.id == trimmed } ?: return false
        applyCustom(custom)
        return true
    }

    /**
     * Saves (or updates by [id]) an imported/custom 7-band AutoEQ profile.
     */
    fun saveCustomProfile(
        name: String,
        bandsDb: List<Float>,
        id: String = UUID.randomUUID().toString(),
    ): AutoEqCustomProfile {
        val resolvedName = name.trim().ifBlank { "Imported AutoEQ" }
        val profile = AutoEqCustomProfile(
            id = id.ifBlank { UUID.randomUUID().toString() },
            name = resolvedName,
            bandsDb = clampBands(bandsDb),
        )
        synchronized(lock) {
            val current = _customProfiles.value
            val index = current.indexOfFirst { it.id == profile.id }
            val updated = if (index >= 0) {
                current.toMutableList().apply { set(index, profile) }
            } else {
                current + profile
            }
            _customProfiles.value = updated
            persistCustomLocked(updated)
        }
        return profile
    }

    /** Deletes a saved [AutoEqCustomProfile] by [id]. */
    fun deleteCustomProfile(id: String) {
        if (id.isBlank()) return
        synchronized(lock) {
            val current = _customProfiles.value
            val updated = current.filterNot { it.id == id }
            if (updated.size != current.size) {
                _customProfiles.value = updated
                persistCustomLocked(updated)
            }
        }
    }

    /** Resolves a human-readable display name for either built-in or custom [id]. */
    fun displayNameForId(id: String): String? {
        val trimmed = id.trim()
        if (trimmed.isEmpty()) return null
        AutoEqTargetProfile.entries.firstOrNull {
            it.id.equals(trimmed, ignoreCase = true) || it.name.equals(trimmed, ignoreCase = true)
        }?.let { return it.displayName }
        return _customProfiles.value.firstOrNull { it.id == trimmed }?.name
    }

    /**
     * Returns the [AutoEqTargetProfile] whose 7-band curve matches [bandsDb]
     * within 0.05 dB per band, or `null` if the current curve is custom.
     */
    fun matching(bandsDb: List<Float>): AutoEqTargetProfile? {
        if (bandsDb.size != EqLayout.MANUAL_COUNT) return null
        return AutoEqTargetProfile.entries.firstOrNull { profile ->
            profile.bandsDb.indices.all { index ->
                abs(profile.bandsDb[index] - bandsDb[index]) < 0.05f
            }
        }
    }

    /**
     * Returns the [AutoEqCustomProfile] whose 7-band curve matches [bandsDb]
     * within 0.05 dB per band, or `null` if none matches.
     */
    fun matchingCustom(bandsDb: List<Float>): AutoEqCustomProfile? {
        if (bandsDb.size != EqLayout.MANUAL_COUNT) return null
        return _customProfiles.value.firstOrNull { profile ->
            profile.bandsDb.size == EqLayout.MANUAL_COUNT &&
                profile.bandsDb.indices.all { index ->
                    abs(profile.bandsDb[index] - bandsDb[index]) < 0.05f
                }
        }
    }

    /** Formats a compact 7-band gain summary (e.g. `+4.5 / +1.5 / ... dB`). */
    fun formatCurveSummary(profile: AutoEqTargetProfile): String =
        formatCurveSummary(profile.bandsDb)

    /** Formats a compact 7-band gain summary for any 7-band curve. */
    fun formatCurveSummary(bandsDb: List<Float>): String =
        bandsDb.joinToString(separator = " / ", postfix = " dB") { db ->
            when {
                db > 0.05f -> "+${formatDb(db)}"
                db < -0.05f -> formatDb(db)
                else -> "0"
            }
        }

    /**
     * Parses an AutoEQ `.txt` payload supporting both:
     * - `GraphicEQ: 25 -6.2; 40 -4.8; ...`
     * - `Filter N: ON PK/LSC/HSC Fc <Hz> Hz Gain <dB> dB Q <q>` (with optional `Preamp: <dB> dB`)
     *
     * Projects the response onto Pioneer's 7 [EqLayout.MANUAL_BANDS_HZ] centres and clamps
     * each band to ±[EqLayout.MANUAL_RANGE_DB]. Returns `null` if no valid EQ data is found.
     */
    fun parseAutoEqTxt(raw: String, fallbackName: String? = null): ParsedAutoEq? {
        if (raw.isBlank()) return null

        val lines = raw.lineSequence().map { it.trim() }.toList()

        // 1. GraphicEQ format
        val graphicLine = lines.firstOrNull { it.startsWith("GraphicEQ:", ignoreCase = true) }
        if (graphicLine != null) {
            val payload = graphicLine.substringAfter(':', "").trim()
            val points = parseGraphicEqPoints(payload)
            if (points.isNotEmpty()) {
                val projected = EqLayout.MANUAL_BANDS_HZ.map { targetHz ->
                    interpolateLogFreq(points, targetHz.toDouble())
                }
                return ParsedAutoEq(
                    name = fallbackName?.trim()?.takeIf { it.isNotEmpty() },
                    bandsDb = clampBands(projected),
                    sourceKind = AutoEqSourceKind.GRAPHIC_EQ,
                )
            }
        }

        // 2. ParametricEQ format
        var preampDb = 0f
        val filters = ArrayList<ParametricFilter>()
        for (line in lines) {
            if (line.isEmpty() || line.startsWith("#")) continue
            val preampMatch = PREAMP_REGEX.find(line)
            if (preampMatch != null) {
                preampMatch.groupValues[1].toFloatOrNull()?.let { preampDb = it }
                continue
            }
            parseParametricFilter(line)?.let { filters += it }
        }

        if (filters.isEmpty()) return null

        val projected = EqLayout.MANUAL_BANDS_HZ.map { targetHz ->
            var totalDb = 0.0
            for (filter in filters) {
                totalDb += evaluateFilterDb(filter, targetHz.toDouble())
            }
            totalDb.toFloat()
        }

        return ParsedAutoEq(
            name = fallbackName?.trim()?.takeIf { it.isNotEmpty() },
            bandsDb = clampBands(projected),
            sourceKind = AutoEqSourceKind.PARAMETRIC_EQ,
            preampDb = preampDb,
        )
    }

    internal fun clearCustomProfilesForTest() {
        synchronized(lock) {
            prefs = null
            _customProfiles.value = emptyList()
        }
    }

    internal fun encodeCustomProfiles(profiles: List<AutoEqCustomProfile>): String {
        if (isOrgJsonStubbed()) {
            return encodeCustomProfilesNanoJson(profiles)
        }
        val array = JSONArray()
        for (profile in profiles) {
            val obj = JSONObject()
            obj.put(FIELD_ID, profile.id)
            obj.put(FIELD_NAME, profile.name)
            val bandsArray = JSONArray()
            for (db in clampBands(profile.bandsDb)) {
                bandsArray.put(db.toDouble())
            }
            obj.put(FIELD_BANDS, bandsArray)
            array.put(obj)
        }
        return array.toString()
    }

    internal fun decodeCustomProfiles(raw: String?): List<AutoEqCustomProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        if (isOrgJsonStubbed()) {
            return decodeCustomProfilesNanoJson(raw)
        }
        return try {
            val array = JSONArray(raw)
            val result = ArrayList<AutoEqCustomProfile>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString(FIELD_ID, "")
                if (id.isBlank()) continue
                val name = obj.optString(FIELD_NAME, "").ifBlank { "Imported AutoEQ" }
                val bandsJson = obj.optJSONArray(FIELD_BANDS) ?: continue
                val rawBands = (0 until bandsJson.length()).map { bandsJson.optDouble(it, 0.0).toFloat() }
                result += AutoEqCustomProfile(id = id, name = name, bandsDb = clampBands(rawBands))
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeCustomProfilesNanoJson(profiles: List<AutoEqCustomProfile>): String {
        val writer = JsonWriter.string().array()
        for (profile in profiles) {
            writer.`object`()
                .value(FIELD_ID, profile.id)
                .value(FIELD_NAME, profile.name)
                .array(FIELD_BANDS)
            for (db in clampBands(profile.bandsDb)) {
                writer.value(db.toDouble())
            }
            writer.end().end()
        }
        return writer.end().done()
    }

    private fun decodeCustomProfilesNanoJson(raw: String): List<AutoEqCustomProfile> {
        return try {
            val array = JsonParser.array().from(raw)
            val result = ArrayList<AutoEqCustomProfile>(array.size)
            for (item in array) {
                val obj = item as? JsonObject ?: continue
                val id = obj.getString(FIELD_ID, "")
                if (id.isBlank()) continue
                val name = obj.getString(FIELD_NAME, "").ifBlank { "Imported AutoEQ" }
                val bandsArray = obj.getArray(FIELD_BANDS) ?: continue
                val rawBands = bandsArray.map { (it as? Number)?.toFloat() ?: 0f }
                result += AutoEqCustomProfile(id = id, name = name, bandsDb = clampBands(rawBands))
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistCustomLocked(profiles: List<AutoEqCustomProfile>) {
        prefs?.edit()?.putString(KEY_CUSTOM_PROFILES, encodeCustomProfiles(profiles))?.apply()
    }

    private fun isOrgJsonStubbed(): Boolean = try {
        JSONArray().toString() == null
    } catch (_: Throwable) {
        true
    }

    private fun clampBands(values: List<Float>): List<Float> =
        List(EqLayout.MANUAL_COUNT) { index ->
            val v = values.getOrElse(index) { 0f }
            val clamped = v.coerceIn(-EqLayout.MANUAL_RANGE_DB, EqLayout.MANUAL_RANGE_DB)
            (kotlin.math.round(clamped * 10f) / 10f)
        }

    private fun formatDb(db: Float): String =
        if (abs(db % 1f) < 0.05f) db.toInt().toString() else "%.1f".format(db)

    private fun parseGraphicEqPoints(payload: String): List<Pair<Double, Double>> {
        if (payload.isBlank()) return emptyList()
        return payload.split(';')
            .mapNotNull { entry ->
                val tokens = entry.trim().split(WHITESPACE_REGEX)
                if (tokens.size < 2) return@mapNotNull null
                val freq = tokens[0].toDoubleOrNull() ?: return@mapNotNull null
                val gain = tokens[1].removeSuffix("dB").removeSuffix("DB").toDoubleOrNull()
                    ?: return@mapNotNull null
                if (freq <= 0.0 || !freq.isFinite() || !gain.isFinite()) return@mapNotNull null
                freq to gain
            }
            .sortedBy { it.first }
    }

    private fun interpolateLogFreq(points: List<Pair<Double, Double>>, targetHz: Double): Float {
        if (points.size == 1) return points[0].second.toFloat()
        if (targetHz <= points.first().first) return points.first().second.toFloat()
        if (targetHz >= points.last().first) return points.last().second.toFloat()

        for (i in 0 until points.lastIndex) {
            val (f0, g0) = points[i]
            val (f1, g1) = points[i + 1]
            if (targetHz in f0..f1) {
                val logSpan = ln(f1) - ln(f0)
                if (logSpan <= 1e-9) return g0.toFloat()
                val t = (ln(targetHz) - ln(f0)) / logSpan
                return (g0 + t * (g1 - g0)).toFloat()
            }
        }
        return points.last().second.toFloat()
    }

    private enum class ParametricKind { PK, LSC, HSC }

    private data class ParametricFilter(
        val kind: ParametricKind,
        val fcHz: Double,
        val gainDb: Double,
        val q: Double,
    )

    private fun parseParametricFilter(line: String): ParametricFilter? {
        val match = FILTER_REGEX.find(line) ?: return null
        val state = match.groupValues[1].uppercase()
        if (state != "ON") return null
        val kindToken = match.groupValues[2].uppercase()
        val kind = when (kindToken) {
            "PK", "PEAK", "PEAKING" -> ParametricKind.PK
            "LS", "LSC", "LOWSHELF" -> ParametricKind.LSC
            "HS", "HSC", "HIGHSHELF" -> ParametricKind.HSC
            else -> return null
        }
        val fc = match.groupValues[3].toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() } ?: return null
        val gain = match.groupValues[4].toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
        val q = match.groupValues[5].toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() } ?: 0.707
        return ParametricFilter(kind = kind, fcHz = fc, gainDb = gain, q = q)
    }

    /**
     * Evaluates the RBJ Audio EQ Cookbook biquad magnitude response in dB at [freqHz].
     */
    private fun evaluateFilterDb(filter: ParametricFilter, freqHz: Double): Double {
        if (abs(filter.gainDb) < 1e-5) return 0.0
        val w0 = 2.0 * PI * filter.fcHz / SAMPLE_RATE_HZ
        if (w0 <= 0.0 || w0 >= PI) return 0.0
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val a = 10.0.pow(filter.gainDb / 40.0)
        val alpha = sinW0 / (2.0 * filter.q)

        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double

        when (filter.kind) {
            ParametricKind.PK -> {
                b0 = 1.0 + alpha * a
                b1 = -2.0 * cosW0
                b2 = 1.0 - alpha * a
                a0 = 1.0 + alpha / a
                a1 = -2.0 * cosW0
                a2 = 1.0 - alpha / a
            }
            ParametricKind.LSC -> {
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
                b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
                a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
            }
            ParametricKind.HSC -> {
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
                b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
                a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
            }
        }

        val w = 2.0 * PI * freqHz / SAMPLE_RATE_HZ
        val cosW = cos(w)
        val sinW = sin(w)
        val cos2W = cos(2.0 * w)
        val sin2W = sin(2.0 * w)

        val numRe = b0 + b1 * cosW + b2 * cos2W
        val numIm = -(b1 * sinW + b2 * sin2W)
        val denRe = a0 + a1 * cosW + a2 * cos2W
        val denIm = -(a1 * sinW + a2 * sin2W)

        val numMagSq = numRe * numRe + numIm * numIm
        val denMagSq = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-18)
        val mag = sqrt(numMagSq / denMagSq).coerceAtLeast(1e-9)
        return 20.0 * log10(mag)
    }

    private val WHITESPACE_REGEX = Regex("\\s+")
    private val PREAMP_REGEX = Regex("^Preamp:\\s*([+-]?\\d+(?:\\.\\d+)?)\\s*dB", RegexOption.IGNORE_CASE)
    private val FILTER_REGEX = Regex(
        "^Filter\\s+\\d+:\\s*(ON|OFF)\\s+(PK|PEAK|PEAKING|LSC?|LOWSHELF|HSC?|HIGHSHELF)\\s+Fc\\s+(\\d+(?:\\.\\d+)?)\\s*Hz\\s+Gain\\s+([+-]?\\d+(?:\\.\\d+)?)\\s*dB(?:\\s+Q\\s+(\\d+(?:\\.\\d+)?))?",
        RegexOption.IGNORE_CASE,
    )
}
