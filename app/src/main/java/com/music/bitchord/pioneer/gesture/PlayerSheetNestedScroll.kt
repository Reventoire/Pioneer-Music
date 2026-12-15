package com.music.bitchord.pioneer.gesture

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import com.music.bitchord.ui.components.MiniPlayerPull
import com.music.bitchord.ui.player.PlayerSheetMotion

/**
 * Pure nested-scroll state machine coordinating vertical lists with the draggable player sheet:
 *
 * - **Expanded sheet -> collapse:** when a vertical list inside the sheet hits its top boundary
 *   under [NestedScrollSource.UserInput] downward drag (`available.y > 0`), remaining delta hands off
 *   to [onDragSheet]. If the user reverses upward without lifting, [onPreScroll] reclaims the
 *   accumulated collapse offset first so the list never scrolls underneath mid-transition.
 * - **Collapsed sheet -> expand:** when [canPullUpFromCollapsed] is `true` and an upward user drag
 *   (`available.y < 0`) reaches the parent unconsumed in [onPostScroll], it transitions into an active
 *   pull and captures subsequent vertical deltas in [onPreScroll] until [onPreFling] / [onPostFling]
 *   hands the release velocity to [onReleaseSheet].
 * - **Inertial flings ([NestedScrollSource.SideEffect]):** never initiate a sheet transition on
 *   their own, preventing list scroll inertia from unexpectedly popping or collapsing the player.
 */
internal class PlayerSheetNestedScrollHandler(
    private val isSheetExpanded: () -> Boolean,
    private val canPullUpFromCollapsed: () -> Boolean,
    private val onDragSheet: (deltaY: Float) -> Unit,
    private val onReleaseSheet: (velocityY: Float) -> Unit,
    private val canCollapseFromExpanded: () -> Boolean = { true },
) : NestedScrollConnection {

    private var draggingFromCollapsed = false
    private var draggingToCollapse = false
    private var collapseDragDistancePx = 0f

    internal val isSheetDragActive: Boolean
        get() = draggingFromCollapsed || draggingToCollapse

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (available.y == 0f) return Offset.Zero

        if (draggingFromCollapsed) {
            if (isSheetExpanded()) {
                draggingFromCollapsed = false
                return Offset.Zero
            }
            onDragSheet(available.y)
            return Offset(0f, available.y)
        }

        if (draggingToCollapse) {
            if (!isSheetExpanded()) {
                draggingToCollapse = false
                collapseDragDistancePx = 0f
                return Offset.Zero
            }
            if (available.y > 0f) {
                collapseDragDistancePx += available.y
                onDragSheet(available.y)
                return Offset(0f, available.y)
            }
            // User reversed upward while partially collapsed: return the sheet toward fully open
            // before letting the inner list consume upward scroll.
            val reclaimY = (-collapseDragDistancePx).coerceAtLeast(available.y)
            if (reclaimY != 0f) {
                collapseDragDistancePx = (collapseDragDistancePx + reclaimY).coerceAtLeast(0f)
                onDragSheet(reclaimY)
            }
            if (collapseDragDistancePx <= 0f) {
                collapseDragDistancePx = 0f
                draggingToCollapse = false
            }
            return Offset(0f, reclaimY)
        }

        return Offset.Zero
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource,
    ): Offset {
        if (source != NestedScrollSource.UserInput || available.y == 0f) {
            return Offset.Zero
        }

        if (isSheetExpanded()) {
            if (available.y > 0f && canCollapseFromExpanded()) {
                draggingToCollapse = true
                collapseDragDistancePx += available.y
                onDragSheet(available.y)
                return Offset(0f, available.y)
            }
            return Offset.Zero
        }

        if (draggingFromCollapsed || (available.y < 0f && canPullUpFromCollapsed())) {
            draggingFromCollapsed = true
            onDragSheet(available.y)
            return Offset(0f, available.y)
        }

        return Offset.Zero
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!isSheetDragActive) return Velocity.Zero
        val releaseY = available.y
        resetDragState()
        onReleaseSheet(releaseY)
        return Velocity(0f, releaseY)
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (!isSheetDragActive) return Velocity.Zero
        val releaseY = available.y
        resetDragState()
        onReleaseSheet(releaseY)
        return Velocity(0f, releaseY)
    }

    private fun resetDragState() {
        draggingFromCollapsed = false
        draggingToCollapse = false
        collapseDragDistancePx = 0f
    }
}

private object NoOpPlayerSheetNestedScrollConnection : NestedScrollConnection

/**
 * Remembers a [NestedScrollConnection] bridging scrollable content with [pull] (`PlayerSheetMotion`)
 * while respecting [isSheetExpanded]. Returns a zero-allocation no-op connection when [pull] is `null`.
 */
@Composable
fun rememberPlayerSheetNestedScrollConnection(
    pull: MiniPlayerPull?,
    isSheetExpanded: () -> Boolean,
): NestedScrollConnection {
    if (pull == null) return NoOpPlayerSheetNestedScrollConnection
    val currentPull by rememberUpdatedState(pull)
    val currentIsExpanded by rememberUpdatedState(isSheetExpanded)
    return remember {
        PlayerSheetNestedScrollHandler(
            isSheetExpanded = { currentIsExpanded() },
            canPullUpFromCollapsed = { currentPull != null && !currentIsExpanded() },
            onDragSheet = { deltaY -> currentPull?.drag(deltaY) },
            onReleaseSheet = { velocityY -> currentPull?.release(velocityY) },
            canCollapseFromExpanded = {
                val target = currentPull
                target != null && (target !is PlayerSheetMotion || target.holding)
            },
        )
    }
}
