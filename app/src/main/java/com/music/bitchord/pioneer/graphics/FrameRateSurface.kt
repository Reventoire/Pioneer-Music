package com.music.bitchord.pioneer.graphics

import androidx.compose.ui.FrameRateCategory
import androidx.compose.ui.Modifier
import androidx.compose.ui.preferredFrameRate

/**
 * Requests high-refresh-rate frame pacing for an actively animating or
 * scrolling Compose surface (e.g., player canvases, primary feeds, swipe
 * containers) without introducing per-frame allocations.
 *
 * Uses Compose UI's node-based [preferredFrameRate] modifier
 * (`FrameRateModifierNode`), which applies [FrameRateCategory.High] to the
 * underlying graphics layer on attach/update only and performs zero allocations
 * during draw. When [active] is `false`, returns the receiver [Modifier]
 * unchanged so no modifier node is attached.
 *
 * Safe across all API levels down to `minSdk = 26` and compatible with
 * `ComposeUiFlags.isAdaptiveRefreshRateEnabled = false`.
 */
fun Modifier.highRefreshSurface(active: Boolean = true): Modifier =
    if (active) {
        this.preferredFrameRate(FrameRateCategory.High)
    } else {
        this
    }

/**
 * Requests an explicit target refresh rate in Hz (e.g., `165f`) for an active
 * Compose surface when [targetHz] is a finite positive value, falling back to
 * [FrameRateCategory.High] when [targetHz] is non-positive or non-finite.
 * Returns the receiver [Modifier] unchanged when [active] is `false`.
 */
fun Modifier.highRefreshSurface(
    targetHz: Float,
    active: Boolean = true,
): Modifier {
    if (!active) return this
    return if (targetHz.isFinite() && targetHz > 0f) {
        this.preferredFrameRate(targetHz)
    } else {
        this.preferredFrameRate(FrameRateCategory.High)
    }
}
