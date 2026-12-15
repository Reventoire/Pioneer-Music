package com.music.bitchord.ui.performance

import android.view.Display
import kotlin.math.abs
import kotlin.math.roundToInt

private const val MIN_PERFORMANCE_REFRESH_RATE = 50
private const val MAX_REASONABLE_REFRESH_RATE = 240

/**
 * Sentinel refresh-rate preference meaning "automatically pick the display's
 * highest supported same-resolution refresh rate" (e.g., 165Hz on OnePlus 15).
 */
const val REFRESH_RATE_AUTO_MAX = 0

/**
 * Pure value representation of an Android [Display.Mode] for resolution-safe
 * mode selection and JVM unit testing.
 */
data class DisplayModeSpec(
    val modeId: Int,
    val physicalWidth: Int,
    val physicalHeight: Int,
    val refreshRate: Float,
)

/** Refresh rates the current display can actually select, normalized for UI labels. */
fun Display?.supportedPerformanceRefreshRates(): List<Int> {
    val fallback = this?.refreshRate?.roundToInt()?.coerceAtLeast(MIN_PERFORMANCE_REFRESH_RATE) ?: 60
    return this?.supportedModes
        ?.asSequence()
        ?.map { it.refreshRate.roundToInt() }
        ?.filter { it in MIN_PERFORMANCE_REFRESH_RATE..MAX_REASONABLE_REFRESH_RATE }
        ?.distinct()
        ?.sorted()
        ?.toList()
        ?.ifEmpty { listOf(fallback) }
        ?: listOf(fallback)
}

/**
 * Pure helper mapping a saved [preferred] refresh rate onto [supportedRates].
 * [REFRESH_RATE_AUTO_MAX] resolves to the highest supported rate; positive
 * values resolve to the closest supported rate.
 */
internal fun resolvePerformanceRefreshRateFrom(
    supportedRates: List<Int>,
    preferred: Int,
): Int = if (preferred == REFRESH_RATE_AUTO_MAX) {
    supportedRates.maxOrNull() ?: 60
} else {
    supportedRates.minBy { abs(it - preferred) }
}

/**
 * Maps a saved preference to a real mode, including preferences restored on
 * another device. [REFRESH_RATE_AUTO_MAX] resolves to [highestSupportedRefreshRate]
 * so fresh installs never downgrade to the panel's lowest rate when Settings reads it.
 */
fun Display?.resolvePerformanceRefreshRate(preferred: Int): Int =
    if (preferred == REFRESH_RATE_AUTO_MAX) {
        highestSupportedRefreshRate()
    } else {
        resolvePerformanceRefreshRateFrom(supportedPerformanceRefreshRates(), preferred)
    }

/**
 * Returns the highest valid refresh rate (within 50..240Hz) from [rates],
 * falling back to [fallbackHz] (clamped to at least 50Hz) when none qualify.
 */
internal fun highestSupportedRefreshRateFrom(
    rates: Collection<Float>,
    fallbackHz: Int = 60,
): Int = rates
    .asSequence()
    .filter { it.isFinite() }
    .map { it.roundToInt() }
    .filter { it in MIN_PERFORMANCE_REFRESH_RATE..MAX_REASONABLE_REFRESH_RATE }
    .maxOrNull()
    ?: fallbackHz.coerceAtLeast(MIN_PERFORMANCE_REFRESH_RATE)

/**
 * Selects the mode ID closest to [targetHz] strictly among modes whose physical
 * dimensions match [currentWidth] x [currentHeight], so screen resolution is
 * never altered. Ties in distance to [targetHz] break in favor of the higher
 * refresh rate.
 */
internal fun selectBestDisplayModeId(
    modes: Collection<DisplayModeSpec>,
    currentWidth: Int,
    currentHeight: Int,
    targetHz: Int,
): Int? {
    if (currentWidth <= 0 || currentHeight <= 0 || targetHz <= 0) return null
    val target = targetHz.toFloat()
    return modes
        .asSequence()
        .filter { mode ->
            mode.physicalWidth == currentWidth &&
                mode.physicalHeight == currentHeight &&
                mode.refreshRate.isFinite() &&
                mode.refreshRate.roundToInt() in MIN_PERFORMANCE_REFRESH_RATE..MAX_REASONABLE_REFRESH_RATE
        }
        .minWithOrNull(
            compareBy<DisplayModeSpec>(
                { abs(it.refreshRate - target) },
                { -it.refreshRate },
            ),
        )
        ?.modeId
}

/**
 * Returns the highest supported refresh rate (within 50..240Hz) at the active
 * physical resolution, falling back across all supported modes or the current
 * display refresh rate (minimum 50Hz, default 60Hz) when unavailable.
 */
fun Display?.highestSupportedRefreshRate(): Int {
    val fallback = this?.refreshRate
        ?.takeIf { it.isFinite() }
        ?.roundToInt()
        ?.coerceAtLeast(MIN_PERFORMANCE_REFRESH_RATE)
        ?: 60
    val modes = this?.supportedModes ?: return fallback
    val activeMode = this.mode
    val sameResolutionRates = if (activeMode != null) {
        modes
            .filter {
                it.physicalWidth == activeMode.physicalWidth &&
                    it.physicalHeight == activeMode.physicalHeight
            }
            .map { it.refreshRate }
    } else {
        emptyList()
    }
    val candidateRates = sameResolutionRates.ifEmpty { modes.map { it.refreshRate } }
    return highestSupportedRefreshRateFrom(candidateRates, fallbackHz = fallback)
}

/**
 * Finds the [Display.Mode] matching the active physical resolution whose
 * refresh rate is closest to [targetHz] (breaking ties toward higher Hz).
 * Returns `null` if the display or active mode is unavailable, or if no
 * same-resolution mode qualifies.
 */
fun Display?.bestDisplayModeForRefreshRate(targetHz: Int): Display.Mode? {
    val display = this ?: return null
    val currentMode = display.mode ?: return null
    val modes = display.supportedModes ?: return null
    if (modes.isEmpty()) return null
    val effectiveTargetHz = if (targetHz == REFRESH_RATE_AUTO_MAX) {
        display.highestSupportedRefreshRate()
    } else {
        targetHz
    }
    val specs = modes.map { mode ->
        DisplayModeSpec(
            modeId = mode.modeId,
            physicalWidth = mode.physicalWidth,
            physicalHeight = mode.physicalHeight,
            refreshRate = mode.refreshRate,
        )
    }
    val selectedId = selectBestDisplayModeId(
        modes = specs,
        currentWidth = currentMode.physicalWidth,
        currentHeight = currentMode.physicalHeight,
        targetHz = effectiveTargetHz,
    ) ?: return null
    return modes.firstOrNull { it.modeId == selectedId }
}
