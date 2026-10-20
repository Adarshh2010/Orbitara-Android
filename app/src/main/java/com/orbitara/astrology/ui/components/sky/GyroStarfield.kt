package com.orbitara.astrology.ui.components.sky

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.orbitara.astrology.utils.LocalMotionPreferences
import kotlin.math.max

/**
 * The night page's star field: real stars, moving with the phone.
 *
 * Every dot is a real star from the catalogue the engravings are drawn from (the rich southern
 * Milky Way around Argo, about seven hundred stars), sized and lit by its true brightness. They
 * sit in three depths, bright, middle and faint, and when the reader tilts the phone the depths
 * slide past each other by a few points, so the page reads as a window onto a sky with distance
 * in it. Nothing twinkles, nothing is invented, nothing glows.
 *
 * Onboarding only (the welcome and the question pages): inside the app the engraved skies keep
 * their own constellation animations and motion, untouched. Only on the night page; the day page
 * is paper. The sensor listens only while the screen is
 * resumed, re-centres on however the phone is being held, and is never started when the reader
 * has asked for less motion.
 */
@Composable
fun GyroStarfield(modifier: Modifier = Modifier, field: SkyPlate = SkyPlate.ARGO) {
    val context = LocalContext.current
    val motion = LocalMotionPreferences.current
    val chart by produceState(initialValue = SkyCharts.cached(field.key), field) {
        if (value == null) value = SkyCharts.load(context)[field.key]
    }
    val tilt = remember { mutableStateOf(Offset.Zero) }
    if (motion.allowAmbientMotion) TiltSensor(context) { tilt.value = it }

    val stars = chart?.stars ?: return
    val ink = Color(0xFFEDE3D0)
    Box(modifier.fillMaxSize().clearAndSetSemantics {}) {
        // Three depths: faint stars move least, bright ones most.
        for ((layer, depth) in listOf(0 to 0.30f, 1 to 0.62f, 2 to 1f)) {
            Canvas(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val shift = 16.dp.toPx() * depth
                        translationX = tilt.value.x * shift
                        translationY = tilt.value.y * shift
                    },
            ) {
                // The chart is a square of sky 4.6 plate-widths across (-1.8..2.8); stretch it over
                // the longer side of the screen with room to spare for the tilt.
                val span = max(size.width, size.height) * 1.12f
                val unit = span / 4.6f
                val left = (size.width - span) / 2f
                val top = (size.height - span) / 2f
                val dp = 1.dp.toPx()
                var n = 0
                while (n < stars.size) {
                    val m = stars[n + 2]
                    val inLayer = when (layer) { 0 -> m >= 4f; 1 -> m in 2.5f..3.999f; else -> m < 2.5f }
                    if (inLayer) {
                        val x = left + (stars[n] + 1.8f) * unit
                        val y = top + (stars[n + 1] + 1.8f) * unit
                        val r = max(0.5f, (5.4f - m) * 0.32f) * dp
                        val a = 0.12f + 0.46f * ((5.2f - m) / 4f).coerceIn(0f, 1f)
                        drawCircle(ink, r, Offset(x, y), alpha = a)
                    }
                    n += 3
                }
            }
        }
    }
}

/**
 * Reports how far the phone is tilted from the way it is being held, as -1..1 on each axis.
 * Uses the game rotation vector (no compass, so no jumps near metal), falling back to the
 * standard one. Re-centres slowly, so a reader lying down is not stuck with a shifted sky.
 */
@Composable
private fun TiltSensor(context: Context, onTilt: (Offset) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (manager == null || sensor == null) return@DisposableEffect onDispose {}

        val matrix = FloatArray(9)
        val angles = FloatArray(3)
        var basePitch = Float.NaN
        var baseRoll = Float.NaN
        var x = 0f
        var y = 0f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(matrix, event.values)
                SensorManager.getOrientation(matrix, angles)
                val pitch = angles[1]
                val roll = angles[2]
                if (basePitch.isNaN()) { basePitch = pitch; baseRoll = roll }
                // Drift the rest position toward how the phone is held (about four seconds).
                basePitch += (pitch - basePitch) * 0.006f
                baseRoll += (roll - baseRoll) * 0.006f
                val tx = ((roll - baseRoll) / 0.35f).coerceIn(-1f, 1f)
                val ty = ((pitch - basePitch) / 0.35f).coerceIn(-1f, 1f)
                // Smooth the raw sensor so the sky glides rather than trembles.
                x += (tx - x) * 0.18f
                y += (ty - y) * 0.18f
                onTilt(Offset(-x, y))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        fun start() = runCatching { manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME) }
        fun stop() = runCatching { manager.unregisterListener(listener) }
        val observer = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> start()
                Lifecycle.Event.ON_PAUSE -> stop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) start()
        onDispose {
            lifecycle.removeObserver(observer)
            stop()
        }
    }
}
