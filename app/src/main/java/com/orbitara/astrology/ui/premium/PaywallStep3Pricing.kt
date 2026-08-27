package com.orbitara.astrology.ui.premium

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.ui.premium.design.PaywallPlan
import com.orbitara.astrology.ui.premium.design.PaywallTokens
import com.orbitara.astrology.ui.premium.design.PlanSelector
import com.orbitara.astrology.ui.premium.design.PremiumCTA
import com.orbitara.astrology.ui.premium.design.PaywallPalette

@Composable
fun PaywallStep3Pricing(
    palette: PaywallPalette,
    plans: List<PaywallPlan>,
    selectedId: String,
    onPlanSelect: (PaywallPlan) -> Unit,
    onCheckout: () -> Unit,
    processing: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        // Risk Reduction Timeline
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PaywallTokens.RadiusCard))
                .background(PaywallTokens.Surface)
                .border(1.dp, PaywallTokens.Hairline, RoundedCornerShape(PaywallTokens.RadiusCard))
                .padding(20.dp),
        ) {
            Text(
                text = "Try Pro completely free",
                style = MaterialTheme.typography.titleMedium,
                color = PaywallTokens.TextPrimary,
                modifier = Modifier.padding(bottom = 20.dp)
            )

            TimelineEvent(
                icon = Icons.Rounded.Verified,
                title = "Today",
                description = "Full access unlocks instantly",
                isLast = false,
                palette = palette
            )
            TimelineEvent(
                icon = Icons.Rounded.Notifications,
                title = "Day 5",
                description = "We'll send you a reminder",
                isLast = false,
                palette = palette
            )
            TimelineEvent(
                icon = Icons.Rounded.CalendarMonth,
                title = "Day 7",
                description = "You'll be charged if you continue",
                isLast = true,
                palette = palette
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Plan Selector
        PlanSelector(
            plans = plans,
            selectedId = selectedId,
            palette = palette,
            onSelect = onPlanSelect
        )

        Spacer(modifier = Modifier.height(24.dp))
        
        // Guarantee Badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = PaywallTokens.TextSecondary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Cancel anytime. Secure checkout via Google Play.",
                style = MaterialTheme.typography.labelSmall,
                color = PaywallTokens.TextSecondary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // CTA
        PremiumCTA(
            label = "Start your free week",
            palette = palette,
            onClick = onCheckout,
            processing = processing,
            modifier = Modifier.padding(bottom = 24.dp)
        )
    }
}

@Composable
private fun TimelineEvent(
    icon: ImageVector,
    title: String,
    description: String,
    isLast: Boolean,
    palette: PaywallPalette
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(palette.accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            if (!isLast) {
                Box(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .width(2.dp)
                        .height(32.dp)
                        .background(PaywallTokens.HairlineStrong)
                )
            }
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        Column(modifier = Modifier.padding(bottom = if (isLast) 0.dp else 16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = PaywallTokens.TextPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = PaywallTokens.TextSecondary
            )
        }
    }
}
