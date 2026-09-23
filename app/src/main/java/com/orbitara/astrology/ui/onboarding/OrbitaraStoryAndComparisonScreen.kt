package com.orbitara.astrology.ui.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.SystemDarkBackground
import com.orbitara.astrology.ui.components.BrandStorySection
import com.orbitara.astrology.ui.components.ConnectingCosmicDust
import com.orbitara.astrology.ui.components.OrbitaraComparisonContent
import com.orbitara.astrology.ui.components.StarfieldBackground

/**
 * The onboarding step where the reader learns what this app is for.
 *
 * Placed immediately after the chart is built, which is the one moment the reader has just
 * been given something and is willing to read a paragraph about where it came from.
 *
 * ## Why the story leads and the comparison follows
 *
 * This screen previously rendered only [OrbitaraComparisonContent] — it opened by arguing that
 * Orbitara beats four named competitors on six technical dimensions, to a reader who had been
 * using the app for about ninety seconds and had no stake yet in who wins. A comparison table
 * is a closing argument being made before an opening one.
 *
 * [BrandStorySection] supplies the premise: the complaint about vague readings that the reader
 * has almost certainly had themselves, then the method, then the receipt. Only then does the
 * comparison have something to compare *about*.
 *
 * The story is passed as `leadingContent` rather than stacked in a `Column` above the
 * comparison, because the comparison owns the screen's only scroll container. Stacking would
 * pin the story in place and leave the table scrolling in whatever height remained.
 */
@Composable
fun OrbitaraStoryAndComparisonScreen(
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
    ) {
        if (OrbitaraTheme.colors.isDark) {
            StarfieldBackground()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = 16.dp)
        ) {
            OrbitaraComparisonContent(
                isEmbeddedInSheet = false,
                onContinue = onNext,
                // Not "Begin My Cosmic Journey". BRAND.md §4 bans "journey" outright — it is
                // the single most over-used word in the category — and a button label should
                // name what the tap does. This one goes to the chart.
                continueButtonText = "Show me my chart",
                leadingContent = { BrandStorySection() },
            )
        }
    }
}
