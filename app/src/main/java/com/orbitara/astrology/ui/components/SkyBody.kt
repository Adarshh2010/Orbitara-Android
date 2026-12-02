package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.ui.home.today.MoonFilm

/** Whether there is a real globe or Moon to show for this name on this phone. */
internal fun hasSkyBody(id: String?): Boolean = id != null && (id == "moon" || PlanetMaps.has(id))

/**
 * The Moon or a planet, large and centred, at the head of a page about it: the same picture on
 * planet pages, planet stories and sky events. [moonAngle] is the Moon's degrees past new;
 * tonight's when it is not given.
 */
@Composable
internal fun SkyBody(id: String, modifier: Modifier = Modifier, moonAngle: Float? = null) {
    Box(modifier.fillMaxWidth().height(248.dp), contentAlignment = Alignment.Center) {
        if (id == "moon") {
            val angle = moonAngle ?: remember { com.orbitara.astrology.data.LocalMoon.elongationDeg().toFloat() }
            MoonFilm(elongation = { angle }, size = 220.dp)
        } else {
            PlanetGlobe(id, size = if (id == "saturn") 380.dp else 220.dp)
        }
    }
}
