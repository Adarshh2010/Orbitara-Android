package com.orbitara.astrology.ui.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.CardBackground
import com.orbitara.astrology.theme.CosmicRadius
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.theme.SystemDarkBackground
import com.orbitara.astrology.theme.SystemDarkElevated
import com.orbitara.astrology.ui.components.ShimmerTextBlock
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * Shared chrome for the single-report premium screens (Vastu, Gemstones).
 *
 * ## Why this exists
 *
 * `VastuInsightsScreen` and `GemstoneRecommendationsScreen` were near-identical copies of
 * each other — same header, same badge, same card, same parse-or-fallback shape — and both
 * shared the same four defects. Fixing them twice would have guaranteed they drift, so the
 * chrome moved here and the screens keep only what actually differs.
 *
 * ## What was wrong with both
 *
 * 1. **No loading state.** Each seeded local fallback content, then fired an AI request in a
 *    `LaunchedEffect` and swapped the result in silently. The reader watched the text they
 *    were part-way through reading change under them, with no indication anything had been
 *    fetched. [isLoading] now shows a skeleton instead, so the arrival is an event rather
 *    than a mutation.
 * 2. **No scroll container.** A fixed `Column` holding AI-generated prose of unbounded
 *    length. On a small screen the decor tip simply fell off the bottom with no way to reach
 *    it. Now a `verticalScroll`.
 * 3. **No onward action.** Both screens accepted an `onAskQuestion` callback, `ExploreScreen`
 *    dutifully wired it up to switch to the Ask tab — and neither screen body ever invoked
 *    it. So a *paid* feature had exactly one interaction: the close button. Read four lines,
 *    close, and that is the whole of what the money bought. [ReportAskRail] gives it
 *    somewhere to go.
 * 4. **A tier name that exists nowhere else.** Both badged themselves "SUPER+". The bar and
 *    every other badge in the app say "PRO", and the paywall says "Orbitara Pro". Three names
 *    for one tier is how a reader concludes they bought the wrong thing.
 *
 * The close button is kept, but system back also works now — see the `BackHandler` in
 * `ExploreScreen`, which owns these as overlays rather than as navigation destinations.
 */
@Composable
fun ReportScaffold(
    title: String,
    subtitle: String,
    isLoading: Boolean,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = LabelSecondary,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))

                // "PRO", matching the tab bar, the Explore report rows and the paywall.
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CosmicRadius.Small.dp))
                        .background(AccentGold.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(
                        text = "PRO",
                        style = MaterialTheme.typography.labelSmall,
                        color = AccentGold,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = LabelPrimary,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = 24.dp),
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Crossfade rather than a hard swap, so the reader sees the report arrive instead
            // of catching the text mid-change.
            AnimatedVisibility(visible = isLoading, enter = fadeIn(), exit = fadeOut()) {
                ReportSkeleton()
            }
            AnimatedVisibility(visible = !isLoading, enter = fadeIn(), exit = fadeOut()) {
                Column(content = content)
            }

            Spacer(modifier = Modifier.height(110.dp))
        }
    }
}

/** Placeholder in the shape of the report, while the reading is being prepared. */
@Composable
private fun ReportSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(CardBackground)
            .border(1.dp, SeparatorColor.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Reading your chart",
            style = MaterialTheme.typography.labelMedium,
            color = AccentBlue,
            letterSpacing = 1.5.sp,
        )
        Spacer(modifier = Modifier.height(24.dp))
        com.orbitara.astrology.ui.components.ShimmerCircle(diameter = 100.dp)
        Spacer(modifier = Modifier.height(28.dp))
        ShimmerTextBlock(lines = 4, lineHeight = 14.dp)
        Spacer(modifier = Modifier.height(24.dp))
        ShimmerTextBlock(lines = 2, lineHeight = 12.dp, lastLineFraction = 0.5f)
    }
}

/**
 * The onward path out of a report — the thing these screens were missing entirely.
 *
 * Each row hands a fully-formed question to the Ask tab, so the reader moves from "here is a
 * fact about my chart" to a conversation about it. That is the whole reason a report screen
 * should exist inside a chat-shaped app: the report is the prompt.
 *
 * Questions are passed in rather than generated here because they have to name the reader's
 * actual result — "Which room should I use for my Northeast alignment" is worth tapping,
 * "Tell me about vastu" is not.
 */
@Composable
fun ReportAskRail(
    prompts: List<String>,
    onAsk: (String) -> Unit,
    modifier: Modifier = Modifier,
    header: String = "Ask about this",
) {
    if (prompts.isEmpty()) return
    val haptic = rememberHapticFeedback()

    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 32.dp)) {
        Text(
            text = header.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = LabelSecondary,
            letterSpacing = 1.sp,
        )
        Spacer(modifier = Modifier.height(10.dp))

        prompts.forEach { prompt ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                    .background(SystemDarkElevated)
                    .clickable(
                        role = Role.Button,
                        onClickLabel = "Ask: $prompt",
                    ) {
                        haptic.play(HapticFeedbackType.Medium)
                        onAsk(prompt)
                    }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = prompt,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelPrimary,
                    lineHeight = 20.sp,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = LabelTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/**
 * Shown when a reading could not be generated and only general guidance is available.
 *
 * Says so, and offers a retry. The screens previously substituted static per-sign copy for a
 * failed AI call with no indication of the difference — so a reader on a train got generic
 * text presented as their personalised paid report, which is the same category of problem as
 * the fabricated natal chart this codebase already removed.
 */
@Composable
fun ReportFallbackNotice(
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
            .background(SystemDarkElevated)
            .clickable(role = Role.Button, onClickLabel = "Try again") {
                haptic.play(HapticFeedbackType.Medium)
                onRetry()
            }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            tint = AccentBlue,
            modifier = Modifier.size(18.dp),
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Showing general guidance",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Your personalised reading could not be prepared. Tap to try again.",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                lineHeight = 15.sp,
            )
        }
    }
}
