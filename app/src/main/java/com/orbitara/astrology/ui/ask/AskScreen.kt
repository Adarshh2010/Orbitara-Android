package com.orbitara.astrology.ui.ask

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.viewmodel.compose.viewModel
import com.orbitara.astrology.data.*
import com.orbitara.astrology.theme.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Timer
import com.orbitara.astrology.ui.components.AppleLargeTitle
import com.orbitara.astrology.ui.components.CelestialOrbitSystem
import com.orbitara.astrology.ui.components.CosmicThinkingIndicator
import com.orbitara.astrology.ui.components.TypewriterText
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.utils.rememberEffectiveTier
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.viewmodel.AskState
import com.orbitara.astrology.viewmodel.AskViewModel
import com.orbitara.astrology.viewmodel.ChatMessage
import com.orbitara.astrology.viewmodel.MessageType
import com.orbitara.astrology.viewmodel.SubmitValidation
import com.orbitara.astrology.viewmodel.SystemNoticeKind
import kotlinx.coroutines.delay
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AskScreen(
    userProfile: UserProfile,
    modifier: Modifier = Modifier,
    viewModel: AskViewModel = viewModel()
) {
    val sign = userProfile.zodiacSign ?: zodiacSigns.first()
    val isPremium = SubscriptionManager.isPremiumUser.value
    var showConsultationWizard by remember { mutableStateOf(false) }
    var showSuggestedSheet by remember { mutableStateOf(false) }
    
    val walletTokens = SubscriptionManager.walletTokens.intValue
    val streakDays = StreakManager.streakState.collectAsState().value.currentStreak
    
    var inputQuery by remember { mutableStateOf("") }
    val chatState = rememberLazyListState()
    val haptic = rememberHapticFeedback()
    val context = androidx.compose.ui.platform.LocalContext.current
    
    val chatMessages by viewModel.messages.collectAsState()
    val askState by viewModel.askState.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val cooldownRemaining by viewModel.cooldownRemaining.collectAsState()
    val premiumCategories = remember { emptySet<String>() } // All categories free to browse

    // Snackbar for rate-limit feedback
    var snackbarMessage by remember { mutableStateOf<String?>(null) }

    // Word count — computed from input so it stays current without extra state
    val wordCount = remember(inputQuery) {
        inputQuery.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }.size
    }
    val showWordCount = !isPremium && wordCount > 200
    val isOverWordLimit = !isPremium && wordCount > AskViewModel.FREE_WORD_LIMIT

    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    val dayOfYear = remember { Calendar.getInstance().get(Calendar.DAY_OF_YEAR) }
    val selectedLanguage = remember(context) { UserManager.getSelectedLanguage(context) }
    val openingQuestions = remember(sign.element, dayOfYear, selectedLanguage) {
        ProvocativeQuestions.forDay(sign.element, dayOfYear, language = selectedLanguage)
    }

    val suggestedFollowUps = remember(chatMessages.size, askState, selectedCategory, sign.name) {
        if (chatMessages.isNotEmpty()) {
            val lastMsg = chatMessages.lastOrNull()
            if (lastMsg != null && lastMsg.sender == "cosmos" && askState == AskState.IDLE) {
                if (lastMsg.followUps.isNotEmpty()) {
                    lastMsg.followUps
                } else {
                    emptyList()
                }
            } else {
                emptyList()
            }
        } else {
            emptyList()
        }
    }

    fun submitQuestion(questionText: String) {
        if (questionText.trim().isEmpty() || askState != AskState.IDLE) return

        // Rate-limit checks for free users
        when (val v = viewModel.validateSubmit(questionText, isPremium)) {
            is SubmitValidation.WordLimitExceeded -> {
                snackbarMessage = "Message too long (${v.wordCount} words). Free plan limit is ${v.limit} words."
                return
            }
            is SubmitValidation.CooldownActive -> {
                snackbarMessage = "Please wait ${v.remainingSeconds}s before your next question."
                return
            }
            is SubmitValidation.DuplicateMessage -> {
                snackbarMessage = "You already asked this. Try rephrasing for deeper guidance."
                return
            }
            is SubmitValidation.Ok -> { /* proceed */ }
        }

        keyboardController?.hide()
        focusManager.clearFocus()

        // All categories are free to browse; tokens are checked on send
        if (!isPremium && walletTokens < SubscriptionManager.QUESTION_COST) {
            SubscriptionManager.pendingAskQuestion.value = questionText.trim()
            AnalyticsManager.logInsufficientTokens(
                required = SubscriptionManager.QUESTION_COST,
                available = walletTokens,
            )
            val ctx = if (streakDays >= 3)
                com.orbitara.astrology.data.PaywallContext.StreakRisk(streakDays)
            else
                com.orbitara.astrology.data.PaywallContext.AskLimit
            SubscriptionManager.showPaywall(ctx)
            return
        }

        AnalyticsManager.logQuestionAsked(selectedCategory, questionText.length)

        UserManager.appendChatHistory(context, questionText)

        haptic.play(HapticFeedbackType.Medium)
        viewModel.submitQuestion(questionText, userProfile, context)
        SubscriptionManager.pendingAskQuestion.value = ""
        inputQuery = ""

        // Scrolling is handled by the follow effect below, which reacts to the message landing
        // in the list. A second scroll here raced it: this one ran on a 100ms timer against a
        // list that had not been recomposed yet, so it either scrolled to the previous last
        // item or fought the effect that was already doing it properly.
    }

    LaunchedEffect(SubscriptionManager.autoSubmitQuestion.value, SubscriptionManager.autoCategory.value) {
        val autoCategory = SubscriptionManager.autoCategory.value
        val autoQuery = SubscriptionManager.autoSubmitQuestion.value
        
        if (autoCategory.isNotEmpty()) {
            val isLocked = !isPremium && premiumCategories.contains(autoCategory)
            
            if (isLocked) {
                    viewModel.setCategory("Astrology") // fallback, shouldn't happen with unlocked UI but keep safe
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate(autoCategory))
            } else {
                viewModel.setCategory(autoCategory)
                if (autoQuery.isNotEmpty()) {
                    submitQuestion(autoQuery)
                }
            }
            SubscriptionManager.autoCategory.value = ""
            SubscriptionManager.autoSubmitQuestion.value = ""
        } else if (autoQuery.isNotEmpty()) {
            submitQuestion(autoQuery)
            SubscriptionManager.autoSubmitQuestion.value = ""
        }
    }

    /*
     * A question carried in by a link — `orbitara://ask?q=...`.
     *
     * Deliberately not routed through the effect above. That one submits, which is correct
     * for a notification this app scheduled and wrong for anything arriving from outside:
     * the scheme is browsable, so any web page could otherwise spend a stranger's credits on
     * text of its own choosing. This fills the box and stops; the user presses send.
     *
     * Skipped when the box already holds something, so a link can never wipe out words the
     * user is in the middle of typing. The channel is cleared either way — a question left
     * pending would reappear in the box at some unrelated later moment.
     */
    LaunchedEffect(SubscriptionManager.prefillQuestion.value) {
        val prefill = SubscriptionManager.prefillQuestion.value
        if (prefill.isEmpty()) return@LaunchedEffect
        if (inputQuery.isEmpty()) inputQuery = prefill
        SubscriptionManager.prefillQuestion.value = ""
    }
    
    /*
     * Keep the newest text on screen without trapping the reader at the bottom.
     *
     * What was here before scrolled once per *message*, which is why the chat still had to be
     * dragged by hand. A bubble is added while it is still empty and then grows for several
     * seconds as the typewriter fills it word by word — so the one scroll fired against a
     * one-line bubble, and every word after that pushed the text below the fold with nothing
     * following it. The same applied to the thinking indicator and to each new beat of a
     * multi-message answer.
     *
     * Following growth needs a loop rather than an event, because there is no event: the
     * content changes size without the list's item count changing. The loop is keyed on
     * [askState], so it exists only while an answer is arriving and stops the moment the state
     * leaves ANALYZING/RESPONDING — there is no polling while the screen is idle.
     *
     * [isPinnedToBottom] is what stops this being hostile. A reader who scrolls up mid-answer
     * to re-read something is left alone, and is picked up again as soon as they come back
     * down. Auto-scrolling someone away from the line they are reading is worse than not
     * auto-scrolling at all.
     */
    // Whether the reader has deliberately scrolled away from the live answer.
    //
    // This replaces a pixel-distance test as the thing that decides whether to follow, and that
    // swap is the whole autoscroll fix. [isPinnedToBottom] asks "is the bottom of the content
    // within 140px of the viewport bottom", which is a fine question for a settled list and the
    // wrong one for a growing list: the moment a new bubble is appended, or the typewriter adds
    // a line, the content extends past that slack *by itself*. The old code read that as "the
    // reader has scrolled up", stopped following, and — because nothing brings the offset back
    // inside 140px unless the reader scrolls by hand — never started again. So the chat followed
    // for the first bubble and then sat still for the rest of the answer, which is exactly the
    // reported behaviour.
    //
    // A drag is the only honest signal of intent here. Fling and drag both surface as
    // DragInteraction, and programmatic scrolls do not surface at all, so `stickToBottom` cannot
    // trip this and mistake its own work for the user's.
    var readerScrolledAway by remember { mutableStateOf(false) }
    LaunchedEffect(chatState) {
        chatState.interactionSource.interactions.collect { interaction ->
            if (interaction is androidx.compose.foundation.interaction.DragInteraction.Start) {
                readerScrolledAway = true
            }
        }
    }

    LaunchedEffect(askState, chatMessages.size) {
        if (chatMessages.isEmpty()) return@LaunchedEffect

        // Wait one frame before measuring anything. On the composition where a message first
        // arrives — and on the one after a category switch — layoutInfo has not been populated
        // yet, so every offset reads zero and the scroll silently does nothing.
        withFrameNanos { }

        if (askState == AskState.IDLE) {
            // Nothing is growing any more. One settle, so the final line and the follow-up
            // chips below it are both in view.
            if (!readerScrolledAway || chatState.isPinnedToBottom()) chatState.stickToBottom()
            return@LaunchedEffect
        }

        while (true) {
            // Follow by default. Once the reader has dragged, only resume if they have brought
            // themselves back to the bottom — so re-reading an earlier line is never interrupted,
            // and returning to the live edge silently re-attaches.
            if (!readerScrolledAway || chatState.isPinnedToBottom()) {
                chatState.stickToBottom()
            }
            delay(FOLLOW_TICK_MS)
        }
    }

    // A message the user just sent always wins, whether or not they had scrolled away. They
    // pressed send; they expect to see it land — and sending is also the clearest possible
    // statement that they want to be at the live edge again, so the drag flag is cleared.
    LaunchedEffect(chatMessages.lastOrNull()?.id) {
        if (chatMessages.lastOrNull()?.sender == "user") {
            readerScrolledAway = false
            withFrameNanos { }
            chatState.stickToBottom()
        }
    }

    Box(modifier = modifier.fillMaxSize().orbitaraGround(base = SystemDarkBackground)) {
        CelestialOrbitSystem(
            modifier = Modifier.matchParentSize(),
            intensity = if (chatMessages.isEmpty()) 0.58f else 0.24f,
            showGround = false,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        ) {
            // ── Top Header Actions Cluster ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val remainingTokens = com.orbitara.astrology.data.SubscriptionManager.walletTokens.intValue
                val isPremiumUser = com.orbitara.astrology.data.SubscriptionManager.isPremiumUser.value
                val deepAnalysisActive = SubscriptionManager.isDeepAnalysisActive

                // Deep Analysis Badge — tappable: free → paywall, pro → unlocked
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (isPremiumUser) AccentBlue.copy(alpha = 0.15f)
                            else SystemDarkElevated
                        )
                        .border(
                            0.5.dp,
                            if (isPremiumUser) AccentBlue.copy(alpha = 0.5f)
                            else GlassThin,
                            RoundedCornerShape(16.dp)
                        )
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            if (!isPremiumUser) {
                                SubscriptionManager.showPaywall(
                                    com.orbitara.astrology.data.PaywallContext.FeatureGate("Deep Analysis")
                                )
                            } else {
                                SubscriptionManager.setDeepAnalysisEnabled(!deepAnalysisActive)
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            when {
                                deepAnalysisActive -> Icons.Rounded.Verified
                                isPremiumUser -> Icons.Rounded.Psychology
                                else -> Icons.Filled.Lock
                            },
                            contentDescription = null,
                            tint = if (deepAnalysisActive) AccentBlue else LabelSecondary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Deep",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPremiumUser) AccentBlue else LabelSecondary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                        if (isPremiumUser) {
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = if (deepAnalysisActive) "ON" else "OFF",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentBlue.copy(alpha = 0.7f),
                                fontWeight = FontWeight.Normal,
                                fontSize = 8.sp
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(SystemDarkElevated)
                        .border(0.5.dp, GlassThin, RoundedCornerShape(16.dp))
                        .clickable {
                            haptic.play(HapticFeedbackType.Selection)
                            com.orbitara.astrology.data.SubscriptionManager.showWalletDialog.value = true
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = AccentGold, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$remainingTokens Credits",
                            style = MaterialTheme.typography.labelSmall,
                            color = AccentIvory,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // ── Large Title ──
            AppleLargeTitle(
                title = "Ask",
                subtitle = "Personalized guidance from your birth chart",
                modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .background(SeparatorOpaque)
            )

            // ── Chat List ──
            LazyColumn(
                state = chatState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                contentPadding = PaddingValues(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (chatMessages.isEmpty() && askState == AskState.IDLE) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 24.dp, bottom = 18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val firstName = userProfile.name.trim().substringBefore(" ")
                            Text(
                                text = if (firstName.isNotEmpty())
                                    "$firstName, what feels important today?"
                                else
                                    "What feels important today?",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = OrbitaraSerifFamily,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = LabelPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Choose a thought or ask in your own words.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabelSecondary,
                                textAlign = TextAlign.Center,
                            )

                            Spacer(modifier = Modifier.height(22.dp))

                            ProvocativeQuestionCloud(
                                questions = openingQuestions,
                                onQuestion = { question ->
                                    haptic.play(HapticFeedbackType.Light)
                                    viewModel.setCategory(question.theme.category)
                                    inputQuery = question.text
                                },
                            )

                            Spacer(modifier = Modifier.height(20.dp))

                            TextButton(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Selection)
                                    showConsultationWizard = true
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Explore,
                                    contentDescription = null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = "Build a guided consultation",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AccentBlue,
                                )
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = chatMessages,
                    key = { _, item -> item.id },
                    contentType = { _, item -> item.sender }
                ) { index, msg ->
                    if (msg.sender == "user") {
                        UserBubble(text = msg.text)
                    } else {
                        CosmosBubble(
                            msg = msg,
                            openingBeat = index == 0 || chatMessages[index - 1].sender == "user",
                            onComplete = {
                                viewModel.onTypewriterComplete(msg.id)
                            },
                            // No haptic here: SystemNoticeCard's actions use Modifier.pressable,
                            // which plays one. Firing a second from the callback reads as a
                            // stutter rather than as stronger feedback.
                            onGetPro = {
                                SubscriptionManager.showPaywall(PaywallContext.AskLimit)
                            },
                            onTopUp = {
                                SubscriptionManager.showWalletDialog.value = true
                            },
                            onRetry = {
                                viewModel.retryLastQuestion(userProfile, context)
                            },
                            onShare = { body ->
                                haptic.play(HapticFeedbackType.Medium)
                                com.orbitara.astrology.utils.ShareUtils.shareReading(
                                    context = context,
                                    title = selectedCategory,
                                    body = body,
                                    userName = userProfile.name,
                                )
                            }
                        )
                    }
                }

                if (askState == AskState.ANALYZING) {
                    item(key = "cosmic_thinking") {
                        CosmicThinkingIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // ── Suggested Follow-up chips ──
            if (suggestedFollowUps.isNotEmpty() && askState == AskState.IDLE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestedFollowUps.forEachIndexed { index, suggestion ->
                        // Staggered entrance: each chip slides up with increasing delay
                        val chipDelay = 80L * index
                        val chipEntrance = remember { Animatable(0f) }
                        LaunchedEffect(suggestion) {
                            delay(chipDelay)
                            chipEntrance.animateTo(
                                1f,
                                spring(dampingRatio = 0.68f, stiffness = 350f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    alpha = chipEntrance.value
                                    translationY = (1f - chipEntrance.value) * 24f
                                    scaleX = 0.85f + 0.15f * chipEntrance.value
                                    scaleY = 0.85f + 0.15f * chipEntrance.value
                                }
                                .clip(RoundedCornerShape(20.dp))
                                .background(SystemDarkElevated.copy(alpha = 0.72f))
                                .border(0.5.dp, AccentIvory.copy(alpha = 0.36f), RoundedCornerShape(20.dp))
                                .clickable {
                                    haptic.play(HapticFeedbackType.Light)
                                    // When chat is empty these chips are icebreakers — they
                                    // PRE-FILL the input (Nebula-style) so the user can review
                                    // before sending. Once a conversation is underway, tapping
                                    // a follow-up chip submits it immediately.
                                    if (chatMessages.isEmpty()) {
                                        inputQuery = suggestion
                                    } else {
                                        submitQuestion(suggestion)
                                    }
                                }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = suggestion,
                                style = OrbitaraRitual.copy(fontSize = 15.sp, lineHeight = 19.sp),
                                color = AccentIvory,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ── Token Info + Word Count ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CosmicSpacing.Medium.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!isPremium) {
                    Text(
                        text = "$walletTokens credits · 30 per question",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelSecondary,
                    )
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }
                // Word count badge — only visible when the user types more than 200 words
                AnimatedVisibility(visible = showWordCount) {
                    Text(
                        text = "$wordCount / ${AskViewModel.FREE_WORD_LIMIT}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOverWordLimit) Color(0xFFFF453A) else AccentGold,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(6.dp))

            // ── Cooldown bar (free users only) ──
            AnimatedVisibility(visible = !isPremium && cooldownRemaining > 0) {
                val progress = cooldownRemaining.toFloat() / AskViewModel.COOLDOWN_SECONDS.toFloat()
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CosmicSpacing.Medium.dp)
                        .height(2.dp)
                        .clip(RoundedCornerShape(1.dp))
                        .background(SeparatorColor)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .background(AccentGold)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
            }

            // ── Input Box (iMessage Style) ──
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SystemDarkElevated)
                    .padding(horizontal = CosmicSpacing.Medium.dp)
                    .padding(top = 12.dp, bottom = 76.dp)
                    .navigationBarsPadding()
            ) {
                val shape = RoundedCornerShape(CosmicRadius.Full.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(SystemDarkGrouped)
                        .padding(start = 6.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // ── "?" prompt library (Nebula-style) ──
                    // Sits inside the input pill so it reads as part of composing a
                    // question, not as a separate navigation action.
                    val helpInteraction = remember { MutableInteractionSource() }
                    val isHelpPressed by helpInteraction.collectIsPressedAsState()
                    val helpScale by animateFloatAsState(
                        targetValue = if (isHelpPressed) 0.86f else 1f,
                        animationSpec = spring(dampingRatio = 0.5f, stiffness = 600f),
                        label = "helpScale"
                    )
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .scale(helpScale)
                            .clip(CircleShape)
                            .background(AccentBlue.copy(alpha = 0.16f))
                            .clickable(
                                interactionSource = helpInteraction,
                                indication = null,
                                role = Role.Button,
                                onClickLabel = "Browse suggested questions",
                            ) {
                                haptic.play(HapticFeedbackType.Medium)
                                keyboardController?.hide()
                                showSuggestedSheet = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "?",
                            style = MaterialTheme.typography.titleMedium,
                            color = AccentBlue,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    TextField(
                        value = inputQuery,
                        onValueChange = { inputQuery = it },
                        placeholder = {
                            Text(
                                text = "ask anything…",
                                style = OrbitaraRitual.copy(fontSize = 18.sp),
                                color = LabelTertiary
                            )
                        },
                        modifier = Modifier.weight(1f),
                        colors = TextFieldDefaults.colors(
                            focusedTextColor = LabelPrimary,
                            unfocusedTextColor = LabelPrimary,
                            cursorColor = AccentBlue,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                    )

                    val isInCooldown = !isPremium && cooldownRemaining > 0
                    val canSend = inputQuery.trim().isNotEmpty() &&
                            askState == AskState.IDLE &&
                            !isInCooldown &&
                            !isOverWordLimit

                    val sendInteraction = remember { MutableInteractionSource() }
                    val isSendPressed by sendInteraction.collectIsPressedAsState()

                    // The button pops slightly the moment it becomes sendable. That
                    // 1.0 -> 1.08 -> 1.0 bounce is what makes the field feel alive.
                    val sendScale by animateFloatAsState(
                        targetValue = when {
                            isSendPressed -> 0.88f
                            canSend -> 1f
                            else -> 0.92f
                        },
                        animationSpec = spring(dampingRatio = 0.5f, stiffness = 600f),
                        label = "sendScale"
                    )
                    val sendColor by animateColorAsState(
                        targetValue = when {
                            isInCooldown -> AccentGold.copy(alpha = 0.2f)
                            canSend -> AccentBlue
                            else -> SystemDarkGrouped
                        },
                        animationSpec = tween(220),
                        label = "sendColor"
                    )

                    AnimatedVisibility(
                        visible = inputQuery.isNotBlank(),
                        enter = scaleIn(
                            initialScale = 0.72f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = 520f),
                        ) + fadeIn(tween(120)),
                        exit = scaleOut(targetScale = 0.72f, animationSpec = tween(120)) +
                            fadeOut(tween(90)),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .scale(sendScale)
                                .clip(CircleShape)
                                .background(sendColor)
                                .clickable(
                                    enabled = canSend,
                                    interactionSource = sendInteraction,
                                    indication = null,
                                    role = Role.Button,
                                    onClickLabel = "Send message",
                                ) {
                                    haptic.play(HapticFeedbackType.Medium)
                                    submitQuestion(inputQuery)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = isInCooldown,
                                transitionSpec = {
                                    (slideInVertically { it / 2 } + fadeIn(tween(180))) togetherWith
                                        (slideOutVertically { -it / 2 } + fadeOut(tween(140)))
                                },
                                label = "sendIcon"
                            ) { cooling ->
                                if (cooling) {
                                    Text(
                                        text = "$cooldownRemaining",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = AccentGold,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Send message",
                                        tint = if (canSend) Color.White else LabelTertiary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        // ── Rate-limit snackbar ──
        AnimatedVisibility(
            visible = snackbarMessage != null,
            enter = slideInVertically { it / 3 } + fadeIn(tween(200)),
            exit = slideOutVertically { it / 3 } + fadeOut(tween(160)),
        ) {
            snackbarMessage?.let { msg ->
                LaunchedEffect(msg) {
                    delay(3_500L)
                    snackbarMessage = null
                }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 140.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SystemDarkElevated)
                        .border(0.5.dp, SeparatorColor, RoundedCornerShape(14.dp))
                        .clickable { snackbarMessage = null }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Timer,
                            contentDescription = null,
                            tint = AccentGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = LabelPrimary,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }

        if (showConsultationWizard) {
            ConsultationWizardDialog(
                userProfile = userProfile,
                onDismissRequest = { showConsultationWizard = false },
                onSendCompiledMessage = { compiledText ->
                    submitQuestion(compiledText)
                }
            )
        }
        // Nebula-style suggested questions overlay — triggered by the "?" button
        if (showSuggestedSheet) {
            SuggestedQuestionsSheet(
                userProfile = userProfile,
                selectedCategory = selectedCategory,
                onDismiss = { showSuggestedSheet = false },
                onSelect = { question ->
                    showSuggestedSheet = false
                    inputQuery = question
                }
            )
        }
    }
}

@Composable
private fun ProvocativeQuestionCloud(
    questions: List<ProvocativeQuestion>,
    onQuestion: (ProvocativeQuestion) -> Unit,
) {
    val tier = rememberEffectiveTier()
    val phase = if (tier.allowAmbientMotion) {
        val transition = rememberInfiniteTransition(label = "question_drift")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(14_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "question_drift_phase",
        )
    } else {
        null
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        questions.chunked(2).forEachIndexed { rowIndex, rowQuestions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                rowQuestions.forEachIndexed { columnIndex, question ->
                    val index = rowIndex * 2 + columnIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                // Reading the animation state in the layer block invalidates only
                                // this layer, not the question grid's composition or measurement.
                                translationY = phase?.value?.let {
                                    sin(it + index * 0.9f) * 3.5f
                                } ?: 0f
                            }
                            .heightIn(min = 52.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(SystemDarkElevated.copy(alpha = 0.72f))
                            .border(
                                0.5.dp,
                                AccentIvory.copy(alpha = 0.26f),
                                RoundedCornerShape(18.dp),
                            )
                            .clickable(
                                role = Role.Button,
                                onClick = { onQuestion(question) },
                            )
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = question.text,
                            style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 20.sp),
                            color = LabelPrimary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
                if (rowQuestions.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    // Bubble grows in from the send button side. Springs rather than tweens so a
    // fast typist sending several messages gets overlapping, natural motion.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 380f))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entrance.value.coerceIn(0f, 1f)
                scaleX = 0.88f + 0.12f * entrance.value
                scaleY = 0.88f + 0.12f * entrance.value
                // Anchor the scale to the bubble's own corner, not the row centre.
                transformOrigin = TransformOrigin(1f, 1f)
                translationY = (1f - entrance.value) * 16f
            },
        horizontalArrangement = Arrangement.End
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 340.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 22.dp,
                        topEnd = 22.dp,
                        bottomStart = 22.dp,
                        bottomEnd = 6.dp
                    )
                )
                .background(SystemDarkElevated)
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 16.sp,
                    lineHeight = 24.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = LabelPrimary
            )
        }
    }
}

@Composable
private fun CosmosBubble(
    msg: ChatMessage,
    openingBeat: Boolean,
    onComplete: () -> Unit,
    onShare: (String) -> Unit,
    onGetPro: () -> Unit = {},
    onTopUp: () -> Unit = {},
    onRetry: () -> Unit = {},
) {
    // The oracle's reply settles in rather than snapping — softer damping than the
    // user bubble so the answer feels like it is arriving, not being posted.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 260f))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entrance.value.coerceIn(0f, 1f)
                scaleX = 0.92f + 0.08f * entrance.value
                scaleY = 0.92f + 0.08f * entrance.value
                transformOrigin = TransformOrigin(0f, 1f)
                translationY = (1f - entrance.value) * 20f
            },
        horizontalArrangement = Arrangement.Start
    ) {
        when (msg.type) {
            // The COMPATIBILITY_CARD and NUMEROLOGY_CARD branches that used to be here are gone.
            //
            // Both were unreachable — a repo-wide search finds no code that ever sets those
            // message types — and both rendered hardcoded values: a fixed Scorpio/Cancer pairing
            // at "94%" with a written-out summary, and a fixed "Life Path 7". So they were a
            // loaded gun rather than a feature: the moment any future code set one of those
            // types, the user would have been shown a stranger's compatibility score or somebody
            // else's life path, in their own conversation, as a personalised card. Removing them
            // is what makes reaching for them a compile error instead of a silent fabrication.
            //
            // If these cards come back they belong here reading from CompatibilityEngine and the
            // numerology path respectively, with the values passed in on the message.
            MessageType.SYSTEM_NOTICE -> {
                SystemNoticeCard(
                    kind = msg.noticeKind ?: SystemNoticeKind.REQUEST_FAILED,
                    text = msg.text,
                    balance = msg.noticeBalance,
                    onGetPro = onGetPro,
                    onTopUp = onTopUp,
                    onRetry = onRetry,
                )
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth(0.96f)
                        .padding(start = 4.dp, end = 12.dp, top = 2.dp, bottom = 4.dp),
                ) {
                    val cleanText = remember(msg.text) {
                        msg.text.replace("**", "").replace("## ", "").replace("### ", "").trim()
                    }

                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(1.dp)
                            .background(AccentIvory.copy(alpha = 0.5f)),
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    Column {
                        if (msg.showTypewriter) {
                            TypewriterText(
                                text = cleanText,
                                style = if (openingBeat) {
                                    OrbitaraRitual.copy(fontSize = 20.sp, lineHeight = 27.sp)
                                } else {
                                    MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 16.sp,
                                        lineHeight = 26.sp,
                                        fontWeight = FontWeight.Normal,
                                    )
                                },
                                color = LabelPrimary,
                                onCompleted = onComplete,
                                // 10, paired with AskViewModel.MS_PER_WORD = 30 (TypewriterText
                                // waits charDelayMs * 3 per word). The two must stay in step or
                                // the next bubble lands on one still typing.
                                charDelayMs = 10L
                            )
                        } else {
                            Text(
                                text = cleanText,
                                style = if (openingBeat) {
                                    OrbitaraRitual.copy(fontSize = 20.sp, lineHeight = 27.sp)
                                } else {
                                    MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 16.sp,
                                        lineHeight = 26.sp,
                                        fontWeight = FontWeight.Normal,
                                    )
                                },
                                color = LabelPrimary
                            )
                        }

                        // Share button appears after typewriter completes
                        if (!msg.showTypewriter && msg.text.length > 100) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(CosmicRadius.Small.dp))
                                        .background(SystemDarkTertiary)
                                        .clickable { onShare(cleanText) }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Share,
                                            contentDescription = "Share",
                                            tint = AccentBlue,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Share",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = AccentBlue,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                }
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SuggestedQuestionsSheet(
    userProfile: UserProfile,
    selectedCategory: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    // One page of questions per category, in the reader's own words.
    //
    // These were chart-aware and unreadable: "What does my solar return chart say about this
    // year for me?", "How does my Expression number shape my personality?". Specific, yes, but
    // the specificity was in vocabulary the reader has to already own. The answers still do the
    // chart work — the *question* does not have to prove it, and a question that reads like an
    // exam paper is one nobody taps.
    //
    // Rewritten to the shape people actually search for: the life event first, plain words, and
    // short enough to read at a glance. The topics are the same.
    val questionsByCategory = remember {
        mapOf(
            "Numerology" to listOf(
                "What is my life path number?",
                "What does my birth date say about me?",
                "Which numbers are lucky for me?",
                "Which number should I avoid?",
                "What should I focus on this year?"
            ),
            "Tarot" to listOf(
                "What theme should I reflect on today?",
                "What am I not seeing clearly?",
                "What should I release?",
                "What supports my next step?",
                "Which lesson needs my attention?"
            ),
            "Past Life" to listOf(
                "Who was I in my past life?",
                "Why do I feel I have met someone before?",
                "What am I still carrying from my last life?",
                "Why do some fears feel so old?",
                "What gift did I bring into this life?"
            ),
            "Soul Themes" to listOf(
                "What do I really want in life?",
                "What keeps holding me back?",
                "What work would make me happy?",
                "Why do I feel something is missing?",
                "Which direction should I go now?"
            )
        )
    }

    // Active tab mirrors the current category; user can switch inside the sheet
    val tabs = listOf("Numerology", "Tarot", "Past Life", "Soul Themes")
    var activeTab by remember { mutableStateOf(selectedCategory.takeIf { it in tabs } ?: tabs.first()) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = SystemDarkElevated,
        dragHandle = { BottomSheetDefaults.DragHandle(color = LabelTertiary) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            // ── Header ────────────────────────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // "?" badge — same visual as the button that opened this sheet
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(AccentBlue.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "?",
                        color = AccentBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = "What would you like to explore?",
                        style = MaterialTheme.typography.titleMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap any question to ask it instantly",
                        style = MaterialTheme.typography.bodySmall,
                        color = LabelSecondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ── Category tabs (scrollable) ────────────────────────────────────
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEach { tab ->
                    val isActive = tab == activeTab
                    val tabBg by animateColorAsState(
                        if (isActive) AccentBlue else CardBackground,
                        animationSpec = tween(200),
                        label = "tabBg"
                    )
                    val tabText by animateColorAsState(
                        if (isActive) Color.White else LabelSecondary,
                        animationSpec = tween(200),
                        label = "tabText"
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(tabBg)
                            .clickable { activeTab = tab }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tab,
                            style = MaterialTheme.typography.labelMedium,
                            color = tabText,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.5.dp)
                    .padding(horizontal = 20.dp)
                    .background(SeparatorOpaque)
            )

            Spacer(modifier = Modifier.height(8.dp))

            // ── Question rows — staggered entrance ───────────────────────────
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInHorizontally { it / 6 }) togetherWith
                            (fadeOut(tween(160)) + slideOutHorizontally { -it / 6 })
                },
                label = "sheetCategory"
            ) { tab ->
                val qs = questionsByCategory[tab] ?: questionsByCategory.getValue(tabs.first())
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    qs.forEachIndexed { i, question ->
                        val entrance = remember { Animatable(0f) }
                        LaunchedEffect(question) {
                            delay(60L * i)
                            entrance.animateTo(1f, spring(dampingRatio = 0.75f, stiffness = 320f))
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    alpha = entrance.value
                                    translationX = (1f - entrance.value) * 32f
                                }
                                .clip(RoundedCornerShape(14.dp))
                                .background(CardBackground)
                                .clickable {
                                    onSelect(question)
                                    onDismiss()
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = question,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabelPrimary,
                                modifier = Modifier.weight(1f),
                                lineHeight = 20.sp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                tint = AccentBlue.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .size(16.dp)
                                    .graphicsLayer { rotationZ = 45f }   // → diagonal arrow
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/** How often the chat re-checks whether growing text has pushed past the fold. */
private const val FOLLOW_TICK_MS = 90L

/**
 * How close to the end counts as "the reader is following along".
 *
 * Measured in pixels of content still hidden below the viewport. A few pixels of slack matters
 * because the typewriter adds a word between one tick and the next, so a strict `== 0` test
 * would flicker in and out of "pinned" and the chat would follow only intermittently.
 */
private const val PINNED_SLACK_PX = 140

/**
 * True when the last item is the one on screen and its end is at or near the viewport end.
 *
 * The index check is the part that matters: if any item sits below the last visible one, the
 * reader has scrolled up through the history and must not be dragged back down, however close
 * to the bottom of the *current* item they happen to be.
 */
private fun LazyListState.isPinnedToBottom(): Boolean {
    val info = layoutInfo
    if (info.totalItemsCount == 0) return true
    val last = info.visibleItemsInfo.lastOrNull() ?: return true
    if (last.index < info.totalItemsCount - 1) return false
    return (last.offset + last.size - info.viewportEndOffset) <= PINNED_SLACK_PX
}

/**
 * Bring the very bottom of the last item into view.
 *
 * `animateScrollToItem` alone is not enough and is why the old behaviour looked broken on long
 * answers: it aligns an item's *top* with the viewport top, so for any bubble taller than the
 * screen the newest words — the ones being typed — stay below the fold no matter how many times
 * it is called. The overflow correction is the whole fix.
 *
 * Unanimated [scrollBy] rather than an animated scroll because this is called every
 * [FOLLOW_TICK_MS] while text is arriving. Each step is a word or two, so it already reads as
 * smooth motion, whereas overlapping animations fight each other and stutter.
 */
private suspend fun LazyListState.stickToBottom() {
    val target = layoutInfo.totalItemsCount - 1
    if (target < 0) return

    // Jump into range first if the tail is not on screen at all — after a category switch, or
    // when the reader taps back down from far up the history.
    if (layoutInfo.visibleItemsInfo.none { it.index == target }) {
        scrollToItem(target)
    }

    val info = layoutInfo
    val last = info.visibleItemsInfo.lastOrNull { it.index == target } ?: return
    val overflow = last.offset + last.size - info.viewportEndOffset
    if (overflow > 0) scrollBy(overflow.toFloat())
}
