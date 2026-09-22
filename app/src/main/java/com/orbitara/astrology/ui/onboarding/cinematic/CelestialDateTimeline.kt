package com.orbitara.astrology.ui.onboarding.cinematic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraNumeric
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.ui.onboarding.isValidCalendarDate
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import java.util.Locale

private val MONTH_NAMES = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)

private val MONTH_ABBR = listOf(
    "JAN", "FEB", "MAR", "APR", "MAY", "JUN",
    "JUL", "AUG", "SEP", "OCT", "NOV", "DEC"
)

/**
 * Celestial Date Timeline: Smooth, non-abrupt numeric wheel instruments for Month, Day, and Year.
 *
 * Features:
 * - Fluid directional number roll transitions via [AnimatedContent] using [OrbitaraMotion] tokens.
 * - Vertical inertial drag gestures with haptic detent feedback.
 * - Strict validation honoring [isValidCalendarDate].
 * - Supports light and dark mode through [OrbitaraTheme.colors].
 * - Accessible TalkBack semantics.
 */
@Composable
fun CelestialDateTimeline(
    day: Int,
    month: Int,
    year: String,
    onDateChanged: (day: Int, month: Int, year: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val motion = LocalMotionPreferences.current
    val reduceMotion = motion.reduceMotion
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark

    val safeMonth = if (month in 1..12) month else 1
    val parsedYear = year.toIntOrNull() ?: 1998
    val safeDay = if (day in 1..31) day else 1

    fun updateDate(newDay: Int, newMonth: Int, newYear: Int) {
        val yStr = newYear.toString()
        var validatedDay = newDay
        // Auto-clamp day if month has fewer days (e.g. Feb)
        while (validatedDay > 28 && !isValidCalendarDate(validatedDay, newMonth, newYear)) {
            validatedDay--
        }
        onDateChanged(validatedDay, newMonth, yStr)
    }

    val isDateValid = isValidCalendarDate(safeDay, safeMonth, parsedYear)

    val borderGlow by animateFloatAsState(
        targetValue = if (isDateValid && year.isNotBlank()) 0.45f else 0.15f,
        animationSpec = if (reduceMotion) snap() else OrbitaraMotion.responsive(),
        label = "timeline_glow",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    colors = if (isDark) {
                        listOf(Color(0xFF161826), Color(0xFF0F1019))
                    } else {
                        listOf(palette.cardElevated, palette.cardInset)
                    }
                )
            )
            .border(
                width = 1.dp,
                color = AccentGold.copy(alpha = borderGlow),
                shape = RoundedCornerShape(20.dp)
            )
            .padding(vertical = 18.dp, horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Celestial Header
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "CELESTIAL TIMELINE",
                style = MaterialTheme.typography.labelSmall,
                color = AccentGold,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
            )

            Text(
                text = if (isDateValid && year.isNotBlank()) "Aligned" else "Align Date",
                style = MaterialTheme.typography.labelSmall,
                color = if (isDateValid && year.isNotBlank()) AccentGold.copy(alpha = 0.9f) else LabelTertiary,
                fontSize = 11.sp,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Three Rolling Columns: [ Month | Day | Year ]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = "Birth date: ${MONTH_NAMES[safeMonth - 1]} $safeDay, $year"
                },
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Month Column
            TimelineScrollColumn(
                label = "MONTH",
                valueText = MONTH_ABBR[safeMonth - 1],
                onIncrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    val nextM = if (safeMonth == 12) 1 else safeMonth + 1
                    updateDate(safeDay, nextM, parsedYear)
                },
                onDecrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    val prevM = if (safeMonth == 1) 12 else safeMonth - 1
                    updateDate(safeDay, prevM, parsedYear)
                },
                reduceMotion = reduceMotion,
                modifier = Modifier.weight(1.1f),
            )

            // Celestial Divider
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(54.dp)
                    .background(SeparatorColor.copy(alpha = 0.4f)),
            )

            // Day Column
            TimelineScrollColumn(
                label = "DAY",
                valueText = String.format(Locale.US, "%02d", safeDay),
                onIncrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    val nextD = if (safeDay >= 31) 1 else safeDay + 1
                    updateDate(nextD, safeMonth, parsedYear)
                },
                onDecrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    val prevD = if (safeDay <= 1) 31 else safeDay - 1
                    updateDate(prevD, safeMonth, parsedYear)
                },
                reduceMotion = reduceMotion,
                modifier = Modifier.weight(0.9f),
            )

            // Celestial Divider
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(54.dp)
                    .background(SeparatorColor.copy(alpha = 0.4f)),
            )

            // Year Column
            TimelineScrollColumn(
                label = "YEAR",
                valueText = if (year.isBlank()) "—" else year,
                onIncrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    val nextY = (parsedYear + 1).coerceAtMost(2013)
                    updateDate(safeDay, safeMonth, nextY)
                },
                onDecrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    val prevY = (parsedYear - 1).coerceAtLeast(1950)
                    updateDate(safeDay, safeMonth, prevY)
                },
                reduceMotion = reduceMotion,
                modifier = Modifier.weight(1.1f),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Full month name indicator
        Text(
            text = "${MONTH_NAMES[safeMonth - 1]} $safeDay, $year",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            fontSize = 13.sp,
        )
    }
}

/**
 * Individual vertical rolling instrument column with smooth directional number animations.
 */
@Composable
private fun TimelineScrollColumn(
    label: String,
    valueText: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    reduceMotion: Boolean,
    modifier: Modifier = Modifier,
) {
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { accumulatedDrag = 0f },
                    onDragCancel = { accumulatedDrag = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        accumulatedDrag += dragAmount
                        if (accumulatedDrag <= -36f) {
                            onIncrement()
                            accumulatedDrag = 0f
                        } else if (accumulatedDrag >= 36f) {
                            onDecrement()
                            accumulatedDrag = 0f
                        }
                    },
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Label
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            fontSize = 10.sp,
            letterSpacing = 1.sp,
            fontWeight = FontWeight.Medium,
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Increment Arrow
        IconButton(
            onClick = onIncrement,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowUp,
                contentDescription = "Increase $label",
                tint = AccentGold.copy(alpha = 0.75f),
                modifier = Modifier.size(20.dp),
            )
        }

        // Smooth Rolling Value
        AnimatedContent(
            targetState = valueText,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn(tween(OrbitaraMotion.Micro)) togetherWith fadeOut(tween(OrbitaraMotion.Micro))
                } else {
                    (slideInVertically(
                        animationSpec = OrbitaraMotion.responsive(),
                        initialOffsetY = { -it / 2 },
                    ) + fadeIn(tween(OrbitaraMotion.Quick))) togetherWith
                        (slideOutVertically(
                            animationSpec = OrbitaraMotion.responsive(),
                            targetOffsetY = { it / 2 },
                        ) + fadeOut(tween(OrbitaraMotion.Micro)))
                }
            },
            label = "timeline_num_$label",
        ) { targetValue ->
            Text(
                text = targetValue,
                style = OrbitaraNumeric.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp,
                    letterSpacing = 0.5.sp,
                ),
                color = LabelPrimary,
                textAlign = TextAlign.Center,
            )
        }

        // Decrement Arrow
        IconButton(
            onClick = onDecrement,
            modifier = Modifier.size(28.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Decrease $label",
                tint = AccentGold.copy(alpha = 0.75f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
