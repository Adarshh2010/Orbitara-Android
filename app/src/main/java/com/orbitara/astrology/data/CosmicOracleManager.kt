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
    val FIRST_TIME_DASHBOARD_QUESTIONS = listOf(
        "What is coming next for me?",
        "How will my career go?",
        "When will money improve?",
        "What should I focus on now?",
        "Is a big change coming?"
    )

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

    fun initialize(userProfile: UserProfile?) {
        val sign = userProfile?.zodiacSign?.name ?: "Unknown"
        val element = userProfile?.zodiacSign?.element ?: "Cosmic Energy"
        
        systemInstructionText = """
            User: ${userProfile?.name ?: "a seeker"} ($sign sign, element: $element).

            $SAFETY_INSTRUCTION
            ${AstrologerPersona.VOICE}
            ${AstrologerPersona.PLAIN_LANGUAGE}
            ${AstrologerPersona.SMART_RESPONDER}

            Rules:
            1. Match your answer length to the question weight. Greeting = 1-2 lines. Simple question = 3-5 sentences. Only a genuinely complex question earns more.
            2. Never invent or assume missing details.
            3. Do NOT use markdown formatting (no bold/headers).
            4. Use bullets ONLY when they genuinely improve readability.
            5. The no-emoji rule above applies to the follow-up questions too.

            CRITICAL: At the very end of your response, provide 4 or 5 follow-up questions as a raw JSON array on a new line. Each one 3 to 6 words, 40 characters maximum, same topic, reader's own voice:
            ["Question 1?", "Question 2?", "Question 3?", "Question 4?"]
            EXCEPTION: For greetings and casual acknowledgments (hi, hello, thanks, ok), do NOT include follow-up questions. Just respond naturally.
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
        requestId: String = java.util.UUID.randomUUID().toString()
    ): String {
        val fullSystemPrompt = buildDeepProfileContext(userProfile, context, category, shape = shape)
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
            throwExceptions = true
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
    )

    suspend fun generateCosmicWhisper(userProfile: UserProfile, transitsContext: String, context: android.content.Context? = null): String {
        if (transitsContext.isBlank()) {
            return ""
        }

        val sign = userProfile.zodiacSign?.name ?: "Unknown"
        val deepProfile = buildDeepProfileContext(userProfile, context, includeFollowUps = false)
        
        val prompt = "Give me my daily cosmic reading. Here are my current transits: $transitsContext. Write it exactly like this example: 'Today, your Moon is in Kumbha, and you should take 10 minutes to meditate.'"
        val systemOverride = """
            $SAFETY_INSTRUCTION
            $deepProfile 
            Write a deeply personalized, highly specific daily reading.
            ONLY discuss the planetary transits provided and how they practically affect the user's emotions or actions today.
            DO NOT mention startups, business ideas, or technology unless the user's profile specifically says they are a tech founder.
            Be encouraging, specific, and grounded in real planetary positions.
            Make it exactly 1 or 2 sentences.
        """.trimIndent()
        
        return generateResponseRaw(
            prompt,
            "",
            systemOverride = systemOverride
        )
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
        val deepProfile = buildDeepProfileContext(userProfile, context, includeFollowUps = false)
        val isDaily = spreadType == "daily" || drawnCards.size < 3

        val promptContext = if (isDaily) {
            "I drew one card for today: ${drawnCards[0].name}. " +
                "Its traditional meaning: ${drawnCards[0].detailedMeaning}"
        } else {
            // Every position carries its documented meaning now, not just the name.
            buildString {
                append("I drew a three-card spread.\n")
                append("Past - ${drawnCards[0].name}: ${drawnCards[0].detailedMeaning}\n")
                append("Present - ${drawnCards[1].name}: ${drawnCards[1].detailedMeaning}\n")
                append("Future - ${drawnCards[2].name}: ${drawnCards[2].detailedMeaning}")
            }
        }

        val prompt = "Read this tarot pull for me.\n\n$promptContext"

        val systemOverride = """
            $SAFETY_INSTRUCTION
            $deepProfile

            The reader has drawn tarot cards. Read them against the chart data above.

            WHAT A GOOD READING DOES HERE
            - Names what the card traditionally carries, then says what it points at for THIS
              reader, using their actual placements. The connection between the two is the whole
              value; a reading that could be sent to anyone has failed.
            - Stays concrete. Prefer "this is a week to finish something you started in spring"
              over "a powerful energy stirs within you".
            - Treats a difficult card honestly. Name the difficulty and what it asks for. Do not
              reframe every hard card as a hidden blessing; that habit is why readings stop
              carrying information.

            VOICE
            - Calm, precise, warm. A skilled reader talking to one person, not a performance.
            - Second person. Plain sentences.
            - Do NOT manufacture suspense, and do NOT use stock mystical phrasing. Specifically
              avoid: "the cards whisper", "the cosmos reveals", "the universe wants", "a powerful
              energy stirs", "sacred truths", "divine timing", "trust the process".
            - Never claim prophecy, certainty about events, or knowledge of the future. The cards
              describe a pattern to consider, not a fact about what will happen.

            LENGTH AND STRUCTURE
            - One card: two short paragraphs. First, what the card carries and how it meets the
              reader's chart. Second, one thing to actually do or watch for today.
            - Three cards: exactly three sections labelled "Past:", "Present:" and "Future:",
              two to three sentences each, then a final short paragraph labelled "Together:"
              that says what the three make as a sequence. The synthesis is the point of a
              spread — three unrelated card meanings is not a reading.
            - Write "Future:" as a direction the present is pointing, not as a prediction.

            LANGUAGE
            - No markdown, no bullet points, no emojis, no headings other than the labels above.
            - No filler sentences. If a sentence could be deleted without loss, delete it.
        """.trimIndent()

        // Labelled, so a book definition can never be mistaken for a reading of this reader.
        val fallback = if (isDaily) {
            "Traditional meaning of ${drawnCards[0].name}\n\n${drawnCards[0].detailedMeaning}\n\n" +
                "This is the card's established meaning. Your personal reading needs a " +
                "connection - it will be generated when Orbitara can reach the network."
        } else {
            buildString {
                append("Traditional meanings for your spread\n\n")
                append("Past - ${drawnCards[0].name}: ${drawnCards[0].detailedMeaning}\n\n")
                append("Present - ${drawnCards[1].name}: ${drawnCards[1].detailedMeaning}\n\n")
                append("Future - ${drawnCards[2].name}: ${drawnCards[2].detailedMeaning}\n\n")
                append(
                    "These are the cards' established meanings, not yet read against your " +
                        "chart. Your personal reading will be generated when Orbitara can " +
                        "reach the network."
                )
            }
        }

        return generateResponseRaw(prompt, fallback, systemOverride = systemOverride)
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
            "Write two concise paragraphs about our sign-level connection, one likely strength, " +
            "and one growth area. Do not invent a percentage or include follow-up questions."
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

    /**
     * One observation about the reader, shown at the end of onboarding.
     *
     * ## What this replaces
     *
     * The screen before the paywall was `TeaserReadingScreen`: three "INCLUDED" rows restating
     * the user's sun sign, above six "PREMIUM" rows with padlocks — "Career Destiny Path",
     * "Past Life Connections", "Hidden Talents & Strengths" — each with a one-line tagline
     * ("Powers you haven't unlocked", "Soul connections decoded"). It was a locked-feature
     * list immediately before the actual paywall, so the funnel asked for money twice and the
     * first ask had nothing behind it. Nothing on that screen was derived from the chart the
     * previous screen had just cast.
     *
     * This is the opposite trade: one sentence, genuinely about them, given away free. The
     * argument for paying is then "there is more of this", which is a claim the product can
     * actually keep, rather than six padlocks.
     *
     * ## Why the constraints are this tight
     *
     * The prompt asks for a *recognition*, not a prediction or a compliment. Those three fail
     * differently and all three fail the same way commercially:
     *
     * - A prediction ("a major change is coming in June") is unverifiable and, at this point in
     *   the funnel, indistinguishable from a fortune cookie.
     * - A compliment ("you are a natural leader") is a horoscope-column platitude. The reader
     *   has read a thousand of them and discounts it instantly.
     * - A recognition ("you decide fast and then spend weeks defending the decision to
     *   yourself") lands because it is specific enough to be wrong — and when it is right the
     *   reader concludes the app knows something.
     *
     * The two-sentence ceiling is doing the same work as the length caps in [AnswerShape]: a
     * paragraph invites skimming, and a single observation that has to survive on its own gets
     * written more carefully.
     *
     * ## Safety
     *
     * Runs through the same [AstrologerPersona] identity and safety block as every other path,
     * so the no-fabricated-credentials, no-medical, no-emoji and no-guaranteed-future rules all
     * apply. The extra rule here is about *tone*: an observation about someone's private
     * difficulty is the one place this product could be cruel, and the prompt forbids it
     * explicitly rather than trusting the model's defaults. See
     * [AstrologerPersona.EMOTIONAL_STRATEGY].
     *
     * @return the observation, or null when it could not be generated. Null is a real outcome
     *   the caller must handle — see `ChartRevealScreen`, which falls back to the reader's
     *   actual placements rather than to a generic sentence. A canned "you are a deep thinker"
     *   presented in this position would be the exact fabrication this function exists to
     *   remove.
     */
    suspend fun generateOnboardingHook(
        userProfile: UserProfile,
        context: android.content.Context? = null,
    ): String? {
        val deepProfile = buildDeepProfileContext(
            userProfile,
            context,
            includeFollowUps = false,
            shape = AnswerShape.PROSE,
        )

        val focus = userProfile.coreFocus.ifBlank { "self-understanding" }

        val prompt = "Write ONE observation about me that would make me feel recognised. " +
            "Not a prediction, not a compliment, not advice. Something about how I actually " +
            "operate that most people miss, drawn from my placements. My current focus is " +
            "$focus, so lean that way if the chart supports it."

        val systemOverride = buildString {
            append(deepProfile)
            append(
                """

                YOU ARE WRITING ONE SENTENCE. Possibly two. Nothing else — no greeting, no
                sign-off, no follow-up questions, no JSON, no quotation marks around it.

                It must be a RECOGNITION: name a pattern in how this person operates that they
                would recognise immediately and have rarely heard said out loud. The test is
                that it could be wrong. "You are intuitive and creative" could not be wrong
                about anybody, which is why it is worthless here.

                Ground it in a real placement from the chart above. Do NOT name the placement in
                the sentence — the reader does not want a lesson, they want to be seen. If no
                chart block is present above, work from the sun sign and say nothing that
                implies you have more than that.

                Write it in second person, plain words, present tense. Under 30 words.

                TONE, and this one is not negotiable: warm and level. You may name something
                difficult, because being seen accurately is the point, but never something
                shaming, never a diagnosis, never a fear. The reader must finish the sentence
                feeling *known*, not exposed. If the honest observation cannot be written
                warmly, write a different one.
                """.trimIndent()
            )
        }

        val response = generateGeminiResponseRaw(prompt, "", systemOverride)
        return sanitizeHook(response)
    }

    /**
     * Reduce a hook response to one clean sentence, or nothing.
     *
     * Every rule here corresponds to a way a model ignores a prompt: it wraps the line in
     * quotes, prefixes it with "Here is your observation:", appends the follow-up JSON array it
     * was told to omit, or returns a whole paragraph. A prompt rule is a request, and this
     * screen has no room to render a mistake — the text is set at 30sp in the middle of an
     * otherwise empty screen.
     *
     * Returns null rather than a truncated fragment when the result is unusable. A sentence cut
     * mid-clause looks like a bug, and the caller has an honest fallback.
     */
    internal fun sanitizeHook(raw: String): String? {
        if (raw.isBlank()) return null

        var text = raw.trim()

        // The follow-up array, if the model appended one despite being told not to.
        val bracket = text.indexOf('[')
        if (bracket > 0) text = text.substring(0, bracket).trim()

        // A lead-in before a colon, but only a short one — "Here is what I see:" goes, while a
        // sentence that legitimately contains a colon keeps it.
        val colon = text.indexOf(':')
        if (colon in 1..28) text = text.substring(colon + 1).trim()

        // Symmetric wrapping quotes, straight or curly.
        text = text.removeSurrounding("\"").removeSurrounding("\u201C", "\u201D").trim()

        // Markdown emphasis, which the prompts forbid and models still emit.
        text = text.replace("**", "").replace("__", "").trim()

        // Collapse any internal newlines: this renders as one block and a hard break in the
        // middle of it reads as a layout fault.
        text = text.replace(Regex("\\s*\\n+\\s*"), " ").trim()

        if (text.length < MIN_HOOK_CHARS || text.length > MAX_HOOK_CHARS) return null
        return text
    }

    /** Below this, the model returned a fragment rather than an observation. */
    private const val MIN_HOOK_CHARS = 24

    /**
     * Above this it ignored the word limit and wrote a paragraph.
     *
     * 30 words is roughly 180 characters; the ceiling is generous so a slightly long but
     * otherwise good sentence survives, and only a genuine paragraph is rejected.
     */
    private const val MAX_HOOK_CHARS = 260

    suspend fun generateDashboardQuestions(userProfile: UserProfile, chatContext: String, context: android.content.Context? = null): List<String>? {
        val sign = userProfile.zodiacSign?.name ?: "Unknown"
        val deepProfile = buildDeepProfileContext(userProfile, context, includeFollowUps = false)
        if (chatContext.isBlank()) {
            return FIRST_TIME_DASHBOARD_QUESTIONS
        }
        val prompt = "Based on this user's profile and chat history: '$chatContext', generate exactly 4 highly personalized short questions they would want to ask right now. " +
                     "Each question must be 3 to 6 words and 40 characters maximum — they are displayed as small tappable chips, so anything longer wraps and breaks the layout. " +
                     "Rule 1: The 1st question MUST be exactly or very similar to '${FIRST_TIME_DASHBOARD_QUESTIONS[0]}'. " +
                     "Rule 2: The 2nd question MUST be exactly or very similar to '${FIRST_TIME_DASHBOARD_QUESTIONS[1]}'. " +
                     "Rule 3: The 3rd and 4th questions MUST be career related unless the chat clearly shows a stronger user priority. Core Focus: ${userProfile.coreFocus}. " +
                     "Make all questions sound extremely simple, conversational, and human-like, as if written by a caring astrologer. " +
                     "Reply strictly with a JSON array of 4 strings."
        
        val systemOverride = "$SAFETY_INSTRUCTION ${AstrologerPersona.PLAIN_LANGUAGE} $deepProfile " +
            "Reply ONLY with a valid JSON array of 4 string questions. Write them the way the " +
            "reader would type them: first person, 4 to 9 words, everyday words, no chart jargon."
        
        val response = generateGeminiResponseRaw(prompt, "", systemOverride)
        if (response.isEmpty()) return null
        
        return try {
            val jsonMatch = Regex("\\[.*?\\]", RegexOption.DOT_MATCHES_ALL).find(response)
            val jsonString = jsonMatch?.value ?: throw Exception("No JSON array found")
            val jsonArray = org.json.JSONArray(jsonString)
            val list = mutableListOf<String>()
            for (i in 0 until jsonArray.length()) {
                list.add(jsonArray.getString(i))
            }
            if (list.size >= 4) list.take(4) else null
        } catch (e: Exception) {
            null
        }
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
        throwExceptions: Boolean = false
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
                BackendApiClient.askCosmos(
                    prompt = prompt,
                    systemOverride = systemOverride,
                    category = category,
                    deepAnalysis = deepAnalysis,
                    metered = metered,
                    requestId = requestId,
                    surfaceErrors = throwExceptions,
                )?.takeIf { it.isNotBlank() } ?: fallbackResponse
            } catch (e: PremiumRequiredException) {
                AnalyticsManager.logBreadcrumb("askCosmos 403: premium required for '$category'")
                if (throwExceptions) throw e
                SubscriptionManager.showPaywall(PaywallContext.FeatureGate("Unlimited Ask"))
                fallbackResponse
            } catch (e: InsufficientCreditsException) {
                AnalyticsManager.logBreadcrumb("askCosmos 402: out of credits for '$category'")
                if (throwExceptions) throw e
                SubscriptionManager.showWalletDialog.value = true
                fallbackResponse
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
        throwExceptions: Boolean = false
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
            throwExceptions
        )
    }

    private suspend fun buildDeepProfileContext(userProfile: UserProfile, context: android.content.Context? = null, category: String = "Astrology", includeFollowUps: Boolean = true, shape: AnswerShape = AnswerShape.PROSE): String {
        val selectedLang = if (context != null) UserManager.getSelectedLanguage(context) else "English"
        val langInstruction = if (selectedLang.equals("English", ignoreCase = true)) "" else 
            "CRITICAL LANGUAGE RULE: The user selected $selectedLang as their app language. You MUST generate your entire response and follow-up questions strictly in authentic $selectedLang."

        val ageStr = try {
            val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
            val by = userProfile.birthYear.toIntOrNull() ?: currentYear
            val a = currentYear - by
            if (a in 1..120) "($a years old)" else ""
        } catch (e: Exception) { "" }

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
        val placeStr = if (userProfile.birthPlace.isNotBlank()) userProfile.birthPlace else "Not specified"
        val signStr = if (userProfile.zodiacSign != null) userProfile.zodiacSign.name else "Unknown"
        val elementStr = if (userProfile.zodiacSign != null) userProfile.zodiacSign.element else "Cosmic Energy"

        val todayDate = java.time.LocalDate.now().toString()

        val focus = if (userProfile.coreFocus.isNotEmpty()) userProfile.coreFocus else "Self-Discovery"
        val profession = if (userProfile.professionalStatus.isNotEmpty()) userProfile.professionalStatus else "Not specified"
        val liveTransits = AstrologyApiClient.getLiveTransitsSummary(userProfile)
        val currentSkyBlock = if (liveTransits != null) {
            "Verified Current Sky (live astronomical positions): $liveTransits"
        } else {
            "Verified Current Sky: UNAVAILABLE. Do not name or infer current planetary " +
                "positions, degrees, aspects, houses, transits, or astronomical events. " +
                "If the answer needs current-sky data, say that live sky data is unavailable."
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
        
        // Follow-ups are the retention mechanism, not a formality.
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
        val followUpBlock = if (includeFollowUps) {
            """


            FOLLOW-UP QUESTIONS (required). End your reply with 4 or 5, as a raw JSON array alone
            on the last line. Format: ["Question 1?", "Question 2?", "Question 3?", "Question 4?"]
            Rules for them:
            - VERY SHORT. 3 to 6 words each, 40 characters maximum. They are buttons, not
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
            Write exactly 2 short messages. Put $MESSAGE_BREAK alone on its own line between them.

            Message 1 — THE ANSWER. 2 or 3 short lines. Answer the exact question in the very
            first line. If they asked "when", the first line names months or a season. If they
            asked "will I", lean one way. If they asked "what is X like", describe X. No
            greeting, no restating the question, no build-up.

            Message 2 — WHY, IN ONE BREATH. Name the one planet, house or period behind it and
            say what it means for them, in everyday words. 2 or 3 short lines. Then stop.

            Hard ceiling: 55 words across both messages. Cut adjectives before meaning.
            Never number the messages or write the words "Message 1". Never write $MESSAGE_BREAK
            anywhere except alone on its own line.
            """.trimIndent()

            AnswerShape.DEEP_CHAT -> """

            Response Shape (MANDATORY — this is how the answer is displayed, not a style note):
            Write exactly 3 short messages. Put $MESSAGE_BREAK alone on its own line between
            them. Each message is one idea and must make sense on its own.

            Message 1 — THE ANSWER. 2 or 3 short lines. Name months or a season if they asked
            when. Take a side if they asked whether. Nothing before it.

            Message 2 — THE CHART WORK. Name the actual planet, house, transit window or dasha
            period you are reading, and say what it means for this person in plain words. It
            must be specific enough that it could not have been written for anyone else.

            Message 3 — WHAT TO DO. One or two lines of plain, practical advice. Then stop.

            Hard ceiling: 100 words across all three messages. Depth, not padding — never
            repeat yourself. Never number the messages or write the words "Message 1". Never
            write $MESSAGE_BREAK anywhere except alone on its own line.
            """.trimIndent()

            AnswerShape.PROSE -> ""
        }

        // The connection rules go only on the chat shapes, and that restriction is the point.
        //
        // EMOTIONAL_STRATEGY tells the model to open by naming what the reader is feeling
        // "right now". That is only meaningful when there is one reader who has just typed one
        // thing. On AnswerShape.PROSE — which is what the streak dialog, the compatibility
        // report and the transit copy use — the same instruction produces a reading that
        // addresses an imagined emotional state nobody expressed, which is how a horoscope
        // column comes to sound like it is about nobody.
        val connectionBlock = when (shape) {
            AnswerShape.BRIEF_CHAT, AnswerShape.DEEP_CHAT -> AstrologerPersona.EMOTIONAL_STRATEGY
            AnswerShape.PROSE -> ""
        }

        return """
            ${AstrologerPersona.IDENTITY_AND_SAFETY}
            ${AstrologerPersona.VOICE}
            ${AstrologerPersona.PLAIN_LANGUAGE}
            ${AstrologerPersona.SMART_RESPONDER}
            $connectionBlock

            Be flexible — respond naturally to any topic, even a non-astrological one, gently
            weaving in grounded guidance. Never use fear-based language and never guarantee a future.

            Verified User Profile:
            Name: $userName $ageStr
            DOB: $dobFormatted | Time: $timeStr | Place: $placeStr
            Sign: $signStr ($elementStr)
            Category: $category | Focus: $focus | Job: $profession
            Today: $todayDate
            $currentSkyBlock
            $chartBlock

            Core Rules:
            1. Rely ONLY on the verified profile above. Never invent or assume missing birth details. If a field is missing, gracefully explain what additional information would improve accuracy if asked.
            1b. Placements, nakshatras and dasha periods may ONLY be named if they appear verbatim above. If no natal chart or dasha block is present, you do not have that data: say what is missing rather than naming a sign, house, nakshatra or mahadasha. Never infer a dasha from the date of birth.
            1c. Current-sky claims may ONLY be made from the Verified Current Sky block. General guidance and the user's sun sign are never evidence of a current transit.
            2. Be direct and conversational. No filler ("As an astrologer..."), clichés, or markdown formatting (no bold/headers).
            3. Build naturally on the conversation.
            4. The PLAIN LANGUAGE rules above outrank everything else here. If being specific and being simple ever pull against each other, stay specific and find the simpler word — never drop the specifics to sound smooth.
            $langInstruction
            $shapeBlock

            Response Flow: Direct insight -> Astrological context (if relevant) -> Practical advice.$followUpBlock
        """.trimIndent()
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

        val hasExactBirthTime = !userProfile.hasUnknownBirthTime()
        val chartSummary = if (hasExactBirthTime) {
            chart.getSummary()
        } else {
            buildString {
                appendLine("Birth time unknown: chart cast at noon by convention.")
                appendLine("Do not interpret an ascendant, houses, angles, or house overlays.")
                appendLine("Treat the Moon sign as date-sensitive and potentially different that day.")
                chart.plottableBodies().forEach { planet ->
                    val retrograde = if (planet.isRetrograde) " retrograde" else ""
                    appendLine("${planet.name} in ${planet.rasiName}$retrograde")
                }
            }.trimEnd()
        }

        val dashaLines = VimshottariDasha.promptLines(
            VimshottariDasha.fromChart(chart, userProfile)
        )

        return buildString {
            appendLine()
            appendLine("Verified Natal Chart (computed, sidereal Lahiri):")
            append(chartSummary)
            if (dashaLines.isNotBlank()) {
                appendLine()
                append(dashaLines)
            }
            val windows = if (hasExactBirthTime) transitWindowLines(chart) else ""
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
        return BackendApiClient.analyzePalm(bitmap, userProfile.name)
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
