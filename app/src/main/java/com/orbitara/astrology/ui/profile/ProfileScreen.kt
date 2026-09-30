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
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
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
    var showNatalReading by remember { mutableStateOf(false) }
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
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            kotlinx.coroutines.delay(1000)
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
            showNatalReading ||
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
            showNatalReading -> showNatalReading = false
            showMethodology -> showMethodology = false
            showImageCredits -> showImageCredits = false
            showSetPartnerScreen -> showSetPartnerScreen = false
            showAdminPanel -> showAdminPanel = false
            showStreakRoadmap -> showStreakRoadmap = false
            showPlacements -> showPlacements = false
        }
    }

    Box(modifier = modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.CASSIOPEIA,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.HeaderEnd,
            intensity = 0.9f,
            scrollPx = { profileScrollState.value },
        )
        if (showAdminPanel) {
            AdminPanelScreen(onBack = { showAdminPanel = false }, modifier = Modifier.fillMaxSize())
        } else if (showStreakRoadmap) {
            StreakRoadmapScreen(onClose = { showStreakRoadmap = false }, modifier = Modifier.fillMaxSize())
        } else if (showNatalReading && chartData != null) {
            val readingChart = chartData
            if (readingChart != null) {
                com.orbitara.astrology.ui.natal.NatalReadingScreen(
                    profile = effectiveUserProfile,
                    chart = readingChart,
                    onClose = { showNatalReading = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }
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
                // ── Hero: who this is, and what they hold ──
                Spacer(modifier = Modifier.height(28.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .entrance(0, entrance),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.BottomEnd) {
                        // A single gold hairline ring. The old halo orbited forever; a portrait
                        // frame does not need to move to feel considered.
                        Box(
                            modifier = Modifier
                                .size(100.dp)
                                .border(0.8.dp, tc.gold.copy(alpha = 0.6f), CircleShape)
                                .padding(6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            UserAvatarView(
                                avatarId = currentAvatarId,
                                size = 86.dp,
                                userName = userProfile.name,
                                onClick = {
                                    val now = System.currentTimeMillis()
                                    if (now - lastAdminTapTime > 1800L) {
                                        adminTapCount = 1
                                    } else {
                                        adminTapCount++
                                    }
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
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(OrbitaraTheme.colors.canvas)
                                .border(0.8.dp, tc.gold, CircleShape)
                                .pressable(scaleTo = 0.9f) {
                                    showAvatarPickerSheet = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Change profile picture",
                                tint = tc.gold,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .padding(horizontal = 24.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .pressable(scaleTo = 0.98f) {
                                showEditNameDialog = true
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = effectiveUserProfile.name.ifBlank { "Add your name" },
                            style = OrbitaraRitual.copy(fontSize = 30.sp, lineHeight = 36.sp),
                            color = if (effectiveUserProfile.name.isBlank()) tc.inkMuted else tc.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit name",
                            tint = tc.gold.copy(alpha = 0.85f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isPremiumMember) "Orbitara Pro member" else "Free plan",
                        style = OrbitaraEyebrow,
                        color = if (isPremiumMember) tc.gold else tc.inkMuted,
                    )
                    if (bigThree == null && sign != null) {
                        // Only until the big three below can be worked out. Labelled Western,
                        // because the chart further down is sidereal and names a different sign
                        // for most people.
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${sign.name} Sun · Western zodiac",
                            style = TodayCaption,
                            color = tc.inkSecondary,
                        )
                    }
                }

                // ── Streak ──
                Spacer(modifier = Modifier.height(28.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .entrance(1, entrance),
                ) {
                    TodayHairline()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .pressable(scaleTo = 0.985f, haptic = HapticFeedbackType.Medium) {
                                showStreakRoadmap = true
                            }
                            .padding(vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CosmicStreakFlame(size = 30.dp, isActive = currentStreak > 0)
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (currentStreak == 1) "1-day streak" else "$currentStreak-day streak",
                                style = OrbitaraRitual.copy(fontSize = 22.sp, lineHeight = 28.sp),
                                color = tc.ink,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = buildString {
                                    append("Longest: ")
                                    append(if (longestStreak == 1) "1 day" else "$longestStreak days")
                                    if (streakState.freezesAvailable > 0) {
                                        append(" · ")
                                        append(
                                            if (streakState.freezesAvailable == 1) "1 freeze saved"
                                            else "${streakState.freezesAvailable} freezes saved"
                                        )
                                    }
                                },
                                style = TodayCaption,
                                color = tc.inkMuted,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open streak roadmap",
                            tint = tc.inkMuted,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    TodayHairline()
                }

                // ── Western big three ──
                bigThree?.let { b ->
                    Spacer(modifier = Modifier.height(12.dp))
                    BigThreeRow(bigThree = b, modifier = Modifier.entrance(2, entrance))
                }

                // ── Birth details ──
                Spacer(modifier = Modifier.height(36.dp))
                Column(modifier = Modifier.entrance(3, entrance)) {
                    // Birth details are fixed once given: every reading, chart and report is
                    // computed from them, so they are shown, never edited. A detail that was
                    // never entered can still be added once (see the dialog's save below).
                    ProfileSectionHeader(title = "Your birth details")
                    ProfileRow(
                        title = "Date of birth",
                        value = birthDateText ?: "Not added",
                        showChevron = false,
                        enabled = birthDateText == null,
                        onClick = { if (birthDateText == null) showFixedBirthDetailsAlert = true },
                    )
                    ProfileRow(
                        title = "Time of birth",
                        value = if (birthTimeKnown) effectiveUserProfile.birthTime.trim() else "Not added",
                        showChevron = false,
                        enabled = !birthTimeKnown,
                        onClick = { if (!birthTimeKnown) showFixedBirthDetailsAlert = true },
                    )
                    ProfileRow(
                        title = "Place of birth",
                        value = effectiveUserProfile.birthPlace.trim().ifEmpty { "Not added" },
                        showChevron = false,
                        enabled = effectiveUserProfile.birthPlace.isBlank(),
                        onClick = { if (effectiveUserProfile.birthPlace.isBlank()) showFixedBirthDetailsAlert = true },
                    )
                    if (missingBirthDetails.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Add your ${joinWithAnd(missingBirthDetails)}. " +
                                "It makes every reading more exact, and your rising sign needs the time.",
                            style = TodayBody.copy(fontSize = 15.sp, lineHeight = 22.sp),
                            color = tc.inkSecondary,
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        TodayPrimaryPill(
                            text = "Add birth details",
                            onClick = { showFixedBirthDetailsAlert = true },
                            modifier = Modifier.padding(horizontal = 20.dp),
                        )
                    } else {
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = tc.inkMuted,
                                modifier = Modifier.size(13.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Locked",
                                style = TodayCaption.copy(fontSize = 12.sp),
                                color = tc.inkMuted,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(40.dp))

                // Birth Chart section
                if (sign != null) {
                    // Reads ONLY the one-time unlock state. The chart and its PDF are a 
                    // separate purchase from the Pro subscription (as defined in SubscriptionManager).
                    val hasChartAccess = SubscriptionManager.hasNatalChartAccess

                    // Losing access while the kundli is on screen (sign-out, or a refund
                    // landing mid-session) would otherwise leave the paid chart rendered
                    // until the next navigation. Fall back to the free wheel instead.
                    LaunchedEffect(hasChartAccess) {
                        if (!hasChartAccess && selectedChartStyle == "vedic") {
                            selectedChartStyle = "cosmic"
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .entrance(4, entrance)
                            .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Labelled apart from the Western big three above: this chart is
                        // sidereal, so its signs differ for most people, and unlabelled the page
                        // appeared to contradict itself.
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your Vedic chart",
                                style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp),
                                color = tc.ink,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Sidereal zodiac (Lahiri). Its signs can differ from your Western big three.",
                                style = TodayCaption,
                                color = tc.inkSecondary,
                            )
                        }
                        // Only offered once there is something to share. A share button
                        // that silently does nothing reads as a broken app.
                        val shareableChart = chartData
                        if (shareableChart != null) {
                            IconButton(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    coroutineScope.launch {
                                        com.orbitara.astrology.utils.ShareUtils.shareNatalChart(
                                            context, userProfile.name, shareableChart, selectedChartStyle
                                        )
                                    }
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(imageVector = Icons.Rounded.Share, contentDescription = "Share", tint = tc.gold)
                            }
                        }
                    }

                    // Chart style toggle. Hidden while there is no chart — switching
                    // between two views of nothing is not a choice worth offering.
                    if (chartData != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = CosmicSpacing.Medium.dp)
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf("cosmic" to "Wheel", "signs" to "Signs", "vedic" to "Kundali").forEach { (style, label) ->
                                // The wheel is free for everyone. Only the kundli is gated, so
                                // every user still sees their own planets placed before being
                                // asked for anything.
                                val locked = style == "vedic" && !hasChartAccess
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(CosmicRadius.Medium.dp))
                                        .border(
                                            0.8.dp,
                                            if (selectedChartStyle == style) tc.gold.copy(alpha = 0.7f) else tc.hairline,
                                            RoundedCornerShape(CosmicRadius.Medium.dp),
                                        )
                                        .clickable {
                                            haptic.play(HapticFeedbackType.Light)
                                            if (locked) {
                                                SubscriptionManager.showNatalChartUnlock.value = true
                                            } else {
                                                selectedChartStyle = style
                                            }
                                        }
                                        .padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (locked) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = StardustGold,
                                                modifier = Modifier.size(CosmicIconSize.XXSmall.dp)
                                            )
                                        }
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when {
                                                selectedChartStyle == style -> tc.gold
                                                locked -> tc.inkMuted
                                                else -> tc.inkSecondary
                                            },
                                            fontWeight = if (selectedChartStyle == style) FontWeight.Bold else FontWeight.Normal
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CosmicSpacing.Medium.dp)
                    ) {
                        LiquidGlassCard {
                            Column {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(8.dp)
                                ) {
                                    val chart = chartData
                                    val failure = chartFailure
                                    
                                    when {
                                        chart != null -> AnimatedContent(
                                            targetState = selectedChartStyle,
                                            label = "chartStyleSwitch",
                                            transitionSpec = {
                                                fadeIn(tween(300)) togetherWith fadeOut(tween(300))
                                            }
                                        ) { style ->
                                            when (style) {
                                                "cosmic" -> DimensionalAstrolabe(
                                                    natalChart = chart,
                                                    selectedPlanet = selectedPlanet,
                                                    onSelectPlanet = {
                                                        selectedPlanet = it
                                                        if (it != null) selectedHouse = null
                                                    },
                                                    selectedHouse = selectedHouse,
                                                    onSelectHouse = {
                                                        selectedHouse = it
                                                        if (it != null) selectedPlanet = null
                                                    }
                                                )
                                                "signs" -> PlacementsListDetailedView(
                                                    natalChart = chart,
                                                    onSelectPlanet = {
                                                        selectedPlanet = it
                                                        if (it != null) selectedHouse = null
                                                    }
                                                )
                                                // Guarded as well as toggle-gated: paid
                                                // content should not depend on a single
                                                // check holding.
                                                "vedic" -> if (hasChartAccess) {
                                                    NorthIndianKundaliChart(
                                                        chartData = chart,
                                                        // A noon-cast chart must not present
                                                        // its lagna as settled fact.
                                                        ascendantIsApproximate =
                                                            userProfile.hasUnknownBirthTime(),
                                                    )
                                                } else {
                                                    DimensionalAstrolabe(
                                                        natalChart = chart,
                                                        selectedPlanet = selectedPlanet,
                                                        onSelectPlanet = {
                                                            selectedPlanet = it
                                                            if (it != null) selectedHouse = null
                                                        },
                                                        selectedHouse = selectedHouse,
                                                        onSelectHouse = {
                                                            selectedHouse = it
                                                            if (it != null) selectedPlanet = null
                                                        }
                                                    )
                                                }
                                            }
                                        }

                                        failure != null -> ChartUnavailableCallout(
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

                                        else -> ChartCastingPlaceholder(phase = chartPhase)
                                    }
                                    if (chart != null && onOpenBirthChart != null) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(OrbitaraTheme.colors.canvas.copy(alpha = 0.72f))
                                                .border(0.8.dp, tc.gold.copy(alpha = 0.45f), CircleShape)
                                                .clickable {
                                                    haptic.play(HapticFeedbackType.Light)
                                                    onOpenBirthChart()
                                                }
                                                .semantics { this.contentDescription = "Open your full birth chart" },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.OpenInFull,
                                                contentDescription = null,
                                                tint = tc.gold,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                                val chart = chartData
                                if (chart != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "NASA JPL Ephemeris · High-precision planetary calculations",
                                            style = OrbitaraTechnical,
                                            color = LabelTertiary,
                                            fontSize = 10.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))

                                    if (userProfile.hasUnknownBirthTime()) {
                                        // Disclosed, not hidden. Without a birth time the
                                        // chart is cast for noon — the sign placements are
                                        // right, the ascendant and the houses are only as
                                        // right as noon happens to be. Saying so is the
                                        // difference between a convention and a fiction.
                                        UnknownBirthTimeNotice()
                                        Spacer(modifier = Modifier.height(12.dp))
                                    }

                                    if (!hasChartAccess) {
                                        // The wheel above is already drawn and free. What is
                                        // sold here is the reading of it, so the pitch sits
                                        // where the user just looked at their own planets.
                                        NatalReadingLockedCallout(
                                            onClick = {
                                                haptic.play(HapticFeedbackType.Medium)
                                                SubscriptionManager.showNatalChartUnlock.value = true
                                            },
                                        )
                                    } else if (!showPlacements) {
                                        TodaySecondaryPill(
                                            text = "Show my placements",
                                            onClick = { showPlacements = true },
                                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "YOUR NATAL PLACEMENTS",
                                            style = OrbitaraEyebrow,
                                            color = LabelSecondary,
                                            modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
                                        )
                                        Spacer(modifier = Modifier.height(12.dp))
                                        PlacementsCarousel(
                                            placements = chart.plottableBodies(),
                                            onPlanetClick = { planet -> 
                                                selectedPlanet = planet
                                            },
                                            modifier = Modifier.padding(bottom = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Your library: things you have made or bought ──
                Spacer(modifier = Modifier.height(44.dp))
                Column(modifier = Modifier.entrance(5, entrance)) {
                    ProfileSectionHeader(
                        title = "Your library",
                        caption = "Readings and reports you have saved.",
                    )
                    val savedReports = remember(showCompatibilityOverlay, showSavedCompatibilityOverlay) {
                        CompatibilityReportService.loadReports(context)
                    }
                    ProfileRow(
                        title = "Compatibility readings",
                        value = when (savedReports.size) {
                            0 -> "None yet"
                            1 -> "1 saved"
                            else -> "${savedReports.size} saved"
                        },
                        onClick = {
                            if (savedReports.isEmpty()) {
                                showCompatibilityOverlay = true
                            } else {
                                showSavedCompatibilityOverlay = true
                            }
                        },
                    )
                    val yourPerson by com.orbitara.astrology.data.partner.YourPerson.current
                    ProfileRow(
                        title = "Your person",
                        value = yourPerson?.name?.takeIf { it.isNotBlank() } ?: "Not added",
                        onClick = { com.orbitara.astrology.data.partner.YourPerson.openEditor("profile") },
                    )
                    ProfileRow(
                        title = "Your 2027 report",
                        value = if (hasForecast2027) "Owned" else "Not purchased",
                        onClick = { SubscriptionManager.showForecast2027Paywall.value = true },
                    )
                    ProfileRow(
                        title = "Journal",
                        value = when (journalEntryCount) {
                            0 -> "No entries yet"
                            1 -> "1 entry"
                            else -> "$journalEntryCount entries"
                        },
                        onClick = {
                            val openJournal = onNavigateToJournal
                            if (openJournal != null) openJournal() else showJournalOverlay = true
                        },
                    )
                    if (chartData != null) {
                        ProfileRow(
                            title = "Your birth chart reading",
                            subtitle = "Every planet and house, explained",
                            onClick = { showNatalReading = true },
                        )
                        ProfileRow(
                            title = "Chart as a PDF",
                            subtitle = "Print-ready, from your exact birth data",
                            onClick = { showPrintStudio = true },
                        )
                    }
                }

                // ── Membership ──
                Spacer(modifier = Modifier.height(44.dp))
                Column(modifier = Modifier.entrance(6, entrance)) {
                    ProfileSectionHeader(title = "Membership")
                    ProfileRow(
                        title = if (isPremiumMember) "Orbitara Pro" else "Free plan",
                        subtitle = if (isPremiumMember) "Manage or cancel your subscription" else "Upgrade to Pro",
                        value = if (isPremiumMember) "Active" else null,
                        onClick = {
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
                    ProfileRow(
                        title = "Questions",
                        value = if (isPremiumMember) {
                            "Up to ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} a day"
                        } else {
                            val left = SubscriptionManager.questionsRemaining.intValue
                            if (left == 1) "1 left" else "$left left"
                        },
                        showChevron = !isPremiumMember,
                        enabled = !isPremiumMember,
                        onClick = { SubscriptionManager.showWalletDialog.value = true },
                    )
                    ProfileRow(
                        title = "Vedic chart reading",
                        value = if (SubscriptionManager.hasNatalChartAccess) "Owned" else "Not purchased",
                        showChevron = !SubscriptionManager.hasNatalChartAccess,
                        enabled = !SubscriptionManager.hasNatalChartAccess,
                        onClick = { SubscriptionManager.showNatalChartUnlock.value = true },
                    )
                    val unusedCompatibility = SubscriptionManager.compatibilityExtraCredits.intValue
                    if (unusedCompatibility > 0) {
                        ProfileRow(
                            title = "Compatibility reports",
                            value = "$unusedCompatibility unused",
                            onClick = { showCompatibilityOverlay = true },
                        )
                    }
                    ProfileRow(
                        title = "Invite friends",
                        subtitle = "You both get ${ReferralManager.rewardQuestions} free questions",
                        onClick = { com.orbitara.astrology.utils.ShareUtils.shareInvite(context) },
                    )
                }

                // ── Settings ──
                Spacer(modifier = Modifier.height(44.dp))
                Column(modifier = Modifier.entrance(7, entrance)) {
                    ProfileSectionHeader(title = "Settings")
                    ProfileRow(
                        title = "Notifications",
                        value = when (enabledSlotCount) {
                            0 -> "All off"
                            DailyNotificationManager.SLOTS.size -> "All on"
                            else -> "$enabledSlotCount of ${DailyNotificationManager.SLOTS.size} on"
                        },
                        onClick = { showNotificationsDialog = true },
                    )
                    ProfileRow(
                        title = "Appearance",
                        subtitle = "Follows the time of day. Tap to switch until the next change.",
                        value = if (tc.isDark) "Dark" else "Light",
                        showChevron = false,
                        onClick = {
                            ThemePreferences.toggleFromUser(context, !tc.isDark)
                        },
                    )
                    ProfileRow(
                        title = "Reading language",
                        value = selectedLanguage,
                        onClick = { showLanguageDialog = true },
                    )
                    ProfileRow(
                        title = "How your chart is calculated",
                        onClick = { showMethodology = true },
                    )
                    ProfileRow(
                        title = "Image credits",
                        onClick = { showImageCredits = true },
                    )
                    // Restore sits here rather than on the paywalls. Purchases also sync on
                    // sign-in; this is for a reinstall or a new phone that has not caught up.
                    ProfileRow(
                        title = "Restore purchases",
                        onClick = {
                            SubscriptionManager.billingManager?.restorePurchases()
                            coroutineScope.launch {
                                runCatching { BackendApiClient.refreshAccountState(reconcilePurchases = true) }
                            }
                            android.widget.Toast.makeText(
                                context,
                                "Checking Google Play for your purchases",
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        },
                    )
                    ProfileRow(
                        title = "Help and support",
                        onClick = { showSupportDialog = true },
                    )
                    ProfileRow(
                        title = "Terms and privacy",
                        onClick = { showPrivacyDialog = true },
                    )
                }
                if (showMethodology) {
                    CalculationMethodologySheet(onDismiss = { showMethodology = false })
                }
                if (showImageCredits) {
                    ImageCreditsSheet(onDismiss = { showImageCredits = false })
                }

                // ── Account ──
                Spacer(modifier = Modifier.height(44.dp))
                Column(modifier = Modifier.entrance(8, entrance)) {
                    ProfileSectionHeader(title = "Account")
                    ProfileRow(
                        title = "Log out",
                        showChevron = false,
                        onClick = { showLogoutConfirm = true },
                    )
                    ProfileRow(
                        title = "Delete account",
                        subtitle = "Permanently erases your readings and chart",
                        destructive = true,
                        showChevron = false,
                        onClick = { showDeleteAccountConfirm = true },
                    )
                }

                Spacer(modifier = Modifier.height(120.dp))
            }
            }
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
            containerColor = SystemDarkElevated,
            title = { Text("Birth details updated", color = LabelPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Your birth details have been updated. Your chart and daily horoscope have been refreshed.",
                    color = LabelSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                TextButton(onClick = { birthDetailsSavedNotice = false }) {
                    Text("Done", color = AccentGold, fontWeight = FontWeight.Bold)
                }
            }
        )
    }

    if (showEditNameDialog) {
        var editedName by remember(effectiveUserProfile.name) { mutableStateOf(effectiveUserProfile.name) }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            containerColor = SystemDarkElevated,
            shape = RoundedCornerShape(16.dp),
            title = {
                Text(
                    text = "EDIT NAME",
                    style = OrbitaraEyebrow,
                    color = AccentGold,
                    letterSpacing = 1.5.sp,
                    fontSize = 11.sp
                )
            },
            text = {
                Column {
                    Text(
                        text = "Your name is used for your charts, relationship readings, and daily horoscope.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = LabelSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedTextField(
                        value = editedName,
                        onValueChange = { editedName = it.take(30) },
                        singleLine = true,
                        placeholder = { Text("Your name", color = LabelTertiary) },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = LabelPrimary,
                            unfocusedTextColor = LabelPrimary,
                            focusedBorderColor = AccentGold,
                            unfocusedBorderColor = SeparatorColor,
                            cursorColor = AccentGold,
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
                    Text("Save", color = AccentGold, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text("Cancel", color = LabelSecondary)
                }
            }
        )
    }

    // ── 1.5 CELESTIAL AVATAR PICKER SHEET ──
    if (showAvatarPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAvatarPickerSheet = false },
            containerColor = SystemDarkElevated,
            dragHandle = {
                Box(
                    modifier = Modifier
                        .padding(vertical = 10.dp)
                        .width(40.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(SeparatorColor)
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
                            color = LabelPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "This picture appears on your profile.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LabelSecondary,
                            fontSize = 12.sp
                        )
                    }
                    IconButton(onClick = { showAvatarPickerSheet = false }) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = LabelSecondary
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
                                        color = if (isSelected) AccentGold else SeparatorColor,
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
                                            .background(AccentGold),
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
                                color = if (isSelected) AccentGold else LabelSecondary,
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
        val languages = listOf("English", "Hindi", "Spanish", "French", "German", "Portuguese")
        AlertDialog(
            onDismissRequest = { showLanguageDialog = false },
            containerColor = SystemDarkElevated,
            title = { Text("Select Language", color = LabelPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "Note: Selecting a new language will instruct your Orbitara Astrologer to generate all your horoscopes, readings, chat responses, and follow-up questions in that language. System navigation remains in English.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary,
                        fontSize = 11.sp,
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
                            Text(lang, color = LabelPrimary)
                            if (selectedLanguage == lang) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = AccentBlue)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLanguageDialog = false }) {
                    Text("Close", color = LabelSecondary)
                }
            }
        )
    }

    pendingLanguageToConfirm?.let { newLang ->
        AlertDialog(
            onDismissRequest = { pendingLanguageToConfirm = null },
            containerColor = SystemDarkElevated,
            title = { Text("Confirm Language Change", color = LabelPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Are you sure you want to switch your Orbitara Astrologer language to $newLang?\n\nAll chat answers, horoscopes, and predictions will now be generated in $newLang. App navigation titles will remain standard.",
                    color = LabelSecondary,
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
                    colors = ButtonDefaults.buttonColors(containerColor = AccentGold)
                ) {
                    Text("Confirm $newLang", color = Color(0xFF0F1014), fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingLanguageToConfirm = null }) {
                    Text("Cancel", color = LabelSecondary)
                }
            }
        )
    }

    // ── 4. HELP & SUPPORT DIALOG ──
    if (showSupportDialog) {
        AlertDialog(
            onDismissRequest = { showSupportDialog = false },
            containerColor = SystemDarkElevated,
            title = { Text("Help & Support", color = LabelPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text("Need help with your readings, questions, or account?", color = LabelSecondary, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Contact our support team directly:", color = LabelPrimary, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            haptic.play(HapticFeedbackType.Medium)
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:support@orbitara.app")
                                putExtra(Intent.EXTRA_SUBJECT, "Orbitara Support Request - ${userProfile.name}")
                            }
                            try {
                                context.startActivity(intent)
                            } catch (e: Exception) {
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentGold)
                    ) {
                        Icon(Icons.Rounded.Email, contentDescription = null, tint = Color(0xFF0F1014))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Email support@orbitara.app", color = Color(0xFF0F1014), fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSupportDialog = false }) {
                    Text("Close", color = LabelSecondary)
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
            containerColor = SystemDarkElevated,
            title = { Text("Log Out", color = LabelPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Text("Are you sure you want to log out of your Orbitara account?", color = LabelSecondary)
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
                    Text("Log Out", color = LabelPrimary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutConfirm = false }) {
                    Text("Cancel", color = LabelSecondary)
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
            containerColor = SystemDarkElevated,
            title = { Text("Delete Account", color = LabelPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        text = "This permanently deletes your Orbitara account, your birth " +
                            "details and natal chart, your saved readings and journal, and " +
                            "your cloud backup. It cannot be undone.",
                        color = LabelSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 20.sp,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Any active subscription is billed by Google Play and is not " +
                            "cancelled by this. Cancel it in the Play Store to stop renewals.",
                        color = LabelTertiary,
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
                    colors = ButtonDefaults.buttonColors(containerColor = DestructiveRed)
                ) {
                    if (isDeletingAccount) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = LabelPrimary,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Text("Delete Forever", color = LabelPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDeleteAccountConfirm = false },
                    enabled = !isDeletingAccount,
                ) {
                    Text("Cancel", color = LabelSecondary)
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
            ExploreToolPage(title = "Compatibility", onClose = { showCompatibilityOverlay = false }) {
                CompatibilityMatcher(
                    userProfile = effectiveUserProfile,
                    onNavigateToAsk = {
                        showCompatibilityOverlay = false
                        onNavigateToAsk()
                    },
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
                    containerColor = SystemDarkGrouped,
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
                        onDismiss = { selectedPlanet = null }
                    )
                }
            }
        }

        // House Detail Modal Bottom Sheet
        selectedHouse?.let { house ->
            val isPro = SubscriptionManager.isProUser.value || SubscriptionManager.hasNatalChartAccess
            if (house > 5 && !isPro) {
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
                        containerColor = SystemDarkGrouped,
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

/**
 * Entry point to the chart studio, where the chart is downloaded as a PDF.
 *
 * Deliberately quiet — a gold-bordered row rather than a promotional banner. The chart
 * directly above it has already done the selling; a loud ad here would cheapen the
 * thing being sold.
 */
@Composable
private fun PrintStudioCallout(onClick: () -> Unit) {
    val shape = RoundedCornerShape(CosmicRadius.Large.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CosmicSpacing.Medium.dp)
            .clip(shape)
            .background(AccentGold.copy(alpha = 0.07f))
            .border(1.dp, AccentGold.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = CosmicSpacing.Medium.dp, vertical = CosmicSpacing.Small.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.FilterFrames,
            contentDescription = null,
            tint = AccentGold,
            modifier = Modifier.size(CosmicIconSize.Medium.dp),
        )
        Spacer(modifier = Modifier.width(CosmicSpacing.Small.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Download this chart as a PDF",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Print-ready, your exact birth data",
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AccentGold,
            modifier = Modifier.size(CosmicIconSize.Small.dp),
        )
    }
}

@Composable
private fun YearForecastCallout(onClick: () -> Unit) {
    val shape = RoundedCornerShape(CosmicRadius.Large.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CosmicSpacing.Medium.dp)
            .clip(shape)
            .background(AccentGold.copy(alpha = 0.08f))
            .border(1.dp, AccentGold.copy(alpha = 0.40f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = CosmicSpacing.Medium.dp, vertical = CosmicSpacing.Small.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = OrbitaraGlyphs.Orbit,
            contentDescription = null,
            tint = AccentGold,
            modifier = Modifier.size(CosmicIconSize.Medium.dp),
        )
        Spacer(modifier = Modifier.width(CosmicSpacing.Small.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "2027 Celestial Year-Ahead Dossier",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Your year, month by month, from the real sky",
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AccentGold,
            modifier = Modifier.size(CosmicIconSize.Small.dp),
        )
    }
}

@Composable
private fun CompatibilityReportCallout(onClick: () -> Unit) {
    val shape = RoundedCornerShape(CosmicRadius.Large.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CosmicSpacing.Medium.dp)
            .clip(shape)
            .background(AccentGold.copy(alpha = 0.08f))
            .border(1.dp, AccentGold.copy(alpha = 0.40f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = CosmicSpacing.Medium.dp, vertical = CosmicSpacing.Small.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Favorite,
            contentDescription = null,
            tint = AccentGold,
            modifier = Modifier.size(CosmicIconSize.Medium.dp),
        )
        Spacer(modifier = Modifier.width(CosmicSpacing.Small.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Compatibility Field Guide",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = "Two charts read together, as a keepsake PDF",
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = AccentGold,
            modifier = Modifier.size(CosmicIconSize.Small.dp),
        )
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
        Canvas(modifier = Modifier.size(104.dp)) {
            val centre = Offset(size.width / 2f, size.height / 2f)
            val outer = size.minDimension / 2f

            drawCircle(
                color = AccentGold.copy(alpha = 0.22f),
                radius = outer,
                center = centre,
                style = Stroke(width = 1.dp.toPx()),
            )
            drawCircle(
                color = AccentGold.copy(alpha = 0.12f),
                radius = outer * 0.68f,
                center = centre,
                style = Stroke(width = 1.dp.toPx()),
            )
            for (i in 0 until 12) {
                val angle = Math.toRadians(i * 30.0)
                drawLine(
                    color = AccentGold.copy(alpha = 0.10f),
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
                        AccentGold.copy(alpha = 0.85f),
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
                                done -> AccentGold.copy(alpha = 0.55f)
                                active -> AccentGold
                                else -> LabelQuaternary
                            }
                        )
                )
                Spacer(modifier = Modifier.width(CosmicSpacing.XSmall.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall,
                    color = when {
                        active -> LabelPrimary
                        done -> LabelSecondary
                        else -> LabelTertiary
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
            .border(1.dp, AccentGold.copy(alpha = 0.25f), shape)
            .padding(CosmicSpacing.Medium.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AccentGold,
            modifier = Modifier.size(CosmicIconSize.Large.dp),
        )
        Spacer(modifier = Modifier.height(CosmicSpacing.Small.dp))
        Text(
            text = headline,
            style = MaterialTheme.typography.titleSmall,
            color = LabelPrimary,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = detail,
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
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
                color = AccentGold,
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
            .background(AccentGold.copy(alpha = 0.07f))
            .padding(horizontal = CosmicSpacing.Small.dp, vertical = CosmicSpacing.XSmall.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Info,
            contentDescription = null,
            tint = AccentGold,
            modifier = Modifier.size(CosmicIconSize.XSmall.dp),
        )
        Spacer(modifier = Modifier.width(CosmicSpacing.XSmall.dp))
        Text(
            text = "Cast for 12:00, as no birth time was recorded. Your sign placements " +
                "are exact; your ascendant and houses are approximate.",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            lineHeight = 16.sp,
        )
    }
}


/**
 * The unlock pitch, shown in place of the placements button for users who have not
 * bought the chart.
 *
 * Deliberately placed below the wheel rather than over it. Blurring or covering the
 * chart would hide the one thing that proves the calculation was done for this person
 * specifically — and a teaser that shows nothing converts worse than one that shows the
 * real thing and withholds its meaning.
 */
@Composable
private fun NatalReadingLockedCallout(onClick: () -> Unit) {
    val shape = RoundedCornerShape(CosmicRadius.Large.dp)
    val chartPackage by SubscriptionManager.billingManager?.natalChartPackage
        ?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val unlockCta = PricingFormatter.ctaWithPrice("Unlock", chartPackage)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(StardustGold.copy(alpha = 0.07f))
            .border(1.dp, StardustGold.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(CosmicSpacing.Medium.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = StardustGold,
                modifier = Modifier.size(CosmicIconSize.Small.dp),
            )
            Spacer(modifier = Modifier.width(CosmicSpacing.XSmall.dp))
            Text(
                text = "Read your full chart",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Every placement interpreted, the Vedic kundli, and the PDF " +
                "download — unlocked for life.",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            lineHeight = 18.sp,
        )
        Spacer(modifier = Modifier.height(CosmicSpacing.Small.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = unlockCta,
                style = MaterialTheme.typography.bodyMedium,
                color = StardustGold,
                fontWeight = FontWeight.Bold,
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = StardustGold,
                modifier = Modifier.size(CosmicIconSize.Small.dp),
            )
        }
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
        containerColor = SystemDarkElevated,
        title = { Text("Edit birth details", color = LabelPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "These are the values your whole chart is calculated from. " +
                        "Correcting them recalculates your chart and clears cached readings.",
                    color = LabelSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    lineHeight = 18.sp,
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "DATE OF BIRTH",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelSecondary,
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
                    color = LabelTertiary,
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
                    color = if (isDateValid) AccentGold else LabelQuaternary,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = LabelSecondary)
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
            SignRowItem(
                role = "ASCENDANT",
                glyph = "AC",
                signName = ascendant,
                details = "Rising Point · 1st House",
                onClick = {}
            )
        }

        bodies.forEach { planet ->
            SignRowItem(
                role = planet.name.uppercase(),
                glyph = getPlanetSymbol(planet.name),
                signName = planet.rasiName,
                details = "${planet.house}th House" + if (planet.degree.isNotBlank()) " · ${planet.degree}" else "",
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
    onClick: () -> Unit,
) {
    val isDark = OrbitaraTheme.colors.isDark
    val cardBg = if (isDark) Color(0xF018171E) else Color(0xF8F7F4EE)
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
            .clickable(onClick = onClick)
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
                        style = OrbitaraEyebrow,
                        fontSize = 10.5.sp,
                        color = textColor,
                        letterSpacing = 1.2.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = details,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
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
                Text(
                    text = "›",
                    fontSize = 16.sp,
                    color = subtextColor
                )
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
@Composable
private fun ProfileSectionHeader(
    title: String,
    caption: String? = null,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        Text(
            text = title,
            style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = c.ink,
        )
        if (caption != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(text = caption, style = TodayCaption, color = c.inkSecondary)
        }
        Spacer(modifier = Modifier.height(12.dp))
        TodayHairline()
    }
}

/**
 * One settings or library row: a title, an optional quiet subtitle, an optional value on the
 * right, a chevron when the row leads somewhere, and a hairline beneath. Presses scale very
 * slightly (and not at all with reduced motion, via [pressable]).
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
) {
    val c = rememberTodayColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pressable(enabled = enabled, scaleTo = 0.985f, onClick = onClick)
                .padding(vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = TodayBody.copy(fontSize = 16.sp, lineHeight = 22.sp),
                    color = if (destructive) DestructiveRed else c.ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = TodayCaption,
                        color = c.inkMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (value != null) {
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = value,
                    style = TodayCaption.copy(fontSize = 14.sp),
                    color = c.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.widthIn(max = 180.dp),
                )
            }
            if (showChevron) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = c.inkMuted,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        TodayHairline()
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
                                val parts = report.partnerBirthDate.split(" ")
                                val pDay = parts.firstOrNull()?.toIntOrNull() ?: 1
                                val monthsList = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
                                val pMonthName = parts.getOrNull(1) ?: "Jan"
                                val idx = monthsList.indexOfFirst { pMonthName.startsWith(it, ignoreCase = true) }.coerceAtLeast(0)
                                val pYear = parts.getOrNull(2)?.toIntOrNull() ?: 2000
                                CompatibilityReportSubject.set(report.partnerName, pDay, idx + 1, pYear)
                                SubscriptionManager.showCompatibilityPaywall.value = true
                            },
                            onDelete = {
                                CompatibilityReportService.deleteReport(context, report)
                                savedReports = CompatibilityReportService.loadReports(context)
                                if (savedReports.isEmpty()) {
                                    onAddNewReading()
                                }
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(c.gold.copy(alpha = 0.15f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "PDF REPORT",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp),
                            color = c.gold,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tap to view & export",
                        style = TodayCaption.copy(fontSize = 11.sp),
                        color = c.inkSecondary,
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${report.overall}",
                    style = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal, fontSize = 28.sp),
                    color = c.gold,
                )
                Text(
                    text = "SCORE",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 1.sp),
                    color = c.inkMuted,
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
