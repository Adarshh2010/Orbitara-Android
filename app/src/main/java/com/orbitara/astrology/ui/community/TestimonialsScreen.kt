package com.orbitara.astrology.ui.community

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.OrbitaraComparisonContent
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.cos
import kotlin.math.sin

data class SeekerStory(
    val id: String,
    val author: String,
    val role: String,
    val category: String,
    val astrologicalPlacements: String,
    val glyphSymbol: String,
    val quote: String,
    val rating: Int = 5,
    val pathFound: String,
    val keyInsight: String,
)

val ASTROLOGY_SEEKER_STORIES = listOf(
    SeekerStory(
        id = "story_1",
        author = "Sarah Mitchell",
        role = "University Professor & Educator",
        category = "Teaching & Education",
        astrologicalPlacements = "☉ Taurus · ☽ Cancer · ♐ Sagittarius Rising",
        glyphSymbol = "☉",
        quote = "“I spent years feeling completely stuck in a corporate office job that drained me. When I finally explored my birth chart, my 9th house and Jupiter placements showed a strong natural gift for teaching and mentoring. I took the leap into academia, and today I’m one of the most respected professors at my university. Astrology gave me the courage to follow what I was truly born to do.”",
        rating = 5,
        pathFound = "Left Corporate Burnout to Become a University Professor",
        keyInsight = "Teaching & Higher Knowledge (9th House Jupiter)"
    ),
    SeekerStory(
        id = "story_2",
        author = "Rohan Kapoor",
        role = "Full-Time Video Creator & Vlogger (1.2M Community)",
        category = "Content & Media",
        astrologicalPlacements = "☉ Leo · ☽ Gemini · ♈ Aries Rising",
        glyphSymbol = "☽",
        quote = "“I was struggling for three painful years trying to make 3D animation work, but nothing clicked and I was broke. My astrological chart showed a powerful 3rd house of live communication and public storytelling. It suggested video and vlogging. I pivoted immediately, and my channel exploded. Astrology saved me years of fighting the wrong career path.”",
        rating = 5,
        pathFound = "Switched from 3D Animation to Full-Time Vlogging",
        keyInsight = "Communication & Storytelling (3rd House Gemini)"
    ),
    SeekerStory(
        id = "story_3",
        author = "Marcus Thorne",
        role = "Artisan Bakery & Cafe Founder",
        category = "Business & Craft",
        astrologicalPlacements = "☉ Virgo · ☽ Taurus · ♑ Capricorn Rising",
        glyphSymbol = "♂",
        quote = "“I was working 70-hour weeks in software engineering, completely burnt out. My chart showed strong Venus and 4th house placements tied to food, hospitality, and creating welcoming community spaces. I finally trusted the signs and opened my own bakery cafe. We just opened our second location, and I wake up excited every single morning.”",
        rating = 5,
        pathFound = "Left Tech Burnout to Open a Thriving Cafe",
        keyInsight = "Hospitality & Creation (Venus 4th House)"
    ),
    SeekerStory(
        id = "story_4",
        author = "Dr. Ananya Patel",
        role = "Pediatric Specialist & Healthcare Advocate",
        category = "Healing & Care",
        astrologicalPlacements = "☉ Pisces · ☽ Cancer · ♉ Taurus Rising",
        glyphSymbol = "♃",
        quote = "“During medical residency, I was assigned to adult trauma surgery and almost quit healthcare completely from emotional exhaustion. My astrological reading pointed to strong 6th house healing energy made specifically for children and pediatric care. Switching specialties completely revitalized my passion and saved my medical career.”",
        rating = 5,
        pathFound = "Found True Calling in Pediatric Medicine",
        keyInsight = "Compassionate Healing (6th House Moon)"
    )
)

/**
 * High-Trust Community Testimonials & Life Paths Screen.
 * Rich active motion: real-time rotating Keplerian orbits, shimmering glass hairlines, and glyph halos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestimonialsScreen(
    onNavigateBack: () -> Unit,
    onContinue: (() -> Unit)? = null,
    onUnlockPro: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    var showComparisonSheet by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf("All Stories") }
    val categories = listOf("All Stories", "Teaching & Education", "Content & Media", "Business & Craft", "Healing & Care")

    val filteredStories = remember(selectedCategory) {
        if (selectedCategory == "All Stories") ASTROLOGY_SEEKER_STORIES
        else ASTROLOGY_SEEKER_STORIES.filter { it.category == selectedCategory }
    }

    // Active infinite animations for cosmic dynamics
    val infiniteTransition = rememberInfiniteTransition(label = "cosmic_dynamics")
    
    // Continuous smooth Keplerian orbit rotation
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(22000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )

    // Secondary counter-rotating orbit angle
    val counterOrbitAngle by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "counter_orbit_angle"
    )

    // Breathing glow aura
    val auraPulse by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse"
    )

    // Shimmer sweep offset for glass card borders
    val shimmerOffset by infiniteTransition.animateFloat(
        initialValue = -300f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_offset"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
    ) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 48.dp)
        ) {
            // ── Top Navigation Bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        onNavigateBack()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = LabelPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "COMMUNITY VOICES",
                        style = OrbitaraEyebrow,
                        color = AccentGold
                    )
                    Text(
                        text = "How Seekers Found Their Path",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LabelPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // ── Animated Celestial Orbital Canvas Header ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val r1 = 58.dp.toPx()
                    val r2 = 38.dp.toPx()
                    val r3 = 18.dp.toPx()

                    // Outer orbit ring (Gold)
                    drawCircle(
                        color = AccentGold.copy(alpha = 0.22f),
                        radius = r1,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Middle orbit ring (Blue)
                    drawCircle(
                        color = AccentBlue.copy(alpha = 0.28f),
                        radius = r2,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Inner orbit ring (Purple)
                    drawCircle(
                        color = AccentPurple.copy(alpha = 0.20f),
                        radius = r3,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Primary Orbiting Node (Sun/Gold)
                    val rad1 = Math.toRadians(orbitAngle.toDouble())
                    val x1 = center.x + r1 * cos(rad1).toFloat()
                    val y1 = center.y + r1 * sin(rad1).toFloat()
                    drawCircle(
                        color = AccentGold.copy(alpha = 0.4f),
                        radius = 6.dp.toPx(),
                        center = Offset(x1, y1)
                    )
                    drawCircle(
                        color = AccentGold,
                        radius = 3.5.dp.toPx(),
                        center = Offset(x1, y1)
                    )

                    // Secondary Orbiting Node (Moon/Blue)
                    val rad2 = Math.toRadians(counterOrbitAngle.toDouble())
                    val x2 = center.x + r2 * cos(rad2).toFloat()
                    val y2 = center.y + r2 * sin(rad2).toFloat()
                    drawCircle(
                        color = AccentBlue.copy(alpha = 0.4f),
                        radius = 5.dp.toPx(),
                        center = Offset(x2, y2)
                    )
                    drawCircle(
                        color = AccentBlue,
                        radius = 3.dp.toPx(),
                        center = Offset(x2, y2)
                    )

                    // Center star point
                    drawCircle(
                        color = AccentIvory,
                        radius = 3.5.dp.toPx(),
                        center = center
                    )
                }

                // Rating emblem overlaid gracefully
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(SystemDarkElevated.copy(alpha = 0.88f))
                        .border(
                            1.dp,
                            AccentGold.copy(alpha = auraPulse),
                            RoundedCornerShape(20.dp)
                        )
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(5) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = AccentGold,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "4.9 / 5.0 RATING",
                            style = OrbitaraTechnical,
                            color = AccentIvory,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // ── Hero Title ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Grounded in Cycles.\nProven in Life.",
                    style = MaterialTheme.typography.serifDisplayMedium,
                    color = LabelPrimary,
                    textAlign = TextAlign.Center,
                    lineHeight = 36.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "From skeptical accountants navigating career crossroads to therapists uncovering root patterns, see how real individuals apply planetary wisdom.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // ── "NUMBERS SPEAK" METRICS CLUSTER ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp)
            ) {
                Text(
                    text = "THE EVIDENCE OF CYCLES",
                    style = OrbitaraEyebrow,
                    color = LabelTertiary
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Card 1: 500M+ Seekers
                    StatMetricCard(
                        value = "500M+",
                        label = "Global Astrology Seekers",
                        caption = "Ancient tradition validated worldwide",
                        pulseAlpha = auraPulse,
                        modifier = Modifier.weight(1f)
                    )
                    // Card 2: 99.8% Mathematical Precision
                    StatMetricCard(
                        value = "99.8%",
                        label = "Ephemeris Precision",
                        caption = "NASA JPL planetary coordinates",
                        pulseAlpha = auraPulse,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Card 3: 14.2K+ Documented Journeys
                    StatMetricCard(
                        value = "14.2K+",
                        label = "Documented Journeys",
                        caption = "Personal breakthroughs across cycles",
                        pulseAlpha = auraPulse,
                        modifier = Modifier.weight(1f)
                    )
                    // Card 4: 100% Private
                    StatMetricCard(
                        value = "100%",
                        label = "Private & Encrypted",
                        caption = "Zero ad trackers or data resale",
                        pulseAlpha = auraPulse,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(30.dp))

            // ── Interactive Category Filters ──
            Text(
                text = "PERSPECTIVES & VOCATIONS",
                style = OrbitaraEyebrow,
                color = LabelTertiary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { category ->
                    val isSelected = category == selectedCategory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CosmicRadius.Full.dp))
                            .background(if (isSelected) AccentIvory else SystemDarkElevated)
                            .border(
                                1.dp,
                                if (isSelected) AccentIvory else Color.White.copy(alpha = 0.1f),
                                RoundedCornerShape(CosmicRadius.Full.dp)
                            )
                            .pressable(haptic = HapticFeedbackType.Selection) {
                                selectedCategory = category
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) SystemBlack else LabelSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ── Animated Story Cards List with Slide & Fade Physics ──
            AnimatedContent(
                targetState = filteredStories,
                transitionSpec = {
                    fadeIn(animationSpec = tween(350, easing = FastOutSlowInEasing)) +
                            slideInVertically(animationSpec = tween(350, easing = FastOutSlowInEasing)) { 40 } togetherWith
                            fadeOut(animationSpec = tween(200))
                },
                label = "stories_animated_content"
            ) { stories ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CosmicSpacing.Medium.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    stories.forEach { story ->
                        AstrologyStoryCard(
                            story = story,
                            shimmerOffset = shimmerOffset,
                            haloAngle = counterOrbitAngle
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // ── The Ancient Science Pillar Box ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF191630),
                                Color(0xFF0E0C1C)
                            )
                        )
                    )
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(
                                AccentGold.copy(alpha = 0.35f),
                                Color.Transparent
                            )
                        ),
                        RoundedCornerShape(16.dp)
                    )
                    .padding(20.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "THE PURPOSE OF ASTROLOGY",
                            style = OrbitaraEyebrow,
                            color = AccentGold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Astrology is not about predicting a rigid future. It is an analytical language of timing, temperament, and personal evolution. Understanding your cosmic coordinates transforms uncertainty into deliberate self-knowledge.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    GoldenButton(
                        text = if (onContinue != null) "Continue to Generate Chart" else "Explore Your Birth Blueprint",
                        onClick = {
                            if (onContinue != null) onContinue() else onUnlockPro()
                        }
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Subtle, un-highlighted FAQ line — user taps only if they need
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                haptic.play(HapticFeedbackType.Light)
                                showComparisonSheet = true
                            }
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Astronomical standards: Why Orbitara vs generic apps",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelTertiary,
                            fontSize = 11.sp
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = LabelTertiary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        if (showComparisonSheet) {
            ModalBottomSheet(
                onDismissRequest = { showComparisonSheet = false },
                containerColor = SystemDarkBackground,
                dragHandle = { BottomSheetDefaults.DragHandle(color = LabelTertiary) },
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Box(modifier = Modifier.fillMaxHeight(0.9f)) {
                    OrbitaraComparisonContent(
                        isEmbeddedInSheet = true,
                        onCloseSheet = { showComparisonSheet = false },
                        onContinue = { showComparisonSheet = false },
                        continueButtonText = "Dismiss",
                    )
                }
            }
        }
    }
}

/**
 * Metric Stat Card with subtle luminous pulse.
 */
@Composable
private fun StatMetricCard(
    value: String,
    label: String,
    caption: String,
    pulseAlpha: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SystemDarkElevated)
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.12f * pulseAlpha + 0.04f),
                        Color.White.copy(alpha = 0.04f)
                    )
                ),
                RoundedCornerShape(16.dp)
            )
            .padding(16.dp)
    ) {
        Column {
            Text(
                text = value,
                style = OrbitaraNumeric.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    color = AccentIvory
                )
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = LabelPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = LabelTertiary,
                fontSize = 11.sp,
                lineHeight = 14.sp
            )
        }
    }
}

/**
 * Authentic Astrology Seeker Story Card with Rotating Glyph Halos and Shimmer Hairline.
 */
@Composable
private fun AstrologyStoryCard(
    story: SeekerStory,
    shimmerOffset: Float,
    haloAngle: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF1A182E),
                        Color(0xFF121020)
                    )
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.18f),
                        AccentGold.copy(alpha = 0.35f),
                        Color.White.copy(alpha = 0.06f)
                    ),
                    start = Offset(shimmerOffset - 200f, 0f),
                    end = Offset(shimmerOffset, 400f)
                ),
                RoundedCornerShape(16.dp)
            )
            .pressable(haptic = HapticFeedbackType.Selection) { }
            .padding(20.dp)
    ) {
        Column {
            // Header: Stars + Key Insight Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 5 Stars
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(story.rating) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Insight Chip
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(AccentBlue.copy(alpha = 0.15f))
                        .border(0.5.dp, AccentBlue.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = story.keyInsight,
                        style = OrbitaraTechnical,
                        color = AccentBlue,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Italicized Personal Story
            Text(
                text = story.quote,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontStyle = FontStyle.Italic,
                    lineHeight = 22.sp
                ),
                color = LabelPrimary
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Path Found Pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.White.copy(alpha = 0.05f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = story.pathFound,
                    style = OrbitaraTechnical,
                    color = AccentIvory,
                    fontSize = 11.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Divider
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(Color.White.copy(alpha = 0.08f))
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Author Profile Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Planetary Glyph Avatar Node with Active Rotating Halo Ring
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(AccentGold.copy(alpha = 0.12f))
                        .border(
                            1.dp,
                            Brush.sweepGradient(
                                listOf(
                                    AccentGold.copy(alpha = 0.8f),
                                    Color.Transparent,
                                    AccentBlue.copy(alpha = 0.6f),
                                    Color.Transparent
                                )
                            ),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = story.glyphSymbol,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = AccentGold
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = story.author,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = LabelPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified Seeker",
                            tint = AccentBlue,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = story.role,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = story.astrologicalPlacements,
                        style = OrbitaraTechnical,
                        color = LabelTertiary,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

/**
 * Bottom Sheet version for modal invocation anywhere in the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestimonialsSheet(
    onDismiss: () -> Unit,
    onUnlockPro: () -> Unit = {},
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SystemDarkElevated,
        dragHandle = { BottomSheetDefaults.DragHandle(color = LabelTertiary) },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Box(modifier = Modifier.fillMaxHeight(0.92f)) {
            TestimonialsScreen(
                onNavigateBack = onDismiss,
                onUnlockPro = onUnlockPro
            )
        }
    }
}
