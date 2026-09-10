package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.LabelSecondary

/**
 * Amora-grade Linked Celestial Diamond Step Indicator.
 *
 * Replaces generic linear progress bars with an antique astrolabe constellation track:
 * 5 diamond starlight nodes horizontally joined by a delicate hairline stroke (0.8dp).
 * - Completed & active steps: Solid Champagne Gold diamond (`✦`) with subtle starlight aura.
 * - Upcoming steps: Fine hairline outline diamond (`✧`).
 */
@Composable
fun CosmicProgressBar(
    currentPage: Int,
    totalPages: Int,
    modifier: Modifier = Modifier,
    statusText: String? = null,
) {
    LinkedDiamondStepIndicator(
        currentPage = currentPage,
        totalPages = totalPages,
        modifier = modifier,
        statusText = statusText,
    )
}

@Composable
fun LinkedDiamondStepIndicator(
    currentPage: Int,
    totalPages: Int,
    modifier: Modifier = Modifier,
    activeColor: Color = AccentGold,
    inactiveColor: Color = AccentGold.copy(alpha = 0.35f),
    lineColor: Color = AccentGold.copy(alpha = 0.28f),
    statusText: String? = null,
) {
    val count = totalPages.coerceAtLeast(2)
    val safeCurrent = currentPage.coerceIn(0, count - 1)

    // Breathing starlight pulse on the active diamond star
    val infiniteTransition = rememberInfiniteTransition(label = "diamond_glow")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glow_pulse"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .width(180.dp)
                .height(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val centerY = size.height / 2f
                val startX = 12.dp.toPx()
                val endX = size.width - 12.dp.toPx()
                val span = endX - startX
                val stepSpacing = span / (count - 1)

                // ── Continuous Golden Hairline Connector ──
                drawLine(
                    color = lineColor,
                    start = Offset(startX, centerY),
                    end = Offset(endX, centerY),
                    strokeWidth = 0.8.dp.toPx()
                )

                // ── Celestial Diamond Nodes ──
                for (i in 0 until count) {
                    val cx = startX + i * stepSpacing
                    val isCompletedOrActive = i <= safeCurrent
                    val isActive = i == safeCurrent

                    val baseRadius = if (isActive) 5.dp.toPx() else 4.dp.toPx()

                    // Starlight aura on active node
                    if (isActive) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    activeColor.copy(alpha = 0.40f),
                                    Color.Transparent
                                ),
                                center = Offset(cx, centerY),
                                radius = baseRadius * 2.4f * glowPulse
                            )
                        )
                    }

                    // 4-point celestial diamond star
                    val path = Path().apply {
                        moveTo(cx, centerY - baseRadius)
                        lineTo(cx + baseRadius * 0.72f, centerY)
                        lineTo(cx, centerY + baseRadius)
                        lineTo(cx - baseRadius * 0.72f, centerY)
                        close()
                    }

                    if (isCompletedOrActive) {
                        drawPath(path, color = activeColor)
                    } else {
                        drawPath(
                            path = path,
                            color = inactiveColor,
                            style = Stroke(width = 0.85.dp.toPx())
                        )
                    }
                }
            }
        }

        if (!statusText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            androidx.compose.material3.Text(
                text = statusText,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
            )
        }
    }
}

