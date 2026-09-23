package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate

/**
 * Home's sky: the user's own constellation, its real stars traced over Hevelius's figure,
 * top right behind the greeting. The one thing that is theirs alone on the page is a quiet
 * wash in their element's colour (fire terracotta, earth sage, air dusty blue, water teal).
 */
@Composable
fun HomeBackdrop(
    signName: String,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val plate = remember(signName) { SkyPlate.forSign(signName) }
    val wash = remember(plate, c.isDark) { elementWash(plate, c.isDark) }
    EngravedSky(
        plate = plate,
        modifier = modifier,
        placement = SkyPlacement.HeaderEnd,
        scrollPx = { scroll.value },
        wash = wash,
        dark = c.isDark,
    )
}

private fun elementWash(plate: SkyPlate?, dark: Boolean): Color {
    val (day, night) = when (plate) {
        SkyPlate.ARIES, SkyPlate.LEO, SkyPlate.SAGITTARIUS -> Color(0xFFE2B49A) to Color(0xFF7A3B24)
        SkyPlate.TAURUS, SkyPlate.VIRGO, SkyPlate.CAPRICORN -> Color(0xFFC9D2B4) to Color(0xFF3F4A2C)
        SkyPlate.GEMINI, SkyPlate.LIBRA, SkyPlate.AQUARIUS -> Color(0xFFBFCCDD) to Color(0xFF2C3B55)
        SkyPlate.CANCER, SkyPlate.SCORPIO, SkyPlate.PISCES -> Color(0xFFB9D0CF) to Color(0xFF1E4146)
        else -> Color(0xFFE6D9C3) to Color(0xFF3A3024)
    }
    return if (dark) night.copy(alpha = 0.30f) else day.copy(alpha = 0.32f)
}
