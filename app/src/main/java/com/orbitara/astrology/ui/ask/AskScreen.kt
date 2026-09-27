package com.orbitara.astrology.ui.ask

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.viewmodel.compose.viewModel
import com.orbitara.astrology.data.*
import com.orbitara.astrology.data.PartnerManager
import com.orbitara.astrology.data.PartnerProfile
import com.orbitara.astrology.data.PartnerQuestionsPool
import com.orbitara.astrology.data.partner.YourPerson
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.R
import kotlin.math.abs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.Manifest
import androidx.compose.material.icons.filled.Mic
import com.orbitara.astrology.ui.components.CelestialVoiceRecordingSheet
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.GeneratingTokens
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Star
import com.orbitara.astrology.ui.components.AppleLargeTitle
import com.orbitara.astrology.ui.components.CosmicThinkingIndicator
import com.orbitara.astrology.ui.components.TypewriterText
import com.orbitara.astrology.ui.components.VideoBackground
import com.orbitara.astrology.utils.rememberEntranceProgress
import com.orbitara.astrology.utils.entrance
import com.orbitara.astrology.ui.components.glassmorphicBackground
import com.orbitara.astrology.ui.components.AnimatedCosmicAura
import com.orbitara.astrology.ui.components.ConnectingCosmicDust
import com.orbitara.astrology.ui.components.StarfieldBackground
import com.orbitara.astrology.ui.components.cosmicPressable
import com.orbitara.astrology.ui.components.iosPressable
import com.orbitara.astrology.ui.components.celestialBreathingBorder
import com.orbitara.astrology.utils.HapticFeedbackType
import com.orbitara.astrology.utils.rememberHapticFeedback
import com.orbitara.astrology.utils.LocalMotionPolicy
import com.orbitara.astrology.data.StreakManager
import com.orbitara.astrology.viewmodel.AskState
import com.orbitara.astrology.viewmodel.AskViewModel
import com.orbitara.astrology.viewmodel.ChatMessage
import com.orbitara.astrology.viewmodel.MessageType
import com.orbitara.astrology.viewmodel.ReadingBasis
import com.orbitara.astrology.viewmodel.SubmitValidation
import com.orbitara.astrology.viewmodel.SystemNoticeKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AskScreen(
    userProfile: UserProfile,
    onNavigateToOrba: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AskViewModel = viewModel()
) {
    val context = LocalContext.current
    val sign = userProfile.zodiacSign ?: zodiacSigns.first()
    val isPremium = SubscriptionManager.isPremiumUser.value
    val entrance = rememberEntranceProgress()
    var teaserCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var showConsultationWizard by rememberSaveable { mutableStateOf(false) }

    /**
     * Whether the "how your readings are made" sheet is open.
     *
     * Opened from the astrologer intro card in the empty state, and reachable from Profile
     * too, so the disclosure does not disappear the moment the reader sends a first message.
     */
    var showAstrologerDisclosure by rememberSaveable { mutableStateOf(false) }
    var showSuggestedSheet by rememberSaveable { mutableStateOf(false) }
    
    val questionsRemaining = SubscriptionManager.questionsRemaining.intValue
    val streakDays = StreakManager.streakState.collectAsState().value.currentStreak

    var showOutOfQuestionsSheet by rememberSaveable { mutableStateOf(false) }
    var snackbarMessage by remember { mutableStateOf<String?>(null) }
    var showVoiceRecordingSheet by rememberSaveable { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            showVoiceRecordingSheet = true
        } else {
            snackbarMessage = "Microphone permission is required to ask with your voice."
        }
    }

    // Deep Reading toggle defaults to OFF on every screen entry.
    LaunchedEffect(Unit) {
        SubscriptionManager.checkAndCreditDailyFreeQuestion(context)
        SubscriptionManager.setDeepAnalysisEnabled(false)
        viewModel.loadHistories(context)
    }
    
    var inputQuery by rememberSaveable { mutableStateOf("") }
    val chatState = rememberLazyListState()
    
    var isRefreshing by remember { mutableStateOf(false) }
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            kotlinx.coroutines.delay(1000)
            isRefreshing = false
        }
    }

    // ── Preset Question Pool for Auto-Suggest ──
    // When the user types 3+ characters, matching questions appear as tappable chips.
    // This dramatically reduces typing effort and guides users toward well-formed queries.
    val presetQuestions = remember {
        listOf(
            // Career & Finance
            "Do I have a successful career ahead?",
            "Do I need to change my job this year?",
            "Do I have wealth in my birth chart?",
            "Will I get promoted soon?",
            "Will I become rich and successful?",
            "When will I get a new job?",
            "Is business better for me or a job?",
            "What career suits me based on my chart?",
            "Will I face financial problems this year?",
            // Love & Relationships
            "Will I find true love soon?",
            "Will I get married this year?",
            "Is my partner the right one for me?",
            "Will my relationship last forever?",
            "Why do I keep attracting the wrong people?",
            "When will I meet my soulmate?",
            "Is there love in my birth chart?",
            "Will my ex come back to me?",
            // Health & Wellbeing
            "How is my health looking this year?",
            "Should I be worried about my health?",
            "What health issues should I watch out for?",
            // Spirituality & Karma
            "What is my life purpose and destiny?",
            "What karmic lessons am I repeating?",
            "What past life am I connected to?",
            "What is my soul urge number telling me?",
            "How can I improve my spiritual growth?",
            "What is blocking my spiritual progress?",
            // Future & Predictions
            "What will happen in the next 6 months?",
            "When will this difficult phase end?",
            "Is a major life change coming?",
            "Will I travel abroad soon?",
            "Will I relocate to a new city?",
            "Which year will be my luckiest?",
            "What does my future hold?",
            // Daily & General
            "How is today looking for me?",
            "What should I focus on today?",
            "What is my lucky number for today?",
            "Is today a good day for decisions?",
            "What energy is around me right now?",
            "How do current transits impact my life?",
            "What does my moon sign say about me?",
            "What is my rising sign personality?",
        )
    }

    // Filter preset questions based on user input (3+ chars, case-insensitive)
    val autoSuggestions = remember(inputQuery) {
        val trimmed = inputQuery.trim().lowercase()
        if (trimmed.length < 3) {
            emptyList()
        } else {
            // Split query into words and match questions that contain ALL typed words
            val queryWords = trimmed.split("\\s+".toRegex())
            presetQuestions.filter { question ->
                val lowerQ = question.lowercase()
                queryWords.all { word -> lowerQ.contains(word) }
            }.take(4) // Show at most 4 suggestions
        }
    }
    val coroutineScope = rememberCoroutineScope()
    val haptic = rememberHapticFeedback()
    val motionPolicy = LocalMotionPolicy.current
    
    val chatMessages by viewModel.messages.collectAsState()
    val askState by viewModel.askState.collectAsState()
    val selectedCategory by viewModel.selectedCategory.collectAsState()
    val cooldownRemaining by viewModel.cooldownRemaining.collectAsState()
    // "Not sure what to ask?" (the popup above the composer) and the full question library.
    var showNotSurePopup by rememberSaveable { mutableStateOf(false) }
    var libraryTopicName by rememberSaveable { mutableStateOf<String?>(null) }

    // Love reads both charts, so it needs "your person". When someone reaches for Love without
    // one, the editor opens and Love continues (with the question they tapped, if any) the
    // moment a person is saved.
    var awaitingPersonForLove by rememberSaveable { mutableStateOf(false) }
    var pendingLoveQuestion by rememberSaveable { mutableStateOf<String?>(null) }
    val yourPerson = YourPerson.current.value
    val personEditorOpen = YourPerson.editorOpen.value

    val hasActiveAskOverlay = showNotSurePopup ||
        showConsultationWizard ||
        showSuggestedSheet ||
        showOutOfQuestionsSheet ||
        showAstrologerDisclosure ||
        showVoiceRecordingSheet ||
        teaserCategory != null

    BackHandler(enabled = hasActiveAskOverlay) {
        when {
            showVoiceRecordingSheet -> showVoiceRecordingSheet = false
            showNotSurePopup -> showNotSurePopup = false
            showConsultationWizard -> showConsultationWizard = false
            showSuggestedSheet -> showSuggestedSheet = false
            showOutOfQuestionsSheet -> showOutOfQuestionsSheet = false
            showAstrologerDisclosure -> showAstrologerDisclosure = false
            teaserCategory != null -> teaserCategory = null
        }
    }


    // Word count — computed from input so it stays current without extra state
    val wordCount = remember(inputQuery) {
        inputQuery.trim().split("\\s+".toRegex()).filter { it.isNotEmpty() }.size
    }
    val showWordCount = !isPremium && wordCount > 200
    val isOverWordLimit = !isPremium && wordCount > AskViewModel.FREE_WORD_LIMIT

    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    val suggestedFollowUps = remember(chatMessages.size, askState, selectedCategory, sign.name, yourPerson) {
        if (chatMessages.isEmpty()) {
            val bankTopic = AskQuestionBank.topicForTab(selectedCategory)
            if (selectedCategory.equals("Love", ignoreCase = true) || selectedCategory.equals("Partner", ignoreCase = true)) {
                // Love's questions are about your person, by name. Without one, the empty state
                // above already asks for them; chips that are not questions would only be sent.
                if (yourPerson != null) {
                    AskQuestionBank.shuffled(AskQuestionBank.Topic.LOVE, yourPerson.name, 6)
                } else {
                    emptyList()
                }
            } else if (bankTopic != null && !(bankTopic.isPro && !isPremium)) {
                AskQuestionBank.shuffled(bankTopic, yourPerson?.name, 5)
            } else {
                val catEnum = QuickQuestionsPool.QuestionCategory.fromString(selectedCategory)
                if (catEnum != null) {
                    QuickQuestionsPool.getShuffledQuickQuestions(
                        userProfile = userProfile,
                        count = 5,
                        category = catEnum,
                        partnerName = yourPerson?.name
                    )
                } else {
                    QuickQuestionsPool.getShuffledQuickQuestions(userProfile = userProfile, count = 5, partnerName = yourPerson?.name)
                }
            }
        } else {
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
        }
    }

    fun submitQuestion(questionText: String) {
        if (questionText.trim().isEmpty() || askState != AskState.IDLE) return

        // Only unmistakable safety cases stop here. Nuanced questions continue to Orba so a
        // broad word such as "health" or "money" never blocks a genuine astrology question.
        if (viewModel.submitImmediateSafetyResponseIfNeeded(questionText)) {
            keyboardController?.hide()
            focusManager.clearFocus()
            inputQuery = ""
            return
        }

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

        // Read from the view model, not the composed value: a routed question switches the tab
        // and submits in the same frame, before this composition has seen the new category.
        val liveCategory = viewModel.selectedCategory.value
        val isLoveQuery = liveCategory.equals("Love", ignoreCase = true) ||
                          liveCategory.equals("Partner", ignoreCase = true) ||
                          liveCategory.equals("Compatibility", ignoreCase = true) ||
                          isLoveOrPartnerQuestion(questionText)
        if (isLoveQuery && YourPerson.current.value == null) {
            haptic.play(HapticFeedbackType.Medium)
            awaitingPersonForLove = true
            pendingLoveQuestion = questionText.trim()
            YourPerson.openEditor("love")
            return
        }

        // All categories are free to browse; tokens are checked on send
        if (!isPremium && questionsRemaining < 1) {
            AnalyticsManager.logInsufficientTokens(
                required = 1,
                available = questionsRemaining,
            )
            haptic.play(HapticFeedbackType.Warning)
            showOutOfQuestionsSheet = true
            return
        }

        AnalyticsManager.logQuestionAsked(liveCategory, questionText.length)

        UserManager.appendChatHistory(context, questionText)

        haptic.play(HapticFeedbackType.Medium)
        viewModel.submitQuestion(questionText, userProfile, context)
        inputQuery = ""

        // Scrolling is handled by the follow effect below, which reacts to the message landing
        // in the list. A second scroll here raced it: this one ran on a 100ms timer against a
        // list that had not been recomposed yet, so it either scrolled to the previous last
        // item or fought the effect that was already doing it properly.
    }

    /**
     * Opens Love, or asks for "your person" first when there is none yet. [question], if given,
     * is sent in Love once the person is saved.
     */
    fun openLove(question: String?) {
        if (YourPerson.current.value == null) {
            haptic.play(HapticFeedbackType.Medium)
            awaitingPersonForLove = true
            pendingLoveQuestion = question
            YourPerson.openEditor("love")
            return
        }
        viewModel.setCategory("Love")
        if (!question.isNullOrBlank()) submitQuestion(question)
    }

    /**
     * Every tapped question from the popup, the library and the chips comes through here:
     * switch to the tab its topic belongs to, then send it there.
     */
    fun askFromBank(question: String, topic: AskQuestionBank.Topic) {
        showNotSurePopup = false
        libraryTopicName = null
        if (topic.isPro && !isPremium) {
            SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy"))
            return
        }
        if (askState != AskState.IDLE) {
            snackbarMessage = "One moment. Let this answer finish first."
            return
        }
        if (topic == AskQuestionBank.Topic.LOVE) {
            openLove(question)
            return
        }
        viewModel.setCategory(topic.askCategory)
        submitQuestion(question)
    }

    // A person was saved while Love was waiting for one: carry on into Love.
    LaunchedEffect(yourPerson) {
        if (yourPerson != null && awaitingPersonForLove) {
            awaitingPersonForLove = false
            val pending = pendingLoveQuestion
            pendingLoveQuestion = null
            viewModel.setCategory("Love")
            if (!pending.isNullOrBlank()) submitQuestion(pending)
        }
    }

    // The editor was closed without saving anyone: forget the pending Love question.
    LaunchedEffect(personEditorOpen) {
        if (!personEditorOpen && awaitingPersonForLove && YourPerson.current.value == null) {
            // Give the save a frame to land before deciding nothing was saved.
            delay(300)
            if (YourPerson.current.value == null) {
                awaitingPersonForLove = false
                pendingLoveQuestion = null
            }
        }
    }

    // "Not sure what to ask?" appears on its own on the first Ask visit, then at most once in
    // any three hours. The short wait keeps a half-finished swipe past the Ask tab from counting
    // as a visit, and it stays away when a question is already on its way in.
    LaunchedEffect(Unit) {
        delay(700)
        val arrivingQuestion = SubscriptionManager.autoSubmitQuestion.value.isNotEmpty() ||
            SubscriptionManager.prefillQuestion.value.isNotEmpty()
        if (!arrivingQuestion && !hasActiveAskOverlay && !personEditorOpen &&
            viewModel.askState.value == AskState.IDLE && AskPromptSchedule.shouldShow(context)
        ) {
            AskPromptSchedule.markShown(context)
            keyboardController?.hide()
            showNotSurePopup = true
        }
    }

    LaunchedEffect(SubscriptionManager.autoSubmitQuestion.value, SubscriptionManager.autoCategory.value) {
        val autoCategory = AskQuestionBank.tabFor(SubscriptionManager.autoCategory.value)
        val autoQuery = SubscriptionManager.autoSubmitQuestion.value
        
        if (autoCategory.isNotEmpty()) {
            val premiumCategories = emptySet<String>()
            val isLocked = !isPremium && premiumCategories.contains(autoCategory)
            
            if (isLocked) {
                    viewModel.setCategory("Astrology") // fallback, shouldn't happen with unlocked UI but keep safe
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate(autoCategory))
            } else if (autoCategory == "Intimacy" && !isPremium) {
                SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy"))
            } else if (autoCategory == "Love") {
                openLove(autoQuery.ifEmpty { null })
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



    val isDarkAsk = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
    Box(modifier = modifier.fillMaxSize().background(if (!isDarkAsk) OrbitaraTheme.colors.canvas else Color.Transparent)) {
        // The swan, centred where the conversation starts; faint so bubbles stay the subject.
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.CYGNUS,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.Center,
            intensity = 0.75f,
        )
        val isKeyboardOpen = WindowInsets.isImeVisible

        com.orbitara.astrology.ui.components.OrbitaraPullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { isRefreshing = true },
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding(),
            ) {
            // ── Top Header Actions Cluster ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .entrance(0, entrance)
                    .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val isPremiumUser = com.orbitara.astrology.data.SubscriptionManager.isPremiumUser.value
                val isDeepActive = com.orbitara.astrology.data.SubscriptionManager.isDeepAnalysisActive

                // Left side: Pro Member indicator (if active) or subtle brand tag
                if (isPremiumUser) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(AccentGold.copy(alpha = 0.12f))
                            .border(0.5.dp, AccentGold.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Verified, contentDescription = null, tint = AccentGold, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "PRO MEMBER",
                                style = MaterialTheme.typography.labelSmall,
                                color = AccentGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 0.5.sp
                            )
                        }
                    }
                } else {
                    Spacer(modifier = Modifier.width(1.dp))
                }

                // Right side: Deep Reading toggle + Questions pill
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Deep Reading toggle — tappable: free → paywall, pro → toggle deep mode
                    val deepToggleBg by animateColorAsState(
                        targetValue = when {
                            isDeepActive -> AccentGold.copy(alpha = 0.18f)
                            isPremiumUser -> SystemDarkElevated
                            else -> SystemDarkElevated
                        },
                        animationSpec = tween(220),
                        label = "deepBg"
                    )
                    val deepToggleBorder by animateColorAsState(
                        targetValue = when {
                            isDeepActive -> AccentGold.copy(alpha = 0.6f)
                            isPremiumUser -> AccentGold.copy(alpha = 0.25f)
                            else -> GlassThin
                        },
                        animationSpec = tween(220),
                        label = "deepBorder"
                    )
                    val deepToggleTint by animateColorAsState(
                        targetValue = when {
                            isDeepActive -> AccentGold
                            isPremiumUser -> AccentGold.copy(alpha = 0.6f)
                            else -> LabelSecondary
                        },
                        animationSpec = tween(220),
                        label = "deepTint"
                    )

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(deepToggleBg)
                            .border(0.5.dp, deepToggleBorder, RoundedCornerShape(14.dp))
                            .iosPressable(hapticType = HapticFeedbackType.Selection) {
                                if (!isPremiumUser) {
                                    SubscriptionManager.showPaywall(
                                        com.orbitara.astrology.data.PaywallContext.FeatureGate("Deep Reading")
                                    )
                                } else {
                                    SubscriptionManager.setDeepAnalysisEnabled(!isDeepActive)
                                }
                            }
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                when {
                                    isDeepActive -> Icons.Rounded.Verified
                                    isPremiumUser -> Icons.Rounded.Psychology
                                    else -> Icons.Filled.Lock
                                },
                                contentDescription = null,
                                tint = deepToggleTint,
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                // One label in every state, deliberately. The icon already
                                // carries the state (lock / brain / verified); repeating it in
                                // words would make the pill wider without saying more, and the
                                // label's job is to name the feature the paywall is gating.
                                text = "Deep Reading",
                                style = MaterialTheme.typography.labelSmall,
                                color = deepToggleTint,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp
                            )
                        }
                    }

                    // Removed questions pill — free users are pushed to Pro, no wallet or credits exist.
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // ── Large Title & Category Tabs ──
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .entrance(1, entrance)
            ) {
                AppleLargeTitle(
                    title = "Orbitara Astrologer",
                    subtitle = "${sign.symbol} ${sign.name} Sun",
                    serifTitle = true,
                    modifier = Modifier.padding(horizontal = CosmicSpacing.Medium.dp)
                )

                // ── Category Tabs ──
                // The same names the question bank routes to, and the `category` sent to /ask.
                val categories = AskQuestionBank.askTabs
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                categories.forEach { category ->
                    val isSelected = category == selectedCategory
                    val animatedBgColor by animateColorAsState(if (isSelected) AccentGold.copy(alpha = 0.16f) else SystemDarkElevated)
                    val animatedTextColor by animateColorAsState(if (isSelected) AccentIvory else LabelSecondary)
                    
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                            .background(animatedBgColor)
                            .border(
                                width = if (isSelected) 1.dp else 0.5.dp,
                                color = if (isSelected) AccentGold else SeparatorColor,
                                shape = RoundedCornerShape(CosmicRadius.Large.dp)
                            )
                            .cosmicPressable {
                                if (category == "Love") {
                                    openLove(null)
                                    return@cosmicPressable
                                }
                                if (category == "Intimacy" && !isPremium) {
                                    SubscriptionManager.showPaywall(
                                        com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy")
                                    )
                                    return@cosmicPressable
                                }
                                viewModel.setCategory(category)
                            }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = category,
                                style = MaterialTheme.typography.labelMedium,
                                color = animatedTextColor,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }

                // Dedicated Partner Pill — Tapping allows changing/updating your person anytime
                if (yourPerson != null) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(CosmicRadius.Large.dp))
                            .border(
                                width = 0.8.dp,
                                color = OrbitaraTheme.colors.accentGold.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(CosmicRadius.Large.dp)
                            )
                            .cosmicPressable {
                                haptic.play(HapticFeedbackType.Selection)
                                YourPerson.openEditor()
                            }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = OrbitaraTheme.colors.accentGold,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = AskQuestionBank.firstName(yourPerson.name).orEmpty(),
                                style = MaterialTheme.typography.labelMedium,
                                color = OrbitaraTheme.colors.textPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Change person",
                                tint = LabelSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
            }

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
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                // The notice line that used to sit here is gone at the
                                // product owner's direction. The disclosure now lives in one
                                // place — Profile › Accuracy & Method — and the assistant
                                // still answers honestly if a reader asks outright, per
                                // AstrologerPersona.DIRECT_IDENTITY_RULE.
                                // Greet the user by name like Nebula does — it makes the
                                // empty state feel personal rather than generic.
                            if (selectedCategory == "Love" && yourPerson == null) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "WHO'S ON YOUR MIND?",
                                    style = OrbitaraEyebrow,
                                    color = OrbitaraTheme.colors.accentGold,
                                    fontSize = 12.sp,
                                    letterSpacing = 2.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "Your Person",
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontFamily = OrbitaraSerifFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 24.sp,
                                        color = LabelPrimary
                                    ),
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Love questions read both your charts. Tell us who they are and we'll keep them close.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = LabelSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                    lineHeight = 22.sp
                                )
                                Spacer(modifier = Modifier.height(24.dp))
                                com.orbitara.astrology.ui.home.today.TodayPrimaryPill(
                                    text = "Add your person",
                                    onClick = { openLove(null) },
                                )
                            } else {
                                // ── Canvas Natal Chart Wheel ──
                                // A minimal, slowly rotating zodiac wheel
                                // Pure astrology visual — no dots, no emojis, no AI feel
                                val isDarkChart = OrbitaraTheme.colors.isDark
                                val chartGold = OrbitaraTheme.colors.accentGold

                                val wheelTransition = rememberInfiniteTransition(label = "wheel")
                                val wheelAngle by wheelTransition.animateFloat(
                                    initialValue = 0f,
                                    targetValue = 360f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(90_000, easing = LinearEasing),
                                        repeatMode = RepeatMode.Restart
                                    ),
                                    label = "wheelAngle"
                                )

                                Canvas(
                                    modifier = Modifier
                                        .size(160.dp)
                                        .graphicsLayer { rotationZ = wheelAngle }
                                ) {
                                    val center = Offset(size.width / 2f, size.height / 2f)
                                    val outerR = size.minDimension / 2f * 0.92f
                                    val innerR = outerR * 0.72f
                                    val coreR = outerR * 0.22f

                                    // Outer circle
                                    drawCircle(
                                        color = chartGold.copy(alpha = 0.25f),
                                        radius = outerR,
                                        center = center,
                                        style = Stroke(width = 1.2f)
                                    )
                                    // Inner circle
                                    drawCircle(
                                        color = chartGold.copy(alpha = 0.18f),
                                        radius = innerR,
                                        center = center,
                                        style = Stroke(width = 0.8f)
                                    )
                                    // Core dot
                                    drawCircle(
                                        color = chartGold.copy(alpha = 0.12f),
                                        radius = coreR,
                                        center = center,
                                    )

                                    // 12 house lines radiating from inner to outer ring
                                    for (i in 0 until 12) {
                                        val angle = Math.toRadians((i * 30.0)).toFloat()
                                        val startX = center.x + innerR * kotlin.math.cos(angle)
                                        val startY = center.y + innerR * kotlin.math.sin(angle)
                                        val endX = center.x + outerR * kotlin.math.cos(angle)
                                        val endY = center.y + outerR * kotlin.math.sin(angle)

                                        drawLine(
                                            color = chartGold.copy(alpha = if (i % 3 == 0) 0.30f else 0.12f),
                                            start = Offset(startX, startY),
                                            end = Offset(endX, endY),
                                            strokeWidth = if (i % 3 == 0) 1.2f else 0.6f
                                        )

                                        // Small cusp dot at the outer end of each house line
                                        if (i % 3 == 0) {
                                            drawCircle(
                                                color = chartGold.copy(alpha = 0.40f),
                                                radius = 2.5f,
                                                center = Offset(endX, endY)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(20.dp))
                                val firstName = userProfile.name.trim().split(" ").firstOrNull().orEmpty()
                                val greeting = if (firstName.isNotEmpty())
                                    "Hey $firstName, your chart is open. What\u2019s on your mind?"
                                else
                                    "Your chart is open. What\u2019s on your mind?"

                                // Breathing alpha pulse on the greeting for a living feel
                                val greetingPulse = rememberInfiniteTransition(label = "greetPulse")
                                val greetingAlpha by greetingPulse.animateFloat(
                                    initialValue = 0.75f,
                                    targetValue = 1f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(2200, easing = FastOutSlowInEasing),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "greetAlpha"
                                )

                                Text(
                                    text = greeting,
                                    style = androidx.compose.ui.text.TextStyle(
                                        fontFamily = OrbitaraSerifFamily,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 22.sp,
                                        color = LabelPrimary
                                    ),
                                    textAlign = TextAlign.Center,
                                    lineHeight = 30.sp,
                                    modifier = Modifier.graphicsLayer { alpha = greetingAlpha }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Ask about your chart, transits, love, career — anything.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LabelSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                    lineHeight = 18.sp
                                )

                                Spacer(modifier = Modifier.height(24.dp))

                                Button(
                                    onClick = {
                                        haptic.play(HapticFeedbackType.Medium)
                                        showConsultationWizard = true
                                    },
                                    shape = RoundedCornerShape(24.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue),
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Explore,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Not sure what to ask?",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = chatMessages,
                    key = { _, msg -> msg.id },
                    contentType = { _, msg -> msg.sender }
                ) { _, msg ->
                    if (msg.sender == "user") {
                        UserBubble(text = msg.text)
                    } else {
                        CosmosBubble(
                            msg = msg,
                            // Every reading that has a basis shows it.
                            //
                            // This was `index % 3 == 0`, which surfaced the receipt on one message
                            // in three. The intent was declutter, and the cost was the product's
                            // single strongest differentiator being invisible two-thirds of the
                            // time — a reader could hold an entire conversation and conclude the
                            // app generalises like every other one, because the evidence for the
                            // opposite was suppressed on the messages they happened to read.
                            //
                            // Showing it always is affordable because the card is already quiet:
                            // collapsed it is one 10dp row of eyebrow text with a chevron, and it
                            // renders only when the reading actually returned evidence
                            // (`msg.readingBasis != null`), so casual conversational turns — which
                            // the prompt instructs to omit `basis` — stay clean on their own.
                            //
                            // Provenance is the brand (see BRAND.md §2). It cannot be rationed.
                            showReadingBasis = true,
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
                                SubscriptionManager.showPaywall(PaywallContext.AskLimit)
                            },
                            onRetry = {
                                viewModel.retryLastQuestion(userProfile, context)
                            },
                            onShare = { body, provenance ->
                                haptic.play(HapticFeedbackType.Medium)
                                com.orbitara.astrology.utils.ShareUtils.shareReading(
                                    context = context,
                                    title = selectedCategory,
                                    body = body,
                                    userName = userProfile.name,
                                    provenance = provenance,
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

            // Auto-scroll chat to latest message when keyboard opens
            LaunchedEffect(isKeyboardOpen) {
                if (isKeyboardOpen && chatMessages.isNotEmpty()) {
                    delay(100)
                    chatState.animateScrollToItem((chatMessages.size - 1).coerceAtLeast(0))
                }
            }

            // ── Suggested Follow-up chips (shown when keyboard is closed) ──
            if (!isKeyboardOpen && suggestedFollowUps.isNotEmpty() && askState == AskState.IDLE) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    suggestedFollowUps.forEachIndexed { index, suggestion ->
                        // Staggered entrance: each chip slides up with increasing delay
                        val chipDelay = 60L * index
                        val chipEntrance = remember { Animatable(0f) }
                        LaunchedEffect(suggestion) {
                            delay(chipDelay)
                            chipEntrance.animateTo(
                                1f,
                                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 400f)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .graphicsLayer {
                                    alpha = chipEntrance.value
                                    translationY = (1f - chipEntrance.value) * 12f
                                }
                                .clip(RoundedCornerShape(20.dp))
                                .glassmorphicBackground(
                                    tint = if (OrbitaraTheme.colors.isDark) Color(0x40000000) else Color(0x33FFFFFF),
                                    grainAlpha = 0.05f
                                )
                                .border(0.7.dp, OrbitaraTheme.colors.accentGold.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                                .iosPressable(hapticType = HapticFeedbackType.Light) {
                                    submitQuestion(suggestion)
                                }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.labelSmall,
                                color = OrbitaraTheme.colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // ── Countdown Banner when out of free questions ──
            if (!isPremium && questionsRemaining < 1) {
                DailyQuestionCountdownBanner(
                    onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        showOutOfQuestionsSheet = true
                    }
                )
            }

            // ── Word Count & Low-Credit Indicator (only when relevant) ──
            if (showWordCount || (!isPremium && questionsRemaining in 1..3)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showWordCount) {
                        Text(
                            text = "$wordCount / ${AskViewModel.FREE_WORD_LIMIT}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOverWordLimit) Color(0xFFFF453A) else AccentGold,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (!isPremium && questionsRemaining in 1..3) {
                        Text(
                            text = "$questionsRemaining questions left",
                            style = MaterialTheme.typography.labelSmall,
                            color = LabelSecondary
                        )
                    }
                }
            }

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
                Spacer(modifier = Modifier.height(2.dp))
            }

            // ── Auto-Suggest Chips (shown while typing 3+ chars) ──
            AnimatedVisibility(
                visible = autoSuggestions.isNotEmpty() && isKeyboardOpen,
                enter = expandVertically() + fadeIn(tween(180)),
                exit = shrinkVertically() + fadeOut(tween(140)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SystemDarkElevated.copy(alpha = 0.95f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    autoSuggestions.forEach { suggestion ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SystemDarkGrouped)
                                .iosPressable(hapticType = HapticFeedbackType.Light) {
                                    inputQuery = suggestion
                                    submitQuestion(suggestion)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = suggestion,
                                style = MaterialTheme.typography.bodyMedium,
                                color = LabelPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            // ── Input Box (Comfortably Floating with Generous Air Gap Above BottomNavBar) ──
            val isDarkInput = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
            val inputPillBg = if (isDarkInput) Color(0xF2161622) else Color(0xFAFDFBF7)
            val inputPillBorder = if (isDarkInput) Color(0xFF2E2E3E) else Color(0xFFD6CEBF)
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    // Generous 16dp clearance above the 70dp BottomNavBar dock
                    .padding(top = 4.dp, bottom = if (isKeyboardOpen) 10.dp else (navBarBottom + 86.dp)),
                contentAlignment = Alignment.Center
            ) {
                val shape = RoundedCornerShape(26.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 540.dp)
                        .defaultMinSize(minHeight = 52.dp)
                        .clip(shape)
                        .background(inputPillBg)
                        .border(1.dp, inputPillBorder, shape)
                        .padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // ── Suggested prompt library trigger ──
                    val helpInteraction = remember { MutableInteractionSource() }
                    val isHelpPressed by helpInteraction.collectIsPressedAsState()
                    val helpScale by animateFloatAsState(
                        targetValue = if (isHelpPressed) 0.86f else 1f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 600f),
                        label = "helpScale"
                    )
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .graphicsLayer {
                                scaleX = helpScale
                                scaleY = helpScale
                            }
                            .clip(CircleShape)
                            .border(0.8.dp, OrbitaraTheme.colors.accentGold.copy(alpha = 0.55f), CircleShape)
                            .clickable(
                                interactionSource = helpInteraction,
                                indication = null,
                                onClickLabel = "Question ideas"
                            ) {
                                haptic.play(HapticFeedbackType.Light)
                                keyboardController?.hide()
                                focusManager.clearFocus()
                                showNotSurePopup = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "?",
                            style = TextStyle(
                                color = OrbitaraTheme.colors.accentGold,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = OrbitaraSerifFamily,
                            )
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    val isInCooldown = !isPremium && cooldownRemaining > 0
                    val canSend = inputQuery.trim().isNotEmpty() &&
                            askState == AskState.IDLE &&
                            !isInCooldown &&
                            !isOverWordLimit

                    // ── Modern, spacious text input with zero clipping ──
                    BasicTextField(
                        value = inputQuery,
                        onValueChange = { inputQuery = it },
                        textStyle = TextStyle(
                            color = LabelPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Normal,
                            fontFamily = OrbitaraSansFamily,
                            lineHeight = 21.sp,
                        ),
                        cursorBrush = SolidColor(AccentGold),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = if (canSend) ImeAction.Send else ImeAction.Default
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (canSend) submitQuestion(inputQuery)
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (inputQuery.isEmpty()) {
                                    val firstName = userProfile.name.trim().split(" ").firstOrNull().orEmpty()
                                    Text(
                                        text = if (firstName.isNotEmpty())
                                            "Ask me anything, $firstName..."
                                        else
                                            "Ask me anything...",
                                        style = TextStyle(
                                            color = LabelTertiary,
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Normal,
                                            fontFamily = OrbitaraSansFamily,
                                            lineHeight = 21.sp,
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    // ── Celestial Voice Recording Button ──
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(
                                if (isDarkInput) Color(0xFF242232) else Color(0xFFECE5D8)
                            )
                            .border(
                                1.dp,
                                if (isDarkInput) AccentGold.copy(alpha = 0.35f) else Color(0xFFCBB892),
                                CircleShape
                            )
                            .cosmicPressable(
                                hapticType = HapticFeedbackType.Light
                            ) {
                                val hasRecordPermission = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED

                                if (hasRecordPermission) {
                                    showVoiceRecordingSheet = true
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice input",
                            tint = AccentGold,
                            modifier = Modifier.size(19.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    val sendInteraction = remember { MutableInteractionSource() }
                    val isSendPressed by sendInteraction.collectIsPressedAsState()

                    val sendScale by animateFloatAsState(
                        targetValue = when {
                            isSendPressed -> 0.88f
                            canSend -> 1f
                            else -> 0.94f
                        },
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 600f),
                        label = "sendScale"
                    )
                    val sendColor by animateColorAsState(
                        targetValue = when {
                            isInCooldown -> StardustGold.copy(alpha = 0.2f)
                            canSend -> StardustGold
                            else -> if (isDarkInput) Color(0xFF222230) else Color(0xFFE2DDD2)
                        },
                        animationSpec = tween(220),
                        label = "sendColor"
                    )

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .graphicsLayer {
                                scaleX = sendScale
                                scaleY = sendScale
                            }
                            .clip(CircleShape)
                            .background(sendColor)
                            .cosmicPressable(
                                enabled = canSend,
                                hapticType = HapticFeedbackType.Medium
                            ) {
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
                                    color = StardustGold,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Send",
                                    tint = if (canSend) SystemDarkBackground else LabelTertiary,
                                    modifier = Modifier.size(18.dp)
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

        teaserCategory?.let { category ->
            com.orbitara.astrology.ui.components.PremiumCategoryTeaserDialog(
                categoryName = category,
                userName = userProfile.name,
                onDismissRequest = { teaserCategory = null },
                onUnlockClicked = {
                    teaserCategory = null
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate(category))
                }
            )
        }
        if (showAstrologerDisclosure) {
            com.orbitara.astrology.ui.components.AstrologerDisclosureSheet(
                onDismiss = { showAstrologerDisclosure = false }
            )
        }

        if (showOutOfQuestionsSheet) {
            DailyQuestionDepletedSheet(
                onDismiss = { showOutOfQuestionsSheet = false },
                onUpgradePro = {
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.AskLimit)
                }
            )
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

        // ── "Not sure what to ask?" and the question library ──
        val popupBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 86.dp + 70.dp
        AskNotSurePopup(
            visible = showNotSurePopup,
            personName = yourPerson?.name,
            isPremium = isPremium,
            initialTopic = AskQuestionBank.topicForTab(selectedCategory),
            bottomPadding = popupBottom,
            onDismiss = { showNotSurePopup = false },
            onPick = { question, topic -> askFromBank(question, topic) },
            onMore = { topic ->
                showNotSurePopup = false
                libraryTopicName = topic.name
            },
        )

        libraryTopicName?.let { topicName ->
            val topic = AskQuestionBank.Topic.entries.firstOrNull { it.name == topicName }
                ?: AskQuestionBank.Topic.LOVE
            AskQuestionLibrary(
                personName = yourPerson?.name,
                isPremium = isPremium,
                initialTopic = topic,
                onDismiss = { libraryTopicName = null },
                onPick = { question, picked -> askFromBank(question, picked) },
                onLockedTopic = {
                    // Close the library first: it is its own window and would cover the paywall.
                    libraryTopicName = null
                    SubscriptionManager.showPaywall(
                        com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy")
                    )
                },
            )
        }

        if (showVoiceRecordingSheet) {
            CelestialVoiceRecordingSheet(
                onTranscriptionComplete = { transcribed ->
                    showVoiceRecordingSheet = false
                    inputQuery = transcribed
                    if (transcribed.isNotBlank() && askState == AskState.IDLE && !isOverWordLimit) {
                        submitQuestion(transcribed)
                    }
                },
                onDismiss = {
                    showVoiceRecordingSheet = false
                }
            )
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.End
    ) {
        val isDarkUser = com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark
        val userBubbleBrush_start = if (isDarkUser) Color(0xFF271F32) else Color(0xFFF1ECE1)
        val userBubbleBrush_end = if (isDarkUser) Color(0xFF161220) else Color(0xFFE8E2D5)
        val userBorderColor = if (isDarkUser) AccentGold.copy(alpha = 0.35f) else Color(0xFF9A7B38).copy(alpha = 0.35f)

        Box(
            modifier = Modifier
                .graphicsLayer {
                    alpha = entrance.value.coerceIn(0f, 1f)
                    translationY = (1f - entrance.value) * 16f
                    transformOrigin = TransformOrigin(1f, 1f)
                }
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            userBubbleBrush_start,
                            userBubbleBrush_end
                        )
                    )
                )
                .border(
                    0.5.dp,
                    userBorderColor,
                    RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp)
                )
                .padding(horizontal = 16.dp, vertical = 11.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
                color = LabelPrimary,
                textAlign = TextAlign.Start
            )
        }
    }
}

@Composable
private fun CosmosBubble(
    msg: ChatMessage,
    showReadingBasis: Boolean = true,
    onComplete: () -> Unit,
    onShare: (String, List<String>) -> Unit,
    onGetPro: () -> Unit = {},
    onTopUp: () -> Unit = {},
    onRetry: () -> Unit = {},
) {
    // The oracle's reply settles in rather than snapping — softer damping than the
    // user bubble so the answer feels like it is arriving, not being posted.
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        entrance.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 260f))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = entrance.value.coerceIn(0f, 1f)
                transformOrigin = TransformOrigin(0f, 1f)
                translationY = (1f - entrance.value) * 20f
            },
        horizontalArrangement = Arrangement.Start
    ) {
        when (msg.type) {
            MessageType.SYSTEM_NOTICE -> {
                SystemNoticeCard(
                    kind = msg.noticeKind ?: SystemNoticeKind.REQUEST_FAILED,
                    text = msg.text,
                    balance = msg.noticeBalance,
                    onGetPro = onGetPro,
                    onTopUp = onTopUp,
                    onRetry = onRetry,
                    titleOverride = msg.noticeTitle,
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    // ── Gold accent line on the left edge ──
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .width(3.dp)
                            .matchParentSize()
                            .clip(RoundedCornerShape(2.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        AccentGold.copy(alpha = 0.6f),
                                        AccentGold.copy(alpha = 0.15f),
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 8.dp)
                            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp))
                            .background(
                                if (com.orbitara.astrology.theme.OrbitaraTheme.colors.isDark)
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0xFF1A1726),
                                            SystemDarkGrouped
                                        )
                                    )
                                else
                                    Brush.verticalGradient(
                                        listOf(
                                            Color(0xFFFAF7F0),
                                            Color(0xFFF5F0E6)
                                        )
                                    )
                            )
                            .border(0.5.dp, SeparatorColor, RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 18.dp))
                            .padding(18.dp)
                    ) {
                    Column {
                        val cleanText = remember(msg.text) {
                            msg.text.replace("**", "").replace("## ", "").replace("### ", "").trim()
                        }

                        if (msg.showTypewriter) {
                            TypewriterText(
                                text = cleanText,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontFamily = OrbitaraSerifFamily,
                                    fontSize = 18.sp,
                                    lineHeight = 26.sp,
                                ),
                                color = LabelPrimary,
                                onCompleted = { onComplete() }
                            )
                        } else {
                            Text(
                                text = cleanText,
                                style = androidx.compose.ui.text.TextStyle(
                                    fontFamily = OrbitaraSerifFamily,
                                    fontSize = 18.sp,
                                    lineHeight = 26.sp,
                                ),
                                color = LabelPrimary
                            )
                        }

                        // Spoken voice playback and Share button appear after typewriter completes
                        if (!msg.showTypewriter && msg.text.length > 30) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SHARE",
                                    style = OrbitaraEyebrow,
                                    color = AccentGold,
                                    // The evidence *titles* travel with the share, not the
                                    // full detail lines: titles are capped at 24 characters
                                    // by the metadata contract, so three of them read as a
                                    // clean list of placements on the card, whereas the
                                    // detail strings would each be truncated mid-sentence.
                                    // Empty when the reading had no basis — casual replies
                                    // share as plain text, with no receipt to imply one.
                                    modifier = Modifier.iosPressable(hapticType = HapticFeedbackType.Selection) {
                                        onShare(
                                            cleanText,
                                            msg.readingBasis?.evidence?.map { it.title }.orEmpty(),
                                        )
                                    }
                                )

                                com.orbitara.astrology.ui.components.CelestialVoiceButton(
                                    textToSpeak = cleanText,
                                    utteranceId = "chat_${msg.id}",
                                    size = 32.dp
                                )
                            }
                        }

                        if (!msg.showTypewriter && msg.readingBasis != null && showReadingBasis) {
                            Spacer(modifier = Modifier.height(12.dp))
                            ReadingBasisCard(msg.readingBasis)
                        }
                    }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadingBasisCard(
    basis: ReadingBasis,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val haptic = rememberHapticFeedback()
    val context = androidx.compose.ui.platform.LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(OrbitaraTheme.colors.cardElevated.copy(alpha = 0.85f))
            .border(0.6.dp, OrbitaraTheme.colors.separator, RoundedCornerShape(14.dp)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .iosPressable(hapticType = HapticFeedbackType.Selection) {
                    expanded = !expanded
                }
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = if (basis.personalised) AccentTeal else OrbitaraTheme.colors.accentGold,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "READING BASIS",
                    style = OrbitaraEyebrow.copy(
                        letterSpacing = 1.2.sp,
                        color = OrbitaraTheme.colors.accentGold
                    ),
                )
                Text(
                    text = basis.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = OrbitaraTheme.colors.textPrimary,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Icon(
                imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = if (expanded) "Hide reading evidence" else "Show reading evidence",
                tint = OrbitaraTheme.colors.textSecondary,
                modifier = Modifier.size(20.dp),
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(OrbitaraTheme.colors.separator),
                )
                basis.evidence.forEach { item ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = item.title.uppercase(),
                            style = OrbitaraEyebrow,
                            color = OrbitaraTheme.colors.textSecondary.copy(alpha = 0.7f),
                        )
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = OrbitaraTheme.colors.textSecondary,
                            lineHeight = 18.sp,
                        )
                    }
                }
                basis.limitation?.let { limitation ->
                    Text(
                        text = limitation,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (basis.personalised) OrbitaraTheme.colors.textSecondary.copy(alpha = 0.6f) else OrbitaraTheme.colors.accentGold,
                        lineHeight = 16.sp,
                    )
                }

                // ── Astronomical Verification & Share Provenance Action ──
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(OrbitaraTheme.colors.cardElevated)
                        .border(0.6.dp, OrbitaraTheme.colors.accentGold.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                        .clickable {
                            haptic.play(HapticFeedbackType.Light)
                            val shareText = buildString {
                                appendLine("ORBITARA · READING BASIS")
                                appendLine("Basis: ${basis.label}")
                                basis.evidence.forEach { ev ->
                                    appendLine("• ${ev.title}: ${ev.detail}")
                                }
                                basis.limitation?.let { appendLine("Limitation: $it") }
                                appendLine("\nVerified via Swiss Ephemeris DE441 (Orbitara)")
                            }
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(android.content.Intent.EXTRA_SUBJECT, "Orbitara Reading")
                                putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(android.content.Intent.createChooser(intent, "Share reading basis"))
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share",
                        tint = OrbitaraTheme.colors.accentGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "SHARE PROVENANCE",
                        style = OrbitaraEyebrow.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.1.sp,
                            color = OrbitaraTheme.colors.accentGold
                        )
                    )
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
    val sign = userProfile.zodiacSign?.name ?: "your sign"
    val name = userProfile.name.split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Seeker"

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
    val questionsByCategory = remember(sign, name) {
        mapOf(
            "Astrology" to listOf(
                "Which planet is affecting me most right now?",
                "What is my biggest strength as a $sign?",
                "What lesson am I being taught this year?",
                "Why does everything feel slow at the moment?",
                "What should I focus on this month?"
            ),
            "Future" to listOf(
                "What is coming in the next 6 months?",
                "When will my hard time end?",
                "Which year will be my best year?",
                "When will my money situation improve?",
                "What big change should I get ready for?"
            ),
            "Compatibility" to listOf(
                "When will I get married?",
                "What will my life partner be like?",
                "Which signs are a good match for $sign?",
                "Why do I keep meeting the wrong people?",
                "Will my current relationship last?"
            ),
            "Numerology" to listOf(
                "What is my life path number?",
                "What does my birth date say about me?",
                "Which numbers are lucky for me?",
                "Which number should I avoid?",
                "What should I focus on this year?"
            ),
            "Past Life" to listOf(
                "Who was I in my past life?",
                "Why do I feel I have met someone before?",
                "What am I still carrying from my last life?",
                "Why do some fears feel so old?",
                "What gift did I bring into this life?"
            ),
            "Soul Urge" to listOf(
                "What do I really want in life?",
                "What keeps holding me back?",
                "What work would make me happy?",
                "Why do I feel something is missing?",
                "Which direction should I go now?"
            )
        )
    }

    // Active tab mirrors the current category; user can switch inside the sheet
    var activeTab by remember { mutableStateOf(selectedCategory) }
    val tabs = listOf("Astrology", "Future", "Compatibility", "Numerology", "Past Life", "Soul Urge")
    val questions = questionsByCategory[activeTab] ?: questionsByCategory["Astrology"] ?: emptyList()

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
                            .iosPressable(hapticType = HapticFeedbackType.Selection) { activeTab = tab }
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
                val qs = questionsByCategory[tab] ?: questionsByCategory["Astrology"] ?: emptyList()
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
                            entrance.animateTo(1f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 320f))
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
                                .iosPressable(hapticType = HapticFeedbackType.Selection) {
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

private fun isLoveOrPartnerQuestion(text: String): Boolean {
    val lower = text.lowercase()
    return lower.contains("partner") || lower.contains("relationship") || 
           lower.contains("compatibility") || lower.contains("synastry") || 
           lower.contains("my ex") || lower.contains("soulmate") || 
           lower.contains("marriage") || lower.contains("marry") || 
           lower.contains("dating") || lower.contains("tied to") ||
           lower.contains("crush") || lower.contains("boyfriend") ||
           lower.contains("girlfriend") || lower.contains("husband") ||
           lower.contains("wife")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyQuestionDepletedSheet(
    onDismiss: () -> Unit,
    onUpgradePro: () -> Unit,
) {
    val haptic = rememberHapticFeedback()
    var secondsUntilMidnight by remember { mutableLongStateOf(SubscriptionManager.getSecondsUntilMidnight()) }

    LaunchedEffect(Unit) {
        while (true) {
            secondsUntilMidnight = SubscriptionManager.getSecondsUntilMidnight()
            kotlinx.coroutines.delay(1000)
        }
    }

    val hours = secondsUntilMidnight / 3600
    val minutes = (secondsUntilMidnight % 3600) / 60
    val seconds = secondsUntilMidnight % 60
    val countdownString = String.format("%02d : %02d : %02d", hours, minutes, seconds)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = SystemDarkElevated,
        dragHandle = { BottomSheetDefaults.DragHandle(color = LabelTertiary) },
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp, top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Luminous Celestial Hourglass Emblem
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(AccentGold.copy(alpha = 0.12f))
                    .border(1.dp, AccentGold.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.HourglassTop,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(32.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Daily Free Reading Used",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = OrbitaraSerifFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 22.sp
                ),
                color = LabelPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = "You've used your 1 free astrological consultation for today.",
                style = MaterialTheme.typography.bodyMedium,
                color = LabelSecondary,
                textAlign = TextAlign.Center,
                fontSize = 13.5.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            // High-Contrast Monospace Countdown Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(CardBackgroundElevated)
                    .border(0.8.dp, SeparatorColor, RoundedCornerShape(18.dp))
                    .padding(vertical = 14.dp, horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "NEXT FREE READING CREDITED IN",
                        style = OrbitaraEyebrow,
                        color = AccentGold,
                        fontSize = 10.5.sp,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = countdownString,
                        style = androidx.compose.ui.text.TextStyle(
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            letterSpacing = 2.sp
                        ),
                        color = AccentIvory
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Resets automatically tonight at midnight (00:00)",
                        style = MaterialTheme.typography.labelSmall,
                        color = LabelTertiary,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Option 1: Upgrade to Orbitara Pro (Gold CTA)
            Button(
                onClick = {
                    haptic.play(HapticFeedbackType.Medium)
                    onDismiss()
                    onUpgradePro()
                },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentGold),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = SystemBlack,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Unlock Pro for unlimited questions",
                        style = MaterialTheme.typography.titleMedium,
                        color = SystemBlack,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Option 2: Buy Question Pack (One-time, no subscription)
            Button(
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onDismiss()
                    SubscriptionManager.showWalletDialog.value = true
                },
                shape = RoundedCornerShape(24.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CardBackgroundElevated,
                    contentColor = LabelPrimary
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, LabelSecondary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ChatBubbleOutline,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Get a Question Pack (One-time)",
                        style = MaterialTheme.typography.titleMedium,
                        color = LabelPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Option 3: Cancel (Secondary Button)
            OutlinedButton(
                onClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    onDismiss()
                },
                shape = RoundedCornerShape(24.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, LabelSecondary.copy(alpha = 0.4f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = LabelPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = "Close",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Option 3: Return Tomorrow Reassurance Text
            Text(
                text = "Or come back tomorrow when your free questions reset.",
                style = MaterialTheme.typography.labelSmall,
                color = LabelTertiary,
                textAlign = TextAlign.Center,
                fontSize = 11.5.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DailyQuestionCountdownBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var secondsUntilMidnight by remember { mutableLongStateOf(SubscriptionManager.getSecondsUntilMidnight()) }

    LaunchedEffect(Unit) {
        while (true) {
            secondsUntilMidnight = SubscriptionManager.getSecondsUntilMidnight()
            kotlinx.coroutines.delay(1000)
        }
    }

    val hours = secondsUntilMidnight / 3600
    val minutes = (secondsUntilMidnight % 3600) / 60
    val seconds = secondsUntilMidnight % 60
    val countdownFormatted = String.format("%02dh : %02dm : %02ds", hours, minutes, seconds)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = CosmicSpacing.Medium.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(CardBackgroundElevated)
            .border(0.6.dp, AccentGold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .pressable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.HourglassEmpty,
                    contentDescription = null,
                    tint = AccentGold,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Next free question: $countdownFormatted",
                    style = MaterialTheme.typography.labelSmall,
                    color = LabelSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Get Pro →",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = AccentGold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}
