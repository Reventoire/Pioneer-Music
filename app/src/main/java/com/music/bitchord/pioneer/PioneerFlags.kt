package com.music.bitchord.pioneer

/**
 * Central feature flags gating incremental Pioneer-Music rollout across Phases 1-5.
 *
 * Defaults reflect the active Phase 3 baseline; mutable in debug builds and unit
 * tests via `@Volatile` properties.
 */
object PioneerFlags {
    @Volatile var skipOnboarding: Boolean = true
    @Volatile var autoHighRefreshRate: Boolean = true
    @Volatile var useUnifiedResolverFacade: Boolean = true
    @Volatile var enableInkShaders: Boolean = true
    @Volatile var enableSwipeShell: Boolean = true
    @Volatile var enableContextPrewarming: Boolean = true
}
