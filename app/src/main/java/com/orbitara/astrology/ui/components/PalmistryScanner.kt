package com.orbitara.astrology.ui.components

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Matrix
import android.provider.Settings
import androidx.activity.result.PickVisualMediaRequest
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.app.ActivityCompat
import java.util.concurrent.Executors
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
import androidx.compose.material3.IconButton
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.orbitara.astrology.theme.OrbitaraTechnical
import com.orbitara.astrology.theme.OrbitaraEyebrow
import com.orbitara.astrology.theme.AccentIvory
import com.orbitara.astrology.theme.SystemBlack
import com.orbitara.astrology.theme.CosmicRadius
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayHairline
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.utils.LocalMotionPreferences
import androidx.compose.material3.CircularProgressIndicator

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
    var readingResult by rememberSaveable(stateSaver = PalmReadingResultSaver) {
        mutableStateOf<PalmReadingResult?>(null)
    }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showCameraSheet by rememberSaveable { mutableStateOf(false) }
    var showCameraRationale by rememberSaveable { mutableStateOf(false) }
    var cameraPermanentlyDenied by rememberSaveable { mutableStateOf(false) }

    // Deliberately not saved: a bitmap is far too large for a Bundle, and putting one there
    // is a TransactionTooLargeException waiting to happen. It is re-decoded from captureUri,
    // which is saved, so the photo comes back anyway.
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }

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
        errorMessage = null
        showCameraRationale = false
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
        } catch (e: com.orbitara.astrology.data.SignInRequiredException) {
            errorMessage = "Sign in again to get your palm reading."
            captureUri = null
            capturedBitmap = null
            state = PalmScannerState.IDLE
            haptic.play(HapticFeedbackType.Error)
            return@LaunchedEffect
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
        if (result.isValidPalm) com.orbitara.astrology.data.AnalyticsManager.logFeatureUsed("palmistry")
        haptic.play(if (result.isValidPalm) HapticFeedbackType.Success else HapticFeedbackType.Error)
    }

    // The in-app camera lives in a half-height sheet over this screen. Nothing leaves the
    // app, so the process is never backgrounded behind a camera activity — which is what
    // restarted the app on low-memory phones.

    // Gallery fallback. A picked photo goes through the same saved-Uri path as a capture,
    // so it is decoded at a sane size and the read resumes the same way after process death.
    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            errorMessage = null
            readingResult = null
            captureUri = uri
        }
    }

    fun pickFromGallery() {
        showCameraSheet = false
        showCameraRationale = false
        try {
            pickPhotoLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        } catch (e: Exception) {
            errorMessage = "Your photos couldn't be opened on this device."
        }
    }

    fun openAppSettings() {
        try {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: Exception) {
            errorMessage = "Open Settings, then Apps, Orbitara, Permissions to allow the camera."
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
            } catch (e: com.orbitara.astrology.data.SignInRequiredException) {
                errorMessage = "Sign in again to get your palm reading."
                capturedBitmap = null
                state = PalmScannerState.IDLE
                haptic.play(HapticFeedbackType.Error)
                return@launch
            } catch (e: com.orbitara.astrology.data.PremiumRequiredException) {
                errorMessage = "Palm reading is part of Orbitara Pro."
                capturedBitmap = null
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
            if (result.isValidPalm) com.orbitara.astrology.data.AnalyticsManager.logFeatureUsed("palmistry")
            haptic.play(if (result.isValidPalm) HapticFeedbackType.Success else HapticFeedbackType.Error)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            cameraPermanentlyDenied = false
            showCameraRationale = false
            showCameraSheet = true
        } else {
            // After a refusal, "no rationale" means the system will not ask again, so the
            // only way forward is Settings (or a photo from the gallery).
            val activity = context.findPalmActivity()
            cameraPermanentlyDenied = activity == null ||
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
            showCameraRationale = true
        }
    }

    fun openCameraWithPermissionCheck() {
        errorMessage = null
        if (!context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
            errorMessage = "This device has no camera. You can choose a photo of your palm instead."
            return
        }
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val activity = context.findPalmActivity()
        when {
            granted -> {
                cameraPermanentlyDenied = false
                showCameraRationale = false
                showCameraSheet = true
            }
            // Explain once before asking again after an earlier "no".
            !showCameraRationale && activity != null &&
                ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA) ->
                showCameraRationale = true
            cameraPermanentlyDenied -> openAppSettings()
            else -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (showCameraSheet) {
        PalmCameraSheet(
            onDismiss = { showCameraSheet = false },
            onCaptured = { bitmap ->
                showCameraSheet = false
                errorMessage = null
                readingResult = null
                processBitmap(bitmap)
            },
            onPickPhoto = { pickFromGallery() },
        )
    }

    // No card of its own: ExploreToolPage already supplies the canvas, title and Done button.
    Column(modifier = modifier.fillMaxWidth()) {
        AnimatedContent(
            targetState = state,
            transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(350)) },
            label = "palm_scanner",
        ) { targetState ->
            when (targetState) {
                PalmScannerState.IDLE, PalmScannerState.VIEWFINDER -> IdleContent(
                    errorMessage = errorMessage,
                    showRationale = showCameraRationale,
                    permanentlyDenied = cameraPermanentlyDenied,
                    onScan = {
                        haptic.play(HapticFeedbackType.Medium)
                        openCameraWithPermissionCheck()
                    },
                    onAllowCamera = {
                        haptic.play(HapticFeedbackType.Medium)
                        if (cameraPermanentlyDenied) openAppSettings()
                        else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onPickPhoto = {
                        haptic.play(HapticFeedbackType.Selection)
                        pickFromGallery()
                    },
                )

                PalmScannerState.SCANNING -> ScanningContent(bitmap = capturedBitmap)

                PalmScannerState.RESULT -> {
                    val result = readingResult
                    val c = rememberTodayColors()
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (result == null || !result.isValidPalm) {
                            NoPalmDetected(onRetry = { reset() })
                        } else {
                            PalmPhotoHeader(photo = capturedBitmap, displayName = userProfile.name)

                            Spacer(modifier = Modifier.height(24.dp))

                            // The four written lines are the reading. The backend also returns
                            // four 0-99 "scores", but those are numbers a language model picks
                            // for a photo, not measurements of anything, so they are not shown.
                            PalmReportCanvas(
                                result = result,
                                isPremium = isPremium,
                                modifier = capture.modifier,
                            )

                            Spacer(modifier = Modifier.height(20.dp))
                            PalmistryDisclosure()
                            Spacer(modifier = Modifier.height(24.dp))

                            if (isPremium) {
                                TodayPrimaryPill(
                                    text = "Ask about your palm",
                                    onClick = {
                                        haptic.play(HapticFeedbackType.Medium)
                                        SubscriptionManager.autoCategory.value = "Palmistry"
                                        // The Ask screen has no access to this reading, so it is
                                        // passed along; otherwise the answer would be invented.
                                        SubscriptionManager.autoSubmitQuestion.value =
                                            "Here is my palm reading. " +
                                                "Life line: ${result.lifeLine} " +
                                                "Heart line: ${result.heartLine} " +
                                                "Head line: ${result.headLine} " +
                                                "Mounts: ${result.mounts} " +
                                                "What should I take from it right now?"
                                        onNavigateToAsk()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TodaySecondaryPill(
                                        text = "Share",
                                        onClick = {
                                            haptic.play(HapticFeedbackType.Selection)
                                            coroutineScope.launch {
                                                val bitmap = capture.capture()
                                                val shared = bitmap != null && ImageShareHelper.shareBitmap(
                                                    context = context,
                                                    bitmap = bitmap,
                                                    cardType = "palmistry",
                                                    shareText = "I had my palm read on Orbitara.",
                                                    chooserTitle = "Share your palm reading",
                                                )
                                                if (!shared) {
                                                    errorMessage = "Couldn't prepare the image. Please try again."
                                                }
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                    TodaySecondaryPill(
                                        text = "Scan again",
                                        onClick = {
                                            haptic.play(HapticFeedbackType.Selection)
                                            reset()
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            } else {
                                PalmUnlock(
                                    onUnlock = {
                                        haptic.play(HapticFeedbackType.Medium)
                                        SubscriptionManager.showPaywall(
                                            PaywallContext.FeatureGate("Palmistry Scanner"),
                                        )
                                    },
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                TodaySecondaryPill(
                                    text = "Scan again",
                                    onClick = {
                                        haptic.play(HapticFeedbackType.Selection)
                                        reset()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }

                            errorMessage?.let { message ->
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = message,
                                    style = TodayCaption,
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

/** Longest edge of a captured palm, before it is JPEG-encoded for upload. */
private const val PALM_CAPTURE_MAX_EDGE = 1280

private tailrec fun Context.findPalmActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findPalmActivity()
    else -> null
}

/**
 * The in-app palm camera: a half-height sheet with the live preview on top and the shutter
 * below, the way chat apps do it.
 *
 * Kept deliberately light for low-end phones: Preview + ImageCapture only (no analysis
 * stream), a ~1280x960 4:3 target, latency-first capture straight into memory, and the
 * camera unbound the moment the sheet leaves composition. Nothing leaves the app, so the
 * process is never backgrounded behind a system camera activity.
 *
 * Failures stay inside the sheet as a calm inline state with a way forward (try again or
 * choose a photo) instead of closing it out from under the user.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PalmCameraSheet(
    onDismiss: () -> Unit,
    onCaptured: (Bitmap) -> Unit,
    onPickPhoto: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = rememberHapticFeedback()
    val colors = OrbitaraTheme.colors
    val motion = LocalMotionPreferences.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val previewHeight = (LocalConfiguration.current.screenHeightDp * 0.44f).dp

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var ready by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var hasFrontCamera by remember { mutableStateOf(false) }
    var sheetError by remember { mutableStateOf<String?>(null) }
    var bindAttempt by remember { mutableIntStateOf(0) }

    // Fades the feed in once frames arrive, so the sheet never flashes a black-then-pop.
    val feedAlpha by animateFloatAsState(
        targetValue = if (ready && sheetError == null) 1f else 0f,
        animationSpec = tween(motion.duration(260)),
        label = "palm_feed_alpha",
    )
    val shutterScale by animateFloatAsState(
        targetValue = if (capturing) 0.86f else 1f,
        animationSpec = tween(motion.duration(200)),
        label = "palm_shutter_scale",
    )

    // Closes with the sheet's own slide-down, then reports. Removing the sheet from
    // composition directly made it vanish mid-frame.
    fun closeThen(after: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { after() }
    }

    val resolutionSelector = remember {
        ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(
                ResolutionStrategy(
                    android.util.Size(1280, 960),
                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER,
                ),
            )
            .build()
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setResolutionSelector(resolutionSelector)
            .build()
    }
    val preview = remember { Preview.Builder().setResolutionSelector(resolutionSelector).build() }
    // Decoding happens off the main thread so the sheet never stutters on capture.
    val captureExecutor = remember { Executors.newSingleThreadExecutor() }
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                preview.setSurfaceProvider(null)
                cameraProvider?.unbind(preview, imageCapture)
            } catch (_: Throwable) {
            }
            captureExecutor.shutdown()
        }
    }

    LaunchedEffect(lensFacing, previewView, bindAttempt) {
        val pv = previewView ?: return@LaunchedEffect
        ready = false
        sheetError = null
        try {
            val provider = withContext(Dispatchers.IO) {
                ProcessCameraProvider.getInstance(context).get()
            }
            cameraProvider = provider
            hasFrontCamera = provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)
            val wanted = CameraSelector.Builder().requireLensFacing(lensFacing).build()
            val selector = when {
                provider.hasCamera(wanted) -> wanted
                provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                else -> null
            }
            if (selector == null) {
                sheetError = "No camera is available right now. You can choose a photo instead."
                return@LaunchedEffect
            }
            pv.display?.rotation?.let { imageCapture.targetRotation = it }
            preview.setSurfaceProvider(pv.surfaceProvider)
            provider.unbind(preview, imageCapture)
            provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
            ready = true
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            sheetError = "The camera couldn't start. Close other camera apps, or choose a photo instead."
        }
    }

    fun takePhoto() {
        if (capturing || !ready) return
        capturing = true
        try {
            imageCapture.takePicture(
                captureExecutor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val bitmap: Bitmap? = try {
                            val raw = image.toBitmap()
                            val rotation = image.imageInfo.rotationDegrees
                            val longest = maxOf(raw.width, raw.height)
                            val scale = if (longest > PALM_CAPTURE_MAX_EDGE) {
                                PALM_CAPTURE_MAX_EDGE.toFloat() / longest
                            } else {
                                1f
                            }
                            if (rotation != 0 || scale < 1f) {
                                val matrix = Matrix().apply {
                                    postRotate(rotation.toFloat())
                                    if (scale < 1f) postScale(scale, scale)
                                }
                                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
                                    .also { if (it !== raw) raw.recycle() }
                            } else {
                                raw
                            }
                        } catch (e: Exception) {
                            null
                        } catch (e: OutOfMemoryError) {
                            null
                        } finally {
                            image.close()
                        }
                        mainExecutor.execute {
                            capturing = false
                            if (bitmap != null) {
                                haptic.play(HapticFeedbackType.Success)
                                closeThen { onCaptured(bitmap) }
                            } else {
                                sheetError = "That photo couldn't be processed. Please try again."
                            }
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        mainExecutor.execute {
                            capturing = false
                            sheetError = "The photo couldn't be taken. Please try again."
                        }
                    }
                },
            )
        } catch (e: Exception) {
            capturing = false
            sheetError = "The photo couldn't be taken. Please try again."
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card,
        contentColor = colors.textPrimary,
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.separatorOpaque) },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // The preview is a camera feed, so its surface stays black in both themes and
            // the guide drawn over it stays white.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(previewHeight)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            // TextureView-backed: animates cleanly with the sliding sheet.
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            previewView = this
                        }
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = feedAlpha },
                )

                val error = sheetError
                if (error == null) {
                    PalmOutlineGuide(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = 0.35f + 0.65f * feedAlpha },
                    )
                    Text(
                        text = "Open palm, inside the outline",
                        style = TodayCaption,
                        color = Color.White.copy(alpha = 0.82f),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.38f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    if (!ready || capturing) {
                        CircularProgressIndicator(
                            color = Color.White.copy(alpha = 0.8f),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = error,
                            style = TodayBody,
                            color = Color.White.copy(alpha = 0.88f),
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Try again",
                            style = TodayCaption,
                            color = Color.White,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .border(1.dp, Color.White.copy(alpha = 0.4f), RoundedCornerShape(50))
                                .clickable {
                                    haptic.play(HapticFeedbackType.Selection)
                                    bindAttempt++
                                }
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.width(88.dp), contentAlignment = Alignment.CenterStart) {
                    Text(
                        text = "Photos",
                        style = TodayCaption,
                        color = colors.textPrimary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(colors.cardInset)
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                closeThen { onPickPhoto() }
                            }
                            .padding(horizontal = 16.dp, vertical = 11.dp),
                    )
                }

                // A plain shutter: ring and disc, nothing inside. It dims until the feed is live.
                val shutterEnabled = ready && !capturing && sheetError == null
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .border(3.dp, colors.textPrimary.copy(alpha = 0.85f), CircleShape)
                        .padding(7.dp)
                        .graphicsLayer {
                            scaleX = shutterScale
                            scaleY = shutterScale
                        }
                        .clip(CircleShape)
                        .background(
                            if (shutterEnabled) colors.textPrimary else colors.textPrimary.copy(alpha = 0.3f),
                        )
                        .semantics { contentDescription = "Take photo" }
                        .iosPressable(enabled = shutterEnabled, hapticType = HapticFeedbackType.Medium) {
                            takePhoto()
                        },
                )

                Box(modifier = Modifier.width(88.dp), contentAlignment = Alignment.CenterEnd) {
                    if (hasFrontCamera) {
                        IconButton(
                            onClick = {
                                haptic.play(HapticFeedbackType.Light)
                                lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                    CameraSelector.LENS_FACING_FRONT
                                } else {
                                    CameraSelector.LENS_FACING_BACK
                                }
                            },
                            enabled = !capturing,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(colors.cardInset),
                        ) {
                            Icon(
                                imageVector = OrbitaraIcons.SwitchCamera,
                                contentDescription = "Switch camera",
                                tint = colors.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * A static open-hand outline the user fits their palm into. Built once per size as the
 * union of palm, fingers and thumb, so it reads as one continuous contour rather than
 * overlapping shapes. No animation: it is a guide, not decoration.
 */
@Composable
private fun PalmOutlineGuide(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.drawWithCache {
            val gh = size.height * 0.80f
            val gw = gh * 0.70f
            val left = (size.width - gw) / 2f
            val top = (size.height - gh) / 2f - size.height * 0.03f

            fun capsule(l: Float, t: Float, r: Float, b: Float, radius: Float) =
                android.graphics.Path().apply {
                    addRoundRect(
                        left + l * gw, top + t * gh, left + r * gw, top + b * gh,
                        radius * gw, radius * gw, android.graphics.Path.Direction.CW,
                    )
                }

            val outline = capsule(0.14f, 0.42f, 0.86f, 0.98f, 0.16f)
            val fingerWidth = 0.15f
            listOf(0.235f to 0.12f, 0.41f to 0.04f, 0.585f to 0.09f, 0.76f to 0.22f).forEach { (cx, t) ->
                outline.op(
                    capsule(cx - fingerWidth / 2f, t, cx + fingerWidth / 2f, 0.56f, fingerWidth / 2f),
                    android.graphics.Path.Op.UNION,
                )
            }
            val thumb = capsule(0.03f, 0.50f, 0.19f, 0.88f, 0.08f).apply {
                transform(Matrix().apply { setRotate(-32f, left + 0.19f * gw, top + 0.88f * gh) })
            }
            outline.op(thumb, android.graphics.Path.Op.UNION)

            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE
                strokeWidth = 1.75.dp.toPx()
                strokeJoin = android.graphics.Paint.Join.ROUND
                color = android.graphics.Color.argb(200, 255, 255, 255)
            }
            onDrawBehind {
                drawIntoCanvas { it.nativeCanvas.drawPath(outline, paint) }
            }
        },
    )
}

@Composable
private fun IdleContent(
    errorMessage: String?,
    showRationale: Boolean,
    permanentlyDenied: Boolean,
    onScan: () -> Unit,
    onAllowCamera: () -> Unit,
    onPickPhoto: () -> Unit,
) {
    val c = rememberTodayColors()
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Take a photo of your open palm. Orbitara reads your life, heart and head " +
                "lines and the mounts, and writes up what palmistry traditionally sees in them.",
            style = TodayBody,
            color = c.ink,
        )

        Spacer(modifier = Modifier.height(24.dp))
        TodayEyebrow("For a clear reading")
        Spacer(modifier = Modifier.height(10.dp))
        listOf(
            "Use your dominant hand, palm facing the camera.",
            "Bright, even light. No flash.",
            "Fingers slightly apart, palm filling the frame.",
        ).forEachIndexed { index, tip ->
            if (index > 0) TodayHairline()
            Text(
                text = tip,
                style = TodayCaption,
                color = c.inkSecondary,
                modifier = Modifier.padding(vertical = 10.dp),
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        if (showRationale) {
            // Calm explanation instead of a dead button after "no".
            Text(
                text = if (permanentlyDenied) {
                    "Camera access is turned off for Orbitara. Turn it on in Settings to " +
                        "photograph your palm, or choose a photo you already have."
                } else {
                    "Orbitara uses the camera only to photograph your palm for this reading. " +
                        "Nothing is saved to your gallery."
                },
                style = TodayCaption,
                color = c.inkSecondary,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(14.dp))
            TodayPrimaryPill(
                text = if (permanentlyDenied) "Open Settings" else "Allow camera",
                onClick = onAllowCamera,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            TodayPrimaryPill(
                text = "Open camera",
                onClick = onScan,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        TodaySecondaryPill(
            text = "Choose a photo",
            onClick = onPickPhoto,
            modifier = Modifier.fillMaxWidth(),
        )

        if (errorMessage != null) {
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = errorMessage,
                style = TodayCaption,
                color = EnergyLove,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

/**
 * While the photo is with the reader.
 *
 * One honest status rather than a cycle of steps: the phone is waiting on the server, and
 * lines like "Tracing your Life Line" described work that was not happening on the device.
 */
@Composable
private fun ScanningContent(bitmap: Bitmap?) {
    val c = rememberTodayColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = 150.dp, height = 190.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(com.orbitara.astrology.theme.OrbitaraTheme.colors.card)
                .border(0.8.dp, c.hairline, RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            bitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Your palm",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        CircularProgressIndicator(
            color = c.gold,
            strokeWidth = 1.5.dp,
            modifier = Modifier.size(20.dp),
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Reading your palm",
            style = OrbitaraRitual.copy(fontSize = 22.sp, lineHeight = 28.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "This can take up to a minute. Keep this page open.",
            style = TodayCaption,
            color = c.inkMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NoPalmDetected(onRetry: () -> Unit) {
    val c = rememberTodayColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "No palm found in this photo",
            style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Hold your open hand steady in good light, fingers slightly apart, " +
                "and let it fill the frame. Then take the photo again.",
            style = TodayCaption,
            color = c.inkSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(24.dp))
        TodayPrimaryPill(
            text = "Try again",
            onClick = onRetry,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** The photo that was read, beside who it belongs to. Kept out of the shared image. */
@Composable
private fun PalmPhotoHeader(photo: Bitmap?, displayName: String) {
    val c = rememberTodayColors()
    val dateLabel = remember {
        java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale.getDefault())
            .format(java.util.Date())
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (photo != null) {
            Box(
                modifier = Modifier
                    .size(width = 64.dp, height = 80.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(0.8.dp, c.hairline, RoundedCornerShape(14.dp)),
            ) {
                Image(
                    bitmap = photo.asImageBitmap(),
                    contentDescription = "The photo that was read",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            TodayEyebrow("Read from your photo")
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (displayName.isBlank()) "Your palm" else "${displayName.trim()}'s palm",
                style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp),
                color = c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = dateLabel, style = TodayCaption, color = c.inkMuted)
        }
    }
}

/**
 * The reading itself, and the region that is captured for sharing.
 *
 * It paints its own canvas colour so the exported image is not transparent, and carries the
 * wordmark so it still makes sense once it leaves the app. Locked lines are redacted rather
 * than blurred: Modifier.blur does nothing below API 31, so blurred paid text would simply be
 * readable on older phones.
 */
@Composable
private fun PalmReportCanvas(
    result: PalmReadingResult,
    isPremium: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = rememberTodayColors()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(com.orbitara.astrology.theme.OrbitaraTheme.colors.canvas)
            .padding(vertical = 4.dp),
    ) {
        LineRow("Life line", "Energy and pace", result.lifeLine, isPremium)
        TodayHairline()
        LineRow("Heart line", "Love and feeling", result.heartLine, isPremium)
        TodayHairline()
        LineRow("Head line", "How you think", result.headLine, isPremium)
        TodayHairline()
        LineRow("Mounts", "Where your strengths sit", result.mounts, isPremium)

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OrbitaraLockup(iconSize = 14.dp, textColor = c.inkMuted, markColor = c.gold)
            Spacer(modifier = Modifier.weight(1f))
            Text(text = "Palm reading", style = TodayCaption, color = c.inkMuted)
        }
    }
}

private fun palmTraditionContext(title: String): Pair<String, String> = when (title.lowercase()) {
    "life line" -> Pair(
        "Traditionally read as vitality, physical rhythm, and major life transitions.",
        "Notice your daily energy cycles and what genuinely restores your stamina."
    )
    "heart line" -> Pair(
        "Traditionally read as emotional style, empathy, and how affection is shared.",
        "Notice how you express feelings and whether your boundaries feel comfortable."
    )
    "head line" -> Pair(
        "Traditionally read as mental focus, decision-making style, and intellectual drive.",
        "Notice when your thinking feels clearest and how you navigate complex choices."
    )
    "mounts" -> Pair(
        "Traditionally read as planetary focal points indicating natural predispositions.",
        "Notice which activities feel energizing and natural rather than forced."
    )
    else -> Pair(
        "Traditionally read as symbolic reflections of personal character and temperament.",
        "Notice how this theme manifests in your everyday routines and choices."
    )
}

@Composable
private fun LineRow(
    title: String,
    subtitle: String,
    text: String,
    isPremium: Boolean,
) {
    val c = rememberTodayColors()
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            TodayEyebrow(title)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = subtitle,
                style = TodayCaption,
                color = c.inkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (!isPremium) {
                Spacer(modifier = Modifier.weight(1f))
                Icon(
                    OrbitaraIcons.Lock,
                    contentDescription = "Locked",
                    tint = c.inkMuted,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        if (isPremium) {
            Text(text = text, style = TodayBody.copy(fontSize = 15.sp, lineHeight = 23.sp), color = c.ink)
            val (tradition, notice) = palmTraditionContext(title)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "What people traditionally read here: $tradition",
                style = TodayCaption.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = c.inkSecondary,
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "What to notice in your own life: $notice",
                style = TodayCaption.copy(
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                ),
                color = c.gold.copy(alpha = 0.9f),
            )
        } else {
            RedactedLines()
        }
    }
}

/** Static bars standing in for locked copy. No shimmer: nothing here is loading. */
@Composable
private fun RedactedLines() {
    val c = rememberTodayColors()
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        listOf(1f, 0.92f, 0.6f).forEach { fraction ->
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction)
                    .height(9.dp)
                    .clip(RoundedCornerShape(100.dp))
                    .background(c.inkMuted.copy(alpha = 0.18f)),
            )
        }
    }
}

@Composable
private fun PalmUnlock(onUnlock: () -> Unit) {
    val c = rememberTodayColors()
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Your four lines are written",
            style = OrbitaraRitual.copy(fontSize = 22.sp, lineHeight = 28.sp),
            color = c.ink,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Pro opens the full reading for this photo and every one after it.",
            style = TodayCaption,
            color = c.inkSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(18.dp))
        TodayPrimaryPill(
            text = "Unlock the full reading",
            onClick = onUnlock,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * What a palm reading is, and what it is not.
 *
 * Palmistry is an interpretive tradition, not a measurement, and the text is written by a
 * model looking at the photo. Both are said plainly, along with the one thing the reading must
 * never be mistaken for: a statement about health. The backend prompt was changed alongside
 * this (see the comment above `visionPrompt` in backend/functions/index.js).
 */
@Composable
private fun PalmistryDisclosure(modifier: Modifier = Modifier) {
    val c = rememberTodayColors()
    Column(modifier = modifier.fillMaxWidth()) {
        TodayHairline()
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Palmistry is an interpretive tradition, not a measurement. This reading " +
                "was written by Orbitara from your photo. It says nothing about health, " +
                "illness or lifespan. For anything about your health, talk to a doctor.",
            style = TodayCaption,
            color = c.inkMuted,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Your photo is sent once for the reading and is not stored on our servers.",
            style = TodayCaption,
            color = c.inkMuted,
        )
    }
}
