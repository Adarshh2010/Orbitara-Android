package com.orbitara.astrology.utils

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * One entrance animation per screen, shared by every element on it.
 *
 * ## The problem this solves
 *
 * Screens in this app announced themselves in three incompatible ways. Home ran
 * `delay(150); showGreeting = true; delay(250); showContent = true` driving two
 * `AnimatedVisibility` blocks — so its content arrived in two lumps, and the delays were
 * measured against nothing. The paywalls used a single [Animatable] with per-element offsets,
 * which is correct. Everything else just appeared.
 *
 * The visible consequence of a per-element `AnimatedVisibility` with a hand-written
 * `delayMillis` is that the sequence drifts: add a card in the middle and every delay after it
 * is wrong, but nothing fails, so the stagger silently becomes uneven. Two screens built a year
 * apart then reveal at different speeds, and inconsistent motion reads as inconsistent quality
 * even when each individual choice is defensible.
 *
 * ## The shape of the fix
 *
 * A screen creates one progress value with [rememberEntranceProgress] and passes it to every
 * element along with that element's index. [Modifier.entrance] converts the pair into an
 * opacity and a small upward translation. Order is expressed as an integer, so inserting an
 * element renumbers the ones after it and the sequence stays even by construction.
 *
 * ## Why translation and not scale
 *
 * A scale-up entrance draws attention to the animation. A short upward drift reads as the
 * content settling into place — the same cue a printed page gives when it is set down. It also
 * survives being interrupted: a user who scrolls during the entrance sees content that is
 * merely slightly offset, rather than content mid-zoom.
 *
 * Reduced motion is honoured at the source: [rememberEntranceProgress] snaps to 1 instead of
 * animating, so no call site can forget to check.
 */
object EntranceMotion {

    /**
     * Total duration of the reveal, before per-element stagger.
     *
     * 520ms matches the paywall shell, which is the one surface in the app that was already
     * doing this correctly. Reusing the number rather than picking a new one is the entire
     * point of a token.
     */
    const val DurationMs = 520

    /**
     * Milliseconds between consecutive elements.
     *
     * 55ms is short enough that a five-element screen finishes revealing in about 300ms of
     * stagger. Anything above ~90ms turns a reveal into a slideshow the user waits through,
     * which is the failure mode of every "premium" entrance animation.
     */
    const val StaggerMs = 55

    /**
     * How far an element drifts up into place.
     *
     * 14dp. Large enough to be perceived as movement, small enough that an interrupted
     * entrance never looks like a layout bug.
     */
    val Drift: Dp = 14.dp

    /**
     * Fast out, long settle.
     *
     * The standard "expensive" curve — most of the distance is covered early, then it eases
     * for a long time into rest. Identical to `PaywallTokens.EnterEasing`; see [DurationMs].
     */
    val Easing: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    /**
     * The window of overall progress during which a given element animates.
     *
     * Elements do not each get the full duration — they get a slice of it, offset by their
     * index. Capped at 0.62 so that even a screen with a dozen elements has its last one
     * arriving while the first is still settling, rather than after everything else has
     * finished. Without the cap, a long screen's final element starts moving after the
     * animation is visually over.
     */
    private const val MaxStartFraction = 0.62f

    /**
     * Local progress 0..1 for [index], given overall [progress].
     *
     * Pure arithmetic, no state — safe to call in a draw or layout lambda, which is where
     * [Modifier.entrance] uses it.
     */
    fun fractionFor(index: Int, progress: Float): Float {
        val start = ((index * StaggerMs).toFloat() / DurationMs).coerceAtMost(MaxStartFraction)
        val span = 1f - start
        if (span <= 0f) return 1f
        return ((progress - start) / span).coerceIn(0f, 1f)
    }
}

/**
 * The single progress value a screen's entrance is driven from.
 *
 * Runs once per composition of the screen, not once per navigation: keyed on [key] so a screen
 * that wants to replay its entrance (after a data refresh, say) can, and one that does not
 * simply never changes the key.
 *
 * @param key change this to replay the entrance.
 * @param enabled false holds the screen at its final state without animating — for a screen
 *   restored from saved state, where re-animating would look like a reload.
 */
@androidx.compose.runtime.Stable
class EntranceProgress internal constructor(
    internal val animatable: Animatable<Float, AnimationVector1D>
) {
    val value: Float get() = animatable.value
}

@Composable
fun rememberEntranceProgress(
    key: Any? = Unit,
    enabled: Boolean = true,
): EntranceProgress {
    val motion = LocalMotionPreferences.current
    val tier = LocalDeviceTier.current

    // Snapped, not shortened. A 1-frame jump between two positions is worse than no motion at
    // all — it reads as a glitch — so a user who asked for less motion gets none here, and a
    // Low-tier device skips it too rather than animating at a reduced quality nobody asked for.
    val instant = motion.reduceMotion || tier == DeviceCapabilityTier.Low || !enabled

    val animatable = remember(key) { Animatable(if (instant) 1f else 0f) }

    LaunchedEffect(key, instant) {
        if (instant) {
            animatable.snapTo(1f)
        } else {
            animatable.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = EntranceMotion.DurationMs,
                    easing = EntranceMotion.Easing,
                ),
            )
        }
    }

    return remember(animatable) { EntranceProgress(animatable) }
}

/**
 * Fade and drift this element into place as part of the screen's entrance.
 *
 * ## Why `graphicsLayer` and not `alpha` + `offset`
 *
 * Both `Modifier.alpha` and `Modifier.graphicsLayer` promote the node to its own render layer,
 * so using them together costs two. More importantly, the block form of `graphicsLayer` reads
 * its state in the **draw** phase: a changing progress value re-runs the block and redraws,
 * but never triggers recomposition or a re-layout. `Modifier.offset { }` would re-run layout
 * every frame, which for a card containing text means re-measuring the text every frame of the
 * entrance.
 *
 * @param index position in the reveal order, starting at 0.
 * @param progress the screen's shared value from [rememberEntranceProgress].
 * @param drift override the vertical travel. Use a larger value for a hero, or `0.dp` for an
 *   element that should fade without moving — a full-bleed background image, for instance,
 *   where translation would expose an edge.
 */
fun Modifier.entrance(
    index: Int,
    progress: EntranceProgress,
    drift: Dp = EntranceMotion.Drift,
): Modifier = this.then(
    Modifier.graphicsLayer {
        val fraction = EntranceMotion.fractionFor(index, progress.value)
        alpha = fraction
        translationY = (1f - fraction) * drift.toPx()
    }
)

fun Modifier.entrance(
    index: Int,
    progress: Float,
    drift: Dp = EntranceMotion.Drift,
): Modifier = this.then(
    Modifier.graphicsLayer {
        val fraction = EntranceMotion.fractionFor(index, progress)
        alpha = fraction
        translationY = (1f - fraction) * drift.toPx()
    }
)

/**
 * The entrance drift in pixels, for callers that draw their own reveal on a Canvas.
 *
 * Exists so a hero that animates itself (the orbital rings drawing themselves in, the chart
 * casting sequence) uses the same travel distance as the elements around it, instead of a
 * separately-guessed literal.
 */
@Composable
fun rememberEntranceDriftPx(drift: Dp = EntranceMotion.Drift): Float {
    val density = LocalDensity.current
    return remember(density, drift) { with(density) { drift.toPx() } }
}

/**
 * Whether an element has been on screen yet.
 *
 * A page is composed whole, so anything below the fold used to play its entrance while nobody
 * could see it: the Moon swept to tonight's phase and the lower sections faded up behind the
 * tab bar. Put [modifier] on the element and start its motion when [seen] turns true, and it
 * plays as the reader's thumb brings it into view instead.
 *
 * Saved with the page, so coming back to a tab that was already read does not replay it.
 */
@androidx.compose.runtime.Stable
class OnScreen internal constructor(
    private val state: androidx.compose.runtime.MutableState<Boolean>,
    private val minVisiblePx: Float,
) {
    val seen: Boolean get() = state.value

    val modifier: Modifier = Modifier.onGloballyPositioned { coordinates ->
        if (state.value) return@onGloballyPositioned
        val visible = coordinates.boundsInWindow()
        // A sliver is enough: waiting for the whole element leaves a blank band while it scrolls in.
        if (visible.width > 0f && visible.height >= minOf(minVisiblePx, coordinates.size.height.toFloat())) {
            state.value = true
        }
    }
}

@Composable
fun rememberOnScreen(): OnScreen {
    val state = rememberSaveable { mutableStateOf(false) }
    val minVisiblePx = with(LocalDensity.current) { 24.dp.toPx() }
    return remember(state, minVisiblePx) { OnScreen(state, minVisiblePx) }
}

/**
 * Fade and drift this element into place the first time it scrolls into view.
 *
 * The below-the-fold partner of [entrance]: same drift, same curve, but started by the scroll
 * rather than by the screen opening, so a long page keeps arriving under the thumb. Once, and
 * never again for that visit. Nothing moves under reduce-motion or on a Low-tier device.
 */
@Composable
fun Modifier.revealOnView(drift: Dp = EntranceMotion.Drift): Modifier {
    val motion = LocalMotionPreferences.current
    val tier = LocalDeviceTier.current
    if (motion.reduceMotion || tier == DeviceCapabilityTier.Low) return this

    val onScreen = rememberOnScreen()
    val progress = remember { Animatable(if (onScreen.seen) 1f else 0f) }
    LaunchedEffect(onScreen.seen) {
        if (onScreen.seen && progress.value < 1f) {
            progress.animateTo(1f, tween(durationMillis = RevealOnViewMs, easing = EntranceMotion.Easing))
        }
    }
    return this
        .then(onScreen.modifier)
        .graphicsLayer {
            val fraction = progress.value
            alpha = fraction
            translationY = (1f - fraction) * drift.toPx()
        }
}

/** Shorter than a screen's entrance: on a fast scroll the section must be there when the eye is. */
private const val RevealOnViewMs = 380
