package com.orbitara.astrology.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.readings.NumberStories
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import com.orbitara.astrology.ui.components.OrbitaraIcons

/**
 * Numerology: Life Path, Soul Urge and Destiny numbers.
 *
 * Every number is worked out from the user's own birth date and name, and the working is shown
 * under it. There are no defaults: an earlier version filled a missing birth date with
 * 14 July 1995 and a missing name with fixed numbers, which showed strangers a made-up reading.
 * When something is missing the page says what to add instead.
 */
@Composable
fun SoulMetricsScreen(
    userProfile: UserProfile,
    onBack: () -> Unit,
    onAskQuestion: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    androidx.activity.compose.BackHandler(onBack = onBack)

    val c = rememberTodayColors()
    val palette = OrbitaraTheme.colors
    val isPro by SubscriptionManager.isPremiumUser

    val birthDate: LocalDate? = remember(userProfile) { validBirthDate(userProfile) }
    val nameLetters: String = remember(userProfile) { latinLetters(userProfile.name) }

    val results: List<NumberResult> = remember(birthDate, nameLetters) {
        buildList {
            if (birthDate != null) add(lifePathResult(birthDate))
            if (nameLetters.any { it in VOWELS }) add(soulUrgeResult(nameLetters))
            if (nameLetters.isNotEmpty()) add(destinyResult(nameLetters))
        }
    }

    val missing: List<String> = buildList {
        if (birthDate == null) add("Add your birth date in Profile to see your Life Path number.")
        if (userProfile.name.isBlank()) {
            add("Add your full name in Profile to see your Soul Urge and Destiny numbers.")
        } else if (nameLetters.isEmpty()) {
            add("Soul Urge and Destiny are worked out from the letters A to Z, so they need your name written in the Latin alphabet.")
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
        EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.rememberSkyPlate("soul_metrics"),
            placement = SkyPlacement.HeaderEnd,
            intensity = 0.55f,
        )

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

            Spacer(modifier = Modifier.height(8.dp))
            Text(text = "READINGS", style = OrbitaraEyebrow, color = c.gold)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Numerology",
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 38.sp,
                    lineHeight = 44.sp,
                ),
                color = c.ink,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "The way you move through life. What you want when nobody is asking. What you bring to the people around you. Three numbers, three sides of you.",
                style = TodayBody,
                color = c.inkSecondary,
            )

            Spacer(modifier = Modifier.height(28.dp))

            results.forEach { result ->
                TodayHairline()
                NumberSection(result = result, isPro = isPro)
            }

            if (isPro) {
                val together = NumberStories.together(userProfile.name,
                    results.firstOrNull { it.label == "Life Path" }?.number,
                    results.firstOrNull { it.label == "Soul Urge" }?.number,
                    results.firstOrNull { it.label == "Destiny" }?.number)
                if (together != null) {
                    TodayHairline()
                    Text("How the three fit together", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 28.sp, lineHeight = 36.sp), color = c.ink, modifier = Modifier.padding(top = 28.dp, bottom = 14.dp))
                    Text(together, style = TodayBody.copy(fontSize = 18.sp, lineHeight = 29.sp), color = c.ink)
                    Spacer(Modifier.height(28.dp))
                }
            } else if (results.isNotEmpty()) {
                TodayHairline()
                Spacer(Modifier.height(24.dp))
                Text("There’s another side to each number", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 28.sp, lineHeight = 36.sp), color = c.ink)
                Spacer(Modifier.height(12.dp))
                Text("Read the turning point in each chapter, a small idea to try, and how your three numbers fit together.", style = TodayBody, color = c.inkSecondary)
                Spacer(Modifier.height(18.dp))
                TodayPrimaryPill("Continue with Pro", onClick = {
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Numerology"))
                }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(28.dp))
            }

            if (missing.isNotEmpty()) {
                TodayHairline()
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = if (results.isEmpty()) "Nothing to calculate yet" else "Still missing",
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
                    onClick = {
                        SubscriptionManager.autoCategory.value = "Numerology"
                        onAskQuestion(askAllQuestion(results))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(20.dp))

                results.forEach { result ->
                    AskRow(
                        text = "Ask about my ${result.label} number",
                        onClick = {
                            SubscriptionManager.autoCategory.value =
                                if (result.label == "Soul Urge") "Soul Urge" else "Numerology"
                            onAskQuestion(
                                "My ${result.label} number is ${result.number}. What does it traditionally say about me?"
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Your numbers follow the Pythagorean numerology tradition, using the name and birth date in your profile.",
                style = TodayCaption,
                color = c.inkMuted,
            )
            // Generous clearance so all texts and action buttons scroll completely clear of the floating navigation dock
            Spacer(modifier = Modifier.height(140.dp))
        }
    }
}

@Composable
private fun NumberSection(result: NumberResult, isPro: Boolean) {
    val kind = when (result.label) {
        "Life Path" -> NumberStories.Kind.LIFE_PATH
        "Soul Urge" -> NumberStories.Kind.SOUL_URGE
        else -> NumberStories.Kind.DESTINY
    }
    val chapter = remember(result.number, kind) { NumberStories.chapter(result.number, kind) }
    var showWorking by androidx.compose.runtime.saveable.rememberSaveable(result.label, result.number) { mutableStateOf(false) }
    val c = rememberTodayColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 22.dp)
    ) {
        Text(text = result.label.uppercase(), style = OrbitaraEyebrow, color = c.gold)
        Spacer(modifier = Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = result.number.toString(),
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 56.sp,
                    lineHeight = 60.sp,
                ),
                color = c.ink,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = chapter?.title ?: result.theme,
                style = TextStyle(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 22.sp,
                    lineHeight = 28.sp,
                ),
                color = c.inkSecondary,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .padding(bottom = 8.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(text = chapter?.opening ?: result.meaning, style = TodayBody.copy(fontSize = 18.sp, lineHeight = 29.sp), color = c.ink)
        NumberStories.lore(result.number)?.let { fact ->
            Spacer(Modifier.height(20.dp))
            TodayHairline()
            Spacer(Modifier.height(14.dp))
            Text("Worth knowing", style = OrbitaraEyebrow, color = c.gold)
            Spacer(Modifier.height(8.dp))
            Text(fact, style = com.orbitara.astrology.theme.OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 26.sp), color = c.inkSecondary)
            Spacer(Modifier.height(14.dp))
            TodayHairline()
        }
        if (isPro && chapter != null) {
            Spacer(Modifier.height(22.dp))
            Text("The part that takes practice", style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 24.sp, lineHeight = 32.sp), color = c.ink)
            Spacer(Modifier.height(12.dp))
            Text(chapter.turningPoint, style = TodayBody.copy(fontSize = 18.sp, lineHeight = 29.sp), color = c.ink)
            Spacer(Modifier.height(20.dp))
            Text("Take this into your day", style = OrbitaraEyebrow, color = c.gold)
            Spacer(Modifier.height(10.dp))
            Text(chapter.practice, style = TodayBody, color = c.ink)
        }
        androidx.compose.material3.TextButton(onClick = { showWorking = !showWorking }) {
            Text(if (showWorking) "Hide the calculation" else "How your number is calculated", color = c.gold)
        }
        if (showWorking) Text(text = result.working, style = TodayCaption, color = c.inkMuted)
    }
}

@Composable
private fun AskRow(text: String, onClick: () -> Unit) {
    val c = rememberTodayColors()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressable(onClick = onClick)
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

// ── Calculation ─────────────────────────────────────────────────────────────

private data class NumberResult(
    val label: String,
    val number: Int,
    val theme: String,
    val meaning: String,
    /** The sum, written out, so the user can check it. */
    val working: String,
)

private val VOWELS = setOf('A', 'E', 'I', 'O', 'U')

/** Pythagorean letter values. */
private val LETTER_VALUES: Map<Char, Int> = mapOf(
    'A' to 1, 'J' to 1, 'S' to 1,
    'B' to 2, 'K' to 2, 'T' to 2,
    'C' to 3, 'L' to 3, 'U' to 3,
    'D' to 4, 'M' to 4, 'V' to 4,
    'E' to 5, 'N' to 5, 'W' to 5,
    'F' to 6, 'O' to 6, 'X' to 6,
    'G' to 7, 'P' to 7, 'Y' to 7,
    'H' to 8, 'Q' to 8, 'Z' to 8,
    'I' to 9, 'R' to 9,
)

/** The real birth date, or null when any part is missing or impossible (for example 31 February). */
private fun validBirthDate(profile: UserProfile): LocalDate? {
    val year = profile.birthYear.trim().toIntOrNull() ?: return null
    if (profile.birthDay !in 1..31 || profile.birthMonth !in 1..12) return null
    if (year < 1900 || year > LocalDate.now().year) return null
    return try {
        LocalDate.of(year, profile.birthMonth, profile.birthDay)
    } catch (_: Exception) {
        null
    }
}

/** The name's letters as A to Z, with accents removed (é becomes E). Other scripts are dropped. */
private fun latinLetters(name: String): String {
    val stripped = java.text.Normalizer.normalize(name, java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
    return stripped.uppercase().filter { it in 'A'..'Z' }
}

private fun digitSum(n: Int): Int {
    var sum = 0
    var t = kotlin.math.abs(n)
    while (t > 0) {
        sum += t % 10
        t /= 10
    }
    return sum
}

/** Reduce to 1 to 9, keeping the master numbers 11, 22 and 33. Returns the steps taken. */
private fun reduceWithSteps(n: Int): List<Int> {
    val steps = mutableListOf(n)
    var num = n
    while (num > 9 && num != 11 && num != 22 && num != 33) {
        num = digitSum(num)
        steps.add(num)
    }
    return steps
}

private fun stepsText(steps: List<Int>): String =
    if (steps.size <= 1) steps.first().toString() else steps.joinToString(" → ")

private fun lifePathResult(date: LocalDate): NumberResult {
    val day = reduceWithSteps(date.dayOfMonth).last()
    val month = reduceWithSteps(date.monthValue).last()
    val year = reduceWithSteps(date.year).last()
    val total = reduceWithSteps(day + month + year)
    val number = total.last()
    val formatted = date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))
    return NumberResult(
        label = "Life Path",
        number = number,
        theme = lifePathTheme(number),
        meaning = lifePathMeaning(number),
        working = "From $formatted: day $day, month $month, year $year. " +
            "$day + $month + $year = ${stepsText(total)}.",
    )
}

private fun soulUrgeResult(letters: String): NumberResult {
    val vowels = letters.filter { it in VOWELS }
    val sum = vowels.sumOf { LETTER_VALUES[it] ?: 0 }
    val steps = reduceWithSteps(sum)
    val number = steps.last()
    return NumberResult(
        label = "Soul Urge",
        number = number,
        theme = soulUrgeTheme(number),
        meaning = soulUrgeMeaning(number),
        working = "From the vowels in your name (${vowels.toList().joinToString(" ")}): ${stepsText(steps)}.",
    )
}

private fun destinyResult(letters: String): NumberResult {
    val sum = letters.sumOf { LETTER_VALUES[it] ?: 0 }
    val steps = reduceWithSteps(sum)
    val number = steps.last()
    return NumberResult(
        label = "Destiny",
        number = number,
        theme = lifePathTheme(number),
        meaning = destinyMeaning(number),
        working = "From all ${letters.length} letters of your name: ${stepsText(steps)}.",
    )
}

private fun askAllQuestion(results: List<NumberResult>): String {
    val list = results.joinToString(", ") { "${it.label} ${it.number}" }
    return "My numerology numbers are $list. Explain what each one traditionally means and how they fit together."
}

// ── Meanings: plain descriptions of what each number traditionally stands for ─

private fun lifePathTheme(number: Int): String = when (number) {
    1 -> "The starter"
    2 -> "The partner"
    3 -> "The communicator"
    4 -> "The builder"
    5 -> "The explorer"
    6 -> "The carer"
    7 -> "The thinker"
    8 -> "The organiser"
    9 -> "The giver"
    11 -> "The intuitive"
    22 -> "The planner"
    33 -> "The teacher"
    else -> ""
}

private fun lifePathMeaning(number: Int): String = when (number) {
    1 -> "Traditionally linked with independence and starting things. People with this number often like to set their own direction."
    2 -> "Traditionally linked with cooperation and patience. Often good at noticing what others need and keeping the peace."
    3 -> "Traditionally linked with expression and optimism. Often at ease with words, humour and making things."
    4 -> "Traditionally linked with steady work and structure. Often reliable, practical and good at finishing what they start."
    5 -> "Traditionally linked with change and curiosity. Often restless with routine and drawn to new places and ideas."
    6 -> "Traditionally linked with care and responsibility. Often the person others lean on at home and at work."
    7 -> "Traditionally linked with study and reflection. Often happiest with time alone to think things through."
    8 -> "Traditionally linked with ambition and management. Often comfortable taking charge of money and plans."
    9 -> "Traditionally linked with generosity and wide interests. Often drawn to causes bigger than themselves."
    11 -> "A master number, traditionally linked with intuition and ideals. It is also read as a 2, so patience and cooperation apply too."
    22 -> "A master number, traditionally linked with large, practical plans. It is also read as a 4, so steady work applies too."
    33 -> "A master number, traditionally linked with teaching and care. It is also read as a 6, so responsibility applies too."
    else -> ""
}

private fun soulUrgeTheme(number: Int): String = when (number) {
    1 -> "Wanting freedom"
    2 -> "Wanting closeness"
    3 -> "Wanting to be heard"
    4 -> "Wanting stability"
    5 -> "Wanting variety"
    6 -> "Wanting a warm home"
    7 -> "Wanting understanding"
    8 -> "Wanting control of your path"
    9 -> "Wanting to help"
    11 -> "Wanting meaning"
    22 -> "Wanting to build"
    33 -> "Wanting to care for others"
    else -> ""
}

private fun soulUrgeMeaning(number: Int): String = when (number) {
    1 -> "In numerology this points to a private wish to make your own choices without being steered."
    2 -> "In numerology this points to a private wish for calm, close relationships and feeling safe with people."
    3 -> "In numerology this points to a private wish to express yourself and be enjoyed for who you are."
    4 -> "In numerology this points to a private wish for order, routine and something solid to rely on."
    5 -> "In numerology this points to a private wish for movement, new experiences and room to change your mind."
    6 -> "In numerology this points to a private wish to look after people and live somewhere peaceful and cared for."
    7 -> "In numerology this points to a private wish for quiet, time to think and answers that hold up."
    8 -> "In numerology this points to a private wish to be self-sufficient and able to protect the people you love."
    9 -> "In numerology this points to a private wish to leave things better than you found them."
    11 -> "A master number. In numerology this points to a private wish to live by your ideals and inspire others."
    22 -> "A master number. In numerology this points to a private wish to make something that lasts."
    33 -> "A master number. In numerology this points to a private wish to ease other people's troubles."
    else -> ""
}

private fun destinyMeaning(number: Int): String = when (number) {
    1 -> "Traditionally read as strengths in leading, deciding and going first."
    2 -> "Traditionally read as strengths in teamwork, tact and bringing people together."
    3 -> "Traditionally read as strengths in writing, speaking and creative work."
    4 -> "Traditionally read as strengths in organising, building and seeing things through."
    5 -> "Traditionally read as strengths in adapting, travelling and selling ideas."
    6 -> "Traditionally read as strengths in caring, teaching and making spaces feel good."
    7 -> "Traditionally read as strengths in research, analysis and deep focus."
    8 -> "Traditionally read as strengths in business, money and managing people."
    9 -> "Traditionally read as strengths in the arts, service and big-picture thinking."
    11 -> "A master number, traditionally read as strengths in inspiring and guiding others."
    22 -> "A master number, traditionally read as strengths in turning big plans into real results."
    33 -> "A master number, traditionally read as strengths in mentoring and support."
    else -> ""
}
