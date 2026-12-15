package com.music.bitchord.pioneer.gesture

import android.os.Build
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Locked gesture axis determined by [classifyGestureAxis] once movement crosses touch slop.
 */
enum class GestureAxis {
    UNDECIDED,
    HORIZONTAL,
    VERTICAL,
}

/**
 * Dominant-axis ratio required to lock immediately once touch slop is crossed.
 * A thumb swiping from the bottom or side naturally arcs; 1.5x prevents accidental mis-locks.
 */
const val AXIS_LOCK_BIAS = 1.5f

/**
 * Default pointer slop threshold in dp (~6-8dp per Blueprint Section 4.2) before locking an axis.
 */
const val DEFAULT_TOUCH_SLOP_DP = 7f

/**
 * Classifies an accumulated pointer delta `(dx, dy)` against [slopPx] and [bias].
 *
 * - Returns [GestureAxis.UNDECIDED] until `hypot(dx, dy) >= slopPx`.
 * - Locks [GestureAxis.HORIZONTAL] when `abs(dx) > abs(dy) * bias`.
 * - Locks [GestureAxis.VERTICAL] when `abs(dy) > abs(dx) * bias`.
 * - For ambiguous diagonals in between, holds [GestureAxis.UNDECIDED] up to `slopPx * 1.5f`
 *   and then resolves cleanly to the dominant axis (`HORIZONTAL` on exact tie).
 */
fun classifyGestureAxis(
    dx: Float,
    dy: Float,
    slopPx: Float,
    bias: Float = AXIS_LOCK_BIAS,
): GestureAxis {
    if (!dx.isFinite() || !dy.isFinite()) return GestureAxis.UNDECIDED
    val effectiveSlop = if (slopPx.isFinite()) slopPx.coerceAtLeast(0f) else 0f
    val effectiveBias = if (bias.isFinite() && bias >= 1f) bias else AXIS_LOCK_BIAS
    val distance = hypot(dx, dy)
    if (distance < effectiveSlop) return GestureAxis.UNDECIDED

    val absDx = abs(dx)
    val absDy = abs(dy)
    if (absDx == 0f && absDy == 0f) return GestureAxis.UNDECIDED

    return when {
        absDx > absDy * effectiveBias -> GestureAxis.HORIZONTAL
        absDy > absDx * effectiveBias -> GestureAxis.VERTICAL
        distance < effectiveSlop * 1.5f -> GestureAxis.UNDECIDED
        absDx >= absDy -> GestureAxis.HORIZONTAL
        else -> GestureAxis.VERTICAL
    }
}

/**
 * Returns `true` when [downX] lands inside the left (`< leftInsetPx`) or right
 * (`> viewportWidthPx - rightInsetPx`) system-gesture edge zone, safely clamping invalid/negative bounds.
 */
fun isInSystemGestureEdgeZone(
    downX: Float,
    viewportWidthPx: Float,
    leftInsetPx: Float,
    rightInsetPx: Float,
): Boolean {
    if (!downX.isFinite() || !viewportWidthPx.isFinite() || viewportWidthPx <= 0f) {
        return false
    }
    val safeLeft = if (leftInsetPx.isFinite()) leftInsetPx.coerceIn(0f, viewportWidthPx) else 0f
    val safeRight = if (rightInsetPx.isFinite()) rightInsetPx.coerceIn(0f, viewportWidthPx) else 0f
    val clampedX = downX.coerceIn(0f, viewportWidthPx)
    return clampedX < safeLeft || clampedX > (viewportWidthPx - safeRight)
}

internal fun computeSystemGestureHorizontalInsetsPx(
    rawLeftPx: Int,
    rawRightPx: Int,
    extraBufferPx: Int,
): Pair<Int, Int> {
    val safeBuffer = extraBufferPx.coerceAtLeast(0)
    val left = if (rawLeftPx > 0) rawLeftPx + safeBuffer else 0
    val right = if (rawRightPx > 0) rawRightPx + safeBuffer else 0
    return left to right
}

/**
 * Computes left and right system-gesture edge exclusion widths in pixels from
 * [WindowInsets.systemGestures] plus [extraBufferDp] when edge navigation insets are active.
 */
@Composable
fun rememberSystemGestureHorizontalInsetsPx(extraBufferDp: Dp = 4.dp): Pair<Int, Int> {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val systemGestures = WindowInsets.systemGestures
    val rawLeft = systemGestures.getLeft(density, layoutDirection)
    val rawRight = systemGestures.getRight(density, layoutDirection)
    val bufferPx = with(density) { extraBufferDp.roundToPx().coerceAtLeast(0) }
    return computeSystemGestureHorizontalInsetsPx(rawLeft, rawRight, bufferPx)
}

/**
 * Protects Android predictive-back edge zones on horizontal pagers and swipe surfaces:
 * 1. Registers an interior-only [systemGestureExclusion] rect on API 29+ so the outer
 *    [WindowInsets.systemGestures] edges remain unobstructed for system back gestures.
 * 2. Consumes horizontal drags originating inside [WindowInsets.systemGestures] edges during
 *    [PointerEventPass.Initial] so child pagers/swipes never fight predictive back, while
 *    leaving taps and vertical scrolls near the edges untouched.
 */
@Composable
fun Modifier.systemGestureEdgeExclusion(extraHorizontalBufferDp: Dp = 4.dp): Modifier {
    val (leftInsetPx, rightInsetPx) = rememberSystemGestureHorizontalInsetsPx(extraHorizontalBufferDp)
    val currentLeft by rememberUpdatedState(leftInsetPx)
    val currentRight by rememberUpdatedState(rightInsetPx)
    return this
        .then(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                Modifier.systemGestureExclusion { coordinates ->
                    val width = coordinates.size.width.toFloat()
                    val height = coordinates.size.height.toFloat()
                    val left = currentLeft.toFloat().coerceIn(0f, width)
                    val right = (width - currentRight.toFloat()).coerceIn(left, width)
                    if (right > left && height > 0f) {
                        Rect(left = left, top = 0f, right = right, bottom = height)
                    } else {
                        Rect.Zero
                    }
                }
            } else {
                Modifier
            },
        )
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                val left = currentLeft.toFloat()
                val right = currentRight.toFloat()
                if (left <= 0f && right <= 0f) return@awaitEachGesture
                if (!isInSystemGestureEdgeZone(down.position.x, size.width.toFloat(), left, right)) {
                    return@awaitEachGesture
                }
                val slopPx = viewConfiguration.touchSlop
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id }
                        ?: return@awaitEachGesture
                    if (!change.pressed || change.isConsumed) return@awaitEachGesture
                    val delta = change.position - down.position
                    val distance = hypot(delta.x, delta.y)
                    if (distance < slopPx) continue
                    // Yield vertical scrolls near the edge; claim horizontal edge drags before
                    // child pagers/swipe detectors can start in Main pass.
                    if (abs(delta.y) > abs(delta.x) * AXIS_LOCK_BIAS) {
                        return@awaitEachGesture
                    }
                    if (abs(delta.x) >= abs(delta.y)) {
                        change.consume()
                        break
                    }
                }
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    change.consume()
                }
            }
        }
}

/**
 * Custom `awaitEachGesture` detector with [VelocityTracker] that locks strictly to
 * [GestureAxis.HORIZONTAL] or [GestureAxis.VERTICAL] after [slopDp] (~7dp) using [bias]
 * and consumes pointer events exclusively until release.
 *
 * When [respectSystemGestureEdges] is `true`, horizontal drags starting within
 * `[edgeLeftPx, viewportWidth - edgeRightPx]` edge bands exit without consuming so system
 * predictive back handles them cleanly.
 */
fun Modifier.strictAxisGesture(
    key: Any? = Unit,
    slopDp: Dp = DEFAULT_TOUCH_SLOP_DP.dp,
    bias: Float = AXIS_LOCK_BIAS,
    respectSystemGestureEdges: Boolean = true,
    edgeLeftPx: Float = 0f,
    edgeRightPx: Float = 0f,
    onHorizontalStart: () -> Unit = {},
    onHorizontalDrag: (deltaX: Float) -> Unit = {},
    onHorizontalEnd: (velocityX: Float) -> Unit = {},
    onVerticalStart: () -> Unit = {},
    onVerticalDrag: (deltaY: Float) -> Unit = {},
    onVerticalEnd: (velocityY: Float) -> Unit = {},
): Modifier = pointerInput(
    key,
    slopDp,
    bias,
    respectSystemGestureEdges,
    edgeLeftPx,
    edgeRightPx,
) {
    val slopPx = slopDp.toPx().coerceAtLeast(1f)
    val maxVelocity = viewConfiguration.maximumFlingVelocity
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val pointer = down.id
        val inEdgeZone = respectSystemGestureEdges &&
            isInSystemGestureEdgeZone(down.position.x, size.width.toFloat(), edgeLeftPx, edgeRightPx)

        var slopChange: PointerInputChange? = null
        var lockedAxis = GestureAxis.UNDECIDED
        while (slopChange == null) {
            val change = awaitPointerEvent().changes.firstOrNull { it.id == pointer }
                ?: return@awaitEachGesture
            if (!change.pressed || change.isConsumed) return@awaitEachGesture
            val delta = change.position - down.position
            val axis = classifyGestureAxis(delta.x, delta.y, slopPx, bias)
            if (axis == GestureAxis.UNDECIDED) continue
            if (axis == GestureAxis.HORIZONTAL && inEdgeZone) {
                return@awaitEachGesture
            }
            change.consume()
            lockedAxis = axis
            slopChange = change
        }

        val tracker = VelocityTracker().apply {
            addPointerInputChange(down)
            addPointerInputChange(slopChange)
        }

        when (lockedAxis) {
            GestureAxis.HORIZONTAL -> {
                onHorizontalStart()
                val initialDx = slopChange.position.x - down.position.x
                if (initialDx != 0f) onHorizontalDrag(initialDx)
                val finished = drag(pointer) { change ->
                    val dx = change.positionChange().x
                    change.consume()
                    tracker.addPointerInputChange(change)
                    if (dx != 0f) onHorizontalDrag(dx)
                }
                val vx = if (finished) {
                    tracker.calculateVelocity().x.coerceIn(-maxVelocity, maxVelocity)
                } else {
                    0f
                }
                onHorizontalEnd(vx)
            }
            GestureAxis.VERTICAL -> {
                onVerticalStart()
                val initialDy = slopChange.position.y - down.position.y
                if (initialDy != 0f) onVerticalDrag(initialDy)
                val finished = drag(pointer) { change ->
                    val dy = change.positionChange().y
                    change.consume()
                    tracker.addPointerInputChange(change)
                    if (dy != 0f) onVerticalDrag(dy)
                }
                val vy = if (finished) {
                    tracker.calculateVelocity().y.coerceIn(-maxVelocity, maxVelocity)
                } else {
                    0f
                }
                onVerticalEnd(vy)
            }
            GestureAxis.UNDECIDED -> Unit
        }
    }
}
