package com.orbitara.astrology.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shown when the profile has no usable birth date, so no chart can be cast.
 *
 * Replaces a bare `return` that left the Home tab blank. Three things this has to do that
 * an empty screen could not: say what is wrong in language that does not blame the user,
 * say what it prevents, and offer the one action that fixes it. Everything in the app is
 * derived from the birth date, so there is no partial experience to degrade to — the honest
 * move is to ask for the missing piece.
 */
@Composable
internal fun MissingBirthDateRecovery(modifier: Modifier = Modifier, onAdd: () -> Unit = {}) {
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas)
            .statusBarsPadding()
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        // Set like every other page: a serif line, a sentence in the reading face and one
        // quiet line. It was a calendar icon over centred bold type with a blue link.
        Column(modifier = Modifier.padding(bottom = 80.dp)) {
            com.orbitara.astrology.ui.components.SkyBody("moon")
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Your reading starts with your birthday",
                style = com.orbitara.astrology.theme.OrbitaraHeroHeadline.copy(fontSize = 40.sp, lineHeight = 44.sp),
                color = c.ink,
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Your chart is drawn from the day you were born. Add it in " +
                    "Profile, under Your chart, and today's reading is here at once.",
                style = com.orbitara.astrology.ui.home.today.TodayReading,
                color = c.inkSecondary,
            )

            Spacer(modifier = Modifier.height(22.dp))

            com.orbitara.astrology.ui.home.today.TodayPrimaryPill("Add your birthday", onClick = onAdd)
        }
    }
}
