package com.orbitara.astrology.ui.home.today

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.data.TodayMoonPlan
import com.orbitara.astrology.theme.CelestialObsidianPalette
import com.orbitara.astrology.theme.LocalOrbitaraColors
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

private const val BACK = 7
private const val AHEAD = 29
private val Settle = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

/**
 * The Moon, night by night: one large Moon on a dark page that fills and empties under the
 * reader's thumb, a week back and a whole cycle ahead. Every night is the same 9 PM calculation
 * as the Moon on Home. Always the night palette, in both themes: the Moon belongs on the dark.
 *
 * Nothing bounces: a fling slows down and comes to rest exactly on a night, each night passes
 * with one light tap, and words change inside a space of fixed height.
 */
@Composable
internal fun MoonNightsPage(
    plan: TodayMoonPlan,
    tonight: LocalMoonSky,
    onDismiss: () -> Unit,
    onAskImpact: (String) -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val view = LocalView.current
        SideEffect {
            (view.parent as? DialogWindowProvider)?.window?.let { window ->
                WindowCompat.getInsetsController(window, view).run {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
        CompositionLocalProvider(LocalOrbitaraColors provides CelestialObsidianPalette) {
            // Five weeks of skies, worked out off the main thread so the page opens at once.
            val skies by produceState<List<LocalMoonSky>?>(null, plan, tonight) {
                value = withContext(Dispatchers.Default) {
                    (-BACK..AHEAD).map { if (it == 0) tonight else plan.sky(-it.toLong()) }
                }
            }
            val ready = skies
            if (ready != null) MoonNightsContent(ready, onDismiss, onAskImpact)
            else androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black))
        }
    }
}

@Composable
internal fun MoonNightsContent(
    skies: List<LocalMoonSky>,
    onDismiss: () -> Unit,
    onAskImpact: (String) -> Unit,
) {
    val c = rememberTodayColors()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    // Angles that only ever grow, so the light can be read between two nights.
    val angles = remember(skies) {
        FloatArray(skies.size).also { out ->
            skies.forEachIndexed { i, sky ->
                var a = sky.filmAngle
                if (i > 0) while (a < out[i - 1]) a += 360f
                out[i] = a
            }
        }
    }
    val day = remember { Animatable(if (reduceMotion) 0f else -BACK.toFloat()) }
    LaunchedEffect(Unit) {
        day.updateBounds(-BACK.toFloat(), AHEAD.toFloat())
        if (!reduceMotion) day.animateTo(0f, tween(2200, 120, Settle))
    }
    val night by remember { derivedStateOf { day.value.roundToInt().coerceIn(-BACK, AHEAD) } }
    fun elongation(): Float {
        val at = (day.value + BACK).coerceIn(0f, (angles.size - 1).toFloat())
        val i = floor(at).toInt()
        val j = (i + 1).coerceAtMost(angles.lastIndex)
        return angles[i] + (angles[j] - angles[i]) * (at - i)
    }
    val ticked = remember { intArrayOf(Int.MIN_VALUE) }
    val perDay = with(LocalDensity.current) { 44.dp.toPx() }
    val drag = rememberDraggableState { delta -> scope.launch { day.snapTo(day.value - delta / perDay) } }
    LaunchedEffect(night) {
        if (ticked[0] != Int.MIN_VALUE && day.targetValue != 0f) haptic.play(HapticFeedbackType.Selection)
        ticked[0] = night
    }
    val appear = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(900, easing = Settle)) }

    val sky = skies[night + BACK]
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(sky, locale) { sky.localDate.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)) }
    fun phase(s: LocalMoonSky) = s.phaseName.lowercase().replaceFirstChar { it.uppercase() }
    fun label(n: Int, d: String) = when (n) { 0 -> "Tonight"; -1 -> "Last night"; 1 -> "Tomorrow night"; else -> d }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(androidx.compose.ui.graphics.Color.Black)
            .draggable(
                state = drag,
                orientation = Orientation.Horizontal,
                onDragStarted = { day.stop() },
                onDragStopped = { velocity ->
                    val landing = androidx.compose.animation.core.FloatExponentialDecaySpec(frictionMultiplier = 1.6f)
                        .getTargetValue(day.value, -velocity / perDay)
                    day.animateTo(
                        landing.roundToInt().coerceIn(-BACK, AHEAD).toFloat(),
                        spring(dampingRatio = 1f, stiffness = 90f),
                        initialVelocity = 0f,
                    )
                },
            )
            .systemBarsPadding(),
    ) {
        val moon = minOf(maxWidth * 0.84f, maxHeight * 0.44f, 420.dp)
        val page = maxHeight
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = page),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.Start).padding(start = 8.dp).size(48.dp)) {
                Icon(OrbitaraIcons.Close, contentDescription = "Close", tint = c.ink, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height((page * 0.05f).coerceAtLeast(8.dp)))
            MoonFilm(
                elongation = ::elongation,
                size = moon,
                modifier = Modifier.graphicsLayer {
                    alpha = appear.value
                    val s = 0.94f + 0.06f * appear.value
                    scaleX = s; scaleY = s
                },
            )
            Spacer(Modifier.height((page * 0.045f).coerceAtLeast(12.dp)))
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 124.dp)
                    .padding(horizontal = 24.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "The Moon, night by night"
                        stateDescription = "${label(night, date)}: ${phase(sky)}, ${sky.illuminatedPercent} percent lit, in ${sky.moonSignWestern}"
                        progressBarRangeInfo = ProgressBarRangeInfo(night.toFloat(), -BACK.toFloat()..AHEAD.toFloat(), BACK + AHEAD - 1)
                        setProgress { to -> scope.launch { day.snapTo(to.roundToInt().toFloat()) }; true }
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TodayEyebrow(label(night, date))
                Spacer(Modifier.height(10.dp))
                AnimatedContent(
                    targetState = phase(sky),
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                    contentAlignment = Alignment.Center,
                    label = "moon_phase_name",
                ) { name ->
                    Text(name, style = OrbitaraHeroHeadline.copy(fontSize = 40.sp, lineHeight = 46.sp), color = c.ink,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "In ${sky.moonSignWestern}  ·  ${sky.illuminatedPercent}% lit",
                    style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 28.sp, fontFeatureSettings = "lnum, tnum"),
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(20.dp))
            NightRuler(position = { day.value }, skies = skies)
            Spacer(Modifier.height(20.dp))
            Text(
                "What this night means for you",
                style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 27.sp),
                color = c.gold,
                modifier = Modifier
                    .pressable(role = Role.Button) {
                        onAskImpact(
                            if (night == 0) moonImpactQuestion(sky)
                            else "On $date the Moon is ${phase(sky).lowercase()} in ${sky.moonSignWestern}. How does that night affect me?",
                        )
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
            // Always takes its space, so nothing moves when it fades in.
            val away by animateFloatAsState(if (night == 0) 0f else 1f, tween(220), label = "moon_back")
            Text(
                "Back to tonight",
                style = TodayCaption.copy(fontSize = 15.sp),
                color = c.inkSecondary,
                modifier = Modifier
                    .graphicsLayer { alpha = away }
                    .pressable(enabled = night != 0, role = Role.Button) {
                        scope.launch { day.animateTo(0f, if (reduceMotion) androidx.compose.animation.core.snap() else tween(1100, easing = Settle)) }
                    }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** A ruler of nights under a fixed gold mark. New Moons are an open ring, Full Moons a filled one. */
@Composable
private fun NightRuler(position: () -> Float, skies: List<LocalMoonSky>) {
    val c = rememberTodayColors()
    Canvas(Modifier.fillMaxWidth().height(52.dp)) {
        val step = 22.dp.toPx()
        val base = size.height - 8.dp.toPx()
        val mid = size.width / 2f
        val at = position()
        val reach = ceil(mid / step).toInt() + 1
        for (n in (at.roundToInt() - reach)..(at.roundToInt() + reach)) {
            if (n < -BACK || n > AHEAD) continue
            val x = mid + (n - at) * step
            // Ticks fade toward the edges of the page.
            val fade = (1f - abs(x - mid) / mid).coerceIn(0f, 1f)
            val tall = if (n == 0) 16.dp.toPx() else 9.dp.toPx()
            drawLine(c.ink.copy(alpha = 0.55f * fade), Offset(x, base), Offset(x, base - tall), 1.dp.toPx(), StrokeCap.Round)
            val name = skies[n + BACK].phaseName
            val before = skies.getOrNull(n + BACK - 1)?.phaseName
            if (name != before && (name == "New Moon" || name == "Full Moon")) {
                val o = Offset(x, base - 26.dp.toPx())
                if (name == "Full Moon") drawCircle(c.ink.copy(alpha = fade), 3.5.dp.toPx(), o)
                else drawCircle(c.ink.copy(alpha = fade), 3.5.dp.toPx(), o, style = Stroke(1.dp.toPx()))
            }
        }
        drawLine(c.gold, Offset(mid, base + 4.dp.toPx()), Offset(mid, base - 18.dp.toPx()), 1.6.dp.toPx(), StrokeCap.Round)
    }
}
