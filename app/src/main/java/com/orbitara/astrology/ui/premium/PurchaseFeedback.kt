package com.orbitara.astrology.ui.premium

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.PurchaseResult
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.ErrorRed
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.SuccessGreen
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.utils.HapticFeedbackType
import kotlinx.coroutines.delay

/**
 * Inline result banner for the purchase screens.
 *
 * Every RevenueCat failure used to be swallowed — a declined card, an unconfigured
 * product, and a dropped connection all looked like "the button did nothing". This
 * renders whatever the last billing operation actually produced.
 *
 * [PurchaseResult.Cancelled] deliberately shows nothing: the user chose to back out,
 * and telling them so reads as an error they did not make.
 */
@Composable
fun PurchaseResultBanner(
    result: PurchaseResult,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSuccess = result is PurchaseResult.Success
    val message = when (result) {
        is PurchaseResult.Success -> result.message
        is PurchaseResult.Error -> result.message
        else -> null
    }

    // Success is self-explanatory and the balance has already updated, so it clears
    // itself. Errors stay until the user acts, so a failure is never missed.
    LaunchedEffect(result) {
        if (isSuccess) {
            delay(4000)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        val accent = if (isSuccess) SuccessGreen else ErrorRed
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(accent.copy(alpha = 0.12f))
                .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isSuccess) com.orbitara.astrology.ui.components.OrbitaraIcons.CheckCircle else com.orbitara.astrology.ui.components.OrbitaraIcons.AlertCircle,
                contentDescription = if (isSuccess) "Purchase succeeded" else "Purchase failed",
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = LabelPrimary,
                modifier = Modifier.weight(1f)
            )
            if (!isSuccess) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Dismiss",
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentBlue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .iosPressable(hapticType = HapticFeedbackType.Light) { onDismiss() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
            }
        }
    }
}
