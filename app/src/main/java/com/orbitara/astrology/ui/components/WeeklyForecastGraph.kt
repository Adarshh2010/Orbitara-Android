package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
    val days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val rulers = listOf("Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn", "Sun")
    val rulerDeities = listOf("Chandra Dev", "Mangal Dev", "Budh Dev", "Guru Brihaspati", "Shukra Dev", "Shani Dev", "Surya Dev")
    
    val todayIndex = LocalDate.now().dayOfWeek.value - 1
    // Keyed on the day so the default selection follows the date across midnight.
    // A bare remember would leave yesterday's weekday highlighted until the screen
    // is disposed, which is exactly what a user opening in the morning would see.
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
                
                for (i in 0..4) {
                    val y = startY + (i * graphHeight / 4)
                    drawLine(
                        color = SeparatorColor.copy(alpha = 0.5f),
                        start = Offset(startX, y),
                        end = Offset(endX, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val stepX = graphWidth / (days.size - 1)
                val points = scores.mapIndexed { index, score ->
                    val x = startX + index * stepX
                    val y = endY - ((score - 20) / 80f) * graphHeight
                    Offset(x, y.coerceIn(startY, endY))
                }
                
                val path = Path().apply {
                    if (points.isNotEmpty()) {
                        moveTo(points.first().x, points.first().y)
                        for (i in 0 until points.size - 1) {
                            val p1 = points[i]
                            val p2 = points[i + 1]
                            val controlPoint1 = Offset((p1.x + p2.x) / 2, p1.y)
                            val controlPoint2 = Offset((p1.x + p2.x) / 2, p2.y)
                            cubicTo(
                                controlPoint1.x, controlPoint1.y,
                                controlPoint2.x, controlPoint2.y,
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

                points.forEachIndexed { index, point ->
                    val isSelected = (index == selectedIndex)
                    drawCircle(
                        color = if (isSelected) AccentBlue else LabelPrimary,
                        radius = if (isSelected) 7.dp.toPx() else 4.dp.toPx(),
                        center = point
                    )
                    
                    val paint = android.graphics.Paint().apply {
                        color = if (isSelected) android.graphics.Color.WHITE else android.graphics.Color.GRAY
                        textSize = if (isSelected) 13.sp.toPx() else 11.sp.toPx()
                        textAlign = android.graphics.Paint.Align.CENTER
                        isFakeBoldText = isSelected
                        isAntiAlias = true
                    }
                    
                    drawContext.canvas.nativeCanvas.drawText(
                        days[index],
                        point.x,
                        height - 8.dp.toPx(),
                        paint
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        AnimatedContent(
            targetState = selectedIndex,
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(220)) },
            label = "weekly_graph_detail"
        ) { targetIndex ->
            val selectedDay = days[targetIndex]
            val selectedRuler = rulers[targetIndex]
            val selectedDeity = rulerDeities[targetIndex]
            val matchingPlanet = livePlanets.find { it.name.equals(selectedRuler, ignoreCase = true) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SystemDarkElevated)
                    .padding(14.dp)
            ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$selectedDay • Ruled by $selectedRuler ($selectedDeity)",
                        style = MaterialTheme.typography.titleSmall,
                        color = AccentBlue,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${scores[selectedIndex].toInt()}% Energy",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelSecondary
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                
                val detailText = if (matchingPlanet != null) {
                    "${selectedRuler} is currently positioned in ${matchingPlanet.rasiName} at ${matchingPlanet.degree}${if (matchingPlanet.isRetrograde) " (Retrograde)" else ""}. " +
                    when (selectedRuler) {
                        "Sun" -> "Surya Dev illuminates your confidence and vital spirit today. Great for bold decisions."
                        "Moon" -> "Chandra Dev governs your intuition and emotional balance today. Protect your peace."
                        "Mars" -> "Mangal Dev drives your passion and courage. Channel high energy into productive goals."
                        "Mercury" -> "Budh Dev enhances clear communication, intellect, and practical planning."
                        "Jupiter" -> "Guru Brihaspati opens doors for wisdom, spiritual growth, and fortune."
                        "Venus" -> "Shukra Dev fosters harmony, love, romance, and creative artistic expression."
                        "Saturn" -> "Shani Dev demands discipline, structure, and patience. Focus on hard work."
                        else -> "Focus on aligning your actions with planetary rhythms today."
                    }
                } else {
                    when (selectedRuler) {
                        "Sun" -> "Sunday is led by Sun (Surya Dev). Focus on vital health, leadership, and personal growth."
                        "Moon" -> "Monday is led by Moon (Chandra Dev). Focus on emotional alignment, rest, and family."
                        "Mars" -> "Tuesday is led by Mars (Mangal Dev). Focus on courageous action and overcoming obstacles."
                        "Mercury" -> "Wednesday is led by Mercury (Budh Dev). Focus on communication, learning, and business."
                        "Jupiter" -> "Thursday is led by Jupiter (Guru). Focus on spiritual reflection, wisdom, and teaching."
                        "Venus" -> "Friday is led by Venus (Shukra Dev). Focus on relationships, art, and harmony."
                        "Saturn" -> "Saturday is led by Saturn (Shani Dev). Focus on discipline, debt release, and patience."
                        else -> "Planetary influence brings unique energy to your day."
                    }
                }
                
                Text(
                    text = detailText,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelPrimary,
                    lineHeight = 18.sp
                )
            }
        }
    }
}
}

