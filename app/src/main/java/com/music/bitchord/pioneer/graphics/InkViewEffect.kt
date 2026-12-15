package com.music.bitchord.pioneer.graphics

import android.graphics.RenderEffect as PlatformRenderEffect
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import com.music.bitchord.pioneer.PioneerFlags
import java.lang.ref.WeakReference

/**
 * View-level handle that applies or clears the Phase 2.1 INK AGSL [PlatformRenderEffect]
 * on an Android [View] (such as a `TextureView` hosting live Canvas video).
 *
 * On API < 33, emulated GPUs, driver failure, or when INK is disabled for the target surface,
 * [applyTo] and [clear] are safe no-ops (clearing only if this handle previously applied an effect).
 */
@Stable
class InkViewEffectHandle internal constructor(
    private val controllerProvider: Any?,
) {
    private var isActive: Boolean = false
    private var modeId: Float = 0f
    private var bayerSize: Float = 4f
    private var dotShapeId: Float = 0f
    private var dotScale: Float = InkUniformConfig.DEFAULT_DOT_SCALE
    private var contrast: Float = InkUniformConfig.DEFAULT_CONTRAST
    private var threshold: Float = InkUniformConfig.DEFAULT_THRESHOLD
    private var primaryArgb: Int = InkVisualState.DEFAULT_PRIMARY_ARGB
    private var backgroundArgb: Int = InkVisualState.DEFAULT_BACKGROUND_ARGB
    private var preserveSourceColor: Float = 0f
    private var intensity: Float = 0f
    private var revealCodeId: Float = InkRevealRegistry.SHADER_CODE_NONE
    private var progressProvider: () -> Float = { 1f }
    private var audioEnergyProvider: () -> Float = { 0f }

    private var attachedViewRef: WeakReference<View>? = null
    private var layoutListener: View.OnLayoutChangeListener? = null
    private var hasAppliedEffect: Boolean = false
    private var lastAppliedEffect: Any? = null
    private var lastInnerEffect: Any? = null

    /** Whether INK filtering is currently active for this surface on this device. */
    val isEnabled: Boolean
        get() = isActive && controllerProvider != null && !inkShaderDriverFailed

    internal fun updateParams(
        isActive: Boolean,
        modeId: Float,
        bayerSize: Float,
        dotShapeId: Float,
        dotScale: Float,
        contrast: Float,
        threshold: Float,
        primaryArgb: Int,
        backgroundArgb: Int,
        preserveSourceColor: Float,
        intensity: Float,
        revealCodeId: Float,
        progressProvider: () -> Float,
        audioEnergyProvider: () -> Float,
    ) {
        this.isActive = isActive
        this.modeId = modeId
        this.bayerSize = bayerSize
        this.dotShapeId = dotShapeId
        this.dotScale = dotScale
        this.contrast = contrast
        this.threshold = threshold
        this.primaryArgb = primaryArgb
        this.backgroundArgb = backgroundArgb
        this.preserveSourceColor = preserveSourceColor
        this.intensity = intensity
        this.revealCodeId = revealCodeId
        this.progressProvider = progressProvider
        this.audioEnergyProvider = audioEnergyProvider
    }

    /**
     * Applies the INK `RuntimeShader` [PlatformRenderEffect] to [view] on API 33+ when active,
     * and attaches a layout-change listener so `TextureView` size changes automatically update
     * `uResolution` and re-apply the effect. No-op when unsupported or disabled.
     */
    fun applyTo(view: View) {
        applyToInternal(view = view, innerEffect = null)
    }

    /**
     * Overload that chains the INK shader effect over an existing [innerEffect] (for example,
     * `CanvasArtworkPlayer` bottom-fade or `LiveAutoMixMask`) via `RenderEffect.createChainEffect`
     * so neither effect clobbers the other.
     */
    @RequiresApi(Build.VERSION_CODES.S)
    fun applyTo(view: View, innerEffect: PlatformRenderEffect?) {
        applyToInternal(view = view, innerEffect = innerEffect)
    }

    /**
     * Builds the raw INK [PlatformRenderEffect] for the given pixel dimensions, or returns `null`
     * if INK is inactive/unsupported or dimensions are non-positive.
     */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun buildPlatformEffect(width: Float, height: Float): PlatformRenderEffect? {
        if (!isEnabled) return null
        val controller = controllerProvider as? InkShaderController ?: return null
        return controller.platformEffectFor(
            width = width,
            height = height,
            modeId = modeId,
            bayerSize = bayerSize,
            dotShapeId = dotShapeId,
            dotScale = dotScale,
            contrast = contrast,
            threshold = threshold,
            primaryArgb = primaryArgb,
            backgroundArgb = backgroundArgb,
            preserveSourceColor = preserveSourceColor,
            intensity = intensity,
            revealCodeId = revealCodeId,
            progress = progressProvider(),
            audioEnergy = audioEnergyProvider(),
        )
    }

    /**
     * Detaches the size-change listener and removes any INK [PlatformRenderEffect] applied by
     * this handle from [view]. No-op if this handle never applied an effect to [view].
     */
    fun clear(view: View) {
        detachListener(view)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            hasAppliedEffect &&
            attachedViewRef?.get() === view
        ) {
            InkViewEffectApi33.restore(view, null)
        }
        if (attachedViewRef?.get() === view) {
            attachedViewRef = null
            hasAppliedEffect = false
            lastAppliedEffect = null
            lastInnerEffect = null
        }
    }

    internal fun clearIfAttached() {
        val view = attachedViewRef?.get()
        if (view != null) {
            clear(view)
        } else {
            attachedViewRef = null
            layoutListener = null
            hasAppliedEffect = false
            lastAppliedEffect = null
            lastInnerEffect = null
        }
    }

    internal fun refreshIfAttached() {
        val view = attachedViewRef?.get() ?: return
        applyToInternal(view = view, innerEffect = lastInnerEffect)
    }

    private fun applyToInternal(view: View, innerEffect: Any?) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return
        }
        val prevView = attachedViewRef?.get()
        if (prevView != null && prevView !== view) {
            detachListener(prevView)
            if (hasAppliedEffect) {
                InkViewEffectApi33.restore(prevView, null)
            }
            hasAppliedEffect = false
            lastAppliedEffect = null
        }

        if (!isEnabled) {
            val restored = innerEffect as? PlatformRenderEffect
            if (hasAppliedEffect || (restored != null && restored !== lastAppliedEffect)) {
                InkViewEffectApi33.restore(view, restored)
                lastAppliedEffect = restored
                hasAppliedEffect = false
            }
            detachListener(view)
            if (restored != null) {
                attachedViewRef = WeakReference(view)
                lastInnerEffect = restored
            } else if (attachedViewRef?.get() === view) {
                attachedViewRef = null
                lastInnerEffect = null
                lastAppliedEffect = null
            }
            return
        }

        attachedViewRef = WeakReference(view)
        lastInnerEffect = innerEffect
        ensureLayoutListener(view)
        InkViewEffectApi33.apply(this, view, innerEffect as? PlatformRenderEffect)
    }

    private fun ensureLayoutListener(view: View) {
        if (layoutListener != null) return
        val listener = View.OnLayoutChangeListener { changedView, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            val newW = right - left
            val newH = bottom - top
            val oldW = oldRight - oldLeft
            val oldH = oldBottom - oldTop
            if ((newW != oldW || newH != oldH) && newW > 0 && newH > 0) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    InkViewEffectApi33.apply(
                        this,
                        changedView,
                        lastInnerEffect as? PlatformRenderEffect,
                    )
                }
            }
        }
        layoutListener = listener
        view.addOnLayoutChangeListener(listener)
    }

    private fun detachListener(view: View) {
        val listener = layoutListener ?: return
        view.removeOnLayoutChangeListener(listener)
        layoutListener = null
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private object InkViewEffectApi33 {
        fun restore(view: View, innerEffect: PlatformRenderEffect?) {
            view.setRenderEffect(innerEffect)
        }

        fun apply(handle: InkViewEffectHandle, view: View, innerEffect: PlatformRenderEffect?) {
            val width = view.width.toFloat()
            val height = view.height.toFloat()
            if (width <= 0f || height <= 0f) return

            val inkEffect = handle.buildPlatformEffect(width, height)
            if (inkEffect == null) {
                if (handle.hasAppliedEffect) {
                    view.setRenderEffect(innerEffect)
                    handle.lastAppliedEffect = innerEffect
                    handle.hasAppliedEffect = false
                }
                return
            }

            val finalEffect = if (innerEffect != null) {
                runCatching { PlatformRenderEffect.createChainEffect(inkEffect, innerEffect) }
                    .getOrElse { inkEffect }
            } else {
                inkEffect
            }

            if (!handle.hasAppliedEffect || finalEffect !== handle.lastAppliedEffect) {
                view.setRenderEffect(finalEffect)
                handle.lastAppliedEffect = finalEffect
                handle.hasAppliedEffect = true
            }
        }
    }
}

/**
 * Remembers an [InkViewEffectHandle] wired to [InkSettingsStore] and the same API 33+ AGSL
 * [RuntimeShader] + dirty-checked uniform pipeline as [Modifier.inkSurface], suitable for
 * Android `View` / `TextureView` surfaces such as live Canvas video playback.
 */
@Composable
fun rememberInkViewEffect(
    surface: InkSurface,
    revealKey: Any?,
    dynamicPrimaryArgb: Int?,
    dynamicBackgroundArgb: Int?,
): InkViewEffectHandle {
    val agslCapable = PioneerFlags.enableInkShaders &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        InkShaderCapabilities.isAgslSupported() &&
        !inkShaderDriverFailed

    val storedState by InkSettingsStore.state.collectAsState()
    val effectiveState = storedState.clamped()
    val uniformConfig = effectiveState.toUniformConfig()
    val active = agslCapable && effectiveState.isEnabledFor(surface) && uniformConfig.isActive

    val density = LocalDensity.current.density
    val deviceCellScale = InkUniformConfig.resolveDeviceCellSizePx(uniformConfig.dotScale, density)
    val (primaryArgb, backgroundArgb) = effectiveState.resolveDuotoneColors(
        dynamicPrimaryArgb = dynamicPrimaryArgb,
        dynamicBackgroundArgb = dynamicBackgroundArgb,
    )
    // Dynamic Art always preserves full source artwork colors on the art surface itself.
    val preserveSourceColor = if (effectiveState.colorMode == InkColorMode.DYNAMIC_PALETTE) {
        1f
    } else {
        0f
    }
    val revealCodeId = InkRevealRegistry.findByStyle(effectiveState.revealStyle)?.shaderCodeId
        ?: InkRevealRegistry.SHADER_CODE_NONE

    val revealState = rememberInkRevealState(
        revealKey = if (active) revealKey else null,
        isLoaded = true,
        revealStyle = effectiveState.revealStyle,
        revealDurationMs = effectiveState.revealDurationMs,
    )

    val audioReactiveActive = active && effectiveState.audioReactive &&
        (surface == InkSurface.PLAYER_BACKGROUND || surface == InkSurface.COVER)
    val audioEnergyProvider = rememberInkAudioEnergyProvider(active = audioReactiveActive)

    val controller = remember(agslCapable) {
        if (agslCapable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            createInkShaderController()
        } else {
            null
        }
    }

    val handle = remember(controller) { InkViewEffectHandle(controller) }

    handle.updateParams(
        isActive = active,
        modeId = uniformConfig.mode.shaderModeId,
        bayerSize = uniformConfig.bayerSize.dimension.toFloat(),
        dotShapeId = effectiveState.dotShape.shaderShapeId,
        dotScale = deviceCellScale,
        contrast = uniformConfig.contrast,
        threshold = uniformConfig.threshold,
        primaryArgb = primaryArgb,
        backgroundArgb = backgroundArgb,
        preserveSourceColor = preserveSourceColor,
        intensity = uniformConfig.intensity,
        revealCodeId = revealCodeId,
        progressProvider = revealState.progressProvider,
        audioEnergyProvider = audioEnergyProvider,
    )

    SideEffect {
        handle.refreshIfAttached()
    }

    LaunchedEffect(handle, active, revealKey, effectiveState.revealStyle, audioReactiveActive) {
        if (!active) return@LaunchedEffect
        snapshotFlow { revealState.progressProvider() to audioEnergyProvider() }
            .collect { handle.refreshIfAttached() }
    }

    DisposableEffect(handle) {
        onDispose {
            handle.clearIfAttached()
        }
    }

    return handle
}
