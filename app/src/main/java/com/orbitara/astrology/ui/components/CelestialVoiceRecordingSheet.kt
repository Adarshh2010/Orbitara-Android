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

/**
 * Ask with your voice, as the big assistants do it: the microphone opens straight away, the
 * words appear as they are spoken, the line follows your voice, and when you stop it shows what it
 * heard and waits. Nothing is ever sent on its own: the reader chooses Send, Retry or Edit, because
 * a question sent in someone's name has to be the one they meant.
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

    /** Sends once: the stage leaves Heard first, so a double tap cannot send twice. */
    fun send(text: String) {
        if (stage !is VoiceStage.Heard) return
        stage = VoiceStage.Closed
        haptic.play(HapticFeedbackType.Medium)
        onTranscriptionComplete(text)
    }

    val level by animateFloatAsState(
        targetValue = if (stage == VoiceStage.Listening) rms else 0f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "voice_level",
    )

    // Its own window: the floating tab bar used to sit on top of the sheet and hide its buttons.
    androidx.compose.ui.window.Dialog(
        onDismissRequest = { close() },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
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
                                // One question the reader could say, as iOS shows it: no label, in italic.
                                example?.let {
                                    Spacer(Modifier.height(10.dp))
                                    Text("“$it”", style = OrbitaraRitual.copy(fontSize = 19.sp, lineHeight = 25.sp), color = c.inkMuted, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            VoiceLine(
                level = level,
                active = stage == VoiceStage.Listening,
                progress = null,
                reduceMotion = reduceMotion,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            )
            Spacer(Modifier.height(18.dp))
            when (val s = stage) {
                VoiceStage.Starting, VoiceStage.Listening -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TodaySecondaryPill(text = "Cancel", onClick = { close() }, modifier = Modifier.weight(1f))
                    // Done asks the engine for the final words; they arrive as Heard.
                    TodayPrimaryPill(text = "Done", onClick = { engine.finish() }, modifier = Modifier.weight(1f))
                }
                is VoiceStage.Heard -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TodaySecondaryPill(
                            text = "Retry",
                            onClick = { haptic.play(HapticFeedbackType.Light); begin() },
                            modifier = Modifier.weight(1f).semantics { contentDescription = "Retry. Speak the question again" },
                        )
                        TodayPrimaryPill(
                            text = "Send",
                            onClick = { send(s.text) },
                            modifier = Modifier.weight(1f).semantics { contentDescription = "Send this question" },
                        )
                    }
                    if (onEdit != null) {
                        Text(
                            "Edit before sending",
                            style = TodayCaption.copy(fontSize = 14.sp),
                            color = c.inkSecondary,
                            modifier = Modifier
                                .padding(top = 6.dp)
                                .heightIn(min = 44.dp)
                                .clickable {
                                    val text = s.text
                                    stage = VoiceStage.Closed
                                    haptic.play(HapticFeedbackType.Light)
                                    onEdit(text)
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                        )
                    }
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
}

/**
 * A slim line of gold bars. While listening it rises and falls with the voice, rippling from the
 * middle; idle and once heard it rests as a calm row of dots.
 */
@Composable
private fun VoiceLine(level: Float, active: Boolean, progress: Float?, reduceMotion: Boolean, modifier: Modifier) {
    val c = rememberTodayColors()
    val phase = if (reduceMotion || !active) null else rememberInfiniteTransition(label = "voice_line").animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "voice_line_phase",
    )
    Canvas(modifier) {
        val bars = 31
        val gap = size.width / bars
        val barW = (gap * 0.42f).coerceAtMost(4.dp.toPx())
        val mid = size.height / 2f
        val minH = barW
        for (i in 0 until bars) {
            val x = gap * (i + 0.5f)
            val fromCentre = kotlin.math.abs(i - bars / 2) / (bars / 2f)
            val envelope = 1f - fromCentre * 0.75f
            val wave = phase?.value?.let { 0.55f + 0.45f * sin(it + i * 0.55f) } ?: 0f
            val h = if (progress != null) minH else (minH + (size.height - minH) * envelope * (level * 0.85f + 0.15f) * wave).coerceAtLeast(minH)
            val lit = progress == null || i < (progress * bars)
            drawLine(
                color = if (lit) c.gold else c.gold.copy(alpha = 0.25f),
                start = androidx.compose.ui.geometry.Offset(x, mid - h / 2f),
                end = androidx.compose.ui.geometry.Offset(x, mid + h / 2f),
                strokeWidth = barW, cap = StrokeCap.Round,
            )
        }
    }
}
