package com.orbitara.astrology.utils

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * How much visual work this device can afford per frame.
 *
 * ## Why this is separate from [MotionPreferences]
 *
 * [MotionPreferences] already answers two questions: does the *user* want motion
 * (`reduceMotion`), and is this a low-RAM device (`lowPowerDevice`). Neither is sufficient
 * for the decision this file exists to make.
 *
 * `isLowRamDevice` is a binary flag the OEM sets, and it is set almost exclusively on Android
 * Go builds — which in practice means it is false on every device this app targets, including
 * a 2019 budget phone with 3 GB of RAM that absolutely cannot composite two full-screen
 * Canvas layers at 60 fps. Gating the app's ambient decoration on that flag is the same as not
 * gating it, and the result is the "premium" build being the one that stutters on the hardware
 * most of the audience owns.
 *
 * So capability is graded rather than flagged. Three tiers, because the design has three
 * genuinely different answers available — full orbital motion, simplified orbital motion, and
 * static composition — and interpolating between them produces neither.
 *
 * ## What each tier is allowed to draw
 *
 * The rule is that **layout never changes with tier**. A tier decides how much *motion and
 * overdraw* a screen commits to, never what is on it. If a card only appears on a flagship,
 * two users comparing the app see different products and one of them is missing a feature they
 * paid for. Every tier gets every screen, every reading and every control; the low tier gets
 * them without ambient animation.
 *
 * That constraint is what makes this safe to ship. The worst case is that a 2019 phone shows a
 * still starfield instead of a drifting one, which nobody can perceive as absence.
 *
 * ## Why the thresholds are these thresholds
 *
 * `totalMem` reports usable RAM, not nominal — the kernel and the carveouts are already
 * subtracted — so a marketed "8 GB" device reports roughly 7.3 GiB and a "6 GB" device
 * roughly 5.5 GiB. The boundaries below are therefore set *under* the round numbers they are
 * meant to catch, which is why they look arbitrary: 6.4 GiB is where 8 GB devices land, and
 * 3.4 GiB is where 4 GB devices land.
 *
 * The core count matters independently of RAM because Compose's recomposition and the
 * Canvas draw pass are on different threads: a big-little octa-core absorbs an ambient
 * animation on a spare core, a quad-core contends with it. And the API floor is a proxy for
 * GPU driver quality and for `Modifier.blur` (API 31+, see [MotionPreferences.allowBlur]).
 */
enum class DeviceCapabilityTier {
    /**
     * 2022-and-later upper mid-range and flagship. ~8 GB RAM, 6+ cores, API 31+.
     *
     * Draws everything: full elliptical orbits with motion trails, the parallax starfield,
     * blur, ambient radial glows, scroll-linked parallax.
     */
    High,

    /**
     * The 2021-2023 mainstream, and the tier the app is tuned against. ~4-6 GB RAM, API 29+.
     *
     * This is the target, not the fallback. If the app is smooth here it is smooth for the
     * majority of real installs. Orbits run with fewer bodies and no trails, the starfield
     * loses its parallax response, ambient glows are static rather than drifting.
     */
    Medium,

    /**
     * Budget and pre-2021 hardware, and anything the OEM flagged as low-RAM.
     *
     * No continuous animation of any kind. The signature grain and vignette stay — they are a
     * cached shader and cost one `drawRect` per frame — as do all discrete transitions, because
     * a screen change with no transition is harder to follow rather than cheaper to watch.
     */
    Low;

    /** Continuous, never-ending decoration: orbits, drifting glows, twinkle. */
    val allowAmbientMotion: Boolean get() = this != Low

    /**
     * Motion trails behind orbiting bodies.
     *
     * High only. A trail is drawn as a stack of translucent arcs, so it multiplies the
     * per-frame path work by the trail length — the single most expensive thing in the orbit
     * system and the least missed when absent.
     */
    val allowOrbitTrails: Boolean get() = this == High

    /**
     * Whether the starfield reads the rotation-vector sensor for parallax.
     *
     * High only, and the cost is not the arithmetic: a registered sensor listener at
     * `SENSOR_DELAY_UI` wakes the app roughly every 16 ms and invalidates the layer on every
     * event, so the starfield never gets to idle. On anything below High that is a continuous
     * battery draw for an effect that is subtle by design.
     */
    val allowSensorParallax: Boolean get() = this == High

    /** Scroll-linked parallax between background and content layers. */
    val allowScrollParallax: Boolean get() = this != Low

    /**
     * How many bodies the orbit system puts on screen.
     *
     * Each body is a filled circle plus a radial-gradient glow, and the glow is the expensive
     * half — a gradient shader per body per frame. Five reads as a planetary system; two still
     * reads as intentional; zero would read as a bug, which is why [Low] gets static bodies
     * rather than none.
     */
    val orbitBodyCount: Int
        get() = when (this) {
            High -> 5
            Medium -> 3
            Low -> 3
        }

    /**
     * Stars in the ambient field.
     *
     * The count is not the whole cost — each star also animates its own alpha — so this scales
     * more aggressively than the body count does.
     */
    val starCount: Int
        get() = when (this) {
            High -> 110
            Medium -> 60
            Low -> 40
        }

    /**
     * Ambient particle count for the aura layer, or zero to omit it entirely.
     *
     * Zero on [Medium] as well as [Low]. The aura and the orbit system occupy the same visual
     * register — soft moving points of light — so on a device that can only afford one of
     * them, the orbits are the one that carries meaning.
     */
    val auraParticleCount: Int
        get() = when (this) {
            High -> 48
            Medium -> 0
            Low -> 0
        }
}

/**
 * Ambient access to the device tier.
 *
 * `staticCompositionLocalOf` rather than `compositionLocalOf`: the value is read once per
 * process and never changes, so the dynamic variant's per-read change tracking is pure
 * overhead — and it would invalidate every reader if the provider ever recomposed.
 *
 * Defaults to [DeviceCapabilityTier.High] so a preview or a unit test renders the full
 * intended design. A missing provider is then visible in review as "this looks right",
 * rather than as a silently degraded screen nobody notices is degraded.
 */
val LocalDeviceTier: ProvidableCompositionLocal<DeviceCapabilityTier> =
    staticCompositionLocalOf { DeviceCapabilityTier.High }

/**
 * Grade this device, once.
 *
 * Keyed on the context so it survives recomposition; the underlying read is a
 * `getMemoryInfo` call plus two property reads, which is cheap but not free and has no
 * reason to happen twice.
 */
@Composable
fun rememberDeviceTier(): DeviceCapabilityTier {
    val context = LocalContext.current
    return remember(context) { readDeviceTier(context) }
}

/** ~6.4 GiB. Where a marketed 8 GB device's usable memory actually lands. */
private const val HIGH_TIER_MEMORY_BYTES = 6_800_000_000L

/** ~3.4 GiB. Where a marketed 4 GB device lands. */
private const val MEDIUM_TIER_MEMORY_BYTES = 3_600_000_000L

internal fun readDeviceTier(context: Context): DeviceCapabilityTier {
    val activityManager = runCatching {
        context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
    }.getOrNull()

    // An OEM-declared low-RAM device is Low regardless of what it reports elsewhere. The flag
    // is rare, but when it is set the platform itself has already disabled expensive effects
    // and is asking apps to do the same.
    val totalMemory = runCatching {
        val info = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(info)
        info.totalMem
    }.getOrDefault(0L)

    val cores = runCatching { Runtime.getRuntime().availableProcessors() }.getOrDefault(4)
    val api = Build.VERSION.SDK_INT

    return classifyDeviceTier(
        totalMemory = totalMemory,
        cores = cores,
        api = api,
        isLowRamDevice = activityManager?.isLowRamDevice == true,
    )
}

/** Pure tier policy, separated from platform reads so threshold regressions are testable. */
internal fun classifyDeviceTier(
    totalMemory: Long,
    cores: Int,
    api: Int,
    isLowRamDevice: Boolean,
): DeviceCapabilityTier {
    if (isLowRamDevice) return DeviceCapabilityTier.Low

    // Zero means the read failed rather than that the device has no memory. Medium is the
    // right answer for an unknown device: it is the tier the app is tuned against, so an
    // unrecognised device gets the well-tested path rather than the most expensive one.
    if (totalMemory <= 0L) return DeviceCapabilityTier.Medium

    return when {
        totalMemory >= HIGH_TIER_MEMORY_BYTES &&
            cores >= 6 &&
            api >= Build.VERSION_CODES.S -> DeviceCapabilityTier.High

        totalMemory >= MEDIUM_TIER_MEMORY_BYTES &&
            api >= Build.VERSION_CODES.Q -> DeviceCapabilityTier.Medium

        else -> DeviceCapabilityTier.Low
    }
}

/**
 * The effective tier, after the user's motion preference is applied.
 *
 * Exists so a call site does not have to remember to check both. Reading only the tier is
 * the mistake this prevents: a flagship with "Remove animations" enabled is [High] by
 * capability and must still draw nothing that moves, and that combination is easy to miss
 * because it never occurs on a developer's device.
 *
 * Capability can only be lowered here, never raised — a [Low] device with animations
 * enabled is still [Low].
 */
@Composable
fun rememberEffectiveTier(): DeviceCapabilityTier {
    val tier = LocalDeviceTier.current
    val motion = LocalMotionPreferences.current
    return remember(tier, motion.reduceMotion) {
        if (motion.reduceMotion) DeviceCapabilityTier.Low else tier
    }
}
