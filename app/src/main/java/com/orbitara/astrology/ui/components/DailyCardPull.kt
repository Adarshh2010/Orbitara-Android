package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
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
import com.orbitara.astrology.ui.components.glassmorphicBackground

@Composable
fun DailyCardPull(
    card: CosmicCard,
    isFlipped: Boolean,
    isLoading: Boolean,
    onCardClick: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                cameraDistance = 12f * density
            }
            .clickable(enabled = !isFlipped && !isLoading) { onCardClick() },
        contentAlignment = Alignment.Center
    ) {
        if (rotation <= 90f) {
            // Back of the card (Unrevealed)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CardBackground)
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .glassmorphicBackground(tint = SystemDarkSecondary.copy(alpha = 0.5f), grainAlpha = 0.04f)
                        .border(1.dp, AccentIvory.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (isLoading) {
                            androidx.compose.material3.CircularProgressIndicator(color = AccentIvory, strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = loadingTexts[loadingTextIndex],
                                style = MaterialTheme.typography.bodyMedium,
                                color = AccentIvory,
                                textAlign = TextAlign.Center
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = AccentIvory,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Tap to reveal\ntoday's cosmic message",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AccentIvory,
                                textAlign = TextAlign.Center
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
                    .clip(RoundedCornerShape(16.dp))
                    .glassmorphicBackground(
                        tint = when(card.category) {
                            "blessing" -> SuccessGreen.copy(alpha = 0.15f)
                            "warning" -> ErrorRed.copy(alpha = 0.15f)
                            "action" -> AccentBlue.copy(alpha = 0.15f)
                            else -> CardBackground.copy(alpha = 0.5f)
                        },
                        grainAlpha = 0.04f
                    )
                    .border(
                        1.dp, 
                        when(card.category) {
                            "blessing" -> SuccessGreen.copy(alpha = 0.4f)
                            "warning" -> ErrorRed.copy(alpha = 0.4f)
                            "action" -> AccentBlue.copy(alpha = 0.4f)
                            else -> AccentIvory.copy(alpha = 0.3f)
                        },
                        RoundedCornerShape(16.dp)
                    )
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = AccentIvory,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = card.title.uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        color = AccentIvory,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = card.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                        lineHeight = 24.sp
                    )
                }
            }
        }
    }
}
