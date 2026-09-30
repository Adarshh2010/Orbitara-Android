package com.orbitara.astrology.ui.ask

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import com.orbitara.astrology.theme.OrbitaraAnswerBody
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.TypewriterText
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.viewmodel.ReadingBasis
import com.orbitara.astrology.viewmodel.ReadingWindow
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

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
                inkSecondary = Color(0xFFCFC9BE),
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

        // Dawn: a soft gold light behind the header that swells while Orbitara reads.
        val dawnAlpha = (if (a.isDark) 0.10f else 0.07f) + glow * (if (a.isDark) 0.14f else 0.10f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(a.gold.copy(alpha = dawnAlpha), Color.Transparent),
                center = Offset(w * 0.5f, h * 0.02f),
                radius = w * (0.95f + glow * 0.15f),
            ),
            radius = w * (0.95f + glow * 0.15f),
            center = Offset(w * 0.5f, h * 0.02f),
        )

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
 * Orbitara's own mark (a tilted orbit around a planet ring), with a small body that travels the
 * orbit while [spinning]. Used as the speaker mark on readings and in the thinking state.
 */
@Composable
internal fun OrbitMark(
    size: Dp,
    spinning: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionPreferences.current
    val angle: Float
    if (spinning && !motion.reduceMotion) {
        val infinite = rememberInfiniteTransition(label = "orbit_mark")
        val v by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "orbit_mark_angle",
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
    val pulse: Float
    if (motion.allowAmbientMotion) {
        val infinite = rememberInfiniteTransition(label = "sky_dot")
        val v by infinite.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "sky_dot_a",
        )
        pulse = v
    } else {
        pulse = 1f
    }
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
            maxLines = 1,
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
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        categories.forEach { category ->
            val isSelected = category.equals(selected, ignoreCase = true)
            val ruleWidth by animateDpAsState(
                targetValue = if (isSelected) 22.dp else 0.dp,
                animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
                label = "rail_rule",
            )
            Column(
                modifier = Modifier
                    .pressable(haptic = HapticFeedbackType.Selection) { onSelect(category) }
                    .padding(top = 6.dp),
            ) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        text = category,
                        style = AskSans.copy(
                            fontSize = 15.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = if (isSelected) a.ink else a.inkMuted,
                    )
                    if (category == "Intimacy" && !isPremium) {
                        Spacer(Modifier.width(3.dp))
                        Text(text = "PRO", style = OrbitaraEyebrow.copy(fontSize = 8.sp), color = a.gold)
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
    val steps = remember(hasChart) {
        if (hasChart) {
            listOf(
                "Opening your birth chart",
                "Finding your Moon and rising sign",
                "Reading your current dasha period",
                "Finding the dates that matter",
                "Writing your reading",
            )
        } else {
            listOf(
                "Reading your Sun sign",
                "Checking today's sky",
                "Finding the dates that matter",
                "Writing your reading",
            )
        }
    }
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(steps) {
        while (step < steps.lastIndex) {
            delay(1300)
            step++
        }
    }

    val shimmerX: Float
    if (!motion.reduceMotion) {
        val infinite = rememberInfiniteTransition(label = "ritual_shimmer")
        val v by infinite.animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
            label = "ritual_shimmer_x",
        )
        shimmerX = v
    } else {
        shimmerX = 0.5f
    }

    Column(modifier = modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OrbitMark(size = 22.dp, spinning = true, color = a.gold)
            Spacer(Modifier.width(10.dp))
            Text(text = "ORBITARA", style = OrbitaraEyebrow.copy(fontSize = 10.sp), color = a.gold)
        }
        Spacer(Modifier.height(12.dp))
        AnimatedContent(
            targetState = steps[step.coerceIn(0, steps.lastIndex)],
            transitionSpec = {
                (slideInVertically(tween(motion.duration(360))) { it / 2 } + fadeIn(tween(motion.duration(360)))) togetherWith
                    (slideOutVertically(tween(motion.duration(260))) { -it / 2 } + fadeOut(tween(motion.duration(200))))
            },
            label = "ritual_step",
        ) { label ->
            Text(
                text = "$label…",
                style = AskSerif.copy(fontSize = 19.sp, lineHeight = 25.sp, fontStyle = FontStyle.Italic),
                color = a.inkSecondary,
            )
        }
        Spacer(Modifier.height(16.dp))
        // Three lines of "ink not yet written", with light passing over them.
        listOf(1f, 0.86f, 0.58f).forEach { frac ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(frac)
                    .height(10.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .drawBehind {
                        val base = a.ink.copy(alpha = if (a.isDark) 0.06f else 0.05f)
                        drawRect(base)
                        val x = shimmerX * size.width
                        drawRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(Color.Transparent, a.gold.copy(alpha = 0.22f), Color.Transparent),
                                startX = x - size.width * 0.35f,
                                endX = x + size.width * 0.35f,
                            ),
                        )
                    },
            )
            Spacer(Modifier.height(9.dp))
        }
    }
}

// ───────────────────────────────────────────────────────────────────────────── the question

@Composable
internal fun AskUserLine(text: String, modifier: Modifier = Modifier) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val appear = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 420f))
    }
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Box(
            modifier = Modifier
                .padding(start = 56.dp)
                .graphicsLayer {
                    alpha = appear.value.coerceIn(0f, 1f)
                    translationY = (1f - appear.value) * 18.dp.toPx()
                    scaleX = 0.96f + 0.04f * appear.value
                    scaleY = 0.96f + 0.04f * appear.value
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 1f)
                }
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp))
                .background(a.userBubble)
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Text(
                text = text,
                style = AskSans.copy(fontSize = 16.sp, lineHeight = 23.sp),
                color = a.userInk,
            )
        }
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
 * The answer, as one card.
 *
 * While it types, the whole text streams in the reading face. When it lands, the first sentence
 * settles into a bold verdict line, the paragraphs below it, then the dated windows ("WHEN") and
 * the steps ("YOUR MOVE") unfold underneath. Set in DM Sans at a real Normal weight on near-white:
 * the old thin serif at 18sp was the "text is too light" complaint.
 */
@Composable
internal fun AskAnswerCard(
    id: String,
    text: String,
    typing: Boolean,
    windows: List<ReadingWindow>,
    moves: List<String>,
    onTypingDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val appear = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
    }
    val bodyStyle = OrbitaraAnswerBody
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 16.dp.toPx()
            }
            .clip(shape)
            .background(a.surface)
            .border(0.8.dp, a.hairline, shape)
            .drawBehind {
                // A gold light along the top edge, strongest at the left where the eye starts.
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(a.gold.copy(alpha = 0.55f), a.gold.copy(alpha = 0.0f)),
                        endX = size.width * 0.8f,
                    ),
                    size = Size(size.width, 1.5.dp.toPx()),
                )
            }
            .padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OrbitMark(size = 18.dp, spinning = typing, color = a.gold)
            Spacer(Modifier.width(8.dp))
            Text(text = "ORBITARA", style = OrbitaraEyebrow.copy(fontSize = 10.sp), color = a.gold)
        }
        Spacer(Modifier.height(14.dp))
        Crossfade(
            targetState = typing,
            animationSpec = tween(motion.duration(380)),
            label = "answer_settle_$id",
        ) { isTyping ->
            if (isTyping) {
                TypewriterText(
                    text = text,
                    style = bodyStyle,
                    color = a.ink,
                    charDelayMs = 9L,
                    onCompleted = onTypingDone,
                )
            } else {
                val parts = remember(text) { answerParts(text) }
                Column {
                    parts.verdict?.let { verdict ->
                        Text(
                            text = verdict,
                            style = bodyStyle.copy(fontSize = 21.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
                            color = a.ink,
                        )
                        if (parts.paragraphs.isNotEmpty()) Spacer(Modifier.height(12.dp))
                    }
                    parts.paragraphs.forEachIndexed { i, para ->
                        if (i > 0) Spacer(Modifier.height(12.dp))
                        Text(text = para, style = bodyStyle, color = a.ink.copy(alpha = if (a.isDark) 0.92f else 0.9f))
                    }
                }
            }
        }
        AnimatedVisibility(
            visible = !typing && (windows.isNotEmpty() || moves.isNotEmpty()),
            enter = expandVertically(tween(motion.duration(420))) + fadeIn(tween(motion.duration(420))),
        ) {
            Column {
                if (windows.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    AnswerWindows(windows)
                }
                if (moves.isNotEmpty()) {
                    Spacer(Modifier.height(20.dp))
                    AnswerMoves(id, moves)
                }
            }
        }
    }
}

internal data class AnswerParts(val verdict: String?, val paragraphs: List<String>)

/** First sentence as the verdict (when it is short enough to be one), the rest as paragraphs. */
internal fun answerParts(text: String): AnswerParts {
    val paragraphs = text.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }
    if (paragraphs.isEmpty()) return AnswerParts(null, emptyList())
    val split = verdictSplit(paragraphs.first())
    return if (split != null) {
        AnswerParts(split.first, listOf(split.second) + paragraphs.drop(1))
    } else if (paragraphs.first().length <= 170 && paragraphs.size > 1) {
        AnswerParts(paragraphs.first(), paragraphs.drop(1))
    } else {
        AnswerParts(null, paragraphs)
    }
}

/** "WHEN": the real dated windows, as a short vertical timeline. */
@Composable
private fun AnswerWindows(windows: List<ReadingWindow>) {
    val a = rememberAskPalette()
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(text = "WHEN", style = OrbitaraEyebrow.copy(fontSize = 10.sp), color = a.gold)
        Spacer(Modifier.height(10.dp))
        windows.forEachIndexed { i, w ->
            Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                // Rail: a dot per window, joined by a hairline.
                Column(
                    modifier = Modifier.width(18.dp).fillMaxHeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (i == 0) a.gold else Color.Transparent)
                            .border(1.2.dp, a.gold, CircleShape),
                    )
                    if (i < windows.lastIndex) {
                        Box(
                            modifier = Modifier
                                .padding(top = 3.dp)
                                .width(1.dp)
                                .weight(1f)
                                .background(a.gold.copy(alpha = 0.35f)),
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f).padding(bottom = if (i < windows.lastIndex) 14.dp else 0.dp)) {
                    Text(
                        text = w.dates,
                        style = AskSans.copy(fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold),
                        color = a.ink,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = w.label,
                        style = AskSans.copy(fontSize = 14.sp, lineHeight = 19.sp),
                        color = a.inkSecondary,
                    )
                }
            }
        }
    }
}

/**
 * "YOUR MOVE": the steps, each with a circle the reader can tick. Ticking is local and costs
 * nothing, and it is the small, honest reward of the screen: the reader did the thing.
 */
@Composable
private fun AnswerMoves(answerId: String, moves: List<String>) {
    val a = rememberAskPalette()
    val haptic = rememberHapticFeedback()
    val done = remember(answerId) { mutableStateOf(setOf<Int>()) }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "YOUR MOVE", style = OrbitaraEyebrow.copy(fontSize = 10.sp), color = a.gold)
            Spacer(Modifier.weight(1f))
            if (done.value.isNotEmpty()) {
                Text(
                    text = "${done.value.size} of ${moves.size} done",
                    style = AskSans.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = a.inkSecondary,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        moves.forEachIndexed { i, move ->
            val checked = i in done.value
            val fill by animateFloatAsState(
                targetValue = if (checked) 1f else 0f,
                animationSpec = spring(dampingRatio = 0.55f, stiffness = 420f),
                label = "move_check_$i",
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .pressable(haptic = null, scaleTo = 0.985f) {
                        haptic.play(if (checked) HapticFeedbackType.Light else HapticFeedbackType.Success)
                        done.value = if (checked) done.value - i else done.value + i
                    }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(a.gold.copy(alpha = fill))
                        .border(1.3.dp, a.gold.copy(alpha = 0.6f + 0.4f * fill), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (fill > 0.05f) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = if (a.isDark) Color(0xFF14120F) else Color.White,
                            modifier = Modifier.size(15.dp).graphicsLayer { scaleX = fill; scaleY = fill },
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = move,
                    style = AskSans.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
                    color = if (checked) a.inkMuted else a.ink,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

// ───────────────────────────────────────────────────────────────────────────── plan strip

/**
 * Under the header: who you are on the plan and what is left today.
 *  - Pro: a "Pro member" badge with its check, and "12 of 15 left today" with a segmented meter.
 *  - Free: "2 questions left" and a quiet "Get Pro" that opens the paywall.
 */
@Composable
internal fun AskPlanStrip(
    isPremium: Boolean,
    proLeft: Int,
    proCap: Int,
    freeLeft: Int,
    onUpgrade: () -> Unit,
    onQuestions: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isPremium) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(a.gold.copy(alpha = 0.12f))
                    .border(0.8.dp, a.gold.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(start = 7.dp, end = 11.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Verified, contentDescription = null, tint = a.gold, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
                Text(
                    text = "Pro member",
                    style = AskSans.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = a.gold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$proLeft of $proCap questions left today",
                    style = AskSans.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                    color = a.inkSecondary,
                    maxLines = 1,
                )
                Spacer(Modifier.height(5.dp))
                QuotaMeter(left = proLeft, cap = proCap)
            }
        } else {
            val animatedLeft by animateFloatAsState(freeLeft.toFloat(), tween(400), label = "free_left")
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .border(0.8.dp, a.hairline, RoundedCornerShape(50))
                    .pressable(haptic = HapticFeedbackType.Selection, onClick = onQuestions)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = animatedLeft.toInt().toString(),
                    style = AskSans.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold),
                    color = if (freeLeft > 0) a.gold else a.inkMuted,
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (freeLeft == 1) "question left" else "questions left",
                    style = AskSans.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                    color = a.inkSecondary,
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = "Get Pro · 15 a day",
                style = AskSans.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                color = a.gold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .pressable(haptic = HapticFeedbackType.Light, onClick = onUpgrade)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            )
        }
    }
}

/** One segment per question in the day's allowance, lit for the ones still left. */
@Composable
private fun QuotaMeter(left: Int, cap: Int) {
    val a = rememberAskPalette()
    val lit by animateFloatAsState(left.toFloat(), tween(500, easing = FastOutSlowInEasing), label = "quota_lit")
    Canvas(modifier = Modifier.fillMaxWidth().height(4.dp)) {
        val n = cap.coerceAtLeast(1)
        val gap = 2.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        for (i in 0 until n) {
            val on = (lit - i).coerceIn(0f, 1f)
            drawRoundRect(
                color = a.ink.copy(alpha = if (a.isDark) 0.10f else 0.08f),
                topLeft = Offset(i * (w + gap), 0f),
                size = Size(w, size.height),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f),
            )
            if (on > 0f) {
                drawRoundRect(
                    color = a.gold.copy(alpha = 0.35f + 0.65f * on),
                    topLeft = Offset(i * (w + gap), 0f),
                    size = Size(w, size.height),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.height / 2f),
                )
            }
        }
    }
}

// ───────────────────────────────────────────────────────────────────────────── actions

@Composable
internal fun AskAnswerActions(
    text: String,
    onShare: () -> Unit,
    listen: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ActionChip(label = "Share card", icon = { Icon(Icons.Rounded.IosShare, null, tint = a.gold, modifier = Modifier.size(15.dp)) }, onClick = onShare)
        ActionChip(
            label = if (copied) "Copied" else "Copy",
            icon = { Icon(Icons.Rounded.ContentCopy, null, tint = a.gold, modifier = Modifier.size(14.dp)) },
            onClick = {
                clipboard.setText(AnnotatedString(text))
                copied = true
            },
        )
        Spacer(Modifier.width(2.dp))
        listen()
    }
}

@Composable
private fun ActionChip(label: String, icon: @Composable () -> Unit, onClick: () -> Unit) {
    val a = rememberAskPalette()
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .border(0.8.dp, a.hairline, RoundedCornerShape(50))
            .pressable(haptic = HapticFeedbackType.Light, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(6.dp))
        Text(text = label, style = AskSans.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium), color = a.inkSecondary)
    }
}

// ───────────────────────────────────────────────────────────────────────────── receipt

/**
 * "Why Orbitara said this": the placements and dates the reading actually used. Collapsed, it
 * is one line with the evidence titles as small tags, so the proof is visible without opening.
 */
@Composable
internal fun AskReadingReceipt(
    basis: ReadingBasis,
    onShareBasis: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    var expanded by remember { mutableStateOf(false) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(a.surface)
            .border(0.8.dp, a.hairline, RoundedCornerShape(18.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(haptic = HapticFeedbackType.Selection) { expanded = !expanded }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (basis.personalised) "WHY ORBITARA SAID THIS" else "WHAT THIS IS BASED ON",
                    style = OrbitaraEyebrow.copy(fontSize = 9.5.sp),
                    color = a.gold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = basis.label,
                    style = AskSans.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
                    color = a.ink,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Hide the chart facts" else "Show the chart facts",
                tint = a.inkMuted,
                modifier = Modifier.size(20.dp),
            )
        }
        if (!expanded && basis.evidence.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                basis.evidence.forEach { ev ->
                    Text(
                        text = ev.title,
                        style = AskSans.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                        color = a.inkSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(a.goldSoft)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
        AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Column(modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                basis.evidence.forEachIndexed { i, ev ->
                    if (i > 0) Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Text(
                            text = (i + 1).toString().padStart(2, '0'),
                            style = OrbitaraEyebrow.copy(fontSize = 10.sp),
                            color = a.gold,
                            modifier = Modifier.width(26.dp).padding(top = 3.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = ev.title, style = AskSans.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold), color = a.ink)
                            Text(text = ev.detail, style = AskSans.copy(fontSize = 13.sp, lineHeight = 18.sp), color = a.inkSecondary)
                        }
                    }
                }
                basis.limitation?.takeIf { it.isNotBlank() }?.let { lim ->
                    Spacer(Modifier.height(12.dp))
                    Text(text = lim, style = AskSans.copy(fontSize = 12.sp, lineHeight = 17.sp), color = if (basis.personalised) a.inkMuted else a.gold)
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Planet positions computed on your phone from published orbital elements.",
                    style = AskSans.copy(fontSize = 11.sp, lineHeight = 15.sp),
                    color = a.inkMuted,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Share these chart facts",
                    style = AskSans.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = a.gold,
                    modifier = Modifier.pressable(haptic = HapticFeedbackType.Light) {
                        val shareText = buildString {
                            appendLine("Orbitara · the chart facts behind my reading")
                            appendLine(basis.label)
                            basis.evidence.forEach { appendLine("- ${it.title}: ${it.detail}") }
                            basis.limitation?.takeIf { it.isNotBlank() }?.let { appendLine(it) }
                            append("Computed from published orbital elements.")
                        }
                        onShareBasis(shareText)
                    },
                )
            }
        }
    }
}

// ───────────────────────────────────────────────────────────────────────────── follow-ups

/** The kind of door a follow-up opens, shown as a small tag on its card. */
internal fun followUpTag(question: String, index: Int, total: Int): String {
    val q = question.lowercase()
    return when {
        Regex("""\b(when|which month|what month|which week|how soon|how long|before|after|by (the )?end|20\d\d|january|february|march|april|june|july|august|september|october|november|december)\b""").containsMatchIn(q) -> "TIMING"
        Regex("""^(if|should i|is it better|would it|what if)\b|\bor\b.*\?$""").containsMatchIn(q) -> "WHAT IF"
        Regex("""^(why do i|why am i|what do people|who am i|what makes me|what kind of person)""").containsMatchIn(q) -> "ABOUT YOU"
        Regex("""^(what should i|how do i|how can i|what do i|what to|how should i)""").containsMatchIn(q) -> "NEXT STEP"
        total == 4 -> listOf("NEXT STEP", "TIMING", "WHAT IF", "ABOUT YOU")[index.coerceIn(0, 3)]
        else -> "GO DEEPER"
    }
}

/**
 * "Ask next": the doors out of a reading. Full-width cards, each tagged with the kind of door it
 * opens, arriving one after another so they feel offered rather than listed.
 */
@Composable
internal fun AskFollowUpDeck(
    questions: List<String>,
    onPick: (String) -> Unit,
    costHint: String? = null,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = "ASK NEXT", style = OrbitaraEyebrow.copy(fontSize = 10.sp), color = a.gold)
            Spacer(Modifier.weight(1f))
            costHint?.let {
                Text(text = it, style = AskSans.copy(fontSize = 11.5.sp), color = a.inkMuted)
            }
        }
        Spacer(Modifier.height(10.dp))
        questions.forEachIndexed { index, q ->
            val appear = remember(q) { Animatable(if (motion.reduceMotion) 1f else 0f) }
            LaunchedEffect(q) {
                delay(140L + index * 110L)
                appear.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 280f))
            }
            val tag = remember(q, index, questions.size) { followUpTag(q, index, questions.size) }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = appear.value.coerceIn(0f, 1f)
                        translationY = (1f - appear.value) * 14.dp.toPx()
                    }
                    .clip(RoundedCornerShape(18.dp))
                    .background(a.surface)
                    .border(0.8.dp, a.hairline, RoundedCornerShape(18.dp))
                    .pressable(haptic = HapticFeedbackType.Medium, scaleTo = 0.975f) { onPick(q) }
                    .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = tag, style = OrbitaraEyebrow.copy(fontSize = 9.sp, letterSpacing = 1.4.sp), color = a.gold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = q,
                        style = AskSans.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
                        color = a.ink,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(a.goldSoft),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.NorthEast, contentDescription = null, tint = a.gold, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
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
        enter = slideInVertically(spring(dampingRatio = 0.75f, stiffness = 380f)) { -it } + fadeIn(),
        exit = slideOutVertically(tween(260)) { -it } + fadeOut(tween(220)),
        modifier = modifier.align(Alignment.TopCenter),
    ) {
        Row(
            modifier = Modifier
                .wrapContentWidth()
                .clip(RoundedCornerShape(50))
                .background(a.surfaceRaised)
                .border(0.8.dp, a.gold.copy(alpha = 0.45f), RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OrbitMark(size = 16.dp, spinning = false, color = a.gold)
            Spacer(Modifier.width(10.dp))
            Text(
                text = message.orEmpty(),
                style = AskSans.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                color = a.ink,
                textAlign = TextAlign.Start,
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
        1 -> "First reading today. Your sky is open."
        3 -> "Three readings today. The picture is getting clearer."
        5 -> "Five readings. You know yourself better than this morning."
        10 -> "Ten today. That is a real conversation with your chart."
        else -> null
    }
}
