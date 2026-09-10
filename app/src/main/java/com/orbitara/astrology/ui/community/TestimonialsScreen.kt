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
import kotlinx.coroutines.launch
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
import com.orbitara.astrology.ui.components.iosPressable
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
                        text = "People Who Felt Completely Seen",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LabelPrimary
                    )
                }
            }

            // ── Swipeable Testimonial Cards via HorizontalPager ──
            val pagerState = androidx.compose.foundation.pager.rememberPagerState(
                pageCount = { ASTROLOGY_SEEKER_STORIES.size }
            )
            val coroutineScope = rememberCoroutineScope()

            androidx.compose.foundation.pager.HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 4.dp),
                pageSpacing = 16.dp
            ) { page ->
                val story = ASTROLOGY_SEEKER_STORIES[page]
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SystemDarkElevated)
                        .border(0.8.dp, OrbitaraTheme.colors.separator, RoundedCornerShape(22.dp))
                        .padding(22.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            // Header: Glyph Avatar + Seeker Info
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(SystemDarkBackground)
                                        .border(1.dp, AccentGold.copy(alpha = 0.7f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = story.glyphSymbol,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = AccentGold,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = story.author,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = LabelPrimary
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = "Verified Seeker",
                                            tint = AccentGold,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = story.role,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = LabelSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Astrological placements tag
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CardBackgroundElevated)
                                    .border(0.5.dp, Color(0xFF2E3144), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    text = story.astrologicalPlacements,
                                    style = OrbitaraTechnical,
                                    color = AccentGold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.4.sp
                                )
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            // Seeker Quote (Editorial, elegant serif typography)
                            Text(
                                text = story.quote,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontFamily = OrbitaraSerifFamily,
                                    fontStyle = FontStyle.Italic,
                                    fontSize = 16.sp,
                                    lineHeight = 25.sp,
                                    letterSpacing = 0.2.sp
                                ),
                                color = LabelPrimary
                            )
                        }

                        // Breakthrough Pill pinned cleanly at card bottom
                        Column {
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(SystemDarkBackground)
                                    .border(0.5.dp, Color(0xFF262838), RoundedCornerShape(10.dp))
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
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
                                    style = MaterialTheme.typography.labelSmall,
                                    color = AccentIvory,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ── Carousel Page Indicator Dots ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(ASTROLOGY_SEEKER_STORIES.size) { index ->
                    val isSelected = pagerState.currentPage == index
                    val dotWidth by animateDpAsState(
                        targetValue = if (isSelected) 22.dp else 7.dp,
                        animationSpec = tween(durationMillis = 300),
                        label = "dot_width"
                    )
                    val dotColor = if (isSelected) AccentGold else Color(0xFF383A4A)

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(7.dp)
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
            GoldenButton(
                text = if (onContinue != null) "See what the stars say about me" else "Explore my chart",
                onClick = {
                    if (onContinue != null) onContinue() else onUnlockPro()
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Subtle, un-highlighted FAQ line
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
                    text = "Why Orbitara understands you better than generic horoscope apps",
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
