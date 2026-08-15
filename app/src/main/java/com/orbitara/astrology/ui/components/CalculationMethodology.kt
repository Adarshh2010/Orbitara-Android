package com.orbitara.astrology.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.CalculationProvenance
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.CosmicSpacing
import com.orbitara.astrology.theme.GlassThin
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.SystemDarkElevated

/**
 * The compact entry point: one line under the chart that opens the full methodology.
 *
 * Placed where a sceptical reader already is — looking at their own chart and wondering
 * whether to believe it. The wording states a method rather than an accolade, because a
 * method is the thing they can go and check.
 */
@Composable
fun CalculationProvenanceCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IosGroupedCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    role = Role.Button,
                    onClickLabel = "Read how your chart is calculated",
                    onClick = onClick,
                )
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = AccentBlue,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "How your chart is calculated",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = CalculationProvenance.SUMMARY,
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelSecondary,
                    lineHeight = 15.sp,
                )
            }
        }
    }
}

/**
 * The full methodology, sources and limits.
 *
 * Structured as method / source pairs rather than prose, because the point of the page is that
 * each line is independently checkable — a reader who cares about one claim should be able to
 * find it and go look it up without reading the rest. The limits sit in the same sheet as the
 * strengths on purpose: naming them is what makes the rest credible.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun CalculationMethodologySheet(onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SystemDarkElevated,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = CosmicSpacing.Large.dp)
                .padding(bottom = 40.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "How your chart is calculated",
                    style = MaterialTheme.typography.headlineMedium,
                    color = LabelPrimary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                // 48dp minimum touch target — see the note on the equivalent button in
                // AstrologerIntro. Same 32dp dismiss, same problem.
                IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = LabelSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            CalculationProvenance.METHODS.forEachIndexed { index, method ->
                if (index > 0) {
                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider(color = GlassThin, thickness = 0.5.dp)
                    Spacer(modifier = Modifier.height(18.dp))
                }
                Text(
                    text = method.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = LabelPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = method.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    lineHeight = 21.sp,
                )
                Spacer(modifier = Modifier.height(8.dp))
                // The citation, set apart. This is the line a reader looks up, so it is
                // reproduced closely enough to search for verbatim.
                Text(
                    text = method.source,
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    lineHeight = 16.sp,
                )
            }

            Spacer(modifier = Modifier.height(28.dp))
            HorizontalDivider(color = GlassThin, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "What this app does not claim",
                style = MaterialTheme.typography.titleSmall,
                color = LabelPrimary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(10.dp))
            CalculationProvenance.LIMITS.forEach { limit ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    Text(
                        text = "·",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelTertiary,
                        modifier = Modifier.width(14.dp),
                    )
                    Text(
                        text = limit,
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        lineHeight = 21.sp,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            HorizontalDivider(color = GlassThin, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Common questions",
                style = MaterialTheme.typography.titleSmall,
                color = LabelPrimary,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.height(14.dp))
            CalculationProvenance.FAQS.forEachIndexed { index, faq ->
                if (index > 0) Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = faq.question,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelPrimary,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 20.sp,
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = faq.answer,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    lineHeight = 21.sp,
                )
            }

            Spacer(modifier = Modifier.height(24.dp))
            HorizontalDivider(color = GlassThin, thickness = 0.5.dp)
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = CalculationProvenance.VERIFY_INVITATION,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelPrimary,
                lineHeight = 21.sp,
            )
        }
    }
}
