package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ZodiacSign
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*

@Composable
fun ZodiacDetailSheet(
    sign: ZodiacSign,
    isUserSign: Boolean = false,
    onDismiss: () -> Unit,
    onAskAboutSign: (String) -> Unit = {},
) {
    // Full-screen overlay
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DeepSpace.copy(alpha = 0.85f))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Bottom sheet card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.78f)
                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                .background(CardBackground)
                .clickable(
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                    indication = null,
                    onClick = {} // prevent dismiss on sheet tap
                )
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 14.dp, bottom = 32.dp),
        ) {
            // Drag handle
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(LabelQuaternary),
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Symbol + Name header
            Row(
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = sign.symbol,
                    fontSize = 36.sp,
                    color = AccentIvory,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = sign.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = sign.dateRange,
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelTertiary,
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                if (isUserSign) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(AccentBlue.copy(alpha = 0.15f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "YOUR SIGN",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentBlue,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Element + Life Theme
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                InfoChip(label = "Element", value = sign.element, modifier = Modifier.weight(1f))
                InfoChip(label = "Lucky", value = sign.luckyElement.substringBefore(" —"), modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Personality
            DetailSection("PERSONALITY")
            Text(
                text = sign.personality,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                lineHeight = 22.sp,
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Life Theme
            DetailSection("LIFE THEME")
            Text(
                text = sign.lifeTheme,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                lineHeight = 22.sp,
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Career Alignment
            DetailSection("CAREER ALIGNMENT")
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                sign.careers.forEach { career ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(CardBackgroundElevated)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = career,
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelPrimary,
                            fontSize = 11.sp,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Insights
            if (sign.insights.isNotEmpty()) {
                DetailSection("INSIGHTS")
                sign.insights.forEach { insight ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${insight.percentage}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = AccentIvory,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(48.dp),
                        )
                        Text(
                            text = insight.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Famous People
            if (sign.famousPeople.isNotEmpty()) {
                DetailSection("FAMOUS ${sign.name.uppercase()}")
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sign.famousPeople.forEach { person ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(CardBackgroundElevated)
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(CardBackgroundSubtle),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = person.first().toString(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AccentIvory,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = person,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabelPrimary,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Ask about this sign CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(AccentBlue.copy(alpha = 0.12f))
                    .clickable {
                        onAskAboutSign("What does ${sign.name} energy reveal about personality and destiny?")
                    }
                    .padding(vertical = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Ask about ${sign.name} energy",
                        style = MaterialTheme.typography.labelMedium,
                        color = AccentBlue,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = Icons.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoChip(label: String, value: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(CardBackgroundElevated)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Column {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                fontSize = 9.sp,
                letterSpacing = 1.sp,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun DetailSection(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelSmall,
        color = LabelTertiary,
        letterSpacing = 1.5.sp,
        fontSize = 10.sp,
    )
    Spacer(modifier = Modifier.height(8.dp))
}
