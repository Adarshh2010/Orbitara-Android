package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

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
