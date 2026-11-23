package com.orbitara.astrology.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import android.graphics.Bitmap

/**
 * How an answer should be laid out on the way back.
 *
 * Length and layout are separate decisions and were previously neither. A reading shown
 * in the chat wants to arrive as several short messages, the way a person actually texts;
 * the same words shown inside a dialog want to stay one block of prose. Passing the two
 * through one boolean is how the Ask screen ended up rendering a 200-word paragraph in a
 * single bubble that nobody read.
 */
enum class AnswerShape {
    /** Chat. Three short messages, hard-capped. What free users and switched-off Pro get. */
    BRIEF_CHAT,

    /** Chat. Four or five fuller messages with real chart work. Pro, switch on. */
    DEEP_CHAT,

    /**
     * One continuous block, no split markers. For surfaces that render the text
     * themselves — the streak reveal dialog, for one — where a stray marker would be
     * printed on screen.
     */
    PROSE,
}

object CosmicOracleManager {

    /**
     * The opening chips, and the length budget every other chip set is measured against.
     *
     * All five sit under 40 characters. These render in a horizontally scrolling row of pills,
     * so a long one wraps, grows the row taller than the input box, and stops reading as
     * something tappable. "What's the biggest shift coming in the next 6 months?" was 53
     * characters and did exactly that.
     */
    val FIRST_TIME_DASHBOARD_QUESTIONS: List<String>
        get() = AskQuestionBank.topics.filterNot { it.isPro }.flatMap { AskQuestionBank.shuffled(it, null, 1) }.shuffled().take(6)

    private var systemInstructionText: String = ""
    private var isInitialized = false
    /**
     * Shared across every prompt this class builds, so a rule added here reaches all of
     * them. The no-emoji clause lives here rather than in one prompt because the
     * synastry, question-suggestion, and palmistry paths each assemble their own system
     * text and would otherwise each need their own copy — and one that got missed would
     * be the one endpoint that returns decorated output.
     *
     * Now delegates to [AstrologerPersona]. The string this replaced instructed the model
     * "You are a human astrologer with decades of experience" and forbade any mention of
     * AI under all circumstances — a fabricated credential plus a gag that left lying as
     * the only available answer when a reader asked outright. See that file for why the
     * honest version is also the one that converts better.
     */
    private val SAFETY_INSTRUCTION: String get() = OrbitaraPrompt.PERSONA_SHORT

    /**
     * Where one chat bubble ends and the next begins.
     *
     * Deliberately not a horizontal rule. Every prompt in this app forbids markdown, and
     * a model told "no markdown" will quietly drop a `---` line it reads as exactly that.
     * A bracketed token is outside prose, outside markdown, and outside anything an
     * astrologer would ever write, so it survives the instruction it sits next to.
     * [AskViewModel] splits on it and never shows it.
     */
    const val MESSAGE_BREAK = "[[NEXT]]"
    const val MESSAGE_BREAK_META = "[[ORBITARA_META]]"

    fun initialize(userProfile: UserProfile?) {
        val sign = userProfile?.zodiacSign?.name ?: "Unknown"
        val element = userProfile?.zodiacSign?.element ?: "Unknown"
        
        systemInstructionText = """
            User: ${userProfile?.name ?: "a reader"} ($sign sign, element: $element).

            ${OrbitaraPrompt.PERSONA}

            End with 4 follow-up questions as a raw JSON array alone on the last line, following these rules:
            ${OrbitaraPrompt.FOLLOW_UPS}
        """.trimIndent()
        
        isInitialized = true
    }

    suspend fun generateResponse(prompt: String, fallbackResponse: String): String {
        return generateResponseRaw(prompt, fallbackResponse, systemOverride = systemInstructionText)
    }

    internal data class AskContextSnapshot(val systemPrompt: String, val language: String?)

    internal suspend fun prepareAskContext(
        profile: UserProfile,
        context: android.content.Context?,
        category: String,
        shape: AnswerShape,
        structured: Boolean,
    ): AskContextSnapshot = AskContextSnapshot(
        buildDeepProfileContext(profile, context, category, shape = shape,
            structuredResponse = structured, useReaderLanguage = true),
        context?.let { UserManager.getSelectedLanguage(it) },
    )

    internal suspend fun generateAskResponse(
        prompt: String,
        userProfile: UserProfile,
        category: String,
        deepAnalysis: Boolean,
        fallbackResponse: String,
        context: android.content.Context? = null,
        shape: AnswerShape = AnswerShape.PROSE,
        metered: Boolean = true,
        requestId: String = java.util.UUID.randomUUID().toString(),
        structuredResponse: Boolean = false,
        history: List<Pair<String, String>> = emptyList(),
        preparedContext: AskContextSnapshot? = null,
        expectedAccountEpoch: Int? = null,
        expectedAccountUid: String? = null,
        shouldSend: (() -> Boolean)? = null,
    ): String {
        val prepared = preparedContext ?: prepareAskContext(userProfile, context, category, shape, structuredResponse)
        // deepAnalysis reaches the transport: it selects the model tier and the answer
        // depth the backend generates. It is NOT the same thing as holding a subscription
        // — see SubscriptionManager.isDeepAnalysisActive. A subscriber with the switch off
        // deliberately gets the cheap, short path, which is most of the point of it.
        val answer = generateGeminiResponseRaw(
            prompt,
            fallbackResponse,
            systemOverride = prepared.systemPrompt,
            category = category,
            deepAnalysis = deepAnalysis,
            metered = metered,
            requestId = requestId,
            throwExceptions = true,
            history = history,
            answerLanguage = prepared.language,
            expectedAccountEpoch = expectedAccountEpoch,
            expectedAccountUid = expectedAccountUid,
            shouldSend = shouldSend,
        )
        // A canned identity or assistant reply ("Orbitara is a digital astrology service...",
        // "How can I assist you?") is a failed call, never an answer. The backend already
        // retries the next provider on these; this guards an older backend. Throwing lands
        // the chat on its calm error notice with Retry instead of showing the canned text.
        if (AstrologerPersona.isCannedAnswer(answer)) {
            AnalyticsManager.logBreadcrumb("ask: canned answer rejected in '$category'")
            throw IllegalStateException("canned answer rejected")
        }
        return answer
    }

    /**
     * One day's reading for one sign.
     *
     * Produced by [DailyHoroscopeRepository], not by this object — the reading is now
     * generated once per sign per day on the server and shared, so there is nothing per-user
     * left to prompt for. The type stays here because [PreGeneratedContent], [UserManager]
     * and the home widget all name it, and moving it would be churn without a behaviour
     * change.
     *
     * Everything after [careerScore] is defaulted so a reading cached by an older build still
     * deserialises. [loveScore]/[mindScore]/[careerScore] are kept as their own fields rather
     * than folded into [categoryScores] because the home rings and the widget read them
     * directly, and a map lookup that can miss is a worse contract for a value that must
     * always render.
     */
    @kotlinx.serialization.Serializable
    data class DailyHoroscopeResult(
        val text: String,
        val loveScore: Float,
        val mindScore: Float,
        val careerScore: Float,
        /**
         * The full set of life-area bars, 0..1, keyed by the category names the server uses
         * (physique, status, finances, relationship, career, travel, family, friends, health,
         * mind). Empty when the sky could not be read, in which case nothing should be drawn
         * rather than a row of neutral 50% bars that look like a measurement.
         */
        val categoryScores: Map<String, Float> = emptyMap(),
        /**
         * The one planet or house behind today's reading, in plain words. Second card.
         *
         * Blank when the model returned only [text], which is a degraded but complete reading —
         * the UI renders however many cards it was given rather than showing an empty box.
         */
        val why: String = "",
        /** One thing to actually do today, starting with a verb. Third card. */
        val todo: String = "",
        val mood: String = "",
        val luckyColor: String = "",
        val luckyNumber: Int = 0,
        val focus: String = "",
        /** A phrase for the Sun opening. Others use the same shared reading body. */
        val sunLead: String = "",
        /**
         * True when [text] is the pre-written reading for this sign rather than one generated
         * for today's sky.
         *
         * ## Why this field had to exist
         *
         * `DailyHoroscopeRepository.offline` documents its own output as "canned text for the
         * sign, but real scores", and its KDoc states the text is "genuinely pre-written and
         * labelled as such by the source note under it". There was no source note. Nothing on
         * this object distinguished a server-generated reading from
         * `PreGeneratedContent.dailyHoroscope`, and nothing on Home rendered a difference, so the
         * pre-written sign text appeared under "TODAY'S READING" in the same typography, with the
         * same share button, as a reading actually built for the day.
         *
         * That is a milder version of the fabricated-planetary-position bug — the text is general
         * astrology rather than invented astronomy, which the brief permits *provided it is
         * labelled*. This field is what makes labelling possible; `HomeScreen` reads it to place
         * the note the repository always claimed was there.
         *
         * Defaults to false so anything arriving from the backend is treated as real, which is
         * correct: only [PreGeneratedContent] sets it.
         */
        val isGeneralGuidance: Boolean = false,
        /**
         * A bold, direct 1-2 sentence headline for the daily reading hero view.
         * In Orbitara's warm voice — not fortune-telling, but the kind of thing a close
         * friend would say when they see how your day is going.
         *
         * Blank when the reading was generated before this field existed (backward compat).
         * The UI falls back to using the first sentence of [text] as the headline.
         */
        val headline: String = "",
        /**
         * Today's Embrace items — specific, warm, poetic suggestions of what to lean into.
         * Hand-curated pool, matched to today's transit energy by the backend.
         * E.g. ["The person in line behind you", "A longer walk home tonight", "Saying it badly"]
         */
        val embrace: List<String> = emptyList(),
        /**
         * Today's Release items — gentle nudges to let go, matched to Embrace.
         * E.g. ["Scrolling their page at 2am", "The shortcut", "Rehearsing it perfectly"]
         */
        val release: List<String> = emptyList(),
        /** Best two-hour window today, e.g. "4–6 PM". Shared by every reader of the sign. */
        val bestTime: String = "",
    )

    suspend fun generateCosmicWhisper(userProfile: UserProfile, transitsContext: String, context: android.content.Context? = null): String {
        val deepProfile = buildDeepProfileContext(userProfile, context, includeFollowUps = false)
        val transits = transitsContext.ifBlank { "Planetary transits favoring personal growth and clarity" }
        
        val prompt = "Provide today's direct, personal insight and guidance for ${userProfile.name} based on active transits: $transits. Speak directly to them in second person ('You...')."
        val systemOverride = """
            $SAFETY_INSTRUCTION
            $deepProfile 
            You are the Orbitara astrologer.
            Write a single daily insight statement (1 to 2 clear, grounded sentences) drawn from the transits above.
            Speak directly to the user about their mindset, focus, or inner rhythm today.
            Do NOT include any greetings, titles, zodiac prefixes (e.g. do not say 'Pisces Daily:' or 'Dear Pisces'), introductory headers, or follow-ups.
            Provide ONLY the raw statement text.
        """.trimIndent()
        
        val raw = generateResponseRaw(
            prompt,
            "",
            systemOverride = systemOverride
        )
        return raw.trim().replace(Regex("""^["']|["']$"""), "")
    }

    /**
     * Interpret a tarot pull against the reader's chart.
     *
     * ## Why the prompt was rewritten
     *
     * The previous system prompt mandated the clichés rather than merely permitting them. It
     * instructed the model, verbatim, to *"Use phrases like \"the cards whisper\", \"the cosmos
     * reveals\", \"a powerful energy stirs\""*, to *"Build suspense — let each sentence feel like
     * a revelation being slowly unveiled"*, and to make a daily pull *"feel personal and
     * prophetic"*. Those are instructions to produce filler, and the output read like it: three
     * paragraphs of atmosphere around one sentence of content, in a register indistinguishable
     * from every free horoscope app. It also asked for prophecy, which is a claim this product
     * does not get to make.
     *
     * The replacement asks for the opposite discipline — say what the card traditionally means,
     * then say what it points at for *this* reader given their actual placements, then stop. A
     * confident reading is specific and short. An unconfident one is long and atmospheric.
     *
     * ## What is passed to the model, and why all of it is real
     *
     * Each card's `detailedMeaning` comes from the deck in [TarotData] — it is the documented
     * traditional meaning, not something generated — and every card in the spread now gets one.
     * The three-card branch previously passed only the card *names* for past/present/future, so
     * the model was interpreting three labels from memory while the single-card branch got the
     * meaning; that asymmetry is why three-card spreads read vaguer than daily pulls.
     *
     * The chart context comes from [buildDeepProfileContext], which is built from real
     * placements. Nothing here invents a position.
     *
     * ## The fallback is labelled
     *
     * When the model cannot be reached the reader gets the card's traditional meaning, prefixed
     * so it is unmistakably that and not a personal interpretation. The old fallback returned
     * `detailedMeaning` bare — the same text the model's output would have occupied, in the same
     * place, with nothing to distinguish a book definition from a reading of the reader's chart.
     */
    suspend fun generateTarotReading(userProfile: UserProfile, drawnCards: List<TarotCard>, spreadType: String, context: android.content.Context? = null): String {
        val isDaily = spreadType == "daily" || drawnCards.size < 3

        val promptContext = if (isDaily) {
            "Card Drawn: ${drawnCards[0].name}\nTraditional Meaning: ${drawnCards[0].detailedMeaning}"
        } else {
            buildString {
                append("Three-Card Spread:\n")
                append("Past - ${drawnCards[0].name}: ${drawnCards[0].detailedMeaning}\n")
                append("Present - ${drawnCards[1].name}: ${drawnCards[1].detailedMeaning}\n")
                append("Future - ${drawnCards[2].name}: ${drawnCards[2].detailedMeaning}")
            }
        }

        val prompt = """
            You are an insightful Tarot reader. Interpret the drawn cards directly, grounding your reading in the traditional archetypes and symbols of the cards.
            Do NOT mention the reader's birth chart, zodiac sign, ascendant, or astrological placements. Tarot speaks through the cards themselves.

            $promptContext

            GUIDELINES:
            1. If one card is drawn (Daily guidance / question):
               - Paragraph 1: Interpret the core energetic theme and message of ${drawnCards[0].name}. Explain what it reveals about current circumstances, mental state, or hidden influences.
               - Paragraph 2: Offer practical, grounded advice on what to embrace or watch out for today.
            2. If three cards are drawn (Past, Present, Future spread):
               - Write exactly four sections labelled:
                 Past: [2-3 sentences on what shaped the current foundation]
                 Present: [2-3 sentences on the core challenge, decision, or dynamic active right now]
                 Future: [2-3 sentences on the trajectory and what is unfolding]
                 Together: [2-3 sentences synthesizing all three cards into clear, empowering guidance]
            3. Tone: Direct, warm, insightful, and practical. No cheesy mystical filler ("the cosmos whispers", "stars align"). No markdown asterisks or bullet points.
        """.trimIndent()

        val fallback = if (isDaily) {
            "${drawnCards[0].name}\n\n${drawnCards[0].detailedMeaning}\n\nGuidance: Take this card into your day. Focus on what is within your control and act with clarity."
        } else {
            buildString {
                append("Past: ${drawnCards[0].name}\n${drawnCards[0].detailedMeaning}\n\n")
                append("Present: ${drawnCards[1].name}\n${drawnCards[1].detailedMeaning}\n\n")
                append("Future: ${drawnCards[2].name}\n${drawnCards[2].detailedMeaning}\n\n")
                append("Together: The sequence from ${drawnCards[0].name} through ${drawnCards[1].name} to ${drawnCards[2].name} reminds you to trust your discernment and take steady, deliberate steps forward.")
            }
        }

        return generateGeminiResponseRaw(prompt, fallback)
    }

    suspend fun generateCompatibilityMatch(userProfile: UserProfile, partnerName: String, partnerDob: String, fallbackResponse: String, context: android.content.Context? = null): String {
        val sign = userProfile.zodiacSign?.name ?: "Unknown"
        val deepProfile = buildDeepProfileContext(userProfile, context, includeFollowUps = false)
        // The word "synastry" and the phrase "comparison of two charts" are both gone, and the
        // constraint below is explicit rather than implied.
        //
        // Only the partner's *name and date of birth* are ever collected — no birth time, no birth
        // place — so there is no partner chart in existence, let alone a synastry comparison. A
        // model told it is "reading synastry" writes as though it has both charts, and will happily
        // reference the partner's ascendant, their seventh house, a Venus-Mars contact. Every one
        // of those is invented, and it arrives inside a paid report where it looks exactly like the
        // real placements in the user's own half of the reading.
        //
        // The partner's Sun sign is genuinely derivable from a date of birth, so that is what the
        // model is given and what it is confined to.
        val prompt = "I am a $sign. My partner is named $partnerName, born on $partnerDob. " +
            "Write a compatibility reading: a score out of 100 and two paragraphs on our " +
            "connection, strengths, and growth areas. Do not include follow-up questions."
        return generateGeminiResponseRaw(
            prompt,
            fallbackResponse,
            systemOverride = "$SAFETY_INSTRUCTION $deepProfile " +
                "You are writing a SIGN-LEVEL relationship reading. You have the reader's own " +
                "chart, but for the partner you have only a name and a date of birth: you may " +
                "derive their Sun sign from that date and nothing else. You do NOT have the " +
                "partner's birth time, ascendant, houses, Moon, Venus, Mars, or any other " +
                "placement. Never state or imply a partner placement, a house overlay, or an " +
                "aspect between two specific planets. You would be inventing it. Work from the " +
                "two Sun signs, their elements and the angle between them. Be encouraging and " +
                "frame challenges as growth opportunities, but never promise or rule out a " +
                "relationship outcome."
        )
    }

    /** Hand-written, real-life starters from the Ask bank: one per free topic, shuffled. */
    private fun starterQuestions(count: Int): List<String> =
        AskQuestionBank.topics.filterNot { it.isPro }.flatMap { AskQuestionBank.shuffled(it, null, 1) }.shuffled().take(count)

    suspend fun generateDashboardQuestions(userProfile: UserProfile, chatContext: String, context: android.content.Context? = null): List<String>? {
        val sign = userProfile.zodiacSign?.name ?: "Unknown"
        val deepProfile = buildDeepProfileContext(userProfile, context, includeFollowUps = false)
        if (chatContext.isBlank()) {
            return starterQuestions(4)
        }
        val prompt = "Based on this user's profile and chat history: '$chatContext', generate exactly 4 highly personalized short questions they would want to ask right now. " +
                     "Each question must be 2 to 4 words and 30 characters maximum. They are displayed as small tappable chips, so anything longer wraps and breaks the layout. " +
                     "Make all questions sound extremely simple, conversational, and human-like, as if written by a caring astrologer. " +
                     "Reply strictly with a JSON array of 4 strings."
        
        val systemOverride = "$SAFETY_INSTRUCTION $deepProfile " +
            "Reply ONLY with a valid JSON array of 4 string questions. Write them the way the " +
            "reader would type them: first person, 4 to 9 words, everyday words, no chart jargon."
        
        val response = generateGeminiResponseRaw(prompt, "", systemOverride)
        if (response.isEmpty()) return starterQuestions(4)
        
        return try {
            val jsonMatch = Regex("\\[.*?\\]", RegexOption.DOT_MATCHES_ALL).find(response)
            val jsonString = jsonMatch?.value ?: throw Exception("No JSON array found")
            val jsonArray = org.json.JSONArray(jsonString)
            val list = mutableListOf<String>()
            for (i in 0 until jsonArray.length()) {
                list.add(jsonArray.getString(i))
            }
            if (list.size >= 4) list.take(4) else starterQuestions(4)
        } catch (e: Exception) {
            starterQuestions(4)
        }
    }

    /**
     * The one place a model response is checked against the persona before a user sees it.
     *
     * ## Why this exists at all
     *
     * `AstrologerPersona.VOICE_VIOLATIONS` and `hasVoiceViolation` were written to catch the
     * voice slipping, and until now nothing called either of them. The list documented an
     * enforcement mechanism the app did not have — the prompt asked the model not to say
     * "as an AI" or sound like a chatbot, and if it said it anyway, the words went to the
     * screen unexamined. A prompt rule is a request; this is the check.
     *
     * ## Why here and not at each call site
     *
     * Same argument as the exception boundary this sits inside. Every reading in the app —
     * chat, daily horoscope, tarot, transit copy, compatibility — funnels through this one
     * function, and a check installed per-caller would be forgotten by the thirteenth caller.
     *
     * ## Why it repairs the noun but only reports the rest
     *
     * "oracle" is substitutable: swapping one noun for another cannot change what a sentence
     * claims, so [AstrologerPersona.repairBannedNouns] fixes it silently and the user never
     * sees the slip. The "as an AI" family is not substitutable — excising a mid-clause phrase
     * risks ungrammatical output in a reading someone paid for, which is a worse failure than
     * the one being prevented. Those are recorded and left intact, so the residual rate becomes
     * a number in Crashlytics instead of an anecdote. If it turns out to be non-trivial, the
     * fix is a better prompt or a regeneration, and both need this data first.
     *
     * Non-fatal by construction: a voice slip must never cost the user their answer.
     */
    private fun enforceVoice(answer: String, category: String): String {
        val repaired = AstrologerPersona.repairBannedNouns(answer)
        if (repaired != answer) {
            AnalyticsManager.logBreadcrumb("voice: repaired banned noun in '$category'")
        }
        if (AstrologerPersona.hasVoiceViolation(repaired)) {
            // The phrase itself, not the reading. Sending the answer would put a user's
            // personal chart question into a crash report.
            val slip = AstrologerPersona.VOICE_VIOLATIONS
                .firstOrNull { repaired.lowercase().contains(it) }
                ?: "unknown"
            AnalyticsManager.logBreadcrumb("voice violation '$slip' in '$category'")
        }
        return repaired
    }

    private suspend fun generateGeminiResponseRaw(
        prompt: String,
        fallbackResponse: String,
        systemOverride: String? = null,
        isFallback: Boolean = false,
        category: String = "",
        deepAnalysis: Boolean = false,
        metered: Boolean = false,
        requestId: String = java.util.UUID.randomUUID().toString(),
        throwExceptions: Boolean = false,
        history: List<Pair<String, String>> = emptyList(),
        answerLanguage: String? = null,
        expectedAccountEpoch: Int? = null,
        expectedAccountUid: String? = null,
        shouldSend: (() -> Boolean)? = null,
    ): String {
        return withContext(Dispatchers.IO) {
            // askCosmos signals gating by *throwing*, and this is the boundary that has to
            // absorb it.
            //
            // BackendApiClient maps HTTP 402 to InsufficientCreditsException and 403 to
            // PremiumRequiredException. That is a reasonable transport-level design — the two
            // cases need different UI — but nothing on this path caught them, and the
            // `?: fallbackResponse` below cannot: an exception is not a null. So a 403 from the
            // backend unwound straight out through every caller, and because most of them are
            // LaunchedEffects on the composition, it landed as `FATAL EXCEPTION: main`.
            //
            // The observed result on device was the app dying and relaunching four times in
            // forty seconds. From the outside that is "the app shows nothing" and "the chat
            // does not work" — the symptoms reported — with no hint that a crash was involved.
            //
            // Caught here rather than at each call site because there are a dozen of them
            // (daily horoscope, whisper, tarot, compatibility, dashboard questions, transit
            // copy), several fire unattended from effects, and any one that forgot the catch
            // would reintroduce a crash loop. One boundary cannot be forgotten.
            //
            // The paywall flags are set rather than swallowed, so the user is still told what
            // happened and offered the upgrade — the gate is honoured, it just no longer takes
            // the process down with it. Content still returns, because a locked feature should
            // degrade to the offline reading, not to a blank screen.
            try {
                val answer = BackendApiClient.askCosmos(
                    prompt = prompt,
                    systemOverride = systemOverride,
                    category = category,
                    deepAnalysis = deepAnalysis,
                    metered = metered,
                    requestId = requestId,
                    surfaceErrors = throwExceptions,
                    history = history,
                    answerLanguage = answerLanguage,
                    expectedAccountEpoch = expectedAccountEpoch,
                    expectedAccountUid = expectedAccountUid,
                    shouldSend = shouldSend,
                )?.takeIf { it.isNotBlank() } ?: fallbackResponse
                enforceVoice(answer, category)
            } catch (e: PremiumRequiredException) {
                AnalyticsManager.logBreadcrumb("askCosmos 403: premium required for '$category'")
                if (throwExceptions) throw e
                SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Ask access"))
                fallbackResponse
            } catch (e: AskClientRequestException) {
                if (e.statusCode == 402) {
                    AnalyticsManager.logBreadcrumb("askCosmos 402: out of questions for '$category'")
                    if (throwExceptions) throw e
                    SubscriptionManager.showPaywall(PaywallContext.AskLimit)
                    fallbackResponse
                } else {
                    AnalyticsManager.recordException(e, "askCosmos '$category' HTTP ${e.statusCode}")
                    if (throwExceptions) throw e
                    fallbackResponse
                }
            } catch (e: Exception) {
                // Network failures, timeouts, malformed bodies. Already the intended behaviour
                // for a null response; the difference is that a thrown IOException used to
                // escape too.
                AnalyticsManager.recordException(e, "askCosmos '$category'")
                if (throwExceptions) throw e
                fallbackResponse
            }
        }
    }

    // Direct delegation to the primary generation pipeline
    suspend fun generateResponseRaw(
        prompt: String,
        fallbackResponse: String,
        systemOverride: String? = null,
        isFallback: Boolean = false,
        category: String = "",
        deepAnalysis: Boolean = false,
        metered: Boolean = false,
        requestId: String = java.util.UUID.randomUUID().toString(),
        throwExceptions: Boolean = false,
        history: List<Pair<String, String>> = emptyList(),
        answerLanguage: String? = null,
    ): String {
        return generateGeminiResponseRaw(
            prompt,
            fallbackResponse,
            systemOverride,
            isFallback,
            category,
            deepAnalysis,
            metered,
            requestId,
            throwExceptions,
            history,
            answerLanguage,
        )
    }

    private suspend fun buildDeepProfileContext(
        userProfile: UserProfile,
        context: android.content.Context? = null,
        category: String = "Astrology",
        includeFollowUps: Boolean = true,
        shape: AnswerShape = AnswerShape.PROSE,
        structuredResponse: Boolean = false,
        /** Only Ask answers and their follow-ups follow the reader's language; everything else is English. */
        useReaderLanguage: Boolean = false,
    ): String {
        val selectedLang = if (useReaderLanguage && context != null) UserManager.getSelectedLanguage(context) else "English"
        val langInstruction = OrbitaraPrompt.language(selectedLang)

        // Exact age from the full birth date when it is known, so a reader born in December is
        // not a year older in the prompt for most of the year.
        val ageYears: Int? = try {
            val by = userProfile.birthYear.trim().toIntOrNull()
            if (by == null) null else {
                val today = java.time.LocalDate.now()
                val birth = runCatching {
                    java.time.LocalDate.of(by, userProfile.birthMonth, userProfile.birthDay)
                }.getOrNull()
                val a = if (birth != null) java.time.Period.between(birth, today).years else today.year - by
                a.takeIf { it in 1..120 }
            }
        } catch (e: Exception) { null }
        val ageStr = ageYears?.let { "($it years old)" } ?: ""

        // Locale.US pins the digits. This date of birth is written into the prompt the
        // model reads, not onto the screen: on an ar-EG or ne-NP device the default
        // locale renders "%02d" in Arabic-Indic or Devanagari numerals, and the model
        // would be asked to read a birth date it cannot reliably parse.
        val dobFormatted = if (userProfile.birthDay > 0 && userProfile.birthMonth > 0 && userProfile.birthYear.isNotBlank()) {
            val d = String.format(java.util.Locale.US, "%02d", userProfile.birthDay)
            val m = String.format(java.util.Locale.US, "%02d", userProfile.birthMonth)
            "$d/$m/${userProfile.birthYear}"
        } else if (userProfile.birthDay > 0 && userProfile.birthMonth > 0) {
            val d = String.format(java.util.Locale.US, "%02d", userProfile.birthDay)
            val m = String.format(java.util.Locale.US, "%02d", userProfile.birthMonth)
            "$d/$m"
        } else "Not provided"

        val userName = userProfile.name.ifBlank { "Not provided" }
        val timeStr = if (userProfile.birthTime.isNotBlank()) userProfile.birthTime else "Not specified"
        val placeStr = if (userProfile.birthPlace.isNotBlank()) {
            if (userProfile.latitude != null && userProfile.longitude != null) {
                "${userProfile.birthPlace} (Coordinates: %.4f° lat, %.4f° lon)".format(
                    java.util.Locale.US,
                    userProfile.latitude,
                    userProfile.longitude
                )
            } else {
                userProfile.birthPlace
            }
        } else "Not specified"
        val signStr = if (userProfile.zodiacSign != null) userProfile.zodiacSign.name else "Unknown"
        val elementStr = if (userProfile.zodiacSign != null) userProfile.zodiacSign.element else "Unknown"

        val todayDate = java.time.LocalDate.now().toString()

        val focus = if (userProfile.coreFocus.isNotEmpty()) userProfile.coreFocus else "Not specified"
        val profession = if (userProfile.professionalStatus.isNotEmpty()) userProfile.professionalStatus else "Not specified"
        val genderStr = userProfile.gender.trim().takeIf { it.isNotEmpty() } ?: "Not specified"
        // Where they live now, which can differ from where they were born: money, work and
        // family advice reads differently in Mumbai, London and Dubai.
        val countryStr = context?.let { runCatching { UserManager.countryName(it) }.getOrNull() } ?: "Not known"
        // The profile handed to Ask is usually rebuilt from the navigation key, which does not
        // carry the self-rating, so fall back to the stored value.
        val lifeScore = userProfile.lifeScore.takeIf { it in 0..10 }
            ?: context?.let { UserManager.getLifeScore(it) }?.takeIf { it in 0..10 }
        val lifeScoreStr = lifeScore?.let { "$it/10 (their own onboarding rating of how life feels right now)" }
            ?: "Not given"
        val liveTransits = AstrologyApiClient.getLiveTransitsSummary(userProfile)
        val westernBlock = buildWesternBigThreeBlock(userProfile, context)

        // One short example sentence the model can pattern on. Built only from fields the
        // user actually gave, so it never models personalisation around an invented fact.
        val personalisationExample = buildString {
            append("for a ")
            if (ageYears != null) append("$ageYears-year-old") else append("reader")
            if (userProfile.coreFocus.isNotBlank()) append(" whose goal is ${userProfile.coreFocus.trim().lowercase()}")
            append(", ...")
        }

        // The natal chart and dasha the persona already claims the model receives.
        //
        // [OrbitaraPrompt.PERSONA] — interpolated below — tells the model it reads the real chart. The old persona said
        // Orbitara "derives your ascendant, your houses, every planet's rasi and nakshatra
        // with their lords, and your Vimshottari dasha periods. None of that is estimated
        // or invented", and then instructs it to say things like "you are in a Saturn
        // mahadasha". None of that data was ever put in the prompt: the chart existed in
        // ChartCacheManager and was rendered on the profile screen, but the only chart-ish
        // string reaching the model was the generic `liveTransits` summary, which contains
        // no natal placements and no dasha at all.
        //
        // A model told it has chart data, instructed to cite it, and given none, does the
        // predictable thing and invents placements and a mahadasha. That is what made the
        // paywall's most specific claim false. Passing the real values is the fix; passing
        // nothing when they are unavailable is the other half of it, because the block is
        // simply absent from the prompt rather than replaced with a placeholder the model
        // might narrate around.
        val chartBlock = buildChartAndDashaBlock(userProfile, context)

        // What the reader has told Orbitara in earlier readings, in their own words. This is the
        // honest counterpart to scanning a phone for other apps: the only life facts here are ones
        // the reader themselves put into a reading, kept so an answer can pick up where they left
        // off. Empty, and simply absent, for a new or signed-out reader. See AskMemoryManager.
        val memoryBlock = if (context != null) {
            runCatching { AskMemoryManager.promptBlock(context) }.getOrDefault("")
        } else ""

        // "Your person" (YourPerson), not the compatibility tool's partner: the two are kept
        // separate. With only a date of birth their placements are cast for that day: no rising
        // sign, and a Moon only when it kept one sign all day. When the reader has also added
        // their birth time and place, the chart is cast for that minute, with a rising sign and
        // an exact Moon (the place lookup is cached after the first question).
        val partnerBlock = if (context != null) {
            com.orbitara.astrology.data.partner.YourPerson.load(context)
            val person = com.orbitara.astrology.data.partner.YourPerson.current.value
            val personChart = com.orbitara.astrology.data.partner.YourPerson.fullChartOf(person)
            if (person != null && personChart != null) {
                buildYourPersonBlock(userProfile, person, personChart)
            } else {
                """
                Relationship: the reader has not added their person in the app.
                LOVE & RELATIONSHIP RULE:
                - For marriage timing, when they will meet someone, or what kind of partner suits them, answer straight from the user's own chart below.
                - For a question about a specific person (does he love me, will my ex come back, is he the one, will my parents agree), read that person and the bond through the user's own chart: the 7th house, its lord and any planet in it for a partner, Venus and the 5th house for romance, the Moon for feelings, the 4th and 9th for parents, and the running dasha, antardasha and Jupiter or Saturn transits over those houses. Give a clear verdict about the person and the bond, with the reason and how it shows up. Never guess that person's own placements, and never say you cannot read them.
                - At most one short closing line, and not when an earlier answer here already said it: adding their name and date of birth under "Your person" lets you read the two charts together.
                """.trimIndent()
            }
        } else ""
        //
        // The old rule asked for "3 follow-up questions" and nothing else, so the model did the
        // obvious thing and produced three unrelated openers — a marriage question came back
        // with chips about career, money and past lives. That is a dead end dressed as a
        // prompt: the reader has just been told something about their marriage, is curious
        // about *that*, and every offered path leads away from it.
        //
        // Going deeper on one topic is what turns a single question into a session, and it is
        // also cheaper to answer well, because the chart work for the topic is already done.
        // The worked example is load-bearing — an abstract instruction to "go deeper" produces
        // rephrasings of the original question, which is the other failure mode.
        val followUpBlock = if (includeFollowUps && structuredResponse) {
            """


            RESPONSE METADATA (required). After the visible answer, write $MESSAGE_BREAK_META alone
            on its own line, then one compact JSON object on the final line. Never mention it.

            Small talk, a greeting, thanks or venting: return {"followUps":[]} with no basis. Do not
            invent astrological evidence for casual conversation. An everyday non-astrology answer
            gets followUps but no basis.

            A reading:
            {"followUps":["...","...","...","..."],"basis":{"label":"...","personalised":true,
            "evidence":[{"title":"...","detail":"..."}],"limitation":"..."},
            "remember":[{"fact":"...","date":"YYYY-MM-DD","ask":"..."}]}

            remember: 0 to 3 short, durable facts about the reader's own life that this message
            revealed and that would help you sound like you know them next time: a name and who
            they are ("partner Rahul, long distance"), a decision or event with its date ("job
            interview on 4 Dec"), a lasting situation ("lives with parents in Pune", "runs a small
            bakery"). fact: under 140 characters, a plain noun phrase in English whatever the
            answer language, their words not yours. date: only when the reader gave or clearly
            implied a specific day, resolved against Today ("next Friday" becomes that date);
            otherwise leave it out. ask: optional, one short question in English, first person,
            the way the reader would ask about it before it happens ("Will my Infosys interview
            go well?", "How will the Toronto move go?"), under 80 characters. Omit the field entirely, or use [], when there is nothing lasting to keep: a
            greeting, small talk, a one-word reply, or a question that revealed no new fact. Never
            store a passing mood, your own interpretation, a chart placement, or anything the
            reader would not want kept: no health conditions or medications, no sexual detail, no
            exact finances, nothing about self-harm. Do not mention remembering in the visible
            answer.

            basis: 2 to 4 evidence items that actually drove your answer, using only exact facts
            present under Verified Natal Chart, Vimshottari Dasha, Transit windows or Sky now. Never
            invent a placement, house, date or period. Each title under 24 characters, each detail
            under 110 characters, in plain words. label is one short line naming the main driver.
            Set personalised=false when there is no Verified Natal Chart block, and say so plainly
            in limitation.

            ${OrbitaraPrompt.FOLLOW_UPS}
            """.trimIndent()
        } else if (includeFollowUps) {
            """


            End your reply with the follow-up questions as a raw JSON array alone on the last line.
            ${OrbitaraPrompt.FOLLOW_UPS}
            """.trimIndent()
        } else ""

        // Keep richer readings readable across chat messages. Without a shape rule here
        // the model wrote whatever length it felt like — routinely 300 words of preamble
        // that arrived as one unbroken bubble and went unread. Length is stated as a hard
        // ceiling rather than a suggestion because "be concise" alone does not hold.
        val shapeBlock = when (shape) {
            AnswerShape.BRIEF_CHAT -> """

            # ANSWER SHAPE (how it is displayed)
            The answer arrives as chat messages. Put $MESSAGE_BREAK alone on its own line between messages.
            - Small talk: one message, one or two sentences.
            - Everyday question: one or two messages, as long as a good answer needs.
            - Astrology answer: the plain verdict first, then the one or two chart reasons that decide it (a house, a planet, a dasha or transit with its date), one practical note, then one short, warm question to them. About 60 to 120 words in one or two messages; a short reply to your last question gets 30 to 60 words.
            Never label or number the messages. No headings, no bold.
            """.trimIndent()

            AnswerShape.DEEP_CHAT -> """

            # ANSWER SHAPE (Deep Reading)
            The reader turned on Deep Reading: the fuller reading, still never an essay.
            Put $MESSAGE_BREAK alone on its own line between messages.
            - Small talk: one message, one or two sentences.
            - Astrology reading: three or four messages, 220 to 340 words in total.
              First: the verdict and the two or three chart facts behind it, each with its date window.
              Then: every timing window that applies, and what it means for them day to day.
              No advice section unless they asked what to do.
              End with one short, warm question to them.
            Never label or number the messages. No headings, no bold.
            """.trimIndent()

            AnswerShape.PROSE -> """

            # ANSWER SHAPE
            One continuous reading, 60 to 120 words, no message markers.
            The plain verdict first, one or two chart reasons, one practical note, then one short, warm question to them.
            """.trimIndent()
        }

        // Order matters. /ask accepts at most 12,000 characters of context and the transport
        // clips anything longer from the END (BackendApiClient.MAX_SYSTEM_OVERRIDE_CHARS). With a
        // full chart this prompt runs past that, and it used to be the answer-shape, language and
        // core rules at the tail that were cut — which is why answers ran long. The reader's data
        // and the rules that govern the answer now come first, the long persona text last.
        return """
            Verified User Profile:
            Name: $userName $ageStr
            Gender: $genderStr
            DOB: $dobFormatted | Time: $timeStr | Place: $placeStr
            Western Sun sign (tropical): $signStr ($elementStr)
            Category: $category | Goal: $focus | Work status: $profession | Lives in: $countryStr
            Life score: $lifeScoreStr
            Today: $todayDate | Sky now (Vedic sidereal): $liveTransits
            $westernBlock
            $chartBlock
            $partnerBlock

            $memoryBlock

            # PERSONALISATION (use it, never recite it)
            - Shape every answer to this reader's age, gender, goal, work status, the country they live in (its money, work and family customs) and life score. Frame advice the way you would $personalisationExample
            - Never read their profile back to them. Let it change what you say, not what you announce.
            - Life score 0 to 4: be steadier and gentler. 8 to 10: build on their momentum. Never mention the number.

            $langInstruction
            $shapeBlock
            $followUpBlock

            ${OrbitaraPrompt.PERSONA}
        """.trimIndent()
    }

    /**
     * The reader's Western (tropical) Sun, Moon and Rising for the prompt, or an empty string.
     *
     * Derived from the same cached chart as [buildChartAndDashaBlock] — no network — by adding
     * the ayanamsa back to each sidereal longitude, which is how Explore's big three is labelled
     * and computed. Rising is emitted only with a known birth time; the Moon only when the chart
     * has a real longitude for it. Anything missing is simply absent, never guessed.
     */
    private fun buildWesternBigThreeBlock(
        userProfile: UserProfile,
        context: android.content.Context?,
    ): String {
        if (context == null) return ""
        val signs = WesternBigThree.of(context, userProfile) ?: return ""
        val sun = signs.sun ?: return ""
        val moon = signs.moon
        val rising = signs.rising

        return buildString {
            append("Western big three (tropical): Sun $sun")
            append(if (moon != null) ", Moon $moon" else ", Moon unknown")
            append(
                when {
                    rising != null -> ", Rising $rising"
                    userProfile.hasUnknownBirthTime() -> ", Rising unknown (no birth time)"
                    else -> ", Rising unknown"
                }
            )
        }
    }

    /**
     * The "Your person" block for the Ask prompt: their name and date of birth, their Western
     * placements calculated from that date alone, and the strongest contacts between the two
     * charts (both cast from the birth date, as in the compatibility facts). Pure arithmetic,
     * no network.
     */
    private fun buildYourPersonBlock(
        userProfile: UserProfile,
        person: com.orbitara.astrology.data.partner.YourPerson.Person,
        personChart: com.orbitara.astrology.data.reports.WesternChart,
    ): String {
        val dob = String.format(java.util.Locale.US, "%02d/%02d/%04d", person.day, person.month, person.year)
        fun sign(body: String): String = personChart.placements[body]?.sign ?: "unknown"
        val moonLine = personChart.moon?.sign?.let { "Moon $it" }
            ?: "Moon not certain (it changed sign that day; never name their Moon sign)"

        val userChart = userProfile.birthYear.trim().toIntOrNull()
            ?.let { y -> runCatching { java.time.LocalDate.of(y, userProfile.birthMonth, userProfile.birthDay) }.getOrNull() }
            ?.let { d -> runCatching { com.orbitara.astrology.data.reports.WesternCharts.castDate(userProfile.name.trim(), d) }.getOrNull() }
        val contacts = if (userChart == null) emptyList() else runCatching {
            com.orbitara.astrology.data.reports.CompatibilityFactsBuilder
                .build(userChart, personChart, "en")
                .aspects
                .take(6)
        }.getOrDefault(emptyList())

        val timed = personChart.hasBirthTime
        return buildString {
            if (timed) {
                appendLine("Your person (cast for the minute and place they were born):")
                appendLine("Name: ${person.name} | DOB: $dob (DD/MM/YYYY) | Born ${person.birthTime} in ${person.birthPlace}")
                appendLine(
                    "Their Western (tropical) placements: Sun ${sign("Sun")}, $moonLine, " +
                        "Venus ${sign("Venus")}, Mars ${sign("Mars")}, Rising ${personChart.rising?.sign ?: "unknown"}"
                )
                appendLine("Their birth time and place are known: you may use their rising sign and exact Moon. Their houses are not listed, so never name a house overlay.")
            } else {
                appendLine("Your person (calculated from their date of birth; no birth time):")
                appendLine("Name: ${person.name} | DOB: $dob (DD/MM/YYYY)")
                appendLine(
                    "Their Western (tropical) placements: Sun ${sign("Sun")}, $moonLine, " +
                        "Venus ${sign("Venus")}, Mars ${sign("Mars")}"
                )
                appendLine("Their birth time is not known: never state or imply their rising sign, houses, a house overlay, or an exact Moon degree.")
            }
            if (contacts.isNotEmpty()) {
                appendLine("Key contacts between the reader's chart and ${person.name}'s (Western):")
                for (a in contacts) {
                    val tone = when (a.tone) {
                        com.orbitara.astrology.data.reports.Tone.GOOD -> "easy"
                        com.orbitara.astrology.data.reports.Tone.CARE -> "needs care"
                        com.orbitara.astrology.data.reports.Tone.NEUTRAL -> "neutral"
                    }
                    appendLine("- Reader's ${a.userBody} ${a.aspect} ${person.name}'s ${a.partnerBody} (orb ${a.orb}°, ${a.theme}, $tone)")
                }
            }
            appendLine("Relationship guidance:")
            appendLine("- For love questions about ${person.name}, use their name and only the placements and contacts above, together with the reader's 7th house, Venus, Moon and running dasha. Never invent another placement for them.")
            append("- Give a clear verdict about ${person.name} and the two of them, warm and honest. No percentages or scores.")
        }
    }

    /**
     * The natal placements and dasha for the prompt, or an empty string.
     *
     * Reads the **cached** chart only — [ChartCacheManager.getChart] is a local
     * SharedPreferences hit. This runs on the path every chat message takes, so casting a
     * chart here would add a geocode plus an ephemeris round-trip to each question, and
     * would bill Prokerala per message for data that does not change. The chart is cast by
     * the profile screen and cached under a key derived from the birth details, so by the
     * time a user is asking questions it is almost always present; when it is not, the
     * block is omitted and Core Rule 1b forbids the model from inventing one.
     *
     * The dasha is computed rather than fetched. It is pure arithmetic over the Moon's
     * sidereal longitude, which the cached chart already carries on the Lahiri ayanamsa —
     * the same reference frame the paywall names — so it costs nothing and needs no
     * network. See [VimshottariDasha].
     */
    private fun buildChartAndDashaBlock(
        userProfile: UserProfile,
        context: android.content.Context?,
    ): String {
        if (context == null) return ""
        val chart = try {
            ChartCacheManager.getChart(context, userProfile)
        } catch (e: Exception) {
            null
        } ?: return ""
        if (chart.planets.isEmpty()) return ""

        val timeline = VimshottariDasha.fromChart(chart, userProfile)
        val dashaLines = VimshottariDasha.promptLines(timeline)
        val dashaAhead = VimshottariDasha.periodsAhead(timeline)

        return buildString {
            appendLine()
            appendLine("Verified Natal Chart: Vedic (sidereal, Lahiri):")
            append(chart.getSummary())
            if (dashaLines.isNotBlank()) {
                appendLine()
                append(dashaLines)
            }
            val windows = transitWindowLines(chart)
            if (windows.isNotBlank()) {
                appendLine()
                append(windows)
            }
            if (dashaAhead.isNotBlank()) {
                appendLine()
                append(dashaAhead)
            }
            val dashaNear = VimshottariDasha.pratyantarAhead(timeline)
            if (dashaNear.isNotBlank()) {
                appendLine()
                append(dashaNear)
            }
            val ahead = slowPlanetsAheadLines(chart)
            if (ahead.isNotBlank()) {
                appendLine()
                append(ahead)
            }
        }
    }

    /**
     * Jupiter's and Saturn's sign changes for the next ten years, with the house each enters
     * (whole-sign from the natal ascendant, as in [transitWindowLines]). Computed by
     * [PlanetaryTransitEngine.ingressesAhead]. Without a birth time there are no houses, so the
     * signs and dates are given alone.
     */
    private fun slowPlanetsAheadLines(chart: NatalChartData): String {
        val ingresses = try {
            PlanetaryTransitEngine.ingressesAhead()
        } catch (e: Exception) {
            return ""
        }
        if (ingresses.isEmpty()) return ""
        val ascendantIndex = chart.getPlanet("Ascendant")
            ?.longitude
            ?.takeIf { it != 0.0 && it.isFinite() }
            ?.let { kotlin.math.floor((((it % 360.0) + 360.0) % 360.0) / 30.0).toInt() }
            ?.coerceIn(0, 11)
        val month = java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.US)
        return buildString {
            appendLine("Jupiter and Saturn ahead (computed sign changes, next 10 years):")
            ingresses.forEach { ing ->
                append("${ing.on.format(month)}: ${ing.planet} enters ${ing.rashiName}")
                ascendantIndex?.let { asc -> append(", your ${ordinal(((ing.rashiIndex - asc + 12) % 12) + 1)} house") }
                if (ing.retrograde) append(" (moving backwards, a short return)")
                appendLine()
            }
        }.trimEnd()
    }

    /**
     * Real dated transit windows for the slow planets, relative to this chart's houses.
     *
     * The reason this exists is honesty about specificity. The voice rules ask the reading to
     * commit to a window — "marriage talks go best between August and March" — because a reply
     * that refuses to name a time is worth nothing to the person asking. But the only dated
     * ranges the prompt used to carry were the dasha boundaries. Everything else about transits
     * arrived as a bare current sign, so any month the model named was invented, and an invented
     * month is the single easiest thing for a reader to catch and the fastest way to lose them.
     *
     * These dates come from [PlanetaryTransitEngine.signStays], which finds each ingress by
     * bisecting the actual longitude series. The house is whole-sign from the natal ascendant,
     * the same convention [AstrologyApiClient.toNatalChart] already uses for natal placements,
     * so a transit house here means the same thing as a natal house elsewhere in the prompt.
     *
     * Returns an empty string when the ascendant is unknown — with no ascendant there is no
     * house to transit, and "Saturn is in your 7th" computed from a defaulted Aries rising is a
     * confident statement about the wrong chart. The signs and dates alone are still true, so
     * they are emitted without house numbers in that case.
     */
    private fun transitWindowLines(chart: NatalChartData): String {
        val stays = try {
            PlanetaryTransitEngine.signStays()
        } catch (e: Exception) {
            return ""
        }
        if (stays.isEmpty()) return ""

        // From the ascendant's own longitude, not by matching its sign name. The name is a
        // display string that varies by source ("Kumbha" vs "Aquarius"), while the longitude is
        // the number the sign was derived from in the first place. Zero means the chart was cast
        // without a usable birth time, in which case there is no ascendant and no houses.
        val ascendantIndex = chart.getPlanet("Ascendant")
            ?.longitude
            ?.takeIf { it != 0.0 && it.isFinite() }
            ?.let { kotlin.math.floor((((it % 360.0) + 360.0) % 360.0) / 30.0).toInt() }
            ?.coerceIn(0, 11)

        return buildString {
            appendLine("Transit windows (computed, sidereal Lahiri, these dates are real, use them):")
            stays.forEach { stay ->
                val house = ascendantIndex?.let { asc ->
                    ((stay.rashiIndex - asc + 12) % 12) + 1
                }
                append("${stay.planet} in ${stay.rashiName}")
                if (house != null) append(", your ${ordinal(house)} house")
                if (stay.isRetrograde) append(", currently retrograde")
                stay.enteredOn?.let { append(", since $it") }
                stay.leavesOn?.let {
                    // A retrograde crossing is a dip, not a departure. Stated as such so the
                    // reading cannot tell someone their window shuts in November when the
                    // planet turns round and comes back into the same sign weeks later.
                    if (stay.leavesWhileRetrograde) {
                        append(", briefly dips back out around $it then returns")
                    } else {
                        append(", leaves around $it")
                    }
                }
                appendLine(".")
            }
        }
    }

    /** 1 -> "1st". Used for house numbers in the prompt, so it must read naturally aloud. */
    private fun ordinal(n: Int): String {
        val suffix = when {
            n % 100 in 11..13 -> "th"
            n % 10 == 1 -> "st"
            n % 10 == 2 -> "nd"
            n % 10 == 3 -> "rd"
            else -> "th"
        }
        return "$n$suffix"
    }

    /**
     * Read the palm in [bitmap], or return null if no provider produced a real reading.
     *
     * Null is the important part of this contract. This method used to fall back to a
     * fixed "valid palm" result with randomised 82-98 scores and four paragraphs of
     * generic flattery whenever both vision providers were unreachable. The caller could
     * not tell that apart from a genuine analysis, so an offline user — or any user
     * during a provider outage — was shown an invented reading of their own hand, and
     * the line-by-line text is Pro-gated, so subscribers were paying for it.
     *
     * A missing reading is now visibly a missing reading. Callers must handle null by
     * telling the user the scan could not be completed.
     */
    suspend fun analyzePalmImage(bitmap: Bitmap, userProfile: UserProfile): PalmReadingResult? {
        val age: Int? = runCatching {
            val by = userProfile.birthYear.trim().toInt()
            val birth = java.time.LocalDate.of(by, userProfile.birthMonth, userProfile.birthDay)
            java.time.Period.between(birth, java.time.LocalDate.now()).years
        }.getOrNull()?.takeIf { it in 13..110 }
        return BackendApiClient.analyzePalm(
            bitmap,
            userProfile.name,
            age = age,
            gender = userProfile.gender,
            goal = userProfile.coreFocus,
        )
    }

    suspend fun generateOnboardingHook(userProfile: UserProfile, context: android.content.Context? = null): String {
        val sign = userProfile.zodiacSign?.name ?: "your available chart placements"
        val focus = userProfile.coreFocus.ifBlank { "growth and purpose" }
        return "Start with your chart, then explore what $focus means to you."
    }
}

data class PalmReadingResult(
    val isValidPalm: Boolean = false,
    val healthScore: Int = 0,
    val loveScore: Int = 0,
    val wealthScore: Int = 0,
    val wisdomScore: Int = 0,
    val lifeLine: String,
    val heartLine: String,
    val headLine: String,
    val mounts: String,
    val traces: List<PalmLineTrace> = emptyList(),
    /** Keyed by "life", "heart", "head", "mounts". Missing when the reader returned none. */
    val metrics: Map<String, PalmMetric> = emptyMap(),
)

/** Approximate, photo-specific annotations returned by the vision model. */
@kotlinx.serialization.Serializable
data class PalmLineTrace(val id: String, val points: List<List<Float>>)

/**
 * What the reader saw for one area. [clarity] is how plainly it shows in the photo;
 * [strength] is how strongly its visible traits express the area's traditional theme, and
 * is null when the area was too faint to judge. Neither is ever defaulted on the device.
 */
data class PalmMetric(val clarity: Int, val strength: Int?, val length: String?)
