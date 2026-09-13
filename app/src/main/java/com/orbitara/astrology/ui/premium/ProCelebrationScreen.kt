package com.orbitara.astrology.ui.premium

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ultra-delightful, cinematic celebration screen displayed upon unlocking Orbitara Pro.
 * Incorporates physics-based halo blooming, golden particle cascades, and an unlocked badge ceremony.
 */
@Composable
fun ProCelebrationScreen(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    androidx.activity.compose.BackHandler(onBack = onDismiss)

    val haptic = rememberHapticFeedback()
    val planTitle = SubscriptionManager.celebrationPlanTitle.value

    LaunchedEffect(Unit) {
        haptic.play(HapticFeedbackType.Success)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "CelebrationGlow")
    val ringPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_pulse"
    )
    val ringAlpha by infiniteTransition.animateFloat(
        initialValue = 0.7f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ring_alpha"
    )
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "halo_rotation"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
    ) {
        // ── Background Ambient Bloom & Particles ──
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.28f)
            val maxRadius = size.width * 0.45f

            // Radial golden cosmic aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        StardustGold.copy(alpha = 0.25f),
                        Color(0xFF2E1A47).copy(alpha = 0.35f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxRadius * 1.8f
                ),
                center = center,
                radius = maxRadius * 1.8f
            )

            // Expanding celebration rings
            drawCircle(
                color = StardustGold.copy(alpha = ringAlpha * 0.6f),
                radius = maxRadius * ringPulse,
                center = center,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawCircle(
                color = AccentIvory.copy(alpha = ringAlpha * 0.4f),
                radius = maxRadius * (ringPulse * 0.75f),
                center = center,
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
            )

            // Starburst Orbiting Dots
            for (i in 0 until 12) {
                val angle = Math.toRadians((i * 30.0 + rotation))
                val dotRadius = maxRadius * 0.82f
                val dx = center.x + dotRadius * cos(angle).toFloat()
                val dy = center.y + dotRadius * sin(angle).toFloat()
                drawCircle(
                    color = StardustGold.copy(alpha = 0.6f),
                    radius = 2.5.dp.toPx(),
                    center = Offset(dx, dy)
                )
            }
        }

        // ── Foreground Content ──
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Spacer(modifier = Modifier.height(28.dp))

                // ── Top Dismiss Button ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(SystemDarkElevated)
                            .border(0.5.dp, SeparatorColor, CircleShape)
                            .iosPressable(hapticType = HapticFeedbackType.Light) {
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = LabelSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // ── Celestial Crown Unlocked Emblem ──
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    StardustGold.copy(alpha = 0.35f),
                                    Color(0xFF1F1B2E)
                                )
                            )
                        )
                        .border(1.5.dp, StardustGold, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = "Orbitara Pro",
                        tint = StardustGold,
                        modifier = Modifier.size(54.dp)
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = "MEMBERSHIP UNLOCKED",
                    style = OrbitaraEyebrow,
                    color = StardustGold,
                    letterSpacing = 2.sp,
                    fontSize = 12.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Welcome to Orbitara Pro",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = AccentIvory,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "Your connection to the cosmos is now fully activated.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                // ── The Meter Is Off Card ──
                //
                // This card used to read "+$creditsGranted CREDITS ADDED TO WALLET". A
                // subscription grants no credits, so that sentence was false the moment Pro
                // became unmetered. What the purchase actually bought is the removal of the
                // balance the user had been watching, and that is a better thing to say anyway.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(SystemDarkElevated)
                        .border(1.dp, StardustGold.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(StardustGold.copy(alpha = 0.16f))
                                .border(1.dp, StardustGold.copy(alpha = 0.5f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AllInclusive,
                                contentDescription = null,
                                tint = StardustGold,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "NO MORE COUNTING QUESTIONS",
                                style = OrbitaraEyebrow,
                                color = StardustGold,
                                fontSize = 11.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Your balance is gone because you no longer need one. " +
                                    "Ask freely — fair use is ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} a day.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AccentIvory,
                                fontSize = 12.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                // ── Unlocked Superpowers List ──
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UnlockedFeatureRow(
                        icon = Icons.Rounded.Psychology,
                        title = "Unmetered Readings",
                        subtitle = "Ask without a balance to watch, at reader-grade depth."
                    )
                    UnlockedFeatureRow(
                        icon = Icons.Rounded.Explore,
                        title = "Live Transits & Dasha Timing",
                        subtitle = "Track active planetary cycles influencing your wealth & career."
                    )
                    UnlockedFeatureRow(
                        icon = Icons.Rounded.Favorite,
                        title = "Deep Love Compatibility",
                        subtitle = "Full 12-area relationship connection & mutual life goals."
                    )
                    UnlockedFeatureRow(
                        icon = Icons.Rounded.Verified,
                        title = "Priority Astrological Insight",
                        subtitle = "Zero wait times with high-precision planetary calculations."
                    )
                }

                Spacer(modifier = Modifier.height(28.dp))
            }

            // ── Bottom Action Button ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                GoldenButton(
                    text = "Step Into Your Destiny",
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun UnlockedFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF14151E))
            .border(0.5.dp, SeparatorColor, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.06f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = StardustGold,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = AccentIvory,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    fontSize = 11.sp,
                    lineHeight = 15.sp
                )
            }
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Unlocked",
                tint = Color(0xFF30D158),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
