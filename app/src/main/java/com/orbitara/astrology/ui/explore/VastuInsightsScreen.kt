package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.ClaudeApiClient
import com.orbitara.astrology.data.PreGeneratedContent
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.CardBackground
import com.orbitara.astrology.theme.CardBackgroundElevated
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.SeparatorColor

/**
 * Vastu direction guidance for the reader's chart.
 *
 * Chrome, loading, retry and the follow-up rail all live in [ReportScaffold] — see that file
 * for the four defects this screen and its Gemstones twin shared, and why they were fixed in
 * one place rather than two.
 */
@Composable
fun VastuInsightsScreen(
    userProfile: UserProfile,
    onBack: () -> Unit,
    onAskQuestion: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var vastuData by remember { mutableStateOf<VastuData?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    /** Whether what is on screen is general per-sign copy rather than a generated reading. */
    var isFallback by remember { mutableStateOf(false) }

    /** Bumped by the retry affordance to re-run the fetch. */
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(userProfile, attempt) {
        isLoading = true
        val generated = ClaudeApiClient.getVastuInsights(userProfile)
        val parsed = generated?.let(::parseVastuData)
        if (parsed != null) {
            vastuData = parsed
            isFallback = false
        } else {
            // Fallback is real per-sign guidance, so it is worth showing — but it is not the
            // personalised reading the reader paid for, and the notice below says so rather
            // than letting them assume otherwise.
            vastuData = fallbackVastuData(userProfile)
            isFallback = true
        }
        isLoading = false
    }

    ReportScaffold(
        title = "Vastu Insights",
        subtitle = "Traditional, general guidance associated with your Sun sign.",
        isLoading = isLoading,
        onBack = onBack,
        modifier = modifier,
    ) {
        val data = vastuData ?: return@ReportScaffold

        Text(
            text = "GENERAL GUIDANCE · NOT A READING OF YOUR HOME OR BIRTH CHART",
            style = MaterialTheme.typography.labelSmall,
            color = AccentIvory,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(CardBackground)
                .border(1.dp, SeparatorColor.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "COSMIC ALIGNMENT",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentBlue,
                    letterSpacing = 1.5.sp
                )
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .size(100.dp)
                        .clip(CircleShape)
                        .background(CardBackgroundElevated)
                        .border(1.dp, AccentIvory.copy(alpha = 0.5f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = data.directionIcon,
                        style = MaterialTheme.typography.displayLarge,
                        color = AccentIvory,
                        fontSize = 48.sp
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
                Text(
                    text = data.idealDirection,
                    style = MaterialTheme.typography.titleMedium,
                    color = LabelPrimary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = data.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 22.sp
                )

                Spacer(modifier = Modifier.height(32.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AccentBlue.copy(alpha = 0.1f))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = "Recommended Decor",
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentIvory,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = data.decorTip,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }

        if (isFallback) {
            Spacer(modifier = Modifier.height(16.dp))
            ReportFallbackNotice(onRetry = { attempt += 1 })
        }

        Spacer(modifier = Modifier.height(28.dp))

        // The onward path. Every question names the reader's actual result, because a generic
        // "tell me about vastu" is not worth a tap — and this callback existed, was wired up
        // by ExploreScreen, and was never invoked before now.
        ReportAskRail(
            prompts = listOf(
                "Which room should I use for ${data.idealDirection.lowercase()}?",
                "What should I avoid placing in that direction?",
                "How do I apply this if I rent and cannot rearrange much?",
            ),
            onAsk = onAskQuestion,
        )
    }
}

internal data class VastuData(
    val directionIcon: String,
    val idealDirection: String,
    val description: String,
    val decorTip: String
)

private fun parseVastuData(response: String): VastuData? {
    val parts = response.split("|")
    return if (parts.size >= 3) {
        VastuData("*", parts[0].trim(), parts[1].trim(), parts[2].trim())
    } else {
        null
    }
}

private fun fallbackVastuData(userProfile: UserProfile): VastuData {
    return parseVastuData(PreGeneratedContent.vastuInsight(userProfile))
        ?: VastuData(
            directionIcon = "*",
            idealDirection = "Center Focus",
            description = "Keep the center of your home open and easy to move through.",
            decorTip = "Remove clutter from the middle area and keep it clean."
        )
}
