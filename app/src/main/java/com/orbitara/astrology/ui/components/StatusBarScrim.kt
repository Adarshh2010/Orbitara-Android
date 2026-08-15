package com.orbitara.astrology.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Protects the status bar area on an edge-to-edge scrolling screen.
 *
 * ### Why this is needed
 *
 * `CosmicPathTheme` calls `WindowCompat.setDecorFitsSystemWindows(window, false)` and paints
 * both system bars transparent, which is the correct modern layout — the app draws behind the
 * clock and the battery icon and gets the full screen. What it also means is that anything in
 * a scrolling container passes *underneath* the status bar on its way up, and there is nothing
 * up there to hide it.
 *
 * The paywalls made that visible. Adding `windowInsetsTopHeight(WindowInsets.statusBars)` as
 * the first child of the scrolling Column, which they do, only pushes the content down at
 * rest — the spacer scrolls away with everything else. So on the natal-chart paywall the gold
 * "Your digital artefact" heading scrolled up and rendered directly through the system clock
 * and the signal icons: two sets of text on top of each other, neither readable. On a screen
 * asking for money that reads as broken, and it is the fastest way to make an otherwise
 * careful layout look cheap.
 *
 * A scrim fixes it without changing the layout: content still scrolls the full height, it just
 * fades out behind the bar instead of fighting it.
 *
 * ### Gradient rather than a solid block
 *
 * A solid bar would read as a title bar these screens do not have, and would cut the aurora
 * backdrop with a hard horizontal edge. The gradient is opaque at the very top, where the
 * system icons sit and legibility is non-negotiable, and clear by the bottom, so the effect is
 * that text dissolves as it leaves rather than sliding under a lid.
 *
 * ### Placement
 *
 * Must be the last child of the root `Box` — or at least after the scrolling content — so it
 * draws above it. Placed before, it is painted over and does nothing, which is a failure mode
 * that looks exactly like the bug it is meant to fix.
 */
@Composable
fun StatusBarScrim(
    modifier: Modifier = Modifier,
    color: Color = Color.Black,
    /** Extra height beyond the inset, so the fade completes below the icons. */
    extend: Dp = 12.dp,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            // Inset plus extend, added together. Chaining `.height(extend)` after
            // `windowInsetsTopHeight` would not add to it — the later constraint simply wins,
            // giving a 12dp scrim on a 48dp status bar.
            .windowInsetsTopHeight(WindowInsets.statusBars.add(WindowInsets(top = extend)))
            .background(
                Brush.verticalGradient(
                    // Fully opaque for the top two thirds: partial opacity behind a white
                    // status-bar glyph still leaves the text underneath legible through it,
                    // which is the overlap this exists to remove rather than soften.
                    0.0f to color,
                    0.62f to color,
                    1.0f to Color.Transparent,
                )
            )
    )
}
