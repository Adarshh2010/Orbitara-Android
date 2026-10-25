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
                AnimatedContent(if (failed) -1 else scene, transitionSpec = {
                    if (motion.reduceMotion) EnterTransition.None togetherWith ExitTransition.None
                    else (fadeIn(tween(700, delayMillis = 180)) + slideInVertically(tween(1000)) { it / 40 }) togetherWith
                        fadeOut(tween(400)) using SizeTransform(clip = false)
                }, modifier = Modifier.fillMaxWidth(), label = "calculation_chapter") { chapter ->
                    if (chapter < 0) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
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
                        }
                    } else {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(listOf("01 / THE COORDINATES", "02 / THE MOMENT", "03 / THE SUN", "04 / THE MOON",
                                "05 / THE GEOMETRY", "06 / YOUR BIRTH CHART")[chapter],
                                fontFamily = OrbitaraMonoFamily, fontSize = 10.sp, letterSpacing = 1.2.sp, color = c.textMuted)
                            Spacer(Modifier.height(14.dp))
                            FilmTitle(listOf("A place in\nthe world.", "Time becomes\na number.", "The Sun.\nYour centre.",
                                "The Moon.\nYour rhythm.", "The pattern\ncomes together.", "Where astrology\nmeets mathematics.")[chapter], compact || chapter == 5)
                            CalculationInstrument(chapter, progress, metadata, shown, knownTime,
                                Modifier.fillMaxWidth().height(if (scroll) 170.dp else (contentHeight - 520.dp).coerceIn(160.dp, 240.dp)))
                            FilmDerivation(chapter, progress, profile, metadata, shown, knownTime)
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
                if (!failed) {
                    FilmSegments(scene, progress)
                    Spacer(Modifier.height(18.dp))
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
                    Spacer(Modifier.height(14.dp))
                    Text(when (metadata?.origin) {
                        "local" -> "JPL orbital elements · approximate model"
                        "ephemeris" -> "Planetary ephemeris · birth chart geometry"
                        else -> "BIRTHPLACE  /  TIME  /  SKY"
                    }, fontFamily = OrbitaraSansFamily, fontSize = 9.sp, lineHeight = 15.sp,
                        letterSpacing = .3.sp, color = c.textMuted, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun FilmTitle(text: String, compact: Boolean) {
    Text(text, fontFamily = OrbitaraSerifFamily, fontSize = if (compact) 34.sp else 40.sp,
        lineHeight = if (compact) 38.sp else 44.sp, textAlign = TextAlign.Center, color = OrbitaraTheme.colors.textPrimary)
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
            else "Δλ = min(|λ☽ − λ☉|, 360° − |λ☽ − λ☉|)"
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

private fun filmArrival(local: Float, delay: Float, duration: Float): Float =
    FastOutSlowInEasing.transform(((local - delay) / duration).coerceIn(0f, 1f))

@Composable
private fun FilmDetail(text: String) {
    Spacer(Modifier.height(8.dp))
    Text(text, fontFamily = OrbitaraMonoFamily, fontSize = 10.sp, lineHeight = 17.sp,
        color = OrbitaraTheme.colors.textSecondary, textAlign = TextAlign.Center)
}

@Composable
private fun FilmSegments(scene: Int, progress: () -> Float) {
    val c = OrbitaraTheme.colors
    Canvas(Modifier.width(168.dp).height(2.dp)) {
        val gap = 6.dp.toPx()
        val w = (size.width - gap * 5) / 6
        repeat(6) { index ->
            val start = Offset(index * (w + gap), 0f)
            drawLine(c.separator, start, start + Offset(w, 0f), size.height)
            val portion = if (index < scene) 1f else if (index == scene) CalculationFilmTiming.inScene(progress(), scene) else 0f
            drawLine(c.accentGold, start, start + Offset(w * portion, 0f), size.height)
        }
    }
}

/** Engraved instruments, not a physical solar-system simulation. Longitudes come from the chart. */
@Composable
private fun CalculationInstrument(scene: Int, progress: () -> Float, metadata: ChartCalculation?,
    shown: NatalChartData?, knownTime: Boolean, modifier: Modifier,
) {
    val c = OrbitaraTheme.colors
    val reduced = LocalMotionPreferences.current.reduceMotion
    val sun = ImageBitmap.imageResource(R.drawable.planet_sun)
    val moon = ImageBitmap.imageResource(R.drawable.planet_moon)
    val desaturate = remember { ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.2f) }) }
    Canvas(modifier.clearAndSetSemantics {}) {
        val local = if (reduced) 1f else CalculationFilmTiming.inScene(progress(), scene)
        val settle = FastOutSlowInEasing.transform(local)
        val center = this.center
        val radius = min(size.width * .35f, size.height * .36f)
        val ink = c.accentGold
        val faint = ink.copy(alpha = .20f)
        val fine = .6.dp.toPx()
        fun point(angle: Double, r: Float): Offset = center + Offset(cos(angle).toFloat(), sin(angle).toFloat()) * r
        fun disc(bitmap: ImageBitmap, pos: Offset, r: Float, filter: ColorFilter? = null, opacity: Float = 1f) {
            clipPath(Path().apply { addOval(Rect(pos - Offset(r, r), Size(r * 2, r * 2))) }) {
                drawImage(bitmap, dstOffset = IntOffset((pos.x - r).roundToInt(), (pos.y - r).roundToInt()),
                    dstSize = IntSize((r * 2).roundToInt().coerceAtLeast(1), (r * 2).roundToInt().coerceAtLeast(1)),
                    colorFilter = filter, alpha = opacity)
            }
        }
        // Four restrained registration marks, shared by the instruments as they dissolve.
        repeat(4) { i ->
            val angle = i * PI / 2
            drawLine(faint, point(angle, radius * 1.25f), point(angle, radius * 1.33f), fine)
        }
        when (scene) {
            0 -> {
                // Orthographic globe: hide the back hemisphere instead of drawing overlapping ellipses.
                val yaw = -Math.toRadians(metadata?.birthLongitude ?: 0.0) + (1f - settle) * .32
                val tilt = Math.toRadians(metadata?.birthLatitude ?: 15.0)
                fun project(lat: Double, lon: Double): Pair<Offset, Double> {
                    val x = cos(lat) * sin(lon + yaw)
                    val y = sin(lat) * cos(tilt) - cos(lat) * cos(lon + yaw) * sin(tilt)
                    val z = sin(lat) * sin(tilt) + cos(lat) * cos(lon + yaw) * cos(tilt)
                    return (center + Offset(x.toFloat() * radius, -y.toFloat() * radius)) to z
                }
                fun trace(latitude: Double?, longitude: Double?) {
                    val path = Path()
                    var visible = false
                    for (step in 0..180) {
                        val lat = latitude ?: (-PI / 2 + step * PI / 180)
                        val lon = longitude ?: (-PI + step * PI / 90)
                        val (p, depth) = project(lat, lon)
                        if (depth >= 0) { if (visible) path.lineTo(p.x, p.y) else path.moveTo(p.x, p.y) }
                        visible = depth >= 0
                    }
                    drawPath(path, faint, style = Stroke(fine))
                }
                for (lat in -60..60 step 30) trace(Math.toRadians(lat.toDouble()), null)
                for (lon in -180 until 180 step 30) trace(null, Math.toRadians(lon.toDouble()))
                drawCircle(ink.copy(alpha = .55f), radius, center, style = Stroke(.8.dp.toPx()))
                drawArc(faint, -50f, 280f, false, center - Offset(radius * 1.12f, radius * 1.12f),
                    Size(radius * 2.24f, radius * 2.24f), style = Stroke(fine))
                if (metadata?.birthLatitude != null && metadata.birthLongitude != null) {
                    val pin = project(Math.toRadians(metadata.birthLatitude), Math.toRadians(metadata.birthLongitude)).first
                    drawCircle(c.canvas, 6.dp.toPx(), pin)
                    drawCircle(ink, 2.4.dp.toPx(), pin)
                    drawCircle(ink.copy(alpha = .45f), 6.dp.toPx(), pin, style = Stroke(fine))
                    drawLine(faint, pin + Offset(9.dp.toPx(), 0f), pin + Offset(radius * .60f, 0f), fine)
                }
            }
            1 -> {
                repeat(60) { i ->
                    val angle = i * PI / 30 - PI / 2
                    val major = i % 5 == 0
                    drawLine(if (major) ink.copy(alpha = .55f) else faint, point(angle, radius),
                        point(angle, radius - (if (major) 8.dp else 3.dp).toPx()), fine)
                }
                drawCircle(faint, radius * .76f, center, style = Stroke(fine))
                val angle = -.5 * PI + settle * PI * .45
                drawLine(ink.copy(alpha = .7f), center, point(angle, radius * .68f), .8.dp.toPx())
                drawLine(faint, center, point(-.5 * PI + settle * .22, radius * .45f), 1.dp.toPx())
                drawCircle(ink, 2.dp.toPx(), center)
                drawArc(ink.copy(alpha = .6f), -90f, 35f + settle * 75f, false,
                    center - Offset(radius * 1.12f, radius * 1.12f), Size(radius * 2.24f, radius * 2.24f), style = Stroke(fine))
            }
            2, 3 -> {
                val body = shown?.getPlanet(if (scene == 2) "Sun" else "Moon")
                drawCircle(faint, radius, center, style = Stroke(fine))
                repeat(12) { i ->
                    val angle = i * PI / 6 - PI / 2
                    drawLine(faint, point(angle, radius * .94f), point(angle, radius * 1.06f), fine)
                }
                val longitude = body?.longitude?.takeIf { it.isFinite() }
                if (longitude != null) {
                    val angle = Math.toRadians(longitude - 90)
                    val sweep = (((longitude % 360) + 360) % 360).toFloat()
                    drawArc(ink.copy(alpha = .65f), -90f, sweep * settle, false,
                        center - Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(1.dp.toPx()))
                    drawLine(faint, point(angle, radius * .57f), point(angle, radius), fine)
                    // The reading mark travels with the arc and rests at the supplied longitude.
                    drawCircle(ink, 2.4.dp.toPx(), point(Math.toRadians((sweep * settle - 90).toDouble()), radius))
                }
                // Real planetary photographs; the circle around them is a longitude instrument.
                val r = radius * (.52f + settle * .035f)
                disc(if (scene == 2) sun else moon, center, r, if (scene == 2) desaturate else null)
            }
            4 -> {
                drawCircle(ink.copy(alpha = .45f), radius, center, style = Stroke(fine))
                drawCircle(faint, radius * .83f, center, style = Stroke(fine))
                repeat(12) { i ->
                    val angle = i * PI / 6 - PI / 2
                    drawLine(faint, point(angle, radius * .83f), point(angle, radius * 1.06f), fine)
                }
                val bodies = shown?.planets.orEmpty().filter {
                    it.longitude.isFinite() && (knownTime || it.name !in listOf("Ascendant", "Rising"))
                }
                bodies.forEachIndexed { index, body ->
                    val angle = Math.toRadians(body.longitude - 90)
                    val arrive = ((local * 2f) - index * .045f).coerceIn(0f, 1f)
                    drawLine(ink.copy(alpha = .16f * arrive), center, point(angle, radius * .76f), fine)
                    drawCircle(ink.copy(alpha = .8f * arrive), 2.dp.toPx(), point(angle, radius * .76f))
                }
                drawLine(ink.copy(alpha = .35f), point(PI, radius * 1.14f), point(0.0, radius * 1.14f), fine)
                drawCircle(ink, 2.dp.toPx(), center)
            }
            else -> {
                val positions = listOf(Offset(size.width * .18f, center.y), center, Offset(size.width * .82f, center.y))
                val join = if (reduced) 1f else filmArrival(local, .08f, .50f)
                drawLine(faint, positions.first(), positions.first() + (positions.last() - positions.first()) * join, fine)
                positions.forEachIndexed { index, target ->
                    val arrival = if (reduced) 1f else filmArrival(local, .10f + index * .12f, .26f)
                    val pos = target + Offset(0f, (1f - arrival) * 4.dp.toPx())
                    val r = radius * .26f
                    drawCircle(c.canvas, r * 1.4f, pos)
                    drawArc(ink.copy(alpha = .32f * arrival), -90f, 360f * arrival, false,
                        pos - Offset(r * 1.4f, r * 1.4f), Size(r * 2.8f, r * 2.8f), style = Stroke(fine))
                    when (index) {
                        0 -> disc(sun, pos, r, desaturate, arrival)
                        1 -> disc(moon, pos, r, opacity = arrival)
                        2 -> {
                            drawLine(ink.copy(alpha = arrival), pos - Offset(r, 0f), pos + Offset(r, 0f), fine)
                            drawArc(ink.copy(alpha = arrival * if (knownTime) 1f else .3f), 180f, 180f, false,
                                pos - Offset(r * .7f, r * .7f), Size(r * 1.4f, r * 1.4f), style = Stroke(.9.dp.toPx()))
                        }
                    }
                }
            }
        }
    }
}
