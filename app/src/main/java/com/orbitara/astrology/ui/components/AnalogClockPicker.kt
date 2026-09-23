package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import java.util.Locale
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AnalogClockPicker(
    initialHour: Int = 12,
    initialMinute: Int = 0,
    initialIsAm: Boolean = false,
    onTimeChanged: (hour: Int, minute: Int, isAm: Boolean) -> Unit
) {
    var hour by remember { mutableIntStateOf(initialHour) }
    var minute by remember { mutableIntStateOf(initialMinute) }
    var isAm by remember { mutableStateOf(initialIsAm) }
    var isAdjustingHours by remember { mutableStateOf(true) }

    var hasUserSetTime by remember { mutableStateOf(true) }

    /**
     * Full strength once the dial means something; visibly provisional until then.
     *
     * Suppressing the callback stopped the app from *recording* a time nobody chose, but
     * the face still read "01:16" in 54sp type, so a user could tap Continue believing
     * that was their answer and be silently filed as having no birth time. Dimming the
     * whole assembly and captioning it is the other half of the same fix: what the screen
     * claims and what the profile stores now agree.
     */
    val settledAlpha by animateFloatAsState(
        targetValue = if (hasUserSetTime) 1f else 0.42f,
        animationSpec = tween(durationMillis = 280),
        label = "clockSettled",
    )

    LaunchedEffect(hour, minute, isAm, hasUserSetTime) {
        if (hasUserSetTime) {
            onTimeChanged(hour, minute, isAm)
        }
    }

    val palette = com.orbitara.astrology.theme.OrbitaraTheme.colors
    val isDark = palette.isDark

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth()
    ) {
        // Digital Time Display (Co-Star Large Serif Style)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.graphicsLayer { alpha = settledAlpha },
        ) {
            Surface(
                onClick = { isAdjustingHours = true },
                color = if (isAdjustingHours) (if (isDark) Color(0xFF23283E) else palette.cardInset) else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.padding(4.dp)
            ) {
                Text(
                    text = String.format(Locale.getDefault(), "%02d", hour),
                    style = OrbitaraNumeric.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 50.sp,
                        color = if (isAdjustingHours) AccentGold else (if (isDark) Color.White else palette.textPrimary)
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            Text(
                text = ":",
                style = OrbitaraNumeric.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 50.sp,
                    color = if (isDark) Color.White.copy(alpha = 0.6f) else palette.textSecondary.copy(alpha = 0.6f)
                )
            )

            Surface(
                onClick = { isAdjustingHours = false },
                color = if (!isAdjustingHours) (if (isDark) Color(0xFF23283E) else palette.cardInset) else Color.Transparent,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.padding(4.dp)
            ) {
                Text(
                    text = String.format(Locale.getDefault(), "%02d", minute),
                    style = OrbitaraNumeric.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 50.sp,
                        color = if (!isAdjustingHours) AccentGold else (if (isDark) Color.White else palette.textPrimary)
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // AM / PM Switcher
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = { isAm = true; hasUserSetTime = true },
                    shape = RoundedCornerShape(8.dp),
                    color = if (isAm) AccentGold else (if (isDark) Color(0xFF1E2235) else palette.cardInset),
                    modifier = Modifier.size(width = 48.dp, height = 32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "AM",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isAm) (if (isDark) Color.Black else Color.White) else (if (isDark) Color.White.copy(alpha = 0.6f) else palette.textSecondary)
                        )
                    }
                }

                Surface(
                    onClick = { isAm = false; hasUserSetTime = true },
                    shape = RoundedCornerShape(8.dp),
                    color = if (!isAm) AccentGold else (if (isDark) Color(0xFF1E2235) else palette.cardInset),
                    modifier = Modifier.size(width = 48.dp, height = 32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "PM",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (!isAm) (if (isDark) Color.Black else Color.White) else (if (isDark) Color.White.copy(alpha = 0.6f) else palette.textSecondary)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Analog Clock Face Touch Canvas
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .graphicsLayer { alpha = settledAlpha }
                .size(240.dp)
                .clip(CircleShape)
                .background(if (isDark) Color(0xFF121524) else palette.cardElevated)
                .border(2.dp, if (isDark) Color(0xFF252A42) else palette.separator, CircleShape)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isAdjustingHours) {
                        fun updateFromOffset(offset: Offset) {
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f
                            val dx = offset.x - centerX
                            val dy = offset.y - centerY
                            var angle = atan2(dy, dx) * (180f / PI.toFloat()) + 90f
                            if (angle < 0) angle += 360f

                            hasUserSetTime = true
                            if (isAdjustingHours) {
                                val selectedHour = kotlin.math.round(angle / 30f).toInt() % 12
                                hour = if (selectedHour == 0) 12 else selectedHour
                            } else {
                                val selectedMinute = kotlin.math.round(angle / 6f).toInt() % 60
                                minute = selectedMinute
                            }
                        }

                        detectTapGestures { offset -> updateFromOffset(offset) }
                    }
                    .pointerInput(isAdjustingHours) {
                        fun updateFromOffset(offset: Offset) {
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f
                            val dx = offset.x - centerX
                            val dy = offset.y - centerY
                            var angle = atan2(dy, dx) * (180f / PI.toFloat()) + 90f
                            if (angle < 0) angle += 360f

                            hasUserSetTime = true
                            if (isAdjustingHours) {
                                val selectedHour = kotlin.math.round(angle / 30f).toInt() % 12
                                hour = if (selectedHour == 0) 12 else selectedHour
                            } else {
                                val selectedMinute = kotlin.math.round(angle / 6f).toInt() % 60
                                minute = selectedMinute
                            }
                        }

                        detectDragGestures { change, _ ->
                            updateFromOffset(change.position)
                        }
                    }
            ) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = size.width / 2f - 24.dp.toPx()

                // Draw hour markers (12 dots)
                for (i in 1..12) {
                    val angle = (i * 30 - 90) * (PI / 180f)
                    val markerX = center.x + (radius * 0.82f) * cos(angle).toFloat()
                    val markerY = center.y + (radius * 0.82f) * sin(angle).toFloat()
                    drawCircle(
                        color = if (isDark) Color.White.copy(alpha = 0.3f) else palette.textPrimary.copy(alpha = 0.22f),
                        radius = 3.dp.toPx(),
                        center = Offset(markerX, markerY)
                    )
                }

                // Draw Hour Hand
                val hourAngle = ((hour % 12 + minute / 60f) * 30 - 90) * (PI / 180f)
                val hourHandLength = radius * 0.5f
                val hourHandEnd = Offset(
                    center.x + hourHandLength * cos(hourAngle).toFloat(),
                    center.y + hourHandLength * sin(hourAngle).toFloat()
                )
                drawLine(
                    color = AccentGold,
                    start = center,
                    end = hourHandEnd,
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Draw Minute Hand
                val minuteAngle = (minute * 6 - 90) * (PI / 180f)
                val minuteHandLength = radius * 0.78f
                val minuteHandEnd = Offset(
                    center.x + minuteHandLength * cos(minuteAngle).toFloat(),
                    center.y + minuteHandLength * sin(minuteAngle).toFloat()
                )
                drawLine(
                    color = if (isDark) Color.White.copy(alpha = 0.85f) else palette.textPrimary.copy(alpha = 0.85f),
                    start = center,
                    end = minuteHandEnd,
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Center Pin
                drawCircle(
                    color = AccentGold,
                    radius = 6.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = if (isDark) Color(0xFF121524) else Color.White,
                    radius = 2.dp.toPx(),
                    center = center
                )
            }
        }

        // Only while nothing has been chosen. It disappears the instant the dial moves,
        // so the finished state is the clean face and not a permanent instruction.
        if (!hasUserSetTime) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Tap or drag the dial to set your birth time",
                style = MaterialTheme.typography.bodySmall,
                color = AccentGold.copy(alpha = 0.85f)
            )
        }
    }
}
