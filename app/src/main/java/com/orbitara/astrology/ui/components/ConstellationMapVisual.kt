package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.LocalMotionPreferences

/**
 * A small engraved star chart of a zodiac constellation.
 *
 * Quiet by design: gold hairlines and plain star points on the page's own canvas, no glow,
 * no twinkle, no diffraction spikes. The lines draw in once when the sign changes, and appear
 * immediately when the system asks for reduced motion.
 */
@Composable
fun ConstellationMapVisual(
    signName: String,
    modifier: Modifier = Modifier,
    height: Dp = 150.dp
) {
    val constellation = remember(signName) { getConstellationData(signName) }
    val gold = OrbitaraTheme.colors.accentGold
    val reduceMotion = LocalMotionPreferences.current.reduceMotion

    // One calm draw-in of the lines on first view; no looping animation.
    val lineProgress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    LaunchedEffect(signName, reduceMotion) {
        if (reduceMotion) {
            lineProgress.snapTo(1f)
        } else {
            lineProgress.snapTo(0f)
            lineProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
            )
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            val w = this.size.width
            val h = this.size.height

            val starPoints = constellation.stars.map { star ->
                Offset(star.x * w, star.y * h)
            }

            // Engraved hairlines between stars.
            val progress = lineProgress.value
            constellation.lines.forEach { (fromIdx, toIdx) ->
                if (fromIdx in starPoints.indices && toIdx in starPoints.indices) {
                    val p1 = starPoints[fromIdx]
                    val p2 = starPoints[toIdx]
                    val currentP2 = Offset(
                        x = p1.x + (p2.x - p1.x) * progress,
                        y = p1.y + (p2.y - p1.y) * progress
                    )
                    drawLine(
                        color = gold.copy(alpha = 0.55f * progress),
                        start = p1,
                        end = currentP2,
                        strokeWidth = 0.8.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Plain star points, sized by brightness. The brightest star gets a thin
            // engraved ring instead of a glow.
            constellation.stars.forEachIndexed { i, star ->
                val pt = starPoints[i]
                val radius = (star.magnitudeSize * 0.85f).dp.toPx()
                drawCircle(color = gold, radius = radius, center = pt)
                if (star.isAlpha) {
                    drawCircle(
                        color = gold.copy(alpha = 0.6f),
                        radius = radius * 2.2f,
                        center = pt,
                        style = Stroke(width = 0.7.dp.toPx())
                    )
                }
            }
        }
    }
}

private data class ConstellationStar(
    val x: Float,
    val y: Float,
    val magnitudeSize: Float,
    val isAlpha: Boolean = false,
    val tint: Color = AccentGold
)

private data class ConstellationData(
    val stars: List<ConstellationStar>,
    val lines: List<Pair<Int, Int>>
)

private fun getConstellationData(signName: String): ConstellationData {
    return when (signName.lowercase()) {
        "aries" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.18f, 0.55f, 2.2f),
                ConstellationStar(0.42f, 0.35f, 3.4f, isAlpha = true, tint = Color(0xFFFFCC80)), // Hamal
                ConstellationStar(0.68f, 0.45f, 2.8f), // Sheratan
                ConstellationStar(0.85f, 0.58f, 2.0f)  // Mesarthim
            ),
            lines = listOf(0 to 1, 1 to 2, 2 to 3)
        )

        "taurus" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.82f, 0.32f, 3.6f, isAlpha = true, tint = Color(0xFFFF8A65)), // Aldebaran (Red Giant)
                ConstellationStar(0.62f, 0.48f, 2.6f),
                ConstellationStar(0.45f, 0.42f, 2.4f),
                ConstellationStar(0.25f, 0.22f, 2.8f), // Elnath
                ConstellationStar(0.20f, 0.65f, 2.2f), // Tianguan
                ConstellationStar(0.48f, 0.68f, 2.0f),
                ConstellationStar(0.35f, 0.48f, 2.1f)  // Pleiades anchor
            ),
            lines = listOf(0 to 1, 1 to 2, 2 to 3, 1 to 5, 2 to 4, 2 to 6)
        )

        "gemini" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.25f, 0.25f, 3.2f, isAlpha = true, tint = Color(0xFFE0F7FA)), // Castor
                ConstellationStar(0.35f, 0.20f, 3.5f, isAlpha = true, tint = Color(0xFFFFE082)), // Pollux
                ConstellationStar(0.32f, 0.45f, 2.4f),
                ConstellationStar(0.48f, 0.42f, 2.4f),
                ConstellationStar(0.40f, 0.72f, 2.6f), // Alhena
                ConstellationStar(0.62f, 0.65f, 2.2f),
                ConstellationStar(0.75f, 0.78f, 2.2f)
            ),
            lines = listOf(0 to 2, 1 to 3, 2 to 3, 2 to 4, 3 to 5, 5 to 6)
        )

        "cancer" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.50f, 0.48f, 2.8f, isAlpha = true), // Asellus Australis
                ConstellationStar(0.50f, 0.32f, 2.4f), // Asellus Borealis
                ConstellationStar(0.22f, 0.22f, 2.2f),
                ConstellationStar(0.78f, 0.75f, 2.6f), // Al Tarf
                ConstellationStar(0.32f, 0.78f, 2.4f)  // Acubens
            ),
            lines = listOf(0 to 1, 1 to 2, 0 to 3, 0 to 4)
        )

        "leo" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.78f, 0.72f, 3.8f, isAlpha = true, tint = Color(0xFFE1F5FE)), // Regulus
                ConstellationStar(0.68f, 0.45f, 2.6f),
                ConstellationStar(0.55f, 0.32f, 3.0f), // Algieba
                ConstellationStar(0.52f, 0.18f, 2.2f),
                ConstellationStar(0.40f, 0.20f, 2.4f),
                ConstellationStar(0.38f, 0.35f, 2.2f),
                ConstellationStar(0.35f, 0.58f, 2.6f), // Zosma
                ConstellationStar(0.18f, 0.45f, 3.2f)  // Denebola
            ),
            lines = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 2, 2 to 6, 6 to 7, 7 to 0)
        )

        "scorpio" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.35f, 0.38f, 3.8f, isAlpha = true, tint = Color(0xFFFF7043)), // Antares
                ConstellationStar(0.22f, 0.25f, 2.6f), // Graffias
                ConstellationStar(0.18f, 0.38f, 2.4f), // Dschubba
                ConstellationStar(0.20f, 0.50f, 2.2f),
                ConstellationStar(0.45f, 0.52f, 2.6f),
                ConstellationStar(0.55f, 0.68f, 2.8f), // Sargas
                ConstellationStar(0.70f, 0.72f, 2.4f),
                ConstellationStar(0.82f, 0.58f, 3.2f)  // Shaula
            ),
            lines = listOf(1 to 2, 2 to 3, 2 to 0, 0 to 4, 4 to 5, 5 to 6, 6 to 7)
        )

        "sagittarius" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.50f, 0.32f, 3.0f), // Kaus Borealis
                ConstellationStar(0.42f, 0.48f, 2.8f), // Kaus Media
                ConstellationStar(0.45f, 0.70f, 3.4f, isAlpha = true), // Kaus Australis
                ConstellationStar(0.68f, 0.65f, 2.6f), // Ascella
                ConstellationStar(0.72f, 0.42f, 3.2f), // Nunki
                ConstellationStar(0.28f, 0.52f, 2.2f),
                ConstellationStar(0.85f, 0.38f, 2.0f)
            ),
            lines = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 0, 1 to 5, 4 to 6)
        )

        "virgo" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.40f, 0.82f, 3.6f, isAlpha = true), // Spica
                ConstellationStar(0.45f, 0.50f, 2.8f), // Porrima
                ConstellationStar(0.26f, 0.44f, 2.2f), // Zaniah
                ConstellationStar(0.10f, 0.34f, 2.2f), // Zavijava
                ConstellationStar(0.60f, 0.40f, 2.4f), // Minelauva
                ConstellationStar(0.74f, 0.18f, 2.6f), // Vindemiatrix
                ConstellationStar(0.62f, 0.64f, 2.2f)  // Heze
            ),
            lines = listOf(3 to 2, 2 to 1, 1 to 4, 4 to 5, 1 to 0, 4 to 6, 6 to 0)
        )

        "libra" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.55f, 0.20f, 3.2f, isAlpha = true), // Zubeneschamali
                ConstellationStar(0.28f, 0.46f, 3.0f), // Zubenelgenubi
                ConstellationStar(0.76f, 0.50f, 2.4f), // Zubenelhakrabi
                ConstellationStar(0.22f, 0.80f, 2.6f), // Brachium
                ConstellationStar(0.70f, 0.82f, 2.2f)  // Upsilon Librae
            ),
            lines = listOf(0 to 1, 0 to 2, 1 to 2, 1 to 3, 2 to 4)
        )

        "capricorn" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.12f, 0.24f, 2.4f), // Algedi
                ConstellationStar(0.20f, 0.34f, 2.8f), // Dabih
                ConstellationStar(0.44f, 0.76f, 2.4f), // Omega Capricorni
                ConstellationStar(0.68f, 0.62f, 2.2f),
                ConstellationStar(0.88f, 0.30f, 3.2f, isAlpha = true), // Deneb Algedi
                ConstellationStar(0.76f, 0.34f, 2.4f)  // Nashira
            ),
            lines = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 1)
        )

        "aquarius" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.30f, 0.26f, 3.2f, isAlpha = true), // Sadalsuud
                ConstellationStar(0.50f, 0.20f, 3.0f), // Sadalmelik
                ConstellationStar(0.60f, 0.30f, 2.2f), // Sadachbia
                ConstellationStar(0.67f, 0.24f, 2.2f),
                ConstellationStar(0.72f, 0.36f, 2.0f),
                ConstellationStar(0.46f, 0.82f, 2.8f), // Skat
                ConstellationStar(0.56f, 0.60f, 2.2f),
                ConstellationStar(0.12f, 0.36f, 2.2f)  // Albali
            ),
            lines = listOf(7 to 0, 0 to 1, 1 to 2, 2 to 3, 3 to 4, 1 to 6, 6 to 5)
        )

        "pisces" -> ConstellationData(
            stars = listOf(
                ConstellationStar(0.48f, 0.85f, 3.0f, isAlpha = true), // Alrescha
                ConstellationStar(0.66f, 0.76f, 2.0f),
                ConstellationStar(0.80f, 0.60f, 2.2f), // Circlet
                ConstellationStar(0.90f, 0.55f, 2.0f),
                ConstellationStar(0.94f, 0.66f, 2.0f),
                ConstellationStar(0.84f, 0.72f, 2.0f),
                ConstellationStar(0.36f, 0.55f, 2.0f),
                ConstellationStar(0.24f, 0.22f, 2.6f)
            ),
            lines = listOf(0 to 1, 1 to 2, 2 to 3, 3 to 4, 4 to 5, 5 to 2, 0 to 6, 6 to 7)
        )

        // Unknown sign name: draw nothing rather than an invented pattern.
        else -> ConstellationData(stars = emptyList(), lines = emptyList())
    }
}
