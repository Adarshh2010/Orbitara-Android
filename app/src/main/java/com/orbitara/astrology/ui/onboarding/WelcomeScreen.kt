package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.LocalMoon
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.PlanetaryTransitEngine
import com.orbitara.astrology.theme.CinzelFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.ThemePreferences
import com.orbitara.astrology.ui.components.CelestialThemeSwitch
import com.orbitara.astrology.ui.components.SwipeToUnlockSlider
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.natal.NatalChartWheel
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt

/** One beat of the brand story: a line, and the plain fact under it. */
private data class StoryBeat(val line: String, val fact: String)

private val STORY = listOf(
    StoryBeat(
        "This is the sky right now.",
        "Every planet here is where it is tonight, worked out on your phone. Every star is a real one, from the Yale Bright Star Catalogue.",
    ),
    StoryBeat(
        "Yours happened once.",
        "The sky at the minute you were born never repeats. Orbitara draws it from your birth details.",
    ),
    StoryBeat(
        "Then we read it for you.",
        "Your chart, your day and your questions, answered in plain words.",
    ),
)

/**
 * The first screen.
 *
 * A star-chart plate rather than an ad: gold corner brackets frame the page like an engraved
 * atlas sheet, the live sky of this minute draws itself in the middle, and a three-beat story
 * says what Orbitara does in the reader's terms. Under the masthead, the promise in one line:
 * "Astrology that shows its work." The live date and the Moon's real phase sit
 * in the plate's margins, so the first thing on screen is already true and already theirs.
 */
@Composable
fun WelcomeScreen(
    onNext: () -> Unit,
    onLoginClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark
    val c = rememberTodayColors()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    val scrollWelcome = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.2f ||
        androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 700

    // ── The live sky, computed once on open ──
    val jd = remember { PlanetaryTransitEngine.julianDay() }
    val skyNow = remember(jd) {
        runCatching {
            NatalChartData(
                planets = PlanetaryTransitEngine.tropicalLongitudes(jd).map { (name, lon) ->
                    PlanetPosition(
                        name = name,
                        longitude = lon,
                        isRetrograde = PlanetaryTransitEngine.tropicalSpeed(name, jd) < 0,
                    )
                }
            )
        }.getOrNull()
    }
    val moonLine = remember(jd) {
        runCatching {
            val elong = LocalMoon.elongationDeg(jd)
            val lit = ((1 - cos(Math.toRadians(elong))) / 2 * 100).roundToInt()
            "${LocalMoon.phaseNameFor(elong)} · $lit% lit"
        }.getOrNull()
    }
    val dateLine = remember {
        LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm", Locale.getDefault())).uppercase()
    }

    // ── Entrance and story timing ──
    val enter = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { if (!reduceMotion) enter.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    var beat by remember { mutableIntStateOf(0) }
    val beatProgress = remember { Animatable(0f) }
    LaunchedEffect(beat, reduceMotion) {
        beatProgress.snapTo(0f)
        if (reduceMotion) return@LaunchedEffect
        delay(400)
        beatProgress.animateTo(1f, tween(4200, easing = LinearEasing))
        beat = (beat + 1) % STORY.size
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
    ) {
        // The tilting star field is onboarding's alone; it starts here, on the night page.
        if (isDark) com.orbitara.astrology.ui.components.sky.GyroStarfield()
        EngravedSky(plate = SkyPlate.ORION, placement = SkyPlacement.HeaderEnd, intensity = 0.35f)

        // ── The plate: four gold corner brackets ──
        val gold = c.gold
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(12.dp)
                .graphicsLayer { alpha = enter.value }
        ) {
            val arm = 26.dp.toPx() * enter.value
            val w = 1.dp.toPx()
            val col = gold.copy(alpha = 0.7f)
            fun bracket(x: Float, y: Float, dx: Float, dy: Float) {
                drawLine(col, Offset(x, y), Offset(x + dx * arm, y), w)
                drawLine(col, Offset(x, y), Offset(x, y + dy * arm), w)
                drawCircle(col, radius = 1.6.dp.toPx(), center = Offset(x + dx * 5.dp.toPx(), y + dy * 5.dp.toPx()))
            }
            bracket(0f, 0f, 1f, 1f)
            bracket(size.width, 0f, -1f, 1f)
            bracket(0f, size.height, 1f, -1f)
            bracket(size.width, size.height, -1f, -1f)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .then(if (scrollWelcome) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(horizontal = 28.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // ── Masthead: wordmark left, day and night right ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "ORBITARA",
                    style = TextStyle(fontFamily = CinzelFamily, fontSize = 15.sp, letterSpacing = 4.sp),
                    color = c.ink,
                    modifier = Modifier.semantics { contentDescription = "Orbitara" },
                )
                Spacer(modifier = Modifier.weight(1f))
                CelestialThemeSwitch(
                    isDark = isDark,
                    onToggle = { newIsDark -> ThemePreferences.toggleFromUser(context, newIsDark) },
                    showLabel = false,
                    showReflection = false,
                    width = 54.dp,
                    height = 28.dp,
                )
            }

            // ── Margin notes: the live date and the Moon ──
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = enter.value },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarginNote(label = "The sky at", value = dateLine, alignEnd = false)
                Spacer(modifier = Modifier.weight(1f))
                if (moonLine != null) MarginNote(label = "Moon", value = moonLine.uppercase(), alignEnd = true)
            }

            // ── The promise, in one line ──
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Astrology that shows its work.",
                style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 27.sp),
                color = c.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = enter.value },
            )

            // ── The live wheel ──
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                val side = minOf(maxWidth, maxHeight, 340.dp)
                if (skyNow != null) {
                    NatalChartWheel(
                        chart = skyNow,
                        modifier = Modifier
                            .width(side)
                            .graphicsLayer {
                                scaleX = 0.94f + 0.06f * enter.value
                                scaleY = 0.94f + 0.06f * enter.value
                            },
                    )
                }
            }

            // ── The story ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { beat = (beat + 1) % STORY.size },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    STORY.indices.forEach { i ->
                        val fill = when {
                            i < beat -> 1f
                            i == beat -> if (reduceMotion) 1f else beatProgress.value
                            else -> 0f
                        }
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(c.hairline)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fill)
                                    .height(2.dp)
                                    .background(c.gold)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                AnimatedContent(
                    targetState = beat,
                    transitionSpec = {
                        (fadeIn(tween(420)) + slideInVertically(tween(420)) { it / 6 }) togetherWith
                            (fadeOut(tween(260)) + slideOutVertically(tween(260)) { -it / 8 })
                    },
                    label = "story",
                ) { i ->
                    Column(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 118.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = STORY[i].line,
                            style = TextStyle(
                                fontFamily = OrbitaraSerifFamily,
                                fontSize = 30.sp,
                                lineHeight = 36.sp,
                                letterSpacing = (-0.3).sp,
                            ),
                            color = c.ink,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = STORY[i].fact,
                            style = TextStyle(fontFamily = com.orbitara.astrology.theme.OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 22.sp),
                            color = c.inkSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // ── Begin ──
            SwipeToUnlockSlider(
                text = "Slide to begin",
                onUnlock = onNext,
                modifier = Modifier.fillMaxWidth().widthIn(max = 460.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "About a minute · your birth date, time and place",
                style = TextStyle(fontFamily = com.orbitara.astrology.theme.OrbitaraSansFamily, fontSize = 12.sp, letterSpacing = 0.2.sp),
                color = c.inkMuted,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = onLoginClick) {
                Text(
                    text = "I already have an account",
                    style = TextStyle(fontFamily = com.orbitara.astrology.theme.OrbitaraSansFamily, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    color = c.inkSecondary,
                )
            }
        }
    }
}

@Composable
private fun MarginNote(label: String, value: String, alignEnd: Boolean) {
    val c = rememberTodayColors()
    Column(horizontalAlignment = if (alignEnd) Alignment.End else Alignment.Start) {
        Text(
            text = label.uppercase(),
            style = TextStyle(fontFamily = com.orbitara.astrology.theme.OrbitaraSansFamily, fontSize = 12.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Medium),
            color = c.gold,
        )
        Text(
            text = value,
            style = TextStyle(fontFamily = com.orbitara.astrology.theme.OrbitaraSansFamily, fontSize = 12.sp, letterSpacing = 0.8.sp),
            color = c.inkSecondary,
        )
    }
}
