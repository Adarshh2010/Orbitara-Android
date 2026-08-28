package com.orbitara.astrology.ui.profile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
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
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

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

    var tokenInput by remember { mutableStateOf(SubscriptionManager.walletTokens.intValue.toString()) }
    var streakInput by remember { mutableStateOf(streakState.currentStreak.toString()) }

    // Remote User Search State
    var targetUserUid by remember { mutableStateOf("") }
    var remoteSearchStatus by remember { mutableStateOf("") }
    var isSearchingRemote by remember { mutableStateOf(false) }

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
                    Icon(imageVector = Icons.Rounded.ArrowBack, contentDescription = "Back", tint = LabelPrimary)
                }
            }
            
            AppleLargeTitle(
                title = "Admin Panel",
                subtitle = "DEVELOPER & REMOTE USER CONTROL",
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))
            
            // ── REMOTE USER SUPPORT TICKET OVERRIDES ──
            Text(
                text = "REMOTE USER SUPPORT TICKET OVERRIDE",
                style = MaterialTheme.typography.labelSmall,
                color = AccentBlue,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Manage Customer Account (Remote Firestore)",
                            style = MaterialTheme.typography.titleSmall,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Enter the User's Firebase UID to grant Orbitara Pro, add tokens, or fix streaks when a support ticket is raised.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        OutlinedTextField(
                            value = targetUserUid,
                            onValueChange = { targetUserUid = it },
                            placeholder = { Text("User Firebase UID (e.g. uX92aL...)", color = LabelSecondary) },
                            modifier = Modifier.fillMaxWidth(),
                            textStyle = LocalTextStyle.current.copy(color = LabelPrimary),
                            singleLine = true
                        )

                        if (remoteSearchStatus.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = remoteSearchStatus,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (remoteSearchStatus.contains("Success")) SuccessGreen else AccentOrange
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Grant Orbitara Pro Remotely
                            Button(
                                onClick = {
                                    if (targetUserUid.trim().isEmpty()) {
                                        remoteSearchStatus = "Please enter a valid User UID first."
                                        return@Button
                                    }
                                    isSearchingRemote = true
                                    haptic.play(HapticFeedbackType.Medium)
                                    coroutineScope.launch {
                                        try {
                                            val docRef = FirebaseFirestore.getInstance()
                                                .collection("users").document(targetUserUid.trim())
                                                .collection("backups").document("latest")
                                            
                                            docRef.update("isPremium", true).await()
                                            remoteSearchStatus = "Success! Granted Orbitara Pro to user $targetUserUid"
                                            haptic.play(HapticFeedbackType.Success)
                                        } catch (e: Exception) {
                                            try {
                                                // If document doesn't exist, create it
                                                FirebaseFirestore.getInstance()
                                                    .collection("users").document(targetUserUid.trim())
                                                    .collection("backups").document("latest")
                                                    .set(mapOf("isPremium" to true, "tokens" to 300, "updatedAt" to System.currentTimeMillis()))
                                                    .await()
                                                remoteSearchStatus = "Success! Created profile & granted Pro to user $targetUserUid"
                                                haptic.play(HapticFeedbackType.Success)
                                            } catch (ex: Exception) {
                                                remoteSearchStatus = "Failed: ${ex.localizedMessage}"
                                            }
                                        }
                                        isSearchingRemote = false
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                                enabled = !isSearchingRemote
                            ) {
                                Text("Grant Pro", color = LabelPrimary, fontWeight = FontWeight.Bold)
                            }

                            // Add +300 Tokens Remotely
                            Button(
                                onClick = {
                                    if (targetUserUid.trim().isEmpty()) {
                                        remoteSearchStatus = "Please enter a valid User UID first."
                                        return@Button
                                    }
                                    isSearchingRemote = true
                                    haptic.play(HapticFeedbackType.Medium)
                                    coroutineScope.launch {
                                        try {
                                            val docRef = FirebaseFirestore.getInstance()
                                                .collection("users").document(targetUserUid.trim())
                                                .collection("backups").document("latest")
                                            
                                            val snapshot = docRef.get().await()
                                            val currentTokens = snapshot.getLong("tokens")?.toInt() ?: 0
                                            docRef.update("tokens", currentTokens + 300).await()
                                            remoteSearchStatus = "Success! Added +300 Credits to $targetUserUid (Total: ${currentTokens + 300})"
                                            haptic.play(HapticFeedbackType.Success)
                                        } catch (e: Exception) {
                                            remoteSearchStatus = "Failed: ${e.localizedMessage}"
                                        }
                                        isSearchingRemote = false
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = AccentPurple),
                                enabled = !isSearchingRemote
                            ) {
                                Text("+300 Credits", color = LabelPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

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
                                tokenInput = SubscriptionManager.walletTokens.intValue.toString()
                                coroutineScope.launch { CloudBackupManager.syncToCloud(context) }
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = {
                                haptic.play(HapticFeedbackType.Warning)
                                SubscriptionManager.debugLockEverything()
                                tokenInput = SubscriptionManager.walletTokens.intValue.toString()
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
                            Switch(
                                checked = isPremium,
                                onCheckedChange = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    SubscriptionManager.debugSetPremium(it)
                                    coroutineScope.launch { CloudBackupManager.syncToCloud(context) }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AccentIvory,
                                    checkedTrackColor = AccentBlue
                                )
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
                            Switch(
                                checked = hasChart,
                                onCheckedChange = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    SubscriptionManager.debugSetNatalChartUnlocked(it)
                                    coroutineScope.launch { CloudBackupManager.syncToCloud(context) }
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = AccentIvory,
                                    checkedTrackColor = AccentPurple
                                )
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
                                    SubscriptionManager.setWalletTokens(parsedTokens)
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
