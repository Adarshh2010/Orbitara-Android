package com.orbitara.astrology.ui.premium

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentMint
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.OrbitaraToastController
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Feature entry for the Paywall Comparison Table.
 */
data class ComparisonFeature(
    val title: String,
    val description: String,
    val freeTier: String,
    val proTier: String,
    val isFreeSupported: Boolean = false,
    val isProHighlighted: Boolean = true
)

val PAYWALL_COMPARISON_FEATURES = listOf(
    ComparisonFeature(
        title = "AI Oracle Consultations",
        description = "Ask deep questions about romance, career, and secret thoughts anytime.",
        freeTier = "1 / day",
        proTier = "Unlimited 24/7",
        isFreeSupported = false
    ),
    ComparisonFeature(
        title = "Complete 12-House Natal Chart",
        description = "Precision planetary degrees, ascendant, houses, and karmic nodes.",
        freeTier = "Sun sign only",
        proTier = "Full Blueprint",
        isFreeSupported = false
    ),
    ComparisonFeature(
        title = "Biometric Hand & Palm Scanner",
        description = "Computer vision scan of life, heart, and destiny lines.",
        freeTier = "Locked",
        proTier = "Full Analysis",
        isFreeSupported = false
    ),
    ComparisonFeature(
        title = "Live Transit & Planetary Push",
        description = "Real-time alerts when planetary shifts enter your sign.",
        freeTier = "Delayed",
        proTier = "Real-Time",
        isFreeSupported = false
    ),
    ComparisonFeature(
        title = "Sacred Solfeggio Sanctuary",
        description = "432Hz, 528Hz DNA repair, and celestial meditation frequencies.",
        freeTier = "1 Frequency",
        proTier = "All 9 Tracks",
        isFreeSupported = false
    ),
    ComparisonFeature(
        title = "Synastry & Partner Match",
        description = "Composite relationship dynamics, soulmate chemistry, and karmic bonds.",
        freeTier = "Locked",
        proTier = "Full Report",
        isFreeSupported = false
    ),
    ComparisonFeature(
        title = "Daily Energy Multi-Cards",
        description = "Love, career, and wellness transit breakdown each morning.",
        freeTier = "1 Card",
        proTier = "All Cards",
        isFreeSupported = true
    ),
    ComparisonFeature(
        title = "100% Ad-Free Pure Sanctuary",
        description = "Zero banners, zero video ads. An undisturbed spiritual haven.",
        freeTier = "Ad-Supported",
        proTier = "Zero Ads",
        isFreeSupported = false
    )
)

/**
 * High-Conversion Paywall Comparison Table inspired by Duolingo Plus / Revolut.
 * Displays Free vs Orbitara Pro feature availability with theme-adaptive glass design.
 */
@Composable
fun PaywallComparisonTable(
    modifier: Modifier = Modifier,
    isDark: Boolean = OrbitaraTheme.colors.isDark
) {
    val haptic = rememberHapticFeedback()
    val palette = OrbitaraTheme.colors

    val tableShape = RoundedCornerShape(26.dp)
    val containerBg = if (isDark) Color(0xFF131622) else Color(0xFFFAF7F0)
    val borderColor = if (isDark) Color(0xFF292E44) else Color(0xFFE5DFC5)
    val proColumnBg = if (isDark) Color(0xFF1E2337) else Color(0xFFF1EAE0)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, shape = tableShape, spotColor = Color.Black.copy(alpha = 0.18f))
            .clip(tableShape)
            .background(containerBg)
            .border(1.dp, borderColor, tableShape)
            .padding(18.dp)
    ) {
        // Table Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Experience Comparison",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                ),
                color = palette.textPrimary,
                modifier = Modifier.weight(1.5f)
            )

            // Column Header: Free
            Text(
                text = "FREE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.9f),
                letterSpacing = 1.sp
            )

            // Column Header: PRO (Highlighted Pill)
            Box(
                modifier = Modifier
                    .weight(1.2f)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                AccentGold,
                                Color(0xFFE5C07B)
                            )
                        )
                    )
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = Color(0xFF12141A),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "PRO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF12141A),
                        letterSpacing = 1.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(borderColor.copy(alpha = 0.7f))
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Feature Rows
        PAYWALL_COMPARISON_FEATURES.forEachIndexed { index, item ->
            val isEven = index % 2 == 0
            val rowBg = if (isEven) Color.Transparent else if (isDark) Color(0xFF181C2C).copy(alpha = 0.4f) else Color(0xFFF4EEE3).copy(alpha = 0.5f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(rowBg)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {
                            haptic.play(HapticFeedbackType.Light)
                            OrbitaraToastController.show(
                                title = item.title,
                                subtitle = item.description
                            )
                        }
                    )
                    .padding(vertical = 9.dp, horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Feature Label with (?) Info Dot
                Row(
                    modifier = Modifier.weight(1.5f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Info",
                        tint = palette.textQuaternary,
                        modifier = Modifier.size(12.dp)
                    )
                }

                // Free Column
                Box(
                    modifier = Modifier.weight(0.9f),
                    contentAlignment = Alignment.Center
                ) {
                    if (item.freeTier == "Locked") {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Not included",
                            tint = palette.textQuaternary.copy(alpha = 0.5f),
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Text(
                            text = item.freeTier,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Orbitara Pro Column
                Box(
                    modifier = Modifier
                        .weight(1.2f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(proColumnBg.copy(alpha = 0.65f))
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Included in Pro",
                            tint = AccentMint,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = item.proTier,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Reassuring Trust Caption
        Text(
            text = "Includes 14-day free trial on Annual plan · Cancel anytime with 1 tap in Google Play.",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
