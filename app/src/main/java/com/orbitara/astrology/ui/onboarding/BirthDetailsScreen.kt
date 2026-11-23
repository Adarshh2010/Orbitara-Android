package com.orbitara.astrology.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.onboarding.cinematic.CinematicContinueButton
import java.time.LocalDate

/**
 * Who the reader is, one question at a time: first name, birthday, then which describes them.
 *
 * The birthday is typed into three boxes and read back before it is accepted ("You're 27.
 * Born on a Friday, with the Sun in Capricorn under a waxing crescent Moon."). Every reading
 * is built on this date, so it is worth a second look, and seeing it as a person rather than
 * as digits is when a wrong year gets noticed.
 */
@Composable
fun BirthDetailsScreen(
    onNext: () -> Unit,
    initialName: String = "",
    initialDay: Int = 0,
    initialMonth: Int = 0,
    initialYear: String = "",
    initialGender: String = "",
    onDetailsCollected: (name: String, day: Int, month: Int, year: String, gender: String, time: String, place: String) -> Unit = { _, _, _, _, _, _, _ -> },
    modifier: Modifier = Modifier,
    /** Which question to open on (0 name, 1 birthday, 2 which describes you), and whether the birthday check is up. */
    initialStage: Int = 0,
    initialConfirming: Boolean = false,
    onStageChanged: (Int) -> Unit = {},
) {
    val c = rememberTodayColors()
    val keyboard = LocalSoftwareKeyboardController.current

    var name by rememberSaveable(initialName) { mutableStateOf(initialName.trim()) }
    var dayText by rememberSaveable(initialDay) { mutableStateOf(if (initialDay > 0) initialDay.toString().padStart(2, '0') else "") }
    var monthText by rememberSaveable(initialMonth) { mutableStateOf(if (initialMonth > 0) initialMonth.toString().padStart(2, '0') else "") }
    var yearText by rememberSaveable(initialYear) { mutableStateOf(initialYear.trim()) }
    var gender by rememberSaveable(initialGender) { mutableStateOf(initialGender) }
    var stage by rememberSaveable { mutableIntStateOf(initialStage.coerceIn(0, 2)) }
    var confirming by rememberSaveable { mutableStateOf(initialConfirming) }

    val day = dayText.toIntOrNull() ?: 0
    val month = monthText.toIntOrNull() ?: 0
    val year = yearText.toIntOrNull()
    val thisYear = LocalDate.now().year
    val birth: LocalDate? = if (year != null && yearText.length == 4 && isValidCalendarDate(day, month, year))
        runCatching { LocalDate.of(year, month, day) }.getOrNull() else null
    val dateProblem: String? = when {
        yearText.length < 4 || dayText.isEmpty() || monthText.isEmpty() -> null
        birth == null -> "That date doesn't exist. Check the day and month."
        birth.isAfter(LocalDate.now()) -> "That date is in the future."
        year!! < 1900 -> "Check the year."
        year > thisYear - 13 -> "Orbitara is for people 13 and older."
        else -> null
    }
    val dateReady = birth != null && dateProblem == null

    // The parent keeps every answer as it is typed, so going back never loses anything.
    LaunchedEffect(name, day, month, yearText, gender) {
        onDetailsCollected(name.trim(), day, month, yearText, gender, "", "")
    }

    LaunchedEffect(stage) { onStageChanged(stage) }

    BackHandler(enabled = stage > 0 || confirming) {
        if (confirming) confirming = false else stage -= 1
    }

    AnimatedContent(
        targetState = stage,
        transitionSpec = { fadeIn(tween(320)) togetherWith fadeOut(tween(180)) },
        label = "about_you",
        modifier = modifier,
    ) { s ->
        when (s) {
            0 -> {
                val focus = remember { FocusRequester() }
                OnboardingQuestion(
                    headline = "What's your first name?",
                    sub = "It's how your readings will greet you.",
                    button = {
                        CinematicContinueButton(
                            text = "Continue",
                            onClick = { stage = 1 },
                            enabled = name.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                ) {
                    OnboardingField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        placeholder = "First name",
                        focusRequester = focus,
                        onDone = { if (name.isNotBlank()) stage = 1 },
                    )
                    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
                }
            }
            1 -> OnboardingQuestion(
                headline = "When's your birthday?",
                sub = "Your Sun and Moon are worked out from it.",
                button = {
                    CinematicContinueButton(
                        text = "Continue",
                        onClick = { keyboard?.hide(); confirming = true },
                        enabled = dateReady,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
                overlay = {
                    val b = birth
                    ConfirmCard(
                        visible = confirming && b != null,
                        title = b?.let { "You're ${BirthFacts.age(it)}" }.orEmpty(),
                        body = b?.let { "${BirthFacts.line(it)} Make sure it's right: your whole chart is built on this date." }.orEmpty(),
                        onEdit = { confirming = false },
                        onConfirm = { confirming = false; stage = 2 },
                    )
                },
            ) {
                com.orbitara.astrology.ui.components.DateDropdowns(
                    day = day, month = month, year = year,
                    onDay = { dayText = it.toString() },
                    onMonth = { monthText = it.toString() },
                    onYear = { yearText = it?.toString().orEmpty() },
                    years = remember { (LocalDate.now().year - 13 downTo 1930).toList() },
                )
                dateProblem?.let {
                    Spacer(Modifier.height(16.dp))
                    Text(it, style = TodayCaption.copy(fontSize = 15.sp), color = c.inkSecondary, textAlign = TextAlign.Center)
                }
            }
            else -> OnboardingQuestion(
                headline = "Which describes you?",
                sub = "So your readings speak to you, not to everyone.",
                button = {
                    CinematicContinueButton(
                        text = "Continue",
                        onClick = {
                            onDetailsCollected(name.trim(), day, month, yearText, gender, "", "")
                            onNext()
                        },
                        enabled = name.isNotBlank() && dateReady && gender in GENDER_VALUES,
                        modifier = Modifier.fillMaxWidth(),
                    )
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GENDER_OPTIONS.forEach { (value, label) ->
                        ChoiceRow(label, selected = gender.equals(value, ignoreCase = true), onClick = { gender = value })
                    }
                }
            }
        }
    }
}

/** Stored value to label. Values stay "Female"/"Male" so existing profiles keep working. */
private val GENDER_OPTIONS = listOf("Female" to "Woman", "Male" to "Man", "Non-binary" to "Non-binary")
private val GENDER_VALUES = GENDER_OPTIONS.map { it.first }.toSet()
