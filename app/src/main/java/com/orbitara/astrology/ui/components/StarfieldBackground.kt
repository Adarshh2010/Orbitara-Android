package com.orbitara.astrology.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * The ambient background, kept as a name because a dozen screens call it.
 *
 * ## What this used to be, and why it is now a forwarder
 *
 * This file held its own star field: 100 stars, its own `rememberInfiniteTransition`, and a
 * rotation-vector sensor listener registered in a `DisposableEffect(Unit)` — so the sensor
 * stayed subscribed for the whole composition on every device, at every tier, regardless of
 * the user's motion preference, to shift stars by up to 250 pixels. Home then stacked
 * `CosmicAura` on top of it, giving two full-screen animated layers with two independent
 * clocks behind the first screen a user sees.
 *
 * [CelestialOrbitSystem] replaces both with one node, one clock and one draw pass, and scales
 * itself to the device. Rather than edit a dozen call sites in the same pass that changed the
 * palette and the type, the old name forwards to the new component: every existing caller
 * inherits the tiering and the sensor gating without being touched, and there is exactly one
 * star field in the codebase instead of two that drifted apart.
 *
 * New code should call [CelestialOrbitSystem] directly — it is the one that can be told about
 * scroll offset and intensity, which is most of why it is worth having.
 *
 * @param starCount ignored. The count is a function of the device tier now, because the whole
 *   point is that a 2019 phone and a 2024 flagship must not draw the same number of them.
 *   Kept in the signature so the existing call sites still compile.
 * @param showNebula ignored. It was already unused before this change.
 */
@Composable
fun StarfieldBackground(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") starCount: Int = 50,
    @Suppress("UNUSED_PARAMETER") showNebula: Boolean = false,
) {
    CelestialOrbitSystem(modifier = modifier)
}
