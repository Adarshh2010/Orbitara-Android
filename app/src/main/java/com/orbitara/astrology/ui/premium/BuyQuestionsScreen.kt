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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ChatBubbleOutline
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
import com.orbitara.astrology.data.QuestionPacks
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.rememberHapticFeedback

// Theme-adaptive colors — resolved at composition time so light and dark mode both look correct.
// Previously these were hardcoded dark-only constants, which broke Solar Parchment entirely.
private val StarColor = Color(0xFFFF9F0A)
private val BonusGreen = Color(0xFF34C759)
private val PopularBadgeBg = Color(0xFF7182FB)
private val CardBorderSelected = Color(0xFF5B6BFA)


/**
 * The question-buying page: one-time packs for people who want more than the free tier allows
 * but will not take a subscription.
 *
 * ## Why it argues for Pro
 *
 * [onSeePro] is not a courtesy link. Packs are deliberately worse value per question than Pro at
 * any realistic usage — the largest is 40 questions, while a month of Pro allows 15 a day — so
 * the honest thing and the commercially useful thing are the same thing here: state the
 * comparison and give the reader one tap to act on it. Hiding it would sell some packs to people
 * who would have been better served by the subscription, which is how refund rates go up.
 */
@Composable
fun BuyQuestionsScreen(onDismiss: () -> Unit, onSeePro: () -> Unit = {}) {
    val billing = SubscriptionManager.billingManager
    val haptic = rememberHapticFeedback()
    val isDark = OrbitaraTheme.colors.isDark

    // Theme-adaptive colors resolved at composition time
    val backgroundColor = if (isDark) Color(0xFF0D0D11) else Color(0xFFFAF7F0)
    val cardNormalBg = if (isDark) Color(0xFF1E1E24) else Color(0xFFFFFFFF)
    val cardSelectedBg = if (isDark) Color(0xFF181A28) else Color(0xFFF0EDFF)
    val cardBorderNormal = if (isDark) Color(0xFF282830) else Color(0xFFE0DDD6)
    val textPrimaryColor = if (isDark) Color.White else Color(0xFF1A1A2E)
    val textSecondaryColor = if (isDark) Color(0xFF9E9EA7) else Color(0xFF6B6B78)
    val textFootnoteColor = if (isDark) Color(0xFF787882) else Color(0xFF8A8A96)
    val backButtonBg = if (isDark) Color.Transparent else Color(0xFFF0ECE2)

    val questionPackages by billing?.questionPackages?.collectAsState(initial = emptyMap())
        ?: remember { mutableStateOf(emptyMap()) }
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }

    val purchaseResult = purchaseState.result
    val purchaseSurface = purchaseState.surface
    val processing = purchaseResult is PurchaseResult.InProgress

    val packs = QuestionPacks.packs

    // Default to the popular pack
    var selectedPackId by remember {
        mutableStateOf((packs.firstOrNull { it.isPopular } ?: packs.firstOrNull())?.productId.orEmpty())
    }

    var unlocked by remember { mutableStateOf<UnlockedProduct.Questions?>(null) }

    LaunchedEffect(Unit) {
        billing?.refreshOfferings()
        AnalyticsManager.logPaywallViewed(
            surface = AnalyticsManager.PaywallSurface.QuestionPack,
            trigger = "buy_questions",
            isEntitled = SubscriptionManager.isPremiumUser.value,
        )
    }

    LaunchedEffect(purchaseResult) {
        val result = purchaseResult
        if (result is PurchaseResult.Success &&
            purchaseSurface == AnalyticsManager.PaywallSurface.QuestionPack
        ) {
            billing?.consumePurchaseResult()
            AnalyticsManager.logUnlockConfirmed(
                surface = AnalyticsManager.PaywallSurface.QuestionPack,
                plan = selectedPackId,
            )
            unlocked = UnlockedProduct.Questions(
                granted = result.questionsGranted,
                balance = SubscriptionManager.questionsRemaining.intValue,
                deliveryPending = result.deliveryPending,
            )
        }
    }

    val openedAtMs = remember { System.currentTimeMillis() }
    val dismissWithTracking: () -> Unit = {
        AnalyticsManager.logPaywallDismissed(
            surface = AnalyticsManager.PaywallSurface.QuestionPack,
            trigger = "buy_questions",
            selectedPlan = selectedPackId,
            secondsOnScreen = (System.currentTimeMillis() - openedAtMs) / 1000L,
        )
        onDismiss()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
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
                        tint = textPrimaryColor,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Add Questions",
                    style = MaterialTheme.typography.titleLarge,
                    color = textPrimaryColor,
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
                    text = "Ask as much as you like",
                    style = MaterialTheme.typography.headlineMedium,
                    color = textPrimaryColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Subtitle. Names what a question is for, and says plainly that these are
                // one-time — the page exists for people who do not want a subscription, so
                // "no subscription" is the reason they are here, not a caveat.
                Text(
                    text = "One-time packs, no subscription. Each question is answered against " +
                        "your own chart — career, relationships, timing, whatever you bring.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = textSecondaryColor,
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )

                Spacer(modifier = Modifier.height(24.dp))

                // ── Question Packs List ──
                packs.forEach { pack ->
                    val isSelected = selectedPackId == pack.productId
                    val pkg = questionPackages[pack.productId]
                    val priceFormatted = pkg?.price?.formatted ?: com.orbitara.astrology.data.PricingFormatter.PRICE_PENDING
                    val shape = RoundedCornerShape(18.dp)

                    val isHighlighted = isSelected || pack.isPopular
                    val cardBg = if (isHighlighted) cardSelectedBg else cardNormalBg
                    val cardBorder = if (isHighlighted) {
                        BorderStroke(1.5.dp, CardBorderSelected)
                    } else {
                        BorderStroke(0.5.dp, cardBorderNormal)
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
                                    surface = AnalyticsManager.PaywallSurface.QuestionPack,
                                    plan = pack.productId,
                                    packageAvailable = pkg != null,
                                )
                                if (pkg != null) {
                                    billing?.purchaseQuestionPack(pack)
                                }
                            }
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Left Details: the question count is the headline.
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = StarColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "${pack.questions} questions",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = textPrimaryColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 19.sp
                                    )
                                }

                                // Per-question price, from the live package so regional pricing
                                // is respected. Absent until offerings resolve rather than
                                // filled with a plausible-looking dollar figure.
                                PricingFormatter.perUnitPriceLabel(pkg, pack.questions)?.let { each ->
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "$each each",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BonusGreen,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.5.sp
                                    )
                                }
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
                                            fontSize = 11.sp,
                                            letterSpacing = 0.5.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                }

                                if (processing && isSelected) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = textPrimaryColor,
                                        strokeWidth = 2.dp
                                    )
                                } else if (priceFormatted != com.orbitara.astrology.data.PricingFormatter.PRICE_PENDING) {
                                    // While the store price is still loading, show nothing rather than a dash.
                                    Text(
                                        text = priceFormatted,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = textPrimaryColor,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 17.5.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // ── The Pro comparison ──
                //
                // Placed after the ladder, not before it: someone who arrived here has already
                // declined the subscription once, and leading with it again reads as a refusal
                // to sell what they asked for. Shown only to non-subscribers, since a member
                // already has this and a pack buys them nothing.
                if (!SubscriptionManager.isPremiumUser.value) {
                    val proShape = RoundedCornerShape(18.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(proShape)
                            .background(cardSelectedBg)
                            .border(BorderStroke(1.dp, CardBorderSelected.copy(alpha = 0.55f)), proShape)
                            .semantics { role = Role.Button }
                            .iosPressable(
                                enabled = !processing,
                                pressedScale = 0.98f,
                                hapticType = HapticFeedbackType.Light,
                            ) {
                                AnalyticsManager.logPaywallCtaTapped(
                                    surface = AnalyticsManager.PaywallSurface.QuestionPack,
                                    plan = "cross_sell_pro",
                                    packageAvailable = true,
                                )
                                onSeePro()
                            }
                            .padding(horizontal = 18.dp, vertical = 16.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Or get ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions every day",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = textPrimaryColor,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.5.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Orbitara Pro refreshes your questions every day, so there's no balance to manage.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textSecondaryColor,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = CardBorderSelected,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Regional Pricing Disclaimer Footnote
                Text(
                    text = "One-time purchase, not a subscription. Questions never expire. " +
                        "Regional pricing is calculated securely in your local currency before " +
                        "completing any purchase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = textFootnoteColor,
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
