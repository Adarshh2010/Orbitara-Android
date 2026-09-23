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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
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

/*
 * Explore, rebuilt as a printed almanac rather than a feature catalogue.
 *
 * The page is five numbered chapters, each a question the reader arrives with:
 *   I   The sky now        what is overhead, in the Western zodiac, and what is coming
 *   II  Readings           tarot, the year ahead, a question about intimacy
 *   III Know yourself      birth chart, numerology, palm, compatibility
 *   IV  Rest               Orba, Sound Sanctuary
 *   V   The twelve signs   every sign, each with its engraved figure
 *
 * One vocabulary with Home: the same cards, hairlines, ink pills and type. Colour comes from
 * the engraved sky behind the page, never from the controls. No gradient buttons, no coloured
 * icon squares, no red dots, no "LIVE" badges in green.
 */

// ─────────────────────────────────────────────────────────────────────────────
// Page furniture
// ─────────────────────────────────────────────────────────────────────────────

/** Large serif title and one plain line under it. */
@Composable
internal fun ExploreHeader(dateLine: String, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Column(modifier.padding(horizontal = 20.dp)) {
        Text(
            text = dateLine.uppercase(),
            style = TodayCaption.copy(fontSize = 11.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.Medium),
            color = c.inkMuted,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Explore",
            style = OrbitaraHeroHeadline.copy(fontSize = 40.sp, lineHeight = 44.sp),
            color = c.ink,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "The sky tonight, readings, and everything you can ask of it.",
            style = TodayBody.copy(fontSize = 15.sp, lineHeight = 22.sp),
            color = c.inkSecondary,
            modifier = Modifier.widthIn(max = 320.dp),
        )
    }
}

/**
 * A chapter heading: a roman numeral, a title, and an optional line of context.
 * Numbered because the page is read in order, like a contents page.
 */
@Composable
internal fun ExploreChapter(
    numeral: String,
    title: String,
    caption: String? = null,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        TodayHairline()
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = numeral,
                style = OrbitaraRitual.copy(fontSize = 15.sp, lineHeight = 20.sp),
                color = c.inkMuted,
                modifier = Modifier.width(34.dp),
            )
            Text(
                text = title,
                style = OrbitaraRitual.copy(fontSize = 25.sp, lineHeight = 30.sp),
                color = c.ink,
            )
        }
        if (!caption.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = caption,
                style = TodayCaption.copy(fontSize = 13.sp),
                color = c.inkMuted,
                modifier = Modifier.padding(start = 34.dp),
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

/** Small tracked caps used for status words ("Now", "New", "Pro"). Ink, never a colour. */
@Composable
private fun Mark(text: String, strong: Boolean = false) {
    val c = rememberTodayColors()
    Text(
        text = text.uppercase(),
        style = TodayCaption.copy(fontSize = 10.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold),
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
    TodayCard(modifier = modifier, contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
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
                            text = if (showAll) "Show fewer" else "Outer planets and nodes",
                            style = TodayCaption.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                            color = c.inkSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = c.inkSecondary,
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = if (showAll) 180f else 0f },
                        )
                    }
                }
                TodayHairline()
                Text(
                    text = "Western zodiac · worked out for right now · tap a planet to read what it means",
                    style = TodayCaption.copy(fontSize = 11.sp),
                    color = c.inkMuted,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun SkyRow(p: PlanetPosition, onClick: () -> Unit) {
    val c = rememberTodayColors()
    val name = WesternSky.displayName(p.name)
    val sign = WesternSky.sign(p)
    val degree = WesternSky.degree(p)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "$name in $sign, $degree degrees" + if (p.isRetrograde) ", retrograde" else "" }
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = WesternSky.symbol(p.name),
            style = OrbitaraRitual.copy(fontSize = 19.sp, lineHeight = 22.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(30.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = name,
            style = TodayBody.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
            color = c.ink,
            modifier = Modifier.weight(1f),
        )
        if (p.isRetrograde) {
            Mark("Rx")
            Spacer(Modifier.width(12.dp))
        }
        Text(
            text = "$sign  $degree°",
            style = TodayBody.copy(fontSize = 15.sp, fontFeatureSettings = "tnum"),
            color = c.inkSecondary,
        )
    }
}

/**
 * Coming up: dated like a diary. The date is the headline because it is the fact the
 * reader needs; the event name comes second.
 */
@Composable
internal fun EventsStrip(
    events: List<CosmicEventsRepository.CelestialEvent>,
    isUnread: (CosmicEventsRepository.CelestialEvent) -> Boolean,
    onOpen: (CosmicEventsRepository.CelestialEvent) -> Unit,
) {
    val c = rememberTodayColors()
    val month = remember { DateTimeFormatter.ofPattern("MMM", Locale.getDefault()) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        events.forEach { event ->
            val shape = RoundedCornerShape(22.dp)
            Column(
                modifier = Modifier
                    .width(168.dp)
                    .height(176.dp)
                    .clip(shape)
                    .background(c.cardTop)
                    .border(0.8.dp, c.hairline, shape)
                    .pressable(role = Role.Button, onClick = { onOpen(event) })
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = event.date.format(month).uppercase(),
                            style = TodayCaption.copy(fontSize = 11.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Medium),
                            color = c.inkMuted,
                        )
                        Text(
                            text = event.date.dayOfMonth.toString(),
                            style = OrbitaraHeroHeadline.copy(fontSize = 38.sp, lineHeight = 42.sp),
                            color = c.ink,
                        )
                    }
                    if (isUnread(event) && (event.isActive || event.isImminent)) Mark("New", strong = true)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    text = event.title,
                    style = TodayBody.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                    color = c.ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = eventWhen(event),
                    style = TodayCaption.copy(fontSize = 12.sp),
                    color = if (event.isActive) c.ink else c.inkMuted,
                )
            }
        }
    }
}

private fun eventWhen(event: CosmicEventsRepository.CelestialEvent): String {
    if (event.isActive) return "Happening now"
    val days = ChronoUnit.DAYS.between(LocalDate.now(), event.date)
    return when {
        days == 1L -> "Tomorrow"
        days in 2..13 -> "In $days days"
        days in 14..60 -> "In ${days / 7} weeks"
        else -> event.displayDate
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// II. Readings
// ─────────────────────────────────────────────────────────────────────────────

/** Tarot: three card backs fanned beside the invitation. The backs are engraved Draco. */
@Composable
internal fun TarotFeature(onDraw: () -> Unit, onInfo: () -> Unit, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    TodayCard(
        modifier = modifier.pressable(scaleTo = 0.985f, role = Role.Button, onClick = onDraw),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Mark("Tarot")
                    Spacer(Modifier.width(6.dp))
                    FeatureInfoBadge(onClick = onInfo)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Draw today's card",
                    style = OrbitaraRitual.copy(fontSize = 25.sp, lineHeight = 30.sp),
                    color = c.ink,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "One card for the day, or three for a question. The full 78-card deck.",
                    style = TodayBody.copy(fontSize = 14.sp, lineHeight = 20.sp),
                    color = c.inkSecondary,
                )
                Spacer(Modifier.height(16.dp))
                TodayPrimaryPill(text = "Draw a card", onClick = onDraw)
            }
            Spacer(Modifier.width(12.dp))
            FannedCards(Modifier.size(width = 112.dp, height = 150.dp))
        }
    }
}

@Composable
private fun FannedCards(modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        listOf(-11f to (-18).dp, 0f to 0.dp, 11f to 18.dp).forEachIndexed { i, (angle, dx) ->
            CardBack(
                Modifier
                    .size(width = 70.dp, height = 112.dp)
                    .graphicsLayer {
                        rotationZ = angle
                        translationX = dx.toPx()
                        translationY = if (i == 1) (-6).dp.toPx() else 0f
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                    },
            )
        }
    }
}

/** A printed card back: night ink, a double rule, the dragon in the middle. Same in both themes. */
@Composable
private fun CardBack(modifier: Modifier) {
    val shape = RoundedCornerShape(9.dp)
    val ivory = Color(0xFFEDE3D0)
    Box(
        modifier
            .clip(shape)
            .background(Color(0xFF15141A))
            .border(0.8.dp, ivory.copy(alpha = 0.35f), shape)
            .padding(5.dp)
            .border(0.6.dp, ivory.copy(alpha = 0.22f), RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.engraving_draco),
            contentDescription = null,
            colorFilter = ColorFilter.tint(ivory),
            contentScale = ContentScale.Fit,
            alpha = 0.62f,
            modifier = Modifier.padding(8.dp).fillMaxSize(),
        )
    }
}

/** The year-ahead forecast, set as a title page: the year large, the promise small. */
@Composable
internal fun ForecastFeature(
    year: Int,
    hasAccess: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    TodayCard(modifier = modifier.pressable(scaleTo = 0.985f, role = Role.Button, onClick = onOpen)) {
        Row(verticalAlignment = Alignment.Top) {
            Mark("The year ahead")
            Spacer(Modifier.weight(1f))
            if (!hasAccess) Mark("New", strong = true)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = year.toString(),
            style = OrbitaraHeroHeadline.copy(fontSize = 72.sp, lineHeight = 76.sp, fontWeight = FontWeight.Light),
            color = c.ink,
        )
        Text(
            text = "Your year, month by month: 28 pages worked out from your birth chart and the real positions of the planets.",
            style = TodayBody.copy(fontSize = 14.sp, lineHeight = 20.sp),
            color = c.inkSecondary,
        )
        Spacer(Modifier.height(16.dp))
        if (hasAccess) {
            TodayPrimaryPill(text = "Open your forecast", onClick = onOpen)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TodayPrimaryPill(text = "Preview", onClick = onOpen)
                Spacer(Modifier.width(12.dp))
                Text("$14.99, yours to keep", style = TodayCaption.copy(fontSize = 13.sp), color = c.inkMuted)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// III / IV. Tools
// ─────────────────────────────────────────────────────────────────────────────

internal data class ExploreTool(
    val title: String,
    val subtitle: String,
    val glyph: ToolGlyph,
    val isPro: Boolean = false,
    val onInfo: (() -> Unit)? = null,
    val onClick: () -> Unit,
)

/** Line icons drawn in the same ink as the text. No filled squares, no colours. */
internal sealed interface ToolGlyph {
    data class Vector(val icon: ImageVector) : ToolGlyph
    data object Wheel : ToolGlyph
}

@Composable
internal fun ToolList(tools: List<ExploreTool>, modifier: Modifier = Modifier) {
    TodayCard(modifier = modifier, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
        tools.forEachIndexed { i, tool ->
            if (i > 0) TodayHairline(Modifier.padding(start = 50.dp))
            ToolRow(tool)
        }
    }
}

@Composable
private fun ToolRow(tool: ExploreTool) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(role = Role.Button, onClick = tool.onClick)
            .padding(vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .border(0.8.dp, c.hairline.copy(alpha = if (c.isDark) 0.9f else 1f), RoundedCornerShape(11.dp)),
            contentAlignment = Alignment.Center,
        ) {
            when (val g = tool.glyph) {
                is ToolGlyph.Vector -> Icon(g.icon, contentDescription = null, tint = c.ink, modifier = Modifier.size(19.dp))
                ToolGlyph.Wheel -> WheelGlyph(size = 20.dp, color = c.ink)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(tool.title, style = TodayBody.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium), color = c.ink)
                if (tool.onInfo != null) {
                    Spacer(Modifier.width(6.dp))
                    FeatureInfoBadge(onClick = tool.onInfo)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(tool.subtitle, style = TodayCaption.copy(fontSize = 13.sp), color = c.inkMuted, maxLines = 2)
        }
        Spacer(Modifier.width(10.dp))
        if (tool.isPro) {
            Mark("Pro")
            Spacer(Modifier.width(6.dp))
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = c.inkMuted, modifier = Modifier.size(18.dp))
    }
}

/** A tiny chart wheel: two rings and twelve spokes. */
@Composable
private fun WheelGlyph(size: Dp, color: Color) {
    Canvas(Modifier.size(size)) {
        val r = this.size.minDimension / 2f
        val stroke = 1.1.dp.toPx()
        drawCircle(color, r - stroke / 2, style = Stroke(stroke))
        drawCircle(color, r * 0.46f, style = Stroke(stroke))
        for (i in 0 until 12) {
            val a = Math.toRadians(i * 30.0)
            val inner = Offset(center.x + (r * 0.46f) * kotlin.math.cos(a).toFloat(), center.y + (r * 0.46f) * kotlin.math.sin(a).toFloat())
            val outer = Offset(center.x + (r - stroke) * kotlin.math.cos(a).toFloat(), center.y + (r - stroke) * kotlin.math.sin(a).toFloat())
            drawLine(color, inner, outer, stroke * 0.8f)
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// V. The twelve signs
// ─────────────────────────────────────────────────────────────────────────────

/** Three columns of engraved figures. The reader's own sign is marked "You". */
@Composable
internal fun SignsGrid(
    signs: List<ZodiacSign>,
    userSignName: String?,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val ink = if (c.isDark) Color(0xFFEDE3D0) else Color(0xFF4A3828)
    Column(modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        signs.chunked(3).forEachIndexed { row, three ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                three.forEachIndexed { col, sign ->
                    val index = row * 3 + col
                    val mine = sign.name.equals(userSignName, ignoreCase = true)
                    val plate = remember(sign.name) { SkyPlate.forSign(sign.name) }
                    val shape = RoundedCornerShape(20.dp)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(c.cardTop)
                            .border(if (mine) 1.2.dp else 0.8.dp, if (mine) c.ink.copy(alpha = 0.55f) else c.hairline, shape)
                            .pressable(role = Role.Button, onClick = { onOpen(index) })
                            .semantics { contentDescription = sign.name + if (mine) ", your sign" else "" }
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1.1f), contentAlignment = Alignment.Center) {
                            if (plate != null) {
                                Image(
                                    painter = painterResource(if (c.isDark) plate.night else plate.day),
                                    contentDescription = null,
                                    colorFilter = ColorFilter.tint(ink),
                                    contentScale = ContentScale.Fit,
                                    alpha = if (c.isDark) 0.78f else 0.85f,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(sign.name, style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 20.sp), color = c.ink, maxLines = 1)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (mine) "YOU" else sign.dateRange,
                            style = TodayCaption.copy(
                                fontSize = if (mine) 10.sp else 11.sp,
                                letterSpacing = if (mine) 1.4.sp else 0.sp,
                                fontWeight = if (mine) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (mine) c.ink else c.inkMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                repeat(3 - three.size) { Spacer(Modifier.weight(1f)) }
            }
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
            .background(com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas),
    ) {
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = SkyPlate.ARGO,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.Low,
            intensity = 0.6f,
        )
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = OrbitaraRitual.copy(fontSize = 28.sp, lineHeight = 34.sp), color = c.ink, modifier = Modifier.weight(1f))
                TodaySecondaryPill(text = "Done", onClick = onClose)
            }
            Spacer(Modifier.height(8.dp))
            Box(Modifier.padding(horizontal = 16.dp)) { content() }
            Spacer(Modifier.height(120.dp))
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

    private fun tropical(p: PlanetPosition): Double? {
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
        "sun" to "your energy and what you put first",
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
        ordered(planets).mapIndexed { index, p ->
            val key = p.name.lowercase()
            val name = displayName(p.name)
            val sign = sign(p)
            val deg = degree(p)
            val body = buildString {
                append("$name is in $sign at $deg°. ")
                append("$name is about ${MEANS[key] ?: "one part of your life"}, ")
                append("and in $sign it leans toward ${TONE[sign] ?: "the qualities of that sign"}.")
                if (p.isRetrograde && key != "rahu" && key != "ketu") {
                    append(" It is retrograde, which traditionally means a time to review and finish things rather than start new ones.")
                }
            }
            PlanetTransitStory(
                id = key,
                name = name,
                symbol = symbol(p.name),
                placement = "$name in $sign",
                isPremium = index > 3,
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
