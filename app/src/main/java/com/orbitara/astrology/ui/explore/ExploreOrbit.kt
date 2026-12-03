package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.layout.offset
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.CosmicEventsRepository
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.ZodiacSign
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.SkeletonLines
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayCard
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.LocalMotionPreferences
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// Tonight: the orbit ring
// ─────────────────────────────────────────────────────────────────────────────

/**
 * The first thing on Explore, printed straight onto the page between two rules: the orbit
 * ring of where the planets are right now, the three placements that matter most in words,
 * and the next sky event on one line. No card around it; the rules are enough.
 */
@Composable
internal fun TonightCard(
    planets: List<PlanetPosition>?,
    unavailableReason: String?,
    nextEvent: CosmicEventsRepository.CelestialEvent?,
    eventCount: Int,
    onOpenSky: () -> Unit,
    onOpenEvents: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    mercury: MercuryStatus? = null,
    live: LiveSky? = null,
    userSign: String? = null,
    onOpenMercury: (() -> Unit)? = null,
) {
    val c = rememberTodayColors()
    Column(modifier.padding(horizontal = 20.dp)) {
        TodayHairline()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(scaleTo = 0.99f, role = Role.Button, onClick = { if (planets.isNullOrEmpty()) onRetry() else onOpenSky() })
                .padding(vertical = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OrbitRing(
                planets = planets.orEmpty(),
                ascendant = live?.ascendant,
                upNow = live?.upNow.orEmpty(),
                modifier = Modifier.size(148.dp),
            )
            Spacer(Modifier.width(22.dp))
            Column(Modifier.weight(1f)) {
                Mark(live?.let { momentLabel(it.now) } ?: "Tonight")
                Spacer(Modifier.height(8.dp))
                when {
                    planets == null && unavailableReason == null -> SkeletonLines(lines = 3, lineHeight = 16, lastLineFraction = 0.6f)
                    planets.isNullOrEmpty() -> {
                        Text(
                            text = unavailableReason ?: "The sky couldn't be worked out just now.",
                            style = TodayBody.copy(fontSize = 15.sp, lineHeight = 21.sp),
                            color = c.inkSecondary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("Try again", style = TodayCaption, color = c.inkMuted)
                    }
                    else -> {
                        val ordered = remember(planets) { WesternSky.ordered(planets) }
                        ordered.take(2).forEach { p ->
                            Text(
                                text = WesternSky.displayName(p.name) + " in " + WesternSky.sign(p),
                                style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 18.sp, lineHeight = 26.sp),
                                color = c.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        live?.let { sample ->
                            sample.moon?.let { m ->
                                Text(moonLine(m, sample.now.toLocalTime()), style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 17.sp), color = c.inkSecondary)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("All planets", style = TodayCaption.copy(fontSize = 13.sp), color = c.inkSecondary)
                    }
                }
            }
        }
        if (mercury != null) {
            TodayHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(scaleTo = 0.99f, role = Role.Button, onClick = onOpenMercury ?: onOpenSky)
                    .padding(vertical = 15.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "\u263F",
                    style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 22.sp),
                    color = c.ink,
                    modifier = Modifier.width(58.dp).padding(top = 2.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = mercuryLine(mercury),
                        style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 22.sp),
                        color = c.ink,
                    )
                }
            }
        }
        // For you: where today's Moon falls in the reader's own chart. Changes every two or
        // three days as the Moon moves, so the page has something new to say.
        val moonSignNow = live?.moon?.moonSignWestern?.takeIf { it.isNotBlank() }
            ?: planets?.firstOrNull { it.name.equals("Moon", ignoreCase = true) }?.let { WesternSky.sign(it) }
        // With the minute it ends, so the line reads as something running, not a fixed fact.
        val moonStay = remember(moonSignNow) {
            com.orbitara.astrology.data.SkyToday.moon()?.takeIf { it.sign == moonSignNow }
        }
        val forYou = moonSignNow?.let { forYouLine("Moon", it, userSign) }?.let { line ->
            moonStay?.let { stay ->
                "$line ${com.orbitara.astrology.data.SkyToday.untilPhrase(stay.leaves).replaceFirstChar(Char::uppercase)}."
            } ?: line
        }
        if (forYou != null) {
            TodayHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(scaleTo = 0.99f, role = Role.Button, onClick = onOpenSky)
                    .padding(vertical = 15.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "FOR YOU",
                    style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                    modifier = Modifier.width(58.dp).padding(top = 4.dp),
                )
                Text(
                    text = forYou,
                    style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 23.sp),
                    color = c.ink,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (nextEvent != null) {
            TodayHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(scaleTo = 0.99f, role = Role.Button, onClick = onOpenEvents)
                    .semantics { contentDescription = "Next in the sky: ${nextEvent.title}. $eventCount events coming up." }
                    .padding(vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = shortDate(nextEvent.date).uppercase(),
                    style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Medium),
                    color = c.inkMuted,
                    modifier = Modifier.width(58.dp),
                )
                Text(
                    text = nextEvent.title,
                    style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 16.sp, lineHeight = 22.sp),
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = (live?.let { liveWhen(nextEvent, it.clock) } ?: eventWhen(nextEvent).replaceFirstChar { it.lowercase() }),
                    style = TodayCaption.copy(fontSize = 12.sp),
                    color = c.inkMuted,
                )
            }
        }
        TodayHairline()
    }
}

/**
 * The zodiac as a ring, turned to this reader's horizon at this minute.
 *
 * Like a birth chart for right now: the sign rising in the east sits at nine o'clock and the
 * horizon runs straight across. The ring turns a quarter of a degree a minute, one full turn
 * a day, so opening Explore at breakfast and again at night shows a different sky. Planets
 * above the horizon are drawn solid; those below it, faint. Before the location is known the
 * ring is drawn with Aries at nine o'clock and every planet solid.
 */
@Composable
internal fun OrbitRing(
    planets: List<PlanetPosition>,
    modifier: Modifier = Modifier,
    ascendant: Double? = null,
    upNow: Set<String> = emptySet(),
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val measurer = rememberTextMeasurer()
    val settle = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(planets.isNotEmpty()) {
        if (planets.isNotEmpty() && settle.value < 1f) {
            settle.animateTo(1f, tween(1400, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
        }
    }
    // Continuous rotation: each new minute moves the ring by the shortest way round, so the
    // daily wrap from 359° to 0° never spins it backwards.
    val turn = remember { Animatable(ascendant?.toFloat() ?: 0f) }
    LaunchedEffect(ascendant) {
        val target = ascendant?.toFloat() ?: 0f
        val delta = ((target - turn.value) % 360f + 540f) % 360f - 180f
        if (motion.reduceMotion) turn.snapTo(turn.value + delta)
        else turn.animateTo(turn.value + delta, tween(if (abs(delta) > 20f) 1200 else 900, easing = CubicBezierEasing(0.33f, 0f, 0.2f, 1f)))
    }
    val bodies = remember(planets) {
        WesternSky.ordered(planets).filter { it.name.lowercase() in CLASSICAL_SKY_BODIES }
            .mapNotNull { p -> WesternSky.tropical(p)?.let { p to it } }
    }
    val knowHorizon = ascendant != null
    val glyphStyle = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 11.sp, color = c.ink)
    // The bodies that crowd the same degrees step inward, one behind the other.
    val crowds = remember(bodies) {
        val placed = mutableListOf<Double>()
        bodies.map { (_, lon) -> placed.count { abs(((it - lon + 540) % 360) - 180) < 13 }.also { placed += lon } }
    }
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.semantics { contentDescription = "Where the planets are right now" },
        contentAlignment = Alignment.Center,
    ) {
    val ringPx = with(androidx.compose.ui.platform.LocalDensity.current) { maxWidth.toPx() / 2f }
    Canvas(Modifier.fillMaxSize()) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val hair = 0.8.dp.toPx()
        val asc = if (knowHorizon) turn.value.toDouble() else 0.0
        fun at(lon: Double) = angleFor(lon - asc)
        drawCircle(c.ink.copy(alpha = 0.55f), r - hair, center, style = Stroke(hair))
        drawCircle(c.ink.copy(alpha = 0.22f), r * 0.62f, center, style = Stroke(hair))
        for (i in 0 until 12) {
            val a = at(i * 30.0)
            drawLine(
                c.ink.copy(alpha = 0.22f),
                center + Offset(cos(a) * r * 0.62f, -sin(a) * r * 0.62f),
                center + Offset(cos(a) * (r - hair), -sin(a) * (r - hair)),
                hair,
            )
        }
        if (knowHorizon) {
            // The horizon: a rule straight across, a little past the ring on both sides.
            drawLine(c.ink.copy(alpha = 0.45f), Offset(center.x - r - 4.dp.toPx(), center.y), Offset(center.x + r + 4.dp.toPx(), center.y), hair)
        }
        bodies.forEachIndexed { n, (p, lon) ->
            val key = p.name.lowercase()
            val lit = !knowHorizon || key in upNow
            val alpha = if (lit) 1f else 0.38f
            val a = at(asc + (lon - asc) * settle.value)
            val onRing = center + Offset(cos(a) * (r - hair), -sin(a) * (r - hair))
            drawCircle(c.ink, 1.6.dp.toPx(), onRing, alpha = alpha)
            if (!com.orbitara.astrology.ui.components.hasSkyBody(key)) {
                val gr = r * (0.80f - 0.25f * crowds[n]).coerceAtLeast(0.30f)
                val g = center + Offset(cos(a) * gr, -sin(a) * gr)
                val layout = measurer.measure(WesternSky.symbol(p.name), glyphStyle)
                drawText(layout, topLeft = g - Offset(layout.size.width / 2f, layout.size.height / 2f), alpha = settle.value * alpha)
            }
        }
        drawCircle(c.ink.copy(alpha = 0.55f), 2.2.dp.toPx(), center, style = Stroke(hair))
    }
    // The planets themselves, at their true places: they sweep in from the horizon once, then
    // keep the sky's own pace. Below the horizon they are dim, as they are in the real sky.
    bodies.forEachIndexed { n, (p, lon) ->
        val key = p.name.lowercase()
        if (com.orbitara.astrology.ui.components.hasSkyBody(key)) androidx.compose.runtime.key(key) {
            val lit = !knowHorizon || key in upNow
            androidx.compose.foundation.layout.Box(
                Modifier
                    .offset {
                        val asc = if (knowHorizon) turn.value.toDouble() else 0.0
                        val a = angleFor(asc + (lon - asc) * settle.value - asc)
                        val gr = ringPx * (0.80f - 0.25f * crowds[n]).coerceAtLeast(0.30f)
                        androidx.compose.ui.unit.IntOffset((cos(a) * gr).toInt(), (-sin(a) * gr).toInt())
                    }
                    .graphicsLayer { alpha = settle.value * if (lit) 1f else 0.4f },
            ) {
                com.orbitara.astrology.ui.components.SkyThumb(key, if (key == "sun" || key == "moon") 18.dp else 15.dp, still = true)
            }
        }
    }
    }
}

/** 0° Aries at nine o'clock, counter-clockwise, as a birth chart is drawn. */
private fun angleFor(longitude: Double): Float = (PI + longitude * PI / 180.0).toFloat()

@Composable
private fun DateBlock(date: LocalDate) {
    // Open type, no box: the month in small caps over the day, like the date on Explore's own
    // "next in the sky" line. A bordered tile per row made the list read as a calendar widget.
    val c = rememberTodayColors()
    val month = remember { DateTimeFormatter.ofPattern("MMM", Locale.getDefault()) }
    Column(modifier = Modifier.width(46.dp)) {
        Text(date.format(month).uppercase(), style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Medium), color = c.inkMuted)
        Text(date.dayOfMonth.toString(), style = OrbitaraHeroHeadline.copy(fontSize = 24.sp, lineHeight = 28.sp, fontFeatureSettings = "lnum"), color = c.ink)
    }
}

internal fun eventWhen(
    event: CosmicEventsRepository.CelestialEvent,
    today: LocalDate = LocalDate.now(),
    zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
): String {
    val start = event.dateIn(zone)
    if (today in start..(event.endDateIn(zone) ?: start)) {
        return if (event.type == CosmicEventsRepository.EventType.RETROGRADE) "In progress" else "Today"
    }
    val days = ChronoUnit.DAYS.between(today, start)
    return when {
        days == 1L -> "Tomorrow"
        days in 2..13 -> "In $days days"
        days in 14..60 -> "In ${days / 7} weeks"
        else -> event.displayDate
    }
}

/** Every upcoming event, for the sheet behind the Tonight card. */
@Composable
internal fun EventsList(
    events: List<CosmicEventsRepository.CelestialEvent>,
    isUnread: (CosmicEventsRepository.CelestialEvent) -> Boolean,
    onOpen: (CosmicEventsRepository.CelestialEvent) -> Unit,
) {
    val c = rememberTodayColors()
    Column {
        events.forEachIndexed { i, e ->
            if (i > 0) TodayHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(role = Role.Button, onClick = { onOpen(e) })
                    .padding(vertical = 14.dp),
                verticalAlignment = Alignment.Top,
            ) {
                DateBlock(e.date)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.title, style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 27.sp), color = c.ink)
                    Spacer(Modifier.height(2.dp))
                    if (e.subtitle.isNotBlank()) {
                        Text(e.subtitle, style = TodayCaption.copy(fontSize = 13.sp), color = c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(eventWhen(e), style = TodayCaption.copy(fontSize = 12.sp), color = if (e.isActive) c.ink else c.inkMuted)
                }
                if (isUnread(e) && (e.isActive || e.isImminent)) {
                    Spacer(Modifier.width(8.dp))
                    Mark("New", strong = true)
                }
                // The body the event is about, still: a list of turning globes would be noise.
                bodyOf(e, e.title.substringBefore(" retrograde", "").ifBlank { null })?.let { body ->
                    Spacer(Modifier.width(12.dp))
                    com.orbitara.astrology.ui.components.SkyThumb(body, 34.dp, Modifier.padding(top = 4.dp), moonAngle = 180f, still = true)
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// The tools: nine constellation tiles
// ─────────────────────────────────────────────────────────────────────────────

internal data class ExploreFeature(
    val title: String,
    val hint: String,
    @DrawableRes val night: Int,
    @DrawableRes val day: Int,
    val isPro: Boolean = false,
    /** Something waiting here: a small gold dot until the reader opens it. */
    val isNew: Boolean = false,
    val onClick: () -> Unit,
)

/** The constellation that stands for each tool. One figure per feature, never repeated. */
internal object FeaturePlates {
    val tarot = R.drawable.engraving_draco to R.drawable.engraving_draco_ink
    val birthChart = R.drawable.engraving_cassiopeia to R.drawable.engraving_cassiopeia_ink
    val compatibility = R.drawable.engraving_hounds to R.drawable.engraving_hounds_ink
    val palm = R.drawable.engraving_hercules to R.drawable.engraving_hercules_ink
    val numerology = R.drawable.engraving_unicorn to R.drawable.engraving_unicorn_ink
    val yearAhead = R.drawable.engraving_phoenix to R.drawable.engraving_phoenix_ink
    val intimacy = R.drawable.engraving_dove to R.drawable.engraving_dove_ink
    /** The Swan: the bird that keeps one mate. */
    val yourPerson = R.drawable.engraving_cygnus to R.drawable.engraving_cygnus_ink
    val orba = R.drawable.engraving_dolphin to R.drawable.engraving_dolphin_ink
    val sound = R.drawable.engraving_lyra to R.drawable.engraving_lyra_ink
    val journal = R.drawable.engraving_pegasus to R.drawable.engraving_pegasus_ink
    val library = R.drawable.engraving_argo to R.drawable.engraving_argo_ink
}

/** One Explore group: a name and its features. The name stands alone; features carry the lines. */
internal data class ExploreGroup(
    val title: String,
    val features: List<ExploreFeature>,
    /** Wellness moves at a slower, breathing tempo than the astrology groups. */
    val wellness: Boolean = false,
)

@Composable
internal fun ExploreGroupSection(group: ExploreGroup) {
    val c = rememberTodayColors()
    Column {
        Text(
            text = group.title,
            style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = c.ink,
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Spacer(Modifier.height(16.dp))
        FeatureGrid(group.features, breathe = group.wellness)
    }
}

/** Three columns. Every feature in one place, each with its figure and name. */
@Composable
internal fun FeatureGrid(features: List<ExploreFeature>, modifier: Modifier = Modifier, breathe: Boolean = false) {
    val motion = LocalMotionPreferences.current
    // Once per app session the figures arrive one after another, reading order.
    val play = remember { !motion.reduceMotion && !ExploreEntrance.played }
    LaunchedEffect(Unit) { ExploreEntrance.played = true }
    // Every tile is a third of the row; a short row starts at the left, under its title.
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.padding(horizontal = 20.dp)) {
        val tile = (maxWidth - 28.dp) / 3
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(26.dp)) {
            features.chunked(3).forEachIndexed { rowIndex, row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    row.forEachIndexed { col, f -> FeatureTile(f, Modifier.width(tile), order = if (play) rowIndex * 3 + col else -1, breathe = breathe) }
                }
            }
        }
    }
}

@Composable
private fun FeatureTile(f: ExploreFeature, modifier: Modifier, order: Int = -1, breathe: Boolean = false) {
    val c = rememberTodayColors()
    val ink = if (c.isDark) Color(0xFFEDE3D0) else Color(0xFF4A3828)
    val appear = remember { Animatable(if (order < 0) 1f else 0f) }
    LaunchedEffect(order) {
        if (order >= 0) {
            kotlinx.coroutines.delay(120L + order * 60L)
            appear.animateTo(1f, tween(520, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
        }
    }
    // Depth: the figure sits a little behind its caption, drifting against the scroll by a
    // few pixels depending on where the tile is on screen.
    val window = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    val motionPrefs = LocalMotionPreferences.current
    val breath: androidx.compose.runtime.State<Float> = if (breathe && motionPrefs.allowAmbientMotion) {
        androidx.compose.animation.core.rememberInfiniteTransition(label = "wellness_breath").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                tween(3500, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "wellness_breath_phase",
        )
    } else {
        remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    }
    val y = remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    Column(
        modifier = modifier
            .onGloballyPositioned { y.floatValue = it.positionInWindow().y }
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 14.dp.toPx()
            }
            .pressable(role = Role.Button, onClick = f.onClick)
            .semantics { contentDescription = f.title + ", " + f.hint + (if (f.isPro) ", Pro" else "") + if (f.isNew) ", new" else "" }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The figure stands on the caption like a print on a museum wall: bottom-aligned, so
        // every caption in a row sits on the same line whatever the figure's shape.
        Box(Modifier.fillMaxWidth().aspectRatio(1.1f), contentAlignment = Alignment.BottomCenter) {
            Image(
                painter = painterResource(if (c.isDark) f.night else f.day),
                contentDescription = null,
                colorFilter = ColorFilter.tint(ink),
                contentScale = ContentScale.Fit,
                alignment = Alignment.BottomCenter,
                alpha = if (c.isDark) 0.9f else 0.92f,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 3.dp)
                    .graphicsLayer {
                        val centre = window.dp.toPx() / 2f
                        translationY = ((y.floatValue - centre) * -0.035f).coerceIn(-10.dp.toPx(), 10.dp.toPx())
                        // Wellness breathes: a 7-second in-and-out, the pace of a slow breath.
                        val b = 1f + 0.025f * breath.value
                        scaleX = b
                        scaleY = b
                    },
            )
            NewDot(visible = f.isNew && !f.isPro, color = c.gold, ring = com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas, modifier = Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 10.dp))
            // Pro is marked where "new" is, in the same small gold caps as Ask's Intimacy tab.
            // Under the caption it floated a line below the others and unbalanced the row.
            if (f.isPro) {
                Text(
                    text = "PRO",
                    style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold),
                    color = c.gold,
                    maxLines = 1,
                    modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = f.title,
            style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 15.sp, lineHeight = 20.sp),
            color = c.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        // No caption under the name: a line under every tile is the tell of a template. What
        // each one does is still read aloud to screen readers (see the semantics above).
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// The signs, in one row
// ─────────────────────────────────────────────────────────────────────────────

/** The reader's own sign first, then the rest in order. */
@Composable
internal fun SignsRow(
    signs: List<ZodiacSign>,
    userSignName: String?,
    onOpen: (Int) -> Unit,
    moonSign: String? = null,
    sunSign: String? = null,
) {
    val c = rememberTodayColors()
    val ink = if (c.isDark) Color(0xFFEDE3D0) else Color(0xFF4A3828)
    val order = remember(signs, userSignName) {
        val mine = signs.indexOfFirst { it.name.equals(userSignName, ignoreCase = true) }
        if (mine < 0) signs.indices.toList() else listOf(mine) + signs.indices.filter { it != mine }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        order.forEach { index ->
            val sign = signs[index]
            val mine = sign.name.equals(userSignName, ignoreCase = true)
            val plate = remember(sign.name) { SkyPlate.forSign(sign.name) }
            Column(
                modifier = Modifier
                    .width(96.dp)
                    .pressable(role = Role.Button, onClick = { onOpen(index) })
                    .semantics { contentDescription = sign.name + if (mine) ", your sign" else "" },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.fillMaxWidth().aspectRatio(1.1f), contentAlignment = Alignment.BottomCenter) {
                    if (plate != null) {
                        Image(
                            painter = painterResource(if (c.isDark) plate.night else plate.day),
                            contentDescription = null,
                            colorFilter = ColorFilter.tint(ink),
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.BottomCenter,
                            alpha = if (c.isDark) 0.88f else 0.9f,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(sign.name, style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 15.sp, lineHeight = 19.sp), color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                val moonHere = sign.name.equals(moonSign, ignoreCase = true)
                val season = sign.name.equals(sunSign, ignoreCase = true)
                Text(
                    text = when {
                        mine -> "YOU"
                        moonHere -> "\u263D Moon here now"
                        season -> "\u2609 In season"
                        else -> sign.dateRange
                    },
                    style = TodayCaption.copy(
                        fontSize = 12.sp,
                        letterSpacing = if (mine) 1.4.sp else 0.sp,
                        fontWeight = if (mine) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (mine || moonHere || season) c.ink else c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (mine && (moonHere || season)) {
                    Text(
                        text = if (moonHere) "\u263D Moon here now" else "\u2609 In season",
                        style = TodayCaption.copy(fontSize = 12.sp),
                        color = c.ink,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (mine) {
                    Spacer(Modifier.height(5.dp))
                    Box(Modifier.width(22.dp).height(1.dp).background(c.ink))
                }
            }
        }
    }
}

/** A plain section label: sentence case, one line. */
@Composable
internal fun ExploreLabel(text: String, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Text(
        text = text,
        style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 27.sp),
        color = c.ink,
        modifier = modifier.padding(horizontal = 20.dp),
    )
}

/** Whether the tool figures have already made their entrance this session. */
internal object ExploreEntrance {
    @Volatile var played: Boolean = false
}

/**
 * The "something new" mark, shared by Explore's tiles and its tab: a small gold dot with a
 * ring of the page colour so it reads against an engraving. Fades and shrinks away on open.
 */
@Composable
internal fun NewDot(visible: Boolean, color: Color, ring: Color, modifier: Modifier = Modifier, size: androidx.compose.ui.unit.Dp = 10.dp) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = androidx.compose.animation.fadeIn(tween(240)) + androidx.compose.animation.scaleIn(tween(240), initialScale = 0.6f),
        exit = androidx.compose.animation.fadeOut(tween(180)) + androidx.compose.animation.scaleOut(tween(180), targetScale = 0.6f),
        modifier = modifier,
    ) {
        Box(
            Modifier.size(size)
                .background(ring, androidx.compose.foundation.shape.CircleShape)
                .padding(1.5.dp)
                .background(color, androidx.compose.foundation.shape.CircleShape),
        )
    }
}
