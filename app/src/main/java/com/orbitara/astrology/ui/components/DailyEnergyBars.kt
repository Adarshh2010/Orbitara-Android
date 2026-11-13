package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CosmicOracleManager.DailyHoroscopeResult
import com.orbitara.astrology.theme.AccentOrange
import com.orbitara.astrology.theme.AccentPurple
import com.orbitara.astrology.theme.EnergyCareer
import com.orbitara.astrology.theme.EnergyLove
import com.orbitara.astrology.theme.EnergyMind
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.StardustGold
import com.orbitara.astrology.utils.SemanticLabels

/**
 * One life area, its ruling planet, and how strong today's transits leave it.
 *
 * [score] is 0..1, matching the server's own range, so nothing has to remember whether a
 * given number is a fraction or a percentage — the conversion happens once, at the point it
 * is drawn.
 */
data class DailyEnergyMetric(
    val label: String,
    val ruler: String,
    val note: String,
    val score: Float,
    val color: Color,
)

/**
 * The life areas shown in the daily reading, in display order.
 *
 * Six rather than three. The server already computes ten categories from the day's real
 * transit houses (see backend/functions/dailyHoroscope.js) and until now the UI read exactly
 * three of them — the other seven were fetched, cached, and thrown away.
 *
 * The six chosen are the ones with a distinct classical ruler, which is why each row can name
 * a planet honestly: Venus, Mercury, Saturn, Jupiter, Moon, Sun. That is also the same set
 * that drives the day-of-week focus rotation in the generator, so the reading's leading theme
 * always corresponds to a bar the reader can see. Physique, status, travel and friends are
 * deliberately left out of this view: they would either double up a ruler already listed or
 * push the sheet past the point where a bar chart is still readable at a glance.
 *
 * The first three keep their original position so nothing a returning user already reads
 * appears to have moved.
 *
 * Love, Mind and Career come from the dedicated fields because those are guaranteed present —
 * including in the offline fallback and in readings cached by older builds. The new three come
 * from [DailyHoroscopeResult.categoryScores] and are shown as an all-or-none trio: a partial
 * row was the visual bug that made this look like three real measurements plus three missing
 * ones. If the sky could not be read, none of that trio is drawn.
 */
fun dailyEnergyMetrics(result: DailyHoroscopeResult): List<DailyEnergyMetric> {
    if (result.isGeneralGuidance) return emptyList()
    val metrics = mutableListOf(
        DailyEnergyMetric(
            label = "Love & Harmony",
            ruler = "Venus",
            note = "Emotional connection and romance.",
            score = result.loveScore,
            color = EnergyLove,
        ),
        DailyEnergyMetric(
            label = "Mind & Intellect",
            ruler = "Mercury",
            note = "Communication and decision-making.",
            score = result.mindScore,
            color = EnergyMind,
        ),
        DailyEnergyMetric(
            label = "Career & Discipline",
            ruler = "Saturn",
            note = "Drive, responsibility, and growth.",
            score = result.careerScore,
            color = EnergyCareer,
        ),
    )

    val finances = result.categoryScores["finances"]
    val family = result.categoryScores["family"]
    val health = result.categoryScores["health"]

    if (finances != null && family != null && health != null) {
        metrics += DailyEnergyMetric(
            label = "Money & Fortune",
            ruler = "Jupiter",
            note = "Earnings, gains, and what you can commit to.",
            score = finances,
            color = StardustGold,
        )
        metrics += DailyEnergyMetric(
            label = "Family & Home",
            ruler = "Moon",
            note = "Domestic peace and the people closest to you.",
            score = family,
            color = AccentPurple,
        )
        metrics += DailyEnergyMetric(
            label = "Health & Vitality",
            ruler = "Sun",
            note = "Stamina, rest, and physical resilience.",
            score = health,
            color = AccentOrange,
        )
    }

    return metrics
}

/**
 * The whole set of life-area bars.
 *
 * Replaces three hand-written, near-identical rows. They had to be copied to add a fourth,
 * and a copied row is how one metric ends up reading another metric's score — the kind of
 * defect that looks like an astrology disagreement rather than a bug.
 */
@Composable
fun DailyEnergyBars(
    metrics: List<DailyEnergyMetric>,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        metrics.forEachIndexed { index, metric ->
            // Staggered so the six bars sweep down the list instead of snapping in together.
            // Six simultaneous fills read as a progress dialog; a cascade reads as measurement,
            // which is what these actually are.
            DailyEnergyBar(metric = metric, fillDelayMs = 70 * index)
        }
    }
}

@Composable
private fun DailyEnergyBar(metric: DailyEnergyMetric, fillDelayMs: Int) {
    val fraction = metric.score.coerceIn(0f, 1f)
    val percent = (fraction * 100).toInt()

    // Animates from zero on first composition, so the sheet fills in rather than snapping.
    var target by androidx.compose.runtime.remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    androidx.compose.runtime.LaunchedEffect(fraction) {
        target = fraction
    }
    
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(
            durationMillis = 850,
            delayMillis = fillDelayMs,
            easing = FastOutSlowInEasing,
        ),
        label = "energy_${metric.label}",
    )

    // One node for the whole row. Left as separate nodes, a screen reader announces the label,
    // the planet and the percentage as three unrelated fragments, and the bar itself — a Box
    // with a background — contributes nothing at all, so the number would be read with no
    // indication of what it measures.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription =
                    "${SemanticLabels.energyRing(metric.label, fraction)}. " +
                        "Ruled by ${metric.ruler}. ${metric.note}"
            },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(metric.color),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = metric.label,
                style = MaterialTheme.typography.titleSmall,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = metric.ruler,
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(metric.color.copy(alpha = 0.12f))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.titleSmall,
                color = metric.color,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Track and fill. The track is the metric's own colour at low alpha rather than a
        // neutral grey, so a low score still reads as "this bar is short" instead of "this bar
        // failed to load".
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50))
                .background(metric.color.copy(alpha = 0.16f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .height(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(metric.color),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = metric.note,
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
        )
    }
}
