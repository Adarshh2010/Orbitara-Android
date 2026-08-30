package com.orbitara.astrology.ui.ask

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import androidx.compose.ui.platform.LocalContext
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.ShareUtils

/**
 * Rich Inline Card for Partner Compatibility Results
 */
@Composable
fun CompatibilityCardComponent(
    userSign: String,
    partnerSign: String,
    matchPercentage: Int,
    summary: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CardBackgroundElevated)
            .border(1.dp, SeparatorColor.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Astrological Compatibility Analysis",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentBlue,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Super+",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentIvory,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(AccentBlue.copy(alpha = 0.2f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Percentage Circular Progress Ring Representation
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(SystemDarkGrouped)
                        .border(2.dp, AccentIvory.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$matchPercentage%",
                        style = MaterialTheme.typography.titleMedium,
                        color = AccentIvory,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column {
                    Text(
                        text = "$userSign + $partnerSign",
                        style = MaterialTheme.typography.titleMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "High Harmonic Alignment",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            val context = LocalContext.current
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AccentBlue.copy(alpha = 0.15f))
                    .iosPressable(hapticType = HapticFeedbackType.Selection) { 
                        ShareUtils.shareMatchCard(context, userSign, partnerSign, matchPercentage)
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Share Cosmic Match",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentBlue,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Rich Inline Card for Numerology Readings
 */
@Composable
fun NumerologyCardComponent(
    lifePathNumber: Int,
    title: String,
    meaning: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CardBackgroundElevated)
            .border(1.dp, SeparatorColor.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Life Path Blueprint",
                    style = MaterialTheme.typography.labelSmall,
                    color = AccentBlue,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = "Numerology",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelSecondary,
                    fontSize = 10.sp
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(AccentBlue.copy(alpha = 0.15f))
                        .border(1.dp, AccentBlue.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$lifePathNumber",
                        style = MaterialTheme.typography.headlineMedium,
                        color = AccentIvory,
                        fontWeight = FontWeight.Bold
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Core Vibration Pattern",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = meaning,
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                lineHeight = 20.sp
            )
        }
    }
}

/**
 * Inline Upsell Glassmorphic Card for Super+ Features
 */
@Composable
fun InlineUpsellCardComponent(
    featureTitle: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(CardBackground)
            .border(1.dp, AccentIvory.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
            .padding(18.dp)
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Unlock $featureTitle",
                style = MaterialTheme.typography.titleMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Access high-precision partner compatibility & detailed numerology matrices with Cosmic Super+.",
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AccentIvory)
                    .iosPressable(hapticType = HapticFeedbackType.Medium) {
                        SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Upgrade to Super+"))
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Upgrade to Super+",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SystemBlack,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}