package com.orbitara.astrology.utils

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import kotlinx.coroutines.launch

/**
 * State holder for normalized device tilt angles in range [-1f, 1f].
 */
@Immutable
data class DeviceTilt(
    val pitch: Float = 0f, // vertical tilt (-1 = tilted forward, +1 = tilted backward)
    val roll: Float = 0f,  // horizontal tilt (-1 = tilted left, +1 = tilted right)
)

/**
 * Returns a smoothly animated [DeviceTilt] derived from the device's rotation sensor or accelerometer.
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

    val pitchAnim = remember { Animatable(0f) }
    val rollAnim = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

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

                            override fun onSensorChanged(event: SensorEvent?) {
                                if (event == null) return

                                val (rawPitch, rawRoll) = when (event.sensor.type) {
                                    Sensor.TYPE_ROTATION_VECTOR -> {
                                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                                        SensorManager.getOrientation(rotationMatrix, orientationValues)
                                        // orientationValues: [azimuth, pitch, roll] in radians
                                        val p = (orientationValues[1] / 0.785f).coerceIn(-1f, 1f) // ~45 deg max
                                        val r = (-orientationValues[2] / 0.785f).coerceIn(-1f, 1f)
                                        p to r
                                    }
                                    Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                                        val x = (event.values[0] / 5.0f).coerceIn(-1f, 1f)
                                        val y = (event.values[1] / 5.0f).coerceIn(-1f, 1f)
                                        y to -x
                                    }
                                    else -> 0f to 0f
                                }

                                coroutineScope.launch {
                                    pitchAnim.animateTo(
                                        targetValue = rawPitch,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = 180f
                                        )
                                    )
                                }
                                coroutineScope.launch {
                                    rollAnim.animateTo(
                                        targetValue = rawRoll,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = 180f
                                        )
                                    )
                                }
                            }

                            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                        }
                        sensorManager?.registerListener(
                            listener,
                            sensor,
                            SensorManager.SENSOR_DELAY_GAME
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
            }
        }
    }

    tiltState.value = DeviceTilt(pitch = pitchAnim.value, roll = rollAnim.value)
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

    val offsetX = with(density) { (depthX * tilt.roll).toPx() }
    val offsetY = with(density) { (depthY * tilt.pitch).toPx() }

    this.graphicsLayer {
        translationX = offsetX
        translationY = offsetY
        rotationX = -tilt.pitch * rotationMaxDeg
        rotationY = tilt.roll * rotationMaxDeg
        cameraDistance = 12f * density.density
    }
}
