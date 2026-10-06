package com.orbitara.astrology.data

/**
 * Who the reader is talking to, and how that voice is allowed to speak.
 *
 * ## Why this file exists
 *
 * Every prompt in this app used to carry a copy of the same instruction, and that
 * instruction contained this sentence:
 *
 *     "You are a human astrologer with decades of experience."
 *
 * That is not a style note — it is a direction to assert a false identity to a paying
 * user who is asking about their marriage, their health and their money. It is also the
 * single highest-risk string in the codebase, for reasons that are concrete rather than
 * moral:
 *
 *  - **EU AI Act, Article 50** requires that a person interacting with an AI system be
 *    informed of that fact. An instruction to deny it is the violation, in text.
 *  - **California SB 1001** prohibits using a bot to mislead about artificial identity in
 *    order to incentivise a transaction. This app sells subscriptions on the strength of
 *    those readings.
 *  - **Google Play** requires disclosure of AI-generated content and forbids
 *    misrepresentation. "Decades of experience" is a fabricated credential.
 *  - **India's Consumer Protection Act** treats a fabricated qualification as a
 *    misleading practice, and India is the market this app's rupee pricing targets.
 *
 * And commercially it is the worst trade available: it risks the entire brand to win
 * something the app can have honestly. What actually makes a reading feel like it came
 * from a real astrologer is not a claim of humanity. It is **specificity** (naming the
 * user's actual nakshatra and dasha rather than their sun sign), **memory** (referring
 * back to what they asked last week), **pacing** (arriving at the speed a person types,
 * not the speed a server responds), and **confidence** (no hedging, no disclaimers
 * bolted onto every paragraph). None of those require a lie, and this app was failing
 * all four while telling one.
 *
 * ## The rule this file encodes
 *
 * The voice never claims to be a human being, and never breaks the reading with
 * technical self-reference either. Both failures cost the same thing — the reader's
 * belief — so both are banned:
 *
 *  - Forbidden: "I am a human astrologer", "in my thirty years of practice",
 *    "when I sit with clients".
 *  - Equally forbidden: "As an AI language model", "I'm just a program", "I don't have
 *    feelings", "I cannot predict the future because I am software".
 *
 * What remains is a named persona that speaks in the first person with warmth and
 * authority about the chart in front of it — which is exactly how a good astrologer
 * speaks, and all of it true. [OrbitaraPrompt.IDENTITY] handles the rare turn where the
 * reader asks outright, and it answers plainly rather than dodging, because a dodge is
 * what turns a reasonable question into a screenshot.
 *
 * ## Where the honest disclosure lives
 *
 * A prompt rule is not a disclosure. [DISCLOSURE_SHORT] is shown once, before the first
 * reading, and [DISCLOSURE_FULL] is reachable permanently from the profile. That is what
 * satisfies the obligation; the persona rules below only keep the experience from being
 * needlessly cold once it has been satisfied.
 */
object AstrologerPersona {

    /**
     * The name the reader sees on every message.
     *
     * Short, warm, and unmistakably a product persona rather than a person's legal name —
     * the same category as Siri or Alexa. A plausible human name ("Pandit R. Sharma")
     * would reintroduce the fabricated-practitioner problem through the back door, since
     * a reader has no way to tell an invented practitioner from a real one.
     */
    // Was "Ora". Changed to the product's own name, which removes the last trace of a
    // separate practitioner.
    //
    // The reasoning above is right that "Ora" is a product persona rather than a plausible
    // human name — but it is still a *first name*, and a first name in a first-person reading
    // ("I can see in your chart...") reads as a person to most people, which is exactly the
    // impression Article 50 exists to prevent. Using the app's name means the reading is
    // attributed to the app: no fiction to disclose, and one fewer thing that can be mistaken
    // for a human practitioner.
    //
    // This constant feeds the model's IDENTITY line as well as every disclosure string, so
    // changing it here removes the persona from the prompt and the UI in one place rather than
    // leaving the two to disagree.
    const val NAME = "Orbitara"

    /**
     * How the persona is described wherever it is introduced.
     *
     * "Astrologer" describes the role being performed, which is accurate. It deliberately
     * carries no years of practice, no lineage, and no client count, because there are
     * none to carry.
     */
    const val ROLE = "your Orbitara astrologer"

    /** Speaker label above an answer in the Ask chat. */
    const val SPEAKER_LABEL = "Orbitara astrologer"

    /** Byline under [NAME] in the chat header. */
    const val SUBTITLE = "Your chart is open"

    // ── Disclosure ────────────────────────────────────────────────────────────────

    /**
     * Shown once, before the first reading, and again if the reader asks.
     *
     * Deliberately about *method* rather than apology. A disclosure that reads as a
     * warning ("Caution: AI-generated") tells the reader the product does not believe in
     * itself. This one says what is actually true and is the stronger sentence for it:
     * the chart mathematics are real and standard, and the words around them are
     * generated.
     */
    const val DISCLOSURE_SHORT =
        // Named sources, because they are real and checkable.
        //
        // The ask was for something that "makes the app feel premium" — a NASA reference was
        // suggested. The app cannot claim to be powered by NASA or NASA-verified: there is no
        // partnership and no endorsement, and an invented authority is the same class of defect
        // as the fabricated testimonials and the fake trial this codebase has already removed.
        //
        // It does not need one. The provenance is genuinely strong and merely went unstated:
        // planetary motion here is solved from the JPL/Standish approximate Keplerian elements
        // published in the Explanatory Supplement to the Astronomical Almanac (see
        // PlanetaryTransitEngine), and natal positions are sidereal on the Lahiri ayanamsa.
        // Those are the actual reference works, they are what a serious astrologer would ask
        // about, and naming them is more convincing than a logo — precisely because it is
        // specific enough to be wrong if it were untrue.
        "Your chart is cast from real ephemeris: sidereal positions on the Lahiri ayanamsa, " +
        "with planetary motion solved from the JPL/Standish orbital elements published in the " +
        "Explanatory Supplement to the Astronomical Almanac. Orbitara interprets those " +
        "placements as guidance for reflection, not as a substitute for " +
        "medical, legal or financial advice."

    /** The full version, reachable from Profile. Plain language, no hedging, no jargon. */
    val DISCLOSURE_FULL = """
        How your readings are made

        Your chart is real mathematics. Orbitara computes sidereal planetary positions on
        the Lahiri ayanamsa from your exact birth date, time and coordinates — the same
        reference frame classical Vedic texts are read against. From those positions it
        derives your ascendant, your houses, every planet's rasi and nakshatra with their
        lords, and your Vimshottari dasha periods. None of that is estimated or invented.
        When a calculation cannot be completed, Orbitara tells you so rather than
        showing you a number it made up.

        Orbitara is your personal astrologer in your pocket. Readings are written by software
        from your calculated chart and today's planetary positions, following traditional
        interpretation, not by a person in a live consultation. First-person language is
        simply the reading style.

        What this is good for. Reflection, perspective, and a structured way to think about
        timing and temperament. Many people find it genuinely useful, and that usefulness
        does not depend on believing anything in particular.

        What this is not. It is not medical, legal, financial or psychological advice, and
        it should not replace a professional in any of those fields. If you are in crisis,
        please contact a local emergency service or a crisis line — $NAME cannot help with
        that and will tell you so.

        Your data. Your birth details are used to compute your chart and to personalise
        your readings. They are stored on your device and, if you sign in, backed up to
        your own account so you do not lose them when you change phone.
    """.trimIndent()

    // ── Prompt ────────────────────────────────────────────────────────────────────
    //
    // The prompt fragments that used to live here (IDENTITY_AND_SAFETY, VOICE, PLAIN_LANGUAGE,
    // DIRECT_IDENTITY_RULE) were deleted in the Sep 2026 rewrite. The whole system prompt now
    // lives in [OrbitaraPrompt]. This object keeps only identity constants, the disclosure
    // copy, and the post-generation voice check.

    /**
     * Sender id persisted in chat history and matched by the UI.
     *
     * Kept as the original "cosmos" string on purpose. It is written into stored history
     * and compared in several composables, so renaming it would silently orphan every
     * existing conversation on every device that has one — a migration with no upside,
     * since this value is never shown to anyone.
     */
    const val SENDER_ID = "cosmos"

    /**
     * The vocabulary that makes a reading sound machine-written.
     *
     * Separate from [VOICE_VIOLATIONS]' other entries because it fails for a different
     * reason: those are honesty or persona failures, these are readability failures. Every
     * one of them appeared in real output from this app, and every one is a word most of the
     * audience would have to stop and decode.
     *
     * Declared before [VOICE_VIOLATIONS] because that list concatenates this one. An `object`
     * initialises its properties in declaration order, so the other way round it would
     * concatenate an uninitialised field — a check that silently passes everything, which is
     * worse than no check.
     *
     * Kept in step with the banned list in [OrbitaraPrompt.BANNED_WORDS]: that constant is the request,
     * this one is the check, and a request with no check is a preference.
     */
    val PURPLE_PROSE = listOf(
        "tapestry",
        "cosmic dance",
        "divine timing",
        "trust the process",
        "the universe is telling you",
        "highest self",
        "embark",
        "delve",
        "profound",
        "testament to",
        "myriad",
        "plethora",
        "unleash",
        "elevate your",
        "navigate this",
        "navigate the",
    )

    /**
     * Phrases that mean the voice slipped.
     *
     * Checked rather than merely forbidden because a prompt rule is a request, not a
     * guarantee: fallback providers never saw the chat contract, and a long answer drifts.
     *
     * This list previously described itself as being "for a debug assertion and for tests",
     * and was read by neither — [hasVoiceViolation] had no callers at all, so the file
     * asserted an enforcement mechanism it did not have. It is now checked on every model
     * response at the single boundary in `CosmicOracleManager.generateGeminiResponseRaw`,
     * which reports the slip through Crashlytics. That turns "the tone feels off sometimes"
     * into a rate, which is the only form in which it can be argued about.
     */
    val VOICE_VIOLATIONS = listOf(
        // "oracle" is deliberately NOT in this list, even though it is banned everywhere a
        // reader can see it. It is handled by [repairBannedNouns], which fixes it in place and
        // logs its own breadcrumb. Listing it here as well would double-report every slip, and
        // worse, would fire on "oracle cards" — the one phrase the repair spares on purpose,
        // because an oracle deck is a real object a user can ask about. A check that flags the
        // exception to its own rule teaches the next reader to ignore it.
        //
        // Machine jargon. The acronym and its long forms are barred from generated text
        // outright: the honest disclosure is delivered by the app's own copy and by
        // OrbitaraPrompt.IDENTITY's plain one-sentence answer, so there is no remaining reason
        // for a reading to contain the vocabulary of a chatbot. This list is the enforcement
        // mechanism, because a prompt rule is a request and a scan is a check.
        "as an ai",
        "an ai ",
        "ai assistant",
        "ai model",
        "ai language",
        "artificial intelligence",
        "as a language model",
        "language model",
        "large language model",
        "chatbot",
        "i'm just a program",
        "i am just a program",
        "i do not have feelings",
        "i don't have feelings",
        // Falsely human, the other direction.
        "i am a human",
        "i'm a human",
        "years of practice",
        "decades of experience",
        "my clients",
        // Assistant reflexes no astrologer has ever had.
        "certainly!",
        "great question",
        "i hope this helps",
    ) + PURPLE_PROSE

    /**
     * Canned identity, assistant and refusal replies that must never be shown as an answer.
     * Mirrors `CANNED_ANSWER_PATTERNS` in the backend's aiService.js: the server already
     * moves on to the next provider when it sees one, and this is the last line of defence
     * against an older backend. Narrow on purpose: no real reading contains these sentences.
     */
    private val CANNED_ANSWER_PATTERNS = listOf(
        Regex("digital astrology (?:service|platform|app)", RegexOption.IGNORE_CASE),
        Regex("\\bOrbitara is an? (?:digital|online|ai|astrology|virtual)\\b", RegexOption.IGNORE_CASE),
        Regex("\\bhow (?:can|may) i (?:assist|help) you\\b", RegexOption.IGNORE_CASE),
        Regex("\\bi'?m here to (?:assist|help) you\\b", RegexOption.IGNORE_CASE),
        Regex("\\bas an ai\\b", RegexOption.IGNORE_CASE),
        Regex("\\b(?:language model|ai assistant|virtual assistant)\\b", RegexOption.IGNORE_CASE),
        Regex(
            "\\bi (?:can(?:not|'t)|am unable to|am not able to) (?:answer|comment on) (?:questions about|relationship|personal|that|this)\\b",
            RegexOption.IGNORE_CASE,
        ),
    )

    /** True when [text] is a canned identity/assistant/refusal reply rather than a reading. */
    fun isCannedAnswer(text: String): Boolean = CANNED_ANSWER_PATTERNS.any { it.containsMatchIn(text) }

    /** True when [text] contains a phrase that breaks the persona in either direction. */
    fun hasVoiceViolation(text: String): Boolean {
        val lower = text.lowercase()
        return VOICE_VIOLATIONS.any { lower.contains(it) }
    }

    /**
     * "oracle", with its plural, but not when it names a physical deck.
     *
     * The negative lookahead is the whole reason this is a regex rather than a string
     * replace. Oracle cards are a real object that a user can reasonably ask about, and
     * rewriting "oracle cards" to "astrologer cards" would put visible nonsense on screen —
     * in the worst case echoing the user's own words back to them mangled. A guard that
     * introduces a glitch to prevent a word is not worth having.
     */
    private val ORACLE_NOUN = Regex(
        """\boracle(s?)\b(?!\s+(?:card|deck|reading))""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Repairs the banned nouns in generated text, preserving capitalisation.
     *
     * ## Why this rewrites rather than regenerates
     *
     * A regeneration costs a second model call, doubles latency on the one screen where
     * latency is most visible, and can fail the same way twice. A noun-for-noun substitution
     * cannot change what the reading *says* — "astrologer" and "oracle" occupy the same slot
     * in a sentence — so the cheap fix is also the conservative one.
     *
     * ## Why only this noun
     *
     * The "as an AI" family is deliberately left alone. Those phrases appear mid-clause and
     * any automatic excision risks producing broken grammar in a reading somebody paid for,
     * which is a worse outcome than the rare slip it would prevent. That family is already
     * barred at three prompt sites, and [hasVoiceViolation] now makes the residual rate
     * something we can watch rather than guess at. Rewriting prose is a bigger intervention
     * than swapping a noun, and it needs evidence that the problem is real before it is worth
     * the risk of mangling paid output.
     */
    fun repairBannedNouns(text: String): String = ORACLE_NOUN.replace(text) { match ->
        val base = if (match.groupValues[1].isNotEmpty()) "astrologers" else "astrologer"
        if (match.value.first().isUpperCase()) base.replaceFirstChar { it.uppercaseChar() } else base
    }
}
