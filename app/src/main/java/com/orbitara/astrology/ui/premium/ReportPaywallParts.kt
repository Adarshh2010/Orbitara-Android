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
