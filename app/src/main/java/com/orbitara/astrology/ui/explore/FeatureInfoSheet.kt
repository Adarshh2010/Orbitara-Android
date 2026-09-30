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
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors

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
        title = "Vedic birth chart",
        eyebrow = "Your chart",
        icon = Icons.Rounded.DonutLarge,
        accentColor = Color(0xFFC8A96E),
        summary = "Where the planets were at the minute and place you were born, drawn as a wheel and a North Indian chart.",
        astrologicalSignificance = "It shows your ascendant (lagna), your Moon sign, the twelve houses and the angles between planets.",
        howToUse = "Switch between the round wheel and the North Indian square chart. Tap a planet or a house to read about it.",
        actionLabel = "Open your chart"
    )

    val PALMISTRY = ExploreFeatureDetail(
        id = "palmistry",
        title = "Palm reading",
        eyebrow = "Palmistry",
        icon = Icons.Rounded.BackHand,
        accentColor = Color(0xFF7B6894),
        summary = "Take a photo of your palm and get a reading of its main lines.",
        astrologicalSignificance = "Palmistry is a separate tradition from astrology. It reads the heart, head and life lines, and the mounts at the base of the fingers, several of which are named after planets.",
        howToUse = "Hold your palm flat in good light and take a clear photo. The reading is based on that photo.",
        actionLabel = "Read my palm"
    )

    val TAROT = ExploreFeatureDetail(
        id = "tarot",
        title = "Tarot",
        eyebrow = "Cards",
        icon = Icons.Rounded.Style,
        accentColor = Color(0xFF6888B0),
        summary = "Draw one card for the day, or three cards for a question.",
        astrologicalSignificance = "Tarot is not astrology, but many cards carry traditional links to a planet or a sign.",
        howToUse = "Think of your question, then draw. A three-card spread reads as past, present and future.",
        actionLabel = "Draw cards"
    )

    val NUMEROLOGY = ExploreFeatureDetail(
        id = "numerology",
        title = "Numerology",
        eyebrow = "Numbers",
        icon = Icons.Rounded.Numbers,
        accentColor = Color(0xFF528A94),
        summary = "Numbers worked out from your birth date and name, such as your life path number.",
        astrologicalSignificance = "Numerology is a separate tradition from astrology. Each number is traditionally paired with a planet.",
        howToUse = "Open Numerology to see your numbers and what each one is said to mean.",
        actionLabel = "See my numbers"
    )

    val INTIMACY = ExploreFeatureDetail(
        id = "intimacy",
        title = "Intimacy",
        eyebrow = "Love and closeness",
        icon = Icons.Rounded.Favorite,
        accentColor = Color(0xFFC06868),
        summary = "Questions about how you give and receive closeness, answered from your chart.",
        astrologicalSignificance = "Astrologers look mainly at Venus, Mars, the Moon and the 8th house for this.",
        howToUse = "Start with a question about vulnerability and connection, then ask your own follow-ups.",
        actionLabel = "Ask a question"
    )

    val ORBA = ExploreFeatureDetail(
        id = "orba",
        title = "Orba",
        eyebrow = "A one-minute pause",
        icon = Icons.Rounded.Spa,
        accentColor = Color(0xFF9A7B38),
        summary = "A short breathing pause with quiet piano, for when your mind is busy.",
        astrologicalSignificance = "This is a calming exercise, not an astrological reading.",
        howToUse = "Type the thought that is bothering you, tap Done, and breathe along as it fades away.",
        actionLabel = "Start"
    )

    val SOUND_SANCTUARY = ExploreFeatureDetail(
        id = "sound_sanctuary",
        title = "Sound Sanctuary",
        eyebrow = "Listening",
        icon = Icons.Rounded.Headphones,
        accentColor = Color(0xFFC8A96E),
        summary = "Tones and drones to listen to while you rest, focus or fall asleep.",
        astrologicalSignificance = "Some traditions link tones such as 432 Hz and 528 Hz to planets and moods. There is little scientific evidence for specific health effects, so treat it as a way to relax.",
        howToUse = "Put on headphones, choose what the session is for, and listen.",
        actionLabel = "Listen"
    )

    val DAILY_CARD = ExploreFeatureDetail(
        id = "daily_card",
        title = "Daily intention",
        eyebrow = "Daily focus",
        icon = Icons.Rounded.WbSunny,
        accentColor = Color(0xFFC8A96E),
        summary = "One short, practical intention for today, based on your sign.",
        astrologicalSignificance = "It turns today's planetary positions into one simple thing to focus on.",
        howToUse = "Open it each morning to see the day's intention."
    )

    val CELESTIAL_EVENTS = ExploreFeatureDetail(
        id = "celestial_events",
        title = "Sky events",
        eyebrow = "Coming up",
        icon = Icons.Rounded.NightsStay,
        accentColor = Color(0xFF6888B0),
        summary = "Eclipses, retrogrades, full moons and other events, with their real dates.",
        astrologicalSignificance = "Astrologers treat these as moments that touch everyone, felt most where they fall in your own chart.",
        howToUse = "Scroll the list and tap an event to read what it is and when it happens."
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
 * Short explainer for an Explore feature: what it is, its background, how to use it, and
 * one action.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeatureInfoSheet(
    detail: ExploreFeatureDetail,
    onDismiss: () -> Unit,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val c = rememberTodayColors()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = OrbitaraTheme.colors.canvas,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(c.inkMuted.copy(alpha = 0.35f))
            )
        }
    ) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 8.dp, bottom = 44.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = detail.eyebrow,
                        style = TodayBody.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium),
                        color = c.inkSecondary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = detail.title,
                        style = MaterialTheme.typography.serifDisplayMedium,
                        color = c.ink
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = c.inkMuted,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(text = detail.summary, style = TodayBody, color = c.ink)

            Spacer(modifier = Modifier.height(20.dp))
            TodayHairline()
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Background",
                style = TodayBody.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = c.ink
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = detail.astrologicalSignificance, style = TodayBody.copy(fontSize = 15.sp, lineHeight = 23.sp), color = c.inkSecondary)

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "How to use it",
                style = TodayBody.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                color = c.ink
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = detail.howToUse, style = TodayBody.copy(fontSize = 15.sp, lineHeight = 23.sp), color = c.inkSecondary)

            Spacer(modifier = Modifier.height(28.dp))

            if (onAction != null) {
                TodayPrimaryPill(
                    text = detail.actionLabel,
                    onClick = {
                        onDismiss()
                        onAction()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                TodaySecondaryPill(
                    text = "Close",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
