package com.orbitara.astrology.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import kotlinx.coroutines.launch

/**
 * Orbitara's press feedback, used by every tappable surface that does not draw its own: what
 * you press dims to about 60% while your finger is down and eases back on release, the way a
 * printed control would under a thumb. No ripple spreading from the finger, and because it
 * dims the element itself rather than drawing a highlight over it, it follows any shape, so a
 * rounded card never shows a square flash.
 */
object OrbitaraPressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressDimNode(interactionSource)
    override fun hashCode(): Int = -0x4f52
    override fun equals(other: Any?): Boolean = other === this
}

private class PressDimNode(private val interactionSource: InteractionSource) : Modifier.Node(), DrawModifierNode {
    private val pressed = Animatable(0f)
    private val paint = Paint()

    override fun onAttach() {
        coroutineScope.launch {
            var down = 0
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> down++
                    is PressInteraction.Release, is PressInteraction.Cancel -> down = (down - 1).coerceAtLeast(0)
                }
                val target = if (down > 0) 1f else 0f
                launch {
                    pressed.animateTo(
                        target,
                        if (target == 1f) tween(70) else tween(240, easing = FastOutSlowInEasing),
                    ) { invalidateDraw() }
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        val a = pressed.value
        if (a <= 0.001f) {
            drawContent()
            return
        }
        paint.alpha = 1f - 0.4f * a
        drawIntoCanvas { canvas ->
            canvas.saveLayer(Rect(Offset.Zero, size), paint)
            drawContent()
            canvas.restore()
        }
    }
}
