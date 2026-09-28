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
        0 -> "What about my inner world? →"
        1 -> "And my rising sign? →"
        else -> "Unveil my complete blueprint →"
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
            val title = when (page) {
                0 -> "You're a $sunSign Sun"
                1 -> "You're a $moonSign Moon"
                else -> "You're a $risingSign Rising"
            }
            val insight = when (page) {
                0 -> getSunInsight(sunSign)
                1 -> getMoonInsight(moonSign)
                else -> getRisingInsight(risingSign)
            }
            val glyph = when (page) {
                0 -> "☉"
                1 -> "☽"
                else -> "AC"
            }
            val formula = when (page) {
                0 -> "Your Sun = your core vitality, purpose, and conscious will"
                1 -> "Your Moon = your emotional sanctuary, instincts, and vulnerability"
                else -> "Your Rising = your motivation and the lens through which you meet the world"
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

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "NASA JPL & Swiss Ephemeris Synchronized",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                fontSize = 10.5.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Luminous Sun Visual: Radiant gold core with pulsing corona rays.
 */
@Composable
private fun CanvasSunVisual(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "sunMotion")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(36000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sunRotation"
    )
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "sunPulse"
    )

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
    val infiniteTransition = rememberInfiniteTransition(label = "realMoonMotion")

    // Smooth lunar phase/darkness transit moving across the moon (waxing to waning)
    val darknessSweep by infiniteTransition.animateFloat(
        initialValue = 0.12f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(6500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "moonDarknessSweep"
    )

    // Subtle serene float (NO size scaling)
    val floatY by infiniteTransition.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "realMoonFloat"
    )
    val floatRot by infiniteTransition.animateFloat(
        initialValue = -1.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(7000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "realMoonRot"
    )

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
    val infiniteTransition = rememberInfiniteTransition(label = "risingMotion")
    val glow by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "risingGlow"
    )
    val riseY by infiniteTransition.animateFloat(
        initialValue = 4f,
        targetValue = -4f,
        animationSpec = infiniteRepeatable(
            animation = tween(3400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "riseY"
    )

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

// ── Curated Psychological Insights for all 12 Signs ──

private fun getSunInsight(sign: String): String = when (sign.lowercase().trim()) {
    "aries" -> "Bold, pioneering, and fiercely dynamic. You lead from pure instinct, blazing fresh trails with fearless initiative and creative courage."
    "taurus" -> "Grounded, sensual, and unshakeably resilient. You build lasting beauty out of stillness, anchored by quiet determination and refined taste."
    "gemini" -> "Brilliant, adaptable, and endlessly curious. Your mind moves at the speed of light, weaving connections and insights that illuminate any space."
    "cancer" -> "Deeply intuitive, protective, and emotionally luminous. You possess an extraordinary emotional radar, fiercely safeguarding what you love."
    "leo" -> "Radiant, generous, and magnetically charismatic. You embody warmth, naturally inspiring others through creative passion and royal integrity."
    "virgo" -> "Perceptive, discerning, and dedicated to mastery. You perceive patterns invisible to others, bringing clarity, craft, and order to chaos."
    "libra" -> "Harmonious, diplomatic, and aesthetically gifted. You are an architect of balance and connection, seeking truth through mutual understanding."
    "scorpio" -> "Magnetic, penetrating, and deeply transformative. You perceive beneath all surfaces, wielding profound emotional power and unwavering focus."
    "sagittarius" -> "Visionary, expansive, and hungry for truth. You view life as a sacred adventure, constantly seeking philosophical horizons and wisdom."
    "capricorn" -> "Strategic, disciplined, and destined for sovereignty. You build enduring legacies through patient dedication, quiet wisdom, and integrity."
    "aquarius" -> "Visionary, revolutionary, and fiercely original. You live ahead of your time, driven by cosmic perspective and humanitarian evolution."
    "pisces" -> "Mystical, boundless, and emotionally transcendent. You walk between the seen and unseen, translating cosmic intuition into profound empathy."
    else -> "A rare, complex cosmic signature balancing sovereign will with deep celestial harmony."
}

private fun getMoonInsight(sign: String): String = when (sign.lowercase().trim()) {
    "aries" -> "Passionate, spontaneous, and direct. Your heart reacts fiercely and honestly, needing raw emotional truth over comfortable pleasantries."
    "taurus" -> "Serene, loyal, and steadfast. Your emotional equilibrium thrives on tactile comfort, devotion, and unwavering inner consistency."
    "gemini" -> "Expressive, quick-witted, and intellectually hungry. You process complex emotional depth through dialogue, perspective, and fresh curiosity."
    "cancer" -> "Profoundly empathic, sentimental, and intuitive. Your instincts are unmatched, finding emotional sanctuary in sacred memories and close bonds."
    "leo" -> "Romantic, generous, and passionately loyal. Your heart is dignified and warm, finding immense fulfillment in celebrating and uplifting your people."
    "virgo" -> "Thoughtful, observant, and deeply caring. You express devotion through intentional acts of service, finding calm in simplicity."
    "libra" -> "Fair, charming, and always tasteful. You bring emotional peace to the world, flourishing in environments of grace and mutual respect."
    "scorpio" -> "Intense, fiercely loyal, and psychologically acute. You love with your entire soul, finding immense strength in truth and vulnerability."
    "sagittarius" -> "Optimistic, free-spirited, and truth-seeking. Your emotional nature requires spaciousness, wide skies, and joyful authenticity."
    "capricorn" -> "Steadfast, dignified, and emotionally self-reliant. You hold your feelings with sacred restraint, protecting those you love with quiet devotion."
    "aquarius" -> "Independent, objective, and deeply benevolent. You perceive human emotion through a transcendent lens of universal kinship."
    "pisces" -> "Poetic, tender, and deeply receptive. Your heart feels the subtle music of the world, finding sanctuary in art, dreams, and devotion."
    else -> "A deeply intuitive inner sanctuary attuned to subtle cosmic rhythms and emotional depth."
}

private fun getRisingInsight(sign: String): String = when (sign.lowercase().trim()) {
    "aries" -> "Electric, bold, and magnetic. You meet the world head-on with undeniable confidence and unstoppable momentum."
    "taurus" -> "Calm, graceful, and deeply grounding. You emanate an aura of quiet luxury and dependable strength that immediately disarms others."
    "gemini" -> "Playful, communicative, and observant. You navigate every room with effortless charm, gathering wisdom and asking the questions others miss."
    "cancer" -> "Gentle, receptive, and protective. You greet the world with empathetic warmth, creating a sanctuary of psychological safety wherever you go."
    "leo" -> "Luminous, stately, and vibrant. You walk into the world with regal grace, effortlessly commanding presence and inspiring energy."
    "virgo" -> "Articulate, composed, and discerning. You present a calm, understated elegance that signals profound capability and quiet intelligence."
    "libra" -> "Charming, poised, and naturally captivating. You disarm others with genuine grace and an innate, effortless sense of aesthetic balance."
    "scorpio" -> "Enigmatic, commanding, and mesmerizing. You project an aura of quiet power that captivates and intrigues before you speak a single word."
    "sagittarius" -> "Charismatic, enthusiastic, and radiant. You meet life with an infectious sense of adventure, inspiring optimism wherever your journey leads."
    "capricorn" -> "Dignified, capable, and authoritative. You project natural competence and sovereign maturity that commands instant respect."
    "aquarius" -> "Electrifying, unconventional, and visionary. You introduce a fresh, paradigm-shifting presence to every space you enter."
    "pisces" -> "Ethereal, dreamy, and compassionate. You meet the world with luminous, gentle eyes, radiating an unmistakable touch of cosmic magic."
    else -> "A commanding celestial presence marked by poise, depth, and unmistakable personal magnetism."
}
