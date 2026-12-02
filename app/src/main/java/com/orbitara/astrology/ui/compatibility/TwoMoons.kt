package com.orbitara.astrology.ui.compatibility

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.BirthMoon
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTitle
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.MoonFilm
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberOnScreen

/** The Moons two people were born under, side by side; the light crosses both at once. */
@Composable
internal fun TwoMoons(yourName: String, theirName: String, yours: BirthMoon, theirs: BirthMoon, modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    val context = LocalContext.current
    val reduce = LocalMotionPreferences.current.reduceMotion
    val onScreen = rememberOnScreen()
    var sharing by rememberSaveable { mutableStateOf(false) }
    if (sharing) com.orbitara.astrology.ui.components.ShareStudio(
        title = "Your two Moons",
        subtitle = "For your story",
        cardType = "two_moons",
        caption = "The Moons we were born under. Orbitara.",
        renderKey = listOf(yourName, theirName, yours, theirs),
        onDismiss = { sharing = false },
        allowNames = true,
        render = { names ->
            com.orbitara.astrology.utils.ShareCards.twoMoons(
                context, if (names) yourName else "Me", yours, if (names) theirName else "You", theirs,
            )
        },
    )
    val light = remember(yours, theirs) { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(yours, theirs, onScreen.seen) {
        if (!reduce && onScreen.seen) light.animateTo(1f, tween(3400, easing = CubicBezierEasing(0.4f, 0f, 0.2f, 1f)))
    }
    Column(modifier.fillMaxWidth().then(onScreen.modifier), horizontalAlignment = Alignment.CenterHorizontally) {
        TodayHairline()
        Spacer(Modifier.height(24.dp))
        TodayEyebrow("The Moons you were born under")
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            listOf(yourName to yours, theirName to theirs).forEach { (name, moon) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    MoonFilm(elongation = { moon.angle * light.value }, size = 116.dp)
                    Spacer(Modifier.height(14.dp))
                    Text(name, style = OrbitaraTitle.copy(fontSize = 21.sp, lineHeight = 26.sp), color = c.ink, textAlign = TextAlign.Center)
                    Text(moon.phase, style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 24.sp), color = c.inkSecondary, textAlign = TextAlign.Center)
                }
            }
        }
        Text(
            "Share your Moons",
            style = TodayCaption.copy(fontSize = 15.sp),
            color = c.gold,
            modifier = Modifier.padding(top = 10.dp).heightIn(min = 48.dp).pressable { sharing = true }.padding(horizontal = 16.dp, vertical = 14.dp),
        )
        Spacer(Modifier.height(8.dp))
        TodayHairline()
    }
}
