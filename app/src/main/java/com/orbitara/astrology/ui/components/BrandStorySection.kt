package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.OrbitaraComparisonData
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.CardBackground
import com.orbitara.astrology.theme.CosmicSpacing
import com.orbitara.astrology.theme.GlassThin
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.StaggeredReveal

/**
 * The brand story, rendered.
 *
 * ## Why this composable had to be written at all
 *
 * [OrbitaraComparisonData.BrandStory] existed for a while with no call sites anywhere in the
 * app. The positioning work had been done as *data* and then never given a surface, so the
 * only story a new user actually met was the comparison table — which argues we are better
 * than four named competitors before establishing why anybody should want the thing being
 * compared. An argument without a premise is just a list of assertions.
 *
 * So the story goes above the comparison, and in this order deliberately: the reader meets a
 * complaint they recognise (readings that could be about anyone), then the method, then the
 * receipt that makes the method checkable. The comparison table below it is then doing the
 * job comparisons are actually good at — proving a claim the reader has already accepted the
 * relevance of.
 *
 * ## Why the typography looks like this and not like Co-Star
 *
 * The reference points for a stark, high-contrast astrology aesthetic all converge on the same
 * execution: pure white on pure black, a tight grotesque or a Times-ish serif, no warmth
 * anywhere. It is a good design and it is thoroughly taken. Orbitara's ground is a warm
 * obsidian rather than #000, the accent is antique champagne gold rather than white, and the
 * structural device is a gold hairline rule with a letter-spaced small-caps eyebrow above it —
 * the same device the share card uses for its receipt block, so a shared image and this screen
 * are recognisably the same product. Warmth is the differentiator: the position is craft and
 * verifiability, and craft reads warm while brutalism reads cold.
 *
 * ## Motion
 *
 * Beats arrive on [StaggeredReveal], one step apart, so the story assembles at roughly reading
 * pace instead of landing as a wall of text. Under reduce-motion every beat is composed at
 * once with no animation.
 *
 * ## Layout contract
 *
 * Adds no horizontal padding of its own. It is rendered inside a container that already pads to
 * [CosmicSpacing.Medium], and the alternative — padding here and cancelling it there — is not
 * available, because `Modifier.padding` rejects negative values at runtime rather than at
 * compile time. Pass a padded [modifier] if you need it standalone.
 */
@Composable
fun BrandStorySection(
    modifier: Modifier = Modifier,
) {
    val story = OrbitaraComparisonData.BrandStory

    Column(
        modifier = modifier.fillMaxWidth(),
    ) {
        StaggeredReveal(index = 0) {
            Column(modifier = Modifier.fillMaxWidth()) {
                SectionEyebrow(text = "OUR STORY")
                Spacer(modifier = Modifier.height(CosmicSpacing.Small.dp))
                Text(
                    text = story.HEADLINE,
                    style = MaterialTheme.typography.headlineSmall,
                    color = AccentIvory,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 32.sp,
                )
                Spacer(modifier = Modifier.height(CosmicSpacing.XXSmall.dp))
                Text(
                    text = story.SUBHEADLINE,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                )
            }
        }

        Spacer(modifier = Modifier.height(CosmicSpacing.Large.dp))

        // The three beats. Each is one idea, in the order the argument needs them.
        val beats = listOf(story.THE_PROBLEM, story.THE_METHOD, story.THE_RECEIPT)
        beats.forEachIndexed { index, beat ->
            StaggeredReveal(index = index + 1) {
                Text(
                    text = beat,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    lineHeight = 23.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = CosmicSpacing.Medium.dp),
                )
            }
        }

        StaggeredReveal(index = beats.size + 1) {
            ClosingLine(text = story.THE_PROMISE)
        }

        Spacer(modifier = Modifier.height(CosmicSpacing.XLarge.dp))

        StaggeredReveal(index = beats.size + 2) {
            TrustMetricGrid()
        }
    }
}

/**
 * The gold-hairline-and-small-caps device, shared with the share card's receipt block.
 *
 * Letter spacing this wide is only legible at small sizes in caps, which is why the eyebrow is
 * caps and the body below it is not. A rule under an all-caps label is also the cheapest way to
 * signal structure without adding a heavier typeface to the app.
 */
@Composable
private fun SectionEyebrow(text: String) {
    Column {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = AccentGold,
            fontWeight = FontWeight.Medium,
            fontSize = 12.sp,
            letterSpacing = 1.6.sp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .width(28.dp)
                .height(1.dp)
                .background(AccentGold.copy(alpha = 0.55f)),
        )
    }
}

/**
 * The closing line, set apart.
 *
 * It is the one sentence in the section that is a statement of intent rather than a fact, so it
 * gets a left rule and ivory ink to mark the register change instead of being allowed to read as
 * another paragraph of explanation. Italics were the alternative and were rejected: the app has
 * one typeface and faked obliques on a warm dark ground look like a rendering bug.
 */
@Composable
private fun ClosingLine(text: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(52.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(AccentGold.copy(alpha = 0.7f)),
        )
        Spacer(modifier = Modifier.width(CosmicSpacing.Small.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = AccentIvory,
            lineHeight = 25.sp,
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * The four trust chips, two by two.
 *
 * A `Row` of two `Row`s rather than a `LazyVerticalGrid`: the count is fixed at four, and a lazy
 * grid nested in the parent's `verticalScroll` would need an explicit height to measure at all,
 * which is how a fixed-size grid ends up with a scrollbar inside it.
 *
 * Every chip's detail line is scoped to what it is actually true of — see the note on
 * [OrbitaraComparisonData.TRUST_METRICS] for the three claims that used to be here and were not.
 */
@Composable
private fun TrustMetricGrid() {
    val metrics = OrbitaraComparisonData.TRUST_METRICS

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(CosmicSpacing.XSmall.dp),
    ) {
        metrics.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(CosmicSpacing.XSmall.dp),
            ) {
                pair.forEach { metric ->
                    TrustMetricChip(
                        metric = metric,
                        modifier = Modifier.weight(1f),
                    )
                }
                // A trailing spacer keeps a lone chip at half width if the list is ever odd,
                // rather than letting it stretch across the row and read as a different element.
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TrustMetricChip(
    metric: OrbitaraComparisonData.TrustMetric,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardBackground)
            .border(0.5.dp, GlassThin, RoundedCornerShape(14.dp))
            .padding(horizontal = CosmicSpacing.Small.dp, vertical = CosmicSpacing.Small.dp),
    ) {
        Text(
            text = metric.value,
            style = MaterialTheme.typography.titleMedium,
            color = AccentGold,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = metric.label,
            style = MaterialTheme.typography.labelMedium,
            color = AccentIvory,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = metric.detail,
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            textAlign = TextAlign.Start,
        )
    }
}
