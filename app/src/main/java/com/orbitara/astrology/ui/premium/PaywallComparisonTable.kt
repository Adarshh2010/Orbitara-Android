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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentMint
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.SuccessGreenLight
import com.orbitara.astrology.ui.components.OrbitaraToastController
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Feature entry for the Paywall Comparison Table.
 *
 * [freeTier] is the label shown in the Free column. When [isFreeSupported] is false the
 * column renders a cross instead — the boolean is the source of truth, not the label text,
 * so a copy edit can never silently change which tier a feature appears to belong to.
 */
data class ComparisonFeature(
    val title: String,
    val description: String,
    val freeTier: String,
    val proTier: String,
    val isFreeSupported: Boolean,
)

val PAYWALL_COMPARISON_FEATURES = listOf(
    ComparisonFeature(
        title = "Birth chart & houses",
        description = "Every planet to the arc-second, with houses, aspects and the lunar nodes.",
        freeTier = "Sun sign only",
        proTier = "Complete",
        isFreeSupported = true
    ),
    ComparisonFeature(
        title = "Ask your astrologer",
        description = "Questions about love, work and timing, answered from the placements in your own chart.",
        freeTier = "1 a day",
        proTier = "Unlimited",
        isFreeSupported = true
    ),
    ComparisonFeature(
        title = "78-card Tarot",
        description = "Draw from the full classical Rider-Waite-Smith deck with rich archetypal readings.",
        freeTier = "1 daily",
        proTier = "Full spreads",
        isFreeSupported = true
    ),
    ComparisonFeature(
        title = "Intimacy & passion",
        description = "Mars-Venus erotic blueprint, passion resonance, and physical connection dynamics.",
        freeTier = "Locked",
        proTier = "Complete",
        isFreeSupported = false
    ),
    ComparisonFeature(
        title = "Sacred numerology",
        description = "Life path, destiny, soul urge and karmic cycle numbers from your birth date.",
        freeTier = "Life path only",
        proTier = "Complete",
        isFreeSupported = true
    ),
    ComparisonFeature(
        title = "Sound sanctuary",
        description = "Nine tuned tracks for focus, sleep and winding down at the end of a day.",
        freeTier = "1 track",
        proTier = "All nine",
        isFreeSupported = true
    ),
    ComparisonFeature(
        title = "Palm reading",
        description = "Photograph your hand and read the major lines alongside your chart.",
        freeTier = "Preview",
        proTier = "Full analysis",
        isFreeSupported = true
    ),
    ComparisonFeature(
        title = "Transit alerts",
        description = "Told the day a planet changes sign or turns retrograde, not a week later.",
        freeTier = "Weekly",
        proTier = "Same day",
        isFreeSupported = true
    ),
    ComparisonFeature(
        title = "Full natal chart synthesis",
        description = "Deep planetary dignity and house overlay analysis.",
        freeTier = "Summary",
        proTier = "Unlimited deep",
        isFreeSupported = true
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
    val containerBg = palette.card
    val borderColor = palette.separator
    val proColumnBg = palette.cardInset

    // The PRO pill inverts between themes, and it has to.
    //
    // Champagne gold sits at mid luminance (L≈0.42 dark, L≈0.21 light). Against the dark-mode
    // gold a near-black label clears 8:1, but against the light-mode bronze *nothing* small
    // passes 4.5:1 — dark text reaches 4.1, white reaches 3.7. A gold pill simply cannot carry
    // 11sp text on parchment. So on parchment the pill goes obsidian with a gold label (7.3:1),
    // which is the same "dark control on a light canvas" logic GoldenButton already uses and
    // reads as more restrained, not less premium.
    val proPillFill = if (isDark) {
        listOf(palette.accentGold, Color(0xFFE5C07B))
    } else {
        listOf(palette.textPrimary, Color(0xFF2E2A26))
    }
    val proPillLabel = if (isDark) Color(0xFF12141A) else palette.accentGold

    // Mint reads at 5.1:1 on the dark inset but only 3.2:1 on parchment, which is inside the
    // 3:1 floor for a graphic by a margin too thin to trust across OEM screen calibration.
    // The light-mode green is the darker system value and clears 3.7:1.
    val checkTint = if (isDark) AccentMint else SuccessGreenLight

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
                text = "What changes with Pro",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                ),
                color = palette.textPrimary,
                modifier = Modifier.weight(1.4f)
            )

            // Column Header: Free
            Text(
                text = "FREE",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = palette.textMuted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(0.8f),
                letterSpacing = 1.sp
            )

            // Column Header: PRO (Highlighted Pill)
            Box(
                modifier = Modifier
                    .weight(1.0f)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(proPillFill))
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = proPillLabel,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "PRO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = proPillLabel,
                        maxLines = 1,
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
            val rowBg = if (isEven) Color.Transparent else palette.cardInset.copy(alpha = 0.45f)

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
                    // 48dp is the platform minimum for a tappable row. At 9dp padding the
                    // content alone came to roughly 40dp, so the row was under target on
                    // every device before this.
                    .defaultMinSize(minHeight = 48.dp)
                    .padding(vertical = 9.dp, horizontal = 4.dp)
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${item.title}. Free: ${item.freeTier}. " +
                            "Pro: ${item.proTier}. Tap for detail."
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Feature Label with (?) Info Dot
                Row(
                    modifier = Modifier.weight(1.4f),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = palette.textPrimary,
                        fontSize = 12.5.sp,
                        lineHeight = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        // Null: the row already announces itself, and eight repetitions of
                        // "Info" is noise in TalkBack.
                        contentDescription = null,
                        tint = palette.textQuaternary,
                        modifier = Modifier.size(12.dp)
                    )
                }

                // Free Column
                Box(
                    modifier = Modifier.weight(0.8f),
                    contentAlignment = Alignment.Center
                ) {
                    if (!item.isFreeSupported) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = palette.textQuaternary.copy(alpha = 0.5f),
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Text(
                            text = item.freeTier,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Orbitara Pro Column
                Box(
                    modifier = Modifier
                        .weight(1.0f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(proColumnBg.copy(alpha = 0.65f))
                        .padding(vertical = 4.dp, horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = checkTint,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = item.proTier,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.textPrimary,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Reassuring Trust Caption
        Text(
            text = "14 days free on Annual, 7 on Monthly. Cancel any time from Google Play — no email, no retention call.",
            style = MaterialTheme.typography.labelSmall,
            color = palette.textSecondary,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
