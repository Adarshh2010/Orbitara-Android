package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.utils.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/** Editorial presentation time. The independent calculation supplies every result. */
internal object CalculationFilmTiming {
    const val AssemblyMs = 8000
    const val ReadingMs = 19200
    const val RevealMs = 2800
    const val TotalMs = AssemblyMs + ReadingMs + RevealMs
    const val ResultGate = AssemblyMs.toFloat() / TotalMs
    private val cuts = floatArrayOf(0f, 3600f / TotalMs, ResultGate,
        14400f / TotalMs, 20800f / TotalMs, 27200f / TotalMs, 1f)

    fun scene(t: Float): Int = when {
        t < cuts[1] -> 0
        t <= cuts[2] -> 1 // Wait before personal placements if the real chart is late.
        t < cuts[3] -> 2
        t < cuts[4] -> 3
        t < cuts[5] -> 4
        else -> 5
    }
    fun inScene(t: Float, scene: Int) =
        ((t - cuts[scene]) / (cuts[scene + 1] - cuts[scene])).coerceIn(0f, 1f)
    fun at(scene: Int, fraction: Float) =
        cuts[scene] + (cuts[scene + 1] - cuts[scene]) * fraction.coerceIn(0f, 1f)
}

@Composable
internal fun CalculationFilm(
    profile: UserProfile, phase: NatalChartPhase, result: NatalChartResult?, shown: NatalChartData?,
    onComplete: () -> Unit, onRetry: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier,
) {
    val motion = LocalMotionPreferences.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val playhead = rememberSaveable(saver = Saver<Animatable<Float, AnimationVector1D>, Float>(
        save = { it.value }, restore = { Animatable(it) })) { Animatable(0f) }
    val latestResult by rememberUpdatedState(result)
    val complete by rememberUpdatedState(onComplete)
    var handedOff by rememberSaveable { mutableStateOf(false) }
    val finish = { if (!handedOff) { handedOff = true; complete() } }
    val failed = result != null && result !is NatalChartResult.Success
    LaunchedEffect(motion.reduceMotion, lifecycle, failed) {
        if (motion.reduceMotion || failed) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            suspend fun advanceTo(target: Float) {
                if (playhead.value < target) {
                    val remaining = ((target - playhead.value) * CalculationFilmTiming.TotalMs).roundToInt()
                    playhead.animateTo(target, tween(remaining.coerceAtLeast(1), easing = LinearEasing))
                }
            }
            advanceTo(CalculationFilmTiming.ResultGate)
            val resolved = snapshotFlow { latestResult }.filterNotNull().first()
            if (resolved is NatalChartResult.Success) advanceTo(1f)
            // No timed navigation. The final invitation belongs to the reader.
        }
    }
    val scene by remember(motion.reduceMotion, shown) { derivedStateOf {
        if (motion.reduceMotion && shown != null) 5 else CalculationFilmTiming.scene(playhead.value)
    } }
    val haptic = rememberHapticFeedback()
    LaunchedEffect(scene) {
        if (scene == 5 && !motion.reduceMotion) haptic.play(HapticFeedbackType.Light)
    }
    CalculationFilmFrame(profile, phase, result, shown, scene,
        progress = { if (motion.reduceMotion) 1f else playhead.value },
        onComplete = finish, onRetry = onRetry, onSkip = onSkip, failed = failed, modifier = modifier)
}

@Composable
internal fun CalculationFilmFrame(
    profile: UserProfile, phase: NatalChartPhase, result: NatalChartResult?, shown: NatalChartData?,
    scene: Int, progress: () -> Float, onComplete: () -> Unit, onRetry: () -> Unit,
    onSkip: () -> Unit, failed: Boolean = false, modifier: Modifier = Modifier,
) {
    val c = OrbitaraTheme.colors
    val reduced = LocalMotionPreferences.current.reduceMotion
    val metadata = (result as? NatalChartResult.Success)?.chart?.calculation
    val knownTime = !profile.hasUnknownBirthTime()
    val ready by remember(reduced, shown, scene, failed) { derivedStateOf {
        shown != null && !failed && (reduced || (scene == 5 && progress() >= 1f))
    } }
    BoxWithConstraints(modifier.fillMaxSize().background(c.canvas).clipToBounds()) {
        val largeText = LocalDensity.current.fontScale > 1.35f
        val compact = maxHeight < 700.dp
        val contentHeight = (maxHeight - 64.dp).coerceAtLeast(0.dp)
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = contentHeight)
                .padding(horizontal = 24.dp, vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("O R B I T A R A", fontFamily = OrbitaraSansFamily, fontSize = 10.sp,
                    letterSpacing = 2.sp, color = c.accentGold)
                Spacer(Modifier.height(if (compact) 14.dp else 18.dp))
                if (failed) {
                    FilmTitle("Let’s find\nyour sky.", compact)
                    Spacer(Modifier.height(28.dp))
                    Text(when (result) {
                        NatalChartResult.IncompleteBirthData -> "A complete birth date and place are needed. You can add them in Profile."
                        NatalChartResult.UnresolvedBirthPlace -> "We couldn’t locate that birth place. Try again, or update the place in Profile."
                        else -> "The calculation couldn’t finish. Try again, or return to it from Profile."
                    }, fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 24.sp,
                        color = c.textSecondary, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(28.dp))
                    TodayPrimaryPill("Try the calculation again", onRetry, Modifier.fillMaxWidth())
                    TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Continue for now", color = c.textSecondary)
                    }
                } else {
                    AnimatedContent(scene, transitionSpec = {
                        if (reduced) EnterTransition.None togetherWith ExitTransition.None
                        else (fadeIn(tween(700, delayMillis = 160)) + slideInVertically(tween(850)) { it / 12 }) togetherWith
                            fadeOut(tween(320)) using SizeTransform(clip = false)
                    }, label = "calculation_heading") { chapter ->
                        val copy = CalculationFilmStory.chapter(chapter, profile, metadata, shown)
                        Column(Modifier.fillMaxWidth().heightIn(min = if (compact) 104.dp else 116.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(copy.label, fontFamily = OrbitaraSansFamily, fontSize = 10.sp,
                                letterSpacing = 1.8.sp, color = c.textMuted)
                            Spacer(Modifier.height(12.dp))
                            FilmTitle(copy.title, compact)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(if (largeText) 180.dp else
                        (contentHeight - 530.dp).coerceIn(168.dp, 260.dp))) {
                        val plate = remember(shown?.getPlanet("Sun")?.rasiName) {
                            shown?.getPlanet("Sun")?.rasiName?.let { SkyPlate.forSign(it) } ?: SkyPlate.ORION
                        }
                        Image(painterResource(if (c.isDark) plate.night else plate.day), null,
                            contentScale = ContentScale.Fit, modifier = Modifier.matchParentSize().graphicsLayer {
                                val arrive = if (scene == 5) filmArrival(CalculationFilmTiming.inScene(progress(), 5), .20f, .65f) else 0f
                                alpha = arrive * if (c.isDark) .15f else .10f
                                scaleX = .92f + .08f * arrive
                                scaleY = scaleX
                            })
                        CalculationInstrument(scene, progress, metadata, shown, knownTime, Modifier.matchParentSize())
                    }
                    Spacer(Modifier.height(8.dp))
                    AnimatedContent(scene, transitionSpec = {
                        if (reduced) EnterTransition.None togetherWith ExitTransition.None
                        else fadeIn(tween(600, delayMillis = 160)) togetherWith fadeOut(tween(250)) using SizeTransform(clip = false)
                    }, label = "calculation_story") { chapter ->
                        if (chapter == 5) FilmInvitation(shown, knownTime, ready, progress, onComplete)
                        else FilmDerivation(CalculationFilmStory.chapter(chapter, profile, metadata, shown), chapter, progress)
                    }
                    if (shown == null) {
                        Spacer(Modifier.height(12.dp))
                        Text(when (phase) {
                            NatalChartPhase.LocatingBirthPlace -> "Finding your birth place and historical time zone"
                            NatalChartPhase.CheckingSaved -> "Reading your birth details"
                            else -> "Calculating the sky for your birth moment"
                        }, fontFamily = OrbitaraSansFamily, fontSize = 12.sp, lineHeight = 19.sp,
                            color = c.textSecondary, textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun FilmTitle(text: String, compact: Boolean) {
    Text(text, fontFamily = OrbitaraSerifFamily, fontSize = if (compact) 35.sp else 39.sp,
        lineHeight = if (compact) 39.sp else 43.sp, textAlign = TextAlign.Center, color = OrbitaraTheme.colors.textPrimary)
}

/** Formula → real substitution → result → a reflective question, with separate arrival times. */
@Composable
private fun FilmDerivation(copy: FilmChapter, scene: Int, progress: () -> Float) {
    val c = OrbitaraTheme.colors
    val reduced = LocalMotionPreferences.current.reduceMotion
    val step by remember(scene, reduced) { derivedStateOf {
        val local = CalculationFilmTiming.inScene(progress(), scene)
        if (reduced || local >= .40f) 2 else if (local >= .20f) 1 else 0
    } }
    val showResult by remember(scene, reduced) { derivedStateOf {
        reduced || CalculationFilmTiming.inScene(progress(), scene) >= .38f
    } }
    val showQuestion by remember(scene, reduced) { derivedStateOf {
        reduced || CalculationFilmTiming.inScene(progress(), scene) >= .58f
    } }
    Column(Modifier.fillMaxWidth().heightIn(min = 232.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedContent(copy.equations[step], transitionSpec = {
            if (reduced) EnterTransition.None togetherWith ExitTransition.None
            else (fadeIn(tween(450)) + slideInVertically(tween(600)) { it / 3 }) togetherWith
                (fadeOut(tween(250)) + slideOutVertically(tween(400)) { -it / 3 })
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp), label = "equation_substitution") { equation ->
            Box(Modifier.fillMaxWidth().heightIn(min = 58.dp), contentAlignment = Alignment.Center) {
                Text(equation, fontFamily = OrbitaraMonoFamily,
                    fontSize = if (equation.lineSequence().maxOf { it.length } > 30) 12.sp else 15.sp,
                    lineHeight = 23.sp, color = c.accentGold, textAlign = TextAlign.Center)
            }
        }
        Canvas(Modifier.padding(vertical = 8.dp).width(80.dp).height(1.dp).clearAndSetSemantics {}) {
            val arrival = if (reduced) 1f else filmArrival(CalculationFilmTiming.inScene(progress(), scene), .10f, .38f)
            drawLine(c.accentGold.copy(alpha = .35f), Offset(size.width * (1 - arrival) / 2, 0f),
                Offset(size.width * (1 + arrival) / 2, 0f), size.height)
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 70.dp), contentAlignment = Alignment.Center) {
            androidx.compose.animation.AnimatedVisibility(showResult && copy.result != null,
                enter = if (reduced) EnterTransition.None else fadeIn(tween(650)) + slideInVertically(tween(800)) { it / 8 },
                exit = ExitTransition.None) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(copy.result.orEmpty(), fontFamily = if (scene == 1) OrbitaraMonoFamily else OrbitaraSerifFamily,
                        fontSize = if (scene == 1) 26.sp else 29.sp, lineHeight = 34.sp,
                        textAlign = TextAlign.Center, color = c.textPrimary)
                    Spacer(Modifier.height(5.dp))
                    Text(copy.detail, fontFamily = OrbitaraMonoFamily, fontSize = 10.sp, lineHeight = 16.sp,
                        color = c.textSecondary, textAlign = TextAlign.Center)
                }
            }
        }
        Box(Modifier.fillMaxWidth().heightIn(min = 88.dp).padding(top = 14.dp), contentAlignment = Alignment.TopCenter) {
            androidx.compose.animation.AnimatedVisibility(showQuestion && copy.question != null,
                enter = if (reduced) EnterTransition.None else fadeIn(tween(750)) + slideInVertically(tween(850)) { it / 8 },
                exit = ExitTransition.None) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(copy.questionLabel, fontFamily = OrbitaraSansFamily, fontSize = 9.sp,
                        letterSpacing = 1.sp, color = c.textMuted)
                    Spacer(Modifier.height(7.dp))
                    Text(copy.question.orEmpty(), fontFamily = OrbitaraSerifFamily, fontSize = 22.sp, lineHeight = 26.sp,
                        textAlign = TextAlign.Center, color = c.textPrimary)
                }
            }
        }
    }
}

@Composable
private fun FilmInvitation(shown: NatalChartData?, knownTime: Boolean, ready: Boolean, progress: () -> Float, onComplete: () -> Unit) {
    val c = OrbitaraTheme.colors
    val reduced = LocalMotionPreferences.current.reduceMotion
    Column(Modifier.fillMaxWidth().heightIn(min = 232.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Sun", "Moon", "Rising").forEachIndexed { index, label ->
                Column(Modifier.weight(1f).graphicsLayer {
                    alpha = if (reduced) 1f else filmArrival(CalculationFilmTiming.inScene(progress(), 5), .08f + index * .10f, .32f)
                    translationY = (1f - alpha) * 6.dp.toPx()
                }, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(label.uppercase(), fontFamily = OrbitaraMonoFamily, fontSize = 10.sp,
                        letterSpacing = 1.sp, color = c.accentGold)
                    Spacer(Modifier.height(7.dp))
                    val sign = if (label == "Rising") shown?.ascendant?.takeIf { knownTime } else shown?.getPlanet(label)?.rasiName
                    Text(sign?.takeIf { it.isNotBlank() } ?: "Open", fontFamily = OrbitaraSerifFamily,
                        fontSize = 23.sp, lineHeight = 28.sp, color = c.textPrimary, textAlign = TextAlign.Center)
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(if (knownTime) "Your first three placements.\nA whole chart underneath."
            else "Your Moon uses a noon reference; Rising needs a birth time",
            fontFamily = OrbitaraSansFamily, fontSize = 14.sp, lineHeight = 22.sp,
            textAlign = TextAlign.Center, color = c.textSecondary)
        Spacer(Modifier.height(24.dp))
        AnimatedVisibility(ready, enter = if (reduced) EnterTransition.None else fadeIn(tween(650)) +
            slideInVertically(tween(800)) { it / 5 }, exit = ExitTransition.None) {
            TodayPrimaryPill("See what’s inside", onComplete, Modifier.fillMaxWidth().heightIn(min = 56.dp))
        }
    }
}

internal fun filmArrival(local: Float, delay: Float, duration: Float): Float =
    FastOutSlowInEasing.transform(((local - delay) / duration).coerceIn(0f, 1f))
