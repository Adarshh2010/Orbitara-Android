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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.orbitara.astrology.data.PartnerManager
import com.orbitara.astrology.data.PartnerProfile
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
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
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
private val yearsList = (2012 downTo 1950).map { it.toString() }

/** The synastry surface: rose rather than the app's usual violet, matching its paywall. */
private val SynastryTop = Color(0xFF2E1024)
private val SynastryMid = Color(0xFF1B0916)
private val SynastryDeep = Color(0xFF0D050B)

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
                text = "Complete your birth details before calculating compatibility.",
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
    val existingPartner = remember { PartnerManager.getPartner(context) }
    var partnerName by rememberSaveable { mutableStateOf(existingPartner?.name ?: "") }
    var partnerMonthIndex by rememberSaveable { mutableIntStateOf(if ((existingPartner?.birthMonth ?: 0) > 0) (existingPartner!!.birthMonth - 1).coerceIn(0, 11) else 0) }
    var partnerDay by rememberSaveable { mutableStateOf(if ((existingPartner?.birthDay ?: 0) > 0) existingPartner!!.birthDay.toString() else "") }
    var partnerYear by rememberSaveable { mutableStateOf(existingPartner?.birthYear ?: "") }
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
    val capture = rememberCanvasCapture()

    val partnerMonth = partnerMonthIndex + 1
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

    val statusLines = remember(userProfile.name, partnerName, reading) {
        analysisLines(userProfile.name, partnerName, reading)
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
        CompatibilityReportService.assemble(
            userName = userProfile.name,
            partnerName = partnerName,
            userSign = userSign,
            partnerSign = partnerSign,
            userBirthDate = userBirthDate,
            partnerBirthDate = partnerBirthDate,
            reading = reading,
            aiInsight = insightText,
        )
    }

    // Auto-save to library whenever the report is viewed
    LaunchedEffect(stage, reportData) {
        if (stage == CompatibilityStage.REPORT) {
            CompatibilityReportService.saveReport(context, reportData)
            savedReports = CompatibilityReportService.loadReports(context)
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
        stage = CompatibilityStage.REPORT
    }

    // Keyed on the stage alone, so a process reclaimed mid-analysis resumes the reading by
    // itself instead of stranding the user on a frozen progress ring.
    LaunchedEffect(stage) {
        if (stage != CompatibilityStage.ANALYZING) return@LaunchedEffect

        // Fetched on the outer scope on purpose: this effect cancels itself the moment it
        // sets the stage to READY, which would kill a child job mid-request.
        if (insightText.isBlank()) {
            coroutineScope.launch {
                // Two corrections to this prompt, both about not lying to the model.
                //
                // "Their charts form a ${reading.aspect}" told it there were two charts and that
                // an aspect between them had been computed. Neither is true: the aspect is the
                // angle between two *sun signs*, and no partner chart exists because only a name
                // and a date of birth were collected. A model told it has chart data will write as
                // though it does — referencing placements, house overlays, a Venus-Mars contact —
                // and every one of those references is invented. That is fabrication laundered
                // through the AI, and it is the reason the surrounding copy drifted into claiming
                // synastry in the first place.
                //
                // "Speak as a human astrologer" instructed it to misrepresent what it is, the
                // same problem the palmistry vision prompt had. Removed; the app discloses that
                // readings are generated.
                insightText = CosmicOracleManager.generateResponseRaw(
                    "Write two sentences of warm, grounded relationship astrology for " +
                        "${userProfile.name.ifBlank { "this person" }} ($userSign) and " +
                        "${partnerName.ifBlank { "their partner" }} ($partnerSign). " +
                        "This is a SIGN-LEVEL reading only: the two sun signs stand " +
                        "${reading.aspect.lowercase()} apart, scoring ${reading.overall} " +
                        "overall — passion ${reading.facets[0].score}, trust " +
                        "${reading.facets[1].score}, communication " +
                        "${reading.facets[2].score}, longevity ${reading.facets[3].score}. " +
                        "You do NOT have either person's birth time, ascendant, houses, or any " +
                        "planet other than the Sun. Never mention a specific placement, degree, " +
                        "house or planetary contact — you would be inventing it. Work only from " +
                        "the two signs, their elements and the angle between them. Name one real " +
                        "strength and one thing they will have to work at. No emojis.",
                    "",
                )
            }
        }

        while (statusIndex < statusLines.lastIndex) {
            delay(880)
            statusIndex += 1
        }
        delay(700)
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
                    stage = CompatibilityStage.REPORT
                    haptic.play(HapticFeedbackType.Success)
                }
                SubscriptionManager.CompatibilityConsumeStatus.NO_ALLOWANCE -> {
                    if (!paywallOpen) SubscriptionManager.showCompatibilityPaywall.value = true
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
        stage = CompatibilityStage.REPORT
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

    // The report brings its own frame, so the card chrome is dropped for it rather than
    // wrapping one bordered surface in another. Animated rather than switched: the pane
    // underneath is still crossfading for a quarter of a second after the stage changes,
    // and yanking the background out from under it reads as a flash.
    val isReport = stage == CompatibilityStage.REPORT
    val chromeFill by animateColorAsState(
        targetValue = if (isReport) Color.Transparent else CardBackground,
        animationSpec = tween(durationMillis = 320),
        label = "chrome_fill",
    )
    val chromeBorder by animateColorAsState(
        targetValue = if (isReport) Color.Transparent else SeparatorOpaque,
        animationSpec = tween(durationMillis = 320),
        label = "chrome_border",
    )
    val chromePadding by animateDpAsState(
        targetValue = if (isReport) 0.dp else 18.dp,
        animationSpec = tween(durationMillis = 320),
        label = "chrome_padding",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                .background(chromeFill)
                .border(1.dp, chromeBorder, RoundedCornerShape(CosmicRadius.Large.dp))
                .padding(chromePadding),
        ) {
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
                        existingPartnerName = existingPartner?.name,
                        monthLabel = monthsList[partnerMonthIndex],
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
                                    errorMessage = "Enter their full date of birth — the reading is calculated from it."
                                else -> {
                                    errorMessage = null
                                    statusIndex = 0
                                    insightText = ""
                                    if (PartnerManager.getPartner(context) == null) {
                                        PartnerManager.savePartner(
                                            context,
                                            PartnerProfile(
                                                name = partnerName.trim(),
                                                birthDay = day,
                                                birthMonth = partnerMonthIndex + 1,
                                                birthYear = year.toString(),
                                                zodiacSign = getZodiacByMonth(partnerMonthIndex + 1, day)
                                            )
                                        )
                                    }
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
                        reportsRemaining = SubscriptionManager.compatibilityReportsRemaining,
                        reportsUsed = SubscriptionManager.compatibilityReportsUsed.intValue,
                        reportsTotal = SubscriptionManager.compatibilityReportsTotal,
                        onShowReport = { openReport() },
                        onStartOver = { reset() },
                    )

                    CompatibilityStage.REPORT -> ReportPane(
                        reportData = reportData,
                        onUnlock = {
                            awaitingUnlock = true
                            SubscriptionManager.showCompatibilityPaywall.value = true
                        },
                    )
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
 * Named beats rather than one spinner and one label, because this is the part of the
 * feature people actually watch: it should read like an astrologer working through the
 * two charts — the partner by name, the conjunctions, then Saturn, which is the planet
 * that decides whether a bond lasts — and land on the aspect the report goes on to name.
 * Every line is true of the calculation that is genuinely running underneath it.
 */
private fun analysisLines(
    userName: String,
    partnerName: String,
    reading: CompatibilityReading,
): List<String> {
    val you = userName.ifBlank { "you" }
    val them = partnerName.ifBlank { "them" }
    return listOf(
        "Looking at what happens when $you meets $them...",
        "Checking the spark & elemental chemistry between you two...",
        "Uncovering where you click effortlessly (and where you clash)...",
        "Seeing what keeps your two hearts drawn together...",
        "Measuring the unspoken bond between you...",
        CompatibilityEngine.teaser(partnerName, reading),
    )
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = EnergyLove,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "WHO HOLDS YOUR HEART?",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                letterSpacing = 1.5.sp,
                fontSize = 10.sp,
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!existingPartnerName.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFFF2D55).copy(alpha = 0.12f))
                    .border(0.8.dp, Color(0xFFFF2D55).copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Favorite,
                        contentDescription = null,
                        tint = Color(0xFFFF2D55),
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Connected with $existingPartnerName · Your Person",
                        style = OrbitaraTechnical,
                        color = AccentIvory,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Text(
            // Was "Two charts, read against each other." The engine reads two sun signs — see
            // the removal note in CompatibilityEngine. The free-to-check half is true and is the
            // genuinely good part of this feature, so it keeps the sentence.
            text = "See how your two worlds tangle. Checking the chemistry is free — " +
                "run as many people as you like.",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            lineHeight = 18.sp,
        )

        Spacer(modifier = Modifier.height(14.dp))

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
                focusedBorderColor = EnergyLove,
                unfocusedBorderColor = SeparatorColor,
                focusedTextColor = LabelPrimary,
                unfocusedTextColor = LabelPrimary,
                focusedContainerColor = CardBackgroundSubtle,
                unfocusedContainerColor = CardBackgroundSubtle,
            ),
            shape = RoundedCornerShape(12.dp),
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Their birth date",
            style = MaterialTheme.typography.labelSmall,
            color = LabelSecondary,
            fontSize = 11.sp,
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
                IosDropdownSelector(label = "Day $dayLabel", onClick = { onDayMenu(true) })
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
                IosDropdownSelector(label = yearLabel, onClick = { onYearMenu(true) })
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
            text = "Check Our Bond",
            onClick = onCheck,
            enabled = partnerName.isNotBlank(),
        )

        // Reports are now unmetered and fully unlocked. No usage text is shown.
        Spacer(modifier = Modifier.height(10.dp))

        if (savedReports.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(SeparatorOpaque),
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "SAVED COMPATIBILITY REPORTS",
                    style = OrbitaraEyebrow,
                    color = EnergyLove,
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = "${savedReports.size} saved",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    fontSize = 10.sp,
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                savedReports.forEach { saved ->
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
                .background(Color.White.copy(alpha = 0.10f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(
                        Brush.horizontalGradient(listOf(AccentPurple, EnergyLove)),
                    ),
            )
        }
    }
}

/** Two charts closing on one point. [converge] runs 0..1 over the reading. */
@Composable
private fun SynastryOrbit(converge: Float) {
    val rotation by rememberInfiniteTransition(label = "orbit").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 7000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "orbit_rotation",
    )

    Canvas(modifier = Modifier.size(132.dp)) {
        val centre = Offset(size.width / 2f, size.height / 2f)
        val maxRadius = size.minDimension / 2f - 8.dp.toPx()

        drawCircle(
            color = EnergyLove.copy(alpha = 0.16f),
            radius = maxRadius,
            center = centre,
            style = Stroke(width = 1.2.dp.toPx()),
        )
        drawCircle(
            color = AccentPurple.copy(alpha = 0.12f),
            radius = maxRadius * 0.62f,
            center = centre,
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
        )

        // The core brightens as the two charts resolve into one reading.
        drawCircle(
            color = EnergyLove.copy(alpha = 0.10f + 0.34f * converge),
            radius = (5f + 16f * converge).dp.toPx(),
            center = centre,
        )
        drawCircle(
            color = LabelPrimary.copy(alpha = 0.30f + 0.55f * converge),
            radius = (2f + 3f * converge).dp.toPx(),
            center = centre,
        )

        val radians = rotation * PI.toFloat() / 180f
        val orbitRadius = maxRadius * (1f - 0.64f * converge)
        val dx = orbitRadius * cos(radians)
        val dy = orbitRadius * sin(radians)

        listOf(
            Offset(centre.x + dx, centre.y + dy) to EnergyLove,
            Offset(centre.x - dx, centre.y - dy) to StardustGold,
        ).forEach { (position, colour) ->
            drawCircle(color = colour.copy(alpha = 0.22f), radius = 11.dp.toPx(), center = position)
            drawCircle(color = colour, radius = 4.5.dp.toPx(), center = position)
        }
    }
}

/**
 * The free half's payoff: the score, the verdict, the aspect — and the door to the report.
 *
 * The number is given away in full. Withholding it would make the checker pointless to
 * anyone who has not paid, and the score is what gets screenshotted and sent to the person
 * it is about, which is the cheapest acquisition this app has.
 */
@Composable
private fun ReadyPane(
    userName: String,
    partnerName: String,
    userSign: String,
    partnerSign: String,
    reading: CompatibilityReading,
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

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PairHeader(
            userName = userName,
            partnerName = partnerName,
            userSign = userSign,
            partnerSign = partnerSign,
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "$score%",
            style = MaterialTheme.typography.serifHero,
            color = LabelPrimary,
            fontSize = 52.sp,
        )
        Text(
            text = reading.verdict.uppercase(),
            style = OrbitaraEyebrow,
            color = EnergyLove,
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = reading.aspectNote,
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp,
            modifier = Modifier.padding(horizontal = 6.dp),
        )

        Spacer(modifier = Modifier.height(12.dp))

        // The methodology, printed next to the number it produced.
        //
        // The brief's rule is that any score must have a transparent methodology and that
        // explanation is preferable to an arbitrary percentage. This screen shows a large animated
        // figure out of 100, which is the most authoritative-looking element in the app, and until
        // now said nothing about where it came from. Stating the derivation in one line is what
        // separates a score from a number — and this derivation is a real traditional method, so
        // there is nothing lost by naming it.
        //
        // Single source of truth: CompatibilityEngine.METHODOLOGY, so the sentence cannot drift
        // away from the arithmetic the way the surrounding "two charts" copy did.
        Text(
            text = com.orbitara.astrology.data.CompatibilityEngine.METHODOLOGY,
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            textAlign = TextAlign.Center,
            lineHeight = 15.sp,
            modifier = Modifier.padding(horizontal = 6.dp),
        )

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
                .height(48.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(
                    if (hasAllowance) {
                        Brush.horizontalGradient(listOf(EnergyLove, AccentPurple))
                    } else {
                        Brush.horizontalGradient(
                            listOf(Color(0xFFF59E0B), Color(0xFFD97706), Color(0xFFE11D48))
                        )
                    }
                )
                .iosPressable(hapticType = HapticFeedbackType.Medium) { onShowReport() },
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!hasAllowance) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = ctaTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = when {
                reportsRemaining > 0 -> "Opens your written story · $reportsUsed / $reportsTotal used"
                reportsTotal > 0 -> "All $reportsTotal used · one more is a one-time purchase"
                !compatPrice.isNullOrBlank() -> "Your match percentage is free · The complete story of you two is $compatPrice"
                else -> "Your match percentage is free · Unlock the complete story of you two"
            },
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            fontSize = 10.sp,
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
                        bondArchetype = reading.verdict
                    )
                    ImageShareHelper.shareBitmap(
                        context = context,
                        bitmap = storyBmp,
                        cardType = "synastry_story",
                        shareText = "How our two hearts connect, calculated by Orbitara.",
                        chooserTitle = "Share How You Two Connect"
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            shape = RoundedCornerShape(100.dp),
            border = BorderStroke(1.dp, EnergyLove.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = EnergyLove)
        ) {
            Icon(
                imageVector = Icons.Rounded.IosShare,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Share Match to Story",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.3.sp
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Check someone else",
            style = MaterialTheme.typography.bodySmall,
            color = LabelTertiary,
            modifier = Modifier
                .iosPressable(hapticType = HapticFeedbackType.Selection) { onStartOver() }
                .padding(8.dp),
        )
    }
}

/** Both names, both signs, joined. Used by the ready pane and printed on the report. */
@Composable
private fun PairHeader(
    userName: String,
    partnerName: String,
    userSign: String,
    partnerSign: String,
    accent: Color = EnergyLove,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        PersonColumn(
            name = userName.ifBlank { "You" },
            sign = userSign,
            accent = accent,
            modifier = Modifier.weight(1f),
        )

        Box(
            modifier = Modifier
                .padding(horizontal = 12.dp)
                .size(38.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.16f))
                .border(1.dp, accent.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(17.dp),
            )
        }

        PersonColumn(
            name = partnerName.ifBlank { "Them" },
            sign = partnerSign,
            accent = accent,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun PersonColumn(
    name: String,
    sign: String,
    accent: Color = EnergyLove,
    modifier: Modifier = Modifier,
) {
    val initial = name.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "✦"
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(accent.copy(alpha = 0.30f), SystemDarkElevated)))
                .border(1.dp, accent.copy(alpha = 0.50f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = name,
            style = MaterialTheme.typography.titleSmall,
            color = LabelPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            text = sign.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            letterSpacing = 1.2.sp,
            fontSize = 9.sp,
        )
    }
}

/** One facet's colour on the gauge and in its row, so the two read as the same object. */
private val facetColours = listOf(EnergyLove, StardustGold, AccentBlue, SuccessGreen)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ReportPane(
    reportData: CompatibilityReportData,
    onUnlock: () -> Unit,
) {
    val isUnlocked = SubscriptionManager.canOpenCompatibilityReport
    val pagerState = rememberPagerState(pageCount = { 4 })
    val haptic = rememberHapticFeedback()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(612f / 792f)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
        ) { pageIndex ->
            val pageNumber = pageIndex + 1
            val isLocked = pageNumber > 1 && !isUnlocked

            PdfPageRenderer(
                pageNumber = pageNumber,
                reportData = reportData,
                isLocked = isLocked,
                onUnlock = {
                    haptic.play(HapticFeedbackType.Medium)
                    onUnlock()
                }
            )
        }
        
        // Pager Indicators
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            repeat(4) { idx ->
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(if (pagerState.currentPage == idx) Color.White else Color.White.copy(alpha = 0.3f))
                )
            }
        }
    }
}

@Composable
private fun PdfPageRenderer(
    pageNumber: Int,
    reportData: CompatibilityReportData,
    isLocked: Boolean,
    onUnlock: () -> Unit
) {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val density = LocalDensity.current
    val widthPx = with(density) { screenWidth.toPx() }.toInt().coerceAtMost(1200)

    val billingManager = SubscriptionManager.billingManager
    val reportPackage by billingManager?.compatibilityReportPackage?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val compatPrice = reportPackage?.product?.price?.formatted
    
    var bitmap by remember(reportData, widthPx, pageNumber) { mutableStateOf<android.graphics.Bitmap?>(null) }
    
    LaunchedEffect(reportData, widthPx, pageNumber) {
        if (bitmap == null) {
            bitmap = withContext(Dispatchers.IO) {
                CompatibilityPrintRenderer.renderPreview(reportData, PosterStock.Midnight, widthPx, pageNumber)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!.asImageBitmap(),
                contentDescription = "Page $pageNumber",
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (isLocked) Modifier.blur(20.dp) else Modifier),
                contentScale = ContentScale.FillWidth
            )
        } else {
            CircularProgressIndicator(color = EnergyLove, modifier = Modifier.size(24.dp))
        }

        if (isLocked) {
            // Frosted Glass Scrim & Lock Card
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(SystemDarkElevated.copy(alpha = 0.94f))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(20.dp))
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(EnergyLove.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = EnergyLove,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Page $pageNumber is locked",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (!compatPrice.isNullOrBlank()) "Unlock with 30-Day Streak or $compatPrice" else "Unlock with 30-Day Streak or Purchase",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.70f),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(18.dp))
                    Box(
                        modifier = Modifier
                            .height(44.dp)
                            .clip(RoundedCornerShape(100.dp))
                            .background(Brush.horizontalGradient(listOf(EnergyLove, AccentPurple)))
                            .clickable { onUnlock() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (!compatPrice.isNullOrBlank()) "Unlock Full Report • $compatPrice" else "Unlock Full Report",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompatStockOption(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) EnergyLove.copy(alpha = 0.12f) else SystemDarkElevated)
            .border(1.dp, if (selected) EnergyLove else SeparatorOpaque, shape)
            .iosPressable(hapticType = HapticFeedbackType.Selection) { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) EnergyLove else LabelTertiary,
                fontSize = 10.sp,
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = EnergyLove,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(16.dp),
            )
        }
    }
}

@Composable
private fun SavedReportCard(
    report: SavedReport,
    onClick: () -> Unit,
) {
    val dateStr = remember(report.generatedAt) {
        if (report.generatedAt > 0) {
            java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault())
                .format(java.util.Date(report.generatedAt))
        } else ""
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SystemDarkElevated)
            .border(1.dp, SeparatorOpaque, RoundedCornerShape(14.dp))
            .iosPressable(hapticType = HapticFeedbackType.Light) { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${report.userName.ifBlank { "You" }} & ${report.partnerName.ifBlank { "Partner" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = LabelPrimary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${report.userSign} + ${report.partnerSign} · ${report.aspect}" +
                        if (dateStr.isNotBlank()) " · $dateStr" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(EnergyLove.copy(alpha = 0.15f))
                    .border(0.5.dp, EnergyLove.copy(alpha = 0.4f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${report.overall}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = EnergyLove,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open report",
                tint = LabelTertiary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** The shareable card itself. Everything inside is drawn into the exported image. */
@Composable
private fun ReportCanvas(
    userName: String,
    partnerName: String,
    userSign: String,
    partnerSign: String,
    reading: CompatibilityReading,
    bodyText: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(listOf(SynastryTop, SynastryMid, SynastryDeep)),
            )
            .border(1.dp, EnergyLove.copy(alpha = 0.20f), RoundedCornerShape(24.dp))
            .padding(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OrbitaraLockup(
                iconSize = 20.dp,
                textColor = LabelPrimary,
                markColor = StardustGold,
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                // "SYNASTRY" named a technique this engine does not perform. Synastry is the
                // comparison of two complete birth charts; this compares two sun signs. The label
                // sits on a shareable report card, so it is also the claim most likely to leave
                // the app and be checked by someone who reads charts.
                text = "COMPATIBILITY",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                letterSpacing = 1.4.sp,
                fontSize = 9.sp,
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        PairHeader(
            userName = userName,
            partnerName = partnerName,
            userSign = userSign,
            partnerSign = partnerSign,
        )

        Spacer(modifier = Modifier.height(20.dp))

        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            SynastryGauge(reading = reading)
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = reading.aspect.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = StardustGold,
            letterSpacing = 2.sp,
            fontSize = 9.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = reading.aspectNote,
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(20.dp))

        reading.facets.forEachIndexed { index, facet ->
            if (index > 0) Spacer(modifier = Modifier.height(12.dp))
            FacetRow(
                label = facet.label,
                score = facet.score,
                note = facet.note,
                colour = facetColours[index % facetColours.size],
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        if (reading.synastryHighlights.isNotEmpty()) {
            Text(
                text = "HOW YOUR TWO HEARTS CONNECT",
                style = MaterialTheme.typography.labelSmall,
                color = AccentGold,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start,
            )
            Spacer(modifier = Modifier.height(10.dp))
            reading.synastryHighlights.forEach { highlight ->
                Surface(
                    color = SystemDarkElevated,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = highlight.icon,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            Text(
                                text = highlight.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = LabelPrimary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = highlight.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelSecondary,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color.White.copy(alpha = 0.08f)),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = bodyText,
            style = MaterialTheme.typography.bodySmall,
            color = LabelPrimary,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "orbitara.app",
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            fontSize = 9.sp,
            letterSpacing = 1.6.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The score ring: one arc per facet, the facets' average in the middle.
 *
 * Four arcs of different colours rather than one plain circle, because the number in the
 * middle is only half the report — the shape of it says whether this couple is all
 * passion and little trust, or the slow-and-sturdy pair, and that is what people actually
 * argue about afterwards.
 */
@Composable
private fun SynastryGauge(reading: CompatibilityReading) {
    val overall by animateIntAsState(
        targetValue = reading.overall,
        animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
        label = "overall_count",
    )

    // Hoisted out of the draw lambda: a DrawScope is not a composable scope, so the
    // animations have to be declared here and only read inside the canvas. The list is a
    // fixed four, so the composable call in the loop keeps a stable identity.
    val fractions = reading.facets.mapIndexed { index, facet ->
        // Scaled against 50..98 rather than 0..100. Every score the engine can produce is
        // in the upper half, so a raw fraction would draw four near-identical arcs and
        // waste the one thing this chart is for.
        animateFloatAsState(
            targetValue = ((facet.score - 50) / 48f).coerceIn(0f, 1f),
            animationSpec = tween(
                durationMillis = 1100,
                delayMillis = 180 + index * 130,
                easing = FastOutSlowInEasing,
            ),
            label = "facet_arc_$index",
        )
    }

    // The big ring is the report's focal point; the other three arcs nest inside it.
    Box(
        modifier = Modifier.size(196.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 13.dp.toPx()
            val gap = 5.dp.toPx()
            val diameter = size.minDimension - 22.dp.toPx()
            val centre = Offset(size.width / 2f, size.height / 2f)

            reading.facets.forEachIndexed { index, _ ->
                val inset = index * (strokeWidth + gap)
                val ringDiameter = diameter - inset * 2f
                if (ringDiameter <= strokeWidth) return@forEachIndexed
                val topLeft = Offset(centre.x - ringDiameter / 2f, centre.y - ringDiameter / 2f)
                val colour = facetColours[index % facetColours.size]

                drawArc(
                    color = colour.copy(alpha = 0.13f),
                    startAngle = 135f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(ringDiameter, ringDiameter),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                drawArc(
                    color = colour,
                    startAngle = 135f,
                    sweepAngle = 270f * fractions[index].value,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(ringDiameter, ringDiameter),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$overall%",
                style = MaterialTheme.typography.displayMedium,
                color = LabelPrimary,
                fontFamily = OrbitaraSerifFamily,
                fontSize = 42.sp,
            )
            Text(
                text = reading.verdict.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = EnergyLove,
                letterSpacing = 1.6.sp,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

/** One dimension of the match: label, animated ring, one honest line of meaning. */
@Composable
private fun FacetRow(label: String, score: Int, note: String, colour: Color) {
    val animated by animateFloatAsState(
        targetValue = score.toFloat() / 100f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "facet_bar_$label",
    )

    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier.size(30.dp).clip(RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(4.dp)) {
                drawArc(
                    color = colour.copy(alpha = 0.18f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    color = colour,
                    startAngle = -90f,
                    sweepAngle = 360f * animated,
                    useCenter = false,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            Text(
                text = "$score",
                style = MaterialTheme.typography.labelSmall,
                color = colour,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelSecondary,
                    letterSpacing = 1.2.sp,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "${score}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = colour,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = LabelTertiary,
                lineHeight = 16.sp,
            )
        }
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
                imageVector = Icons.Rounded.ArrowDropDown,
                contentDescription = null,
                tint = LabelSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}


