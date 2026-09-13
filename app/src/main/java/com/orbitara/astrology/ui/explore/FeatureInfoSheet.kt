package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

data class ExploreFeatureDetail(
    val id: String,
    val title: String,
    val eyebrow: String,
    val icon: ImageVector,
    val accentColor: Color,
    val summary: String,
    val astrologicalSignificance: String,
    val howToUse: String,
    val actionLabel: String = "Explore Feature"
)

object ExploreFeatureCatalog {
    val NATAL_CHART = ExploreFeatureDetail(
        id = "natal_chart",
        title = "360° Natal Birth Chart",
        eyebrow = "FOUNDATIONAL BLUEPRINT",
        icon = Icons.Rounded.DonutLarge,
        accentColor = Color(0xFFC8A96E),
        summary = "A high-precision snapshot of the cosmos at the exact minute and coordinates of your birth.",
        astrologicalSignificance = "Computed using the authentic Lahiri Sidereal zodiac, establishing your true Ascendant (Lagna), Moon sign, 12 planetary houses, and geometric aspects.",
        howToUse = "Pinch and rotate between the Astrolabe Wheel and Vedic Kundali. Tap any planetary marker or house segment to view its profound interpretations."
    )

    val PALMISTRY = ExploreFeatureDetail(
        id = "palmistry",
        title = "Palmistry Line Scanner",
        eyebrow = "SOMATIC ASTROLOGY",
        icon = Icons.Rounded.BackHand,
        accentColor = Color(0xFF7B6894),
        summary = "Sacred chiromancy reading the elemental lines, mounts, and vital energies etched onto your hands.",
        astrologicalSignificance = "Your palm carries physical manifestations of planetary influences. The Heart, Head, and Life lines mirror your relational empathy, mental focus, and vitality.",
        howToUse = "Open your palm flat facing the camera. Our optical aura sensor analyzes line depth and curvature to generate a personal chiromancy blueprint."
    )

    val TAROT = ExploreFeatureDetail(
        id = "tarot",
        title = "Deep Tarot Divination",
        eyebrow = "ARCHETYPAL DIVINATION",
        icon = Icons.Rounded.Style,
        accentColor = Color(0xFF6888B0),
        summary = "Synchronistic archetypal card spreads that tap into the subconscious currents of your current astrological transit.",
        astrologicalSignificance = "Every Tarot card is historically rooted in planetary and zodiacal archetypes, reflecting active transit cycles and psychological crossroads.",
        howToUse = "Reflect quietly on your question, draw three sacred cards (Past Roots, Present Currents, Future Potential), and uncover nuanced revelations."
    )

    val NUMEROLOGY = ExploreFeatureDetail(
        id = "numerology",
        title = "Soul Metrics & Numerology",
        eyebrow = "SACRED GEOMETRY",
        icon = Icons.Rounded.Numbers,
        accentColor = Color(0xFF528A94),
        summary = "Pythagorean & Chaldean mathematical harmonics decoded from your birth date and sacred name.",
        astrologicalSignificance = "Your Life Path Number and Soul Urge frequency reveal the intrinsic vibration of your consciousness, ruling planets, and personal year cycles.",
        howToUse = "Tap Numerology to examine your life cycle timeline, master number potentials, and numerical harmony with friends or partners."
    )

    val INTIMACY = ExploreFeatureDetail(
        id = "intimacy",
        title = "Intimacy Inquiry",
        eyebrow = "RELATIONAL PSYCHOLOGY",
        icon = Icons.Rounded.Favorite,
        accentColor = Color(0xFFC06868),
        summary = "Direct, compassionate inquiries into how your chart gives, receives, and guards emotional intimacy.",
        astrologicalSignificance = "Rooted in Venusian desires, Martian drive, and 8th-house shadow dynamics that dictate your subconscious relational boundaries.",
        howToUse = "Select Intimacy Inquiry to explore focused questions regarding vulnerability, connection patterns, and conscious partnership."
    )

    val ORBA = ExploreFeatureDetail(
        id = "orba",
        title = "Orba Sanctuary",
        eyebrow = "60-SECOND STRESS RELIEF",
        icon = Icons.Rounded.Spa,
        accentColor = Color(0xFF9A7B38),
        summary = "Feeling stressed? Get your mind relaxed in 60 seconds. A gentle star-shrink meditation set to soothing, acoustic relaxing piano.",
        astrologicalSignificance = "Planetary transits and lunar friction often create mental overload. Stilling the mind and releasing stressful thoughts into cosmic perspective restores nervous system calm.",
        howToUse = "Type your stressful thought into the glowing star, tap Done, and breathe in rhythm as the piano plays and your thought dissolves into the universe."
    )

    val SOUND_SANCTUARY = ExploreFeatureDetail(
        id = "sound_sanctuary",
        title = "Sound Sanctuary",
        eyebrow = "ACOUSTIC RESONANCE",
        icon = Icons.Rounded.Headphones,
        accentColor = Color(0xFFC8A96E),
        summary = "Healing Solfeggio sound frequencies (432Hz, 528Hz) and planetary acoustic drones.",
        astrologicalSignificance = "Sound frequencies resonate directly with brainwave frequencies and cellular vitality, harmonizing with your dominant astrological element.",
        howToUse = "Put on headphones, choose your listening intention (Deep Sleep, Focus, Heart Opening, or Astral Journey), and let the sound wash over you."
    )

    val DAILY_CARD = ExploreFeatureDetail(
        id = "daily_card",
        title = "Daily Celestial Intention",
        eyebrow = "DAILY FOCUS",
        icon = Icons.Rounded.AutoAwesome,
        accentColor = Color(0xFFC8A96E),
        summary = "A single, grounded celestial intention drawn specifically for your zodiac sign's transit today.",
        astrologicalSignificance = "Translates complex planetary movements into one concise, actionable psychological mindfulness practice.",
        howToUse = "Tap the card once each morning to flip and reveal your daily cosmic focus, mantra, and practical mindfulness prompt."
    )

    val CELESTIAL_EVENTS = ExploreFeatureDetail(
        id = "celestial_events",
        title = "Celestial Events & Transits",
        eyebrow = "MACROCOSMIC MOVEMENTS",
        icon = Icons.Rounded.NightsStay,
        accentColor = Color(0xFF6888B0),
        summary = "Real-time tracking of retrogrades, planetary ingresses, eclipses, and rare cosmic alignments.",
        astrologicalSignificance = "Collective celestial events shape global moods and activate specific houses in your personal natal chart.",
        howToUse = "Scroll through upcoming events to inspect exact active dates, countdowns, and tap any event to explore its direct astrological impact."
    )
}

/**
 * Minimalist, elegant circular question mark badge.
 */
@Composable
fun FeatureInfoBadge(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(OrbitaraTheme.colors.cardElevated.copy(alpha = 0.9f))
            .border(0.8.dp, OrbitaraTheme.colors.accentGold.copy(alpha = 0.45f), CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "?",
            style = MaterialTheme.typography.labelSmall,
            color = OrbitaraTheme.colors.accentGold,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Minimalist, high-craft Modal Bottom Sheet displaying feature details concisely.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureInfoSheet(
    detail: ExploreFeatureDetail,
    onDismiss: () -> Unit,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = OrbitaraTheme.colors.card,
        dragHandle = {
            Surface(
                modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
                color = OrbitaraTheme.colors.separator,
                shape = RoundedCornerShape(2.dp)
            ) {
                Box(modifier = Modifier.size(width = 38.dp, height = 4.dp))
            }
        }
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 36.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(detail.accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = detail.icon,
                            contentDescription = null,
                            tint = detail.accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = detail.eyebrow,
                            style = OrbitaraEyebrow,
                            color = detail.accentColor,
                            fontSize = 10.sp,
                            letterSpacing = 1.4.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = detail.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = OrbitaraTheme.colors.textPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = OrbitaraTheme.colors.textSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Summary Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(OrbitaraTheme.colors.cardInset)
                    .border(0.6.dp, OrbitaraTheme.colors.separator, RoundedCornerShape(14.dp))
                    .padding(16.dp)
            ) {
                Text(
                    text = detail.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = OrbitaraTheme.colors.textPrimary,
                    lineHeight = 22.sp
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Astrological Significance
            Text(
                text = "ASTROLOGICAL SIGNIFICANCE",
                style = OrbitaraEyebrow,
                color = OrbitaraTheme.colors.textSecondary,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = detail.astrologicalSignificance,
                style = MaterialTheme.typography.bodySmall,
                color = OrbitaraTheme.colors.textSecondary,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(18.dp))

            // How To Use
            Text(
                text = "HOW TO PRACTICE",
                style = OrbitaraEyebrow,
                color = OrbitaraTheme.colors.textSecondary,
                fontSize = 10.sp,
                letterSpacing = 1.2.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = detail.howToUse,
                style = MaterialTheme.typography.bodySmall,
                color = OrbitaraTheme.colors.textSecondary,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Action Button
            if (onAction != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    detail.accentColor,
                                    detail.accentColor.copy(alpha = 0.85f)
                                )
                            )
                        )
                        .clickable {
                            onDismiss()
                            onAction()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = detail.actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(OrbitaraTheme.colors.cardElevated)
                        .border(0.6.dp, OrbitaraTheme.colors.separator, RoundedCornerShape(12.dp))
                        .clickable { onDismiss() },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Close",
                        style = MaterialTheme.typography.labelMedium,
                        color = OrbitaraTheme.colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
