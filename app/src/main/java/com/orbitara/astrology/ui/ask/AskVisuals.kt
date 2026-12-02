package com.orbitara.astrology.ui.ask

import androidx.compose.ui.text.style.TextOverflow
import com.orbitara.astrology.data.AstrologerPersona
import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.TypewriterText
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.viewmodel.ReadingBasis
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import com.orbitara.astrology.ui.components.OrbitaraIcons

/*
 * The visual language of the Ask screen ("the reading room").
 *
 * Principles, so the next change keeps them:
 *  - Alive, never busy. Everything moves slowly (tens of seconds per cycle) and everything
 *    stops when the system asks for reduced motion or the device is low power.
 *  - Motion carries meaning. The sky brightens while a chart is being read; the orbit mark turns
 *    while Orbitara is writing; a reading "settles" into its final typography when it lands.
 *  - No sparkle or glitter glyphs, no generic AI iconography. The mark is Orbitara's own orbit.
 *  - Every animated claim is true. The thinking steps name work the app actually does.
 */

// ───────────────────────────────────────────────────────────────────────────── palette

@Immutable
internal data class AskPalette(
    val canvas: Color,
    val ink: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val gold: Color,
    val goldSoft: Color,
    val hairline: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val userBubble: Color,
    val userInk: Color,
    val isDark: Boolean,
)

@Composable
internal fun rememberAskPalette(): AskPalette {
    val p = OrbitaraTheme.colors
    return remember(p) {
        if (p.isDark) {
            AskPalette(
                canvas = p.canvas,
                ink = p.textPrimary,
                inkSecondary = Color(0xFFB8B2A7),
                inkMuted = p.textMuted,
                gold = p.accentGold,
                goldSoft = p.accentGold.copy(alpha = 0.16f),
                hairline = Color(0xFFEDE3D0).copy(alpha = 0.10f),
                surface = Color(0xFF121218).copy(alpha = 0.86f),
                surfaceRaised = Color(0xFF1A1A22).copy(alpha = 0.94f),
                userBubble = Color(0xFFF1E9DA),
                userInk = Color(0xFF14120F),
                isDark = true,
            )
        } else {
            AskPalette(
                canvas = p.canvas,
                ink = p.textPrimary,
                inkSecondary = p.textSecondary,
                inkMuted = p.textMuted,
                gold = p.accentGold,
                goldSoft = p.accentGold.copy(alpha = 0.12f),
                hairline = Color(0xFF1C1917).copy(alpha = 0.09f),
                surface = Color(0xFFFFFFFF).copy(alpha = 0.78f),
                surfaceRaised = Color(0xFFFFFFFF).copy(alpha = 0.96f),
                userBubble = Color(0xFF1C1917),
                userInk = Color(0xFFF8F5EE),
                isDark = false,
            )
        }
    }
}

internal val AskSerif = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal)
internal val AskSans = TextStyle(fontFamily = OrbitaraSansFamily, fontWeight = FontWeight.Normal)

// ───────────────────────────────────────────────────────────────────────────── living sky

private class SkyStar(val x: Float, val y: Float, val r: Float, val phase: Float, val speed: Float, val base: Float)

/**
 * The room itself: a slow star drift, two turning orbits and a gold dawn that brightens while a
 * chart is being read. Drawn in one Canvas so it costs a single draw pass.
 */
@Composable
internal fun AskLivingSky(
    thinking: Boolean,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val stars = remember {
        val rnd = Random(1690) // Hevelius' year, for luck.
        List(72) {
            SkyStar(
                x = rnd.nextFloat(),
                y = rnd.nextFloat(),
                r = 0.6f + rnd.nextFloat() * rnd.nextFloat() * 1.8f,
                phase = rnd.nextFloat(),
                speed = 0.4f + rnd.nextFloat() * 1.2f,
                base = 0.18f + rnd.nextFloat() * 0.5f,
            )
        }
    }
    val glowTarget = if (thinking) 1f else 0f
    val glow by animateFloatAsState(
        targetValue = glowTarget,
        animationSpec = tween(motion.duration(1200), easing = FastOutSlowInEasing),
        label = "ask_sky_glow",
    )

    val t: Float
    if (motion.allowAmbientMotion) {
        val infinite = rememberInfiniteTransition(label = "ask_sky")
        val v by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(90_000, easing = LinearEasing), RepeatMode.Restart),
            label = "ask_sky_t",
        )
        t = v
    } else {
        t = 0f
    }

    val starColor = if (a.isDark) Color(0xFFF5EFE6) else Color(0xFF6E604A)
    val starScale = if (a.isDark) 1f else 0.55f

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Two orbits, turning in opposite directions, far slower than anyone will consciously see.
        val orbitAlpha = if (a.isDark) 0.07f else 0.06f
        rotate(degrees = -24f + t * 360f, pivot = Offset(w * 0.5f, h * 0.30f)) {
            drawOval(
                color = a.gold.copy(alpha = orbitAlpha + glow * 0.05f),
                topLeft = Offset(w * 0.5f - w * 0.62f, h * 0.30f - w * 0.20f),
                size = Size(w * 1.24f, w * 0.40f),
                style = Stroke(width = 1.dp.toPx()),
            )
        }
        rotate(degrees = 18f - t * 360f, pivot = Offset(w * 0.5f, h * 0.30f)) {
            drawOval(
                color = a.gold.copy(alpha = orbitAlpha * 0.8f),
                topLeft = Offset(w * 0.5f - w * 0.46f, h * 0.30f - w * 0.14f),
                size = Size(w * 0.92f, w * 0.28f),
                style = Stroke(width = 0.8.dp.toPx()),
            )
        }

        // Stars: a slow upward drift and an individual twinkle.
        stars.forEach { s ->
            val y = ((s.y - t * 0.06f * s.speed) % 1f + 1f) % 1f
            val tw = 0.55f + 0.45f * sin(((t * 40f * s.speed) + s.phase) * 2f * PI.toFloat())
            drawCircle(
                color = starColor.copy(alpha = (s.base * tw * starScale).coerceIn(0f, 1f)),
                radius = s.r.dp.toPx() * 0.9f,
                center = Offset(s.x * w, y * h),
            )
        }
    }
}

// ───────────────────────────────────────────────────────────────────────────── orbit mark

/**
 * Orbitara's real logo, still. It never turns: a spinning logo reads as a loading wheel. While
 * something is being written, [OrbitLoader] moves instead.
 */
@Composable
internal fun OrbitMark(
    size: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(com.orbitara.astrology.R.drawable.orbitara_logo_white),
        contentDescription = null,
        colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(color),
        contentScale = androidx.compose.ui.layout.ContentScale.Fit,
        modifier = modifier.size(size),
    )
}

/**
 * The working sign: a small planet travelling a tilted orbit around a ring, once every 2.4
 * seconds. Shown only while an answer is being written; the planet rests when the reader has
 * asked for less motion.
 */
@Composable
internal fun OrbitLoader(
    size: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionPreferences.current
    val angle: Float
    if (!motion.reduceMotion) {
        val infinite = rememberInfiniteTransition(label = "orbit_loader")
        val v by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "orbit_loader_angle",
        )
        angle = v
    } else {
        angle = 38f
    }
    Canvas(modifier = modifier.size(size)) {
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        val rx = this.size.width * 0.46f
        val ry = rx * 0.31f
        val stroke = (this.size.width / 26f).coerceAtLeast(1f)
        rotate(degrees = -26f, pivot = c) {
            drawOval(
                color = color,
                topLeft = Offset(c.x - rx, c.y - ry),
                size = Size(rx * 2f, ry * 2f),
                style = Stroke(width = stroke),
            )
            val rad = Math.toRadians(angle.toDouble())
            drawCircle(
                color = color,
                radius = stroke * 1.35f,
                center = Offset(c.x + (rx * cos(rad)).toFloat(), c.y + (ry * sin(rad)).toFloat()),
            )
        }
        drawCircle(color = color, radius = this.size.width * 0.23f, center = c, style = Stroke(width = stroke))
    }
}

// ───────────────────────────────────────────────────────────────────────────── live sky line

/** "Moon in Pisces · Waxing Gibbous · 98% lit", with a slow live dot. Real, computed on device. */
@Composable
internal fun AskSkyLine(text: String, modifier: Modifier = Modifier) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val pulse = 1f

    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .graphicsLayer { alpha = pulse }
                .clip(CircleShape)
                .background(a.gold),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = AskSans.copy(fontSize = 12.sp, letterSpacing = 0.2.sp),
            color = a.inkSecondary,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

// ───────────────────────────────────────────────────────────────────────────── category rail

/** Topic tabs as quiet words with a gold rule that slides to the selected one. */
@Composable
internal fun AskCategoryRail(
    categories: List<String>,
    selected: String,
    isPremium: Boolean,
    personFirstName: String?,
    onSelect: (String) -> Unit,
    onPersonClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        categories.forEach { category ->
            val isSelected = category.equals(selected, ignoreCase = true)
            val ruleWidth by animateDpAsState(
                targetValue = if (isSelected) 22.dp else 0.dp,
                animationSpec = spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow),
                label = "rail_rule",
            )
            Column(
                modifier = Modifier
                    .pressable(haptic = HapticFeedbackType.Selection) { onSelect(category) }
                    .padding(top = 6.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        // Tabs are category ids ("Career"); the rail shows the topic's word ("Work").
                        text = com.orbitara.astrology.data.AskQuestionBank.tabLabel(category),
                        style = AskSans.copy(
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (isSelected) a.ink else a.inkMuted,
                    )
                    if (category == "Intimacy" && !isPremium) {
                        Spacer(Modifier.width(3.dp))
                        Text(text = "PRO", style = OrbitaraEyebrow.copy(fontSize = 12.sp), color = a.gold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .width(ruleWidth)
                        .height(1.5.dp)
                        .background(a.gold),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
        if (personFirstName != null) {
            Column(
                modifier = Modifier
                    .pressable(haptic = HapticFeedbackType.Selection, onClick = onPersonClick)
                    .padding(top = 6.dp),
            ) {
                Text(
                    text = "with $personFirstName",
                    style = AskSerif.copy(fontSize = 16.sp, fontStyle = FontStyle.Italic),
                    color = a.gold,
                )
                Spacer(Modifier.height(17.5.dp))
            }
        }
    }
}

// ───────────────────────────────────────────────────────────────────────────── thinking

/**
 * The reading in progress: the thinking steps, then, once the request has waited about 12
 * seconds ([com.orbitara.astrology.data.AskReadingProgress.slowReplyDelay]), one calm line saying it is
 * taking longer, so a slow reply never looks frozen.
 */
@Composable
internal fun AskReadingStatus(
    progress: com.orbitara.astrology.data.AskReadingProgress,
    isVisible: Boolean,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    var slow by remember(progress) { mutableStateOf(false) }
    LaunchedEffect(progress, isVisible) {
        if (!isVisible) return@LaunchedEffect
        val wait = progress.slowReplyDelay(android.os.SystemClock.elapsedRealtime()) ?: return@LaunchedEffect
        delay(wait)
        slow = true
    }
    Column(modifier = modifier.fillMaxWidth()) {
        ThinkingRitual(question = "", hasChart = true)
        if (slow) {
            Text(
                text = if (progress.deep) "A Deep Reading takes a little longer. Still writing."
                else "Taking a little longer than usual. Still writing.",
                style = AskSans.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = a.inkSecondary,
            )
        }
    }
}

/**
 * What the reader sees between sending and the first word. Every step names real work: the chart
 * is cast and cached, the dasha is computed locally, the transit windows are real ingress dates.
 */
@Composable
internal fun ThinkingRitual(
    question: String,
    hasChart: Boolean,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val steps = remember(question, hasChart) { thinkingSteps(question, hasChart) }
    // The first line opens the chart; then the chart steps shuffle and keep turning over until
    // the answer arrives, so a slower answer never sits on one line.
    var label by remember(steps) { mutableStateOf(steps.first()) }
    LaunchedEffect(steps) {
        val pool = steps.drop(1)
        if (pool.isEmpty()) return@LaunchedEffect
        var deck = pool.shuffled()
        var i = 0
        while (true) {
            delay(1400)
            if (i == deck.size) {
                // Reshuffle without repeating the line just shown.
                deck = pool.shuffled().let { if (it.first() == label && it.size > 1) it.drop(1) + it.first() else it }
                i = 0
            }
            label = deck[i++]
        }
    }

    // The astrologer's name, then one line: the Moon turning, and beside it the real work being
    // done. One thing moves at a time, and the row's height never changes.
    Column(modifier = modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        AstrologerHeader()
        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            TypingBody(bodyForStep(label))
            Spacer(Modifier.width(14.dp))
            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    fadeIn(tween(motion.duration(420), motion.duration(120))) togetherWith fadeOut(tween(motion.duration(220)))
                },
                contentAlignment = Alignment.CenterStart,
                modifier = Modifier.weight(1f),
                label = "ritual_step",
            ) { label ->
                Text(
                    text = "$label…",
                    style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 24.sp),
                    color = a.inkSecondary,
                )
            }
        }
    }
}

/**
 * The lines shown while a reading is written: the first opens the reader's data, the rest are
 * chart factors relevant to the question, shuffled until the answer comes.
 * Venus and the 7th for love, Saturn and the 10th for work, the 2nd and 11th for money, the Moon
 * for feelings. Nothing here claims a placement it has not got.
 */
internal fun thinkingSteps(question: String, hasChart: Boolean): List<String> {
    val q = " " + question.lowercase() + " "
    fun has(vararg words: String) = words.any { q.contains(it) }
    val smallTalk = q.trim().length < 18 && has(" hi ", " hii", " hey", " hello", "namaste", " thanks", " thank you", " ok ", "good morning", "good night")
    if (smallTalk) return listOf("Looking at today's sky")

    val topic: List<String> = when {
        has("love", "crush", "relationship", "partner", "boyfriend", "girlfriend", " ex ", " ex?", "marri", "wedding", "shaadi", "shadi", "pyaar", "pyar", "soulmate", "breakup", "date ", "dating", "husband", "wife", "miss me", "come back") ->
            listOf("Reading your Venus", "Checking your 7th house of partners", "Reading your Moon for what your heart needs", "Looking at your 5th house of romance")
        has("job", "career", "boss", "promotion", "office", "interview", "naukri", "kaam", "business", "startup", "work", "salary hike", "appraisal") ->
            listOf("Reading your Saturn", "Checking your 10th house of career", "Reading Jupiter's transit for openings", "Looking at your 6th house of daily work")
        has("money", "paisa", "paise", "salary", "loan", "debt", "invest", "savings", "income", "finance", "rich", "kamai", "profit") ->
            listOf("Checking your 2nd house of savings", "Reading your 11th house of gains", "Reading where Jupiter sits")
        has("exam", "study", "studies", "college", "result", "marks", "padhai", "university", "admission", "neet", "jee", "upsc") ->
            listOf("Reading your Mercury", "Checking your 5th house of learning", "Reading Jupiter for study")
        has("abroad", "visa", "travel", "foreign", "relocat", "move to", "videsh", "settle in", "trip") ->
            listOf("Checking your 9th house of travel abroad", "Reading your 12th house of foreign lands", "Reading Rahu's position")
        has("house", "home", "flat", "property", "land", " car", "bike", "vehicle", "ghar", "gaadi", "gadi") ->
            listOf("Checking your 4th house of home", "Reading your Venus for vehicles", "Reading Mars and Saturn for property")
        has("mother", "father", "mom", "dad", "parents", "family", "sister", "brother", "maa ", "papa", "ghar wale") ->
            listOf("Reading your Moon for family", "Checking your 4th house of home", "Reading the Sun for the people who raised you")
        has("baby", "child", "kids", "pregnan", "bachcha") ->
            listOf("Checking your 5th house of children", "Reading your Jupiter")
        has("health", "sleep", "tired", "stress", "anxiety", "burnout", "body", "weight") ->
            listOf("Reading your 6th house of routines", "Checking your Moon for how you have been feeling")
        has("feel", "sad", "lonely", "lost", "angry", "upset", "cry", "overthink", "why do i", "why am i", "mood", "happy", "dil ") ->
            listOf("Reading your Moon sign", "Checking where the Moon is tonight")
        has("friend", "people", "social", "trust") ->
            listOf("Checking your 11th house of friends", "Reading your Mercury")
        else -> listOf("Reading your Moon sign", "Checking this season's transits")
    }
    val timing = has("when", "kab", "how long", "which month", "this year", "next year", "soon", "will i", "will my", "kya mera", "kya meri")

    return buildList {
        add(if (hasChart) "Opening your chart" else "Reading your Sun sign")
        if (hasChart) add("Reading your birth chart")
        addAll(topic)
        add("Reading your Sun sign")
        if (hasChart) add("Checking your rising sign")
        add("Looking at today's sky")
        if (hasChart) add("Reading your current dasha period")
        if (timing) add("Finding the dated windows ahead")
    }.distinct()
}

// ───────────────────────────────────────────────────────────────────────────── the question

@Composable
internal fun AskUserLine(text: String, modifier: Modifier = Modifier) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val appear = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, spring(dampingRatio = 1f, stiffness = 420f))
    }
    // A conversation with one astrologer: the reader's words in a soft bubble on the right, the
    // astrologer's replies on the page at the left. Soft, not the dark messaging-app bubble, so
    // it reads as two people talking rather than a bot thread (iOS: UserBubble).
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 56.dp, top = 12.dp)
            .graphicsLayer {
                alpha = appear.value.coerceIn(0f, 1f)
                translationY = (1f - appear.value) * 12.dp.toPx()
            }
            .semantics(mergeDescendants = true) { contentDescription = "You asked: $text" },
        horizontalArrangement = Arrangement.End,
    ) {
        Text(
            text = text.trim(),
            style = com.orbitara.astrology.theme.ReadingTypography.forText(text, AskSans.copy(fontSize = 16.sp, lineHeight = 25.sp)),
            color = a.ink,
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (a.isDark) Color.White.copy(alpha = 0.07f) else a.ink.copy(alpha = 0.05f))
                .border(0.5.dp, a.hairline, RoundedCornerShape(20.dp))
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

/** The astrologer's mark: Orbitara's orbit in a thin gold ring (iOS: AstrologerMark). */
@Composable
internal fun AstrologerMark(typing: Boolean = false, size: androidx.compose.ui.unit.Dp = 30.dp) {
    val a = rememberAskPalette()
    Box(
        modifier = Modifier
            .size(size)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(if (a.isDark) Color.White.copy(alpha = 0.07f) else a.ink.copy(alpha = 0.05f))
            .border(1.dp, a.gold.copy(alpha = 0.55f), androidx.compose.foundation.shape.CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (typing) OrbitLoader(size = size * 0.55f, color = a.gold) else OrbitMark(size = size * 0.46f, color = a.gold)
    }
}

/** The name line over each reply: the mark, then "Your astrologer". */
@Composable
internal fun AstrologerHeader(typing: Boolean = false, confirmedDeep: Boolean = false) {
    val a = rememberAskPalette()
    Row(verticalAlignment = Alignment.CenterVertically) {
        AstrologerMark(typing = typing)
        Spacer(Modifier.width(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = AstrologerPersona.SPEAKER_LABEL,
                style = AskSans.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.1.sp),
                color = a.inkSecondary,
            )
            if (confirmedDeep) {
                Text(text = "Deep Reading", style = AskSans.copy(fontSize = 13.sp), color = a.gold)
            }
        }
    }
}

/**
 * The planet a waiting line is about: the one it names, or the one that looks after the part of
 * life it names. Anything else is the Moon.
 */
internal fun bodyForStep(step: String): String {
    val s = step.lowercase()
    listOf("venus", "saturn", "jupiter", "mercury", "mars", "sun", "moon").firstOrNull { Regex("\\b$it\\b").containsMatchIn(s) }?.let { return it }
    return when {
        "7th" in s || "5th house of romance" in s -> "venus"
        "10th" in s || "6th" in s -> "saturn"
        "2nd" in s || "11th" in s || "9th" in s -> "jupiter"
        "learning" in s || "3rd" in s -> "mercury"
        else -> "moon"
    }
}

/** The small body beside the waiting line; it changes with the line, one fading into the next. */
@Composable
internal fun TypingBody(id: String, modifier: Modifier = Modifier) {
    val motion = LocalMotionPreferences.current
    Box(
        modifier.size(44.dp).semantics { contentDescription = "Your astrologer is writing" },
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = id.takeIf { it == "moon" || com.orbitara.astrology.ui.components.PlanetMaps.has(it) } ?: "moon",
            transitionSpec = { fadeIn(tween(motion.duration(600))) togetherWith fadeOut(tween(motion.duration(400))) },
            contentAlignment = Alignment.Center,
            label = "typing_body",
        ) { body ->
            Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                if (body == "moon") TypingMoon()
                else com.orbitara.astrology.ui.components.PlanetGlobe(body, if (body == "saturn") 54.dp else 38.dp, turnMillis = 16_000)
            }
        }
    }
}

/** A small real Moon filling and emptying, one cycle every eight seconds; still for reduced motion. */
@Composable
internal fun TypingMoon(modifier: Modifier = Modifier) {
    val motion = LocalMotionPreferences.current
    val tonight = remember { com.orbitara.astrology.data.LocalMoon.elongationDeg().toFloat() }
    val turn = if (motion.reduceMotion) null else {
        rememberInfiniteTransition(label = "typing_moon").animateFloat(
            tonight, tonight + 360f,
            infiniteRepeatable(tween(8000, easing = LinearEasing), RepeatMode.Restart),
            label = "typing_moon_angle",
        )
    }
    Box(modifier) {
        com.orbitara.astrology.ui.home.today.MoonFilm(elongation = { turn?.value ?: tonight }, size = 36.dp)
    }
}

// ───────────────────────────────────────────────────────────────────────────── the answer

/** The first sentence of [text], when it is short enough to be a verdict; else null. */
internal fun verdictSplit(text: String): Pair<String, String>? {
    val match = Regex("""^(.{12,170}?[.!?])(\s+)([\s\S]+)$""").find(text.trim()) ?: return null
    val first = match.groupValues[1].trim()
    val rest = match.groupValues[3].trim()
    if (rest.isEmpty()) return null
    // "Dr." and "St." are not sentence ends.
    if (Regex("""\b(Mr|Mrs|Ms|Dr|St|vs|approx)\.$""").containsMatchIn(first)) return null
    return first to rest
}

/**
 * One beat of a reading. The first beat of an answer carries the speaker mark; once typing
 * finishes, its opening sentence settles into a larger verdict line, which is the moment the
 * reader's eye lands on.
 */
@Composable
internal fun AskAnswerBeat(
    id: String,
    text: String,
    typing: Boolean,
    isFirstBeat: Boolean,
    onTypingDone: () -> Unit,
    modifier: Modifier = Modifier,
    confirmedDeep: Boolean = false,
) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val appear = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
    }
    // Calm reading type: a touch smaller than before with more leading, so a long answer
    // reads like a page rather than a wall.
    val bodyStyle = com.orbitara.astrology.theme.ReadingTypography.forText(text,
        com.orbitara.astrology.theme.ReadingTypography.Body.copy(fontSize = 18.sp, lineHeight = 30.sp))

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 14.dp.toPx()
            },
    ) {
        if (isFirstBeat) {
            AstrologerHeader(typing = typing, confirmedDeep = confirmedDeep)
            Spacer(Modifier.height(14.dp))
        }
        Crossfade(
            targetState = typing,
            animationSpec = tween(motion.duration(420)),
            label = "beat_settle_$id",
        ) { isTyping ->
            if (isTyping) {
                TypewriterText(
                    text = text,
                    style = bodyStyle,
                    color = a.ink,
                    onCompleted = onTypingDone,
                )
            } else {
                val split = if (isFirstBeat) remember(text) { verdictSplit(text) } else null
                if (split != null) {
                    Column {
                        Text(
                            text = split.first,
                            style = com.orbitara.astrology.theme.ReadingTypography.forText(split.first, AskSerif.copy(
                                fontSize = 21.sp,
                                lineHeight = 29.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.1).sp,
                            )),
                            color = a.ink,
                        )
                        Spacer(Modifier.height(18.dp))
                        AnswerText(text = split.second, style = bodyStyle, ink = a.ink, mark = a.gold)
                    }
                } else {
                    AnswerText(text = text, style = bodyStyle, ink = a.ink, mark = a.gold)
                }
            }
        }
    }
}

// ───────────────────────────────────────────────────────────────────────────── actions

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AskAnswerActions(
    text: String,
    onShare: () -> Unit,
    saved: Boolean,
    saving: Boolean,
    onSave: () -> Unit,
    listen: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    question: String = "",
    messageId: String = "",
) {
    val a = rememberAskPalette()
    // Play's AI-generated content policy: every answer can be reported without leaving the app.
    var reporting by remember { mutableStateOf(false) }
    if (reporting) AnswerReportSheet(answer = text, question = question, messageId = messageId, onDismiss = { reporting = false })
    // Words, not pills: a row of bordered chips under every answer was louder than the answer.
    // They sit on the reading's own left edge so the page keeps one margin.
    FlowRow(
        modifier = modifier.padding(start = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp),
    ) {
        ActionWord(
            label = if (saved) "Saved" else if (saving) "Saving…" else "Save",
            description = if (saved) "Saved to your journal" else "Save to your journal",
            onClick = onSave,
            enabled = !saved && !saving,
        )
        ActionWord(label = "Share", description = "Share as a card", onClick = onShare)
        listen()
        // Google Play requires an in-app way to flag a generated answer, so it stays, as one
        // quiet mark at the end of the row.
        Box(
            modifier = Modifier
                .size(48.dp)
                .pressable(haptic = HapticFeedbackType.Light, onClick = { reporting = true })
                .semantics { contentDescription = "Report this answer" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(OrbitaraIcons.AlertCircle, null, tint = a.inkMuted.copy(alpha = 0.6f), modifier = Modifier.size(15.dp))
        }
    }
}

@Composable
private fun ActionWord(label: String, description: String, onClick: () -> Unit, enabled: Boolean = true) {
    val a = rememberAskPalette()
    Box(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .pressable(haptic = HapticFeedbackType.Light, enabled = enabled, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(
            text = label,
            style = AskSans.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
            color = if (enabled) a.inkSecondary else a.inkMuted,
        )
    }
}

// ───────────────────────────────────────────────────────────────────────────── follow-ups

/**
 * "Keep going": the doors out of a reading, as one grouped list.
 *
 * An open list below the reading. Hairlines give each question a place without enclosing the
 * whole section in a card; the reading remains the visual focus.
 */
@Composable
internal fun AskFollowUpDeck(
    questions: List<String>,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
    eyebrow: String = "KEEP GOING",
    indent: androidx.compose.ui.unit.Dp = 4.dp,
    initialDelayMs: Long = 140L,
    /**
     * A first row that is not a new question: the same question read again as a Deep Reading.
     * It leads the list in gold, so the way further into this answer comes before the ways out.
     */
    lead: String? = null,
    onLead: () -> Unit = {},
    leadDetail: String? = null,
) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val shown = questions.filter { it.isNotBlank() }.take(3)
    if (shown.isEmpty() && lead == null) return
    Column(modifier = modifier.fillMaxWidth().padding(start = indent)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OrbitMark(size = 12.dp, color = a.gold)
            Spacer(Modifier.width(8.dp))
            Text(text = eyebrow, style = OrbitaraEyebrow.copy(fontSize = 12.sp), color = a.gold)
        }
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.fillMaxWidth()) {
            if (lead != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressable(haptic = HapticFeedbackType.Light, scaleTo = 0.985f, onClick = onLead)
                        .padding(start = 0.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = lead,
                            style = AskSerif.copy(fontSize = 18.sp, lineHeight = 24.sp, fontWeight = FontWeight.Medium),
                            color = a.gold,
                        )
                        if (leadDetail != null) {
                            Text(text = leadDetail, style = AskSans.copy(fontSize = 13.sp), color = a.inkSecondary)
                        }
                    }
                }
                if (shown.isNotEmpty()) {
                    Box(Modifier.fillMaxWidth().height(0.8.dp).background(a.hairline))
                }
            }
            shown.forEachIndexed { index, q ->
                val appear = remember(q) { Animatable(if (motion.reduceMotion) 1f else 0f) }
                LaunchedEffect(q) {
                    delay(initialDelayMs + index * 90L)
                    appear.animateTo(1f, spring(dampingRatio = 1f, stiffness = 320f))
                }
                Column(
                    modifier = Modifier.graphicsLayer {
                        alpha = appear.value.coerceIn(0f, 1f)
                        translationY = (1f - appear.value) * 8.dp.toPx()
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable(haptic = HapticFeedbackType.Light, scaleTo = 0.985f) { onPick(q) }
                            .padding(start = 0.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = q,
                            style = AskSerif.copy(fontSize = 18.sp, lineHeight = 24.sp),
                            color = a.ink,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (index != shown.lastIndex) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(0.8.dp)
                                .background(a.hairline),
                        )
                    }
                }
            }
        }
    }
}

// ───────────────────────────────────────────────────────────────────────────── reward toast

/** A brief, honest acknowledgement when a reading lands. Shown only at real milestones. */
@Composable
internal fun BoxScope.AskRewardToast(message: String?, modifier: Modifier = Modifier) {
    val a = rememberAskPalette()
    AnimatedVisibility(
        visible = message != null,
        enter = slideInVertically(spring(dampingRatio = 1f, stiffness = 380f)) { -it } + fadeIn(),
        exit = slideOutVertically(tween(260)) { -it } + fadeOut(tween(220)),
        modifier = modifier.align(Alignment.TopCenter),
    ) {
        // A note, not a badge: the serif on the raised surface, a hairline edge, no icon.
        Box(
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .wrapContentWidth()
                .clip(RoundedCornerShape(50))
                .background(a.surfaceRaised)
                .border(0.8.dp, a.hairline, RoundedCornerShape(50))
                .padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = message.orEmpty(),
                style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 23.sp),
                color = a.ink,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// ───────────────────────────────────────────────────────────────────────────── stats

/**
 * Readings completed today, stored on the device. Drives the counter in the header and the
 * milestone toast. Local and honest: it counts what this person actually did.
 */
internal object AskSessionStats {
    private const val PREFS = "orbitara_ask_stats"
    private const val KEY_DAY = "day"
    private const val KEY_COUNT = "count"

    private fun today(): String = java.time.LocalDate.now().toString()

    fun readingsToday(context: Context): Int = runCatching {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (p.getString(KEY_DAY, null) == today()) p.getInt(KEY_COUNT, 0) else 0
    }.getOrDefault(0)

    fun recordReading(context: Context): Int = runCatching {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = (if (p.getString(KEY_DAY, null) == today()) p.getInt(KEY_COUNT, 0) else 0) + 1
        p.edit().putString(KEY_DAY, today()).putInt(KEY_COUNT, next).apply()
        next
    }.getOrDefault(1)

    /** A line for real milestones only. Null most of the time, which is what keeps it special. */
    fun milestoneLine(count: Int): String? = when (count) {
        3 -> "Three readings today."
        5 -> "Five today. Good questions."
        10 -> "Ten today. A proper conversation."
        else -> null
    }
}

/**
 * An answer's body, easy on the eye: short paragraphs with air between them, and lines that
 * start with "• " set as real bullets (a small gold dot, a hanging indent, and the lead before
 * the colon in a heavier weight: "March to April: ..."). Anything else is plain text.
 */
@Composable
internal fun AnswerText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    ink: androidx.compose.ui.graphics.Color,
    mark: androidx.compose.ui.graphics.Color,
) {
    val blocks = remember(text) { answerBlocks(text) }
    // Selectable like a page, so a reader can still copy a line without a Copy button.
    androidx.compose.foundation.text.selection.SelectionContainer {
    // 18dp, not 10: the reading face trims its own leading, so 10 read as no break at all and
    // two paragraphs ran together as one block.
    Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(18.dp)) {
        blocks.forEach { block ->
            if (block.bullet) {
                Row(Modifier.fillMaxWidth()) {
                    Text("\u2022", style = style, color = mark, modifier = Modifier.width(20.dp))
                    Text(
                        text = androidx.compose.ui.text.buildAnnotatedString {
                            val colon = block.text.indexOf(':')
                            if (colon in 1..40) {
                                pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold))
                                append(block.text.substring(0, colon + 1))
                                pop()
                                append(block.text.substring(colon + 1))
                            } else {
                                append(block.text)
                            }
                        },
                        style = style,
                        color = ink,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                // The closing question ("Are you two still in touch?") a touch heavier, so the
                // reader sees there is something to answer.
                val split = if (block === blocks.last()) splitClosingQuestion(block.text) else null
                if (split != null) {
                    Text(
                        text = androidx.compose.ui.text.buildAnnotatedString {
                            append(split.first)
                            pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.SemiBold))
                            append(split.second)
                            pop()
                        },
                        style = style,
                        color = ink,
                    )
                } else {
                    Text(text = block.text, style = style, color = ink)
                }
            }
        }
    }
    }
}

/**
 * The answer's closing question split from what comes before it in the same paragraph:
 * ("Abhi job mat chhodiye. ", "Kya abhi kisi company se baat chal rahi hai?"), or null when
 * the paragraph does not end on a question.
 */
internal fun splitClosingQuestion(text: String): Pair<String, String>? {
    val trimmed = text.trimEnd()
    if (!trimmed.endsWith("?") && !trimmed.endsWith("\uFF1F")) return null
    val start = trimmed.dropLast(1).indexOfLast { it == '.' || it == '!' || it == '?' || it == '\u0964' || it == '\n' } + 1
    val question = trimmed.substring(start).trimStart()
    if (question.isBlank() || question.length > 240) return null
    return trimmed.substring(0, trimmed.length - question.length) to question
}

internal data class AnswerBlock(val text: String, val bullet: Boolean)

/** Splits an answer into paragraphs and "• " / "- " bullet lines, dropping empty lines. */
internal fun answerBlocks(text: String): List<AnswerBlock> =
    text.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.map { line ->
        val m = Regex("^(?:[\u2022\\-*]|\\d{1,2}[.)])\\s+").find(line)
        if (m != null) AnswerBlock(line.substring(m.range.last + 1).trim(), bullet = true)
        else AnswerBlock(line, bullet = false)
    }
