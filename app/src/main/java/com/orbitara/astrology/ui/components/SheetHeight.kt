package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.runtime.remember
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.OrbitaraTheme

/**
 * A sheet's scrolling body never grows tall enough to make the sheet full-screen. The sheet then
 * stays anchored to the bottom edge with a strip of the page showing above it, and a long body
 * scrolls inside the sheet instead of stretching it to full height, where scrolling and the
 * sheet's own drag fight and the sheet bounces. Size the body, never the sheet: a height set on
 * the sheet itself lays it out from the top and leaves a gap above the navigation bar.
 *
 * The ceiling is worked out from the real window, not from a share of "screen height" alone.
 * That figure includes the status and navigation bars on some Android versions and leaves them
 * out on others, so 92% of it plus the grab handle and the navigation bar added up to more than
 * the window on phones with three-button navigation or edge-to-edge windows: the sheet went
 * full-screen there, and bounced, while it behaved on the phone it was tuned on. The bars, the
 * handle and the body's own bottom padding are now taken off first, on every device.
 */
@Composable
fun Modifier.sheetMaxHeight(fraction: Float = 0.92f): Modifier {
    val density = LocalDensity.current
    // Read from the activity's own window, which is measured and inset already when the sheet
    // opens. The sheet's dialog window gets its size and insets a frame late, so a ceiling read
    // there started at the wrong height and the sheet jumped as soon as the real one arrived.
    val frame = stableWindowFrame()
    val window: androidx.compose.ui.unit.Dp
    val bars: androidx.compose.ui.unit.Dp
    if (frame != null) {
        window = with(density) { frame.heightPx.toDp() }
        bars = with(density) { (frame.topPx + frame.bottomPx).toDp() }
    } else {
        val windowPx = LocalWindowInfo.current.containerSize.height
        window = if (windowPx > 0) with(density) { windowPx.toDp() } else LocalConfiguration.current.screenHeightDp.dp
        bars = WindowInsets.systemBars.asPaddingValues().let { it.calculateTopPadding() + it.calculateBottomPadding() }
    }
    val ceiling = window - bars - SheetChrome
    return heightIn(max = minOf(window * fraction, ceiling).coerceAtLeast(240.dp))
}

/**
 * The insets every bottom sheet uses: the navigation bar's height, known from the first frame,
 * joined with the keyboard. Material's own insets reach a sheet's window one frame after it
 * opens, and the body hopped up by the bar's height as they landed. The sheet consumes these,
 * so a `navigationBarsPadding()` inside it adds nothing twice.
 */
@Composable
fun stableSheetInsets(): WindowInsets {
    val bottom = stableWindowFrame()?.bottomPx ?: return WindowInsets.navigationBars.union(WindowInsets.ime)
    return WindowInsets(0, 0, 0, bottom).union(WindowInsets.ime)
}

internal class WindowFrame(val heightPx: Int, val topPx: Int, val bottomPx: Int)

@Composable
internal fun stableWindowFrame(): WindowFrame? {
    val view = LocalView.current
    val configuration = LocalConfiguration.current
    return remember(view, configuration) {
        var ctx = view.context
        while (ctx is android.content.ContextWrapper && ctx !is android.app.Activity) ctx = ctx.baseContext
        val root = (ctx as? android.app.Activity)?.window?.decorView ?: return@remember null
        val insets = ViewCompat.getRootWindowInsets(root) ?: return@remember null
        if (root.height <= 0) return@remember null
        val b = insets.getInsets(WindowInsetsCompat.Type.systemBars())
        WindowFrame(root.height, b.top, b.bottom)
    }
}

/** The grab handle (48dp), a body's usual bottom padding (28dp) and the strip of page left showing above. */
private val SheetChrome = 104.dp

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
