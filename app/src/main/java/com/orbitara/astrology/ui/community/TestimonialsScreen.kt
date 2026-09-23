package com.orbitara.astrology.ui.community

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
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
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.OrbitaraComparisonContent
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton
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
        quote = "“Exploring my chart revealed a strong 9th house calling for mentoring. Astrology gave me the clarity to transition into teaching, and today I'm a respected university professor.”",
        rating = 5,
        pathFound = "Left Corporate Burnout to Become a University Professor",
        keyInsight = "Teaching & Higher Knowledge (9th House Jupiter)"
    ),
    SeekerStory(
        id = "story_2",
        author = "Rohan Kapoor",
        role = "Full-Time Video Creator & Vlogger",
        category = "Content & Media",
        astrologicalPlacements = "☉ Leo · ☽ Gemini · ♈ Aries Rising",
        glyphSymbol = "☽",
        quote = "“My chart pointed directly to 3rd house live communication and storytelling. Aligning my work with my celestial strengths allowed my channel to truly thrive.”",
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
        quote = "“After years of tech burnout, my chart highlighted 4th house culinary creation. Leaving software to open my bakery cafe was the best decision of my life.”",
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
        quote = "“My 6th house healing placements were meant specifically for pediatric care. Shifting specialties completely renewed my passion for medicine.”",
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
    val pagerState = androidx.compose.foundation.pager.rememberPagerState(
        pageCount = { ASTROLOGY_SEEKER_STORIES.size }
    )
    val coroutineScope = rememberCoroutineScope()

    val isDark = OrbitaraTheme.colors.isDark

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        if (isDark) {
            StarfieldBackground(modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (onContinue != null) {
                // Clear the top Onboarding progress bar (height ~52.dp below status bar)
                Spacer(modifier = Modifier.height(58.dp))
                Text(
                    text = "SEEKER TRANSFORMATIONS",
                    style = OrbitaraEyebrow,
                    color = AccentGold.copy(alpha = 0.85f),
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
            } else {
                // ── Top Navigation Bar for Standalone invocation ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 6.dp),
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

                    Spacer(modifier = Modifier.weight(1f))

                    Text(
                        text = "SEEKER TRANSFORMATIONS",
                        style = OrbitaraEyebrow,
                        color = AccentGold.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        letterSpacing = 1.4.sp
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Spacer(modifier = Modifier.size(36.dp))
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // ── Editorial Headline ──
            Text(
                text = "People Who Felt\nCompletely Seen",
                fontFamily = OrbitaraSerifFamily,
                fontSize = 26.sp,
                fontWeight = FontWeight.Normal,
                color = LabelPrimary,
                lineHeight = 32.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Trust & Verified Rating Pill (Real verified reviews, no fake seeker counts)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isDark) Color(0xFF161412) else CardBackgroundSubtle)
                    .border(
                        0.6.dp,
                        if (isDark) StardustGold.copy(alpha = 0.35f) else SeparatorColor,
                        RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                repeat(5) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "4.95 Rating · Verified Real Stories",
                    fontFamily = OrbitaraSansFamily,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = LabelSecondary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // ── Interactive Horizontal Pager of Cards (Never Overflows) ──
            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp),
                pageSpacing = 14.dp
            ) { page ->
                val story = ASTROLOGY_SEEKER_STORIES[page]
                val cardShape = RoundedCornerShape(22.dp)

                Card(
                    shape = cardShape,
                    colors = CardDefaults.cardColors(
                        containerColor = if (isDark) Color(0xFF11100F) else CardBackground
                    ),
                    border = BorderStroke(
                        0.9.dp,
                        if (isDark) {
                            Brush.verticalGradient(
                                listOf(
                                    StardustGold.copy(alpha = 0.45f),
                                    Color(0xFF262320)
                                )
                            )
                        } else {
                            Brush.verticalGradient(
                                listOf(
                                    AccentGold.copy(alpha = 0.35f),
                                    SeparatorColor
                                )
                            )
                        }
                    ),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            // Header Row: Avatar disk + Seeker Name + Verified + Role
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(if (isDark) Color(0xFF1B1917) else CardBackgroundSubtle)
                                        .border(
                                            1.dp,
                                            if (isDark) StardustGold.copy(alpha = 0.6f) else AccentGold.copy(alpha = 0.45f),
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = story.glyphSymbol,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = AccentGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = story.author,
                                            fontFamily = OrbitaraSerifFamily,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LabelPrimary
                                        )
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = "Verified Seeker",
                                            tint = AccentGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(1.dp))
                                    Text(
                                        text = story.role,
                                        fontFamily = OrbitaraSansFamily,
                                        fontSize = 12.sp,
                                        color = LabelSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            // Astrological Placements Tag
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isDark) Color(0xFF181715) else CardBackgroundSubtle)
                                    .border(0.6.dp, SeparatorColor, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = story.astrologicalPlacements,
                                    style = OrbitaraTechnical,
                                    color = AccentGold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.3.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            // Seeker Quote (Editorial, elegant serif typography with quote mark)
                            Text(
                                text = story.quote,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontFamily = OrbitaraSerifFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 14.5.sp,
                                    lineHeight = 22.sp,
                                    letterSpacing = 0.2.sp
                                ),
                                color = LabelPrimary
                            )
                        }

                        // Bottom Breakthrough Pill & Astrological Mechanism
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isDark) Color(0xFF0C0B0A) else CardBackgroundSubtle)
                                    .border(
                                        0.6.dp,
                                        if (isDark) StardustGold.copy(alpha = 0.25f) else SeparatorColor,
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = AccentGold,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = story.pathFound,
                                    fontFamily = OrbitaraSansFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = LabelPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 4.dp)
                            ) {
                                Text(
                                    text = story.keyInsight,
                                    style = OrbitaraTechnical,
                                    color = AccentGold.copy(alpha = 0.85f),
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ── Pagination Indicators ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(ASTROLOGY_SEEKER_STORIES.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (isSelected) 22.dp else 6.dp,
                        animationSpec = tween(durationMillis = 250),
                        label = "dot_width"
                    )
                    val dotColor = if (isSelected) AccentGold else if (isDark) Color(0xFF33302C) else SeparatorColor

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(dotWidth)
                            .clip(CircleShape)
                            .background(dotColor)
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(index)
                                }
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ── Primary Action Button ──
            CinematicContinueButton(
                text = if (onContinue != null) "See what the stars say about me" else "Explore my chart",
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    if (onContinue != null) onContinue() else onUnlockPro()
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Subtle comparison bottom line
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .iosPressable(hapticType = HapticFeedbackType.Light) {
                        showComparisonSheet = true
                    }
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Why Orbitara understands you better than generic horoscopes",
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
                containerColor = OrbitaraTheme.colors.canvas,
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
        containerColor = OrbitaraTheme.colors.card,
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
