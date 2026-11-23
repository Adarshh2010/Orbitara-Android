package com.orbitara.astrology.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import com.orbitara.astrology.data.AstrologerPersona
import com.orbitara.astrology.data.AskAuthConfigurationException
import com.orbitara.astrology.data.AskClientRequestException
import com.orbitara.astrology.data.AskNetworkException
import com.orbitara.astrology.data.AskReleasedException
import com.orbitara.astrology.data.FirebaseAuthTokenProvider
import com.orbitara.astrology.data.AskSignInRequiredException
import com.orbitara.astrology.data.AskUpstreamException
import com.orbitara.astrology.data.CosmicOracleManager
import com.orbitara.astrology.data.PreGeneratedContent
import com.orbitara.astrology.data.AnswerShape
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.SubscriptionManager
import com.orbitara.astrology.data.PremiumRequiredException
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
            text = "This reading is part of Orbitara Pro.",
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
            text = "Your question is available again. Try again to request a new reply.",
            balance = walletBalance,
        )
        is AskUpstreamException -> {
            if (error.statusCode == 429) {
                AskFailureNotice(
                    kind = SystemNoticeKind.UPSTREAM_UNAVAILABLE,
                    text = error.message ?: "That's a lot at once. Try again in a minute.",
                    balance = walletBalance,
                )
            } else {
                AskFailureNotice(
                    kind = SystemNoticeKind.UPSTREAM_UNAVAILABLE,
                    text = "Orbitara couldn’t complete the reply. Try again in a moment.",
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
)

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

    fun loadHistories(context: android.content.Context) {
        val epoch = com.orbitara.astrology.data.AccountScopedData.epoch.intValue
        // This ViewModel outlives sign-out. A history loaded for another account is dropped.
        if (isHistoryLoaded && loadedEpoch == epoch) return
        requestJob?.cancel()
        cooldownJob?.cancel()
        releaseJob?.cancel()
        _askState.value = AskState.IDLE
        _activeRitualQuestion.value = ""
        _cooldownRemaining.value = 0
        lastUserMessageText = ""
        pendingAsk = null
        lastSubmitTimeMs = 0L
        isHistoryLoaded = true
        loadedEpoch = epoch
        messageHistories = com.orbitara.astrology.data.UserManager.getFullChatHistory(context).toMutableMap()
        _messages.value = messageHistories[_selectedCategory.value] ?: emptyList()
    }

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _askState = MutableStateFlow(AskState.IDLE)
    val askState: StateFlow<AskState> = _askState.asStateFlow()

    private val _activeRitualQuestion = MutableStateFlow("")
    val activeRitualQuestion: StateFlow<String> = _activeRitualQuestion.asStateFlow()

    private val _selectedCategory = MutableStateFlow("Astrology")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    // ── Rate limiting state ──────────────────────────────────────────────────
    private val _cooldownRemaining = MutableStateFlow(0)
    /** Seconds remaining in the free-user cooldown; 0 when no cooldown is active. */
    val cooldownRemaining: StateFlow<Int> = _cooldownRemaining.asStateFlow()

    private data class PendingAsk(
        val id: String,
        val question: String,
        val profile: UserProfile,
        val category: String,
        val metered: Boolean,
        val deep: Boolean,
        val history: List<Pair<String, String>>,
        val accountEpoch: Int,
        val accountUid: String?,
        val prepared: CosmicOracleManager.AskContextSnapshot? = null,
        val noticeId: String? = null,
        val released: Boolean = false,
    )

    private var pendingAsk: PendingAsk? = null

    private var lastUserMessageText: String = ""
    private var lastSubmitTimeMs: Long = 0L
    private var cooldownJob: Job? = null
    private var releaseJob: Job? = null
    private var requestJob: Job? = null


    companion object {
        /** Max words allowed per message for free users. */
        const val FREE_WORD_LIMIT = 300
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

        /**
         * Least time that may pass between sending a question and the first word back.
         *
         * The network is often faster than plausibility. Haiku returns a short reading in
         * around a second, and a reply that instant contradicts the thing the screen just
         * said it was doing — reading a chart. This is not padding for its own sake: the
         * app makes a real claim about consulting live planetary positions, and the
         * interaction should not undercut the claim it is built on.
         *
         * Only ever waits out the *remainder*. A slow response already exceeds the floor
         * and is never delayed further, so this costs nothing on the requests that are
         * already slow and everything on the ones that are suspiciously quick.
         */
        private const val MIN_TIME_TO_FIRST_WORD_MS = 450L

        /**
         * Upper end of the randomised floor, so two identical questions never match.
         *
         * Was 2.4-3.6 seconds. That floor was added on the reasoning that an instant reply
         * undercuts the claim that a chart is being read — but it was buying plausibility with
         * the one currency users actually feel. Stacked on top of the network call, the
         * typewriter and the between-bubble pauses, it made a short reading take about ten
         * seconds of pure presentation before the reader had the answer they asked for.
         *
         * The credibility argument was also weaker than it looked: the work being claimed is
         * real and already visible. The chart is cast and cached before the question is asked,
         * the dasha is local arithmetic, and the thinking indicator names the actual steps. A
         * fast answer to a question about data the app already holds is not implausible — it
         * is what having the data should feel like.
         *
         * Kept as a short floor rather than removed. Under about half a second the answer
         * lands in the same frame as the tap, which reads as a canned response rather than a
         * quick one, and it gives the thinking indicator time to draw one frame instead of
         * flashing.
         */
        private const val MAX_TIME_TO_FIRST_WORD_MS = 1_100L

        /** Proportional jitter applied to every pause. 0.18 = plus or minus 18 percent. */
        private const val PAUSE_JITTER = 0.18

        /** Slack before the watchdog assumes the typewriter callback is never coming. */
        private const val TYPEWRITER_GRACE_MS = 3_000L

        /**
         * Follow-up questions shown under an answer. Four: one deeper, one timing, one "what
         * do I do", one adjacent angle (see OrbitaraPrompt.FOLLOW_UPS).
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
        val wordCount = trimmed.split("\\s+".toRegex()).filter { it.isNotEmpty() }.size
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
    private fun appendMessage(category: String, message: ChatMessage, context: android.content.Context? = null) {
        val existing = messageHistories[category] ?: emptyList()
        val updated = (existing + message).let {
            if (it.size > MAX_VISIBLE_MESSAGES) it.takeLast(MAX_VISIBLE_MESSAGES) else it
        }
        messageHistories[category] = updated
        if (_selectedCategory.value == category) {
            _messages.value = updated
        }
        context?.let { ctx ->
            com.orbitara.astrology.data.UserManager.saveFullChatHistory(ctx, messageHistories)
        }
    }

    fun canRetry(noticeId: String): Boolean {
        val pending = pendingAsk ?: return false
        return pending.noticeId == noticeId && pending.category == _selectedCategory.value &&
            pending.accountEpoch == com.orbitara.astrology.data.AccountScopedData.epoch.intValue &&
            pending.accountUid == FirebaseAuthTokenProvider.currentUid()
    }

    fun retryLastQuestion(noticeId: String, context: android.content.Context? = null) {
        val pending = pendingAsk ?: return
        if (!canRetry(noticeId) || _askState.value != AskState.IDLE) return
        val remaining = messageHistories[pending.category].orEmpty().filterNot { it.id == noticeId }
        messageHistories[pending.category] = remaining
        _messages.value = remaining
        context?.let { com.orbitara.astrology.data.UserManager.saveFullChatHistory(it, messageHistories) }
        val id = if (pending.released) UUID.randomUUID().toString() else pending.id
        sendAsk(pending.copy(id = id, noticeId = null, released = false), context)
    }

    fun submitQuestion(questionText: String, userProfile: UserProfile, context: android.content.Context? = null) {
        if (questionText.trim().isEmpty() || _askState.value != AskState.IDLE) return

        val userMessage = ChatMessage(
            id = UUID.randomUUID().toString(),
            sender = "user",
            text = questionText
        )

        val currentCategory = _selectedCategory.value
        // What is on this reader's mind feeds tomorrow's notifications (NotificationSignals).
        context?.let { com.orbitara.astrology.notifications.NotificationSignals.recordQuestion(it, questionText, currentCategory) }
        val rawList = (messageHistories[currentCategory] ?: emptyList()) + userMessage
        val updatedList = if (rawList.size > MAX_VISIBLE_MESSAGES) rawList.takeLast(MAX_VISIBLE_MESSAGES) else rawList
        messageHistories[currentCategory] = updatedList
        _messages.value = updatedList

        context?.let { ctx ->
            com.orbitara.astrology.data.UserManager.saveFullChatHistory(ctx, messageHistories)
        }

        lastUserMessageText = questionText.trim()
        val deep = SubscriptionManager.isDeepAnalysisActive
        if (deep) SubscriptionManager.setDeepAnalysisEnabled(false)
        sendAsk(PendingAsk(
            id = userMessage.id,
            question = questionText,
            profile = userProfile,
            category = currentCategory,
            metered = !SubscriptionManager.isPremiumUser.value,
            deep = deep,
            history = recentTurns(updatedList, userMessage.id),
            accountEpoch = com.orbitara.astrology.data.AccountScopedData.epoch.intValue,
            accountUid = FirebaseAuthTokenProvider.currentUid(),
        ), context)
    }

    private fun sendAsk(attempt: PendingAsk, context: android.content.Context?) {
        pendingAsk = attempt
        _activeRitualQuestion.value = attempt.question
        _askState.value = AskState.ANALYZING
        requestJob = viewModelScope.launch {
            val reduceMotion = context?.let { com.orbitara.astrology.utils.readMotionPreferences(it).reduceMotion } ?: false
            val categorySnapshot = attempt.category
            val accountEpoch = attempt.accountEpoch
            var active = attempt

            // Wall clock at the moment the question was sent, and the floor this particular
            // answer must not beat. Randomised per question so repeated asks never land on
            // the same beat. See MIN_TIME_TO_FIRST_WORD_MS for why a floor exists at all.
            val askedAtMs = System.currentTimeMillis()
            val timeToFirstWordFloorMs = MIN_TIME_TO_FIRST_WORD_MS +
                (Math.random() * (MAX_TIME_TO_FIRST_WORD_MS - MIN_TIME_TO_FIRST_WORD_MS)).toLong()

            try {
                val shape = if (attempt.deep) AnswerShape.DEEP_CHAT else AnswerShape.BRIEF_CHAT
                val prepared = attempt.prepared ?: CosmicOracleManager.prepareAskContext(
                    attempt.profile, context, categorySnapshot, shape, structured = true,
                )
                if (accountEpoch != com.orbitara.astrology.data.AccountScopedData.epoch.intValue) return@launch
                active = attempt.copy(prepared = prepared)
                pendingAsk = active
                val answer = CosmicOracleManager.generateAskResponse(
                    attempt.question, attempt.profile, categorySnapshot, attempt.deep, "", context, shape,
                    metered = attempt.metered,
                    requestId = attempt.id,
                    structuredResponse = true,
                    history = attempt.history,
                    preparedContext = prepared,
                    expectedAccountEpoch = accountEpoch,
                    expectedAccountUid = attempt.accountUid,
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
                if (accountEpoch != com.orbitara.astrology.data.AccountScopedData.epoch.intValue) return@launch

                val beats = splitIntoBeats(cleanedAnswer)
                if (beats.isEmpty()) {
                    // Nothing to show. Falling through would leave the state machine in
                    // RESPONDING with no message whose typewriter could ever release it,
                    // which locks the composer permanently.
                    throw IllegalStateException("Empty answer from astrologer")
                }

                // Hold the analysing state until the floor is met, so the first word never
                // arrives faster than the chart-reading the UI is claiming to do. Only the
                // remainder is waited out: a response that already took longer than the
                // floor proceeds immediately, so this never makes a slow answer slower.
                val elapsedMs = System.currentTimeMillis() - askedAtMs
                if (!reduceMotion && elapsedMs < timeToFirstWordFloorMs) {
                    delay(timeToFirstWordFloorMs - elapsedMs)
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
                // The first follow-up is the question left open; if it is never tapped, it is
                // the most natural reason to come back tomorrow.
                parsedFollowUps.firstOrNull()?.let { loop ->
                    context?.let { com.orbitara.astrology.notifications.NotificationSignals.recordOpenLoop(it, loop) }
                }
                beats.forEachIndexed { index, beat ->
                    if (accountEpoch != com.orbitara.astrology.data.AccountScopedData.epoch.intValue) return@launch
                    val isLast = index == beats.lastIndex
                    appendMessage(
                        categorySnapshot,
                        ChatMessage(
                            id = UUID.randomUUID().toString(),
                            sender = AstrologerPersona.SENDER_ID,
                            text = beat,
                            showTypewriter = !reduceMotion,
                            followUps = if (isLast) parsedFollowUps else emptyList(),
                            readingBasis = if (isLast) parsed.basis else null,
                        ),
                        context
                    )
                    if (!isLast && !reduceMotion) {
                        val next = beats[index + 1]
                        val nextIsFinal = index + 1 == beats.lastIndex
                        delay(
                            typingDurationMs(beat) + composingPauseMs(next, nextIsFinal)
                        )
                    }
                }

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
                if (accountEpoch != com.orbitara.astrology.data.AccountScopedData.epoch.intValue) return@launch
                // A notice, not a chat bubble. These are statements about the account or the
                // connection, and routing them through the astrologer's voice made billing look
                // like part of the reading. See MessageType.SYSTEM_NOTICE.
                val notice = mapAskFailureToNotice(
                    error = e,
                    walletBalance = SubscriptionManager.questionsRemaining.intValue,
                )
                val noticeId = UUID.randomUUID().toString()
                pendingAsk = active.copy(noticeId = noticeId, released = e is AskReleasedException)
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
            }
            _activeRitualQuestion.value = ""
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
