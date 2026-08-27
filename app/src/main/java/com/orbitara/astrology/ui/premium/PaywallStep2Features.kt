package com.orbitara.astrology.ui.premium

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.ui.components.glassmorphicBackground
import com.orbitara.astrology.ui.premium.design.PaywallTokens
import com.orbitara.astrology.ui.premium.design.PremiumCTA
import com.orbitara.astrology.ui.premium.design.PaywallPalette

@Composable
fun PaywallStep2Features(
    palette: PaywallPalette,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        // Headline
        Text(
            text = "See what you're missing out on.",
            style = MaterialTheme.typography.headlineMedium,
            color = PaywallTokens.TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        // Glassmorphism comparison table
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .clip(RoundedCornerShape(PaywallTokens.RadiusCard))
                .glassmorphicBackground(
                    tint = PaywallTokens.GroundElevated.copy(alpha = 0.5f),
                    grainAlpha = 0.04f
                )
                .border(
                    1.dp, 
                    PaywallTokens.Hairline, 
                    RoundedCornerShape(PaywallTokens.RadiusCard)
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Table Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Free",
                    style = MaterialTheme.typography.labelMedium,
                    color = PaywallTokens.TextSecondary,
                    modifier = Modifier.width(60.dp),
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Pro",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.accent,
                    modifier = Modifier.width(60.dp),
                    textAlign = TextAlign.Center
                )
            }

            FeatureRow("Daily Horoscope", hasFree = true, hasPro = true, palette = palette)
            FeatureRow("Transits & Dashas", hasFree = false, hasPro = true, palette = palette)
            FeatureRow("Unmetered Questions", hasFree = false, hasPro = true, palette = palette)
            FeatureRow("Full Tarot Spreads", hasFree = false, hasPro = true, palette = palette)
            FeatureRow("Compatibility Reports", hasFree = false, hasPro = true, palette = palette)
            FeatureRow("Deep Analysis Tier", hasFree = false, hasPro = true, palette = palette)
        }

        Spacer(modifier = Modifier.height(24.dp))

        // CTA
        PremiumCTA(
            label = "Continue to Pricing",
            palette = palette,
            onClick = onNext,
            modifier = Modifier.padding(bottom = 24.dp)
        )
    }
}

@Composable
private fun FeatureRow(
    label: String,
    hasFree: Boolean,
    hasPro: Boolean,
    palette: PaywallPalette
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = PaywallTokens.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        
        Box(
            modifier = Modifier.width(60.dp),
            contentAlignment = Alignment.Center
        ) {
            if (hasFree) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Included in Free",
                    tint = PaywallTokens.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Not included in Free",
                    tint = PaywallTokens.TextTertiary.copy(alpha = 0.5f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        
        Box(
            modifier = Modifier.width(60.dp),
            contentAlignment = Alignment.Center
        ) {
            if (hasPro) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Included in Pro",
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
