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
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

@Composable
fun CosmicFingerprintScreen(
    onNext: () -> Unit,
    birthDay: Int = 0,
    birthMonth: Int = 0,
    userName: String = "",
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val scrollState = rememberScrollState()

    val zodiac = if (birthMonth in 1..12 && birthDay in 1..31) {
        getZodiacByMonth(birthMonth, birthDay)
    } else null

    val signName = zodiac?.name ?: "Aries"
    val element = zodiac?.element ?: "Fire"
    val displayName = if (userName.isNotBlank()) userName else "Seeker"

    // Pulsing heartbeat animation
    val infiniteTransition = rememberInfiniteTransition(label = "fingerprintPulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Glowing Astrological Glyph Avatar
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(88.dp)
                        .scale(pulseScale)
                ) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        AccentGold.copy(alpha = 0.35f),
                                        AccentBlue.copy(alpha = 0.2f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(SystemDarkElevated)
                            .border(1.dp, AccentGold.copy(alpha = 0.6f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = zodiac?.symbol ?: "✦",
                            fontSize = 24.sp,
                            color = AccentGold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "COSMIC FINGERPRINT",
                    style = OrbitaraEyebrow,
                    color = AccentGold,
                    letterSpacing = 2.5.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "What the stars secretly know about you, $displayName.",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        lineHeight = 30.sp
                    ),
                    color = LabelPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Provocative Co-Star Style Cards
                ProvocativeInsightCard(
                    tag = "THE MASK VS THE TRUTH",
                    title = "External Composure, Internal Fire",
                    body = "As a $signName ($element), people perceive you as self-sufficient and collected. But internally, you carry a relentless intensity and high expectations that few ever get to see."
                )

                Spacer(modifier = Modifier.height(12.dp))

                ProvocativeInsightCard(
                    tag = "THE CORE CONTRADICTION",
                    title = "Independence vs. Soul Devotion",
                    body = "You guard your personal freedom fiercely, yet you secretly yearn for a bond so deep that words aren't needed. You pull away when vulnerable, then wonder why others feel distant."
                )

                Spacer(modifier = Modifier.height(12.dp))

                ProvocativeInsightCard(
                    tag = "THE UNCANNY GIFT",
                    title = "Silent Intuitive Detection",
                    body = "You detect energetic shifts in rooms and conversations before anyone speaks. Fake praise and hidden agendas trigger an instant, quiet detachment in you."
                )

                Spacer(modifier = Modifier.height(12.dp))

                ProvocativeInsightCard(
                    tag = "THE CURRENT SHIFT",
                    title = "Closing a Major Karmic Chapter",
                    body = "Your chart indicates you are at the precipice of outgrowing old habits and settling behavior. The cosmos is demanding you step into your full authority."
                )

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Bottom Continue CTA
            Column(
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                GoldenButton(
                    text = "Claim My Full Blueprint",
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
private fun ProvocativeInsightCard(
    tag: String,
    title: String,
    body: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SystemDarkElevated)
            .border(
                0.5.dp,
                Brush.linearGradient(
                    listOf(
                        AccentGold.copy(alpha = 0.4f),
                        SeparatorColor,
                        Color.White.copy(alpha = 0.05f)
                    )
                ),
                RoundedCornerShape(16.dp)
            )
            .padding(18.dp)
    ) {
        Column {
            Text(
                text = tag,
                style = OrbitaraEyebrow,
                color = AccentGold,
                fontSize = 10.sp,
                letterSpacing = 1.8.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                lineHeight = 20.sp
            )
        }
    }
}
