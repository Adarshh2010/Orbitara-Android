package com.orbitara.astrology.ui.journal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayBody

/** The same engraved constellation used across Orbitara, kept behind the writing. */
@Composable
internal fun JournalConstellationArt(modifier: Modifier) {
    com.orbitara.astrology.ui.components.sky.EngravedSky(
        plate = com.orbitara.astrology.ui.components.sky.SkyPlate.CYGNUS,
        modifier = modifier,
        placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.Low,
        intensity = .35f,
        grain = false,
    )
}

@Composable
internal fun JournalPrimaryAction(label: String, icon: ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = OrbitaraTheme.colors
    Row(modifier.fillMaxWidth().heightIn(min = 52.dp).background(c.textPrimary, RoundedCornerShape(14.dp))
        .pressable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Icon(icon, null, Modifier.size(20.dp), tint = c.canvas)
        Spacer(Modifier.width(10.dp))
        Text(label, style = TodayBody, color = c.canvas)
    }
}
