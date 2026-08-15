package com.orbitara.astrology.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.SystemDarkGrouped

@Composable
fun CosmicProgressBar(
    currentPage: Int,
    totalPages: Int,
    modifier: Modifier = Modifier,
    statusText: String? = null,
) {
    // True fraction, with no head start.
    //
    // This read `0.20f + rawProgress * 0.80f` — the "goal gradient effect", which shows a bar
    // already one fifth full on the first step to make the remaining work feel shorter. The
    // problem is not the tactic, it is that the caller renders a percentage in the label right
    // beneath it: the text said 55% while the bar drew 48.6%, and the two never agreed on any
    // step. One of them had to be wrong, and the honest one is cheaper to keep correct.
    //
    // The caller now shows "Step 3 of 7", so the bar and the label are two views of the same
    // arithmetic and cannot drift.
    val progress by animateFloatAsState(
        targetValue = ((currentPage + 1).toFloat() / totalPages.toFloat()).coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow,
        ),
        label = "progress",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(SystemDarkGrouped),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = progress)
                    .clip(RoundedCornerShape(2.dp))
                    .background(com.orbitara.astrology.theme.AccentBlue),
            )
        }
        if (!statusText.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            androidx.compose.material3.Text(
                text = statusText,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                color = com.orbitara.astrology.theme.LabelSecondary,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}
