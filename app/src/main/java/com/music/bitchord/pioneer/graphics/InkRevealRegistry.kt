package com.music.bitchord.pioneer.graphics

import androidx.compose.runtime.Immutable

/**
 * Descriptor for a GPU cover reveal transition mapped to the AGSL `uRevealStyle` uniform.
 */
interface InkRevealTransition {
    val id: String
    val style: InkRevealStyle
    val displayName: String
    val shaderCodeId: Float
}

@Immutable
data class SimpleInkRevealTransition(
    override val id: String,
    override val style: InkRevealStyle,
    override val displayName: String,
    override val shaderCodeId: Float,
) : InkRevealTransition

/**
 * Modular registry of INK GPU reveal transitions.
 *
 * Pre-registered with the Phase 2 built-ins ([InkRevealStyle.NONE],
 * [InkRevealStyle.TOP_LEFT_FILL], and [InkRevealStyle.WHIRLPOOL]) while allowing
 * future reveal transitions to be registered without modifying UI components.
 */
object InkRevealRegistry {

    const val SHADER_CODE_NONE = 0f
    const val SHADER_CODE_TOP_LEFT_FILL = 1f
    const val SHADER_CODE_WHIRLPOOL = 2f
    const val SHADER_CODE_CRT_RASTER = 3f
    const val SHADER_CODE_RADIAL_DISSOLVE = 4f

    private val builtIns: List<InkRevealTransition> = listOf(
        SimpleInkRevealTransition(
            id = "none",
            style = InkRevealStyle.NONE,
            displayName = "None",
            shaderCodeId = SHADER_CODE_NONE,
        ),
        SimpleInkRevealTransition(
            id = "top_left_fill",
            style = InkRevealStyle.TOP_LEFT_FILL,
            displayName = "Top-Left Fill",
            shaderCodeId = SHADER_CODE_TOP_LEFT_FILL,
        ),
        SimpleInkRevealTransition(
            id = "whirlpool",
            style = InkRevealStyle.WHIRLPOOL,
            displayName = "Whirlpool",
            shaderCodeId = SHADER_CODE_WHIRLPOOL,
        ),
        SimpleInkRevealTransition(
            id = "crt_raster",
            style = InkRevealStyle.CRT_RASTER,
            displayName = "CRT Raster",
            shaderCodeId = SHADER_CODE_CRT_RASTER,
        ),
        SimpleInkRevealTransition(
            id = "radial_dissolve",
            style = InkRevealStyle.RADIAL_DISSOLVE,
            displayName = "Radial Dissolve",
            shaderCodeId = SHADER_CODE_RADIAL_DISSOLVE,
        ),
    )

    private val lock = Any()
    private val transitionsById = LinkedHashMap<String, InkRevealTransition>()

    init {
        resetToBuiltIns()
    }

    /**
     * Registers (or replaces by [InkRevealTransition.id]) a reveal transition.
     */
    fun register(transition: InkRevealTransition) {
        require(transition.id.isNotBlank()) { "InkRevealTransition.id must not be blank" }
        require(transition.shaderCodeId.isFinite() && transition.shaderCodeId >= 0f) {
            "InkRevealTransition.shaderCodeId must be finite and non-negative"
        }
        synchronized(lock) {
            transitionsById[transition.id] = transition
        }
    }

    /** Returns an immutable snapshot of all registered transitions in registration order. */
    fun all(): List<InkRevealTransition> = synchronized(lock) {
        transitionsById.values.toList()
    }

    /** Looks up a registered transition by its unique [id]. */
    fun findById(id: String): InkRevealTransition? = synchronized(lock) {
        transitionsById[id]
    }

    /** Looks up the first registered transition matching [style]. */
    fun findByStyle(style: InkRevealStyle): InkRevealTransition? = synchronized(lock) {
        transitionsById.values.firstOrNull { it.style == style }
    }

    internal fun resetToBuiltIns() {
        synchronized(lock) {
            transitionsById.clear()
            for (transition in builtIns) {
                transitionsById[transition.id] = transition
            }
        }
    }
}
