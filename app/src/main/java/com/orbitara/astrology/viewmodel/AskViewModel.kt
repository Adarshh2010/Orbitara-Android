package com.orbitara.astrology.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import com.orbitara.astrology.data.AccountScopedData
import com.orbitara.astrology.notifications.NotificationPreferenceManager
import com.orbitara.astrology.notifications.NotificationSignals
import com.orbitara.astrology.data.AskReadingProgress
import com.orbitara.astrology.data.AskRecoveryStore
import com.orbitara.astrology.data.AuthManager
import com.orbitara.astrology.data.SavedAsk
import com.orbitara.astrology.data.AstrologerPersona
import com.orbitara.astrology.data.AskAuthConfigurationException
import com.orbitara.astrology.data.AskClientRequestException
import com.orbitara.astrology.data.AskNetworkException
import com.orbitara.astrology.data.AskReleasedException
import com.orbitara.astrology.data.AskSignInRequiredException
import com.orbitara.astrology.data.AskUpstreamException
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.PreGeneratedContent
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.PremiumRequiredException
import com.orbitara.astrology.data.boundedAskHistoryAnswer
import androidx.compose.runtime.Immutable
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlinx.serialization.Serializable

@Serializable
enum class MessageType {
    TEXT,
    COMPATIBILITY_CARD,
    NUMEROLOGY_CARD,

    /**
     * Something the app is telling the reader about their account or the connection — out of
     * credits, offline, a failed request. Rendered as a distinct card rather than a chat bubble.
     *
     * ## Why this is its own type
     *
     * Every one of these used to be appended as a [TEXT] message from
     * `AstrologerPersona.SENDER_ID`, which put "You don't have enough credits for another
     * question. Your balance is 10." in the same bubble, with the same avatar and the same voice,
     * as a reading. The astrologer appeared to be discussing the user's billing. That reads as a
     * broken product rather than a limit, and it wastes the one moment when a clear upgrade
     * prompt is genuinely welcome.
     *
     * Separating the type is also what lets these carry actions. A billing message the user can
     * only read is a dead end; the card this maps to offers the two routes out.
     */
    SYSTEM_NOTICE,
}

/**
 * What a [MessageType.SYSTEM_NOTICE] is about, so the card can offer the right way forward.
 *
 * Deliberately an enum rather than a free string: the actions attached to each case are the
 * product decision, and a string would let a future caller invent a notice with no route out of
 * it — which is the state this replaces.
 */
@Serializable
enum class SystemNoticeKind {
    /** The wallet cannot cover another question. Offers Pro and a top-up. */
    OUT_OF_CREDITS,

    /** A Pro reader has used today's questions. Offers a question pack, never Pro. */
    PRO_DAILY_CAP,

    /** The feature needs a subscription. Offers Pro. */
    PREMIUM_REQUIRED,

    /** /ask returned 401; usually project auth/App Check setup rather than user input. */
    AUTH_CONFIGURATION,

    /**
     * Nobody is signed in, so the request cannot be authenticated at all.
     *
     * Separate from [AUTH_CONFIGURATION] because the user can fix this one and cannot fix that
     * one. Anonymous sign-in is off for this project, so this is the state a fresh install is in.
     */
    SIGN_IN_REQUIRED,

    /** Device could not reach backend (offline, DNS, timeout). */
    NETWORK_UNAVAILABLE,

    /** Backend or model provider is overloaded (429/5xx). */
    UPSTREAM_UNAVAILABLE,

    /**
     * The request failed — offline, timeout, upstream error. Offers retry.
     *
     * This case is why the canned-content fallback had to go. `generateAskResponse` was called
     * with `PreGeneratedContent.askResponse(category)` as its fallback, which returns
     * category-generic advice ("In relationships, choose clarity over guessing...") already
     * formatted with a JSON follow-up array — the exact shape of a real answer. So a network
     * failure rendered generic guidance, with the typewriter animation, attributed to the
     * astrologer, as the response to whatever the user had actually asked. Indistinguishable
     * from a reading, and wrong about their question. Saying "this did not work" is both honest
     * and more useful.
     */
    REQUEST_FAILED,

    /** A high-stakes question that astrology must not answer as professional advice. */
    SAFETY_BOUNDARY,
}

internal data class AskFailureNotice(
    val kind: SystemNoticeKind,
    val text: String,
    val balance: Int,
)

internal fun mapAskFailureToNotice(error: Throwable, walletBalance: Int): AskFailureNotice {
    // An answer that failed is a setback: no review prompt for a while.
    com.orbitara.astrology.utils.ReviewPrompter.noteSetback()
    // This mapping is the fix for "chat is broken": previously every non-billing failure hit
    // one generic REQUEST_FAILED card, so 401 auth misconfiguration looked identical to a timeout.
    val isPro = com.orbitara.astrology.data.SubscriptionManager.isPremiumUser.value
    if (error is AskClientRequestException && error.statusCode == 402) {
        if (isPro) {
            return AskFailureNotice(
                kind = SystemNoticeKind.UPSTREAM_UNAVAILABLE,
                text = "Your astrologer couldn't answer just now. Please ask again.",
                balance = walletBalance,
            )
        }
        return AskFailureNotice(
            kind = SystemNoticeKind.OUT_OF_CREDITS,
            // The title already says they are out; this line says what Pro changes.
            text = "Pro gives you ${com.orbitara.astrology.data.SubscriptionManager.PREMIUM_FAIR_USE_DAILY_QUESTIONS} questions every day, and Deep Readings.",
            balance = 0,
        )
    }

    return when (error) {
        is com.orbitara.astrology.data.ProDailyCapException -> AskFailureNotice(
            kind = SystemNoticeKind.PRO_DAILY_CAP,
            text = error.message ?: "You've used today's Pro questions.",
            balance = walletBalance,
        )
        is PremiumRequiredException -> AskFailureNotice(
            kind = SystemNoticeKind.PREMIUM_REQUIRED,
            text = if (error.deepReading) "Deep Reading requires Pro. Your question is saved, and you haven’t used a question."
                else "This reading is part of Orbitara Pro.",
            balance = walletBalance,
        )
        is AskSignInRequiredException -> AskFailureNotice(
            kind = SystemNoticeKind.SIGN_IN_REQUIRED,
            // Names the screen, because the Ask tab has no sign-in control of its own and a
            // notice that only says "sign in" leaves the user hunting for where.
            text = "Sign in from the Profile tab to ask Orbitara a question. Your readings and " +
                "questions are tied to your account.",
            balance = walletBalance,
        )
        is AskAuthConfigurationException -> AskFailureNotice(
            kind = SystemNoticeKind.AUTH_CONFIGURATION,
            text = "We couldn't confirm it's you. Try again; if it keeps happening, " +
                "sign out and back in.",
            balance = walletBalance,
        )
        is AskReleasedException -> AskFailureNotice(
            kind = SystemNoticeKind.REQUEST_FAILED,
            text = "Orbitara returned the credit for this attempt. Your question is saved if you want to try again.",
            balance = walletBalance,
        )
        is AskUpstreamException -> {
            if (error.statusCode == 429) {
                AskFailureNotice(
                    kind = SystemNoticeKind.UPSTREAM_UNAVAILABLE,
                    text = "A few requests came in close together. Your question is saved.",
                    balance = walletBalance,
                )
            } else {
                AskFailureNotice(
                    kind = SystemNoticeKind.UPSTREAM_UNAVAILABLE,
                    text = "The reply service is busy. Your question is saved.",
                    balance = walletBalance,
                )
            }
        }
        is AskClientRequestException -> AskFailureNotice(
            kind = SystemNoticeKind.REQUEST_FAILED,
            text = if (error.statusCode == 409) "Try again in a moment to check for the original reply."
                else "The request couldn’t be completed. Try again.",
            balance = walletBalance,
        )
        is AskNetworkException,
        is SocketTimeoutException,
        is UnknownHostException,
        is IOException -> AskFailureNotice(
            kind = SystemNoticeKind.NETWORK_UNAVAILABLE,
            text = "Check your connection, then try the same question again.",
            balance = walletBalance,
        )
        else -> AskFailureNotice(
            kind = SystemNoticeKind.REQUEST_FAILED,
            text = "Orbitara couldn’t complete the reply. Try again in a moment.",
            balance = walletBalance,
        )
    }
}

@Serializable
@Immutable
data class ChatMessage(
    val id: String,
    val sender: String, // "user" or "cosmos"
    val text: String,
    val type: MessageType = MessageType.TEXT,
    val showTypewriter: Boolean = false,
    val followUps: List<String> = emptyList(),
    /** Set only on [MessageType.SYSTEM_NOTICE]. Decides which actions the card offers. */
    val noticeKind: SystemNoticeKind? = null,
    /** Wallet balance to show on an [SystemNoticeKind.OUT_OF_CREDITS] card. */
    val noticeBalance: Int = 0,
    /** Optional heading for a non-error product notice such as a safety boundary. */
    val noticeTitle: String? = null,
    /** Checkable chart and sky inputs, attached only to the final reading bubble. */
    val readingBasis: ReadingBasis? = null,
    val deepReading: Boolean = false,
    val confirmedDeepReading: Boolean = false,
)

internal enum class AskRecoveryStatus { CHECKING, CLEAR, PENDING, RETURNED, UNAVAILABLE }

enum class AskState {
    IDLE,
    ANALYZING, // Showing the Cosmic Engine
    RESPONDING // Showing typewriter effect
}

/**
 * Validation result for a free-user submit attempt.
 *
 * Every rejection here saves a full model round-trip, which is the biggest
 * per-user cost driver. Premium users always pass.
 */
sealed class SubmitValidation {
    object Ok : SubmitValidation()
    data class WordLimitExceeded(val wordCount: Int, val limit: Int) : SubmitValidation()
    data class CooldownActive(val remainingSeconds: Int) : SubmitValidation()
    object DuplicateMessage : SubmitValidation()
}

class AskViewModel : ViewModel() {

    private var messageHistories = mutableMapOf<String, List<ChatMessage>>()
    private var isHistoryLoaded = false

    /** The account epoch the in-memory history was loaded under; see AccountScopedData. */
    private var loadedEpoch = -1

    fun loadHistories(context: android.content.Context, defaultCategory: String) {
        val epoch = AccountScopedData.epoch.intValue
        // This ViewModel outlives sign-out. A history loaded for another account is dropped.
        if (isHistoryLoaded && loadedEpoch == epoch) return
        requestJob?.cancel()
        recoveryJob?.cancel()
        savedAsk = null
        cooldownJob?.cancel()
        releaseJob?.cancel()
        _askState.value = AskState.IDLE
        _readingProgress.value = null
        _cooldownRemaining.value = 0
        lastUserMessageText = ""
        pendingAsk = null
        lastSubmitTimeMs = 0L
        isHistoryLoaded = true
        loadedEpoch = epoch
        messageHistories = com.orbitara.astrology.data.UserManager.getFullChatHistory(context).toMutableMap()
        // Keep the old general conversation reachable on accounts that already have one.
        _selectedCategory.value = if (messageHistories["Astrology"].isNullOrEmpty()) defaultCategory else "Astrology"
        _messages.value = messageHistories[_selectedCategory.value] ?: emptyList()
        readRecovery(context)
    }

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _askState = MutableStateFlow(AskState.IDLE)
    val askState: StateFlow<AskState> = _askState.asStateFlow()

    private val _readingProgress = MutableStateFlow<AskReadingProgress?>(null)
    internal val readingProgress = _readingProgress.asStateFlow()

    private val _recoveryStatus = MutableStateFlow(AskRecoveryStatus.CHECKING)
    internal val recoveryStatus = _recoveryStatus.asStateFlow()
    private var savedAsk: SavedAsk? = null
    private var recoveryJob: Job? = null

    private fun owner() = AuthManager.getCurrentUser()?.takeUnless { it.isAnonymous }?.uid

    private fun current(owner: String, epoch: Int): Boolean =
        owner() == owner && AccountScopedData.epoch.intValue == epoch

    private fun publishRecovery(record: SavedAsk?) {
        savedAsk = record
        _recoveryStatus.value = when (record?.stage) {
            SavedAsk.Stage.AWAITING_REPLY -> AskRecoveryStatus.PENDING
            SavedAsk.Stage.RELEASED -> AskRecoveryStatus.RETURNED
            SavedAsk.Stage.ANSWERED, null -> AskRecoveryStatus.CLEAR
        }
    }

    internal fun readRecovery(context: android.content.Context, retryWrite: Boolean = false) {
        if (_askState.value != AskState.IDLE) return
        recoveryJob?.cancel()
        val uid = owner()
        if (uid == null) {
            publishRecovery(null)
            return
        }
        val epoch = AccountScopedData.epoch.intValue
        _recoveryStatus.value = AskRecoveryStatus.CHECKING
        recoveryJob = viewModelScope.launch {
            try {
                val record = withContext(Dispatchers.IO) {
                    val store = AskRecoveryStore.onDevice(context)
                    if (retryWrite) store.retryStorage(uid) { current(uid, epoch) }
                    else store.read(uid)
                }
                if (!current(uid, epoch)) return@launch
                if (record != null) openSavedQuestion(record)
                publishRecovery(record)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (current(uid, epoch)) _recoveryStatus.value = AskRecoveryStatus.UNAVAILABLE
            }
        }
    }

    private fun openSavedQuestion(record: SavedAsk) {
        val history = messageHistories[record.category].orEmpty()
        val parsed = record.answer?.let(::parseAskResponse)
        val beats = parsed?.let { splitIntoBeats(it.body) }.orEmpty()
        if (record.stage == SavedAsk.Stage.ANSWERED) check(beats.isNotEmpty())
        _selectedCategory.value = record.category
        _messages.value = history
        if (history.none { it.id == record.id } && history.lastOrNull { it.sender == "user" }?.text != record.question) {
            appendMessage(record.category, ChatMessage(record.id, "user", record.question))
        }
        beats.forEachIndexed { index, beat ->
            if (history.any { it.id == answerMessageId(record.id, index) }) return@forEachIndexed
            val isLast = index == beats.lastIndex
            appendMessage(record.category, ChatMessage(
                id = answerMessageId(record.id, index),
                sender = AstrologerPersona.SENDER_ID,
                text = beat,
                followUps = if (isLast) trimFollowUps(checkNotNull(parsed).followUps) else emptyList(),
                readingBasis = if (isLast) parsed?.basis else null,
                deepReading = parsed?.readingDepth?.let { it == "deep" } ?: record.deep,
                confirmedDeepReading = parsed?.readingDepth == "deep",
            ))
        }
        if (beats.isNotEmpty()) {
            com.orbitara.astrology.data.askSession.save(messageHistories, record.category)
            if (history.none { it.id == answerMessageId(record.id, beats.lastIndex) }) {
                recordAskCompletion(record)
            }
        }
    }

    private fun recordAskCompletion(record: SavedAsk) {
        val followUp = record.history.lastOrNull()?.first?.trim()?.let { it != record.question.take(300).trim() } == true
        com.orbitara.astrology.data.OpsTelemetry.askAnswerCompleted(record.owner, followUp)
    }

    private fun answerMessageId(requestId: String, index: Int) = "$requestId:$index"

    internal fun discardRecovery(context: android.content.Context) {
        if (_askState.value != AskState.IDLE || _recoveryStatus.value !in
            setOf(AskRecoveryStatus.PENDING, AskRecoveryStatus.RETURNED, AskRecoveryStatus.UNAVAILABLE)) return
        val uid = owner() ?: return
        val epoch = AccountScopedData.epoch.intValue
        val expected = savedAsk?.takeIf { it.owner == uid }
        val unreadable = _recoveryStatus.value == AskRecoveryStatus.UNAVAILABLE
        _recoveryStatus.value = AskRecoveryStatus.CHECKING
        recoveryJob = viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (!current(uid, epoch)) return@withContext
                    val store = AskRecoveryStore.onDevice(context)
                    val hasUnreadableRecord = unreadable && runCatching { store.read(uid) }.isFailure
                    store.remove(uid, if (hasUnreadableRecord) null else expected) { current(uid, epoch) }
                }
                if (!current(uid, epoch)) return@launch
                clearRetryNotice()
                pendingAsk = null
                publishRecovery(null)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (current(uid, epoch)) _recoveryStatus.value = AskRecoveryStatus.UNAVAILABLE
            }
        }
    }

    private val _selectedCategory = MutableStateFlow("Astrology")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    // ── Rate limiting state ──────────────────────────────────────────────────
    private val _cooldownRemaining = MutableStateFlow(0)
    /** Seconds until the reply service accepts another attempt. */
    val cooldownRemaining: StateFlow<Int> = _cooldownRemaining.asStateFlow()

    private data class PendingAsk(
        val id: String,
        val question: String,
        val profile: UserProfile,
        val category: String,
        val deep: Boolean,
        val history: List<Pair<String, String>>,
        val accountEpoch: Int,
        val accountUid: String,
        val notificationConsent: Long? = null,
        val prepared: CosmicOracleManager.AskContextSnapshot? = null,
        val noticeId: String? = null,
        val saved: SavedAsk? = null,
    )

    private var pendingAsk: PendingAsk? = null

    private var lastUserMessageText: String = ""
    private var lastSubmitTimeMs: Long = 0L
    private var cooldownJob: Job? = null

    private fun waitToRetry(seconds: Int) {
        if (seconds <= 0) return
        cooldownJob?.cancel()
        val deadline = android.os.SystemClock.elapsedRealtime() + seconds * 1_000L
        _cooldownRemaining.value = seconds
        cooldownJob = viewModelScope.launch {
            while (_cooldownRemaining.value > 0) {
                val remaining = (deadline - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                _cooldownRemaining.value = ((remaining + 999) / 1_000L).toInt()
                if (remaining > 0) delay((remaining - 1L) % 1_000L + 1L)
            }
        }
    }
    private var releaseJob: Job? = null
    private var requestJob: Job? = null


    companion object {
        /** Max words allowed per message for free users. */
        const val FREE_WORD_LIMIT = 300
        const val MAX_QUESTION_LENGTH = 6_000
        private val questionWordSeparator = Regex("[\\s\\p{Z}]+")

        internal fun questionWordCount(text: String): Int =
            text.splitToSequence(questionWordSeparator).count { it.isNotEmpty() }
        /** Seconds between questions for free users. */
        const val COOLDOWN_SECONDS = 15
        private const val COOLDOWN_MS = COOLDOWN_SECONDS * 1_000L

        /**
         * How much scrollback a category keeps.
         *
         * Nothing here is sent to the model — the prompt carries the profile, not the
         * transcript — so this bounds memory and nothing else. It was 10, which was
         * roughly five turns back when an answer was one message; now that an answer
         * arrives as three to six, ten would swallow the conversation after two.
         */
        private const val MAX_VISIBLE_MESSAGES = 40

        /**
         * Most bubbles one answer may become, however enthusiastically the model splits.
         *
         * Three, down from six. The prompt now asks for two bubbles (brief) or three (deep),
         * but the two fallback splitters — paragraphs, then sentence grouping — do not know
         * that, and a model that drops the marker on a chatty answer previously produced six
         * separate bubbles for what should have been one short reading. A ceiling here is the
         * only thing that holds when the marker is missing, since `coalesce` folds the tail
         * back into the last bubble rather than dropping it.
         */
        private const val MAX_BEATS = 3

        /** Below this a fragment is a stray line, not a thought. It joins the one before. */
        private const val MIN_BEAT_CHARS = 12

        /** Target size of a bubble when the text has to be cut on sentence ends. */
        private const val SENTENCE_BEAT_WORDS = 30

        /**
         * Milliseconds the typewriter spends per word.
         *
         * AskScreen passes charDelayMs = 20 and TypewriterText waits charDelayMs * 3
         * between words. Kept deliberately in step with that call site: if the two drift
         * apart the next bubble lands on top of one that is still typing.
         */
        private const val MS_PER_WORD = 15L

        /**
         * Base pause between one bubble finishing and the next appearing.
         *
         * A floor now rather than the whole value — see [composingPauseMs]. A single fixed
         * gap is the most recognisable chatbot tell there is: a person's pauses vary with
         * what they are about to say, and an interval that never varies reads as a timer
         * even when the words are good.
         */
        private const val INTER_MESSAGE_PAUSE_MS = 120L

        /**
         * Extra thinking time before the message that tells the reader what to do.
         *
         * The last beat is the one carrying the advice, and arriving at advice takes a
         * moment longer than describing a placement. Cheap, and it is the pause readers
         * report as "it felt like she was actually thinking".
         */
        private const val FINAL_BEAT_EXTRA_PAUSE_MS = 80L

        /** Per-word cost of "composing" the next bubble, on top of the base pause. */
        private const val COMPOSE_MS_PER_WORD = 5L

        /** Ceiling on one pause. Past this the reader stops believing and starts waiting. */
        private const val MAX_COMPOSE_PAUSE_MS = 400L

        /** Proportional jitter applied to every pause. 0.18 = plus or minus 18 percent. */
        private const val PAUSE_JITTER = 0.18

        /** Slack before the watchdog assumes the typewriter callback is never coming. */
        private const val TYPEWRITER_GRACE_MS = 3_000L

        /**
         * Follow-up questions shown under an answer. Four: one deeper, one timing, one "what
         * do I do", one adjacent angle.
         */
        const val MAX_FOLLOW_UPS = 4

        /**
         * Longest a follow-up may be. They render as full-width cards now, so there is no
         * chip-width limit; this only guards against a runaway line.
         */
        private const val MAX_FOLLOW_UP_CHARS = 140
    }

    /**
     * Validate whether a free-user message can be submitted right now.
     * Premium users always get [SubmitValidation.Ok].
     */
    fun validateSubmit(text: String, isPremium: Boolean): SubmitValidation {
        if (isPremium) return SubmitValidation.Ok

        val trimmed = text.trim()

        // Duplicate detection — same message as the last one sent
        if (trimmed.isNotEmpty() && trimmed == lastUserMessageText) {
            return SubmitValidation.DuplicateMessage
        }

        // Cooldown check
        val elapsed = System.currentTimeMillis() - lastSubmitTimeMs
        if (lastSubmitTimeMs > 0L && elapsed < COOLDOWN_MS) {
            val remaining = ((COOLDOWN_MS - elapsed) / 1_000L).toInt() + 1
            return SubmitValidation.CooldownActive(remaining)
        }

        // Word limit
        val wordCount = questionWordCount(trimmed)
        if (wordCount > FREE_WORD_LIMIT) {
            return SubmitValidation.WordLimitExceeded(wordCount, FREE_WORD_LIMIT)
        }

        return SubmitValidation.Ok
    }

    // ────────────────────────────────────────────────────────────────────────

    fun setCategory(category: String) {
        if (_askState.value != AskState.IDLE) return // Block tab switching while generating
        _selectedCategory.value = category
        _messages.value = messageHistories[category] ?: emptyList()
    }

    /** Handles only urgent, unambiguous safety cases locally and without spending credits. */
    fun submitImmediateSafetyResponseIfNeeded(questionText: String): Boolean {
        val response = immediateSafetyResponse(questionText) ?: return false
        val category = _selectedCategory.value
        appendMessage(
            category,
            ChatMessage(
                id = UUID.randomUUID().toString(),
                sender = "user",
                text = questionText.trim(),
            ),
        )
        appendMessage(
            category,
            ChatMessage(
                id = UUID.randomUUID().toString(),
                sender = AstrologerPersona.SENDER_ID,
                text = response.message,
                type = MessageType.SYSTEM_NOTICE,
                noticeKind = SystemNoticeKind.SAFETY_BOUNDARY,
                noticeTitle = response.title,
            )
        )
        return true
    }

    /**
     * Break one answer into the messages it should arrive as.
     */
    private fun isJsonOrMetadataBeat(beat: String): Boolean {
        val trimmed = beat.trim()
        if (trimmed.isEmpty()) return true
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) return true
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) return true
        if (trimmed.contains("\"followUps\"") || trimmed.contains("\"basis\"")) return true
        if (trimmed == CosmicOracleManager.MESSAGE_BREAK_META || trimmed == CosmicOracleManager.MESSAGE_BREAK) return true
        if (trimmed.startsWith("```") && trimmed.endsWith("```")) return true
        return false
    }

    private fun cleanBeatText(beat: String): String {
        return beat
            .replace(Regex("(?i)\\[\\[?\\s*next\\s*\\]\\]?"), "")
            .replace(CosmicOracleManager.MESSAGE_BREAK_META, "")
            .replace(Regex("""(?s)\{\s*"followUps".*?\}"""), "")
            .replace(Regex("""(?s)\{\s*"basis".*?\}"""), "")
            .replace(Regex("""^\s*\[\s*".*?"\s*(?:,\s*".*?"\s*)*\]\s*$""", RegexOption.MULTILINE), "")
            .replace(Regex("""(?m)^#{1,6}\s*"""), "")
            .replace(Regex("""\*\*(.*?)\*\*"""), "$1")
            .trim()
    }

    internal fun splitIntoBeats(answer: String): List<String> {
        // Sanitize any malformed, lowercase, or stray NEXT markers from the raw response
        val sanitized = answer
            .replace(Regex("(?i)\\[\\[?\\s*next\\s*\\]\\]?"), CosmicOracleManager.MESSAGE_BREAK)
            .trim()
        if (sanitized.isEmpty()) return emptyList()

        val marked = sanitized
            .split(CosmicOracleManager.MESSAGE_BREAK)
            .map { cleanBeatText(it) }
            .filter { it.isNotEmpty() && !isJsonOrMetadataBeat(it) }
        if (marked.size in 2..3) return marked

        // The marker is gone. Paragraphs are the next best evidence of intended breaks.
        val paragraphs = sanitized
            .split(Regex("\\n\\s*\\n"))
            .map { cleanBeatText(it) }
            .filter { it.isNotEmpty() && !isJsonOrMetadataBeat(it) }
        if (paragraphs.size > 1) return coalesce(paragraphs)

        val sentenceCleaned = cleanBeatText(sanitized.replace(CosmicOracleManager.MESSAGE_BREAK, ""))
        return coalesce(bySentences(sentenceCleaned).map { cleanBeatText(it) }.filter { it.isNotEmpty() && !isJsonOrMetadataBeat(it) })
    }

    /**
     * Group sentences into bubble-sized runs.
     *
     * The abbreviation guard matters more than it looks: "Dr." and "St." appear in
     * birthplaces, and "a.m." in birth times, all of which the prompt echoes back. A
     * naive split on ". " would cut a bubble in the middle of the user's own address.
     */
    private fun bySentences(text: String): List<String> {
        val sentences = Regex("(?<=[.!?])\\s+")
            .split(text)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (sentences.size <= 1) return listOf(text)

        val beats = mutableListOf<String>()
        val current = StringBuilder()
        var words = 0
        for (sentence in sentences) {
            val isAbbreviation = current.isNotEmpty() &&
                Regex("\\b(Mr|Mrs|Ms|Dr|St|Sr|Jr|vs|etc|approx|a\\.m|p\\.m)\\.$")
                    .containsMatchIn(current.toString())
            val sentenceWords = sentence.split(Regex("\\s+")).count { it.isNotEmpty() }

            if (!isAbbreviation && words >= SENTENCE_BEAT_WORDS && current.isNotEmpty()) {
                beats.add(current.toString().trim())
                current.clear()
                words = 0
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(sentence)
            words += sentenceWords
        }
        if (current.isNotEmpty()) beats.add(current.toString().trim())
        return beats
    }

    /**
     * Enforce the bubble count and floor.
     *
     * A four-word fragment on its own looks like a delivery failure rather than a beat,
     * and past [MAX_BEATS] the chat reads as spam, so the tail is folded back into the
     * last bubble instead of being dropped. Nothing is ever discarded here.
     */
    private fun coalesce(parts: List<String>): List<String> {
        val merged = mutableListOf<String>()
        val filtered = parts.map { cleanBeatText(it) }.filter { it.isNotEmpty() && !isJsonOrMetadataBeat(it) }
        for (part in filtered) {
            val clean = cleanBeatText(part)
            if (clean.isEmpty() || isJsonOrMetadataBeat(clean)) continue
            val tooShort = clean.length < MIN_BEAT_CHARS
            val full = merged.size >= MAX_BEATS
            if ((tooShort || full) && merged.isNotEmpty()) {
                merged[merged.lastIndex] = merged.last() + "\n\n" + clean
            } else {
                merged.add(clean)
            }
        }
        return merged.ifEmpty { filtered }
    }

    /**
     * Clean the follow-ups: drop blanks, duplicates and runaway lines, keep the model's order.
     */
    internal fun trimFollowUps(raw: List<String>): List<String> {
        return raw.map { it.trim().trim('"') }
            .filter { it.length in 2..MAX_FOLLOW_UP_CHARS }
            .filterNot { it.lowercase().trimEnd('?', ' ') in RETIRED_FOLLOW_UPS }
            .distinctBy { it.lowercase().trimEnd('?', ' ') }
            .take(MAX_FOLLOW_UPS)
    }

    /** Roughly how long the typewriter will take on [text], for pacing the next bubble. */
    private fun typingDurationMs(text: String): Long =
        text.split(Regex("\\s+")).count { it.isNotEmpty() } * MS_PER_WORD

    /** Words in [text], the unit both pacing calculations are built on. */
    private fun wordCount(text: String): Int =
        text.split(Regex("\\s+")).count { it.isNotEmpty() }

    /**
     * Apply proportional jitter so a duration is never the same twice.
     *
     * The point is not realism for its own sake. Two users comparing the app — or one user
     * asking two questions in a row — notice identical timing immediately, and once noticed
     * the pacing reads as a stage effect rather than as someone typing. Jitter is what keeps
     * it below the threshold of being noticed at all.
     */
    private fun jitter(baseMs: Long): Long {
        val spread = (baseMs * PAUSE_JITTER).toLong()
        if (spread <= 0L) return baseMs
        return baseMs - spread + (Math.random() * (2 * spread)).toLong()
    }

    /**
     * How long to wait before the bubble carrying [nextBeat] appears.
     *
     * Scales with the length of what is coming, because that is what a person's pause
     * actually correlates with — a long thought takes longer to start delivering than a
     * short one. Capped, jittered, and given extra room before the final beat where the
     * advice lands.
     */
    private fun composingPauseMs(nextBeat: String, isNextTheFinalBeat: Boolean): Long {
        val composing = INTER_MESSAGE_PAUSE_MS + wordCount(nextBeat) * COMPOSE_MS_PER_WORD
        val withFinal = composing + if (isNextTheFinalBeat) FINAL_BEAT_EXTRA_PAUSE_MS else 0L
        return jitter(withFinal.coerceAtMost(MAX_COMPOSE_PAUSE_MS))
    }

    /**
     * The eraser: every conversation is cleared and Ask returns to its opening screen. Only
     * while nothing is being asked, so an answer in flight is never orphaned. Saved readings
     * stay in the Journal.
     */
    fun clearConversation(context: android.content.Context) {
        if (_askState.value != AskState.IDLE) return
        messageHistories.clear()
        _messages.value = emptyList()
        lastUserMessageText = ""
        com.orbitara.astrology.data.UserManager.saveFullChatHistory(context, messageHistories)
    }

    /** Append one message to a category and publish it if that category is on screen. */
    private fun appendMessage(
        category: String,
        message: ChatMessage,
        context: android.content.Context? = null,
        completedReading: Boolean = false,
    ) {
        val existing = messageHistories[category] ?: emptyList()
        val updated = (existing + message).let {
            if (it.size > MAX_VISIBLE_MESSAGES) it.takeLast(MAX_VISIBLE_MESSAGES) else it
        }
        messageHistories[category] = updated
        if (_selectedCategory.value == category) {
            _messages.value = updated
        }
        context?.let { ctx ->
            com.orbitara.astrology.data.UserManager.saveFullChatHistory(
                ctx, messageHistories, completedCategory = category.takeIf { completedReading },
            )
        }
    }

    fun canRetry(noticeId: String): Boolean {
        val pending = pendingAsk ?: return false
        // Durable questions use the recovery card. This retry is for failures before a save.
        return _cooldownRemaining.value == 0 && _recoveryStatus.value == AskRecoveryStatus.CLEAR && pending.saved == null &&
            pending.noticeId == noticeId && pending.category == _selectedCategory.value &&
            current(pending.accountUid, pending.accountEpoch)
    }

    private fun clearRetryNotice() {
        val pending = pendingAsk ?: return
        val notice = pending.noticeId ?: return
        val messages = messageHistories[pending.category].orEmpty().filterNot { it.id == notice }
        messageHistories[pending.category] = messages
        if (_selectedCategory.value == pending.category) _messages.value = messages
    }

    fun retryLastQuestion(noticeId: String, context: android.content.Context) {
        val pending = pendingAsk ?: return
        if (!canRetry(noticeId) || _askState.value != AskState.IDLE) return
        clearRetryNotice()
        sendAsk(pending.copy(noticeId = null), context)
    }

    internal fun isSavedQuestionNotice(noticeId: String): Boolean {
        val uid = owner() ?: return false
        return _recoveryStatus.value == AskRecoveryStatus.PENDING && pendingAsk?.noticeId == noticeId &&
            savedAsk?.owner == uid && loadedEpoch == AccountScopedData.epoch.intValue
    }

    internal fun resumeRecovery(profile: UserProfile, context: android.content.Context) {
        val record = savedAsk ?: return
        val uid = owner() ?: return
        if (_askState.value != AskState.IDLE || _cooldownRemaining.value > 0 || _recoveryStatus.value !in
            setOf(AskRecoveryStatus.PENDING, AskRecoveryStatus.RETURNED) || record.owner != uid) return
        clearRetryNotice()
        openSavedQuestion(record)
        sendAsk(PendingAsk(
            id = record.id,
            question = record.question,
            profile = profile,
            category = record.category,
            deep = record.deep,
            history = record.history,
            accountEpoch = AccountScopedData.epoch.intValue,
            accountUid = uid,
            prepared = CosmicOracleManager.AskContextSnapshot(record.context, record.language),
            saved = record,
        ), context)
    }

    internal fun deepQuestionFor(answerId: String): String? {
        if (owner() == null || loadedEpoch != AccountScopedData.epoch.intValue ||
            _askState.value != AskState.IDLE || _recoveryStatus.value != AskRecoveryStatus.CLEAR) return null
        return questionForDeeperReading(_messages.value, answerId)
    }

    fun submitQuestion(
        questionText: String,
        userProfile: UserProfile,
        context: android.content.Context,
        deeperAnswerId: String? = null,
    ): Boolean {
        val uid = owner() ?: return false
        if (questionText.isBlank() || questionText.length > MAX_QUESTION_LENGTH || _askState.value != AskState.IDLE ||
            _cooldownRemaining.value > 0 || _recoveryStatus.value != AskRecoveryStatus.CLEAR) return false
        if (deeperAnswerId != null &&
            (!SubscriptionManager.isPremiumUser.value || deepQuestionFor(deeperAnswerId) != questionText.trim())) return false

        val userMessage = ChatMessage(
            id = UUID.randomUUID().toString(),
            sender = "user",
            text = questionText
        )

        val currentCategory = _selectedCategory.value
        val rawList = (messageHistories[currentCategory] ?: emptyList()) + userMessage
        val updatedList = if (rawList.size > MAX_VISIBLE_MESSAGES) rawList.takeLast(MAX_VISIBLE_MESSAGES) else rawList
        messageHistories[currentCategory] = updatedList
        _messages.value = updatedList

        com.orbitara.astrology.data.UserManager.saveFullChatHistory(context, messageHistories)

        lastUserMessageText = questionText.trim()
        com.orbitara.astrology.data.AskedQuestions.record(context, questionText)
        val deep = deeperAnswerId != null || SubscriptionManager.isDeepAnalysisActive
        if (deeperAnswerId == null && deep) SubscriptionManager.setDeepAnalysisEnabled(false)
        sendAsk(PendingAsk(
            id = userMessage.id,
            question = questionText,
            profile = userProfile,
            category = currentCategory,
            deep = deep,
            history = recentTurns(updatedList, userMessage.id),
            accountEpoch = AccountScopedData.epoch.intValue,
            accountUid = uid,
            notificationConsent = NotificationPreferenceManager.askConsent(context),
        ), context)
        return true
    }

    private fun sendAsk(attempt: PendingAsk, context: android.content.Context) {
        pendingAsk = attempt
        val preparing = AskReadingProgress(attempt.deep)
        _readingProgress.value = preparing
        _askState.value = AskState.ANALYZING
        requestJob = viewModelScope.launch {
            val reduceMotion = com.orbitara.astrology.utils.readMotionPreferences(context).reduceMotion
            val categorySnapshot = attempt.category
            val accountEpoch = attempt.accountEpoch
            var active = attempt

            var progress = preparing
            var writingRequest = false
            try {
                val prepared = attempt.prepared ?: CosmicOracleManager.prepareAskContext(
                    attempt.profile, context, categorySnapshot,
                )
                if (!current(attempt.accountUid, accountEpoch)) return@launch
                val previous = attempt.saved
                val record = previous?.retry() ?: SavedAsk(
                    owner = attempt.accountUid, id = attempt.id, question = attempt.question,
                    category = categorySnapshot, deep = attempt.deep,
                    history = attempt.history.map { (q, a) -> q.take(300) to boundedAskHistoryAnswer(a) },
                    context = prepared.chartContext.take(24_000), language = prepared.language,
                )
                writingRequest = true
                val store = withContext(Dispatchers.IO) {
                    if (!current(attempt.accountUid, accountEpoch)) throw CancellationException()
                    AskRecoveryStore.onDevice(context).also {
                        when {
                            previous == null -> it.begin(record) { current(record.owner, accountEpoch) }
                            previous != record -> it.replace(previous, record) { current(record.owner, accountEpoch) }
                            else -> check(it.matches(record))
                        }
                    }
                }
                if (!current(attempt.accountUid, accountEpoch)) return@launch
                writingRequest = false
                active = attempt.copy(id = record.id, prepared = prepared, saved = record)
                pendingAsk = active
                publishRecovery(record)
                progress = AskReadingProgress(record.deep, android.os.SystemClock.elapsedRealtime())
                _readingProgress.value = progress
                val answer = CosmicOracleManager.generateAskResponse(
                    record.question, attempt.profile, record.category, record.deep, "", context,
                    metered = true,
                    requestId = record.id,
                    history = record.history,
                    preparedContext = CosmicOracleManager.AskContextSnapshot(record.context, record.language),
                    expectedAccountEpoch = accountEpoch,
                    expectedAccountUid = attempt.accountUid,
                    shouldSend = { current(record.owner, accountEpoch) && runCatching { store.matches(record) }.getOrDefault(false) },
                )

                // A blank answer is a failure, not a reading. `generateAskResponse` throws for
                // the gated cases, so reaching here with nothing means the upstream answered
                // with an empty body — rare, but it used to be papered over by the canned
                // fallback above and would otherwise render as an empty bubble.
                if (answer.isBlank()) {
                    throw IllegalStateException("empty answer from askCosmos")
                }

                val parsed = parseAskResponse(answer)
                val cleanedAnswer = parsed.body
                val parsedFollowUps = trimFollowUps(parsed.followUps)
                // Empty means no suggestions, including small talk and malformed metadata.
                // Never invent a generic list or regenerate on screen entry.
                if (!current(attempt.accountUid, accountEpoch)) return@launch

                val beats = splitIntoBeats(cleanedAnswer)
                if (beats.isEmpty()) {
                    // Nothing to show. Falling through would leave the state machine in
                    // RESPONDING with no message whose typewriter could ever release it,
                    // which locks the composer permanently.
                    throw IllegalStateException("Empty answer from astrologer")
                }

                val completed = record.completed(answer)
                _readingProgress.compareAndSet(progress, null)
                try {
                    withContext(Dispatchers.IO) {
                        if (!current(record.owner, accountEpoch)) throw CancellationException()
                        store.replace(record, completed) { current(record.owner, accountEpoch) }
                    }
                    if (!current(record.owner, accountEpoch)) return@launch
                    publishRecovery(completed)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    if (!current(record.owner, accountEpoch)) return@launch
                    _recoveryStatus.value = AskRecoveryStatus.UNAVAILABLE
                }
                pendingAsk = null
                _askState.value = AskState.RESPONDING

                // Beats arrive one at a time rather than all at once. The delay is what
                // makes it read as someone typing instead of a page appearing; without it
                // the split would look like arbitrary chopping. Follow-ups ride on the
                // final beat only — three chips under every bubble would bury the answer.
                //
                // The pause is now derived from the beat that is *about to arrive* rather
                // than the one that just finished, because that is the quantity a real
                // pause correlates with: someone about to say something long takes longer
                // to begin. See composingPauseMs.
                NotificationSignals.recordQuestion(context, record.question, categorySnapshot,
                    parsedFollowUps.firstOrNull(), attempt.notificationConsent)

                // Keep the durable life facts this reading chose, so the next answer, opener and
                // notification can pick up where the reader left off. Encrypted and
                // account-scoped. Guarded so a write never lands under another
                // account, and never fatal to the reading if the store fails.
                if (parsed.remember.isNotEmpty() && current(record.owner, accountEpoch)) {
                    runCatching {
                        withContext(Dispatchers.IO) {
                            if (current(record.owner, accountEpoch)) {
                                com.orbitara.astrology.data.AskMemoryManager.remember(context, parsed.remember)
                            }
                        }
                    }
                }
                beats.forEachIndexed { index, beat ->
                    if (!current(record.owner, accountEpoch)) return@launch
                    val isLast = index == beats.lastIndex
                    appendMessage(
                        categorySnapshot,
                        ChatMessage(
                            id = answerMessageId(record.id, index),
                            sender = AstrologerPersona.SENDER_ID,
                            text = beat,
                            deepReading = parsed.readingDepth?.let { it == "deep" } ?: record.deep,
                            confirmedDeepReading = parsed.readingDepth == "deep",
                            showTypewriter = !reduceMotion,
                            followUps = if (isLast) parsedFollowUps else emptyList(),
                            readingBasis = if (isLast) parsed.basis else null,
                        ),
                        context,
                        completedReading = isLast,
                    )
                    if (!isLast && !reduceMotion) {
                        val next = beats[index + 1]
                        val nextIsFinal = index + 1 == beats.lastIndex
                        delay(
                            typingDurationMs(beat) + composingPauseMs(next, nextIsFinal)
                        )
                    }
                }

                recordAskCompletion(record)
                // The typewriter reports completion from the composable, so a user who
                // scrolls the last bubble out of view during a long answer disposes it
                // before it ever calls back — and the composer stays locked for the rest
                // of the session. Releasing on a timer sized to the text is the backstop.
                val lastBeat = beats.last()
                releaseJob?.cancel()
                releaseJob = viewModelScope.launch {
                    if (!reduceMotion) delay(typingDurationMs(lastBeat) + TYPEWRITER_GRACE_MS)
                    if (_askState.value == AskState.RESPONDING) {
                        _askState.value = AskState.IDLE
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!current(attempt.accountUid, accountEpoch)) return@launch
                if (writingRequest) _recoveryStatus.value = AskRecoveryStatus.UNAVAILABLE
                val saved = active.saved
                if (saved != null && e is AskReleasedException) {
                    val returned = saved.copy(stage = SavedAsk.Stage.RELEASED)
                    try {
                        withContext(Dispatchers.IO) {
                            if (!current(saved.owner, accountEpoch)) throw CancellationException()
                            AskRecoveryStore.onDevice(context).replace(saved, returned) { current(saved.owner, accountEpoch) }
                        }
                        if (!current(saved.owner, accountEpoch)) return@launch
                        publishRecovery(returned)
                        pendingAsk = active.copy(saved = returned)
                        com.orbitara.astrology.utils.ReviewPrompter.noteSetback()
                        e.retryAfterSeconds?.let(::waitToRetry)
                        _askState.value = AskState.IDLE
                        return@launch
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        if (!current(saved.owner, accountEpoch)) return@launch
                        _recoveryStatus.value = AskRecoveryStatus.UNAVAILABLE
                    }
                }
                // A notice, not a chat bubble. These are statements about the account or the
                // connection, and routing them through the astrologer's voice made billing look
                // like part of the reading. See MessageType.SYSTEM_NOTICE.
                val balance = SubscriptionManager.questionsRemaining.intValue
                val notice = if (writingRequest) {
                    AskFailureNotice(SystemNoticeKind.REQUEST_FAILED, "Orbitara couldn’t save this question. It hasn’t been sent.", balance)
                } else mapAskFailureToNotice(e, balance)
                (e as? AskUpstreamException)?.retryAfterSeconds?.let(::waitToRetry)
                val noticeId = UUID.randomUUID().toString()
                pendingAsk = active.copy(noticeId = noticeId)
                appendMessage(
                    categorySnapshot,
                    ChatMessage(
                        id = noticeId,
                        sender = AstrologerPersona.SENDER_ID,
                        text = notice.text,
                        type = MessageType.SYSTEM_NOTICE,
                        showTypewriter = false,
                        followUps = emptyList(),
                        noticeKind = notice.kind,
                        noticeBalance = notice.balance,
                    )
                )
                _askState.value = AskState.IDLE
            } finally {
                _readingProgress.compareAndSet(progress, null)
            }
        }
    }

    fun onTypewriterComplete(messageId: String) {
        var foundCategory: String? = null
        for ((category, list) in messageHistories) {
            if (list.any { it.id == messageId }) {
                messageHistories[category] = list.map {
                    if (it.id == messageId) it.copy(showTypewriter = false) else it
                }
                foundCategory = category
                break
            }
        }

        if (foundCategory != null && foundCategory == _selectedCategory.value) {
            _messages.value = messageHistories[foundCategory] ?: emptyList()
        }

        // Only the final bubble of an answer releases the composer. Earlier beats finish
        // typing while later ones are still queued, so releasing on any of them would
        // let the user send a second question into a half-delivered reply.
        val lastMessage = messageHistories[foundCategory]?.lastOrNull()
        if (lastMessage?.id == messageId) {
            releaseJob?.cancel()
            releaseJob = null
            _askState.value = AskState.IDLE
        }
    }

}

private val RETIRED_FOLLOW_UPS = setOf(
    "how does my dasha influence this", "what is the best timing to act",
    "what hidden lesson is in my chart", "what astrological remedy helps most",
)

/** The question paired with the latest completed brief reading, including multi-part readings. */
internal fun questionForDeeperReading(messages: List<ChatMessage>, answerId: String): String? {
    val answer = messages.lastOrNull() ?: return null
    if (answer.id != answerId || answer.sender == "user" || answer.type != MessageType.TEXT ||
        answer.showTypewriter || answer.deepReading || answer.text.isBlank()) return null
    val question = messages.asReversed().asSequence().drop(1).firstOrNull {
        it.sender == "user" || it.type != MessageType.TEXT
    } ?: return null
    return question.text.trim().takeIf { question.sender == "user" && it.isNotEmpty() }
}

/**
 * The last few (question, answer) pairs before [currentId], oldest first.
 *
 * An answer arrives as several "cosmos" bubbles; they are joined back into one. Notices,
 * the current question and anything after it are left out. Kept to three turns: enough
 * for "and when?" to mean something, small enough not to swell every request.
 */
internal fun recentTurns(messages: List<ChatMessage>, currentId: String, maxTurns: Int = 3): List<Pair<String, String>> {
    val cut = messages.indexOfFirst { it.id == currentId }.let { if (it < 0) messages.size else it }
    val turns = mutableListOf<Pair<String, String>>()
    var q: String? = null
    val a = StringBuilder()
    for (m in messages.subList(0, cut)) {
        if (m.type != MessageType.TEXT) continue
        if (m.sender == "user") {
            if (q != null && a.isNotBlank()) turns += q to a.toString().trim()
            q = m.text
            a.clear()
        } else if (q != null) {
            if (a.isNotEmpty()) a.append(' ')
            a.append(m.text)
        }
    }
    if (q != null && a.isNotBlank()) turns += q to a.toString().trim()
    return turns.takeLast(maxTurns)
}
