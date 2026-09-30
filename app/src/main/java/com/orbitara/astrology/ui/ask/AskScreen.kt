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
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.NorthWest
import com.orbitara.astrology.utils.LocalMotionPreferences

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

    val activeRitualQuestion by viewModel.activeRitualQuestion.collectAsState()


    // ───────────────────────────────────────────────────────────── the reading room (UI)

    val a = rememberAskPalette()
    val motionPrefs = LocalMotionPreferences.current
    val isKeyboardOpen = WindowInsets.isImeVisible

    // Live sky line under the title: computed on the phone, true for this minute.
    val skyLine = remember(userProfile.latitude, userProfile.longitude) {
        runCatching {
            val m = LocalMoon.at(
                latitude = userProfile.latitude ?: 0.0,
                longitude = userProfile.longitude ?: 0.0,
            )
            val moonSign = m.moonSignWestern.ifBlank { m.moonRashi }
            "Moon in $moonSign · ${m.phaseName} · ${m.illuminatedPercent}% lit"
        }.getOrNull()
    }
    val hasChart = remember(userProfile) {
        runCatching { ChartCacheManager.getChart(context, userProfile)?.planets?.isNotEmpty() == true }
            .getOrDefault(false)
    }

    // Readings completed today, and the milestone acknowledgement.
    var readingsToday by remember { mutableIntStateOf(AskSessionStats.readingsToday(context)) }
    var showSharePrompt by remember { mutableStateOf(false) }
    var rewardMessage by remember { mutableStateOf<String?>(null) }
    var lastSeenState by remember { mutableStateOf(askState) }
    LaunchedEffect(askState) {
        val landed = lastSeenState == AskState.RESPONDING && askState == AskState.IDLE
        lastSeenState = askState
        if (landed) {
            val last = viewModel.messages.value.lastOrNull()
            if (last != null && last.sender != "user" && last.type == MessageType.TEXT) {
                val n = AskSessionStats.recordReading(context)
                readingsToday = n
                haptic.play(HapticFeedbackType.Success)
                AskSessionStats.milestoneLine(n)?.let { rewardMessage = it }
                // Invite at a high point: the second answer of the day, within the policy's limits.
                if (n == 2 && SharePromptPolicy.claimShowing(context)) showSharePrompt = true
            }
        }
    }
    LaunchedEffect(rewardMessage) {
        if (rewardMessage != null) {
            delay(3000)
            rewardMessage = null
        }
    }

    fun selectCategory(category: String) {
        if (category == "Love") {
            openLove(null)
            return
        }
        if (category == "Intimacy" && !isPremium) {
            SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy"))
            return
        }
        viewModel.setCategory(category)
    }

    fun surpriseMe() {
        val topic = AskQuestionBank.topicForTab(selectedCategory)
            ?.takeIf { !(it.isPro && !isPremium) }
            ?: AskQuestionBank.topics.filter { !it.isPro }.random()
        val q = AskQuestionBank.shuffled(topic, yourPerson?.name, 1).firstOrNull() ?: return
        haptic.play(HapticFeedbackType.CelestialResonance)
        askFromBank(q, topic)
    }

    Box(modifier = modifier.fillMaxSize().background(a.canvas)) {
        AskLivingSky(thinking = askState == AskState.ANALYZING)
        com.orbitara.astrology.ui.components.sky.EngravedSky(
            plate = com.orbitara.astrology.ui.components.sky.SkyPlate.CYGNUS,
            placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.Center,
            intensity = 0.5f,
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .imePadding(),
        ) {
            // ── Header ──
            // Full hero while the chat is empty; once a conversation starts it collapses to one
            // compact row and the topic rail steps aside, so the answers get the screen.
            val inConversation = chatMessages.isNotEmpty()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .entrance(0, entrance)
                    .animateContentSize(tween(260))
                    .padding(start = 20.dp, end = 16.dp, top = if (inConversation) 6.dp else 10.dp),
                verticalAlignment = if (inConversation) Alignment.CenterVertically else Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (!inConversation) {
                        Text(
                            text = "${sign.symbol} ${sign.name.uppercase()} SUN",
                            style = OrbitaraEyebrow.copy(fontSize = 10.sp),
                            color = a.gold,
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    Text(
                        text = "Orbitara",
                        style = AskSerif.copy(
                            fontSize = if (inConversation) 22.sp else 36.sp,
                            lineHeight = if (inConversation) 26.sp else 40.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = a.ink,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    DeepReadingPill(isPremium = isPremium)
                    QuestionMeter(
                        isPremium = isPremium,
                        questionsRemaining = questionsRemaining,
                        readingsToday = readingsToday,
                    )
                }
            }
            if (!inConversation) {
                skyLine?.let {
                    AskSkyLine(text = it, modifier = Modifier.entrance(1, entrance).padding(start = 20.dp, top = 6.dp, end = 20.dp))
                }
            }
            Spacer(Modifier.height(if (inConversation) 6.dp else 12.dp))
            if (!inConversation) AskCategoryRail(
                categories = AskQuestionBank.askTabs,
                selected = selectedCategory,
                isPremium = isPremium,
                personFirstName = AskQuestionBank.firstName(yourPerson?.name),
                onSelect = { selectCategory(it) },
                onPersonClick = {
                    haptic.play(HapticFeedbackType.Selection)
                    YourPerson.openEditor()
                },
                modifier = Modifier.entrance(2, entrance),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.8.dp)
                    .background(a.hairline),
            )

            // ── The conversation ──
            LazyColumn(
                state = chatState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                if (chatMessages.isEmpty() && askState == AskState.IDLE) {
                    item(key = "hero") {
                        if (selectedCategory == "Love" && yourPerson == null) {
                            AskPersonPrompt(onAdd = { openLove(null) })
                        } else {
                            AskEmptyHero(
                                firstName = userProfile.name.trim().split(" ").firstOrNull().orEmpty(),
                                openers = suggestedFollowUps.take(3),
                                onOpener = { submitQuestion(it) },
                                onLibrary = {
                                    val topic = AskQuestionBank.topicForTab(selectedCategory) ?: AskQuestionBank.Topic.GROWTH
                                    libraryTopicName = topic.name
                                },
                                onSurprise = { surpriseMe() },
                                onGuided = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    showConsultationWizard = true
                                },
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = chatMessages,
                    key = { _, msg -> msg.id },
                    contentType = { _, msg -> if (msg.sender == "user") "user" else msg.type.name },
                ) { index, msg ->
                    when {
                        msg.sender == "user" -> AskUserLine(text = msg.text)
                        msg.type == MessageType.SYSTEM_NOTICE -> SystemNoticeCard(
                            kind = msg.noticeKind ?: SystemNoticeKind.REQUEST_FAILED,
                            text = msg.text,
                            balance = msg.noticeBalance,
                            onGetPro = { SubscriptionManager.showPaywall(PaywallContext.AskLimit) },
                            onTopUp = { SubscriptionManager.showPaywall(PaywallContext.AskLimit) },
                            onRetry = { viewModel.retryLastQuestion(userProfile, context) },
                            titleOverride = msg.noticeTitle,
                        )
                        else -> {
                            val prev = chatMessages.getOrNull(index - 1)
                            val next = chatMessages.getOrNull(index + 1)
                            val isFirstBeat = prev == null || prev.sender == "user" || prev.type != MessageType.TEXT
                            val isLastBeat = next == null || next.sender == "user" || next.type != MessageType.TEXT
                            val cleanText = remember(msg.text) {
                                msg.text.replace("**", "").replace("## ", "").replace("### ", "").trim()
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                AskAnswerBeat(
                                    id = msg.id,
                                    text = cleanText,
                                    typing = msg.showTypewriter,
                                    isFirstBeat = isFirstBeat,
                                    onTypingDone = { viewModel.onTypewriterComplete(msg.id) },
                                )
                                if (isLastBeat && !msg.showTypewriter && cleanText.length > 30) {
                                    val fullAnswer = remember(chatMessages.size, msg.id) { answerTextEndingAt(chatMessages, index) }
                                    Spacer(Modifier.height(14.dp))
                                    AskAnswerActions(
                                        text = fullAnswer,
                                        onShare = {
                                            haptic.play(HapticFeedbackType.Medium)
                                            com.orbitara.astrology.utils.ShareUtils.shareReading(
                                                context = context,
                                                title = selectedCategory,
                                                body = fullAnswer,
                                                userName = userProfile.name,
                                                provenance = msg.readingBasis?.evidence?.map { it.title }.orEmpty(),
                                            )
                                        },
                                        listen = {
                                            com.orbitara.astrology.ui.components.CelestialVoiceButton(
                                                textToSpeak = fullAnswer,
                                                utteranceId = "chat_${msg.id}",
                                                size = 30.dp,
                                            )
                                        },
                                    )
                                    msg.readingBasis?.let { basis ->
                                        Spacer(Modifier.height(12.dp))
                                        AskReadingReceipt(
                                            basis = basis,
                                            onShareBasis = { shareText ->
                                                val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(android.content.Intent.EXTRA_SUBJECT, "Orbitara reading")
                                                    putExtra(android.content.Intent.EXTRA_TEXT, shareText)
                                                }
                                                context.startActivity(android.content.Intent.createChooser(intent, "Share chart facts"))
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (askState == AskState.ANALYZING) {
                    item(key = "thinking") {
                        ThinkingRitual(question = activeRitualQuestion, hasChart = hasChart)
                    }
                }

                val lastMsg = chatMessages.lastOrNull()
                if (askState == AskState.IDLE && lastMsg != null && lastMsg.sender != "user" &&
                    lastMsg.followUps.isNotEmpty() && !isKeyboardOpen
                ) {
                    item(key = "followups_${lastMsg.id}") {
                        AskFollowUpDeck(
                            questions = lastMsg.followUps,
                            onPick = { submitQuestion(it) },
                        )
                    }
                }
            }

            LaunchedEffect(isKeyboardOpen) {
                if (isKeyboardOpen && chatMessages.isNotEmpty()) {
                    delay(100)
                    chatState.animateScrollToItem((chatState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
                }
            }

            // ── While typing: questions that match what they are writing ──
            AnimatedVisibility(
                visible = autoSuggestions.isNotEmpty() && isKeyboardOpen,
                enter = expandVertically() + fadeIn(tween(180)),
                exit = shrinkVertically() + fadeOut(tween(140)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(a.surfaceRaised)
                        .border(0.8.dp, a.hairline, RoundedCornerShape(20.dp))
                        .padding(vertical = 4.dp),
                ) {
                    autoSuggestions.forEach { suggestion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .pressable(haptic = HapticFeedbackType.Light) {
                                    inputQuery = suggestion
                                    submitQuestion(suggestion)
                                }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = suggestion,
                                style = AskSans.copy(fontSize = 14.5.sp),
                                color = a.ink,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                            )
                            Icon(Icons.Rounded.NorthWest, contentDescription = null, tint = a.inkMuted, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            // ── Free-plan status, quiet ──
            if (!isPremium && questionsRemaining < 1) {
                DailyQuestionCountdownBanner(
                    onClick = {
                        haptic.play(HapticFeedbackType.Selection)
                        showOutOfQuestionsSheet = true
                    },
                )
            }

            AnimatedVisibility(
                visible = showSharePrompt,
                enter = expandVertically() + fadeIn(tween(220)),
                exit = shrinkVertically() + fadeOut(tween(160)),
            ) {
                ShareInviteCard(
                    onShare = {
                        showSharePrompt = false
                        SharePromptPolicy.recordShared(context)
                        com.orbitara.astrology.utils.ShareUtils.shareInvite(context)
                    },
                    onDismiss = {
                        showSharePrompt = false
                        SharePromptPolicy.recordDismissed(context)
                    },
                )
            }

            // ── Composer ──
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val isInCooldown = !isPremium && cooldownRemaining > 0
            val busy = askState != AskState.IDLE
            val canSend = inputQuery.trim().isNotEmpty() && !busy && !isInCooldown && !isOverWordLimit
            AskComposer(
                value = inputQuery,
                onValueChange = { inputQuery = it },
                canSend = canSend,
                busy = busy,
                cooldownSeconds = if (isInCooldown) cooldownRemaining else 0,
                cooldownProgress = if (isInCooldown) cooldownRemaining.toFloat() / AskViewModel.COOLDOWN_SECONDS.toFloat() else 0f,
                // The balance lives in the header meter; the composer only warns about length.
                caption = if (showWordCount) "$wordCount / ${AskViewModel.FREE_WORD_LIMIT} words" else null,
                captionIsWarning = isOverWordLimit,
                onSend = { submitQuestion(inputQuery) },
                onIdeas = {
                    keyboardController?.hide()
                    focusManager.clearFocus()
                    showNotSurePopup = true
                },
                onMic = {
                    val hasRecordPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (hasRecordPermission) showVoiceRecordingSheet = true
                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                },
                modifier = Modifier.padding(
                    start = 14.dp,
                    end = 14.dp,
                    top = 6.dp,
                    // The floating tab bar is 64 dp plus 12 dp of margin.
                    bottom = if (isKeyboardOpen) 10.dp else (navBarBottom + 78.dp),
                ),
            )
        }

        AskRewardToast(
            message = rewardMessage,
            modifier = Modifier.statusBarsPadding().padding(top = 10.dp),
        )

        // ── Snackbar for limits and gentle refusals ──
        AnimatedVisibility(
            visible = snackbarMessage != null,
            enter = slideInVertically { it / 3 } + fadeIn(tween(200)),
            exit = slideOutVertically { it / 3 } + fadeOut(tween(160)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            snackbarMessage?.let { msg ->
                LaunchedEffect(msg) {
                    delay(3_500L)
                    snackbarMessage = null
                }
                Row(
                    modifier = Modifier
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 170.dp)
                        .clip(RoundedCornerShape(50))
                        .background(a.surfaceRaised)
                        .border(0.8.dp, a.hairline, RoundedCornerShape(50))
                        .clickable { snackbarMessage = null }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrbitMark(size = 14.dp, spinning = false, color = a.gold)
                    Spacer(Modifier.width(10.dp))
                    Text(text = msg, style = AskSans.copy(fontSize = 13.sp, lineHeight = 18.sp), color = a.ink)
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
                },
            )
        }
        if (showAstrologerDisclosure) {
            com.orbitara.astrology.ui.components.AstrologerDisclosureSheet(
                onDismiss = { showAstrologerDisclosure = false },
            )
        }
        if (showOutOfQuestionsSheet) {
            DailyQuestionDepletedSheet(
                onDismiss = { showOutOfQuestionsSheet = false },
                onUpgradePro = {
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.AskLimit)
                },
            )
        }
        if (showConsultationWizard) {
            ConsultationWizardDialog(
                userProfile = userProfile,
                onDismissRequest = { showConsultationWizard = false },
                onSendCompiledMessage = { compiledText -> submitQuestion(compiledText) },
            )
        }

        // ── "Where should we begin?" and the question library ──
        val popupBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 86.dp + 76.dp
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
                    libraryTopicName = null
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy"))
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
                onDismiss = { showVoiceRecordingSheet = false },
            )
        }
    }
}

// ───────────────────────────────────────────────────────────── pieces of the room

/** The whole answer a beat belongs to, joined, for sharing, copying and listening. */
private fun answerTextEndingAt(messages: List<ChatMessage>, endIndex: Int): String {
    val parts = ArrayDeque<String>()
    var i = endIndex
    while (i >= 0) {
        val m = messages[i]
        if (m.sender == "user" || m.type != MessageType.TEXT) break
        parts.addFirst(m.text.replace("**", "").trim())
        i--
    }
    return parts.joinToString("\n\n")
}

@Composable
private fun DeepReadingPill(isPremium: Boolean) {
    val a = rememberAskPalette()
    val isDeepActive = SubscriptionManager.isDeepAnalysisActive
    val fill by animateColorAsState(
        targetValue = if (isDeepActive) a.gold else Color.Transparent,
        animationSpec = tween(260),
        label = "deep_fill",
    )
    val ink by animateColorAsState(
        targetValue = when {
            isDeepActive -> if (a.isDark) Color(0xFF14120F) else Color(0xFFFFFCF5)
            isPremium -> a.gold
            else -> a.inkSecondary
        },
        animationSpec = tween(260),
        label = "deep_ink",
    )
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(fill)
            .border(0.8.dp, if (isDeepActive) a.gold else a.gold.copy(alpha = 0.45f), RoundedCornerShape(50))
            .pressable(haptic = HapticFeedbackType.Selection) {
                if (!isPremium) {
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Deep Reading"))
                } else {
                    SubscriptionManager.setDeepAnalysisEnabled(!isDeepActive)
                }
            }
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!isPremium) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = ink, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(5.dp))
        } else {
            OrbitMark(size = 13.dp, spinning = isDeepActive, color = ink)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = if (isDeepActive) "Deep Reading on" else "Deep Reading",
            style = AskSans.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = ink,
        )
    }
}

/**
 * What the reader has left, stated once and correctly.
 *
 * Free readers see their wallet: welcome questions, bought packs and the daily free question
 * all live in one balance, so it is never "left today". Pro reads "Unlimited", and only near the
 * disclosed fair-use bound does it show the count against it.
 */
@Composable
private fun QuestionMeter(isPremium: Boolean, questionsRemaining: Int, readingsToday: Int) {
    val a = rememberAskPalette()
    val cap = SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS
    val (number, label, warn) = when {
        isPremium && readingsToday >= cap - 5 -> Triple("$readingsToday", "of $cap today", readingsToday >= cap)
        isPremium -> Triple("", "Unlimited", false)
        else -> Triple(
            "$questionsRemaining",
            if (questionsRemaining == 1) "question" else "questions",
            questionsRemaining == 0,
        )
    }
    val bump = remember { Animatable(1f) }
    LaunchedEffect(number) {
        bump.snapTo(1.2f)
        bump.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 380f))
    }
    Row(
        modifier = Modifier.padding(top = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (number.isNotEmpty()) {
            Text(
                text = number,
                style = AskSerif.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = if (warn) Color(0xFFC85050) else a.gold,
                modifier = Modifier.graphicsLayer {
                    scaleX = bump.value
                    scaleY = bump.value
                },
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            style = AskSans.copy(fontSize = 11.5.sp),
            color = a.inkMuted,
        )
    }
}

@Composable
private fun ShareInviteCard(onShare: () -> Unit, onDismiss: () -> Unit) {
    val a = rememberAskPalette()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(a.surfaceRaised)
            .border(0.8.dp, a.gold.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .padding(start = 16.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Know someone who'd love this?",
            style = AskSans.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium),
            color = a.ink,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(a.gold)
                .pressable(haptic = HapticFeedbackType.Light, onClick = onShare)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                text = "Share",
                style = AskSans.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = if (a.isDark) Color(0xFF14120F) else Color(0xFFFFFCF5),
            )
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .pressable(haptic = HapticFeedbackType.Light, onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Not now", tint = a.inkMuted, modifier = Modifier.size(16.dp))
        }
    }
}

private fun greetingForNow(): String {
    val h = java.time.LocalTime.now().hour
    return when (h) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Still up"
    }
}

@Composable
private fun AskEmptyHero(
    firstName: String,
    openers: List<String>,
    onOpener: (String) -> Unit,
    onLibrary: () -> Unit,
    onSurprise: () -> Unit,
    onGuided: () -> Unit,
) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val appear = remember { Animatable(if (motion.reduceMotion) 1f else 0f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp)
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 20.dp.toPx()
            },
    ) {
        OrbitMark(size = 46.dp, spinning = true, color = a.gold)
        Spacer(Modifier.height(20.dp))
        val greeting = greetingForNow()
        Text(
            text = if (firstName.isNotBlank()) "$greeting, $firstName." else "$greeting.",
            style = AskSerif.copy(fontSize = 32.sp, lineHeight = 38.sp),
            color = a.ink,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Your chart is open. Ask about love, work, money or timing, or anything else on your mind: what to text back, what to decide, what to do next.",
            style = AskSans.copy(fontSize = 15.sp, lineHeight = 22.sp),
            color = a.inkSecondary,
        )

        if (openers.isNotEmpty()) {
            Spacer(Modifier.height(26.dp))
            Text(text = "START HERE", style = OrbitaraEyebrow.copy(fontSize = 10.sp), color = a.gold)
            Spacer(Modifier.height(10.dp))
            openers.forEachIndexed { index, q ->
                val itemAppear = remember(q) { Animatable(if (motion.reduceMotion) 1f else 0f) }
                LaunchedEffect(q) {
                    delay(260L + index * 110L)
                    itemAppear.animateTo(1f, spring(dampingRatio = 0.85f, stiffness = 260f))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = itemAppear.value.coerceIn(0f, 1f)
                            translationY = (1f - itemAppear.value) * 16.dp.toPx()
                        }
                        .pressable(haptic = HapticFeedbackType.Light, scaleTo = 0.98f) { onOpener(q) }
                        .padding(vertical = 14.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = (index + 1).toString().padStart(2, '0'),
                        style = OrbitaraEyebrow.copy(fontSize = 11.sp),
                        color = a.gold,
                        modifier = Modifier.width(34.dp).padding(top = 6.dp),
                    )
                    Text(
                        text = q,
                        style = AskSerif.copy(fontSize = 21.sp, lineHeight = 27.sp),
                        color = a.ink,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        Icons.Rounded.NorthEast,
                        contentDescription = null,
                        tint = a.gold,
                        modifier = Modifier.padding(start = 8.dp, top = 5.dp).size(16.dp),
                    )
                }
                Box(Modifier.fillMaxWidth().height(0.8.dp).background(a.hairline))
            }
        }

        Spacer(Modifier.height(22.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            HeroChip(text = "Surprise me", filled = true, onClick = onSurprise)
            HeroChip(text = "All questions", filled = false, onClick = onLibrary)
            HeroChip(text = "Guided", filled = false, onClick = onGuided)
        }
    }
}

@Composable
private fun HeroChip(text: String, filled: Boolean, onClick: () -> Unit) {
    val a = rememberAskPalette()
    Text(
        text = text,
        style = AskSans.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
        color = if (filled) (if (a.isDark) Color(0xFF14120F) else Color(0xFFFFFCF5)) else a.ink,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (filled) a.gold else Color.Transparent)
            .border(0.8.dp, if (filled) a.gold else a.hairline, RoundedCornerShape(50))
            .pressable(haptic = HapticFeedbackType.Light, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

@Composable
private fun AskPersonPrompt(onAdd: () -> Unit) {
    val a = rememberAskPalette()
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(text = "WHO'S ON YOUR MIND?", style = OrbitaraEyebrow.copy(fontSize = 10.sp), color = a.gold)
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Love reads two charts.",
            style = AskSerif.copy(fontSize = 32.sp, lineHeight = 38.sp),
            color = a.ink,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Add their name and birthday once. Every love question then reads the two of you together: where you click, where you clash, and when it gets easier.",
            style = AskSans.copy(fontSize = 15.sp, lineHeight = 22.sp),
            color = a.inkSecondary,
        )
        Spacer(Modifier.height(22.dp))
        HeroChip(text = "Add your person", filled = true, onClick = onAdd)
    }
}

/**
 * The composer: one calm capsule. Ideas on the left, the words in the middle, voice or send on
 * the right. While Orbitara is writing, the send button becomes the turning orbit.
 */
@Composable
private fun AskComposer(
    value: String,
    onValueChange: (String) -> Unit,
    canSend: Boolean,
    busy: Boolean,
    cooldownSeconds: Int,
    cooldownProgress: Float,
    caption: String?,
    captionIsWarning: Boolean,
    onSend: () -> Unit,
    onIdeas: () -> Unit,
    onMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    val placeholders = remember {
        listOf(
            "Ask about love, work or timing…",
            "When will things move at work?",
            "Help me word a text to them…",
            "What is my Moon sign really saying?",
            "Should I take the offer?",
        )
    }
    var placeholderIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(value.isEmpty()) {
        while (value.isEmpty() && !motion.reduceMotion) {
            delay(3400)
            placeholderIndex = (placeholderIndex + 1) % placeholders.size
        }
    }
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = if (focused) a.gold.copy(alpha = 0.7f) else a.hairline,
        animationSpec = tween(220),
        label = "composer_border",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(a.surfaceRaised)
                .border(1.dp, borderColor, RoundedCornerShape(28.dp))
                .padding(start = 7.dp, end = 7.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(a.goldSoft)
                    .pressable(haptic = HapticFeedbackType.Light, onClick = onIdeas),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Explore, contentDescription = "Question ideas", tint = a.gold, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = AskSans.copy(fontSize = 15.5.sp, lineHeight = 21.sp, color = a.ink),
                cursorBrush = SolidColor(a.gold),
                maxLines = 5,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 10.dp)
                    .onFocusChanged { focused = it.isFocused },
                decorationBox = { inner ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            AnimatedContent(
                                targetState = placeholders[placeholderIndex],
                                transitionSpec = {
                                    (slideInVertically(tween(320)) { it / 2 } + fadeIn(tween(320))) togetherWith
                                        (slideOutVertically(tween(240)) { -it / 2 } + fadeOut(tween(200)))
                                },
                                label = "composer_placeholder",
                            ) { text ->
                                Text(
                                    text = text,
                                    style = AskSans.copy(fontSize = 15.5.sp, lineHeight = 21.sp),
                                    color = a.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        inner()
                    }
                },
            )
            Spacer(Modifier.width(8.dp))
            val showSend = value.isNotBlank() || busy || cooldownSeconds > 0
            AnimatedContent(
                targetState = showSend,
                transitionSpec = { (fadeIn(tween(160)) + androidx.compose.animation.scaleIn(initialScale = 0.8f)) togetherWith fadeOut(tween(120)) },
                label = "composer_action",
            ) { send ->
                if (!send) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .border(0.8.dp, a.hairline, CircleShape)
                            .pressable(haptic = HapticFeedbackType.Light, onClick = onMic),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Ask with your voice", tint = a.gold, modifier = Modifier.size(19.dp))
                    }
                } else {
                    val sendFill by animateColorAsState(
                        targetValue = if (canSend) a.gold else a.gold.copy(alpha = 0.18f),
                        animationSpec = tween(200),
                        label = "send_fill",
                    )
                    val onGold = if (a.isDark) Color(0xFF14120F) else Color(0xFFFFFCF5)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(sendFill)
                            .pressable(enabled = canSend, haptic = HapticFeedbackType.Medium, onClick = onSend),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            busy -> OrbitMark(size = 20.dp, spinning = true, color = a.gold)
                            cooldownSeconds > 0 -> {
                                Canvas(modifier = Modifier.size(34.dp)) {
                                    drawArc(
                                        color = a.gold,
                                        startAngle = -90f,
                                        sweepAngle = 360f * cooldownProgress.coerceIn(0f, 1f),
                                        useCenter = false,
                                        style = Stroke(width = 2.dp.toPx()),
                                    )
                                }
                                Text(
                                    text = "$cooldownSeconds",
                                    style = AskSans.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = a.gold,
                                )
                            }
                            else -> Icon(
                                Icons.Rounded.ArrowUpward,
                                contentDescription = "Send",
                                tint = if (canSend) onGold else a.inkMuted,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                }
            }
        }
        if (caption != null) {
            Text(
                text = caption,
                style = AskSans.copy(fontSize = 11.5.sp),
                color = if (captionIsWarning) Color(0xFFC85050) else a.inkMuted,
                modifier = Modifier.align(Alignment.End).padding(top = 6.dp, end = 14.dp),
            )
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
