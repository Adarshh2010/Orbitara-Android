package com.orbitara.astrology.ui.tarot

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.TarotManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.LiquidGlassCard
import com.orbitara.astrology.ui.components.VideoBackground
import com.orbitara.astrology.data.PaywallContext
import androidx.compose.foundation.shape.CircleShape
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TarotScreen(
    onNavigateBack: () -> Unit,
    onNavigateToReading: (spreadType: String) -> Unit,
) {
    BackHandler(onBack = onNavigateBack)

    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val isPremium = SubscriptionManager.isPremiumUser.value

    LaunchedEffect(Unit) {
        TarotManager.initialize(context)
    }

    val canDrawDaily = TarotManager.canDrawDaily.value

    val infiniteTransition = rememberInfiniteTransition(label = "float_cards")
    val floatOffsetY by infiniteTransition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
    ) {
        VideoBackground(
            rawResId = CosmicVideo.COSMIC_DEEP,
            modifier = Modifier.fillMaxSize(),
            overlayColor = CosmicVideo.COSMIC_DEEP_SCRIM
        )
        com.orbitara.astrology.ui.components.StarfieldBackground(modifier = Modifier.fillMaxSize(), plate = com.orbitara.astrology.ui.components.sky.SkyPlate.DRACO)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 56.dp, start = 24.dp, end = 24.dp, bottom = 100.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            com.orbitara.astrology.ui.components.IosNavigationBar(
                title = "Tarot",
                onBack = onNavigateBack,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(40.dp))

            // Title
            Text(
                text = "The Cards Await",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = AccentIvory,
                    letterSpacing = 0.5.sp
                )
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "78 classical archetypes synthesized with your natal sky",
                style = MaterialTheme.typography.bodyMedium.copy(
                    color = LabelSecondary,
                    textAlign = TextAlign.Center
                ),
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(48.dp))

            // ── Daily Whisper Card ──
            val isDarkTarot = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
            val tarotCardGradient = if (isDarkTarot) {
                listOf(Color(0xFF1E1535), Color(0xFF130E22))
            } else {
                listOf(Color(0xFFFCFAF7), Color(0xFFF3ECE0))
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = tarotCardGradient
                        )
                    )
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(AccentGold.copy(alpha = 0.5f), AccentGold.copy(alpha = 0.1f))
                        ),
                        RoundedCornerShape(16.dp)
                    )
                    .pressable(haptic = HapticFeedbackType.HarmonicPulse) {
                        onNavigateToReading("daily")
                    }
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Canvas-drawn single tarot card mini
                    Box(modifier = Modifier.offset(y = floatOffsetY.dp)) {
                        MiniTarotCardGraphic(modifier = Modifier.size(width = 44.dp, height = 66.dp))
                    }

                    Spacer(modifier = Modifier.width(20.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Daily Whisper",
                                style = MaterialTheme.typography.titleLarge,
                                color = AccentIvory,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF2E7D32).copy(alpha = 0.8f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "FREE",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (canDrawDaily) "Draw your daily card — one free pull each day"
                                   else "You\u2019ve drawn today\u2019s card. Return tomorrow.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // ── 3-Card Spread ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = tarotCardGradient
                        )
                    )
                    .border(
                        1.dp,
                        Brush.verticalGradient(
                            listOf(AccentGold.copy(alpha = 0.35f), Color.Transparent)
                        ),
                        RoundedCornerShape(16.dp)
                    )
                    .pressable(haptic = HapticFeedbackType.HarmonicPulse) {
                        if (isPremium) {
                            onNavigateToReading("3card")
                        } else {
                            SubscriptionManager.showPaywall(
                                PaywallContext.Tarot(spread = "three-card spread")
                            )
                        }
                    }
                    .padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Canvas-drawn 3-card fan
                    Box(modifier = Modifier.offset(y = (-floatOffsetY).dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy((-12).dp)) {
                            repeat(3) {
                                MiniTarotCardGraphic(
                                    modifier = Modifier.size(width = 32.dp, height = 48.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(20.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Past, Present, Future",
                                style = MaterialTheme.typography.titleLarge,
                                color = AccentIvory,
                                fontWeight = FontWeight.Bold
                            )
                            if (!isPremium) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(AccentGold)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "PRO",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.Black,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "A deep 3-card cosmic spread revealing your timeline",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            lineHeight = 18.sp
                        )
                    }
                }

                if (!isPremium) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = "Pro",
                        tint = AccentGold.copy(alpha = 0.5f),
                        modifier = Modifier
                            .size(16.dp)
                            .align(Alignment.TopEnd)
                    )
                }
            }
        }
    }
}

// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━
// MINI TAROT CARD GRAPHIC — Canvas-drawn, no emojis
// ━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

@Composable
fun MiniTarotCardGraphic(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "mini_tarot_float")
    val floatOffsetY by infiniteTransition.animateFloat(
        initialValue = -3.5f,
        targetValue = 3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tarot_float"
    )
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "tarot_shimmer"
    )

    Canvas(
        modifier = modifier
            .graphicsLayer {
                translationY = floatOffsetY * density
            }
            .clip(RoundedCornerShape(6.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF26194D), Color(0xFF140D26))
                )
            )
            .border(0.8.dp, Color(0xFFD4A843).copy(alpha = 0.4f + 0.35f * shimmerPhase), RoundedCornerShape(6.dp))
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val gold = Color(0xFFD4A843)

        // Subtle ambient starlight glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(gold.copy(alpha = 0.22f * shimmerPhase), Color.Transparent),
                center = Offset(cx, cy),
                radius = size.width * 0.6f
            ),
            radius = size.width * 0.6f,
            center = Offset(cx, cy)
        )

        // Inner border
        drawRoundRect(
            color = gold.copy(alpha = 0.25f),
            topLeft = Offset(3f, 3f),
            size = androidx.compose.ui.geometry.Size(size.width - 6f, size.height - 6f),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(3f),
            style = Stroke(width = 0.6f)
        )

        // Central star sigil
        val r = minOf(size.width, size.height) * 0.20f
        val points = 6
        val path = androidx.compose.ui.graphics.Path()
        for (i in 0 until points * 2) {
            val rad = if (i % 2 == 0) r else r * 0.45f
            val angle = Math.PI / points * i - Math.PI / 2
            val x = cx + rad * cos(angle).toFloat()
            val y = cy + rad * sin(angle).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color = gold.copy(alpha = 0.4f + 0.4f * shimmerPhase), style = Stroke(width = 0.9f))

        // Small circle around star
        drawCircle(
            color = gold.copy(alpha = 0.20f),
            radius = r * 1.5f,
            center = Offset(cx, cy),
            style = Stroke(width = 0.5f)
        )

        // Core radiant diamond dot
        drawCircle(
            color = Color(0xFFFFF9E6),
            radius = 1.5f * shimmerPhase,
            center = Offset(cx, cy)
        )
    }
}
