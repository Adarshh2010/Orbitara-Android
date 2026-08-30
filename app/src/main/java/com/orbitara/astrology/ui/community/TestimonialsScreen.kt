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
    var activeStoryIndex by remember { mutableIntStateOf(0) }
    var expandedInsightStoryId by remember { mutableStateOf<String?>(null) }

    val categories = listOf("All Stories", "Teaching & Education", "Content & Media", "Business & Craft", "Healing & Care")

    val filteredStories = remember(selectedCategory) {
        if (selectedCategory == "All Stories") ASTROLOGY_SEEKER_STORIES
        else ASTROLOGY_SEEKER_STORIES.filter { it.category == selectedCategory }
    }

    LaunchedEffect(filteredStories) {
        if (activeStoryIndex >= filteredStories.size) {
            activeStoryIndex = 0
        }
    }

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
                .navigationBarsPadding()
                .padding(horizontal = CosmicSpacing.Medium.dp)
                .padding(bottom = 16.dp),
        ) {
            // ── Top Navigation Bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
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
                        modifier = Modifier.size(20.dp)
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
                        text = "What Seekers Discover",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LabelPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // ── Compact Single-Row Proof Strip ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                    .background(SystemDarkElevated)
                    .border(0.5.dp, SeparatorColor, RoundedCornerShape(CosmicRadius.Medium.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "4.9",
                            style = OrbitaraNumeric,
                            color = AccentGold,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Rating",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelSecondary,
                            fontSize = 11.sp
                        )
                    }
                    Text(text = "•", color = LabelTertiary, fontSize = 10.sp)
                    Text(
                        text = "500K+ Documented Journeys",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelSecondary,
                        fontSize = 11.sp
                    )
                    Text(text = "•", color = LabelTertiary, fontSize = 10.sp)
                    Text(
                        text = "NASA Ephemeris",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // ── Interactive Horizontal Category Filter Chips ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { category ->
                    val isSelected = category == selectedCategory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CosmicRadius.Full.dp))
                            .background(if (isSelected) AccentGold.copy(alpha = 0.16f) else SystemDarkElevated)
                            .border(
                                width = if (isSelected) 1.dp else 0.5.dp,
                                color = if (isSelected) AccentGold else SeparatorColor,
                                shape = RoundedCornerShape(CosmicRadius.Full.dp)
                            )
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                selectedCategory = category
                            }
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = category,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) LabelPrimary else LabelSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // ── Interactive Seeker Stories Carousel (Zero Over-Scroll) ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                if (filteredStories.isNotEmpty()) {
                    val currentStory = filteredStories[activeStoryIndex.coerceIn(0, filteredStories.lastIndex)]
                    val isExpanded = expandedInsightStoryId == currentStory.id

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                            .background(SystemDarkElevated)
                            .border(0.6.dp, SeparatorColor, RoundedCornerShape(CosmicRadius.Large.dp))
                            .clickable {
                                haptic.play(HapticFeedbackType.Light)
                                expandedInsightStoryId = if (isExpanded) null else currentStory.id
                            }
                            .padding(20.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            // Header: Glyph Avatar + Seeker Info
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(SystemDarkBackground)
                                        .border(0.8.dp, AccentGold.copy(alpha = 0.6f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = currentStory.glyphSymbol,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = AccentGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = currentStory.author,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = LabelPrimary
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = "Verified Seeker",
                                            tint = AccentGold,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                    Text(
                                        text = currentStory.role,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = LabelSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Astrological placements tag
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(CardBackgroundElevated)
                                    .border(0.5.dp, SeparatorColor, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = currentStory.astrologicalPlacements,
                                    style = OrbitaraTechnical,
                                    color = AccentGold,
                                    fontSize = 10.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Seeker Quote
                            Text(
                                text = currentStory.quote,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontStyle = FontStyle.Italic,
                                    lineHeight = 22.sp
                                ),
                                color = LabelPrimary
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // Breakthrough Pill
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(SystemDarkBackground)
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = AccentGold,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = currentStory.pathFound,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentIvory,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            // Interactive expandable insight
                            AnimatedVisibility(
                                visible = isExpanded,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Column(modifier = Modifier.padding(top = 12.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(AccentGold.copy(alpha = 0.08f))
                                            .border(0.5.dp, AccentGold.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                            .padding(10.dp)
                                    ) {
                                        Text(
                                            text = "Ephemeris Context: ${currentStory.keyInsight}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AccentGold,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = if (isExpanded) "Tap to collapse context" else "Tap card to inspect ephemeris context",
                                style = MaterialTheme.typography.labelSmall,
                                color = LabelTertiary,
                                fontSize = 10.sp,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Carousel Page Indicators (Dots & Next/Prev Controls)
            if (filteredStories.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    filteredStories.indices.forEach { idx ->
                        val isActive = idx == activeStoryIndex
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (isActive) 8.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (isActive) AccentGold else SeparatorColor)
                                .clickable {
                                    haptic.play(HapticFeedbackType.Selection)
                                    activeStoryIndex = idx
                                }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // ── Primary Action Button ──
            GoldenButton(
                text = if (onContinue != null) "Continue to Generate Chart" else "Explore Your Birth Blueprint",
                onClick = {
                    if (onContinue != null) onContinue() else onUnlockPro()
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Subtle, un-highlighted FAQ line — user taps only if they need
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptic.play(HapticFeedbackType.Light)
                        showComparisonSheet = true
                    }
                    .padding(vertical = 4.dp),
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
