package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.OrbitaraTheme

/**
 * A sheet's scrolling body never grows past [fraction] of the screen. The sheet then stays
 * anchored to the bottom edge with a strip of the page showing above it, and a long body
 * scrolls inside the sheet instead of stretching it to full height, where scrolling and the
 * sheet's own drag fight and the sheet bounces. Size the body, never the sheet: a height set on
 * the sheet itself lays it out from the top and leaves a gap above the navigation bar.
 */
@Composable
fun Modifier.sheetMaxHeight(fraction: Float = 0.92f): Modifier =
    heightIn(max = LocalConfiguration.current.screenHeightDp.dp * fraction)

/**
 * The one grab handle every sheet shows: a short muted bar. Sheets used to draw their own, in
 * four sizes and five colours. [roomy] keeps the taller default spacing for sheets whose content
 * was laid out under Material's stock handle, so only the bar changed for them, not the layout.
 */
@Composable
fun OrbitaraSheetHandle(roomy: Boolean = false) {
    Box(
        Modifier
            .padding(top = if (roomy) 22.dp else 12.dp, bottom = if (roomy) 22.dp else 6.dp)
            .size(width = 36.dp, height = 4.dp)
            .clip(CircleShape)
            .background(OrbitaraTheme.colors.textMuted.copy(alpha = 0.35f)),
    )
}
