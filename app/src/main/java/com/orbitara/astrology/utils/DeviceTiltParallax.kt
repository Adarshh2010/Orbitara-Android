package com.orbitara.astrology.utils

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * State holder for normalized device tilt angles in range [-1f, 1f].
 */
@Immutable
data class DeviceTilt(
    val pitch: Float = 0f, // vertical tilt (-1 = tilted forward, +1 = tilted backward)
    val roll: Float = 0f,  // horizontal tilt (-1 = tilted left, +1 = tilted right)
)

/**
 * Returns a smoothly filtered [DeviceTilt] derived from the device's rotation sensor or accelerometer.
 *
 * Automatically manages lifecycle subscription, battery policy, and low-pass filtering.
 * Returns a stationary [DeviceTilt] if motion policy disables expressive motion or sensor is unavailable.
 */
@Composable
fun rememberDeviceTilt(
    enabled: Boolean = true,
): State<DeviceTilt> {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val motionPolicy = LocalMotionPolicy.current
    val motionPreferences = LocalMotionPreferences.current

    val canAnimate = enabled &&
            motionPolicy.allowExpressiveMotion &&
            motionPreferences.allowAmbientMotion &&
            !motionPreferences.reduceMotion

    val tiltState = remember { mutableStateOf(DeviceTilt()) }

    if (!canAnimate) {
        return tiltState
    }

    DisposableEffect(lifecycleOwner, canAnimate) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        var listener: SensorEventListener? = null

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    if (sensor != null && listener == null) {
                        listener = object : SensorEventListener {
                            private val rotationMatrix = FloatArray(9)
                            private val orientationValues = FloatArray(3)
                            private var smoothPitch = 0f
                            private var smoothRoll = 0f

                            override fun onSensorChanged(sensorEvent: SensorEvent?) {
                                if (sensorEvent == null) return

                                val (rawPitch, rawRoll) = when (sensorEvent.sensor.type) {
                                    Sensor.TYPE_ROTATION_VECTOR -> {
                                        SensorManager.getRotationMatrixFromVector(rotationMatrix, sensorEvent.values)
                                        SensorManager.getOrientation(rotationMatrix, orientationValues)
                                        // orientationValues: [azimuth, pitch, roll] in radians
                                        val p = (orientationValues[1] / 0.785f).coerceIn(-1f, 1f) // ~45 deg max
                                        val r = (-orientationValues[2] / 0.785f).coerceIn(-1f, 1f)
                                        p to r
                                    }
                                    Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                                        val x = (sensorEvent.values[0] / 5.0f).coerceIn(-1f, 1f)
                                        val y = (sensorEvent.values[1] / 5.0f).coerceIn(-1f, 1f)
                                        y to -x
                                    }
                                    else -> 0f to 0f
                                }

                                // Exponential moving average low-pass filter for butter-smooth, crash-free motion
                                smoothPitch += 0.12f * (rawPitch - smoothPitch)
                                smoothRoll += 0.12f * (rawRoll - smoothRoll)

                                tiltState.value = DeviceTilt(
                                    pitch = smoothPitch.coerceIn(-1f, 1f),
                                    roll = smoothRoll.coerceIn(-1f, 1f)
                                )
                            }

                            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                        }
                        sensorManager?.registerListener(
                            listener,
                            sensor,
                            SensorManager.SENSOR_DELAY_UI
                        )
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    listener?.let {
                        sensorManager?.unregisterListener(it)
                        listener = null
                    }
                }
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            listener?.let {
                sensorManager?.unregisterListener(it)
                listener = null
            }
        }
    }

    return tiltState
}

/**
 * Applies subtle 2.5D optical tilt parallax to this composable using device gyroscope orientation.
 */
fun Modifier.deviceTiltParallax(
    depthX: Dp = 10.dp,
    depthY: Dp = 10.dp,
    rotationMaxDeg: Float = 3.5f,
    enabled: Boolean = true,
): Modifier = composed {
    val tilt by rememberDeviceTilt(enabled = enabled)
    val density = LocalDensity.current

    val safeRoll = if (tilt.roll.isNaN() || tilt.roll.isInfinite()) 0f else tilt.roll
    val safePitch = if (tilt.pitch.isNaN() || tilt.pitch.isInfinite()) 0f else tilt.pitch

    val offsetX = with(density) { (depthX * safeRoll).toPx() }
    val offsetY = with(density) { (depthY * safePitch).toPx() }

    this.graphicsLayer {
        translationX = offsetX
        translationY = offsetY
        rotationX = -safePitch * rotationMaxDeg
        rotationY = safeRoll * rotationMaxDeg
        cameraDistance = 12f * density.density
    }
}
