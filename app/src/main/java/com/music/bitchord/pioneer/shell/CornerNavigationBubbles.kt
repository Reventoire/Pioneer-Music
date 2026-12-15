package com.music.bitchord.pioneer.shell

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.ui.components.NAV_BAR_LIFT
import com.music.bitchord.ui.components.PAGE_GUTTER
import com.music.bitchord.ui.components.floatingBarInsets
import com.music.bitchord.ui.components.optimizedHazeEffect
import com.music.bitchord.ui.haptics.Haptic
import com.music.bitchord.ui.haptics.rememberHaptics
import com.music.bitchord.ui.icons.BitChordIcons
import com.music.bitchord.ui.theme.LocalDuotoneTheme
import com.music.bitchord.ui.theme.LocalIsAmoled
import com.music.bitchord.ui.theme.adaptiveCircleShape
import com.music.bitchord.ui.theme.drawDitherFill
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials
import kotlin.math.abs

/**
 * Vertical clearance reserved by the corner navigation bubble row above [floatingBarInsets],
 * used by `MainActivity` to float [com.music.bitchord.ui.components.MiniPlayer] cleanly above
 * the corner bubbles without overlapping or cramping.
 */
val CornerBubbleOverlayHeight = 52.dp

private val CORNER_BUBBLE_SIZE = 52.dp
private val CORNER_BUBBLE_GAP = 10.dp
private val CORNER_BUBBLE_ICON_SIZE = 24.dp

/**
 * Floating frosted bubbles anchored to the bottom-left and bottom-right corners showing the
 * original [BitChordIcons] of the adjacent hub on either side, with optional [centerContent]
 * (e.g. an inline `MiniPlayer`) placed horizontally between them at the same `52.dp` height.
 */
@Composable
fun CornerNavigationBubbles(
    leftHub: PioneerHub?,
    rightHub: PioneerHub?,
    pagerOffsetFraction: Float = 0f,
    hazeState: HazeState,
    onSelectHub: (PioneerHub) -> Unit,
    modifier: Modifier = Modifier,
    centerContent: (@Composable RowScope.() -> Unit)? = null,
) {
    val clampedOffset = pagerOffsetFraction.coerceIn(-1f, 1f)
    val dragStrength = abs(clampedOffset)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(floatingBarInsets)
            .padding(
                start = PAGE_GUTTER,
                end = PAGE_GUTTER,
                bottom = NAV_BAR_LIFT,
            )
            .height(CORNER_BUBBLE_SIZE),
        horizontalArrangement = Arrangement.spacedBy(CORNER_BUBBLE_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left corner bubble
        val leftInteractiveScale = when {
            leftHub == null -> 0.72f
            clampedOffset < 0f -> 1f + 0.08f * dragStrength
            clampedOffset > 0f -> 1f - 0.12f * dragStrength
            else -> 1f
        }
        val leftInteractiveAlpha = when {
            leftHub == null -> 0f
            clampedOffset > 0f -> (1f - 0.35f * dragStrength).coerceIn(0f, 1f)
            else -> 1f
        }
        CornerBubbleButton(
            hub = leftHub,
            targetScale = leftInteractiveScale,
            targetAlpha = leftInteractiveAlpha,
            hazeState = hazeState,
            onSelectHub = onSelectHub,
        )

        if (centerContent != null) {
            centerContent()
        } else {
            Spacer(Modifier.weight(1f))
        }

        // Right corner bubble
        val rightInteractiveScale = when {
            rightHub == null -> 0.72f
            clampedOffset > 0f -> 1f + 0.08f * dragStrength
            clampedOffset < 0f -> 1f - 0.12f * dragStrength
            else -> 1f
        }
        val rightInteractiveAlpha = when {
            rightHub == null -> 0f
            clampedOffset < 0f -> (1f - 0.35f * dragStrength).coerceIn(0f, 1f)
            else -> 1f
        }
        CornerBubbleButton(
            hub = rightHub,
            targetScale = rightInteractiveScale,
            targetAlpha = rightInteractiveAlpha,
            hazeState = hazeState,
            onSelectHub = onSelectHub,
        )
    }
}

@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
private fun CornerBubbleButton(
    hub: PioneerHub?,
    targetScale: Float,
    targetAlpha: Float,
    hazeState: HazeState,
    onSelectHub: (PioneerHub) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceDynamicBlur by AppSettings.reduceDynamicBlur.collectAsStateWithLifecycle()
    val reduceAnimation by AppSettings.reduceAnimation.collectAsStateWithLifecycle()
    val isAmoled = LocalIsAmoled.current
    val bubbleShape = adaptiveCircleShape()
    val haptics = rememberHaptics()

    val animSpec = if (reduceAnimation) snap<Float>() else spring(dampingRatio = 0.75f, stiffness = 360f)
    val scale by animateFloatAsState(targetValue = targetScale, animationSpec = animSpec, label = "bubbleScale")
    val alpha by animateFloatAsState(targetValue = targetAlpha, animationSpec = animSpec, label = "bubbleAlpha")

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = if (reduceAnimation) snap() else spring(stiffness = 700f),
        label = "bubblePress",
    )

    var lastHub by remember { mutableStateOf(hub) }
    if (hub != null) {
        lastHub = hub
    }
    val displayHub = hub ?: lastHub

    if (alpha <= 0.01f && hub == null) return

    val duotone = LocalDuotoneTheme.current
    val surfaceColor = when {
        duotone.isCustomTheme -> duotone.background
        isAmoled -> Color.Black
        else -> MaterialTheme.colorScheme.surface
    }
    val iconTint = if (duotone.isCustomTheme) duotone.primary else MaterialTheme.colorScheme.onBackground
    val borderColor = if (duotone.isCustomTheme) duotone.primary else duotone.primary.copy(alpha = 0.75f)

    Box(
        modifier = modifier
            .graphicsLayer {
                val combined = scale * pressScale
                scaleX = combined
                scaleY = combined
                this.alpha = alpha
            }
            .size(CORNER_BUBBLE_SIZE)
            .clip(bubbleShape)
            .then(
                when {
                    duotone.isCustomTheme || isAmoled || reduceDynamicBlur -> Modifier.drawBehind {
                        drawDitherFill(
                            inkColor = duotone.primary,
                            paperColor = surfaceColor,
                            tone = 0.12f,
                            cellSize = 2.dp,
                        )
                    }
                    else -> Modifier.optimizedHazeEffect(
                        state = hazeState,
                        style = HazeMaterials.regular(surfaceColor),
                    )
                },
            )
            .border(if (isAmoled || duotone.isCustomTheme) 1.25.dp else 1.dp, borderColor, bubbleShape)
            .clickable(
                enabled = hub != null,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    val target = hub ?: return@clickable
                    haptics.play(Haptic.Select)
                    onSelectHub(target)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (displayHub != null) {
            Icon(
                imageVector = displayHub.cornerIcon(),
                contentDescription = displayHub.cornerDescription(),
                tint = iconTint,
                modifier = Modifier.size(CORNER_BUBBLE_ICON_SIZE),
            )
        }
    }
}

private fun PioneerHub.cornerIcon(): ImageVector = when (this) {
    PioneerHub.DISCOVER -> BitChordIcons.TabExplore
    PioneerHub.HOME -> BitChordIcons.Home
    PioneerHub.LIBRARY -> BitChordIcons.TabLibrary
}

private fun PioneerHub.cornerDescription(): String = when (this) {
    PioneerHub.DISCOVER -> "Explore & Search"
    PioneerHub.HOME -> "Home"
    PioneerHub.LIBRARY -> "Library"
}
