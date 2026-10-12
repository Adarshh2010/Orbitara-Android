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
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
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
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(pageCount = { 3 })
    val coroutineScope = rememberCoroutineScope()
    val haptic = com.orbitara.astrology.utils.rememberHapticFeedback()
    val isDark = OrbitaraTheme.colors.isDark
    val palette = OrbitaraTheme.colors

    val currentStep = pagerState.currentPage

    val ctaText = when (currentStep) {
        0 -> "Next: my Moon"
        1 -> "Next: my Rising"
        else -> "See my full chart"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // ── Header: Step Indicator Dots + Skip ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 3 Progress Dots (Clickable to jump/slide to slide)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(3) { index ->
                    val isActive = index == currentStep
                    val isVisited = index <= currentStep
                    val dotWidth by animateDpAsState(
                        targetValue = if (isActive) 24.dp else 7.dp,
                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                        label = "dotWidth"
                    )
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(dotWidth)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (isActive) AccentGold
                                else if (isVisited) AccentGold.copy(alpha = 0.45f)
                                else if (isDark) Color.White.copy(alpha = 0.15f) else SeparatorColor
                            )
                            .clickable {
                                haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Selection)
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            }
                    )
                }
            }

            // Skip Button
            Text(
                text = "Skip to Blueprint →",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                fontSize = 11.5.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSkip() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ── Horizontal Pager: Allows smooth, natural swipe gesture between all 3 lights ──
        androidx.compose.foundation.pager.HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) { page ->
            val sign = when (page) {
                0 -> sunSign
                1 -> moonSign
                else -> risingSign
            }
            val signKnown = isKnownSign(sign)
            val title = when {
                page == 0 -> "You're a $sunSign Sun"
                page == 1 && signKnown -> "You're a $moonSign Moon"
                page == 1 -> "Your Moon sign"
                signKnown -> "You're a $risingSign Rising"
                else -> "Your Rising sign"
            }
            val insight = when {
                page == 0 -> getSunInsight(sunSign)
                page == 1 && signKnown -> getMoonInsight(moonSign)
                page == 1 -> "We couldn't work this out just now. You can check it later in your Profile."
                signKnown -> getRisingInsight(risingSign)
                else -> "We need your birth place to work this out. You can add it later in your Profile."
            }
            val glyph = when (page) {
                0 -> "☉"
                1 -> "☽"
                else -> "AC"
            }
            val formula = when (page) {
                0 -> "Your Sun: who you are at your core"
                1 -> "Your Moon: how you feel inside"
                else -> "Your Rising: how others first see you"
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp)
            ) {
                Box(
                    modifier = Modifier.size(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (page) {
                        0 -> CanvasSunVisual(modifier = Modifier.fillMaxSize())
                        1 -> RealMoonAnimatedVisual(modifier = Modifier.fillMaxSize())
                        else -> RealRisingAnimatedVisual(modifier = Modifier.fillMaxSize())
                    }
                }

                Spacer(modifier = Modifier.height(26.dp))

                Text(
                    text = title,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 1.sp,
                        color = LabelPrimary
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = insight,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 15.5.sp,
                        lineHeight = 24.sp,
                        letterSpacing = 0.3.sp,
                        color = LabelSecondary
                    ),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )

                Spacer(modifier = Modifier.height(24.dp))

                Surface(
                    color = if (isDark) Color(0xFF141222).copy(alpha = 0.85f) else palette.cardElevated,
                    shape = RoundedCornerShape(100.dp),
                    border = BorderStroke(0.6.dp, if (isDark) AccentGold.copy(alpha = 0.35f) else SeparatorColor),
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = glyph,
                            fontSize = 13.sp,
                            color = AccentGold
                        )
                        Text(
                            text = formula,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 11.sp,
                            letterSpacing = 0.4.sp,
                            color = if (isDark) AccentIvory.copy(alpha = 0.9f) else LabelPrimary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ── Bottom: Eager Action Button ──
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            CinematicContinueButton(
                text = ctaText,
                onClick = {
                    haptic.play(com.orbitara.astrology.utils.HapticFeedbackType.Selection)
                    if (currentStep < 2) {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(currentStep + 1)
                        }
                    } else {
                        onComplete()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            if (hasExactBirthTime) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Calculated for your exact birth moment",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelSecondary,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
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
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE5C378).copy(alpha = 0.25f),
                    Color(0xFFE5C378).copy(alpha = 0.05f),
                    Color.Transparent
                ),
                center = center,
                radius = radius * 2.3f
            ),
            center = center,
            radius = radius * 2.3f
        )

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

        // Inner solid radiant orb
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFF7E6),
                    Color(0xFFF3C258),
                    Color(0xFFC88C22)
                ),
                center = center - Offset(radius * 0.2f, radius * 0.2f),
                radius = radius
            ),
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
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        (if (isDark) Color(0xFFD6E3F8) else Color(0xFFD49E35)).copy(alpha = 0.32f),
                        (if (isDark) Color(0xFF8CAECC) else Color(0xFFC88C22)).copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius * 1.35f
                ),
                center = center,
                radius = radius * 1.35f
            )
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
                    val earthshine = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF161524),
                            Color(0xFF090812)
                        ),
                        center = Offset(center.x - radius * 0.35f, center.y - radius * 0.35f),
                        radius = radius * 1.5f,
                    )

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

        // Radiant dawn sunrise corona glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFB347).copy(alpha = 0.45f * glow),
                    Color(0xFFE5A96E).copy(alpha = 0.20f),
                    Color(0xFFC88C22).copy(alpha = 0.05f),
                    Color.Transparent
                ),
                center = center + Offset(0f, riseY.dp.toPx()),
                radius = radius * 1.8f
            ),
            center = center + Offset(0f, riseY.dp.toPx()),
            radius = radius * 1.8f
        )

        // Rising Sun disc peeking over horizon
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFF9E6),
                    Color(0xFFFFD56B),
                    Color(0xFFE5A96E)
                ),
                center = center + Offset(0f, riseY.dp.toPx() - radius * 0.18f),
                radius = radius * 0.38f
            ),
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
