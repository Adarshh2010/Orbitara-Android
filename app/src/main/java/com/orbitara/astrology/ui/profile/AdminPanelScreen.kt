package com.orbitara.astrology.ui.profile

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.AppleLargeTitle
import com.orbitara.astrology.ui.components.GoldenButton
import com.orbitara.astrology.ui.components.IosGroupedCard
import com.orbitara.astrology.ui.components.IosListRow
import com.orbitara.astrology.ui.components.IosRowDivider
import com.orbitara.astrology.ui.components.IosSwitch
import com.orbitara.astrology.utils.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
    val hasForecast2027 = SubscriptionManager.forecast2027Unlocked.value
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
                            text = "Opens Orbitara Pro, the natal chart, compatibility reports, " +
                                "and the 2027 Celestial Year-Ahead Dossier without a purchase. " +
                                "Test mode also stops the store check on launch from taking entitlements back.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        GoldenButton(
                            text = if (testModeOn) "All Features Unlocked (Tap to Refresh)" else "Unlock Everything (Pro + Charts + 2027)",
                            onClick = {
                                haptic.play(HapticFeedbackType.Success)
                                SubscriptionManager.debugUnlockEverything()
                                tokenInput = SubscriptionManager.questionsRemaining.intValue.toString()
                                Toast.makeText(context, "All app functions & Pro features enabled!", Toast.LENGTH_SHORT).show()
                                coroutineScope.launch { CloudBackupManager.syncToCloud(context) }
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Button(
                            onClick = {
                                haptic.play(HapticFeedbackType.Warning)
                                SubscriptionManager.debugLockEverything()
                                tokenInput = SubscriptionManager.questionsRemaining.intValue.toString()
                                Toast.makeText(context, "Reset to Free Account", Toast.LENGTH_SHORT).show()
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
                    // Orbitara Pro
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
                    // Natal Chart & PDF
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
                    // 2027 Year-Ahead Dossier
                    IosListRow(
                        title = "2027 Year-Ahead Dossier",
                        subtitle = "Your 2027 PDF",
                        trailingContent = {
                            IosSwitch(
                                checked = hasForecast2027,
                                onCheckedChange = {
                                    SubscriptionManager.debugSetForecast2027Unlocked(it)
                                    coroutineScope.launch { CloudBackupManager.syncToCloud(context) }
                                }
                            )
                        }
                    )
                    IosRowDivider()
                    // Compatibility Blueprint Dossier
                    IosListRow(
                        title = "Compatibility Dossier ($9.99)",
                        subtitle = "$reportsRemaining left · Not included with Pro",
                        trailingContent = {
                            IosSwitch(
                                checked = reportsRemaining > 0,
                                onCheckedChange = {
                                    SubscriptionManager.debugSetCompatibilityUnlocked(it)
                                    coroutineScope.launch { CloudBackupManager.syncToCloud(context) }
                                }
                            )
                        }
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
                                SubscriptionManager.debugSetCompatibilityReportsPurchased(
                                    SubscriptionManager.compatibilityReportsPurchased.intValue + 5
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
                text = "PAYWALLS & KEEPSAKE STUDIOS (VISUAL INSPECTION)",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    IosListRow(
                        title = "2027 Year-Ahead Dossier Studio",
                        subtitle = "Preview, stock selector & export",
                        trailingContent = {
                            Button(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    SubscriptionManager.showForecast2027Paywall.value = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentGold)
                            ) {
                                Text("Open Studio", color = Color(0xFF14140F), fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                    IosRowDivider()
                    IosListRow(
                        title = "Compatibility Blueprint Studio",
                        subtitle = "Synastry keepsake preview & paywall",
                        trailingContent = {
                            Button(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    SubscriptionManager.showCompatibilityPaywall.value = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                            ) {
                                Text("Open Studio", color = LabelPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                    IosRowDivider()
                    IosListRow(
                        title = "Orbitara Pro Paywall",
                        subtitle = "8-slide carousel & truthful Free vs Pro comparison",
                        trailingContent = {
                            Button(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    SubscriptionManager.showPaywallDialog.value = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentPurple)
                            ) {
                                Text("Open Pro", color = LabelPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                    IosRowDivider()
                    IosListRow(
                        title = "Natal Chart Unlock Paywall",
                        subtitle = "Lifetime chart purchase sheet",
                        trailingContent = {
                            Button(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    SubscriptionManager.showNatalChartUnlock.value = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SystemDarkElevated)
                            ) {
                                Text("Open Sheet", color = LabelPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                    IosRowDivider()
                    IosListRow(
                        title = "Pro Celebration Screen",
                        subtitle = "Expanding celebration rings & stardust aura",
                        trailingContent = {
                            Button(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Success)
                                    SubscriptionManager.showProCelebrationScreen.value = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = StardustGold.copy(alpha = 0.35f))
                            ) {
                                Text("Celebrate", color = StardustGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                    IosRowDivider()
                    IosListRow(
                        title = "Question Token Packs",
                        subtitle = "Wallet top-up dialog",
                        trailingContent = {
                            Button(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    SubscriptionManager.showWalletDialog.value = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SystemDarkElevated)
                            ) {
                                Text("Open Wallet", color = LabelPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "PDF KEEPSAKE ENGINE VERIFICATION",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Test 2027 Vector PDF Generation",
                            style = MaterialTheme.typography.titleSmall,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Builds the 2027 report at 300 DPI directly on this device and triggers Android share/save verification.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        var isGeneratingPdf by remember { mutableStateOf(false) }

                        Button(
                            onClick = {
                                if (isGeneratingPdf) return@Button
                                isGeneratingPdf = true
                                haptic.play(HapticFeedbackType.Light)
                                coroutineScope.launch {
                                    val userProfile = UserManager.loadProfile(context) ?: UserProfile()
                                    val chart = ChartCacheManager.getChart(context, userProfile) ?: LocalNatalChart.castForProfile(userProfile)
                                    val forecast = YearForecast2027Engine.generate(userProfile, chart)
                                    val file = withContext(Dispatchers.IO) {
                                        YearForecastPrintRenderer.exportPdf(context, forecast, PosterStock.Ivory)
                                    }
                                    isGeneratingPdf = false
                                    if (file != null && file.exists()) {
                                        haptic.play(HapticFeedbackType.Success)
                                        Toast.makeText(context, "Generated PDF (${file.length() / 1024} KB): ${file.name}", Toast.LENGTH_LONG).show()
                                        DownloadSaver.share(context, file, title = "2027 Celestial Year-Ahead Dossier")
                                    } else {
                                        Toast.makeText(context, "PDF generation failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentGold)
                        ) {
                            if (isGeneratingPdf) {
                                CircularProgressIndicator(color = Color(0xFF14140F), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generating PDF…", color = Color(0xFF14140F), fontWeight = FontWeight.Bold)
                            } else {
                                Icon(imageVector = Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color(0xFF14140F))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generate & Share 2027 PDF", color = Color(0xFF14140F), fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        var isGeneratingCompatPdf by remember { mutableStateOf(false) }

                        Button(
                            onClick = {
                                if (isGeneratingCompatPdf) return@Button
                                isGeneratingCompatPdf = true
                                haptic.play(HapticFeedbackType.Light)
                                coroutineScope.launch {
                                    val userProfile = UserManager.loadProfile(context)
                                    val partnerProfile = PartnerManager.getPartner(context)
                                    val uName = userProfile?.name?.takeIf { it.isNotBlank() } ?: "Seeker"
                                    val pName = partnerProfile?.name?.takeIf { it.isNotBlank() } ?: "Partner"
                                    val uSign = userProfile?.zodiacSign?.name ?: "Leo"
                                    val pSign = partnerProfile?.zodiacSign?.name ?: "Libra"
                                    val reading = CompatibilityEngine.read(
                                        userSign = uSign,
                                        partnerSign = pSign,
                                        userDay = userProfile?.birthDay ?: 15,
                                        userMonth = userProfile?.birthMonth ?: 8,
                                        partnerDay = partnerProfile?.birthDay ?: 7,
                                        partnerMonth = partnerProfile?.birthMonth ?: 10,
                                    )
                                    val assembled = CompatibilityReportService.assemble(
                                        userName = uName,
                                        partnerName = pName,
                                        userSign = uSign,
                                        partnerSign = pSign,
                                        userBirthDate = "15 August 1996",
                                        partnerBirthDate = "7 October 1995",
                                        reading = reading,
                                        aiInsight = "Your synastry aspects reveal a profound harmonious bond grounded in mutual understanding."
                                    )
                                    val file = withContext(Dispatchers.IO) {
                                        CompatibilityPrintRenderer.exportPdf(context, assembled, PosterStock.Ivory)
                                    }
                                    isGeneratingCompatPdf = false
                                    if (file != null && file.exists()) {
                                        haptic.play(HapticFeedbackType.Success)
                                        Toast.makeText(context, "Generated PDF (${file.length() / 1024} KB): ${file.name}", Toast.LENGTH_LONG).show()
                                        DownloadSaver.share(context, file, title = "$uName & $pName Compatibility Blueprint")
                                    } else {
                                        Toast.makeText(context, "Compatibility PDF generation failed", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPurple)
                        ) {
                            if (isGeneratingCompatPdf) {
                                CircularProgressIndicator(color = LabelPrimary, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generating PDF…", color = LabelPrimary, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(imageVector = Icons.Rounded.PictureAsPdf, contentDescription = null, tint = LabelPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generate & Share Compatibility PDF", color = LabelPrimary, fontWeight = FontWeight.Bold)
                            }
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
            
            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "HOROSCOPE & CACHE TOOLS",
                style = MaterialTheme.typography.labelSmall,
                color = LabelSecondary,
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))

            Box(modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)) {
                IosGroupedCard {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Invalidate & Regenerate Horoscope",
                            style = MaterialTheme.typography.titleSmall,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Clears today's in-memory and SharedPreferences horoscope cache, forcing the app to fetch or generate a brand new live reading from Gemini 3.6 Flash.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary
                        )
                        Spacer(modifier = Modifier.height(14.dp))

                        var isRefreshingHoroscope by remember { mutableStateOf(false) }

                        Button(
                            onClick = {
                                if (isRefreshingHoroscope) return@Button
                                isRefreshingHoroscope = true
                                haptic.play(HapticFeedbackType.Medium)
                                coroutineScope.launch {
                                    val userProfile = UserManager.loadProfile(context) ?: UserProfile()
                                    val fresh = DailyHoroscopeRepository.reading(context, userProfile, forceRefresh = true)
                                    isRefreshingHoroscope = false
                                    if (fresh != null) {
                                        haptic.play(HapticFeedbackType.Success)
                                        Toast.makeText(context, "Refreshed: ${fresh.headline.take(40)}...", Toast.LENGTH_LONG).show()
                                    } else {
                                        Toast.makeText(context, "Failed to refresh horoscope", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = AccentPurple)
                        ) {
                            if (isRefreshingHoroscope) {
                                CircularProgressIndicator(color = LabelPrimary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Regenerating Horoscope...", color = LabelPrimary, fontWeight = FontWeight.Bold)
                            } else {
                                Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null, tint = LabelPrimary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Force Refresh Today's Horoscope", color = LabelPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(100.dp))
        }
    }
}
