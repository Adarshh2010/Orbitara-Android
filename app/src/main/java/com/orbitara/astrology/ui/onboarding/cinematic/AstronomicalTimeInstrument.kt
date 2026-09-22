package com.orbitara.astrology.ui.onboarding.cinematic

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.CardBackgroundSubtle
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.OrbitaraNumeric
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Astronomical Time Instrument: A circular celestial astrolabe dial for capturing birth time.
 *
 * Features:
 * - Hour and minute concentric orbital rings.
 * - Sun marker (diurnal golden rays) and Moon marker (nocturnal silver crescent) shifting by time of day.
 * - Inertial touch rotation with haptic detents on every hour and 5-minute notch.
 * - Accessible fallback with TalkBack semantics and a toggle to standard numerical input.
 * - Uses [OrbitaraMotion] tokens and honors [LocalMotionPreferences.reduceMotion].
 */
@Composable
fun AstronomicalTimeInstrument(
    hour: Int,
    minute: Int,
    isAm: Boolean,
    onTimeChanged: (hour: Int, minute: Int, isAm: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val motion = LocalMotionPreferences.current
    val reduceMotion = motion.reduceMotion
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark

    var isAdjustingMinutes by remember { mutableStateOf(false) }

    // The gesture handlers below live as long as their pointerInput key. Without these they would
    // read the hour/minute/AM-PM from when the gesture scope started: a drag after toggling AM/PM
    // silently reverted it, and the "has the hour changed" check fired on every move event.
    val currentHour by rememberUpdatedState(hour)
    val currentMinute by rememberUpdatedState(minute)
    val currentIsAm by rememberUpdatedState(isAm)
    val currentOnTimeChanged by rememberUpdatedState(onTimeChanged)
    var showStandardPicker by remember { mutableStateOf(false) }

    // Last haptic notch index to avoid duplicate ticks
    var lastHapticNotch by remember { mutableIntStateOf(-1) }

    // Determine day vs night based on AM/PM and hour
    val isDaytime = remember(hour, isAm) {
        val h24 = when {
            hour == 12 && isAm -> 0
            hour == 12 -> 12
            !isAm -> hour + 12
            else -> hour
        }
        h24 in 6..17 // 6:00 AM to 5:59 PM is daytime
    }

    // Unwrapped so the hand always takes the short way round (11 → 12 → 1 must not spin back
    // through the whole dial). Held in a plain array: updated during composition, never observed.
    val markerTarget = when {
        isAdjustingMinutes -> (minute * 6f) - 90f
        else -> ((hour % 12 + minute / 60f) * 30f) - 90f
    }
    val unwrappedMarker = remember { floatArrayOf(markerTarget) }
    run {
        val delta = (((markerTarget - unwrappedMarker[0]) % 360f) + 540f) % 360f - 180f
        unwrappedMarker[0] += delta
    }
    val celestialMarkerAngle by animateFloatAsState(
        targetValue = unwrappedMarker[0],
        animationSpec = if (reduceMotion) snap() else OrbitaraMotion.responsive(),
        label = "marker_angle",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth(),
    ) {
        // Digital Readout & Celestial Badge
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .semantics {
                    val amPmStr = if (isAm) "AM" else "PM"
                    contentDescription = "Selected time: $hour hours, $minute minutes $amPmStr. Tap hour or minute to adjust."
                }
                .padding(vertical = 4.dp),
        ) {
            // Hour Button
            Surface(
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    isAdjustingMinutes = false
                },
                shape = RoundedCornerShape(14.dp),
                color = if (!isAdjustingMinutes) AccentGold.copy(alpha = 0.16f) else Color.Transparent,
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = if (!isAdjustingMinutes) AccentGold else SeparatorColor.copy(alpha = 0.4f),
                ),
                modifier = Modifier.padding(2.dp),
            ) {
                Text(
                    text = String.format(Locale.US, "%02d", hour),
                    style = OrbitaraNumeric.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 44.sp,
                        color = if (!isAdjustingMinutes) AccentGold else LabelPrimary,
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                )
            }

            Text(
                text = ":",
                style = OrbitaraNumeric.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 42.sp,
                    color = LabelSecondary.copy(alpha = 0.7f),
                ),
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            // Minute Button
            Surface(
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    isAdjustingMinutes = true
                },
                shape = RoundedCornerShape(14.dp),
                color = if (isAdjustingMinutes) AccentGold.copy(alpha = 0.16f) else Color.Transparent,
                border = androidx.compose.foundation.BorderStroke(
                    width = 1.dp,
                    color = if (isAdjustingMinutes) AccentGold else SeparatorColor.copy(alpha = 0.4f),
                ),
                modifier = Modifier.padding(2.dp),
            ) {
                Text(
                    text = String.format(Locale.US, "%02d", minute),
                    style = OrbitaraNumeric.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 44.sp,
                        color = if (isAdjustingMinutes) AccentGold else LabelPrimary,
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // AM / PM and Celestial Phase Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // AM Button
                Surface(
                    onClick = {
                        if (!isAm) {
                            haptic.play(HapticFeedbackType.Selection)
                            onTimeChanged(hour, minute, true)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isAm) AccentGold else if (isDark) Color(0xFF1E2130) else palette.cardInset,
                    modifier = Modifier.size(width = 56.dp, height = 48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "AM",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isAm) Color(0xFF0D0C10) else LabelSecondary,
                        )
                    }
                }

                // PM Button
                Surface(
                    onClick = {
                        if (isAm) {
                            haptic.play(HapticFeedbackType.Selection)
                            onTimeChanged(hour, minute, false)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = if (!isAm) AccentGold else if (isDark) Color(0xFF1E2130) else palette.cardInset,
                    modifier = Modifier.size(width = 56.dp, height = 48.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "PM",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (!isAm) Color(0xFF0D0C10) else LabelSecondary,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Ring Selector Tab Pill: [ Hour Dial | Minute Dial ]
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(if (isDark) Color(0xFF161822) else palette.cardInset)
                .padding(3.dp),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (!isAdjustingMinutes) AccentGold.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable {
                        haptic.play(HapticFeedbackType.Selection)
                        isAdjustingMinutes = false
                    }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Hour Ring",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (!isAdjustingMinutes) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (!isAdjustingMinutes) AccentGold else LabelSecondary,
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isAdjustingMinutes) AccentGold.copy(alpha = 0.22f) else Color.Transparent)
                    .clickable {
                        haptic.play(HapticFeedbackType.Selection)
                        isAdjustingMinutes = true
                    }
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Minute Ring",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isAdjustingMinutes) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isAdjustingMinutes) AccentGold else LabelSecondary,
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // ── Main Dial Surface ──
        if (!showStandardPicker) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(260.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = if (isDark) {
                                listOf(Color(0xFF191C2C), Color(0xFF0D0E17))
                            } else {
                                listOf(palette.cardElevated, palette.cardInset)
                            },
                        )
                    )
                    .border(
                        width = 1.2.dp,
                        brush = Brush.sweepGradient(
                            listOf(
                                AccentGold.copy(alpha = 0.6f),
                                SeparatorColor,
                                AccentGold.copy(alpha = 0.2f),
                                SeparatorColor,
                                AccentGold.copy(alpha = 0.6f),
                            )
                        ),
                        shape = CircleShape,
                    )
                    .semantics {
                        role = Role.Button
                        contentDescription = if (isAdjustingMinutes) "Minute dial: $minute minutes" else "Hour dial: $hour o'clock"
                    }
                    .pointerInput(isAdjustingMinutes) {
                        fun updateAngle(offset: Offset) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            var deg = (atan2(dy, dx) * (180f / PI.toFloat())) + 90f
                            if (deg < 0) deg += 360f

                            if (isAdjustingMinutes) {
                                val newMin = ((deg / 6f).roundToInt()) % 60
                                if (newMin != currentMinute) {
                                    val notch = newMin / 5
                                    if (notch != lastHapticNotch) {
                                        haptic.play(HapticFeedbackType.Selection)
                                        lastHapticNotch = notch
                                    }
                                    currentOnTimeChanged(currentHour, newMin, currentIsAm)
                                }
                            } else {
                                val rawH = ((deg / 30f).roundToInt()) % 12
                                val newH = if (rawH == 0) 12 else rawH
                                if (newH != currentHour) {
                                    haptic.play(HapticFeedbackType.Selection)
                                    currentOnTimeChanged(newH, currentMinute, currentIsAm)
                                }
                            }
                        }

                        detectTapGestures { offset -> updateAngle(offset) }
                    }
                    .pointerInput(isAdjustingMinutes) {
                        fun updateAngle(offset: Offset) {
                            val cx = size.width / 2f
                            val cy = size.height / 2f
                            val dx = offset.x - cx
                            val dy = offset.y - cy
                            var deg = (atan2(dy, dx) * (180f / PI.toFloat())) + 90f
                            if (deg < 0) deg += 360f

                            if (isAdjustingMinutes) {
                                val newMin = ((deg / 6f).roundToInt()) % 60
                                if (newMin != currentMinute) {
                                    val notch = newMin / 5
                                    if (notch != lastHapticNotch) {
                                        haptic.play(HapticFeedbackType.Selection)
                                        lastHapticNotch = notch
                                    }
                                    currentOnTimeChanged(currentHour, newMin, currentIsAm)
                                }
                            } else {
                                val rawH = ((deg / 30f).roundToInt()) % 12
                                val newH = if (rawH == 0) 12 else rawH
                                if (newH != currentHour) {
                                    haptic.play(HapticFeedbackType.Selection)
                                    currentOnTimeChanged(newH, currentMinute, currentIsAm)
                                }
                            }
                        }

                        detectDragGestures { change, _ ->
                            updateAngle(change.position)
                        }
                    },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val center = Offset(cx, cy)
                    val rOuter = cx - 18.dp.toPx()
                    val rInner = cx - 46.dp.toPx()

                    // Track 1: Outer Minute Orbit Ring
                    drawCircle(
                        color = if (isDark) AccentGold.copy(alpha = 0.12f) else SeparatorColor.copy(alpha = 0.4f),
                        radius = rOuter,
                        center = center,
                        style = Stroke(width = 0.8.dp.toPx()),
                    )

                    // Track 2: Inner Hour Orbit Ring
                    drawCircle(
                        color = if (isDark) AccentGold.copy(alpha = 0.18f) else SeparatorColor.copy(alpha = 0.6f),
                        radius = rInner,
                        center = center,
                        style = Stroke(width = 1.dp.toPx()),
                    )

                    // Minute ticks on outer ring
                    for (i in 0 until 60) {
                        val a = (i * 6 - 90) * (PI / 180f)
                        val isMajor = i % 5 == 0
                        val tickLen = if (isMajor) 7.dp.toPx() else 3.5.dp.toPx()
                        val pStart = Offset(
                            cx + (rOuter - tickLen) * cos(a).toFloat(),
                            cy + (rOuter - tickLen) * sin(a).toFloat(),
                        )
                        val pEnd = Offset(
                            cx + rOuter * cos(a).toFloat(),
                            cy + rOuter * sin(a).toFloat(),
                        )
                        val tickColor = when {
                            isMajor && isAdjustingMinutes -> AccentGold.copy(alpha = 0.85f)
                            isMajor -> (if (isDark) Color.White else palette.textPrimary).copy(alpha = 0.4f)
                            isAdjustingMinutes -> AccentGold.copy(alpha = 0.3f)
                            else -> SeparatorColor.copy(alpha = 0.35f)
                        }
                        drawLine(
                            color = tickColor,
                            start = pStart,
                            end = pEnd,
                            strokeWidth = if (isMajor) 1.5.dp.toPx() else 0.8.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    // Hour celestial studs on inner ring (12 positions)
                    for (h in 1..12) {
                        val a = (h * 30 - 90) * (PI / 180f)
                        val p = Offset(
                            cx + rInner * cos(a).toFloat(),
                            cy + rInner * sin(a).toFloat(),
                        )
                        val isSelectedH = hour == h
                        val studColor = when {
                            isSelectedH -> AccentGold
                            !isAdjustingMinutes -> AccentGold.copy(alpha = 0.5f)
                            else -> (if (isDark) Color.White else palette.textPrimary).copy(alpha = 0.25f)
                        }
                        val studR = if (isSelectedH) 3.5.dp.toPx() else 2.dp.toPx()
                        drawCircle(color = studColor, radius = studR, center = p)
                    }

                    // Draw Celestial Pointer Hand
                    val currentRadius = if (isAdjustingMinutes) rOuter - 6.dp.toPx() else rInner
                    val rad = (celestialMarkerAngle) * (PI / 180f)
                    val tip = Offset(
                        cx + currentRadius * cos(rad).toFloat(),
                        cy + currentRadius * sin(rad).toFloat(),
                    )

                    // Hand Line
                    drawLine(
                        color = AccentGold.copy(alpha = 0.75f),
                        start = center,
                        end = tip,
                        strokeWidth = if (isAdjustingMinutes) 1.8.dp.toPx() else 2.4.dp.toPx(),
                        cap = StrokeCap.Round,
                    )

                    // ── Celestial Marker: Sun or Moon ──
                    if (isDaytime) {
                        // Golden Sun Marker
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(AccentGold, AccentGold.copy(alpha = 0.25f), Color.Transparent),
                                center = tip,
                                radius = 18.dp.toPx(),
                            ),
                            radius = 18.dp.toPx(),
                            center = tip,
                        )
                        drawCircle(color = AccentGold, radius = 5.dp.toPx(), center = tip)
                        drawCircle(color = Color.White, radius = 2.dp.toPx(), center = tip)
                    } else {
                        // Nocturnal Moon Marker
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(AccentIvory, AccentBlue.copy(alpha = 0.3f), Color.Transparent),
                                center = tip,
                                radius = 16.dp.toPx(),
                            ),
                            radius = 16.dp.toPx(),
                            center = tip,
                        )
                        drawCircle(color = AccentIvory, radius = 4.5.dp.toPx(), center = tip)
                        // Crescent shadow
                        drawCircle(
                            color = if (isDark) Color(0xFF131522) else palette.cardElevated,
                            radius = 4.2.dp.toPx(),
                            center = Offset(tip.x - 2.5.dp.toPx(), tip.y - 1.dp.toPx()),
                        )
                    }

                    // Center Hub Astrolabe Brass Pin
                    drawCircle(
                        color = AccentGold,
                        radius = 8.dp.toPx(),
                        center = center,
                    )
                    drawCircle(
                        color = if (isDark) Color(0xFF0F111D) else Color.White,
                        radius = 3.dp.toPx(),
                        center = center,
                    )
                }
            }
        } else {
            // Accessible standard fallback picker
            StandardTimeFallbackPicker(
                hour = hour,
                minute = minute,
                isAm = isAm,
                onTimeChanged = onTimeChanged,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Toggle between Astronomical Dial and Standard Picker
        TextButton(
            onClick = {
                haptic.play(HapticFeedbackType.Selection)
                showStandardPicker = !showStandardPicker
            },
        ) {
            Text(
                text = if (showStandardPicker) "Switch to astronomical dial" else "Switch to standard picker",
                style = MaterialTheme.typography.bodySmall,
                color = AccentGold.copy(alpha = 0.9f),
            )
        }
    }
}

/**
 * Standard accessible fallback numeric picker for TalkBack users and standard input.
 */
@Composable
private fun StandardTimeFallbackPicker(
    hour: Int,
    minute: Int,
    isAm: Boolean,
    onTimeChanged: (hour: Int, minute: Int, isAm: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    val palette = OrbitaraTheme.colors
    val isDark = palette.isDark

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (isDark) Color(0xFF141724) else palette.cardInset)
            .border(1.dp, SeparatorColor, RoundedCornerShape(16.dp))
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Standard Time Controls",
                style = MaterialTheme.typography.titleSmall,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Hour Adjuster
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TextButton(onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        val nextH = if (hour == 12) 1 else hour + 1
                        onTimeChanged(nextH, minute, isAm)
                    }) {
                        Text("+", fontSize = 24.sp, color = AccentGold)
                    }
                    Text(
                        text = String.format(Locale.US, "%02d h", hour),
                        style = OrbitaraNumeric.copy(fontWeight = FontWeight.Bold, fontSize = 28.sp),
                        color = LabelPrimary,
                    )
                    TextButton(onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        val prevH = if (hour == 1) 12 else hour - 1
                        onTimeChanged(prevH, minute, isAm)
                    }) {
                        Text("−", fontSize = 24.sp, color = AccentGold)
                    }
                }

                Text(
                    text = ":",
                    style = OrbitaraNumeric.copy(fontWeight = FontWeight.Bold, fontSize = 28.sp),
                    color = LabelSecondary,
                )

                // Minute Adjuster
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    TextButton(onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        val nextM = (minute + 5) % 60
                        onTimeChanged(hour, nextM, isAm)
                    }) {
                        Text("+", fontSize = 24.sp, color = AccentGold)
                    }
                    Text(
                        text = String.format(Locale.US, "%02d m", minute),
                        style = OrbitaraNumeric.copy(fontWeight = FontWeight.Bold, fontSize = 28.sp),
                        color = LabelPrimary,
                    )
                    TextButton(onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        val prevM = if (minute - 5 < 0) 55 else minute - 5
                        onTimeChanged(hour, prevM, isAm)
                    }) {
                        Text("−", fontSize = 24.sp, color = AccentGold)
                    }
                }
            }
        }
    }
}
