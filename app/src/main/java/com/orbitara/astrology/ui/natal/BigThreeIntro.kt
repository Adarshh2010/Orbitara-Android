package com.orbitara.astrology.ui.natal

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.data.SignReadings
import com.orbitara.astrology.theme.OrbitaraNoteFamily
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.theme.serifHero
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.launch

/**
 * The reader's Sun, Moon and Rising, one page each, before the wheel.
 *
 * A wheel of glyphs means nothing to most people the first time; three pages in plain words
 * ("how people meet you") do. Each page carries its sign's own engraving and three moments
 * from ordinary life. Shown once on the first visit to the birth chart, and again whenever the
 * reader taps their big three.
 */
@Composable
fun BigThreeIntro(
    sun: String?,
    moon: String?,
    rising: String?,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    startAt: SignReadings.Point = SignReadings.Point.SUN,
    doneLabel: String = "See your whole chart",
    onWallpaper: (() -> Unit)? = null,
    /** On the last page, a quiet way into the longer read about the same three signs. */
    onReadMore: (() -> Unit)? = null,
    /** Their Moon on the night they were born, shown on the Moon page. */
    birthMoon: com.orbitara.astrology.data.BirthMoon? = null,
    birthStar: com.orbitara.astrology.data.BirthStars.Star? = null,
) {
    val pages = remember(sun, moon, rising) {
        listOf(SignReadings.Point.SUN to sun, SignReadings.Point.MOON to moon, SignReadings.Point.RISING to rising)
            .mapNotNull { (point, sign) ->
                val reading = SignReadings.of(point, sign) ?: return@mapNotNull null
                Triple(point, sign!!.trim().lowercase().replaceFirstChar { it.uppercase() }, reading)
            }
    }
    if (pages.isEmpty()) {
        androidx.compose.runtime.LaunchedEffect(Unit) { onDone() }
        return
    }
    val c = rememberTodayColors()
    val haptic = rememberHapticFeedback()
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val first = pages.indexOfFirst { it.first == startAt }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = first) { pages.size }

    Box(
        modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)
            // Drawn over the birth chart: a tap on empty paper must not reach the screen below.
            .pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false) } },
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TodayEyebrow("Your big three", Modifier.weight(1f))
                Box(
                    Modifier.heightIn(min = 48.dp).pressable(onClick = onDone).padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center,
                ) { androidx.compose.material3.Icon(com.orbitara.astrology.ui.components.OrbitaraIcons.Close, contentDescription = "Close", tint = c.ink, modifier = Modifier.size(20.dp)) }
            }
            HorizontalPager(state = pager, modifier = Modifier.weight(1f), beyondViewportPageCount = 1) { index ->
                val (point, sign, reading) = pages[index]
                BigThreePage(point, sign, reading, birthMoon.takeIf { point == SignReadings.Point.MOON }, birthStar.takeIf { point == SignReadings.Point.MOON })
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp)) {
                val last = pager.currentPage >= pages.lastIndex
                val next = pages.getOrNull(pager.currentPage + 1)?.first
                TodayPrimaryPill(
                    text = if (last || next == null) doneLabel else "Your ${next.label}",
                    onClick = {
                        haptic.play(HapticFeedbackType.Light)
                        if (last) {
                            // Read all three to the end: the moment the chart felt like theirs.
                            com.orbitara.astrology.utils.ReviewPrompter.requestReview(context, "big_three_finished")
                            onDone()
                        }
                        else scope.launch {
                            pager.animateScrollToPage(pager.currentPage + 1, animationSpec = tween(420, easing = FastOutSlowInEasing))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (last && onWallpaper != null) {
                    Spacer(Modifier.height(10.dp))
                    TodaySecondaryPill("Make it my wallpaper", onClick = onWallpaper, modifier = Modifier.fillMaxWidth())
                }
                if (last && onReadMore != null) {
                    Text(
                        "Read more about you",
                        style = TodayCaption.copy(fontSize = 15.sp),
                        color = c.gold,
                        modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = 48.dp)
                            .pressable(onClick = onReadMore).padding(horizontal = 16.dp, vertical = 14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BigThreePage(
    point: SignReadings.Point,
    sign: String,
    reading: SignReadings.Reading,
    birthMoon: com.orbitara.astrology.data.BirthMoon?,
    birthStar: com.orbitara.astrology.data.BirthStars.Star?,
) {
    val c = rememberTodayColors()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
    ) {
        Box(Modifier.fillMaxWidth().height(210.dp).clipToBounds()) {
            EngravedSky(plate = SkyPlate.forSign(sign), placement = SkyPlacement.Vignette, intensity = 0.95f)
        }
        Spacer(Modifier.height(8.dp))
        TodayEyebrow("${point.label} · ${point.meaning}")
        Spacer(Modifier.height(6.dp))
        Text(sign, style = androidx.compose.material3.MaterialTheme.typography.serifHero, color = c.ink)
        Spacer(Modifier.height(10.dp))
        Text(reading.line, style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 28.sp), color = c.ink)
        Spacer(Modifier.height(16.dp))
        Text(
            reading.body,
            style = TextStyle(fontFamily = OrbitaraNoteFamily, fontSize = 16.sp, lineHeight = 25.sp),
            color = c.inkSecondary,
        )
        if (birthMoon != null) BirthMoonRow(birthMoon)
        if (birthStar != null) BirthStarReading(birthStar, rule = birthMoon == null)
        Spacer(Modifier.height(26.dp))
        TodayEyebrow("In real life")
        Spacer(Modifier.height(10.dp))
        TodayHairline()
        reading.inLife.forEach { moment ->
            Text(
                moment,
                style = TodayBody.copy(fontSize = 15.sp, lineHeight = 24.sp),
                color = c.ink,
                modifier = Modifier.padding(vertical = 13.dp),
            )
            TodayHairline()
        }
        Spacer(Modifier.height(8.dp))
        com.orbitara.astrology.ui.components.ReadableLink(com.orbitara.astrology.data.readables.Readables.signId(sign))
        Spacer(Modifier.height(16.dp))
    }
}

/** The Moon of the reader's first night: its light crosses the disc once and rests on their phase. */
@Composable
private fun BirthMoonRow(moon: com.orbitara.astrology.data.BirthMoon) {
    val c = rememberTodayColors()
    val reduce = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    val onScreen = com.orbitara.astrology.utils.rememberOnScreen()
    var sharing by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    val context = androidx.compose.ui.platform.LocalContext.current
    if (sharing) {
        com.orbitara.astrology.ui.components.ShareStudio(
            title = "Your birth Moon",
            subtitle = "For your story",
            cardType = "birth_moon",
            caption = "The Moon when I was born: ${moon.phase.lowercase()}. Orbitara.",
            renderKey = moon,
            onDismiss = { sharing = false },
            render = { com.orbitara.astrology.utils.ShareCards.birthMoon(context, moon) },
        )
    }
    val angle = remember(moon) { androidx.compose.animation.core.Animatable(if (reduce) moon.angle else 0f) }
    androidx.compose.runtime.LaunchedEffect(moon, onScreen.seen) {
        if (!reduce && onScreen.seen) {
            angle.animateTo(moon.angle, tween(3200, easing = androidx.compose.animation.core.CubicBezierEasing(0.4f, 0f, 0.2f, 1f)))
        }
    }
    Spacer(Modifier.height(26.dp))
    TodayHairline()
    Row(Modifier.fillMaxWidth().then(onScreen.modifier).padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
        com.orbitara.astrology.ui.home.today.MoonFilm(elongation = { angle.value }, size = 76.dp)
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            TodayEyebrow("The Moon when you were born", color = c.inkMuted)
            Spacer(Modifier.height(6.dp))
            Text(moon.phase, style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 24.sp, lineHeight = 30.sp), color = c.ink)
            Text("${moon.percent}% lit", style = TodayCaption.copy(fontSize = 15.sp), color = c.inkSecondary)
            Text(
                "Share your Moon",
                style = TodayCaption.copy(fontSize = 15.sp),
                color = c.gold,
                modifier = Modifier.heightIn(min = 44.dp).pressable { sharing = true }.padding(top = 10.dp, bottom = 8.dp),
            )
        }
    }
    TodayHairline()
}

/** [BigThreeIntro] over any screen, full bleed, dismissed by Back or its own Close. */
@Composable
fun BigThreeDialog(
    sun: String?,
    moon: String?,
    rising: String?,
    onDismiss: () -> Unit,
    startAt: SignReadings.Point = SignReadings.Point.SUN,
    doneLabel: String = "Done",
    onDone: () -> Unit = onDismiss,
    onWallpaper: (() -> Unit)? = null,
    birthMoon: com.orbitara.astrology.data.BirthMoon? = null,
    birthStar: com.orbitara.astrology.data.BirthStars.Star? = null,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        com.orbitara.astrology.ui.components.FullBleedDialogBars()
        BigThreeIntro(
            sun = sun, moon = moon, rising = rising,
            onDone = onDone, startAt = startAt, doneLabel = doneLabel, onWallpaper = onWallpaper, birthMoon = birthMoon, birthStar = birthStar,
        )
    }
}

/** Whether the birth chart has introduced the big three yet. */
internal object BigThreeIntroSeen {
    private const val PREFS = "orbitara_natal"
    private const val KEY = "big_three_seen"

    fun get(context: android.content.Context): Boolean =
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun mark(context: android.content.Context) {
        context.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply()
    }
}
