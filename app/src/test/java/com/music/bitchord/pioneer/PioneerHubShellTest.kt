package com.music.bitchord.pioneer

import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.HomeShelf
import com.music.bitchord.data.model.KeyedMix
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.pioneer.shell.PinnedCardItem
import com.music.bitchord.pioneer.shell.PinnedItemMetadataStore
import com.music.bitchord.pioneer.shell.PioneerHub
import com.music.bitchord.pioneer.shell.buildHomeGridEntries
import com.music.bitchord.pioneer.shell.computePinnedGridLayout
import com.music.bitchord.pioneer.shell.computeSquareHomeGridLayout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PioneerHubShellTest {

    @Before
    fun setUp() {
        PinnedItemMetadataStore.clearForTest()
    }

    @After
    fun tearDown() {
        PinnedItemMetadataStore.clearForTest()
    }

    // ---- PioneerHub & adjacency ----

    @Test
    fun `default hub is center HOME with expected page indices`() {
        assertEquals(PioneerHub.HOME, PioneerHub.Default)
        assertEquals(0, PioneerHub.DISCOVER.pageIndex)
        assertEquals(1, PioneerHub.HOME.pageIndex)
        assertEquals(2, PioneerHub.LIBRARY.pageIndex)

        assertEquals(PioneerHub.DISCOVER, PioneerHub.fromIndex(0))
        assertEquals(PioneerHub.HOME, PioneerHub.fromIndex(1))
        assertEquals(PioneerHub.LIBRARY, PioneerHub.fromIndex(2))
        assertEquals(PioneerHub.HOME, PioneerHub.fromIndex(-1))
        assertEquals(PioneerHub.HOME, PioneerHub.fromIndex(99))
    }

    @Test
    fun `adjacent hubs match left-discover center-home right-library topology`() {
        assertNull(PioneerHub.DISCOVER.leftAdjacent)
        assertEquals(PioneerHub.HOME, PioneerHub.DISCOVER.rightAdjacent)

        assertEquals(PioneerHub.DISCOVER, PioneerHub.HOME.leftAdjacent)
        assertEquals(PioneerHub.LIBRARY, PioneerHub.HOME.rightAdjacent)

        assertEquals(PioneerHub.HOME, PioneerHub.LIBRARY.leftAdjacent)
        assertNull(PioneerHub.LIBRARY.rightAdjacent)
    }

    // ---- computePinnedGridLayout ----

    @Test
    fun `uses 2 columns for up to 4 items on standard phone width`() {
        for (count in 1..4) {
            val spec = computePinnedGridLayout(
                availableWidthDp = 412f,
                availableHeightDp = 560f,
                itemCount = count,
            )
            assertEquals("itemCount=$count", 2, spec.columns)
            val expectedRows = if (count <= 2) 1 else 2
            assertEquals("itemCount=$count", expectedRows, spec.rows)
            assertEquals(2 * expectedRows, spec.maxVisibleItems)
        }
    }

    @Test
    fun `uses 3 columns for 5 or more items when width is at least 360dp`() {
        val five = computePinnedGridLayout(412f, 560f, itemCount = 5)
        assertEquals(3, five.columns)
        assertEquals(2, five.rows)
        assertEquals(6, five.maxVisibleItems)

        val nine = computePinnedGridLayout(412f, 560f, itemCount = 9)
        assertEquals(3, nine.columns)
        assertEquals(3, nine.rows)
        assertEquals(9, nine.maxVisibleItems)
    }

    @Test
    fun `falls back to 2 columns on narrow widths under 360dp even with many items`() {
        val narrow = computePinnedGridLayout(
            availableWidthDp = 340f,
            availableHeightDp = 560f,
            itemCount = 7,
        )
        assertEquals(2, narrow.columns)
        assertEquals(3, narrow.rows)
        assertEquals(6, narrow.maxVisibleItems)
    }

    @Test
    fun `never overflows available height or width across viewport sizes`() {
        val widths = listOf(320f, 360f, 412f, 600f, 840f)
        val heights = listOf(100f, 220f, 380f, 520f, 700f)
        val counts = listOf(0, 1, 2, 4, 5, 6, 8, 9, 12)
        val margin = 16f
        val spacing = 12f
        val minCardHeight = 128f

        for (w in widths) {
            for (h in heights) {
                for (c in counts) {
                    val spec = computePinnedGridLayout(
                        availableWidthDp = w,
                        availableHeightDp = h,
                        itemCount = c,
                        horizontalMarginDp = margin,
                        spacingDp = spacing,
                        minCardHeightDp = minCardHeight,
                    )
                    val totalHeight = spec.rows * spec.cardHeightDp + (spec.rows - 1) * spacing
                    val totalWidth = spec.columns * spec.cardWidthDp + (spec.columns - 1) * spacing
                    assertTrue(
                        "Height overflowed ($totalHeight > $h) for w=$w h=$h c=$c",
                        totalHeight <= h + 0.05f,
                    )
                    assertTrue(
                        "Width overflowed ($totalWidth > ${w - 2 * margin}) for w=$w h=$h c=$c",
                        totalWidth <= (w - 2f * margin) + 0.05f,
                    )
                    if (h >= minCardHeight && c > 0) {
                        assertTrue(
                            "Card height (${spec.cardHeightDp}) below min ($minCardHeight) for w=$w h=$h c=$c",
                            spec.cardHeightDp + 0.05f >= minCardHeight,
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `short height drops rows so remaining pinned cards page horizontally`() {
        val shortSpec = computePinnedGridLayout(
            availableWidthDp = 412f,
            availableHeightDp = 360f,
            itemCount = 9,
            spacingDp = 12f,
            minCardHeightDp = 128f,
        )
        // 3 rows * 128 + 24 = 408dp > 360dp, so max rows must cap at 2.
        assertEquals(3, shortSpec.columns)
        assertEquals(2, shortSpec.rows)
        assertEquals(6, shortSpec.maxVisibleItems)
        assertEquals(174f, shortSpec.cardHeightDp, 0.05f)
    }

    // ---- PinnedItemMetadataStore ----

    @Test
    fun `store works without init and resolves live and cached metadata in pin order`() {
        PinnedItemMetadataStore.record(
            PinnedCardItem(
                browseId = "MPREb_cached_album",
                title = "Cached Album",
                subtitle = "Cached Artist",
                thumbnailUrl = "https://example.com/cached.jpg",
                type = BrowseType.ALBUM,
            ),
        )
        assertEquals(1, PinnedItemMetadataStore.entries.value.size)

        val libraryShelves = listOf(
            HomeShelf(
                title = "Playlists",
                items = listOf(
                    ShelfItem(
                        title = "Night Drive",
                        subtitle = "Playlist",
                        thumbnailUrl = "https://example.com/pl.jpg",
                        videoId = null,
                        browseId = "VLPL_night",
                    ),
                ),
            ),
        )
        val mixes = listOf(
            KeyedMix(
                item = ShelfItem(
                    title = "My Supermix",
                    subtitle = "Mix",
                    thumbnailUrl = "https://example.com/mix.jpg",
                    videoId = null,
                    browseId = "VLRD_supermix",
                ),
                englishTitle = "My Supermix",
            ),
        )
        val homeShelves = listOf(
            HomeShelf(
                title = "Listen again",
                items = listOf(
                    ShelfItem(
                        title = "Indie Artist",
                        subtitle = "Artist",
                        thumbnailUrl = "https://example.com/artist.jpg",
                        videoId = null,
                        browseId = "UC_artist_1",
                    ),
                ),
            ),
        )
        val downloads = listOf(
            PinnedCardItem(
                browseId = "local:downloads",
                title = "Downloads",
                subtitle = "18 songs",
                type = BrowseType.PLAYLIST,
            ),
        )

        val resolved = PinnedItemMetadataStore.resolvePinnedCards(
            pinnedIds = listOf(
                "VLRD_supermix",
                "MPREb_cached_album",
                "PL_night", // Tests VL-prefix equivalence against "VLPL_night"
                "UC_artist_1",
                "local:downloads",
                "VL_unknown_missing",
            ),
            libraryShelves = libraryShelves,
            mixes = mixes,
            homeShelves = homeShelves,
            downloads = downloads,
        )

        assertEquals(5, resolved.size)
        assertEquals(listOf("VLRD_supermix", "MPREb_cached_album", "PL_night", "UC_artist_1", "local:downloads"), resolved.map { it.browseId })
        assertEquals("My Supermix", resolved[0].title)
        assertEquals(BrowseType.ALBUM, resolved[1].type)
        assertEquals("Night Drive", resolved[2].title)
        assertEquals(BrowseType.ARTIST, resolved[3].type)
        assertEquals("Downloads", resolved[4].title)
    }

    @Test
    fun `encode and decode entries round-trip pipe and backslash characters`() {
        val items = listOf(
            PinnedCardItem(
                browseId = "VLPL|1\\2",
                title = "Rock | Indie\nMix",
                subtitle = "A \\ B",
                thumbnailUrl = "https://example.com/a|b.jpg",
                type = BrowseType.PLAYLIST,
            ),
            PinnedCardItem(
                browseId = "MPREb_2",
                title = "Minimal",
                subtitle = "",
                thumbnailUrl = null,
                type = BrowseType.ALBUM,
            ),
        )
        val encoded = PinnedItemMetadataStore.encodeEntries(items)
        val decoded = PinnedItemMetadataStore.decodeEntries(encoded)
        assertEquals(2, decoded.size)
        assertEquals(items[0], decoded[items[0].browseId])
        assertEquals(items[1], decoded[items[1].browseId])
    }

    // ---- computeSquareHomeGridLayout & buildHomeGridEntries ----

    @Test
    fun `square home grid respects targetRows 2 and 3 without vertical overflow`() {
        val twoRows = computeSquareHomeGridLayout(
            availableWidthDp = 412f,
            availableHeightDp = 560f,
            targetRows = 2,
        )
        assertEquals(2, twoRows.columns)
        assertEquals(2, twoRows.rows)
        assertEquals(4, twoRows.maxVisibleItems)
        assertTrue(twoRows.rows * twoRows.cardHeightDp + 12f <= 560f + 0.05f)

        val threeRows = computeSquareHomeGridLayout(
            availableWidthDp = 412f,
            availableHeightDp = 560f,
            targetRows = 3,
        )
        assertEquals(3, threeRows.columns)
        assertEquals(3, threeRows.rows)
        assertEquals(9, threeRows.maxVisibleItems)
        assertTrue(threeRows.rows * threeRows.cardHeightDp + 24f <= 560f + 0.05f)
    }

    @Test
    fun `buildHomeGridEntries places pinned first and deduplicates For You fill`() {
        val pinned = listOf(
            PinnedCardItem(browseId = "VLPL_1", title = "Pinned 1", type = BrowseType.PLAYLIST),
        )
        val shelves = listOf(
            HomeShelf(
                title = "Quick picks",
                items = listOf(
                    ShelfItem("Pinned Dup", "Playlist", null, null, "PL_1"),
                    ShelfItem("Song A", "Artist A", "https://ex/a.jpg", "vid_a", null),
                    ShelfItem("Album B", "Artist B", "https://ex/b.jpg", null, "MPREb_b"),
                ),
            ),
        )
        val mixes = listOf(
            KeyedMix(
                item = ShelfItem("My Supermix", "Mix", "https://ex/mix.jpg", null, "VLRD_mix"),
                englishTitle = "My Supermix",
            ),
        )

        val entries = buildHomeGridEntries(pinned, shelves, mixes)
        assertEquals(4, entries.size)
        assertTrue(entries[0].isPinned)
        assertEquals("Pinned 1", entries[0].title)
        assertEquals(listOf("Song A", "Album B", "My Supermix"), entries.drop(1).map { it.title })
    }
}
