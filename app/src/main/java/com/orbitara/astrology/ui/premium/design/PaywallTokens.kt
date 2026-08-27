package com.orbitara.astrology.ui.premium.design

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.StardustGold

/**
 * The Orbitara purchase language, in one place.
 *
 * Every paywall in this app previously carried its own palette, its own hero, its own CTA
 * component and its own idea of how much space a heading needs — three screens with three
 * unrelated accent colours (navy/gold, rose/pink, black/white), three separately written
 * shimmer buttons and three different close-button alignments. The result reads as three
 * products rather than as one, which is precisely the thing that makes an app feel assembled
 * rather than designed.
 *
 * The constraint this file enforces is *restraint*. Each surface gets exactly one accent, one
 * glow, and the same structure. Depth comes from a dark ground, hairline borders and
 * whitespace — not from stacking gradients and glass on every element.
 */
object PaywallTokens {

    // ── Ground ────────────────────────────────────────────────────────────────
    //
    // "Dark Luxury" SaaS theme. Pure obsidian blacks, deep slate borders, and rich
    // glowing accents. This replaces the previous near-blacks with a high-end luxury feel.

    /** The deep obsidian base of every purchase surface. */
    val Ground = Color(0xFF030303)

    /** One step up: deep slate for elevated cards and glassmorphism bases. */
    val GroundElevated = Color(0xFF0C0E14)

    /** Card fill. A subtle wash of slate/white for contrast. */
    val Surface = Color(0x0AFFFFFF)

    /** Selected card fill, before the accent wash is applied over it. */
    val SurfaceSelected = Color(0x14FFFFFF)

    /** Hairline. Deep slate border for premium structuring. */
    val Hairline = Color(0xFF1E2330)

    /** Hairline on a selected or emphasised element. */
    val HairlineStrong = Color(0xFF384058)

    // ── Glows ─────────────────────────────────────────────────────────────────
    
    /** The core SaaS "Dark Luxury" glow used for the paywall backdrop */
    val LuxuryGlow = Color(0xFF1E174D)

    // ── Type ──────────────────────────────────────────────────────────────────

    val TextPrimary = Color(0xFFFAFAFA)
    val TextSecondary = Color(0xFF94949C)
    val TextTertiary = Color(0xFF63636C)

    /** Legal and renewal disclosure. Readable, not shouty — it must never look hidden. */
    val TextLegal = Color(0x8FF7F5F2)

    // ── Border radii ──────────────────────────────────────────────────────────

    val RadiusCard: Dp = 18.dp
    val RadiusControl: Dp = 14.dp
    val RadiusPill: Dp = 100.dp

    // ── Motion ────────────────────────────────────────────────────────────────

    /**
     * The press response for anything tappable on a purchase surface.
     *
     * Slightly stiffer and less bouncy than the app's general button spring. A purchase
     * control that wobbles reads as playful; this one should read as mechanical and certain.
     */
    fun <T> pressSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow,
    )

    /** Selection changes: a plan card taking or losing emphasis. */
    fun <T> selectionSpring(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
    )

    /** The entrance curve. Fast out, long settle — the standard "expensive" easing. */
    val EnterEasing: Easing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)

    /** Milliseconds between staggered entrance elements. Small; this is not a slideshow. */
    const val StaggerMs = 55

    const val EnterDurationMs = 520
}

/**
 * The accent identity of one purchase surface.
 *
 * Each paid product gets a single accent and a single ambient glow hue, and nothing else
 * varies. That is what lets four screens feel like one system while still being
 * distinguishable at a glance — the reader learns "gold means the chart" without any label
 * saying so.
 */
@Immutable
data class PaywallPalette(
    val accent: Color,
    /** The ambient glow behind the hero. Never more than one per screen. */
    val glow: Color,
    /** Text/icon colour to place *on* [accent]. Gold and champagne need a dark label. */
    val onAccent: Color,
) {
    companion object {
        /**
         * Champagne gold — the one-time, keepsake products.
         *
         * Gold is reserved for things the user *owns* rather than rents: the natal chart and
         * its PDF. Using it for the subscription too would erase the only visual cue that
         * distinguishes a permanent purchase from a recurring one, which is the single
         * clarification most worth making on these screens.
         */
        val Chart = PaywallPalette(
            accent = StardustGold,
            glow = Color(0xFF6E5828),
            onAccent = Color(0xFF120E06),
        )

        /**
         * Restrained indigo-violet — Orbitara Pro.
         *
         * A violet that stops well short of the saturated purple that reads as generic. The
         * glow is desaturated deliberately: at full chroma behind a hero it becomes the
         * "AI purple blob" this design is trying not to be.
         */
        val Pro = PaywallPalette(
            accent = Color(0xFFA8A0F0),
            glow = Color(0xFF2A2560),
            onAccent = Color(0xFF0B0920),
        )

        /** Two-people surfaces. Warm rose, used sparingly — never a pink gradient wash. */
        val Relationship = PaywallPalette(
            accent = Color(0xFFF0899F),
            glow = Color(0xFF54202F),
            onAccent = Color(0xFF1B0A0F),
        )

        /** Tarot. Cooler and more nocturnal than Pro, to match the card imagery. */
        val Tarot = PaywallPalette(
            accent = Color(0xFF8FB6F5),
            glow = Color(0xFF1B2E58),
            onAccent = Color(0xFF08111F),
        )

        /** Credits. Neutral warm, because credits are a utility, not a headline product. */
        val Credits = PaywallPalette(
            accent = StardustGold,
            glow = Color(0xFF3D3A2A),
            onAccent = Color(0xFF120E06),
        )

        /** The second identity on a two-person surface: "you", against their rose. */
        val CounterpartBlue: Color = AccentBlue

    }
}

/**
 * Vertical breathing room, adapted to the viewport.
 *
 * A purchase surface has a hard requirement the rest of the app does not: hero, value,
 * price and CTA all have to be reachable without hunting. On a 667dp-tall viewport
 * (iPhone SE, small Android) the same spacing that looks generous on a 900dp screen pushes
 * the plan selector under the fold, and the fix cannot be "let it scroll" — a price the user
 * has to scroll to find is a price they compare against nothing.
 *
 * So the layout keeps its proportions and shrinks its gaps, and the hero gives up size
 * first. Three named tiers rather than a continuous scale, because two of these values also
 * pick a *different* hero size, and interpolating art sizes produces blurry, off-grid
 * results.
 */
@Immutable
data class PaywallMetrics(
    val heroSize: Dp,
    val sectionGap: Dp,
    val blockGap: Dp,
    val horizontalPadding: Dp,
    val headlineLines: Int,
    /** True on the shortest viewports, where secondary detail must collapse behind a tap. */
    val compact: Boolean,
) {
    companion object {
        /** iPhone SE-class and small Android: ~640dp and under of usable height. */
        // Hero sizes reduced across the board after seeing these on a 1080x2400 device.
        //
        // The hero was taking roughly a third of the viewport, which pushed the benefit list
        // into a scroll region so short that its last line was cut mid-glyph directly above the
        // plan cards. The reader's conclusion is not "there is more below", it is "this screen
        // is broken" — and the benefits are the part doing the selling. A smaller hero costs
        // nothing: it is decorative, and it still reads as the focal point at these sizes.
        val Small = PaywallMetrics(
            heroSize = 96.dp,
            sectionGap = 14.dp,
            blockGap = 8.dp,
            horizontalPadding = 20.dp,
            headlineLines = 2,
            compact = true,
        )

        /** The great majority of phones. */
        val Regular = PaywallMetrics(
            heroSize = 128.dp,
            sectionGap = 22.dp,
            blockGap = 12.dp,
            horizontalPadding = 24.dp,
            headlineLines = 2,
            compact = false,
        )

        /** Large phones and tablets. */
        val Large = PaywallMetrics(
            heroSize = 160.dp,
            sectionGap = 28.dp,
            blockGap = 14.dp,
            horizontalPadding = 26.dp,
            headlineLines = 3,
            compact = false,
        )

        fun forHeight(availableHeight: Dp): PaywallMetrics = when {
            availableHeight < 660.dp -> Small
            availableHeight < 820.dp -> Regular
            else -> Large
        }
    }
}

/**
 * Metrics for the current window.
 *
 * ### Window, not screen
 *
 * Measured from [LocalWindowInfo]'s container size rather than `Configuration.screenHeightDp`.
 * The two differ exactly where it matters: `screenHeightDp` describes the *display*, so an app
 * in split-screen or a freeform window reports the full device height and would pick the roomiest
 * tier while actually having half of it — pushing the plan selector off a viewport that this whole
 * mechanism exists to fit. The container size is the window the paywall is really drawn in.
 *
 * ### Not BoxWithConstraints
 *
 * A `BoxWithConstraints` would also give a true measurement, but only *after* measuring, so the
 * first frame renders at one tier and the second at another. Since two of these tiers also select
 * a different hero size, that is a visible jump on precisely the small screens being served.
 * Reading the window up front means every element agrees on the tier from the first composition.
 */
@Composable
fun rememberPaywallMetrics(): PaywallMetrics {
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val heightPx = windowInfo.containerSize.height
    return remember(heightPx, density) {
        val heightDp = with(density) { heightPx.toDp() }
        PaywallMetrics.forHeight(heightDp)
    }
}
