package com.orbitara.astrology.ui.premium

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.ui.premium.design.PaywallTokens
import com.orbitara.astrology.ui.premium.design.PremiumCTA
import com.orbitara.astrology.ui.premium.design.PaywallPalette

@Composable
fun PaywallStep1Value(
    palette: PaywallPalette,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Spacer(modifier = Modifier.weight(1f))

        // Emotion-driven outcome headline
        Text(
            text = "Master your timing.\nMaster your life.",
            style = MaterialTheme.typography.displaySmall.copy(
                fontFamily = OrbitaraSerifFamily,
                fontWeight = FontWeight.Normal
            ),
            color = PaywallTokens.TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        // Placeholder for a looping video (or high-end animation)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(24.dp))
                .background(PaywallTokens.Surface),
            contentAlignment = Alignment.Center
        ) {
            // Simulated video content
            Text(
                text = "Experience Preview",
                color = PaywallTokens.TextSecondary,
                style = MaterialTheme.typography.labelLarge
            )
        }
        
        Spacer(modifier = Modifier.height(32.dp))

        // Social Proof / Verified Quotes
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PaywallTokens.RadiusCard))
                .background(PaywallTokens.Surface)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                repeat(5) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            
            Text(
                text = "\"I was a struggling accountant. My chart said I was meant to create. Now I run a successful design studio.\"",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = OrbitaraSerifFamily,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                ),
                color = PaywallTokens.TextPrimary,
                textAlign = TextAlign.Center
            )
            
            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "Priya M. • Verified Member",
                style = MaterialTheme.typography.labelSmall,
                color = PaywallTokens.TextTertiary,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Text(
                text = "\"I wish I had discovered this 10 years ago. Don't wait like I did.\"",
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = OrbitaraSerifFamily,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                ),
                color = PaywallTokens.TextPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))
            
            Text(
                text = "Sarah L. • Aquarius Sun • Tech Founder",
                style = MaterialTheme.typography.labelSmall,
                color = PaywallTokens.TextTertiary
            )
        }

        Spacer(modifier = Modifier.weight(1f))

        // Frictionless CTA
        PremiumCTA(
            label = "Redeem your free week",
            palette = palette,
            onClick = onNext,
            modifier = Modifier.padding(bottom = 24.dp)
        )
    }
}
