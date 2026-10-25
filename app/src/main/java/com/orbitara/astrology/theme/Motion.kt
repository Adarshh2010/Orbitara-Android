package com.orbitara.astrology.theme

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay

/**
 * Animation timing and press feedback, as tokens.
 *
 * ## Why this file exists
 *
 * Durations were scattered as literals across the UI — `tween(220)`, `tween(300)`, `tween(360)`,
 * `tween(420)`, `tween(500)`, `tween(800)`, `delay(1400)` — chosen per call site with no shared
 * scale. The visible consequence is that two adjacent transitions on the same screen ran at
 * different speeds for no reason, which is precisely the "nothing should feel like a different
 * developer built it" problem: inconsistent motion reads as inconsistent quality even when every
 * individual choice is defensible.
 *
 * Four durations cover essentially everything this app does. Naming them makes the outlier
 * obvious — a `tween(800)` is now visibly not one of the four, and has to justify itself.
 *
 * ## Why the numbers are these numbers
 *
 * They follow Apple's own scale, which is tighter than Material's. iOS interface animations
 * cluster around 200-350 ms, and the platform's default view transition is 250 ms; Material's
 * standard is 300 ms with large-surface transitions running to 500. Since the product is
 * explicitly iOS-inspired, matching the shorter scale is what makes it feel native to the thing
 * it is imitating rather than like a Material app in a dark theme. Anything above [Deliberate] is
 * slow enough that a user notices they are waiting for the interface.
 */
object CosmicMotion {

    /** 120 ms. Press states, selection changes, anything that must feel instantaneous. */
    const val Instant = 120

    /** 200 ms. The default. Fades, colour changes, small reveals. */
    const val Quick = 200

    /** 300 ms. Content swaps, sheet contents, list item entrances. */
    const val Standard = 300

    /**
     * 420 ms. Screen-level transitions and anything crossing a large distance.
     *
     * The ceiling on purpose. A transition longer than this is either moving too far or is being
     * used to conceal work, and the honest fix for concealed work is a progress indicator.
     */
    const val Deliberate = 420

    /** The one easing curve. iOS decelerates into rest; nothing here should bounce. */
    val Easing: Easing = FastOutSlowInEasing

    /**
     * Modern Material 3 Expressive Motion curves.
     * High-energy deceleration for arrivals, sheets, and expanding cards.
     */
    val Emphasized: Easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0.0f, 0.0f, 1.0f)
    val EmphasizedDecelerate: Easing = androidx.compose.animation.core.CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
    val EmphasizedAccelerate: Easing = androidx.compose.animation.core.CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
    val StandardDecelerate: Easing = androidx.compose.animation.core.CubicBezierEasing(0.0f, 0.0f, 0.0f, 1.0f)

    /**
     * How far a control shrinks while held.
     *
     * 0.97 rather than the 0.9-ish that reads as playful. On a control the size of a button the
     * smaller value is legible as a press without becoming an animation the user watches, which
     * is the distinction between feedback and decoration.
     */
    const val PressScale = 0.97f

    /** A slightly deeper press for large tappable surfaces, where 0.97 is imperceptible. */
    const val PressScaleLarge = 0.95f

    /**
     * Gap between successive items in a staggered entrance, in milliseconds.
     *
     * 55 ms is the useful window. Below about 40 the items read as arriving together and the
     * stagger is wasted work; above about 80 the last item in a six-item group is landing more
     * than half a second after the first, which stops feeling like one gesture and starts
     * feeling like a slow screen. Apple's own table-view choreography sits in the same band.
     */
    const val StaggerStep = 55

    /**
     * How far a revealing element travels, in dp.
     *
     * Small on purpose. A long slide draws the eye to the movement; a short one reads as the
     * content settling into place, which is what iOS does and what keeps attention on the text
     * rather than on the transition.
     */
    const val RevealRise = 12
}

/**
 * One element of a staggered entrance: fade up into place, [index] steps after the first.
 *
 * ## Why this is here and not written inline again
 *
 * Ten screens had already grown their own version of this — a `remember { mutableStateOf(false) }`,
 * a `LaunchedEffect` with a hand-picked `delay`, and an `AnimatedVisibility` with a
 * `slideInVertically` whose offset was a different literal each time. They were all trying to do
 * the same thing and none of them agreed on the numbers, which is the same erosion [pressable]
 * was written to stop. Choreography is a design-system concern: if two lists on adjacent screens
 * cascade at different rates, the app feels assembled rather than designed.
 *
 * ## Why the animation is driven by a state flip rather than by AnimatedVisibility alone
 *
 * The element has to be composed and measured *before* it animates, so it occupies its final
 * height from the first frame. Animating visibility would relayout the column as each item
 * appears, and text below would jump — which is exactly the artefact that makes a staggered
 * reveal look broken on a slow device. Here only alpha and translation change, so layout is
 * settled from the start.
 *
 * ## Accessibility
 *
 * Under reduce-motion the content is composed at full opacity and zero offset with no animation
 * at all. Not a shortened version — a person who has asked for no animation is not asking for a
 * faster one, and a stagger is pure decoration with no information in it.
 *
 * @param index position in the group; 0 arrives first. Multiply by [CosmicMotion.StaggerStep].
 * @param enabled false holds the element hidden — use for content that arrives after a load.
 */
@Composable
fun StaggeredReveal(
    index: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val motion = LocalMotionPreferences.current
    val instant = motion.reduceMotion

    var arrived by remember { mutableStateOf(false) }
    LaunchedEffect(enabled, instant) {
        if (!enabled) {
            arrived = false
            return@LaunchedEffect
        }
        if (instant) {
            arrived = true
        } else {
            delay((index.coerceIn(0, 5) * CosmicMotion.StaggerStep).toLong())
            arrived = true
        }
    }

    val progress by animateFloatAsState(
        targetValue = if (arrived) 1f else 0f,
        animationSpec = if (instant) snap() else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "stagger_$index",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = progress
                translationY = (1f - progress) * CosmicMotion.RevealRise.dp.toPx()
            }
    ) {
        content()
    }
}

/**
 * Make any surface feel like an iOS control: scale on press, optional haptic, no ripple.
 *
 * ## Why this is a modifier rather than three copies of the same twelve lines
 *
 * It was three copies. `LiveSkyModule` had one for the planet card and another for the retry
 * pill, `SystemNoticeCard` had a third for its actions, and each independently declared a
 * `MutableInteractionSource`, collected `isPressed`, and animated a scale — with slightly
 * different values, because they were written at different times. That is the "reusable
 * components rather than one-off styling" requirement failing in the small, and it is how a
 * design system erodes: never in one large decision, always in the fourth copy of something.
 *
 * ## Why the ripple is suppressed
 *
 * `indication = null` is doing real work. A Material ripple spreads from the touch point and is
 * one of the strongest platform tells there is — a user who has used an iPhone reads it
 * immediately as "this is an Android app", regardless of the rest of the styling. A uniform scale
 * is what iOS does, and on a dark surface it is also more legible than a ripple.
 *
 * ## Accessibility
 *
 * Honours the system's reduce-motion setting through [LocalMotionPreferences]: with animation
 * scale at zero the scale change is skipped entirely rather than merely shortened, because a
 * 1-frame jump between two sizes is worse than no feedback at all. The haptic still fires, so the
 * control still confirms the press through a channel that is not motion.
 *
 * @param enabled false disables both the click and the feedback, so a disabled control does not
 *   animate under a press it is going to ignore.
 * @param haptic the pattern to play on press, or null for silent controls. Defaults to
 *   [HapticFeedbackType.Selection], which is the right weight for a tap that navigates or picks.
 * @param scaleTo the pressed scale. Use [CosmicMotion.PressScaleLarge] for full-width surfaces.
 */
fun Modifier.pressable(
    enabled: Boolean = true,
    haptic: HapticFeedbackType? = HapticFeedbackType.Selection,
    scaleTo: Float = CosmicMotion.PressScale,
    role: Role = Role.Button,
    debounceMs: Long = 350L,
    onClick: () -> Unit,
): Modifier = composed {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val motion = LocalMotionPreferences.current
    val hapticFeedback = rememberHapticFeedback()
    var lastClickTime by remember { mutableStateOf(-debounceMs) }

    val target = if (pressed && enabled) scaleTo else 1f
    val scale by animateFloatAsState(
        targetValue = if (motion.reduceMotion) 1f else target,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "pressable_scale",
    )

    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interaction,
            indication = null,
            enabled = enabled,
            role = role,
        ) {
            val now = android.os.SystemClock.uptimeMillis()
            if (now - lastClickTime >= debounceMs) {
                lastClickTime = now
                haptic?.let { hapticFeedback.play(it) }
                onClick()
            }
        }
}

/**
 * The press scale on its own, for surfaces whose click is already wired elsewhere.
 *
 * Exists because a few call sites need the feel without taking over the click — a row inside a
 * `LazyColumn` whose click carries item state, for instance. Prefer [pressable] where possible;
 * this cannot suppress a ripple it does not own.
 */
@Composable
fun rememberPressScale(
    interactionSource: MutableInteractionSource,
    scaleTo: Float = CosmicMotion.PressScale,
): Float {
    val pressed by interactionSource.collectIsPressedAsState()
    val motion = LocalMotionPreferences.current
    val scale by animateFloatAsState(
        targetValue = if (motion.reduceMotion) 1f else if (pressed) scaleTo else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "press_scale",
    )
    return scale
}
