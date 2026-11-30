package com.orbitara.astrology.ui.ask

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.ui.components.CosmicRefreshIcon
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.viewmodel.AskRecoveryStatus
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
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier,
    titleOverride: String? = null,
) {
    val a = rememberAskPalette()
    // Account notices carry the gold mark; connection notices sit quieter in muted ink.
    val (title, accent) = when (kind) {
        SystemNoticeKind.OUT_OF_CREDITS -> "You're out of questions" to a.gold
        SystemNoticeKind.PRO_DAILY_CAP -> "Today's questions are used" to a.gold
        SystemNoticeKind.PREMIUM_REQUIRED -> "Part of Orbitara Pro" to a.gold
        SystemNoticeKind.SIGN_IN_REQUIRED -> stringResource(R.string.ask_sign_in_title) to a.gold
        SystemNoticeKind.AUTH_CONFIGURATION -> stringResource(R.string.ask_auth_title) to a.inkMuted
        SystemNoticeKind.NETWORK_UNAVAILABLE -> stringResource(R.string.ask_network_title) to a.inkMuted
        SystemNoticeKind.UPSTREAM_UNAVAILABLE -> stringResource(R.string.ask_upstream_title) to a.inkMuted
        SystemNoticeKind.REQUEST_FAILED -> "Couldn't complete that" to a.inkMuted
        SystemNoticeKind.SAFETY_BOUNDARY -> (titleOverride ?: "Important guidance") to a.gold
    }
    val displayText = when (kind) {
        // Uses the ViewModel-supplied text rather than a static string, so it can name the tab.
        SystemNoticeKind.SIGN_IN_REQUIRED -> text
        SystemNoticeKind.AUTH_CONFIGURATION -> stringResource(R.string.ask_auth_message)
        else -> text
    }

    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(a.surface)
            .border(0.8.dp, a.hairline, shape)
            .padding(horizontal = 20.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OrbitMark(size = 18.dp, color = accent)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = title,
                style = AskSerif.copy(fontSize = 18.sp, lineHeight = 23.sp, fontWeight = FontWeight.Medium),
                color = a.ink,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = displayText,
            style = AskSans.copy(fontSize = 15.sp, lineHeight = 22.sp),
            color = a.inkSecondary,
        )

        // Only when there is something left to count: "0 questions remaining" under "You're
        // out of questions" said the same thing a third time.
        if (kind == SystemNoticeKind.OUT_OF_CREDITS && balance > 0) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                // Show questions remaining, not raw credits.
                text = "$balance questions remaining",
                style = AskSans.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = a.gold,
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
                    label = "Add questions",
                    filled = false,
                    onClick = onTopUp,
                    modifier = Modifier.weight(1f),
                )
            }

            SystemNoticeKind.PRO_DAILY_CAP -> NoticeAction(
                label = "Add questions",
                filled = true,
                onClick = onTopUp,
                modifier = Modifier.fillMaxWidth(),
            )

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
            SystemNoticeKind.REQUEST_FAILED -> if (onRetry != null) NoticeAction(
                label = "Try again",
                filled = false,
                showRefresh = true,
                onClick = onRetry,
                modifier = Modifier.fillMaxWidth(),
            )

            SystemNoticeKind.SAFETY_BOUNDARY -> Unit
        }
    }
}

@Composable
internal fun SavedAskRecoveryCard(
    status: AskRecoveryStatus,
    retryInSeconds: Int = 0,
    funded: Boolean = false,
    onContinue: () -> Unit,
    onRemove: () -> Unit,
) {
    val (title, detail, action) = when (status) {
        AskRecoveryStatus.PENDING -> if (funded) {
            Triple("Question ready", "Your saved question is ready to continue.", "Continue saved question")
        } else {
            Triple("Resume your question", "Your original request is saved on this phone. Choose when to continue.", "Continue")
        }
        AskRecoveryStatus.RETURNED -> Triple(
            "Question returned", "Orbitara returned the credit for this attempt. Your question is saved if you want to try again.", "Try again",
        )
        AskRecoveryStatus.UNAVAILABLE -> Triple(
            "Couldn’t open Ask recovery", "Try opening the saved request again.", "Try again",
        )
        AskRecoveryStatus.CHECKING, AskRecoveryStatus.CLEAR -> return
    }
    val a = rememberAskPalette()
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier.fillMaxWidth().background(a.surface, shape).border(0.8.dp, a.hairline, shape)
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, style = AskSerif.copy(fontSize = 21.sp, lineHeight = 26.sp), color = a.ink)
        Text(detail, style = AskSans.copy(fontSize = 15.sp, lineHeight = 22.sp), color = a.inkSecondary)
        if (retryInSeconds > 0 && (status == AskRecoveryStatus.PENDING || status == AskRecoveryStatus.RETURNED)) {
            Text("Try again in ${retryInSeconds}s", style = AskSans.copy(fontSize = 15.sp), color = a.inkSecondary)
        } else {
            NoticeAction(label = action, filled = true, onClick = onContinue, modifier = Modifier.fillMaxWidth())
        }
        NoticeAction(label = "Remove saved question", filled = false, onClick = onRemove, modifier = Modifier.fillMaxWidth())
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
    showRefresh: Boolean = false,
) {
    val a = rememberAskPalette()
    val shape = RoundedCornerShape(50)
    val onGold = if (a.isDark) Color(0xFF14120F) else Color(0xFFFFFCF5)
    val labelColor = if (filled) onGold else a.ink

    Row(
        modifier = modifier
            // 48dp, up from a fixed 42dp: below Android's minimum touch target, and these are the
            // buttons that take a payment. defaultMinSize rather than height so the control grows
            // with the font scale instead of clipping its own label at 200% text.
            .defaultMinSize(minHeight = 48.dp)
            .clip(shape)
            .background(if (filled) a.gold else Color.Transparent)
            .then(
                if (filled) Modifier
                else Modifier.border(0.8.dp, a.hairline, shape)
            )
            // Medium rather than the default Selection: this tap spends money or recovers from a
            // failure, and both deserve more confirmation than picking an item from a list.
            .pressable(haptic = HapticFeedbackType.Medium, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showRefresh) {
            CosmicRefreshIcon(
                tint = a.gold,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        Text(
            text = label,
            style = AskSans.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.1).sp),
            color = labelColor,
        )
    }
}
