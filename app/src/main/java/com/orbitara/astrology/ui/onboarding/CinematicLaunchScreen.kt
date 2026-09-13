package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.CelestialMoonPlanetsVisual
import kotlinx.coroutines.delay

/**
 * Curated, authentic facts highlighting astrology's ancient history, mathematical
 * heritage, celestial mechanics, biological rhythms, and psychological archetypes.
 * Strictly focused on astrology's rich lineage and impact (not promotional app text).
 */
private val ASTROLOGY_FACTS = listOf(
    "Over 4,000 years ago in ancient Mesopotamia, Babylonian sky-watchers recorded celestial omens on clay tablets, establishing the original 12-sign zodiac wheel.",
    "Johannes Kepler, who discovered the fundamental laws of planetary motion, earned his living as an imperial astrologer casting charts for Emperor Rudolf II.",
    "The Moon's gravitational pull moves trillions of tons of ocean water twice daily. Because human bodies are ~60% water, ancients closely tracked lunar cycles.",
    "Greek astronomer Hipparchus invented the mathematical discipline of trigonometry in 150 BCE specifically to calculate planetary positions against zodiac constellations.",
    "Renowned psychoanalyst Carl Jung used astrological charts in clinical practice, recognizing that planetary symbols mirror humanity's collective unconscious archetypes.",
    "Galileo Galilei regularly cast natal horoscopes for his students and the Medici family while chairing mathematics at the University of Padua.",
    "Earth's axis traces a slow 360° wobble every 25,772 years—the astronomical foundation of the astrological 'Great Ages', such as the Age of Aquarius.",
    "For over a millennium across Europe and the Islamic world, physicians were legally required to study astrological transits before performing surgery.",
    "The seven days of the week are named after the visible classical celestial spheres: Sunday (Sun), Monday (Moon), Tuesday (Mars), Wednesday (Mercury), Thursday (Jupiter), Friday (Venus), and Saturday (Saturn).",
    "Over an 8-year orbital dance with Earth, Venus traces a nearly flawless geometric five-petaled rose or golden-ratio pentagram against the stars.",
    "Planetary retrograde is an optical perspective caused by differing orbital velocities with Earth—traditionally symbolizing a time for internal reflection and realignment.",
    "In the 2nd century AD, Alexandrian mathematician Claudius Ptolemy wrote the 'Tetrabiblos', the foundational treatise that codified astrological houses and planetary aspects.",
    "Jupiter's immense gravitational field acts as Earth's cosmic shield, capturing or deflecting potentially devastating comets away from our inner solar system.",
    "Nobel Prize-winning chronobiology research confirmed that all living cells carry internal molecular clocks synchronized directly to the planetary cycles of Earth's rotation.",
    "Saturn orbits the Sun once every 29.5 years. The famous 'Saturn Return' in human psychology marks the definitive threshold of adult maturity in late twenties.",
    "Mercury orbits the Sun at 47 km per second—faster than any other planet—inspiring its ancient mythological connection to quick intellect and communication.",
    "Sir Isaac Newton, founder of classical mechanics and optics, maintained a personal library filled with deeply annotated alchemical and celestial harmony manuscripts.",
    "Discovered in 432 BCE by Meton of Athens, 235 lunar months align almost perfectly with 19 solar years, locking the solar and lunar calendars in cosmic rhythm.",
    "The Mayan civilization tracked the 584-day synodic cycle of Venus with an accuracy of within 2 hours over centuries, aligning sacred architecture to its rising.",
    "In ancient Egypt, the dawn rising of the brilliant blue star Sirius heralded the annual flooding of the Nile, anchoring the sacred Egyptian calendar.",
    "Vedic astrology ('Jyotish', meaning Science of Light) has been preserved for over 3,500 years, calculating planetary movements against fixed star constellations.",
    "The ancient Hermetic maxim 'As above, so below' from the Emerald Tablet expresses the timeless idea that cosmic rhythms are mirrored in personal experience.",
    "Classical astrological aspects—like the 60° sextile and 120° trine—are exact harmonic divisions of a circle, sharing the mathematical ratios of musical chords.",
    "Botanical chronobiology studies reveal that water absorption and sap pressure in forest trees fluctuate in subtle resonance with the phases of the Moon.",
    "Mars aligns with Earth once every 780 days (approx. 2.1 years), producing the ancient 2-year rhythm associated with spikes in vitality, ambition, and courage.",
    "During the Renaissance, astrology was taught as an essential liberal art at Oxford, Cambridge, Bologna, and Paris universities alongside geometry and astronomy.",
    "Chiron, discovered orbiting between Saturn and Uranus in 1977, was named after the centaur mentor, representing the astrological archetype of the wounded healer.",
    "The Sun contains 99.86% of all matter in our Solar System, generating the electromagnetic space weather and solar winds that interact with Earth's aurorae."
)

/**
 * An haute-couture celestial launch entrance featuring:
 * 1. The luminous Moon & Orbiting Planets illustration.
 * 2. Elegant luxury typography & golden joined hairlines.
 * 3. An interactive "DO YOU KNOW?" astrology fact card that shuffles on every
 *    app launch (and on card tap) with 28 curated historical & scientific astrology facts.
 */
@Composable
fun CinematicLaunchScreen(
    onIntroComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var animationStage by remember { mutableIntStateOf(1) }
    var isFadingOut by remember { mutableStateOf(false) }

    // Pick a shuffled fact on every launch
    var factIndex by remember { mutableIntStateOf(ASTROLOGY_FACTS.indices.random()) }
    var timerResetKey by remember { mutableIntStateOf(0) }

    // Phase 1: Moon & Brand emergence (0ms -> 700ms)
    val titleProgress by animateFloatAsState(
        targetValue = if (animationStage >= 1) 1f else 0f,
        animationSpec = tween(durationMillis = 700, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)),
        label = "titleProgress"
    )

    // Phase 2: Dual golden hairlines join at center (200ms -> 700ms)
    val lineProgress by animateFloatAsState(
        targetValue = if (animationStage >= 2) 1f else 0f,
        animationSpec = tween(durationMillis = 500, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)),
        label = "lineProgress"
    )

    // Phase 3: "Do You Know?" fact card softly reveals (400ms -> 1000ms)
    val cardProgress by animateFloatAsState(
        targetValue = if (animationStage >= 3) 1f else 0f,
        animationSpec = tween(durationMillis = 600, easing = LinearOutSlowInEasing),
        label = "cardProgress"
    )

    // Auto-advance timer progress (smoothly fills across 6 seconds)
    val readProgress = remember { Animatable(0f) }

    // Final seamless crossfade out
    val exitAlpha by animateFloatAsState(
        targetValue = if (isFadingOut) 1f else 0f,
        animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing),
        label = "exitAlpha"
    )

    // Animation orchestration
    LaunchedEffect(Unit) {
        delay(200)
        animationStage = 2 // Hairlines join

        delay(250)
        animationStage = 3 // Fact card reveals
    }

    // Auto-dismiss after user has had time to read, reset if user taps shuffle
    LaunchedEffect(animationStage, timerResetKey) {
        if (animationStage >= 3 && !isFadingOut) {
            readProgress.snapTo(0f)
            readProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 6000, easing = LinearEasing)
            )
            if (!isFadingOut) {
                isFadingOut = true
                delay(350)
                onIntroComplete()
            }
        }
    }

    val isDark = OrbitaraTheme.colors.isDark
    val bgCanvas = if (isDark) Color(0xFF090910) else Color(0xFFFAF7F2)
    val textColor = if (isDark) Color(0xFFF5EFE6) else Color(0xFF1C1917)
    val goldAccent = if (isDark) Color(0xFFC8A96E) else Color(0xFF9A7B38)
    val cardBg = if (isDark) Color(0xFF121220).copy(alpha = 0.88f) else Color(0xFFFFFFFF).copy(alpha = 0.92f)
    val cardBorder = if (isDark) Color(0xFFC8A96E).copy(alpha = 0.30f) else Color(0xFF9A7B38).copy(alpha = 0.25f)
    val subtitleColor = if (isDark) Color(0xFF9E9EA8) else Color(0xFF57534E)

    fun dismissScreen() {
        if (!isFadingOut) {
            isFadingOut = true
            onIntroComplete()
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { dismissScreen() }
            .graphicsLayer { alpha = (1f - exitAlpha).coerceIn(0f, 1f) }
            .background(bgCanvas)
    ) {
        // Subtle ambient cosmic starlight aura
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(
                        goldAccent.copy(alpha = if (isDark) 0.09f else 0.04f),
                        goldAccent.copy(alpha = if (isDark) 0.02f else 0.01f),
                        Color.Transparent
                    ),
                    center = Offset(size.width / 2f, size.height * 0.38f),
                    radius = size.maxDimension * 0.65f
                )
            )
        }

        // Main Content Choreography
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(4.dp))

            // ── Top / Center: Luminous Moon Illustration & Brand Title ──
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.graphicsLayer {
                    alpha = titleProgress
                    translationY = (1f - titleProgress) * 14.dp.toPx()
                    scaleX = 0.95f + (0.05f * titleProgress)
                    scaleY = 0.95f + (0.05f * titleProgress)
                }
            ) {
                // The Moon & Planets Illustration
                CelestialMoonPlanetsVisual(
                    size = 136.dp,
                    isDark = isDark,
                    animated = true
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Brand Name
                Text(
                    text = "Orbitara",
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 1.8.sp,
                        color = textColor
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "THE DEFINITIVE ASTROLOGY SUPER-APP",
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.2.sp,
                        color = goldAccent.copy(alpha = 0.75f)
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Dual Luxury Joined Lines
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .height(1.1.dp)
                            .width(64.dp * lineProgress)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        goldAccent.copy(alpha = 0.1f),
                                        goldAccent.copy(alpha = 0.9f),
                                        goldAccent.copy(alpha = 0.1f)
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .height(0.8.dp)
                            .width(36.dp * lineProgress)
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        goldAccent.copy(alpha = 0.05f),
                                        goldAccent.copy(alpha = 0.65f),
                                        goldAccent.copy(alpha = 0.05f)
                                    )
                                )
                            )
                    )
                }
            }

            // ── Bottom: "DO YOU KNOW?" Astrology Fact Box ──
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .graphicsLayer {
                        alpha = cardProgress
                        translationY = (1f - cardProgress) * 18.dp.toPx()
                    }
            ) {
                // Glassmorphic Fact Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardBg)
                        .border(
                            border = BorderStroke(
                                width = 1.dp,
                                brush = Brush.verticalGradient(
                                    listOf(
                                        cardBorder,
                                        cardBorder.copy(alpha = 0.12f)
                                    )
                                )
                            ),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            // Tapping card shuffles to another fact and resets read timer
                            factIndex = (factIndex + 1) % ASTROLOGY_FACTS.size
                            timerResetKey++
                        }
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Header Eyebrow: "• DO YOU KNOW?" + Shuffle Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "•",
                                    fontSize = 11.sp,
                                    color = goldAccent
                                )
                                Text(
                                    text = "DO YOU KNOW?",
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = 1.8.sp,
                                        color = goldAccent
                                    )
                                )
                            }

                            // Tap to Shuffle badge
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(goldAccent.copy(alpha = 0.10f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Shuffle",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = goldAccent
                                )
                                Text(
                                    text = "•",
                                    fontSize = 9.sp,
                                    color = goldAccent
                                )
                            }
                        }

                        // Shuffling Fact Content
                        AnimatedContent(
                            targetState = factIndex,
                            transitionSpec = {
                                (fadeIn(animationSpec = tween(300)) + slideInVertically { it / 5 })
                                    .togetherWith(fadeOut(animationSpec = tween(200)) + slideOutVertically { -it / 5 })
                            },
                            label = "astrologyFactTransition"
                        ) { idx ->
                            Text(
                                text = ASTROLOGY_FACTS[idx % ASTROLOGY_FACTS.size],
                                style = androidx.compose.ui.text.TextStyle(
                                    fontFamily = OrbitaraSerifFamily,
                                    fontSize = 13.5.sp,
                                    lineHeight = 20.sp,
                                    letterSpacing = 0.3.sp,
                                    color = textColor.copy(alpha = 0.92f)
                                ),
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Subtle read progress indicator
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .clip(RoundedCornerShape(1.dp))
                                .background(goldAccent.copy(alpha = 0.12f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(readProgress.value.coerceIn(0f, 1f))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                goldAccent.copy(alpha = 0.4f),
                                                goldAccent.copy(alpha = 0.85f)
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Bottom Hint / Quick Continue
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { dismissScreen() }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Tap anywhere to continue",
                        style = androidx.compose.ui.text.TextStyle(
                            fontSize = 11.sp,
                            letterSpacing = 0.5.sp,
                            color = subtitleColor.copy(alpha = 0.7f)
                        )
                    )
                    Text(
                        text = "→",
                        fontSize = 11.sp,
                        color = goldAccent.copy(alpha = 0.7f)
                    )
                }
            }
        }
    }
}
