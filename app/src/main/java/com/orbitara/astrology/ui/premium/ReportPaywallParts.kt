package com.orbitara.astrology.ui.premium

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.BillingManager
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet

/*
 * Small pieces shared by the three report paywalls (natal chart, compatibility, Your 2027).
 * Presentation only: nothing here buys, unlocks or writes anything.
 */

/**
 * "Restore purchases · Terms & Privacy", the quiet line every paywall carries under its
 * button. Terms opens the in-app policy sheet, the only policy text the app has.
 */
@Composable
internal fun ReportLegalRow(
    onRestore: () -> Unit,
    modifier: Modifier = Modifier,
    restoreEnabled: Boolean = true,
) {
    val tc = rememberTodayColors()
    var showTerms by remember { mutableStateOf(false) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ReportTextLink(
            label = "Restore purchases",
            enabled = restoreEnabled,
            onClick = onRestore,
        )
        Text(text = "·", style = TodayCaption, color = tc.inkMuted)
        ReportTextLink(
            label = "Terms & Privacy",
            onClick = { showTerms = true },
        )
    }

    if (showTerms) {
        TermsAndPrivacySheet(
            palette = PaywallPalette.Chart,
            onDismiss = { showTerms = false },
        )
    }
}

@Composable
private fun ReportTextLink(
    label: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    val tc = rememberTodayColors()
    Box(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TodayCaption.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
            color = if (enabled) tc.inkSecondary else tc.inkMuted,
        )
    }
}

/** The small tag on a preview page that anyone may read before buying. */
@Composable
internal fun ReportFreePageTag(modifier: Modifier = Modifier) {
    val tc = rememberTodayColors()
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(OrbitaraTheme.colors.canvas.copy(alpha = 0.9f))
            .border(0.8.dp, tc.gold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = "Free to read",
            style = TodayCaption.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
            color = tc.gold,
        )
    }
}

/**
 * Says how a restore went. A restore reports with no paywall surface, so the report paywalls,
 * which only listen to their own surface, would otherwise stay silent. Active only while
 * [restoreRequested] is true, so it never answers for another screen's purchase.
 */
@Composable
internal fun ReportRestoreFeedback(
    restoreRequested: Boolean,
    onFinished: () -> Unit,
) {
    val context = LocalContext.current
    val billingManager = SubscriptionManager.billingManager
    val state by billingManager?.purchaseState?.collectAsState(initial = BillingManager.PurchaseState())
        ?: remember { mutableStateOf(BillingManager.PurchaseState()) }

    LaunchedEffect(restoreRequested, state) {
        if (!restoreRequested || state.surface != null) return@LaunchedEffect
        when (val r = state.result) {
            is PurchaseResult.Success -> {
                Toast.makeText(context, r.message, Toast.LENGTH_LONG).show()
                billingManager?.consumePurchaseResult()
                onFinished()
            }
            is PurchaseResult.Error -> {
                Toast.makeText(context, r.message, Toast.LENGTH_LONG).show()
                billingManager?.consumePurchaseResult()
                onFinished()
            }
            else -> Unit
        }
    }
}
