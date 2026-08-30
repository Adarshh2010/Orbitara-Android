package com.orbitara.astrology.ui.partner

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Playful, Clingy, Zomato/Swiggy-style Single Partner Loyalty Interceptor.
 *
 * Reminds the user with warm, cheeky, human humor that they already have
 * their "The One" locked into the stars!
 */
@Composable
fun PartnerLoyaltyDialog(
    partnerName: String,
    onDismiss: () -> Unit,
    onChangePartnerAnyway: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()

    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }

    Dialog(onDismissRequest = onDismiss) {
        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessLow
                ),
                initialScale = 0.88f
            ) + fadeIn(animationSpec = tween(250)),
            exit = scaleOut(targetScale = 0.9f) + fadeOut()
        ) {
            Box(
                modifier = modifier
                    .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1B1A2A), Color(0xFF11101C))
                    )
                )
                .border(
                    1.dp,
                    Brush.linearGradient(
                        listOf(Color(0xFFFF2D55).copy(alpha = 0.5f), StardustGold.copy(alpha = 0.6f))
                    ),
                    RoundedCornerShape(24.dp)
                )
                .padding(24.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                val infiniteTransition = rememberInfiniteTransition(label = "AuraPulse")
                val pulseScale by infiniteTransition.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.25f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1400, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "AuraScale"
                )
                val pulseAlpha by infiniteTransition.animateFloat(
                    initialValue = 0.32f,
                    targetValue = 0.04f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(1400, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "AuraAlpha"
                )

                // Animated Pulsing Aura with Evil Eye
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                            }
                            .clip(CircleShape)
                            .background(Color(0xFFFF2D55).copy(alpha = pulseAlpha))
                    )
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    listOf(
                                        Color(0xFFFF2D55).copy(alpha = 0.25f),
                                        Color(0xFF1B1A2A)
                                    )
                                )
                            )
                            .border(1.2.dp, Color(0xFFFF2D55).copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = Color(0xFFFF2D55),
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = "Arey arey! Nazar mat lagao!",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = AccentIvory,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "LOCKED IN · 100% LOYALTY",
                    style = OrbitaraEyebrow,
                    color = StardustGold,
                    fontSize = 10.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Ek pe hi raho, they are THE ONE for you!\n\nWhy look elsewhere when Venus and the stars already tied your hearts together with $partnerName? They care about you, overthink your texts, and think of you secretly right now...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Primary Loyal Button
                GoldenButton(
                    text = "Staying Loyal To $partnerName",
                    onClick = {
                        haptic.play(HapticFeedbackType.CelestialResonance)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Cheeky escape hatch
                Text(
                    text = "Wait, it's really complicated... (Change Partner)",
                    style = OrbitaraTechnical,
                    color = LabelTertiary,
                    fontSize = 11.sp,
                    modifier = Modifier
                        .iosPressable(hapticType = HapticFeedbackType.Light) {
                            onChangePartnerAnyway()
                        }
                        .padding(8.dp)
                )
            }
        }
    }
}
}
