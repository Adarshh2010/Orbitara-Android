package com.orbitara.astrology.ui.explore

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.CompareArrows
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CosmicEventsRepository
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Full-screen bottom sheet showing details of a celestial event.
 *
 * Renders a high-quality hero image from local drawables (one per event type),
 * overlaid with event metadata, a detailed description, and an astrological
 * impact section. A "Know the impact on you" button at the bottom routes to
 * Ask with a pre-filled question about the event.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CelestialEventDetailSheet(
    event: CosmicEventsRepository.CelestialEvent,
    onDismiss: () -> Unit,
    onAskAboutImpact: (String) -> Unit,
) {
    val haptic = rememberHapticFeedback()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        dragHandle = null,
        modifier = Modifier.fillMaxHeight(0.92f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                .background(SystemDarkBackground)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // ── Hero Visual (Canvas Illustration) ──
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                ) {
                    com.orbitara.astrology.ui.components.CelestialEventVisual(
                        eventType = event.type,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Gradient scrim over the image for text legibility
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Transparent,
                                        Color.Transparent,
                                        SystemDarkBackground.copy(alpha = 0.6f),
                                        SystemDarkBackground,
                                    ),
                                    startY = 0f,
                                    endY = Float.POSITIVE_INFINITY
                                )
                            )
                    )

                    // Status badge (top-left)
                    val statusColor = when {
                        event.isActive -> Color(0xFF34C759)  // iOS green
                        event.isImminent -> Color(0xFFFF9500) // iOS orange
                        else -> AccentBlue
                    }
                    Box(
                        modifier = Modifier
                            .padding(16.dp)
                            .align(Alignment.TopStart)
                            .clip(RoundedCornerShape(12.dp))
                            .background(statusColor.copy(alpha = 0.9f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = event.statusLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                        )
                    }

                    // Close button (top-right)
                    Box(
                        modifier = Modifier
                            .padding(16.dp)
                            .align(Alignment.TopEnd)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.5f))
                            .iosPressable(hapticType = HapticFeedbackType.Selection) {
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Event type icon badge (bottom-right, overlapping image edge)
                    val typeIcon = when (event.type) {
                        CosmicEventsRepository.EventType.SOLAR_ECLIPSE -> Icons.Rounded.WbSunny
                        CosmicEventsRepository.EventType.LUNAR_ECLIPSE -> Icons.Rounded.NightsStay
                        CosmicEventsRepository.EventType.METEOR_SHOWER -> Icons.Rounded.WbTwilight
                        CosmicEventsRepository.EventType.CONJUNCTION -> Icons.Rounded.JoinInner
                        CosmicEventsRepository.EventType.OPPOSITION -> Icons.AutoMirrored.Rounded.CompareArrows
                        CosmicEventsRepository.EventType.SUPERMOON -> Icons.Rounded.Brightness7
                        CosmicEventsRepository.EventType.EQUINOX -> Icons.Rounded.Balance
                        CosmicEventsRepository.EventType.FULL_MOON -> Icons.Rounded.NightsStay
                        CosmicEventsRepository.EventType.RETROGRADE -> Icons.Rounded.Replay
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 20.dp)
                            .offset(y = 24.dp)
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(SystemDarkElevated)
                            .border(2.dp, statusColor.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                // ── Content ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 32.dp)
                ) {
                    // Event type label
                    Text(
                        text = event.type.label.uppercase(),
                        style = OrbitaraEyebrow,
                        color = AccentBlue,
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    // Title
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.headlineMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    // Subtitle
                    Text(
                        text = event.subtitle,
                        style = MaterialTheme.typography.bodyLarge,
                        color = LabelSecondary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    // Date
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = LabelTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = event.displayDate,
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelTertiary,
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Description section
                    Text(
                        text = "What's Happening",
                        style = MaterialTheme.typography.titleMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = event.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        lineHeight = 22.sp,
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    // Astrological impact section
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        AccentPurple.copy(alpha = 0.08f),
                                        AccentBlue.copy(alpha = 0.06f),
                                    )
                                )
                            )
                            .border(
                                0.5.dp,
                                AccentPurple.copy(alpha = 0.2f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(16.dp)
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "Astrological Significance",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = AccentIvory,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = event.impact,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabelSecondary,
                                lineHeight = 22.sp,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // ── "Know the impact on you" CTA button ──
                    Button(
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            val question = "The ${event.title} is ${if (event.isActive) "happening right now" else "coming on ${event.displayDate}"}. " +
                                "How will this ${event.type.label.lowercase()} specifically impact me based on my birth chart? " +
                                "What should I be aware of, and what actions should I take?"
                            onAskAboutImpact(question)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AccentGold,
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Know the Impact on You",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(modifier = Modifier.height(40.dp))
                }
            }
        }
    }
}
