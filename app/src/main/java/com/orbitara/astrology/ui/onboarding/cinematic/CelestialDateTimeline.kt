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
import androidx.compose.runtime.rememberUpdatedState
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

    // 0 / blank mean "not chosen yet". Unset fields show a dash and stay unset until the user
    // moves them, so nobody continues on a date they never entered.
    val monthSet = month in 1..12
    val daySet = day in 1..31
    val yearValue = year.toIntOrNull()?.takeIf { it in MIN_YEAR..MAX_YEAR }
    val yearSet = yearValue != null

    fun daysIn(m: Int, y: Int?): Int = (31 downTo 28).first { isValidCalendarDate(it, m, y) }

    fun commit(newDay: Int, newMonth: Int, newYear: Int?) {
        // Keep the day inside the chosen month (31 → 30 in April, 29 → 28 in a common year).
        val clampedDay = if (newDay in 1..31 && newMonth in 1..12) {
            newDay.coerceAtMost(daysIn(newMonth, newYear))
        } else {
            newDay
        }
        onDateChanged(clampedDay, newMonth, newYear?.toString() ?: "")
    }

    val complete = monthSet && daySet && yearSet && isValidCalendarDate(day, month, yearValue)

    val borderGlow by animateFloatAsState(
        targetValue = if (complete) 0.45f else 0.15f,
        animationSpec = if (reduceMotion) snap() else OrbitaraMotion.responsive(),
        label = "timeline_glow",
    )

    val spokenDate = buildString {
        append("Birth date: ")
        append(if (monthSet) MONTH_NAMES[month - 1] else "month not set")
        append(", ")
        append(if (daySet) "day $day" else "day not set")
        append(", ")
        append(if (yearSet) "$yearValue" else "year not set")
    }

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
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "YOUR DATE OF BIRTH",
                style = MaterialTheme.typography.labelSmall,
                color = AccentGold,
                letterSpacing = 1.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
            )
            Text(
                text = if (complete) "Set" else "Swipe or tap to set",
                style = MaterialTheme.typography.labelSmall,
                color = if (complete) AccentGold.copy(alpha = 0.9f) else LabelTertiary,
                fontSize = 11.sp,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = false) { contentDescription = spokenDate },
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TimelineScrollColumn(
                label = "MONTH",
                valueText = if (monthSet) MONTH_ABBR[month - 1] else "—",
                onIncrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    commit(day, if (!monthSet || month == 12) 1 else month + 1, yearValue)
                },
                onDecrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    commit(day, if (!monthSet || month == 1) 12 else month - 1, yearValue)
                },
                reduceMotion = reduceMotion,
                modifier = Modifier.weight(1.1f),
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(54.dp)
                    .background(SeparatorColor.copy(alpha = 0.4f)),
            )

            TimelineScrollColumn(
                label = "DAY",
                valueText = if (daySet) String.format(Locale.US, "%02d", day) else "—",
                onIncrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    val max = if (monthSet) daysIn(month, yearValue) else 31
                    commit(if (!daySet || day >= max) 1 else day + 1, month, yearValue)
                },
                onDecrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    val max = if (monthSet) daysIn(month, yearValue) else 31
                    commit(if (!daySet || day <= 1) max else day - 1, month, yearValue)
                },
                reduceMotion = reduceMotion,
                modifier = Modifier.weight(0.9f),
            )

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(54.dp)
                    .background(SeparatorColor.copy(alpha = 0.4f)),
            )

            TimelineScrollColumn(
                label = "YEAR",
                valueText = yearValue?.toString() ?: "—",
                onIncrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    commit(day, month, if (yearValue == null) YEAR_START else (yearValue + 1).coerceAtMost(MAX_YEAR))
                },
                onDecrement = {
                    haptic.play(HapticFeedbackType.Selection)
                    commit(day, month, if (yearValue == null) YEAR_START else (yearValue - 1).coerceAtLeast(MIN_YEAR))
                },
                reduceMotion = reduceMotion,
                // Years span six decades: a short swipe should cover one, not a single year.
                dragStepDp = 12f,
                modifier = Modifier.weight(1.1f),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = if (complete) "${MONTH_NAMES[month - 1]} $day, $yearValue" else "Swipe up or down on each column",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            fontSize = 13.sp,
        )
    }
}

/** Same bounds the previous year list offered. */
private const val MIN_YEAR = 1950
private const val MAX_YEAR = 2013

/** Where the year wheel starts when first touched: mid-range, so either direction is short. */
private const val YEAR_START = 1995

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
    dragStepDp: Float = 36f,
) {
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }
    // pointerInput(Unit) outlives recompositions; read the latest callbacks, not the first ones,
    // or every swipe steps from the value the screen opened with.
    val latestIncrement by rememberUpdatedState(onIncrement)
    val latestDecrement by rememberUpdatedState(onDecrement)

    Column(
        modifier = modifier
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { accumulatedDrag = 0f },
                    onDragCancel = { accumulatedDrag = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        accumulatedDrag += dragAmount
                        if (accumulatedDrag <= -dragStepDp.dp.toPx()) {
                            latestIncrement()
                            accumulatedDrag = 0f
                        } else if (accumulatedDrag >= dragStepDp.dp.toPx()) {
                            latestDecrement()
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
            modifier = Modifier.size(44.dp),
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
            modifier = Modifier.size(44.dp),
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
