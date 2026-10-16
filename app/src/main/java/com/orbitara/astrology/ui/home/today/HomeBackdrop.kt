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
    val canvas = OrbitaraTheme.colors.canvas
    // The wash stays the reader's own element; the constellation above it changes each launch
    // (their own sign on an account's first open, then a fresh one; see SkyRotation).
    val signPlate = remember(signName) { SkyPlate.forSign(signName) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val plate = remember(signPlate) { com.orbitara.astrology.ui.components.sky.SkyRotation.today(context, signPlate) }
    val footPlate = com.orbitara.astrology.ui.components.sky.rememberSkyPlate(
        "today_foot", com.orbitara.astrology.ui.components.sky.SkyRotation.COMPANIONS,
    )
    val wash = remember(signPlate, c.isDark) { elementWash(signPlate, c.isDark) }
    val grainImage: ImageBitmap = ImageBitmap.imageResource(R.drawable.paper_grain)
    val grainBrush = remember(grainImage) {
        ShaderBrush(ImageShader(grainImage, TileMode.Repeated, TileMode.Repeated))
    }
    // Why the layers are split: EngravedSky turns its whole layer by a degree or so, slowly,
    // about a pivot far off-screen. When the element wash and the paper grain lived on that
    // layer, the turn pulled their edges in from the sides and top, and the bare canvas showed
    // as dark wedges in the screen corners (most visible in dark mode, where the wash is the
    // only warmth on the page). The canvas, wash and grain now sit on layers that never
    // rotate and always cover the full window, status and navigation bars included; only the
    // engraving and its stars turn.
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            drawRect(canvas)
            grainBrush.let {
                drawRect(it, alpha = if (c.isDark) 0.035f else 0.05f, blendMode = if (c.isDark) BlendMode.Screen else BlendMode.Multiply)
            }
        }
        // The wash drifts up with the page (the same 1/3 parallax as the engraving) and fades.
        Canvas(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val scrolled = scroll.value
                    translationY = -scrolled * 0.33f
                    alpha = (1f - scrolled / 620.dp.toPx()).coerceIn(0f, 1f)
                },
        ) {
            drawRect(
                Brush.verticalGradient(
                    0f to wash,
                    0.42f to wash.copy(alpha = wash.alpha * 0.35f),
                    0.75f to Color.Transparent,
                ),
            )
        }
        // The lower half: Orion, the hunter anyone can find, quietly at the foot, over the same
        // element colour rising from the bottom edge.
        com.orbitara.astrology.ui.components.sky.LowerSky(
            plate = footPlate,
            wash = wash.copy(alpha = wash.alpha * 0.8f),
            dark = c.isDark,
        )
        EngravedSky(
            plate = plate,
            modifier = Modifier.fillMaxSize(),
            placement = SkyPlacement.HeaderEnd,
            scrollPx = { scroll.value },
            wash = null,
            grain = false,
            dark = c.isDark,
        )
    }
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
