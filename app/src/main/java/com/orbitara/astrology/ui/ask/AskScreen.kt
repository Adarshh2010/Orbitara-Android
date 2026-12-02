package com.orbitara.astrology.ui.ask

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.appendInlineContent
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
import androidx.compose.ui.text.font.FontStyle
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.viewmodel.compose.viewModel
import com.orbitara.astrology.data.*
import com.orbitara.astrology.data.PartnerManager
import com.orbitara.astrology.data.PartnerProfile
import com.orbitara.astrology.data.partner.YourPerson
import com.orbitara.astrology.theme.*
import com.orbitara.astrology.R
import kotlin.math.abs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import android.Manifest
import com.orbitara.astrology.ui.components.CelestialVoiceRecordingSheet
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
import com.orbitara.astrology.viewmodel.AskRecoveryStatus
import com.orbitara.astrology.viewmodel.AskState
import com.orbitara.astrology.viewmodel.AskViewModel
import com.orbitara.astrology.viewmodel.ChatMessage
import com.orbitara.astrology.viewmodel.MessageType
import com.orbitara.astrology.viewmodel.ReadingBasis
import com.orbitara.astrology.viewmodel.SubmitValidation
import com.orbitara.astrology.viewmodel.SystemNoticeKind
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.focus.onFocusChanged
import com.orbitara.astrology.utils.LocalMotionPreferences
import com.orbitara.astrology.ui.components.OrbitaraIcons
import com.orbitara.astrology.ui.components.sheetMaxHeight
import androidx.compose.foundation.verticalScroll

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AskScreen(
    userProfile: UserProfile,
    onNavigateToOrba: () -> Unit,
    modifier: Modifier = Modifier,
    isVisible: Boolean = true,
    viewModel: AskViewModel = viewModel(),
) {
    val context = LocalContext.current
    val sign = userProfile.zodiacSign ?: zodiacSigns.first()
    val isPremium = SubscriptionManager.isPremiumUser.value
    val accountEpoch = AccountScopedData.epoch.intValue
    val entrance = rememberEntranceProgress()

    // Chart details remain available during a conversation.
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
    LaunchedEffect(accountEpoch) {
        SubscriptionManager.checkAndCreditDailyFreeQuestion(context)
        SubscriptionManager.setDeepAnalysisEnabled(false)
        val goal = RecommendedQuestions.categoryForGoal(userProfile.coreFocus)
        viewModel.loadHistories(context, AskQuestionBank.tabFor(goal.askTab))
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

    // ── Suggestions while typing: the same question bank as the library and the tabs ──
    val suggestPersonName = YourPerson.current.value?.name
    val discoveryLanguage = UserManager.getSelectedLanguage(context)
    val askedKeys = com.orbitara.astrology.data.AskedQuestions.keys
    val suggestPool = remember(suggestPersonName, isPremium, discoveryLanguage) {
        buildMap {
            for (topic in AskQuestionBank.topics.filter { isPremium || !it.isPro }) {
                for (question in FeaturedQuestions.discovery(topic, suggestPersonName, discoveryLanguage, 0)) {
                    if (question !in this) put(question, topic)
                }
            }
        }
    }
    val autoSuggestions = remember(inputQuery, suggestPool) {
        val trimmed = inputQuery.trim()
        if (trimmed.length < 3) emptyList()
        else AskQuestionBank.suggest(trimmed, suggestPool.keys.filterNot { it.equals(trimmed, ignoreCase = true) })
    }
    val coroutineScope = rememberCoroutineScope()
    val journalRevision by JournalManager.revision.collectAsState()
    val savedReadingIds by produceState<Set<String>>(emptySet(), journalRevision) {
        value = withContext(Dispatchers.IO) {
            runCatching { JournalManager.getEntries(context).map { it.id }.toSet() }.getOrDefault(emptySet())
        }
    }
    var savingReadingId by remember { mutableStateOf<String?>(null) }
    var shareDraft by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<com.orbitara.astrology.ui.components.ReadingShareDraft?>(null) }
    shareDraft?.let { com.orbitara.astrology.ui.components.ReadingShareSheet(it, onDismiss = { shareDraft = null }) }

    val haptic = rememberHapticFeedback()
    val motionPolicy = LocalMotionPolicy.current
    
    val chatMessages by viewModel.messages.collectAsState()
    val canContinueConversation = chatMessages.any { it.sender == "cosmos" && it.type == MessageType.TEXT }
    val askState by viewModel.askState.collectAsState()
    val balanceDay = java.time.LocalDate.parse(com.orbitara.astrology.utils.rememberTodayKey())
    val confirmedProQuestions = SubscriptionManager.confirmedProQuestions(balanceDay)
    val refreshProBalance = isVisible && isPremium && askState == AskState.IDLE && confirmedProQuestions == null
    LaunchedEffect(accountEpoch, balanceDay, refreshProBalance) {
        if (!refreshProBalance) return@LaunchedEffect
        val owner = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid ?: return@LaunchedEffect
        com.orbitara.astrology.data.BackendApiClient.refreshAccountState(
            reconcilePurchases = false, expectedAccount = com.orbitara.astrology.data.BillingAccount(owner, accountEpoch),
        )
    }
    val recoveryStatus by viewModel.recoveryStatus.collectAsState()
    val needsRecovery = recoveryStatus in setOf(AskRecoveryStatus.PENDING, AskRecoveryStatus.RETURNED, AskRecoveryStatus.UNAVAILABLE)
    val fundedNotice = chatMessages.lastOrNull()?.takeIf { notice ->
        recoveryStatus == AskRecoveryStatus.PENDING && viewModel.isSavedQuestionNotice(notice.id) &&
            when (notice.noticeKind) {
                SystemNoticeKind.OUT_OF_CREDITS, SystemNoticeKind.PRO_DAILY_CAP ->
                    questionsRemaining > 0 || (isPremium && (confirmedProQuestions ?: 0) > 0)
                SystemNoticeKind.PREMIUM_REQUIRED -> isPremium
                else -> false
            }
    }
    var confirmDiscardRecovery by remember(AccountScopedData.epoch.intValue) { mutableStateOf(false) }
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
    var pendingLoveCategory by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDeeperAnswerId by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingPersonOwner by rememberSaveable { mutableStateOf<String?>(null) }
    val yourPerson = YourPerson.current.value
    val personEditorOpen = YourPerson.editorOpen.value

    val hasActiveAskOverlay = showNotSurePopup ||
        showSuggestedSheet ||
        showOutOfQuestionsSheet ||
        showAstrologerDisclosure ||
        showVoiceRecordingSheet

    BackHandler(enabled = hasActiveAskOverlay) {
        when {
            showVoiceRecordingSheet -> showVoiceRecordingSheet = false
            showNotSurePopup -> showNotSurePopup = false
            showSuggestedSheet -> showSuggestedSheet = false
            showOutOfQuestionsSheet -> showOutOfQuestionsSheet = false
            showAstrologerDisclosure -> showAstrologerDisclosure = false
        }
    }


    val wordCount = remember(inputQuery, isPremium) {
        if (isPremium) 0 else AskViewModel.questionWordCount(inputQuery)
    }
    val isOverLength = inputQuery.trim().length > AskViewModel.MAX_QUESTION_LENGTH
    val showWordCount = !isPremium && wordCount > 200
    val isOverWordLimit = !isPremium && wordCount > AskViewModel.FREE_WORD_LIMIT

    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    val questionLanguage = UserManager.getSelectedLanguage(context)
    // Intimacy is offered to adults only; under 18 the tab, its questions and its page do not exist.
    val isAdult = remember(userProfile.birthYear, userProfile.birthMonth, userProfile.birthDay) {
        val now = java.time.LocalDate.now()
        AskQuestionBank.isAdult(com.orbitara.astrology.data.moments.MomentEngine.ageOn(
            now.year, now.monthValue, now.dayOfMonth, userProfile.birthYear.toIntOrNull(), userProfile.birthMonth, userProfile.birthDay))
    }
    // The empty page offers different questions every time it is opened: a new order whenever
    // this page is created (a tab switch recreates it), whenever the topic changes and whenever
    // the app returns to the foreground. It used to turn over once a day, so the same three sat
    // there on every visit.
    var questionShuffle by remember(selectedCategory) { mutableIntStateOf(kotlin.random.Random.nextInt()) }
    androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        questionShuffle = kotlin.random.Random.nextInt()
    }
    // What Ask suggested on recent visits and what the reader asked go last, so the three
    // questions here are new each time (AskSuggestionMemory).
    val recentSuggestions = remember(questionShuffle, selectedCategory) { com.orbitara.astrology.data.AskSuggestionMemory.recent(context) }
    val suggestedFollowUps = remember(chatMessages.size, askState, selectedCategory, sign.name, yourPerson, questionLanguage, questionShuffle, isPremium, askedKeys) {
        if (chatMessages.isEmpty()) {
            val bankTopic = AskQuestionBank.topicForTab(selectedCategory)
            if (selectedCategory.equals(AskQuestionBank.INTIMACY_TAB, ignoreCase = true)) {
                // Five at a time, a new five on every visit.
                // Readable by every adult; asking one is part of Pro (see submitQuestion).
                if (isAdult) AskQuestionBank.intimacyShuffled(5) else emptyList()
            } else if (selectedCategory.equals("Love", ignoreCase = true) || selectedCategory.equals("Partner", ignoreCase = true)) {
                // Love's questions are about your person, by name. Without one, the empty state
                // above already asks for them; chips that are not questions would only be sent.
                com.orbitara.astrology.data.FeaturedQuestions.fresh(AskQuestionBank.Topic.LOVE, yourPerson?.name, questionLanguage, questionShuffle, 6, recentSuggestions)
            } else if (bankTopic != null && !(bankTopic.isPro && !isPremium)) {
                com.orbitara.astrology.data.FeaturedQuestions.fresh(bankTopic, yourPerson?.name, questionLanguage, questionShuffle, 5, recentSuggestions)
            } else {
                // A category that is not a tab ("Astrology", "Vastu"): questions from the everyday
                // topics in turn, five in all, never the generic pool. The topics take turns in a
                // new order each visit too, so the first line is not always a Self question.
                val lists = AskQuestionBank.topics.filter { !it.isPro && it != AskQuestionBank.Topic.LOVE }
                    .map { com.orbitara.astrology.data.FeaturedQuestions.fresh(it, yourPerson?.name, questionLanguage, questionShuffle, 3, recentSuggestions) }
                    .shuffled(kotlin.random.Random(questionShuffle))
                (0 until 3).flatMap { i -> lists.mapNotNull { it.getOrNull(i) } }.distinct().take(5)
            }
        } else {
            // No suggested follow-ups under an answer (older saved answers still carry some):
            // the answer ends with its own question to the reader.
            emptyList()
        }
    }
    // Remember the questions actually shown, so the next visit leads with different ones.
    LaunchedEffect(suggestedFollowUps) {
        if (chatMessages.isEmpty() && suggestedFollowUps.isNotEmpty()) {
            com.orbitara.astrology.data.AskSuggestionMemory.remember(context, suggestedFollowUps.take(3))
        }
    }

    fun submitQuestion(questionText: String, deeperAnswerId: String? = null) {
        if (questionText.isBlank() || askState != AskState.IDLE || accountEpoch != AccountScopedData.epoch.intValue) return
        com.orbitara.astrology.data.AskSuggestionMemory.remember(context, listOf(questionText))
        if (recoveryStatus != AskRecoveryStatus.CLEAR) {
            snackbarMessage = if (needsRecovery) "Continue or remove your saved question first." else "Checking for a saved question."
            return
        }
        val question = questionText.trim()
        if (question.length > AskViewModel.MAX_QUESTION_LENGTH) {
            snackbarMessage = "Keep your question to 6,000 characters or fewer."
            return
        }
        if (deeperAnswerId != null &&
            (!isPremium || viewModel.deepQuestionFor(deeperAnswerId) != questionText.trim())) return
        // Intimacy answers are part of Pro, whether the question was tapped or typed.
        if (selectedCategory.equals(AskQuestionBank.INTIMACY_TAB, ignoreCase = true) && !isPremium) {
            SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy"))
            return
        }
        // Only unmistakable safety cases stop here. Nuanced questions continue to Orba so a
        // broad word such as "health" or "money" never blocks a genuine astrology question.
        if (viewModel.submitImmediateSafetyResponseIfNeeded(questionText)) {
            keyboardController?.hide()
            focusManager.clearFocus()
            if (deeperAnswerId == null) inputQuery = ""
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
        // Only a question about one specific person needs that person's birthday. "When will I
        // get married?" is about the reader and is answered from their own chart; blocking it
        // behind "add your person" turned single readers away at their very first love question.
        val needsPerson = liveCategory.equals("Partner", ignoreCase = true) ||
                          liveCategory.equals("Compatibility", ignoreCase = true) ||
                          AskQuestionBank.isAboutSpecificPerson(questionText)
        if (needsPerson && YourPerson.current.value == null) {
            haptic.play(HapticFeedbackType.Medium)
            awaitingPersonForLove = true
            pendingLoveQuestion = questionText.trim()
            pendingLoveCategory = liveCategory
            pendingDeeperAnswerId = deeperAnswerId
            pendingPersonOwner = AuthManager.getCurrentUser()?.uid
            YourPerson.openEditor("love")
            return
        }

        // All categories are free to browse; tokens are checked on send
        if (!isPremium && questionsRemaining < 1) {
            // A tapped suggestion lives outside the composer until this point.
            if (inputQuery.isBlank()) inputQuery = questionText.trim()
            AnalyticsManager.logInsufficientTokens(
                required = 1,
                available = questionsRemaining,
            )
            haptic.play(HapticFeedbackType.Warning)
            showOutOfQuestionsSheet = true
            return
        }

        haptic.play(HapticFeedbackType.Medium)
        if (viewModel.submitQuestion(question, userProfile, context, deeperAnswerId)) {
            AnalyticsManager.logQuestionAsked(liveCategory, questionText.length)
            UserManager.appendChatHistory(context, questionText)
            if (deeperAnswerId == null) inputQuery = ""
        }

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
        // A question about the reader's own love life goes straight through.
        if (YourPerson.current.value == null && !question.isNullOrBlank() &&
            !AskQuestionBank.isAboutSpecificPerson(question)
        ) {
            viewModel.setCategory("Love")
            submitQuestion(question)
            return
        }
        if (YourPerson.current.value == null) {
            haptic.play(HapticFeedbackType.Medium)
            awaitingPersonForLove = true
            pendingLoveQuestion = question
            pendingLoveCategory = "Love"
            pendingDeeperAnswerId = null
            pendingPersonOwner = AuthManager.getCurrentUser()?.uid
            YourPerson.openEditor("love")
            return
        }
        viewModel.setCategory("Love")
        if (!question.isNullOrBlank()) submitQuestion(question)
    }

    fun offerComposerDraft(question: String, category: String) {
        if (!isVisible || accountEpoch != AccountScopedData.epoch.intValue || question.isBlank()) return
        val owner = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid ?: return
        AskDraftHandoff.offer(owner, question, category)
    }

    fun draftFromBank(question: String, topic: AskQuestionBank.Topic) {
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
        offerComposerDraft(question, topic.askCategory)
    }

    fun clearHeldQuestion() {
        awaitingPersonForLove = false
        pendingLoveQuestion = null
        pendingLoveCategory = null
        pendingDeeperAnswerId = null
        pendingPersonOwner = null
    }

    // Return to the original topic and preserve the depth requested before opening the editor.
    LaunchedEffect(yourPerson) {
        if (yourPerson != null && awaitingPersonForLove) {
            val pending = pendingLoveQuestion
            val category = pendingLoveCategory ?: "Love"
            val deeperAnswerId = pendingDeeperAnswerId
            val owner = pendingPersonOwner
            clearHeldQuestion()
            if (owner != null && owner == AuthManager.getCurrentUser()?.uid &&
                accountEpoch == AccountScopedData.epoch.intValue) {
                viewModel.setCategory(category)
                if (!pending.isNullOrBlank()) submitQuestion(pending, deeperAnswerId)
            }
        }
    }

    // The editor was closed without saving anyone: forget the pending Love question.
    LaunchedEffect(personEditorOpen) {
        if (!personEditorOpen && awaitingPersonForLove && YourPerson.current.value == null) {
            // Give the save a frame to land before deciding nothing was saved.
            delay(300)
            if (YourPerson.current.value == null) {
                clearHeldQuestion()
            }
        }
    }

    // Discovery is already on the page. The full library opens when the reader asks for it;
    // an automatic sheet would cover both those questions and the composer.

    LaunchedEffect(SubscriptionManager.autoSubmitQuestion.value, SubscriptionManager.autoCategory.value, recoveryStatus) {
        if (recoveryStatus == AskRecoveryStatus.CHECKING) return@LaunchedEffect
        val autoCategory = AskQuestionBank.tabFor(SubscriptionManager.autoCategory.value)
        val autoQuery = SubscriptionManager.autoSubmitQuestion.value
        
        if (autoCategory.isNotEmpty()) {
            val premiumCategories = emptySet<String>()
            val isLocked = !isPremium && premiumCategories.contains(autoCategory)
            
            if (isLocked) {
                    viewModel.setCategory("Astrology") // fallback, shouldn't happen with unlocked UI but keep safe
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate(autoCategory))
            } else if (autoCategory == "Intimacy" && !isAdult) {
                // Under 18 there is no Intimacy; nothing to open.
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

    val offeredDraft by AskDraftHandoff.pending.collectAsState()
    var replaceDraft by remember { mutableStateOf<AskDraftHandoff.Draft?>(null) }

    fun acceptDraft(draft: AskDraftHandoff.Draft) {
        val owner = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
        val text = AskDraftHandoff.take(draft, owner) ?: return
        viewModel.setCategory(draft.topic)
        inputQuery = text
    }

    LaunchedEffect(offeredDraft, askState, isVisible) {
        val draft = offeredDraft ?: return@LaunchedEffect
        if (!isVisible || askState != AskState.IDLE) return@LaunchedEffect
        val owner = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid
        if (draft.owner != owner) {
            AskDraftHandoff.take(draft, owner)
            return@LaunchedEffect
        }
        if (inputQuery.isBlank()) acceptDraft(draft) else replaceDraft = draft
    }

    replaceDraft?.takeIf { it === offeredDraft && isVisible &&
        it.owner == AuthManager.getCurrentUser()?.uid }?.let { draft ->
        fun keepCurrent() {
            AskDraftHandoff.take(draft, AuthManager.getCurrentUser()?.uid)
            replaceDraft = null
        }
        com.orbitara.astrology.ui.components.OrbitaraDialog(
            onDismissRequest = ::keepCurrent,
            title = "Replace your Ask draft?",
            message = "Keep what you were writing or replace it with the suggested question.",
            actions = listOf(
                com.orbitara.astrology.ui.components.OrbitaraDialogAction("Keep current draft", role = com.orbitara.astrology.ui.components.ActionRole.Cancel) { keepCurrent() },
                com.orbitara.astrology.ui.components.OrbitaraDialogAction("Use new question") {
                    if (viewModel.askState.value == AskState.IDLE) acceptDraft(draft)
                    replaceDraft = null
                },
            ),
        )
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

    val readingProgress by viewModel.readingProgress.collectAsState()


    // ───────────────────────────────────────────────────────────── the reading room (UI)

    val a = rememberAskPalette()
    val motionPrefs = LocalMotionPreferences.current
    val isKeyboardOpen = WindowInsets.isImeVisible

    // The live Moon line left Ask: Today and Explore already carry it.

    // Readings completed today, and the milestone acknowledgement.
    var readingsToday by remember { mutableIntStateOf(AskSessionStats.readingsToday(context)) }
    var showSharePrompt by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showInviteStudio by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    if (confirmDiscardRecovery && needsRecovery && askState == AskState.IDLE) {
        com.orbitara.astrology.ui.components.OrbitaraDialog(
            onDismissRequest = { confirmDiscardRecovery = false },
            title = "Remove saved question?",
            message = "This removes the saved request from this phone. You may lose access to an outstanding reply here.",
            actions = listOf(
                com.orbitara.astrology.ui.components.OrbitaraDialogAction("Keep question", role = com.orbitara.astrology.ui.components.ActionRole.Cancel) { confirmDiscardRecovery = false },
                com.orbitara.astrology.ui.components.OrbitaraDialogAction("Remove", role = com.orbitara.astrology.ui.components.ActionRole.Destructive) {
                    confirmDiscardRecovery = false
                    viewModel.discardRecovery(context)
                },
            ),
        )
    }
    if (showInviteStudio) com.orbitara.astrology.ui.components.InviteShareSheet { showInviteStudio = false }
    if (showSharePrompt) com.orbitara.astrology.ui.components.ShareMomentDialog(
        onShare = { showSharePrompt = false },
        onDismiss = { showSharePrompt = false; SharePromptPolicy.recordDismissed(context) },
    )
    var rewardMessage by remember { mutableStateOf<String?>(null) }
    // One quiet suggestion after an answer, for the part of the app that fits the question.
    var nudge by remember { mutableStateOf<com.orbitara.astrology.data.FeatureNudges.Nudge?>(null) }
    // The report line: only for a question about exactly what a report covers, written from the
    // reader's own computed year and chart. Worked out quietly after the screen settles.
    var reportOffer by remember { mutableStateOf<com.orbitara.astrology.data.ReportBridge.Offer?>(null) }
    val westernChart by androidx.compose.runtime.produceState<com.orbitara.astrology.data.reports.WesternChart?>(null, userProfile) {
        delay(2_500)
        value = runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                com.orbitara.astrology.data.reports.WesternCharts.castProfile(userProfile)
            }
        }.getOrNull()
    }
    val yearFacts by androidx.compose.runtime.produceState<com.orbitara.astrology.data.reports.YearFacts?>(null, westernChart) {
        val chart = westernChart ?: return@produceState
        if (SubscriptionManager.hasForecast2027Access) return@produceState
        value = runCatching {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                com.orbitara.astrology.data.reports.Year2027Facts.build(chart, java.util.Locale.getDefault().toLanguageTag())
            }
        }.getOrNull()
    }
    var lastSeenState by remember { mutableStateOf(askState) }
    LaunchedEffect(askState) {
        val landed = lastSeenState == AskState.RESPONDING && askState == AskState.IDLE
        lastSeenState = askState
        if (landed) {
            val last = viewModel.messages.value.lastOrNull()
            if (last != null && last.sender != "user" && last.type == MessageType.TEXT) {
                val n = AskSessionStats.recordReading(context)
                com.orbitara.astrology.data.OpsTelemetry.firstInsight()
                readingsToday = n
                haptic.play(HapticFeedbackType.Success)
                AskSessionStats.milestoneLine(n)?.let { rewardMessage = it }
                val asked = viewModel.messages.value.lastOrNull { it.sender == "user" }?.text.orEmpty()
                reportOffer = runCatching {
                    com.orbitara.astrology.data.ReportBridge.after(
                        context, asked,
                        person = com.orbitara.astrology.data.partner.YourPerson.current.value?.name,
                        owned = buildSet {
                            if (SubscriptionManager.hasForecast2027Access) add(com.orbitara.astrology.data.ReportBridge.Report.YEAR_2027)
                            if (SubscriptionManager.hasNatalChartAccess) add(com.orbitara.astrology.data.ReportBridge.Report.NATAL)
                        },
                        facts = yearFacts,
                        chart = westernChart,
                    )
                }.getOrNull()
                if (reportOffer == null) nudge = runCatching {
                    com.orbitara.astrology.data.FeatureNudges.after(
                        context, asked,
                        person = com.orbitara.astrology.data.partner.YourPerson.current.value?.name?.substringBefore(' ')?.takeIf { it.isNotBlank() },
                        ownsYear2027 = SubscriptionManager.hasForecast2027Access,
                    )
                }.getOrNull()
                // Invite at a high point: the second answer of the day, within the policy's limits.
                if (n == 2) {
                    delay(1800)
                    if (inputQuery.isBlank() && shareDraft == null && !showInviteStudio &&
                        !SubscriptionManager.showWalletDialog.value && !SubscriptionManager.showPaywallDialog.value &&
                        SharePromptPolicy.claimShowing(context)) showSharePrompt = true
                }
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
        // Love opens without a person: the empty state offers both "add someone" and the
        // questions a single reader can ask about themselves.
        if (category == "Love" && YourPerson.current.value != null) {
            openLove(null)
            return
        }
        if (category == "Intimacy" && !isAdult) return
        // Free readers may open the Intimacy tab and read its questions; the paywall comes when
        // they ask one.
        viewModel.setCategory(category)
    }

    val askPlate = com.orbitara.astrology.ui.components.sky.rememberSkyPlate("ask")
    Box(modifier = modifier.fillMaxSize().background(a.canvas)) {
        // Leave long answers on quiet paper. Keep the celestial plate for the welcome state.
        if (chatMessages.isEmpty()) {
            com.orbitara.astrology.ui.components.sky.EngravedSky(
                plate = askPlate,
                placement = com.orbitara.astrology.ui.components.sky.SkyPlacement.Center,
                intensity = 0.5f,
            )
        }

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
                    .padding(start = 24.dp, end = 20.dp, top = 8.dp),
                verticalAlignment = if (inConversation) Alignment.CenterVertically else Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    if (!inConversation) {
                        Text(
                            text = "${sign.symbol}\uFE0E ${sign.name.uppercase()} SUN",
                            style = OrbitaraEyebrow.copy(fontSize = 12.sp),
                            color = a.gold,
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    // The astrologer's name, the same size whether or not a conversation has
                    // started, so the header never jumps. The "i" is set inside the line, after
                    // the last word, so on a narrow phone it wraps with the name instead of
                    // pushing it; the whole name is the button, so the target is generous.
                    Text(
                        text = androidx.compose.ui.text.buildAnnotatedString {
                            append("Orbitara astrologer")
                            append("\u2009")
                            appendInlineContent("info", "(i)")
                        },
                        inlineContent = mapOf(
                            "info" to androidx.compose.foundation.text.InlineTextContent(
                                androidx.compose.ui.text.Placeholder(
                                    width = 22.sp,
                                    height = 22.sp,
                                    placeholderVerticalAlign = androidx.compose.ui.text.PlaceholderVerticalAlign.TextCenter,
                                ),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(OrbitaraIcons.Info, contentDescription = null, tint = a.gold, modifier = Modifier.size(16.dp))
                                }
                            },
                        ),
                        style = AskSerif.copy(
                            fontSize = 24.sp,
                            lineHeight = 28.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = (-0.3).sp,
                        ),
                        color = a.ink,
                        maxLines = 2,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                role = Role.Button,
                                onClickLabel = "How Ask reads your chart",
                            ) {
                                haptic.play(HapticFeedbackType.Selection)
                                showAstrologerDisclosure = true
                            }
                            .wrapContentHeight(Alignment.CenterVertically)
                            .semantics { contentDescription = "Orbitara astrologer. How Ask reads your chart" },
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // The eraser: clears the chat and brings back Ask's opening screen.
                        if (inConversation) {
                            val eraserContext = androidx.compose.ui.platform.LocalContext.current
                            androidx.compose.material3.IconButton(
                                onClick = {
                                    haptic.play(HapticFeedbackType.Medium)
                                    viewModel.clearConversation(eraserContext)
                                },
                                enabled = askState == com.orbitara.astrology.viewmodel.AskState.IDLE,
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(OrbitaraIcons.Eraser, contentDescription = "Clear chat", tint = a.inkSecondary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                        DeepReadingPill(isPremium = isPremium)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        QuestionMeter(
                            label = if (isPremium) confirmedProQuestions?.let { "$it left today" } ?: "Questions"
                            else if (questionsRemaining == 1) "1 question" else "$questionsRemaining questions",
                            enabled = askState == AskState.IDLE,
                        ) { SubscriptionManager.showWalletDialog.value = true }
                    }
                }
            }
            Spacer(Modifier.height(if (inConversation) 6.dp else 12.dp))
            if (!inConversation) AskCategoryRail(
                categories = AskQuestionBank.askTabsFor(isAdult),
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
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                if (chatMessages.isEmpty() && askState == AskState.IDLE && !needsRecovery) {
                    item(key = "hero") {
                        val isIntimacyTab = selectedCategory == AskQuestionBank.INTIMACY_TAB
                        var intimacyAll by remember(selectedCategory) { mutableStateOf(false) }
                        if (selectedCategory == "Love" && yourPerson == null) {
                            AskPersonPrompt(
                                onAdd = { openLove(null) },
                                soloQuestions = suggestedFollowUps.take(3),
                                onSolo = { submitQuestion(it) },
                                onSeeAll = { libraryTopicName = AskQuestionBank.Topic.LOVE.name },
                            )
                        } else {
                            AskEmptyHero(
                                firstName = userProfile.name.trim().split(" ").firstOrNull().orEmpty(),
                                // Three, the same all day. More read as a menu; the rest are
                                // behind the composer's ideas button.
                                openers = if (isIntimacyTab && intimacyAll) (suggestedFollowUps + AskQuestionBank.intimacy).distinct()
                                    else suggestedFollowUps.take(if (isIntimacyTab) 5 else 3),
                                onOpener = { submitQuestion(it) },
                                // The whole bank, one tap away: the library on this topic, or on
                                // Intimacy (which the library does not hold) every question in place.
                                onSeeAll = when {
                                    isIntimacyTab -> if (intimacyAll) null else ({ intimacyAll = true })
                                    else -> ({ libraryTopicName = (AskQuestionBank.topicForTab(selectedCategory) ?: AskQuestionBank.Topic.SELF).name })
                                },
                                trait = remember(westernChart) {
                                    westernChart?.let { com.orbitara.astrology.data.RelatableTraits.forDay(it) }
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
                        msg.id == fundedNotice?.id -> Unit
                        msg.type == MessageType.SYSTEM_NOTICE -> SystemNoticeCard(
                            kind = msg.noticeKind ?: SystemNoticeKind.REQUEST_FAILED,
                            text = msg.text,
                            balance = msg.noticeBalance,
                            onGetPro = { SubscriptionManager.showPaywall(PaywallContext.AskLimit) },
                            onTopUp = { SubscriptionManager.showWalletDialog.value = true },
                            onRetry = if (viewModel.canRetry(msg.id)) {
                                { viewModel.retryLastQuestion(msg.id, context) }
                            } else null,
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
                                    confirmedDeep = msg.confirmedDeepReading,
                                    onTypingDone = { viewModel.onTypewriterComplete(msg.id) },
                                )
                                if (isLastBeat && !msg.showTypewriter && cleanText.length > 30) {
                                    var observed by androidx.compose.runtime.saveable.rememberSaveable(msg.id) { mutableStateOf(false) }
                                    LaunchedEffect(msg.id) {
                                        if (!observed) { observed = true; AnalyticsManager.logReadingStarted(AnalyticsManager.ReadingKind.Ask) }
                                    }
                                    val fullAnswer = remember(chatMessages.size, msg.id) { answerTextEndingAt(chatMessages, index) }
                                    ReadingBasisNote(msg.readingBasis, readingKey = msg.id)
                                    Spacer(Modifier.height(14.dp))
                                    AskAnswerActions(
                                        text = fullAnswer,
                                        saved = SavedReading.id(msg.id) in savedReadingIds,
                                        saving = savingReadingId == msg.id,
                                        onSave = {
                                            if (savingReadingId == null) {
                                                savingReadingId = msg.id
                                                val question = chatMessages.take(index).lastOrNull { it.sender == "user" }?.text.orEmpty()
                                                coroutineScope.launch {
                                                    try {
                                                        withContext(Dispatchers.IO) {
                                                            JournalManager.saveEntry(context, SavedReading.entry(msg.id, question, fullAnswer))
                                                        }
                                                        haptic.play(HapticFeedbackType.Success)
                                                        AnalyticsManager.logFeatureUsed("ask_save_to_journal")
                                                        // Kept an answer: the reader liked it. Play decides whether to show anything.
                                                        com.orbitara.astrology.utils.ReviewPrompter.requestReview(context, "ask_answer_saved")
                                                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                                                        throw cancelled
                                                    } catch (_: Exception) {
                                                        com.orbitara.astrology.ui.components.OrbitaraToastController.showWarning("Couldn't save this reading", "Please try again.")
                                                    } finally {
                                                        savingReadingId = null
                                                    }
                                                }
                                            }
                                        },
                                        onShare = {
                                            haptic.play(HapticFeedbackType.Medium)
                                            shareDraft = com.orbitara.astrology.ui.components.ReadingShareDraft(
                                                title = "A personal reading", body = fullAnswer,
                                                name = userProfile.name.substringBefore(' '),
                                                provenance = msg.readingBasis?.evidence?.map { it.title }.orEmpty(),
                                                sign = userProfile.zodiacSign?.name.orEmpty(),
                                            )
                                        },
                                        listen = {
                                            com.orbitara.astrology.ui.components.CelestialVoiceButton(
                                                textToSpeak = fullAnswer,
                                                utteranceId = "chat_${msg.id}",
                                                size = 48.dp,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                readingProgress?.let { progress ->
                    item(key = "thinking") {
                        AskReadingStatus(progress = progress, isVisible = isVisible)
                    }
                }

                if (needsRecovery && askState == AskState.IDLE) {
                    item(key = "saved-ask-recovery") {
                        SavedAskRecoveryCard(
                            status = recoveryStatus,
                            funded = fundedNotice != null,
                            retryInSeconds = cooldownRemaining,
                            onContinue = {
                                if (recoveryStatus == AskRecoveryStatus.UNAVAILABLE) viewModel.readRecovery(context, retryWrite = true)
                                else viewModel.resumeRecovery(userProfile, context)
                            },
                            onRemove = { confirmDiscardRecovery = true },
                        )
                    }
                }

                val lastMsg = chatMessages.lastOrNull()
                // The newest answer can be read again as a Deep Reading: the same question, the
                // fuller consultation. It leads "Keep going". Pro readers get it at once; free
                // readers see what Pro adds. Never under an answer that was already a deep one.
                val canReadDeeper = lastMsg?.let { viewModel.deepQuestionFor(it.id) != null } == true
                if (askState == AskState.IDLE && lastMsg != null && lastMsg.sender != "user" &&
                    canReadDeeper && !isKeyboardOpen
                ) {
                    item(key = "followups_${lastMsg.id}") {
                        // No suggested follow-ups: the answer ends with its own question to the reader.
                        AskFollowUpDeck(
                            questions = emptyList(),
                            onPick = { submitQuestion(it) },
                            lead = "Read this deeper".takeIf { canReadDeeper },
                            leadDetail = "Uses 1 question".takeIf { isPremium },
                            onLead = {
                                AnalyticsManager.logFeatureUsed("ask_read_deeper")
                                if (isPremium) {
                                    viewModel.deepQuestionFor(lastMsg.id)?.let { question ->
                                        submitQuestion(question, lastMsg.id)
                                    }
                                } else {
                                    SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Deep Reading"))
                                }
                            },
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
                visible = autoSuggestions.isNotEmpty() && isKeyboardOpen &&
                    askState == AskState.IDLE && recoveryStatus == AskRecoveryStatus.CLEAR,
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
                                    if (viewModel.askState.value != AskState.IDLE ||
                                        viewModel.recoveryStatus.value != AskRecoveryStatus.CLEAR ||
                                        accountEpoch != AccountScopedData.epoch.intValue) return@pressable
                                    val topic = suggestPool[suggestion] ?: return@pressable
                                    viewModel.setCategory(topic.askCategory)
                                    inputQuery = suggestion
                                }
                                .padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = suggestion,
                                style = AskSans.copy(fontSize = 15.sp),
                                color = a.ink,
                                modifier = Modifier.weight(1f),
                                maxLines = 2,
                            )
                            Icon(OrbitaraIcons.ArrowUpLeft, contentDescription = null, tint = a.inkMuted, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            // ── The report line: the end of the answer, never a popup ──
            AnimatedVisibility(
                visible = reportOffer != null && askState == AskState.IDLE && !showSharePrompt,
                enter = fadeIn(tween(420, delayMillis = 650, easing = FastOutSlowInEasing)) +
                    expandVertically(tween(420, delayMillis = 650, easing = FastOutSlowInEasing)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(160)),
            ) {
                reportOffer?.let { o ->
                    ReportBridgeLine(
                        offer = o,
                        onAction = {
                            reportOffer = null
                            com.orbitara.astrology.data.AnalyticsManager.logFeatureUsed("ask_report_${o.report.name.lowercase()}")
                            when (o.report) {
                                com.orbitara.astrology.data.ReportBridge.Report.YEAR_2027 ->
                                    SubscriptionManager.showForecast2027Paywall.value = true
                                com.orbitara.astrology.data.ReportBridge.Report.NATAL ->
                                    SubscriptionManager.showNatalChartUnlock.value = true
                                com.orbitara.astrology.data.ReportBridge.Report.COMPATIBILITY ->
                                    com.orbitara.astrology.data.DeepLinkRouter.handle(context, android.net.Uri.parse("orbitara://match"))
                            }
                        },
                        onDismiss = {
                            com.orbitara.astrology.data.ReportBridge.closed(context, o.report)
                            reportOffer = null
                        },
                    )
                }
            }

            // ── A quiet suggestion, gone as soon as the next question is asked ──
            AnimatedVisibility(
                visible = reportOffer == null && nudge != null && askState == AskState.IDLE && !showSharePrompt,
                enter = expandVertically() + fadeIn(tween(240)),
                exit = shrinkVertically() + fadeOut(tween(160)),
            ) {
                nudge?.let { n ->
                    FeatureNudgeLine(
                        line = n.line,
                        action = n.action,
                        onAction = {
                            nudge = null
                            com.orbitara.astrology.data.AnalyticsManager.logFeatureUsed("ask_nudge_${n.feature.name.lowercase()}")
                            when (n.feature) {
                                com.orbitara.astrology.data.FeatureNudges.Feature.ORBA -> onNavigateToOrba()
                                com.orbitara.astrology.data.FeatureNudges.Feature.INTIMACY -> {
                                    if (isPremium) inputQuery = "What is my biggest vulnerability in intimacy?"
                                    else SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy"))
                                }
                                else -> com.orbitara.astrology.data.DeepLinkRouter.handle(context, android.net.Uri.parse(n.feature.link))
                            }
                        },
                        onDismiss = {
                            com.orbitara.astrology.data.FeatureNudges.closed(context, n.feature)
                            nudge = null
                        },
                    )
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

            // ── Composer ──
            val navBarBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val isInCooldown = cooldownRemaining > 0
            val busy = askState != AskState.IDLE
            val canSend = inputQuery.isNotBlank() && !busy && !isInCooldown && !isOverWordLimit && !isOverLength &&
                recoveryStatus == AskRecoveryStatus.CLEAR
            AskComposer(
                value = inputQuery,
                onValueChange = { inputQuery = it },
                canSend = canSend,
                busy = busy,
                // About how long an answer takes, for the timer in the send button.
                answerSeconds = if (readingProgress?.deep == true) 20 else 10,
                cooldownSeconds = if (isInCooldown) cooldownRemaining else 0,
                cooldownProgress = if (isInCooldown) (cooldownRemaining.toFloat() / AskViewModel.COOLDOWN_SECONDS.toFloat()).coerceIn(0f, 1f) else 0f,
                caption = when {
                    isOverLength -> "Keep your question to 6,000 characters or fewer."
                    showWordCount -> "$wordCount / ${AskViewModel.FREE_WORD_LIMIT} words on the free plan"
                    else -> null
                },
                onLongerQuestions = if (isOverWordLimit && !isOverLength && !busy &&
                    recoveryStatus == AskRecoveryStatus.CLEAR && AuthManager.getCurrentUser()?.isAnonymous == false) {
                    {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                        SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Longer questions"))
                    }
                } else null,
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
                    bottom = if (isKeyboardOpen) 10.dp else (navBarBottom + 64.dp + com.orbitara.astrology.ui.main.mainDockExtraHeight()),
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
                        .padding(bottom = 170.dp + com.orbitara.astrology.ui.main.mainDockExtraHeight())
                        .clip(RoundedCornerShape(50))
                        .background(a.surfaceRaised)
                        .border(0.8.dp, a.hairline, RoundedCornerShape(50))
                        .clickable { snackbarMessage = null }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OrbitMark(size = 14.dp, color = a.gold)
                    Spacer(Modifier.width(10.dp))
                    Text(text = msg, style = AskSans.copy(fontSize = 13.sp, lineHeight = 18.sp), color = a.ink)
                }
            }
        }

        if (showAstrologerDisclosure) {
            com.orbitara.astrology.ui.components.AstrologerDisclosureSheet(
                onDismiss = { showAstrologerDisclosure = false },
            )
        }
        if (showOutOfQuestionsSheet) {
            DailyQuestionDepletedSheet(
                canContinueConversation = canContinueConversation,
                onDismiss = { showOutOfQuestionsSheet = false },
                onInvite = { showInviteStudio = true },
                onUpgradePro = {
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.AskLimit)
                },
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
            onPick = { question, topic -> draftFromBank(question, topic) },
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
                onPick = { question, picked -> draftFromBank(question, picked) },
                onLockedTopic = {
                    libraryTopicName = null
                    SubscriptionManager.showPaywall(com.orbitara.astrology.data.PaywallContext.FeatureGate("Intimacy"))
                },
            )
        }

        if (showVoiceRecordingSheet) {
            CelestialVoiceRecordingSheet(
                onUseQuestion = { transcribed ->
                    showVoiceRecordingSheet = false
                    if (viewModel.recoveryStatus.value == AskRecoveryStatus.CLEAR) {
                        offerComposerDraft(transcribed, viewModel.selectedCategory.value)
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
        // No logo mark here: the pill is a plain switch. Only the lock says "Pro" to free readers.
        if (!isPremium) {
            Icon(OrbitaraIcons.Lock, contentDescription = null, tint = ink, modifier = Modifier.size(11.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = if (isDeepActive) "Deep Reading on" else "Deep Reading",
            style = AskSans.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
            color = ink,
        )
    }
}

/**
 * What the reader has left, stated once: one number for everyone. Pro's daily questions and
 * any bought or earned questions are added together (see SubscriptionManager.questionsAvailable).
 */
@Composable
private fun QuestionMeter(label: String, enabled: Boolean, onClick: () -> Unit) {
    val a = rememberAskPalette()
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = "$label. View question balance and packs" },
        contentPadding = PaddingValues(horizontal = 8.dp),
    ) {
        Text(label, style = AskSans.copy(fontSize = 12.sp), color = if (enabled) a.gold else a.inkMuted)
    }
}

/** A suggestion after an answer: one serif line, a gold action, a close. Between hairlines. */
@Composable
private fun FeatureNudgeLine(line: String, action: String, onAction: () -> Unit, onDismiss: () -> Unit) {
    val a = rememberAskPalette()
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        com.orbitara.astrology.ui.home.today.TodayHairline()
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
                Text(line, style = OrbitaraRitual.copy(fontSize = 16.sp, lineHeight = 21.sp), color = a.inkSecondary)
                Text(
                    action,
                    style = AskSans.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
                    color = a.gold,
                    modifier = Modifier.heightIn(min = 36.dp).pressable(haptic = HapticFeedbackType.Light, onClick = onAction)
                        .padding(top = 8.dp),
                )
            }
            Box(
                Modifier.size(44.dp).clip(CircleShape).pressable(haptic = HapticFeedbackType.Light, onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(OrbitaraIcons.Close, contentDescription = "Not now", tint = a.inkMuted, modifier = Modifier.size(15.dp))
            }
        }
        com.orbitara.astrology.ui.home.today.TodayHairline()
    }
}

/**
 * The report line under an answer. Typeset like the end of a page rather than a banner: a small
 * gold label, one serif sentence, the fact it rests on in mono, and a quiet text link. No box,
 * no shadow, no badge; the hairlines are the only frame.
 */
@Composable
private fun ReportBridgeLine(
    offer: com.orbitara.astrology.data.ReportBridge.Offer,
    onAction: () -> Unit,
    onDismiss: () -> Unit,
) {
    val a = rememberAskPalette()
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 6.dp)) {
        com.orbitara.astrology.ui.home.today.TodayHairline()
        Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    offer.eyebrow,
                    style = AskSans.copy(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.6.sp),
                    color = a.gold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                )
                Box(
                    Modifier.size(36.dp).clip(CircleShape).pressable(haptic = HapticFeedbackType.Light, onClick = onDismiss),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(OrbitaraIcons.Close, contentDescription = "Not now", tint = a.inkMuted, modifier = Modifier.size(13.dp))
                }
            }
            Text(
                offer.line,
                style = TextStyle(fontFamily = OrbitaraSerifFamily, fontWeight = FontWeight.Normal, fontSize = 18.sp, lineHeight = 25.sp),
                color = a.ink,
                modifier = Modifier.padding(top = 2.dp, end = 12.dp),
            )
            offer.receipt?.let {
                Text(
                    it,
                    style = OrbitaraTechnical.copy(fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.6.sp),
                    color = a.inkSecondary,
                    modifier = Modifier.padding(top = 10.dp),
                )
            }
            Row(
                Modifier.padding(top = 8.dp).heightIn(min = 44.dp)
                    .pressable(haptic = HapticFeedbackType.Light, onClick = onAction),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(offer.action, style = AskSans.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium), color = a.gold)
            }
        }
        com.orbitara.astrology.ui.home.today.TodayHairline()
    }
}

@Composable
private fun AskEmptyHero(
    firstName: String,
    openers: List<String>,
    onOpener: (String) -> Unit,
    trait: com.orbitara.astrology.data.RelatableTraits.Trait? = null,
    onSeeAll: (() -> Unit)? = null,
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
        Spacer(Modifier.height(10.dp))
        // The page's title, in the astrologer's voice. Home already says hello; this one asks.
        Text(
            text = if (firstName.isNotBlank()) "Go on, $firstName. Ask it." else "Go on. Ask it.",
            style = AskSerif.copy(fontSize = 40.sp, lineHeight = 44.sp, lineBreak = androidx.compose.ui.text.style.LineBreak.Heading),
            color = a.ink,
        )
        // A line about the reader, from a placement they rarely see written about. It arrives once
        // the chart is cast, and leads straight into the question it raises.
        AnimatedVisibility(
            visible = trait != null,
            enter = fadeIn(tween(520, easing = FastOutSlowInEasing)) + expandVertically(tween(520, easing = FastOutSlowInEasing)),
        ) {
            trait?.let { t ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 26.dp)
                        .pressable(haptic = HapticFeedbackType.Light, onClick = { onOpener(t.question) })
                        .semantics { contentDescription = "Sounds like you. ${t.line} Ask about it." },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "SOUNDS LIKE YOU",
                            style = AskSans.copy(fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, letterSpacing = 1.6.sp),
                            color = a.gold,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            t.receipt,
                            style = AskSans.copy(fontSize = 12.sp, lineHeight = 15.sp, letterSpacing = 1.6.sp),
                            color = a.inkMuted,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        t.line,
                        style = AskSerif.copy(fontSize = 21.sp, lineHeight = 28.sp, fontStyle = FontStyle.Italic),
                        color = a.ink,
                    )
                    Row(Modifier.padding(top = 8.dp).heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Ask why", style = AskSans.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium), color = a.gold)
                    }
                }
            }
        }

        // The openers, set like Today's: serif questions between hairlines, no box, no arrows.
        if (openers.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            Box(Modifier.fillMaxWidth().height(0.8.dp).background(a.hairline))
            openers.forEachIndexed { i, question ->
                if (i > 0) Box(Modifier.fillMaxWidth().height(0.8.dp).background(a.hairline))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressable(haptic = HapticFeedbackType.Light, onClick = { onOpener(question) })
                        .semantics { contentDescription = "Ask: $question" }
                        .padding(vertical = 16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = question,
                        style = com.orbitara.astrology.theme.ReadingTypography.forText(question, AskSerif.copy(fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Normal)),
                        color = a.ink,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(0.8.dp).background(a.hairline))
            onSeeAll?.let { SeeAllQuestions(onClick = it) }
        }
    }
}

/** One quiet gold line under the starting questions that opens every question there is. */
@Composable
private fun SeeAllQuestions(onClick: () -> Unit) {
    val a = rememberAskPalette()
    Text(
        text = "See all questions",
        style = AskSans.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
        color = a.gold,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .pressable(haptic = HapticFeedbackType.Light, onClick = onClick)
            .semantics { contentDescription = "See all questions" }
            .padding(vertical = 14.dp),
    )
}

@Composable
private fun AskPersonPrompt(
    onAdd: () -> Unit,
    soloQuestions: List<String> = emptyList(),
    onSolo: (String) -> Unit = {},
    onSeeAll: (() -> Unit)? = null,
) {
    val a = rememberAskPalette()
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text(
            text = "Someone specific?",
            style = AskSerif.copy(fontSize = 30.sp, lineHeight = 36.sp),
            color = a.ink,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Add their name and birthday once. Every love question then reads the two of you together: where you click, where you clash, and when it gets easier.",
            style = AskSans.copy(fontSize = 15.sp, lineHeight = 22.sp),
            color = a.inkSecondary,
        )
        Spacer(Modifier.height(22.dp))
        com.orbitara.astrology.ui.home.today.TodayPrimaryPill(text = "Add someone", onClick = onAdd)

        if (soloQuestions.isNotEmpty()) {
            Spacer(Modifier.height(30.dp))
            Text(text = "Or, just you", style = AskSerif.copy(fontSize = 18.sp, lineHeight = 23.sp, fontStyle = FontStyle.Italic), color = a.inkMuted)
            Spacer(Modifier.height(4.dp))
            soloQuestions.forEach { q ->
                Text(
                    text = q,
                    style = AskSerif.copy(fontSize = 18.sp, lineHeight = 24.sp),
                    color = a.ink,
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressable(haptic = HapticFeedbackType.Light) { onSolo(q) }
                        .padding(vertical = 10.dp),
                )
            }
            onSeeAll?.let { SeeAllQuestions(onClick = it) }
        }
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
    answerSeconds: Int,
    cooldownSeconds: Int,
    cooldownProgress: Float,
    caption: String?,
    onLongerQuestions: (() -> Unit)?,
    onSend: () -> Unit,
    onIdeas: () -> Unit,
    onMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    val motion = LocalMotionPreferences.current
    // One quiet placeholder. The old rotating examples moved under the cursor and read as noise.
    // An astrologer's invitation, not a search box.
    val placeholder = "Ask your astrologer…"
    var focused by remember { mutableStateOf(false) }
    // While an answer is written, the send button counts the seconds, with a ring that fills
    // over about how long an answer takes. Counting up, never down: a countdown that reaches
    // zero before the answer arrives would be a promise the app broke.
    var busyMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(busy) {
        busyMs = 0L
        if (!busy) return@LaunchedEffect
        val start = System.currentTimeMillis()
        while (true) {
            busyMs = System.currentTimeMillis() - start
            delay(100)
        }
    }
    val borderColor by animateColorAsState(
        targetValue = if (focused) a.gold.copy(alpha = 0.7f) else a.hairline,
        animationSpec = tween(220),
        label = "composer_border",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(30.dp))
                .background(a.surfaceRaised)
                .border(0.8.dp, borderColor, RoundedCornerShape(30.dp))
                .padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .pressable(haptic = HapticFeedbackType.Light, onClick = onIdeas),
                contentAlignment = Alignment.Center,
            ) {
                Icon(OrbitaraIcons.Compass, contentDescription = "Question ideas", tint = a.inkSecondary, modifier = Modifier.size(19.dp))
            }
            Spacer(Modifier.width(4.dp))
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = AskSans.copy(fontSize = 16.sp, lineHeight = 22.sp, color = a.ink),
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
                            Text(
                                text = placeholder,
                                style = AskSans.copy(fontSize = 16.sp, lineHeight = 22.sp),
                                color = a.inkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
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
                            .pressable(haptic = HapticFeedbackType.Light, onClick = onMic),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(OrbitaraIcons.Mic, contentDescription = "Ask with your voice", tint = a.inkSecondary, modifier = Modifier.size(19.dp))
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
                            busy -> {
                                val seconds = (busyMs / 1000).toInt()
                                val fill = (busyMs / (answerSeconds * 1000f)).coerceIn(0f, 1f)
                                Canvas(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .semantics { contentDescription = "Reading your chart, $seconds seconds" },
                                ) {
                                    drawArc(
                                        color = a.gold,
                                        startAngle = -90f,
                                        sweepAngle = 360f * fill,
                                        useCenter = false,
                                        style = Stroke(width = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round),
                                    )
                                }
                                Text(
                                    text = "${seconds}s",
                                    style = AskSans.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"),
                                    color = a.gold,
                                )
                            }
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
                                OrbitaraIcons.ArrowUp,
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
                style = AskSans.copy(fontSize = 12.sp),
                color = a.inkSecondary,
                modifier = Modifier.padding(top = 6.dp, start = 8.dp, end = 8.dp),
            )
        }
        if (onLongerQuestions != null) {
            TextButton(onClick = onLongerQuestions, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(contentColor = a.gold)) {
                Text("See Pro for longer questions")
            }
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

/**
 * Time to the free question's renewal at local midnight, in words: "6 hours", "40 minutes".
 * Not a ticking clock: seconds running down read as a game's timer, not a reading.
 */
@Composable
private fun rememberMidnightCountdown(): String {
    var seconds by remember { mutableLongStateOf(SubscriptionManager.getSecondsUntilMidnight()) }
    LaunchedEffect(Unit) {
        while (true) {
            seconds = SubscriptionManager.getSecondsUntilMidnight()
            kotlinx.coroutines.delay(30_000)
        }
    }
    return untilMidnightInWords(seconds)
}

internal fun untilMidnightInWords(seconds: Long): String = when {
    seconds >= 5_400 -> "${Math.round(seconds / 3_600.0)} hours"
    seconds > 60 -> "${(seconds + 59) / 60} minutes"
    else -> "a minute"
}

/** Serif numerals for the time to midnight: lining and tabular. */
private val CountdownNumerals = TextStyle(
    fontFamily = OrbitaraSerifFamily,
    fontWeight = FontWeight.Light,
    fontSize = 56.sp,
    lineHeight = 60.sp,
    letterSpacing = 1.sp,
    fontFeatureSettings = "lnum, tnum",
)

/**
 * The free question is used. Built like the voice sheet and the Today page: an eyebrow, the
 * one number that matters set large in the serif, a hairline, then the two ways forward as
 * pills. No boxes, no icon, no line explaining what the countdown already says.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DailyQuestionDepletedSheet(
    canContinueConversation: Boolean,
    onDismiss: () -> Unit,
    onUpgradePro: () -> Unit,
    onInvite: () -> Unit,
) {
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
    val countdown = rememberMidnightCountdown()

    // Real Pro and pack prices from the store; the lines only appear when the store has answered.
    val billing = SubscriptionManager.billingManager
    val annualPackage by billing?.yearlyProductDetails?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val proPrice = annualPackage?.price?.formatted
    val creditPackages by billing?.creditPackages?.collectAsState(initial = emptyMap())
        ?: remember { mutableStateOf(emptyMap()) }
    val packPrice = creditPackages[com.orbitara.astrology.data.CreditCatalog.packs.first().productId]?.price?.formatted

    ModalBottomSheet(
        contentWindowInsets = { com.orbitara.astrology.ui.components.stableSheetInsets() },
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = OrbitaraTheme.colors.canvas,
        dragHandle = { com.orbitara.astrology.ui.components.OrbitaraSheetHandle() },
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
    ) {
        DailyQuestionDepletedContent(
            countdown = countdown,
            proPrice = proPrice,
            packPrice = packPrice,
            onDismiss = onDismiss,
            onUpgradePro = onUpgradePro,
            onInvite = onInvite,
            canContinueConversation = canContinueConversation,
        )
    }
}

/** The sheet's content, separate so it can be rendered for review without a device. */
@Composable
internal fun DailyQuestionDepletedContent(
    countdown: String,
    proPrice: String?,
    packPrice: String?,
    onDismiss: () -> Unit,
    onUpgradePro: () -> Unit,
    onInvite: () -> Unit = {},
    canContinueConversation: Boolean = false,
) {
    val haptic = rememberHapticFeedback()
    val c = com.orbitara.astrology.ui.home.today.rememberTodayColors()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .sheetMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 14.dp, bottom = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        com.orbitara.astrology.ui.home.today.TodayEyebrow("Today's question is used")
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Your next one opens in",
            style = OrbitaraRitual.copy(fontSize = 24.sp, lineHeight = 30.sp),
            color = c.inkSecondary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = countdown,
            style = CountdownNumerals,
            color = c.ink,
            modifier = Modifier.semantics { contentDescription = "Next question in $countdown" },
        )
        Spacer(Modifier.height(26.dp))
        com.orbitara.astrology.ui.home.today.TodayHairline()
        Spacer(Modifier.height(26.dp))

        com.orbitara.astrology.ui.home.today.TodayPrimaryPill(
            text = if (canContinueConversation) "Keep this conversation going"
                else "Get ${SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions a day",
            onClick = {
                haptic.play(HapticFeedbackType.Medium)
                onDismiss()
                onUpgradePro()
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (proPrice != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Pro, from $proPrice a year",
                style = com.orbitara.astrology.ui.home.today.TodayCaption,
                color = c.inkMuted,
            )
        }
        Spacer(Modifier.height(14.dp))
        com.orbitara.astrology.ui.home.today.TodaySecondaryPill(
            text = if (packPrice != null) "A question pack, from $packPrice" else "A question pack",
            onClick = {
                haptic.play(HapticFeedbackType.Selection)
                onDismiss()
                SubscriptionManager.showWalletDialog.value = true
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        // The free way forward: a friend joins, both readers get questions.
        val context = androidx.compose.ui.platform.LocalContext.current
        Text(
            text = "Or invite a friend: ${com.orbitara.astrology.data.ReferralManager.rewardQuestions} free questions each",
            style = OrbitaraRitual.copy(fontSize = 18.sp, lineHeight = 23.sp, fontFeatureSettings = "lnum"),
            color = c.gold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .pressable(haptic = HapticFeedbackType.Light, onClick = {
                    onDismiss()
                    onInvite()
                })
                .padding(horizontal = 12.dp, vertical = 12.dp),
        )
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .pressable(haptic = HapticFeedbackType.Light, onClick = onDismiss)
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Not now", style = com.orbitara.astrology.ui.home.today.TodayCaption.copy(fontSize = 15.sp), color = c.inkMuted)
        }
    }
}

/** Above the input once the free question is used: one quiet line, no box. */
@Composable
private fun DailyQuestionCountdownBanner(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val a = rememberAskPalette()
    val countdown = rememberMidnightCountdown()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .heightIn(min = 40.dp)
            .pressable(haptic = HapticFeedbackType.Light, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Next free question in ",
            style = AskSans.copy(fontSize = 13.sp),
            color = a.inkMuted,
        )
        Text(
            text = countdown,
            style = AskSans.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
            color = a.inkSecondary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = "Get more",
            style = AskSans.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = a.gold,
        )
    }
}
