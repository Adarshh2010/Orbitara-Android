package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.LiquidGlassCard
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import kotlinx.coroutines.delay

data class InsightItem(
    val iconRes: Int?,
    val label: String,
    val title: String,
    val description: String,
    val isLocked: Boolean,
)

@Composable
fun TeaserReadingScreen(
    onNext: () -> Unit,
    birthDay: Int = 0,
    birthMonth: Int = 0,
    userName: String = "",
    modifier: Modifier = Modifier,
) {
    var showTitle by remember { mutableStateOf(false) }
    var showFree by remember { mutableStateOf(false) }
    var showLocked by remember { mutableStateOf(false) }
    // Present immediately. This was the end of a ~1.4s chain on the screen directly before the
    // paywall — the point of highest intent in the whole funnel, and the worst place to make
    // someone wait for permission to continue.
    var showButton by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(200)
        showTitle = true
        delay(300)
        showFree = true
        delay(500)
        showLocked = true
        delay(400)
        showButton = true
    }

    val realZodiac = if (birthMonth in 1..12 && birthDay in 1..31) {
        com.orbitara.astrology.data.getZodiacByMonth(birthMonth, birthDay)
    } else null

    val sunSignName = realZodiac?.name ?: "Sun Sign"
    val element = realZodiac?.element ?: "Fire"
    val traitDescription = realZodiac?.personality ?: "Bold, ambitious, intuitive depth and strong focus"
    val previewDisclosure = stringResource(R.string.reading_preview_disclosure)

    val freeInsights = listOf(
        InsightItem(
            R.drawable.planet_sun,
            "Sun Sign: $sunSignName",
            "Core Personality Snapshot",
            traitDescription,
            false,
        ),
        InsightItem(
            R.drawable.planet_moon,
            "Elemental Alignment",
            "$element Element Theme",
            previewDisclosure,
            false,
        ),
        InsightItem(
            R.drawable.planet_jupiter,
            "Personal Focus",
            "What You'll Unlock",
            "Career, relationship, and timing guidance appears after your full chart is ready.",
            false,
        ),
    )

    val lockedInsights = listOf(
        InsightItem(null, "01", "Career Destiny Path", "Your cosmic career blueprint", true),
        InsightItem(null, "02", "Love & Relationship Blueprint", "Soul connections decoded", true),
        InsightItem(null, "03", "Hidden Talents & Strengths", "Powers you haven't unlocked", true),
        InsightItem(null, "04", "Past Life Connections", "Karmic bonds from other lifetimes", true),
        InsightItem(null, "05", "Monthly Cosmic Forecast", "Personalized monthly guidance", true),
        InsightItem(null, "06", "Rituals & Meditations", "Tailored spiritual practices", true),
    )

    Box(modifier = modifier.fillMaxSize()) {
        StarfieldBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            Spacer(modifier = Modifier.height(72.dp))

            // Header
            AnimatedVisibility(
                visible = showTitle,
                enter = fadeIn(tween(600)) + slideInVertically(
                    initialOffsetY = { -it / 4 },
                    animationSpec = tween(600, easing = FastOutSlowInEasing),
                ),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = stringResource(R.string.reading_preview_title),
                        style = MaterialTheme.typography.displaySmall,
                        color = LabelPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Preview only — full reading appears after chart calculation",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                // Free insights section
                AnimatedVisibility(
                    visible = showFree,
                    enter = fadeIn(tween(400)),
                ) {
                    Column {
                        Text(
                            text = "INCLUDED",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessGreen,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )

                        freeInsights.forEachIndexed { index, insight ->
                            LiquidGlassCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                cornerRadius = 12.dp,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SystemDarkElevated),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (insight.iconRes != null) {
                                            Image(
                                                painter = painterResource(id = insight.iconRes),
                                                contentDescription = null,
                                                modifier = Modifier.size(36.dp)
                                            )
                                        } else {
                                            Text(
                                                text = insight.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = LabelPrimary,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = insight.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = LabelPrimary,
                                            fontWeight = FontWeight.Medium,
                                        )
                                        Text(
                                            text = insight.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LabelSecondary,
                                        )
                                    }
                                    Text(
                                        text = "Done",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SuccessGreen,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 10.sp,
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Locked insights section
                AnimatedVisibility(
                    visible = showLocked,
                    enter = fadeIn(tween(600)),
                ) {
                    Column {
                        Text(
                            text = "PREMIUM",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelSecondary,
                            modifier = Modifier.padding(bottom = 8.dp),
                        )

                        LiquidGlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            cornerRadius = 16.dp,
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                lockedInsights.forEachIndexed { index, insight ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .iosPressable(hapticType = HapticFeedbackType.Selection) {
                                                val category = when(insight.title) {
                                                    "Love & Relationship Blueprint" -> "Compatibility"
                                                    "Past Life Connections" -> "Past Life"
                                                    "Hidden Talents & Strengths" -> "Soul Urge"
                                                    else -> "Future"
                                                }
                                                val query = when(insight.title) {
                                                    "Love & Relationship Blueprint" -> "Can you analyze my love and relationship blueprint?"
                                                    "Past Life Connections" -> "Tell me about my past life connections."
                                                    "Hidden Talents & Strengths" -> "What is my soul urge and hidden talents?"
                                                    "Career Destiny Path" -> "What is my career destiny path?"
                                                    else -> ""
                                                }
                                                SubscriptionManager.autoCategory.value = category
                                                SubscriptionManager.autoSubmitQuestion.value = query
                                                onNext()
                                            }
                                            .padding(vertical = 10.dp),
                                    ) {
                                        Text(
                                            text = insight.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = LabelQuaternary,
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = insight.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = LabelSecondary,
                                                fontWeight = FontWeight.Medium,
                                            )
                                            Text(
                                                text = insight.description,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = LabelTertiary,
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Locked",
                                            tint = LabelTertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    if (index < lockedInsights.lastIndex) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(0.5.dp)
                                                .background(SeparatorColor.copy(alpha = 0.3f)),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // CTA
            AnimatedVisibility(
                visible = showButton,
                enter = fadeIn(tween(400)) + slideInVertically(
                    initialOffsetY = { it / 2 },
                    animationSpec = tween(400),
                ),
            ) {
                Column {
                    GoldenButton(
                        text = "Unlock Deep Transits & Reports",
                        onClick = onNext,
                    )
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}
