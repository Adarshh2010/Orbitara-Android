package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors

/**
 * An invitation to share what is right above it, set like the rest of the page: between
 * hairlines, a serif line, the engraving it will carry, and one full-width button.
 */
@Composable
fun ShareMomentCard(
    title: String,
    body: String,
    action: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    plate: SkyPlate = SkyPlate.CYGNUS,
) {
    val c = rememberTodayColors()
    Column(modifier.fillMaxWidth()) {
        TodayHairline()
        Row(Modifier.fillMaxWidth().padding(top = 18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                TodayEyebrow("Share")
                Spacer(Modifier.height(8.dp))
                Text(title, style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 29.sp), color = c.ink)
                if (body.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(body, style = TodayCaption, color = c.inkSecondary)
                }
            }
            Box(Modifier.size(96.dp).clipToBounds()) {
                EngravedSky(plate = plate, modifier = Modifier.size(96.dp), placement = SkyPlacement.Vignette, intensity = 1.2f, grain = false)
            }
        }
        Spacer(Modifier.height(16.dp))
        TodaySecondaryPill(text = action, onClick = onClick, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(18.dp))
        TodayHairline()
    }
}

/**
 * Offered once at a completed-reading milestone (see SharePromptPolicy): the same three choices
 * as Profile's invite, a friend, a partner or a story. [onDismiss] means "Not now".
 */
@Composable
fun ShareMomentDialog(onShare: () -> Unit, onDismiss: () -> Unit) {
    InviteShareSheet(onDismiss = onShare, onDecline = onDismiss)
}
