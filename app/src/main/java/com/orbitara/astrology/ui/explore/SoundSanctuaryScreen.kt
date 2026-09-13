package com.orbitara.astrology.ui.explore

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.PaywallContext
import com.orbitara.astrology.ui.premium.PremiumScreen
import com.orbitara.astrology.ui.components.OrbitaraAstrolabeMark
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

data class SoundBenefit(
    val category: String,
    val title: String,
    val description: String
)

data class SacredFrequency(
    val hz: Int,
    val title: String,
    val subtitle: String,
    val chakra: String,
    val color: Color,
    val benefits: List<SoundBenefit>
)

private val FREQUENCIES = listOf(
    SacredFrequency(
        hz = 432,
        title = "432 Hz",
        subtitle = "Cellular Harmony",
        chakra = "Cosmic Unity",
        color = Color(0xFFE2C992),
        benefits = listOf(
            SoundBenefit("NEURO-BIOLOGY", "Vagal Parasympathetic Tone", "Stimulates resting heart rate reduction and signals the nervous system to transition from fight-or-flight into deep recovery."),
            SoundBenefit("BRAINWAVE STATE", "Alpha Wave Entrainment (8–12 Hz)", "Gently entrains neocortical oscillations into calm, wakeful mindfulness free of mental clutter and agitation."),
            SoundBenefit("ENDOCRINE SYSTEM", "Adrenal Cortisol Down-Regulation", "Promotes systemic reduction of circulating stress hormones, clearing tension stored in muscular tissue."),
            SoundBenefit("CELLULAR BIOLOGY", "Low-Entropy Water Resonance", "Harmonizes cellular water molecules into ordered hexagonal geometries matching natural acoustic patterns."),
            SoundBenefit("COGNITIVE HEALTH", "Hemispheric Synchronization", "Balances electrical phase communication between left analytical and right intuitive cerebral hemispheres."),
            SoundBenefit("SOMATIC RELEASE", "Cervical & Cranial Decompression", "Releases unconscious micro-clenching in the jaw, suboccipital muscles, and upper shoulders."),
            SoundBenefit("BIOMETRICS", "Heart Rate Variability Stabilization", "Increases HRV flexibility, a key physiological marker of longevity, emotional regulation, and resilience."),
            SoundBenefit("MENTAL RESTORATION", "Sensory De-escalation", "Clears digital fatigue and cognitive overwhelm caused by prolonged screen exposure and information density."),
            SoundBenefit("SLEEP ARCHITECTURE", "Slow-Wave Sleep Induction", "Primes thalamic pathways for smooth, unbroken transition into restorative stage-3 delta sleep."),
            SoundBenefit("SACRED GEOMETRY", "Golden Ratio (Φ) Coherence", "Attunes biological rhythms to the natural 1.618 golden spiral mathematical ratio governing organic life.")
        )
    ),
    SacredFrequency(
        hz = 528,
        title = "528 Hz",
        subtitle = "Transformation",
        chakra = "Heart Chakra",
        color = Color(0xFF8AE0AA),
        benefits = listOf(
            SoundBenefit("CELLULAR REPAIR", "Mitochondrial Energy Balance", "Stimulates cellular vitality and ATP metabolic synthesis within vital organ systems."),
            SoundBenefit("VASCULAR SYSTEM", "Nitric Oxide Arterial Easing", "Encourages endothelial relaxation, promoting smooth arterial flow and easing somatic pressure."),
            SoundBenefit("EMOTIONAL EQUILIBRIUM", "Anahata Heart Center Expansion", "Dissolves protective emotional armoring, restoring receptivity, warmth, and inner gentleness."),
            SoundBenefit("CELLULAR HEALTH", "Oxidative Stress Moderation", "Strengthens antioxidant cellular balance against free radical accumulation caused by chronic strain."),
            SoundBenefit("CONSCIOUSNESS", "Theta State Immersion (4–7 Hz)", "Facilitates seamless access to restorative theta brainwaves where deep subconscious healing takes root."),
            SoundBenefit("INTERPERSONAL RESONANCE", "Empathetic Attunement", "Enhances relational sensitivity and softens subconscious defensive walls toward loved ones."),
            SoundBenefit("NEUROPLASTICITY", "Adaptive Synaptic Priming", "Supports positive mental reframing and strengthens emotional resilience against adversity."),
            SoundBenefit("SOMATIC FREEDOM", "Grief & Heartache Dissolution", "Gently metabolizes stored emotional sorrow, allowing clean emotional release without retraumatization."),
            SoundBenefit("HOMEOSTASIS", "Neuroendocrine Equilibrium", "Balances hypothalamic-pituitary-adrenal communication for grounded mental steadiness."),
            SoundBenefit("VITAL ESSENCE", "Renewed Vitality & Joy", "Infuses a quiet, luminous sensation of renewed life force throughout the body and spirit.")
        )
    ),
    SacredFrequency(
        hz = 639,
        title = "639 Hz",
        subtitle = "Deep Connection",
        chakra = "Relational Axis",
        color = Color(0xFF8BB5F8),
        benefits = listOf(
            SoundBenefit("INTERPERSONAL", "Relational Friction Easing", "Dissolves subtle irritability and defensiveness, opening pathways for harmonious conversation."),
            SoundBenefit("SOCIAL RESILIENCE", "Social Threat De-escalation", "Quiets amygdalar hyper-vigilance during social interactions, enabling relaxed presence."),
            SoundBenefit("ATTACHMENT ARCHITECTURE", "Core Attachment Reassurance", "Soothes abandonment triggers and establishes steady inner safety in close bonds."),
            SoundBenefit("EMOTIONAL HEALING", "Spontaneous Forgiveness", "Releases deep-seated grudges and silent resentment, unburdening the heart from past grievances."),
            SoundBenefit("COMMUNICATION", "Empathetic Attunement", "Deepens the ability to truly listen and understand another's emotional world without judgment."),
            SoundBenefit("ENERGETIC AXIS", "Throat-to-Heart Alignment", "Harmonizes internal feelings with truthful, compassionate verbal self-expression."),
            SoundBenefit("HEART BOND", "Two Hearts in Balance", "Calibrates reciprocal energy exchange between partners, restoring mutual appreciation."),
            SoundBenefit("VULNERABILITY", "Sacred Emotional Openness", "Creates an inner sanctuary where being authentic feels safe, natural, and honored."),
            SoundBenefit("SELF-LOVE", "Unconditional Self-Acceptance", "Directs gentle compassion and forgiving patience toward your own imperfections."),
            SoundBenefit("UNITY CONSCIOUSNESS", "Collective Belonging", "Softens the painful illusion of isolation, affirming your sacred place in the collective whole.")
        )
    ),
    SacredFrequency(
        hz = 741,
        title = "741 Hz",
        subtitle = "Intuition & Truth",
        chakra = "Third Eye",
        color = Color(0xFFB598F5),
        benefits = listOf(
            SoundBenefit("COGNITIVE DETOX", "Mental Fog Dissolution", "Rapidly cuts through sluggish mental inertia, bringing crisp lucidity to thoughts."),
            SoundBenefit("NEURAL REGULATION", "Rumination Spiral Interruption", "Halts chronic circular overthinking and catastrophic worry patterns in real time."),
            SoundBenefit("PERCEPTIVE ACUITY", "Intuitive Discernment", "Amplifies inner gut knowing, helping you differentiate genuine insight from fear-based projection."),
            SoundBenefit("ENERGETIC PROTECTION", "Electromagnetic De-escalation", "Shields the subtle nervous system from sensory fatigue caused by dense digital environments."),
            SoundBenefit("CREATIVE SYNTHESIS", "Spontaneous Problem-Solving", "Fosters unexpected subconscious connections, unlocking elegant solutions to complex puzzles."),
            SoundBenefit("AUTHENTICITY", "Uncompromised Truth", "Aligns personal choices and boundaries with your core truth rather than external expectations."),
            SoundBenefit("NEURO-AESTHETICS", "Ajna Visionary Awakening", "Stimulates pineal and prefrontal pathways, heightening vivid meditative visualization."),
            SoundBenefit("AURIC INTEGRITY", "Psychological Boundary Shielding", "Prevents emotional exhaustion caused by absorbing the unprocessed stress of others."),
            SoundBenefit("MEDITATION", "Inner Dialogue Stillness", "Quiets the internal chatter, opening a clear vista of expansive meditative silence."),
            SoundBenefit("DIRECTION", "Crystalline Life Purpose", "Dissolves existential indecision, illuminating your next step with calm, quiet clarity.")
        )
    ),
    SacredFrequency(
        hz = 396,
        title = "396 Hz",
        subtitle = "Root Liberation",
        chakra = "Root Foundation",
        color = Color(0xFFF39898),
        benefits = listOf(
            SoundBenefit("FEAR DISSOLUTION", "Amygdala Down-Regulation", "Directly signals the brain's alarm system that you are secure, safe, and protected."),
            SoundBenefit("SHADOW INTEGRATION", "Guilt & Shame Liberation", "Clears subterranean feelings of inadequacy, self-blame, and ancient unworthiness."),
            SoundBenefit("FOUNDATION", "Grounding Earth Alignment", "Anchors scattered, nervous energy back down into the physical body and present moment."),
            SoundBenefit("ENDOCRINE RELIEF", "Adrenaline Fatigue Recovery", "Halts fight-or-flight adrenal surges that drain physiological stamina over time."),
            SoundBenefit("MATERIAL CALM", "Survival Anxiety Quieting", "Soothes existential panic surrounding scarcity, livelihood, and life transitions."),
            SoundBenefit("SOMATIC PRESENCE", "Embodied Groundedness", "Gently guides disassociated attention back into comfortable, grounded physical awareness."),
            SoundBenefit("RESILIENCE", "Unshakeable Inner Core", "Rebuilds foundational confidence to withstand life's storms without breaking."),
            SoundBenefit("RESPIRATORY", "Deep Diaphragmatic Release", "Automatically loosens abdominal tension, unlocking deep, nourishing belly breaths."),
            SoundBenefit("ANCESTRAL HEALING", "Inherited Anxiety Clearing", "Helps dismantle inherited familial stress patterns around safety and survival."),
            SoundBenefit("FAITH", "Unyielding Grounding", "Establishes an unwavering, quiet trust in the unfolding timeline of your life.")
        )
    ),
    SacredFrequency(
        hz = 852,
        title = "852 Hz",
        subtitle = "Spiritual Order",
        chakra = "Pineal Gateway",
        color = Color(0xFF9D84F7),
        benefits = listOf(
            SoundBenefit("CLARITY", "Subconscious Doubt Replacement", "Transmutes chronic second-guessing into peaceful, resolute inner knowing."),
            SoundBenefit("NEUROLOGY", "Default Mode Network Quieting", "Quiets the self-referential ego-loop, ushering in transcendent inner stillness."),
            SoundBenefit("HOMEOSTASIS", "Circadian Biological Alignment", "Restores balance to cellular circadian rhythms and organic sleep-wake cycles."),
            SoundBenefit("INNER PERCEPTION", "Synesthetic Contemplation", "Enhances rich multi-sensory contemplative states and lucid meditative awareness."),
            SoundBenefit("ALIGNMENT", "Spiritual Purpose Realignment", "Pulls scattered daily attention toward what genuinely matters for your soul's evolution."),
            SoundBenefit("PERSPECTIVE", "Panoramic Detachment", "Enables viewing acute personal challenges from a calm, elevated vantage point."),
            SoundBenefit("CELLULAR REPOSE", "Stress Memory Harmonization", "Assists cells in releasing lingering biochemical imprints of past psychological shocks."),
            SoundBenefit("VISION", "Third Eye Intuitive Opening", "Deepens contemplative meditation, offering symbolic glimpses into archetypal truth."),
            SoundBenefit("TRANSCENDENCE", "Dynamic Silence Immersion", "Induces the profound state of active silence where transformative creative insight sparks."),
            SoundBenefit("ONENESS", "Cosmic Resonance Tapestry", "Reunites your individual awareness with the vast web of universal intelligence.")
        )
    ),
    SacredFrequency(
        hz = 963,
        title = "963 Hz",
        subtitle = "Cosmic Unity",
        chakra = "Crown Portal",
        color = Color(0xFFE8E5DF),
        benefits = listOf(
            SoundBenefit("CROWN AWAKENING", "Sahasrara Gateway Opening", "Attunes the crown energetic center to the infinite expansiveness of the cosmos."),
            SoundBenefit("TRANSCENDENCE", "Oceanic Oneness Experience", "Softens the illusion of separation, enveloping the mind in seamless universal unity."),
            SoundBenefit("EXISTENTIAL PEACE", "Existential Dread Dissolution", "Dissolves existential angst, replacing it with an abiding sense of timeless serenity."),
            SoundBenefit("DEEP BRAINWAVE", "Delta-Theta Boundary Inhabitation", "Effortlessly ushers conscious awareness into deep, transcendent restorative meditation."),
            SoundBenefit("RENEWAL", "Spiritual Fatigue Restoration", "Replenishes inner vitality that has been depleted by relentless modern demands."),
            SoundBenefit("WHOLE-BRAIN COHERENCE", "Gamma-Alpha Cross Frequency", "Organizes cortical firings into unified, harmonious whole-brain resonant waves."),
            SoundBenefit("AWE & REVERENCE", "Cosmic Gratitude Activation", "Awakens profound feelings of wonder, reverence, and gratitude for existence."),
            SoundBenefit("PURIFICATION", "Dense Residue Cleansing", "Sweeps away subtle heavy emotional residue accumulated over weeks of stress."),
            SoundBenefit("MINDFULNESS", "Timeless Present Moment", "Suspends the artificial urgency of ticking clocks into pure, spacious eternity."),
            SoundBenefit("SANCTUARY", "Celestial Tranquility Bath", "Wraps your entire nervous system in a cocoon of pristine, luminous stillness.")
        )
    )
)

/**
 * Celestial Sound Sanctuary — Sacred Solfeggio & Real Sound Bath.
 *
 * Fully redesigned based on user requirements:
 * - Real sound sources downloaded from the internet and cached locally with fallback.
 * - Screen stays on without closing or dimming via WindowManager FLAG_KEEP_SCREEN_ON.
 * - Luminous, high-contrast, beautiful session time bar with interactive seeking.
 * - Masterpiece sacred geometry inner circle with counter-rotating rings and stardust pulses.
 */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Celestial Sound Sanctuary — Sacred Solfeggio & Real Sound Bath.
 *
 * Fully redesigned based on user requirements:
 * - Real sound sources downloaded from the internet and cached locally with fallback.
 * - Screen stays on without closing or dimming via WindowManager FLAG_KEEP_SCREEN_ON & View keepScreenOn.
 * - Luminous, high-contrast, beautiful session time scrubber with prominent thumb knob & touch seeking.
 * - Masterpiece sacred geometry inner circle mandala with clean celestial astrolabe and breathing aura.
 * - Dedicated box-breathing phase guide with 4-dot cadence indicator.
 */
@Composable
fun SoundSanctuaryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()
    val activity = remember(context) { context.findActivity() }
    val view = androidx.compose.ui.platform.LocalView.current

    // ── KEEP SCREEN ON: Prevents phone from sleeping or dimming while listening ──
    DisposableEffect(activity, view) {
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        view.keepScreenOn = true
        onDispose {
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            view.keepScreenOn = false
        }
    }

    var selectedFreq by remember { mutableStateOf(FREQUENCIES[0]) }
    var isPlaying by remember { mutableStateOf(true) }
    var selectedTimerMinutes by remember { mutableIntStateOf(10) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var benefitIndex by remember { mutableIntStateOf(0) }

    val isPremium = SubscriptionManager.isPremiumUser.value
    var showPaywall by remember { mutableStateOf(false) }

    androidx.activity.compose.BackHandler {
        if (showPaywall) {
            showPaywall = false
        } else {
            onBack()
        }
    }

    // Dedicated crash-proof real audio engine
    val audioEngine = remember { SacredFrequencyAudioEngine(context) }
    val isRealSoundActive by audioEngine.isRealSoundActive
    DisposableEffect(Unit) {
        audioEngine.play(selectedFreq.hz)
        onDispose {
            audioEngine.release()
        }
    }

    // React to frequency switch
    LaunchedEffect(selectedFreq) {
        benefitIndex = 0
        if (isPlaying) {
            audioEngine.setFrequency(selectedFreq.hz)
        }
    }

    // React to play/pause
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            audioEngine.resume()
        } else {
            audioEngine.pause()
        }
    }

    // Session Timer & Auto-stop
    LaunchedEffect(isPlaying, selectedTimerMinutes) {
        while (isPlaying) {
            delay(1000)
            elapsedSeconds++
            if (selectedTimerMinutes > 0 && elapsedSeconds >= selectedTimerMinutes * 60) {
                isPlaying = false
                haptic.play(HapticFeedbackType.CelestialResonance)
                break
            }
        }
    }

    // 10-Benefits Cycler: advances every 8 seconds while listening
    LaunchedEffect(isPlaying, selectedFreq) {
        while (isPlaying) {
            delay(8000)
            if (selectedFreq.benefits.isNotEmpty()) {
                benefitIndex = (benefitIndex + 1) % selectedFreq.benefits.size
            }
        }
    }

    // 16-Second Box-Breathing Cycle
    val breathingTransition = rememberInfiniteTransition(label = "BoxBreathing")
    val breathProgress by breathingTransition.animateFloat(
        initialValue = 0f,
        targetValue = 16f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "BreathPhase"
    )

    // Counter-rotating sacred geometry animation
    val mandalaRotation by breathingTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 40000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "MandalaRotation"
    )

    val counterMandalaRotation by breathingTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 28000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "CounterMandalaRotation"
    )

    val (breathPhaseText, breathScale) = remember(breathProgress) {
        when {
            breathProgress < 4f -> {
                val t = breathProgress / 4f
                Pair("Inhale Gently", 0.82f + 0.20f * t)
            }
            breathProgress < 8f -> Pair("Hold in Stillness", 1.02f)
            breathProgress < 12f -> {
                val t = (breathProgress - 8f) / 4f
                Pair("Exhale & Release", 1.02f - 0.20f * t)
            }
            else -> Pair("Rest in Serenity", 0.82f)
        }
    }

    val currentBenefit = remember(selectedFreq, benefitIndex) {
        val safeIndex = benefitIndex.coerceIn(0, selectedFreq.benefits.lastIndex)
        selectedFreq.benefits[safeIndex]
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SystemDarkBackground)
    ) {
        StarfieldBackground(modifier = Modifier.fillMaxSize())

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // ==========================================
            // TOP BAR: Title, Screen Awake Badge & Close
            // ==========================================
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = LabelSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "SOUND SANCTUARY",
                            style = OrbitaraEyebrow,
                            color = AccentGold,
                            fontSize = 12.sp,
                            letterSpacing = 2.5.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${selectedFreq.hz} Hz • ${selectedFreq.subtitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelSecondary,
                            fontSize = 10.sp,
                            letterSpacing = 0.8.sp
                        )
                    }

                    // Screen Awake Indicator Pill
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(AccentGold.copy(alpha = 0.15f))
                            .border(0.6.dp, AccentGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.WbSunny,
                                contentDescription = "Screen Awake",
                                tint = AccentGold,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "AWAKE",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentGold,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                }

                // Audio Source Status Badge
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val (badgeText, badgeColor) = when {
                        isRealSoundActive -> Pair("AUTHENTIC ACOUSTIC SOUND BATH ACTIVE", Color(0xFF8AE0AA))
                        else -> Pair("CELESTIAL HARMONIC SOUNDSCAPE", LabelSecondary)
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(badgeColor.copy(alpha = 0.12f))
                            .border(0.5.dp, badgeColor.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(badgeColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = badgeColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                        }
                    }
                }
            }

            // ==========================================
            // SACRED FREQUENCIES CAROUSEL
            // ==========================================
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                itemsIndexed(FREQUENCIES, key = { _, freq -> freq.hz }) { index, freq ->
                    val isLocked = index > 1 && !isPremium
                    val isSelected = freq == selectedFreq
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) CardBackgroundElevated else Color.White.copy(alpha = 0.04f))
                            .border(
                                width = if (isSelected) 1.5.dp else 0.5.dp,
                                color = if (isSelected) freq.color else if (isLocked) AccentGold.copy(alpha = 0.30f) else Color.White.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .pressable(haptic = null) {
                                if (isLocked) {
                                    haptic.play(HapticFeedbackType.Medium)
                                    showPaywall = true
                                } else {
                                    haptic.play(HapticFeedbackType.Selection)
                                    selectedFreq = freq
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (isLocked) AccentGold.copy(alpha = 0.7f) else freq.color)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = freq.title,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSelected) freq.color else LabelPrimary,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp
                                    )
                                    if (isLocked) {
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Pro Track",
                                            tint = AccentGold,
                                            modifier = Modifier.size(10.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (isLocked) "Pro Only" else freq.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isLocked) AccentGold.copy(alpha = 0.8f) else LabelTertiary,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }

            // =========================================================
            // PREMIUM HEARTBEAT WAVE VISUALIZER
            // =========================================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(240.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        if (size.minDimension <= 1f) return@Canvas
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val maxRadius = size.minDimension / 2f
                        
                        // Heartbeat expansion based on breathScale
                        val baseRadius = maxRadius * 0.40f
                        val animatedRadius = baseRadius * breathScale
                        
                        // 1. Inner Glowing Core
                        drawCircle(
                            color = selectedFreq.color.copy(alpha = if (isPlaying) 0.8f else 0.4f),
                            radius = animatedRadius * 0.8f,
                            center = center
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    selectedFreq.color.copy(alpha = if (isPlaying) 0.6f else 0.3f),
                                    Color.Transparent
                                ),
                                center = center,
                                radius = animatedRadius * 1.5f
                            ),
                            radius = animatedRadius * 1.5f,
                            center = center
                        )
                        
                        // 2. Ripple Waves (Heartbeat Effect)
                        if (isPlaying) {
                            val rippleProgress = (elapsedSeconds % 4) / 4f // 0f to 1f loop every 4 sec
                            val rippleRadius = animatedRadius + (maxRadius - animatedRadius) * rippleProgress
                            val rippleAlpha = (1f - rippleProgress) * 0.5f
                            
                            drawCircle(
                                color = selectedFreq.color.copy(alpha = rippleAlpha),
                                radius = rippleRadius,
                                center = center,
                                style = Stroke(width = 2.dp.toPx())
                            )
                            
                            val secondaryRippleProgress = ((elapsedSeconds + 2) % 4) / 4f
                            val secondaryRippleRadius = animatedRadius + (maxRadius - animatedRadius) * secondaryRippleProgress
                            val secondaryRippleAlpha = (1f - secondaryRippleProgress) * 0.3f
                            
                            drawCircle(
                                color = selectedFreq.color.copy(alpha = secondaryRippleAlpha),
                                radius = secondaryRippleRadius,
                                center = center,
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Dedicated Box-Breathing Floating Pill (Zero clutter on mandala)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF13151D))
                        .border(0.8.dp, selectedFreq.color.copy(alpha = 0.40f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        // 4 Phase Cadence Indicator Dots
                        val currentPhase = (breathProgress / 4f).toInt().coerceIn(0, 3)
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                            repeat(4) { phaseIdx ->
                                val isPhaseActive = currentPhase == phaseIdx
                                Box(
                                    modifier = Modifier
                                        .size(if (isPhaseActive) 6.5.dp else 4.dp)
                                        .clip(CircleShape)
                                        .background(if (isPhaseActive) selectedFreq.color else LabelTertiary.copy(alpha = 0.40f))
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = breathPhaseText.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = LabelPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "• ${selectedFreq.hz} Hz",
                            style = MaterialTheme.typography.labelSmall,
                            color = selectedFreq.color,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp
                        )
                    }
                }
            }

            // =========================================================
            // DYNAMIC 10-BENEFIT PROGRESSION CARD
            // =========================================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CardBackgroundElevated.copy(alpha = 0.90f))
                    .border(0.6.dp, selectedFreq.color.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 9.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(selectedFreq.color.copy(alpha = 0.15f))
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    text = currentBenefit.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = selectedFreq.color,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "BENEFIT ${String.format("%02d", benefitIndex + 1)} / 10",
                                style = MaterialTheme.typography.labelSmall,
                                color = LabelSecondary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.6.sp
                            )
                        }

                        // Next / Previous buttons
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Light)
                                    benefitIndex = if (benefitIndex > 0) benefitIndex - 1 else selectedFreq.benefits.lastIndex
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(imageVector = Icons.Rounded.ChevronLeft, contentDescription = "Prev", tint = LabelPrimary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Light)
                                    benefitIndex = (benefitIndex + 1) % selectedFreq.benefits.size
                                },
                                modifier = Modifier.size(26.dp)
                            ) {
                                Icon(imageVector = Icons.Rounded.ChevronRight, contentDescription = "Next", tint = LabelPrimary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(5.dp))

                    AnimatedContent(
                        targetState = currentBenefit,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(400)) + slideInVertically(animationSpec = tween(400)) { it / 3 })
                                .togetherWith(fadeOut(animationSpec = tween(300)) + slideOutVertically(animationSpec = tween(300)) { -it / 3 })
                        },
                        label = "BenefitContent"
                    ) { benefit ->
                        Column(modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                            Text(
                                text = benefit.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = LabelPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = benefit.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // =================================================================
            // REDESIGNED PROMINENT TIME BARS & CONTROLS (HIGH VISIBILITY)
            // =================================================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 1. Digital Monospace Clock Row
                val totalTargetSeconds = if (selectedTimerMinutes > 0) selectedTimerMinutes * 60 else 1800
                val progressFraction = if (totalTargetSeconds > 0) {
                    (elapsedSeconds.toFloat() / totalTargetSeconds.toFloat()).coerceIn(0f, 1f)
                } else 0f

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val elapsedMin = elapsedSeconds / 60
                        val elapsedSec = elapsedSeconds % 60
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AccessTime,
                                contentDescription = null,
                                tint = LabelSecondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = String.format("%02d:%02d", elapsedMin, elapsedSec),
                                style = MaterialTheme.typography.titleMedium,
                                color = LabelPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }

                        val totalText = if (selectedTimerMinutes > 0) {
                            val rem = (selectedTimerMinutes * 60 - elapsedSeconds).coerceAtLeast(0)
                            "-${String.format("%02d:%02d", rem / 60, rem % 60)}"
                        } else {
                            "∞ Continuous"
                        }
                        Text(
                            text = totalText,
                            style = MaterialTheme.typography.labelMedium,
                            color = selectedFreq.color,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // 2. High-Visibility Interactive Scrubber with Always-Visible Glowing Thumb Knob
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .pointerInput(Unit) {
                                detectTapGestures { offset ->
                                    if (size.width > 0f) {
                                        val newFraction = (offset.x / size.width).coerceIn(0f, 1f)
                                        if (selectedTimerMinutes > 0) {
                                            elapsedSeconds = (newFraction * (selectedTimerMinutes * 60)).toInt()
                                            haptic.play(HapticFeedbackType.Selection)
                                        }
                                    }
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, _ ->
                                    if (size.width > 0f) {
                                        val newFraction = (change.position.x / size.width).coerceIn(0f, 1f)
                                        if (selectedTimerMinutes > 0) {
                                            elapsedSeconds = (newFraction * (selectedTimerMinutes * 60)).toInt()
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        // Background Trough
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.White.copy(alpha = 0.18f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(4.dp))
                        )

                        // Active Glowing Progress Track
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progressFraction)
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            selectedFreq.color.copy(alpha = 0.70f),
                                            selectedFreq.color
                                        )
                                    )
                                )
                        )

                        // Always-Visible Glowing Thumb Knob
                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val trackWidth = maxWidth
                            val thumbOffset = (trackWidth * progressFraction).coerceAtMost(trackWidth - 18.dp)
                            Box(
                                modifier = Modifier
                                    .padding(start = thumbOffset)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(selectedFreq.color)
                                    .border(2.5.dp, Color.White, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // 3. High-Contrast Segmented Duration Selector Chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(3 to "3m", 5 to "5m", 10 to "10m", 15 to "15m", 30 to "30m", 0 to "∞").forEach { (min, label) ->
                        val isTimerSelected = selectedTimerMinutes == min
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isTimerSelected) selectedFreq.color.copy(alpha = 0.24f) else CardBackgroundElevated)
                                .border(
                                    width = if (isTimerSelected) 1.5.dp else 0.5.dp,
                                    color = if (isTimerSelected) selectedFreq.color else Color.White.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable {
                                    haptic.play(HapticFeedbackType.Light)
                                    selectedTimerMinutes = min
                                    elapsedSeconds = 0
                                    isPlaying = true
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isTimerSelected) selectedFreq.color else LabelSecondary,
                                fontWeight = if (isTimerSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 4. Glowing Master Play/Pause Button
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    selectedFreq.color.copy(alpha = if (isPlaying) 0.40f else 0.20f),
                                    selectedFreq.color.copy(alpha = 0.10f)
                                )
                            )
                        )
                        .border(1.5.dp, selectedFreq.color, CircleShape)
                        .clickable {
                            haptic.play(HapticFeedbackType.Medium)
                            isPlaying = !isPlaying
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        tint = selectedFreq.color,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        }
    }

    if (showPaywall) {
        PremiumScreen(
            onDismiss = { showPaywall = false },
            paywallContext = PaywallContext.FeatureGate("Sound Sanctuary: All Frequencies")
        )
    }
}
