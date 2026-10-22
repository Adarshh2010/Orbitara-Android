package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QuestionAnswer
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.CosmicRadius
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.StardustGold
import com.orbitara.astrology.theme.SystemBlack
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.LiquidGlassCard
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

/**
 * The moment after a successful subscription purchase.
 *
 * ### What this replaces
 *
 * Nothing. On a completed purchase the paywall showed a small inline banner for 1.6 seconds
 * and then closed itself. From the buyer's side that is indistinguishable from a failure:
 * money left their account, a sheet slid away, and the app looked exactly as it had before.
 * The most common support message any subscription app gets is "did my payment go through",
 * and this screen is the answer to it.
 *
 * It also does real work beyond reassurance. It names what was unlocked, which is the first
 * time the buyer has seen the feature list *as things they now own* rather than as things
 * being sold to them — and it puts them one tap from using the most valuable one, which is
 * the difference between a subscription that gets used and one that gets refunded.
 *
 * ### It is evidence, not decoration
 *
 * [ProWelcomeScreen] is only shown when [com.orbitara.astrology.data.SubscriptionManager]
 * reports the entitlement genuinely active — never merely because a purchase callback fired.
 * That ordering matters: a celebration screen shown on the callback alone would congratulate
 * users whose entitlement never activated, which is precisely the failure this app has been
 * hitting (see the entitlement-identifier diagnostic in `BillingManager.handleCustomerInfo`).
 * A confirmation that can be wrong is worse than no confirmation, because it converts a
 * visible bug into a silent one.
 */
@Composable
fun ProWelcomeScreen(
    onContinue: () -> Unit,
    onOpenChart: () -> Unit = onContinue,
    modifier: Modifier = Modifier,
) {
    val haptic = rememberHapticFeedback()

    // Fires once, on arrival. This is the one place in the app where a heavier haptic is
    // warranted: it is the confirmation of a payment, not a UI transition.
    LaunchedEffect(Unit) {
        haptic.play(HapticFeedbackType.Success)
    }

    // Seal draws itself in rather than appearing, so the screen reads as a completion.
    val sealProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        sealProgress.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow))
    }

    val shimmer = rememberInfiniteTransition(label = "pro_welcome_shimmer")
    val haloAlpha by shimmer.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "halo",
    )

    // Back confirms rather than cancels. There is nothing to back out of — the purchase is
    // already complete — so treating back as "continue" avoids implying it could be undone.
    BackHandler { onContinue() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF16120A),
                        SystemBlack,
                        SystemBlack,
                    )
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(56.dp))

            // ── Seal ──
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(132.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 3.dp.toPx()
                    val radius = (size.minDimension - stroke) / 2f
                    // Halo
                    drawCircle(
                        color = StardustGold.copy(alpha = haloAlpha * 0.25f),
                        radius = radius,
                    )
                    // Track
                    drawCircle(
                        color = StardustGold.copy(alpha = 0.18f),
                        radius = radius,
                        style = Stroke(width = stroke),
                    )
                    // The arc that completes on arrival.
                    drawArc(
                        color = StardustGold,
                        startAngle = -90f,
                        sweepAngle = 360f * sealProgress.value,
                        useCenter = false,
                        style = Stroke(width = stroke),
                    )
                }
                Icon(
                    imageVector = com.orbitara.astrology.ui.components.OrbitaraIcons.Check,
                    contentDescription = null,
                    tint = StardustGold,
                    modifier = Modifier
                        .size(52.dp)
                        .graphicsLayer {
                            scaleX = sealProgress.value
                            scaleY = sealProgress.value
                        },
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Text(
                text = "PAYMENT CONFIRMED",
                style = OrbitaraEyebrow,
                color = StardustGold,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Welcome to\nOrbitara Pro",
                style = MaterialTheme.typography.displayMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                lineHeight = 40.sp,
                letterSpacing = (-1).sp,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Your chart is now read in full. Everything below is unlocked on this " +
                    "account, on every device you sign into.",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                lineHeight = 21.sp,
            )

            Spacer(modifier = Modifier.height(28.dp))

            // ── What they now own ──
            //
            // Phrased as possession, not as features for sale. This is the same list the
            // paywall showed, and saying it again in the past tense is what makes the purchase
            // feel like it landed.
            val unlocked = listOf(
                Triple(
                    com.orbitara.astrology.ui.components.OrbitaraIcons.Message,
                    "Up to ${com.orbitara.astrology.data.SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day",
                    "Love, work and timing, answered from your own chart",
                ),
                Triple(
                    com.orbitara.astrology.ui.components.OrbitaraIcons.Layers,
                    "Deep Reading",
                    "Longer, more careful answers when a question deserves it",
                ),
                Triple(
                    com.orbitara.astrology.ui.components.OrbitaraIcons.Compass,
                    "Your whole birth chart",
                    "Every planet and all twelve houses, read in full",
                ),
                Triple(
                    com.orbitara.astrology.ui.components.OrbitaraIcons.Hand,
                    "Palm, numbers and tarot in full",
                    "Every chapter, and the three-card spread",
                ),
            )

            unlocked.forEach { (icon, title, detail) ->
                UnlockedRow(icon = icon, title = title, detail = detail)
                Spacer(modifier = Modifier.height(10.dp))
            }

            Spacer(modifier = Modifier.height(120.dp))
        }

        // ── Sticky actions ──
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, SystemBlack.copy(alpha = 0.92f), SystemBlack)
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Leads to the chart rather than just closing. The strongest thing a new
            // subscriber can do in their first minute is see the thing they paid for.
            GoldenButton(
                text = "See my full chart",
                onClick = {
                    haptic.play(HapticFeedbackType.Medium)
                    onOpenChart()
                },
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Maybe later",
                style = MaterialTheme.typography.labelLarge,
                color = LabelSecondary,
                modifier = Modifier
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(CosmicRadius.Small.dp))
                    .iosPressable(hapticType = HapticFeedbackType.Selection) { onContinue() }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun UnlockedRow(icon: ImageVector, title: String, detail: String) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = CosmicRadius.Medium.dp,
        borderAlpha = 0.1f,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(AccentGold.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(modifier = Modifier.width(13.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = LabelPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}
