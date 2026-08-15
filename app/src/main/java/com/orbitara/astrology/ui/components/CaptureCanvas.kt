package com.orbitara.astrology.ui.components

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.toIntSize

/**
 * A composable's own pixels, on demand.
 *
 * Apply [modifier] to whatever should be shareable, then call [capture] from a coroutine.
 * The result is exactly that subtree — its own bounds, its own content, at its real
 * density — with no dependency on where it happens to sit on screen.
 *
 * This replaces the older `view.draw(canvas)` approach, which drew the entire window into
 * a bitmap and cropped to the card's on-screen rectangle. That worked only while the card
 * was fully scrolled into view and unobstructed: a card taller than the viewport shared as
 * a picture of the visible slice, and any dialog or system overlay in front of it was
 * baked into the shared image. Recording a graphics layer has neither problem.
 */
class CanvasCapture internal constructor(private val layer: GraphicsLayer) {

    /** Attach to the composable that should be captured. */
    val modifier: Modifier = Modifier.drawWithContent {
        // record() takes no defaults on this Compose version: the layer has to be told the
        // density and layout direction it is drawing under, and the exact pixel size to
        // record. Passing this scope's own values is what makes the captured bitmap match
        // the composable's real on-screen dimensions rather than a guess.
        layer.record(this, layoutDirection, size.toIntSize()) {
            this@drawWithContent.drawContent()
        }
        drawLayer(layer)
    }

    /**
     * Renders the recorded content to a bitmap.
     *
     * @return null before the first frame has been drawn, or if the allocation failed —
     *   a very tall card on a very low-memory device. Callers report that rather than
     *   sharing a blank image.
     */
    suspend fun capture(): Bitmap? = try {
        layer.toImageBitmap().asAndroidBitmap()
    } catch (e: IllegalStateException) {
        // Nothing recorded yet: capture was requested before the layer's first draw.
        null
    } catch (e: OutOfMemoryError) {
        null
    }
}

/** Remembers a [CanvasCapture] tied to this composition. */
@Composable
fun rememberCanvasCapture(): CanvasCapture {
    val layer = rememberGraphicsLayer()
    return remember(layer) { CanvasCapture(layer) }
}
