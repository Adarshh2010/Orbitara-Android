package com.orbitara.astrology.ui.home.today

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.R
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.ui.components.sky.EngravedSky
import com.orbitara.astrology.ui.components.sky.SkyPlacement
import com.orbitara.astrology.ui.components.sky.SkyPlate

/**
 * Home's sky: the user's own constellation, its real stars traced over Hevelius's figure,
 * top right behind the greeting, and Orion at the foot. Flat paper under both: no colour
 * wash, no glow. The engravings are the page's only decoration, and they are real.
 */
@Composable
fun HomeBackdrop(
    signName: String,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val canvas = OrbitaraTheme.colors.canvas
    val plate = remember(signName) { SkyPlate.forSign(signName) }
    val grainImage: ImageBitmap = ImageBitmap.imageResource(R.drawable.paper_grain)
    val grainBrush = remember(grainImage) {
        ShaderBrush(ImageShader(grainImage, TileMode.Repeated, TileMode.Repeated))
    }
    // Why the layers are split: EngravedSky turns its whole layer by a degree or so, slowly,
    // about a pivot far off-screen. When the paper grain lived on that layer, the turn pulled
    // its edges in from the sides and top and the bare canvas showed as wedges in the screen
    // corners. The canvas and grain sit on a layer that never rotates and always covers the
    // full window, status and navigation bars included; only the engraving and its stars turn.
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(canvas)
            grainBrush.let {
                drawRect(it, alpha = if (c.isDark) 0.035f else 0.05f, blendMode = if (c.isDark) BlendMode.Screen else BlendMode.Multiply)
            }
        }
        // The lower half: Orion, the hunter anyone can find, quietly at the foot.
        com.orbitara.astrology.ui.components.sky.LowerSky(
            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.ORION,
            dark = c.isDark,
        )
        EngravedSky(
            plate = plate,
            modifier = Modifier.fillMaxSize(),
            placement = SkyPlacement.HeaderEnd,
            scrollPx = { scroll.value },
            grain = false,
            dark = c.isDark,
        )
    }
}
