package com.orbitara.astrology.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Orbitara's own small marks, in place of Material's AutoAwesome and Stars.
 *
 * The four-point sparkle is the glyph every AI product uses for "generated", so on an
 * astrology screen it read as "a model wrote this". The orbit is the app's name: a thin ring
 * with one body on it. Single colour, tinted by the caller like any icon.
 */
object OrbitaraGlyphs {

    /** A ring with a body on its orbit, at about two o'clock. 24 × 24. */
    val Orbit: ImageVector by lazy {
        ImageVector.Builder(
            name = "OrbitaraOrbit",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            // The ring, open where the body crosses it so the two read as separate.
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.6f,
                strokeLineCap = StrokeCap.Round,
            ) {
                // Arc from just past the body (~ -20°) the long way round to just before it (~ -70°).
                moveTo(20.46f, 8.92f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 15.08f, 3.54f)
            }
            // The body.
            path(fill = SolidColor(Color.Black)) {
                moveTo(20.6f, 5.64f)
                arcTo(2.24f, 2.24f, 0f, isMoreThanHalf = true, isPositiveArc = true, 16.12f, 5.64f)
                arcTo(2.24f, 2.24f, 0f, isMoreThanHalf = true, isPositiveArc = true, 20.6f, 5.64f)
                close()
            }
            // The centre: what is being orbited, small, so the mark is not a planet icon.
            path(fill = SolidColor(Color.Black)) {
                moveTo(13.1f, 12f)
                arcTo(1.1f, 1.1f, 0f, isMoreThanHalf = true, isPositiveArc = true, 10.9f, 12f)
                arcTo(1.1f, 1.1f, 0f, isMoreThanHalf = true, isPositiveArc = true, 13.1f, 12f)
                close()
            }
        }.build()
    }
}
