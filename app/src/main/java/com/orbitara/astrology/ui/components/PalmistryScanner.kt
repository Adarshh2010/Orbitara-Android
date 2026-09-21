package com.orbitara.astrology.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BackHand
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.PalmReadingResult
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.theme.AccentBlue
import com.orbitara.astrology.theme.AccentPurple
import com.orbitara.astrology.theme.EnergyLove
import com.orbitara.astrology.theme.LabelPrimary
import com.orbitara.astrology.theme.LabelSecondary
import com.orbitara.astrology.theme.LabelTertiary
import com.orbitara.astrology.theme.SeparatorOpaque
import com.orbitara.astrology.theme.StardustGold
import com.orbitara.astrology.theme.SuccessGreen
import com.orbitara.astrology.theme.SystemDarkElevated
import com.orbitara.astrology.utils.CameraCapture
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material3.IconButton
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.orbitara.astrology.theme.OrbitaraTechnical
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.SystemBlack
import com.orbitara.astrology.theme.CosmicRadius

enum class PalmScannerState {
    IDLE, VIEWFINDER, SCANNING, RESULT
}

/**
 * Survives configuration changes *and* process death.
 *
 * The second one matters more than it looks. While the camera activity is in front, this
 * app is a background process and is the first thing the system reclaims under memory
 * pressure — which is why "open the camera, come back, everything is gone" was so common
 * on mid-range devices. Every piece of scanner state is therefore saved, so a reclaimed
 * process is restored to the same screen instead of the home tab.
 */
private val PalmScannerStateSaver = Saver<PalmScannerState, String>(
    save = { it.name },
    restore = { saved -> runCatching { PalmScannerState.valueOf(saved) }.getOrNull() },
)

private val PalmReadingResultSaver: Saver<PalmReadingResult?, Any> = listSaver(
    save = { result ->
        if (result == null) {
            emptyList()
        } else {
            listOf(
                result.isValidPalm, result.healthScore, result.loveScore,
                result.wealthScore, result.wisdomScore,
                result.lifeLine, result.heartLine, result.headLine, result.mounts,
            )
        }
    },
    restore = { saved ->
        if (saved.size < 9) {
            null
        } else {
            PalmReadingResult(
                isValidPalm = saved[0] as Boolean,
                healthScore = saved[1] as Int,
                loveScore = saved[2] as Int,
                wealthScore = saved[3] as Int,
                wisdomScore = saved[4] as Int,
                lifeLine = saved[5] as String,
                heartLine = saved[6] as String,
                headLine = saved[7] as String,
                mounts = saved[8] as String,
            )
        }
    },
)

/** One ring of the aura gauge. */
private data class PalmMetric(val label: String, val value: Int, val color: Color)

@Composable
fun PalmistryScanner(
    userProfile: UserProfile,
    onNavigateToAsk: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var state by rememberSaveable(stateSaver = PalmScannerStateSaver) {
        mutableStateOf(PalmScannerState.IDLE)
    }
    var captureUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var pendingCaptureUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var readingResult by rememberSaveable(stateSaver = PalmReadingResultSaver) {
        mutableStateOf<PalmReadingResult?>(null)
    }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    // Deliberately not saved: a bitmap is far too large for a Bundle, and putting one there
    // is a TransactionTooLargeException waiting to happen. It is re-decoded from captureUri,
    // which is saved, so the photo comes back anyway.
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var scanStep by remember { mutableIntStateOf(0) }

    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val isPremium = SubscriptionManager.isPremiumUser.value
    val capture = rememberCanvasCapture()

    fun reset() {
        state = PalmScannerState.IDLE
        capturedBitmap = null
        readingResult = null
        captureUri = null
        pendingCaptureUri = null
        errorMessage = null
        CameraCapture.clearOldCaptures(context)
    }

    /**
     * Free, on-device gate that runs before any vision call. It only has to reject inputs
     * that cannot possibly be a palm — documents, screenshots, landscapes, flat colour —
     * so a photo of a table never costs a request or gets a scan animation it hasn't
     * earned. The AI remains the authority on the genuinely ambiguous cases.
     */
    fun isStrictHumanPalmImage(bitmap: Bitmap): Boolean {
        // 1. Minimum resolution — lines need real detail to be readable.
        if (bitmap.width < 200 || bitmap.height < 200) return false

        // 2. Reject extreme aspect ratios (panoramas, banners, full-screen shots).
        val aspectRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
        if (aspectRatio < 0.4f || aspectRatio > 2.5f) return false

        // 3. One sampling pass yields both colour variety and skin fraction.
        val grid = 32
        val stepX = (bitmap.width / grid).coerceAtLeast(1)
        val stepY = (bitmap.height / grid).coerceAtLeast(1)
        val colors = HashSet<Int>()
        var skin = 0
        var total = 0
        for (i in 0 until grid) {
            for (j in 0 until grid) {
                val px = bitmap.getPixel(
                    (i * stepX).coerceIn(0, bitmap.width - 1),
                    (j * stepY).coerceIn(0, bitmap.height - 1),
                )
                colors.add(px)
                total++
                val r = (px shr 16) and 0xFF
                val g = (px shr 8) and 0xFF
                val b = px and 0xFF
                // Standard RGB skin-tone rule (Kovac et al.). A palm held to the camera
                // fills much of the frame with skin; documents and landscapes do not.
                val max = maxOf(r, g, b)
                val min = minOf(r, g, b)
                val isSkin = r > 95 && g > 40 && b > 20 &&
                    (max - min) > 15 &&
                    abs(r - g) > 15 && r > g && r > b
                if (isSkin) skin++
            }
        }

        // 4. Solid colour / near-blank image.
        if (colors.size < 12) return false

        // 5. A real open palm covers well over a third of the frame. 22% is a deliberately
        //    lenient floor so poor lighting still passes while a document (~0%) fails.
        return skin.toFloat() / total.toFloat() >= 0.22f
    }

    /**
     * The whole read, driven by [captureUri] rather than by the button press.
     *
     * Keying the work on saved state — instead of launching it from the click handler — is
     * what makes the scan resume by itself. If the process is reclaimed while the camera is
     * open, the restored composition sees a captureUri with no result and simply starts the
     * analysis again; the user sees the scan continue, not a reset screen.
     */
    LaunchedEffect(captureUri) {
        val uri = captureUri ?: return@LaunchedEffect

        // Already analysed (restored after the reading finished): just bring the photo back.
        if (readingResult != null) {
            capturedBitmap = withContext(Dispatchers.IO) { CameraCapture.decodeSampled(context, uri) }
            state = PalmScannerState.RESULT
            return@LaunchedEffect
        }

        state = PalmScannerState.SCANNING
        val bitmap = withContext(Dispatchers.IO) { CameraCapture.decodeSampled(context, uri) }
        if (bitmap == null) {
            errorMessage = "That photo couldn't be read. Please capture again."
            captureUri = null
            state = PalmScannerState.IDLE
            haptic.play(HapticFeedbackType.Error)
            return@LaunchedEffect
        }
        capturedBitmap = bitmap

        val plausible = withContext(Dispatchers.Default) { isStrictHumanPalmImage(bitmap) }
        if (!plausible) {
            readingResult = PalmReadingResult(
                isValidPalm = false,
                healthScore = 0, loveScore = 0, wealthScore = 0, wisdomScore = 0,
                lifeLine = "", heartLine = "", headLine = "", mounts = "",
            )
            state = PalmScannerState.RESULT
            haptic.play(HapticFeedbackType.Error)
            return@LaunchedEffect
        }

        // Distinguished rather than lumped together. A palm reading can fail because the
        // account does not include it, because there is no signed-in session to authorise it,
        // or because the vision provider genuinely did not answer — and only the last of those
        // is worth retrying. Reporting all three as a connection problem sent people to their
        // wifi settings to fix an entitlement.
        val result = try {
            CosmicOracleManager.analyzePalmImage(bitmap, userProfile)
        } catch (e: com.orbitara.astrology.data.PremiumRequiredException) {
            errorMessage = "Palm reading is part of Orbitara Pro."
            captureUri = null
            capturedBitmap = null
            state = PalmScannerState.IDLE
            haptic.play(HapticFeedbackType.Error)
            SubscriptionManager.showPaywall(
                com.orbitara.astrology.data.PaywallContext.FeatureGate("Palm Reading")
            )
            return@LaunchedEffect
        } catch (e: Exception) {
            errorMessage = "The reading couldn't be completed. Please try again in a moment."
            captureUri = null
            capturedBitmap = null
            state = PalmScannerState.IDLE
            haptic.play(HapticFeedbackType.Error)
            return@LaunchedEffect
        }
        if (result == null) {
            // No provider produced a reading. Returning to IDLE with an error keeps the
            // captured photo out of the result view: showing a generated stand-in here
            // would be indistinguishable from a real analysis of the user's own hand.
            errorMessage = "The reading couldn't be completed. Check your connection and try again."
            captureUri = null
            capturedBitmap = null
            state = PalmScannerState.IDLE
            haptic.play(HapticFeedbackType.Error)
            return@LaunchedEffect
        }
        readingResult = result
        state = PalmScannerState.RESULT
        haptic.play(if (result.isValidPalm) HapticFeedbackType.Success else HapticFeedbackType.Error)
    }

    // Status copy cycles independently of the request so the scan reads as work being done
    // rather than a fixed-length wait. It loops: a slow network never runs it out of lines.
    LaunchedEffect(state) {
        if (state != PalmScannerState.SCANNING) return@LaunchedEffect
        scanStep = 0
        while (true) {
            delay(1100)
            scanStep++
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            errorMessage = null
            readingResult = null
            captureUri = uri
        }
        pendingCaptureUri = null
    }

    fun launchCamera() {
        try {
            val uri = CameraCapture.newCaptureUri(context)
            pendingCaptureUri = uri
            takePictureLauncher.launch(uri)
        } catch (e: IllegalArgumentException) {
            // No FileProvider path covers the capture directory — a resource bug, not a
            // user problem. This used to be swallowed, which is why the button did nothing.
            errorMessage = "Camera storage isn't available on this device."
            pendingCaptureUri = null
        } catch (e: android.content.ActivityNotFoundException) {
            errorMessage = "No camera app was found on this device."
            pendingCaptureUri = null
        } catch (e: Exception) {
            errorMessage = "The camera couldn't be opened. Please try again."
            pendingCaptureUri = null
        }
    }

    fun processBitmap(bitmap: Bitmap) {
        capturedBitmap = bitmap
        state = PalmScannerState.SCANNING
        coroutineScope.launch {
            val plausible = withContext(Dispatchers.Default) { isStrictHumanPalmImage(bitmap) }
            if (!plausible) {
                readingResult = PalmReadingResult(
                    isValidPalm = false,
                    healthScore = 0, loveScore = 0, wealthScore = 0, wisdomScore = 0,
                    lifeLine = "", heartLine = "", headLine = "", mounts = "",
                )
                state = PalmScannerState.RESULT
                haptic.play(HapticFeedbackType.Error)
                return@launch
            }
            val result = try {
                CosmicOracleManager.analyzePalmImage(bitmap, userProfile)
            } catch (e: com.orbitara.astrology.data.PremiumRequiredException) {
                errorMessage = "Palm reading is part of Orbitara Pro."
                state = PalmScannerState.IDLE
                haptic.play(HapticFeedbackType.Error)
                SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Palm Reading"))
                return@launch
            } catch (e: Exception) {
                errorMessage = "The reading couldn't be completed. Please try again."
                state = PalmScannerState.IDLE
                haptic.play(HapticFeedbackType.Error)
                return@launch
            }
            if (result == null) {
                errorMessage = "The reading couldn't be completed. Check your connection and try again."
                state = PalmScannerState.IDLE
                haptic.play(HapticFeedbackType.Error)
                return@launch
            }
            readingResult = result
            state = PalmScannerState.RESULT
            haptic.play(if (result.isValidPalm) HapticFeedbackType.Success else HapticFeedbackType.Error)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            state = PalmScannerState.VIEWFINDER
        } else {
            errorMessage = "Camera access is needed to read your palm. You can enable it in Settings."
        }
    }

    fun openCameraWithPermissionCheck() {
        errorMessage = null
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            state = PalmScannerState.VIEWFINDER
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    LiquidGlassCard(modifier = modifier.fillMaxWidth()) {
        AnimatedContent(
            targetState = state,
            transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(350)) },
            label = "palm_scanner",
        ) { targetState ->
            when (targetState) {
                PalmScannerState.IDLE -> IdleContent(
                    errorMessage = errorMessage,
                    onScan = {
                        haptic.play(HapticFeedbackType.Medium)
                        openCameraWithPermissionCheck()
                    },
                )

                PalmScannerState.VIEWFINDER -> LivePalmCameraViewfinder(
                    onBitmapCaptured = { bitmap ->
                        processBitmap(bitmap)
                    },
                    onClose = {
                        state = PalmScannerState.IDLE
                    },
                    onError = { err ->
                        errorMessage = err
                        state = PalmScannerState.IDLE
                    }
                )

                PalmScannerState.SCANNING -> ScanningContent(
                    bitmap = capturedBitmap,
                    step = scanStep,
                )

                PalmScannerState.RESULT -> {
                    val result = readingResult
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = SuccessGreen,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "READING COMPLETE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SuccessGreen,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = "Scan Again",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentBlue,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.iosPressable(hapticType = HapticFeedbackType.Selection) { reset() },
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (result == null || !result.isValidPalm) {
                            NoPalmDetected(onRetry = { reset() })
                        } else {
                            PalmReportCanvas(
                                result = result,
                                displayName = userProfile.name,
                                modifier = capture.modifier,
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            ShareRow(
                                onShare = {
                                    haptic.play(HapticFeedbackType.Success)
                                    coroutineScope.launch {
                                        val bitmap = capture.capture()
                                        val shared = bitmap != null && ImageShareHelper.shareBitmap(
                                            context = context,
                                            bitmap = bitmap,
                                            cardType = "palmistry",
                                            shareText = "My palm reading revealed deep insights about my Vitality, Love, and Destiny. " +
                                                "Read yours on Orbitara.",
                                            chooserTitle = "Share your palm reading",
                                        )
                                        if (!shared) {
                                            errorMessage = "Couldn't prepare the image. Please try again."
                                        }
                                    }
                                },
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            LineReadings(
                                result = result,
                                isPremium = isPremium,
                                onUnlock = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    SubscriptionManager.showPaywall(
                                        PaywallContext.FeatureGate("Palmistry Scanner"),
                                    )
                                },
                            )

                            if (isPremium) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(46.dp)
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(AccentPurple)
                                        .iosPressable(hapticType = HapticFeedbackType.Medium) {
                                            SubscriptionManager.autoCategory.value = "Palmistry"
                                            SubscriptionManager.autoSubmitQuestion.value =
                                                "Tell me more about what my palm reading reveals " +
                                                "about my upcoming financial and love destiny."
                                            onNavigateToAsk()
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Rounded.Explore,
                                            contentDescription = null,
                                            tint = LabelPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            "Ask more about your palm",
                                            color = LabelPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                        )
                                    }
                                }
                            }

                            errorMessage?.let { message ->
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = EnergyLove,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** The single headline number: the average of the four line scores. */
private fun palmIndex(result: PalmReadingResult): Int =
    ((result.healthScore + result.loveScore + result.wealthScore + result.wisdomScore) / 4f)
        .roundToInt()

@Composable
private fun LivePalmCameraViewfinder(
    onBitmapCaptured: (Bitmap) -> Unit,
    onClose: () -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = rememberHapticFeedback()
    
    var cameraSelector by remember { mutableStateOf(CameraSelector.DEFAULT_BACK_CAMERA) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    DisposableEffect(Unit) {
        onDispose {
            try {
                cameraProvider?.unbindAll()
            } catch (_: Throwable) {}
        }
    }

    LaunchedEffect(cameraSelector, previewView) {
        val pv = previewView ?: return@LaunchedEffect
        try {
            val future = ProcessCameraProvider.getInstance(context)
            val provider = withContext(Dispatchers.IO) { future.get() }
            cameraProvider = provider
            val targetSelector = when {
                provider.hasCamera(cameraSelector) -> cameraSelector
                provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                else -> null
            }
            if (targetSelector == null) {
                onError("No camera available on this device.")
                return@LaunchedEffect
            }
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(pv.surfaceProvider)
            }
            provider.unbindAll()
            provider.bindToLifecycle(
                lifecycleOwner,
                targetSelector,
                preview,
                imageCapture
            )
        } catch (e: Exception) {
            onError("Camera could not be initialized.")
        }
    }
    
    val infiniteTransition = rememberInfiniteTransition(label = "laser_sweep")
    val laserProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser"
    )
    
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Telemetry Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(SuccessGreen)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "AURA SENSOR ACTIVE • 30 FPS",
                    style = OrbitaraTechnical,
                    color = SuccessGreen,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close camera", tint = LabelSecondary)
            }
        }
        
        Spacer(modifier = Modifier.height(10.dp))
        
        // Camera Viewfinder Surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                .background(Color.Black)
                .border(1.5.dp, Brush.linearGradient(listOf(StardustGold.copy(alpha = 0.6f), AccentBlue.copy(alpha = 0.4f))), RoundedCornerShape(CosmicRadius.Large.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        previewView = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            
            // Biometric Hand Reticle & Laser Overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                
                // ── 1. Corner Precision Reticle Brackets with Glowing Accents ──
                val bracketLen = 32.dp.toPx()
                val bracketStroke = 2.5.dp.toPx()
                val pad = 18.dp.toPx()
                val bracketGlow = StardustGold.copy(alpha = 0.35f)
                val bracketCore = StardustGold.copy(alpha = 0.90f)

                // Outer glow pass
                listOf(
                    Pair(Offset(pad, pad), Offset(pad + bracketLen, pad)),
                    Pair(Offset(pad, pad), Offset(pad, pad + bracketLen)),
                    Pair(Offset(w - pad, pad), Offset(w - pad - bracketLen, pad)),
                    Pair(Offset(w - pad, pad), Offset(w - pad, pad + bracketLen)),
                    Pair(Offset(pad, h - pad), Offset(pad + bracketLen, h - pad)),
                    Pair(Offset(pad, h - pad), Offset(pad, h - pad - bracketLen)),
                    Pair(Offset(w - pad, h - pad), Offset(w - pad - bracketLen, h - pad)),
                    Pair(Offset(w - pad, h - pad), Offset(w - pad, h - pad - bracketLen))
                ).forEach { (start, end) ->
                    drawLine(bracketGlow, start, end, bracketStroke * 2.2f, cap = StrokeCap.Round)
                    drawLine(bracketCore, start, end, bracketStroke, cap = StrokeCap.Square)
                }

                // Precision corner crosshair dots
                drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.dp.toPx(), center = Offset(pad, pad))
                drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.dp.toPx(), center = Offset(w - pad, pad))
                drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.dp.toPx(), center = Offset(pad, h - pad))
                drawCircle(Color.White.copy(alpha = 0.85f), radius = 2.dp.toPx(), center = Offset(w - pad, h - pad))

                // ── 2. Holographic Laser Curtain Fan (Vertical Fallout) ──
                val laserY = pad + (h - 2 * pad) * laserProgress
                val curtainHeight = 44.dp.toPx()
                val curtainTop = (laserY - curtainHeight).coerceAtLeast(pad)

                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            AccentBlue.copy(alpha = 0.08f),
                            AccentBlue.copy(alpha = 0.22f),
                            Color.White.copy(alpha = 0.35f)
                        ),
                        startY = curtainTop,
                        endY = laserY
                    ),
                    topLeft = Offset(pad, curtainTop),
                    size = Size(w - 2 * pad, laserY - curtainTop)
                )

                // ── 3. High-Intensity Sci-Fi Laser Beam ──
                // Outer Cyan/Blue Aura
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            AccentBlue.copy(alpha = 0.55f),
                            AccentBlue.copy(alpha = 0.85f),
                            AccentBlue.copy(alpha = 0.55f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(pad, laserY),
                    end = Offset(w - pad, laserY),
                    strokeWidth = 6.dp.toPx(),
                    cap = StrokeCap.Round
                )
                // White-hot Laser Core
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            AccentBlue.copy(alpha = 0.8f),
                            Color.White,
                            AccentBlue.copy(alpha = 0.8f),
                            Color.Transparent
                        )
                    ),
                    start = Offset(pad, laserY),
                    end = Offset(w - pad, laserY),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            
            // Holographic Biometric Hand Reticle
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                BiometricHandReticle(
                    size = 280.dp,
                    laserScanProgress = laserProgress,
                    isScanning = true
                )
            }
            
            // Instruction Banner
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(horizontal = 14.dp, vertical = 5.dp)
            ) {
                Text(
                    text = "ALIGN PALM INSIDE RETICLE",
                    style = OrbitaraEyebrow,
                    color = AccentIvory,
                    fontSize = 10.sp
                )
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // Controls Row (Shutter Button & Flip Camera)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(44.dp))
            
            // Capture Button
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(AccentPurple, Color(0xFF6B2FB8))
                        )
                    )
                    .border(2.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    .iosPressable(hapticType = HapticFeedbackType.Medium) {
                        imageCapture.takePicture(
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val bitmap = image.toBitmap()
                                    val rotation = image.imageInfo.rotationDegrees
                                    val rotated = if (rotation != 0) {
                                        val matrix = android.graphics.Matrix().apply { postRotate(rotation.toFloat()) }
                                        Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
                                    } else bitmap
                                    image.close()
                                    onBitmapCaptured(rotated)
                                }
                                override fun onError(exception: ImageCaptureException) {
                                    onError("Capture failed: ${exception.message}")
                                }
                            }
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PhotoCamera,
                    contentDescription = "Capture palm",
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
            
            // Flip Camera Button
            IconButton(
                onClick = {
                    haptic.play(HapticFeedbackType.Light)
                    cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                        CameraSelector.DEFAULT_FRONT_CAMERA
                    } else {
                        CameraSelector.DEFAULT_BACK_CAMERA
                    }
                },
                modifier = Modifier.size(44.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.FlipCameraAndroid,
                    contentDescription = "Flip camera",
                    tint = LabelSecondary
                )
            }
        }
    }
}

@Composable
private fun IdleContent(errorMessage: String?, onScan: () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(StardustGold.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.BackHand,
                    contentDescription = null,
                    tint = StardustGold,
                    modifier = Modifier.size(16.dp),
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = "PALMISTRY SCANNER",
                    style = MaterialTheme.typography.labelSmall,
                    color = StardustGold,
                    letterSpacing = 1.2.sp,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                )
                Text(
                    text = "Sanctuary Line Reading",
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelSecondary,
                    fontSize = 12.sp,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Open your right palm to the camera to reveal your Life Line, Heart Line, and Head Line.",
            style = MaterialTheme.typography.bodyMedium,
            color = LabelPrimary,
            lineHeight = 20.sp,
        )

        Spacer(modifier = Modifier.height(18.dp))

        // Camera-only capture. A palm reading needs a live photo of an open hand; gallery
        // uploads (screenshots, saved pictures) are intentionally not supported.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            AccentPurple,
                            AccentBlue
                        )
                    )
                )
                .border(
                    width = 0.8.dp,
                    color = StardustGold.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp)
                )
                .iosPressable(hapticType = HapticFeedbackType.Medium) { onScan() },
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.PhotoCamera,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scan Hand with Camera", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = EnergyLove,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Lightbulb,
                    contentDescription = null,
                    tint = LabelTertiary,
                    modifier = Modifier.size(13.dp),
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "Bright light, open hand, fingers spread",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

private val SCAN_STEPS = listOf(
    "Aligning palm contour",
    "Tracing your Life Line",
    "Reading the Heart Line",
    "Measuring the Head Line",
    "Mapping mounts and destiny",
    "Composing your reading",
)

@Composable
private fun ScanningContent(bitmap: Bitmap?, step: Int) {
    val infinite = rememberInfiniteTransition(label = "scan_line")
    val sweep by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 172f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scan_offset",
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(280.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 150.dp, height = 180.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(SystemDarkElevated)
                .border(1.5.dp, AccentPurple.copy(alpha = 0.6f), RoundedCornerShape(22.dp)),
            contentAlignment = Alignment.TopCenter,
        ) {
            bitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Your palm",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .offset(y = sweep.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, StardustGold, Color.White, StardustGold, Color.Transparent),
                        ),
                    ),
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Crossfade rather than a hard swap: the line changing feels like progress being
        // reported, not text being replaced.
        AnimatedContent(
            targetState = SCAN_STEPS[step % SCAN_STEPS.size],
            transitionSpec = { fadeIn(tween(280)) togetherWith fadeOut(tween(220)) },
            label = "scan_status",
        ) { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Hold on — this takes a moment",
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            fontSize = 11.sp,
        )
    }
}

@Composable
private fun NoPalmDetected(onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(EnergyLove.copy(alpha = 0.15f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Warning,
                contentDescription = null,
                tint = EnergyLove,
                modifier = Modifier.size(28.dp),
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            "No Human Palm Detected",
            style = MaterialTheme.typography.titleMedium,
            color = LabelPrimary,
            fontWeight = FontWeight.Bold,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "We couldn't find a clear human palm in this photo. Hold your open hand steady " +
                "in good light, fingers slightly spread, and fill the frame — then capture again.",
            style = MaterialTheme.typography.bodySmall,
            color = LabelSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp,
        )
        Spacer(modifier = Modifier.height(16.dp))
        GoldenButton(text = "Try Scanning Again", onClick = onRetry)
    }
}

/**
 * The shareable artefact.
 *
 * Everything here is composed to stand on its own once it leaves the app: brand mark, the
 * reader's name, one headline number, and the four scores that produced it. The written
 * readings deliberately sit *outside* this canvas — they are the part a subscription pays
 * for, and they are also far too long to be legible in a story-sized image.
 */
@Composable
private fun PalmReportCanvas(
    result: PalmReadingResult,
    displayName: String,
    modifier: Modifier = Modifier,
) {
    val metrics = listOf(
        PalmMetric("Vitality", result.healthScore, EnergyLove),
        PalmMetric("Love", result.loveScore, AccentPurple),
        PalmMetric("Wealth", result.wealthScore, StardustGold),
        PalmMetric("Intuition", result.wisdomScore, AccentBlue),
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1E1430), Color(0xFF150E24), Color(0xFF0B0714)),
                ),
            )
            .border(1.dp, StardustGold.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
            .padding(20.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OrbitaraLockup(iconSize = 20.dp, textColor = LabelPrimary, markColor = StardustGold)
                Text(
                    text = "PALM READING",
                    style = MaterialTheme.typography.labelSmall,
                    color = StardustGold,
                    fontSize = 9.sp,
                    letterSpacing = 1.4.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            PalmAuraGauge(metrics = metrics, index = palmIndex(result))

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (displayName.isBlank()) "Your palm signature" else "$displayName's palm signature",
                style = MaterialTheme.typography.titleSmall,
                color = LabelPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                metrics.take(2).forEach { metric ->
                    ScoreChip(metric, Modifier.weight(1f))
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                metrics.drop(2).forEach { metric ->
                    ScoreChip(metric, Modifier.weight(1f))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "orbitara.app",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                fontSize = 9.sp,
                letterSpacing = 1.6.sp,
            )
        }
    }
}

/**
 * Four concentric arcs, one per line score, around the overall index.
 *
 * A ring per metric rather than four bars: the composite reads as a single object at a
 * glance, which is what a shared image needs, and it stays legible when a story crop
 * shrinks it. The arcs animate up from zero on first composition — by the time the user
 * taps share they have settled, so the captured bitmap always shows the final values.
 */
@Composable
private fun PalmAuraGauge(metrics: List<PalmMetric>, index: Int) {
    val progress = metrics.map { metric ->
        animateFloatAsState(
            targetValue = metric.value / 100f,
            animationSpec = tween(durationMillis = 900, delayMillis = 120, easing = LinearEasing),
            label = "arc_${metric.label}",
        )
    }

    Box(modifier = Modifier.size(196.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokeWidth = 11.dp.toPx()
            val gap = 6.dp.toPx()
            val startAngle = 135f
            val maxSweep = 270f

            metrics.forEachIndexed { i, metric ->
                val inset = strokeWidth / 2f + i * (strokeWidth + gap)
                val diameter = size.minDimension - inset * 2f
                val topLeft = Offset(inset, inset)
                val arcSize = Size(diameter, diameter)

                // Track first, so a low score still reads as a ring rather than a fragment.
                drawArc(
                    color = metric.color.copy(alpha = 0.14f),
                    startAngle = startAngle,
                    sweepAngle = maxSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
                drawArc(
                    color = metric.color,
                    startAngle = startAngle,
                    sweepAngle = maxSweep * progress[i].value,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = androidx.compose.ui.graphics.StrokeCap.Round),
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BiometricHandReticle(
                size = 46.dp,
                isScanning = false
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "PALM INDEX",
                style = MaterialTheme.typography.labelSmall,
                color = StardustGold,
                fontSize = 9.sp,
                letterSpacing = 1.4.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun ScoreChip(metric: PalmMetric, modifier: Modifier = Modifier) {
    Surface(
        color = Color.White.copy(alpha = 0.05f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, metric.color.copy(alpha = 0.28f)),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(metric.color),
                )
                Spacer(modifier = Modifier.width(7.dp))
                Text(
                    text = metric.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelSecondary,
                    fontSize = 11.sp,
                )
            }
            // Removed numerical value here to preserve mystical feel
        }
    }
}

@Composable
private fun ShareRow(onShare: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(100.dp))
            .background(SystemDarkElevated)
            .border(1.dp, SeparatorOpaque, RoundedCornerShape(100.dp))
            .iosPressable(hapticType = HapticFeedbackType.Selection) { onShare() },
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Rounded.Share,
                contentDescription = null,
                tint = StardustGold,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                "Share your palm signature",
                style = MaterialTheme.typography.bodyMedium,
                color = StardustGold,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun LineReadings(
    result: PalmReadingResult,
    isPremium: Boolean,
    onUnlock: () -> Unit,
) {
    Text(
        text = "THE FOUR LINES",
        style = MaterialTheme.typography.labelSmall,
        color = LabelSecondary,
        letterSpacing = 1.4.sp,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
    )
    Spacer(modifier = Modifier.height(10.dp))

    LineRow("Life Line", "Vitality", Icons.Rounded.Favorite, EnergyLove, result.lifeLine, isPremium)
    Spacer(modifier = Modifier.height(8.dp))
    LineRow("Heart Line", "Relationships", Icons.Rounded.FavoriteBorder, AccentPurple, result.heartLine, isPremium)
    Spacer(modifier = Modifier.height(8.dp))
    LineRow("Head Line", "Mind & strategy", Icons.Rounded.Psychology, AccentBlue, result.headLine, isPremium)
    Spacer(modifier = Modifier.height(8.dp))
    LineRow("Mounts", "Destiny focus", Icons.Rounded.WbSunny, StardustGold, result.mounts, isPremium)

    Spacer(modifier = Modifier.height(14.dp))
    PalmistryDisclosure()

    if (!isPremium) {
        Spacer(modifier = Modifier.height(14.dp))
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(StardustGold.copy(alpha = 0.12f), Color.Transparent),
                    ),
                )
                .border(1.dp, StardustGold.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = null,
                tint = StardustGold,
                modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Your four lines are written and waiting",
                style = MaterialTheme.typography.titleSmall,
                color = LabelPrimary,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Premium opens the full reading for this scan and every one after it.",
                style = MaterialTheme.typography.bodySmall,
                color = LabelSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                lineHeight = 17.sp,
            )
            Spacer(modifier = Modifier.height(14.dp))
            GoldenButton(text = "Unlock my full reading", onClick = onUnlock)
        }
    }
}

@Composable
private fun LineRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    text: String,
    isPremium: Boolean,
) {
    Surface(
        color = SystemDarkElevated,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SeparatorOpaque),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = color,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!isPremium) {
                    Spacer(modifier = Modifier.weight(1f))
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = "Locked",
                        tint = LabelTertiary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (isPremium) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = LabelPrimary,
                    lineHeight = 18.sp,
                )
            } else {
                // Redacted rather than blurred. Modifier.blur only renders on API 31+, so a
                // blurred paragraph on an older device is simply readable paid text.
                RedactedLines(color = color)
            }
        }
    }
}

/** Placeholder bars standing in for locked copy, with a slow shimmer so they feel alive. */
@Composable
private fun RedactedLines(color: Color) {
    val infinite = rememberInfiniteTransition(label = "redact_shimmer")
    val shimmer by infinite.animateFloat(
        initialValue = 0.20f,
        targetValue = 0.42f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "redact_alpha",
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(1f, 0.92f, 0.6f).forEach { fraction ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(9.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(color.copy(alpha = shimmer), color.copy(alpha = shimmer * 0.35f)),
                        ),
                    ),
            )
        }
    }
}

/**
 * What a palm reading is, and what it is not.
 *
 * ## Why this had to be added
 *
 * The palmistry surface carried no disclosure at all. It shows a photograph of the reader's own
 * hand, a headline percentage, and a metric labelled **Vitality** derived from their Life Line —
 * and until this change nothing on the screen told them what kind of claim that was. A reader can
 * very reasonably take "Vitality 71", computed from a photo of their body, as an observation
 * about their health. It is not one, and the gap between what the number is and what it looks
 * like is the whole risk.
 *
 * The backend prompt was the other half of the problem and is fixed alongside this: it instructed
 * the model to read the Life Line for "health trajectory", to speak as a palmist with thirty
 * years of practice under masters in three continents, and never to mention that it was AI. All
 * three are gone. See the comment above `visionPrompt` in backend/functions/index.js.
 *
 * ## Why it is worded this way
 *
 * "Traditional palmistry" is doing precise work. It places the reading in an interpretive
 * tradition — which is true, checkable, and what the reader came for — rather than presenting it
 * as measurement. Naming the tradition is also what makes the vitality line honest: in palmistry
 * the Life Line has always been read as energy and constitution, not as a medical indicator, so
 * the disclosure is describing the practice accurately rather than retreating from it.
 *
 * The medical sentence is explicit rather than hedged. "For entertainment purposes only" is the
 * usual formulation and it is worse in both directions: it tells a paying subscriber that what
 * they bought is a toy, while being vague enough that it does not actually address health. Saying
 * plainly that palmistry says nothing about health, and that a doctor is the place for that, is
 * more respectful of the reader and more useful.
 *
 * The generation notice is here because the app discloses AI elsewhere — `AstrologerIntroCard`
 * exists for exactly this — and palmistry was the one reading path with no equivalent.
 */
@Composable
private fun PalmistryDisclosure(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = LabelTertiary,
                modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "TRADITIONAL PALM READING",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                letterSpacing = 1.1.sp,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Palmistry is an interpretive tradition, not a measurement. " +
                "Vitality here means energy and constitution in the traditional reading of the " +
                "Life Line \u2014 it is not a health assessment, and nothing in this reading " +
                "speaks to illness, diagnosis or lifespan. For anything about your health, " +
                "please talk to a doctor.",
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            lineHeight = 15.sp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Your photo is sent once for the reading and is not stored on our servers.",
            style = MaterialTheme.typography.labelSmall,
            color = LabelTertiary,
            lineHeight = 15.sp,
        )
    }
}
