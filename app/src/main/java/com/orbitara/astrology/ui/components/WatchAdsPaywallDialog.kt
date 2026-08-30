package com.orbitara.astrology.ui.components

import android.app.Activity
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AdManager
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback

@Composable
fun WatchAdsPaywallDialog(
    onDismiss: () -> Unit,
    onNavigateToBuyCredits: () -> Unit
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val adsWatched by AdManager.adsWatchedSession.collectAsState()
    val adsRemainingToday by AdManager.adsRemainingToday.collectAsState()
    val isAdReady by AdManager.isAdReady.collectAsState()
    val isAdLoading by AdManager.isAdLoading.collectAsState()

    // Surfaces AdManager's onAdFailed message. Without this the button is a
    // dead end when no ad is loaded: we no longer hand out credits on failure,
    // so the user must be told why nothing happened.
    var adError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        AdManager.initialize(context)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SystemDarkElevated,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(AccentPurple.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircleOutline,
                        contentDescription = "Watch Ads",
                        tint = AccentPurple,
                        modifier = Modifier.size(32.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Out of Credits?",
                    style = MaterialTheme.typography.titleLarge,
                    color = LabelPrimary,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Watch ${AdManager.ADS_PER_QUESTION} quick video ads to claim " +
                        "${AdManager.ADS_PER_QUESTION * AdManager.TOKENS_PER_AD} Free Credits " +
                        "(+${AdManager.TOKENS_PER_AD} per ad), or top up instantly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelSecondary,
                    textAlign = TextAlign.Center,
                    lineHeight = 20.sp
                )
                
                Spacer(modifier = Modifier.height(20.dp))

                // Ad progress, sized from the constant rather than hardcoded.
                //
                // This drew `(1..3)` and labelled each completed step "+10" while the sentence
                // directly above it read those same two numbers from AdManager. They agree today,
                // which is exactly why this is worth fixing now: changing ADS_PER_QUESTION to 2
                // would leave a three-step tracker that can never fill, and changing
                // TOKENS_PER_AD would have the tracker advertising a credit amount the grant path
                // no longer pays. The same promise-versus-grant drift the credit catalogue and the
                // monthly allowance were both restructured to prevent.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    (1..AdManager.ADS_PER_QUESTION).forEach { step ->
                        val isDone = adsWatched >= step
                        val isCurrent = adsWatched == step - 1

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isDone -> SuccessGreen
                                            isCurrent -> AccentPurple
                                            else -> SystemDarkBackground
                                        }
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = if (isDone || isCurrent) Color.Transparent else GlassThin,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Completed",
                                        tint = LabelPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Text(
                                        text = "$step",
                                        color = if (isCurrent) LabelPrimary else LabelSecondary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (isDone) "+${AdManager.TOKENS_PER_AD}" else "Ad $step",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDone) SuccessGreen else LabelSecondary
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Error message when ad fails to load
                if (adError != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(DestructiveRed.copy(alpha = 0.15f))
                            .padding(12.dp)
                    ) {
                        Text(
                            text = adError ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            color = DestructiveRed,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // Primary Action Button: Watch Ad
                val allAdsWatched = adsWatched >= AdManager.ADS_PER_QUESTION
                // "Limit reached" only once the server has actually said so.
                //
                // adsRemainingToday starts at 0 and is only filled in by a backend
                // account-state refresh, so before that call lands — and forever, if it fails —
                // 0 meant both "you have used all nine" and "we have not asked yet". The dialog
                // reported the first, so a new user who had never watched an ad was told the
                // daily limit was reached, with the button disabled.
                val stateLoaded = AdManager.isAccountStateLoaded.collectAsState().value
                val dailyLimitReached = stateLoaded && adsRemainingToday <= 0
                val stateUnknown = !stateLoaded
                // Disabled while the ad is still downloading, so the user cannot
                // tap into the "not ready" error we now (correctly) show instead
                // of handing out free credits.
                // Still disabled while the count is unknown — showRewardedAd would refuse
                // anyway, and offering a button that cannot work is worse than a clear wait.
                val canWatchAd = isAdReady && !isAdLoading && !allAdsWatched &&
                    !dailyLimitReached && !stateUnknown
                Button(
                    enabled = canWatchAd,
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        val activity = context as? Activity
                        if (activity != null) {
                            AdManager.showRewardedAd(
                                activity = activity,
                                onRewardEarned = { newCount ->
                                    adError = null
                                    haptic.play(HapticFeedbackType.Success)
                                    if (newCount >= AdManager.ADS_PER_QUESTION) {
                                        AdManager.resetSession()
                                        onDismiss()
                                    }
                                },
                                onAdFailed = { errorMessage ->
                                    adError = errorMessage
                                    haptic.play(HapticFeedbackType.Light)
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentPurple,
                        disabledContainerColor = AccentPurple.copy(alpha = 0.4f)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isAdLoading && !allAdsWatched && !dailyLimitReached) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = LabelPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = LabelPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when {
                                allAdsWatched ->
                                    "Claimed ${AdManager.ADS_PER_QUESTION * AdManager.TOKENS_PER_AD} Credits!"
                                dailyLimitReached -> "Daily limit reached — back tomorrow"
                                // Describes the state instead of asserting a limit that may
                                // not exist. Ordered after dailyLimitReached so a genuine cap
                                // still reads as a cap.
                                stateUnknown -> "Checking your free credits..."
                                isAdLoading -> "Loading ad..."
                                else -> "Watch Ad (${adsWatched}/${AdManager.ADS_PER_QUESTION} Watched)"
                            },
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Secondary Action: Add Credits Page
                OutlinedButton(
                    onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        onDismiss()
                        onNavigateToBuyCredits()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = AccentIvory),
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassThin)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AddShoppingCart,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Buy Credits Pack",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            // "I'll risk missing today's guidance" was here too — the second instance of the same
            // confirmshaming pattern, on the surface a user reaches specifically because they have
            // run out of credits. Declining should not require agreeing to a statement about your
            // own recklessness. See the matching note in PremiumCategoryTeaserDialog.
            TextButton(onClick = onDismiss) {
                Text("Not now", color = LabelSecondary, fontSize = 13.sp)
            }
        }
    )
}
