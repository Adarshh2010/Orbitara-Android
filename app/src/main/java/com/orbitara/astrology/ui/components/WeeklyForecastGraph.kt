package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.theme.SystemDarkElevated
import java.time.LocalDate

@Composable
fun WeeklyForecastGraph(
    livePlanets: List<PlanetPosition>,
    modifier: Modifier = Modifier
) {
    val days = remember { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun") }
    val rulers = remember { listOf("Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn", "Sun") }
    val rulerDeities = remember { listOf("Chandra Dev", "Mangal Dev", "Budh Dev", "Guru Brihaspati", "Shukra Dev", "Shani Dev", "Surya Dev") }

    val todayIndex = remember { LocalDate.now().dayOfWeek.value - 1 }
    var selectedIndex by remember(todayIndex) { mutableIntStateOf(todayIndex.coerceIn(0, 6)) }

    val scores = remember(livePlanets) {
        rulers.map { ruler ->
            val planet = livePlanets.find { it.name.equals(ruler, ignoreCase = true) }
            if (planet != null) {
                var score = 60f
                if (planet.isRetrograde) score -= 15f
                if (planet.house in listOf(1, 5, 9)) score += 20f
                if (planet.house in listOf(6, 8, 12)) score -= 10f
                score.coerceIn(20f, 100f)
            } else {
                when (ruler) {
                    "Moon" -> 70f
                    "Mars" -> 50f
                    "Mercury" -> 85f
                    "Jupiter" -> 90f
                    "Venus" -> 75f
                    "Saturn" -> 40f
                    "Sun" -> 80f
                    else -> 50f
                }
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Planetary Energy Pulse",
            style = MaterialTheme.typography.titleMedium,
            color = LabelPrimary,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Tap any day to see how its ruling planet affects your energy.",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            lineHeight = 16.sp
        )
        Spacer(modifier = Modifier.height(20.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        val padding = 20.dp.toPx()
                        val graphWidth = size.width - padding * 2
                        val stepX = graphWidth / (days.size - 1)
                        val clickedIndex = ((offset.x - padding + stepX / 2) / stepX).toInt().coerceIn(0, 6)
                        selectedIndex = clickedIndex
                    }
                }
        ) {
            val gridColor = remember { SeparatorColor.copy(alpha = 0.5f) }

            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val height = size.height
                val padding = 20.dp.toPx()

                val startX = padding
                val endX = width - padding
                val startY = padding
                val endY = height - padding * 2

                val graphWidth = endX - startX
                val graphHeight = endY - startY
                val stroke1dp = 1.dp.toPx()

                for (i in 0..4) {
                    val y = startY + (i * graphHeight / 4)
                    drawLine(
                        color = gridColor,
                        start = Offset(startX, y),
                        end = Offset(endX, y),
                        strokeWidth = stroke1dp
                    )
                }

                val stepX = graphWidth / (days.size - 1)
                val points = Array(scores.size) { index ->
                    val score = scores[index]
                    val x = startX + index * stepX
                    val y = endY - ((score - 20) / 80f) * graphHeight
                    Offset(x, y.coerceIn(startY, endY))
                }

                val path = Path().apply {
                    if (points.isNotEmpty()) {
                        moveTo(points[0].x, points[0].y)
                        for (i in 0 until points.size - 1) {
                            val p1 = points[i]
                            val p2 = points[i + 1]
                            val midX = (p1.x + p2.x) / 2
                            cubicTo(
                                midX, p1.y,
                                midX, p2.y,
                                p2.x, p2.y
                            )
                        }
                    }
                }

                drawPath(
                    path = path,
                    color = AccentBlue,
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )

                val selectedRadius = 7.dp.toPx()
                val unselectedRadius = 4.dp.toPx()
                val textBottomY = height - 8.dp.toPx()

                val selectedTextSize = 13.sp.toPx()
                val unselectedTextSize = 11.sp.toPx()

                val selectedPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.WHITE
                    textSize = selectedTextSize
                    textAlign = android.graphics.Paint.Align.CENTER
                    isFakeBoldText = true
                    isAntiAlias = true
                }

                val unselectedPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.GRAY
                    textSize = unselectedTextSize
                    textAlign = android.graphics.Paint.Align.CENTER
                    isFakeBoldText = false
                    isAntiAlias = true
                }

                points.forEachIndexed { index, point ->
                    val isSelected = (index == selectedIndex)
                    drawCircle(
                        color = if (isSelected) AccentBlue else LabelPrimary,
                        radius = if (isSelected) selectedRadius else unselectedRadius,
                        center = point
                    )

                    drawContext.canvas.nativeCanvas.drawText(
                        days[index],
                        point.x,
                        textBottomY,
                        if (isSelected) selectedPaint else unselectedPaint
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        AnimatedContent(
            targetState = selectedIndex,
            transitionSpec = {
                fadeIn(tween(200)) togetherWith fadeOut(tween(200))
            },
            label = "forecast_detail"
        ) { idx ->
            val dayName = when (idx) {
                0 -> "Monday"
                1 -> "Tuesday"
                2 -> "Wednesday"
                3 -> "Thursday"
                4 -> "Friday"
                5 -> "Saturday"
                else -> "Sunday"
            }
            val selectedRuler = rulers.getOrElse(idx) { "Sun" }
            val selectedDeity = rulerDeities.getOrElse(idx) { "Surya Dev" }
            val scoreVal = scores.getOrElse(idx) { 50f }.toInt()
            val matchedPlanet = livePlanets.find { it.name.equals(selectedRuler, ignoreCase = true) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SystemDarkElevated)
                    .padding(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f, fill = false)
                        ) {
                            com.orbitara.astrology.ui.components.CelestialPlanetCanvas(
                                planetName = selectedRuler,
                                size = 36.dp
                            )
                            Column {
                                Text(
                                    text = "$dayName · $selectedRuler ($selectedDeity)",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = LabelPrimary,
                                    fontWeight = FontWeight.Bold
                                )
                                if (matchedPlanet != null) {
                                    Text(
                                        text = "In House ${matchedPlanet.house} (${matchedPlanet.rasiName})${if (matchedPlanet.isRetrograde) " · Retrograde" else ""}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentBlue
                                    )
                                }
                            }
                        }
                        Text(
                            text = "$scoreVal/100",
                            style = MaterialTheme.typography.titleMedium,
                            color = AccentBlue,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val explanation = if (matchedPlanet != null) {
                        when (selectedRuler) {
                            "Sun" -> "Surya Dev illuminates your confidence and vital spirit today. Great for bold decisions."
                            "Moon" -> "Chandra Dev governs your intuition and emotional balance today. Protect your peace."
                            "Mars" -> "Mangal Dev drives your passion and courage. Channel high energy into productive goals."
                            "Mercury" -> "Budh Dev enhances clear communication, intellect, and practical planning."
                            "Jupiter" -> "Guru Brihaspati opens doors for wisdom, spiritual growth, and fortune."
                            "Venus" -> "Shukra Dev fosters harmony, love, romance, and creative artistic expression."
                            "Saturn" -> "Shani Dev demands discipline, structure, and patience. Focus on hard work."
                            else -> "The day's ruler is not one of the seven classicals. Stay aware."
                        }
                    } else {
                        when (selectedRuler) {
                            "Sun" -> "Sunday is led by Sun (Surya Dev). Focus on vital health, leadership, and personal growth."
                            "Moon" -> "Monday is led by Moon (Chandra Dev). Focus on emotional alignment, rest, and family."
                            "Mars" -> "Tuesday is led by Mars (Mangal Dev). Focus on courageous action and overcoming obstacles."
                            "Mercury" -> "Wednesday is led by Mercury (Budh Dev). Focus on communication, learning, and business."
                            "Jupiter" -> "Thursday is led by Jupiter (Guru Brihaspati). Ideal for study, finance, and higher wisdom."
                            "Venus" -> "Friday is led by Venus (Shukra Dev). Prioritize relationships, arts, design, and relaxation."
                            "Saturn" -> "Saturday is led by Saturn (Shani Dev). Dedicate time to discipline, routine, and clearing debts."
                            else -> "Harmonize with the subtle planetary currents today."
                        }
                    }

                    Text(
                        text = explanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        lineHeight = 20.sp
                    )
                }
            }
        }
    }
}
