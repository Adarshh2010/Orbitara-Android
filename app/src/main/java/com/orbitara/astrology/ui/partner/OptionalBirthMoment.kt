package com.orbitara.astrology.ui.partner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.ui.onboarding.BirthPlaceScreen
import com.orbitara.astrology.ui.onboarding.BirthTimeScreen
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Someone else's birth time and place, both optional, under their name and birthday: in
 * Your person and in the compatibility tool. Each opens the same full-screen page the reader
 * used for their own (the clock, and the place search on the location service), worded for
 * them. With both, their chart is cast for that minute: a rising sign and an exact Moon.
 *
 * [label] and [value] styles come from the form, so the rows match the fields above them.
 */
@Composable
internal fun OptionalBirthMoment(
    forName: String,
    birthTime: String,
    birthPlace: String,
    onBirthTime: (String) -> Unit,
    onBirthPlace: (String) -> Unit,
    labelStyle: TextStyle,
    valueStyle: TextStyle,
    modifier: Modifier = Modifier,
    forFullReportOnly: Boolean = false,
) {
    val c = rememberTodayColors()
    var editingTime by rememberSaveable { mutableStateOf(false) }
    var editingPlace by rememberSaveable { mutableStateOf(false) }
    val who = forName.trim().ifEmpty { null }

    Column(modifier.fillMaxWidth()) {
        MomentRow(
            label = "Their birth time",
            value = birthTime.takeIf { it.isNotBlank() }?.let(::formatTime),
            placeholder = "Add a time",
            labelStyle = labelStyle,
            valueStyle = valueStyle,
            onClick = { editingTime = true },
        )
        Spacer(Modifier.height(22.dp))
        MomentRow(
            label = "Their birth place",
            value = birthPlace.takeIf { it.isNotBlank() },
            placeholder = "Add a place",
            labelStyle = labelStyle,
            valueStyle = valueStyle,
            onClick = { editingPlace = true },
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (forFullReportOnly) {
                "Optional. A birth time and place add their rising sign and exact Moon to the full report."
            } else {
                "Both optional. With a birth time and place, the reading gets sharper: their rising sign and exact Moon."
            },
            style = TodayCaption,
            color = c.inkMuted,
        )
    }

    val fullScreen = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    if (editingTime) Dialog(onDismissRequest = { editingTime = false }, properties = fullScreen) {
        Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
            BirthTimeScreen(
                onNext = { editingTime = false },
                initialTime = birthTime,
                onTimeCollected = onBirthTime,
                forName = who ?: "them",
            )
        }
    }
    if (editingPlace) Dialog(onDismissRequest = { editingPlace = false }, properties = fullScreen) {
        Box(Modifier.fillMaxSize().background(OrbitaraTheme.colors.canvas)) {
            BirthPlaceScreen(
                onNext = { editingPlace = false },
                initialPlace = birthPlace,
                onPlaceCollected = onBirthPlace,
                forName = who ?: "them",
            )
        }
    }
}

@Composable
private fun MomentRow(
    label: String,
    value: String?,
    placeholder: String,
    labelStyle: TextStyle,
    valueStyle: TextStyle,
    onClick: () -> Unit,
) {
    val c = rememberTodayColors()
    Text(label, style = labelStyle, color = c.inkMuted)
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .pressable(onClick = onClick)
            .semantics { contentDescription = "$label: ${value ?: "not added"}" }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = value ?: placeholder,
            style = valueStyle,
            color = if (value != null) c.ink else c.inkMuted.copy(alpha = 0.6f),
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = OrbitaraIcons.ChevronDown,
            contentDescription = null,
            tint = c.inkMuted,
            modifier = Modifier.size(24.dp),
        )
    }
    TodayHairline()
}

/** "06:40" as the phone writes times: "6:40 AM" or "06:40". */
private fun formatTime(hhmm: String): String =
    runCatching { LocalTime.parse(hhmm).format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)) }.getOrDefault(hhmm)
