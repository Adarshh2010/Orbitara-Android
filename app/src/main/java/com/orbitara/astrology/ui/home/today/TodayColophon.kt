package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.ui.components.OrbitaraMark

/**
 * The end of Today.
 *
 * The page used to stop after the last question with nothing but empty canvas under it, which
 * reads as content that failed to load. A printed page ends with a colophon; this is that: the
 * mark, one line that closes the day, and two true facts about what comes next (the Moon's next
 * full or new phase, and that a new reading arrives tomorrow). Nothing here is a call to action.
 */
@Composable
internal fun TodayColophon(
    firstName: String,
    moonAgeDays: Double?,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val next = listOfNotNull(
        moonAgeDays?.let { com.orbitara.astrology.data.MoonPhaseCopy.nextPhaseLine(it) },
        "A new reading tomorrow",
    ).joinToString("  ·  ")
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        OrbitaraMark(size = 26.dp, strokeColor = c.inkMuted.copy(alpha = 0.7f))
        Spacer(Modifier.height(16.dp))
        Text(
            if (firstName.isBlank()) "That's your day." else "That's your day, $firstName.",
            style = OrbitaraRitual.copy(fontSize = 21.sp, lineHeight = 29.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(6.dp))
        Text(
            next,
            style = TodayCaption,
            color = c.inkMuted,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * How the other tabs end: the same mark as Today's colophon, with at most one quiet line.
 * Every tab now stops on purpose, at the same distance above the tab bar, instead of running
 * out into empty canvas.
 */
@Composable
internal fun PageEndMark(modifier: Modifier = Modifier, line: String? = null) {
    val c = rememberTodayColors()
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        OrbitaraMark(size = 22.dp, strokeColor = c.inkMuted.copy(alpha = 0.55f))
        if (line != null) {
            Spacer(Modifier.height(10.dp))
            Text(line, style = TodayCaption, color = c.inkMuted, textAlign = TextAlign.Center)
        }
    }
}
