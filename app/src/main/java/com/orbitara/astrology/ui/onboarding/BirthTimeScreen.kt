package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.onboarding.cinematic.AstronomicalTimeInstrument
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

@Composable
fun BirthTimeScreen(
    onNext: () -> Unit,
    initialTime: String = "",
    onTimeCollected: (time: String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val scrollState = rememberScrollState()

    var selectedHour by rememberSaveable { mutableIntStateOf(12) }
    var selectedMinute by rememberSaveable { mutableIntStateOf(0) }
    var selectedAmPm by rememberSaveable { mutableIntStateOf(2) } // 2 = PM
    var isTimeKnown by rememberSaveable { mutableStateOf(true) }

    // Parse initial time if provided (format HH:mm)
    LaunchedEffect(initialTime) {
        if (initialTime.isNotBlank() && initialTime.contains(":")) {
            val parts = initialTime.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: 12
            val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
            selectedMinute = m
            when {
                h == 0 -> {
                    selectedHour = 12
                    selectedAmPm = 1 // AM
                }
                h == 12 -> {
                    selectedHour = 12
                    selectedAmPm = 2 // PM
                }
                h > 12 -> {
                    selectedHour = h - 12
                    selectedAmPm = 2 // PM
                }
                else -> {
                    selectedHour = h
                    selectedAmPm = 1 // AM
                }
            }
        }
    }

    fun getTimeString(): String {
        if (!isTimeKnown) return ""
        val isPm = selectedAmPm == 2
        val hour24 = when {
            selectedHour == 12 && !isPm -> 0
            selectedHour == 12 -> 12
            isPm -> selectedHour + 12
            else -> selectedHour
        }
        return String.format(java.util.Locale.US, "%02d:%02d", hour24, selectedMinute)
    }

    val isDark = OrbitaraTheme.colors.isDark
    val bgCanvas = if (isDark) SystemDarkBackground else Color(0xFFFAF7F2)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(com.orbitara.astrology.ui.onboarding.cinematic.onboardingGround(bgCanvas))
    ) {
        if (isDark) {
            StarfieldBackground(modifier = Modifier.fillMaxSize())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 96.dp)
                .verticalScroll(scrollState),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(58.dp))

            // Eyebrow
            Text(
                text = "TIME OF ARRIVAL",
                style = OrbitaraEyebrow,
                color = AccentGold,
                letterSpacing = 1.4.sp,
                fontSize = 10.5.sp,
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Primary Title
            Text(
                text = "When did you take your first breath?",
                fontFamily = OrbitaraSerifFamily,
                fontSize = 24.sp,
                fontWeight = FontWeight.Normal,
                color = LabelPrimary,
                lineHeight = 30.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Subtitle
            Text(
                text = "Your exact birth time calculates your Rising sign and the twelve houses of your sky.",
                fontFamily = OrbitaraSansFamily,
                fontSize = 12.5.sp,
                color = LabelSecondary,
                lineHeight = 17.sp,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(8.dp))

            // ── Tactile Analog Clock Picker ──
            AnimatedVisibility(
                visible = isTimeKnown,
                enter = fadeIn(tween(300)) + expandVertically(),
                exit = fadeOut(tween(200)) + shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AstronomicalTimeInstrument(
                        hour = selectedHour,
                        minute = selectedMinute,
                        isAm = selectedAmPm == 1,
                        onTimeChanged = { h, m, am ->
                            selectedHour = h
                            selectedMinute = m
                            selectedAmPm = if (am) 1 else 2
                        }
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // ── "I don't know my exact birth time" Option ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(CardBackgroundSubtle)
                    .border(1.dp, if (!isTimeKnown) AccentGold.copy(alpha = 0.4f) else SeparatorColor, RoundedCornerShape(12.dp))
                    .clickable {
                        haptic.play(HapticFeedbackType.Selection)
                        isTimeKnown = !isTimeKnown
                    }
                    .padding(vertical = 12.dp, horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = !isTimeKnown,
                    onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        isTimeKnown = !isTimeKnown
                    },
                    colors = RadioButtonDefaults.colors(
                        selectedColor = AccentGold,
                        unselectedColor = LabelTertiary,
                    )
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "I don't know my exact birth time",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (!isTimeKnown) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (!isTimeKnown) LabelPrimary else LabelSecondary,
                    )
                    if (!isTimeKnown) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "We will calibrate your chart to solar noon (12:00 PM) for precise planetary alignments.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccentGold.copy(alpha = 0.85f),
                            lineHeight = 16.sp,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(96.dp))
        }

        // ── Pinned Bottom Continue Button with Gradient Scrim ──
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            bgCanvas.copy(alpha = 0.88f),
                            bgCanvas,
                        )
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
        ) {
            CinematicContinueButton(
                text = "Continue",
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onTimeCollected(getTimeString())
                    onNext()
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
