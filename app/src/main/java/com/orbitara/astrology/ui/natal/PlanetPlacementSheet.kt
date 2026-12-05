package com.orbitara.astrology.ui.natal

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AspectEngine
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.reports.NatalSigns
import com.orbitara.astrology.data.PlanetHouseInterpretations
import com.orbitara.astrology.data.getPlanetColor
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.CelestialNode
import com.orbitara.astrology.ui.components.IosGroupedCard
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import androidx.compose.runtime.remember
import com.orbitara.astrology.data.PlanetHouseInsight
import com.orbitara.astrology.data.withinSignDegreeLabel
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayReading
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.components.sheetMaxHeight

@Composable
fun PlanetPlacementSheet(
    planet: PlanetPosition,
    onAskOracle: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** True when [planet] is from the sidereal (kundali) chart: adds the Sanskrit rashi. */
    vedic: Boolean = false,
) {
    val haptic = rememberHapticFeedback()
    val c = rememberTodayColors()
    val dignity = remember(planet) { classicalDignity(planet) }
    val hasHouse = planet.house in 1..12

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
            .background(SystemDarkGrouped)
            // Capped, so a long reading scrolls here instead of pushing the sheet to full height.
            .sheetMaxHeight()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(top = 12.dp, bottom = 32.dp)
            .padding(horizontal = 24.dp)
    ) {
        SheetTopBar(onClose = {
            haptic.play(HapticFeedbackType.Light)
            onDismiss()
        })

        Spacer(modifier = Modifier.height(12.dp))

        // ── Who and where ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val body = planet.name.lowercase()
            // The Moon of a birth chart is not tonight's Moon, so it keeps its sign here.
            if (body != "moon" && com.orbitara.astrology.ui.components.hasSkyBody(body)) {
                com.orbitara.astrology.ui.components.SkyThumb(body, 52.dp, Modifier.padding(start = if (body == "saturn") 10.dp else 0.dp))
                if (body == "saturn") Spacer(modifier = Modifier.width(10.dp))
            } else {
                CelestialNode(planet = planet, size = 52.dp, showGlow = false, showGlyph = false)
            }
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                TodayEyebrow(text = if (hasHouse) "House ${planet.house}" else "Placement")
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = planet.name,
                    style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 34.sp),
                    color = c.ink
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        val positionLine = listOfNotNull(
            planet.rasiName.takeIf { it.isNotBlank() }?.let {
                if (vedic) NatalSigns.withSanskrit(it) else NatalSigns.english(it)
            },
            planet.withinSignDegreeLabel,
            if (planet.isRetrograde && !isNode(planet)) "retrograde" else null
        ).joinToString(" · ")
        if (positionLine.isNotEmpty()) {
            Text(text = positionLine, style = TodayBody, color = c.ink)
            Text(
                text = if (vedic) NatalSigns.SYSTEM_VEDIC else NatalSigns.SYSTEM_WESTERN,
                style = TodayCaption,
                color = c.inkMuted,
            )
        }
        val star = remember(planet) {
            if (!planet.name.equals("Moon", ignoreCase = true)) null
            else com.orbitara.astrology.data.BirthStars.named(planet.nakshatraName)
                ?: planet.longitude.takeIf { vedic && hasHouse && planet.withinSignDegreeLabel != null }
                    ?.let { com.orbitara.astrology.data.BirthStars.at(it) }
        }
        // The Moon's star has its own reading below, so it is not named twice.
        if (planet.nakshatraName.isNotBlank() && star == null) {
            Text(
                text = "Nakshatra ${planet.nakshatraName}" +
                    if (planet.nakshatraLord.isNotBlank()) ", ruled by ${planet.nakshatraLord}" else "",
                style = TodayCaption,
                color = c.inkSecondary
            )
        }
        if (dignity != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = dignity, style = TodayCaption, color = c.gold)
        }

        // ── The birth star: only the Moon's own, and only from a chart with a real birth time ──
        if (star != null) BirthStarReading(star)

        // ── Moving backwards at birth ──
        val inward = planet.takeIf { it.isRetrograde && !isNode(it) }
            ?.let { com.orbitara.astrology.data.BirthRetrogrades.meaning(it.name) }
        if (inward != null) {
            Spacer(modifier = Modifier.height(24.dp))
            TodayHairline()
            Spacer(modifier = Modifier.height(20.dp))
            TodayEyebrow("${planet.name} was retrograde at your birth")
            Spacer(modifier = Modifier.height(8.dp))
            Text(inward, style = TodayReading, color = c.ink)
        }

        // ── The usual reading of this placement ──
        if (hasHouse) {
            val insight = PlanetHouseInterpretations.getInsight(planet.name, planet.house)
            val houseOverview = PlanetHouseInterpretations.getHouseOverview(planet.house)
            val hasWrittenReading = !isGenericInsight(insight, planet.house)

            Spacer(modifier = Modifier.height(24.dp))
            TodayHairline()
            Spacer(modifier = Modifier.height(20.dp))
            // The Sanskrit name of the house belongs to the kundali chart. On the Western wheel
            // the line would only repeat "House 3" from the top of the sheet, so it is left out.
            if (vedic) {
                TodayEyebrow(text = "House ${planet.house} · ${houseOverview.sanskrit}")
                Spacer(modifier = Modifier.height(6.dp))
            }
            Text(
                text = houseOverview.title,
                style = OrbitaraHeroHeadline.copy(fontSize = 21.sp, lineHeight = 26.sp),
                color = c.ink
            )
            Spacer(modifier = Modifier.height(12.dp))
            if (hasWrittenReading) {
                Text(text = insight.prediction, style = TodayReading, color = c.ink)
                Spacer(modifier = Modifier.height(16.dp))
                ReadingLine(label = "Strengths", text = insight.superpower)
                ReadingLine(label = "Work and money", text = insight.wealthAndCareer)
                ReadingLine(label = "Watch for", text = insight.watchOut)
                ReadingLine(label = "Advice", text = insight.karmicAdvice)
            } else {
                Text(text = houseOverview.summary, style = TodayReading, color = c.ink)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        com.orbitara.astrology.ui.components.ReadableLink(com.orbitara.astrology.data.readables.Readables.planetId(planet.name), onAsk = onAskOracle)
        if (hasHouse) com.orbitara.astrology.ui.components.ReadableLink(com.orbitara.astrology.data.readables.Readables.houseId(planet.house), onAsk = onAskOracle)

        Spacer(modifier = Modifier.height(16.dp))

        TodayPrimaryPill(
            text = "See how this affects you",
            onClick = {
                haptic.play(HapticFeedbackType.Medium)
                val prompt = buildString {
                    append("Tell me about my ${planet.name}")
                    if (planet.rasiName.isNotBlank()) append(" in ${planet.rasiName}")
                    if (hasHouse) append(" in house ${planet.house}")
                    append(" in my birth chart. How does it shape my personality, work and relationships?")
                }
                onAskOracle(prompt)
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** The Moon's star at birth: its name and sign in the sky, then how it shows in a life. */
@Composable
internal fun BirthStarReading(star: com.orbitara.astrology.data.BirthStars.Star, rule: Boolean = true) {
    val c = rememberTodayColors()
    Column {
        if (rule) {
            Spacer(modifier = Modifier.height(24.dp))
            TodayHairline()
        }
        Spacer(modifier = Modifier.height(20.dp))
        TodayEyebrow("Your birth star")
        Spacer(modifier = Modifier.height(6.dp))
        Text(star.name, style = OrbitaraHeroHeadline.copy(fontSize = 24.sp, lineHeight = 30.sp), color = c.ink)
        Text("Its symbol is ${star.symbol}. Its deity: ${star.deity}.", style = TodayCaption, color = c.inkSecondary, modifier = Modifier.padding(top = 4.dp))
        Spacer(modifier = Modifier.height(12.dp))
        Text(star.you, style = TodayReading, color = c.ink)
        ReadingLine(label = "Watch for", text = star.watch)
    }
}

/** Grabber and close button shared by the chart sheets. */
@Composable
internal fun SheetTopBar(onClose: () -> Unit) {
    val c = rememberTodayColors()
    Box(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .width(36.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(c.inkMuted.copy(alpha = 0.35f))
        )
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(40.dp)
        ) {
            Icon(
                imageVector = OrbitaraIcons.Close,
                contentDescription = "Close",
                tint = c.inkMuted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** One labelled line of a placement reading: a small label over plain body text. */
@Composable
internal fun ReadingLine(label: String, text: String) {
    val c = rememberTodayColors()
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Text(text = label, style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
        Spacer(modifier = Modifier.height(5.dp))
        Text(text = text, style = TodayReading.copy(fontSize = 16.sp, lineHeight = 24.sp), color = c.ink)
    }
}

/**
 * [PlanetHouseInterpretations.getInsight] falls back to filler ("Natural talent with Venus in
 * House 4") when it has no written reading for a pair. That filler is not worth presenting as a
 * reading, so the sheets show the house summary instead. The fallback's title has a fixed shape.
 */
internal fun isGenericInsight(insight: PlanetHouseInsight, house: Int): Boolean =
    insight.title.contains(" in House $house • ")

private fun isNode(planet: PlanetPosition): Boolean =
    planet.name.equals("Rahu", ignoreCase = true) || planet.name.equals("Ketu", ignoreCase = true)

private val SIGN_NAMES = listOf(
    listOf("aries", "mesha"),
    listOf("taurus", "vrishabha", "vrishabh", "vrushabha"),
    listOf("gemini", "mithuna", "mithun"),
    listOf("cancer", "karka", "karkata", "karkataka"),
    listOf("leo", "simha"),
    listOf("virgo", "kanya"),
    listOf("libra", "tula", "thula"),
    listOf("scorpio", "vrishchika", "vrischika", "vrishchik"),
    listOf("sagittarius", "dhanu", "dhanus"),
    listOf("capricorn", "makara", "makar"),
    listOf("aquarius", "kumbha", "kumbh"),
    listOf("pisces", "meena", "mina", "meen"),
)

/** 0 = Aries … 11 = Pisces, from the real longitude when there is one, else from the sign name. */
private fun signIndex(planet: PlanetPosition): Int? {
    if (planet.withinSignDegreeLabel != null) {
        val normalized = ((planet.longitude % 360.0) + 360.0) % 360.0
        return (normalized / 30.0).toInt().coerceIn(0, 11)
    }
    val name = planet.rasiName.trim().lowercase()
    if (name.isEmpty()) return null
    val index = SIGN_NAMES.indexOfFirst { names -> names.any { it == name } }
    return index.takeIf { it >= 0 }
}

/**
 * Classical dignity (exaltation, own sign, debilitation) from the standard Parashari table.
 * Null when none applies, and for Rahu, Ketu and the angles, where schools disagree.
 */
internal fun classicalDignity(planet: PlanetPosition): String? {
    val sign = signIndex(planet) ?: return null
    data class Rule(val exalted: Int, val own: Set<Int>, val debilitated: Int)
    val rule = when (planet.name.trim().lowercase()) {
        "sun" -> Rule(0, setOf(4), 6)
        "moon" -> Rule(1, setOf(3), 7)
        "mars" -> Rule(9, setOf(0, 7), 3)
        "mercury" -> Rule(5, setOf(2, 5), 11)
        "jupiter" -> Rule(3, setOf(8, 11), 9)
        "venus" -> Rule(11, setOf(1, 6), 5)
        "saturn" -> Rule(6, setOf(9, 10), 0)
        else -> return null
    }
    return when (sign) {
        rule.exalted -> "Exalted: the sign where tradition holds ${planet.name} is strongest."
        in rule.own -> "In its own sign, where ${planet.name} works comfortably."
        rule.debilitated -> "Debilitated: the sign where tradition holds ${planet.name} is weakest."
        else -> null
    }
}
