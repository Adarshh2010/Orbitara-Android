package com.orbitara.astrology.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.DailyEpigramCatalog
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import java.time.LocalDate

/**
 * Co-Star / The Pattern style Daily Epigram & Provocative Reflection Card.
 *
 * Deterministically keyed to the 365-day planetary calendar.
 * Uses Orbitara's bespoke astronomical armillary illustrations and watermarks
 * instead of cheap generic icons or glitter stars.
 */
@Composable
fun DailyEpigramCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val isDark = OrbitaraTheme.colors.isDark
    val today = remember { LocalDate.now() }
    val epigram = remember(today.dayOfYear) { DailyEpigramCatalog.today() }
    var showShareStudio by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (showShareStudio) ShareStudio(
        title = "Pass a little light on", subtitle = "A reflection for your story or someone on your mind.",
        cardType = "reflection", caption = "Thought you might need this today.",
        renderKey = epigram, onDismiss = { showShareStudio = false },
        render = { com.orbitara.astrology.utils.ShareCards.reflection(
            context, epigram.quote, epigram.focusArea, epigram.groundingAction, today.toString(),
        ) },
    )

    val accentGoldColor = if (isDark) StardustGold else Color(0xFF8C6D23)
    val cardBorderColor = if (isDark) AccentGold.copy(alpha = 0.35f) else Color(0xFFC8AE78).copy(alpha = 0.60f)

    val cardBackground = if (isDark) {
        listOf(
            Color(0xFF191724),
            SystemDarkElevated,
            Color(0xFF0F0E17)
        )
    } else {
        listOf(
            Color(0xFFFAF7F2),
            Color(0xFFF3ECE0),
            Color(0xFFEDE4D4)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.verticalGradient(cardBackground))
            .border(0.8.dp, cardBorderColor, RoundedCornerShape(22.dp))
    ) {
        // Orbitara Sacred Geometry Watermark in the card surface
        DailyEpigramWatermark(
            modifier = Modifier.matchParentSize(),
            tint = accentGoldColor
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header Row: Orbitara Astrolabe Mark + Eyebrow + Day Tag
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Bespoke Orbitara Celestial Vector Mark (No generic glitter icon)
                    OrbitaraReflectionMark(
                        modifier = Modifier.size(16.dp),
                        tint = accentGoldColor
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "DAILY REFLECTION",
                        style = OrbitaraEyebrow,
                        color = accentGoldColor,
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                    )
                }

                Surface(
                    color = if (isDark) CardBackgroundSubtle else Color(0x228C6D23),
                    shape = RoundedCornerShape(100.dp),
                    border = BorderStroke(0.5.dp, SeparatorColor)
                ) {
                    Text(
                        text = "Day ${epigram.dayOfYear}",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Focus Area Chip
            Surface(
                color = if (isDark) AccentGold.copy(alpha = 0.12f) else Color(0xFF8C6D23).copy(alpha = 0.10f),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.5.dp, if (isDark) AccentGold.copy(alpha = 0.35f) else Color(0xFF8C6D23).copy(alpha = 0.35f))
            ) {
                Text(
                    text = "FOCUS • ${epigram.focusArea.uppercase()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isDark) AccentGold else Color(0xFF7A5F20),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Punchy Poetic Quote
            Text(
                text = "“${epigram.quote}”",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = OrbitaraSerifFamily,
                    fontSize = 20.sp,
                    lineHeight = 28.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = LabelPrimary
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Grounding Action (Clean architectural editorial margin rule, no cheap glitter star)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDark) Color(0x33000000) else Color(0x40FFFFFF))
                    .border(0.5.dp, SeparatorColor, RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .width(2.5.dp)
                            .height(38.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(accentGoldColor)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "GROUNDING ACTION",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = epigram.groundingAction,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelPrimary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Social Share Action (Clean typography, no cheap icons)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isDark) CardBackgroundSubtle else Color(0x188C6D23))
                    .border(
                        width = 0.6.dp,
                        color = if (isDark) AccentGold.copy(alpha = 0.35f) else Color(0xFFC8AE78).copy(alpha = 0.50f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable {
                        haptic.play(HapticFeedbackType.Selection)
                        showShareStudio = true
                    }
                    .padding(vertical = 12.dp, horizontal = 16.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SEND THIS TO SOMEONE",
                    style = OrbitaraEyebrow,
                    color = if (isDark) StardustGold else Color(0xFF7A5F20),
                    fontSize = 11.5.sp,
                    letterSpacing = 1.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Orbitara Astrological Emblem for Daily Reflection.
 * Authentic geometric vector mark (outer meridian ring, inclined orbit ellipse, center focal seed).
 * Pure Compose Canvas, zero external icons, zero emojis.
 */
@Composable
fun OrbitaraReflectionMark(
    modifier: Modifier = Modifier,
    tint: Color = AccentGold
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = (size.minDimension / 2f) - 1.dp.toPx()

        // Outer meridian ring
        drawCircle(
            color = tint.copy(alpha = 0.85f),
            radius = radius,
            center = center,
            style = Stroke(width = 1.2.dp.toPx())
        )

        // Inclined orbital ellipse
        val rx = radius * 0.95f
        val ry = radius * 0.45f
        drawOval(
            color = tint.copy(alpha = 0.60f),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 0.9.dp.toPx())
        )

        // Center focal seed dot
        drawCircle(
            color = tint,
            radius = 1.8.dp.toPx(),
            center = center
        )
    }
}

/**
 * Subtle background watermark of Orbitara armillary astrolabe rings.
 */
@Composable
private fun DailyEpigramWatermark(
    modifier: Modifier = Modifier,
    tint: Color
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width * 0.90f, size.height * 0.30f)
        val maxR = size.width * 0.38f

        // Concentric rings
        drawCircle(
            color = tint.copy(alpha = 0.05f),
            radius = maxR,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )
        drawCircle(
            color = tint.copy(alpha = 0.04f),
            radius = maxR * 0.72f,
            center = center,
            style = Stroke(width = 0.8.dp.toPx())
        )
        drawCircle(
            color = tint.copy(alpha = 0.04f),
            radius = maxR * 0.44f,
            center = center,
            style = Stroke(width = 0.8.dp.toPx())
        )

        // Cardinal axes
        drawLine(
            color = tint.copy(alpha = 0.04f),
            start = Offset(center.x - maxR * 1.1f, center.y),
            end = Offset(center.x + maxR * 1.1f, center.y),
            strokeWidth = 0.8.dp.toPx()
        )
        drawLine(
            color = tint.copy(alpha = 0.04f),
            start = Offset(center.x, center.y - maxR * 1.1f),
            end = Offset(center.x, center.y + maxR * 1.1f),
            strokeWidth = 0.8.dp.toPx()
        )

        // Orbital ellipse
        val rx = maxR * 0.85f
        val ry = maxR * 0.40f
        drawOval(
            color = tint.copy(alpha = 0.04f),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width = 0.8.dp.toPx())
        )
    }
}
