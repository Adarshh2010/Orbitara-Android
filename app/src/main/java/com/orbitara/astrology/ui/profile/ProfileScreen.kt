package com.orbitara.astrology.ui.profile

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import com.orbitara.astrology.ui.natal.PlanetPlacementSheet
import com.orbitara.astrology.ui.natal.HousePlacementSheet
import com.orbitara.astrology.ui.components.ImageCreditsSheet
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawWithContent
import com.orbitara.astrology.theme.CinzelFamily
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.*
import com.orbitara.astrology.notifications.DailyNotificationManager
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.*
import com.orbitara.astrology.ui.partner.SetPartnerScreen
import com.orbitara.astrology.ui.explore.BigThree
import com.orbitara.astrology.ui.explore.BigThreeRow
import com.orbitara.astrology.ui.explore.ExploreToolPage
import com.orbitara.astrology.ui.explore.computeBigThree
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayCard
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.theme.OrbitaraHeroHeadline
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.journal.JournalScreen
import com.orbitara.astrology.ui.premium.design.PaywallPalette
import com.orbitara.astrology.ui.premium.design.TermsAndPrivacySheet
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.utils.rememberEntranceProgress
import com.orbitara.astrology.utils.entrance
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    userProfile: UserProfile,
    onLogout: () -> Unit = {},
    onNavigateToAsk: () -> Unit = {},
    /** Opens the Journal tab. When not supplied, Profile shows the journal over itself. */
    onNavigateToJournal: (() -> Unit)? = null,
    /** Opens the full birth chart screen (the one Explore opens). */
    onOpenBirthChart: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val liveProfileUpdates by UserManager.profileFlow.collectAsState()
    var localProfile by remember(userProfile) { mutableStateOf(userProfile) }
    val effectiveUserProfile = liveProfileUpdates ?: localProfile

    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val coroutineScope = rememberCoroutineScope()
    val entrance = rememberEntranceProgress()
    val sign = effectiveUserProfile.zodiacSign
    // Shared with the data layer so the avatar cannot disagree with the header about how a name
    // is read. The inline version here silently produced one initial for "Adarsh  upadhyay".
    val initials = com.orbitara.astrology.data.initialsFor(effectiveUserProfile.name)
        
    var chartData by remember { mutableStateOf<NatalChartData?>(null) }
    var showEditNameDialog by remember { mutableStateOf(false) }
    var showAvatarPickerSheet by remember { mutableStateOf(false) }
    var currentAvatarId by remember(effectiveUserProfile.avatarId) { mutableStateOf(effectiveUserProfile.avatarId) }

    /**
     * Why there is no chart, when there is no chart.
     *
     * Null while a cast is in flight and once one has succeeded. This screen used to
     * respond to a failed cast by calling `generateFallbackNatalChartData`, which built a
     * complete kundali out of the sun sign alone — invented degrees, invented nakshatras,
     * an ascendant that was simply the sun sign plus eight — and rendered it with no
     * indication that anything had gone wrong. The chart is a paid lifetime unlock and can
     * be printed and shared, so that was a fabricated document handed to a paying user. A
     * missing chart is recoverable; a wrong one that looks right is not.
     */
    var chartFailure by remember { mutableStateOf<NatalChartResult?>(null) }

    /**
     * Which step of the cast is running, for the loading caption.
     *
     * Starts at [NatalChartPhase.CheckingSaved] so the placeholder has something honest to say
     * on its very first frame, before `getNatalChart` has reported anything.
     */
    var chartPhase by remember { mutableStateOf(NatalChartPhase.CheckingSaved) }
    var chartAttempt by remember { mutableIntStateOf(0) }
    var isSyncing by remember { mutableStateOf(false) }

    var adminTapCount by remember { mutableIntStateOf(0) }
    var lastAdminTapTime by remember { mutableLongStateOf(0L) }
    val avatarTapScope = rememberCoroutineScope()
    var avatarTapJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var showAdminPanel by remember { mutableStateOf(false) }
    var showStreakRoadmap by remember { mutableStateOf(false) }
    var showPrintStudio by remember { mutableStateOf(false) }
    var selectedChartStyle by remember { mutableStateOf("cosmic") }
    var showMethodology by remember { mutableStateOf(false) }
    var showImageCredits by remember { mutableStateOf(false) }

    /**
     * Confirmed coordinates for the birth place, or null if it never resolved.
     *
     * [GeoLocationProvider.searchCities] rather than getCoordinates because this needs the
     * display name as well as the numbers, and the print carries both as printed fact — an
     * unresolved place has to read as absent, never as somewhere else.
     */
    var birthCoordinates by remember { mutableStateOf<CitySuggestion?>(null) }
    LaunchedEffect(effectiveUserProfile.birthPlace) {
        birthCoordinates = runCatching {
            GeoLocationProvider.searchCities(effectiveUserProfile.birthPlace, limit = 1).firstOrNull()
        }.getOrNull()
    }

    // Dialog state controllers
    // Opens the birth-details editor. The name is kept from when this row showed a
    // "details are fixed" refusal, so every existing call site keeps working.
    var showFixedBirthDetailsAlert by remember { mutableStateOf(false) }

    /** Shown after a successful correction, since the change is not instantly visible here. */
    var birthDetailsSavedNotice by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showLanguageDialog by remember { mutableStateOf(false) }
    var pendingLanguageToConfirm by remember { mutableStateOf<String?>(null) }
    var showSetPartnerScreen by remember { mutableStateOf(false) }
    var showSupportDialog by remember { mutableStateOf(false) }
    var showMakeItMakeSense by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLogoutConfirm by remember { mutableStateOf(false) }
    var showDeleteAccountConfirm by remember { mutableStateOf(false) }
    var partnerRefreshTrigger by remember { mutableIntStateOf(0) }
    var selectedPlanet by remember { mutableStateOf<PlanetPosition?>(null) }
    var selectedHouse by remember { mutableStateOf<Int?>(null) }
    var isDeletingAccount by remember { mutableStateOf(false) }
    var deleteAccountError by remember { mutableStateOf<String?>(null) }

    // Selected settings state
    //
    // How many notification slots are currently on, for the settings row's subtitle. Read
    // from the persisted preference rather than held as UI state — the two booleans this
    // replaced were local-only and controlled nothing at all.
    val enabledSlotCount = DailyNotificationManager.SLOTS.count {
        DailyNotificationManager.isSlotEnabled(context, it.type)
    }
    var selectedLanguage by remember { mutableStateOf(UserManager.getSelectedLanguage(context)) }

    var isRefreshing by remember { mutableStateOf(false) }
    // Pull to refresh does what the gesture promises: re-syncs the backup, re-reads the
    // store, and retries a chart that failed to cast. It used to wait a second and stop.
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            runCatching { CloudBackupManager.autoSync(context) }
            SubscriptionManager.billingManager?.refreshOfferings()
            if (chartFailure != null) chartAttempt++
            kotlinx.coroutines.delay(700)
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) {
        CloudBackupManager.autoSync(context)
    }

    LaunchedEffect(effectiveUserProfile, chartAttempt) {
        // Cleared up front rather than left in place: keyed on effectiveUserProfile, so anything
        // still on screen here belongs to a different set of birth details.
        chartData = null
        chartFailure = null
        chartPhase = NatalChartPhase.CheckingSaved

        val cached = ChartCacheManager.getChart(context, effectiveUserProfile)
        if (cached != null && cached.planets.isNotEmpty() && cached.ascendant != "Unknown") {
            chartData = cached
            return@LaunchedEffect
        }

        // A thrown exception is a failed cast like any other, and is reported as one. It
        // must never be answered with a chart.
        val result = runCatching { getNatalChart(effectiveUserProfile) { phase -> chartPhase = phase } }
            .getOrElse { NatalChartResult.ServiceUnavailable }

        if (result is NatalChartResult.Success) {
            chartData = result.chart
            ChartCacheManager.saveChart(context, effectiveUserProfile, result.chart)
        } else {
            chartFailure = result
        }
    }

    val streakState by StreakManager.streakState.collectAsState()
    val currentStreak = streakState.currentStreak
    val longestStreak = streakState.longestStreak
    val tc = rememberTodayColors()
    val isPremiumMember = SubscriptionManager.isPremiumUser.value
    val hasForecast2027 = SubscriptionManager.hasForecast2027Access

    // Western Sun, Moon and Rising, from the same computation Explore uses. Null until it
    // resolves, and stays null when the birth details cannot support it.
    val bigThree by produceState<BigThree?>(initialValue = null, effectiveUserProfile) {
        value = runCatching { computeBigThree(effectiveUserProfile) }.getOrNull()
    }
    val birthDateText = remember(effectiveUserProfile.birthDay, effectiveUserProfile.birthMonth, effectiveUserProfile.birthYear) {
        val y = effectiveUserProfile.birthYear.toIntOrNull()
        if (y == null) {
            null
        } else {
            runCatching {
                java.time.LocalDate.of(y, effectiveUserProfile.birthMonth, effectiveUserProfile.birthDay)
                    .format(java.time.format.DateTimeFormatter.ofLocalizedDate(java.time.format.FormatStyle.LONG))
            }.getOrNull()
        }
    }
    val birthTimeKnown = !effectiveUserProfile.hasUnknownBirthTime()
    val missingBirthDetails: List<String> = buildList {
        if (birthDateText == null) add("date of birth")
        if (!birthTimeKnown) add("birth time")
        if (effectiveUserProfile.birthPlace.isBlank()) add("birth place")
    }
    var showCompatibilityOverlay by remember { mutableStateOf(false) }
    var showSavedCompatibilityOverlay by remember { mutableStateOf(false) }
    var reopenCompatibilityReading by remember { mutableStateOf<SavedReport?>(null) }
    var showJournalOverlay by remember { mutableStateOf(false) }
    // Re-read when an overlay closes, so a reading saved or an entry written there is counted.
    val savedCompatibilityCount = remember(showCompatibilityOverlay, showSavedCompatibilityOverlay) {
        runCatching { CompatibilityReportService.loadReports(context).size }.getOrDefault(0)
    }
    val journalEntryCount = remember(showJournalOverlay) {
        runCatching { JournalManager.getEntries(context).size }.getOrDefault(0)
    }

    var showPlacements by rememberSaveable { mutableStateOf(false) }
    val profileScrollState = rememberScrollState()

    val hasActiveProfileOverlay = showAdminPanel ||
        showStreakRoadmap ||
        showSetPartnerScreen ||
        showPrintStudio ||
        showMethodology ||
        showImageCredits ||
        showMakeItMakeSense ||
        selectedPlanet != null ||
        selectedHouse != null ||
        showPlacements ||
        showCompatibilityOverlay ||
        showSavedCompatibilityOverlay ||
        showJournalOverlay

    BackHandler(enabled = hasActiveProfileOverlay) {
        when {
            showSavedCompatibilityOverlay -> showSavedCompatibilityOverlay = false
            showCompatibilityOverlay -> showCompatibilityOverlay = false
            showJournalOverlay -> showJournalOverlay = false
            selectedPlanet != null -> selectedPlanet = null
            selectedHouse != null -> selectedHouse = null
            showMakeItMakeSense -> showMakeItMakeSense = false
            showPrintStudio -> showPrintStudio = false
            showMethodology -> showMethodology = false
            showImageCredits -> showImageCredits = false
            showSetPartnerScreen -> showSetPartnerScreen = false
            showAdminPanel -> showAdminPanel = false
            showStreakRoadmap -> showStreakRoadmap = false
            showPlacements -> showPlacements = false
        }
    }

    // The natal report download from the wheel card and the Library row: the paywall when the
    // report is not owned, otherwise the multi-page PDF straight into Downloads.
    var reportWorking by remember { mutableStateOf(false) }
    val onDownloadReport: () -> Unit = onDownloadReport@{
        haptic.play(HapticFeedbackType.Medium)
        if (!SubscriptionManager.hasNatalChartAccess) {
            SubscriptionManager.showNatalChartUnlock.value = true
            return@onDownloadReport
        }
        val chart = chartData
        if (chart == null || reportWorking) return@onDownloadReport
        reportWorking = true
        coroutineScope.launch {
            val outcome = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    com.orbitara.astrology.utils.NatalReportExport.download(
                        context = context,
                        profile = effectiveUserProfile,
                        chart = chart,
                        chartStyle = selectedChartStyle,
                        latitude = birthCoordinates?.latitude,
                        longitude = birthCoordinates?.longitude,
                    )
                }.getOrNull()
            }
            reportWorking = false
            when (val result = outcome?.result) {
                is com.orbitara.astrology.utils.SaveResult.Saved -> {
                    haptic.play(HapticFeedbackType.Success)
                    android.widget.Toast.makeText(context, "Saved to Downloads", android.widget.Toast.LENGTH_SHORT).show()
                    com.orbitara.astrology.utils.DownloadSaver.open(context, result.uri)
                }
                is com.orbitara.astrology.utils.SaveResult.NeedsShareFallback -> {
                    haptic.play(HapticFeedbackType.Success)
                    com.orbitara.astrology.utils.DownloadSaver.share(context, result.file, title = "Your birth chart report")
                }
                is com.orbitara.astrology.utils.SaveResult.Failed -> {
                    haptic.play(HapticFeedbackType.Error)
                    android.widget.Toast.makeText(context, result.message, android.widget.Toast.LENGTH_LONG).show()
                }
                null -> {
                    haptic.play(HapticFeedbackType.Error)
                    android.widget.Toast.makeText(context, "Your report couldn't be created. Please try again.", android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    // One root for the page and everything drawn over it. The overlays below used to be
    // emitted as loose siblings of this page into the pager, where their stacking was not
    // guaranteed: Compatibility opened *underneath* Profile, so only its constellation showed
    // through and the tap looked dead.
    Box(modifier = modifier.fillMaxSize()) {
    Box(modifier = Modifier.fillMaxSize().background(profileBackgroundBrush())) {
        // The person's own constellation, held in place behind the whole page while it scrolls.
        val skyPlate = remember(sign) {
            com.orbitara.astrology.ui.components.sky.SkyPlate.entries
                .firstOrNull { it.key.equals(sign?.name, ignoreCase = true) }
                ?: com.orbitara.astrology.ui.components.sky.SkyPlate.CASSIOPEIA
        }
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = skyPlate,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.Center,
            intensity = 0.9f,
        )
        com.orbitara.astrology.ui.components.sky.LowerSky(
            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.CASSIOPEIA,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.FooterEnd,
            intensity = 0.4f,
        )
        if (showAdminPanel) {
            AdminPanelScreen(onBack = { showAdminPanel = false }, modifier = Modifier.fillMaxSize())
        } else if (showStreakRoadmap) {
            StreakRoadmapScreen(onClose = { showStreakRoadmap = false }, modifier = Modifier.fillMaxSize())
        } else if (showPrintStudio && chartData != null) {
            val printChart = chartData
            if (printChart != null) {
                ChartPrintStudioSheet(
                    userProfile = userProfile,
                    chart = printChart,
                    chartStyle = selectedChartStyle,
                    latitude = birthCoordinates?.latitude,
                    longitude = birthCoordinates?.longitude,
                    onDismissRequest = { showPrintStudio = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            com.orbitara.astrology.ui.components.OrbitaraPullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = { isRefreshing = true },
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .verticalScroll(profileScrollState),
                ) {
                // ── Large-title header: who this is ──
                val onAvatarTap: () -> Unit = {
                    val now = System.currentTimeMillis()
                    if (now - lastAdminTapTime > 1800L) adminTapCount = 1 else adminTapCount++
                    lastAdminTapTime = now
                    avatarTapJob?.cancel()
                    if (adminTapCount >= 5 && com.orbitara.astrology.utils.AdminAccess.allowed()) {
                        adminTapCount = 0
                        haptic.play(HapticFeedbackType.Success)
                        android.widget.Toast.makeText(context, "Admin Mode Unlocked", android.widget.Toast.LENGTH_SHORT).show()
                        showAdminPanel = true
                    } else {
                        haptic.play(HapticFeedbackType.Selection)
                        if (adminTapCount == 1) {
                            avatarTapJob = avatarTapScope.launch {
                                kotlinx.coroutines.delay(550)
                                if (adminTapCount == 1) {
                                    showAvatarPickerSheet = true
                                    adminTapCount = 0
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .entrance(0, entrance),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        UserAvatarView(
                            avatarId = currentAvatarId,
                            size = 64.dp,
                            userName = effectiveUserProfile.name,
                            borderColor = tc.hairline,
                            onClick = onAvatarTap,
                        )
                        Box(
                            modifier = Modifier
                                .offset(x = 2.dp, y = 2.dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(profileCardColor())
                                .border(0.6.dp, tc.hairline, CircleShape)
                                .pressable(scaleTo = 0.9f) { showAvatarPickerSheet = true },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = OrbitaraIcons.Edit,
                                contentDescription = "Change profile picture",
                                tint = tc.inkSecondary,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = effectiveUserProfile.name.ifBlank { "Add your name" },
                            style = ProfileLargeTitle,
                            color = if (effectiveUserProfile.name.isBlank()) tc.inkMuted else tc.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClickLabel = "Edit name") { showEditNameDialog = true },
                        )
                        Text(
                            text = (if (isPremiumMember) "Orbitara Pro" else "Free plan") +
                                if (currentStreak > 0) " · ${currentStreak}-day streak" else "",
                            style = TodayBody.copy(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium),
                            color = if (isPremiumMember) tc.gold else tc.inkSecondary,
                        )
                    }
                }

                // Sun, Moon and Rising in English, as quiet chips.
                val chips: List<Pair<String, String>> = bigThree?.let { b ->
                    listOfNotNull("Sun" to b.sun, "Moon" to b.moon, b.rising?.let { "Rising" to it })
                } ?: sign?.let { listOf("Sun" to it.name) } ?: emptyList()
                if (chips.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(22.dp))
                    ProfileBigThree(
                        placements = chips,
                        modifier = Modifier.padding(horizontal = 20.dp).entrance(1, entrance),
                        onAsk = { question ->
                            haptic.play(HapticFeedbackType.Light)
                            // Filled in, not sent: the reader decides whether to spend a question.
                            SubscriptionManager.prefillQuestion.value = question
                            onNavigateToAsk()
                        },
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))
                ProfileMembershipCard(
                    isPro = isPremiumMember,
                    modifier = Modifier.padding(horizontal = 16.dp).entrance(2, entrance),
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        if (isPremiumMember) {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW).apply {
                                    data = Uri.parse("https://play.google.com/store/account/subscriptions?package=${context.packageName}")
                                })
                            }
                        } else {
                            SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Profile Insights"))
                        }
                    },
                )

                // ── Natal wheel card ──
                if (sign != null) {
                    ProfileSectionHeader("Your birth chart", modifier = Modifier.padding(top = 32.dp).entrance(2, entrance))
                    val chart = chartData
                    val failure = chartFailure
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .entrance(3, entrance)
                            .clip(RoundedCornerShape(12.dp))
                            .background(profileCardColor())
                            .border(0.6.dp, tc.hairline, RoundedCornerShape(12.dp)),
                    ) {
                        when {
                            chart != null -> {
                                com.orbitara.astrology.ui.natal.NatalChartExplorer(
                                    chart = chart,
                                    birthDate = effectiveUserProfile.birthDateOrNull(),
                                    birthTimeUnknown = effectiveUserProfile.hasUnknownBirthTime(),
                                    onAskOracle = { prompt ->
                                        SubscriptionManager.autoSubmitQuestion.value = prompt
                                        onNavigateToAsk()
                                    },
                                    showStyleToggle = false,
                                    showPlacements = false,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 20.dp),
                                )
                                val openChart = onOpenBirthChart
                                if (openChart != null) {
                                    ProfileCornerIcon(
                                        icon = OrbitaraIcons.Expand,
                                        description = "Open your full birth chart",
                                        modifier = Modifier.align(Alignment.TopEnd).padding(10.dp),
                                        onClick = {
                                            haptic.play(HapticFeedbackType.Light)
                                            openChart()
                                        },
                                    )
                                }
                                ProfileCornerIcon(
                                    icon = OrbitaraIcons.Download,
                                    description = if (SubscriptionManager.hasNatalChartAccess) {
                                        "Download your birth chart report"
                                    } else {
                                        "Get your birth chart report"
                                    },
                                    working = reportWorking,
                                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp),
                                    onClick = onDownloadReport,
                                )
                            }

                            failure != null -> Box(modifier = Modifier.padding(16.dp)) {
                                ChartUnavailableCallout(
                                    failure = failure,
                                    onRetry = {
                                        haptic.play(HapticFeedbackType.Medium)
                                        chartAttempt++
                                    },
                                    onContactSupport = {
                                        haptic.play(HapticFeedbackType.Medium)
                                        showSupportDialog = true
                                    },
                                )
                            }

                            else -> Box(modifier = Modifier.padding(16.dp)) {
                                ChartCastingPlaceholder(phase = chartPhase)
                            }
                        }
                    }
                    if (chart != null && effectiveUserProfile.hasUnknownBirthTime()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Box(modifier = Modifier.padding(horizontal = 16.dp)) { UnknownBirthTimeNotice() }
                    }
                }

                // ── Grouped lists ──
                val savedReports = remember(showCompatibilityOverlay, showSavedCompatibilityOverlay) {
                    CompatibilityReportService.loadReports(context)
                }
                val yourPerson by com.orbitara.astrology.data.partner.YourPerson.current
                Spacer(modifier = Modifier.height(32.dp))
                Column(modifier = Modifier.entrance(4, entrance)) {
                    ProfileGroup(title = "Account") {
                        ProfileRow(
                            title = if (isPremiumMember) "Orbitara Pro" else "Get Orbitara Pro",
icon = OrbitaraIcons.Gem,
                            value = if (isPremiumMember) "Manage" else null,
                            accent = !isPremiumMember,
                            onClick = {
                                haptic.play(HapticFeedbackType.Light)
                                if (isPremiumMember) {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        data = Uri.parse(
                                            "https://play.google.com/store/account/subscriptions" +
                                                "?package=${context.packageName}"
                                        )
                                    }
                                    runCatching { context.startActivity(intent) }
                                } else {
                                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Profile Insights"))
                                }
                            },
                        )
                        // One number: today's Pro questions plus any bought or earned ones.
                        val left = SubscriptionManager.questionsAvailable()
                        ProfileRow(
                            title = "Questions",
                            icon = OrbitaraIcons.Message,
                            value = if (left == 1) "1 left" else "$left left",
                            onClick = { SubscriptionManager.showWalletDialog.value = true },
                        )
                        val unusedCompatibility = SubscriptionManager.compatibilityExtraCredits.intValue
                        if (unusedCompatibility > 0) {
                            ProfileRow(
                                title = "Compatibility reports",
                                icon = OrbitaraIcons.Heart,
                                value = "$unusedCompatibility unused",
                                onClick = { showSavedCompatibilityOverlay = true },
                            )
                        }
                        // Restoring is rarely needed (a reinstall or a new phone), so it lives here,
                        // quietly, rather than on the purchase pages. The result is reported plainly.
                        ProfileRow(
                            title = "Restore purchases",
                            icon = OrbitaraIcons.Refresh,
                            showChevron = false,
                            onClick = {
                                haptic.play(HapticFeedbackType.Light)
                                val billing = SubscriptionManager.billingManager
                                if (billing == null) {
                                    com.orbitara.astrology.ui.components.OrbitaraToastController.showWarning("Google Play isn't available right now")
                                } else {
                                    billing.restorePurchases()
                                    coroutineScope.launch {
                                        val done = withTimeoutOrNull(20_000) {
                                            billing.purchaseState.first { it.surface == null && (it.result is com.orbitara.astrology.data.PurchaseResult.Success || it.result is com.orbitara.astrology.data.PurchaseResult.Error) }
                                        }
                                        when (val r = done?.result) {
                                            is com.orbitara.astrology.data.PurchaseResult.Success ->
                                                com.orbitara.astrology.ui.components.OrbitaraToastController.showSuccess(r.message)
                                            is com.orbitara.astrology.data.PurchaseResult.Error ->
                                                com.orbitara.astrology.ui.components.OrbitaraToastController.showWarning(r.message)
                                            else -> com.orbitara.astrology.ui.components.OrbitaraToastController.showWarning("Google Play didn't answer. Try again in a moment.")
                                        }
                                    }
                                }
                            },
                        )
                        ProfileRow(
                            title = "Invite a friend",
                            icon = OrbitaraIcons.Gift,
                            value = "+${ReferralManager.rewardQuestions} each",
                            onClick = { com.orbitara.astrology.utils.ShareUtils.shareInvite(context) },
                            divider = false,
                        )
                    }

                    ProfileGroup(title = "Library") {
                        ProfileRow(
                            title = "Birth chart report",
                            icon = OrbitaraIcons.Document,
                            value = if (SubscriptionManager.hasNatalChartAccess) "Download" else null,
                            onClick = onDownloadReport,
                        )
                        ProfileRow(
                            title = "Compatibility readings",
                            icon = OrbitaraIcons.Heart,
                            value = if (savedReports.isEmpty()) null else savedReports.size.toString(),
                            // Always the readings hub: start a new reading or reopen an old one.
                            onClick = { showSavedCompatibilityOverlay = true },
                        )
                        ProfileRow(
                            title = "Your 2027",
                            icon = OrbitaraIcons.CalendarDays,
                            value = if (hasForecast2027) "Unlocked" else null,
                            onClick = { SubscriptionManager.showForecast2027Paywall.value = true },
                        )
                        ProfileRow(
                            title = "Your person",
                            icon = OrbitaraIcons.User,
                            value = yourPerson?.name?.takeIf { it.isNotBlank() } ?: "Add",
                            onClick = { com.orbitara.astrology.data.partner.YourPerson.openEditor("profile") },
                        )
                        ProfileRow(
                            title = "Journal",
                            icon = OrbitaraIcons.Book,
                            value = if (journalEntryCount == 0) null else journalEntryCount.toString(),
                            onClick = {
                                val openJournal = onNavigateToJournal
                                if (openJournal != null) openJournal() else showJournalOverlay = true
                            },
                            divider = false,
                        )
                    }

                    ProfileGroup(title = "Days in tune") {
                        ProfileRow(
                            title = "Current streak",
                            icon = OrbitaraIcons.Flame,
                            value = if (currentStreak == 1) "1 day" else "$currentStreak days",
                            onClick = {
                                haptic.play(HapticFeedbackType.Light)
                                showStreakRoadmap = true
                            },
                        )
                        ProfileRow(
                            title = "Longest streak",
                            icon = OrbitaraIcons.Trophy,
                            value = if (longestStreak == 1) "1 day" else "$longestStreak days",
                            showChevron = false,
                            enabled = false,
                            onClick = {},
                            divider = false,
                        )
                    }

                    ProfileGroup(
                        title = "Your chart",
                        footer = if (missingBirthDetails.isEmpty()) "Birth details are locked to keep your chart exact." else null,
                    ) {
                        ProfileRow(
                            title = "Date of birth",
                            icon = OrbitaraIcons.Calendar,
                            value = birthDateText ?: "Add",
                            showChevron = birthDateText == null,
                            trailingLock = birthDateText != null,
                            enabled = birthDateText == null,
                            onClick = { showFixedBirthDetailsAlert = true },
                        )
                        ProfileRow(
                            title = "Birth time",
                            icon = OrbitaraIcons.Clock,
                            value = if (birthTimeKnown) {
                                com.orbitara.astrology.utils.ChartPrintRenderer.formatBirthTime(effectiveUserProfile)
                                    .ifBlank { effectiveUserProfile.birthTime.trim() }
                            } else "Add",
                            showChevron = !birthTimeKnown,
                            trailingLock = birthTimeKnown,
                            enabled = !birthTimeKnown,
                            onClick = { showFixedBirthDetailsAlert = true },
                        )
                        ProfileRow(
                            title = "Birth place",
                            icon = OrbitaraIcons.MapPin,
                            value = effectiveUserProfile.birthPlace.trim().ifEmpty { "Add" },
                            showChevron = effectiveUserProfile.birthPlace.isBlank(),
                            trailingLock = effectiveUserProfile.birthPlace.isNotBlank(),
                            enabled = effectiveUserProfile.birthPlace.isBlank(),
                            onClick = { showFixedBirthDetailsAlert = true },
                            divider = missingBirthDetails.isNotEmpty(),
                        )
                        if (missingBirthDetails.isNotEmpty()) {
                            ProfileRow(
                                title = "Add your ${joinWithAnd(missingBirthDetails)}",
                                icon = OrbitaraIcons.Plus,
                                accent = true,
                                onClick = { showFixedBirthDetailsAlert = true },
                                divider = false,
                            )
                        }
                    }

                    ProfileGroup(title = "Preferences") {
                        ProfileRow(
                            title = "Daily notifications",
                            icon = OrbitaraIcons.Bell,
                            value = when (enabledSlotCount) {
                                0 -> "Off"
                                DailyNotificationManager.SLOTS.size -> "On"
                                else -> "$enabledSlotCount on"
                            },
                            onClick = { showNotificationsDialog = true },
                        )
                        ProfileRow(
                            title = "Dark mode",
                            icon = OrbitaraIcons.Moon,
                            showChevron = false,
                            toggle = tc.isDark,
                            onClick = {
                                haptic.play(HapticFeedbackType.Selection)
                                ThemePreferences.toggleFromUser(context, !tc.isDark)
                            },
                        )
                        ProfileRow(
                            title = "Ask language",
                            icon = OrbitaraIcons.Globe,
                            value = selectedLanguage,
                            onClick = { showLanguageDialog = true },
                            divider = false,
                        )
                    }

                    ProfileGroup(title = "Support") {
                        ProfileRow(title = "Help", icon = OrbitaraIcons.Mail, onClick = { showSupportDialog = true })
                        ProfileRow(title = "How it's calculated", icon = OrbitaraIcons.Compass, onClick = { showMethodology = true })
                        ProfileRow(title = "Terms & privacy", icon = OrbitaraIcons.Shield, onClick = { showPrivacyDialog = true })
                        ProfileRow(title = "Credits", icon = OrbitaraIcons.Info, onClick = { showImageCredits = true }, divider = false)
                    }

                    ProfileGroup(title = null) {
                        ProfileRow(
                            title = "Log out",
                            showChevron = false,
                            onClick = { showLogoutConfirm = true },
                        )
                        ProfileRow(
                            title = "Delete account",
                            destructive = true,
                            showChevron = false,
                            onClick = { showDeleteAccountConfirm = true },
                            divider = false,
                        )
                    }
                }
                if (showMethodology) {
                    CalculationMethodologySheet(onDismiss = { showMethodology = false })
                }
                if (showImageCredits) {
                    ImageCreditsSheet(onDismiss = { showImageCredits = false })
                }

                // Clears the floating tab bar and the system navigation bar.
                Spacer(modifier = Modifier.navigationBarsPadding().height(112.dp))
            }
            }
            // The floating tab bar sits over the list. Without a fade the last rows slide
            // under it edge to edge; iOS dims what passes beneath a bar.
            val page = profilePageColor()
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .height(96.dp)
                    .background(Brush.verticalGradient(listOf(page.copy(alpha = 0f), page.copy(alpha = 0.92f)))),
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsBottomHeight(WindowInsets.navigationBars)
                    .background(page.copy(alpha = 0.92f)),
            )
        }
    }

    // ── 1. BIRTH DETAILS EDITOR ──
    //
    // This row used to open an alert titled "Birth Details Are Fixed", explaining that the
    // date could not be changed "to preserve cosmic chart alignment". That reasoning does not
    // survive contact with how the app works: the chart is recomputed from the stored values
    // on demand and cached under a hash of exactly those values (see ChartCacheManager), so
    // correcting them produces a correct chart — the cache key changes and the old entry is
    // simply never hit again.
    //
    // What the dialog actually protected was a data-entry mistake. Onboarding auto-advances
    // the moment a gender is tapped, hides its progress bar on some steps, and asks for the
    // birth date on screen six of fourteen. Typos happen there, and a typo in the birth date
    // is not a cosmetic defect — it silently invalidates every reading, every transit and
    // every compatibility score the user will ever see, and the only remedy on offer was to
    // delete the account and start over.
    //
    // The warning is kept, because a *casual* change is worth discouraging: recomputing
    // invalidates cached readings and the natal chart PDF. It is now a warning attached to
    // an action, rather than a refusal.
    if (showFixedBirthDetailsAlert) {
        BirthDetailsEditorDialog(
            userProfile = effectiveUserProfile,
            onDismiss = { showFixedBirthDetailsAlert = false },
            onSave = { day, month, year, time, place ->
                val newZodiac = if (month in 1..12 && day in 1..31) {
                    com.orbitara.astrology.data.getZodiacByMonth(month, day)
                } else null
                // Fills only what was missing. A value already given is never replaced.
                val current = effectiveUserProfile
                val dateMissing = current.birthDay !in 1..31 || current.birthMonth !in 1..12 ||
                    current.birthYear.isBlank()
                val updated = current.copy(
                    birthDay = if (dateMissing) day else current.birthDay,
                    birthMonth = if (dateMissing) month else current.birthMonth,
                    birthYear = if (dateMissing) year else current.birthYear,
                    birthTime = current.birthTime.ifBlank { time },
                    birthPlace = current.birthPlace.ifBlank { place },
                    zodiacSign = if (dateMissing) newZodiac else current.zodiacSign,
                )
                localProfile = updated
                UserManager.saveProfile(context, updated)
                AnalyticsManager.logFeatureUsed("birth_details_corrected")
                showFixedBirthDetailsAlert = false
                birthDetailsSavedNotice = true
            }
        )
    }

    // Confirmation that the correction landed, and that readings will refresh.
    if (birthDetailsSavedNotice) {
        AlertDialog(
            onDismissRequest = { birthDetailsSavedNotice = false },
            containerColor = pSheet,
            title = { Text("Birth details updated", color = pInk, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Your birth details have been updated. Your chart and daily horoscope have been refreshed.",
                    color = pInk2,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { birthDetailsSavedNotice = false }) {
                    Text("Done", color = pGold, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showEditNameDialog) {
        var editedName by remember(effectiveUserProfile.name) { mutableStateOf(effectiveUserProfile.name) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = pSheet,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "Your name",
                    color = pInk,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column {
                    Text(
                        text = "Your name is used for your charts, relationship readings, and daily horoscope.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = pInk2,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { editedName = it.take(30) },
                        singleLine = true,
                        placeholder = { Text("Your name", color = pInk3) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = pInk,
                            unfocusedTextColor = pInk,
                            focusedBorderColor = pGold,
                            unfocusedBorderColor = pHair,
                            cursorColor = pGold,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = editedName.trim()
                        if (trimmed.isNotEmpty() && trimmed != effectiveUserProfile.name) {
                            val updated = effectiveUserProfile.copy(name = trimmed)
                            localProfile = updated
                            UserManager.saveProfile(context, updated)
                            AnalyticsManager.logFeatureUsed("name_updated")
                        }
                        showEditNameDialog = false
                    }
                ) {
                    Text("Save", color = pGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = pInk2)
                }
            }
        )
    }

    // ── 1.5 CELESTIAL AVATAR PICKER SHEET ──
    if (showAvatarPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAvatarPickerSheet = false },
            containerColor = pSheet,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = 10.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(pHair)
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 36.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Choose a portrait",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = pInk
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "This picture appears on your profile.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = pInk2,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = { showAvatarPickerSheet = false }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = pInk2
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))

                val effectiveAvatarId = currentAvatarId.ifEmpty {
                    com.orbitara.astrology.data.AvatarCatalog.getRandomAvatarId(userProfile.gender)
                }

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(com.orbitara.astrology.data.AvatarCatalog.allAvatars) { avatar ->
                        val isSelected = effectiveAvatarId == avatar.id
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    haptic.play(HapticFeedbackType.Selection)
                                    com.orbitara.astrology.data.UserManager.updateAvatarId(context, avatar.id)
                                    currentAvatarId = avatar.id
                                    showAvatarPickerSheet = false
                                }
                                .padding(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 0.8.dp,
                                        color = if (isSelected) pGold else pHair,
                                        shape = CircleShape
                                    )
                            ) {
                                Image(
                                    painter = painterResource(id = avatar.drawableRes),
                                    contentDescription = avatar.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(pGold),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            tint = Color.Black,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = avatar.title,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                color = if (isSelected) pGold else pInk2,
                                maxLines = 1,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }
    }

    // ── 2. NOTIFICATIONS DIALOG ──
    //
    // This dialog previously held two switches — "Daily Horoscopes" and "Planetary
    // Transits" — backed by `var x by remember { mutableStateOf(true) }` and nothing else.
    // They persisted nothing, were read by nothing, and cancelled no alarm. A user who
    // turned notifications off watched the switch move and then kept receiving all five

    // daily pushes. A control that visibly does nothing is worse than no control: it spends
    // the user's trust and then leaves them with no remaining option but the OS-level mute,
    // which takes the 9pm streak warning with it.
    //
    // These switches are real: each writes a preference and immediately schedules or cancels
    // that slot's alarm. Per-slot rather than all-or-nothing, because the interruption budget
    // is five a day and the reader who dislikes the 5.30pm nudge should not have to silence
    // the morning reading to escape it.
    if (showNotificationsDialog) {
        NotificationSettingsSheet(
            onDismissRequest = { showNotificationsDialog = false }
        )
    }


    // ── 3. LANGUAGE DIALOG & CONFIRMATION ──
    if (showLanguageDialog) {
        val languages = listOf("English", "Hinglish", "Hindi", "Spanish", "French", "German", "Portuguese")
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = pSheet,
            title = { Text("Select Language", color = pInk, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Your readings and answers will be written in the language you pick. Menus stay in English.",
                        style = MaterialTheme.typography.bodySmall,
                        color = pInk2,
                        fontSize = 13.sp,
                        lineHeight = 16.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    languages.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptic.play(HapticFeedbackType.Light)
                                    showLanguageDialog = false
                                    if (lang != selectedLanguage) {
                                        pendingLanguageToConfirm = lang
                                    }
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(lang, color = pInk)
                            if (selectedLanguage == lang) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = pGold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text("Close", color = pInk2)
                }
            }
        )
    }

    pendingLanguageToConfirm?.let { newLang ->
        AlertDialog(
            onDismissRequest = { pendingLanguageToConfirm = null },
            containerColor = pSheet,
            title = { Text("Confirm Language Change", color = pInk, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Ask answers and their follow-up questions will be in $newLang. Everything else in Orbitara stays in English.",
                    color = pInk2,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptic.play(HapticFeedbackType.Success)
                        selectedLanguage = newLang
                        UserManager.setSelectedLanguage(context, newLang)
                        pendingLanguageToConfirm = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = pGold)
                ) {
                    Text("Confirm $newLang", color = Color(0xFF0F1014), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLanguageToConfirm = null }) {
                    Text("Cancel", color = pInk2)
                }
            }
        )
    }

    // ── 4. HELP & SUPPORT DIALOG ──
    if (showSupportDialog) {
        AlertDialog(
            onDismissRequest = { showSupportDialog = false },
            containerColor = pSheet,
            title = { Text("Help & Support", color = pInk, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Need help with your readings, questions, or account?", color = pInk2, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Contact our support team directly:", color = pInk, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:support@myorbitara.app")
                                putExtra(Intent.EXTRA_SUBJECT, "Orbitara Support Request - ${userProfile.name}")
                            }
                            val opened = runCatching { context.startActivity(intent) }.isSuccess
                            if (!opened) {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Orbitara support", "support@myorbitara.app"))
                                android.widget.Toast.makeText(context, "No email app found. Address copied.", android.widget.Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = pGold)
                    ) {
                        Icon(OrbitaraIcons.Mail, contentDescription = null, tint = Color(0xFF0F1014), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Email support@myorbitara.app", color = Color(0xFF0F1014), fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSupportDialog = false }) {
                    Text("Close", color = pInk2)
                }
            }
        )
    }

    // ── MAKE IT MAKE SENSE DECODED SHEET ──
    if (showMakeItMakeSense) {
        com.orbitara.astrology.ui.components.MakeItMakeSenseSheet(
            chartData = chartData,
            onDismiss = { showMakeItMakeSense = false }
        )
    }

    // ── 5. TERMS & PRIVACY ──
    //
    // The same sheet the paywalls link to, rather than a second copy of the policy text.
    //
    // The wording used to live inline here, in an AlertDialog, and that is the only reason the
    // purchase surfaces had no Terms link at all: adding one would have meant pasting these two
    // paragraphs into three more files, and three divergent copies of a policy statement is worse
    // than none. It now also covers billing terms, which a purchase surface has to disclose and
    // which this dialog never mentioned.
    if (showPrivacyDialog) {
        TermsAndPrivacySheet(
            palette = PaywallPalette.Pro,
            onDismiss = { showPrivacyDialog = false },
        )
    }

    // ── 6. REAL WORKING LOGOUT CONFIRMATION DIALOG ──
    if (showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = { showLogoutConfirm = false },
            containerColor = pSheet,
            title = { Text("Log Out", color = pInk, fontWeight = FontWeight.Bold) },
            text = {
                Text("Are you sure you want to log out of your Orbitara account?", color = pInk2)
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptic.play(HapticFeedbackType.Warning)
                        showLogoutConfirm = false
                        coroutineScope.launch {
                            AuthManager.logout(context)
                            onLogout()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DestructiveRed)
                ) {
                    Text("Log Out", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Cancel", color = pInk2)
                }
            }
        )
    }

    // ── 7. DELETE ACCOUNT ──
    // Names what actually goes, and says plainly that it cannot be undone. A vague
    // "are you sure?" on an irreversible action is how people delete things by accident.
    if (showDeleteAccountConfirm) {
        AlertDialog(
            onDismissRequest = { if (!isDeletingAccount) showDeleteAccountConfirm = false },
            containerColor = pSheet,
            title = { Text("Delete Account", color = pInk, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "This permanently deletes your Orbitara account, your birth " +
                            "details and natal chart, your saved readings and journal, and " +
                            "your cloud backup. It cannot be undone.",
                        color = pInk2,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 20.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Any active subscription is billed by Google Play and is not " +
                            "cancelled by this. Cancel it in the Play Store to stop renewals.",
                        color = pInk3,
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 16.sp,
                    )
                    deleteAccountError?.let { message ->
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = message,
                            color = DestructiveRed,
                            style = MaterialTheme.typography.bodySmall,
                            lineHeight = 16.sp,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        haptic.play(HapticFeedbackType.Warning)
                        isDeletingAccount = true
                        deleteAccountError = null
                        coroutineScope.launch {
                            when (val result = AuthManager.deleteAccount(context)) {
                                is DeleteAccountResult.Success -> {
                                    // Straight back to onboarding: there is no account left
                                    // for this screen to describe.
                                    (context as? Activity)?.recreate()
                                }
                                is DeleteAccountResult.RequiresRecentLogin -> {
                                    isDeletingAccount = false
                                    deleteAccountError = "For your security, please log out, " +
                                        "sign in again, and then delete your account."
                                }
                                is DeleteAccountResult.Error -> {
                                    isDeletingAccount = false
                                    deleteAccountError = result.message
                                }
                            }
                        }
                    },
                    enabled = !isDeletingAccount,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DestructiveRed,
                        disabledContainerColor = DestructiveRed.copy(alpha = 0.7f)
                    )
                ) {
                    if (isDeletingAccount) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = Color.White,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Delete Forever", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteAccountConfirm = false },
                    enabled = !isDeletingAccount,
                ) {
                    Text("Cancel", color = pInk2)
                }
            }
        )
    }

        if (showSetPartnerScreen) {
            // A sibling drawn over Profile: it has to claim taps on its blank areas, or they
            // reach the Profile rows underneath.
            Box(modifier = Modifier.fillMaxSize().blockTouchesBelow()) {
                SetPartnerScreen(
                    onNavigateBack = { showSetPartnerScreen = false },
                    onPartnerLockedIn = {
                        partnerRefreshTrigger++
                        showSetPartnerScreen = false
                    }
                )
            }
        }

        AnimatedVisibility(
            visible = showCompatibilityOverlay,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
        ) {
            // ExploreToolPage blocks touches to the page underneath on its own.
            ExploreToolPage(title = "Compatibility", onClose = {
                showCompatibilityOverlay = false
                reopenCompatibilityReading = null
            }) {
                CompatibilityMatcher(
                    userProfile = effectiveUserProfile,
                    onNavigateToAsk = {
                        showCompatibilityOverlay = false
                        onNavigateToAsk()
                    },
                    initialSaved = reopenCompatibilityReading,
                )
            }
        }

        AnimatedVisibility(
            visible = showSavedCompatibilityOverlay,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
        ) {
            SavedCompatibilityScreen(
                userProfile = effectiveUserProfile,
                onClose = { showSavedCompatibilityOverlay = false },
                onAddNewReading = {
                    reopenCompatibilityReading = null
                    showSavedCompatibilityOverlay = false
                    showCompatibilityOverlay = true
                },
                onOpenReading = { saved ->
                    reopenCompatibilityReading = saved
                    showSavedCompatibilityOverlay = false
                    showCompatibilityOverlay = true
                },
            )
        }

        AnimatedVisibility(
            visible = showJournalOverlay,
            enter = slideInVertically(initialOffsetY = { it / 8 }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 8 }) + fadeOut(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OrbitaraTheme.colors.canvas)
                    .blockTouchesBelow()
            ) {
                JournalScreen(
                    onNavigateBack = { showJournalOverlay = false },
                    onNavigateToAsk = {
                        showJournalOverlay = false
                        onNavigateToAsk()
                    },
                )
            }
        }

        // Planet Detail Modal Bottom Sheet
        selectedPlanet?.let { planet ->
            val chart = chartData
            if (chart != null) {
                ModalBottomSheet(
                    onDismissRequest = { selectedPlanet = null },
                    containerColor = pSheet,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    dragHandle = null
                ) {
                    PlanetPlacementSheet(
                        planet = planet,
                        onAskOracle = { prompt ->
                            selectedPlanet = null
                            SubscriptionManager.autoSubmitQuestion.value = prompt
                            onNavigateToAsk()
                        },
                        onDismiss = { selectedPlanet = null },
                        // Profile's chart is the sidereal kundali chart.
                        vedic = true,
                    )
                }
            }
        }

        // House Detail Modal Bottom Sheet
        selectedHouse?.let { house ->
            val isPro = SubscriptionManager.isProUser.value || SubscriptionManager.hasNatalChartAccess
            if (!com.orbitara.astrology.ui.natal.ChartAccess.houseOpen(house, isPro)) {
                LaunchedEffect(house) {
                    selectedHouse = null
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("House $house Analysis"))
                }
            } else {
                val chart = chartData
                if (chart != null) {
                    val plottedPlanets = remember(chart) { chart.plottableBodies() }
                    val planetsInHouse = remember(plottedPlanets, house) {
                        plottedPlanets.filter { it.house == house }
                    }
                    ModalBottomSheet(
                        onDismissRequest = { selectedHouse = null },
                        containerColor = pSheet,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                        dragHandle = null
                    ) {
                        HousePlacementSheet(
                            house = house,
                            planetsInHouse = planetsInHouse,
                            onSelectPlanet = {
                                selectedHouse = null
                                selectedPlanet = it
                            },
                            onAskOracle = { prompt ->
                                selectedHouse = null
                                SubscriptionManager.autoSubmitQuestion.value = prompt
                                onNavigateToAsk()
                            },
                            onDismiss = { selectedHouse = null }
                        )
                    }
                }
            }
        }
    }
    }

/**
 * Shown in place of the chart while the cast is in flight.
 *
 * ### Why this is not a spinner
 *
 * It was: a 24dp `CircularProgressIndicator` and the words "Casting your chart", held for the
 * entire duration of a Firestore read, a geocode and a metered ephemeris call in series. On a
 * cold start over mobile data that is several seconds of an indeterminate spinner, which is
 * indistinguishable from a hang — and the natal chart is a paid product, so a user who concludes
 * it has stalled is a user who leaves before seeing what they bought.
 *
 * What replaces it does two things a spinner cannot. It **reserves the chart's own geometry**, so
 * the wheel arrives into the space it already occupies rather than making the card jump. And it
 * **names the step actually running**, from [NatalChartPhase] — a real boundary in
 * `getNatalChart`, not a timer. The steps are listed in order with the current one lit, so
 * progress is visible without claiming a percentage none of the three steps can supply.
 *
 * If the cast resolves from cache in ten milliseconds this is on screen for one frame. Nothing
 * is delayed to make the sequence legible; a loading state that outlives its work is a worse lie
 * than a spinner.
 */
@Composable
private fun ChartCastingPlaceholder(phase: NatalChartPhase) {
    val motion = LocalMotionPreferences.current

    // The ring sweeps only if ambient motion is allowed. Gated at the transition's creation, not
    // on its value: a created-and-ignored infinite transition invalidates its scope every frame
    // for as long as the screen lives.
    val sweep = if (motion.allowAmbientMotion) {
        val transition = rememberInfiniteTransition(label = "chart_casting")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "sweep",
        ).value
    } else {
        0f
    }

    val steps = listOf(
        NatalChartPhase.CheckingSaved to "Checking your saved chart",
        NatalChartPhase.LocatingBirthPlace to "Placing your birth location",
        NatalChartPhase.CalculatingPositions to "Calculating planetary positions",
    )
    val currentIndex = steps.indexOfFirst { it.first == phase }.coerceAtLeast(0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            // The height the chart will occupy, so nothing reflows when it lands.
            .height(220.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // An empty chart frame: the rings and cusps of the wheel, with no placements on them.
        // Deliberately empty — this app deleted a function that invented a whole kundali from the
        // sun sign, and a loading state that drew plausible planets would be the same mistake in
        // a smaller place.
        val castGold = pGold
        Canvas(modifier = Modifier.size(104.dp)) {
            val centre = Offset(size.width / 2f, size.height / 2f)
            val outer = size.minDimension / 2f

            drawCircle(
                color = castGold.copy(alpha = 0.22f),
                radius = outer,
                center = centre,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = castGold.copy(alpha = 0.12f),
                radius = outer * 0.68f,
                center = centre,
                style = Stroke(width = 1.dp.toPx()),
            )
            for (i in 0 until 12) {
                val angle = Math.toRadians(i * 30.0)
                drawLine(
                    color = castGold.copy(alpha = 0.10f),
                    start = Offset(
                        centre.x + outer * 0.68f * cos(angle).toFloat(),
                        centre.y + outer * 0.68f * sin(angle).toFloat(),
                    ),
                    end = Offset(
                        centre.x + outer * cos(angle).toFloat(),
                        centre.y + outer * sin(angle).toFloat(),
                    ),
                    strokeWidth = 0.8.dp.toPx(),
                )
            }
            // One bright arc travelling the outer ring: the only moving part, and it reads as
            // work in progress without implying a fraction complete.
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(
                        Color.Transparent,
                        Color.Transparent,
                        castGold.copy(alpha = 0.85f),
                    ),
                    center = centre,
                ),
                startAngle = sweep,
                sweepAngle = 84f,
                useCenter = false,
                topLeft = Offset(centre.x - outer, centre.y - outer),
                size = androidx.compose.ui.geometry.Size(outer * 2, outer * 2),
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }

        Spacer(modifier = Modifier.height(CosmicSpacing.Medium.dp))

        steps.forEachIndexed { index, (_, label) ->
            val done = index < currentIndex
            val active = index == currentIndex
            Row(
                modifier = Modifier.padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                done -> pGold.copy(alpha = 0.55f)
                                active -> pGold
                                else -> LabelQuaternary
                            }
                        )
                )
                Spacer(modifier = Modifier.width(CosmicSpacing.XSmall.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        active -> pInk
                        done -> pInk2
                        else -> pInk3
                    },
                )
            }
        }
    }
}

/**
 * Shown in place of the chart when it could not be cast.
 *
 * This exists so the screen has somewhere honest to go. The alternative it replaced was
 * `generateFallbackNatalChartData`, which answered every failure with an invented kundali
 * built from the sun sign — the user could not tell the difference, and neither could the
 * print and share paths downstream.
 *
 * The copy is split by cause because the cause determines what the user can do. A
 * transient service failure is worth retrying; birth details that cannot produce a chart
 * are not, and since birth details are immutable after onboarding, support is the only
 * real route.
 */
@Composable
private fun ChartUnavailableCallout(
    failure: NatalChartResult,
    onRetry: () -> Unit,
    onContactSupport: () -> Unit,
) {
    val (headline, detail) = when (failure) {
        is NatalChartResult.IncompleteBirthData ->
            "We need your full birth details" to
                "A natal chart is cast from an exact date and place of birth. Yours are " +
                    "incomplete, so there is nothing we can calculate honestly. Support " +
                    "can correct them for you."

        is NatalChartResult.UnresolvedBirthPlace ->
            "We could not locate your birth place" to
                "Your houses and ascendant are calculated from the coordinates of the " +
                    "place you were born. We would rather show you nothing than cast your " +
                    "chart for the wrong city."

        else ->
            "Your chart could not be calculated" to
                "We could not connect to the planetary calculation service. Nothing is lost — your birth " +
                    "details are saved, and the chart will be cast as soon as connection is restored."
    }

    val retryable = failure !is NatalChartResult.IncompleteBirthData
    val icon = if (failure is NatalChartResult.ServiceUnavailable) {
        Icons.Rounded.CloudOff
    } else {
        Icons.Rounded.ErrorOutline
    }
    val shape = RoundedCornerShape(CosmicRadius.Large.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardBackground)
            .border(1.dp, pGold.copy(alpha = 0.25f), shape)
            .padding(CosmicSpacing.Medium.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = pGold,
            modifier = Modifier.size(CosmicIconSize.Large.dp),
        )
        Spacer(modifier = Modifier.height(CosmicSpacing.Small.dp))
        Text(
            text = headline,
            style = MaterialTheme.typography.titleSmall,
            color = pInk,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = pInk2,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(CosmicSpacing.Medium.dp))
        if (retryable) {
            GoldenButton(text = "Try again", onClick = onRetry)
            Spacer(modifier = Modifier.height(CosmicSpacing.XSmall.dp))
        }
        TextButton(onClick = onContactSupport) {
            Text(
                text = "Contact support",
                style = MaterialTheme.typography.labelMedium,
                color = pGold,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

/**
 * The noon-chart disclosure, shown under a chart cast without a known birth time.
 */
@Composable
private fun UnknownBirthTimeNotice() {
    val shape = RoundedCornerShape(CosmicRadius.Medium.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(pGold.copy(alpha = 0.07f))
            .padding(horizontal = CosmicSpacing.Small.dp, vertical = CosmicSpacing.XSmall.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = pGold,
            modifier = Modifier.size(CosmicIconSize.XSmall.dp),
        )
        Spacer(modifier = Modifier.width(CosmicSpacing.XSmall.dp))
        Text(
            text = "Cast for 12:00, as no birth time was recorded. Your sign placements " +
                "are exact; your ascendant and houses are approximate.",
            style = MaterialTheme.typography.bodySmall,
            color = pInk2,
            lineHeight = 16.sp,
        )
    }
}


private fun android.content.Context.findActivity(): android.app.Activity? {
    var currentContext = this
    while (currentContext is android.content.ContextWrapper) {
        if (currentContext is android.app.Activity) {
            return currentContext
        }
        currentContext = currentContext.baseContext
    }
    return null
}

/**
 * Lets the reader correct the birth details every reading is derived from.
 *
 * ## Validation
 *
 * Save is blocked until the date is genuinely valid, not merely non-empty. The check uses
 * [java.time.LocalDate.of], which rejects 31 February and 29 February in a common year —
 * both of which a range check on day and month would happily accept, producing a profile
 * that looks fine and yields no zodiac sign. That state is exactly what left the Home tab
 * blank before it was given a recovery screen.
 *
 * Time and place stay optional, matching onboarding, which allows both to be skipped. An
 * empty time is handled downstream by the documented noon fallback and the notice that
 * explains it, so requiring one here would be stricter than the app itself.
 */
@Composable
private fun BirthDetailsEditorDialog(
    userProfile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (day: Int, month: Int, year: String, time: String, place: String) -> Unit,
) {
    var day by remember { mutableStateOf(userProfile.birthDay.takeIf { it > 0 }?.toString() ?: "") }
    var month by remember { mutableStateOf(userProfile.birthMonth.takeIf { it > 0 }?.toString() ?: "") }
    var year by remember { mutableStateOf(userProfile.birthYear) }
    var time by remember { mutableStateOf(userProfile.birthTime) }
    var place by remember { mutableStateOf(userProfile.birthPlace) }

    val dayInt = day.toIntOrNull() ?: 0
    val monthInt = month.toIntOrNull() ?: 0
    val rawYearInt = year.toIntOrNull() ?: 0
    val fullYearInt = if (rawYearInt in 20..99 && year.length <= 2) 1900 + rawYearInt
        else if (rawYearInt in 0..19 && year.length == 2) 2000 + rawYearInt
        else rawYearInt

    // A real calendar date, not three numbers in plausible ranges.
    val isDateValid = remember(dayInt, monthInt, fullYearInt) {
        if (fullYearInt < 1900 || fullYearInt > java.time.LocalDate.now().year) {
            false
        } else {
            try {
                java.time.LocalDate.of(fullYearInt, monthInt, dayInt)
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pSheet,
        title = { Text("Edit birth details", color = pInk, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "These are the values your whole chart is calculated from. " +
                        "Correcting them recalculates your chart and clears cached readings.",
                    color = pInk2,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 18.sp,
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "DATE OF BIRTH",
                    style = MaterialTheme.typography.labelSmall,
                    color = pInk2,
                    letterSpacing = 1.sp,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = day,
                        onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) day = it },
                        label = { Text("Day") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = month,
                        onValueChange = { if (it.length <= 2 && it.all(Char::isDigit)) month = it },
                        label = { Text("Month") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = year,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) year = it },
                        label = { Text("Year") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1.3f),
                    )
                }

                // Says which value is wrong rather than only disabling the button.
                if (day.isNotEmpty() && month.isNotEmpty() && year.isNotEmpty() && !isDateValid) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "That is not a real date. Check the day, month, and year.",
                        style = MaterialTheme.typography.labelSmall,
                        color = DestructiveRed,
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text("Birth time (HH:mm, optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Leave empty if you do not know it. Noon is assumed, which keeps " +
                        "planets accurate but makes the ascendant approximate.",
                    style = MaterialTheme.typography.labelSmall,
                    color = pInk3,
                    lineHeight = 15.sp,
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = place,
                    onValueChange = { place = it },
                    label = { Text("Birth place") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = isDateValid,
                onClick = { onSave(dayInt, monthInt, fullYearInt.toString(), time.trim(), place.trim()) }
            ) {
                Text(
                    text = "Save",
                    color = if (isDateValid) pGold else LabelQuaternary,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = pInk2)
            }
        }
    )
}

/**
 * Clean, high-contrast astrological placements list matching modern editorial apps.
 */
@Composable
private fun PlacementsListDetailedView(
    natalChart: NatalChartData,
    onSelectPlanet: (PlanetPosition?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bodies = remember(natalChart) { natalChart.plottableBodies() }
    val ascendant = remember(natalChart) { natalChart.ascendant }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (ascendant.isNotBlank()) {
            // No detail sheet exists for the ascendant, so this row is informational only.
            SignRowItem(
                role = "Ascendant",
                glyph = "AC",
                signName = ascendant,
                details = "Rising sign · 1st house",
                onClick = null
            )
        }

        bodies.forEach { planet ->
            SignRowItem(
                role = planet.name.lowercase().replaceFirstChar { it.uppercase() },
                glyph = getPlanetSymbol(planet.name),
                signName = planet.rasiName,
                details = "${planet.house}th house" + if (planet.degree.isNotBlank()) " · ${planet.degree}" else "",
                onClick = { onSelectPlanet(planet) }
            )
        }
    }
}

@Composable
private fun SignRowItem(
    role: String,
    glyph: String,
    signName: String,
    details: String,
    onClick: (() -> Unit)?,
) {
    val isDark = OrbitaraTheme.colors.isDark
    val cardBg = OrbitaraTheme.colors.card
    val cardBorder = if (isDark) Color(0x28C8A96E) else Color(0x359A7B38)
    val goldColor = OrbitaraTheme.colors.accentGold
    val textColor = OrbitaraTheme.colors.textPrimary
    val subtextColor = OrbitaraTheme.colors.textSecondary

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(cardBg)
            .border(0.8.dp, cardBorder, RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(goldColor.copy(alpha = if (isDark) 0.12f else 0.08f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = glyph,
                        fontSize = 15.sp,
                        color = goldColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Column {
                    Text(
                        text = role,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 13.sp,
                        color = textColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = details,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 12.sp,
                        color = subtextColor
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = signName,
                    style = androidx.compose.ui.text.TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = goldColor
                    )
                )
                if (onClick != null) {
                    Text(
                        text = "›",
                        fontSize = 16.sp,
                        color = subtextColor
                    )
                }
            }
        }
    }
}

private fun getPlanetSymbol(name: String): String = when (name.lowercase().trim()) {
    "sun" -> "☉"
    "moon" -> "☽"
    "mercury" -> "☿"
    "venus" -> "♀"
    "mars" -> "♂"
    "jupiter" -> "♃"
    "saturn" -> "♄"
    "uranus" -> "♅"
    "neptune" -> "♆"
    "pluto" -> "♇"
    "chiron" -> "⚷"
    "northnode", "rahu" -> "☊"
    "southnode", "ketu" -> "☋"
    else -> "•"
}

/**
 * A Profile section title: serif, with an optional one-line caption and a hairline under it.
 * The rows that follow carry their own hairlines, so a section reads as a ruled list rather
 * than a stack of boxes.
 */
// ── iOS-style building blocks ────────────────────────────────────────────────────────────

// Theme-aware stand-ins for the fixed dark-palette constants the dialogs used to be painted
// with. Those were dark in light mode too, so every alert on this screen was a black box on
// a linen page.
private val pInk: Color @Composable get() = rememberTodayColors().ink
private val pInk2: Color @Composable get() = rememberTodayColors().inkSecondary
private val pInk3: Color @Composable get() = rememberTodayColors().inkMuted
private val pGold: Color @Composable get() = rememberTodayColors().gold
private val pHair: Color @Composable get() = rememberTodayColors().hairline
private val pSheet: Color @Composable get() = if (OrbitaraTheme.colors.isDark) Color(0xFF1C1C23) else Color(0xFFFFFFFF)

/** The grouped-list page colour, also used for the fade behind the floating tab bar. */
@Composable
private fun profilePageColor(): Color =
    if (OrbitaraTheme.colors.isDark) Color(0xFF0B0B10) else Color(0xFFF6F3EE)

/** 34sp bold large title, the iOS navigation large-title size. */
private val ProfileLargeTitle: androidx.compose.ui.text.TextStyle
    get() = TodayBody.copy(fontSize = 34.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.2.sp)

/**
 * The page background, painted behind the whole scroll so the screen never ends in a flat
 * void: a soft night gradient in dark mode, warm grouped-list linen in light mode.
 */
@Composable
private fun profileBackgroundBrush(): Brush {
    val dark = OrbitaraTheme.colors.isDark
    val page = profilePageColor()
    return remember(dark, page) {
        if (dark) Brush.verticalGradient(0f to Color(0xFF14131B), 0.35f to page, 1f to page)
        else Brush.verticalGradient(0f to Color(0xFFFBF8F3), 0.35f to page, 1f to page)
    }
}

/** Grouped-cell fill: opaque, one step above the background in both themes. */
@Composable
private fun profileCardColor(): Color =
    if (OrbitaraTheme.colors.isDark) Color(0xFF17171E) else Color(0xFFFFFFFF)

@Composable
private fun ProfileSectionHeader(text: String, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Text(
        text = text.uppercase(),
        style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Normal, letterSpacing = 0.4.sp),
        color = c.inkSecondary,
        modifier = modifier.padding(start = 32.dp, end = 32.dp, bottom = 8.dp),
    )
}

/** A small circular icon button pinned to a corner of the wheel card. */
@Composable
private fun ProfileCornerIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    working: Boolean = false,
) {
    val c = rememberTodayColors()
    Box(
        modifier = modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(c.ink.copy(alpha = if (c.isDark) 0.08f else 0.05f))
            .pressable(scaleTo = 0.9f, onClick = { if (!working) onClick() })
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (working) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 1.6.dp, color = c.inkSecondary)
        } else {
            Icon(imageVector = icon, contentDescription = null, tint = c.inkSecondary, modifier = Modifier.size(17.dp))
        }
    }
}

/**
 * An iOS-style grouped list: an uppercase 13sp header above one rounded card, rows inside
 * separated by inset hairlines, and an optional footnote under it.
 */
@Composable
private fun ProfileGroup(
    title: String?,
    footer: String? = null,
    content: @Composable () -> Unit,
) {
    val c = rememberTodayColors()
    Column(modifier = Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
        if (title != null) ProfileSectionHeader(title)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(profileCardColor())
                .border(0.6.dp, c.hairline, RoundedCornerShape(12.dp)),
        ) {
            content()
        }
        if (footer != null) {
            Text(
                text = footer,
                style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = c.inkMuted,
                modifier = Modifier.padding(start = 32.dp, end = 32.dp, top = 8.dp),
            )
        }
    }
}

/**
 * One row inside a [ProfileGroup]: 17sp title, an optional value on the right, a chevron
 * when the row leads somewhere (or a lock when it is read-only), and an inset hairline
 * under it unless it is the last row.
 */
@Composable
private fun ProfileRow(
    title: String,
    onClick: () -> Unit,
    value: String? = null,
    subtitle: String? = null,
    destructive: Boolean = false,
    showChevron: Boolean = true,
    enabled: Boolean = true,
    accent: Boolean = false,
    divider: Boolean = true,
    trailingLock: Boolean = false,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    toggle: Boolean? = null,
) {
    val c = rememberTodayColors()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = enabled, onClick = onClick)
                .heightIn(min = 52.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                // The iOS Settings tile, in the brand's one accent rather than a rainbow.
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            when {
                                destructive -> DestructiveRed.copy(alpha = 0.14f)
                                else -> c.gold.copy(alpha = if (c.isDark) 0.16f else 0.13f)
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (destructive) DestructiveRed else c.gold,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(modifier = Modifier.width(14.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = TodayBody.copy(
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        fontWeight = if (accent) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = when {
                        destructive -> DestructiveRed
                        accent -> c.gold
                        else -> c.ink
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = TodayCaption.copy(fontSize = 15.sp, lineHeight = 20.sp),
                        color = c.inkSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (value != null) {
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = value,
                    style = TodayBody.copy(fontSize = 17.sp, lineHeight = 22.sp),
                    color = c.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(max = 210.dp),
                )
            }
            if (toggle != null) {
                Spacer(modifier = Modifier.width(12.dp))
                ProfileSwitch(checked = toggle)
            } else if (trailingLock) {
                Spacer(modifier = Modifier.width(8.dp))
                Icon(
                    imageVector = OrbitaraIcons.Lock,
                    contentDescription = "Locked",
                    tint = c.inkMuted,
                    modifier = Modifier.size(14.dp),
                )
            } else if (showChevron) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = OrbitaraIcons.ChevronRight,
                    contentDescription = null,
                    tint = c.inkMuted.copy(alpha = 0.7f),
                    modifier = Modifier.size(17.dp),
                )
            }
        }
        if (divider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = if (icon != null) 60.dp else 16.dp)
                    .height(0.6.dp)
                    .background(c.hairline),
            )
        }
    }
}

/**
 * An iOS switch: 51x31, a white knob on a gold track. Display only — the row owns the tap,
 * so the whole row is the target the way it is in Settings.
 */
@Composable
private fun ProfileSwitch(checked: Boolean) {
    val c = rememberTodayColors()
    val t by androidx.compose.animation.core.animateFloatAsState(
        if (checked) 1f else 0f,
        androidx.compose.animation.core.spring(dampingRatio = 0.8f, stiffness = 600f),
        label = "profileSwitch",
    )
    val track = androidx.compose.ui.graphics.lerp(
        if (c.isDark) Color(0xFF39393F) else Color(0xFFE3DED5),
        c.gold,
        t,
    )
    Box(
        modifier = Modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(CircleShape)
            .background(track)
            .padding(2.dp),
    ) {
        Box(
            modifier = Modifier
                .offset(x = 20.dp * t)
                .size(27.dp)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

/** "a", "a and b", "a, b and c". */
private fun joinWithAnd(items: List<String>): String = when (items.size) {
    0 -> ""
    1 -> items[0]
    else -> items.dropLast(1).joinToString(", ") + " and " + items.last()
}

@Composable
private fun SavedCompatibilityScreen(
    userProfile: UserProfile,
    onClose: () -> Unit,
    onAddNewReading: () -> Unit,
    onOpenReading: (SavedReport) -> Unit,
) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    val haptic = rememberHapticFeedback()
    var savedReports by remember {
        mutableStateOf(CompatibilityReportService.loadReports(context))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OrbitaraTheme.colors.canvas)
            .blockTouchesBelow(),
    ) {
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.ARGO,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.Low,
            intensity = 0.5f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Header Bar with Back button, Title, and Right Plus (+) Icon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = c.ink,
                    )
                }
                Text(
                    text = "Compatibility readings",
                    style = OrbitaraRitual.copy(fontSize = 22.sp, lineHeight = 28.sp),
                    color = c.ink,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp),
                )
                // Plus (+) icon in the top right corner
                IconButton(
                    onClick = {
                        haptic.play(HapticFeedbackType.Medium)
                        onAddNewReading()
                    },
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(c.ink.copy(alpha = 0.08f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "New compatibility reading",
                            tint = c.ink,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            if (savedReports.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "No saved readings yet",
                        style = OrbitaraRitual.copy(fontSize = 20.sp),
                        color = c.ink,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Match your chart with someone to see chemistry, trust, and your keepsake PDF report.",
                        style = TodayBody,
                        color = c.inkSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    TodayPrimaryPill(
                        text = "Calculate compatibility",
                        onClick = onAddNewReading,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    contentPadding = PaddingValues(bottom = 120.dp),
                ) {
                    item {
                        Text(
                            text = "SAVED REPORTS & KEEPSAKE PDFS",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.inkMuted,
                            letterSpacing = 1.2.sp,
                            modifier = Modifier.padding(top = 12.dp, bottom = 16.dp),
                        )
                    }

                    items(savedReports, key = { "${it.partnerName}_${it.generatedAt}" }) { report ->
                        SavedCompatibilityReportRow(
                            report = report,
                            onOpen = {
                                // Opens the saved reading itself (score, verdict, insight) with the
                                // report one tap away, in the compatibility tool. Raising the report
                                // paywall straight from this list could leave the tap looking dead,
                                // and defaulted a missing date to 1 January 2000.
                                haptic.play(HapticFeedbackType.Light)
                                onOpenReading(report)
                            },
                            onDelete = {
                                CompatibilityReportService.deleteReport(context, report)
                                savedReports = CompatibilityReportService.loadReports(context)
                            },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    item {
                        Spacer(modifier = Modifier.height(20.dp))
                        TodaySecondaryPill(
                            text = "+ New compatibility reading",
                            onClick = onAddNewReading,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SavedCompatibilityReportRow(
    report: SavedReport,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = rememberTodayColors()
    val dateStr = remember(report.generatedAt) {
        if (report.generatedAt > 0) {
            java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault())
                .format(java.util.Date(report.generatedAt))
        } else ""
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.ink.copy(alpha = 0.04f))
            .border(1.dp, c.hairline, RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${report.userName.ifBlank { "You" }} & ${report.partnerName.ifBlank { "Partner" }}",
                    style = TodayBody.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
                    color = c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${report.userSign} + ${report.partnerSign} · ${report.aspect}" +
                        if (dateStr.isNotBlank()) " · $dateStr" else "",
                    style = TodayCaption.copy(fontSize = 12.sp),
                    color = c.inkMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "View and export",
                    style = TodayCaption.copy(fontSize = 12.sp),
                    color = c.inkSecondary,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${report.overall}",
                    style = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal, fontSize = 28.sp),
                    color = c.gold,
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(
                onClick = onDelete,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Delete report",
                    tint = c.inkMuted.copy(alpha = 0.6f),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * Membership, in the page's own grouped style. Free users read what Pro opens (each item an
 * enforced gate, see PAYWALL_COMPARISON_FEATURES); members read that it is active.
 */
@Composable
private fun ProfileMembershipCard(isPro: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = rememberTodayColors()
    TodayCard(
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).clickable(onClick = onClick),
        ambientGlow = true,
    ) {
        TodayEyebrow(if (isPro) "Orbitara Pro · active" else "Orbitara Pro")
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = if (isPro) "Every truth, open to you" else "Unlock deeper truths",
            style = OrbitaraHeroHeadline.copy(fontSize = 32.sp, lineHeight = 38.sp),
            color = c.ink,
        )
        Spacer(modifier = Modifier.height(18.dp))
        if (isPro) {
            Text(
                text = "Manage plan",
                style = TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = c.gold,
            )
        } else {
            TodayPrimaryPill(text = "Get Orbitara Pro", onClick = onClick)
        }
    }
}

/**
 * The big three the way Today lists things: three columns split by hairlines, each with the
 * placement, the sign in serif and what that placement covers. Tapping one fills a question
 * about it into Ask without sending it.
 */
@Composable
private fun ProfileBigThree(placements: List<Pair<String, String>>, modifier: Modifier = Modifier, onAsk: (String) -> Unit) {
    val c = rememberTodayColors()
    fun covers(label: String) = when (label) {
        "Sun" -> "Who you are"
        "Moon" -> "What you need"
        else -> "How you come across"
    }
    fun question(label: String, sign: String) = when (label) {
        "Sun" -> "What does my Sun in $sign say about the life I'm meant to build?"
        "Moon" -> "What does my Moon in $sign need from the people close to me?"
        else -> "How do people see me with $sign rising, and how can I use that?"
    }
    Row(modifier = modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        placements.forEachIndexed { index, (label, sign) ->
            if (index > 0) Box(Modifier.padding(horizontal = 12.dp).width(0.8.dp).fillMaxHeight().background(c.hairline))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClickLabel = "Ask about your $label in $sign") { onAsk(question(label, sign)) }
                    .padding(vertical = 2.dp),
            ) {
                TodayEyebrow(label, color = c.inkMuted)
                Spacer(modifier = Modifier.height(4.dp))
                Text(sign, style = OrbitaraRitual.copy(fontSize = 22.sp, lineHeight = 26.sp), color = c.ink, maxLines = 1)
            }
        }
    }
}
