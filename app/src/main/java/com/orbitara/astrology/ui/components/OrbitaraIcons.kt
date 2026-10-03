package com.orbitara.astrology.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Orbitara's interface icon set.
 *
 * ### Where these come from
 *
 * Path data is taken verbatim from Lucide (ISC licence), the open icon family used across
 * Linear, Vercel and Raycast. Every glyph sits on the same 24-unit grid with the same
 * round caps and joins, so a chevron next to a lock next to a pencil reads as one family
 * rather than three people's drawings. Hand-placed `drawLine` calls cannot give that; the
 * optical corrections are in the paths.
 *
 * ### Why one stroke weight
 *
 * Lucide ships at 2.0. Orbitara's type is light and editorial, so the set is rendered at
 * [STROKE] (1.5) which matches the weight of the serif hairlines and the 0.5dp dividers.
 * Change it here and every icon in the app follows.
 *
 * Use through [OrbitaraIcon], or pass the vector to Material's `Icon` if a call site
 * needs it: tint is applied as a colour filter, so both work.
 */
object OrbitaraIcons {

    private const val STROKE = 1.5f

    private fun icon(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(
            name = "Orbitara.$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
        ).apply {
            paths.forEach { d ->
                addPath(
                    pathData = addPathNodes(d),
                    fill = null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = STROKE,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    // Shapes Lucide writes as <circle>/<rect>, expressed as paths so they share the builder.
    private const val CIRCLE_R10 = "M22 12a10 10 0 1 1-20 0a10 10 0 1 1 20 0z"
    private const val LOCK_BODY = "M5 11h14a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-7a2 2 0 0 1 2-2z"
    private const val MAIL_BODY = "M4 4h16a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2z"

    val ChevronRight: ImageVector by lazy { icon("ChevronRight", "M9 18l6-6-6-6") }

    val ChevronLeft: ImageVector by lazy { icon("ChevronLeft", "M15 18l-6-6 6-6") }

    val Check: ImageVector by lazy { icon("Check", "M20 6L9 17l-5-5") }

    val Close: ImageVector by lazy { icon("Close", "M18 6L6 18", "M6 6l12 12") }

    val Plus: ImageVector by lazy { icon("Plus", "M5 12h14", "M12 5v14") }

    val Edit: ImageVector by lazy {
        icon(
            "Edit",
            "M13 21h8",
            "M15 5l4 4",
            "M21.174 6.812a1 1 0 0 0-3.986-3.987L3.842 16.174a2 2 0 0 0-.5.83l-1.321 4.352" +
                "a.5.5 0 0 0 .623.622l4.353-1.32a2 2 0 0 0 .83-.497z",
        )
    }

    val Share: ImageVector by lazy {
        icon(
            "Share",
            "M12 2v13",
            "M16 6l-4-4-4 4",
            "M4 12v8a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-8",
        )
    }

    val Lock: ImageVector by lazy {
        icon("Lock", LOCK_BODY, "M7 11V7a5 5 0 0 1 10 0v4")
    }

    val Info: ImageVector by lazy {
        icon("Info", CIRCLE_R10, "M12 16v-4", "M12 8h.01")
    }

    val Alert: ImageVector by lazy {
        icon(
            "Alert",
            "M21.73 18l-8-14a2 2 0 0 0-3.48 0l-8 14A2 2 0 0 0 4 21h16a2 2 0 0 0 1.73-3",
            "M12 9v4",
            "M12 17h.01",
        )
    }

    val Expand: ImageVector by lazy {
        icon("Expand", "M15 3h6v6", "M21 3l-7 7", "M3 21l7-7", "M9 21H3v-6")
    }

    val Mail: ImageVector by lazy {
        icon("Mail", "M22 7l-8.991 5.727a2 2 0 0 1-2.009 0L2 7", MAIL_BODY)
    }
}

/**
 * The one way Orbitara draws an interface icon. Decorative by default: pass a
 * [contentDescription] only when the icon is the sole label for an action.
 */
@Composable
fun OrbitaraIcon(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null,
) {
    Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size),
    )
}
