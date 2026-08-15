package com.orbitara.astrology.ui.components

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import com.orbitara.astrology.theme.*
import kotlin.math.*
import kotlin.random.Random

data class Star(
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
    val twinkleSpeed: Float,
    val twinkleOffset: Float,
    val zDepth: Float // Added for parallax calculation
)

@Composable
fun StarfieldBackground(
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") starCount: Int = 50,
    @Suppress("UNUSED_PARAMETER") showNebula: Boolean = false,
) {
    val actualStarCount = 100
    val context = LocalContext.current

    // Gyroscope / Tilt State
    var tiltOffset by remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        
        val sensorEventListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event?.let {
                    if (it.sensor.type == Sensor.TYPE_ROTATION_VECTOR) {
                        val rotationMatrix = FloatArray(9)
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, it.values)
                        val orientationAngles = FloatArray(3)
                        SensorManager.getOrientation(rotationMatrix, orientationAngles)
                        
                        // orientationAngles[1] is pitch (x-axis), orientationAngles[2] is roll (y-axis)
                        val pitch = -orientationAngles[1] 
                        val roll = orientationAngles[2]
                        
                        val maxOffset = 250f
                        tiltOffset = Offset(
                            x = (roll * maxOffset).coerceIn(-maxOffset, maxOffset),
                            y = (pitch * maxOffset).coerceIn(-maxOffset, maxOffset)
                        )
                    } else if (it.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                        // Fallback: Using gravity vector. values[0] is X (roll), values[1] is Y (pitch)
                        val maxOffset = 250f
                        // Normalize roughly between -1 and 1 (gravity is ~9.8)
                        val roll = (it.values[0] / 9.8f)
                        val pitch = (it.values[1] / 9.8f)
                        
                        tiltOffset = Offset(
                            x = (roll * maxOffset).coerceIn(-maxOffset, maxOffset),
                            y = (pitch * maxOffset).coerceIn(-maxOffset, maxOffset)
                        )
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        
        rotationSensor?.let {
            sensorManager.registerListener(sensorEventListener, it, SensorManager.SENSOR_DELAY_UI)
        }
        
        onDispose {
            sensorManager.unregisterListener(sensorEventListener)
        }
    }

    // Smooth out the raw tilt sensor data
    val animatedTiltX by animateFloatAsState(targetValue = tiltOffset.x, animationSpec = tween(150), label = "tiltX")
    val animatedTiltY by animateFloatAsState(targetValue = tiltOffset.y, animationSpec = tween(150), label = "tiltY")

    val stars = remember {
        List(actualStarCount) {
            Star(
                x = Random.nextFloat(),
                y = Random.nextFloat(),
                radius = Random.nextFloat() * 1.5f + 0.5f,
                alpha = Random.nextFloat() * 0.3f + 0.15f,
                twinkleSpeed = Random.nextFloat() * 4000f + 3000f,
                twinkleOffset = Random.nextFloat() * 2f * PI.toFloat(),
                zDepth = Random.nextFloat() * 2f + 0.2f // 0.2 (distant/slow) to 2.2 (close/fast)
            )
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "starfield")
    val time by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 2f * PI.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "time",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height

        // Background layer is static
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    GradientDarkTop,
                    GradientDarkBottom,
                ),
            ),
        )

        // Parallax Stars Layer
        stars.forEach { star ->
            val twinkle = sin(time * (2f * PI.toFloat() / star.twinkleSpeed * 1000f) + star.twinkleOffset)
            val alpha = (star.alpha * (0.6f + 0.4f * twinkle)).coerceIn(0.05f, 0.6f)
            
            // Calculate parallax translation based on zDepth
            val pX = animatedTiltX * star.zDepth
            val pY = animatedTiltY * star.zDepth

            translate(left = pX, top = pY) {
                // Ensure stars wrap around edges or just draw them way outside bounds initially
                // Since x/y are 0 to 1, we map them directly, but parallax pushes them. 
                // We don't want clipping, but drawing a bit off-screen is fine.
                drawCircle(
                    color = Color.White.copy(alpha = alpha),
                    radius = star.radius,
                    center = Offset(star.x * w, star.y * h),
                )
            }
        }
    }
}
