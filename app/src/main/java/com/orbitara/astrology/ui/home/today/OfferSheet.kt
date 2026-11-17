package com.orbitara.astrology.ui.home.today

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.notifications.NotificationPermissionManager
import com.orbitara.astrology.notifications.PermissionState
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.OfferRotation.Offer
import kotlinx.coroutines.delay
import com.orbitara.astrology.ui.components.sheetMaxHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

/** Nothing else is on screen: no paywall, pack page, report page or purchase note. */
private fun nothingElseOpen(): Boolean =
    !SubscriptionManager.showPaywallDialog.value &&
        !SubscriptionManager.showWalletDialog.value &&
        !SubscriptionManager.showNatalChartUnlock.value &&
        !SubscriptionManager.showCompatibilityPaywall.value &&
        !SubscriptionManager.showForecast2027Paywall.value &&
        !SubscriptionManager.showProCelebrationScreen.value &&
        com.orbitara.astrology.ui.premium.PurchaseSuccess.pending.value == null

/**
 * Today's one offer sheet (see [OfferRotation] for when and which). It waits until the page has
 * settled, goes up only when nothing else is open, and leaves with a tap anywhere outside it, a
 * swipe down or "Not now". Hosted inside Today, so it can never appear over another tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfferHost(signName: String?, onNotificationsGranted: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var due by remember { mutableStateOf<OfferRotation.Due?>(null) }
    var shown by remember { mutableStateOf<Offer?>(null) }
    var showInviteStudio by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (showInviteStudio) com.orbitara.astrology.ui.components.InviteShareSheet { showInviteStudio = false }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (shown == Offer.NOTIFICATIONS && NotificationPermissionManager.hasNotificationPermission(context)) shown = null
                if (!OfferVisit.counted) {
                    OfferVisit.counted = true
                    due = runCatching {
                        OfferRotation.onVisit(
                            context,
                            OfferRotation.Holdings(
                                notificationsOn = NotificationPermissionManager.hasNotificationPermission(context),
                                isPro = SubscriptionManager.isPremiumUser.value,
                                hasBirthChart = SubscriptionManager.hasNatalChartAccess,
                                hasCompatibilityReport = SubscriptionManager.compatibilityReportsTotal > 0,
                            ),
                        )
                    }.getOrNull()
                }
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(due) {
        val pending = due ?: return@LaunchedEffect
        // Let Today settle first: the reading arrives, the sky draws itself in.
        delay(2_500)
        if (nothingElseOpen() && !showInviteStudio &&
            (pending.offer != Offer.INVITE || com.orbitara.astrology.data.SharePromptPolicy.claimShowing(context))) {
            OfferRotation.markShown(context, pending)
            shown = pending.offer
        }
        due = null
    }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        shown = null
        if (granted) onNotificationsGranted()
    }

    val offer = shown ?: return
    OfferSheet(
        offer = offer,
        signName = signName,
        onDismiss = {
            if (offer == Offer.INVITE) com.orbitara.astrology.data.SharePromptPolicy.recordDismissed(context)
            shown = null
        },
        onAccept = {
            shown = null
            when (offer) {
                Offer.NOTIFICATIONS -> {
                    val activity = context.findHostActivity()
                    val rationale = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && activity != null &&
                        activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                    val state = NotificationPermissionManager.getPermissionState(context, rationale)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        (state == PermissionState.NOT_YET_REQUESTED || state == PermissionState.DENIED)
                    ) {
                        NotificationPermissionManager.markPermissionRequested(context)
                        launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        // Android will not show its dialog again: send them to the switch.
                        runCatching { context.startActivity(NotificationPermissionManager.createNotificationSettingsIntent(context)) }
                    }
                }
                Offer.PRO -> SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.Generic)
                Offer.PACKS -> SubscriptionManager.showWalletDialog.value = true
                Offer.BIRTH_CHART -> SubscriptionManager.showNatalChartUnlock.value = true
                Offer.COMPATIBILITY -> SubscriptionManager.showCompatibilityPaywall.value = true
                Offer.INVITE -> {
                    OfferRotation.markInvited(context)
                    showInviteStudio = true
                }
            }
        },
    )
}

/** The words and the engraving for each offer. Prices come from the store, when it has answered. */
private data class OfferLook(
    val eyebrow: String,
    val headline: String,
    val action: String,
    val plate: SkyPlate,
)

private fun lookFor(offer: Offer, signName: String?): OfferLook = when (offer) {
    Offer.NOTIFICATIONS -> OfferLook("Notifications are off", "Tomorrow's reading won't reach you", "Turn on notifications", SkyPlate.CANCER)
    Offer.PRO -> OfferLook("Orbitara Pro", "Ask ${com.orbitara.astrology.data.SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions every day", "See Pro", SkyPlate.ORION)
    Offer.PACKS -> OfferLook("Question packs", "Ask more today, no waiting", "See question packs", SkyPlate.CASSIOPEIA)
    Offer.BIRTH_CHART -> OfferLook(
        "Your birth chart",
        "Your chart, written for you",
        "See your chart report",
        signName?.let { SkyPlate.forSign(it) } ?: SkyPlate.PEGASUS,
    )
    Offer.COMPATIBILITY -> OfferLook("Compatibility", "How well do you two fit?", "Check a match", SkyPlate.GEMINI)
    Offer.INVITE -> OfferLook(
        "Invite a friend",
        "Give a friend ${com.orbitara.astrology.data.ReferralManager.rewardQuestions} free questions, and get ${com.orbitara.astrology.data.ReferralManager.rewardQuestions} too",
        "Invite a friend",
        SkyPlate.CYGNUS,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OfferSheet(
    offer: Offer,
    signName: String?,
    onDismiss: () -> Unit,
    onAccept: () -> Unit,
) {
    val c = rememberTodayColors()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OrbitaraTheme.colors.canvas,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle() },
    ) {
        OfferContent(offer = offer, signName = signName, price = rememberOfferPrice(offer), onDismiss = onDismiss, onAccept = onAccept)
    }
}

/** The store's price line for [offer], or null until the store answers (or when it has none). */
@Composable
private fun rememberOfferPrice(offer: Offer): String? {
    val billing = SubscriptionManager.billingManager ?: return null
    return when (offer) {
        Offer.PRO -> billing.yearlyProductDetails.collectAsState().value?.price?.formatted?.let { "From $it a year" }
        Offer.PACKS -> {
            val packs by billing.creditPackages.collectAsState()
            packs[com.orbitara.astrology.data.CreditCatalog.packs.first().productId]?.price?.formatted?.let { "From $it" }
        }
        Offer.BIRTH_CHART -> billing.natalChartPackage.collectAsState().value?.price?.formatted?.let { "$it, yours to keep" }
        Offer.COMPATIBILITY -> billing.compatibilityReportPackage.collectAsState().value?.price?.formatted?.let { "$it a report" }
        Offer.NOTIFICATIONS -> "Your 7 am reading, the Moon's turns and the days your chart lights up arrive only with notifications on."
        Offer.INVITE -> null
    }
}

/** The sheet's content, separate so it can be rendered for review without a device. */
@Composable
internal fun OfferContent(
    offer: Offer,
    signName: String?,
    price: String?,
    onDismiss: () -> Unit,
    onAccept: () -> Unit,
) {
    val c = rememberTodayColors()
    val look = lookFor(offer, signName)
    Column(
        Modifier
            .fillMaxWidth()
            .sheetMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 16.dp)
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The offer's own engraving, drawing itself in above the words.
        Box(Modifier.fillMaxWidth().height(190.dp).clipToBounds()) {
            EngravedSky(
                plate = look.plate,
                modifier = Modifier.fillMaxWidth().height(190.dp),
                placement = SkyPlacement.Vignette,
                intensity = 1.1f,
                grain = false,
            )
        }
        Spacer(Modifier.height(10.dp))
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TodayEyebrow(look.eyebrow)
            Spacer(Modifier.height(10.dp))
            Text(
                text = look.headline,
                style = OrbitaraRitual.copy(
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontFeatureSettings = "lnum",
                    lineBreak = androidx.compose.ui.text.style.LineBreak.Heading,
                ),
                color = c.ink,
                textAlign = TextAlign.Center,
            )
            if (price != null) {
                Spacer(Modifier.height(10.dp))
                Text(price, style = TodayCaption, color = c.inkMuted, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(24.dp))
            TodayPrimaryPill(text = look.action, onClick = onAccept, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .pressable(onClick = onDismiss)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Not now", style = TodayCaption.copy(fontSize = 15.sp), color = c.inkMuted)
            }
        }
    }
}
