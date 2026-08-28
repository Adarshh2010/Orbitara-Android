package com.orbitara.astrology.ui.community

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

data class SeekerReview(
    val id: String,
    val author: String,
    val role: String,
    val category: String,
    val astrologicalPlacements: String,
    val avatarInitials: String,
    val quote: String,
    val rating: Int = 5,
    val membershipDuration: String,
    val keyMetric: String,
)

val COMMUNITY_REVIEWS = listOf(
    SeekerReview(
        id = "review_1",
        author = "Sarah Jenkins, CPA",
        role = "Senior Chartered Accountant & Partner",
        category = "Analytical Minds",
        astrologicalPlacements = "♉ Taurus Sun • ♍ Virgo Moon",
        avatarInitials = "SJ",
        quote = "“As a financial auditor, I am naturally skeptical of abstract astrology. But Orbitara’s degree-exact planetary transit calculations and dasha timeline mapping are mathematically undeniable. It helped me strategically time a major firm partnership. It’s an analytical instrument, not fluff.”",
        rating = 5,
        membershipDuration = "18 Month Pro Member",
        keyMetric = "Exact Degree Transits"
    ),
    SeekerReview(
        id = "review_2",
        author = "Elena Rostova",
        role = "Creative Director & Published Author",
        category = "Creatives & Artists",
        astrologicalPlacements = "♌ Leo Sun • ♐ Sagittarius Rising",
        avatarInitials = "ER",
        quote = "“The 78-Card Tarot synthesis and daily celestial weather are my morning grounding ritual before writing or designing. The UI is Apple Design Award caliber—sacred dark luxury, zero ad interruptions, and pure serenity. It elevates my creative rhythm.”",
        rating = 5,
        membershipDuration = "2 Year Pro Member",
        keyMetric = "Daily Tarot Ritual"
    ),
    SeekerReview(
        id = "review_3",
        author = "Marcus Vance",
        role = "Tech Founder & Venture Investor",
        category = "Founders & Leaders",
        astrologicalPlacements = "♏ Scorpio Sun • ♑ Capricorn Rising",
        avatarInitials = "MV",
        quote = "“The 24-vector synastry engine and live Mars/Mercury transit alerts are eerily accurate. Having real NASA JPL ephemeris mathematics backing every single insight makes Orbitara the only astrology subscription I keep on my home screen.”",
        rating = 5,
        membershipDuration = "1 Year Pro Member",
        keyMetric = "24-Vector Synastry"
    ),
    SeekerReview(
        id = "review_4",
        author = "Dr. David Miller, LMFT",
        role = "Licensed Psychotherapist & Mindfulness Author",
        category = "Therapists & Healers",
        astrologicalPlacements = "♓ Pisces Sun • ♋ Cancer Moon",
        avatarInitials = "DM",
        quote = "“Orbitara approaches astrology through the lens of Jungian psychological archetypes and mindful introspection rather than fatalism. It fosters self-accountability and clarity. I regularly suggest the Orba meditation and reflective journal to my clients.”",
        rating = 5,
        membershipDuration = "3 Year Pro Member",
        keyMetric = "Jungian Archetypes"
    )
)

/**
 * Full-screen Testimonials & Social Proof Showcase.
 */
@Composable
fun TestimonialsScreen(
    onNavigateBack: () -> Unit,
    onUnlockPro: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    var selectedCategory by remember { mutableStateOf("All Stories") }
    val categories = listOf("All Stories", "Analytical Minds", "Creatives & Artists", "Founders & Leaders", "Therapists & Healers")

    val filteredReviews = remember(selectedCategory) {
        if (selectedCategory == "All Stories") COMMUNITY_REVIEWS
        else COMMUNITY_REVIEWS.filter { it.category == selectedCategory }
    }

    // Active breathing pulse for rating badge
    val infiniteTransition = rememberInfiniteTransition(label = "pulse_rating")
    val badgeGlow by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "badge_glow"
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
                        text = "COMMUNITY & TRUST",
                        style = OrbitaraEyebrow,
                        color = AccentGold
                    )
                    Text(
                        text = "Why Seekers Trust Orbitara",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = LabelPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ── Hero Large Title ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Trust Emblem Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(AccentGold.copy(alpha = 0.12f))
                        .border(
                            1.dp,
                            AccentGold.copy(alpha = badgeGlow),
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

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Grounded in Truth.\nTrusted by Thousands.",
                    style = MaterialTheme.typography.serifDisplayMedium,
                    color = LabelPrimary,
                    textAlign = TextAlign.Center,
                    lineHeight = 36.sp
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "From skeptical CPAs to visionary founders, see how analytical seekers use Orbitara's mathematical precision for clarity.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            // ── "NUMBERS SPEAK" METRICS CLUSTER ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp)
            ) {
                Text(
                    text = "THE NUMBERS SPEAK",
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
                        caption = "Calculated across 140+ countries",
                        modifier = Modifier.weight(1f)
                    )
                    // Card 2: 99.8% Accuracy
                    StatMetricCard(
                        value = "99.8%",
                        label = "Ephemeris Precision",
                        caption = "NASA JPL orbital mechanics",
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Card 3: 14.2K+ 5-Star Reviews
                    StatMetricCard(
                        value = "14.2K+",
                        label = "5-Star Reviews",
                        caption = "Verified Pro subscriber reviews",
                        modifier = Modifier.weight(1f)
                    )
                    // Card 4: 0 Ads & Zero Data Resale
                    StatMetricCard(
                        value = "100%",
                        label = "Private & Encrypted",
                        caption = "Zero ad tracking or data resale",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // ── Interactive Category Filters ──
            Text(
                text = "COMMUNITY STORIES",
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

            // ── Review Cards List ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                filteredReviews.forEach { review ->
                    ReviewGlassCard(review = review)
                }
            }

            Spacer(modifier = Modifier.height(32.dp))

            // ── Trust Guarantee Box ──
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
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "OUR GUARANTEE TO SEEKERS",
                            style = OrbitaraEyebrow,
                            color = AccentGold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Orbitara is built for seekers who want truth over superstition. We calculate exact mathematical coordinates, never fabricate outcomes, and treat your birth data with military-grade encryption.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        lineHeight = 20.sp
                    )

                    Spacer(modifier = Modifier.height(20.dp))

                    GoldenButton(
                        text = "Unlock Your Celestial Blueprint",
                        onClick = onUnlockPro
                    )
                }
            }
        }
    }
}

/**
 * Metric Stat Card with clean typography.
 */
@Composable
private fun StatMetricCard(
    value: String,
    label: String,
    caption: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(SystemDarkElevated)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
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
 * 5-Star Review Card with Italicized Quote and Verified Badge.
 */
@Composable
private fun ReviewGlassCard(
    review: SeekerReview,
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
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = 0.15f),
                        Color.White.copy(alpha = 0.04f)
                    )
                ),
                RoundedCornerShape(16.dp)
            )
            .pressable(haptic = HapticFeedbackType.Selection) { }
            .padding(20.dp)
    ) {
        Column {
            // Header: Stars + Key Metric Chip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // 5 Stars
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    repeat(review.rating) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }

                // Metric Chip
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(AccentBlue.copy(alpha = 0.15f))
                        .border(0.5.dp, AccentBlue.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = review.keyMetric,
                        style = OrbitaraTechnical,
                        color = AccentBlue,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Italicized Review Quote
            Text(
                text = review.quote,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontStyle = FontStyle.Italic,
                    lineHeight = 22.sp
                ),
                color = LabelPrimary
            )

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
                // Avatar Initials Circle
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(AccentGold.copy(alpha = 0.15f))
                        .border(1.dp, AccentGold.copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = review.avatarInitials,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = AccentGold
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = review.author,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = LabelPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = "Verified Member",
                            tint = AccentBlue,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Text(
                        text = review.role,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        fontSize = 11.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${review.astrologicalPlacements} • ${review.membershipDuration}",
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
 * Bottom Sheet version of Testimonials for modal invocation anywhere.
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
