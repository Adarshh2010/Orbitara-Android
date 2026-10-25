package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * An haute-couture onboarding identity sequence revealing the user's "Big Three"
 * (Sun, Moon, Rising) with evocative psychological portraits, authentic Canvas
 * celestial art, and plain-English demystification formulas.
 */
@Composable
fun BigThreeRevealView(
    sunSign: String,
    moonSign: String,
    risingSign: String,
    hasExactBirthTime: Boolean = false,
    onComplete: () -> Unit,
    onSkip: () -> Unit = onComplete,
    modifier: Modifier = Modifier,
) {
    val pager = androidx.compose.foundation.pager.rememberPagerState(pageCount = { 3 })
    val scope = rememberCoroutineScope()
    val c = OrbitaraTheme.colors
    val reduceMotion = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    fun turnTo(index: Int) { scope.launch {
        if (reduceMotion) pager.scrollToPage(index) else pager.animateScrollToPage(index)
    } }
    Column(modifier.fillMaxSize().background(c.canvas).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("YOUR BIG THREE", fontFamily = OrbitaraSansFamily, fontSize = 11.sp,
                letterSpacing = 1.4.sp, color = c.accentGold, modifier = Modifier.weight(1f))
            androidx.compose.material3.TextButton(onClick = onSkip, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Skip", color = c.textMuted, fontSize = 13.sp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
            listOf("Sun", "Moon", "Rising").forEachIndexed { index, label ->
                androidx.compose.material3.TextButton(onClick = { turnTo(index) }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(label, fontFamily = OrbitaraSansFamily, fontSize = 14.sp,
                        color = if (pager.currentPage == index) c.accentGold else c.textMuted)
                }
            }
        }
        androidx.compose.foundation.pager.HorizontalPager(pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
            var expanded by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
            val sign = listOf(sunSign, moonSign, risingSign)[page]
            val known = isKnownSign(sign)
            val role = listOf("Sun", "Moon", "Rising")[page]
            val title = if (known) "Your $sign\n$role" else "Your $role sign"
            val summary = when {
                !known && page == 2 -> "A birth time and place give us your eastern horizon. Add them in Profile when you’re ready."
                !known -> "This position isn’t available yet. You can return to it from Profile."
                page == 0 -> getSunInsight(sign)
                page == 1 -> getMoonInsight(sign)
                else -> getRisingInsight(sign)
            }
            val description = listOf("The direction you grow towards", "What helps you feel at home", "How you meet the world")[page]
            Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(184.dp), contentAlignment = Alignment.Center) {
                    when (page) {
                        0 -> CanvasSunVisual(Modifier.fillMaxSize())
                        1 -> RealMoonAnimatedVisual(Modifier.fillMaxSize())
                        else -> RealRisingAnimatedVisual(Modifier.fillMaxSize())
                    }
                }
                Text("${page + 1} OF 3  /  YOUR BIG THREE", fontFamily = OrbitaraSansFamily,
                    fontSize = 11.sp, letterSpacing = 1.5.sp, color = c.accentGold)
                Spacer(Modifier.height(14.dp))
                Text(title, fontFamily = OrbitaraSerifFamily, fontSize = 40.sp, lineHeight = 44.sp,
                    textAlign = TextAlign.Center, color = c.textPrimary)
                Spacer(Modifier.height(12.dp))
                Text(description, fontFamily = OrbitaraSerifFamily, fontSize = 22.sp, lineHeight = 29.sp,
                    textAlign = TextAlign.Center, color = c.accentGold)
                Spacer(Modifier.height(18.dp))
                Text(summary, fontFamily = OrbitaraSansFamily, fontSize = 18.sp, lineHeight = 29.sp,
                    textAlign = TextAlign.Center, color = c.textPrimary)
                if (page == 1 && known && !hasExactBirthTime) {
                    Spacer(Modifier.height(14.dp))
                    Text("Shown for a noon reference. Your birth time can change this Moon sign.", fontFamily = OrbitaraSansFamily,
                        fontSize = 14.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, color = c.textSecondary)
                }
                if (known) {
                    Spacer(Modifier.height(14.dp))
                    androidx.compose.material3.TextButton(onClick = { expanded = !expanded }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(if (expanded) "Read less" else "Read more about your $role", color = c.accentGold, fontSize = 15.sp)
                    }
                    androidx.compose.animation.AnimatedVisibility(expanded,
                        enter = if (reduceMotion) EnterTransition.None else expandVertically() + fadeIn(),
                        exit = if (reduceMotion) ExitTransition.None else shrinkVertically() + fadeOut()) {
                        Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(c.separator))
                            Spacer(Modifier.height(20.dp))
                            Text("IN THE LANGUAGE OF ASTROLOGY", fontFamily = OrbitaraSansFamily, fontSize = 11.sp,
                                letterSpacing = 1.2.sp, color = c.accentGold)
                            val reading = when (page) {
                                0 -> com.orbitara.astrology.data.PlacementInterpretations.sun(sign)
                                1 -> com.orbitara.astrology.data.PlacementInterpretations.moon(sign)
                                else -> null
                            }
                            val paragraphs = if (reading != null) listOf(reading.inDailyLife, reading.need, reading.whatHelps) else listOf(
                                "The Rising sign describes the way you enter a situation: a new room, a first conversation, the beginning of something you haven’t tried before. $summary",
                                "Read this alongside your Sun and Moon. A first impression is only the opening of a longer story. The way you appear in a new setting can differ from what you need in private, or from the qualities you choose to develop over time.",
                                "Think of a recent first meeting. What did you show straight away, and what did the other person learn only later? That difference is a useful place to begin exploring your Rising sign."
                            )
                            paragraphs.filter { it.isNotBlank() }.forEach { paragraph ->
                                Spacer(Modifier.height(16.dp))
                                Text(paragraph, fontFamily = OrbitaraSansFamily, fontSize = 18.sp, lineHeight = 29.sp, color = c.textPrimary)
                            }
                            Spacer(Modifier.height(16.dp))
                            Text("One placement is part of a whole chart. Keep what helps you reflect on your own experience.",
                                fontFamily = OrbitaraSansFamily, fontSize = 14.sp, lineHeight = 22.sp, color = c.textSecondary)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
        com.orbitara.astrology.ui.home.today.TodayPrimaryPill(
            text = when (pager.currentPage) { 0 -> "Next: my Moon"; 1 -> "Next: my Rising"; else -> "Continue" },
            onClick = { if (pager.currentPage < 2) turnTo(pager.currentPage + 1) else onComplete() },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp))
    }
}

/**
 * Luminous Sun Visual: Radiant gold core with pulsing corona rays.
 */
@Composable
private fun CanvasSunVisual(modifier: Modifier = Modifier) {
    // The only motion on this screen: a very slow turn of the rays. Off with Reduce Motion.
    val reduceMotion = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    val rotation: Float = if (reduceMotion) {
        0f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "sunMotion")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(60000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sunRotation"
        )
        animated
    }
    val pulse = 1f

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = (size.minDimension / 2f) * 0.42f * pulse

        // Outer starlight aura

        // Concentric sun rays
        rotate(rotation, pivot = center) {
            for (i in 0 until 16) {
                val angle = (i * 22.5f) * (Math.PI / 180.0)
                val innerR = radius * 1.15f
                val outerR = radius * (1.35f + (i % 2) * 0.18f)
                val start = Offset(
                    center.x + (innerR * cos(angle)).toFloat(),
                    center.y + (innerR * sin(angle)).toFloat()
                )
                val end = Offset(
                    center.x + (outerR * cos(angle)).toFloat(),
                    center.y + (outerR * sin(angle)).toFloat()
                )
                drawLine(
                    color = Color(0xFFE5C378).copy(alpha = if (i % 2 == 0) 0.7f else 0.4f),
                    start = start,
                    end = end,
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }

        // The Sun: one flat gold disc.
        drawCircle(
            color = Color(0xFFF3C258),
            center = center,
            radius = radius
        )

        // Fine gold rim
        drawCircle(
            color = Color(0xFFFFECC2),
            center = center,
            radius = radius,
            style = Stroke(width = 1.dp.toPx())
        )
    }
}

/**
 * Authentic Animated Photographic Moon Visual using NASA high-resolution moon texture (R.drawable.planet_moon).
 * Features a real cosmic darkness/shadow terminator gliding across the lunar surface (no cheap size pulsing).
 */
@Composable
private fun RealMoonAnimatedVisual(modifier: Modifier = Modifier) {
    val isDark = OrbitaraTheme.colors.isDark
    // A still, gibbous Moon. No sweeping or floating.
    val darknessSweep = 0.7f
    val floatY = 0f
    val floatRot = 0f

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        // ── 1. Soft Lunar Corona Halo ──
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = (size.minDimension / 2f) * 0.72f
        }

        // ── 2. Photographic Moon with Real Lunar Shadow/Darkness Sweep ──
        Image(
            painter = painterResource(id = R.drawable.planet_moon),
            contentDescription = "Real Moon",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(136.dp)
                .graphicsLayer {
                    translationY = floatY.dp.toPx()
                    rotationZ = floatRot
                }
                .drawWithCache {
                    val radius = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    // Velvety nocturnal earthshine for the unlit portion of the moon
                    val earthshine = androidx.compose.ui.graphics.SolidColor(Color(0xFF100F1B))

                    val vignette = Brush.radialGradient(
                        colors = listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.55f)),
                        center = center,
                        radius = radius * 1.02f,
                    )

                    val discRect = androidx.compose.ui.geometry.Rect(
                        center.x - radius, center.y - radius,
                        center.x + radius, center.y + radius,
                    )
                    val discClip = Path().apply { addOval(discRect) }

                    val litSidePath = Path().apply {
                        addRect(
                            androidx.compose.ui.geometry.Rect(
                                center.x, center.y - radius, center.x + radius, center.y + radius
                            )
                        )
                    }
                    val ellipseWidth = radius * kotlin.math.abs((darknessSweep - 0.5f) * 2f)
                    val terminatorPath = Path().apply {
                        addOval(
                            androidx.compose.ui.geometry.Rect(
                                center.x - ellipseWidth, center.y - radius,
                                center.x + ellipseWidth, center.y + radius
                            )
                        )
                    }
                    val litPath = Path().apply {
                        op(
                            litSidePath,
                            terminatorPath,
                            if (darknessSweep < 0.5f) {
                                androidx.compose.ui.graphics.PathOperation.Difference
                            } else {
                                androidx.compose.ui.graphics.PathOperation.Union
                            }
                        )
                    }

                    val edgeStroke = Stroke(width = 0.8.dp.toPx())

                    onDrawWithContent {
                        // Base earthshine (the darkened side of the moon)
                        drawCircle(brush = earthshine, radius = radius, center = center)
                        // Lit surface showing photographic crater texture
                        clipPath(discClip) {
                            clipPath(litPath) {
                                this@onDrawWithContent.drawContent()
                            }
                        }
                        // Vignette limb darkening
                        drawCircle(brush = vignette, radius = radius, center = center)
                        // Delicate atmospheric boundary rim
                        drawCircle(
                            color = (if (isDark) Color(0xFFC0D2F0) else Color(0xFFD49E35)).copy(alpha = 0.35f),
                            radius = radius,
                            center = center,
                            style = edgeStroke,
                        )
                    }
                }
        )
    }
}

/**
 * Luminous Rising Horizon Visual: Ascendant dawn arc with sunrise glow & ascendant compass star.
 */
@Composable
private fun RealRisingAnimatedVisual(modifier: Modifier = Modifier) {
    // Static: no pulsing glow or bobbing.
    val glow = 1f
    val riseY = 0f

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height * 0.58f)
        val radius = (size.minDimension / 2f) * 0.65f

        // Rising Sun disc peeking over horizon: flat.
        drawCircle(
            color = Color(0xFFFFD56B),
            center = center + Offset(0f, riseY.dp.toPx() - radius * 0.18f),
            radius = radius * 0.38f
        )

        // Horizon curve (Earth's atmosphere)
        drawArc(
            brush = Brush.horizontalGradient(
                listOf(
                    Color.Transparent,
                    Color(0xFFFFE082).copy(alpha = 0.95f),
                    Color(0xFFE5C378).copy(alpha = 0.95f),
                    Color.Transparent
                )
            ),
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(center.x - radius, center.y - radius * 0.45f),
            size = androidx.compose.ui.geometry.Size(radius * 2, radius * 0.9f),
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        // Central Ascendant Star on the horizon
        val starCenter = center - Offset(0f, radius * 0.45f - riseY.dp.toPx() * 0.5f)
        drawCircle(
            color = Color(0xFFFFFDF5),
            center = starCenter,
            radius = 4.5.dp.toPx()
        )
        // 4 Star rays
        val pointLen = 16.dp.toPx() * glow
        drawLine(
            color = Color(0xFFFFE58F),
            start = starCenter - Offset(0f, pointLen),
            end = starCenter + Offset(0f, pointLen),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFFFFE58F),
            start = starCenter - Offset(pointLen, 0f),
            end = starCenter + Offset(pointLen, 0f),
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

// ── Readings for all 12 signs ──

private val KnownSigns = setOf(
    "aries", "taurus", "gemini", "cancer", "leo", "virgo",
    "libra", "scorpio", "sagittarius", "capricorn", "aquarius", "pisces",
)

private fun isKnownSign(sign: String): Boolean = sign.lowercase().trim() in KnownSigns

private fun getSunInsight(sign: String): String = when (sign.lowercase().trim()) {
    "aries" -> "You start things and hate waiting. You decide fast, act first and work out the details on the way."
    "taurus" -> "You build slowly and keep what you build. Once you've made up your mind, very little moves you."
    "gemini" -> "You think out loud and get bored quickly. You learn fastest by talking, reading and asking questions."
    "cancer" -> "You look after your people first. You remember how things felt long after you forget what was said."
    "leo" -> "You want your work and your love to be seen. You're generous, loyal and you hate being ignored."
    "virgo" -> "You notice what's wrong before anyone else does, and you'd rather fix it yourself than explain it."
    "libra" -> "You keep the peace and weigh both sides, sometimes for so long that the decision gets made for you."
    "scorpio" -> "You trust slowly and feel everything deeply. You'd rather know the hard truth than a kind lie."
    "sagittarius" -> "You need room to move, travel and learn. You say what you think, sometimes before you think it."
    "capricorn" -> "You play the long game. You take responsibility early and keep going after others give up."
    "aquarius" -> "You think differently and don't like being told how to live. Friends matter to you more than rules."
    "pisces" -> "You pick up what others feel without being told. You need quiet time to recover from people."
    else -> "Your Sun shows what you're here to build, and where you feel most yourself."
}

private fun getMoonInsight(sign: String): String = when (sign.lowercase().trim()) {
    "aries" -> "You feel things fast and get over them fast. You need honesty, not careful words."
    "taurus" -> "You need comfort, routine and people who don't change their minds every week."
    "gemini" -> "You sort out your feelings by talking them through. Silence makes you more anxious, not less."
    "cancer" -> "Home and family steady you. You hold on to memories, people and old messages."
    "leo" -> "You need to feel appreciated by the people you love, out loud and often."
    "virgo" -> "You calm down by sorting things out. Helping someone is how you show you care."
    "libra" -> "Arguments unsettle you for days. You feel best when things are fair and calm at home."
    "scorpio" -> "You love with everything you have, and a betrayal stays with you for a long time."
    "sagittarius" -> "You need space and a plan to look forward to. Feeling trapped is your worst mood."
    "capricorn" -> "You keep your feelings to yourself and handle things alone, even when you don't have to."
    "aquarius" -> "You need friends who give you room. Too much emotional pressure makes you pull back."
    "pisces" -> "You're easily moved, by music, films and other people's problems. You need time alone to reset."
    else -> "Your Moon shows what you need to feel safe, and how you react when you don't get it."
}

private fun getRisingInsight(sign: String): String = when (sign.lowercase().trim()) {
    "aries" -> "People see you as direct and quick to act. You come across as confident, sometimes impatient."
    "taurus" -> "People see you as calm and steady. You come across as someone who can't be rushed."
    "gemini" -> "People see you as chatty and curious. You come across younger than you are."
    "cancer" -> "People see you as kind and approachable. Strangers tell you things they shouldn't."
    "leo" -> "People notice you when you walk in. You come across as warm and a little dramatic."
    "virgo" -> "People see you as neat, careful and capable. You come across as quieter than you really are."
    "libra" -> "People see you as polite and easy to like. You come across as the one who keeps things smooth."
    "scorpio" -> "People find you hard to read at first. You come across as intense, even when you're relaxed."
    "sagittarius" -> "People see you as friendly and up for anything. You come across as honest, sometimes too honest."
    "capricorn" -> "People see you as serious and responsible, often older than you are."
    "aquarius" -> "People see you as a bit different. You come across as friendly but hard to pin down."
    "pisces" -> "People see you as gentle and a little dreamy. You come across as softer than you are."
    else -> "Your rising sign is the first impression you give, before people really know you."
}
