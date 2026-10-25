package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.orbitara.astrology.R
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.sky.*
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.utils.*
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlin.math.*

/** Presentation time, never a percentage of network/CPU work. The real cast runs alongside it. */
internal object CalculationFilmTiming {
    const val AssemblyMs = 5200
    const val RevealMs = 2600
    const val TotalMs = AssemblyMs + RevealMs
    fun scene(t: Float) = when {
        t < .23f -> 0
        t < .43f -> 1
        t < .72f -> 2
        else -> 3
    }
    fun inScene(t: Float, scene: Int): Float {
        val cuts = floatArrayOf(0f, .23f, .43f, .72f, 1f)
        return ((t - cuts[scene]) / (cuts[scene + 1] - cuts[scene])).coerceIn(0f, 1f)
    }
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
    val finish = {
        if (!handedOff) { handedOff = true; complete() }
    }
    LaunchedEffect(motion.reduceMotion) {
        if (motion.reduceMotion) return@LaunchedEffect
        // A continuous derivation sequence, not a series of artificial calculation delays.
        playhead.animateTo(.70f, tween(CalculationFilmTiming.AssemblyMs, easing = LinearEasing))
        val resolved = snapshotFlow { latestResult }.filterNotNull().first()
        if (resolved is NatalChartResult.Success) {
            playhead.animateTo(1f, tween(CalculationFilmTiming.RevealMs, easing = LinearEasing))
            finish()
        }
    }
    val scene by remember(motion.reduceMotion, shown) { derivedStateOf {
        if (motion.reduceMotion && shown != null) 3 else CalculationFilmTiming.scene(playhead.value)
    } }
    val haptic = rememberHapticFeedback()
    LaunchedEffect(scene) {
        if (scene > 0 && !motion.reduceMotion) haptic.play(
            if (scene == 3) HapticFeedbackType.CelestialResonance else HapticFeedbackType.Selection)
    }
    val failed = result != null && result !is NatalChartResult.Success
    CalculationFilmFrame(profile, phase, result, shown, scene,
        progress = { if (motion.reduceMotion) 1f else playhead.value },
        onComplete = finish, onRetry = onRetry, onSkip = onSkip,
        failed = failed, modifier = modifier)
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
    val metadata = (result as? NatalChartResult.Success)?.chart?.calculation
    val knownTime = !profile.hasUnknownBirthTime()
    val date = profile.birthDateOrNull()?.let {
        it.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.getDefault()))
    }.orEmpty()
    val title = when {
        failed -> "Let’s find your sky."
        scene == 0 -> "The moment\nyou arrived."
        scene == 1 -> "Time becomes\na number."
        scene == 2 -> "Your sky is\ntaking shape."
        else -> "Three lights.\nYour beginning."
    }
    BoxWithConstraints(modifier.fillMaxSize().background(c.canvas).clipToBounds()) {
        val largeText = LocalDensity.current.fontScale > 1.35f
        val compact = maxHeight < 650.dp || largeText
        EngravedSky(SkyPlate.ORION, Modifier.fillMaxSize(), SkyPlacement.Vignette,
            intensity = if (c.isDark) .32f else .24f, grain = false)
        // Quiet masks keep the cinematic sky out of the title and legal/source text.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(c.canvas.copy(alpha = .84f),
            c.canvas.copy(alpha = .04f), c.canvas.copy(alpha = .04f), c.canvas.copy(alpha = .94f)))))
        val column = if (largeText) Modifier.fillMaxSize().verticalScroll(rememberScrollState()) else Modifier.fillMaxSize()
        Column(column.statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("O R B I T A R A", fontFamily = OrbitaraSansFamily, fontSize = 11.sp, color = c.accentGold, modifier = Modifier.weight(1f))
                if (shown != null && !failed) TextButton(onClick = onComplete, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (motion.reduceMotion) "Continue" else "Skip animation", fontFamily = OrbitaraSansFamily,
                        fontSize = 12.sp, color = c.textMuted)
                }
            }
            Spacer(Modifier.height(if (compact) 8.dp else 20.dp))
            AnimatedContent(title, transitionSpec = {
                if (motion.reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                else (fadeIn(tween(480)) + slideInVertically(tween(650)) { it / 5 }) togetherWith fadeOut(tween(260))
            }, label = "calculation_title") { text ->
                Text(text, fontFamily = OrbitaraSerifFamily, fontSize = if (compact) 34.sp else 42.sp,
                    lineHeight = if (compact) 38.sp else 46.sp, textAlign = TextAlign.Center, color = c.textPrimary)
            }
            Spacer(Modifier.height(8.dp))
            val subtitle = if (failed) "Your birth details stay yours. We can try the calculation again." else when (scene) {
                0 -> listOf(date, profile.birthTime.takeIf { knownTime }, profile.birthPlace.substringBefore(',').takeIf { it.isNotBlank() }).filterNotNull().filter { it.isNotBlank() }.joinToString("  /  ")
                1 -> if (knownTime) "Your birth moment, aligned with the sky" else "A noon reference for your birth date"
                2 -> "Sun, Moon and the eastern horizon"
                else -> if (knownTime) "The first three coordinates of your chart" else "Your Moon uses a noon reference; Rising needs a birth time"
            }
            Text(subtitle, fontFamily = OrbitaraSansFamily, fontSize = 13.sp, lineHeight = 20.sp,
                textAlign = TextAlign.Center, color = c.textSecondary, modifier = Modifier.fillMaxWidth())

            Box(if (largeText) Modifier.fillMaxWidth().height(270.dp) else Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                AnimatedContent(scene, transitionSpec = {
                    if (motion.reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                    else (fadeIn(tween(650)) + scaleIn(tween(800), initialScale = .91f)) togetherWith fadeOut(tween(450))
                }, modifier = Modifier.matchParentSize(), label = "instrument_transformation") { instrumentScene ->
                    CalculationInstrument(instrumentScene, progress, metadata, shown, knownTime, Modifier.fillMaxSize())
                }
                if (!failed) when (scene) {
                    0 -> Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(profile.birthPlace.takeIf { it.isNotBlank() } ?: "Locating the birth place", fontFamily = OrbitaraSerifFamily,
                            fontSize = 25.sp, lineHeight = 30.sp, color = c.textPrimary, textAlign = TextAlign.Center)
                        if (metadata?.birthLatitude != null && metadata.birthLongitude != null) {
                            Text("${CalculationStory.number(metadata.birthLatitude, 2)}°  /  ${CalculationStory.number(metadata.birthLongitude, 2)}°",
                                fontFamily = OrbitaraMonoFamily, fontSize = 13.sp, color = c.accentGold)
                        }
                    }
                    1 -> Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("JULIAN DATE", fontFamily = OrbitaraSansFamily, fontSize = 10.sp, letterSpacing = 2.sp, color = c.accentGold)
                        Spacer(Modifier.height(12.dp))
                        val jd = metadata?.birthJulianDay?.takeIf { it.isFinite() }
                        ResolvingEquation(if (jd != null) CalculationStory.number(jd, 5) else "JD = t ÷ 86,400,000 + 2,440,587.5",
                            scene, progress, fontSize = if (largeText) 22.sp else 29.sp)
                        Spacer(Modifier.height(10.dp))
                        metadata?.birthUtcOffset?.let {
                            Text("UTC $it", fontFamily = OrbitaraMonoFamily, fontSize = 13.sp, color = c.textSecondary)
                        }
                    }
                    2 -> Column(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        val focus by remember { derivedStateOf { if (progress() < .57f) "Sun" else "Moon" } }
                        val body = shown?.getPlanet(focus)
                        Text(if (body != null) "$focus  /  ${body.rasiName}" else "Locating the $focus",
                            fontFamily = OrbitaraSerifFamily, fontSize = 27.sp, color = c.textPrimary)
                        if (body != null) {
                            val original = (result as? NatalChartResult.Success)?.chart?.getPlanet(focus)
                            val arithmetic = original?.let { CalculationStory.longitudeEquation(it.longitude, body.longitude) }
                                ?: "λ = ${CalculationStory.number(body.longitude, 2)}°"
                            ResolvingEquation(arithmetic, scene, progress, 14.sp)
                        }
                    }
                    else -> if (shown != null) {
                        Row(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Sun", "Moon", "Rising").forEach { label ->
                                val sign = if (label == "Rising") shown.ascendant.takeIf { knownTime }.orEmpty()
                                    else shown.getPlanet(label)?.rasiName.orEmpty()
                                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(label.uppercase(), fontFamily = OrbitaraSansFamily, fontSize = 10.sp, letterSpacing = 1.2.sp, color = c.accentGold)
                                    Spacer(Modifier.height(5.dp))
                                    Text(sign.ifBlank { "Open" }, fontFamily = OrbitaraSerifFamily, fontSize = if (largeText) 17.sp else 24.sp,
                                        lineHeight = if (largeText) 22.sp else 28.sp, textAlign = TextAlign.Center, color = c.textPrimary)
                                }
                            }
                        }
                    }
                }
            }
            if (failed) {
                Text(when (result) {
                    NatalChartResult.IncompleteBirthData -> "A complete birth date and place are needed. You can add them in Profile."
                    NatalChartResult.UnresolvedBirthPlace -> "We couldn’t locate that birth place. Try again, or update the place in Profile."
                    else -> "The calculation couldn’t finish. Try again, or return to it from Profile."
                }, fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 23.sp, color = c.textSecondary, textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                TodayPrimaryPill("Try the calculation again", onRetry, Modifier.fillMaxWidth())
                TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) { Text("Continue for now", color = c.textSecondary) }
            } else {
                val equation = when (scene) {
                    0 -> "birth moment + latitude + longitude"
                    1 -> "JD = t ÷ 86,400,000 + 2,440,587.5"
                    2 -> if (metadata?.origin == "local") "E − e sin E = M" else "360° ÷ 12 = 30° per sign"
                    else -> "mathematics × astrology"
                }
                ResolvingEquation(equation, scene, progress, 14.sp)
                Spacer(Modifier.height(10.dp))
                val caption = when {
                    scene == 3 && shown != null -> "Your chart is ready"
                    shown != null -> listOf("Setting your coordinates", "Converting the birth moment", "Mapping planetary positions", "Your chart is ready")[scene]
                    phase == NatalChartPhase.LocatingBirthPlace -> "Locating your birth place and historical time zone"
                    phase == NatalChartPhase.CheckingSaved -> "Reading your birth details"
                    else -> "Calculating planetary positions for your birth moment"
                }
                Text(caption, fontFamily = OrbitaraSansFamily, fontSize = 13.sp, lineHeight = 20.sp,
                    color = c.textSecondary, textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                Spacer(Modifier.height(18.dp))
                FilmSegments(scene, progress)
                Spacer(Modifier.height(16.dp))
                val source = when (metadata?.origin) {
                    "local" -> "NASA JPL orbital elements / lunar equations\nOrbitara’s approximate mathematical model"
                    "ephemeris" -> "Planetary ephemeris / mathematical chart mapping"
                    else -> "ASTROLOGY, MATHEMATICALLY"
                }
                Text(source, fontFamily = OrbitaraSansFamily, fontSize = 10.sp, lineHeight = 16.sp,
                    letterSpacing = .4.sp, color = c.textMuted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

/** Reveals characters from the actual value; it never invents random intermediate numbers. */
@Composable
private fun ResolvingEquation(value: String, scene: Int, progress: () -> Float, fontSize: TextUnit) {
    val c = OrbitaraTheme.colors
    val text by remember(value, scene) { derivedStateOf {
        val local = CalculationFilmTiming.inScene(progress(), scene)
        value.take((value.length * (local * 2.5f).coerceIn(.08f, 1f)).roundToInt().coerceAtLeast(1))
    } }
    Text(text, fontFamily = OrbitaraMonoFamily, fontSize = fontSize, lineHeight = (fontSize.value * 1.35f).sp,
        textAlign = TextAlign.Center, color = c.accentGold,
        modifier = Modifier.semantics { contentDescription = value })
}

@Composable
private fun FilmSegments(scene: Int, progress: () -> Float) {
    val c = OrbitaraTheme.colors
    Canvas(Modifier.width(144.dp).height(2.dp)) {
        val gap = 8.dp.toPx()
        val w = (size.width - gap * 3) / 4
        repeat(4) { index ->
            val start = Offset(index * (w + gap), 0f)
            drawLine(c.separator, start, start + Offset(w, 0f), size.height)
            val portion = if (index < scene) 1f else if (index == scene) CalculationFilmTiming.inScene(progress(), scene) else 0f
            drawLine(c.accentGold, start, start + Offset(w * portion, 0f), size.height)
        }
    }
}

/** An illustrated coordinate instrument. Orbital paths are schematic; longitudes are real. */
@Composable
private fun CalculationInstrument(
    scene: Int, progress: () -> Float, metadata: ChartCalculation?, shown: NatalChartData?, knownTime: Boolean, modifier: Modifier,
) {
    val c = OrbitaraTheme.colors
    val ambient = if (LocalMotionPreferences.current.allowAmbientMotion) {
        rememberInfiniteTransition(label = "calculation_orbital_motion").animateFloat(0f, 1f,
            infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart), label = "orbital_phase")
    } else remember { mutableFloatStateOf(0f) }
    val sun = ImageBitmap.imageResource(R.drawable.planet_sun)
    val moon = ImageBitmap.imageResource(R.drawable.planet_moon)
    val monochrome = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.15f) }) }
    Canvas(modifier) {
        val t = progress()
        val local = CalculationFilmTiming.inScene(t, scene)
        val settle = CubicBezierEasing(.16f, 1f, .3f, 1f).transform(local)
        val center = Offset(size.width * .5f, size.height * .45f)
        val radius = min(size.width * .34f, size.height * .33f)
        val ink = c.accentGold
        val faint = ink.copy(alpha = .19f)
        // Fine reference lines extend beyond the instrument into the page.
        drawLine(faint, Offset(0f, center.y), Offset(size.width, center.y), .5.dp.toPx())
        drawLine(faint, Offset(center.x, 0f), Offset(center.x, size.height), .5.dp.toPx())
        when (scene) {
            0 -> {
                val yaw = -(metadata?.birthLongitude?.toFloat() ?: 0f) - 65f + settle * 65f
                rotate(-15f + settle * 15f, center) {
                    drawCircle(ink.copy(alpha = .55f), radius, center, style = Stroke(.8.dp.toPx()))
                    for (i in -3..3) {
                        val y = i / 4f
                        val half = radius * sqrt(1f - y * y)
                        drawOval(faint, Offset(center.x - half, center.y + radius * y - radius * .095f),
                            Size(half * 2, radius * .19f), style = Stroke(.55.dp.toPx()))
                    }
                    for (i in 0..5) {
                        val width = abs(cos(Math.toRadians((i * 30f + yaw).toDouble()))).toFloat() * radius
                        drawOval(faint, Offset(center.x - width, center.y - radius), Size(width * 2, radius * 2), style = Stroke(.55.dp.toPx()))
                    }
                    val lat = Math.toRadians(metadata?.birthLatitude ?: 0.0)
                    val lon = Math.toRadians((metadata?.birthLongitude ?: 0.0) + yaw)
                    if (metadata?.birthLatitude != null && metadata.birthLongitude != null) {
                        val pin = center + Offset((cos(lat) * sin(lon) * radius).toFloat(), (-sin(lat) * radius).toFloat())
                        drawLine(ink.copy(alpha = .6f), pin, pin + Offset(radius * .4f, -radius * .4f), .6.dp.toPx())
                        drawCircle(c.canvas, 5.dp.toPx(), pin)
                        drawCircle(ink, 2.5.dp.toPx(), pin)
                        drawCircle(ink.copy(alpha = (1f - local) * .5f), (8f + local * 22f).dp.toPx(), pin, style = Stroke(.6.dp.toPx()))
                    }
                }
                val sweep = -150f + local * 240f
                drawArc(ink.copy(alpha = .65f), sweep, 55f, false, center - Offset(radius * 1.16f, radius * 1.16f),
                    Size(radius * 2.32f, radius * 2.32f), style = Stroke(1.dp.toPx(), cap = StrokeCap.Round))
            }
            1 -> {
                val clockRadius = radius * (1.1f - settle * .25f)
                for (i in 0 until 60) {
                    val angle = Math.toRadians(i * 6.0 + local * 28)
                    val a = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * clockRadius
                    val b = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * (clockRadius + if (i % 5 == 0) 8.dp.toPx() else 3.dp.toPx())
                    drawLine(if (i % 5 == 0) ink.copy(alpha = .65f) else faint, a, b, .6.dp.toPx())
                }
                // The broken ring opens around the resolving date, with a moving reference mark.
                drawArc(ink.copy(alpha = .4f), -90f + local * 70f, 100f + settle * 120f, false,
                    center - Offset(clockRadius * 1.24f, clockRadius * 1.24f), Size(clockRadius * 2.48f, clockRadius * 2.48f), style = Stroke(.8.dp.toPx()))
                drawLine(faint, Offset(size.width * .1f, center.y + radius * .65f), Offset(size.width * .9f, center.y + radius * .65f), .5.dp.toPx())
            }
            2, 3 -> {
                val dissolve = if (scene == 3) settle else 0f
                val diagramAlpha = 1f - dissolve
                for (i in 1..3) {
                    val r = radius * (.55f + .24f * i)
                    drawOval(ink.copy(alpha = .28f * diagramAlpha), center - Offset(r, r * .68f),
                        Size(r * 2, r * 1.36f), style = Stroke(.65.dp.toPx()))
                }
                drawCircle(ink.copy(alpha = diagramAlpha), 3.dp.toPx(), center)
                val bodies = listOf("Sun", "Moon", "Ascendant")
                bodies.forEachIndexed { index, name ->
                    if (name == "Ascendant" && !knownTime) return@forEachIndexed
                    val body = shown?.getPlanet(name)
                    if (body == null || !body.longitude.isFinite()) return@forEachIndexed
                    val target = Math.toRadians(body.longitude - 90)
                    // Sweep towards the supplied longitude, then settle into the three-light reveal.
                    val travel = if (scene == 2) (1f - settle) * Math.PI * (1.1 + index * .22) else 0.0
                    val angle = target - travel
                    val r = radius * (.72f + index * .26f)
                    val orbital = center + Offset((cos(angle) * r).toFloat(), (sin(angle) * r * .68).toFloat())
                    val final = Offset(size.width * (.18f + index * .32f), center.y)
                    val pos = orbital + (final - orbital) * dissolve
                    val shownFraction = if (scene == 3) 1f else ((local - index * .14f) * 3).coerceIn(0f, 1f)
                    if (shownFraction <= 0f) return@forEachIndexed
                    drawLine(ink.copy(alpha = .32f * diagramAlpha), center, pos, .6.dp.toPx())
                    drawCircle(ink.copy(alpha = .25f * shownFraction), (if (scene == 3) 28 else 21).dp.toPx(), pos, style = Stroke(.65.dp.toPx()))
                    val disc = (if (scene == 3) 20 else if (name == "Sun") 20 else 15).dp.toPx() * shownFraction
                    if (name == "Ascendant") {
                        drawLine(ink, pos - Offset(disc, 0f), pos + Offset(disc, 0f), 1.dp.toPx())
                        drawArc(ink, 180f, 180f, false, pos - Offset(disc * .65f, disc * .65f), Size(disc * 1.3f, disc * 1.3f), style = Stroke(1.dp.toPx()))
                    } else {
                        val bitmap = if (name == "Sun") sun else moon
                        clipPath(Path().apply { addOval(Rect(pos - Offset(disc, disc), Size(disc * 2, disc * 2))) }) {
                            drawImage(bitmap, dstOffset = IntOffset((pos.x - disc).roundToInt(), (pos.y - disc).roundToInt()),
                                dstSize = IntSize((disc * 2).roundToInt().coerceAtLeast(1), (disc * 2).roundToInt().coerceAtLeast(1)),
                                alpha = shownFraction, colorFilter = if (name == "Sun") monochrome else null)
                        }
                    }
                }
                if (scene == 3) {
                    val a = Offset(size.width * .18f, center.y)
                    val b = Offset(size.width * .82f, center.y)
                    drawLine(ink.copy(alpha = .2f * settle), a, b, .5.dp.toPx())
                }
                // Waiting for a real response: orbital tracers remain alive without fake bodies.
                if (shown == null) repeat(3) { index ->
                    val angle = t * 12 + ambient.value * 2 * Math.PI + index * 2.1
                    val r = radius * (.72f + index * .26f)
                    drawCircle(ink.copy(alpha = .5f), 1.6.dp.toPx(), center + Offset((cos(angle) * r).toFloat(), (sin(angle) * r * .68).toFloat()))
                }
            }
        }
    }
}
