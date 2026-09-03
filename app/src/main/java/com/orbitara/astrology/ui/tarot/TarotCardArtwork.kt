package com.orbitara.astrology.ui.tarot

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.TarotCard
import com.orbitara.astrology.data.TarotSuit
import com.orbitara.astrology.data.TarotType
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-craft gold-leaf esoteric illustration engine for Tarot cards.
 *
 * Renders bespoke archetypal sigils for each Major Arcana card and Minor Arcana suits,
 * transforming the card face from a generic star into an authentic luxury collector's deck.
 */
@Composable
fun TarotCardArtwork(
    card: TarotCard,
    modifier: Modifier = Modifier,
    size: Dp = 64.dp
) {
    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.minDimension / 2f - 2.dp.toPx()

            // Subtle gold aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AccentGold.copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * 1.15f
                )
            )

            // Outer decorative filigree ring
            drawCircle(
                color = AccentGold.copy(alpha = 0.40f),
                radius = maxR,
                style = Stroke(width = 0.85.dp.toPx())
            )

            // Draw specific card archetype artwork
            if (card.type == TarotType.MAJOR) {
                drawMajorArcanaSigil(card.name, center, maxR)
            } else {
                drawMinorSuitSigil(card.suit ?: TarotSuit.WANDS, center, maxR)
            }
        }
    }
}

private fun DrawScope.drawMajorArcanaSigil(name: String, center: Offset, maxR: Float) {
    val gold = AccentGold
    val ivory = AccentIvory
    val strokeWidth = 1.1.dp.toPx()

    when (name.lowercase()) {
        "the sun" -> {
            // Radiant 16-ray solar face
            drawCircle(color = gold, radius = maxR * 0.42f, style = Stroke(width = strokeWidth), center = center)
            drawCircle(color = gold.copy(alpha = 0.35f), radius = maxR * 0.25f, center = center)
            for (i in 0 until 16) {
                val rad = Math.toRadians(i * 22.5)
                val isLong = i % 2 == 0
                val r1 = maxR * 0.48f
                val r2 = if (isLong) maxR * 0.88f else maxR * 0.68f
                drawLine(
                    color = gold,
                    start = Offset(center.x + r1 * cos(rad).toFloat(), center.y + r1 * sin(rad).toFloat()),
                    end = Offset(center.x + r2 * cos(rad).toFloat(), center.y + r2 * sin(rad).toFloat()),
                    strokeWidth = strokeWidth
                )
            }
        }

        "the moon" -> {
            // Interlocking Crescent and Full Moon
            drawCircle(color = ivory.copy(alpha = 0.20f), radius = maxR * 0.60f, center = center)
            val crescentPath = Path().apply {
                val r = maxR * 0.60f
                moveTo(center.x, center.y - r)
                cubicTo(center.x + r * 0.9f, center.y - r * 0.5f, center.x + r * 0.9f, center.y + r * 0.5f, center.x, center.y + r)
                cubicTo(center.x + r * 0.3f, center.y + r * 0.5f, center.x + r * 0.3f, center.y - r * 0.5f, center.x, center.y - r)
                close()
            }
            drawPath(path = crescentPath, color = gold)
            // 3 starlight droplets
            drawCircle(color = ivory, radius = 1.8.dp.toPx(), center = Offset(center.x - maxR * 0.35f, center.y - maxR * 0.2f))
            drawCircle(color = ivory, radius = 1.4.dp.toPx(), center = Offset(center.x - maxR * 0.45f, center.y + maxR * 0.15f))
            drawCircle(color = ivory, radius = 1.6.dp.toPx(), center = Offset(center.x - maxR * 0.25f, center.y + maxR * 0.45f))
        }

        "the star" -> {
            // 8-Pointed Celestial Guiding Star
            val starPath = Path().apply {
                for (i in 0 until 16) {
                    val r = if (i % 2 == 0) maxR * 0.80f else maxR * 0.28f
                    val rad = Math.toRadians((i * 22.5) - 90.0)
                    val px = center.x + r * cos(rad).toFloat()
                    val py = center.y + r * sin(rad).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(path = starPath, color = gold.copy(alpha = 0.30f))
            drawPath(path = starPath, color = gold, style = Stroke(width = strokeWidth))
            drawCircle(color = ivory, radius = 2.dp.toPx(), center = center)
        }

        "the magician" -> {
            // Lemniscate (Infinity) and Divine Wand
            val infPath = Path().apply {
                val span = maxR * 0.65f
                val h = maxR * 0.35f
                moveTo(center.x, center.y)
                cubicTo(center.x - span * 0.5f, center.y - h, center.x - span, center.y - h, center.x - span, center.y)
                cubicTo(center.x - span, center.y + h, center.x - span * 0.5f, center.y + h, center.x, center.y)
                cubicTo(center.x + span * 0.5f, center.y - h, center.x + span, center.y - h, center.x + span, center.y)
                cubicTo(center.x + span, center.y + h, center.x + span * 0.5f, center.y + h, center.x, center.y)
            }
            drawPath(path = infPath, color = gold, style = Stroke(width = 1.3.dp.toPx()))
            // Vertical Wand
            drawLine(
                color = gold,
                start = Offset(center.x, center.y - maxR * 0.75f),
                end = Offset(center.x, center.y + maxR * 0.75f),
                strokeWidth = strokeWidth
            )
            drawCircle(color = ivory, radius = 2.dp.toPx(), center = Offset(center.x, center.y - maxR * 0.75f))
        }

        "wheel of fortune" -> {
            // 8-Spoke Wheel of Destiny
            drawCircle(color = gold, radius = maxR * 0.65f, style = Stroke(width = strokeWidth), center = center)
            drawCircle(color = gold, radius = maxR * 0.25f, style = Stroke(width = strokeWidth), center = center)
            for (i in 0 until 8) {
                val rad = Math.toRadians(i * 45.0)
                drawLine(
                    color = gold,
                    start = Offset(center.x + maxR * 0.25f * cos(rad).toFloat(), center.y + maxR * 0.25f * sin(rad).toFloat()),
                    end = Offset(center.x + maxR * 0.65f * cos(rad).toFloat(), center.y + maxR * 0.65f * sin(rad).toFloat()),
                    strokeWidth = strokeWidth
                )
            }
        }

        "the lovers" -> {
            // Interlocking Sacred Circles & Solar Union
            val r = maxR * 0.42f
            drawCircle(color = gold, radius = r, style = Stroke(width = strokeWidth), center = Offset(center.x - r * 0.4f, center.y))
            drawCircle(color = gold, radius = r, style = Stroke(width = strokeWidth), center = Offset(center.x + r * 0.4f, center.y))
            drawCircle(color = ivory, radius = 2.5.dp.toPx(), center = center)
        }

        "death" -> {
            // White Rose of Transformation & Lunar Crescent Arc
            drawCircle(color = ivory, radius = maxR * 0.35f, style = Stroke(width = strokeWidth), center = center)
            drawCircle(color = ivory.copy(alpha = 0.3f), radius = maxR * 0.18f, center = center)
            val scythe = Path().apply {
                moveTo(center.x - maxR * 0.5f, center.y + maxR * 0.6f)
                cubicTo(center.x, center.y - maxR * 0.6f, center.x + maxR * 0.7f, center.y - maxR * 0.4f, center.x + maxR * 0.7f, center.y - maxR * 0.7f)
            }
            drawPath(path = scythe, color = gold, style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
        }

        "the world" -> {
            // Ouroboros Laurel Ellipse with Central Cosmic Axis
            drawCircle(color = gold, radius = maxR * 0.70f, style = Stroke(width = 1.2.dp.toPx()), center = center)
            drawCircle(color = ivory.copy(alpha = 0.35f), radius = maxR * 0.45f, center = center)
            // 4 Cardinal stars
            listOf(
                Offset(center.x, center.y - maxR * 0.70f),
                Offset(center.x, center.y + maxR * 0.70f),
                Offset(center.x - maxR * 0.70f, center.y),
                Offset(center.x + maxR * 0.70f, center.y)
            ).forEach { pt ->
                drawCircle(color = gold, radius = 2.2.dp.toPx(), center = pt)
            }
        }

        else -> {
            // Universal Sacred Esoteric Hexagram & Compass
            val starPath = Path().apply {
                for (i in 0 until 12) {
                    val r = if (i % 2 == 0) maxR * 0.72f else maxR * 0.38f
                    val rad = Math.toRadians((i * 30.0) - 90.0)
                    val px = center.x + r * cos(rad).toFloat()
                    val py = center.y + r * sin(rad).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(path = starPath, color = gold.copy(alpha = 0.25f))
            drawPath(path = starPath, color = gold, style = Stroke(width = strokeWidth))
            drawCircle(color = ivory, radius = 2.dp.toPx(), center = center)
        }
    }
}

private fun DrawScope.drawMinorSuitSigil(suit: TarotSuit, center: Offset, maxR: Float) {
    val gold = AccentGold
    val strokeWidth = 1.1.dp.toPx()

    when (suit) {
        TarotSuit.CUPS -> {
            // Sacred Chalice
            val chalice = Path().apply {
                val w = maxR * 0.55f
                val h = maxR * 0.50f
                moveTo(center.x - w, center.y - h)
                cubicTo(center.x - w, center.y + h * 0.5f, center.x + w, center.y + h * 0.5f, center.x + w, center.y - h)
                close()
            }
            drawPath(path = chalice, color = gold.copy(alpha = 0.30f))
            drawPath(path = chalice, color = gold, style = Stroke(width = strokeWidth))
            // Stem and base
            drawLine(color = gold, start = Offset(center.x, center.y + maxR * 0.25f), end = Offset(center.x, center.y + maxR * 0.65f), strokeWidth = strokeWidth)
            drawLine(color = gold, start = Offset(center.x - maxR * 0.35f, center.y + maxR * 0.65f), end = Offset(center.x + maxR * 0.35f, center.y + maxR * 0.65f), strokeWidth = strokeWidth)
        }

        TarotSuit.SWORDS -> {
            // Solar Broadsword
            drawLine(color = gold, start = Offset(center.x, center.y - maxR * 0.80f), end = Offset(center.x, center.y + maxR * 0.70f), strokeWidth = 1.5.dp.toPx())
            // Crossguard
            drawLine(color = gold, start = Offset(center.x - maxR * 0.40f, center.y + maxR * 0.30f), end = Offset(center.x + maxR * 0.40f, center.y + maxR * 0.30f), strokeWidth = 1.5.dp.toPx())
            // Pommel
            drawCircle(color = AccentIvory, radius = 2.2.dp.toPx(), center = Offset(center.x, center.y + maxR * 0.70f))
        }

        TarotSuit.WANDS -> {
            // Flowering Lotus Staff
            drawLine(color = gold, start = Offset(center.x, center.y - maxR * 0.75f), end = Offset(center.x, center.y + maxR * 0.75f), strokeWidth = 1.4.dp.toPx())
            // Sprouting leaves
            val leaf1 = Path().apply {
                moveTo(center.x, center.y - maxR * 0.2f)
                cubicTo(center.x - maxR * 0.35f, center.y - maxR * 0.35f, center.x - maxR * 0.35f, center.y - maxR * 0.1f, center.x, center.y - maxR * 0.05f)
            }
            val leaf2 = Path().apply {
                moveTo(center.x, center.y + maxR * 0.1f)
                cubicTo(center.x + maxR * 0.35f, center.y - maxR * 0.05f, center.x + maxR * 0.35f, center.y + maxR * 0.2f, center.x, center.y + maxR * 0.25f)
            }
            drawPath(path = leaf1, color = gold, style = Stroke(width = strokeWidth))
            drawPath(path = leaf2, color = gold, style = Stroke(width = strokeWidth))
            drawCircle(color = AccentIvory, radius = 2.dp.toPx(), center = Offset(center.x, center.y - maxR * 0.75f))
        }

        TarotSuit.PENTACLES -> {
            // Golden Alchemical Pentagram
            drawCircle(color = gold, radius = maxR * 0.65f, style = Stroke(width = strokeWidth), center = center)
            val star = Path().apply {
                for (i in 0 until 5) {
                    val step = (i * 2) % 5
                    val rad = Math.toRadians((step * 72.0) - 90.0)
                    val px = center.x + maxR * 0.65f * cos(rad).toFloat()
                    val py = center.y + maxR * 0.65f * sin(rad).toFloat()
                    if (i == 0) moveTo(px, py) else lineTo(px, py)
                }
                close()
            }
            drawPath(path = star, color = gold, style = Stroke(width = strokeWidth))
        }
    }
}
