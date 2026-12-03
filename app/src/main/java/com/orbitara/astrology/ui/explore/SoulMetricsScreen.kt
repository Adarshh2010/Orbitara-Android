package com.orbitara.astrology.ui.explore

import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.data.NumerologyEngine
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.readings.NumberStories
import com.orbitara.astrology.data.readings.SoulNumbers
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodayReading
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.rememberTodayKey
import java.text.Normalizer
import java.time.LocalDate
import com.orbitara.astrology.ui.components.OrbitaraIcons

/**
 * Numerology: Life Path, Soul Urge and Destiny numbers.
 *
 * Each number comes from the user's birth date or name. The page explains which details are missing.
 */
@Composable
fun SoulMetricsScreen(
    userProfile: UserProfile,
    onBack: () -> Unit,
    onAskQuestion: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    // Back, including the predictive back gesture, is handled by the PredictiveBackPage around
    // this screen in ExploreScreen.

    val c = rememberTodayColors()
    val palette = OrbitaraTheme.colors
    val isPro by SubscriptionManager.isPremiumUser

    val epoch = AccountScopedData.epoch.intValue
    val openingEpoch = remember { epoch }
    if (epoch != openingEpoch) {
        LaunchedEffect(epoch) { onBack() }
        return
    }
    fun ask(question: String) {
        if (AccountScopedData.epoch.intValue == openingEpoch) onAskQuestion(question)
    }

    val dateKey = rememberTodayKey()
    val today = remember(dateKey) { LocalDate.parse(dateKey) }
    val reading = remember(userProfile, today.year) {
        SoulNumbers.read(
            Normalizer.normalize(userProfile.name, Normalizer.Form.NFD),
            userProfile.birthDay, userProfile.birthMonth, userProfile.birthYear, today.year,
        )
    }
    val results = reading.results
    val hasPath = results.any { it.kind == NumberStories.Kind.LIFE_PATH }
    val hasDestiny = results.any { it.kind == NumberStories.Kind.DESTINY }

    val missing: List<String> = buildList {
        if (!hasPath) add("Add your birth date in Profile to see Life Path, Personal Year, and Personal Day.")
        if (userProfile.name.isBlank()) {
            add("Add your full name in Profile to see your Soul Urge and Destiny numbers.")
        } else if (!hasDestiny) {
            add("Soul Urge and Destiny are available for names with Latin letters A to Z.")
        } else if (results.none { it.kind == NumberStories.Kind.SOUL_URGE }) {
            add("Soul Urge uses the vowels A, E, I, O and U in your name.")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.canvas)
            // This page sits over Explore; swallow taps so they do not reach the page underneath.
            // A bare gesture detector, not clickable: clickable would merge the whole page into one
            // node for screen readers.
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack, modifier = Modifier.offset(x = (-12).dp)) {
                    Icon(
                        imageVector = OrbitaraIcons.Close,
                        contentDescription = "Close",
                        tint = c.inkSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            com.orbitara.astrology.ui.components.SkyPhoto("whirlpool", Modifier.padding(bottom = 18.dp))
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Numerology",
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 40.sp,
                    lineHeight = 46.sp,
                ),
                color = c.ink,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Your birth date and name make three numbers. Here is how each one shows up in real life.",
                style = TodayBody,
                color = c.inkSecondary,
            )

            Spacer(modifier = Modifier.height(28.dp))

            results.forEach { result ->
                TodayHairline()
                // Only shown when it lands on the very number being read.
                val steps = remember(result, userProfile) {
                    when (result.kind) {
                        NumberStories.Kind.LIFE_PATH -> userProfile.birthYear.trim().toIntOrNull()
                            ?.let { com.orbitara.astrology.data.NumberSteps.lifePath(userProfile.birthDay, userProfile.birthMonth, it) }
                        NumberStories.Kind.SOUL_URGE -> com.orbitara.astrology.data.NumberSteps.soulUrge(userProfile.name)
                        NumberStories.Kind.DESTINY -> com.orbitara.astrology.data.NumberSteps.destiny(userProfile.name)
                    }?.takeIf { it.final == result.number }
                }
                NumberSection(result = result, isPro = isPro, onAsk = { ask(result.question()) }, steps = steps)
            }

            if (isPro) {
                val together = reading.together(userProfile.name)
                if (together != null) {
                    TodayHairline()
                    Text("How the three fit together", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 39.sp), color = c.ink, modifier = Modifier.padding(top = 28.dp, bottom = 14.dp))
                    Text(together, style = com.orbitara.astrology.ui.home.today.TodayReading, color = c.ink)
                    Spacer(Modifier.height(28.dp))
                }
            } else if (results.isNotEmpty()) {
                TodayHairline()
                Spacer(Modifier.height(24.dp))
                Text("Go deeper with Pro", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 39.sp), color = c.ink)
                Spacer(Modifier.height(12.dp))
                Text("The hard part of each number and how to handle it, one small thing to try for each, and how your three numbers fit together.", style = TodayBody, color = c.inkSecondary)
                Spacer(Modifier.height(18.dp))
                TodayPrimaryPill("See Pro options", onClick = {
                    if (AccountScopedData.epoch.intValue == openingEpoch) {
                        SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Numerology"))
                    }
                }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(28.dp))
            }

            if (missing.isNotEmpty()) {
                TodayHairline()
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Details for your reading",
                    style = TextStyle(
                        fontFamily = OrbitaraSerifFamily,
                        fontWeight = FontWeight.Normal,
                        fontSize = 24.sp,
                        lineHeight = 30.sp,
                    ),
                    color = c.ink,
                )
                Spacer(modifier = Modifier.height(8.dp))
                missing.forEach { line ->
                    Text(
                        text = line,
                        style = TodayBody,
                        color = c.inkSecondary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            TodayHairline()

            if (results.isNotEmpty()) {
                Spacer(modifier = Modifier.height(28.dp))
                TodayPrimaryPill(
                    text = "Ask about my numbers",
                    onClick = { ask(reading.question()) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(20.dp))

            }

            if (hasPath) com.orbitara.astrology.data.BirthdayNumbers.meaning(userProfile.birthDay)?.let { gift ->
                TodayHairline()
                Spacer(Modifier.height(22.dp))
                Text("YOUR BIRTHDAY", style = OrbitaraEyebrow, color = c.gold)
                Spacer(Modifier.height(6.dp))
                NumberHeading(userProfile.birthDay, "The day you were born")
                Spacer(Modifier.height(8.dp))
                Text(gift, style = TodayReading, color = c.ink)
                Spacer(Modifier.height(22.dp))
            }

            if (hasPath) {
                val year = NumerologyEngine.personalYear(userProfile.birthDay, userProfile.birthMonth, today.year)
                val day = NumerologyEngine.personalDay(userProfile.birthDay, userProfile.birthMonth, today)
                if (year != null) {
                    CalendarNumber("Your personal year", year, NumerologyEngine.personalYearMeaning(year).orEmpty(), "Ask about my year") {
                        if (LocalDate.now().year == today.year) {
                            ask("My personal year number for ${today.year} is $year. What does that traditionally mean, and how might it relate to my birth chart?")
                        }
                    }
                }
                if (day != null) {
                    CalendarNumber("Your personal day", day, NumerologyEngine.personalDayMeaning(day).orEmpty(), "Ask about my day") {
                        if (LocalDate.now() == today) {
                            ask("My personal day number for $today is $day. What theme could I reflect on today, and how might it relate to my birth chart?")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            // Generous clearance so all texts and action buttons scroll completely clear of the floating navigation dock
            Spacer(modifier = Modifier.height(140.dp))
        }
    }
}

@Composable
private fun NumberSection(
    result: SoulNumbers.Result,
    isPro: Boolean,
    onAsk: () -> Unit,
    steps: com.orbitara.astrology.data.NumberSteps.Steps? = null,
) {
    val chapter = remember(result) { NumberStories.chapter(result.number, result.kind) } ?: return
    val c = rememberTodayColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 22.dp)
    ) {
        Text(text = result.label.uppercase(), style = OrbitaraEyebrow, color = c.gold)
        Spacer(modifier = Modifier.height(6.dp))
        if (steps != null) NumberForming(steps, chapter.title) else NumberHeading(result.number, chapter.title)
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = chapter.opening, style = com.orbitara.astrology.ui.home.today.TodayReading, color = c.ink)
        NumberStories.lore(result.number)?.let { fact ->
            var expanded by rememberSaveable(result.label, result.number) { mutableStateOf(false) }
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(role = Role.Button) { expanded = !expanded }
                    .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Worth knowing", style = TodayBody, color = c.gold, modifier = Modifier.weight(1f))
                Icon(if (expanded) OrbitaraIcons.ChevronUp else OrbitaraIcons.ChevronDown, contentDescription = null, tint = c.gold)
            }
            if (expanded) {
                Text(fact, style = TodayBody, color = c.inkSecondary, modifier = Modifier.padding(bottom = 10.dp))
            }
        }
        if (isPro) {
            Spacer(Modifier.height(22.dp))
            Text("The part that takes practice", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 32.sp), color = c.ink)
            Spacer(Modifier.height(12.dp))
            Text(chapter.turningPoint, style = com.orbitara.astrology.ui.home.today.TodayReading, color = c.ink)
            Spacer(Modifier.height(20.dp))
            Text("Take this into your day", style = OrbitaraEyebrow, color = c.gold)
            Spacer(Modifier.height(10.dp))
            Text(chapter.practice, style = TodayReading, color = c.ink)
        }
        AskRow(text = "Ask about my ${result.label} number", onClick = onAsk)
    }
}

/**
 * A number shown being worked out: what it starts from, what is added, and what is left. The finished line stays above the number as its working. Nothing below moves.
 */
@Composable
internal fun NumberForming(steps: com.orbitara.astrology.data.NumberSteps.Steps, title: String) {
    val c = rememberTodayColors()
    val reduce = com.orbitara.astrology.utils.LocalMotionPreferences.current.reduceMotion
    val onScreen = com.orbitara.astrology.utils.rememberOnScreen()
    val lines = steps.lines
    var step by remember(steps) { mutableStateOf(if (reduce) lines.lastIndex else 0) }
    val number = remember(steps) { androidx.compose.animation.core.Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(steps, onScreen.seen) {
        if (reduce || !onScreen.seen) return@LaunchedEffect
        for (next in 1..lines.lastIndex) {
            kotlinx.coroutines.delay(1300)
            step = next
        }
        kotlinx.coroutines.delay(500)
        number.animateTo(1f, androidx.compose.animation.core.tween(1400, easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 0.61f, 0.2f, 1f)))
    }
    Column(onScreen.modifier.semantics(mergeDescendants = true) { contentDescription = "${lines.last()}. $title" }) {
        val style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 25.sp, fontFeatureSettings = "lnum, tnum")
        androidx.compose.foundation.layout.Box {
            // Holds the height of the longest line from the start, so a long name moves nothing.
            Text(lines.maxBy { it.length }, style = style, modifier = Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics { })
            androidx.compose.animation.Crossfade(
                targetState = step,
                animationSpec = androidx.compose.animation.core.tween(600),
                label = "number_working",
            ) { at -> Text(lines[at], style = style, color = c.inkSecondary) }
        }
        androidx.compose.foundation.layout.Box(
            Modifier.graphicsLayer {
                alpha = number.value
                translationY = (1f - number.value) * 10.dp.toPx()
            },
        ) { NumberHeading(steps.final, title) }
    }
}

@Composable
private fun CalendarNumber(label: String, number: Int, meaning: String, action: String, onAsk: () -> Unit) {
    val c = rememberTodayColors()
    TodayHairline()
    Spacer(Modifier.height(22.dp))
    Text(label, style = OrbitaraEyebrow, color = c.gold)
    Spacer(Modifier.height(6.dp))
    NumberHeading(number, meaning)
    AskRow(text = action, onClick = onAsk)
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun NumberHeading(number: Int, title: String) {
    val c = rememberTodayColors()
    val countStyle = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 48.sp, lineHeight = 54.sp)
    if (LocalDensity.current.fontScale >= 1.5f) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(number.toString(), style = countStyle, color = c.gold)
            Text(title, style = TodayBody, color = c.ink)
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(number.toString(), style = countStyle, color = c.gold)
            Text(title, style = TodayBody, color = c.ink, modifier = Modifier.weight(1f, fill = false))
        }
    }
}

@Composable
private fun AskRow(text: String, onClick: () -> Unit) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressable(role = Role.Button, onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = TodayBody,
            color = c.ink,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = OrbitaraIcons.ChevronRight,
            contentDescription = null,
            tint = c.inkMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}
