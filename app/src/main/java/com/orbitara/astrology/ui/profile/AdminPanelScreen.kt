package com.orbitara.astrology.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.CloudBackupManager
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.AppleLargeTitle
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.IosGroupedCard
import com.orbitara.astrology.ui.components.IosListRow
import com.orbitara.astrology.ui.components.IosRowDivider
import com.orbitara.astrology.ui.components.IosSwitch
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.launch

@Composable
fun AdminPanelScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val coroutineScope = rememberCoroutineScope()
    val streakState by StreakManager.streakState.collectAsState()

    // System back leaves the panel instead of jumping to the Home tab.
    //
    // This is a debug-only screen, but it is reached by a five-tap gesture on the avatar and
    // has no other exit than its own arrow — and because ProfileScreen renders it as an
    // if/else *replacement* for the profile body rather than a layer, MainScreen's
    // back-to-Home handler would take the user out of the tab entirely and drop the panel's
    // state. Cheap to fix, and it keeps the gesture from feeling like a trap.
    BackHandler {
        haptic.play(HapticFeedbackType.Light)
        onBack()
    }
    
    // Read straight off the snapshot state instead of copying into locals. A copy taken
    // at first composition went stale as soon as anything else moved entitlement, so the
    // switches could sit there disagreeing with the app behind them.
    val isPremium = SubscriptionManager.isPremiumUser.value
    val hasChart = SubscriptionManager.natalChartUnlocked.value
    val testModeOn = SubscriptionManager.debugEntitlementsForced
    val reportsRemaining = SubscriptionManager.compatibilityReportsRemaining
    val reportsUsed = SubscriptionManager.compatibilityReportsUsed.intValue

    var tokenInput by remember { mutableStateOf(SubscriptionManager.questionsRemaining.intValue.toString()) }
    var streakInput by remember { mutableStateOf(streakState.currentStreak.toString()) }

    Box(modifier = modifier.fillMaxSize().background(SystemDarkBackground)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp, vertical = 8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = LabelPrimary)
                }
            }
            
            AppleLargeTitle(
                title = "Admin Panel",
                subtitle = "DEVELOPER & QA CONTROLS",
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "LOCAL DEVICE OVERRIDES",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Test Every Paid Feature",
                            style = MaterialTheme.typography.titleSmall,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Opens Orbitara Pro, the natal chart and its PDF, and " +
                                "compatibility reports without a purchase. Test mode also stops " +
                                "the store check on each launch from taking Pro back, which is " +
                                "why forcing it alone never used to stick.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        GoldenButton(
                            text = if (testModeOn) "Test Mode Is On" else "Unlock Everything",
                            onClick = {
                                haptic.play(HapticFeedbackType.Success)
                                SubscriptionManager.debugUnlockEverything()
                                tokenInput = SubscriptionManager.questionsRemaining.intValue.toString()
                                coroutineScope.launch { CloudBackupManager.syncToCloud(context) }
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = {
                                haptic.play(HapticFeedbackType.Warning)
                                SubscriptionManager.debugLockEverything()
                                tokenInput = SubscriptionManager.questionsRemaining.intValue.toString()
                                coroutineScope.launch { CloudBackupManager.syncToCloud(context) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = DestructiveRed)
                        ) {
                            Text(
                                "Reset To Free Account",
                                color = LabelPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Reset puts every paywall back so they can be tested from " +
                                "the free side. Real purchases made on this device are kept.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    // Orbitara Pro. Covers palmistry, Vastu, unmetered questions, and the
                    // two compatibility reports a subscription includes.
                    IosListRow(
                        title = "Orbitara Pro",
                        subtitle = "Palmistry, Vastu, unmetered questions",
                        trailingContent = {
                            IosSwitch(
                                checked = isPremium,
                                onCheckedChange = {
                                    SubscriptionManager.debugSetPremium(it)
                                    coroutineScope.launch { CloudBackupManager.syncToCloud(context) }
                                }
                            )
                        }
                    )
                    IosRowDivider()
                    // Deliberately its own switch. The chart is a separate one-time
                    // purchase and is never part of Pro, so granting it through the Pro
                    // toggle would hide the exact bug where a screen treats a subscriber
                    // as a chart owner.
                    IosListRow(
                        title = "Natal Chart & PDF",
                        subtitle = "One-time purchase — not included with Pro",
                        trailingContent = {
                            IosSwitch(
                                checked = hasChart,
                                onCheckedChange = {
                                    SubscriptionManager.debugSetNatalChartUnlocked(it)
                                    coroutineScope.launch { CloudBackupManager.syncToCloud(context) }
                                }
                            )
                        }
                    )
                    IosRowDivider()
                    IosListRow(
                        title = "Compatibility Reports",
                        subtitle = "$reportsRemaining left · $reportsUsed opened so far",
                        detailText = if (reportsRemaining > 0) "Unlocked" else "Paywalled"
                    )
                    IosRowDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                haptic.play(HapticFeedbackType.Medium)
                                SubscriptionManager.debugSetCompatibilityExtraCredits(
                                    SubscriptionManager.compatibilityExtraCredits.intValue + 5
                                )
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                        ) {
                            Text("+5 Reports", color = LabelPrimary, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = {
                                haptic.play(HapticFeedbackType.Medium)
                                SubscriptionManager.debugResetCompatibilityUsage()
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPurple)
                        ) {
                            Text("Reset Used", color = LabelPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            
            Text(
                text = "LOCAL ECONOMY & GAMIFICATION",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            
            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Tokens", color = LabelPrimary, style = MaterialTheme.typography.bodyLarge)
                        OutlinedTextField(
                            value = tokenInput,
                            onValueChange = { tokenInput = it },
                            modifier = Modifier.width(120.dp),
                            textStyle = LocalTextStyle.current.copy(color = LabelPrimary),
                            singleLine = true
                        )
                    }
                    IosRowDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(text = "Streak (Days)", color = LabelPrimary, style = MaterialTheme.typography.bodyLarge)
                        OutlinedTextField(
                            value = streakInput,
                            onValueChange = { streakInput = it },
                            modifier = Modifier.width(120.dp),
                            textStyle = LocalTextStyle.current.copy(color = LabelPrimary),
                            singleLine = true
                        )
                    }
                    IosRowDivider()
                    Box(modifier = Modifier.padding(16.dp)) {
                        GoldenButton(
                            text = "Apply Local Overrides",
                            onClick = {
                                haptic.play(HapticFeedbackType.Success)
                                val parsedTokens = tokenInput.toIntOrNull()
                                if (parsedTokens != null) {
                                    SubscriptionManager.setQuestionsRemaining(parsedTokens)
                                }
                                val parsedStreak = streakInput.toIntOrNull()
                                if (parsedStreak != null) {
                                    StreakManager.overrideStreak(context, parsedStreak)
                                }
                                coroutineScope.launch {
                                    CloudBackupManager.syncToCloud(context)
                                }
                                onBack()
                            }
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(100.dp))
        }
    }
}
