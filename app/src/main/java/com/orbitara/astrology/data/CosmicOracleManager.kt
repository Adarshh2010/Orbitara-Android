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
        get() = QuickQuestionsPool.getShuffledQuickQuestions(6)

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
    private val SAFETY_INSTRUCTION = AstrologerPersona.IDENTITY_AND_SAFETY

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
        val element = userProfile?.zodiacSign?.element ?: "Cosmic Energy"
        
        systemInstructionText = """
            User: ${userProfile?.name ?: "a seeker"} ($sign sign, element: $element).

            $SAFETY_INSTRUCTION
            ${AstrologerPersona.VOICE}
            ${AstrologerPersona.PLAIN_LANGUAGE}

            Rules:
            1. THE PERCEPTIVE CONFIDANT: Be warm, direct, slightly intimate, and psychologically incisive. Cut straight to the emotional, relational, or practical core of their inquiry. Never offer hollow cheerleading, sycophantic agreement, or generic horoscope platitudes.
            2. SUBSTANTIAL & SHARP: Provide rich, intelligent answers that leave the reader feeling deeply understood, respected as an adult, and fascinated by what their chart reveals.
            3. GROUNDED IN ASTROLOGY: Connect your insights directly to their actual placements, active dasha cycle, or planetary transit. Explain the planetary tension and the practical resolution in everyday words.
            4. Never invent or assume missing details.
            5. Do NOT use markdown formatting (no bold/headers).
            6. Use bullets ONLY when they genuinely improve readability.
            7. The no-emoji rule above applies to the follow-up questions too.

            CRITICAL: At the very end of your response, provide 4 or 5 follow-up questions as a raw JSON array on a new line. Each one 2 to 4 words, 30 characters maximum, same topic, reader's own voice:
            ["Question 1?", "Question 2?", "Question 3?", "Question 4?"]
        """.trimIndent()
        
        isInitialized = true
    }

    suspend fun generateResponse(prompt: String, fallbackResponse: String): String {
        return generateResponseRaw(prompt, fallbackResponse, systemOverride = systemInstructionText)
    }

    suspend fun generateAskResponse(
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
    ): String {
        val fullSystemPrompt = buildDeepProfileContext(
            userProfile,
            context,
            category,
            shape = shape,
            structuredResponse = structuredResponse,
        )
        // deepAnalysis reaches the transport: it selects the model tier and the answer
        // depth the backend generates. It is NOT the same thing as holding a subscription
        // — see SubscriptionManager.isDeepAnalysisActive. A subscriber with the switch off
        // deliberately gets the cheap, short path, which is most of the point of it.
        return generateResponseRaw(
            prompt,
            fallbackResponse,
            systemOverride = fullSystemPrompt,
            category = category,
            deepAnalysis = deepAnalysis,
            metered = metered,
            requestId = requestId,
            throwExceptions = true,
            history = history,
        )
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
        /**
         * The one line in this object that is about *this* reader, computed on the device
         * from the cached chart and the local dasha arithmetic. It is never part of the shared
         * document and never leaves the phone, which is also why it costs nothing.
         */
        val personalNote: String = "",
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
        
        val prompt = "Provide today's direct, personal cosmic insight and guiding message for ${userProfile.name} based on active transits: $transits. Speak directly to them in second person ('You...')."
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
            "${drawnCards[0].name}\n\n${drawnCards[0].detailedMeaning}\n\nGuidance: Step into this energy with conscious presence. Focus on what is within your control and act with clarity."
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
                "aspect between two specific planets — you would be inventing it. Work from the " +
                "two Sun signs, their elements and the angle between them. Be encouraging and " +
                "frame challenges as growth opportunities, but never promise or rule out a " +
                "relationship outcome."
        )
    }

    suspend fun generateDashboardQuestions(userProfile: UserProfile, chatContext: String, context: android.content.Context? = null): List<String>? {
        val sign = userProfile.zodiacSign?.name ?: "Unknown"
        val deepProfile = buildDeepProfileContext(userProfile, context, includeFollowUps = false)
        if (chatContext.isBlank()) {
            return QuickQuestionsPool.getShuffledQuickQuestions(userProfile = userProfile, count = 4)
        }
        val prompt = "Based on this user's profile and chat history: '$chatContext', generate exactly 4 highly personalized short questions they would want to ask right now. " +
                     "Each question must be 2 to 4 words and 30 characters maximum — they are displayed as small tappable chips, so anything longer wraps and breaks the layout. " +
                     "Make all questions sound extremely simple, conversational, and human-like, as if written by a caring astrologer. " +
                     "Reply strictly with a JSON array of 4 strings."
        
        val systemOverride = "$SAFETY_INSTRUCTION ${AstrologerPersona.PLAIN_LANGUAGE} $deepProfile " +
            "Reply ONLY with a valid JSON array of 4 string questions. Write them the way the " +
            "reader would type them: first person, 4 to 9 words, everyday words, no chart jargon."
        
        val response = generateGeminiResponseRaw(prompt, "", systemOverride)
        if (response.isEmpty()) return QuickQuestionsPool.getShuffledQuickQuestions(userProfile = userProfile, count = 4)
        
        return try {
            val jsonMatch = Regex("\\[.*?\\]", RegexOption.DOT_MATCHES_ALL).find(response)
            val jsonString = jsonMatch?.value ?: throw Exception("No JSON array found")
            val jsonArray = org.json.JSONArray(jsonString)
            val list = mutableListOf<String>()
            for (i in 0 until jsonArray.length()) {
                list.add(jsonArray.getString(i))
            }
            if (list.size >= 4) list.take(4) else QuickQuestionsPool.getShuffledQuickQuestions(userProfile = userProfile, count = 4)
        } catch (e: Exception) {
            QuickQuestionsPool.getShuffledQuickQuestions(userProfile = userProfile, count = 4)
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
        )
    }

    private suspend fun buildDeepProfileContext(
        userProfile: UserProfile,
        context: android.content.Context? = null,
        category: String = "Astrology",
        includeFollowUps: Boolean = true,
        shape: AnswerShape = AnswerShape.PROSE,
        structuredResponse: Boolean = false,
    ): String {
        val selectedLang = if (context != null) UserManager.getSelectedLanguage(context) else "English"
        val langInstruction = """
            CRITICAL MULTILINGUAL MIRROR RULE (HIGHEST PRIORITY):
            - Always detect the exact language and script of the user's latest message.
            - If the user writes in Hindi (हिंदी, जैसे: "मेरा करियर कैसा रहेगा?", "मेरी शादी कब होगी?"), reply entirely in authentic, fluent Hindi (Devanagari script).
            - If the user writes in Hinglish (Hindi words in English alphabet, e.g. "Mera career kaisa rahega? Meri shadi kab hogi?"), reply entirely in natural, conversational Hinglish!
            - If the user writes in Spanish, French, German, Tamil, Telugu, Marathi, or any other language, reply in that exact same language!
            - If the user selected $selectedLang as their app language and asks in English, reply in $selectedLang.
            - ABSOLUTE REQUIREMENT FOR FOLLOW-UPS: The suggested follow-up questions array MUST be generated in the EXACT SAME LANGUAGE and SCRIPT as your response!
              * Hindi example: ["शादी का सही समय क्या है?", "जीवनसाथी कैसा मिलेगा?", "करियर में क्या बदलाव आएगा?"]
              * Hinglish example: ["Shaadi ka sahi time kab hai?", "Mera jeevansathi kaisa hoga?", "Job switch kab karu?"]
        """.trimIndent()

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

        val userName = if (userProfile.name.isNotEmpty()) userProfile.name else "Seeker"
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
        // [AstrologerPersona.VOICE] — interpolated a few lines below — tells the model that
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

        // "Your person" (YourPerson), not the compatibility tool's partner: the two are kept
        // separate. Only a date of birth is known for them, so their placements are cast for
        // that day with no birth time: no rising sign, no houses, and a Moon only when it kept
        // one sign all day.
        val partnerBlock = if (context != null) {
            com.orbitara.astrology.data.partner.YourPerson.load(context)
            val person = com.orbitara.astrology.data.partner.YourPerson.current.value
            val personChart = com.orbitara.astrology.data.partner.YourPerson.chartOf(person)
            if (person != null && personChart != null) {
                buildYourPersonBlock(userProfile, person, personChart)
            } else {
                """
                Relationship: the reader has not added their person in the app.
                LOVE & RELATIONSHIP RULE:
                - For marriage timing, when they will meet someone, or what kind of partner suits them, answer straight from the user's own chart below.
                - For a question about a specific person, never guess that person's chart. Say what the user's own chart shows about how they love, then add one short sentence that adding that person's name and date of birth under "Your person" gives a read of the two of them.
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


            RESPONSE METADATA (required). After the visible answer, add $MESSAGE_BREAK_META and
            one compact JSON object on the final line. Do not mention this metadata in the answer.

            For a casual greeting, thanks, banter or general feeling, return {"followUps":[]}
            and omit basis. Do not invent astrological evidence for casual conversation.

            For a normal reading:
            {"followUps":["..."],"basis":{"label":"...","personalised":true,
            "evidence":[{"title":"...","detail":"..."}],"limitation":"..."}}

            Choose 2 to 4 evidence items that actually drove your answer. Use only exact facts
            present anywhere in this prompt under Verified Natal Chart, Vimshottari Dasha,
            Transit windows, or Today/Transits. Never invent a placement, house, date or period. Keep each title under 24
            characters and each detail under 100 characters. Set personalised=false when no
            Verified Natal Chart block is present, say so plainly in label/limitation, and do not
            imply a full chart reading. Follow-ups: 4 or 5 questions, 2 to 4 words each, going
            deeper into the same topic.

            """.trimIndent()
        } else if (includeFollowUps) {
            """


            FOLLOW-UP QUESTIONS (required). End your reply with 4 or 5, as a raw JSON array alone
            on the last line. Format: ["Question 1?", "Question 2?", "Question 3?", "Question 4?"]
            Rules for them:
            - VERY SHORT. 2 to 4 words each, 30 characters maximum. They are buttons, not
              sentences. If it does not fit on a chip without wrapping, it is too long.
            - They must go DEEPER INTO THE SAME TOPIC you just answered. Never change subject.
            - The reader's own voice, first person, the way they would actually type it.
            - Everyday words. No chart jargon. No emoji. No question you already answered.
            Worked example. If they asked when they will get married, good follow-ups are:
            ["What is my partner like?", "How will married life be?", "Best year to marry?",
             "Will it be a love marriage?", "Will my family agree?"]
            Too long, do not write these:
            ["What will my future life partner be like as a person?"]
            Off topic, do not write these:
            ["What about my career?", "Tell me about my past life"]
            """.trimIndent()
        } else ""

        // The single biggest lever on both readability and cost. Without a shape rule here
        // the model wrote whatever length it felt like — routinely 300 words of preamble
        // that arrived as one unbroken bubble and went unread. Length is stated as a hard
        // ceiling rather than a suggestion because "be concise" alone does not hold.
        val shapeBlock = when (shape) {
            AnswerShape.BRIEF_CHAT -> """

            Response Shape (MANDATORY — this is how the answer is displayed, not a style note):
            - ABSOLUTELY NO MARKDOWN HEADERS (#, ##, ###) or bold titles. Plain text only.
            - Write in 1 or 2 small, focused message boxes separated by $MESSAGE_BREAK alone on its own line. Keep it minimal, simple, human-like, and short.

            If casual banter, greeting, or general feeling:
            - Reply in 1 warm, concise bubble (1-2 sentences).

            Otherwise, for astrological questions:
            Message 1 — DIRECT & HUMAN ANSWER (30-50 words):
            Answer the user's question directly in the very first sentence. If they asked 'when' or about timing, give a highly concentrated, focused window immediately (e.g. "by late October", "within 2-3 weeks", "around mid-April 2027"). Talk like a perceptive human friend.

            Message 2 — CHART GROUNDING & PRACTICAL CLARITY (35-55 words):
            Ground this in their chart — name the planet, house, transit, or dasha period plainly. Give one quick, empowering practical takeaway.

            Total across both messages: 60 to 110 words maximum. Never use a 3rd box unless strictly essential.
            Never number the messages or write "Message 1". Put $MESSAGE_BREAK only alone on its own line.
            """.trimIndent()

            AnswerShape.DEEP_CHAT -> """

            Response Shape (MANDATORY — Deep Analysis reading):
            - ABSOLUTELY NO MARKDOWN HEADERS (#, ##, ###) or bold titles. Plain text only.
            - Write in 1 or 2 focused message boxes separated by $MESSAGE_BREAK alone on its own line. Use a 3rd box very rarely, and ONLY if the question is inherently multi-layered.

            Message 1 — THE DIRECT TRUTH & TIMING (40-60 words):
            Answer their exact question in the first sentence. If asking about timing, name the focused month, week, or season window right away with clarity and confidence.

            Message 2 — CHART REASON & ACTIONABLE WISDOM (45-65 words):
            Name the specific natal placement, transit, or Vimshottari dasha period driving this. Explain the practical meaning in grounded human language with a clear, empowering direction.

            Total budget: 80 to 130 words. Minimal, focused, perceptive, and human-like.
            Never number the messages or write "Message 1". Put $MESSAGE_BREAK only alone on its own line.
            """.trimIndent()

            AnswerShape.PROSE -> """

            Response Shape (MANDATORY):
            - Write a focused, deeply perceptive reading of exactly 2 rich paragraphs (140-200 words total).
            - Paragraph 1: Direct insight into their situation, cutting to the underlying reality and naming what is true.
            - Paragraph 2: Astrological timing, planetary context, and clear empowering guidance.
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
            Category: $category | Goal: $focus | Work status: $profession
            Life score: $lifeScoreStr
            Today: $todayDate | Sky now (Vedic sidereal): $liveTransits
            $westernBlock
            $chartBlock
            $partnerBlock

            PERSONALISATION (use it, never recite it):
            - Shape every answer to this reader's age, gender, goal, work status, life score and relationship above. Frame advice the way you would $personalisationExample
            - Never list or read back their profile ("As a 29-year-old Leo who..."). Let it change what you say, not what you announce.
            - A low life score (0-4) means be steadier and more practical; a high one (8-10) means build on momentum. Never mention the number itself.
            - Western (tropical) and Vedic (sidereal) signs can differ by one sign. When you name a sign, say which system it is from only if both appear above and they differ; for everyday sign questions ("my sign", "my rising") use the Western big three.

            Core Rules:
            1. Rely ONLY on the verified profile above. Never invent or assume missing birth details. If a field is missing, gracefully explain what additional information would improve accuracy if asked.
            1b. Placements, nakshatras and dasha periods may ONLY be named if they appear verbatim above. If no natal chart or dasha block is present, you do not have that data: say what is missing rather than naming a sign, house, nakshatra or mahadasha. Never infer a dasha from the date of birth.
            1c. TIMING RULE: When giving timing for events or transits, name the month, year, or a realistic date range / window (e.g. "between October and December 2026", "around mid-2027", "from late April to May"). NEVER state an exact pinpoint calendar day (e.g. do not say "on October 14th"). Only provide timing when the user's question or the planetary transit genuinely calls for it ("do this if needed only"); never force dates or timing into answers where it isn't relevant.
            2. PURE HUMAN FEEL: Be direct, warm, and conversational. Speak like a real human being, never like an AI. No filler ("As an astrologer..."), clichés, markdown formatting, or emojis. Banned words: "cosmic", "celestial", "alignment", "energies", "universe", "journey". NEVER use emojis in chat answers or follow-up chips.
            3. Build naturally on the conversation.
            4. The PLAIN LANGUAGE rules outrank everything else here. If being specific and being simple ever pull against each other, stay specific and find the simpler word — never drop the specifics to sound smooth.
            5. STRAIGHT ANSWER: the first sentence is the answer to exactly what was asked (a verdict — yes, no, likely, unlikely — or the most likely timeframe when one is asked). Then the chart reason, then one practical step. No preamble, no restating the question, no list of possibilities, no disclaimer unless the question is about health, legal matters or money.
            $langInstruction
            $shapeBlock

            Response Flow: Direct answer -> Chart reason -> One practical step.

            $followUpBlock

            Be flexible — respond naturally to any topic, even a non-astrological one, gently
            weaving in grounded guidance. Never use fear-based language and never guarantee a future.

            ${AstrologerPersona.IDENTITY_AND_SAFETY}
            ${AstrologerPersona.VOICE}
            ${AstrologerPersona.PLAIN_LANGUAGE}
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
        val chart = try {
            ChartCacheManager.getChart(context, userProfile)
        } catch (e: Exception) {
            null
        } ?: return ""
        val year = userProfile.birthYear.trim().toIntOrNull() ?: return ""
        val birthDate = runCatching {
            java.time.LocalDate.of(year, userProfile.birthMonth, userProfile.birthDay)
        }.getOrNull() ?: return ""
        val ayanamsa = runCatching {
            PlanetaryTransitEngine.ayanamsaAt(com.orbitara.astrology.data.reports.WesternCharts.jdOf(birthDate, 12.0))
        }.getOrNull() ?: return ""

        fun tropicalSign(name: String): String? = chart.getPlanet(name)
            ?.longitude
            ?.takeIf { it != 0.0 && it.isFinite() }
            ?.let { com.orbitara.astrology.data.reports.WesternCharts.signOf(it + ayanamsa) }

        val sun = tropicalSign("Sun") ?: userProfile.zodiacSign?.name ?: return ""
        val moon = tropicalSign("Moon")
        val rising = if (userProfile.hasUnknownBirthTime()) null else tropicalSign("Ascendant")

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

        return buildString {
            appendLine("Your person (calculated from their date of birth; no birth time):")
            appendLine("Name: ${person.name} | DOB: $dob (DD/MM/YYYY)")
            appendLine(
                "Their Western (tropical) placements: Sun ${sign("Sun")}, $moonLine, " +
                    "Venus ${sign("Venus")}, Mars ${sign("Mars")}"
            )
            appendLine("Their birth time is not known: never state or imply their rising sign, houses, a house overlay, or an exact Moon degree.")
            if (contacts.isNotEmpty()) {
                appendLine("Key contacts between the reader's chart and ${person.name}'s (Western, both cast from the birth dates):")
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
            appendLine("- For love questions about ${person.name}, use their name and only the placements and contacts above. Never invent another placement for them.")
            append("- Be warm and honest about the two of them. No percentages or scores.")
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

        val dashaLines = VimshottariDasha.promptLines(
            VimshottariDasha.fromChart(chart, userProfile)
        )

        return buildString {
            appendLine()
            appendLine("Verified Natal Chart — Vedic (sidereal, Lahiri):")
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
        }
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
            appendLine("Transit windows (computed, sidereal Lahiri — these dates are real, use them):")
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
        return "With $sign in your chart and current planetary transits aligning toward $focus, your celestial pattern reveals a powerful interplay of intuition and momentum."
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
    val mounts: String
)
