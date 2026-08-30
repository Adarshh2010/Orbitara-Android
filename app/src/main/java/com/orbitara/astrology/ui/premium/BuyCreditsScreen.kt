package com.orbitara.astrology.ui.premium

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.CreditCatalog
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

private val BackgroundColor = Color(0xFF0D0D11)
private val CardNormalBg = Color(0xFF1E1E24)
private val CardSelectedBg = Color(0xFF181A28)
private val CardBorderNormal = Color(0xFF282830)
private val CardBorderSelected = Color(0xFF5B6BFA)
private val StarColor = Color(0xFFFF9F0A)
private val BonusGreen = Color(0xFF34C759)
private val PopularBadgeBg = Color(0xFF7182FB)
private val TextSecondaryColor = Color(0xFF9E9EA7)
private val TextFootnoteColor = Color(0xFF787882)

@Composable
fun BuyCreditsScreen(onDismiss: () -> Unit) {
    val billing = SubscriptionManager.billingManager
    val haptic = rememberHapticFeedback()

    val creditPackages by billing?.creditPackages?.collectAsState(initial = emptyMap())
        ?: remember { mutableStateOf(emptyMap()) }
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }

    val purchaseResult = purchaseState.result
    val purchaseSurface = purchaseState.surface
    val processing = purchaseResult is PurchaseResult.InProgress

    val packs = CreditCatalog.packs

    // Default to the popular pack (500 Credits)
    var selectedPackId by remember {
        mutableStateOf((packs.firstOrNull { it.isPopular } ?: packs.firstOrNull())?.productId.orEmpty())
    }

    var unlocked by remember { mutableStateOf<UnlockedProduct.Credits?>(null) }

    LaunchedEffect(Unit) {
        billing?.refreshOfferings()
        AnalyticsManager.logPaywallViewed(
            surface = AnalyticsManager.PaywallSurface.CreditPack,
            trigger = "buy_credits",
            isEntitled = SubscriptionManager.isPremiumUser.value,
        )
    }

    LaunchedEffect(purchaseResult) {
        val result = purchaseResult
        if (result is PurchaseResult.Success &&
            purchaseSurface == AnalyticsManager.PaywallSurface.CreditPack
        ) {
            billing?.consumePurchaseResult()
            AnalyticsManager.logUnlockConfirmed(
                surface = AnalyticsManager.PaywallSurface.CreditPack,
                plan = selectedPackId,
            )
            unlocked = UnlockedProduct.Credits(
                granted = result.creditsGranted,
                balance = SubscriptionManager.walletTokens.intValue,
                deliveryPending = result.deliveryPending,
            )
        }
    }

    val openedAtMs = remember { System.currentTimeMillis() }
    val dismissWithTracking: () -> Unit = {
        AnalyticsManager.logPaywallDismissed(
            surface = AnalyticsManager.PaywallSurface.CreditPack,
            trigger = "buy_credits",
            selectedPlan = selectedPackId,
            secondsOnScreen = (System.currentTimeMillis() - openedAtMs) / 1000L,
        )
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BackgroundColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ── Top Navigation Bar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .iosPressable(hapticType = HapticFeedbackType.Light) {
                            dismissWithTracking()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Buy Credits",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }

            // ── Scrollable Content ──
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
            ) {
                Spacer(modifier = Modifier.height(12.dp))

                // Headline
                Text(
                    text = "Unlock Instant Guidance",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Subtitle
                Text(
                    text = "Use credits to ask specific questions about your daily chart, relationships, and career.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondaryColor,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                // ── Credit Packs List ──
                packs.forEach { pack ->
                    val isSelected = selectedPackId == pack.productId
                    val pkg = creditPackages[pack.productId]
                    val priceFormatted = pkg?.product?.price?.formatted ?: com.orbitara.astrology.data.PricingFormatter.PRICE_PENDING
                    val shape = RoundedCornerShape(18.dp)

                    val isHighlighted = isSelected || pack.isPopular
                    val cardBg = if (isHighlighted) CardSelectedBg else CardNormalBg
                    val cardBorder = if (isHighlighted) {
                        BorderStroke(1.5.dp, CardBorderSelected)
                    } else {
                        BorderStroke(0.5.dp, CardBorderNormal)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 7.dp)
                            .clip(shape)
                            .background(cardBg)
                            .border(cardBorder, shape)
                            .semantics { role = Role.Button }
                            .iosPressable(
                                enabled = !processing,
                                pressedScale = 0.98f,
                                hapticType = HapticFeedbackType.Medium
                            ) {
                                selectedPackId = pack.productId
                                AnalyticsManager.logPaywallCtaTapped(
                                    surface = AnalyticsManager.PaywallSurface.CreditPack,
                                    plan = pack.productId,
                                    packageAvailable = pkg != null,
                                )
                                if (pkg != null) {
                                    billing?.purchaseCredits(pack)
                                }
                            }
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left Details
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalanceWallet,
                                        contentDescription = null,
                                        tint = StarColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${pack.amount} Credits",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp
                                    )
                                }

                                if (pack.bonus > 0) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "+ ${pack.bonus} Bonus Credits",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BonusGreen,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "≈ ${pack.approxQuestions} questions",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextFootnoteColor,
                                    fontSize = 13.sp
                                )
                            }

                            // Right Price & Badge
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(start = 12.dp)
                            ) {
                                if (pack.isPopular) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .background(PopularBadgeBg)
                                            .padding(horizontal = 7.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "POPULAR",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF0F1020),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 10.sp,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                }

                                if (processing && isSelected) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text(
                                        text = priceFormatted,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.5.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(36.dp))

                // Regional Pricing Disclaimer Footnote
                Text(
                    text = "Regional pricing is calculated securely in your local currency before completing any purchase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextFootnoteColor,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp)
                )

                Spacer(modifier = Modifier.height(32.dp))
            }
        }

        // Purchase Success Celebratory Dialog
        unlocked?.let { product ->
            PremiumUnlockSuccess(
                product = product,
                onPrimaryAction = onDismiss,
                onDismiss = onDismiss,
            )
        }
    }
}
