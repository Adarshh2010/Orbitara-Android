package com.orbitara.astrology.ui.premium.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.orbitara.astrology.theme.OrbitaraEyebrow

/**
 * One section of the policy document.
 *
 * The content lives in this file rather than in each screen that shows it. It was previously
 * written inline in an `AlertDialog` inside `ProfileScreen`, which is the only reason the
 * paywalls had no Terms link at all: adding one would have meant copying two paragraphs of
 * legal text into three more files, and three divergent copies of a policy statement is worse
 * than none.
 */
private data class PolicySection(val heading: String, val body: String)

private val PolicySections = listOf(
    PolicySection(
        heading = "Privacy & data protection",
        body = "Orbitara respects your privacy. Your birth details and chat history are " +
            "securely stored using Android encrypted storage and Firebase Cloud Security " +
            "rules. We never sell your personal data to third parties.",
    ),
    PolicySection(
        heading = "How readings are processed",
        body = "Orbitara uses automated systems to calculate charts and prepare interpretations. " +
            "When an online reading is requested, the details needed for that request may be " +
            "sent securely to our cloud and specialist processing providers. We do not send " +
            "more data than the feature needs, and we do not sell it.",
    ),
    PolicySection(
        heading = "Terms of service",
        body = "Orbitara provides astrological interpretations for entertainment, personal " +
            "reflection, and self-discovery purposes. Readings should not replace " +
            "professional medical, legal, or financial advice.",
    ),
    PolicySection(
        heading = "Billing",
        body = "Purchases are processed by Google Play in your local currency. " +
            "Subscriptions renew automatically until cancelled, and can be cancelled at any " +
            "time from your Google Play account — cancelling stops the next renewal and " +
            "leaves the current period intact. One-time unlocks are permanent and are " +
            "automatically synced to the cloud when you sign in.",
    ),
    PolicySection(
        heading = "Questions or requests",
        body = "For account, privacy, billing, or data requests, contact support@orbitara.app.",
    ),
)

/**
 * Terms & Privacy, presented over a purchase surface.
 *
 * A dialog rather than a link out to a browser, deliberately: this app has no hosted policy
 * URL — the only policy text that exists is the copy above — and a "Terms" link that opened a
 * 404 would be worse than the in-app version in every way, including for Play review.
 *
 * If hosted policies are published later, this is the single place to swap for a browser
 * intent, and every surface that links to it picks the change up.
 */
@Composable
fun TermsAndPrivacySheet(
    palette: PaywallPalette,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PaywallTokens.RadiusCard))
                .background(PaywallTokens.GroundElevated)
                .border(
                    1.dp,
                    PaywallTokens.Hairline,
                    RoundedCornerShape(PaywallTokens.RadiusCard),
                )
                .padding(22.dp),
        ) {
            Text(
                text = "ORBITARA",
                style = OrbitaraEyebrow,
                color = palette.accent,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Terms & Privacy",
                style = MaterialTheme.typography.headlineSmall,
                color = PaywallTokens.TextPrimary,
                modifier = Modifier.semantics { heading() },
            )

            Spacer(modifier = Modifier.height(18.dp))

            Column(
                // Bounded and scrollable, so a longer policy cannot push the dismiss button
                // off a short screen — which is exactly how a dialog becomes a trap.
                modifier = Modifier
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                PolicySections.forEach { section ->
                    Column {
                        Text(
                            text = section.heading,
                            style = MaterialTheme.typography.titleSmall,
                            color = PaywallTokens.TextPrimary,
                        )
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = section.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = PaywallTokens.TextSecondary,
                            lineHeight = 19.sp,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PaywallTextAction(
                    label = "Done",
                    onClick = onDismiss,
                    color = palette.accent,
                )
            }
        }
    }
}
