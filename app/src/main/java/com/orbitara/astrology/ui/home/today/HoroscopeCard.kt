package com.orbitara.astrology.ui.home.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import kotlin.math.roundToInt
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.blur
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.ui.components.DataInfoButton
import com.orbitara.astrology.ui.components.DataInfos
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.components.sheetMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

/**
 * Today's reading for the user's sign — the hero of Home.
 *
 * Collapsed: headline, the complete short reading, and the receipt (the placement the reading came
 * from). A separate details button opens the rest in place — no sheet, no navigation — so the reading never leaves the
 * surface it started on.
 *
 * [reading] null means still loading: skeleton lines hold the exact shape of the content so
 * nothing below the card jumps when it arrives.
 */
@Composable
fun HoroscopeCard(
    signName: String,
    dateLabel: String,
    reading: CosmicOracleManager.DailyHoroscopeResult?,
    modifier: Modifier = Modifier,
    onShare: (() -> Unit)? = null,
    onShareStory: (() -> Unit)? = null,
    date: java.time.LocalDate = java.time.LocalDate.now(),
    /** Which of their signs today is read by; the info button explains that sign. */
    basis: com.orbitara.astrology.data.DailyReadingBasis = com.orbitara.astrology.data.DailyReadingBasis.SUN,
    /**
     * The reading the practical picks come from (see DailyReadingSelection.picksSign), so they
     * stay the same when the reader switches between Sun, Moon and Rising.
     */
    picksFrom: CosmicOracleManager.DailyHoroscopeResult? = reading,
    /**
     * How long the Moon behind this reading stays where it is ("In Virgo until 4:12 PM tomorrow,
     * then Libra."), when the reading rests on the Moon. It follows the reason on the same line.
     */
    moonWindow: String? = null,
    firstName: String = "",
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    var expanded by rememberSaveable(dateLabel) { mutableStateOf(false) }
    // Open type on the canvas, not a card: the reading is the page.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = if (motion.reduceMotion) snap() else spring(dampingRatio = 1f, stiffness = 220f),
            ),
    ) {
        // The row is as tall as the eyebrow type, not the 48dp info target, so "Today" sits a
        // fixed, tight distance under the greeting; the target overflows the row symmetrically
        // and keeps its full touch size.
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (basis == com.orbitara.astrology.data.DailyReadingBasis.SUN) "$signName Sun · $dateLabel" else "$signName, today",
                style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 23.sp),
                color = c.inkSecondary,
                modifier = Modifier.weight(1f),
            )
            BasisInfoButton(basis, signName, Modifier.offset(x = 14.dp).requiredSize(48.dp))
        }
        Spacer(Modifier.height(16.dp))

        if (reading == null) {
            SkeletonLines(lines = 2, lastLineFraction = 0.55f, lineHeight = 22)
            Spacer(Modifier.height(18.dp))
            SkeletonLines(lines = 4)
            return@Column
        }

        if (reading.isGeneralGuidance) {
            TodayEyebrow(if (reading.why.isBlank()) "Daily reflection" else "On-device reading")
            Spacer(Modifier.height(12.dp))
        } else if (reading.focus.isNotBlank()) {
            TodayEyebrow(reading.focus)
            Spacer(Modifier.height(12.dp))
        }
        val headline = reading.headline.ifBlank { reading.focus }.ifBlank { "Your day, read from the sky" }
        // 40, not 44: at 44 a line like "Say the thing you keep" broke after "you" and left the
        // right side empty; the headline now runs to the margin.
        Text(
            text = headline,
            style = OrbitaraHeroHeadline.copy(fontSize = 40.sp, lineHeight = 44.sp, letterSpacing = (-0.5).sp),
            color = c.ink,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(20.dp))
        // Short readings are complete on arrival; older long readings expand by paragraph.
        val paragraphs = remember(reading.text) { com.orbitara.astrology.theme.readingParagraphs(reading.text) }
        val shortReading = remember(reading.text) { com.orbitara.astrology.data.DailyReadingPresentation.isShort(reading.text) }
        // The Rising reading is part of Pro (owner, Nov 30 2026): a free reader sees its first half and
        // the rest blurred, with one way in. Sun and Moon stay free and whole.
        val isPro by com.orbitara.astrology.data.SubscriptionManager.isPremiumUser
        val risingLocked = basis == com.orbitara.astrology.data.DailyReadingBasis.RISING && !isPro && !reading.isGeneralGuidance
        if (risingLocked) {
            val (open, rest) = remember(reading.text) { halfReading(paragraphs.joinToString("\n\n")) }
            Text(text = open, style = TodayReading, color = c.ink)
            if (rest.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                LockedRest(rest)
                Text(
                    text = "Read the rest with Pro",
                    style = TodayCaption.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    color = c.gold,
                    modifier = Modifier.heightIn(min = 48.dp)
                        .pressable(role = Role.Button, onClick = {
                            com.orbitara.astrology.data.SubscriptionManager.showPaywall(
                                com.orbitara.astrology.data.PaywallContext.FeatureGate("Rising reading"),
                            )
                        })
                        .padding(vertical = 14.dp),
                )
            }
        } else paragraphs.forEachIndexed { i, para ->
            if (i == 0 || expanded || shortReading || reading.isGeneralGuidance) {
                if (i > 0) Spacer(Modifier.height(14.dp))
                val text = if (i == 0 && !reading.isGeneralGuidance &&
                    basis == com.orbitara.astrology.data.DailyReadingBasis.SUN) {
                    com.orbitara.astrology.data.dailySunOpening(reading.sunLead, firstName, reading.focus) + " " + para
                } else para
                Text(text = text, style = TodayReading, color = if (i == 0) c.ink else c.inkSecondary)
            }
        }

        if (reading.why.isNotBlank()) {
            Spacer(Modifier.height(16.dp))
            ReceiptLine(text = listOfNotNull(reading.why.trim(), moonWindow).joinToString(" "))
        }

        val picks = picksFrom?.takeUnless { it.isGeneralGuidance }

        // The day at a glance, on the first screen rather than behind "More for today": the five
        // areas from the day's real sky, then mood and number, then what to wear, carry and try.
        val glance = reading.categoryScores
        if (glance.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            TodayHairline()
            Spacer(Modifier.height(18.dp))
            TodayEyebrow("Today at a glance")
            Spacer(Modifier.height(14.dp))
            TodayAtAGlance(scores = glance, signName = signName, why = reading.why, todo = reading.todo)
        }
        if (picks != null) DayStats(picks, date)
        if (picks != null) DailyPicks(picks, date)

        if (!reading.isGeneralGuidance && onShareStory != null) {
            Spacer(Modifier.height(22.dp))
            TodaySecondaryPill(text = "Share today's card", onClick = onShareStory)
        }

        if (reading.isGeneralGuidance && picks == null) return@Column
        Spacer(Modifier.height(18.dp))
        Text(
            text = if (expanded) "Show less" else "More for today",
            style = TodayCaption.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = c.gold,
            modifier = Modifier.heightIn(min = 48.dp)
                .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
                .pressable(role = Role.Button, onClick = { expanded = !expanded })
                .padding(vertical = 14.dp),
        )

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(260, delayMillis = 60)) + expandVertically(),
            exit = fadeOut(tween(160)) + shrinkVertically(),
        ) {
            ReadingDetails(
                picks,
                onShare = onShare?.takeIf { !reading.isGeneralGuidance },
                date = date,
            )
        }
    }
}

@Composable
private fun DailyPicks(reading: CosmicOracleManager.DailyHoroscopeResult, date: java.time.LocalDate) {
    val c = rememberTodayColors()
    val picks = remember(reading.luckyColor, reading.embrace, reading.release, date) {
        com.orbitara.astrology.data.DailyReadingPresentation.picks(reading.luckyColor, reading.embrace, reading.release, date)
    }
    // Wear and Carry both come from the day's ruling planet; tapping either says why.
    var whyLabel by remember { mutableStateOf<String?>(null) }
    whyLabel?.let { label ->
        val (title, body) = if (label == "Carry") com.orbitara.astrology.data.LuckyWhy.carry(date)
            else com.orbitara.astrology.data.LuckyWhy.colour(reading.luckyColor, date)
        com.orbitara.astrology.ui.components.DataInfoSheet(
            info = com.orbitara.astrology.ui.components.DataInfo(title, body),
            onDismiss = { whyLabel = null },
            eyebrow = "Weekday tradition",
        )
    }
    if (picks.isNotEmpty()) {
        Spacer(Modifier.height(22.dp))
        TodayHairline()
        picks.forEach { pick ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .then(if (pick.label == "Wear" || pick.label == "Carry") Modifier.pressable(role = Role.Button) { whyLabel = pick.label } else Modifier)
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(pick.label, style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 18.sp),
                    color = c.gold, modifier = Modifier.weight(0.32f))
                Text(pick.value.replaceFirstChar { it.uppercase() }, style = com.orbitara.astrology.theme.OrbitaraTitle,
                    color = c.ink, modifier = Modifier.weight(0.68f))
            }
        }
        TodayHairline()
    }
}

/**
 * Mood and number side by side, read at a glance. Tapping the number says why it is today's.
 */
@Composable
private fun DayStats(reading: CosmicOracleManager.DailyHoroscopeResult, date: java.time.LocalDate) {
    val c = rememberTodayColors()
    val stats = buildList {
        reading.mood.trim().takeIf(String::isNotEmpty)?.let { add("Mood" to it.replaceFirstChar { ch -> ch.uppercase() }) }
        reading.luckyNumber.takeIf { it > 0 }?.let { add("Number" to it.toString()) }
    }
    if (stats.isEmpty()) return
    var luckyWhy by remember { mutableStateOf<Pair<String, String>?>(null) }
    luckyWhy?.let { (title, body) ->
        com.orbitara.astrology.ui.components.DataInfoSheet(
            info = com.orbitara.astrology.ui.components.DataInfo(title, body),
            onDismiss = { luckyWhy = null },
            eyebrow = "Today's extras",
            footer = {
                Spacer(Modifier.height(8.dp))
                com.orbitara.astrology.ui.components.ReadableLink(
                    com.orbitara.astrology.data.LuckyWhy.lordOf(date).readableId,
                )
            },
        )
    }
    Spacer(Modifier.height(22.dp))
    TodayHairline()
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        stats.forEach { (label, value) ->
            val why = if (label == "Number") value.toIntOrNull()?.let { com.orbitara.astrology.data.LuckyWhy.number(it, date) } else null
            Column(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .then(if (why != null) Modifier.pressable(role = Role.Button) { luckyWhy = why } else Modifier),
            ) {
                TodayEyebrow(label, color = c.inkMuted)
                Spacer(Modifier.height(6.dp))
                Text(value, style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp), color = c.ink)
            }
        }
    }
}

/**
 * The line that makes the reading checkable: which placement it came from. Marked with a tiny
 * orbit rather than an icon-font glyph, so it looks the same on every Android skin.
 */
@Composable
internal fun ReceiptLine(text: String) {
    val c = rememberTodayColors()
    Row(verticalAlignment = Alignment.Top) {
        Canvas(
            modifier = Modifier
                .padding(top = 3.dp)
                .size(13.dp),
        ) {
            val r = size.minDimension / 2f
            drawCircle(c.gold.copy(alpha = 0.55f), radius = r - 0.6.dp.toPx(), style = Stroke(width = 1.dp.toPx()))
            drawCircle(c.gold, radius = 2.dp.toPx(), center = Offset(size.width * 0.82f, size.height * 0.28f))
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 21.sp),
            color = c.inkSecondary,
        )
    }
}

/**
 * One thing to do, with "Mark done": a soft haptic, the line written to the journal, and the
 * link quietly becoming "Done, in your journal". Remembered for the day.
 */
@Composable
internal fun DoTodayItem(text: String, key: String) {
    val c = rememberTodayColors()
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = com.orbitara.astrology.utils.rememberHapticFeedback()
    var done by remember(key) { mutableStateOf(com.orbitara.astrology.data.DailyPractice.isDone(context, key)) }
    Column(Modifier.fillMaxWidth()) {
        // A sentence to read, so it is set in the reading face like the rest of the page.
        Text(
            text,
            style = TodayReading,
            color = if (done) c.inkMuted else c.ink,
        )
        Text(
            if (done) "Done, in your journal" else "Mark done",
            style = TodayCaption.copy(fontSize = 15.sp),
            color = if (done) c.inkMuted else c.gold,
            modifier = Modifier
                .heightIn(min = 40.dp)
                .pressable(enabled = !done) {
                    haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Success)
                    com.orbitara.astrology.data.DailyPractice.markDone(context, key, text)
                    done = true
                    // A small thing done is a good moment; the prompter's own limits keep it rare.
                    com.orbitara.astrology.utils.ReviewPrompter.requestReview(context, "practice_done")
                    com.orbitara.astrology.ui.components.OrbitaraToastController.showSuccess(
                        "Logged to your journal", "One small thing, done today.",
                    )
                }
                .padding(top = 6.dp, bottom = 4.dp),
        )
    }
}

@Composable
private fun ReadingDetails(
    reading: CosmicOracleManager.DailyHoroscopeResult?,
    onShare: (() -> Unit)?,
    date: java.time.LocalDate,
) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(22.dp))
        TodayHairline()

        // One thing, and only one: the reading's own suggestion, or today's small practice when
        // the reading has none. Marking it done writes it to the journal.
        if (reading != null) {
            val context = androidx.compose.ui.platform.LocalContext.current
            val practice = remember(date) { com.orbitara.astrology.data.DailyPractice.forToday(context) }
            Spacer(Modifier.height(20.dp))
            TodayEyebrow("One thing to do")
            Spacer(Modifier.height(12.dp))
            if (reading.todo.isNotBlank()) DoTodayItem(text = reading.todo, key = "reading")
            else DoTodayItem(text = practice, key = "practice")
        }

        // A quiet word, not a second pill: "Share today's card" above is the card's one button.
        if (onShare != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Share today's reading",
                style = TodayCaption.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = c.inkSecondary,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .pressable(role = Role.Button, onClick = onShare)
                    .padding(vertical = 14.dp),
            )
        }
    }
}

@Composable
private fun TendencyColumn(title: String, items: List<String>, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Column(modifier) {
        TodayEyebrow(title, color = c.inkMuted)
        Spacer(Modifier.height(10.dp))
        items.take(3).forEach { item ->
            Text(
                text = item.replaceFirstChar { it.uppercase() },
                style = TodayBody.copy(fontSize = 15.sp, lineHeight = 24.sp),
                color = c.ink,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
    }
}

/** The five life areas shown on Home, keyed by the names the server scores them under. */
private val GLANCE_AREAS = listOf(
    "relationship" to "Love",
    "career" to "Work",
    "finances" to "Money",
    "health" to "Health",
    "mind" to "Mind",
)

/**
 * The server scores each area from the day's real transits on 0.12..0.96 (its clamp in
 * scoresForSign). Shown raw, a quiet day read as 23%, which people take as a verdict on their
 * day. Mapped straight onto 65..98, every ordinary day sat in the 80s and the five bars looked
 * the same. The display now spreads each day's five scores around that day's own average (the
 * same order, the gaps widened) onto 45..98, so the strongest and the weakest areas of the day
 * are plain to see, and it still moves only when the sky does.
 */
internal object TodayScoreScale {
    private const val RAW_MIN = 0.12f
    private const val RAW_MAX = 0.96f
    const val DISPLAY_MIN = 45
    const val DISPLAY_MAX = 98
    private const val SPREAD = 2.2f

    fun display(raw: Float): Int {
        val t = ((raw - RAW_MIN) / (RAW_MAX - RAW_MIN)).coerceIn(0f, 1f)
        return (DISPLAY_MIN + t * (DISPLAY_MAX - DISPLAY_MIN)).roundToInt()
    }

    /** The day's areas together: each pushed away from the day's average, order unchanged. */
    fun displayAll(scores: Map<String, Float>): Map<String, Int> {
        if (scores.isEmpty()) return emptyMap()
        val mean = scores.values.average().toFloat()
        return scores.mapValues { (_, raw) ->
            display((mean + (raw - mean) * SPREAD).coerceIn(RAW_MIN, RAW_MAX))
        }
    }
}

/**
 * Today at a glance: five percentages from the shared reading, each with a thin bar that grows
 * in once. Tapping any bar opens "What moves this today".
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun TodayAtAGlance(
    scores: Map<String, Float>,
    signName: String = "",
    why: String = "",
    todo: String = "",
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    // Display percent (45..98), spread around the day's own average; the bar fills to it.
    val shown = remember(scores) { TodayScoreScale.displayAll(scores.filterKeys { k -> GLANCE_AREAS.any { it.first == k } }) }
    val items = GLANCE_AREAS.mapNotNull { (key, label) ->
        shown[key]?.let { Triple(key, label, it / 100f) }
    }
    if (items.isEmpty()) return

    var selectedDriver by remember { mutableStateOf<com.orbitara.astrology.data.LocalEnergyScores.AreaDriver?>(null) }

    val grow = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!motion.reduceMotion) {
            grow.animateTo(1f, tween(1000, delayMillis = 250, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {
                contentDescription = "Today at a glance: " +
                    items.joinToString { "${it.second} ${(it.third * 100).roundToInt()} percent" }
            },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items.forEach { (key, label, value) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(8.dp))
                    .pressable(scaleTo = 0.96f, haptic = HapticFeedbackType.Light) {
                        // The sheet repeats the number on the bar the reader just tapped.
                        selectedDriver = com.orbitara.astrology.data.LocalEnergyScores.driverForCategory(
                            categoryKey = key,
                            signName = signName,
                            fallbackWhy = why,
                            fallbackTodo = todo,
                        ).copy(scorePercent = (value * 100).roundToInt())
                    }
                    .padding(vertical = 4.dp),
            ) {
                Text(
                    text = "${(value * 100).roundToInt()}%",
                    style = TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                    color = c.ink,
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(c.inkMuted.copy(alpha = 0.18f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(value * grow.value)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(TodayPalette.area(label, c.isDark)),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(label, style = TodayCaption.copy(fontSize = 12.sp), color = c.inkMuted)
            }
        }
    }

    selectedDriver?.let { driver ->
        androidx.compose.material3.ModalBottomSheet(
            contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
            dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle(roomy = true) },
            onDismissRequest = { selectedDriver = null },
            containerColor = com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .sheetMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 36.dp),
            ) {
                TodayEyebrow("What moves this today")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${driver.areaLabel} · ${driver.scorePercent}%",
                    style = OrbitaraHeroHeadline.copy(fontSize = 30.sp, lineHeight = 36.sp),
                    color = c.ink,
                )
                Spacer(Modifier.height(16.dp))
                TodayHairline()
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "THE TRANSIT BEHIND THIS",
                    style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.3.sp),
                    color = c.gold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = driver.explanation,
                    style = TodayBody,
                    color = c.ink,
                )

                Spacer(Modifier.height(20.dp))
                TodayHairline()
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "ONE THING TO DO TODAY",
                    style = TodayCaption.copy(fontSize = 12.sp, letterSpacing = 1.3.sp),
                    color = c.gold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = driver.action,
                    style = TodayBody,
                    color = c.ink,
                )

                Spacer(Modifier.height(26.dp))
                TodaySecondaryPill(
                    text = "Done",
                    onClick = { selectedDriver = null },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** "Lean into  Listen to a friend · Offer help · Be patient", in serif, the label in gold italic. */
@Composable
private fun TendencyLine(label: String, items: List<String>) {
    val c = rememberTodayColors()
    val list = items.filter { it.isNotBlank() }.take(3)
    if (list.isEmpty()) return
    Text(
        text = androidx.compose.ui.text.buildAnnotatedString {
            pushStyle(androidx.compose.ui.text.SpanStyle(color = c.gold, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
            append(label)
            pop()
            append("   ")
            append(list.joinToString("  ·  ") { it.replace(" ", "\u00A0") })
        },
        style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 18.sp, lineHeight = 26.sp),
        color = c.ink,
    )
}


/**
 * What the sign behind today's reading is, the way a friend who knows astrology would explain
 * it: what it is, what it shows, how often it moves, and why read the day by it. Then how the
 * reading itself is made, and the full guide in the Library. Sky facts only: the Sun spends
 * about a month in a sign, the Moon two to two and a half days, the rising sign about two hours.
 */
internal fun basisNote(basis: com.orbitara.astrology.data.DailyReadingBasis, sign: String): Pair<String, List<Pair<String, String>>> =
    when (basis) {
        com.orbitara.astrology.data.DailyReadingBasis.SUN -> "Your Sun sign, $sign" to listOf(
            "What it is" to "The sign the Sun was moving through on the day you were born. It is the sign most people know, because the Sun spends about a month in each one: the dates printed beside every horoscope.",
            "What it shows" to "Your direction. What you are building, what makes you feel most like yourself, where you want to be seen. Think of it as the character you grow into over a lifetime.",
            "How often it changes" to "About once a month, through all twelve signs in a year. Everyone born in the same few weeks shares it, which is why your Moon and Rising are what make a reading yours.",
            "Reading today by it" to "Best for the big picture: work, choices and how you want to show up today.",
        )
        com.orbitara.astrology.data.DailyReadingBasis.MOON -> "Your Moon sign, $sign" to listOf(
            "What it is" to "The sign the Moon was in when you were born. The Moon is the fastest mover in the sky, so it tells apart people born only days apart.",
            "What it shows" to "Your inner weather. What you need to feel safe, how you react before you think, what home means to you. The you that only close people see.",
            "How often it changes" to "Every two to two and a half days. On some birthdays it changed sign during the day, which is why your birth time matters for it.",
            "Reading today by it" to "Best for moods, love and family: how today will feel, more than what it holds. What to wear, try and do stays the same whichever sign you read by.",
        )
        com.orbitara.astrology.data.DailyReadingBasis.RISING -> "Your Rising sign, $sign" to listOf(
            "What it is" to "The sign coming up over the eastern horizon at the minute and place you were born, also called the Ascendant. It also sets where the twelve houses of your chart begin.",
            "What it shows" to "How you meet the world: first impressions, your manner and style, how a new room reads you. The front door to the rest of your chart.",
            "How often it changes" to "Roughly every two hours, so it needs an accurate birth time. Two people born on the same day in the same city can rise in different signs.",
            "Reading today by it" to "Many astrologers read the day by the rising sign, because it lines today's sky up with your houses: the parts of life it actually touches. What to wear, try and do stays the same whichever sign you read by.",
        )
    }

@Composable
private fun BasisInfoButton(
    basis: com.orbitara.astrology.data.DailyReadingBasis,
    sign: String,
    modifier: Modifier = Modifier,
) {
    var showSheet by rememberSaveable { mutableStateOf(false) }
    var showGuide by rememberSaveable { mutableStateOf(false) }
    val c = rememberTodayColors()
    androidx.compose.material3.IconButton(onClick = { showSheet = true }, modifier = modifier.size(48.dp)) {
        androidx.compose.material3.Icon(
            imageVector = com.orbitara.astrology.ui.components.OrbitaraIcons.Info,
            contentDescription = "About your ${basis.label} sign",
            tint = c.inkSecondary,
            modifier = Modifier.size(18.dp),
        )
    }
    if (showSheet) {
        val (title, parts) = basisNote(basis, sign)
        com.orbitara.astrology.ui.components.DataInfoSheet(
            info = com.orbitara.astrology.ui.components.DataInfo(title = title, body = ""),
            eyebrow = "Reading by your ${basis.label}",
            onDismiss = { showSheet = false },
        ) {
            parts.forEach { (label, body) ->
                Spacer(Modifier.height(14.dp))
                Text(label, style = TodayCaption.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
                Spacer(Modifier.height(4.dp))
                Text(body, style = com.orbitara.astrology.theme.ReadingTypography.Body.copy(fontSize = 16.sp, lineHeight = 25.sp), color = c.inkSecondary)
            }
            Spacer(Modifier.height(22.dp))
            TodayHairline()
            Spacer(Modifier.height(16.dp))
            Text("How today's reading is made", style = TodayCaption.copy(fontWeight = FontWeight.SemiBold), color = c.ink)
            Spacer(Modifier.height(4.dp))
            Text(DataInfos.dailyHoroscope.body, style = TodayCaption.copy(fontSize = 15.sp, lineHeight = 22.sp), color = c.inkMuted)
            Spacer(Modifier.height(18.dp))
            Text(
                "Sun, Moon and Rising, the full guide",
                style = TodayCaption.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = c.gold,
                modifier = Modifier.heightIn(min = 44.dp).pressable(onClick = { showGuide = true }).padding(vertical = 12.dp),
            )
        }
    }
    if (showGuide) {
        com.orbitara.astrology.ui.components.ReadableDialog(startId = "guide_sun_moon_rising", onDismiss = { showGuide = false })
    }
}

/** The first half of a reading, cut at the sentence nearest the middle, and the rest. */
internal fun halfReading(text: String): Pair<String, String> {
    val clean = text.trim()
    val sentences = Regex("""(?<=[.!?])\s+""").split(clean).filter { it.isNotBlank() }
    if (sentences.size < 2) return clean to ""
    var count = 0
    val target = clean.length / 2
    var cut = 1
    for ((i, s) in sentences.withIndex()) {
        count += s.length + 1
        if (count >= target) { cut = (i + 1).coerceIn(1, sentences.size - 1); break }
    }
    return sentences.take(cut).joinToString(" ") to sentences.drop(cut).joinToString(" ")
}

/**
 * The hidden half: blurred on Android 12 and newer, plain placeholder lines before that (blur
 * does not exist there, and the words must not be readable). Never read out by a screen reader.
 */
@Composable
private fun LockedRest(rest: String) {
    val c = rememberTodayColors()
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
        Text(
            text = rest,
            style = TodayReading,
            color = c.inkSecondary,
            maxLines = 4,
            modifier = Modifier
                .blur(7.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
                .clearAndSetSemantics { contentDescription = "The rest of your Rising reading is part of Pro" },
        )
    } else {
        Column(
            Modifier.clearAndSetSemantics { contentDescription = "The rest of your Rising reading is part of Pro" },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            listOf(1f, 0.92f, 0.96f, 0.6f).forEach { w ->
                Box(Modifier.fillMaxWidth(w).height(10.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(5.dp)).background(c.ink.copy(alpha = 0.08f)))
            }
        }
    }
}
