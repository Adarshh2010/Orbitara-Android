package com.orbitara.astrology.ui.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.orbitara.astrology.ui.components.blockTouchesBelow
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.CosmicEventsRepository
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.PlanetTransitStory
import com.orbitara.astrology.data.StorySlide
import com.orbitara.astrology.data.ZodiacSign
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.SkeletonLines
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayCard
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.floor
import com.orbitara.astrology.ui.components.OrbitaraIcons

/*
 * Explore, Orbitara's own way: one screen you can take in without scrolling far.
 *
 *   Tonight      an orbit ring of where the planets really are, and the next sky event
 *   The tools    every feature as a tile, each under its own constellation from Hevelius's
 *                1690 atlas: the dragon for tarot, the lyre for sound, the phoenix for the
 *                year ahead. Nine tiles, three rows, nothing hidden.
 *   The signs    the twelve figures in one row
 *
 * One vocabulary with Home: the same cards, hairlines, ink pills and type. No gradient
 * buttons, no coloured icon squares, no red dots, no green "LIVE" badges.
 */

// ─────────────────────────────────────────────────────────────────────────────
// Page furniture
// ─────────────────────────────────────────────────────────────────────────────

/** Large serif title and one plain line under it. */
@Composable
internal fun ExploreHeader(dateLine: String, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Column(modifier.padding(horizontal = 24.dp)) {
        Text(
            text = dateLine.uppercase(),
            style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Medium),
            color = c.inkMuted,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Explore",
            style = OrbitaraHeroHeadline.copy(fontSize = 40.sp, lineHeight = 44.sp),
            color = c.ink,
        )
    }
}

/** Small tracked caps used for status words ("Now", "New", "Pro"). Ink, never a colour. */
@Composable
internal fun Mark(text: String, strong: Boolean = false) {
    val c = rememberTodayColors()
    Text(
        text = text.uppercase(),
        style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold),
        color = if (strong) c.ink else c.inkMuted,
    )
}

// ─────────────────────────────────────────────────────────────────────────────
// I. The sky now
// ─────────────────────────────────────────────────────────────────────────────

/**
 * The live sky as a table, the way an almanac prints it: symbol, body, sign and degree.
 *
 * Western (tropical) positions, so it agrees with Home and the daily horoscope. The data
 * arrives sidereal (Lahiri); [WesternSky] converts it.
 */
@Composable
internal fun SkyNowCard(
    planets: List<PlanetPosition>?,
    unavailableReason: String?,
    onRetry: () -> Unit,
    onSelect: (PlanetPosition) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    var showAll by rememberSaveable { mutableStateOf(false) }
    Column(modifier = modifier.fillMaxWidth()) {
        when {
            planets == null && unavailableReason == null -> {
                Spacer(Modifier.height(14.dp))
                SkeletonLines(lines = 5, lineHeight = 16, lastLineFraction = 0.7f)
                Spacer(Modifier.height(14.dp))
            }
            planets.isNullOrEmpty() -> {
                Spacer(Modifier.height(14.dp))
                Text(
                    text = unavailableReason ?: "The sky couldn't be worked out just now.",
                    style = TodayBody.copy(fontSize = 15.sp),
                    color = c.inkSecondary,
                )
                Spacer(Modifier.height(14.dp))
                TodaySecondaryPill(text = "Try again", onClick = onRetry)
                Spacer(Modifier.height(14.dp))
            }
            else -> {
                val ordered = remember(planets) { WesternSky.ordered(planets) }
                val main = ordered.take(7)
                val rest = ordered.drop(7)
                main.forEachIndexed { i, p ->
                    if (i > 0) TodayHairline()
                    SkyRow(p, onClick = { onSelect(p) })
                }
                AnimatedVisibility(
                    visible = showAll,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column {
                        rest.forEach { p ->
                            TodayHairline()
                            SkyRow(p, onClick = { onSelect(p) })
                        }
                    }
                }
                if (rest.isNotEmpty()) {
                    TodayHairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable(role = Role.Button, onClick = { showAll = !showAll })
                            .padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = when {
                                showAll -> "Show fewer"
                                rest.all { it.name == "Rahu" || it.name == "Ketu" } -> "Lunar nodes"
                                else -> "Outer planets and nodes"
                            },
                            style = TodayCaption.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                            color = c.inkSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            OrbitaraIcons.ChevronDown,
                            contentDescription = null,
                            tint = c.inkSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = if (showAll) 180f else 0f },
                        )
                    }
                }
                TodayHairline()
            }
        }
    }
}

@Composable
private fun SkyRow(p: PlanetPosition, onClick: () -> Unit) {
    val c = rememberTodayColors()
    val motion = com.orbitara.astrology.utils.LocalMotionPreferences.current
    val name = WesternSky.displayName(p.name)
    val sign = WesternSky.sign(p)
    val degree = WesternSky.degree(p)
    val showsRetrograde = p.isRetrograde && p.name != "Rahu" && p.name != "Ketu"
    // How far through its sign the body has travelled, from its real longitude. It settles in
    // once when the page opens, then follows the sky as the list refreshes each minute.
    val through = (WesternSky.tropical(p)?.let { ((it % 30.0) / 30.0).toFloat() } ?: 0f).coerceIn(0f, 1f)
    val shown = androidx.compose.animation.core.animateFloatAsState(
        targetValue = through,
        animationSpec = if (motion.reduceMotion) androidx.compose.animation.core.snap<Float>()
        else androidx.compose.animation.core.tween<Float>(1100, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "sky_row_through",
    )
    var settled by remember { mutableStateOf(motion.reduceMotion) }
    androidx.compose.runtime.LaunchedEffect(Unit) { settled = true }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$name in $sign, $degree degrees" + if (showsRetrograde) ", retrograde" else "" }
            .padding(top = 13.dp, bottom = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // The body itself, still and small; the nodes are points in the sky, so they keep a sign.
            val id = p.name.lowercase()
            androidx.compose.foundation.layout.Box(Modifier.size(30.dp), contentAlignment = Alignment.Center) {
                when {
                    id == "moon" -> {
                        val angle = remember { com.orbitara.astrology.data.LocalMoon.elongationDeg().toFloat() }
                        com.orbitara.astrology.ui.home.today.MoonFilm(elongation = { angle }, size = 26.dp)
                    }
                    com.orbitara.astrology.ui.components.PlanetMaps.has(id) ->
                        com.orbitara.astrology.ui.components.PlanetGlobe(id, if (id == "saturn") 38.dp else 26.dp, turnMillis = null)
                    else -> Text(
                        text = WesternSky.symbol(p.name),
                        style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 21.sp),
                        color = c.ink,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = name,
                style = TodayBody.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
                color = c.ink,
                modifier = Modifier.weight(1f),
            )
            if (showsRetrograde) {
                Mark("Rx")
                Spacer(Modifier.width(12.dp))
            }
            Text(
                text = "$sign  $degree°",
                style = TodayBody.copy(fontSize = 15.sp, fontFeatureSettings = "tnum"),
                color = c.inkSecondary,
            )
        }
        Spacer(Modifier.height(9.dp))
        // An almanac scale of the sign, 0° to 30°: a hairline, ticks every 10°, and a gold
        // mark at the body's own degree.
        androidx.compose.foundation.Canvas(
            Modifier
                .padding(start = 40.dp)
                .fillMaxWidth()
                .height(6.dp),
        ) {
            val y = size.height / 2f
            val hair = 0.8.dp.toPx()
            drawLine(c.hairline, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), hair)
            for (t in 0..3) {
                val x = size.width * t / 3f
                drawLine(c.hairline, androidx.compose.ui.geometry.Offset(x, y - 2.5.dp.toPx()), androidx.compose.ui.geometry.Offset(x, y + 2.5.dp.toPx()), hair)
            }
            val f = if (settled) shown.value else 0f
            val x = size.width * f
            drawLine(c.gold.copy(alpha = 0.55f), androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(x, y), 1.2.dp.toPx())
            drawCircle(c.gold, radius = 2.6.dp.toPx(), center = androidx.compose.ui.geometry.Offset(x, y))
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// A full-screen host for tools that used to sit inline (palm scan, compatibility)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
internal fun ExploreToolPage(
    title: String,
    onClose: () -> Unit,
    content: @Composable () -> Unit,
) {
    val c = rememberTodayColors()
    Box(
        Modifier
            .fillMaxSize()
            .background(com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas)
            // The page sits over Explore. Without this, a tap on blank space here reached the
            // Explore tile underneath it and opened a second feature behind this one.
            .blockTouchesBelow(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Box(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 30.sp, lineHeight = 36.sp), color = c.ink, modifier = Modifier.weight(1f))
                androidx.compose.material3.IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(OrbitaraIcons.Close, contentDescription = "Close", tint = c.ink, modifier = Modifier.size(22.dp))
                }
            }
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) { content() }
            Spacer(Modifier.height(com.orbitara.astrology.ui.main.mainDockClearance()))
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Western positions and plain-English stories
// ─────────────────────────────────────────────────────────────────────────────

/**
 * The live sky arrives in the sidereal zodiac (Lahiri). Orbitara reads in the Western
 * (tropical) zodiac everywhere else, so every position shown here is converted: tropical
 * longitude = sidereal longitude + ayanamsa. Same formula as the backend's lahiriAyanamsa.
 */
internal object WesternSky {
    private val SIGNS = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )
    private val ORDER = listOf("sun", "moon", "mercury", "venus", "mars", "jupiter", "saturn", "uranus", "neptune", "pluto", "rahu", "ketu")

    private fun ayanamsa(): Double {
        val years = (System.currentTimeMillis() / 1000.0 - 946_728_000.0) / 31_557_600.0
        return 23.85306 + 0.0139552 * years
    }

    fun tropical(p: PlanetPosition): Double? {
        if (p.longitude == 0.0 && p.rasiName.isBlank()) return null
        if (p.longitude == 0.0) {
            // No longitude, only a sign name: fall back to the start of that sidereal sign.
            val idx = SIGNS.indexOfFirst { it.equals(p.rasiName, ignoreCase = true) }
            if (idx < 0) return null
            return ((idx * 30.0 + ayanamsa()) % 360.0 + 360.0) % 360.0
        }
        return ((p.longitude + ayanamsa()) % 360.0 + 360.0) % 360.0
    }

    fun sign(p: PlanetPosition): String = tropical(p)?.let { SIGNS[floor(it / 30.0).toInt().coerceIn(0, 11)] } ?: p.rasiName

    fun degree(p: PlanetPosition): Int = tropical(p)?.let { floor(it % 30.0).toInt() } ?: 0

    fun displayName(name: String): String = when (name.lowercase()) {
        "rahu" -> "North Node"
        "ketu" -> "South Node"
        else -> name.replaceFirstChar { it.uppercase() }
    }

    /** Text presentation selector, so these never render as emoji. */
    fun symbol(name: String): String = when (name.lowercase()) {
        "sun" -> "☉"
        "moon" -> "☽"
        "mercury" -> "☿"
        "venus" -> "♀︎"
        "mars" -> "♂︎"
        "jupiter" -> "♃"
        "saturn" -> "♄"
        "uranus" -> "♅"
        "neptune" -> "♆"
        "pluto" -> "♇"
        "rahu" -> "☊"
        "ketu" -> "☋"
        else -> "·"
    }

    fun ordered(planets: List<PlanetPosition>): List<PlanetPosition> =
        planets
            .filter { it.name.lowercase() in ORDER }
            .sortedBy { ORDER.indexOf(it.name.lowercase()) }

    private val MEANS = mapOf(
        "sun" to "your drive and what you put first",
        "moon" to "your mood and what you need to feel safe",
        "mercury" to "talking, plans, messages and short trips",
        "venus" to "love, friendship, money and what you enjoy",
        "mars" to "drive, courage and your temper",
        "jupiter" to "growth, luck and big-picture hopes",
        "saturn" to "work, limits and the lessons that take time",
        "uranus" to "sudden change and the need for freedom",
        "neptune" to "dreams, intuition and the things that feel unclear",
        "pluto" to "deep change and what you are ready to let go",
        "rahu" to "where life is pulling you next",
        "ketu" to "old habits you are ready to leave behind",
    )

    private val TONE = mapOf(
        "Aries" to "courage and quick starts",
        "Taurus" to "patience, comfort and steady effort",
        "Gemini" to "curiosity, talk and variety",
        "Cancer" to "care, home and feelings",
        "Leo" to "confidence, play and being seen",
        "Virgo" to "detail, routine and being useful",
        "Libra" to "fairness, balance and other people",
        "Scorpio" to "depth, focus and honesty about feelings",
        "Sagittarius" to "adventure, learning and plain speaking",
        "Capricorn" to "discipline, ambition and long-term plans",
        "Aquarius" to "independence, friends and new ideas",
        "Pisces" to "imagination, kindness and rest",
    )

    /** One story per body, in plain English, for the planet sheet. */
    fun stories(planets: List<PlanetPosition>): List<PlanetTransitStory> =
        ordered(planets).map { p ->
            val key = p.name.lowercase()
            val name = displayName(p.name)
            val sign = sign(p)
            val body = buildString {
                append("$name is associated with ${MEANS[key] ?: "one part of your life"}. ")
                append("In $sign, it leans toward ${TONE[sign] ?: "the qualities of that sign"}.")
                if (p.isRetrograde && key != "rahu" && key != "ketu") {
                    append(" It is retrograde, which traditionally means a time to review and finish things rather than start new ones.")
                }
            }
            PlanetTransitStory(
                id = key,
                name = name,
                symbol = symbol(p.name),
                placement = "$name in $sign",
                isPremium = false,
                backgroundImageRes = imageFor(key),
                slides = listOf(StorySlide(title = "$name in $sign", description = body)),
            )
        }

    private fun imageFor(key: String): Int = when (key) {
        "sun" -> R.drawable.planet_sun
        "moon" -> R.drawable.planet_moon
        "mars" -> R.drawable.planet_mars
        "mercury" -> R.drawable.planet_mercury
        "jupiter" -> R.drawable.planet_jupiter
        "venus" -> R.drawable.planet_venus
        "saturn" -> R.drawable.planet_saturn
        "rahu" -> R.drawable.transit_rahu
        "ketu" -> R.drawable.transit_ketu
        "uranus" -> R.drawable.planet_uranus
        "neptune" -> R.drawable.planet_neptune
        "pluto" -> R.drawable.planet_pluto
        else -> R.drawable.planet_sun
    }
}
