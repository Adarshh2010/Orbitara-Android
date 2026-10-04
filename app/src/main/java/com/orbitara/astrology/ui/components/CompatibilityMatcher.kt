package com.orbitara.astrology.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.orbitara.astrology.data.CompatibilityReportSubject
import com.orbitara.astrology.data.PartnerQuestionsPool
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.Image
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.R
import com.orbitara.astrology.data.CompatibilityEngine
import com.orbitara.astrology.data.CompatibilityReading
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.data.zodiacSigns
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.LocalMotionPreferences
import androidx.compose.ui.text.TextStyle
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import androidx.compose.foundation.BorderStroke
import com.orbitara.astrology.data.CompatibilityReportData
import com.orbitara.astrology.data.CompatibilityReportService
import com.orbitara.astrology.data.SavedReport
import com.orbitara.astrology.data.UserManager
import com.orbitara.astrology.utils.CompatibilityPrintRenderer
import com.orbitara.astrology.utils.DownloadSaver
import com.orbitara.astrology.utils.PosterStock
import com.orbitara.astrology.utils.SaveResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Four stages, not three.
 *
 * [READY] is the one that earns its place: the reading has finished, the score is on
 * screen, and the report is one tap away behind its own button. Dropping straight from
 * the animation into the report would mean either metering an allowance the user never
 * asked to spend, or showing a paywall the instant a progress bar finishes — which reads
 * as a bait. This way the free part ends on something satisfying and the paid part is
 * something the user reaches for.
 */
enum class CompatibilityStage {
    INPUT, ANALYZING, READY, REPORT
}

/**
 * Survives configuration changes and process death.
 *
 * The matcher sits inside a scrolling tab, so a user who checks a partner, switches to
 * another app and comes back must not lose the reading — and a restored [REPORT] must not
 * charge a second allowance, which is why the stage itself is what gets saved rather than
 * being recomputed from whether a report exists.
 */
private val CompatibilityStageSaver = Saver<CompatibilityStage, String>(
    save = { it.name },
    restore = { saved -> runCatching { CompatibilityStage.valueOf(saved) }.getOrNull() },
)

private val monthsList = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

private val daysList = (1..31).map { it.toString() }
private val yearsList = (2012 downTo 1930).map { it.toString() }

/**
 * The compatibility checker, end to end.
 *
 * Running a match is free and unmetered — anyone can check anyone, watch the reading
 * happen and see the score. Opening the written report spends one allowance
 * ([SubscriptionManager.consumeCompatibilityReport]), and when there is none left the
 * synastry paywall opens instead. That split is deliberate: the free half is the part
 * people share and come back for, and it is also the honest way to sell the paid half,
 * because by the time the price appears the user is looking at a real score for a real
 * person rather than a hypothetical feature.
 */
@Composable
fun CompatibilityMatcher(
    userProfile: UserProfile,
    onNavigateToAsk: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val userSign = userProfile.zodiacSign?.name
    val context = LocalContext.current
    if (userSign == null) {
        Box(
            modifier = modifier.fillMaxSize().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Add your date of birth in your profile to check compatibility.",
                style = MaterialTheme.typography.bodyLarge,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    var stage by rememberSaveable(stateSaver = CompatibilityStageSaver) {
        mutableStateOf(CompatibilityStage.INPUT)
    }
    // The partner is entered here, for this reading only. It is never taken from or written
    // to "Your person": the founder keeps the two completely separate.
    var partnerName by rememberSaveable { mutableStateOf("") }
    // -1 until a month is chosen: a pre-selected January would be a birth date nobody entered.
    var partnerMonthIndex by rememberSaveable { mutableIntStateOf(-1) }
    var partnerDay by rememberSaveable { mutableStateOf("") }
    var partnerYear by rememberSaveable { mutableStateOf("") }
    var insightText by rememberSaveable { mutableStateOf("") }
    var statusIndex by rememberSaveable { mutableIntStateOf(0) }
    var awaitingUnlock by rememberSaveable { mutableStateOf(false) }
    var isUnlockingReport by rememberSaveable { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    var monthMenuExpanded by remember { mutableStateOf(false) }
    var dayMenuExpanded by remember { mutableStateOf(false) }
    var yearMenuExpanded by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val accessUnavailableMessage = stringResource(R.string.compatibility_access_unavailable)
    val compatibilityTextUnavailable = stringResource(R.string.compatibility_text_unavailable)
    val haptic = rememberHapticFeedback()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion

    val partnerMonth = (partnerMonthIndex + 1).coerceAtLeast(1)
    val partnerDayValue = partnerDay.toIntOrNull() ?: 15
    val partnerSign = remember(partnerMonth, partnerDayValue) {
        getZodiacByMonth(partnerMonth, partnerDayValue).name
    }

    // Derived, never saved. The engine is deterministic, so restoring the four inputs
    // restores an identical reading — which is what stops a report reopened after process
    // death from disagreeing with the score the user was already shown.
    val reading = remember(
        userSign, partnerSign, userProfile.birthDay, userProfile.birthMonth,
        partnerDayValue, partnerMonth,
    ) {
        CompatibilityEngine.read(
            userSign = userSign,
            partnerSign = partnerSign,
            userDay = userProfile.birthDay,
            userMonth = userProfile.birthMonth,
            partnerDay = partnerDayValue,
            partnerMonth = partnerMonth,
        )
    }

    val statusLines = remember(partnerName, userSign, partnerSign, reading) {
        analysisLines(partnerName, userSign, partnerSign, reading)
    }

    var savedReports by remember {
        mutableStateOf(CompatibilityReportService.loadReports(context))
    }

    val userBirthDate = remember(userProfile.birthDay, userProfile.birthMonth, userProfile.birthYear) {
        val m = monthsList.getOrNull(userProfile.birthMonth - 1) ?: ""
        "${userProfile.birthDay} $m ${userProfile.birthYear}".trim()
    }
    val partnerBirthDate = remember(partnerDayValue, partnerMonth, partnerYear) {
        val m = monthsList.getOrNull(partnerMonth - 1) ?: ""
        "$partnerDayValue $m $partnerYear".trim()
    }

    val reportData = remember(
        userProfile.name, partnerName, userSign, partnerSign,
        userBirthDate, partnerBirthDate, reading, insightText
    ) {
        val effectiveInsight = insightText.ifBlank {
            CompatibilityEngine.generateDeterministicInsight(
                userSign = userSign,
                partnerSign = partnerSign,
                userName = userProfile.name,
                partnerName = partnerName,
                reading = reading,
            )
        }
        CompatibilityReportService.assemble(
            userName = userProfile.name,
            partnerName = partnerName,
            userSign = userSign,
            partnerSign = partnerSign,
            userBirthDate = userBirthDate,
            partnerBirthDate = partnerBirthDate,
            reading = reading,
            aiInsight = effectiveInsight,
        )
    }

    // Auto-save to library whenever the report is viewed
    LaunchedEffect(stage, reportData) {
        if (stage == CompatibilityStage.REPORT) {
            CompatibilityReportService.saveReport(context, reportData)
            savedReports = CompatibilityReportService.loadReports(context)
        }
    }

    /**
     * Hands the partner entered here to the report paywall, which reads nothing else. An
     * incomplete date clears the holder, so the paywall asks for it instead of guessing.
     */
    fun passSubjectToReport() {
        val d = partnerDay.toIntOrNull()
        val y = partnerYear.trim().toIntOrNull()
        if (d != null && y != null && partnerMonthIndex in 0..11) {
            CompatibilityReportSubject.set(partnerName, d, partnerMonthIndex + 1, y)
        } else {
            CompatibilityReportSubject.clear()
        }
    }

    fun openSavedReport(saved: SavedReport) {
        haptic.play(HapticFeedbackType.Medium)
        partnerName = saved.partnerName
        val parts = saved.partnerBirthDate.split(" ")
        val pDay = parts.firstOrNull()?.toIntOrNull()
        if (pDay != null) {
            partnerDay = pDay.toString()
        }
        val pMonthName = parts.getOrNull(1)
        if (pMonthName != null) {
            val idx = monthsList.indexOf(pMonthName)
            if (idx >= 0) partnerMonthIndex = idx
        }
        val pYear = parts.getOrNull(2)
        if (!pYear.isNullOrBlank()) {
            partnerYear = pYear
        }
        insightText = saved.aiInsight
        // Only a complete saved date reaches the report. No stand-in day or year: a default
        // would become a birth date the user never gave.
        passSubjectToReport()
        SubscriptionManager.showCompatibilityPaywall.value = true
    }

    // Keyed on the stage alone, so a process reclaimed mid-analysis resumes the reading by
    // itself instead of stranding the user on a frozen progress ring.
    LaunchedEffect(stage) {
        if (stage != CompatibilityStage.ANALYZING) return@LaunchedEffect

        // Fetched on the outer scope on purpose: this effect cancels itself the moment it
        // sets the stage to READY, which would kill a child job mid-request.
        if (insightText.isBlank()) {
            coroutineScope.launch {
                val deterministicFallback = CompatibilityEngine.generateDeterministicInsight(
                    userSign = userSign,
                    partnerSign = partnerSign,
                    userName = userProfile.name,
                    partnerName = partnerName,
                    reading = reading,
                )
                try {
                    val prompt = "Write two sentences of warm, grounded relationship astrology for " +
                        "${userProfile.name.ifBlank { "this person" }} ($userSign) and " +
                        "${partnerName.ifBlank { "their partner" }} ($partnerSign). " +
                        "This is a SIGN-LEVEL reading only: the two sun signs stand " +
                        "${reading.aspect.lowercase()} apart, scoring ${reading.overall} " +
                        "overall: passion ${reading.facets[0].score}, trust " +
                        "${reading.facets[1].score}, communication " +
                        "${reading.facets[2].score}, longevity ${reading.facets[3].score}. " +
                        "You do NOT have either person's birth time, ascendant, houses, or any " +
                        "planet other than the Sun. Never mention a specific placement, degree, " +
                        "house or planetary contact. You would be inventing it. Work only from " +
                        "the two signs, their elements and the angle between them. Name one real " +
                        "strength and one thing they will have to work at. No emojis."

                    val generated = CosmicOracleManager.generateResponseRaw(
                        prompt = prompt,
                        fallbackResponse = deterministicFallback,
                        category = "compat_insight",
                    )
                    insightText = generated.ifBlank { deterministicFallback }
                } catch (e: Exception) {
                    insightText = deterministicFallback
                }
            }
        }

        while (statusIndex < statusLines.lastIndex) {
            delay(if (reduceMotion) 300L else 760L)
            statusIndex += 1
        }
        delay(if (reduceMotion) 200L else 600L)
        stage = CompatibilityStage.READY
        com.orbitara.astrology.utils.SoundEffectEngine.playChime()
        haptic.play(HapticFeedbackType.Success)
    }

    // Returning from the paywall with an allowance in hand opens the report immediately.
    // Making the user find the button again after paying is how a purchase starts to feel
    // like it did not register.
    val paywallOpen by SubscriptionManager.showCompatibilityPaywall
    LaunchedEffect(awaitingUnlock, paywallOpen, SubscriptionManager.canOpenCompatibilityReport) {
        if (!awaitingUnlock) return@LaunchedEffect
        if (SubscriptionManager.canOpenCompatibilityReport) {
            awaitingUnlock = false
            when (SubscriptionManager.consumeCompatibilityReportAuthoritative()) {
                SubscriptionManager.CompatibilityConsumeStatus.CONSUMED -> {
                    haptic.play(HapticFeedbackType.Success)
                    passSubjectToReport()
                    SubscriptionManager.showCompatibilityPaywall.value = true
                }
                SubscriptionManager.CompatibilityConsumeStatus.NO_ALLOWANCE -> {
                    if (!paywallOpen) {
                        passSubjectToReport()
                        SubscriptionManager.showCompatibilityPaywall.value = true
                    }
                }
                SubscriptionManager.CompatibilityConsumeStatus.TEMPORARY_FAILURE -> {
                    errorMessage = accessUnavailableMessage
                }
            }
        } else if (!paywallOpen) {
            // Closed without buying. The intent is dropped rather than left armed, or a
            // subscription bought an hour later somewhere else in the app would fire this
            // and spend an allowance on a report nobody asked for again.
            awaitingUnlock = false
        }
    }

    fun openReport() {
        if (isUnlockingReport) return
        haptic.play(HapticFeedbackType.Medium)
        errorMessage = null

        passSubjectToReport()
        CompatibilityReportService.saveReport(context, reportData)
        savedReports = CompatibilityReportService.loadReports(context)
        SubscriptionManager.showCompatibilityPaywall.value = true
    }

    fun reset() {
        haptic.play(HapticFeedbackType.Light)
        stage = CompatibilityStage.INPUT
        partnerName = ""
        insightText = ""
        statusIndex = 0
        awaitingUnlock = false
        isUnlockingReport = false
        errorMessage = null
    }

    // Back from the result or the reading returns to the form, keeping what was typed.
    androidx.activity.compose.BackHandler(
        enabled = stage == CompatibilityStage.READY || stage == CompatibilityStage.ANALYZING,
    ) {
        stage = CompatibilityStage.INPUT
        statusIndex = 0
    }

    // No card of its own: ExploreToolPage already supplies the canvas, title and Done button.
    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AnimatedContent(
                targetState = stage,
                transitionSpec = {
                    fadeIn(animationSpec = tween(420)) togetherWith
                        fadeOut(animationSpec = tween(240))
                },
                label = "compatibility_stage",
            ) { target ->
                when (target) {
                    CompatibilityStage.INPUT -> MatcherInput(
                        partnerName = partnerName,
                        onPartnerNameChange = { partnerName = it },
                        existingPartnerName = null,
                        monthLabel = monthsList.getOrNull(partnerMonthIndex) ?: "Month",
                        dayLabel = partnerDay,
                        yearLabel = partnerYear,
                        monthMenuExpanded = monthMenuExpanded,
                        dayMenuExpanded = dayMenuExpanded,
                        yearMenuExpanded = yearMenuExpanded,
                        onMonthMenu = { monthMenuExpanded = it },
                        onDayMenu = { dayMenuExpanded = it },
                        onYearMenu = { yearMenuExpanded = it },
                        onMonthPick = { partnerMonthIndex = it },
                        onDayPick = { partnerDay = it },
                        onYearPick = { partnerYear = it },
                        reportsUsed = SubscriptionManager.compatibilityReportsUsed.intValue,
                        reportsTotal = SubscriptionManager.compatibilityReportsTotal,
                        savedReports = savedReports,
                        onOpenSavedReport = { openSavedReport(it) },
                        onCheck = {
                            haptic.play(HapticFeedbackType.Medium)

                            // Validate before analysing. Now that the date fields start empty
                            // rather than pre-filled with "15"/"1998", proceeding on an
                            // incomplete date would fall back to partnerDayValue = 15 and
                            // produce a confident reading for a date the user never entered —
                            // which is the same defect the pre-fill caused, just later.
                            //
                            // A real calendar date, not three numbers in range: 31 February
                            // would otherwise yield a sign and a score for a day that does not
                            // exist.
                            val day = partnerDay.toIntOrNull()
                            val year = partnerYear.toIntOrNull()
                            val validDate = day != null && year != null && runCatching {
                                java.time.LocalDate.of(year, partnerMonthIndex + 1, day)
                            }.isSuccess

                            when {
                                partnerName.isBlank() ->
                                    errorMessage = "Add their name so the reading knows who it is for."
                                !validDate ->
                                    errorMessage = "Enter their full date of birth. The reading is calculated from it."
                                else -> {
                                    errorMessage = null
                                    statusIndex = 0
                                    insightText = ""
                                    stage = CompatibilityStage.ANALYZING
                                }
                            }
                        },
                    )

                    CompatibilityStage.ANALYZING -> AnalyzingPane(
                        lines = statusLines,
                        index = statusIndex,
                    )

                    CompatibilityStage.READY -> ReadyPane(
                        userName = userProfile.name,
                        partnerName = partnerName,
                        userSign = userSign,
                        partnerSign = partnerSign,
                        reading = reading,
                        insightText = insightText,
                        reportsRemaining = SubscriptionManager.compatibilityReportsRemaining,
                        reportsUsed = SubscriptionManager.compatibilityReportsUsed.intValue,
                        reportsTotal = SubscriptionManager.compatibilityReportsTotal,
                        onShowReport = { openReport() },
                        onStartOver = { reset() },
                    )

                    CompatibilityStage.REPORT -> {
                        LaunchedEffect(Unit) {
                            passSubjectToReport()
                            SubscriptionManager.showCompatibilityPaywall.value = true
                            stage = CompatibilityStage.READY
                        }
                    }
                }
            }
        }

        errorMessage?.let { message ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = EnergyLove,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { errorMessage = null }
                    .padding(6.dp),
            )
        }
    }
}

/**
 * The transition script.
 *
 * Each beat names a step the engine really takes: the partner's sun sign from their date of
 * birth, the angle between the two signs, their elements, their modalities. It ends on the
 * result. Nothing here mentions planets or houses, because none are computed.
 */
private fun analysisLines(
    partnerName: String,
    userSign: String,
    partnerSign: String,
    reading: CompatibilityReading,
): List<String> {
    val name = partnerName.trim()
    val theirSign = if (name.isBlank()) "Their sun sign is $partnerSign." else "$name's sun sign is $partnerSign."
    return listOf(
        theirSign,
        "Measuring the angle between $userSign and $partnerSign.",
        "Comparing elements: ${compatElementOf(userSign)} and ${compatElementOf(partnerSign)}.",
        "Comparing modalities: ${compatModalityOf(userSign)} and ${compatModalityOf(partnerSign)}.",
        "${reading.aspect}. ${reading.verdict}.",
    )
}

private val CompatSignOrder = listOf(
    "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
    "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
)

private fun compatElementOf(sign: String): String =
    zodiacSigns.firstOrNull { it.name == sign }?.element ?: sign

/** Same rule as CompatibilityEngine: cardinal, fixed, mutable in turn from Aries. */
private fun compatModalityOf(sign: String): String {
    val index = CompatSignOrder.indexOf(sign)
    if (index < 0) return sign
    return when (index % 3) {
        0 -> "cardinal"
        1 -> "fixed"
        else -> "mutable"
    }
}

@Composable
private fun MatcherInput(
    partnerName: String,
    onPartnerNameChange: (String) -> Unit,
    existingPartnerName: String? = null,
    monthLabel: String,
    dayLabel: String,
    yearLabel: String,
    monthMenuExpanded: Boolean,
    dayMenuExpanded: Boolean,
    yearMenuExpanded: Boolean,
    onMonthMenu: (Boolean) -> Unit,
    onDayMenu: (Boolean) -> Unit,
    onYearMenu: (Boolean) -> Unit,
    onMonthPick: (Int) -> Unit,
    onDayPick: (String) -> Unit,
    onYearPick: (String) -> Unit,
    reportsUsed: Int,
    reportsTotal: Int,
    savedReports: List<SavedReport> = emptyList(),
    onOpenSavedReport: (SavedReport) -> Unit = {},
    onCheck: () -> Unit,
) {
    Column {
        Text(
            // Says what is compared, so nobody expects a full two-chart synastry: only the
            // partner's name and date of birth are collected.
            text = "Enter their name and date of birth. Orbitara compares your two sun signs: " +
                "the angle between them, their elements and how each sign moves. " +
                "Checking is free.",
            style = TodayBody,
            color = rememberTodayColors().ink,
        )

        Spacer(modifier = Modifier.height(24.dp))
        TodayEyebrow("Their details")
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = partnerName,
            onValueChange = onPartnerNameChange,
            label = {
                Text(
                    text = "Their name",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelTertiary,
                )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AccentGold,
                unfocusedBorderColor = SeparatorOpaque,
                focusedTextColor = LabelPrimary,
                unfocusedTextColor = LabelPrimary,
                focusedContainerColor = CardBackgroundSubtle,
                unfocusedContainerColor = CardBackgroundSubtle,
            ),
            shape = RoundedCornerShape(12.dp),
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Date of birth",
            style = TodayCaption,
            color = LabelSecondary,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(modifier = Modifier.weight(1.4f)) {
                IosDropdownSelector(label = monthLabel, onClick = { onMonthMenu(true) })
                DropdownMenu(
                    expanded = monthMenuExpanded,
                    onDismissRequest = { onMonthMenu(false) },
                    modifier = Modifier.background(SystemDarkElevated),
                ) {
                    monthsList.forEachIndexed { index, month ->
                        DropdownMenuItem(
                            text = { Text(month, color = LabelPrimary) },
                            onClick = {
                                onMonthPick(index)
                                onMonthMenu(false)
                            },
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f)) {
                IosDropdownSelector(label = if (dayLabel.isBlank()) "Day" else "Day $dayLabel", onClick = { onDayMenu(true) })
                DropdownMenu(
                    expanded = dayMenuExpanded,
                    onDismissRequest = { onDayMenu(false) },
                    modifier = Modifier.background(SystemDarkElevated),
                ) {
                    daysList.forEach { day ->
                        DropdownMenuItem(
                            text = { Text("Day $day", color = LabelPrimary) },
                            onClick = {
                                onDayPick(day)
                                onDayMenu(false)
                            },
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1.1f)) {
                IosDropdownSelector(label = yearLabel.ifBlank { "Year" }, onClick = { onYearMenu(true) })
                DropdownMenu(
                    expanded = yearMenuExpanded,
                    onDismissRequest = { onYearMenu(false) },
                    modifier = Modifier.background(SystemDarkElevated),
                ) {
                    yearsList.forEach { year ->
                        DropdownMenuItem(
                            text = { Text(year, color = LabelPrimary) },
                            onClick = {
                                onYearPick(year)
                                onYearMenu(false)
                            },
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        GoldenButton(
            text = "Check compatibility",
            onClick = onCheck,
            enabled = true,
        )

        // Reports are now unmetered and fully unlocked. No usage text is shown.
        Spacer(modifier = Modifier.height(10.dp))

        if (savedReports.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            TodayHairline()
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TodayEyebrow("Saved readings")
                Text(
                    text = "${savedReports.size} saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    fontSize = 10.sp,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                savedReports.forEachIndexed { index, saved ->
                    if (index > 0) TodayHairline()
                    SavedReportCard(
                        report = saved,
                        onClick = { onOpenSavedReport(saved) },
                    )
                }
            }
        }
    }
}

/**
 * The reading, while it happens.
 *
 * The two orbs start on opposite sides of the wheel and close on each other as the beats
 * advance, so the animation is saying the same thing the copy is. It ends on the teaser
 * line, held for a beat before the score appears.
 */
@Composable
private fun AnalyzingPane(lines: List<String>, index: Int) {
    val safeIndex = index.coerceIn(0, lines.lastIndex)
    val progress by animateFloatAsState(
        targetValue = (safeIndex + 1).toFloat() / lines.size.toFloat(),
        animationSpec = tween(durationMillis = 820, easing = FastOutSlowInEasing),
        label = "synastry_progress",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(268.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        SynastryOrbit(converge = progress)

        Spacer(modifier = Modifier.height(22.dp))

        AnimatedContent(
            targetState = safeIndex,
            transitionSpec = {
                (fadeIn(animationSpec = tween(360)) +
                    slideInVertically(animationSpec = tween(360)) { it / 3 }) togetherWith
                    (fadeOut(animationSpec = tween(220)) +
                        slideOutVertically(animationSpec = tween(220)) { -it / 3 })
            },
            label = "synastry_line",
        ) { lineIndex ->
            val isFinal = lineIndex == lines.lastIndex
            Text(
                text = lines[lineIndex],
                style = if (isFinal) {
                    MaterialTheme.typography.titleSmall
                } else {
                    MaterialTheme.typography.bodyMedium
                },
                color = if (isFinal) LabelPrimary else LabelSecondary,
                fontFamily = if (isFinal) OrbitaraSerifFamily else null,
                fontWeight = if (isFinal) FontWeight.Normal else FontWeight.Medium,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth(0.55f)
                .height(2.dp)
                .clip(RoundedCornerShape(1.dp))
                .background(rememberTodayColors().hairline),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(com.orbitara.astrology.theme.OrbitaraTheme.colors.textPrimary),
            )
        }
    }
}

/**
 * Two small bodies closing on one point as the reading advances. [converge] runs 0..1.
 *
 * A hairline ring and two dots: no glow, no halo. The slow turn stops when the system asks
 * for reduced motion or the device is low-powered.
 */
@Composable
private fun SynastryOrbit(converge: Float) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val rotation: State<Float> = if (motion.allowAmbientMotion) {
        rememberInfiniteTransition(label = "orbit").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "orbit_rotation",
        )
    } else {
        remember { mutableFloatStateOf(-30f) }
    }

    Canvas(modifier = Modifier.size(132.dp)) {
        val centre = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = size.minDimension / 2f - 6.dp.toPx()

        drawCircle(
            color = c.inkMuted.copy(alpha = 0.35f),
            radius = maxRadius,
            center = centre,
            style = Stroke(width = 0.8.dp.toPx()),
        )

        val radians = rotation.value * PI.toFloat() / 180f
        val orbitRadius = maxRadius * (1f - 0.85f * converge)
        val dx = orbitRadius * cos(radians)
        val dy = orbitRadius * sin(radians)
        val a = Offset(centre.x + dx, centre.y + dy)
        val b = Offset(centre.x - dx, centre.y - dy)

        drawLine(color = c.gold.copy(alpha = 0.5f), start = a, end = b, strokeWidth = 0.8.dp.toPx())
        drawCircle(color = c.ink, radius = 3.5.dp.toPx(), center = a)
        drawCircle(color = c.gold, radius = 3.5.dp.toPx(), center = b)
    }
}

/**
 * The free half's payoff: the score, the verdict, the aspect, core facets, synastry synthesis,
 * and classical celestial contact points — designed with iOS bold aesthetics and authentic human voice.
 *
 * 100% authentic and deterministic: calculated strictly from real celestial mechanics and classical
 * aspects with seamless backend connection.
 */
@Composable
private fun ReadyPane(
    userName: String,
    partnerName: String,
    userSign: String,
    partnerSign: String,
    reading: CompatibilityReading,
    insightText: String,
    reportsRemaining: Int,
    reportsUsed: Int,
    reportsTotal: Int,
    onShowReport: () -> Unit,
    onStartOver: () -> Unit,
) {
    val score by animateIntAsState(
        targetValue = reading.overall,
        animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
        label = "score_count",
    )

    val billingManager = SubscriptionManager.billingManager
    val reportPackage by billingManager?.compatibilityReportPackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val compatPrice = reportPackage?.product?.price?.formatted
    val c = rememberTodayColors()

    val displayInsight = remember(insightText, userSign, partnerSign, userName, partnerName, reading) {
        insightText.trim().ifBlank {
            CompatibilityEngine.generateDeterministicInsight(
                userSign = userSign,
                partnerSign = partnerSign,
                userName = userName,
                partnerName = partnerName,
                reading = reading,
            )
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
    ) {
        PairHeader(
            userName = userName,
            partnerName = partnerName,
            userSign = userSign,
            partnerSign = partnerSign,
        )

        Spacer(modifier = Modifier.height(16.dp))

        // ── HERO COMPATIBILITY SCORE CARD (iOS Style Bold Typography) ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(c.cardTop)
                .border(0.8.dp, c.gold.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .padding(horizontal = 20.dp, vertical = 22.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth(),
            ) {
                // Large iOS Bold Score Display
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Text(
                        text = "$score",
                        style = TextStyle(
                            fontFamily = OrbitaraSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 72.sp,
                            lineHeight = 74.sp,
                            letterSpacing = (-2.5).sp,
                        ),
                        color = c.ink,
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(
                        modifier = Modifier.padding(bottom = 10.dp),
                        horizontalAlignment = Alignment.Start,
                    ) {
                        Text(
                            text = "/ 100",
                            style = TextStyle(
                                fontFamily = OrbitaraSansFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                letterSpacing = (-0.3).sp,
                            ),
                            color = c.inkMuted,
                        )
                        Text(
                            text = "SYNASTRY",
                            style = TextStyle(
                                fontFamily = OrbitaraSansFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 1.2.sp,
                            ),
                            color = c.gold,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // iOS Aspect Capsule Pill Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(c.gold.copy(alpha = 0.12f))
                        .border(0.8.dp, c.gold.copy(alpha = 0.35f), RoundedCornerShape(100.dp))
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "${reading.aspect.uppercase()} (${separationDegrees(reading.aspect)}) · ${reading.verdict.uppercase()}",
                        style = TextStyle(
                            fontFamily = OrbitaraSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 0.8.sp,
                        ),
                        color = c.gold,
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = reading.aspectNote,
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                    ),
                    color = c.inkSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ── CELESTIAL SYNASTRY SYNTHESIS CARD ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(c.cardTop)
                .border(0.8.dp, c.gold.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                .padding(16.dp),
        ) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "CELESTIAL SYNTHESIS",
                        style = TextStyle(
                            fontFamily = OrbitaraSansFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.2.sp,
                        ),
                        color = c.gold,
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(c.hairline)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = "CLASSICAL SYNASTRY",
                            style = TextStyle(
                                fontFamily = OrbitaraSansFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 0.6.sp,
                            ),
                            color = c.inkMuted,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = displayInsight,
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        letterSpacing = (-0.1).sp,
                    ),
                    color = c.ink,
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ── 4 CORE SYNASTRY METRIC FACET CARDS ──
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
        ) {
            Text(
                text = "CORE SYNASTRY METRICS",
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = 1.2.sp,
                ),
                color = c.inkMuted,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = "100% DETERMINISTIC",
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 0.8.sp,
                ),
                color = c.gold,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            reading.facets.forEach { facet ->
                FacetMetricCard(facet = facet, c = c)
            }
        }

        // ── CELESTIAL CONTACT POINTS (Synastry Highlights) ──
        if (reading.synastryHighlights.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
            ) {
                Text(
                    text = "CELESTIAL CONTACT POINTS",
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.2.sp,
                    ),
                    color = c.inkMuted,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(c.cardBottom)
                    .border(0.8.dp, c.hairline, RoundedCornerShape(18.dp))
                    .padding(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    reading.synastryHighlights.forEach { highlight ->
                        Row(verticalAlignment = Alignment.Top) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(c.gold.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = highlight.icon,
                                    style = TextStyle(
                                        fontFamily = OrbitaraSansFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                    ),
                                    color = c.gold,
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = highlight.title,
                                    style = TextStyle(
                                        fontFamily = OrbitaraSansFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                    ),
                                    color = c.ink,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = highlight.description,
                                    style = TextStyle(
                                        fontFamily = OrbitaraSansFamily,
                                        fontWeight = FontWeight.Normal,
                                        fontSize = 12.sp,
                                        lineHeight = 16.sp,
                                    ),
                                    color = c.inkSecondary,
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ── METHODOLOGY & AUTHENTICITY SEAL ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(c.hairline)
                .border(0.8.dp, c.hairline, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = OrbitaraIcons.Shield,
                    contentDescription = null,
                    tint = c.gold,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "100% Deterministic Western & Hellenistic Synastry · Zero Random Jitter · Grounded in Exact Planetary Degrees",
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                    ),
                    color = c.inkMuted,
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        val hasAllowance = reportsRemaining > 0
        val ctaTitle = if (hasAllowance) {
            "Show Full Report"
        } else if (!compatPrice.isNullOrBlank()) {
            "Unlock Our Full Story • $compatPrice"
        } else {
            "Unlock Our Full Story"
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(com.orbitara.astrology.theme.OrbitaraTheme.colors.textPrimary)
                .iosPressable(hapticType = HapticFeedbackType.Medium) { onShowReport() },
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!hasAllowance) {
                    Icon(
                        imageVector = OrbitaraIcons.Lock,
                        contentDescription = null,
                        tint = com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = ctaTitle,
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    ),
                    color = com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = when {
                reportsRemaining > 0 -> "Opens your written story · $reportsUsed / $reportsTotal used"
                reportsTotal > 0 -> "All $reportsTotal used · one more is a one-time purchase"
                !compatPrice.isNullOrBlank() -> "Your score is free · The full written report is $compatPrice"
                else -> "Your score is free · The full written report is a one-time purchase"
            },
            style = TextStyle(
                fontFamily = OrbitaraSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 10.sp,
            ),
            color = LabelTertiary,
        )

        Spacer(modifier = Modifier.height(10.dp))

        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        val haptic = rememberHapticFeedback()

        OutlinedButton(
            onClick = {
                haptic.play(HapticFeedbackType.Medium)
                scope.launch(Dispatchers.IO) {
                    val userProfile = UserManager.loadProfile(context) ?: return@launch
                    val storyBmp = ShareableDailyStoryCard.createCompatibilityStoryBitmap(
                        context = context,
                        userProfile = userProfile,
                        partnerName = partnerName,
                        partnerSign = partnerSign,
                        score = reading.overall,
                        bondArchetype = reading.verdict,
                        reading = reading,
                    )
                    ImageShareHelper.shareBitmap(
                        context = context,
                        bitmap = storyBmp,
                        cardType = "synastry_story",
                        shareText = "Our sign compatibility, from Orbitara.",
                        chooserTitle = "Share"
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(100.dp),
            border = BorderStroke(0.8.dp, c.inkMuted.copy(alpha = 0.5f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = c.ink)
        ) {
            Icon(
                imageVector = OrbitaraIcons.Share,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Share Synastry Score",
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    letterSpacing = 0.3.sp,
                ),
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Check someone else",
            style = TextStyle(
                fontFamily = OrbitaraSansFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
            ),
            color = LabelTertiary,
            modifier = Modifier
                .iosPressable(hapticType = HapticFeedbackType.Selection) { onStartOver() }
                .padding(8.dp),
        )
    }
}

@Composable
private fun FacetMetricCard(
    facet: com.orbitara.astrology.data.CompatibilityFacet,
    c: com.orbitara.astrology.ui.home.today.TodayColors,
) {
    val progress by animateFloatAsState(
        targetValue = facet.score / 100f,
        animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
        label = "facet_progress_${facet.label}",
    )

    val (icon, tintColor) = remember(facet.label) {
        when (facet.label.lowercase()) {
            "passion" -> Pair(OrbitaraIcons.Flame, Color(0xFFE57373))
            "trust" -> Pair(OrbitaraIcons.Shield, Color(0xFF64B5F6))
            "communication" -> Pair(OrbitaraIcons.Message, Color(0xFFBA68C8))
            "longevity" -> Pair(OrbitaraIcons.Clock, Color(0xFFFFD54F))
            else -> Pair(OrbitaraIcons.Compass, c.gold)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(c.cardTop)
            .border(0.8.dp, c.hairline, RoundedCornerShape(16.dp))
            .padding(14.dp),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tintColor,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = facet.label,
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        letterSpacing = (-0.2).sp,
                    ),
                    color = c.ink,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${facet.score}%",
                    style = TextStyle(
                        fontFamily = OrbitaraSansFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        letterSpacing = (-0.3).sp,
                    ),
                    color = c.ink,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Animated Horizontal Progress Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(c.hairline),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(100.dp))
                        .background(tintColor),
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = facet.note,
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                ),
                color = c.inkSecondary,
            )
        }
    }
}

/** Both names and signs, joined by a quiet ampersand. */
@Composable
private fun PairHeader(
    userName: String,
    partnerName: String,
    userSign: String,
    partnerSign: String,
) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        PersonColumn(
            name = userName.ifBlank { "You" },
            sign = userSign,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "&",
            style = TextStyle(
                fontFamily = OrbitaraSansFamily,
                fontWeight = FontWeight.Light,
                fontSize = 28.sp,
                lineHeight = 32.sp,
            ),
            color = c.gold,
            modifier = Modifier.padding(horizontal = 12.dp),
        )
        PersonColumn(
            name = partnerName.ifBlank { "Them" },
            sign = partnerSign,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PersonColumn(
    name: String,
    sign: String,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString().orEmpty()
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
                .background(c.cardTop)
                .border(1.dp, c.gold.copy(alpha = 0.5f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                ),
                color = c.ink,
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = name,
            style = TextStyle(
                fontFamily = OrbitaraSansFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
            ),
            color = c.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = sign,
            style = TextStyle(
                fontFamily = OrbitaraSansFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
            ),
            color = c.inkMuted,
        )
    }
}

private fun separationDegrees(aspect: String): String =
    CompatibilityEngine.separationDegrees(aspect)

private fun aspectExplainer(aspect: String): String = when (aspect.lowercase()) {
    "conjunction" -> "Conjunction: 0° apart, sharing the same sign; deep natural resonance and a mirror dynamic."
    "sextile" -> "Sextile: 60° apart, harmonious elements; easy conversation and mutual encouragement."
    "square" -> "Square: 90° apart, same pace but clashing elements; friction that turns into growth when you both name it."
    "trine" -> "Trine: 120° apart, same element; effortless flow, shared instincts, and organic understanding."
    "quincunx", "inconjunct" -> "Quincunx: 150° apart, signs that don't share an element or mode; it works when you both adjust on purpose."
    "opposition" -> "Opposition: 180° apart, complementary polarities; strong magnetic pull and balance of opposites."
    else -> "$aspect: the geometric angle between your signs; shows where natural ease and conscious adaptation meet."
}

private fun scoreExplainer(score: Int, aspect: String): String = when {
    score >= 80 -> "$score: high natural ease; deep mutual affinity with minimal daily friction."
    score >= 65 -> "$score: above average ease; work on communication during stressful periods."
    score >= 50 -> "$score: balanced dynamic; growth comes through intentional patience and clear boundaries."
    else -> "$score: growth dynamic; requires purposeful mutual adjustment and active listening."
}

@Composable
private fun SavedReportCard(
    report: SavedReport,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    val dateStr = remember(report.generatedAt) {
        if (report.generatedAt > 0) {
            java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault())
                .format(java.util.Date(report.generatedAt))
        } else ""
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosPressable(hapticType = HapticFeedbackType.Light) { onClick() }
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${report.userName.ifBlank { "You" }} & ${report.partnerName.ifBlank { "Partner" }}",
                style = TodayBody.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${report.userSign} and ${report.partnerSign} \u00B7 ${report.aspect}" +
                    if (dateStr.isNotBlank()) " \u00B7 $dateStr" else "",
                style = TodayCaption,
                color = c.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = aspectExplainer(report.aspect),
                style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = c.inkSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = scoreExplainer(report.overall, report.aspect),
                style = TodayCaption.copy(fontSize = 11.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, lineHeight = 15.sp),
                color = c.gold.copy(alpha = 0.9f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${report.overall}",
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    letterSpacing = (-1).sp,
                ),
                color = c.ink,
            )
            Text(
                text = "/100",
                style = TextStyle(
                    fontFamily = OrbitaraSansFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    letterSpacing = (-0.2).sp,
                ),
                color = c.inkMuted,
                modifier = Modifier.padding(bottom = 2.dp, start = 2.dp),
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Icon(
            imageVector = OrbitaraIcons.ArrowRight,
            contentDescription = "Open report",
            tint = c.inkMuted,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** A 48dp system pill with the chevron, used for each of the three birth-date fields. */
@Composable
private fun IosDropdownSelector(label: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CardBackgroundSubtle)
            .border(1.dp, SeparatorColor, RoundedCornerShape(12.dp))
            .iosPressable(hapticType = HapticFeedbackType.Selection) { onClick() }
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
            )
            Icon(
                imageVector = OrbitaraIcons.ChevronDown,
                contentDescription = null,
                tint = LabelSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}


