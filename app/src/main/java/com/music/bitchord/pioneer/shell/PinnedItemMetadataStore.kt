package com.music.bitchord.pioneer.shell

import android.content.Context
import android.content.SharedPreferences
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.KeyedMix
import com.music.bitchord.data.model.ShelfItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Lightweight metadata registry and resolver for pinned Home cards.
 *
 * Persists user-pinned collection metadata to [SharedPreferences] using a pure-Kotlin escaped
 * record format so it operates safely on plain JVM unit tests without `init(context)` or
 * `org.json` Android stubs.
 */
object PinnedItemMetadataStore {

    private const val PREFS_NAME = "pioneer_pinned_meta"
    private const val KEY_ENTRIES = "entries_v1"

    @Volatile
    private var prefs: SharedPreferences? = null

    private val lock = Any()
    private val _entries = MutableStateFlow<Map<String, PinnedCardItem>>(emptyMap())

    /** Cached metadata keyed by `browseId`. */
    val entries: StateFlow<Map<String, PinnedCardItem>> = _entries.asStateFlow()

    /**
     * Binds [SharedPreferences] and restores persisted pinned card metadata.
     * Safe to call multiple times; merges restored entries beneath any in-memory entries.
     */
    fun init(context: Context) {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        synchronized(lock) {
            prefs = sp
            val restored = decodeEntries(sp.getString(KEY_ENTRIES, null))
            if (restored.isNotEmpty()) {
                val merged = LinkedHashMap<String, PinnedCardItem>(restored.size + _entries.value.size)
                merged.putAll(restored)
                merged.putAll(_entries.value)
                _entries.value = merged
            }
        }
    }

    /** Stores or updates metadata for a single pinned collection. */
    fun record(item: PinnedCardItem) {
        if (item.browseId.isBlank()) return
        synchronized(lock) {
            val updated = LinkedHashMap(_entries.value)
            updated[item.browseId] = item
            _entries.value = updated
            persistLocked(updated)
        }
    }

    /** Stores or updates metadata for multiple pinned collections in a single write. */
    fun recordAll(items: Collection<PinnedCardItem>) {
        val valid = items.filter { it.browseId.isNotBlank() }
        if (valid.isEmpty()) return
        synchronized(lock) {
            val updated = LinkedHashMap(_entries.value)
            for (item in valid) {
                updated[item.browseId] = item
            }
            _entries.value = updated
            persistLocked(updated)
        }
    }

    /**
     * Resolves ordered [PinnedCardItem] entries for [pinnedIds] by combining live feeds
     * (`downloads`, `libraryShelves`, `mixes`, `homeShelves`) with persisted [entries] metadata.
     *
     * Pin order in [pinnedIds] is preserved. Live metadata takes precedence when available,
     * while persisted [entries] ensure instant zero-attrition rendering before network feeds load.
     */
    fun resolvePinnedCards(
        pinnedIds: List<String>,
        libraryShelves: List<HomeShelf>,
        mixes: List<KeyedMix>,
        homeShelves: List<HomeShelf>,
        downloads: List<PinnedCardItem> = emptyList(),
    ): List<PinnedCardItem> {
        if (pinnedIds.isEmpty()) return emptyList()

        val liveById = LinkedHashMap<String, PinnedCardItem>()

        fun indexItem(item: PinnedCardItem) {
            if (item.browseId.isNotBlank() && item.browseId !in liveById) {
                liveById[item.browseId] = item
            }
        }

        fun indexShelfItem(shelfItem: ShelfItem) {
            val id = shelfItem.browseId ?: return
            if (id.isBlank() || id in liveById) return
            liveById[id] = PinnedCardItem(
                browseId = id,
                title = shelfItem.title,
                subtitle = shelfItem.subtitle,
                thumbnailUrl = shelfItem.thumbnailUrl,
                type = inferBrowseType(id),
            )
        }

        downloads.forEach(::indexItem)
        libraryShelves.forEach { shelf -> shelf.items.forEach(::indexShelfItem) }
        mixes.forEach { mix -> indexShelfItem(mix.item) }
        homeShelves.forEach { shelf -> shelf.items.forEach(::indexShelfItem) }

        val cached = _entries.value
        val seen = HashSet<String>(pinnedIds.size)
        val resolved = ArrayList<PinnedCardItem>(pinnedIds.size)

        for (rawId in pinnedIds) {
            val id = rawId.trim()
            if (id.isEmpty() || !seen.add(id)) continue

            val liveMatch = findMatch(liveById, id)
            val cachedMatch = findMatch(cached, id)
            val chosen = mergeMetadata(id, liveMatch, cachedMatch)
            if (chosen != null) {
                resolved += chosen
            }
        }
        return resolved
    }

    internal fun clearForTest() {
        synchronized(lock) {
            prefs = null
            _entries.value = emptyMap()
        }
    }

    private fun findMatch(source: Map<String, PinnedCardItem>, id: String): PinnedCardItem? {
        source[id]?.let { return it }
        val normalized = id.removePrefix("VL")
        if (normalized == id && !id.startsWith("PL") && id != "LM") return null
        val altKey = if (id.startsWith("VL")) normalized else "VL$id"
        return source[altKey]
    }

    private fun mergeMetadata(
        requestedId: String,
        live: PinnedCardItem?,
        cached: PinnedCardItem?,
    ): PinnedCardItem? {
        if (live == null && cached == null) return null
        if (live != null && cached == null) return live.copy(browseId = requestedId)
        if (live == null && cached != null) return cached.copy(browseId = requestedId)
        val l = live!!
        val c = cached!!
        return PinnedCardItem(
            browseId = requestedId,
            title = l.title.ifBlank { c.title },
            subtitle = l.subtitle.ifBlank { c.subtitle },
            thumbnailUrl = l.thumbnailUrl ?: c.thumbnailUrl,
            type = if (l.type != BrowseType.OTHER) l.type else c.type,
        )
    }

    private fun inferBrowseType(browseId: String): BrowseType = when {
        browseId.startsWith("MPREb") || browseId.startsWith("OLAK") -> BrowseType.ALBUM
        browseId.startsWith("UC") -> BrowseType.ARTIST
        browseId.startsWith("VL") ||
            browseId.startsWith("PL") ||
            browseId.startsWith("RD") ||
            browseId == "LM" -> BrowseType.PLAYLIST
        else -> BrowseType.PLAYLIST
    }

    private fun persistLocked(map: Map<String, PinnedCardItem>) {
        val sp = prefs ?: return
        sp.edit().putString(KEY_ENTRIES, encodeEntries(map.values)).apply()
    }

    internal fun encodeEntries(items: Collection<PinnedCardItem>): String =
        items.joinToString("\n") { item ->
            listOf(
                escapeField(item.browseId),
                escapeField(item.title),
                escapeField(item.subtitle),
                escapeField(item.thumbnailUrl.orEmpty()),
                item.type.name,
            ).joinToString("|")
        }

    internal fun decodeEntries(raw: String?): Map<String, PinnedCardItem> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, PinnedCardItem>()
        for (line in raw.split("\n")) {
            if (line.isBlank()) continue
            val parts = splitUnescapedPipe(line)
            if (parts.size < 5) continue
            val browseId = unescapeField(parts[0])
            val title = unescapeField(parts[1])
            if (browseId.isBlank() || title.isBlank()) continue
            val subtitle = unescapeField(parts[2])
            val thumbnailUrl = unescapeField(parts[3]).takeIf { it.isNotEmpty() }
            val type = BrowseType.entries.firstOrNull { it.name == parts[4] } ?: BrowseType.PLAYLIST
            result[browseId] = PinnedCardItem(
                browseId = browseId,
                title = title,
                subtitle = subtitle,
                thumbnailUrl = thumbnailUrl,
                type = type,
            )
        }
        return result
    }

    private fun escapeField(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '|' -> append("\\p")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                else -> append(ch)
            }
        }
    }

    private fun unescapeField(value: String): String = buildString(value.length) {
        var i = 0
        while (i < value.length) {
            val ch = value[i]
            if (ch == '\\' && i + 1 < value.length) {
                when (value[i + 1]) {
                    '\\' -> append('\\')
                    'p' -> append('|')
                    'n' -> append('\n')
                    'r' -> append('\r')
                    else -> append(value[i + 1])
                }
                i += 2
            } else {
                append(ch)
                i += 1
            }
        }
    }

    private fun splitUnescapedPipe(line: String): List<String> {
        val fields = ArrayList<String>(5)
        val current = StringBuilder()
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (ch == '\\' && i + 1 < line.length) {
                current.append(ch).append(line[i + 1])
                i += 2
            } else if (ch == '|') {
                fields += current.toString()
                current.clear()
                i += 1
            } else {
                current.append(ch)
                i += 1
            }
        }
        fields += current.toString()
        return fields
    }
}
