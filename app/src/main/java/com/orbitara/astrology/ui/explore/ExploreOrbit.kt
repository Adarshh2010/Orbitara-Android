package com.orbitara.astrology.ui.explore

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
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
            OrbitRing(planets = planets.orEmpty(), modifier = Modifier.size(136.dp))
            Spacer(Modifier.width(22.dp))
            Column(Modifier.weight(1f)) {
                Mark("Tonight")
                Spacer(Modifier.height(8.dp))
                when {
                    planets == null && unavailableReason == null -> SkeletonLines(lines = 3, lineHeight = 16, lastLineFraction = 0.6f)
                    planets.isNullOrEmpty() -> {
                        Text(
                            text = unavailableReason ?: "The sky couldn't be worked out just now.",
                            style = TodayBody.copy(fontSize = 14.sp, lineHeight = 20.sp),
                            color = c.inkSecondary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text("Tap to try again", style = TodayCaption, color = c.inkMuted)
                    }
                    else -> {
                        val ordered = remember(planets) { WesternSky.ordered(planets) }
                        ordered.take(3).forEach { p ->
                            Text(
                                text = WesternSky.displayName(p.name) + " in " + WesternSky.sign(p),
                                style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 26.sp),
                                color = c.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("All planets  \u2192", style = TodayCaption.copy(fontSize = 13.sp), color = c.inkSecondary)
                    }
                }
            }
        }
        if (mercury != null) {
            TodayHairline()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pressable(scaleTo = 0.99f, role = Role.Button, onClick = onOpenSky)
                    .padding(vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "\u263F",
                    style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 22.sp),
                    color = c.ink,
                    modifier = Modifier.width(58.dp),
                )
                Text(
                    text = mercuryLine(mercury),
                    style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 22.sp),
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
                    style = TodayCaption.copy(fontSize = 11.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Medium),
                    color = c.inkMuted,
                    modifier = Modifier.width(58.dp),
                )
                Text(
                    text = nextEvent.title,
                    style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 22.sp),
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = eventWhen(nextEvent).replaceFirstChar { it.lowercase() } + "  \u2192",
                    style = TodayCaption.copy(fontSize = 12.sp),
                    color = c.inkMuted,
                )
            }
        }
        TodayHairline()
    }
}

/**
 * The zodiac as a ring: twelve divisions, Aries at the left like a chart, and each planet
 * at its real Western longitude. The planets travel into place once when it first appears.
 */
@Composable
internal fun OrbitRing(planets: List<PlanetPosition>, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val measurer = rememberTextMeasurer()
    val settle = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(planets.isNotEmpty()) {
        if (planets.isNotEmpty() && settle.value < 1f) {
            settle.animateTo(1f, tween(1400, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
        }
    }
    val bodies = remember(planets) {
        WesternSky.ordered(planets).mapNotNull { p -> WesternSky.tropical(p)?.let { p to it } }
    }
    val glyphStyle = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 11.sp, color = c.ink)
    val sunMoonStyle = glyphStyle.copy(fontSize = 13.sp)
    Canvas(modifier.semantics { contentDescription = "Where the planets are tonight" }) {
        val r = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        val hair = 0.8.dp.toPx()
        // Rings and the twelve sign divisions.
        drawCircle(c.ink.copy(alpha = 0.55f), r - hair, center, style = Stroke(hair))
        drawCircle(c.ink.copy(alpha = 0.22f), r * 0.62f, center, style = Stroke(hair))
        for (i in 0 until 12) {
            val a = angleFor(i * 30.0)
            drawLine(
                c.ink.copy(alpha = 0.22f),
                center + Offset(cos(a) * r * 0.62f, -sin(a) * r * 0.62f),
                center + Offset(cos(a) * (r - hair), -sin(a) * (r - hair)),
                hair,
            )
        }
        // Planets: a point on the outer ring and the glyph just inside it. Bodies within a few
        // degrees of each other step inward so their glyphs never sit on top of one another.
        val placed = mutableListOf<Double>()
        bodies.forEach { (p, lon) ->
            val crowd = placed.count { abs(((it - lon + 540) % 360) - 180) < 9 }
            placed += lon
            // Travel in from Aries on first show.
            val shown = lon * settle.value
            val a = angleFor(shown)
            val onRing = center + Offset(cos(a) * (r - hair), -sin(a) * (r - hair))
            val key = p.name.lowercase()
            val big = key == "sun" || key == "moon"
            drawCircle(c.ink, if (big) 2.6.dp.toPx() else 1.8.dp.toPx(), onRing)
            val gr = r * (0.80f - 0.13f * crowd).coerceAtLeast(0.30f)
            val at = center + Offset(cos(a) * gr, -sin(a) * gr)
            val layout = measurer.measure(WesternSky.symbol(p.name), if (big) sunMoonStyle else glyphStyle)
            drawText(layout, topLeft = at - Offset(layout.size.width / 2f, layout.size.height / 2f), alpha = settle.value)
        }
        // A small open circle at the centre: the observer.
        drawCircle(c.ink.copy(alpha = 0.55f), 2.2.dp.toPx(), center, style = Stroke(hair))
    }
}

/** 0° Aries at nine o'clock, counter-clockwise, as a birth chart is drawn. */
private fun angleFor(longitude: Double): Float = (PI + longitude * PI / 180.0).toFloat()

@Composable
private fun DateBlock(date: LocalDate) {
    val c = rememberTodayColors()
    val month = remember { DateTimeFormatter.ofPattern("MMM", Locale.getDefault()) }
    Column(
        modifier = Modifier
            .width(44.dp)
            .border(0.8.dp, c.hairline.copy(alpha = if (c.isDark) 0.9f else 1f), RoundedCornerShape(10.dp))
            .padding(vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(date.format(month).uppercase(), style = TodayCaption.copy(fontSize = 9.sp, letterSpacing = 1.2.sp, fontWeight = FontWeight.Medium), color = c.inkMuted)
        Text(date.dayOfMonth.toString(), style = OrbitaraHeroHeadline.copy(fontSize = 20.sp, lineHeight = 22.sp), color = c.ink)
    }
}

internal fun eventWhen(event: CosmicEventsRepository.CelestialEvent): String {
    if (event.isActive) return "Happening now"
    val days = ChronoUnit.DAYS.between(LocalDate.now(), event.date)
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
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DateBlock(e.date)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(e.title, style = TodayBody.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium), color = c.ink)
                    if (e.subtitle.isNotBlank()) {
                        Text(e.subtitle, style = TodayCaption.copy(fontSize = 13.sp), color = c.inkSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Text(eventWhen(e), style = TodayCaption.copy(fontSize = 12.sp), color = if (e.isActive) c.ink else c.inkMuted)
                }
                if (isUnread(e) && (e.isActive || e.isImminent)) {
                    Spacer(Modifier.width(8.dp))
                    Mark("New", strong = true)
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
    val orba = R.drawable.engraving_dolphin to R.drawable.engraving_dolphin_ink
    val sound = R.drawable.engraving_lyra to R.drawable.engraving_lyra_ink
}

/** Three columns. Every feature in one place, each with its figure, name and what it does. */
@Composable
internal fun FeatureGrid(features: List<ExploreFeature>, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(26.dp)) {
        features.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { f -> FeatureTile(f, Modifier.weight(1f)) }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun FeatureTile(f: ExploreFeature, modifier: Modifier) {
    val c = rememberTodayColors()
    val ink = if (c.isDark) Color(0xFFEDE3D0) else Color(0xFF4A3828)
    Column(
        modifier = modifier
            .pressable(role = Role.Button, onClick = f.onClick)
            .semantics { contentDescription = f.title + ", " + f.hint + if (f.isPro) ", Pro" else "" }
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
                modifier = Modifier.fillMaxSize().padding(horizontal = 3.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = f.title,
            style = OrbitaraRitual.copy(fontSize = 15.sp, lineHeight = 20.sp),
            color = c.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = f.hint + if (f.isPro) " \u00B7 Pro" else "",
            style = TodayCaption.copy(fontSize = 11.sp, lineHeight = 15.sp),
            color = c.inkMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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
                Text(sign.name, style = OrbitaraRitual.copy(fontSize = 15.sp, lineHeight = 19.sp), color = c.ink, maxLines = 1)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (mine) "YOU" else sign.dateRange,
                    style = TodayCaption.copy(
                        fontSize = 10.sp,
                        letterSpacing = if (mine) 1.4.sp else 0.sp,
                        fontWeight = if (mine) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (mine) c.ink else c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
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
        style = OrbitaraRitual.copy(fontSize = 22.sp, lineHeight = 28.sp),
        color = c.ink,
        modifier = modifier.padding(horizontal = 20.dp),
    )
}
