package com.orbitara.astrology.ui.premium

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

private val RoseVelvet = Color(0xFF2A1024)
private val RoseVelvetDeep = Color(0xFF150711)
// SYNASTRY_ANCHOR = "$75" is deliberately not redefined. A fabricated reference price against a
// consultation service this app does not offer. See NatalChartUnlockScreen.PriceAnchor.

@Composable
fun CompatibilityReportPaywall(onDismiss: () -> Unit) {
    val billingManager = SubscriptionManager.billingManager
    val reportPackage by billingManager?.compatibilityReportPackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val purchaseState by billingManager?.purchaseState?.collectAsState(initial = com.orbitara.astrology.data.BillingManager.PurchaseState())
        ?: remember { mutableStateOf(com.orbitara.astrology.data.BillingManager.PurchaseState()) }
    val purchaseResult = purchaseState.result

    val isPremium by SubscriptionManager.isPremiumUser
    val haptic = rememberHapticFeedback()
    val isProcessing = purchaseResult is PurchaseResult.InProgress

    val price = PricingFormatter.oneTimePrice(reportPackage)
    val unlockCta = PricingFormatter.ctaWithPrice("Unlock this report", reportPackage)

    LaunchedEffect(isPremium) {
        AnalyticsManager.logScreenView(
            if (isPremium) "Paywall_ExtraReport" else "Paywall_CompatibilityUpsell",
            "CompatibilityReportPaywall",
        )
    }

    LaunchedEffect(purchaseResult, SubscriptionManager.canOpenCompatibilityReport) {
        if (purchaseResult is PurchaseResult.Success &&
            SubscriptionManager.canOpenCompatibilityReport
        ) {
            delay(1400)
            billingManager?.consumePurchaseResult()
            onDismiss()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RoseVelvetDeep)
    ) {
        // Immersive Synastry Background
        SynastryBackdrop(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.1f))
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = Color.White.copy(alpha = 0.7f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                ConnectedOrbs()

                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    // "THE FULL SYNASTRY" — not synastry. See CompatibilityEngine.
                    text = if (isPremium) "ONE MORE READING" else "THE FULL READING",
                    style = MaterialTheme.typography.labelMedium,
                    color = EnergyLove,
                    letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Compatibility Report",
                    style = MaterialTheme.typography.displayMedium,
                    color = Color.White,
                    fontFamily = PlayfairDisplayFamily,
                    textAlign = TextAlign.Center,
                    lineHeight = 44.sp,
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    // "chart-against-chart" and "house by house" both described calculations this
                    // app does not perform. There is no house computation anywhere in the
                    // compatibility path and no partner chart to compare against — the matcher
                    // collects a name and a date of birth. See CompatibilityEngine.
                    //
                    // The score being "only the headline" is true and is the actual pitch: what is
                    // sold here is the written reading, not a deeper calculation.
                    text = if (isPremium) {
                        "You've used the two your plan includes. Here's the third — the same full written reading, for one more person."
                    } else {
                        "The score is only the headline. The full report is the written reading behind it — what each of the four scores means for the two of you, at length."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.7f),
                    textAlign = TextAlign.Center,
                    lineHeight = 24.sp,
                    modifier = Modifier.fillMaxWidth(0.9f),
                )

                Spacer(modifier = Modifier.height(32.dp))

                // The "Blurred/Locked Score" to invoke curiosity
                LockedScoreGlass()

                Spacer(modifier = Modifier.height(32.dp))

                SynastryPrice(isPremium = isPremium, price = price)

                Spacer(modifier = Modifier.height(40.dp))

                SynastryContents()

                Spacer(modifier = Modifier.height(24.dp))

                SynastryQuotaNote(isPremium = isPremium)

                Spacer(modifier = Modifier.height(40.dp))

                PurchaseResultBanner(
                    result = purchaseResult,
                    onDismiss = { billingManager?.consumePurchaseResult() },
                    modifier = Modifier.padding(bottom = 16.dp)
                )
            }

            // Bottom CTA
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp)
                    .windowInsetsPadding(WindowInsets.navigationBars),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    ShimmerLoveCta(
                        text = if (isPremium) unlockCta else "Unlock with Orbitara Pro",
                        isProcessing = isProcessing,
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            if (isPremium) {
                                billingManager?.purchaseCompatibilityReport()
                            } else {
                                onDismiss()
                                SubscriptionManager.showPaywall(
                                    PaywallContext.FeatureGate("Compatibility Report")
                                )
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Restore",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.5f),
                            modifier = Modifier.clickable(enabled = !isProcessing) {
                                haptic.play(HapticFeedbackType.Light)
                                billingManager?.restorePurchases()
                            }.padding(8.dp)
                        )

                        if (!isPremium && price != PricingFormatter.PRICE_PENDING) {
                            Text(
                                text = "Buy one-time for $price",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.6f),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clickable(enabled = !isProcessing) {
                                    haptic.play(HapticFeedbackType.Medium)
                                    billingManager?.purchaseCompatibilityReport()
                                }.padding(8.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectedOrbs() {
    val transition = rememberInfiniteTransition(label = "orbs")
    val pulse by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val drift by transition.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(3500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "drift"
    )

    Box(
        modifier = Modifier.size(160.dp),
        contentAlignment = Alignment.Center
    ) {
        // Deep background glow
        Box(
            modifier = Modifier
                .size(140.dp)
                .blur(32.dp)
                .clip(CircleShape)
                .background(EnergyLove.copy(alpha = 0.2f))
        )

        // Connection line
        Box(
            modifier = Modifier
                .width(60.dp)
                .height(2.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(AccentBlue.copy(alpha = 0.5f), EnergyLove.copy(alpha = 0.5f))
                    )
                )
        )

        // Person 1 (Blue)
        Box(
            modifier = Modifier
                .offset(x = (-30 + drift).dp)
                .size(64.dp)
                .scale(pulse)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(AccentBlue.copy(alpha = 0.6f), AccentBlue.copy(alpha = 0.1f))))
                .border(1.dp, AccentBlue.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.9f))
                    .blur(4.dp)
            )
        }

        // Person 2 (Love/Pink)
        Box(
            modifier = Modifier
                .offset(x = (30 - drift).dp)
                .size(64.dp)
                .scale(2f - pulse)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(EnergyLove.copy(alpha = 0.6f), EnergyLove.copy(alpha = 0.1f))))
                .border(1.dp, EnergyLove.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.9f))
                    .blur(4.dp)
            )
        }
    }
}


@Composable
private fun LockedScoreGlass() {
    Box(
        modifier = Modifier
            .fillMaxWidth(0.7f)
            .height(90.dp)
            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(CosmicRadius.Large.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.5f),
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Detailed Match Score Hidden",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.7f),
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun SynastryPrice(isPremium: Boolean, price: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, EnergyLove.copy(alpha = 0.15f), RoundedCornerShape(CosmicRadius.Large.dp))
            .padding(vertical = 24.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The struck-through "$75 · varies by astrologer" that used to sit here is gone, for the
        // same reasons as the $120 on NatalChartUnlockScreen — see the KDoc on its PriceAnchor.
        // Orbitara sells no synastry consultation, so there was no reference price to strike
        // through; the number was invented and the caption admitted it could not be defended.
        Text(
            // Not "two charts". CompatibilityEngine compares two sun signs and the matcher never
            // collects a partner's birth time, so there is no second chart to read against. This
            // line was written when the anchor above it was removed and repeated the same false
            // claim the rest of the compatibility surface was making.
            text = "The full written reading for your two signs",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.6f),
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(20.dp))
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(1.dp)
                .background(EnergyLove.copy(alpha = 0.4f)),
        )
        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = if (isPremium) "One more report" else "Included with Orbitara Pro",
            style = MaterialTheme.typography.bodyMedium,
            color = EnergyLove,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isPremium) price else "${SubscriptionManager.PREMIUM_COMPATIBILITY_REPORTS} reports",
            style = MaterialTheme.typography.displayMedium,
            color = Color.White,
            fontFamily = PlayfairDisplayFamily,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isPremium) {
                "One payment · Unlocks this report"
            } else if (price == PricingFormatter.PRICE_PENDING) {
                "Extra reports available after that"
            } else {
                "Then $price each, only if you want more"
            },
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.7f),
        )
    }
}

@Composable
private fun SynastryContents() {
    val rows = listOf(
        "Planet against planet" to "Your Venus read against their Mars, your Moon against their Saturn — the aspects that decide whether a bond is easy or hard-won.",
        "Where the friction actually is" to "The squares and oppositions named plainly, with what each one tends to look like in an ordinary week together.",
        "What holds it together" to "The trines and conjunctions your charts share, and the part of the bond you can rely on when the rest is noisy.",
        "A card worth sharing" to "The finished report saves as an image you can share — made to be shown to the person it's about."
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        rows.forEachIndexed { index, (title, detail) ->
            if (index > 0) Spacer(modifier = Modifier.height(24.dp))
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(EnergyLove.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = EnergyLove,
                        modifier = Modifier.size(14.dp),
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = detail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.6f),
                        lineHeight = 22.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun SynastryQuotaNote(isPremium: Boolean) {
    Text(
        text = if (isPremium) {
            "Your plan includes ${SubscriptionManager.PREMIUM_COMPATIBILITY_REPORTS} reports. Extra ones are a one-time payment each and stay unlocked — you can reopen them whenever you like."
        } else {
            "Orbitara Pro includes ${SubscriptionManager.PREMIUM_COMPATIBILITY_REPORTS} full reports. Checking a score is always free — no limit on how many people you run."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = Color.White.copy(alpha = 0.8f),
        textAlign = TextAlign.Center,
        lineHeight = 22.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
            .background(Color.White.copy(alpha = 0.05f))
            .padding(16.dp),
    )
}

@Composable
private fun ShimmerLoveCta(
    text: String,
    isProcessing: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "cta_scale"
    )

    val sweep = rememberInfiniteTransition(label = "cta_sweep")
    val sweepX by sweep.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_x"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .scale(scale)
            .clip(RoundedCornerShape(29.dp))
            .background(
                Brush.horizontalGradient(
                    if (isProcessing) {
                        listOf(EnergyLove.copy(alpha = 0.5f), EnergyLove.copy(alpha = 0.5f))
                    } else {
                        listOf(EnergyLove, Color(0xFFFF5280), EnergyLove)
                    }
                )
            )
            .drawBehind {
                if (!isProcessing) {
                    val bandWidth = size.width * 0.4f
                    val start = size.width * sweepX
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.4f),
                                Color.Transparent
                            ),
                            startX = start,
                            endX = start + bandWidth
                        )
                    )
                }
            }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isProcessing,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (isProcessing) {
            CircularProgressIndicator(
                color = Color.White,
                strokeWidth = 2.dp,
                modifier = Modifier.size(24.dp)
            )
        } else {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
private fun SynastryBackdrop(modifier: Modifier = Modifier) {
    val drift = rememberInfiniteTransition(label = "aurora")
    val phase by drift.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(35_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Box(
        modifier = modifier.drawBehind {
            val rad = Math.toRadians(phase.toDouble())
            
            val cx = size.width * (0.5f + 0.3f * cos(rad).toFloat())
            val cy = size.height * (0.2f + 0.15f * sin(rad).toFloat())
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(EnergyLove.copy(alpha = 0.2f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = size.width * 0.9f
                ),
                radius = size.width * 0.9f,
                center = Offset(cx, cy)
            )

            val cx2 = size.width * (0.5f - 0.25f * cos(rad).toFloat())
            val cy2 = size.height * (0.7f - 0.2f * sin(rad).toFloat())
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AccentPurple.copy(alpha = 0.2f), Color.Transparent),
                    center = Offset(cx2, cy2),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(cx2, cy2)
            )
        }
    )
}
