package com.orbitara.astrology.ui.home

import com.orbitara.astrology.ui.components.OrbitaraGlyphs

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.cosmicPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Neuro-Behavioral Habit Engine: Variable Reward Schedule & Dopamine Trigger
 *
 * Provides the classic Skinner Box / "Hooked" anticipation loop:
 * 1. Cue: Unopened daily mystery cosmic card with subtle pulsating gold glow.
 * 2. Routine: Tap to unlock with celestial resonance haptics.
 * 3. Variable Reward: Unique daily lucky direction, golden hour, and transit secret.
 * 4. Loss Aversion: Keeps user's streak and cosmic alignment rhythm active.
 */
@Composable
fun DailyMysteryBlessingCard(
    userProfile: UserProfile,
    currentStreak: Int,
    modifier: Modifier = Modifier
) {
    val haptic = rememberHapticFeedback()
    var isRevealed by rememberSaveable { mutableStateOf(false) }

    val todayDate = remember { java.time.LocalDate.now().dayOfYear }
    val luckyNumber = remember(userProfile.name, todayDate) {
        ((userProfile.name.hashCode() + todayDate) % 9 + 1).coerceIn(1, 9)
    }
    val directions = listOf("North-East", "East", "North", "North-West")
    val luckyDirection = remember(userProfile.name, todayDate) {
        directions[Math.abs(userProfile.name.hashCode() + todayDate) % directions.size]
    }
    val peakHours = listOf("11:30 AM – 1:15 PM", "2:45 PM – 4:30 PM", "5:15 PM – 7:00 PM", "9:00 AM – 10:45 AM")
    val peakHour = remember(userProfile.name, todayDate) {
        peakHours[Math.abs(userProfile.name.hashCode() * 3 + todayDate) % peakHours.size]
    }

    val cosmicSecret = remember(userProfile.name, todayDate) {
        val secrets = listOf(
            "Your transit highlights negotiation & bold decisions: speak up in meetings before 4 PM for maximum favorable impact.",
            "A supportive Moon transit sharpens your intuition: trust your very first gut reaction on finances today.",
            "Mercury aligns with your 3rd house: any pitch, message, or project initiated today carries triple momentum.",
            "Sun activates your career sector: stay composed and avoid small arguments; authority figures are noticing your work."
        )
        secrets[Math.abs(userProfile.name.hashCode() * 7 + todayDate) % secrets.size]
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF141722), Color(0xFF0D0F17))
                )
            )
            .border(
                1.dp,
                if (isRevealed) StardustGold.copy(alpha = 0.45f) else StardustGold.copy(alpha = 0.25f),
                RoundedCornerShape(18.dp)
            )
            .cosmicPressable {
                if (!isRevealed) {
                    haptic.play(HapticFeedbackType.CelestialResonance)
                    isRevealed = true
                }
            }
            .padding(16.dp)
    ) {
        Column {
            // Header Row: Alignment & Streak
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(SuccessGreen)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "93% COSMIC ALIGNMENT TODAY",
                        style = OrbitaraEyebrow,
                        color = SuccessGreen,
                        fontSize = 10.sp
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = StardustGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${currentStreak.coerceAtLeast(1)}D STREAK",
                        style = OrbitaraTechnical,
                        color = StardustGold,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            AnimatedContent(
                targetState = isRevealed,
                transitionSpec = {
                    fadeIn(tween(400)) + expandVertically() togetherWith fadeOut(tween(200)) + shrinkVertically()
                },
                label = "mystery_reveal"
            ) { revealed ->
                if (!revealed) {
                    // ── Unrevealed Mystery Trigger ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(StardustGold.copy(alpha = 0.15f))
                                .border(0.8.dp, StardustGold.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = OrbitaraGlyphs.Orbit,
                                contentDescription = null,
                                tint = StardustGold,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Today's Hidden Cosmic Blessing",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = AccentIvory
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Tap to reveal your golden hour & secret transit edge",
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary,
                                fontSize = 12.sp
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.TouchApp,
                            contentDescription = "Tap",
                            tint = StardustGold,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    // ── Revealed Dopamine Reward ──
                    Column {
                        Text(
                            text = "YOUR TRANSIT ADVANTAGE IS UNLOCKED",
                            style = OrbitaraEyebrow,
                            color = StardustGold,
                            fontSize = 10.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = cosmicSecret,
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentIvory,
                            lineHeight = 20.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RewardChip(
                                label = "PEAK HOUR",
                                value = peakHour,
                                modifier = Modifier.weight(1.3f)
                            )
                            RewardChip(
                                label = "DIRECTION",
                                value = luckyDirection,
                                modifier = Modifier.weight(1f)
                            )
                            RewardChip(
                                label = "NUMBER",
                                value = "$luckyNumber",
                                modifier = Modifier.weight(0.7f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RewardChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF1E2230))
            .border(0.5.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Column {
            Text(
                text = label,
                style = OrbitaraEyebrow,
                color = LabelTertiary,
                fontSize = 8.sp,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = OrbitaraTechnical,
                color = AccentIvory,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                maxLines = 1,
                softWrap = false,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}
