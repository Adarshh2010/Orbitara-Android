package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import com.orbitara.astrology.data.CompatibilityReportSubject
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.AskDraftHandoff
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.CompatibilityEngine
import com.orbitara.astrology.data.RemoteAppConfig
import com.orbitara.astrology.data.partner.YourPerson
import com.orbitara.astrology.ui.compatibility.CompatibilityResultPane
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.getZodiacByMonth
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import androidx.compose.ui.text.TextStyle
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.data.CompatibilityReportService
import com.orbitara.astrology.data.SavedReport
import com.orbitara.astrology.utils.CompatibilityPrintRenderer
import java.time.LocalDate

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
    restore = { saved ->
        if (saved == "ANALYZING") CompatibilityStage.READY
        else runCatching { CompatibilityStage.valueOf(saved) }.getOrNull()
    },
)

private val monthsList = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December",
)

/** A free Sun-sign match, with a separate preview of the full report. */
@Composable
fun CompatibilityMatcher(
    userProfile: UserProfile,
    onNavigateToAsk: () -> Unit = {},
    modifier: Modifier = Modifier,
    /** A saved reading to reopen on arrival (the Profile library hands one over). */
    initialSaved: SavedReport? = null,
    initialPerson: YourPerson.Person? = null,
) {
    val context = LocalContext.current
    val today = LocalDate.now()
    val readerYear = userProfile.birthYear.toIntOrNull() ?: 2000
    val readerDate = runCatching { LocalDate.of(readerYear, userProfile.birthMonth, userProfile.birthDay) }.getOrNull()
    if (readerDate == null || readerYear !in 1900..today.year) {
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
    val userSign = userProfile.zodiacSign?.name ?: getZodiacByMonth(readerDate.monthValue, readerDate.dayOfMonth).name
    fun currentOwner() = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
    val owner = remember { currentOwner() }
    val accountEpoch = remember { AccountScopedData.epoch.intValue }
    if (accountEpoch != AccountScopedData.epoch.intValue || owner != currentOwner()) return

    var stage by rememberSaveable(stateSaver = CompatibilityStageSaver) {
        mutableStateOf(if (initialPerson == null) CompatibilityStage.INPUT else CompatibilityStage.READY)
    }
    // The partner is entered here, for this reading only. It is never taken from or written
    // to "Your person": the founder keeps the two completely separate.
    var partnerName by rememberSaveable { mutableStateOf(initialPerson?.name.orEmpty()) }
    // -1 until a month is chosen: a pre-selected January would be a birth date nobody entered.
    var partnerMonthIndex by rememberSaveable { mutableIntStateOf((initialPerson?.month ?: 0) - 1) }
    var partnerDay by rememberSaveable { mutableStateOf(initialPerson?.day?.toString().orEmpty()) }
    var partnerYear by rememberSaveable { mutableStateOf(initialPerson?.year?.toString().orEmpty()) }
    // Optional: with both, the full report reads their exact Moon.
    var partnerTime by rememberSaveable { mutableStateOf(initialPerson?.birthTime.orEmpty()) }
    var partnerPlace by rememberSaveable { mutableStateOf(initialPerson?.birthPlace.orEmpty()) }
    var insightText by rememberSaveable { mutableStateOf("") }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    val haptic = rememberHapticFeedback()
    val reduceMotion = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion

    val partnerMonth = partnerMonthIndex + 1
    val partnerDayValue = partnerDay.toIntOrNull() ?: 0
    val partnerYearValue = partnerYear.toIntOrNull() ?: 0
    val name = remember(partnerName) { YourPerson.cleanName(partnerName) }
    val partnerDate = remember(partnerYearValue, partnerMonth, partnerDayValue) {
        runCatching { LocalDate.of(partnerYearValue, partnerMonth, partnerDayValue) }.getOrNull()
    }
    val hasMatch = name.isNotEmpty() && partnerDate != null &&
        partnerDate.year >= 1900 && !partnerDate.isAfter(today)
    val displayedStage = if (hasMatch) stage else CompatibilityStage.INPUT
    val partnerSign = remember(partnerDate) {
        if (partnerDate != null) getZodiacByMonth(partnerMonth, partnerDayValue).name else ""
    }

    val reading = remember(displayedStage, userSign, readerDate, partnerSign, partnerDate) {
        if (displayedStage == CompatibilityStage.INPUT || partnerDate == null) null
        else CompatibilityEngine.read(
            userSign = userSign,
            partnerSign = partnerSign,
            userDay = readerDate.dayOfMonth,
            userMonth = readerDate.monthValue,
            partnerDay = partnerDate.dayOfMonth,
            partnerMonth = partnerDate.monthValue,
        )
    }

    var savedReports by remember {
        mutableStateOf(CompatibilityReportService.loadReports(context))
    }

    fun openSavedReport(saved: SavedReport) {
        haptic.play(HapticFeedbackType.Medium)
        partnerName = saved.partnerName
        // A saved reading keeps only the birth date; its time and place are not stored.
        partnerTime = ""
        partnerPlace = ""
        // Saved dates come in more than one shape ("15 July 1994", "15 Jul 1994", ISO), so the
        // report renderer's tolerant parser reads them. A strict full-month match left the month
        // unset for short names, which cleared the report subject and made the tap look dead.
        val date = CompatibilityPrintRenderer.parseBirthDate(saved.partnerBirthDate)?.let { (d, m, y) ->
            runCatching { LocalDate.of(y, m, d) }.getOrNull()
        }
        partnerDay = date?.dayOfMonth?.toString() ?: ""
        partnerMonthIndex = date?.monthValue?.minus(1) ?: -1
        partnerYear = date?.year?.toString() ?: ""
        insightText = saved.aiInsight
        errorMessage = null
        if (date != null && date.year >= 1900 && !date.isAfter(today) && partnerName.isNotBlank()) {
            stage = CompatibilityStage.READY
        } else {
            stage = CompatibilityStage.INPUT
            errorMessage = "This saved reading is missing a valid birth date. Enter it to see the reading again."
        }
    }

    LaunchedEffect(initialSaved) {
        initialSaved?.let { openSavedReport(it) }
    }

    fun openReport() {
        if (!hasMatch || reading == null || partnerDate == null ||
            accountEpoch != AccountScopedData.epoch.intValue || owner != currentOwner()
        ) return
        haptic.play(HapticFeedbackType.Medium)
        errorMessage = null

        val reportData = CompatibilityReportService.assemble(
            userName = userProfile.name,
            partnerName = name,
            userSign = userSign,
            partnerSign = partnerSign,
            userBirthDate = "${readerDate.dayOfMonth} ${monthsList[readerDate.monthValue - 1]} ${userProfile.birthYear}".trim(),
            partnerBirthDate = "${partnerDate.dayOfMonth} ${monthsList[partnerDate.monthValue - 1]} ${partnerDate.year}",
            reading = reading,
            aiInsight = insightText.ifBlank {
                CompatibilityEngine.generateDeterministicInsight(userSign, partnerSign, userProfile.name, name, reading)
            },
        )
        CompatibilityReportSubject.set(
            name, partnerDate.dayOfMonth, partnerDate.monthValue, partnerDate.year, partnerTime, partnerPlace,
        )
        CompatibilityReportService.saveReport(context, reportData)
        savedReports = CompatibilityReportService.loadReports(context)
        SubscriptionManager.showCompatibilityPaywall.value = true
    }

    fun reset() {
        haptic.play(HapticFeedbackType.Light)
        stage = CompatibilityStage.INPUT
        partnerName = ""
        partnerMonthIndex = -1
        partnerDay = ""
        partnerYear = ""
        partnerTime = ""
        partnerPlace = ""
        insightText = ""
        errorMessage = null
    }

    fun askAboutMatch() {
        if (!hasMatch || owner == null || currentOwner() != owner ||
            accountEpoch != AccountScopedData.epoch.intValue || !RemoteAppConfig.isEnabled("compatibility")
        ) return
        if (initialPerson != null) {
            if (YourPerson.prepareAskDraft(initialPerson)) onNavigateToAsk()
            return
        }
        SubscriptionManager.autoSubmitQuestion.value = ""
        SubscriptionManager.autoCategory.value = ""
        SubscriptionManager.prefillQuestion.value = ""
        AskDraftHandoff.offer(
            owner,
            "My Sun sign is $userSign and theirs is $partnerSign. Where might we understand each other easily, and what’s one difference worth talking through?",
            topic = "Love",
        )
        onNavigateToAsk()
    }

    // Back keeps the form intact so a reader can correct a date.
    androidx.activity.compose.BackHandler(enabled = initialPerson == null && displayedStage == CompatibilityStage.READY) {
        stage = CompatibilityStage.INPUT
    }

    // No card of its own: ExploreToolPage already supplies the canvas, title and Done button.
    Column(modifier = modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth()) {
            AnimatedContent(
                targetState = displayedStage,
                transitionSpec = {
                    fadeIn(animationSpec = tween(420)) togetherWith
                        fadeOut(animationSpec = tween(240))
                },
                label = "compatibility_stage",
            ) { target ->
                when (target) {
                    CompatibilityStage.INPUT -> MatcherInput(
                        yourSign = userSign,
                        partnerName = partnerName,
                        onPartnerNameChange = {
                            partnerName = it
                            errorMessage = null
                        },
                        month = partnerMonth,
                        day = partnerDayValue,
                        year = partnerYear.toIntOrNull(),
                        onMonthPick = {
                            partnerMonthIndex = it - 1
                            errorMessage = null
                        },
                        onDayPick = {
                            partnerDay = it.takeIf { day -> day > 0 }?.toString().orEmpty()
                            errorMessage = null
                        },
                        onYearPick = {
                            partnerYear = it?.toString().orEmpty()
                            errorMessage = null
                        },
                        partnerTime = partnerTime,
                        partnerPlace = partnerPlace,
                        onPartnerTime = { partnerTime = it },
                        onPartnerPlace = { partnerPlace = it },
                        savedReports = savedReports,
                        onOpenSavedReport = { openSavedReport(it) },
                        onCheck = {
                            val problem = when {
                                name.isBlank() -> "Add their name."
                                partnerMonth == 0 || partnerDayValue == 0 || partnerYearValue == 0 ->
                                    "Enter their full date of birth."
                                else -> YourPerson.validate(name, partnerDayValue, partnerMonth, partnerYearValue)
                            }
                            errorMessage = problem
                            if (problem == null) {
                                partnerName = name
                                insightText = ""
                                // The two orbits meet first, then the reading; straight to it under reduce-motion.
                                stage = if (reduceMotion) CompatibilityStage.READY else CompatibilityStage.ANALYZING
                                if (reduceMotion) haptic.play(HapticFeedbackType.Success)
                                com.orbitara.astrology.data.AnalyticsManager.logFeatureUsed("compatibility")
                            }
                        },
                    )

                    CompatibilityStage.ANALYZING -> com.orbitara.astrology.ui.compatibility.MatchRitual(
                        yourSign = userSign,
                        theirSign = partnerSign,
                        onDone = {
                            if (stage == CompatibilityStage.ANALYZING) {
                                stage = CompatibilityStage.READY
                                haptic.play(HapticFeedbackType.Success)
                            }
                        },
                    )

                    CompatibilityStage.READY -> if (reading != null) CompatibilityResultPane(
                        userName = userProfile.name,
                        partnerName = name,
                        userSign = userSign,
                        partnerSign = partnerSign,
                        reading = reading,
                        onShowReport = { openReport() },
                        onStartOver = if (initialPerson == null) ({ reset() }) else null,
                        onAskAboutMatch = if (owner != null) ({ askAboutMatch() }) else null,
                        moons = remember(userProfile, readerDate, partnerDate) {
                            partnerDate?.let {
                                val yours = com.orbitara.astrology.data.BirthMoon.of(com.orbitara.astrology.data.NatalChartCache.get(userProfile))
                                    ?: com.orbitara.astrology.data.BirthMoon.on(readerDate)
                                yours to com.orbitara.astrology.data.BirthMoon.on(it)
                            }
                        },
                    )

                    CompatibilityStage.REPORT -> {
                        LaunchedEffect(Unit) {
                            openReport()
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

@Composable
private fun MatcherInput(
    yourSign: String,
    partnerName: String,
    onPartnerNameChange: (String) -> Unit,
    month: Int,
    day: Int,
    year: Int?,
    onMonthPick: (Int) -> Unit,
    onDayPick: (Int) -> Unit,
    onYearPick: (Int?) -> Unit,
    partnerTime: String = "",
    partnerPlace: String = "",
    onPartnerTime: (String) -> Unit = {},
    onPartnerPlace: (String) -> Unit = {},
    savedReports: List<SavedReport> = emptyList(),
    onOpenSavedReport: (SavedReport) -> Unit = {},
    onCheck: () -> Unit,
) {
    Column {
        // Their sign is known from the day and month alone, so it appears before the year does.
        com.orbitara.astrology.ui.compatibility.MatchPair(
            yourSign = yourSign,
            theirSign = if (month in 1..12 && day in 1..31) getZodiacByMonth(month, day).name else null,
            modifier = Modifier.padding(bottom = 26.dp),
        )
        TodayEyebrow("Their details")
        Spacer(modifier = Modifier.height(12.dp))

        Text(text = "Their name", style = TodayCaption, color = rememberTodayColors().inkMuted)
        androidx.compose.foundation.text.BasicTextField(
            value = partnerName,
            onValueChange = onPartnerNameChange,
            singleLine = true,
            textStyle = TodayBody.copy(color = rememberTodayColors().ink),
            cursorBrush = androidx.compose.ui.graphics.SolidColor(AccentGold),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words,
            ),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = "Their name" },
            decorationBox = { inner ->
                Box(Modifier.fillMaxWidth().heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) {
                    if (partnerName.isEmpty()) Text("Add a name", style = TodayBody, color = rememberTodayColors().inkMuted)
                    inner()
                }
            },
        )
        TodayHairline()

        Spacer(modifier = Modifier.height(22.dp))

        Text(
            text = "Date of birth",
            style = TodayCaption,
            color = LabelSecondary,
        )

        Spacer(modifier = Modifier.height(6.dp))

        // The app's one date picker, the same everywhere a date is asked for.
        DateDropdowns(
            day = day,
            month = month,
            year = year,
            onDay = onDayPick,
            onMonth = onMonthPick,
            onYear = onYearPick,
            years = remember { (LocalDate.now().year downTo 1900).toList() },
        )

        Spacer(modifier = Modifier.height(20.dp))
        com.orbitara.astrology.ui.partner.OptionalBirthMoment(
            forName = partnerName,
            birthTime = partnerTime,
            birthPlace = partnerPlace,
            onBirthTime = onPartnerTime,
            onBirthPlace = onPartnerPlace,
            labelStyle = TodayCaption,
            valueStyle = TodayBody,
        )

        Spacer(modifier = Modifier.height(22.dp))

        GoldenButton(
            text = "Check compatibility",
            onClick = onCheck,
            enabled = true,
        )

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
                    fontSize = 12.sp,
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
                style = TodayCaption.copy(fontSize = 12.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Normal, lineHeight = 16.sp),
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
                    fontSize = 12.sp,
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
            .heightIn(min = 48.dp)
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


