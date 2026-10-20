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

/**
 * Today's reading for the user's sign — the hero of Home.
 *
 * Collapsed: headline, the first four lines, and the receipt (the placement the reading came
 * from). That is the whole daily ritual for someone with ten seconds. Tapping anywhere on the
 * card opens the rest in place — no sheet, no navigation — so the reading never leaves the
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
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    var expanded by rememberSaveable(dateLabel) { mutableStateOf(false) }
    val chevron by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (motion.reduceMotion) snap() else spring(dampingRatio = 0.85f, stiffness = 300f),
        label = "reading_chevron",
    )

    val interactive = reading != null
    // Open type on the canvas, not a card: the reading is the page.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (interactive) {
                    Modifier
                        .pressable(
                            scaleTo = 0.985f,
                            haptic = HapticFeedbackType.Light,
                            role = Role.Button,
                            onClick = { expanded = !expanded },
                        )
                        .semantics { stateDescription = if (expanded) "Full reading shown" else "Summary shown" }
                } else {
                    Modifier
                },
            )
            .animateContentSize(
                animationSpec = if (motion.reduceMotion) snap() else spring(dampingRatio = 0.9f, stiffness = 220f),
            ),
    ) {
        // The row is as tall as the eyebrow type, not the 48dp info target, so "Today" sits a
        // fixed, tight distance under the greeting; the target overflows the row symmetrically
        // and keeps its full touch size.
        Row(
            Modifier
                .fillMaxWidth()
                .height(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TodayEyebrow("Today · $signName", Modifier.weight(1f))
            DataInfoButton(DataInfos.dailyHoroscope, Modifier.offset(x = 14.dp).requiredSize(48.dp))
        }
        Spacer(Modifier.height(16.dp))

        if (reading == null) {
            SkeletonLines(lines = 2, lastLineFraction = 0.55f, lineHeight = 22)
            Spacer(Modifier.height(18.dp))
            SkeletonLines(lines = 4)
            return@Column
        }

        val headline = sentenceCase(reading.headline.ifBlank { reading.focus }.ifBlank { "Your day, read from the sky" })
        Text(
            text = headline,
            style = OrbitaraHeroHeadline.copy(fontSize = 44.sp, lineHeight = 49.sp, letterSpacing = (-0.6).sp),
            color = c.ink,
        )
        Spacer(Modifier.height(20.dp))
        // Whole paragraphs, never a sentence cut off mid-way: the first is the morning read,
        // the rest open with the full day.
        val paragraphs = remember(reading.text) { readingParagraphs(reading.text) }
        paragraphs.forEachIndexed { i, para ->
            if (i == 0 || expanded) {
                if (i > 0) Spacer(Modifier.height(14.dp))
                Text(text = para, style = TodayReading, color = if (i == 0) c.ink else c.inkSecondary)
            }
        }

        // Worked out on the phone, so it is true whichever reading is showing.
        Spacer(Modifier.height(22.dp))
        SkyTodayBlock(signName = signName, dateKey = dateLabel)

        // Lean into / Let go of: the two short lists people actually screenshot. Always
        // visible, set as two columns of plain type with a hairline between them.
        if (reading.embrace.isNotEmpty() || reading.release.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            TodayHairline()
            Spacer(Modifier.height(22.dp))
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                TendencyColumn("Lean into", reading.embrace, Modifier.weight(1f))
                Box(
                    Modifier
                        .padding(horizontal = 20.dp)
                        .width(0.8.dp)
                        .fillMaxHeight()
                        .background(c.hairline),
                )
                TendencyColumn("Let go of", reading.release, Modifier.weight(1f))
            }
        }

        if (!reading.isGeneralGuidance && reading.categoryScores.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            TodayAtAGlance(
                scores = reading.categoryScores,
                signName = signName,
                why = reading.why,
                todo = reading.todo,
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(260, delayMillis = 60)) + expandVertically(),
            exit = fadeOut(tween(160)) + shrinkVertically(),
        ) {
            ReadingDetails(
                reading,
                onShare = onShare?.takeIf { !reading.isGeneralGuidance },
                onShareStory = onShareStory?.takeIf { !reading.isGeneralGuidance },
            )
        }

        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = if (expanded) "Show less" else "Read the full day",
                style = TodayCaption.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                color = c.gold,
            )
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = OrbitaraIcons.ChevronDown,
                contentDescription = null,
                tint = c.gold,
                modifier = Modifier
                    .size(18.dp)
                    .graphicsLayer { rotationZ = chevron },
            )
        }
    }
}

/**
 * The line that makes the reading checkable: which placement it came from. Marked with a tiny
 * orbit rather than an icon-font glyph, so it looks the same on every Android skin.
 */
@Composable
private fun ReceiptLine(text: String) {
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
            style = TodayCaption,
            color = c.inkMuted,
        )
    }
}

private data class StatRowData(
    val label: String,
    val value: String,
)

/**
 * One thing to do, with "Mark done": a soft haptic, the line written to the journal, and the
 * link quietly becoming "Done, in your journal". Remembered for the day.
 */
@Composable
private fun DoTodayItem(text: String, key: String) {
    val c = rememberTodayColors()
    val context = androidx.compose.ui.platform.LocalContext.current
    val haptic = com.orbitara.astrology.utils.rememberHapticFeedback()
    var done by remember(key) { mutableStateOf(com.orbitara.astrology.data.DailyPractice.isDone(context, key)) }
    Column(Modifier.fillMaxWidth()) {
        Text(
            text,
            style = TodayBody.copy(fontSize = 17.sp, fontWeight = FontWeight.Medium),
            color = if (done) c.inkMuted else c.ink,
        )
        Text(
            if (done) "Done, in your journal" else "Mark done",
            style = TodayCaption.copy(fontSize = 14.sp),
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
    reading: CosmicOracleManager.DailyHoroscopeResult,
    onShare: (() -> Unit)?,
    onShareStory: (() -> Unit)? = null,
) {
    val c = rememberTodayColors()
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(22.dp))
        TodayHairline()

        if (reading.why.isNotBlank()) {
            Spacer(Modifier.height(20.dp))
            TodayEyebrow("Why today reads this way")
            Spacer(Modifier.height(8.dp))
            ReceiptLine(text = reading.why)
        }

        // The reading's own suggestion, then today's small practice for this reader. Each can be
        // marked done, which writes it to the journal.
        val context = androidx.compose.ui.platform.LocalContext.current
        val practice = remember { com.orbitara.astrology.data.DailyPractice.forToday(context) }
        Spacer(Modifier.height(20.dp))
        TodayEyebrow("One thing to do")
        if (reading.todo.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            DoTodayItem(text = reading.todo, key = "reading")
        }
        Spacer(Modifier.height(12.dp))
        DoTodayItem(text = practice, key = "practice")

        val statRows = buildList {
            if (reading.mood.isNotBlank()) {
                add(
                    StatRowData(
                        label = "Mood",
                        value = reading.mood,
                    )
                )
            }
            if (reading.luckyColor.isNotBlank()) {
                add(
                    StatRowData(
                        label = "Colour",
                        value = reading.luckyColor,
                    )
                )
            }
            if (reading.luckyNumber > 0) {
                add(
                    StatRowData(
                        label = "Number",
                        value = reading.luckyNumber.toString(),
                    )
                )
            }
        }

        var luckyWhy by remember { mutableStateOf<Pair<String, String>?>(null) }
        luckyWhy?.let { (title, body) ->
            com.orbitara.astrology.ui.components.DataInfoSheet(
                info = com.orbitara.astrology.ui.components.DataInfo(title, body),
                onDismiss = { luckyWhy = null },
                eyebrow = "Today's extras",
                footer = {
                    Spacer(Modifier.height(8.dp))
                    com.orbitara.astrology.ui.components.ReadableLink(
                        com.orbitara.astrology.data.LuckyWhy.lordOf(java.time.LocalDate.now()).readableId,
                    )
                },
            )
        }
        if (statRows.isNotEmpty()) {
            Spacer(Modifier.height(22.dp))
            TodayHairline()
            Spacer(Modifier.height(20.dp))
            // Label and value, nothing else: a small tracked label over a serif value, two to
            // a row, set like the facts block of a printed almanac.
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                statRows.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        pair.forEach { stat ->
                            // Colour and number open why they are today's; the mood is just a word.
                            val why = when (stat.label) {
                                "Colour" -> com.orbitara.astrology.data.LuckyWhy.colour(stat.value, java.time.LocalDate.now())
                                "Number" -> stat.value.toIntOrNull()?.let { com.orbitara.astrology.data.LuckyWhy.number(it, java.time.LocalDate.now()) }
                                else -> null
                            }
                            Column(Modifier.weight(1f).then(if (why != null) Modifier.pressable(scaleTo = 0.98f) { luckyWhy = why } else Modifier)) {
                                TodayEyebrow(stat.label, color = c.inkMuted)
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = stat.value.replaceFirstChar { it.uppercase() },
                                    style = TextStyle(
                                        fontFamily = OrbitaraSerifFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 26.sp,
                                        lineHeight = 30.sp,
                                    ),
                                    color = c.ink,
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (onShareStory != null) {
            Spacer(Modifier.height(22.dp))
            TodayPrimaryPill(text = "Share to your story", onClick = onShareStory, modifier = Modifier.fillMaxWidth())
        }
        if (onShare != null) {
            Spacer(Modifier.height(if (onShareStory != null) 10.dp else 22.dp))
            TodaySecondaryPill(text = "Share today's reading", onClick = onShare)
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
                style = TodayBody.copy(fontSize = 15.sp, lineHeight = 22.sp),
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
                Text(label, style = TodayCaption.copy(fontSize = 11.sp), color = c.inkMuted)
            }
        }
    }

    selectedDriver?.let { driver ->
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { selectedDriver = null },
            containerColor = com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 36.dp),
            ) {
                TodayEyebrow("What moves this today")
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${driver.areaLabel} · ${driver.scorePercent}%",
                    style = OrbitaraHeroHeadline.copy(fontSize = 28.sp, lineHeight = 34.sp),
                    color = c.ink,
                )
                Spacer(Modifier.height(16.dp))
                TodayHairline()
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "THE TRANSIT BEHIND THIS",
                    style = TodayCaption.copy(fontSize = 10.sp, letterSpacing = 1.3.sp),
                    color = c.gold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = driver.explanation,
                    style = TodayBody.copy(fontSize = 16.sp, lineHeight = 24.sp),
                    color = c.ink,
                )

                Spacer(Modifier.height(20.dp))
                TodayHairline()
                Spacer(Modifier.height(16.dp))

                Text(
                    text = "ONE THING TO DO TODAY",
                    style = TodayCaption.copy(fontSize = 10.sp, letterSpacing = 1.3.sp),
                    color = c.gold,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = driver.action,
                    style = TodayBody.copy(fontSize = 16.sp, lineHeight = 24.sp),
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

/**
 * The real sky behind the reading, worked out on the phone: where the Moon is, which of the
 * reader's houses that is, the minute it moves on, and any personal planet moving backwards.
 */
@Composable
private fun SkyTodayBlock(signName: String, dateKey: String) {
    val c = rememberTodayColors()
    // Re-read the sky the minute the Moon moves on, not only when the date changes.
    var moonTick by remember { mutableStateOf(0) }
    val moon = remember(signName, dateKey, moonTick) { com.orbitara.astrology.data.SkyToday.moon(readerSign = signName) }
    val retro = remember(dateKey) { com.orbitara.astrology.data.SkyToday.retrogrades() }
    LaunchedEffect(moon?.leaves) {
        val wait = (moon?.leaves?.toInstant()?.toEpochMilli() ?: return@LaunchedEffect) - System.currentTimeMillis()
        if (wait in 0L..(3L * 24 * 3600 * 1000)) {
            kotlinx.coroutines.delay(wait + 5_000L)
            moonTick++
        }
    }
    if (moon == null && retro.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        TodayEyebrow("The sky today", color = c.inkMuted)
        Spacer(Modifier.height(10.dp))
        if (moon != null) {
            Text(
                "Moon in ${moon.sign}" + (moon.house?.let { " · your ${ordinal(it)} house" } ?: ""),
                style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 20.sp, lineHeight = 25.sp),
                color = c.ink,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                listOfNotNull(
                    moon.houseWords?.replaceFirstChar(Char::uppercase)?.let { "$it." },
                    "In ${moon.sign} ${com.orbitara.astrology.data.SkyToday.untilPhrase(moon.leaves)}, then ${moon.nextSign}.",
                ).joinToString(" "),
                style = TodayCaption.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = c.inkSecondary,
            )
        }
        retro.forEach { (planet, sign) ->
            Spacer(Modifier.height(10.dp))
            Text(
                "$planet is retrograde in $sign",
                style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 18.sp, lineHeight = 23.sp),
                color = c.ink,
            )
            Text(
                RETRO_WORDS[planet].orEmpty(),
                style = TodayCaption.copy(fontSize = 14.sp, lineHeight = 20.sp),
                color = c.inkSecondary,
            )
        }
    }
}

private val RETRO_WORDS = mapOf(
    "Mercury" to "Double-check plans and messages; old conversations come back round.",
    "Venus" to "Old feelings and old flames resurface; a slow time for new spending.",
    "Mars" to "Pushing harder gets less done; finish what is already started.",
)

private fun ordinal(n: Int): String = when {
    n % 100 in 11..13 -> "${n}th"
    n % 10 == 1 -> "${n}st"
    n % 10 == 2 -> "${n}nd"
    n % 10 == 3 -> "${n}rd"
    else -> "${n}th"
}

/** Readings arrive as two paragraphs; an older single block is split at the sentence nearest its middle. */
internal fun readingParagraphs(text: String): List<String> {
    val parts = text.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.size > 1) return parts
    val sentences = Regex("(?<=[.!?])\\s+(?=[A-Z])").split(text.trim()).filter { it.isNotBlank() }
    if (sentences.size < 4) return listOf(text.trim())
    val half = (sentences.size + 1) / 2
    return listOf(sentences.take(half).joinToString(" "), sentences.drop(half).joinToString(" "))
}

private val KEEP_CAPS = setOf(
    "I", "Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune", "Pluto",
    "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn",
    "Aquarius", "Pisces", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
)

/** "Focus On Close Bonds" to "Focus on close bonds": headlines read like a person wrote them. */
internal fun sentenceCase(title: String): String {
    val words = title.trim().split(" ")
    if (words.size < 3) return title.trim()
    val longer = words.filter { w -> w.firstOrNull()?.isLetter() == true && w.count(Char::isLetter) > 3 }
    if (longer.isEmpty() || !longer.all { it.first().isUpperCase() }) return title.trim()
    return words.mapIndexed { i, w ->
        val bare = w.filter(Char::isLetter)
        when {
            i == 0 -> w
            bare in KEEP_CAPS || (bare.length >= 2 && bare.all(Char::isUpperCase)) -> w
            else -> w.lowercase()
        }
    }.joinToString(" ")
}
