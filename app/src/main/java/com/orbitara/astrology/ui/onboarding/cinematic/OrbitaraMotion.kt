package com.orbitara.astrology.ui.onboarding.cinematic

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.delay

/**
 * Motion tokens for the cinematic first-run journey.
 *
 * Kept separate from [com.orbitara.astrology.theme.CosmicMotion] on purpose: that scale caps
 * interface motion at 420 ms, which is right for the app. Onboarding is the one place where
 * the camera is allowed to travel, so it gets its own, longer, named scale — and every
 * duration used by the onboarding world comes from here rather than from a literal.
 */
object OrbitaraMotion {
    /** Press feedback, selection ticks. */
    const val Micro = 120

    /** Small state changes inside a step. */
    const val Quick = 220

    /** Content settling after a step change. */
    const val Standard = 420

    /** Camera travel between steps. */
    const val Cinematic = 900

    /** The sky-assembly payoff. */
    const val Reveal = 1400

    /** How long outgoing content has the stage before the next step begins to arrive. */
    const val HandoffDelay = 200

    /** Decelerate into rest. The default for anything settling. */
    val EaseStandard: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Arrivals: fast start, long soft landing. */
    val EaseEnter: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Departures: gather, then leave. */
    val EaseExit: Easing = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)

    /** Camera moves: an unhurried, expensive-feeling glide. */
    val EaseEmphasis: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    /** No overshoot. For things that should simply arrive. */
    fun <T> soft(): SpringSpec<T> =
        spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessLow)

    /** A hint of life. For controls answering a touch. */
    fun <T> responsive(): SpringSpec<T> =
        spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)

    /** Very low stiffness: celestial bodies have mass, and move like it. */
    fun <T> celestial(): SpringSpec<T> =
        spring(dampingRatio = 0.9f, stiffness = 26f)
}

/**
 * True inside the onboarding host, where one shared celestial world is drawn behind every step.
 *
 * Steps that normally paint their own opaque ground or their own starfield check this and step
 * aside, so the sky persists across steps instead of being repainted (and re-seeded) on each one.
 * Outside onboarding it is false and every screen behaves exactly as before.
 */
val LocalCinematicOnboarding = staticCompositionLocalOf { false }

/**
 * Triggers a pulse in the shared celestial sky.
 *
 * Bumped whenever an onboarding choice or control interaction connects physically to the cosmos.
 */
val LocalCelestialImpulse = staticCompositionLocalOf<() -> Unit> { {} }

/** The step's own ground colour, or transparent when the shared world is drawing behind it. */
@Composable
@ReadOnlyComposable
fun onboardingGround(color: Color): Color =
    if (LocalCinematicOnboarding.current) Color.Transparent else color

/**
 * Wait out whatever remains of [minimumMs] since [startedAtUptimeMs].
 *
 * Used to pace a step around *real* work: if the work already took longer than the beat, the
 * user is not made to wait any further. Premium does not mean slow.
 */
suspend fun holdAtLeast(startedAtUptimeMs: Long, minimumMs: Long) {
    val elapsed = android.os.SystemClock.uptimeMillis() - startedAtUptimeMs
    val remaining = minimumMs - elapsed
    if (remaining > 0) delay(remaining)
}
