package com.music.bitchord.pioneer.graphics

import android.graphics.RenderEffect as PlatformRenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlin.math.sin
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import com.music.bitchord.pioneer.PioneerFlags

/**
 * UI-thread driver latch: if a GPU driver rejects the AGSL shader or `RenderEffect`
 * at runtime, stop retrying on subsequent 165Hz frames.
 */
@Volatile
internal var inkShaderDriverFailed: Boolean = false

/**
 * Applies the Phase 2.1 INK AGSL dither, halftone dot, duotone, and reveal shader pipeline
 * to any Compose surface while preserving `minSdk = 26` and 165Hz frame budgets (<= 6.06ms).
 *
 * Behavior & safeguards:
 * - No-op when [PioneerFlags.enableInkShaders] is `false`, API < 33, emulated GPU,
 *   driver failure latched, or [InkVisualState.isEnabledFor] is `false` for [surface].
 * - Anchors pattern cells in device pixels using [InkUniformConfig.resolveDeviceCellSizePx].
 * - Uses [CompositingStrategy.Offscreen] when an effect is active so Compose layers hosting
 *   `AndroidView(TextureView)` capture child view frames inside the `RenderEffect` node.
 * - Caches one [RuntimeShader] per component instance, dirty-checks primitive uniforms before
 *   calling `setFloatUniform`, and reuses the last [RenderEffect] when static (`uProgress >= 1f`
 *   and uniforms unchanged) so idle frames perform zero `RenderEffect` allocations.
 * - Reads animated reveal progress inside the `graphicsLayer` draw/layer phase to avoid
 *   per-frame recompositions during 165Hz transitions.
 */
@Composable
fun Modifier.inkSurface(
    surface: InkSurface,
    revealKey: Any? = null,
    isLoaded: Boolean = true,
    dynamicPrimaryArgb: Int? = null,
    dynamicBackgroundArgb: Int? = null,
    stateOverride: InkVisualState? = null,
    revealProgressOverride: Float? = null,
): Modifier {
    if (!PioneerFlags.enableInkShaders ||
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        !InkShaderCapabilities.isAgslSupported() ||
        inkShaderDriverFailed
    ) {
        return this
    }

    val storedState by InkSettingsStore.state.collectAsState()
    val effectiveState = (stateOverride ?: storedState).clamped()
    if (!effectiveState.isEnabledFor(surface)) {
        return this
    }

    val uniformConfig = effectiveState.toUniformConfig()
    if (!uniformConfig.isActive) {
        return this
    }

    val density = LocalDensity.current.density
    val deviceCellScale = InkUniformConfig.resolveDeviceCellSizePx(uniformConfig.dotScale, density)
    val (primaryArgb, backgroundArgb) = effectiveState.resolveDuotoneColors(
        dynamicPrimaryArgb = dynamicPrimaryArgb,
        dynamicBackgroundArgb = dynamicBackgroundArgb,
    )
    // Dynamic Art always preserves full source artwork colors on the art surface itself;
    // the extracted Material palette is applied to the surrounding UI chrome instead.
    val preserveSourceColor = if (effectiveState.colorMode == InkColorMode.DYNAMIC_PALETTE) {
        1f
    } else {
        0f
    }
    val revealCodeId = InkRevealRegistry.findByStyle(effectiveState.revealStyle)?.shaderCodeId
        ?: InkRevealRegistry.SHADER_CODE_NONE

    val revealState = rememberInkRevealState(
        revealKey = revealKey,
        isLoaded = isLoaded,
        revealStyle = effectiveState.revealStyle,
        revealDurationMs = effectiveState.revealDurationMs,
        revealProgressOverride = revealProgressOverride,
    )

    val audioReactiveActive = effectiveState.audioReactive &&
        (surface == InkSurface.PLAYER_BACKGROUND || surface == InkSurface.COVER)
    val audioEnergyProvider = rememberInkAudioEnergyProvider(active = audioReactiveActive)

    val controller = remember { createInkShaderController() } ?: return this

    return this
        .highRefreshSurface(active = revealState.isAnimating || audioReactiveActive || surface == InkSurface.PLAYER_BACKGROUND)
        .applyInkRenderEffect(
            controller = controller,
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
}

@Composable
internal fun rememberInkAudioEnergyProvider(active: Boolean): () -> Float {
    val energyState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(active) {
        if (!active) {
            energyState.floatValue = 0f
            return@LaunchedEffect
        }
        val startNanos = withInfiniteAnimationFrameNanos { it }
        while (true) {
            withInfiniteAnimationFrameNanos { frameNanos ->
                val sec = (frameNanos - startNanos) / 1_000_000_000.0
                val wave = 0.5 + 0.35 * sin(sec * 3.8) + 0.15 * sin(sec * 7.6)
                energyState.floatValue = wave.toFloat().coerceIn(0f, 1f)
            }
        }
    }
    return { if (active) energyState.floatValue else 0f }
}

internal class InkRevealState(
    val isAnimating: Boolean,
    val progressProvider: () -> Float,
)

@Composable
internal fun rememberInkRevealState(
    revealKey: Any?,
    isLoaded: Boolean,
    revealStyle: InkRevealStyle,
    revealDurationMs: Int,
    revealProgressOverride: Float? = null,
): InkRevealState {
    val shouldAnimateReveal = revealProgressOverride == null &&
        revealKey != null &&
        revealStyle != InkRevealStyle.NONE

    val revealAnim = remember { Animatable(if (shouldAnimateReveal) 0f else 1f) }
    val lastAnimatedKey = remember { mutableStateOf<Any?>(UnsetRevealKey) }

    LaunchedEffect(
        shouldAnimateReveal,
        revealKey,
        isLoaded,
        revealStyle,
        revealDurationMs,
    ) {
        if (!shouldAnimateReveal) {
            lastAnimatedKey.value = revealKey ?: UnsetRevealKey
            if (revealAnim.value != 1f) {
                revealAnim.snapTo(1f)
            }
            return@LaunchedEffect
        }
        if (!isLoaded) {
            revealAnim.snapTo(0f)
            return@LaunchedEffect
        }
        if (lastAnimatedKey.value != revealKey) {
            lastAnimatedKey.value = revealKey
            revealAnim.snapTo(0f)
            revealAnim.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = revealDurationMs,
                    easing = FastOutSlowInEasing,
                ),
            )
        }
    }

    val isAnimating = when {
        revealProgressOverride != null -> revealProgressOverride < 1f
        shouldAnimateReveal -> revealAnim.isRunning || !isLoaded
        else -> false
    }

    val progressProvider: () -> Float = if (revealProgressOverride != null) {
        { revealProgressOverride.coerceIn(0f, 1f) }
    } else if (shouldAnimateReveal) {
        { revealAnim.value.coerceIn(0f, 1f) }
    } else {
        { 1f }
    }

    return InkRevealState(isAnimating = isAnimating, progressProvider = progressProvider)
}

private object UnsetRevealKey

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal fun createInkShaderController(): InkShaderController? =
    runCatching { InkShaderController() }
        .onFailure { inkShaderDriverFailed = true }
        .getOrNull()

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun Modifier.applyInkRenderEffect(
    controller: InkShaderController,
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
): Modifier = this.graphicsLayer {
    val effect = controller.effectFor(
        width = size.width,
        height = size.height,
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
    renderEffect = effect
    if (effect != null) {
        // Ensures AndroidView(TextureView) children composite through this RenderNode.
        compositingStrategy = CompositingStrategy.Offscreen
    }
}

/**
 * Per-component cached [RuntimeShader] and static [RenderEffect] holder.
 *
 * Dirty-checks every primitive uniform so:
 * 1. During active 165Hz reveal transitions, only `uProgress` is uploaded per frame.
 * 2. When static (`uProgress >= 1f` and uniforms unchanged), the cached [RenderEffect]
 *    and [PlatformRenderEffect] are returned directly with zero native or Compose allocations.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class InkShaderController {
    private val shader = RuntimeShader(InkAgslShaders.INK_FILTER_AND_REVEAL_AGSL)

    private var appliedWidth = Float.NaN
    private var appliedHeight = Float.NaN
    private var appliedMode = Float.NaN
    private var appliedBayerSize = Float.NaN
    private var appliedDotShape = Float.NaN
    private var appliedDotScale = Float.NaN
    private var appliedContrast = Float.NaN
    private var appliedThreshold = Float.NaN
    private var appliedPrimaryArgb = 0
    private var primaryInitialized = false
    private var appliedBackgroundArgb = 0
    private var backgroundInitialized = false
    private var appliedPreserveSourceColor = Float.NaN
    private var appliedIntensity = Float.NaN
    private var appliedRevealStyle = Float.NaN
    private var appliedProgress = Float.NaN
    private var appliedAudioEnergy = Float.NaN

    private var cachedPlatformEffect: PlatformRenderEffect? = null
    private var cachedComposeEffect: RenderEffect? = null

    fun platformEffectFor(
        width: Float,
        height: Float,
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
        progress: Float,
        audioEnergy: Float = 0f,
    ): PlatformRenderEffect? {
        if (inkShaderDriverFailed || width <= 0f || height <= 0f) {
            return null
        }

        val clampedProgress = progress.coerceIn(0f, 1f)
        val clampedAudioEnergy = audioEnergy.coerceIn(0f, 1f)
        var dirty = cachedPlatformEffect == null

        return runCatching {
            if (width != appliedWidth || height != appliedHeight) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_RESOLUTION, width, height)
                appliedWidth = width
                appliedHeight = height
                dirty = true
            }
            if (modeId != appliedMode) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_MODE, modeId)
                appliedMode = modeId
                dirty = true
            }
            if (bayerSize != appliedBayerSize) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_BAYER_SIZE, bayerSize)
                appliedBayerSize = bayerSize
                dirty = true
            }
            if (dotShapeId != appliedDotShape) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_DOT_SHAPE, dotShapeId)
                appliedDotShape = dotShapeId
                dirty = true
            }
            if (dotScale != appliedDotScale) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_DOT_SCALE, dotScale)
                appliedDotScale = dotScale
                dirty = true
            }
            if (contrast != appliedContrast) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_CONTRAST, contrast)
                appliedContrast = contrast
                dirty = true
            }
            if (threshold != appliedThreshold) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_THRESHOLD, threshold)
                appliedThreshold = threshold
                dirty = true
            }
            if (!primaryInitialized || primaryArgb != appliedPrimaryArgb) {
                shader.setFloatUniform(
                    InkAgslShaders.UNIFORM_COLOR_PRIMARY,
                    InkAgslShaders.argbRed(primaryArgb),
                    InkAgslShaders.argbGreen(primaryArgb),
                    InkAgslShaders.argbBlue(primaryArgb),
                )
                appliedPrimaryArgb = primaryArgb
                primaryInitialized = true
                dirty = true
            }
            if (!backgroundInitialized || backgroundArgb != appliedBackgroundArgb) {
                shader.setFloatUniform(
                    InkAgslShaders.UNIFORM_COLOR_BACKGROUND,
                    InkAgslShaders.argbRed(backgroundArgb),
                    InkAgslShaders.argbGreen(backgroundArgb),
                    InkAgslShaders.argbBlue(backgroundArgb),
                )
                appliedBackgroundArgb = backgroundArgb
                backgroundInitialized = true
                dirty = true
            }
            if (preserveSourceColor != appliedPreserveSourceColor) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_PRESERVE_SOURCE_COLOR, preserveSourceColor)
                appliedPreserveSourceColor = preserveSourceColor
                dirty = true
            }
            if (intensity != appliedIntensity) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_INTENSITY, intensity)
                appliedIntensity = intensity
                dirty = true
            }
            if (revealCodeId != appliedRevealStyle) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_REVEAL_STYLE, revealCodeId)
                appliedRevealStyle = revealCodeId
                dirty = true
            }
            if (clampedProgress != appliedProgress) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_PROGRESS, clampedProgress)
                appliedProgress = clampedProgress
                dirty = true
            }
            if (clampedAudioEnergy != appliedAudioEnergy) {
                shader.setFloatUniform(InkAgslShaders.UNIFORM_AUDIO_ENERGY, clampedAudioEnergy)
                appliedAudioEnergy = clampedAudioEnergy
                dirty = true
            }

            if (dirty) {
                PlatformRenderEffect
                    .createRuntimeShaderEffect(shader, InkAgslShaders.UNIFORM_CONTENT)
                    .also {
                        cachedPlatformEffect = it
                        cachedComposeEffect = null
                    }
            } else {
                cachedPlatformEffect
            }
        }.onFailure {
            inkShaderDriverFailed = true
            cachedPlatformEffect = null
            cachedComposeEffect = null
        }.getOrNull()
    }

    fun effectFor(
        width: Float,
        height: Float,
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
        progress: Float,
        audioEnergy: Float = 0f,
    ): RenderEffect? {
        val platform = platformEffectFor(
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
            progress = progress,
            audioEnergy = audioEnergy,
        ) ?: return null
        return cachedComposeEffect ?: platform.asComposeRenderEffect().also { cachedComposeEffect = it }
    }
}
