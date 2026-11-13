package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.background
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.LocalMoonSky
import com.orbitara.astrology.theme.OrbitaraEyebrow

/**
 * What tonight's Moon means in the physical world, next to what astrology says about it.
 *
 * A phase name and a percentage are data, not value. Value is "this is why you might sleep
 * worse tonight" or "tonight is the best night this month to see stars". Every "real life" line
 * here is established astronomy or a published finding; the "tradition" line is labelled as
 * tradition. Nothing is invented, and nothing is presented as a prediction.
 */
internal data class MoonMeaning(val realLife: String, val tradition: String)

internal fun moonMeaning(sky: LocalMoonSky): MoonMeaning {
    val pct = sky.illuminatedPercent
    return when {
        pct <= 6 -> MoonMeaning(
            realLife = "The darkest nights of the month. Away from city lights, this is the best time to see stars and the Milky Way. Tides also run higher than usual around the new Moon.",
            tradition = "A new Moon is traditionally the time to set an intention for the month ahead.",
        )
        pct >= 94 -> MoonMeaning(
            realLife = "A large 2021 study (Science Advances) found people go to bed later and sleep less on the nights leading up to a full Moon. If you feel wired tonight, that is common. Tides run higher around the full Moon too.",
            tradition = "A full Moon is traditionally for finishing, celebrating and letting go.",
        )
        sky.isWaxing && pct >= 70 -> MoonMeaning(
            realLife = "The Moon is bright and up for most of the evening. The 2021 sleep study found the nights before a full Moon are when people tend to sleep later and less, so protect your bedtime.",
            tradition = "The days before a full Moon are traditionally for refining and finishing what you started.",
        )
        sky.isWaxing -> MoonMeaning(
            realLife = "A growing Moon sits in the evening sky after sunset and sets a little later each night, about 50 minutes on average.",
            tradition = "A waxing Moon is traditionally the time to build, begin and say yes.",
        )
        else -> MoonMeaning(
            realLife = "A shrinking Moon rises later each night, about 50 minutes on average, so it is mostly a late-night and morning sight now.",
            tradition = "A waning Moon is traditionally for clearing out, resting and reviewing.",
        )
    }
}

@Composable
internal fun MoonInRealLife(sky: LocalMoonSky, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val meaning = moonMeaning(sky)
    Column(modifier = modifier.fillMaxWidth()) {
        Text(text = "IN REAL LIFE", style = OrbitaraEyebrow.copy(fontSize = 12.sp), color = c.gold)
        Spacer(Modifier.height(6.dp))
        Text(text = meaning.realLife, style = TodayCaption.copy(fontSize = 15.sp, lineHeight = 21.sp), color = c.ink)
        Spacer(Modifier.height(10.dp))
        Row {
            Spacer(
                Modifier
                    .padding(top = 3.dp)
                    .width(1.5.dp)
                    .height(30.dp)
                    .background(c.gold.copy(alpha = 0.6f)),
            )
            Spacer(Modifier.width(10.dp))
            Text(text = meaning.tradition, style = TodayCaption.copy(fontSize = 13.sp, lineHeight = 18.sp), color = c.inkSecondary)
        }
    }
}
