package com.music.bitchord.pioneer.context

import android.content.Context
import android.content.SharedPreferences
import com.grack.nanojson.JsonObject
import com.grack.nanojson.JsonParser
import com.grack.nanojson.JsonWriter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Reactive persistence store for [ContextProfile] entries, backed by [SharedPreferences]
 * using `org.json` serialization (zero extra dependencies).
 *
 * Safe to mutate and observe in JVM unit tests even before [init] is called.
 */
object ContextProfileStore {

    private const val PREFS_NAME = "pioneer_context_profiles"
    private const val KEY_PROFILES = "profiles_v1"

    private const val FIELD_ID = "id"
    private const val FIELD_NAME = "name"
    private const val FIELD_ENDPOINT_TYPE = "endpointType"
    private const val FIELD_MAC_ADDRESS = "macAddress"
    private const val FIELD_DEVICE_NAME = "deviceName"
    private const val FIELD_TARGET_BROWSE_ID = "targetBrowseId"
    private const val FIELD_TARGET_TITLE = "targetTitle"
    private const val FIELD_TARGET_SUBTITLE = "targetSubtitle"
    private const val FIELD_TARGET_THUMBNAIL_URL = "targetThumbnailUrl"
    private const val FIELD_CROSSFADE_SECONDS = "crossfadeSeconds"
    private const val FIELD_EQ_PRESET_NAME = "eqPresetName"
    private const val FIELD_AUTO_RESUME = "autoResume"
    private const val FIELD_ENABLED = "enabled"
    private const val FIELD_AUTO_EQ_PROFILE_ID = "autoEqProfileId"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val lock = Any()
    private val _profiles = MutableStateFlow<List<ContextProfile>>(emptyList())

    /** Live list of configured [ContextProfile]s in insertion/update order. */
    val profiles: StateFlow<List<ContextProfile>> = _profiles.asStateFlow()

    /**
     * Binds [SharedPreferences] and restores any persisted [ContextProfile]s.
     * Safe to call multiple times; in-memory entries take precedence if already populated.
     */
    fun init(context: Context) {
        val appContext = context.applicationContext ?: context
        val sp = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(lock) {
            prefs = sp
            val restored = decodeProfiles(sp.getString(KEY_PROFILES, null))
            if (restored.isNotEmpty()) {
                val current = _profiles.value
                if (current.isEmpty()) {
                    _profiles.value = restored
                } else {
                    val currentIds = current.mapTo(HashSet(current.size)) { it.id }
                    _profiles.value = current + restored.filterNot { it.id in currentIds }
                }
            }
        }
    }

    /**
     * Inserts a new [ContextProfile] or replaces an existing one with the same [ContextProfile.id].
     */
    fun upsert(profile: ContextProfile) {
        if (profile.id.isBlank()) return
        synchronized(lock) {
            val current = _profiles.value
            val existingIndex = current.indexOfFirst { it.id == profile.id }
            val updated = if (existingIndex >= 0) {
                current.toMutableList().apply { set(existingIndex, profile) }
            } else {
                current + profile
            }
            _profiles.value = updated
            persistLocked(updated)
        }
    }

    /**
     * Removes the [ContextProfile] matching [id], if present.
     */
    fun delete(id: String) {
        if (id.isBlank()) return
        synchronized(lock) {
            val current = _profiles.value
            val updated = current.filterNot { it.id == id }
            if (updated.size != current.size) {
                _profiles.value = updated
                persistLocked(updated)
            }
        }
    }

    internal fun clearForTest() {
        synchronized(lock) {
            prefs = null
            _profiles.value = emptyList()
        }
    }

    internal fun encodeProfiles(profiles: List<ContextProfile>): String {
        if (isOrgJsonStubbed()) {
            return encodeProfilesNanoJson(profiles)
        }
        val array = JSONArray()
        for (profile in profiles) {
            val obj = JSONObject()
            obj.put(FIELD_ID, profile.id)
            obj.put(FIELD_NAME, profile.name)
            obj.put(FIELD_ENDPOINT_TYPE, profile.endpointType.name)
            if (profile.macAddress != null) obj.put(FIELD_MAC_ADDRESS, profile.macAddress)
            obj.put(FIELD_DEVICE_NAME, profile.deviceName)
            if (profile.targetBrowseId != null) obj.put(FIELD_TARGET_BROWSE_ID, profile.targetBrowseId)
            obj.put(FIELD_TARGET_TITLE, profile.targetTitle)
            obj.put(FIELD_TARGET_SUBTITLE, profile.targetSubtitle)
            if (profile.targetThumbnailUrl != null) {
                obj.put(FIELD_TARGET_THUMBNAIL_URL, profile.targetThumbnailUrl)
            }
            if (profile.crossfadeSeconds != null) {
                obj.put(FIELD_CROSSFADE_SECONDS, profile.crossfadeSeconds)
            }
            if (profile.eqPresetName != null) obj.put(FIELD_EQ_PRESET_NAME, profile.eqPresetName)
            obj.put(FIELD_AUTO_RESUME, profile.autoResume)
            obj.put(FIELD_ENABLED, profile.enabled)
            if (profile.autoEqProfileId != null) obj.put(FIELD_AUTO_EQ_PROFILE_ID, profile.autoEqProfileId)
            array.put(obj)
        }
        return array.toString()
    }

    internal fun decodeProfiles(raw: String?): List<ContextProfile> {
        if (raw.isNullOrBlank()) return emptyList()
        if (isOrgJsonStubbed()) {
            return decodeProfilesNanoJson(raw)
        }
        return try {
            val array = JSONArray(raw)
            val result = ArrayList<ContextProfile>(array.length())
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString(FIELD_ID, "")
                if (id.isBlank()) continue
                val endpointTypeName = obj.optString(FIELD_ENDPOINT_TYPE, "")
                val endpointType = runCatching { EndpointType.valueOf(endpointTypeName) }.getOrNull()
                    ?: continue
                result += ContextProfile(
                    id = id,
                    name = obj.optString(FIELD_NAME, ""),
                    endpointType = endpointType,
                    macAddress = obj.optNullableString(FIELD_MAC_ADDRESS),
                    deviceName = obj.optString(FIELD_DEVICE_NAME, ""),
                    targetBrowseId = obj.optNullableString(FIELD_TARGET_BROWSE_ID),
                    targetTitle = obj.optString(FIELD_TARGET_TITLE, ""),
                    targetSubtitle = obj.optString(FIELD_TARGET_SUBTITLE, ""),
                    targetThumbnailUrl = obj.optNullableString(FIELD_TARGET_THUMBNAIL_URL),
                    crossfadeSeconds = if (obj.has(FIELD_CROSSFADE_SECONDS) && !obj.isNull(FIELD_CROSSFADE_SECONDS)) {
                        obj.getInt(FIELD_CROSSFADE_SECONDS)
                    } else {
                        null
                    },
                    eqPresetName = obj.optNullableString(FIELD_EQ_PRESET_NAME),
                    autoResume = obj.optBoolean(FIELD_AUTO_RESUME, false),
                    enabled = obj.optBoolean(FIELD_ENABLED, true),
                    autoEqProfileId = obj.optNullableString(FIELD_AUTO_EQ_PROFILE_ID),
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun isOrgJsonStubbed(): Boolean {
        return try {
            JSONArray().toString() == null
        } catch (_: Throwable) {
            true
        }
    }

    private fun encodeProfilesNanoJson(profiles: List<ContextProfile>): String {
        val writer = JsonWriter.string().array()
        for (profile in profiles) {
            writer.`object`()
                .value(FIELD_ID, profile.id)
                .value(FIELD_NAME, profile.name)
                .value(FIELD_ENDPOINT_TYPE, profile.endpointType.name)
                .value(FIELD_DEVICE_NAME, profile.deviceName)
                .value(FIELD_TARGET_TITLE, profile.targetTitle)
                .value(FIELD_TARGET_SUBTITLE, profile.targetSubtitle)
                .value(FIELD_AUTO_RESUME, profile.autoResume)
                .value(FIELD_ENABLED, profile.enabled)
            if (profile.macAddress != null) writer.value(FIELD_MAC_ADDRESS, profile.macAddress)
            if (profile.targetBrowseId != null) writer.value(FIELD_TARGET_BROWSE_ID, profile.targetBrowseId)
            if (profile.targetThumbnailUrl != null) {
                writer.value(FIELD_TARGET_THUMBNAIL_URL, profile.targetThumbnailUrl)
            }
            if (profile.crossfadeSeconds != null) {
                writer.value(FIELD_CROSSFADE_SECONDS, profile.crossfadeSeconds)
            }
            if (profile.eqPresetName != null) writer.value(FIELD_EQ_PRESET_NAME, profile.eqPresetName)
            if (profile.autoEqProfileId != null) writer.value(FIELD_AUTO_EQ_PROFILE_ID, profile.autoEqProfileId)
            writer.end()
        }
        return writer.end().done()
    }

    private fun decodeProfilesNanoJson(raw: String): List<ContextProfile> {
        return try {
            val array = JsonParser.array().from(raw)
            val result = ArrayList<ContextProfile>(array.size)
            for (item in array) {
                val obj = item as? JsonObject ?: continue
                val id = obj.getString(FIELD_ID, "")
                if (id.isBlank()) continue
                val endpointTypeName = obj.getString(FIELD_ENDPOINT_TYPE, "")
                val endpointType = runCatching { EndpointType.valueOf(endpointTypeName) }.getOrNull()
                    ?: continue
                result += ContextProfile(
                    id = id,
                    name = obj.getString(FIELD_NAME, ""),
                    endpointType = endpointType,
                    macAddress = if (obj.has(FIELD_MAC_ADDRESS) && !obj.isNull(FIELD_MAC_ADDRESS)) {
                        obj.getString(FIELD_MAC_ADDRESS)
                    } else {
                        null
                    },
                    deviceName = obj.getString(FIELD_DEVICE_NAME, ""),
                    targetBrowseId = if (obj.has(FIELD_TARGET_BROWSE_ID) && !obj.isNull(FIELD_TARGET_BROWSE_ID)) {
                        obj.getString(FIELD_TARGET_BROWSE_ID)
                    } else {
                        null
                    },
                    targetTitle = obj.getString(FIELD_TARGET_TITLE, ""),
                    targetSubtitle = obj.getString(FIELD_TARGET_SUBTITLE, ""),
                    targetThumbnailUrl = if (obj.has(FIELD_TARGET_THUMBNAIL_URL) && !obj.isNull(FIELD_TARGET_THUMBNAIL_URL)) {
                        obj.getString(FIELD_TARGET_THUMBNAIL_URL)
                    } else {
                        null
                    },
                    crossfadeSeconds = if (obj.has(FIELD_CROSSFADE_SECONDS) && !obj.isNull(FIELD_CROSSFADE_SECONDS)) {
                        obj.getInt(FIELD_CROSSFADE_SECONDS)
                    } else {
                        null
                    },
                    eqPresetName = if (obj.has(FIELD_EQ_PRESET_NAME) && !obj.isNull(FIELD_EQ_PRESET_NAME)) {
                        obj.getString(FIELD_EQ_PRESET_NAME)
                    } else {
                        null
                    },
                    autoResume = obj.getBoolean(FIELD_AUTO_RESUME, false),
                    enabled = obj.getBoolean(FIELD_ENABLED, true),
                    autoEqProfileId = if (obj.has(FIELD_AUTO_EQ_PROFILE_ID) && !obj.isNull(FIELD_AUTO_EQ_PROFILE_ID)) {
                        obj.getString(FIELD_AUTO_EQ_PROFILE_ID)
                    } else {
                        null
                    },
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistLocked(profiles: List<ContextProfile>) {
        prefs?.edit()?.putString(KEY_PROFILES, encodeProfiles(profiles))?.apply()
    }

    private fun JSONObject.optNullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return getString(key)
    }
}
