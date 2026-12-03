package com.orbitara.astrology.ui.onboarding

import androidx.compose.foundation.selection.selectable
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
    /**
     * Someone else's birth time (Your person, the compatibility partner): the page speaks
     * about them instead of the reader. Null for the reader's own time.
     */
    forName: String? = null,
) {
    val other = forName?.trim()?.takeIf { it.isNotEmpty() }
    val haptic = rememberHapticFeedback()
    val scrollState = rememberScrollState()

    var selectedHour by rememberSaveable { mutableIntStateOf(12) }
    var selectedMinute by rememberSaveable { mutableIntStateOf(0) }
    var selectedAmPm by rememberSaveable { mutableIntStateOf(2) } // 2 = PM
    var isTimeKnown by rememberSaveable { mutableStateOf(true) }
    // A time is kept only once the reader has picked an hour; an untouched clock saves nothing.
    var hourChosen by rememberSaveable { mutableStateOf(false) }

    // Parse initial time if provided (format HH:mm)
    LaunchedEffect(initialTime) {
        if (initialTime.isNotBlank() && initialTime.contains(":")) {
            val parts = initialTime.split(":")
            val h = parts.getOrNull(0)?.toIntOrNull() ?: 12
            val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
            selectedMinute = m
            hourChosen = true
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
        if (!isTimeKnown || !hourChosen) return ""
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
            Spacer(modifier = Modifier.height(48.dp))

            OnboardingHeader(
                headline = if (other != null) "What time was $other born?" else "When did you take your first breath?",
                eyebrow = if (other != null) "Their birth time" else "Time of arrival",
                sub = if (other != null) "With a birth place, it gives their Rising sign and exact Moon."
                    else "Your birth time sets your Rising sign and the twelve houses of your sky.",
            )

            Spacer(modifier = Modifier.height(10.dp))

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
                        hourChosen = hourChosen,
                        onHourChosen = { hourChosen = true },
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
                    .selectable(
                        selected = !isTimeKnown,
                        role = androidx.compose.ui.semantics.Role.Checkbox,
                        interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null,
                    ) {
                        haptic.play(HapticFeedbackType.Selection)
                        isTimeKnown = !isTimeKnown
                    }
                    .heightIn(min = 56.dp)
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(22.dp).border(1.dp, if (!isTimeKnown) AccentGold else LabelTertiary, androidx.compose.foundation.shape.CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (!isTimeKnown) androidx.compose.material3.Icon(
                        com.orbitara.astrology.ui.components.OrbitaraIcons.Check, contentDescription = null,
                        tint = AccentGold, modifier = Modifier.size(13.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(
                        text = if (other != null) "I don't know their birth time" else "I don't know my exact birth time",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (!isTimeKnown) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (!isTimeKnown) LabelPrimary else LabelSecondary,
                    )
                    if (!isTimeKnown) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (other != null) "That's fine. Their chart is read from the date alone."
                                else "No problem. You can add it later to see your Rising sign and houses.",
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
                .background(bgCanvas)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 14.dp),
        ) {
            CinematicContinueButton(
                text = if (isTimeKnown && !hourChosen) "Continue without a time" else "Continue",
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
