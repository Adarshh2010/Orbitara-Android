package com.orbitara.astrology.ui.home

import com.orbitara.astrology.ui.components.OrbitaraGlyphs

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay

/**
 * Hardcoded Tier-1 provocative astrological insights & high-conversion chat questions.
 */
data class CosmicInsightPrompt(
    val category: String,
    val badge: String,
    val insightTemplate: String,
    val questionTemplate: String
)

val TIER_1_INSIGHT_PROMPTS = listOf(
    // ── Rahu & 5th House (User explicitly requested) ──
    CosmicInsightPrompt(
        category = "5TH HOUSE TRANSIT",
        badge = "Rahu Electric Surge",
        insightTemplate = "Your Rahu is activating your 5th house of raw creativity and passionate attraction.",
        questionTemplate = "Who is secretly thinking about me tonight and what are their true intentions?"
    ),
    CosmicInsightPrompt(
        category = "KARMIC AXIS",
        badge = "Destiny Shift",
        insightTemplate = "With Ketu in your 11th house, old connections are dissolving to make room for your fated circle.",
        questionTemplate = "Who in my immediate circle is draining my energy, and whom should I trust?"
    ),
    // ── 1-Year Forecast (User explicitly requested) ──
    CosmicInsightPrompt(
        category = "ANNUAL TIMELINE",
        badge = "2026 Forecast",
        insightTemplate = "A major planetary conjunction approaches your midheaven, pointing to a career watershed.",
        questionTemplate = "What will happen in my love and career over the next one year?"
    ),
    CosmicInsightPrompt(
        category = "SECRET THOUGHTS",
        badge = "Subconscious Mirror",
        insightTemplate = "Neptune casts a soft aspect on your 8th house of unsaid desires and unspoken bonds.",
        questionTemplate = "Is the person I cannot stop thinking about also thinking about me?"
    ),
    CosmicInsightPrompt(
        category = "SATURN RETURN",
        badge = "Karmic Master",
        insightTemplate = "Saturn is testing your emotional boundaries — an old chapter is closing permanently.",
        questionTemplate = "What karmic lesson am I finally finishing so I can move forward?"
    ),
    CosmicInsightPrompt(
        category = "FINANCIAL BREAKTHROUGH",
        badge = "Jupiter 2nd House",
        insightTemplate = "Jupiter forms a trine to your wealth sector, opening unexpected financial doorways.",
        questionTemplate = "When will my next major financial breakthrough arrive?"
    ),
    CosmicInsightPrompt(
        category = "SOULMATE BLUEPRINT",
        badge = "Venus Conjunction",
        insightTemplate = "Venus enters an exalted degree in your 7th house: mutual recognition is imminent.",
        questionTemplate = "Is my current partner my true soulmate, or is someone else destined for me?"
    ),
    CosmicInsightPrompt(
        category = "CAREER ELEVATION",
        badge = "Mars Ambition",
        insightTemplate = "Mars ignites your ascendant degree, demanding bold action on an idea you buried.",
        questionTemplate = "What business or career move will make me wealthy over the next 6 months?"
    ),
    CosmicInsightPrompt(
        category = "INNER SHADOW",
        badge = "Moon Void",
        insightTemplate = "A subtle lunar void exposes the real reason behind your recent burnout.",
        questionTemplate = "Why do I feel anxious when everything on paper seems fine?"
    ),
    CosmicInsightPrompt(
        category = "UNSEEN ADMIRER",
        badge = "12th House Secret",
        insightTemplate = "A 12th house transit suggests someone close to you is masking intense feelings.",
        questionTemplate = "Who has hidden feelings for me that they haven't dared to confess?"
    ),
    CosmicInsightPrompt(
        category = "LIFE PURPOSE",
        badge = "Dharma Calling",
        insightTemplate = "Your North Node highlights a forgotten childhood gift ready to be monetized.",
        questionTemplate = "What is my soul's true purpose and why was I born under my sign?"
    ),
    CosmicInsightPrompt(
        category = "TRAVEL & EXPANSION",
        badge = "9th House Horizon",
        insightTemplate = "Planetary coordinates indicate a physical relocation or foreign opportunity aligning.",
        questionTemplate = "Should I move or travel soon? Where in the world is my luck strongest?"
    ),
    CosmicInsightPrompt(
        category = "FAMILY & ROOTS",
        badge = "4th House Ancestral",
        insightTemplate = "An ancestral astrological pattern is ready to be healed through your choices.",
        questionTemplate = "What generational cycle am I breaking in my family lineage?"
    ),
    CosmicInsightPrompt(
        category = "MAGNETIC ATTRACTION",
        badge = "Pluto Magnetism",
        insightTemplate = "Pluto aspects your charisma axis: people will react intensely to your presence this week.",
        questionTemplate = "How can I tap into my deepest magnetism to attract what I desire?"
    ),
    CosmicInsightPrompt(
        category = "HEALING RETROGRADE",
        badge = "Mercury Clarity",
        insightTemplate = "Mercury clears a past misunderstanding — expect an unexpected text or message.",
        questionTemplate = "Will that person from my past reach out to apologize or reconnect?"
    ),
    CosmicInsightPrompt(
        category = "HEALTH & VITALITY",
        badge = "6th House Solar",
        insightTemplate = "The Sun illuminates your daily rhythms: your physical energy is resetting.",
        questionTemplate = "What dietary or spiritual routine will double my mental stamina right now?"
    ),
    CosmicInsightPrompt(
        category = "KARMIC CONTRACTS",
        badge = "Vertex Axis",
        insightTemplate = "Your Vertex point is triggered: you are about to encounter a fated individual.",
        questionTemplate = "How will I recognize the next person who changes the trajectory of my life?"
    ),
    CosmicInsightPrompt(
        category = "CREATIVE BRILLIANCE",
        badge = "Uranus Spark",
        insightTemplate = "Uranus sends sudden intuitive flashes — write down the idea you had this morning.",
        questionTemplate = "Which creative project of mine will succeed beyond my expectations?"
    ),
    CosmicInsightPrompt(
        category = "LOVE TIMELINE",
        badge = "7th House Eclipse",
        insightTemplate = "The impending lunar cycle clears outdated relationship contracts from your aura.",
        questionTemplate = "What month in the coming year is my highest romantic peak?"
    ),
    CosmicInsightPrompt(
        category = "COSMIC PROTECTION",
        badge = "Jupiter Shield",
        insightTemplate = "Jupiter casts a protective aspect over your private affairs and personal peace.",
        questionTemplate = "Are my spiritual guides protecting me from negative intentions around me?"
    ),
    CosmicInsightPrompt(
        category = "DECISION POINT",
        badge = "Crossroads Transit",
        insightTemplate = "Two paths are lying ahead. Your planetary rulers advise clarity over compromise.",
        questionTemplate = "Between the two choices I am debating, which one aligns with my destiny?"
    ),
    CosmicInsightPrompt(
        category = "SECRET GIFTS",
        badge = "8th House Occult",
        insightTemplate = "Your latent psychic intuition is sharp today: pay attention to your dreams tonight.",
        questionTemplate = "What psychic or intuitive ability do I have that I haven't developed yet?"
    ),
    CosmicInsightPrompt(
        category = "PUBLIC RECOGNITION",
        badge = "10th House Zenith",
        insightTemplate = "A spotlight is turning toward your work. Influential figures are observing you.",
        questionTemplate = "When will my hard work finally be acknowledged by leaders and peers?"
    ),
    CosmicInsightPrompt(
        category = "LETTING GO",
        badge = "Chiron Healing",
        insightTemplate = "Chiron touches your core wound: you are finally ready to forgive without forgetting.",
        questionTemplate = "What must I release today to step into my highest frequency?"
    ),
    CosmicInsightPrompt(
        category = "SOVEREIGN WEALTH",
        badge = "Venus & Mars Trine",
        insightTemplate = "Venus and Mars unite in harmony: your negotiation power is at an all-time high.",
        questionTemplate = "How can I ask for more money or raise my rates with total certainty?"
    )
)

/**
 * Compact, High-Conversion Banner replacing the Home Screen search bar.
 *
 * Designed to fit seamlessly into any theme (Solar Parchment or Celestial Obsidian).
 * Displays a rotating series of 25+ deeply connecting astrological prompts.
 * Tapping directly submits the question to Ask / Chat with instant responsiveness.
 */
@Composable
fun CosmicInsightBanner(
    userProfile: UserProfile,
    onAskQuestion: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark

    val signName = userProfile.zodiacSign?.name ?: "Zodiac"
    val firstName = userProfile.name.trim().split(" ").firstOrNull()?.takeIf { it.isNotBlank() }?.replaceFirstChar { it.uppercase() }

    var currentIndex by remember { mutableIntStateOf(0) }

    // Auto-rotate every 7 seconds
    LaunchedEffect(Unit) {
        while (true) {
            delay(7000)
            currentIndex = (currentIndex + 1) % TIER_1_INSIGHT_PROMPTS.size
        }
    }

    val item = TIER_1_INSIGHT_PROMPTS[currentIndex]

    // Personalize copy
    val personalizedInsight = remember(item, firstName, signName) {
        item.insightTemplate
            .replace("Your sign", signName)
            .replace("your sign", signName)
    }

    val personalizedQuestion = remember(item, firstName) {
        item.questionTemplate
    }

    val bannerShape = RoundedCornerShape(22.dp)
    val cardBg = if (isDark) Color(0xFF141724) else Color(0xFFFAF7F0)
    val borderColor = if (isDark) Color(0xFF2C324B) else Color(0xFFD0C6B5)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.98f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh),
        label = "banner_scale"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(bannerShape)
            .background(cardBg)
            .border(1.dp, borderColor, bannerShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    SubscriptionManager.autoSubmitQuestion.value = personalizedQuestion
                    onAskQuestion()
                }
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // ── Top Eyebrow Row ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Pulsating Golden Dot
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(AccentGold)
                    )
                    Spacer(modifier = Modifier.width(7.dp))
                    Text(
                        text = item.category,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = AccentGold,
                        fontSize = 11.sp,
                        letterSpacing = 1.1.sp
                    )
                }

                // Shuffle / Next Insight Pill Button
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.cardElevated.copy(alpha = 0.7f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                haptic.play(HapticFeedbackType.Light)
                                currentIndex = (currentIndex + 1) % TIER_1_INSIGHT_PROMPTS.size
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Next Insight",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${currentIndex + 1}/${TIER_1_INSIGHT_PROMPTS.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ── Animated Insight Narrative ──
            AnimatedContent(
                targetState = personalizedInsight,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(300)) + slideInVertically { it / 3 }) togetherWith
                            (fadeOut(animationSpec = tween(200)))
                },
                label = "insight_crossfade"
            ) { insightText ->
                Text(
                    text = insightText,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = palette.textPrimary,
                    fontSize = 13.5.sp,
                    lineHeight = 19.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ── Interactive Question Tap Chip ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (isDark) Color(0xFF1E2336) else Color(0xFFF2ECE1)
                    )
                    .border(
                        0.8.dp,
                        if (isDark) AccentGold.copy(alpha = 0.35f) else Color(0xFFC8BAA0),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = OrbitaraGlyphs.Orbit,
                        contentDescription = null,
                        tint = AccentGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = personalizedQuestion,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(AccentGold),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NorthEast,
                        contentDescription = "Ask",
                        tint = Color(0xFF0F1014),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}
