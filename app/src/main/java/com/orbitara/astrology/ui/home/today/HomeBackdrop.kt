package com.orbitara.astrology.ui.home.today

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.R
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.PI
import kotlin.math.sin

/**
 * What Home sits on: the user's own constellation, engraved.
 *
 * The figures are plates from Johannes Hevelius's star atlas, *Firmamentum Sobiescianum*
 * (1690), public domain (see design_assets/CREDITS.md). They are printed like a watermark in
 * the paper, not placed like a sticker: one figure, large, cropped by the right edge, faint
 * enough that text over it stays easy to read. It lives in the header, where the page is
 * open, and dissolves before the first card.
 *
 * Each theme gets its own plate, because an engraving is not a symmetrical image:
 *  - Night: the figure's light areas as ivory ink on the dark page (engraving_<sign>).
 *  - Day: the engraved lines themselves as sepia ink on paper (engraving_<sign>_ink).
 *    Tinting the night plate dark would print a photographic negative, not an engraving.
 *
 * Under it: a static wash in the colour of the sign's element (fire terracotta, earth sage,
 * air dusty blue, water deep teal), and a fine paper grain so the screen reads as printed
 * rather than rendered. Nothing here twinkles, glows or particles.
 *
 * Motion, only when the user allows ambient motion: the figure settles in once, drifts
 * about a degree over half a minute, and slides at a third of the scroll speed so it sits
 * behind the cards rather than on them.
 */
@Composable
fun HomeBackdrop(
    signName: String,
    scroll: ScrollState,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    val motion = LocalMotionPreferences.current
    val key = remember(signName) { signKey(signName) }
    val plate = remember(key, c.isDark) { platesFor(key, c.isDark) }
    val element = remember(key, c.isDark) { elementWash(key, c.isDark) }

    // Settle in once: fade from nothing and ease from a touch larger.
    val arrive = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(key) {
        if (!motion.reduceMotion && arrive.value < 1f) {
            arrive.animateTo(1f, tween(1600, easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)))
        }
    }

    val drift: State<Float> = if (motion.allowAmbientMotion) {
        rememberInfiniteTransition(label = "engraving_drift").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(32_000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "engraving_drift_phase",
        )
    } else {
        remember { mutableFloatStateOf(0.5f) }
    }

    val inkColor = if (c.isDark) Color(0xFFEDE3D0) else Color(0xFF4A3828)
    val inkAlpha = if (c.isDark) 0.22f else 0.21f
    val grain = ImageBitmap.imageResource(R.drawable.paper_grain)

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val screenW = maxWidth

        // Element wash: top of the page only, static.
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                Brush.verticalGradient(
                    0f to element,
                    0.42f to element.copy(alpha = element.alpha * 0.35f),
                    0.75f to Color.Transparent,
                ),
            )
        }

        if (plate != 0) {
            val artWidth = screenW * 0.80f
            Image(
                painter = painterResource(plate),
                contentDescription = null,
                contentScale = ContentScale.FillWidth,
                colorFilter = ColorFilter.tint(inkColor),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .width(artWidth)
                    .offset(x = artWidth * 0.14f, y = 30.dp)
                    .graphicsLayer {
                        val t = drift.value
                        val parallax = scroll.value * 0.33f
                        val fade = (1f - scroll.value / 620.dp.toPx()).coerceIn(0f, 1f)
                        alpha = inkAlpha * arrive.value * fade
                        translationY = -parallax + 6.dp.toPx() * sin(t * PI.toFloat())
                        rotationZ = -1.2f + 2.4f * t
                        val s = 1.04f - 0.04f * arrive.value
                        scaleX = s
                        scaleY = s
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    // Dissolve the lower half of the figure so it never ends in a hard edge
                    // behind the reading.
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.verticalGradient(
                                0f to Color.Black,
                                0.60f to Color.Black,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            )
        }

        // Paper grain across the whole page.
        val brush = remember(grain) { ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated)) }
        Canvas(Modifier.fillMaxSize()) {
            drawRect(
                brush,
                alpha = if (c.isDark) 0.035f else 0.05f,
                blendMode = if (c.isDark) BlendMode.Screen else BlendMode.Multiply,
            )
        }
    }
}

private fun signKey(name: String): String {
    val n = name.trim().lowercase()
    return when {
        n.startsWith("ari") -> "aries"
        n.startsWith("tau") -> "taurus"
        n.startsWith("gem") -> "gemini"
        n.startsWith("can") -> "cancer"
        n.startsWith("leo") -> "leo"
        n.startsWith("vir") -> "virgo"
        n.startsWith("lib") -> "libra"
        n.startsWith("sco") -> "scorpio"
        n.startsWith("sag") -> "sagittarius"
        n.startsWith("cap") -> "capricorn"
        n.startsWith("aqu") -> "aquarius"
        n.startsWith("pis") -> "pisces"
        else -> ""
    }
}

/** Explicit references, not getIdentifier, so resource shrinking keeps every plate. */
@DrawableRes
private fun platesFor(key: String, dark: Boolean): Int = when (key) {
    "aries" -> if (dark) R.drawable.engraving_aries else R.drawable.engraving_aries_ink
    "taurus" -> if (dark) R.drawable.engraving_taurus else R.drawable.engraving_taurus_ink
    "gemini" -> if (dark) R.drawable.engraving_gemini else R.drawable.engraving_gemini_ink
    "cancer" -> if (dark) R.drawable.engraving_cancer else R.drawable.engraving_cancer_ink
    "leo" -> if (dark) R.drawable.engraving_leo else R.drawable.engraving_leo_ink
    "virgo" -> if (dark) R.drawable.engraving_virgo else R.drawable.engraving_virgo_ink
    "libra" -> if (dark) R.drawable.engraving_libra else R.drawable.engraving_libra_ink
    "scorpio" -> if (dark) R.drawable.engraving_scorpio else R.drawable.engraving_scorpio_ink
    "sagittarius" -> if (dark) R.drawable.engraving_sagittarius else R.drawable.engraving_sagittarius_ink
    "capricorn" -> if (dark) R.drawable.engraving_capricorn else R.drawable.engraving_capricorn_ink
    "aquarius" -> if (dark) R.drawable.engraving_aquarius else R.drawable.engraving_aquarius_ink
    "pisces" -> if (dark) R.drawable.engraving_pisces else R.drawable.engraving_pisces_ink
    else -> 0
}

/** The sign's element as a quiet wash: the only place the page takes on the user's colour. */
private fun elementWash(key: String, dark: Boolean): Color {
    val (day, night) = when (key) {
        "aries", "leo", "sagittarius" -> Color(0xFFE2B49A) to Color(0xFF7A3B24) // fire: terracotta
        "taurus", "virgo", "capricorn" -> Color(0xFFC9D2B4) to Color(0xFF3F4A2C) // earth: sage
        "gemini", "libra", "aquarius" -> Color(0xFFBFCCDD) to Color(0xFF2C3B55) // air: dusty blue
        "cancer", "scorpio", "pisces" -> Color(0xFFB9D0CF) to Color(0xFF1E4146) // water: deep teal
        else -> Color(0xFFE6D9C3) to Color(0xFF3A3024)
    }
    return if (dark) night.copy(alpha = 0.30f) else day.copy(alpha = 0.32f)
}
