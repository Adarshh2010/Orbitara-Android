package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.utils.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.*

/** A presentation clock, independent of the real calculation. Never represents backend progress. */
internal object CalculationFilmTiming {
    const val AssemblyMs = 11600
    const val RevealMs = 2900
    const val TotalMs = AssemblyMs + RevealMs
    private val cuts = floatArrayOf(0f, .15f, .32f, .48f, .64f, .80f, 1f)
    fun scene(t: Float): Int = when {
        t < cuts[1] -> 0
        t < cuts[2] -> 1
        t < cuts[3] -> 2
        t < cuts[4] -> 3
        t <= cuts[5] -> 4 // Hold the instrument until the real result arrives.
        else -> 5
    }
    fun inScene(t: Float, scene: Int): Float =
        ((t - cuts[scene]) / (cuts[scene + 1] - cuts[scene])).coerceIn(0f, 1f)
}

@Composable
internal fun CalculationFilm(
    profile: UserProfile,
    phase: NatalChartPhase,
    result: NatalChartResult?,
    shown: NatalChartData?,
    onComplete: () -> Unit,
    onRetry: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionPreferences.current
    val playhead = remember { Animatable(0f) }
    val latestResult by rememberUpdatedState(result)
    val complete by rememberUpdatedState(onComplete)
    var handedOff by remember { mutableStateOf(false) }
    val finish = { if (!handedOff) { handedOff = true; complete() } }
    LaunchedEffect(motion.reduceMotion) {
        if (motion.reduceMotion) return@LaunchedEffect
        playhead.animateTo(.80f, tween(CalculationFilmTiming.AssemblyMs, easing = LinearEasing))
        val resolved = snapshotFlow { latestResult }.filterNotNull().first()
        if (resolved is NatalChartResult.Success) {
            playhead.animateTo(1f, tween(CalculationFilmTiming.RevealMs, easing = LinearEasing))
            finish()
        }
    }
    val scene by remember(motion.reduceMotion, shown) { derivedStateOf {
        if (motion.reduceMotion && shown != null) 5 else CalculationFilmTiming.scene(playhead.value)
    } }
    val haptic = rememberHapticFeedback()
    LaunchedEffect(scene) {
        // One soft arrival, rather than a buzz on every equation.
        if (scene == 5 && !motion.reduceMotion) haptic.play(HapticFeedbackType.Light)
    }
    CalculationFilmFrame(profile, phase, result, shown, scene,
        progress = { if (motion.reduceMotion) 1f else playhead.value },
        onComplete = finish, onRetry = onRetry, onSkip = onSkip,
        failed = result != null && result !is NatalChartResult.Success, modifier = modifier)
}

@Composable
internal fun CalculationFilmFrame(
    profile: UserProfile,
    phase: NatalChartPhase,
    result: NatalChartResult?,
    shown: NatalChartData?,
    scene: Int,
    progress: () -> Float,
    onComplete: () -> Unit,
    onRetry: () -> Unit,
    onSkip: () -> Unit,
    failed: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val c = OrbitaraTheme.colors
    val motion = LocalMotionPreferences.current
    val raw = (result as? NatalChartResult.Success)?.chart
    val metadata = raw?.calculation
    val knownTime = !profile.hasUnknownBirthTime()
    BoxWithConstraints(modifier.fillMaxSize().background(c.canvas).clipToBounds()) {
        val largeText = LocalDensity.current.fontScale > 1.35f
        val compact = maxHeight < 700.dp
        val scroll = largeText || maxHeight < 620.dp
        val contentHeight = (maxHeight - 64.dp).coerceAtLeast(0.dp)
        Column(Modifier.fillMaxSize().systemBarsPadding().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().heightIn(min = contentHeight)
                .padding(horizontal = 28.dp, vertical = 18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("O R B I T A R A", fontFamily = OrbitaraSansFamily, fontSize = 10.sp,
                    letterSpacing = 2.sp, color = c.accentGold)
                Spacer(Modifier.height(if (compact) 18.dp else 24.dp))
                if (failed) {
                    FilmTitle("Let’s find\nyour sky.", compact)
                    Spacer(Modifier.height(28.dp))
                    Text(when (result) {
                        NatalChartResult.IncompleteBirthData -> "A complete birth date and place are needed. You can add them in Profile."
                        NatalChartResult.UnresolvedBirthPlace -> "We couldn’t locate that birth place. Try again, or update the place in Profile."
                        else -> "The calculation couldn’t finish. Your birth details are saved so you can try again."
                    }, fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 24.sp,
                        color = c.textSecondary, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(28.dp))
                    TodayPrimaryPill("Try the calculation again", onRetry, Modifier.fillMaxWidth())
                    TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Continue for now", color = c.textSecondary)
                    }
                } else {
                    AnimatedContent(scene, transitionSpec = {
                        if (motion.reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                        else fadeIn(tween(650, delayMillis = 140)) togetherWith fadeOut(tween(300)) using SizeTransform(clip = false)
                    }, label = "calculation_heading") { chapter ->
                        Column(Modifier.fillMaxWidth().heightIn(min = if (compact) 112.dp else 124.dp),
                            horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(listOf("THE COORDINATES", "THE MOMENT", "THE SUN", "THE MOON",
                                "THE GEOMETRY", "YOUR BIRTH CHART")[chapter],
                                fontFamily = OrbitaraSansFamily, fontSize = 9.sp, letterSpacing = 1.8.sp, color = c.textMuted)
                            Spacer(Modifier.height(14.dp))
                            FilmTitle(listOf("A place in\nthe world.", "Time becomes\na number.", "The Sun.\nYour centre.",
                                "The Moon.\nYour rhythm.", "The pattern\ncomes together.", "Where astrology\nmeets mathematics.")[chapter], compact || chapter == 5)
                        }
                    }
                    // One drawing surface survives every chapter; the instrument never fades out with the copy.
                    CalculationInstrument(scene, progress, metadata, shown, knownTime,
                        Modifier.fillMaxWidth().height(if (scroll) 190.dp else (contentHeight - 480.dp).coerceIn(190.dp, 270.dp)))
                    Spacer(Modifier.height(12.dp))
                    AnimatedContent(scene, transitionSpec = {
                        if (motion.reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                        else fadeIn(tween(550, delayMillis = 160)) togetherWith fadeOut(tween(250)) using SizeTransform(clip = false)
                    }, label = "calculation_derivation") { chapter ->
                        FilmDerivation(chapter, progress, profile, metadata, shown, knownTime)
                    }
                }
                Spacer(Modifier.height(24.dp))
                if (!failed) {
                    val caption = when {
                        scene == 5 && shown != null -> "A personal reading, rooted in your birth chart."
                        shown != null -> listOf("NEXT / YOUR MOMENT", "NEXT / YOUR SUN", "NEXT / YOUR MOON",
                            if (knownTime) "NEXT / YOUR EASTERN HORIZON" else "NEXT / THE CONNECTIONS", "NEXT / YOUR BIRTH CHART")[scene]
                        phase == NatalChartPhase.LocatingBirthPlace -> "Finding your birth place and historical time zone"
                        phase == NatalChartPhase.CheckingSaved -> "Reading your birth details"
                        else -> "Calculating the sky for your birth moment"
                    }
                    val isTeaser = shown != null && scene < 5
                    Text(caption, fontFamily = if (isTeaser) OrbitaraMonoFamily else OrbitaraSansFamily,
                        fontSize = if (isTeaser) 10.sp else 12.sp, lineHeight = 19.sp,
                        letterSpacing = if (isTeaser) .8.sp else 0.sp,
                        color = c.textSecondary, textAlign = TextAlign.Center,
                        modifier = Modifier.graphicsLayer {
                            alpha = if (motion.reduceMotion || shown == null) 1f else filmArrival(
                                CalculationFilmTiming.inScene(progress(), scene), if (isTeaser) .56f else .40f, .25f)
                        }.semantics { liveRegion = LiveRegionMode.Polite })
                    if (motion.reduceMotion && shown != null) {
                        Spacer(Modifier.height(16.dp))
                        TodayPrimaryPill("Continue", onComplete, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}

@Composable
private fun FilmTitle(text: String, compact: Boolean) {
    Text(text, fontFamily = OrbitaraSerifFamily, fontSize = if (compact) 34.sp else 36.sp,
        lineHeight = if (compact) 38.sp else 40.sp, textAlign = TextAlign.Center, color = OrbitaraTheme.colors.textPrimary)
}

/** Formula, substitution, result. Only supplied chart values are ever presented as results. */
@Composable
private fun FilmDerivation(scene: Int, progress: () -> Float, profile: UserProfile,
    metadata: ChartCalculation?, shown: NatalChartData?, knownTime: Boolean,
) {
    val c = OrbitaraTheme.colors
    val reduced = LocalMotionPreferences.current.reduceMotion
    val formula = when (scene) {
        0 -> "φ = latitude   ·   λ = longitude"
        1 -> "UTC = local time − UTC offset\nJD = t ÷ 86,400,000 + 2,440,587.5"
        2, 3 -> "sign = ⌊λ ÷ 30°⌋\ndegree = λ mod 30°"
        4 -> if (knownTime) "360° ÷ 12 = 30° per sign\nAscendant = eastern horizon ∩ ecliptic"
            else "Δλ = min(d, 360° − d)\nd = |λMoon − λSun|"
        else -> "A moment in time. Written in the sky."
    }
    Column(Modifier.fillMaxWidth().heightIn(min = 154.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(formula, fontFamily = if (scene == 5) OrbitaraSerifFamily else OrbitaraMonoFamily,
            fontSize = if (scene == 5) 19.sp else 11.sp, lineHeight = 21.sp,
            color = c.textSecondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(18.dp))
        Box(Modifier.width(32.dp).height(1.dp).background(c.accentGold.copy(alpha = .5f)))
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().graphicsLayer {
            val local = CalculationFilmTiming.inScene(progress(), scene)
            alpha = if (reduced || scene == 5) 1f else filmArrival(local, .16f, .30f)
            translationY = (1f - alpha) * 6.dp.toPx()
        }, horizontalAlignment = Alignment.CenterHorizontally) {
            when (scene) {
                0 -> {
                    Text(profile.birthPlace.ifBlank { "Finding your birthplace" }, fontFamily = OrbitaraSerifFamily,
                        fontSize = 24.sp, lineHeight = 29.sp, color = c.textPrimary, textAlign = TextAlign.Center)
                    val lat = metadata?.birthLatitude?.takeIf { it.isFinite() }
                    val lon = metadata?.birthLongitude?.takeIf { it.isFinite() }
                    FilmDetail(if (lat != null && lon != null) "${CalculationStory.number(abs(lat), 2)}° ${if (lat < 0) "S" else "N"}   /   ${CalculationStory.number(abs(lon), 2)}° ${if (lon < 0) "W" else "E"}"
                        else "Birth coordinates are being resolved")
                }
                1 -> {
                    val jd = metadata?.birthJulianDay?.takeIf { it.isFinite() }
                    Text(jd?.let { CalculationStory.number(it, 5) } ?: "Converting your birth moment", fontFamily = OrbitaraMonoFamily,
                        fontSize = if (jd == null) 16.sp else 25.sp, color = c.accentGold, textAlign = TextAlign.Center)
                    FilmDetail(if (!knownTime) "JULIAN DATE · NOON REFERENCE" else metadata?.birthUtcOffset?.let { "JULIAN DATE · UTC $it" } ?: "JULIAN DATE")
                }
                2, 3 -> {
                    val name = if (scene == 2) "Sun" else "Moon"
                    val body = shown?.getPlanet(name)?.takeIf { it.longitude.isFinite() }
                    Text(body?.rasiName?.takeIf { it.isNotBlank() } ?: "Finding your $name", fontFamily = OrbitaraSerifFamily,
                        fontSize = 29.sp, color = c.textPrimary)
                    FilmDetail(body?.let { CalculationStory.signEquation(it.longitude) } ?: "Waiting for the planetary positions")
                    if (scene == 3 && !knownTime) FilmDetail("Moon shown for a noon reference")
                }
                4 -> {
                    val rising = shown?.getPlanet("Ascendant")?.takeIf { knownTime && it.longitude.isFinite() }
                    Text(if (!knownTime) "A sky without a birth time" else shown?.ascendant?.takeIf { it.isNotBlank() }?.let { "$it Rising" }
                        ?: "Finding the eastern horizon", fontFamily = OrbitaraSerifFamily, fontSize = 25.sp,
                        color = c.textPrimary, textAlign = TextAlign.Center)
                    val sun = shown?.getPlanet("Sun")?.longitude
                    val moon = shown?.getPlanet("Moon")?.longitude
                    val separation = if (sun != null && moon != null && sun.isFinite() && moon.isFinite()) {
                        val delta = abs(((sun - moon) % 360.0 + 360.0) % 360.0)
                        min(delta, 360.0 - delta)
                    } else null
                    FilmDetail(if (rising != null) CalculationStory.signEquation(rising.longitude).orEmpty()
                        else if (!knownTime && separation != null) "Sun–Moon separation = ${CalculationStory.number(separation, 2)}°"
                        else if (!knownTime) "Rising needs a birth time" else "Mapping your horizon to the zodiac")
                }
                else -> {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Sun", "Moon", "Rising").forEachIndexed { index, label ->
                            Column(Modifier.weight(1f).graphicsLayer {
                                alpha = if (reduced) 1f else filmArrival(CalculationFilmTiming.inScene(progress(), scene), .10f + index * .12f, .26f)
                                translationY = (1f - alpha) * 4.dp.toPx()
                            }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(label.uppercase(), fontFamily = OrbitaraMonoFamily, fontSize = 9.sp,
                                    letterSpacing = 1.sp, color = c.accentGold)
                                Spacer(Modifier.height(7.dp))
                                val sign = if (label == "Rising") shown?.ascendant?.takeIf { knownTime } else shown?.getPlanet(label)?.rasiName
                                Text(sign?.takeIf { it.isNotBlank() } ?: "Open", fontFamily = OrbitaraSerifFamily,
                                    fontSize = 21.sp, color = c.textPrimary, textAlign = TextAlign.Center)
                            }
                        }
                    }
                    if (!knownTime) FilmDetail("Your Moon uses a noon reference; Rising needs a birth time")
                }
            }
        }
    }
}

internal fun filmArrival(local: Float, delay: Float, duration: Float): Float =
    FastOutSlowInEasing.transform(((local - delay) / duration).coerceIn(0f, 1f))

@Composable
private fun FilmDetail(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(text, fontFamily = OrbitaraMonoFamily, fontSize = 10.sp, lineHeight = 17.sp,
        color = OrbitaraTheme.colors.textSecondary, textAlign = TextAlign.Center)
}
