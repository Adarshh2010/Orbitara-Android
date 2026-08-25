package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

@Composable
fun BrandStoryScreen(
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val scrollState = rememberScrollState()

    // Breathing pulse animation for the central cosmic core
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(28.dp))

            // Scrollable Story Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Glowing Celestial Core (Pulsing Heartbeat)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(100.dp)
                        .scale(pulseScale)
                ) {
                    Box(
                        modifier = Modifier
                            .size(100.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        AccentGold.copy(alpha = glowAlpha),
                                        AccentBlue.copy(alpha = glowAlpha * 0.5f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(SystemDarkElevated)
                            .border(1.dp, AccentGold.copy(alpha = 0.8f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "✦",
                            fontSize = 18.sp,
                            color = AccentGold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = "THE ORBITARA MANIFESTO",
                    style = OrbitaraEyebrow,
                    color = AccentGold,
                    letterSpacing = 2.5.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "The Last Astrology Platform You Will Ever Need.",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 26.sp,
                        lineHeight = 32.sp
                    ),
                    color = LabelPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Astrology was never meant to be vague horoscope columns or fortune-telling cliches. It is the sacred geometric language of the cosmos.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                // 4 Pillars of Absolute Accuracy
                StoryPillarCard(
                    icon = "🛰️",
                    title = "NASA JPL Planetary Ephemeris",
                    description = "Micro-degree precision. We calculate planetary coordinates using the exact mathematical models powering NASA deep space missions."
                )

                Spacer(modifier = Modifier.height(12.dp))

                StoryPillarCard(
                    icon = "📐",
                    title = "Vedic Lahiri Ayanamsha",
                    description = "True sidereal alignment. We account for Earth's axial precession so your chart maps to the actual physical constellations in the night sky."
                )

                Spacer(modifier = Modifier.height(12.dp))

                StoryPillarCard(
                    icon = "⚡",
                    title = "Live Astronomical Transits",
                    description = "Calculated in real-time. Tracking real-time energetic friction, conjunctions, and dasha time-cycles as they shift every single second."
                )

                Spacer(modifier = Modifier.height(12.dp))

                StoryPillarCard(
                    icon = "👁️",
                    title = "Unfiltered Psychological Truth",
                    description = "No sugarcoating. Intimate, provocative, and deeply personal revelations that illuminate your true shadow, strengths, and soul trajectory."
                )

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Bottom CTA
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GoldenButton(
                    text = "Begin Cosmic Alignment",
                    onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        onNext()
                    }
                )
            }
        }
    }
}

@Composable
private fun StoryPillarCard(
    icon: String,
    title: String,
    description: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SystemDarkElevated)
            .border(0.5.dp, SeparatorColor, RoundedCornerShape(14.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Text(
                text = icon,
                fontSize = 22.sp,
                modifier = Modifier.padding(end = 14.dp, top = 2.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = LabelPrimary,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
