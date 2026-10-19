package com.orbitara.astrology.ui.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.PlanetaryTransitEngine
import com.orbitara.astrology.theme.OrbitaraSerifFamily
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

/**
 * One question per screen, the way the best onboarding flows are paced: a large serif question,
 * at most one short line under it, the answer, and one button. Nothing else competes.
 */
@Composable
internal fun OnboardingQuestion(
    headline: String,
    modifier: Modifier = Modifier,
    sub: String? = null,
    button: @Composable () -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = rememberTodayColors()
    Box(modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().imePadding().padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(84.dp))
            Text(
                headline,
                style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 38.sp, lineHeight = 43.sp, letterSpacing = (-0.4).sp),
                color = c.ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 420.dp),
            )
            if (sub != null) {
                Spacer(Modifier.height(14.dp))
                Text(sub, style = TodayBody.copy(fontSize = 15.sp, lineHeight = 22.sp), color = c.inkSecondary, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(40.dp))
            content()
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 18.dp)) { button() }
        }
        overlay()
    }
}

/** A big, quiet text field: the answer typed straight onto the page, underlined by a hairline. */
@Composable
internal fun OnboardingField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    focusRequester: FocusRequester = remember { FocusRequester() },
    onDone: () -> Unit = {},
) {
    val c = rememberTodayColors()
    val style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 36.sp, color = c.ink, textAlign = TextAlign.Center)
    Column(modifier.fillMaxWidth().widthIn(max = 420.dp)) {
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = style,
            cursorBrush = SolidColor(c.gold),
            keyboardOptions = KeyboardOptions(capitalization = androidx.compose.ui.text.input.KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).padding(vertical = 10.dp),
            decorationBox = { field ->
                Box(contentAlignment = Alignment.Center) {
                    if (value.isEmpty()) Text(placeholder, style = style.copy(color = c.inkMuted))
                    field()
                }
            },
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.hairline))
    }
}

/** Which order the reader writes dates in: month first in the US, day first elsewhere. */
internal fun monthFirst(locale: Locale = Locale.getDefault()): Boolean = locale.country.equals("US", ignoreCase = true)

/**
 * Three rounded boxes for a date, typed with the number pad, moving to the next box by itself.
 * [day], [month] and [year] are the raw digits typed so far.
 */
@Composable
internal fun DateBoxes(
    day: String,
    month: String,
    year: String,
    onDay: (String) -> Unit,
    onMonth: (String) -> Unit,
    onYear: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val first = remember { FocusRequester() }
    val second = remember { FocusRequester() }
    val third = remember { FocusRequester() }
    val usOrder = remember { monthFirst() }
    Row(modifier.widthIn(max = 420.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (usOrder) {
            DateBox(month, "MM", 2, { onMonth(it); if (it.length == 2) second.requestFocus() }, first, Modifier.weight(1f))
            DateBox(day, "DD", 2, { onDay(it); if (it.length == 2) third.requestFocus() }, second, Modifier.weight(1f))
        } else {
            DateBox(day, "DD", 2, { onDay(it); if (it.length == 2) second.requestFocus() }, first, Modifier.weight(1f))
            DateBox(month, "MM", 2, { onMonth(it); if (it.length == 2) third.requestFocus() }, second, Modifier.weight(1f))
        }
        DateBox(year, "YYYY", 4, { onYear(it); if (it.length == 4) onDone() }, third, Modifier.weight(1.3f))
    }
}

@Composable
private fun DateBox(
    value: String,
    placeholder: String,
    length: Int,
    onChange: (String) -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier,
) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(18.dp)
    val style = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, color = c.ink, textAlign = TextAlign.Center)
    BasicTextField(
        value = TextFieldValue(value, TextRange(value.length)),
        onValueChange = { v -> onChange(v.text.filter(Char::isDigit).take(length)) },
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(c.gold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
        modifier = modifier
            .focusRequester(focusRequester)
            .heightIn(min = 76.dp)
            .clip(shape)
            .background(OrbitaraTheme.colors.card)
            .border(1.dp, c.hairline, shape),
        decorationBox = { field ->
            Box(Modifier.fillMaxWidth().heightIn(min = 76.dp), contentAlignment = Alignment.Center) {
                if (value.isEmpty()) Text(placeholder, style = style.copy(color = c.inkMuted))
                field()
            }
        },
    )
}

/**
 * The check before moving on, as a card that rises from the foot of the page: a plain fact
 * the reader can recognise ("You're 27"), one line of why it matters, Edit and Confirm.
 */
@Composable
internal fun BoxScope.ConfirmCard(
    visible: Boolean,
    title: String,
    body: String,
    onEdit: () -> Unit,
    onConfirm: () -> Unit,
) {
    val c = rememberTodayColors()
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(220)) + slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 2 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(260)) { it / 2 },
        modifier = Modifier.align(Alignment.BottomCenter),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(OrbitaraTheme.colors.card)
                .border(1.dp, c.hairline, RoundedCornerShape(30.dp))
                .pressable(haptic = null, scaleTo = 1f) {}
                .padding(horizontal = 24.dp, vertical = 24.dp),
        ) {
            Text(title, style = TextStyle(fontFamily = OrbitaraSerifFamily, fontSize = 30.sp, lineHeight = 34.sp), color = c.ink)
            Spacer(Modifier.height(10.dp))
            Text(body, style = TodayBody.copy(fontSize = 15.sp, lineHeight = 22.sp), color = c.inkSecondary)
            Spacer(Modifier.height(22.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TodaySecondaryPill("Edit", onClick = onEdit, modifier = Modifier.weight(1f))
                TodayPrimaryPill("Confirm", onClick = onConfirm, modifier = Modifier.weight(1f))
            }
        }
    }
}

/** One choice among a few, as a large rounded row; the chosen one is filled with ink. */
@Composable
internal fun ChoiceRow(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier
            .fillMaxWidth()
            .widthIn(max = 420.dp)
            .heightIn(min = 62.dp)
            .clip(shape)
            .background(if (selected) c.primaryFill else OrbitaraTheme.colors.card)
            .border(1.dp, if (selected) c.primaryFill else c.hairline, shape)
            .pressable(onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Text(text, style = TodayBody.copy(fontSize = 17.sp), color = if (selected) c.primaryInk else c.ink)
    }
}

/**
 * What a birth date says before any chart is cast: age, the weekday, the Sun sign and the Moon's
 * phase that day. All of it computed, none of it guessed; the confirm card reads it back.
 */
internal object BirthFacts {

    private val PHASES = listOf(
        "a new Moon", "a waxing crescent Moon", "a first-quarter Moon", "a waxing gibbous Moon",
        "a full Moon", "a waning gibbous Moon", "a last-quarter Moon", "a waning crescent Moon",
    )

    fun age(birth: LocalDate, today: LocalDate = LocalDate.now()): Int = java.time.Period.between(birth, today).years

    fun weekday(birth: LocalDate): String = birth.dayOfWeek.getDisplayName(JTextStyle.FULL, Locale.ENGLISH)

    /** The Moon's phase at noon UTC on [birth], from the Sun–Moon angle. */
    fun moonPhase(birth: LocalDate): String? = runCatching {
        val jd = PlanetaryTransitEngine.julianDay(birth.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli())
        val elongation = ((PlanetaryTransitEngine.moonLongitude(jd) - PlanetaryTransitEngine.sunLongitude(jd)) % 360.0 + 360.0) % 360.0
        PHASES[((elongation + 22.5) / 45.0).toInt() % 8]
    }.getOrNull()

    /** "Born on a Friday, with the Sun in Capricorn under a waxing crescent Moon." */
    fun line(birth: LocalDate): String {
        val sun = com.orbitara.astrology.data.getZodiacByMonth(birth.monthValue, birth.dayOfMonth).name
        val moon = moonPhase(birth)
        return "Born on a ${weekday(birth)}, with the Sun in $sun" + (moon?.let { " under $it" } ?: "") + "."
    }
}
