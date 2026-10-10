package com.orbitara.astrology.utils

import android.app.ActivityManager
import android.content.Context
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext

/**
 * How much motion this device and this user actually want.
 *
 * Two separate questions, deliberately kept apart:
 *
 * - [reduceMotion] is a *preference*. The user turned animations off in Accessibility or
 *   Developer options, and the correct response is to stop moving things — not to move
 *   them faster. Continuous ambient motion (orbits, drifting glows, shimmer sweeps) must
 *   not run at all; discrete state changes may still cross-fade, because an instant swap
 *   with no transition is harder to follow, not easier.
 *
 * - [lowPowerDevice] is a *capability*. A low-RAM device can render the paywall correctly
 *   but will drop frames if it is also compositing blurred layers and a particle field.
 *   The response there is to keep the design and drop the expensive decoration.
 *
 * Both are read once and cached in the composition rather than polled: the animator scale
 * is a system setting that requires leaving the app to change, so re-reading it every
 * frame would cost a binder call per frame to learn nothing.
 */
data class MotionPreferences(
    val reduceMotion: Boolean,
    val lowPowerDevice: Boolean,
) {
    /**
     * True when ambient, never-ending decoration should run.
     *
     * This is the single flag every `rememberInfiniteTransition` on a paywall is gated on.
     * An infinite transition that is started and then ignored still recomposes its subtree
     * every frame forever, so the gate has to be at the *creation* site, not on the value
     * it produces.
     */
    val allowAmbientMotion: Boolean get() = !reduceMotion && !lowPowerDevice

    /**
     * True when a real blur pass is both supported and affordable.
     *
     * Two independent reasons this can be false, and the platform one is the dangerous one:
     * `Modifier.blur` is a no-op below API 31, and this app's minSdk is 24. Anything that
     * used blur to *obscure* content — a redacted score, a locked reading behind frosted
     * glass — was therefore fully legible on every Android 7 through 11 device, silently.
     * Code that needs to hide something must branch on this and draw an opaque scrim, not
     * assume the blur landed.
     */
    val allowBlur: Boolean
        get() = !lowPowerDevice &&
            android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S

    /** Milliseconds for a discrete transition, collapsed toward instant when motion is off. */
    fun duration(normal: Int): Int = if (reduceMotion) 0 else normal
}

private val DefaultMotionPreferences = MotionPreferences(
    reduceMotion = false,
    lowPowerDevice = false,
)

/**
 * Ambient access to [MotionPreferences], so a deeply nested decoration does not need the
 * value threaded through every composable between it and the screen root.
 *
 * Defaults to full motion rather than throwing: a preview or a test that never installs a
 * provider should render the intended design, and the fallback being the *richer* branch
 * means a missing provider is visible in review rather than silently degrading production.
 */
val LocalMotionPreferences: ProvidableCompositionLocal<MotionPreferences> =
    compositionLocalOf { DefaultMotionPreferences }

/**
 * Read the platform's animation preference and device class.
 *
 * Android has no direct equivalent of iOS's `isReduceMotionEnabled`, so the honest signal
 * is [Settings.Global.ANIMATOR_DURATION_SCALE]. A scale of 0 is what both the Accessibility
 * "Remove animations" toggle and the Developer-options animator scale write, which covers
 * the two ways a user can ask for this. Anything below 1 is a deliberate reduction and is
 * treated as a request for less motion rather than for proportionally shorter motion —
 * scaling ambient orbital drift by 0.5 does not honour the intent behind setting it.
 *
 * Wrapped in runCatching because reading Settings.Global can throw on unusual OEM builds,
 * and a decorative animation is never worth a crash.
 */
@Composable
fun rememberMotionPreferences(): MotionPreferences {
    val context = LocalContext.current
    var preferences by remember(context) { mutableStateOf(readMotionPreferences(context)) }
    DisposableEffect(context) {
        val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { preferences = readMotionPreferences(context) }
        }
        val registered = runCatching {
            context.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer
            )
        }.isSuccess
        onDispose { if (registered) context.contentResolver.unregisterContentObserver(observer) }
    }
    return preferences
}

internal fun readMotionPreferences(context: Context): MotionPreferences {
    val scale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
    }.getOrDefault(1f)

    val lowRam = runCatching {
        (context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager)
            ?.isLowRamDevice == true
    }.getOrDefault(false)

    return MotionPreferences(
        reduceMotion = scale < 1f,
        lowPowerDevice = lowRam,
    )
}
