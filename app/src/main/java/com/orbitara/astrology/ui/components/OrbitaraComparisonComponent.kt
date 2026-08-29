package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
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
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.OrbitaraComparisonData
import com.orbitara.astrology.data.OrbitaraComparisonData.Competitor
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * The Orbitara Comparison Component.
 *
 * Provides seekers with an undeniable visual, mathematical, and philosophical breakdown of why
 * Orbitara is the definitive cosmic super-app and far surpasses generic AI chatbots (ChatGPT),
 * minimalist Western apps (Co-Star), and expensive consultation marketplaces (Astrotalk).
 */
@Composable
fun OrbitaraComparisonContent(
    modifier: Modifier = Modifier,
    isEmbeddedInSheet: Boolean = false,
    onCloseSheet: (() -> Unit)? = null,
    onContinue: (() -> Unit)? = null,
    continueButtonText: String = "Continue with Orbitara",
) {
    val haptic = rememberHapticFeedback()
    var selectedTab by remember { mutableStateOf<Competitor?>(null) } // null = All / Matrix view
    var showFullBrandStory by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isEmbeddedInSheet && onCloseSheet != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "THE ORBITARA STANDARD",
                    style = OrbitaraEyebrow,
                    color = AccentGold,
                )
                IconButton(onClick = onCloseSheet, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = LabelSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Header
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(top = 12.dp)) {
            LivingCosmicAura(
                auraSize = 140.dp,
                primaryColor = AccentGold,
                secondaryColor = AccentPurple,
                cycleDurationMs = 6000
            )
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(SystemDarkElevated)
                    .border(1.dp, GlassThick, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Calculated Truth.\nNot Generic Guesswork.",
            style = MaterialTheme.typography.serifDisplayMedium,
            color = LabelPrimary,
            textAlign = TextAlign.Center,
            lineHeight = 34.sp,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Why Orbitara is the definitive cosmic super-app and the last astrology destination you will ever need.",
            style = MaterialTheme.typography.bodyMedium,
            color = LabelSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 21.sp,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Trust Metrics Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                .background(SystemDarkElevated.copy(alpha = 0.6f))
                .border(0.5.dp, GlassThin, RoundedCornerShape(CosmicRadius.Medium.dp))
                .padding(vertical = 14.dp, horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            OrbitaraComparisonData.TRUST_METRICS.forEachIndexed { idx, metric ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = metric.value,
                        style = MaterialTheme.typography.titleMedium,
                        color = AccentGold,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = metric.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelSecondary,
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center,
                    )
                }
                if (idx < OrbitaraComparisonData.TRUST_METRICS.lastIndex) {
                    Box(
                        modifier = Modifier
                            .height(30.dp)
                            .width(0.5.dp)
                            .background(GlassThin)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Competitor Segmented Pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // "All-at-a-Glance" pill
            val isAllSelected = selectedTab == null
            FilterChip(
                selected = isAllSelected,
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    selectedTab = null
                },
                label = { Text("All Dimensions", fontWeight = if (isAllSelected) FontWeight.Bold else FontWeight.Normal) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AccentGold.copy(alpha = 0.2f),
                    selectedLabelColor = AccentGold,
                    containerColor = SystemDarkElevated,
                    labelColor = LabelSecondary,
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isAllSelected,
                    borderColor = GlassThin,
                    selectedBorderColor = AccentGold.copy(alpha = 0.6f),
                    borderWidth = 1.dp,
                )
            )

            Competitor.values().forEach { comp ->
                val isSelected = selectedTab == comp
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        selectedTab = comp
                    },
                    label = {
                        Text(
                            text = "vs. ${comp.displayName.replace(" (ChatGPT)", "").replace(" & Marketplaces", "")}",
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = comp.badgeColor.copy(alpha = 0.2f),
                        selectedLabelColor = Color.White,
                        containerColor = SystemDarkElevated,
                        labelColor = LabelSecondary,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = isSelected,
                        borderColor = GlassThin,
                        selectedBorderColor = comp.badgeColor.copy(alpha = 0.7f),
                        borderWidth = 1.dp,
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Comparison Dimensions Cards
        val dimensionsToShow = OrbitaraComparisonData.DIMENSIONS
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            dimensionsToShow.forEach { dim ->
                ComparisonDimensionCard(
                    dimension = dim,
                    focusedCompetitor = selectedTab,
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Brand Story Card / Expansion
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            SystemDarkElevated,
                            SystemDarkBackground
                        )
                    )
                )
                .border(1.dp, AccentGold.copy(alpha = 0.35f), RoundedCornerShape(CosmicRadius.Large.dp))
                .clickable(
                    role = Role.Button,
                    onClick = {
                        haptic.play(HapticFeedbackType.Light)
                        showFullBrandStory = !showFullBrandStory
                    }
                )
                .padding(20.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stars,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = OrbitaraComparisonData.BrandStory.HEADLINE,
                            style = MaterialTheme.typography.titleMedium,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Icon(
                        imageVector = if (showFullBrandStory) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (showFullBrandStory) "Collapse" else "Expand",
                        tint = LabelSecondary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = OrbitaraComparisonData.BrandStory.SUBHEADLINE,
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentGold.copy(alpha = 0.9f)
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = OrbitaraComparisonData.BrandStory.THE_ORBITARA_BREAKTHROUGH,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    lineHeight = 19.sp
                )

                AnimatedVisibility(
                    visible = showFullBrandStory,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        Text(
                            text = "THE HERITAGE & DEGRADATION",
                            style = OrbitaraEyebrow,
                            color = LabelTertiary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = OrbitaraComparisonData.BrandStory.THE_ORIGIN,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            lineHeight = 19.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = "THE SUPER-APP SANCTUARY",
                            style = OrbitaraEyebrow,
                            color = LabelTertiary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = OrbitaraComparisonData.BrandStory.THE_SUPER_APP_PROMISE,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            lineHeight = 19.sp
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(CosmicRadius.Small.dp))
                                .background(AccentGold.copy(alpha = 0.08f))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = "“${OrbitaraComparisonData.BrandStory.THE_DESTINY_CREED}”",
                                style = MaterialTheme.typography.serifHeadline,
                                color = AccentIvory,
                                textAlign = TextAlign.Center,
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }

        if (onContinue != null) {
            Spacer(modifier = Modifier.height(28.dp))
            GoldenButton(
                text = continueButtonText,
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * A single comparison dimension card rendering the contrast between Orbitara and competitor alternatives.
 */
@Composable
private fun ComparisonDimensionCard(
    dimension: OrbitaraComparisonData.ComparisonDimension,
    focusedCompetitor: Competitor?,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
            .background(SystemDarkElevated.copy(alpha = 0.7f))
            .border(0.5.dp, GlassThin, RoundedCornerShape(CosmicRadius.Medium.dp))
            .padding(16.dp)
    ) {
        // Dimension Header
        Text(
            text = dimension.title,
            style = MaterialTheme.typography.titleMedium,
            color = LabelPrimary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = dimension.description,
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            lineHeight = 15.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Orbitara Winner Box (Illuminated Gold)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CosmicRadius.Small.dp))
                .background(AccentGold.copy(alpha = 0.10f))
                .border(1.dp, AccentGold.copy(alpha = 0.45f), RoundedCornerShape(CosmicRadius.Small.dp))
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(AccentGold),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Superior",
                        tint = SystemDarkBackground,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "ORBITARA (THE ACCURATE WAY)",
                        style = OrbitaraEyebrow,
                        color = AccentGold,
                        fontSize = 10.sp,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = dimension.orbitaraAdvantage,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelPrimary,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Competitor Flaw Box
        val (compTitle, compFlaw, compBadgeColor) = when (focusedCompetitor) {
            Competitor.ChatGPT -> Triple("GENERIC AI (CHATGPT)", dimension.chatGptFlaw, Competitor.ChatGPT.badgeColor)
            Competitor.CoStar -> Triple("CO-STAR", dimension.coStarFlaw, Competitor.CoStar.badgeColor)
            Competitor.Astrotalk -> Triple("ASTROTALK & CALL NETWORKS", dimension.astrotalkFlaw, Competitor.Astrotalk.badgeColor)
            Competitor.GenericHoroscopes -> Triple("GENERIC HOROSCOPES", dimension.genericAppFlaw, Competitor.GenericHoroscopes.badgeColor)
            null -> Triple("OTHER APPS & GENERIC AI", "${dimension.chatGptFlaw} ${dimension.coStarFlaw}", Color(0xFF8E8E93))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CosmicRadius.Small.dp))
                .background(Color.White.copy(alpha = 0.03f))
                .border(0.5.dp, GlassThin, RoundedCornerShape(CosmicRadius.Small.dp))
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Limitation",
                        tint = LabelTertiary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = compTitle,
                        style = OrbitaraEyebrow,
                        color = compBadgeColor,
                        fontSize = 10.sp,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = compFlaw,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        lineHeight = 17.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Technical citation
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = AccentBlue,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = dimension.technicalCitation,
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                fontSize = 9.sp,
            )
        }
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
