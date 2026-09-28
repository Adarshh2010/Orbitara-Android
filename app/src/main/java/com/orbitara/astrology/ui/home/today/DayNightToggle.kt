package com.orbitara.astrology.ui.home.today

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences

private val DayTrack = Color(0xFFE9DEC8)
private val DayTrackEdge = Color(0xFFD8CAAE)
private val NightTrack = Color(0xFF1B1D29)
private val NightTrackEdge = Color(0xFF2E3142)
private val Sun = Color(0xFFE2AE4C)
private val SunCore = Color(0xFFF2C66D)
private val MoonFace = Color(0xFFEFE8DA)

/**
 * Day / night appearance switch. iOS switch proportions, drawn rather than loaded from images.
 *
 * Day: a warm sun disc on a parchment track. Night: a crescent Moon on a night track. Nothing
 * twinkles and nothing glows — the knob slides on a spring and the colours cross over, which is
 * all a switch needs to say.
 *
 * Announced to TalkBack as a switch with its state ("Day" / "Night").
 */
@Composable
fun DayNightToggle(
    isDark: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val motion = LocalMotionPreferences.current
    val progress by animateFloatAsState(
        targetValue = if (isDark) 1f else 0f,
        animationSpec = if (motion.reduceMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 420f),
        label = "day_night",
    )

    Canvas(
        modifier = modifier
            .pressable(
                scaleTo = 0.95f,
                haptic = HapticFeedbackType.Light,
                role = Role.Switch,
                onClick = { onToggle(!isDark) },
            )
            .semantics {
                contentDescription = "Day or night appearance"
                stateDescription = if (isDark) "Night" else "Day"
            }
            .size(width = 58.dp, height = 32.dp),
    ) {
        val h = size.height
        val w = size.width
        val r = h / 2f
        val radius = CornerRadius(r, r)

        drawRoundRect(color = lerp(DayTrack, NightTrack, progress), cornerRadius = radius)
        drawRoundRect(
            color = lerp(DayTrackEdge, NightTrackEdge, progress),
            cornerRadius = radius,
            style = Stroke(width = 0.8.dp.toPx()),
        )

        val pad = 3.dp.toPx()
        val knobR = r - pad
        val start = pad + knobR
        val end = w - pad - knobR
        val c = Offset(start + (end - start) * progress, r)

        // Soft contact shadow under the knob.
        drawCircle(Color.Black.copy(alpha = 0.16f), radius = knobR, center = c.copy(y = c.y + 1.dp.toPx()))

        // Sun: a plain disc with a warmer core. No rays.
        if (progress < 1f) {
            drawCircle(
                brush = Brush.radialGradient(listOf(SunCore, Sun), center = c, radius = knobR),
                radius = knobR,
                center = c,
                alpha = 1f - progress,
            )
        }

        // Moon: the same disc, with the night track cut out of it to leave a crescent.
        if (progress > 0f) {
            val disc = Path().apply { addOval(Rect(c, knobR)) }
            clipPath(disc) {
                drawCircle(MoonFace, radius = knobR, center = c, alpha = progress)
                drawCircle(
                    color = NightTrack,
                    radius = knobR * 0.86f,
                    center = Offset(c.x + knobR * 0.48f, c.y - knobR * 0.22f),
                    alpha = progress,
                )
            }
        }
    }
}
