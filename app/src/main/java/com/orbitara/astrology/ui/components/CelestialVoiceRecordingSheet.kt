package com.orbitara.astrology.ui.components

import android.app.Activity
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.data.AskQuestionBank
import com.orbitara.astrology.data.CosmicSpeechRecognizer
import com.orbitara.astrology.data.CosmicSpeechRecognizer.VoiceError
import com.orbitara.astrology.theme.OrbitaraRitual
import com.orbitara.astrology.theme.OrbitaraTheme
import com.orbitara.astrology.theme.pressable
import com.orbitara.astrology.ui.home.today.TodayBody
import com.orbitara.astrology.ui.home.today.TodayCaption
import com.orbitara.astrology.ui.home.today.TodayEyebrow
import com.orbitara.astrology.ui.home.today.TodayPrimaryPill
import com.orbitara.astrology.ui.home.today.TodaySecondaryPill
import com.orbitara.astrology.ui.home.today.rememberTodayColors
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private sealed interface VoiceStage {
    data object Starting : VoiceStage
    data object Listening : VoiceStage
    data class Heard(val text: String) : VoiceStage
    data class Failed(val error: VoiceError) : VoiceStage
    /** Handed off (edit); nothing more happens here. */
    data object Closed : VoiceStage
}

/** How long the heard question waits, visibly, before it sends itself. */
private const val AUTO_SEND_MS = 1800

/**
 * Ask with your voice, as the big assistants do it: the microphone opens straight away, the
 * words appear as they are spoken, the orb follows your voice, and when you stop it shows what it
 * heard and sends it after a short visible countdown, unless you tap Edit.
 *
 * When the phone has no speech service the app can bind to, the system voice dialog (Google)
 * is offered instead of a dead button.
 */
@Composable
fun CelestialVoiceRecordingSheet(
    onTranscriptionComplete: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** Put the words in the composer without sending them. */
    onEdit: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val c = rememberTodayColors()
    val haptic = rememberHapticFeedback()
    val reduceMotion = LocalMotionPreferences.current.reduceMotion

    var stage by remember { mutableStateOf<VoiceStage>(VoiceStage.Starting) }
    var partial by remember { mutableStateOf("") }
    var rms by remember { mutableFloatStateOf(0f) }
    var silentRestarts by remember { mutableIntStateOf(0) }
    val example = remember { AskQuestionBank.topics.filterNot { it.isPro }.random().let { AskQuestionBank.shuffled(it, null, 1).firstOrNull() } }

    val systemVoice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim().orEmpty()
        stage = if (result.resultCode == Activity.RESULT_OK && heard.isNotBlank()) VoiceStage.Heard(heard) else VoiceStage.Failed(VoiceError.NO_SPEECH)
    }

    lateinit var engine: CosmicSpeechRecognizer
    engine = remember {
        CosmicSpeechRecognizer(
            context = context,
            onReady = { if (stage == VoiceStage.Starting) stage = VoiceStage.Listening },
            onRmsChanged = { rms = it },
            onPartialResult = { text ->
                partial = text
                if (stage !is VoiceStage.Listening) stage = VoiceStage.Listening
            },
            onFinalResult = { text -> stage = VoiceStage.Heard(text) },
            onError = { error ->
                // Nothing said yet: keep the microphone open once more, as Google does.
                if (error == VoiceError.NO_SPEECH && partial.isBlank() && silentRestarts < 1) {
                    silentRestarts++
                    stage = VoiceStage.Starting
                    engine.startListening()
                } else {
                    stage = VoiceStage.Failed(error)
                }
            },
        )
    }

    fun begin() {
        partial = ""
        silentRestarts = 0
        if (engine.isAvailable()) {
            stage = VoiceStage.Starting
            engine.startListening()
        } else {
            val launched = runCatching { systemVoice.launch(CosmicSpeechRecognizer.systemDialogIntent("Ask Orbitara")) }.isSuccess
            if (!launched) stage = VoiceStage.Failed(VoiceError.UNAVAILABLE)
        }
    }

    fun close() {
        engine.cancel()
        onDismiss()
    }

    LaunchedEffect(Unit) { begin() }
    DisposableEffect(Unit) { onDispose { engine.cancel() } }
    BackHandler { close() }

    LaunchedEffect(stage) {
        when (stage) {
            VoiceStage.Listening -> haptic.play(HapticFeedbackType.Light)
            is VoiceStage.Heard -> haptic.play(HapticFeedbackType.Success)
            is VoiceStage.Failed -> haptic.play(HapticFeedbackType.Error)
            else -> Unit
        }
    }

    // The countdown before a heard question sends itself; Edit stops it by changing the stage.
    val countdown = remember { Animatable(0f) }
    LaunchedEffect(stage) {
        val heard = stage as? VoiceStage.Heard ?: return@LaunchedEffect
        countdown.snapTo(0f)
        countdown.animateTo(1f, tween(AUTO_SEND_MS, easing = LinearEasing))
        onTranscriptionComplete(heard.text)
    }

    val level by animateFloatAsState(
        targetValue = if (stage == VoiceStage.Listening) rms else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "voice_level",
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (c.isDark) 0.62f else 0.38f))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { close() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .background(OrbitaraTheme.colors.canvas)
                .border(0.8.dp, c.hairline, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {}
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(width = 36.dp, height = 4.dp).clip(CircleShape).background(c.hairline))
            Spacer(Modifier.height(18.dp))
            TodayEyebrow(
                when (stage) {
                    VoiceStage.Starting -> "Opening the microphone"
                    VoiceStage.Listening -> "Listening"
                    is VoiceStage.Heard -> "Heard you"
                    is VoiceStage.Failed -> "Voice"
                    VoiceStage.Closed -> "Heard you"
                },
            )
            Spacer(Modifier.height(10.dp))

            VoiceOrb(
                level = level,
                active = stage == VoiceStage.Listening,
                heard = stage is VoiceStage.Heard,
                progress = if (stage is VoiceStage.Heard) countdown.value else 0f,
                reduceMotion = reduceMotion,
                modifier = Modifier.size(176.dp),
            )

            Spacer(Modifier.height(8.dp))
            // The words: live while speaking, settled once heard.
            AnimatedContent(
                targetState = stage,
                transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) },
                contentKey = { it::class },
                label = "voice_words",
            ) { s ->
                Box(Modifier.fillMaxWidth().heightIn(min = 96.dp), contentAlignment = Alignment.Center) {
                    when (s) {
                        is VoiceStage.Heard -> Text(
                            "“${s.text}”",
                            style = OrbitaraRitual.copy(fontSize = 26.sp, lineHeight = 32.sp),
                            color = c.ink, textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        VoiceStage.Closed -> Unit
                        is VoiceStage.Failed -> Text(
                            s.error.message,
                            style = TodayBody.copy(fontSize = 17.sp, lineHeight = 25.sp),
                            color = c.inkSecondary, textAlign = TextAlign.Center,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        )
                        else -> if (partial.isNotBlank()) {
                            Text(
                                partial,
                                style = OrbitaraRitual.copy(fontSize = 26.sp, lineHeight = 32.sp),
                                color = c.ink, textAlign = TextAlign.Center,
                            )
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Ask anything, out loud.", style = OrbitaraRitual.copy(fontSize = 26.sp, lineHeight = 32.sp), color = c.ink, textAlign = TextAlign.Center)
                                example?.let {
                                    Spacer(Modifier.height(6.dp))
                                    Text("Like “$it”", style = TodayCaption.copy(fontSize = 13.sp), color = c.inkMuted, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            when (val s = stage) {
                VoiceStage.Starting, VoiceStage.Listening -> Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    RoundAction(OrbitaraIcons.Close, "Cancel", filled = false) { close() }
                    // Done: ask the engine for the final words. They arrive as Heard.
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.size(72.dp).clip(CircleShape).background(c.primaryFill)
                                .semantics { role = Role.Button; contentDescription = "Done speaking" }
                                .pressable(haptic = HapticFeedbackType.Medium, scaleTo = 0.94f) { engine.finish() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)).background(c.primaryInk))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Tap when you’re done", style = TodayCaption.copy(fontSize = 11.sp), color = c.inkMuted)
                    }
                    Spacer(Modifier.size(52.dp))
                }
                is VoiceStage.Heard -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TodaySecondaryPill(
                        text = "Edit",
                        onClick = {
                            val text = s.text
                            stage = VoiceStage.Closed // stops the countdown
                            onEdit?.invoke(text) ?: onTranscriptionComplete(text)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    TodayPrimaryPill(text = "Send now", onClick = { onTranscriptionComplete(s.text) }, modifier = Modifier.weight(1f))
                }
                VoiceStage.Closed -> Unit
                is VoiceStage.Failed -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TodaySecondaryPill(text = "Type instead", onClick = { close() }, modifier = Modifier.weight(1f))
                    if (s.error.retryable || s.error == VoiceError.UNAVAILABLE) {
                        TodayPrimaryPill(
                            text = if (s.error == VoiceError.UNAVAILABLE) "Use Google voice" else "Try again",
                            onClick = {
                                if (s.error == VoiceError.UNAVAILABLE) {
                                    runCatching { systemVoice.launch(CosmicSpeechRecognizer.systemDialogIntent("Ask Orbitara")) }
                                        .onFailure { stage = VoiceStage.Failed(VoiceError.UNAVAILABLE) }
                                } else begin()
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Composable
private fun RoundAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, filled: Boolean, onClick: () -> Unit) {
    val c = rememberTodayColors()
    Box(
        Modifier.size(52.dp).clip(CircleShape)
            .background(if (filled) c.primaryFill else c.ink.copy(alpha = 0.06f))
            .semantics { role = Role.Button; contentDescription = label }
            .pressable(haptic = HapticFeedbackType.Light, scaleTo = 0.92f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = if (filled) c.primaryInk else c.inkSecondary, modifier = Modifier.size(20.dp))
    }
}

/**
 * Twelve points on a slow orbit (one per sign) around a gold disc. While listening, three rings
 * breathe out with the voice; once heard, a ring fills as the send countdown runs.
 */
@Composable
private fun VoiceOrb(level: Float, active: Boolean, heard: Boolean, progress: Float, reduceMotion: Boolean, modifier: Modifier) {
    val c = rememberTodayColors()
    val gold = c.gold
    val spin = if (reduceMotion) null else rememberInfiniteTransition(label = "orb").animateFloat(
        0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart), label = "orb_spin",
    )
    val breathe = if (reduceMotion || !active) null else rememberInfiniteTransition(label = "orb_idle").animateFloat(
        0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "orb_idle_phase",
    )
    Canvas(modifier) {
        val centre = Offset(size.width / 2f, size.height / 2f)
        val base = size.minDimension * 0.22f
        // The orbit and its twelve points.
        val orbit = size.minDimension * 0.44f
        drawCircle(gold.copy(alpha = 0.18f), orbit, centre, style = Stroke(0.8.dp.toPx()))
        val turn = (spin?.value ?: 0f) * (PI / 180.0)
        for (i in 0 until 12) {
            val a = turn + i * PI / 6.0
            val p = Offset(centre.x + (cos(a) * orbit).toFloat(), centre.y + (sin(a) * orbit).toFloat())
            drawCircle(gold.copy(alpha = if (i % 3 == 0) 0.7f else 0.35f), if (i % 3 == 0) 2.4.dp.toPx() else 1.5.dp.toPx(), p)
        }
        if (active) {
            // Voice rings: each one lags a little further behind the level.
            for (r in 0 until 3) {
                val idle = breathe?.value?.let { ((it + r / 3f) % 1f) } ?: 0f
                val grow = base * (1.15f + 0.55f * level * (1f - r * 0.22f) + 0.25f * idle)
                drawCircle(gold.copy(alpha = (0.30f - r * 0.08f) * (1f - idle * 0.6f)), grow, centre, style = Stroke(1.2.dp.toPx()))
            }
        }
        if (heard) {
            drawArc(
                gold, -90f, 360f * progress, false,
                topLeft = Offset(centre.x - base * 1.35f, centre.y - base * 1.35f),
                size = androidx.compose.ui.geometry.Size(base * 2.7f, base * 2.7f),
                style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round),
            )
        }
        val disc = base * (1f + 0.16f * level)
        drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = 0.35f), Color.Transparent), centre, disc * 1.9f), disc * 1.9f, centre)
        drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = 0.95f), gold.copy(alpha = 0.65f)), centre, disc), disc, centre)
        drawCircle(Color.White.copy(alpha = 0.22f), disc * 0.42f, Offset(centre.x - disc * 0.28f, centre.y - disc * 0.3f))
    }
}
