package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.PaywallTokens
import com.orbitara.astrology.ui.premium.design.PaywallTextAction
import com.orbitara.astrology.ui.premium.design.PremiumCTA
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlin.math.cos
import kotlin.math.sin

/**
 * What was just unlocked, and the words for it.
 *
 * One type per purchasable thing, rather than a generic "purchase successful", because the
 * sentence that makes a purchase feel real is specific: somebody who paid once for a chart
 * must not be told they joined a subscription, and somebody who subscribed must not be told
 * their chart is "yours for life". The screens this replaces got this right for Pro only —
 * the chart and report purchases dismissed themselves after a 1.4-second delay with an inline
 * green banner, which from the buyer's side is indistinguishable from nothing happening.
 */
sealed interface UnlockedProduct {

    val palette: PaywallPalette

    /** Small all-caps line above the headline. */
    val eyebrow: String

    /** The one sentence. Present tense, second person, no exclamation mark. */
    val headline: String

    /** What is now true, in one line. */
    val detail: String

    /** The action that takes them into the thing they bought. */
    val primaryAction: String

    data object NatalChart : UnlockedProduct {
        override val palette = PaywallPalette.Chart
        override val eyebrow = "Unlocked for life"
        override val headline = "Your chart is\nyours to keep"
        override val detail =
            "Every placement, the North Indian kundli, and the print-ready PDF — " +
                "on every device you sign in to."
        override val primaryAction = "Open my chart"
    }

    data object Pro : UnlockedProduct {
        override val palette = PaywallPalette.Pro
        override val eyebrow = "Welcome to Orbitara Pro"
        override val headline = "The whole sky\nis open"
        override val detail =
            "Daily readings against your own chart, Orbitara Wellness therapies, and every " +
                "premium reading — with no ads."
        override val primaryAction = "Start exploring"
    }

    data object CompatibilityReport : UnlockedProduct {
        override val palette = PaywallPalette.Relationship
        override val eyebrow = "Report unlocked"
        override val headline = "Your reading\nis ready"
        // "chart-against-chart" claimed a comparison of two birth charts. See
        // CompatibilityEngine: it compares two sun signs, and the partner's birth time is never
        // collected. This is the screen shown immediately after payment, which makes it the worst
        // possible place to overstate what was bought.
        override val detail =
            "The full written reading, yours to reopen whenever you like."
        override val primaryAction = "Read it now"
    }

    /**
     * A credit top-up.
     *
     * The only variant that carries data, because the number is the point — and it is the
     * number the *server* granted, read back after reconciliation, not the amount printed on
     * the card. Those can differ when a bonus is configured differently in the dashboard, and
     * the honest one to celebrate is the one that landed in the wallet.
     */
    data class Credits(
        val granted: Int,
        val balance: Int,
        /**
         * True when the receipt is verified but the credits have not arrived yet.
         *
         * Without this the offline path rendered "You're topped up — your balance is up to date
         * at N credits", where N was the balance *before* the purchase. A confident, specific,
         * wrong number on the one screen a buyer reaches immediately after being charged.
         */
        val deliveryPending: Boolean = false,
    ) : UnlockedProduct {
        override val palette = PaywallPalette.Credits
        override val eyebrow = if (deliveryPending) "Payment confirmed" else "Questions added"
        override val headline: String = when {
            granted > 0 -> "+$granted questions"
            deliveryPending -> "Payment received"
            else -> "You're topped up"
        }
        override val detail: String = when {
            granted > 0 ->
                "Your balance is now $balance. Enough for about " +
                    "$balance more questions."
            // No balance quoted here on purpose: the number we hold is the pre-purchase one,
            // and printing it would be the false confirmation this branch exists to avoid.
            deliveryPending ->
                "Your questions will be added as soon as you're back online. Nothing more to do."
            else -> "Your balance is up to date at $balance questions."
        }
        override val primaryAction = "Ask something"
    }
}

/**
 * The moment after money changes hands.
 *
 * ### Why this exists at all
 *
 * Three of this app's four purchase paths ended by *closing a sheet*. The chart unlock waited
 * 1.6 seconds and dismissed; the report paywall waited 1.4 and dismissed; a credit purchase
 * showed a banner that timed itself out after four. From the buyer's point of view all three
 * are the same event: money left their account and the app looks exactly as it did before.
 * "Did my payment go through" is the most common support message a subscription app receives,
 * and it is generated by this gap rather than by any real failure.
 *
 * ### It is evidence, not decoration
 *
 * Callers must only show this once the entitlement is *live* — [com.orbitara.astrology.data
 * .SubscriptionManager] reporting access, not a purchase callback having fired. A celebration
 * shown on the callback alone congratulates users whose entitlement never activated, which is
 * precisely the failure mode `BillingManager.handleCustomerInfo` carries diagnostics for. A
 * confirmation that can be wrong is worse than none, because it converts a visible bug into a
 * silent one.
 *
 * ### The timeline
 *
 * One [Animatable] running 0→1 over ~1.15s drives everything: scrim, ring expansion, seal
 * stroke, then the copy. Sequencing from a single value rather than from chained `delay()`
 * calls means the whole thing collapses to a still frame under reduced motion by snapping that
 * one value, and it cannot desynchronise. Total time to a tappable CTA is under 1.4 seconds —
 * long enough to register as an event, short enough that nobody waits through it twice.
 */
@Composable
fun PremiumUnlockSuccess(
    product: UnlockedProduct,
    onPrimaryAction: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = product.palette
    val haptic = rememberHapticFeedback()
    val motion = LocalMotionPreferences.current

    val timeline = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }

    LaunchedEffect(product) {
        // The one place in the app a heavier haptic is warranted: this confirms a payment, not
        // a UI transition.
        haptic.play(HapticFeedbackType.Success)
        if (motion.reduceMotion) {
            timeline.snapTo(1f)
        } else {
            timeline.animateTo(1f, tween(1150, easing = FastOutSlowInEasing))
        }
    }

    // The seal's own spring, separate from the linear timeline. A check mark that eases in
    // reads as a fade; one that overshoots very slightly reads as a stamp.
    val sealScale = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(product) {
        if (motion.reduceMotion) {
            sealScale.snapTo(1f)
        } else {
            // Starts once the ring has begun to open, so the seal lands *inside* something.
            kotlinx.coroutines.delay(260)
            sealScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
            )
        }
    }

    val t = timeline.value

    // Back confirms rather than cancels: the purchase has already completed, and treating back
    // as "undo" would imply it could be.
    BackHandler { onDismiss() }

    Box(
        modifier = modifier
            .fillMaxSize()
            // Opaque by the end. It is drawn over the paywall, which stays mounted underneath
            // until the host tears it down, and a semi-transparent celebration with a price
            // list showing through it is not a celebration.
            .background(PaywallTokens.Ground.copy(alpha = (t * 1.6f).coerceAtMost(1f))),
    ) {
        if (t > 0.1f) {
            com.orbitara.astrology.ui.premium.design.CosmicAura(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = (t * 2f).coerceAtMost(1f) },
                particleColor = palette.glow,
                particleCount = 50
            )
        }
        
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            UnlockSeal(
                palette = palette,
                timeline = t,
                sealScale = sealScale.value,
                burst = motion.allowAmbientMotion,
            )

            Spacer(modifier = Modifier.height(30.dp))

            // Copy enters in the last third, after the seal has landed.
            val copyAlpha = ((t - 0.55f) / 0.45f).coerceIn(0f, 1f)

            Column(
                modifier = Modifier.graphicsLayer { alpha = copyAlpha },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = product.eyebrow.uppercase(),
                    style = OrbitaraEyebrow,
                    color = palette.accent,
                    textAlign = TextAlign.Center,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = product.headline,
                    style = MaterialTheme.typography.displayMedium.copy(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = PaywallTokens.TextPrimary,
                    textAlign = TextAlign.Center,
                    lineHeight = 36.sp,
                    modifier = Modifier
                        .semantics {
                            heading()
                            // Announced without the user having to find it. This screen appears
                            // on its own after a purchase, so a screen-reader user would
                            // otherwise hear nothing at all until they swiped.
                            liveRegion = LiveRegionMode.Assertive
                        },
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = product.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = PaywallTokens.TextSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 21.sp,
                    modifier = Modifier.fillMaxWidth(0.9f),
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 28.dp, vertical = 18.dp)
                // Enabled only once the copy is readable, so the button cannot be tapped
                // through before the user has seen what they bought.
                .graphicsLayer { alpha = ((t - 0.7f) / 0.3f).coerceIn(0f, 1f) },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PremiumCTA(
                label = product.primaryAction,
                palette = palette,
                enabled = t > 0.85f,
                onClick = onPrimaryAction,
            )
            Spacer(modifier = Modifier.height(2.dp))
            PaywallTextAction(label = "Not now", onClick = onDismiss)
        }
    }
}

/**
 * The expanding ring and the seal inside it.
 *
 * The ring grows outward and fades as it goes, so the eye is carried from the centre to the
 * headline below rather than held on a spinning object. [burst] adds a dozen short radial
 * streaks — not particles with physics, just line segments on one Canvas whose length and
 * alpha are functions of the same timeline value. Twelve `drawLine` calls per frame for under
 * a second, which is the cheapest way to make an event feel like one.
 */
@Composable
private fun UnlockSeal(
    palette: PaywallPalette,
    timeline: Float,
    sealScale: Float,
    burst: Boolean,
) {
    Box(
        modifier = Modifier.size(148.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centre = Offset(size.width / 2f, size.height / 2f)
            val maxRadius = size.minDimension / 2f

            // Expanding halo.
            val haloProgress = (timeline / 0.75f).coerceIn(0f, 1f)
            val haloRadius = maxRadius * (0.45f + 0.55f * haloProgress)
            val haloAlpha = (1f - haloProgress) * 0.55f
            if (haloAlpha > 0.01f) {
                drawCircle(
                    color = palette.accent.copy(alpha = haloAlpha),
                    radius = haloRadius,
                    center = centre,
                    style = Stroke(width = 1.6.dp.toPx()),
                )
            }

            // A soft glow that stays, so the seal has weight once the halo has gone.
            drawCircle(
                brush = Brush.radialGradient(
                    0f to palette.accent.copy(alpha = 0.22f * timeline),
                    0.6f to palette.accent.copy(alpha = 0.06f * timeline),
                    1f to Color.Transparent,
                    center = centre,
                    radius = maxRadius,
                ),
                radius = maxRadius,
                center = centre,
            )

            if (burst) {
                val burstProgress = ((timeline - 0.1f) / 0.6f).coerceIn(0f, 1f)
                val burstAlpha = (1f - burstProgress) * 0.7f
                if (burstAlpha > 0.01f) {
                    val inner = maxRadius * (0.5f + 0.35f * burstProgress)
                    val outer = inner + maxRadius * 0.14f * (1f - burstProgress)
                    // Twelve streaks at an offset so they do not align with the seal's own
                    // geometry — aligned rays read as a sunburst clip-art.
                    for (i in 0 until 12) {
                        val angle = Math.toRadians((i * 30.0) + 11.0)
                        drawLine(
                            color = palette.accent.copy(alpha = burstAlpha),
                            start = Offset(
                                centre.x + inner * cos(angle).toFloat(),
                                centre.y + inner * sin(angle).toFloat(),
                            ),
                            end = Offset(
                                centre.x + outer * cos(angle).toFloat(),
                                centre.y + outer * sin(angle).toFloat(),
                            ),
                            strokeWidth = 1.2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }
            }

            // The seal ring, drawn as an arc that completes. A completed circle is the shape
            // of "done"; that is why it closes rather than pulses.
            val ringRadius = maxRadius * 0.44f
            val stroke = Stroke(width = 2.4.dp.toPx())
            drawCircle(
                color = palette.accent.copy(alpha = 0.16f),
                radius = ringRadius,
                center = centre,
                style = stroke,
            )
            drawArc(
                color = palette.accent,
                startAngle = -90f,
                sweepAngle = 360f * (timeline / 0.8f).coerceIn(0f, 1f),
                useCenter = false,
                topLeft = Offset(centre.x - ringRadius, centre.y - ringRadius),
                size = Size(ringRadius * 2, ringRadius * 2),
                style = stroke,
            )
        }

        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier
                .size(38.dp)
                .graphicsLayer {
                    scaleX = sealScale
                    scaleY = sealScale
                },
        )
    }
}
