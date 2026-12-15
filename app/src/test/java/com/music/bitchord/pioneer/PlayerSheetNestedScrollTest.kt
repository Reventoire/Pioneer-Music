package com.music.bitchord.pioneer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.music.bitchord.pioneer.gesture.PlayerSheetNestedScrollHandler
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerSheetNestedScrollTest {

    @Test
    fun `pulling down at top of expanded sheet list hands off and consumes fling velocity`() = runTest {
        var expanded = true
        val drags = mutableListOf<Float>()
        val releases = mutableListOf<Float>()

        val handler = PlayerSheetNestedScrollHandler(
            isSheetExpanded = { expanded },
            canPullUpFromCollapsed = { !expanded },
            onDragSheet = { drags += it },
            onReleaseSheet = { releases += it },
        )

        // Normal upward/downward list scroll inside sheet leaves nothing in onPostScroll
        assertEquals(Offset.Zero, handler.onPreScroll(Offset(0f, 40f), NestedScrollSource.UserInput))
        assertEquals(Offset.Zero, handler.onPostScroll(Offset(0f, 40f), Offset.Zero, NestedScrollSource.UserInput))
        assertFalse(handler.isSheetDragActive)

        // List hits top: remaining positive deltaY hands off to sheet collapse
        val post1 = handler.onPostScroll(Offset(0f, 10f), Offset(0f, 45f), NestedScrollSource.UserInput)
        assertEquals(Offset(0f, 45f), post1)
        assertTrue(handler.isSheetDragActive)

        // Subsequent downward drag is intercepted in onPreScroll so the list stays pinned at top
        val pre2 = handler.onPreScroll(Offset(0f, 30f), NestedScrollSource.UserInput)
        assertEquals(Offset(0f, 30f), pre2)

        // User reverses upward slightly (-20f): sheet reclaims it in onPreScroll without list stutter
        val preReverse = handler.onPreScroll(Offset(0f, -20f), NestedScrollSource.UserInput)
        assertEquals(Offset(0f, -20f), preReverse)
        assertTrue(handler.isSheetDragActive)

        // Release fling consumes velocity and notifies onReleaseSheet once
        val consumedFling = handler.onPreFling(Velocity(0f, 950f))
        assertEquals(Velocity(0f, 950f), consumedFling)
        assertFalse(handler.isSheetDragActive)
        assertEquals(Velocity.Zero, handler.onPostFling(consumedFling, Velocity.Zero))

        assertEquals(listOf(45f, 30f, -20f), drags)
        assertEquals(listOf(950f), releases)
    }

    @Test
    fun `reversing past zero collapse distance releases preScroll back to inner list`() = runTest {
        val drags = mutableListOf<Float>()
        val releases = mutableListOf<Float>()
        val handler = PlayerSheetNestedScrollHandler(
            isSheetExpanded = { true },
            canPullUpFromCollapsed = { false },
            onDragSheet = { drags += it },
            onReleaseSheet = { releases += it },
        )

        handler.onPostScroll(Offset.Zero, Offset(0f, 25f), NestedScrollSource.UserInput)
        assertTrue(handler.isSheetDragActive)

        // Reverses -60f: only -25f belongs to sheet collapse, leaving -35f for the list
        val reclaimed = handler.onPreScroll(Offset(0f, -60f), NestedScrollSource.UserInput)
        assertEquals(Offset(0f, -25f), reclaimed)
        assertFalse(handler.isSheetDragActive)
        assertEquals(listOf(25f, -25f), drags)

        // Subsequent fling belongs to the inner list, not the sheet
        assertEquals(Velocity.Zero, handler.onPreFling(Velocity(0f, -400f)))
        assertTrue(releases.isEmpty())
    }

    @Test
    fun `dragging up from collapsed state opens sheet and captures jitter until release`() = runTest {
        var expanded = false
        var canPull = true
        val drags = mutableListOf<Float>()
        val releases = mutableListOf<Float>()

        val handler = PlayerSheetNestedScrollHandler(
            isSheetExpanded = { expanded },
            canPullUpFromCollapsed = { canPull },
            onDragSheet = { drags += it },
            onReleaseSheet = { releases += it },
        )

        // Unconsumed upward drag (negative deltaY) initiates pull
        val post1 = handler.onPostScroll(Offset.Zero, Offset(0f, -55f), NestedScrollSource.UserInput)
        assertEquals(Offset(0f, -55f), post1)
        assertTrue(handler.isSheetDragActive)

        // Small downward correction while holding finger stays captured by the sheet pull
        val pre2 = handler.onPreScroll(Offset(0f, 15f), NestedScrollSource.UserInput)
        assertEquals(Offset(0f, 15f), pre2)

        val pre3 = handler.onPreScroll(Offset(0f, -80f), NestedScrollSource.UserInput)
        assertEquals(Offset(0f, -80f), pre3)

        // Release fling hands negative velocity to sheet
        val fling = handler.onPreFling(Velocity(0f, -1800f))
        assertEquals(Velocity(0f, -1800f), fling)
        assertFalse(handler.isSheetDragActive)

        assertEquals(listOf(-55f, 15f, -80f), drags)
        assertEquals(listOf(-1800f), releases)

        // When pull is disabled (e.g. reducePlayerMotion or no song), upward overscroll is ignored
        canPull = false
        assertEquals(Offset.Zero, handler.onPostScroll(Offset.Zero, Offset(0f, -40f), NestedScrollSource.UserInput))
        assertFalse(handler.isSheetDragActive)
    }

    @Test
    fun `inertial SideEffect scrolls never start a sheet drag`() = runTest {
        val drags = mutableListOf<Float>()
        val releases = mutableListOf<Float>()

        val collapsedHandler = PlayerSheetNestedScrollHandler(
            isSheetExpanded = { false },
            canPullUpFromCollapsed = { true },
            onDragSheet = { drags += it },
            onReleaseSheet = { releases += it },
        )
        assertEquals(
            Offset.Zero,
            collapsedHandler.onPostScroll(Offset.Zero, Offset(0f, -120f), NestedScrollSource.SideEffect),
        )
        assertFalse(collapsedHandler.isSheetDragActive)

        val expandedHandler = PlayerSheetNestedScrollHandler(
            isSheetExpanded = { true },
            canPullUpFromCollapsed = { false },
            onDragSheet = { drags += it },
            onReleaseSheet = { releases += it },
        )
        assertEquals(
            Offset.Zero,
            expandedHandler.onPostScroll(Offset(0f, 80f), Offset(0f, 120f), NestedScrollSource.SideEffect),
        )
        assertFalse(expandedHandler.isSheetDragActive)
        assertTrue(drags.isEmpty())
        assertTrue(releases.isEmpty())
    }

    @Test
    fun `expanded sheet defers downward drag to parent M3 SheetState when canCollapseFromExpanded is false`() = runTest {
        val drags = mutableListOf<Float>()
        val releases = mutableListOf<Float>()
        val handler = PlayerSheetNestedScrollHandler(
            isSheetExpanded = { true },
            canPullUpFromCollapsed = { false },
            onDragSheet = { drags += it },
            onReleaseSheet = { releases += it },
            canCollapseFromExpanded = { false },
        )

        assertEquals(Offset.Zero, handler.onPostScroll(Offset.Zero, Offset(0f, 80f), NestedScrollSource.UserInput))
        assertFalse(handler.isSheetDragActive)
        assertEquals(Velocity.Zero, handler.onPreFling(Velocity(0f, 500f)))
        assertTrue(drags.isEmpty())
        assertTrue(releases.isEmpty())
    }
}
