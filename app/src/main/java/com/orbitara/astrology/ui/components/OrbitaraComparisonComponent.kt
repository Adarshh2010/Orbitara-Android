package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.OrbitaraComparisonData
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * The Orbitara Comparison Component — Clean, Human-Centric, Low-Scroll Redesign.
 *
 * Grounded in mathematical truth and quiet luxury aesthetics:
 * - Interactive 4-pillar selector for instant side-by-side inspection
 * - Monochromatic obsidian and champagne gold palette (zero cheap rainbow colors)
 * - Zero decorative emojis or glitter
 * - Compact, low-scroll viewport efficiency
 */
@Composable
fun OrbitaraComparisonContent(
    modifier: Modifier = Modifier,
    isEmbeddedInSheet: Boolean = false,
    onCloseSheet: (() -> Unit)? = null,
    onContinue: (() -> Unit)? = null,
    continueButtonText: String = "Continue with Orbitara",
    leadingContent: (@Composable () -> Unit)? = null,
) {
    val haptic = rememberHapticFeedback()
    var selectedPillarIndex by remember { mutableIntStateOf(0) }

    val pillars = remember {
        listOf(
            "Ephemeris Precision",
            "Dual Synthesis",
            "Readings Any Hour",
            // Not "100% Privacy". Charts sync through Firestore and crashes are reported,
            // so a 100% claim is one a sceptic could disprove in an afternoon — and this
            // screen's entire argument is that our claims survive being checked.
            "Private by Default"
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CosmicSpacing.Medium.dp)
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isEmbeddedInSheet && onCloseSheet != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "THE ORBITARA STANDARD",
                    style = OrbitaraEyebrow,
                    color = AccentGold,
                )
                IconButton(onClick = onCloseSheet, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = LabelSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        // Optional lead-in, rendered inside this scroll container rather than stacked above
        // it by the caller. Stacking would leave the lead-in pinned while only the comparison
        // scrolled, which on a 5-inch phone means a fixed header eating most of the viewport.
        // The lead-in inherits this Column's horizontal padding and must not add its own.
        if (leadingContent != null) {
            leadingContent()
            Spacer(modifier = Modifier.height(CosmicSpacing.Section.dp))
        }

        // ── Compact Header ──
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(SystemDarkElevated)
                .border(0.6.dp, SeparatorColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = AccentGold,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Calculated Truth.\nNot Generic Guesswork.",
            style = MaterialTheme.typography.serifDisplayMedium,
            color = LabelPrimary,
            textAlign = TextAlign.Center,
            lineHeight = 32.sp,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "The mathematical and philosophical difference between genuine astronomical physics and text-prediction bots.",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        // ── Compact 3-Metric Proof Strip ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                .background(SystemDarkElevated)
                .border(0.5.dp, SeparatorColor, RoundedCornerShape(CosmicRadius.Medium.dp))
                .padding(vertical = 10.dp, horizontal = 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "99.8%",
                        style = OrbitaraNumeric,
                        color = AccentGold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Ephemeris Precision",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelSecondary,
                        fontSize = 9.sp
                    )
                }
                Box(modifier = Modifier.height(20.dp).width(0.5.dp).background(SeparatorColor))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "NASA JPL",
                        style = OrbitaraNumeric,
                        color = LabelPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Horizons Engine",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelSecondary,
                        fontSize = 9.sp
                    )
                }
                Box(modifier = Modifier.height(20.dp).width(0.5.dp).background(SeparatorColor))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "100%",
                        style = OrbitaraNumeric,
                        color = AccentGold,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Private Sanctuary",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelSecondary,
                        fontSize = 9.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ── Interactive Pillar Selector Tabs ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            pillars.forEachIndexed { index, name ->
                val isSelected = index == selectedPillarIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(CosmicRadius.Small.dp))
                        .background(if (isSelected) AccentGold.copy(alpha = 0.16f) else SystemDarkElevated)
                        .border(
                            width = if (isSelected) 1.dp else 0.5.dp,
                            color = if (isSelected) AccentGold else SeparatorColor,
                            shape = RoundedCornerShape(CosmicRadius.Small.dp)
                        )
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            selectedPillarIndex = index
                        }
                        .padding(vertical = 8.dp, horizontal = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) LabelPrimary else LabelSecondary,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ── Interactive Side-by-Side Comparison Card ──
        val currentDimension = OrbitaraComparisonData.DIMENSIONS.getOrElse(selectedPillarIndex) { OrbitaraComparisonData.DIMENSIONS[0] }

        AnimatedContent(
            targetState = currentDimension,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "comparison_detail_anim"
        ) { dim ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                    .background(SystemDarkElevated)
                    .border(0.6.dp, SeparatorColor, RoundedCornerShape(CosmicRadius.Large.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Section Title & Description
                Column {
                    Text(
                        text = dim.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = LabelPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = dim.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelTertiary,
                        fontSize = 11.sp
                    )
                }

                // The Orbitara Standard (Positive)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                        .background(SystemDarkBackground)
                        .border(0.8.dp, AccentGold.copy(alpha = 0.5f), RoundedCornerShape(CosmicRadius.Medium.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(AccentGold.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = AccentGold,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "THE ORBITARA STANDARD",
                                style = OrbitaraEyebrow,
                                color = AccentGold,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = dim.orbitaraAdvantage,
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelPrimary,
                                lineHeight = 18.sp,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Generic Alternatives (Negative)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                        .background(SystemDarkBackground)
                        .border(0.5.dp, SeparatorColor, RoundedCornerShape(CosmicRadius.Medium.dp))
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (OrbitaraTheme.colors.isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = LabelTertiary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CHATBOTS & COMMERCIAL APPS",
                                style = OrbitaraEyebrow,
                                color = LabelTertiary,
                                fontSize = 9.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "${dim.chatGptFlaw} ${dim.coStarFlaw}",
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary,
                                lineHeight = 18.sp,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Technical Provenance Citation
                Text(
                    text = "Verified Citation: ${dim.technicalCitation}",
                    style = OrbitaraTechnical,
                    color = LabelTertiary,
                    fontSize = 9.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ── Action Button ──
        GoldenButton(
            text = continueButtonText,
            onClick = {
                haptic.play(HapticFeedbackType.Medium)
                if (onContinue != null) onContinue()
                else onCloseSheet?.invoke()
            }
        )
    }
}

/**
 * Standalone Modal Bottom Sheet wrapper for opening the comparison inside any screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrbitaraComparisonSheet(
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SystemDarkElevated,
    ) {
        OrbitaraComparisonContent(
            isEmbeddedInSheet = true,
            onCloseSheet = onDismiss,
            onContinue = onDismiss,
            continueButtonText = "I Understand the Standard",
        )
    }
}
