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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material3.Icon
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
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.CardBackground
import com.orbitara.astrology.theme.CardBackgroundElevated
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.SeparatorColor

/**
 * Gemstone guidance for the reader's chart.
 *
 * Shares [ReportScaffold] with [VastuInsightsScreen]; see that file for what the two screens
 * had wrong and why the chrome is shared rather than duplicated.
 */
@Composable
fun GemstoneRecommendationsScreen(
    userProfile: UserProfile,
    onBack: () -> Unit,
    onAskQuestion: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var gemData by remember { mutableStateOf<GemstoneData?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var isFallback by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(userProfile, attempt) {
        isLoading = true
        val result = ClaudeApiClient.getGemstoneRecommendations(userProfile)
        val parsed = parseGemstoneData(result.content)
        if (parsed != null) {
            gemData = parsed
            isFallback = result.source == ClaudeApiClient.GuidanceSource.OFFLINE_FALLBACK
        } else {
            gemData = fallbackGemstoneData(userProfile)
            isFallback = true
        }
        isLoading = false
    }

    ReportScaffold(
        title = "Cosmic Gemstones",
        subtitle = "Traditional gemstone associations for your Sun sign.",
        isLoading = isLoading,
        onBack = onBack,
        modifier = modifier,
    ) {
        val data = gemData ?: return@ReportScaffold

        Text(
            text = "GENERAL GUIDANCE · CULTURAL, NOT MEDICAL",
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
                    text = "PRIMARY STONE",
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
                    Icon(
                        imageVector = Icons.Rounded.Diamond,
                        contentDescription = null,
                        tint = AccentIvory,
                        modifier = Modifier.size(44.dp)
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
                Text(
                    text = data.primaryStone,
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
                            text = "How to use it",
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentIvory,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = data.usageTip,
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

        ReportAskRail(
            prompts = listOf(
                "Why is ${data.primaryStone} traditionally linked to my Sun sign?",
                "Which finger or metal should I wear it in?",
                "What is a less expensive traditional alternative?",
            ),
            onAsk = onAskQuestion,
        )
    }
}

internal data class GemstoneData(
    val primaryStone: String,
    val description: String,
    val usageTip: String
)

private fun parseGemstoneData(response: String): GemstoneData? {
    val parts = response.split("|")
    return if (parts.size >= 3) {
        GemstoneData(parts[0].trim(), parts[1].trim(), parts[2].trim())
    } else {
        null
    }
}

private fun fallbackGemstoneData(userProfile: UserProfile): GemstoneData {
    return parseGemstoneData(
        com.orbitara.astrology.data.PreGeneratedContent.gemstoneRecommendation(userProfile)
    )
        ?: GemstoneData(
            primaryStone = "Amethyst",
            description = "A general support stone for calm, reflection, and spiritual focus.",
            usageTip = "Keep it near your rest or meditation space."
        )
}
