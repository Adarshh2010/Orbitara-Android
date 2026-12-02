package com.orbitara.astrology.ui.compatibility

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CompatibilityEngine
import com.orbitara.astrology.data.CompatibilityFacet
import com.orbitara.astrology.data.CompatibilityPoetry
import com.orbitara.astrology.data.CompatibilityReading
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.data.zodiacSigns
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.ui.components.DataInfoButton
import com.orbitara.astrology.ui.components.DataInfos
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.ui.home.today.TodayColors
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Room left under the last control so the floating nav bar never sits on top of it. */
private val FloatingNavClearance: Dp = 132.dp

/** The match's accents: Orbitara's own gold on paper or night. The names stay from the old rose set. */
internal data class LovePalette(
    val rose: Color,
    val roseDeep: Color,
    val blush: Color,
    val track: Color,
    val onRose: Color,
)

@Composable
internal fun rememberLovePalette(c: TodayColors): LovePalette = remember(c) {
    LovePalette(
        rose = c.gold,
        roseDeep = c.gold,
        blush = c.gold.copy(alpha = 0.08f),
        track = c.hairline,
        onRose = c.primaryInk,
    )
}

/** The free, local Sun-sign result and the actions it can lead to. */
@Composable
internal fun CompatibilityResultPane(
    userName: String,
    partnerName: String,
    userSign: String,
    partnerSign: String,
    reading: CompatibilityReading,
    onShowReport: () -> Unit,
    onStartOver: (() -> Unit)?,
    onAskAboutMatch: (() -> Unit)? = null,
    moons: Pair<com.orbitara.astrology.data.BirthMoon, com.orbitara.astrology.data.BirthMoon>? = null,
) {
    val c = rememberTodayColors()
    val love = rememberLovePalette(c)
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion
    var showShareStudio by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (showShareStudio) com.orbitara.astrology.ui.components.ShareStudio(
        title = "This is so us", subtitle = "Send it to your partner. Ask what they think.",
        // A curiosity message: who checked, the real score, and a reason to tap the link.
        cardType = "synastry_story",
        caption = run {
            val who = userName.trim().substringBefore(' ').takeIf { it.isNotBlank() && !it.equals("Me", true) }
            "${who ?: "I"} explored our chart patterns on Orbitara. " +
                "See what draws us together and how we handle our differences."
        },
        renderKey = listOf(userName, partnerName, userSign, partnerSign, reading),
        onDismiss = {
            showShareStudio = false
            // Just shared their match: a happy moment, after the share, never during it.
            com.orbitara.astrology.utils.ReviewPrompter.requestReview(context, "compatibility_shared")
        }, allowNames = true,
        render = { names -> com.orbitara.astrology.utils.ShareCards.synastry(
            context, if (names) userName else "Me", userSign,
            if (names) partnerName else "You", partnerSign, reading.overall,
            reading.aspect, CompatibilityEngine.separationDegrees(reading.aspect),
            reading.verdict, reading.facets.map { it.label to it.score }, reading.aspectNote,
        ) },
    )

    var showStory by androidx.compose.runtime.saveable.rememberSaveable(userName, partnerName, userSign, partnerSign) { mutableStateOf(false) }
    val story = remember(userName, partnerName, userSign, partnerSign, reading) {
        com.orbitara.astrology.data.match.MatchStory.build(userName, partnerName, userSign, partnerSign, reading)
    }
    var openFacet by androidx.compose.runtime.saveable.rememberSaveable(userName, partnerName, userSign, partnerSign) { mutableStateOf<String?>(null) }
    reading.facets.firstOrNull { it.label == openFacet }?.let { facet ->
        MatchFacetReader(facet = facet, story = story, onClose = { openFacet = null })
    }
    if (showStory && story != null) MatchStoryReader(
        story = story,
        onClose = { showStory = false },
        onReport = { showStory = false; onShowReport() },
    )

    val insight = remember(reading.aspect) { CompatibilityPoetry.aspectNarrative(reading.aspect) }
    val friendlyLine = remember(userName, partnerName, userSign, partnerSign, reading.overall) {
        friendlyLineFor(reading.overall, userName, partnerName, userSign, partnerSign)
    }
    // Bars come straight from the engine's facets; nothing is drawn if it gave none.
    val facets = reading.facets.filter { it.label.isNotBlank() }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            DataInfoButton(info = DataInfos.compatibility)
        }

        MatchPair(
            yourSign = userSign,
            theirSign = partnerSign,
            yourName = userName.trim().substringBefore(' ').ifBlank { "You" },
            theirName = partnerName.trim().substringBefore(' ').ifBlank { "Them" },
        )

        if (story != null) {
            Spacer(Modifier.height(24.dp))
            ReadMoreRow(
                minutes = story.minutes,
                description = "A free reading of your attraction, communication and the patterns you share",
                featured = true,
            ) {
                haptic.play(HapticFeedbackType.Selection)
                showStory = true
            }
        }

        Spacer(Modifier.height(28.dp))

        Text(
            text = friendlyLine,
            style = TextStyle(
                fontFamily = OrbitaraSerifFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 24.sp,
                lineHeight = 30.sp,
            ),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 12.dp),
        )

        Spacer(Modifier.height(24.dp))
        MatchScore(score = reading.overall, animate = !reduceMotion)

        if (facets.isNotEmpty()) {
            Spacer(Modifier.height(36.dp))
            Column(
                verticalArrangement = Arrangement.spacedBy(22.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            ) {
                facets.forEach { facet ->
                    // Each number opens its long read.
                    Box(Modifier.fillMaxWidth().iosPressable(hapticType = HapticFeedbackType.Selection) { openFacet = facet.label }) {
                        SoftFacetBar(facet = facet, c = c, love = love, animate = !reduceMotion)
                    }
                }
            }
        }

        Spacer(Modifier.height(36.dp))

        Text(text = insight, style = TodayBody, color = c.ink, modifier = Modifier.fillMaxWidth())

        moons?.let { (yours, theirs) ->
            TwoMoons(
                yourName = userName.trim().substringBefore(' ').ifBlank { "You" },
                theirName = partnerName.trim().substringBefore(' ').ifBlank { "Them" },
                yours = yours,
                theirs = theirs,
                modifier = Modifier.padding(top = 32.dp, bottom = 8.dp),
            )
        }

        if (onAskAboutMatch != null) {
            Spacer(Modifier.height(18.dp))
            com.orbitara.astrology.ui.home.today.TodaySecondaryPill("Ask about this match", onClick = onAskAboutMatch, modifier = Modifier.fillMaxWidth())
        }

        Spacer(Modifier.height(26.dp))
            FoldedReportCard(
            you = story?.you ?: "You",
            them = story?.them ?: partnerName.trim().ifBlank { "Your person" },
            cta = "Read the free report preview",
            note = "Read the first pages before you decide",
            onUnlock = { haptic.play(HapticFeedbackType.Medium); onShowReport() },
        )

        Spacer(Modifier.height(22.dp))

        com.orbitara.astrology.ui.components.ShareMomentCard(
            title = "Send them your chemistry",
            body = "The best part is their reaction. Share your result and ask: does this feel like us?",
            action = "Make a card for my partner",
            onClick = { haptic.play(HapticFeedbackType.Medium); showShareStudio = true },
        )

        if (onStartOver != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Try someone else",
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 15.sp,
                ),
                color = c.inkSecondary,
                modifier = Modifier
                    .iosPressable(hapticType = HapticFeedbackType.Selection) { onStartOver() }
                    .padding(12.dp),
            )
        }

        Spacer(Modifier.height(FloatingNavClearance + com.orbitara.astrology.ui.main.mainDockExtraHeight()))
    }
}

// ── Heart ring ───────────────────────────────────────────────────────────────────────────

/** Classic parametric heart, traced from the top dip so the ring fills clockwise. */
private fun heartPath(width: Float, height: Float, inset: Float): Path {
    val steps = 160
    val xs = FloatArray(steps + 1)
    val ys = FloatArray(steps + 1)
    for (i in 0..steps) {
        val t = 2.0 * PI * i / steps
        val s = sin(t)
        xs[i] = (16.0 * s * s * s).toFloat()
        ys[i] = -(13.0 * cos(t) - 5.0 * cos(2 * t) - 2.0 * cos(3 * t) - cos(4 * t)).toFloat()
    }
    val minX = -16f
    val maxX = 16f
    val minY = ys.min()
    val maxY = ys.max()
    val w = width - inset * 2
    val h = height - inset * 2
    val scale = minOf(w / (maxX - minX), h / (maxY - minY))
    val offX = inset + (w - (maxX - minX) * scale) / 2f
    val offY = inset + (h - (maxY - minY) * scale) / 2f
    return Path().apply {
        for (i in 0..steps) {
            val x = offX + (xs[i] - minX) * scale
            val y = offY + (ys[i] - minY) * scale
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

// ── The two of them ──────────────────────────────────────────────────────────────────────

// ── Breakdown ────────────────────────────────────────────────────────────────────────────

@Composable
private fun SoftFacetBar(
    facet: CompatibilityFacet,
    c: TodayColors,
    love: LovePalette,
    animate: Boolean,
) {
    val fraction by animateFloatAsState(
        targetValue = facet.score.coerceIn(0, 100) / 100f,
        animationSpec = if (animate) tween(1000, easing = FastOutSlowInEasing) else tween(0),
        label = "facet_${facet.label}",
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(
                text = friendlyFacetLabel(facet.label),
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                ),
                color = c.ink,
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = facetLine(facet.label, facet.score),
                style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 13.sp),
                color = c.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${facet.score}%",
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                ),
                color = c.inkSecondary,
            )
        }
        Spacer(Modifier.height(10.dp))
        ScoreLine(fraction, Modifier.fillMaxWidth())
    }
}

/** A hairline from nothing to whole, with the gold drawn along it as far as the score. */
@Composable
private fun ScoreLine(fraction: Float, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    androidx.compose.foundation.Canvas(modifier.height(8.dp)) {
        val y = size.height / 2f
        val end = size.width * fraction.coerceIn(0f, 1f)
        drawLine(c.hairline, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(size.width, y), 1.dp.toPx())
        drawLine(c.gold, androidx.compose.ui.geometry.Offset(0f, y), androidx.compose.ui.geometry.Offset(end, y), 1.6.dp.toPx())
        drawCircle(c.gold, 3.dp.toPx(), androidx.compose.ui.geometry.Offset(end, y))
    }
}

/** The one number, large and quiet, counting up once. */
@Composable
private fun MatchScore(score: Int, animate: Boolean) {
    val c = rememberTodayColors()
    val shown = remember(score) { androidx.compose.animation.core.Animatable(if (animate) 0f else score.toFloat()) }
    androidx.compose.runtime.LaunchedEffect(score, animate) {
        if (animate) shown.animateTo(score.toFloat(), tween(1800, easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 0.61f, 0.2f, 1f)))
        else shown.snapTo(score.toFloat())
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clearAndSetSemantics { contentDescription = "$score out of 100" },
    ) {
        Text(
            "${shown.value.toInt()}",
            style = com.orbitara.astrology.theme.OrbitaraTitle.copy(fontSize = 72.sp, lineHeight = 78.sp, fontFeatureSettings = "lnum, tnum"),
            color = c.gold,
        )
        Text("out of 100", style = TodayCaption, color = c.inkSecondary)
    }
}

private fun friendlyFacetLabel(label: String): String = when (label.lowercase()) {
    "communication" -> "Talk"
    "longevity" -> "Long run"
    else -> label
}

/** One short line per facet, keyed off the engine's own score for that facet. */
private fun facetLine(label: String, score: Int): String {
    val band = when {
        score >= 80 -> 2
        score >= 65 -> 1
        else -> 0
    }
    val lines = when (label.lowercase()) {
        "passion" -> listOf("Warmth over fireworks", "A sweet spark", "Real chemistry")
        "trust" -> listOf("Say the kind thing out loud", "Earned and kept", "Easy to lean on")
        "communication" -> listOf("Go slow, ask more", "Easy when it's calm", "You just get it")
        "longevity" -> listOf("Chosen day by day", "Can go the distance", "Built to last")
        else -> listOf("Room to grow", "Good together", "A lovely fit")
    }
    return lines[band]
}

// ── Friendly lines ───────────────────────────────────────────────────────────────────────

private val LinesLow = listOf(
    "Different rhythms, same dance floor.",
    "Not always easy, never boring.",
    "A little patience goes a long way here.",
    "Opposites with lots to teach each other.",
    "Love that grows with a bit of effort.",
    "You'll keep each other on your toes.",
)

private val LinesMid = listOf(
    "A sweet match with room to grow.",
    "Good bones. Just add kindness.",
    "You two balance each other out.",
    "Some sparks, some learning curves.",
    "A slow bloom worth waiting for.",
    "Comfy now, cosier with time.",
)

private val LinesGood = listOf(
    "You two just click.",
    "Easy laughs and warm hearts.",
    "A lovely fit, with a little spice.",
    "Plenty of chemistry to go around.",
    "The kind of pair friends root for.",
    "Cosy, curious and good together.",
)

private val LinesHigh = listOf(
    "Made for each other, nearly literally.",
    "A rare and beautiful match.",
    "Your hearts speak the same language.",
    "This one feels like home.",
    "Sparks and softness, all in one.",
    "Honestly? You two are adorable.",
)

/**
 * Same pair, same line, every time. Names are normalised and sorted so it does not matter
 * who checks whom; [String.hashCode] is specified by the JVM, so it is stable across runs.
 */
private fun friendlyLineFor(
    score: Int,
    userName: String,
    partnerName: String,
    userSign: String,
    partnerSign: String,
): String {
    val pool = when {
        score <= 40 -> LinesLow
        score <= 60 -> LinesMid
        score <= 80 -> LinesGood
        else -> LinesHigh
    }
    val a = "${userName.trim().lowercase()}|${userSign.lowercase()}"
    val b = "${partnerName.trim().lowercase()}|${partnerSign.lowercase()}"
    val key = listOf(a, b).sorted().joinToString("&")
    return pool[Math.floorMod(key.hashCode(), pool.size)]
}
