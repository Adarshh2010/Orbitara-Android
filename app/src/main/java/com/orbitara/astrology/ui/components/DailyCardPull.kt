package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CosmicCard
import com.orbitara.astrology.theme.*

@Composable
fun DailyCardPull(
    card: CosmicCard,
    isFlipped: Boolean,
    isLoading: Boolean,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = com.orbitara.astrology.utils.rememberHapticFeedback()
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 800, easing = FastOutSlowInEasing),
        label = "cardFlip"
    )

    val loadingTexts = listOf(
        "Consulting the stars...",
        "Checking today's planetary conjunction...",
        "Analyzing Jupiter's alignment...",
        "Reading the lunar nodes...",
        "Decoding cosmic signals..."
    )
    var loadingTextIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(isLoading) {
        if (isLoading) {
            loadingTextIndex = 0
            while (true) {
                kotlinx.coroutines.delay(2000)
                loadingTextIndex = (loadingTextIndex + 1) % loadingTexts.size
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(280.dp)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 16f * density
            }
            .cosmicPressable(enabled = !isFlipped && !isLoading) {
                onCardClick()
            },
        contentAlignment = Alignment.Center
    ) {
        if (rotation <= 90f) {
            // Back of the card (Unrevealed)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CardBackgroundElevated)
                    .border(0.5.dp, SeparatorColor, RoundedCornerShape(18.dp))
                    .padding(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(14.dp))
                        .border(0.5.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (isLoading) {
                            OrbitalResonancePulse(sizeDp = 64.dp, ringColor = StardustGold)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = loadingTexts[loadingTextIndex],
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            OrbitalResonancePulse(sizeDp = 80.dp, ringColor = StardustGold)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "TAP TO REVEAL DAILY INTENTION",
                                style = OrbitaraEyebrow,
                                color = StardustGold,
                                textAlign = TextAlign.Center,
                                letterSpacing = 1.2.sp
                            )
                        }
                    }
                }
            }
        } else {
            // Front of the card (Revealed)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { rotationY = 180f } // Fix mirrored text
                    .clip(RoundedCornerShape(18.dp))
                    .background(CardBackgroundElevated)
                    .celestialBreathingBorder(
                        shape = RoundedCornerShape(18.dp),
                        baseColor = SeparatorColor,
                        highlightColor = StardustGold.copy(alpha = 0.85f)
                    )
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = card.title.uppercase(),
                        style = OrbitaraEyebrow,
                        color = StardustGold,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = card.message,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = OrbitaraSerifFamily,
                            fontSize = 18.sp,
                            lineHeight = 26.sp
                        ),
                        color = LabelPrimary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
