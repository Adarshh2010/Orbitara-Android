package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.orbitara.astrology.ui.onboarding.cinematic.LocalCelestialImpulse
import com.orbitara.astrology.ui.onboarding.cinematic.OrbitaraMotion
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.CardBackgroundSubtle
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * One rung of the 0–10 scale.
 *
 * ## Why none of this copy mentions a planet
 *
 * This screen is onboarding step 4. The chart is not computed until step 6
 * (`CosmicProfileBuildingScreen`), so at the moment this text is on screen the app knows the
 * user's birth details and nothing else — no ascendant, no house placements, no transits.
 *
 * The previous version of this file asserted them anyway: "Rahu and Ketu are shifting your
 * karmic axis", "your solar signature is illuminating your 10th and 11th houses". Those lines
 * were generated by a slider position, not by a calculation, and `CalculationProvenance`
 * exists precisely to say that Orbitara does not do that. The practical objection is the one
 * that matters: this app's primary market is India, a reader who can open Jagannatha Hora will
 * check, and a fabricated transit turns a small accuracy question into a caught lie.
 *
 * So the payload here is [recognition] — an observation about a felt state, which is a claim
 * the reader verifies against their own life rather than against an ephemeris. It is also the
 * part that produces the "how did it know" reaction the screen is for. [next] carries the
 * astrology forward as a promise about step 6 instead of a claim made at step 4.
 *
 * Per `BRAND.md`: specific over atmospheric, and never flattering. Ten is not congratulated
 * and zero is not consoled.
 */
data class SelfRatingLevel(
    /** Names the state plainly. Serif, because the reader is being told it. */
    val title: String,
    /** Two or three sentences that describe the state precisely enough to be recognised. */
    val recognition: String,
    /** What Orbitara does with the answer. A promise about the chart, not a claim about it. */
    val next: String,
)

/**
 * The eleven rungs, index-aligned to the score so `SELF_RATING_LEVELS[score]` is total.
 *
 * The scale is deliberately not symmetrical in tone. The low end is met without pity and the
 * high end without applause, because both failures read as a script — and a reader who catches
 * the script stops believing the reading that follows it.
 */
val SELF_RATING_LEVELS: List<SelfRatingLevel> = listOf(
    SelfRatingLevel(
        title = "At zero",
        recognition = "You didn't pick this number carelessly. There is nothing held in reserve " +
            "right now, and keeping an ordinary face on in front of other people is costing more " +
            "than whatever started this.",
        next = "Nothing here will ask you to perform. Your chart gets read exactly as it is.",
    ),
    SelfRatingLevel(
        title = "Carrying it alone",
        recognition = "You are the person others come to, and your own list of people to go to is " +
            "short or empty. You stopped bringing it up a while ago, because the answer never " +
            "changed and explaining it cost more than carrying it.",
        next = "Your chart shows where that weight actually sits. That is a more useful place to " +
            "begin than advice.",
    ),
    SelfRatingLevel(
        title = "Running on reserves",
        recognition = "You still function. Work gets done, messages get answered, and it takes " +
            "nearly everything you have to look unremarkable while doing it. This tiredness isn't " +
            "from one bad week. It has been accumulating.",
        next = "We look for what has been draining, rather than for what is wrong with you.",
    ),
    SelfRatingLevel(
        title = "Waiting for it to lift",
        recognition = "Some part of you knows this isn't permanent. The problem is that nobody has " +
            "given you a date, and waiting without one is its own kind of work.",
        next = "Timing is the part of a chart worth having. That is what step two is for.",
    ),
    SelfRatingLevel(
        title = "Outgrown the life",
        recognition = "The life you're living fits a person you have already stopped being. Nothing " +
            "is wrong enough to walk away from and nothing is right enough to stay for, which is " +
            "why it's so hard to explain to anyone.",
        next = "That gap usually shows up in a chart as a specific placement rather than a mood. " +
            "We'll find it.",
    ),
    SelfRatingLevel(
        title = "Half moved",
        recognition = "You can't return to who you were two years ago, and the newer version isn't " +
            "load-bearing yet. Standing between the two is the least comfortable place on this " +
            "scale, and most people pass through it rather than live here.",
        next = "The midpoint is where a chart earns its keep. It tells you which direction is " +
            "actually yours.",
    ),
    SelfRatingLevel(
        title = "Starting to trust yourself",
        recognition = "Your own judgment has been right more often lately than you give it credit " +
            "for. You still run it past someone else first, out of a habit formed when it wasn't.",
        next = "We'll show you where that instinct sits in your chart, so you stop filing it under " +
            "luck.",
    ),
    SelfRatingLevel(
        title = "A good stretch",
        recognition = "Things are working. You're also aware you didn't fully control why they're " +
            "working, which is exactly why you'd hesitate to call this settled.",
        next = "Knowing what is holding it up is how you keep it. That's a chart question.",
    ),
    SelfRatingLevel(
        title = "Deliberate",
        recognition = "You stopped waiting for permission somewhere along the way. You decide " +
            "quickly now, you're right often enough, and it has stopped surprising you when you are.",
        next = "Your chart separates the results you built from the ones that were timing. Both are " +
            "worth knowing apart.",
    ),
    SelfRatingLevel(
        title = "In your stride",
        recognition = "You're not braced against anything at the moment. That is rarer than it " +
            "sounds: and if you've been here before, you already know it behaves like a season " +
            "rather than a personality.",
        next = "We'll mark what is carrying this, so you recognise the shift when it comes.",
    ),
    SelfRatingLevel(
        title = "You chose ten",
        recognition = "Ten is a claim. Either this is the clearest run of your life, or you're " +
            "simply not a person who hedges. Both are true of someone, and both are worth reading " +
            "properly.",
        next = "A ten gets the same honest chart as a zero. There is no flattery built into it.",
    ),
)



/**
 * "Where does your life sit today?" — onboarding step 4.
 *
 * The screen has one job beyond collecting a number: it is the first moment Orbitara says
 * something about the user rather than asking something of them, and whether the reader
 * believes the chart at step 6 is largely decided by whether this paragraph landed.
 *
 * The slider is the only loud element. Everything around it is deliberately quiet.
 */
@Composable
fun SelfRatingScreen(
    onNext: () -> Unit,
    onRatingSelected: (Int) -> Unit = {},
    initialScore: Int = 7,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val motion = LocalMotionPreferences.current
    val celestialImpulse = LocalCelestialImpulse.current

    // Continuous position in notch units, 0f..10f. Kept separate from the settled integer so the
    // thumb can track a finger between notches without the copy flickering between two levels.
    var rawPosition by remember { mutableFloatStateOf(initialScore.coerceIn(0, 10).toFloat()) }
    var dragging by remember { mutableStateOf(false) }

    val score = rawPosition.roundToInt().coerceIn(0, 10)
    val level = SELF_RATING_LEVELS[score]

    // Report upward once the finger has been still for a moment, not on every notch it crosses.
    //
    // The debounce is load-bearing rather than cosmetic: this callback ends up in
    // `UserManager.saveOnboardingDraft`, which writes EncryptedSharedPreferences, so a single
    // drag from 7 to 2 would otherwise perform five AES-GCM commits describing a gesture nobody
    // finished making. LaunchedEffect cancels its previous body when the key changes, so the
    // delay debounces for free — the write happens for the notch the user stops on.
    //
    // Reported at all, rather than only on Continue, because a user who drags to 2, reads what
    // it says and leaves has told us something the draft should be holding when they come back.
    LaunchedEffect(score) {
        delay(RATING_COMMIT_DEBOUNCE_MS)
        onRatingSelected(score)
    }

    // The magnetic settle. On release the thumb springs to the notch instead of stopping dead —
    // this is snappy and responsive.
    val settled by animateFloatAsState(
        targetValue = score.toFloat(),
        animationSpec = if (motion.reduceMotion) {
            spring(stiffness = Spring.StiffnessHigh)
        } else {
            spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
        },
        label = "self_rating_settle",
    )

    val displayed = if (dragging) magnetise(rawPosition) else settled

    // Temperature: the ruler cools at the low end and warms toward champagne at the high end, so
    // the control reports the answer before the paragraph does. Gold is the brand's only accent,
    // and blue is the palette's existing counterweight — no new colour is introduced here.
    val temperature = lerp(AccentBlue, AccentGold, (displayed / 10f).coerceIn(0f, 1f))
    val bg = OrbitaraTheme.colors.canvas

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 100.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Clears the back button and progress bar the onboarding root draws over every step.
            Spacer(modifier = Modifier.height(76.dp))

            Text(
                text = "Where is your life right now?",
                style = MaterialTheme.typography.displaySmall,
                color = LabelPrimary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Just between us. Your answer sets the tone of your readings.",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(24.dp))

            // The readout. Sans, per the house rule in Type.kt: sans for what the user operates,
            // serif for what the user is told. This numeral is the slider talking back.
            Text(
                text = score.toString(),
                fontFamily = OrbitaraSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 72.sp,
                lineHeight = 76.sp,
                letterSpacing = (-2).sp,
                color = lerp(LabelPrimary, temperature, if (score >= 8) 0.55f else 0.12f),
            )

            Spacer(modifier = Modifier.height(12.dp))

            MagneticRuler(
                displayed = displayed,
                temperature = temperature,
                score = score,
                allowGlow = !motion.lowPowerDevice,
                onPositionChange = { value ->
                    val previous = rawPosition.roundToInt()
                    rawPosition = value
                    if (value.roundToInt() != previous) {
                        haptic.play(HapticFeedbackType.Selection)
                        celestialImpulse()
                    }
                },
                onDraggingChange = { dragging = it },
            )

            Spacer(modifier = Modifier.height(28.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SeparatorColor),
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Fast, fluid paragraph transitions
            AnimatedContent(
                targetState = level,
                transitionSpec = {
                    val enter = motion.duration(110)
                    val exit = motion.duration(60)
                    ContentTransform(
                        targetContentEnter = fadeIn(tween(enter)) + slideInVertically(tween(enter)) { it / 10 },
                        initialContentExit = fadeOut(tween(exit)),
                        sizeTransform = SizeTransform(clip = false),
                    )
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 175.dp),
                label = "self_rating_level",
            ) { data ->
                RatingInsightCard(data = data)
            }

            Spacer(modifier = Modifier.height(96.dp))
        }

        // Pinned Bottom Button Dock (Never requires scrolling)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            bg.copy(alpha = 0.85f),
                            bg,
                            bg
                        )
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            CinematicContinueButton(
                text = "Continue with $score",
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onRatingSelected(score)
                    AnalyticsManager.logSelfRatingCommitted(score)
                    onNext()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * The ruler: fifty-one ticks, one champagne thumb, and a magnet at every notch.
 *
 * ## Why this is a Canvas and not a Slider
 *
 * Material's `Slider` cannot do the two things this control exists to do — ticks that bloom by
 * proximity to the thumb, and a track whose colour reports the value — without fighting its own
 * theming. Drawing it costs one Canvas and gives exact control of the feel.
 *
 * ## The feel
 *
 * While a finger is down the thumb tracks it continuously, but [magnetise] warps the position so
 * it accelerates through the space between notches and lingers on them. The result is that the
 * control feels like it has detents even though the gesture is smooth, and a notch change fires
 * a selection haptic, so the detent is felt as well as seen. On release the value springs to the
 * nearest notch rather than stopping where the finger left it.
 *
 * Ticks near the thumb grow and warm on a Gaussian falloff; ticks far from it stay dormant. That
 * is what makes the thing read as a precision instrument rather than as a progress bar.
 */
@Composable
private fun MagneticRuler(
    displayed: Float,
    temperature: Color,
    score: Int,
    allowGlow: Boolean,
    onPositionChange: (Float) -> Unit,
    onDraggingChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val dormant = LabelTertiary.copy(alpha = 0.38f)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val widthPx = with(density) { maxWidth.toPx() }

        // Inset so the thumb's glow at 0 and 10 is not clipped by the composable bounds.
        val edgePx = with(density) { 24.dp.toPx() }
        val stepPx = ((widthPx - edgePx * 2f) / TOTAL_STEPS).coerceAtLeast(1f)

        fun valueForX(x: Float): Float =
            ((x - edgePx) / stepPx).coerceIn(0f, TOTAL_STEPS.toFloat())

        Column(modifier = Modifier.fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .semantics {
                        contentDescription =
                            "Where your life sits today, on a scale of zero to ten. Currently $score."
                        progressBarRangeInfo = ProgressBarRangeInfo(
                            current = score.toFloat(),
                            range = 0f..TOTAL_STEPS.toFloat(),
                            steps = TOTAL_STEPS - 1,
                        )
                        setProgress { target ->
                            onPositionChange(target.coerceIn(0f, TOTAL_STEPS.toFloat()))
                            true
                        }
                    }
                    // One gesture handler rather than a tap detector and a drag detector stacked
                    // on top of each other: with two, the tap detector's slop window swallows the
                    // first few pixels of a drag and the control feels like it ignores you.
                    // Here the value is set on the initial down, so a tap anywhere on the ruler
                    // lands immediately and a drag continues from that same press.
                    .pointerInput(stepPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            onDraggingChange(true)
                            onPositionChange(valueForX(down.position.x))

                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: break
                                if (change.changedToUp()) break
                                if (change.positionChange() != Offset.Zero) {
                                    // Consumed so the onboarding column's vertical scroll does not
                                    // steal a diagonal drag halfway through a calibration.
                                    change.consume()
                                    onPositionChange(valueForX(change.position.x))
                                }
                            }
                            onDraggingChange(false)
                        }
                    },
            ) {
                val centerY = size.height / 2f
                val thumbX = edgePx + displayed * stepPx

                // Baseline. Only spans the live range, so the rule reads as the scale itself
                // rather than as a decorative line that happens to sit behind it.
                drawLine(
                    color = SeparatorColor,
                    start = Offset(edgePx, centerY),
                    end = Offset(edgePx + TOTAL_STEPS * stepPx, centerY),
                    strokeWidth = 1.dp.toPx(),
                )

                for (i in 0..TOTAL_STEPS * SUBDIVISIONS) {
                    val value = i.toFloat() / SUBDIVISIONS
                    val x = edgePx + value * stepPx
                    val isMajor = i % SUBDIVISIONS == 0

                    // Gaussian falloff, in notch units. Sigma near one notch means roughly three
                    // notches either side respond to the thumb — enough to feel alive, not so
                    // much that the whole ruler lights up and the position stops being legible.
                    val distance = abs(value - displayed)
                    val bloom = exp(-(distance * distance) / (2f * BLOOM_SIGMA * BLOOM_SIGMA))

                    val tickHeight = if (isMajor) {
                        lerpF(13.dp.toPx(), 30.dp.toPx(), bloom)
                    } else {
                        lerpF(6.dp.toPx(), 15.dp.toPx(), bloom)
                    }
                    val stroke = if (isMajor) {
                        lerpF(1.4.dp.toPx(), 2.4.dp.toPx(), bloom)
                    } else {
                        lerpF(0.9.dp.toPx(), 1.3.dp.toPx(), bloom)
                    }

                    val passed = value <= displayed + 0.001f
                    val base = if (passed) temperature.copy(alpha = 0.5f) else dormant
                    val color = lerp(base, temperature, bloom)

                    drawLine(
                        color = color,
                        start = Offset(x, centerY - tickHeight / 2f),
                        end = Offset(x, centerY + tickHeight / 2f),
                        strokeWidth = stroke,
                        cap = StrokeCap.Round,
                    )
                }

                // The thumb. A halo rather than a filled circle: a solid puck would cover the
                // ticks it is meant to be pointing at.
                if (allowGlow) {
                    drawCircle(
                        color = temperature.copy(alpha = 0.07f),
                        radius = 30.dp.toPx(),
                        center = Offset(thumbX, centerY),
                    )
                    drawCircle(
                        color = temperature.copy(alpha = 0.10f),
                        radius = 17.dp.toPx(),
                        center = Offset(thumbX, centerY),
                    )
                }

                drawLine(
                    color = temperature,
                    start = Offset(thumbX, centerY - 21.dp.toPx()),
                    end = Offset(thumbX, centerY + 21.dp.toPx()),
                    strokeWidth = 4.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // End anchors only. Numbering all eleven notches would restate what the readout above
            // already says, and would clutter the one element on this screen allowed to be loud.
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "0",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                )
                Text(
                    text = "10",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                )
            }
        }
    }
}

private const val TOTAL_STEPS = 10
private const val SUBDIVISIONS = 5
private const val BLOOM_SIGMA = 0.95f

/** Long enough that a drag across the scale writes once, short enough to survive a fast exit. */
private const val RATING_COMMIT_DEBOUNCE_MS = 200L

private fun lerpF(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction.coerceIn(0f, 1f)

/**
 * Warps a continuous position so notches attract the thumb.
 *
 * Smoothstep applied twice to the fractional part: the curve is flat near 0 and 1 and steep in
 * between, so a finger moving at a constant speed appears to rest on each notch and then snap
 * across the gap. This is the "cling" — it is done in the display transform rather than by
 * quantising the input, so the gesture itself stays continuous and never feels laggy.
 */
private fun magnetise(value: Float): Float {
    val base = floor(value)
    val f = (value - base).coerceIn(0f, 1f)
    val once = f * f * (3f - 2f * f)
    val twice = once * once * (3f - 2f * once)
    return base + twice
}

@Composable
private fun RatingInsightCard(
    data: SelfRatingLevel,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark

    val cardScale by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        animationSpec = if (reduceMotion) snap() else OrbitaraMotion.responsive(),
        label = "rating_card_scale",
    )

    val shape = RoundedCornerShape(18.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            }
            .clip(shape)
            .background(
                if (isDark) Color(0xFF141624).copy(alpha = 0.85f)
                else palette.cardElevated.copy(alpha = 0.90f)
            )
            .border(
                1.dp,
                AccentGold.copy(alpha = if (isDark) 0.28f else 0.18f),
                shape
            )
            .padding(20.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = data.title,
                fontFamily = OrbitaraSerifFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 26.sp,
                lineHeight = 31.sp,
                color = LabelPrimary,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = data.recognition,
                fontFamily = OrbitaraSerifFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 18.sp,
                lineHeight = 27.sp,
                color = LabelSecondary,
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = data.next,
                style = MaterialTheme.typography.bodySmall,
                color = LabelTertiary,
                lineHeight = 18.sp,
            )
        }
    }
}
