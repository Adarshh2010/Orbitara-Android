package com.orbitara.astrology.ui.ask

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.AccentGold
import com.orbitara.astrology.theme.AccentTeal
import com.orbitara.astrology.theme.CosmicRadius
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.SeparatorColor
import com.orbitara.astrology.theme.StardustGold
import com.orbitara.astrology.ui.components.CosmicRefreshIcon
import com.orbitara.astrology.theme.SystemDarkElevated
import com.orbitara.astrology.theme.SystemDarkGrouped
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.viewmodel.SystemNoticeKind

/**
 * The card shown when the app has something to say about the account or the connection.
 *
 * ## What this replaces
 *
 * A plain [androidx.compose.material3.Text] appended as an ordinary chat message from the
 * astrologer's sender id. Out of credits read as `"You don't have enough credits for another
 * question. Your balance is 10."` — in the astrologer's bubble, with the astrologer's avatar,
 * between two readings. The effect is that the character the product has built appears to
 * interrupt a consultation to discuss billing, and the user is left with a sentence and no
 * button.
 *
 * ## Why the out-of-credits case gets two actions and not one
 *
 * Because there are genuinely two different people hitting it. Someone asking their fourth
 * question this week wants a subscription; someone who asks twice a month wants to top up and be
 * left alone. Offering only Pro reads as a wall, and offering only credits leaves money on the
 * table from the person who was ready to subscribe. Pro is the filled button because it is the
 * better outcome for a heavy asker, and the top-up sits beside it as a quiet alternative rather
 * than being hidden behind it.
 *
 * The balance and the per-question cost are both stated. "Not enough credits" without either
 * number is unfalsifiable from the user's side and reads as a pretext; `120 credits, a question
 * costs 30` is arithmetic they can check, and it makes the top-up an informed decision rather
 * than a guess.
 *
 * ## Why it is not styled as an error
 *
 * No red, no warning glyph. Running out of credits is the product working as designed, and
 * dressing it as a fault trains the reader to distrust the app at the exact moment it is asking
 * for money. The failed-request case is the same: an amber-free, calm card with a retry.
 */
@Composable
fun SystemNoticeCard(
    kind: SystemNoticeKind,
    text: String,
    balance: Int,
    onGetPro: () -> Unit,
    onTopUp: () -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    titleOverride: String? = null,
) {
    val (icon, title, tint) = when (kind) {
        SystemNoticeKind.OUT_OF_CREDITS -> Triple(
            Icons.Rounded.AccountBalanceWallet, "You're out of questions", StardustGold
        )
        SystemNoticeKind.PREMIUM_REQUIRED -> Triple(
            Icons.Rounded.Lock, "Part of Orbitara Pro", StardustGold
        )
        SystemNoticeKind.SIGN_IN_REQUIRED -> Triple(
            Icons.Rounded.AccountBalanceWallet, stringResource(R.string.ask_sign_in_title), StardustGold
        )
        SystemNoticeKind.AUTH_CONFIGURATION -> Triple(
            Icons.Rounded.CloudOff, stringResource(R.string.ask_auth_title), LabelSecondary
        )
        SystemNoticeKind.NETWORK_UNAVAILABLE -> Triple(
            Icons.Rounded.CloudOff, stringResource(R.string.ask_network_title), LabelSecondary
        )
        SystemNoticeKind.UPSTREAM_UNAVAILABLE -> Triple(
            Icons.Rounded.CloudOff, stringResource(R.string.ask_upstream_title), LabelSecondary
        )
        SystemNoticeKind.REQUEST_FAILED -> Triple(
            Icons.Rounded.CloudOff, "Couldn't complete that", LabelSecondary
        )
        SystemNoticeKind.SAFETY_BOUNDARY -> Triple(
            Icons.Rounded.Info, titleOverride ?: "Important guidance", AccentTeal
        )
    }
    val displayText = when (kind) {
        // Uses the ViewModel-supplied text rather than a static string, so it can name the tab.
        SystemNoticeKind.SIGN_IN_REQUIRED -> text
        SystemNoticeKind.AUTH_CONFIGURATION -> stringResource(R.string.ask_auth_message)
        SystemNoticeKind.NETWORK_UNAVAILABLE -> stringResource(R.string.ask_network_message)
        SystemNoticeKind.UPSTREAM_UNAVAILABLE -> stringResource(R.string.ask_upstream_message)
        else -> text
    }

    Column(
        modifier = modifier
            .fillMaxWidth(0.96f)
            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
            .background(SystemDarkGrouped)
            .border(
                1.dp,
                SeparatorColor.copy(alpha = 0.6f),
                RoundedCornerShape(CosmicRadius.Large.dp),
            )
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(SystemDarkElevated),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = displayText,
            style = MaterialTheme.typography.bodyMedium,
            color = LabelSecondary,
            lineHeight = 20.sp,
        )

        if (kind == SystemNoticeKind.OUT_OF_CREDITS) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                // Show questions remaining, not raw credits.
                text = "$balance questions remaining",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
            )
        }

        if (kind != SystemNoticeKind.SAFETY_BOUNDARY) {
            Spacer(modifier = Modifier.height(16.dp))
        }

        when (kind) {
            SystemNoticeKind.OUT_OF_CREDITS -> Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                NoticeAction(
                    label = "Get Pro",
                    filled = true,
                    onClick = onGetPro,
                    modifier = Modifier.weight(1f),
                )
                NoticeAction(
                    label = "Add Questions",
                    filled = false,
                    onClick = onTopUp,
                    modifier = Modifier.weight(1f),
                )
            }

            SystemNoticeKind.PREMIUM_REQUIRED -> NoticeAction(
                label = "See what's included",
                filled = true,
                onClick = onGetPro,
                modifier = Modifier.fillMaxWidth(),
            )

            SystemNoticeKind.SIGN_IN_REQUIRED,
            SystemNoticeKind.AUTH_CONFIGURATION,
            SystemNoticeKind.NETWORK_UNAVAILABLE,
            SystemNoticeKind.UPSTREAM_UNAVAILABLE,
            SystemNoticeKind.REQUEST_FAILED -> NoticeAction(
                label = "Try again",
                filled = false,
                icon = Icons.Rounded.Refresh,
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(),
            )

            SystemNoticeKind.SAFETY_BOUNDARY -> Unit
        }
    }
}

/**
 * A control sized and weighted like an iOS action.
 *
 * The press feedback is a 0.97 scale over the default spring rather than a ripple. A ripple
 * spreads from the touch point and reads as Material; a uniform scale reads as iOS, and on a
 * card this size it is the difference between the app feeling native to the platform it is
 * imitating and feeling like a Material app wearing a dark theme.
 */
@Composable
private fun NoticeAction(
    label: String,
    filled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val shape = RoundedCornerShape(CosmicRadius.Full.dp)

    Row(
        modifier = modifier
            // 48dp, up from a fixed 42dp: below Android's minimum touch target, and these are the
            // buttons that take a payment. defaultMinSize rather than height so the control grows
            // with the font scale instead of clipping its own label at 200% text.
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(if (filled) StardustGold else SystemDarkElevated)
            .then(
                if (filled) Modifier
                else Modifier.border(1.dp, SeparatorColor, shape)
            )
            // Medium rather than the default Selection: this tap spends money or recovers from a
            // failure, and both deserve more confirmation than picking an item from a list.
            .pressable(haptic = HapticFeedbackType.Medium, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            if (icon == Icons.Rounded.Refresh) {
                CosmicRefreshIcon(
                    tint = if (filled) Color.Black else AccentGold,
                    modifier = Modifier.size(15.dp)
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (filled) Color.Black else AccentGold,
                    modifier = Modifier.size(15.dp),
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (filled) Color.Black else AccentGold,
            fontWeight = FontWeight.SemiBold,
        )
    }
}
