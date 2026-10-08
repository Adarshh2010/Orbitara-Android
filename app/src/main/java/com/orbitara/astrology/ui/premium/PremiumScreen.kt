package com.orbitara.astrology.ui.premium

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AnalyticsManager
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.PricingFormatter
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.RemoteAppConfig
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.data.getPlanetSymbol
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.data.hasUnknownBirthTime
import com.orbitara.astrology.theme.CinzelFamily
import com.orbitara.astrology.theme.OrbitaraDisplaySansFamily
import com.orbitara.astrology.theme.OrbitaraSansFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.revenuecat.purchases.models.StoreProduct

private enum class ObservatoryPlan(
    val productId: String,
    val title: String,
    val period: String,
    val billingLine: String,
) {
    Annual(SubscriptionManager.PRO_ANNUAL_PRODUCT_ID, "Yearly", "year", "Billed once a year"),
    Monthly(SubscriptionManager.PRO_MONTHLY_PRODUCT_ID, "Monthly", "month", "Billed every month"),
    Weekly(SubscriptionManager.PRO_WEEKLY_PRODUCT_ID, "Weekly", "week", "Billed every week"),
}

private data class ReaderIdentity(val name: String?, val sign: String?)
private data class Benefit(val kind: BenefitKind, val title: String, val detail: String)
private enum class BenefitKind { Ask, Calendar, Houses, Reading, Daily }
private data class LockedPlacement(val symbol: String, val planet: String, val house: Int, val topic: String)

private val ObservatoryEyebrow = TextStyle(fontFamily = CinzelFamily, fontSize = 11.sp, letterSpacing = 2.6.sp, fontWeight = FontWeight.Medium)
private val ObservatoryHeadline = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.Medium)
private val ObservatoryBody = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 15.sp, lineHeight = 22.sp)
private val ObservatoryLabel = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.4.sp)
private val ObservatoryPrice = TextStyle(fontFamily = OrbitaraDisplaySansFamily, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")
private val ObservatoryButton = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 16.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)

/** Orbitara Pro's quiet, editorial subscription screen. Store prices remain the source of truth. */
@Composable
fun PremiumScreen(
    onDismiss: () -> Unit,
    paywallContext: PaywallContext? = null,
    modifier: Modifier = Modifier,
) {
    val billing = SubscriptionManager.billingManager
    val context = androidx.compose.ui.platform.LocalContext.current
    val colors = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val haptic = rememberHapticFeedback()

    val annual by billing?.yearlyProductDetails?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val monthly by billing?.premiumProductDetails?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val weekly by billing?.weeklyProductDetails?.collectAsState(initial = null) ?: remember { mutableStateOf(null) }
    val loaded by billing?.offeringsLoaded?.collectAsState(initial = false) ?: remember { mutableStateOf(false) }
    val purchaseState by billing?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState()) ?: remember { mutableStateOf(BillingManager.PurchaseState()) }

    var selectedPlan by rememberSaveable { mutableStateOf(ObservatoryPlan.Annual) }
    var showTerms by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf<String?>(null) }
    var completed by remember { mutableStateOf(false) }

    val products = remember(annual, monthly, weekly) { mapOf(ObservatoryPlan.Annual to annual, ObservatoryPlan.Monthly to monthly, ObservatoryPlan.Weekly to weekly) }
    val selectedProduct = products[selectedPlan]
    val purchaseResult = purchaseState.result
    val isProcessing = purchaseResult is PurchaseResult.InProgress
    val isEntitled = SubscriptionManager.isPremiumUser.value

    LaunchedEffect(Unit) {
        billing?.consumePurchaseResult()
        billing?.refreshOfferings()
        AnalyticsManager.logPaywallViewed(AnalyticsManager.PaywallSurface.Subscription, "pro_paywall_v4_observatory", isEntitled)
    }
    LaunchedEffect(loaded, annual, monthly, weekly) {
        if (products[selectedPlan] == null) products.entries.firstOrNull { it.value != null }?.key?.let { selectedPlan = it }
        if (products.values.any { it != null }) error = null
    }
    LaunchedEffect(purchaseResult, purchaseState.surface) {
        val isSubscription = purchaseState.surface == AnalyticsManager.PaywallSurface.Subscription
        when {
            isSubscription && purchaseResult is PurchaseResult.Error -> error = purchaseResult.message
            isSubscription && purchaseResult is PurchaseResult.Success && purchaseResult.deliveryPending -> note = purchaseResult.message
        }
    }
    LaunchedEffect(purchaseResult, isEntitled) {
        if (purchaseResult is PurchaseResult.Success && isEntitled && purchaseState.surface == AnalyticsManager.PaywallSurface.Subscription) {
            completed = true
            AnalyticsManager.logUnlockConfirmed(AnalyticsManager.PaywallSurface.Subscription, selectedPlan.productId)
            SubscriptionManager.showCelebration("Orbitara Pro ${selectedPlan.title}")
            billing?.consumePurchaseResult()
            onDismiss()
        }
    }

    val reader = remember(context) { readerIdentity(context) }
    val activeContext = paywallContext ?: SubscriptionManager.paywallContext.value
    val remoteCopy = remember { RemoteAppConfig.current.paywallFor("pro") }
    val headline = remoteCopy?.headline?.takeIf { it.isNotBlank() } ?: observatoryHeadline(activeContext, reader)
    val subtitle = remoteCopy?.subtitle?.takeIf { it.isNotBlank() } ?: observatorySubtitle(activeContext)
    val benefits = remoteCopy?.benefits?.let(::remoteBenefits) ?: defaultBenefits()
    val placements = remember(context) { lockedPlacementsFor(context) }
    val trial = trialSummary(selectedProduct)
    val priceLabel = PricingFormatter.priceLabel(selectedProduct, "/${selectedPlan.period}")
    val savings = remember(annual, monthly, weekly) { yearlySaving(annual, monthly, weekly) }
    val annualMonthly = PricingFormatter.annualPerMonthLabel(annual)
    val background = OrbitaraTheme.colors.canvas
    val panel = if (colors.isDark) Color(0xFF161513) else Color(0xFFFCF8F0)
    val accent = PaywallPalette.Pro.accent
    val openedAt = remember { System.currentTimeMillis() }
    val dismiss: () -> Unit = {
        if (!completed) AnalyticsManager.logPaywallDismissed(AnalyticsManager.PaywallSurface.Subscription, "pro_paywall_v4_observatory", selectedPlan.productId, (System.currentTimeMillis() - openedAt) / 1_000L)
        onDismiss()
    }
    BackHandler(enabled = !isProcessing, onBack = dismiss)

    Box(modifier = modifier.fillMaxSize().background(background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(start = 22.dp, end = 14.dp, top = 12.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("ORBITARA", style = ObservatoryEyebrow, color = accent)
                    Text("PRIVATE OBSERVATORY", style = ObservatoryLabel.copy(fontSize = 10.sp, letterSpacing = 2.1.sp), color = colors.inkMuted)
                }
                CloseGlyph(modifier = Modifier.size(42.dp).clip(CircleShape).semantics { contentDescription = "Close"; role = Role.Button }.pressable(enabled = !isProcessing, haptic = HapticFeedbackType.Light) { dismiss() }.padding(12.dp), color = colors.inkSecondary)
            }
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ChartSignal(reader.sign, !motion.reduceMotion, accent, colors.ink, Modifier.size(190.dp).semantics { contentDescription = "Your private chart signal" })
                    Spacer(Modifier.height(6.dp))
                    Text(headline, style = ObservatoryHeadline, color = colors.ink, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
                    Spacer(Modifier.height(10.dp))
                    Text(subtitle, style = ObservatoryBody, color = colors.inkSecondary, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(0.92f))
                    Spacer(Modifier.height(24.dp))
                    ChartPreview(reader.name, reader.sign, placements, panel, accent, colors.ink, colors.inkSecondary)
                    Spacer(Modifier.height(20.dp))
                    BenefitLedger(benefits, panel, accent, colors.ink, colors.inkSecondary)
                    Spacer(Modifier.height(22.dp))
                    Text("CHOOSE YOUR RHYTHM", style = ObservatoryEyebrow, color = colors.inkMuted, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ObservatoryPlan.entries.forEach { plan ->
                            PlanRow(plan, products[plan], selectedPlan == plan, if (plan == ObservatoryPlan.Annual) savings else null, if (plan == ObservatoryPlan.Annual) annualMonthly else null, panel, accent, colors.ink, colors.inkSecondary, !isProcessing) {
                                selectedPlan = plan
                                error = null
                                note = null
                                AnalyticsManager.logPaywallPlanSelected(plan.productId, "pro_paywall_v4_observatory")
                                haptic.play(HapticFeedbackType.Selection)
                            }
                        }
                    }
                    if (loaded && products.values.all { it == null }) Text("Prices are unavailable. Tap to try again.", style = ObservatoryLabel, color = accent, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp).pressable(haptic = HapticFeedbackType.Light) { billing?.refreshOfferings() })
                    if (trial != null) {
                        Spacer(Modifier.height(16.dp))
                        TrialReceipt(trial, priceLabel, panel, accent, colors.ink, colors.inkSecondary)
                    }
                    Spacer(Modifier.height(22.dp))
                }
            }
            PurchaseDock(selectedPlan, selectedProduct, trial, isProcessing, error ?: note, error != null, background, accent, PaywallPalette.Pro.onAccent, colors.ink, colors.inkSecondary,
                onPurchase = {
                    AnalyticsManager.logPaywallCtaTapped(AnalyticsManager.PaywallSurface.Subscription, selectedPlan.productId, selectedProduct != null)
                    if (selectedProduct == null) error = if (loaded) "The store did not return this plan." else "Still getting the store price."
                    else { error = null; note = null; billing?.purchaseSubscription(selectedProduct) }
                },
                onTerms = { showTerms = true },
            )
        }
        if (showTerms) TermsAndPrivacySheet(palette = PaywallPalette.Pro, onDismiss = { showTerms = false })
    }
}

private fun defaultBenefits() = listOf(
    Benefit(BenefitKind.Ask, "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day", "Answered against your own chart"),
    Benefit(BenefitKind.Calendar, "Exact dates, not vague advice", "See when a transit starts, peaks and ends"),
    Benefit(BenefitKind.Houses, "All 12 houses of your chart", "The parts of life the preview leaves out"),
    Benefit(BenefitKind.Reading, "Deep Readings when it matters", "Long-form answers for love, work and money"),
    Benefit(BenefitKind.Daily, "Every daily reading, in full", "Nothing cut off at the good part"),
)

@Composable
private fun ChartSignal(sign: String?, animate: Boolean, accent: Color, ink: Color, modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "chart_signal")
    val phase by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(18_000), RepeatMode.Restart), label = "chart_signal_rotation")
    Canvas(modifier = modifier) {
        val centre = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.38f
        drawCircle(ink.copy(alpha = 0.08f), radius * 1.23f, centre, style = Stroke(1.dp.toPx()))
        drawCircle(accent.copy(alpha = 0.50f), radius, centre, style = Stroke(1.2.dp.toPx()))
        drawCircle(ink.copy(alpha = 0.12f), radius * 0.63f, centre, style = Stroke(1.dp.toPx()))
        rotate(if (animate) phase else 0f, centre) {
            repeat(12) { i ->
                val angle = Math.toRadians((i * 30.0) - 90.0)
                val inner = radius * if (i % 3 == 0) 0.82f else 0.90f
                val outer = radius * 1.06f
                drawLine(accent.copy(alpha = if (i % 3 == 0) 0.84f else 0.32f), Offset(centre.x + kotlin.math.cos(angle).toFloat() * inner, centre.y + kotlin.math.sin(angle).toFloat() * inner), Offset(centre.x + kotlin.math.cos(angle).toFloat() * outer, centre.y + kotlin.math.sin(angle).toFloat() * outer), if (i % 3 == 0) 1.8.dp.toPx() else 1.dp.toPx())
            }
            drawCircle(accent.copy(alpha = 0.88f), 4.dp.toPx(), Offset(centre.x + radius * 0.44f, centre.y - radius * 0.16f))
            drawCircle(ink.copy(alpha = 0.72f), 3.dp.toPx(), Offset(centre.x - radius * 0.33f, centre.y + radius * 0.24f))
        }
        drawLine(accent.copy(alpha = 0.28f), Offset(centre.x - radius * 1.10f, centre.y), Offset(centre.x + radius * 1.10f, centre.y), 1.dp.toPx())
        drawLine(accent.copy(alpha = 0.28f), Offset(centre.x, centre.y - radius * 1.10f), Offset(centre.x, centre.y + radius * 1.10f), 1.dp.toPx())
        drawCircle(accent, 2.5.dp.toPx(), centre)
        if (!sign.isNullOrBlank()) drawArc(accent.copy(alpha = 0.92f), -50f, 100f, false, Offset(centre.x - radius * 0.18f, centre.y - radius * 0.18f), Size(radius * 0.36f, radius * 0.36f), style = Stroke(1.4.dp.toPx()))
    }
}

@Composable
private fun ChartPreview(name: String?, sign: String?, placements: List<LockedPlacement>, panel: Color, accent: Color, ink: Color, secondary: Color) {
    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(panel).border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(22.dp)).padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("YOUR CHART / PRIVATE READING", style = ObservatoryEyebrow.copy(fontSize = 10.sp, letterSpacing = 1.7.sp), color = accent)
                Spacer(Modifier.height(5.dp))
                Text(when { name != null && sign != null -> "$name · $sign"; name != null -> name; sign != null -> sign; else -> "Your birth chart" }, style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 22.sp, lineHeight = 26.sp), color = ink)
            }
            LockGlyph(accent, Modifier.size(22.dp))
        }
        Spacer(Modifier.height(16.dp))
        if (placements.isEmpty()) {
            Text("Unlock the full chart: every planet, every house, and the personal context behind each reading.", style = ObservatoryBody.copy(fontSize = 13.sp, lineHeight = 19.sp), color = secondary)
        } else {
            Text("A few doors waiting inside", style = ObservatoryLabel, color = secondary)
            placements.forEach { placement ->
                Row(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(placement.symbol, style = TextStyle(fontSize = 20.sp), color = accent, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${placement.planet} in your ${houseOrdinal(placement.house)} house", style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(placement.topic.replaceFirstChar { it.uppercase() }, style = ObservatoryLabel, color = secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    LockGlyph(accent, Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
private fun BenefitLedger(benefits: List<Benefit>, panel: Color, accent: Color, ink: Color, secondary: Color) {
    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(panel).padding(horizontal = 18.dp, vertical = 16.dp)) {
        Text("WHAT OPENS", style = ObservatoryEyebrow.copy(fontSize = 10.sp, letterSpacing = 1.7.sp), color = accent)
        benefits.forEach { benefit ->
            Row(modifier = Modifier.fillMaxWidth().padding(top = 16.dp), verticalAlignment = Alignment.Top) {
                BenefitGlyph(benefit.kind, accent, Modifier.size(22.dp).padding(top = 1.dp))
                Spacer(Modifier.size(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(benefit.title, style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold), color = ink)
                    Text(benefit.detail, style = ObservatoryLabel, color = secondary, modifier = Modifier.padding(top = 2.dp))
                }
            }
        }
    }
}

@Composable
private fun PlanRow(plan: ObservatoryPlan, product: StoreProduct?, selected: Boolean, savings: Int?, annualMonthly: String?, panel: Color, accent: Color, ink: Color, secondary: Color, enabled: Boolean, onClick: () -> Unit) {
    val borderColor = if (selected) accent else secondary.copy(alpha = 0.20f)
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (selected) accent.copy(alpha = if (OrbitaraTheme.colors.isDark) 0.10f else 0.07f) else panel).border(if (selected) 1.4.dp else 1.dp, borderColor, RoundedCornerShape(18.dp)).pressable(enabled = enabled, haptic = HapticFeedbackType.Selection, onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        PlanRadio(selected, accent, secondary)
        Spacer(Modifier.size(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(plan.title, style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = ink)
                if (savings != null) { Spacer(Modifier.size(7.dp)); Text("SAVE $savings%", style = ObservatoryLabel.copy(fontSize = 9.sp, letterSpacing = 0.9.sp, fontWeight = FontWeight.Bold), color = accent) }
            }
            Text(if (plan == ObservatoryPlan.Annual && annualMonthly != null) "$annualMonthly / month · ${plan.billingLine.lowercase()}" else plan.billingLine, style = ObservatoryLabel, color = secondary, modifier = Modifier.padding(top = 3.dp))
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(product?.price?.formatted ?: PricingFormatter.PRICE_PENDING, style = ObservatoryPrice, color = ink)
            Text("/${plan.period}", style = ObservatoryLabel, color = secondary)
        }
    }
}

@Composable
private fun TrialReceipt(trial: String, price: String?, panel: Color, accent: Color, ink: Color, secondary: Color) {
    Row(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(accent.copy(alpha = if (OrbitaraTheme.colors.isDark) 0.09f else 0.07f)).padding(horizontal = 15.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
        ReceiptGlyph(accent, Modifier.size(20.dp))
        Spacer(Modifier.size(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("A clear beginning", style = TextStyle(fontFamily = OrbitaraSansFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold), color = ink)
            Text("$trial, then ${price ?: "the selected plan price"}. Cancel anytime.", style = ObservatoryLabel, color = secondary, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun PurchaseDock(selectedPlan: ObservatoryPlan, selectedProduct: StoreProduct?, trial: String?, isProcessing: Boolean, message: String?, isError: Boolean, background: Color, accent: Color, buttonInk: Color, ink: Color, secondary: Color, onPurchase: () -> Unit, onTerms: () -> Unit) {
    val price = PricingFormatter.priceLabel(selectedProduct, "/${selectedPlan.period}")
    Column(modifier = Modifier.fillMaxWidth().background(background).windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 20.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AnimatedVisibility(message != null, enter = fadeIn(), exit = fadeOut()) { Text(message.orEmpty(), style = ObservatoryLabel, color = if (isError) Color(0xFFD26055) else secondary, textAlign = TextAlign.Center, modifier = Modifier.padding(bottom = 7.dp)) }
        Box(modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(18.dp)).background(accent).semantics { role = Role.Button }.pressable(enabled = !isProcessing, haptic = HapticFeedbackType.Medium, scaleTo = 0.985f, onClick = onPurchase), contentAlignment = Alignment.Center) {
            if (isProcessing) CircularProgressIndicator(modifier = Modifier.size(21.dp), color = buttonInk, strokeWidth = 2.dp) else Text(if (trial != null) "Start my private observatory" else "Open Orbitara Pro", style = ObservatoryButton, color = buttonInk)
        }
        Text(when { price == null -> "${selectedPlan.title} price comes from Google Play."; trial != null -> "$trial, then $price. Renews automatically."; else -> "$price. Renews automatically." }, style = ObservatoryLabel, color = secondary, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 5.dp)) {
            FooterAction("Terms", !isProcessing, onTerms, secondary)
            FooterDot(secondary)
            FooterAction("Privacy", !isProcessing, onTerms, secondary)
        }
    }
}

@Composable
private fun FooterAction(text: String, enabled: Boolean, onClick: () -> Unit, color: Color) { Text(text, style = ObservatoryLabel.copy(fontSize = 11.sp), color = color, modifier = Modifier.pressable(enabled = enabled, haptic = HapticFeedbackType.Light, onClick = onClick).padding(horizontal = 5.dp, vertical = 3.dp)) }
@Composable
private fun FooterDot(color: Color) { Text("·", style = ObservatoryLabel, color = color.copy(alpha = 0.55f), modifier = Modifier.padding(horizontal = 2.dp)) }

@Composable
private fun PlanRadio(selected: Boolean, accent: Color, idle: Color) {
    Box(modifier = Modifier.size(20.dp).border(1.3.dp, if (selected) accent else idle.copy(alpha = 0.6f), CircleShape), contentAlignment = Alignment.Center) { if (selected) Box(Modifier.size(10.dp).background(accent, CircleShape)) }
}

@Composable
private fun CloseGlyph(modifier: Modifier, color: Color) {
    Canvas(modifier = modifier) {
        drawLine(color, Offset(4.dp.toPx(), 4.dp.toPx()), Offset(size.width - 4.dp.toPx(), size.height - 4.dp.toPx()), 1.6.dp.toPx(), StrokeCap.Round)
        drawLine(color, Offset(size.width - 4.dp.toPx(), 4.dp.toPx()), Offset(4.dp.toPx(), size.height - 4.dp.toPx()), 1.6.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun BenefitGlyph(kind: BenefitKind, color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) {
        val u = size.minDimension / 24f
        when (kind) {
            BenefitKind.Ask -> { drawRoundRect(color, Offset(3f * u, 4f * u), Size(18f * u, 15f * u), CornerRadius(3f * u), style = Stroke(1.6f * u)); drawLine(color, Offset(8f * u, 9f * u), Offset(16f * u, 9f * u), 1.4f * u, StrokeCap.Round); drawLine(color, Offset(8f * u, 13f * u), Offset(13f * u, 13f * u), 1.4f * u, StrokeCap.Round) }
            BenefitKind.Calendar -> { drawRoundRect(color, Offset(3f * u, 5f * u), Size(18f * u, 16f * u), CornerRadius(2f * u), style = Stroke(1.6f * u)); drawLine(color, Offset(3f * u, 9f * u), Offset(21f * u, 9f * u), 1.5f * u); drawLine(color, Offset(8f * u, 3f * u), Offset(8f * u, 7f * u), 1.6f * u, StrokeCap.Round); drawLine(color, Offset(16f * u, 3f * u), Offset(16f * u, 7f * u), 1.6f * u, StrokeCap.Round); drawCircle(color, 1.1f * u, Offset(8f * u, 14f * u)); drawCircle(color, 1.1f * u, Offset(13f * u, 14f * u)) }
            BenefitKind.Houses -> { drawCircle(color, 9f * u, Offset(12f * u, 12f * u), style = Stroke(1.5f * u)); repeat(4) { i -> rotate(i * 45f, Offset(12f * u, 12f * u)) { drawLine(color, Offset(12f * u, 3f * u), Offset(12f * u, 7f * u), 1.3f * u) } }; drawLine(color, Offset(12f * u, 12f * u), Offset(17f * u, 9f * u), 1.5f * u, StrokeCap.Round) }
            BenefitKind.Reading -> { val left = Path().apply { moveTo(3f * u, 5f * u); cubicTo(7f * u, 4f * u, 10f * u, 5f * u, 12f * u, 7f * u); lineTo(12f * u, 20f * u); cubicTo(9f * u, 18f * u, 6f * u, 18f * u, 3f * u, 19f * u); close() }; val right = Path().apply { moveTo(21f * u, 5f * u); cubicTo(17f * u, 4f * u, 14f * u, 5f * u, 12f * u, 7f * u); lineTo(12f * u, 20f * u); cubicTo(15f * u, 18f * u, 18f * u, 18f * u, 21f * u, 19f * u); close() }; drawPath(left, color, style = Stroke(1.4f * u, join = StrokeJoin.Round)); drawPath(right, color, style = Stroke(1.4f * u, join = StrokeJoin.Round)) }
            BenefitKind.Daily -> { drawCircle(color, 8.5f * u, Offset(12f * u, 12f * u), style = Stroke(1.5f * u)); drawLine(color, Offset(12f * u, 7f * u), Offset(12f * u, 12f * u), 1.5f * u, StrokeCap.Round); drawLine(color, Offset(12f * u, 12f * u), Offset(16f * u, 14f * u), 1.5f * u, StrokeCap.Round) }
        }
    }
}

@Composable
private fun ReceiptGlyph(color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) { val u = size.minDimension / 24f; drawRoundRect(color, Offset(4f * u, 3f * u), Size(16f * u, 18f * u), CornerRadius(2f * u), style = Stroke(1.5f * u)); drawLine(color, Offset(8f * u, 9f * u), Offset(16f * u, 9f * u), 1.3f * u, StrokeCap.Round); drawLine(color, Offset(8f * u, 13f * u), Offset(14f * u, 13f * u), 1.3f * u, StrokeCap.Round) }
}

@Composable
private fun LockGlyph(color: Color, modifier: Modifier) {
    Canvas(modifier = modifier) { val u = size.minDimension / 24f; drawRoundRect(color, Offset(5f * u, 10f * u), Size(14f * u, 10f * u), CornerRadius(2.3f * u), style = Stroke(1.7f * u)); val shackle = Path().apply { moveTo(8f * u, 10f * u); lineTo(8f * u, 7.5f * u); cubicTo(8f * u, 3.5f * u, 16f * u, 3.5f * u, 16f * u, 7.5f * u); lineTo(16f * u, 10f * u) }; drawPath(shackle, color, style = Stroke(1.7f * u, cap = StrokeCap.Round, join = StrokeJoin.Round)); drawCircle(color, 1.2f * u, Offset(12f * u, 15f * u)) }
}

private fun remoteBenefits(lines: List<String>): List<Benefit>? {
    val clean = lines.map { it.trim() }.filter { it.isNotEmpty() }.take(5)
    if (clean.isEmpty()) return null
    val kinds = BenefitKind.entries
    return clean.mapIndexed { index, line ->
        val split = line.split(" — ", ": ", limit = 2)
        Benefit(kinds[index % kinds.size], split.first(), split.getOrNull(1).orEmpty().ifBlank { "Included with Orbitara Pro" })
    }
}

private fun readerIdentity(context: android.content.Context): ReaderIdentity {
    val profile = runCatching { UserManager.loadProfile(context) }.getOrNull()
    val draft = if (profile == null) runCatching { UserManager.loadOnboardingDraft(context) }.getOrNull() else null
    val rawName = profile?.name ?: draft?.name
    val name = rawName?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() && it.length <= 24 }
    val day = profile?.birthDay ?: draft?.birthDay ?: 0
    val month = profile?.birthMonth ?: draft?.birthMonth ?: 0
    val sign = profile?.zodiacSign?.name ?: if (month in 1..12 && day in 1..31) getZodiacByMonth(month, day).name else null
    return ReaderIdentity(name, sign)
}

private fun observatoryHeadline(context: PaywallContext, reader: ReaderIdentity): String = when (context) {
    PaywallContext.AskLimit -> if (reader.name != null) "Keep asking, ${reader.name}." else "Keep asking."
    is PaywallContext.FeatureGate -> "There is more to read here."
    is PaywallContext.Relationship -> "Ask about the two of you."
    is PaywallContext.Tarot -> "See the whole spread."
    is PaywallContext.DestinyBlueprint -> "Your chart is ready for the deeper read."
    is PaywallContext.StreakRisk -> "Stay in tune with yourself."
    else -> if (reader.name != null) "${reader.name}, there is more in your chart." else "There is more in your chart."
}

private fun observatorySubtitle(context: PaywallContext): String = when (context) {
    PaywallContext.AskLimit -> "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} personal questions a day, with the context your chart already holds."
    is PaywallContext.Relationship -> "Private questions whenever they come to you, read from both sides of the story."
    is PaywallContext.Tarot -> "Past, present and future, each card read in its place."
    is PaywallContext.FeatureGate -> "Pro opens the context around the moment you just reached for."
    else -> "Every reading gets the full context of your birth chart, not just the first answer."
}

private fun lockedPlacementsFor(context: android.content.Context): List<LockedPlacement> = runCatching {
    val profile = UserManager.loadProfile(context) ?: return emptyList()
    if (profile.hasUnknownBirthTime()) return emptyList()
    val chart = com.orbitara.astrology.data.ChartCacheManager.getChart(context, profile) ?: com.orbitara.astrology.data.NatalChartCache.get(profile) ?: return emptyList()
    val topics = mapOf(5 to "romance, joy and creativity", 6 to "health and daily work", 7 to "partners and commitment", 8 to "intimacy and shared money", 9 to "beliefs, study and travel", 10 to "career and reputation", 11 to "friends and future hopes", 12 to "the private, hidden self")
    val priority = listOf("venus", "moon", "mars", "sun", "jupiter", "saturn", "mercury")
    chart.planets.filter { it.house in 5..12 && it.name.lowercase() in priority }.sortedBy { priority.indexOf(it.name.lowercase()) }.distinctBy { it.house }.take(3).map { LockedPlacement(getPlanetSymbol(it.name), it.name, it.house, topics[it.house].orEmpty()) }
}.getOrDefault(emptyList())

private fun houseOrdinal(n: Int): String = when { n % 100 in 11..13 -> "${n}th"; n % 10 == 1 -> "${n}st"; n % 10 == 2 -> "${n}nd"; n % 10 == 3 -> "${n}rd"; else -> "${n}th" }

private fun trialSummary(product: StoreProduct?): String? {
    val option = product?.subscriptionOptions?.basePlan ?: product?.defaultOption ?: return null
    val period = option.freePhase?.billingPeriod ?: return null
    val unit = when (period.unit.name) { "DAY" -> "day"; "WEEK" -> "week"; "MONTH" -> "month"; "YEAR" -> "year"; else -> return null }
    return "Free for ${period.value} ${if (period.value == 1) unit else "${unit}s"}"
}

private fun yearlySaving(yearly: StoreProduct?, monthly: StoreProduct?, weekly: StoreProduct?): Int? {
    val y = yearly?.price ?: return null
    val w = weekly?.price
    if (w != null && w.currencyCode == y.currencyCode && w.amountMicros > 0L) {
        val annualWeekly = w.amountMicros * 52
        if (annualWeekly > y.amountMicros) return ((annualWeekly - y.amountMicros) * 100 / annualWeekly).toInt().takeIf { it > 0 }
    }
    return PricingFormatter.savingPercent(yearly, monthly)
}
