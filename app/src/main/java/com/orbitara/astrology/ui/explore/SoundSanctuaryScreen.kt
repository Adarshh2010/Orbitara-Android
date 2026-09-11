package com.orbitara.astrology.ui.explore

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.ui.components.OrbitaraAstrolabeMark
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import kotlinx.coroutines.delay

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
        subtitle = "Deep Bond & Connection",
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
        subtitle = "Cosmic Consciousness",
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
 * Celestial Sound Sanctuary — Sacred Solfeggio Frequency Bath.
 *
 * Implements a studio-grade audiovisual mindfulness sanctuary with:
 * - Pure real-time PCM Solfeggio frequency synthesis via [SacredFrequencyAudioEngine]
 * - 4.0 Hz binaural theta beats for brainwave entrainment
 * - 16-second box-breathing visualizer (Inhale 4s, Hold 4s, Exhale 4s, Stillness 4s)
 * - Gradual 10-benefit scientific progression that smoothly transitions as you listen
 * - Cupertino-grade glassmorphic iOS aesthetic with zero cartoonish elements
 * - Completely responsive viewport layout fitting cleanly above system navigation bars
 */
@Composable
fun SoundSanctuaryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptic = rememberHapticFeedback()

    var selectedFreq by remember { mutableStateOf(FREQUENCIES[0]) }
    var isPlaying by remember { mutableStateOf(true) }
    var selectedTimerMinutes by remember { mutableIntStateOf(5) }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var benefitIndex by remember { mutableIntStateOf(0) }

    // Dedicated real-time PCM synthesizer
    val audioEngine = remember { SacredFrequencyAudioEngine(context) }

    // Start audio on mount & release on unmount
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
            audioEngine.play(selectedFreq.hz)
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

    // Gradual 10-Benefits Cycler: advances every 7 seconds while listening
    LaunchedEffect(isPlaying, selectedFreq) {
        while (isPlaying) {
            delay(7000)
            benefitIndex = (benefitIndex + 1) % selectedFreq.benefits.size
        }
    }

    // 16-Second Box-Breathing Cycle: 4s Inhale, 4s Hold, 4s Exhale, 4s Stillness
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

    val (breathPhaseText, breathScale) = remember(breathProgress) {
        when {
            breathProgress < 4f -> {
                val t = breathProgress / 4f
                Pair("Inhale Gently...", 0.70f + 0.30f * t)
            }
            breathProgress < 8f -> Pair("Hold in Stillness...", 1.0f)
            breathProgress < 12f -> {
                val t = (breathProgress - 8f) / 4f
                Pair("Exhale & Release...", 1.0f - 0.30f * t)
            }
            else -> Pair("Rest in Peace...", 0.70f)
        }
    }

    // Gentle micro-haptic at each 4-second box-breathing quadrant
    LaunchedEffect(breathProgress.toInt()) {
        if (isPlaying && (breathProgress.toInt() % 4 == 0)) {
            haptic.play(HapticFeedbackType.Light)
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
            // TOP BAR (Compact, iOS Eyebrow & Status)
            // ==========================================
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.05f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = LabelSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SOUND SANCTUARY",
                        style = OrbitaraEyebrow,
                        color = AccentGold,
                        fontSize = 11.sp,
                        letterSpacing = 2.2.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${selectedFreq.hz} Hz · 4.0 Hz THETA ENTRAINMENT",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelTertiary,
                        fontSize = 9.sp,
                        letterSpacing = 0.8.sp
                    )
                }

                // Live Audio Synthesis Indicator Pill
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isPlaying) selectedFreq.color.copy(alpha = 0.15f) else Color.White.copy(alpha = 0.04f))
                        .border(0.5.dp, if (isPlaying) selectedFreq.color.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isPlaying) selectedFreq.color else LabelTertiary)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = if (isPlaying) "SYNTH" else "PAUSED",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPlaying) selectedFreq.color else LabelTertiary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        )
                    }
                }
            }

            // ==========================================
            // SACRED FREQUENCY SELECTOR ROW
            // ==========================================
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(FREQUENCIES) { freq ->
                    val isSelected = freq == selectedFreq
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isSelected) CardBackgroundElevated else Color.White.copy(alpha = 0.03f))
                            .border(
                                width = if (isSelected) 1.2.dp else 0.5.dp,
                                color = if (isSelected) freq.color else Color.White.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                haptic.play(HapticFeedbackType.Selection)
                                selectedFreq = freq
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(freq.color)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = freq.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) freq.color else LabelPrimary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = freq.subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LabelTertiary,
                                    fontSize = 9.sp
                                )
                            }
                        }
                    }
                }
            }

            // ==========================================
            // CENTRAL RESONANCE VISUALIZER & BREATH RING
            // ==========================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .padding(vertical = 2.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (size.minDimension <= 1f) return@Canvas
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxRadius = (size.minDimension / 2f) * 0.88f
                    val baseRadius = maxRadius * breathScale
                    if (baseRadius <= 1f) return@Canvas

                    // Concentric Wave Rings (Apple-grade precision hairline strokes)
                    for (i in 3 downTo 1) {
                        val ringRadius = (baseRadius * (0.45f + i * 0.18f)).coerceAtMost(maxRadius)
                        if (ringRadius <= 1f) continue
                        val alpha = (0.16f / i) * if (isPlaying) 1f else 0.35f

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(selectedFreq.color.copy(alpha = alpha), Color.Transparent),
                                center = center,
                                radius = ringRadius.coerceAtLeast(1f)
                            ),
                            radius = ringRadius,
                            center = center
                        )

                        drawCircle(
                            color = selectedFreq.color.copy(alpha = alpha * 1.8f),
                            radius = ringRadius,
                            center = center,
                            style = Stroke(width = 0.8.dp.toPx())
                        )
                    }

                    // Inner Core Ring
                    val coreRadius = baseRadius * 0.42f
                    if (coreRadius > 1f) {
                        drawCircle(
                            color = SystemDarkElevated.copy(alpha = 0.90f),
                            radius = coreRadius,
                            center = center
                        )
                        drawCircle(
                            color = selectedFreq.color.copy(alpha = if (isPlaying) 0.85f else 0.4f),
                            radius = coreRadius,
                            center = center,
                            style = Stroke(width = 1.2.dp.toPx())
                        )
                    }
                }

                // Core Guidance Label
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    OrbitaraAstrolabeMark(size = 36.dp)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = breathPhaseText,
                        style = MaterialTheme.typography.titleSmall,
                        color = LabelPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${selectedFreq.chakra} · Solfeggio",
                        style = MaterialTheme.typography.labelSmall,
                        color = selectedFreq.color.copy(alpha = 0.85f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // =========================================================
            // DYNAMIC 10-BENEFIT PROGRESSION CARD (Smooth crossfade)
            // =========================================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CardBackgroundElevated.copy(alpha = 0.85f))
                    .border(0.6.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column {
                    // Header row: Category, Counter & Navigation
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(selectedFreq.color.copy(alpha = 0.12f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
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
                                color = LabelTertiary,
                                fontSize = 9.sp,
                                letterSpacing = 0.6.sp
                            )
                        }

                        // Subtle Next / Previous chevron controls
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Light)
                                    benefitIndex = if (benefitIndex > 0) benefitIndex - 1 else selectedFreq.benefits.lastIndex
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronLeft,
                                    contentDescription = "Previous Benefit",
                                    tint = LabelSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Light)
                                    benefitIndex = (benefitIndex + 1) % selectedFreq.benefits.size
                                },
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ChevronRight,
                                    contentDescription = "Next Benefit",
                                    tint = LabelSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    // Animated Benefit Content (Title + Description)
                    AnimatedContent(
                        targetState = currentBenefit,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(400)) + slideInVertically(animationSpec = tween(400)) { it / 3 })
                                .togetherWith(fadeOut(animationSpec = tween(300)) + slideOutVertically(animationSpec = tween(300)) { -it / 3 })
                        },
                        label = "BenefitContent"
                    ) { benefit ->
                        Column(modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp)) {
                            Text(
                                text = benefit.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = LabelPrimary,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = benefit.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = LabelSecondary,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 7-Second Benefit Cycle Mini-Progress Bar
                    val cycleProgress by animateFloatAsState(
                        targetValue = ((benefitIndex + 1) / 10f),
                        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
                        label = "BenefitProgress"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.06f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(cycleProgress)
                                .fillMaxHeight()
                                .background(selectedFreq.color)
                        )
                    }
                }
            }

            // ==========================================
            // SESSION CONTROLS & DURATION SELECTOR
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Timer Duration Chips (3m, 5m, 10m, 15m, Continuous)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(3 to "3m", 5 to "5m", 10 to "10m", 15 to "15m", 0 to "Continuous").forEach { (min, label) ->
                        val isTimerSelected = selectedTimerMinutes == min
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isTimerSelected) selectedFreq.color.copy(alpha = 0.16f) else Color.Transparent)
                                .border(0.5.dp, if (isTimerSelected) selectedFreq.color.copy(alpha = 0.45f) else Color.Transparent, RoundedCornerShape(10.dp))
                                .clickable {
                                    haptic.play(HapticFeedbackType.Light)
                                    selectedTimerMinutes = min
                                    elapsedSeconds = 0
                                    isPlaying = true
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isTimerSelected) selectedFreq.color else LabelTertiary,
                                fontWeight = if (isTimerSelected) FontWeight.Bold else FontWeight.Normal,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Big iOS Master Play/Pause Button with Glowing Frequency Aura
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        selectedFreq.color.copy(alpha = if (isPlaying) 0.35f else 0.15f),
                                        selectedFreq.color.copy(alpha = 0.05f)
                                    )
                                )
                            )
                            .border(1.dp, selectedFreq.color.copy(alpha = 0.6f), CircleShape)
                            .clickable {
                                haptic.play(HapticFeedbackType.Medium)
                                isPlaying = !isPlaying
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause Bath" else "Play Bath",
                            tint = selectedFreq.color,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Time Elapsed Readout
                val elapsedMinutes = elapsedSeconds / 60
                val elapsedRemainingSeconds = elapsedSeconds % 60
                val totalMinutesText = if (selectedTimerMinutes > 0) "${selectedTimerMinutes}:00" else "Continuous"

                Text(
                    text = "${String.format("%02d:%02d", elapsedMinutes, elapsedRemainingSeconds)} / $totalMinutesText",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelTertiary,
                    fontSize = 10.sp,
                    letterSpacing = 0.8.sp
                )
            }
        }
    }
}
