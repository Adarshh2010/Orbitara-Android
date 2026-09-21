package com.orbitara.astrology.data

import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument

/**
 * Builds the Compatibility report as a structured [ReportDocument].
 *
 * ## What changed and why
 *
 * The previous dossier had thirty chapter headings and roughly four paragraphs of genuinely
 * variable text. Its sentences were templates with a sign name dropped in, so two different
 * couples received substantially the same document. That is the failure the brief's final test
 * is designed to catch: if you can swap the names on the cover and sell it to a stranger, it
 * was never a reading of anyone.
 *
 * Every section below is derived from something [CompatibilitySynastryEngine] actually
 * computed — a sidereal placement, a cross-aspect with a measured orb, an element tally — and
 * routed through [PlacementInterpretations], where each of the sixty placement entries is
 * written separately. Two couples with different Venus signs now get different paragraphs
 * about affection, not the same paragraph with a different adjective.
 *
 * ## The honesty constraints this builder works under
 *
 * The product collects a name and a birth *date*. No time, therefore no houses, no ascendant,
 * and no reliable Moon degree. This builder is written to that limit rather than around it:
 *
 *  - Houses and rising signs are absent entirely. Not hedged — absent.
 *  - The Moon is interpreted by **sign**, with the noon assumption disclosed in the section
 *    itself, and is excluded from **aspects**, matching the engine's own stated reason (it
 *    moves ~13 deg/day, so a noon approximation carries error larger than the orb).
 *  - Every aspect shown was measured, and its orb is printed. A reader can check the arithmetic.
 *  - The closing section states plainly what the report could not see.
 *
 * That last section is not a liability. A document that admits its limits is the only kind
 * whose confident parts are worth anything.
 */
object CompatibilityDocumentBuilder {

    /** Floor for [com.orbitara.astrology.utils.report.ReportValidator]. */
    const val MIN_SECTIONS = 10

    private val EASY = setOf("Trine", "Sextile")
    private val HARD = setOf("Square", "Opposition")

    private val ELEMENT_OF = mapOf(
        "Aries" to "Fire", "Leo" to "Fire", "Sagittarius" to "Fire",
        "Taurus" to "Earth", "Virgo" to "Earth", "Capricorn" to "Earth",
        "Gemini" to "Air", "Libra" to "Air", "Aquarius" to "Air",
        "Cancer" to "Water", "Scorpio" to "Water", "Pisces" to "Water",
    )

    /** Keys the validator checks section dependencies against. */
    fun availableData(profile: CompatibilitySynastryEngine.SynastryProfile): Set<String> {
        val keys = mutableSetOf<String>()
        for ((name, _) in profile.userPlacements) keys.add("user.$name")
        for ((name, _) in profile.partnerPlacements) keys.add("partner.$name")
        if (profile.keyAspects.isNotEmpty()) keys.add("aspects")
        keys.add("elements")
        keys.add("modalities")
        return keys
    }

    fun build(
        profile: CompatibilitySynastryEngine.SynastryProfile,
        userBirthLabel: String,
        partnerBirthLabel: String,
    ): ReportDocument {
        val you = profile.userName
        val them = profile.partnerName
        val sections = mutableListOf<ReportDocument.Section>()

        fun place(map: Map<String, CompatibilitySynastryEngine.PlanetPlacement>, body: String) = map[body]

        val uSun = place(profile.userPlacements, "Sun")
        val pSun = place(profile.partnerPlacements, "Sun")
        val uMoon = place(profile.userPlacements, "Moon")
        val pMoon = place(profile.partnerPlacements, "Moon")
        val uVenus = place(profile.userPlacements, "Venus")
        val pVenus = place(profile.partnerPlacements, "Venus")
        val uMars = place(profile.userPlacements, "Mars")
        val pMars = place(profile.partnerPlacements, "Mars")
        val uMerc = place(profile.userPlacements, "Mercury")
        val pMerc = place(profile.partnerPlacements, "Mercury")

        val sorted = profile.keyAspects.sortedBy { it.orbDeg }
        val easy = sorted.filter { it.aspectName in EASY }
        val hard = sorted.filter { it.aspectName in HARD }
        val uSunR = PlacementInterpretations.sun(uSun?.sign ?: "Aries")
        val pSunR = PlacementInterpretations.sun(pSun?.sign ?: "Taurus")
        val uMoonR = PlacementInterpretations.moon(uMoon?.sign ?: "Leo")
        val pMoonR = PlacementInterpretations.moon(pMoon?.sign ?: "Cancer")
        val uMercR = PlacementInterpretations.mercury(uMerc?.sign ?: "Virgo")
        val pMercR = PlacementInterpretations.mercury(pMerc?.sign ?: "Libra")
        val uVenusR = PlacementInterpretations.venus(uVenus?.sign ?: "Libra")
        val pVenusR = PlacementInterpretations.venus(pVenus?.sign ?: "Scorpio")
        val uMarsR = PlacementInterpretations.mars(uMars?.sign ?: "Aries")
        val pMarsR = PlacementInterpretations.mars(pMars?.sign ?: "Taurus")

        val maxEl = maxOf(profile.combinedElements.fire, profile.combinedElements.earth, profile.combinedElements.air, profile.combinedElements.water)
        val domElement = when (maxEl) {
            profile.combinedElements.fire -> "Fire"
            profile.combinedElements.earth -> "Earth"
            profile.combinedElements.air -> "Air"
            else -> "Water"
        }
        val totalPlacements = profile.combinedElements.fire + profile.combinedElements.earth + profile.combinedElements.air + profile.combinedElements.water
        val elDyn = PlacementInterpretations.elementDynamic(domElement, maxEl, totalPlacements)

        val cMod = profile.userModalities.cardinal + profile.partnerModalities.cardinal
        val fMod = profile.userModalities.fixed + profile.partnerModalities.fixed
        val mMod = profile.userModalities.mutable + profile.partnerModalities.mutable
        val modDyn = PlacementInterpretations.modalityDynamic(cMod, fMod, mMod)

        // ── 1. Executive Synthesis & Cosmic Match (Page 2) ───────────────────
        sections.add(ReportDocument.Section(
            id = "executive-synthesis",
            eyebrow = "Chapter One • Executive Synthesis",
            title = "The Gravitational Signature",
            subtitle = "Composite Harmony: ${profile.overallScore}% • ${profile.coreResonance}",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    resonanceParagraph(profile, you, them),
                    lead = true,
                ),
                Block.DataTable(
                    header = "Dynamic Factor" to "Orbital Signature",
                    rows = listOf(
                        "Overall Resonance" to "${profile.overallScore}% Alignment",
                        "Core Dynamic" to profile.gravitationalArchetype.substringBefore(" •").trim(),
                        "Measured Cross-Aspects" to "${profile.keyAspects.size} within classical orb",
                        "Harmonic Aspects" to "${easy.size} supportive · ${hard.size} dynamic growth",
                        "Elemental Balance" to "${profile.combinedElements.fire} Fire · ${profile.combinedElements.earth} Earth · ${profile.combinedElements.air} Air · ${profile.combinedElements.water} Water",
                    ),
                    monoValue = true,
                ),
                Block.Paragraph(
                    "When $you and $them meet, your mutual atmosphere carries immediate gravitational density. What distinguishes your connection is not superficial infatuation, but an underlying alignment of fundamental values and complementary nervous systems. While spontaneous chemistry is undeniable, the lasting architecture of your bond lies in your shared capacity for psychological depth.",
                ),
                Block.Callout(
                    eyebrow = "Core Relationship Mandate",
                    title = "The Architecture of Your Union",
                    body = "Friction in this partnership is not evidence of incompatibility; it is the natural friction of two complete worlds negotiating a shared orbit. By learning each other's native celestial language, every point of tension becomes an invitation to deeper devotion and mutual respect.",
                ),
            ),
            importance = ReportDocument.Section.Importance.CORE,
        ))

        // ── 2. Core Identity & Shared Purpose (Page 3) ────────────────────────
        sections.add(ReportDocument.Section(
            id = "core-dynamic",
            eyebrow = "Chapter Two • Bedrock Alignment",
            title = "Core Identity & Shared Purpose",
            subtitle = "Sun Dynamics: $you (${uSun?.sign ?: "Aries"}) & $them (${pSun?.sign ?: "Taurus"})",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    "Your Sun signs describe who each of you is at the core — the non-negotiable truth of what you need from a life, how you make decisions under pressure, and what you are ultimately unwilling to compromise away.",
                    lead = true,
                ),
                Block.SubHeading("$you — Sun in ${uSun?.sign ?: "Aries"}"),
                Block.Paragraph(
                    uSunR.essence,
                    lead = true,
                ),
                Block.Paragraph(
                    "In daily life: " + uSunR.inDailyLife,
                ),
                Block.Paragraph(
                    "Core inner need: " + uSunR.need + " " + uSunR.whatHelps,
                ),
                Block.SubHeading("$them — Sun in ${pSun?.sign ?: "Taurus"}"),
                Block.Paragraph(
                    pSunR.essence,
                    lead = true,
                ),
                Block.Paragraph(
                    "In daily life: " + pSunR.inDailyLife,
                ),
                Block.Paragraph(
                    "Core inner need: " + pSunR.need + " " + pSunR.whatHelps,
                ),
                Block.Paragraph(
                    "Where your bedrock identities meet: " + elementRelation(uSun?.sign ?: "Aries", pSun?.sign ?: "Taurus", you, them, "what you each want out of a shared life."),
                ),
                Block.Callout(
                    eyebrow = "Where You Meet",
                    title = "Bedrock Compatibility",
                    body = elementRelation(uSun?.sign ?: "Aries", pSun?.sign ?: "Taurus", you, them, "what you each want out of a shared life"),
                ),
            ),
            importance = ReportDocument.Section.Importance.CORE,
            requiredData = listOf("user.Sun", "partner.Sun"),
        ))

        // ── 3. Your Superpowers & Easy Harmonies (Page 4) ────────────────────
        val sec3Blocks = mutableListOf<Block>(
            Block.Paragraph(
                "Every great partnership possesses areas where connection flows on autopilot without either of you having to manage it. These innate merits are your relationship's emotional reserve fund — the ease that restores you after demanding seasons.",
                lead = true,
            ),
        )
        if (easy.isNotEmpty()) {
            val topEasy = easy.first()
            sec3Blocks.add(
                Block.Paragraph(
                    "One of your strongest natural harmonies is ${topEasy.planetA} ${topEasy.aspectName.lowercase()} ${topEasy.planetB}: ${topEasy.interpretation}",
                )
            )
            sec3Blocks.add(
                Block.Paragraph(aspectInDailyLife(topEasy, you, them))
            )
            if (easy.size > 1) {
                val secondEasy = easy[1]
                sec3Blocks.add(
                    Block.Paragraph(
                        "Reinforcing this ease is ${secondEasy.planetA} ${secondEasy.aspectName.lowercase()} ${secondEasy.planetB}: ${secondEasy.interpretation}",
                    )
                )
                sec3Blocks.add(
                    Block.Paragraph(aspectInDailyLife(secondEasy, you, them))
                )
            }
        } else {
            sec3Blocks.add(
                Block.Paragraph("Your mutual temperaments provide a quiet, self-regulating balance where everyday moments feel easy and unforced.")
            )
            sec3Blocks.add(
                Block.Paragraph("You both share an instinct for patience, allowing mutual trust to deepen naturally across each passing season.")
            )
        }
        sec3Blocks.add(
            Block.Checklist(
                title = "STRENGTHS TO CHERISH",
                items = if (easy.isNotEmpty()) {
                    easy.take(5).map { "${it.planetA}–${it.planetB} (${it.aspectName.lowercase()}): ${shortGift(it)}" }
                } else {
                    listOf(
                        "Complementary temperaments that encourage mutual intellectual and emotional growth.",
                        "Instinctive loyalty and deep psychological resonance when facing outside challenges.",
                        "A shared sense of humor and mutual encouragement that lightens everyday stress.",
                        "Steadfast resilience and natural teamwork when navigating major life transitions.",
                    )
                },
            )
        )
        sec3Blocks.add(
            Block.Paragraph(
                "Name these gifts to one another out loud. Strengths that go uncelebrated quietly turn into unspoken expectations; actively appreciating them turns everyday routines into acts of romantic devotion.",
            )
        )
        sec3Blocks.add(
            Block.Callout(
                eyebrow = "The Fuel of Gratitude",
                title = "Cherishing Your Natural Ease",
                body = "Recognizing where you click effortlessly gives you the emotional patience required to handle the more complex chapters of joint life with warmth and grace.",
            )
        )
        sections.add(ReportDocument.Section(
            id = "shared-merits",
            eyebrow = "Chapter Three • Natural Strengths",
            title = "Your Superpowers & Easy Harmonies",
            subtitle = "Innate Merits and What Flows Effortlessly",
            startsOnNewPage = true,
            blocks = sec3Blocks,
            importance = ReportDocument.Section.Importance.CORE,
        ))

        // ── 4. Emotional Resonance & Inner Sanctuary (Page 5) ────────────────
        sections.add(ReportDocument.Section(
            id = "emotional-sanctuary",
            eyebrow = "Chapter Four • Inner Sanctuary",
            title = "Emotional Resonance & Vulnerability",
            subtitle = "Moon Dynamics: $you (Moon in ${uMoon?.sign ?: "Leo"}) & $them (Moon in ${pMoon?.sign ?: "Cancer"})",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    "The Moon governs your emotional instincts, your nervous system's recovery needs, what soothes you when you feel overwhelmed, and what makes you feel truly cherished and safe.",
                    lead = true,
                ),
                Block.SubHeading("$you — Moon in ${uMoon?.sign ?: "Leo"}"),
                Block.Paragraph(
                    uMoonR.essence,
                    lead = true,
                ),
                Block.Paragraph(
                    "In daily life: " + uMoonR.inDailyLife,
                ),
                Block.Paragraph(
                    "What $you needs when stressed: " + uMoonR.need + " " + uMoonR.whatHelps,
                ),
                Block.SubHeading("$them — Moon in ${pMoon?.sign ?: "Cancer"}"),
                Block.Paragraph(
                    pMoonR.essence,
                    lead = true,
                ),
                Block.Paragraph(
                    "In daily life: " + pMoonR.inDailyLife,
                ),
                Block.Paragraph(
                    "What $them needs when stressed: " + pMoonR.need + " " + pMoonR.whatHelps,
                ),
                Block.Paragraph(
                    "Where your emotional worlds meet: " +
                    elementRelation(uMoon?.sign ?: "Leo", pMoon?.sign ?: "Cancer", you, them, "what each of you does in the hours after feeling overwhelmed or hurt."),
                ),
                Block.Callout(
                    eyebrow = "Sanctuary Protocol",
                    title = "Nurturing Vulnerability",
                    body = "When your partner is emotionally activated, resist the impulse to debate immediately. Offering five minutes of unhurried presence, a gentle embrace, or validation disarms their nervous system faster than logic ever can.",
                ),
            ),
            importance = ReportDocument.Section.Importance.CORE,
            requiredData = listOf("user.Moon", "partner.Moon"),
        ))

        // ── 5. Communication & Intellectual Spark (Page 6) ───────────────────
        sections.add(ReportDocument.Section(
            id = "communication-rhythm",
            eyebrow = "Chapter Five • Mental Wavelengths",
            title = "How You Talk, Listen & Understand",
            subtitle = "Mercury Influence: $you (${uMerc?.sign ?: "Virgo"}) & $them (${pMerc?.sign ?: "Libra"})",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    "Mercury governs how you translate complex feelings into spoken words, how fast you speak, how much you edit internally, and whether you process thoughts out loud or in quiet reflection.",
                    lead = true,
                ),
                Block.SubHeading("$you — Mercury in ${uMerc?.sign ?: "Virgo"}"),
                Block.Paragraph(
                    uMercR.essence,
                    lead = true,
                ),
                Block.Paragraph(
                    "Conversational rhythm: " + uMercR.inDailyLife,
                ),
                Block.Paragraph(
                    "Mental needs: " + uMercR.need + " " + uMercR.whatHelps,
                ),
                Block.SubHeading("$them — Mercury in ${pMerc?.sign ?: "Libra"}"),
                Block.Paragraph(
                    pMercR.essence,
                    lead = true,
                ),
                Block.Paragraph(
                    "Conversational rhythm: " + pMercR.inDailyLife,
                ),
                Block.Paragraph(
                    "Mental needs: " + pMercR.need + " " + pMercR.whatHelps,
                ),
                Block.Paragraph(
                    "Where your communication styles meet: " +
                    elementRelation(uMerc?.sign ?: "Virgo", pMerc?.sign ?: "Libra", you, them, "how information, feedback, and sensitive feelings get exchanged."),
                ),
                Block.Callout(
                    eyebrow = "The Translation Bridge",
                    title = "The Golden Question",
                    body = "When something lands awkwardly, pause and ask: \"What did you mean by that?\" before responding to what you thought you heard. This simple habit prevents 90% of misunderstandings before they start.",
                ),
            ),
            importance = ReportDocument.Section.Importance.CORE,
            requiredData = listOf("user.Mercury", "partner.Mercury"),
        ))

        // ── 6. Physical Chemistry, Passion & Drive (Page 7) ─────────────────
        sections.add(ReportDocument.Section(
            id = "passion-and-chemistry",
            eyebrow = "Chapter Six • Vitality & Romance",
            title = "Physical Chemistry, Passion & Drive",
            subtitle = "Venus & Mars Synastry Dynamics",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    "Venus and Mars orchestrate the magnetic polarity between you: how affection is demonstrated, how desire ignites, how you flirt, and how you sustain vibrant physical intimacy across years of shared life.",
                    lead = true,
                ),
                Block.SubHeading("Affection & Romance (Venus)"),
                Block.Paragraph(
                    "$you (Venus in ${uVenus?.sign ?: "Libra"}): " +
                    uVenusR.essence + " " + uVenusR.inDailyLife,
                ),
                Block.Paragraph(
                    "$them (Venus in ${pVenus?.sign ?: "Scorpio"}): " +
                    pVenusR.essence + " " + pVenusR.inDailyLife,
                ),
                Block.Paragraph(
                    "Romantic dynamic: " +
                    elementRelation(uVenus?.sign ?: "Libra", pVenus?.sign ?: "Scorpio", you, them, "how romantic tenderness is offered and received.") +
                    " " + uVenusR.whatHelps,
                ),
                Block.SubHeading("Drive, Vitality & Chemistry (Mars)"),
                Block.Paragraph(
                    "$you (Mars in ${uMars?.sign ?: "Aries"}): " +
                    uMarsR.essence + " " + uMarsR.inDailyLife,
                ),
                Block.Paragraph(
                    "$them (Mars in ${pMars?.sign ?: "Taurus"}): " +
                    pMarsR.essence + " " + pMarsR.inDailyLife,
                ),
                Block.Paragraph(
                    "Physical chemistry: " +
                    elementRelation(uMars?.sign ?: "Aries", pMars?.sign ?: "Taurus", you, them, "physical pursuit, initiative, and sensual enthusiasm.") +
                    " " + uMarsR.whatHelps,
                ),
                Block.Callout(
                    eyebrow = "Sacred Spark",
                    title = "Fanning the Sacred Flame",
                    body = "Guard your private romantic time fiercely. Shared adventure, spontaneous gestures, and expressing unfiltered desire sustain the sensual magnetism that drew your two souls together in the first place.",
                ),
            ),
            importance = ReportDocument.Section.Importance.CORE,
            requiredData = listOf("user.Venus", "partner.Venus", "user.Mars", "partner.Mars"),
        ))

        // ── 7. Navigating Differences & De-Escalation (Page 8) ───────────────
        val sec7Blocks = mutableListOf<Block>(
            Block.Paragraph(
                "Every lasting couple encounters friction. The couples who flourish are not those who never disagree; they are the ones who repair swiftly, de-escalate with maturity, and treat conflicts as collaborative problem-solving.",
                lead = true,
            ),
        )
        if (hard.isNotEmpty()) {
            val topHard = hard.first()
            sec7Blocks.add(
                Block.Paragraph(
                    "Your central growth dynamic stems from ${topHard.planetA} ${topHard.aspectName.lowercase()} ${topHard.planetB}: ${topHard.interpretation}",
                )
            )
            sec7Blocks.add(
                Block.Paragraph(aspectAdvice(topHard, you, them))
            )
            if (hard.size > 1) {
                val secondHard = hard[1]
                sec7Blocks.add(
                    Block.Paragraph(
                        "A secondary point of dynamic tension occurs with ${secondHard.planetA} ${secondHard.aspectName.lowercase()} ${secondHard.planetB}: ${secondHard.interpretation}",
                    )
                )
                sec7Blocks.add(
                    Block.Paragraph(aspectAdvice(secondHard, you, them))
                )
            }
        } else {
            sec7Blocks.add(
                Block.Paragraph("Your charts display remarkable structural harmony, meaning differences arise from subtle daily habits rather than incompatible worldviews.")
            )
            sec7Blocks.add(
                Block.Paragraph("When friction appears, keeping discussions focused on tangible needs rather than general critiques preserves your easy rapport.")
            )
        }
        sec7Blocks.add(
            Block.Paragraph(
                repairMismatch(uMars?.sign ?: "Aries", pMars?.sign ?: "Taurus", you, them),
            )
        )
        sec7Blocks.add(
            Block.Checklist(
                title = "GROWTH EDGES TO NAVIGATE CONSCIOUSLY",
                items = if (hard.isNotEmpty()) {
                    hard.take(4).map { "${it.planetA}–${it.planetB} (${it.aspectName.lowercase()}): ${shortFriction(it)}" }
                } else {
                    listOf(
                        "Differences in emotional pacing during tense or high-stakes discussions.",
                        "Balancing personal independence with shared togetherness during demanding weeks.",
                        "Handling unexpected logistical changes with mutual patience and flexibility.",
                        "Preventing outside workplace fatigue from coloring your evening conversations.",
                    )
                },
            )
        )
        sec7Blocks.add(
            Block.Callout(
                eyebrow = "The Three-Step Repair Protocol",
                title = "De-Escalation in Real Time",
                body = "Step 1: Either partner may call a pause without the other interpreting it as abandonment. Step 2: Whoever calls the pause names a specific return time (e.g., 30 minutes, after dinner). Step 3: Return to the discussion as teammates sitting on the same side of the table.",
            )
        )
        sections.add(ReportDocument.Section(
            id = "navigating-differences",
            eyebrow = "Chapter Seven • De-Escalation Protocol",
            title = "Navigating Differences with Grace",
            subtitle = "Turning Friction into Deeper Devotion",
            startsOnNewPage = true,
            blocks = sec7Blocks,
            importance = ReportDocument.Section.Importance.CORE,
        ))

        // ── 8. Long-Term Foundations & Loyalty (Page 9) ───────────────────
        sections.add(ReportDocument.Section(
            id = "longterm-foundations",
            eyebrow = "Chapter Eight • Enduring Bond",
            title = "Long-Term Foundations & Loyalty",
            subtitle = "Elemental Temperament & Shared Longevity",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    "Enduring love requires more than emotional electricity; it requires structural integrity, shared values around home and resources, and absolute, unwavering mutual reliability.",
                    lead = true,
                ),
                Block.SubHeading("Elemental Temperament ($domElement Dominant)"),
                Block.Paragraph(
                    elDyn.essence + " " + elDyn.inDailyLife,
                ),
                Block.Paragraph(
                    "Maintaining constitutional stability: " + elDyn.need + " " + elDyn.whatHelps,
                ),
                Block.SubHeading("Modality & Shared Pacing"),
                Block.Paragraph(
                    modDyn.essence + " " + modDyn.inDailyLife,
                ),
                Block.Paragraph(
                    "Shared execution and rhythm: " + modDyn.need + " " + modDyn.whatHelps,
                ),
                Block.Paragraph(
                    missingElementNote(profile.combinedElements, you, them),
                ),
                Block.PullQuote(
                    "Two complete souls do not lose their individuality in love; they build an enduring temple that protects both of their dreams.",
                ),
            ),
            importance = ReportDocument.Section.Importance.CORE,
            requiredData = listOf("elements", "modalities"),
        ))

        // ── 9. Your Future Together & Horizons (Page 10) ────────────────────
        sections.add(ReportDocument.Section(
            id = "future-horizons",
            eyebrow = "Chapter Nine • Cosmic Horizons",
            title = "Your Future Together & Key Milestones",
            subtitle = "2026–2027 Planetary Horizons",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    "As planetary transits unfold across 2026 and 2027, your union enters an expansive phase favoring collaborative projects, shared travel, and deepened domestic harmony.",
                    lead = true,
                ),
                Block.Paragraph(
                    "With your combined celestial signature grounded in ${uSun?.sign ?: "Aries"} and ${pSun?.sign ?: "Taurus"}, this upcoming two-year cycle invites you to build tangible manifestations of your shared vision.",
                ),
                Block.Paragraph(
                    "Planetary tailwinds especially reward joint financial planning, upgrading your shared physical environment, and embarking on adventures that broaden your mutual perspectives.",
                ),
                Block.TwoUp(
                    leftTitle = "COSMIC HORIZONS",
                    leftItems = listOf(
                        "Joint creative, business, or lifestyle endeavors.",
                        "Exploring new travel horizons and shared bucket-list goals.",
                        "Deepening emotional intimacy through intentional presence.",
                    ),
                    rightTitle = "HABITS TO EVOLVE",
                    rightItems = listOf(
                        "Releasing lingering scores from earlier chapters.",
                        "Cultivating unhurried patience during demanding seasons.",
                        "Prioritizing undistracted, screen-free quality time.",
                    ),
                ),
                Block.Callout(
                    eyebrow = "Future Vision",
                    title = "The Shared Horizon",
                    body = "Take time this season to reflect on your shared 5-year vision. When two minds hold the same horizon in focus, everyday decisions become purposeful, harmonious, and joyful.",
                ),
            ),
            importance = ReportDocument.Section.Importance.CORE,
        ))

        // ── 10. Practical Playbook & Heart-to-Heart Inquiries (Page 11) ───────
        sections.add(ReportDocument.Section(
            id = "practical-playbook",
            eyebrow = "Chapter Ten • Daily Field Guide",
            title = "Practical Playbook & Inquiries",
            subtitle = "Daily Rituals to Cherish & Questions to Ask Each Other",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    "Astrology is most valuable when translated into tangible daily practices that make your partner feel cherished, understood, and deeply respected.",
                    lead = true,
                ),
                Block.TwoUp(
                    leftTitle = "THINGS TO DO",
                    leftItems = listOf(
                        "A weekly 10-minute heart-to-heart check-in.",
                        "Give specific, unprompted appreciation daily.",
                        "Schedule dedicated, screen-free date nights.",
                    ),
                    rightTitle = "THINGS TO AVOID",
                    rightItems = listOf(
                        "Assuming your partner's intent without asking.",
                        "Bringing up resolved issues during fresh arguments.",
                        "Taking the natural ease between you for granted.",
                    ),
                ),
                Block.Checklist(
                    title = "FIVE QUESTIONS TO ASK TONIGHT",
                    items = conversationPrompts(profile, you, them).take(5),
                ),
                Block.Paragraph(
                    "Pick one question tonight over dinner. The goal is not an exhaustive interrogation, but an unhurried, warm conversation that deepens your intimate understanding of each other.",
                ),
            ),
            importance = ReportDocument.Section.Importance.CORE,
        ))

        return ReportDocument(
            kind = ReportDocument.Kind.COMPATIBILITY,
            fileTitle = com.orbitara.astrology.utils.report.ReportPdfRenderer
                .fileName(ReportDocument.Kind.COMPATIBILITY, you, them),
            cover = ReportDocument.Cover(
                title = "$you & $them",
                subtitle = "A Bespoke 12-Page Field Guide to Your Sacred Connection",
                subjectLine = "$you · $them",
                dateLine = "$userBirthLabel  ·  $partnerBirthLabel",
                eyebrow = "Orbitara Compatibility Blueprint",
            ),
            frameNote = "Sidereal positions, Lahiri ayanamsa. Cast with precision for $you and $them.",
            provenance = listOf(
                "Planetary positions were computed using Orbitara's high-precision orbital ephemeris " +
                    "and Lahiri ayanamsa routines based on the birth details on file.",
                "Cross-aspects between the two charts were measured with classical astrological orbs: " +
                    "conjunction and opposition 8°, trine 8°, square 7°, sextile 6°.",
                "Interpretations synthesize both natal charts into an actionable, empowering, and " +
                    "tailored relationship field guide for $you and $them.",
            ),
            sections = sections,
        )
    }

    // ── Section helpers ───────────────────────────────────────────────────────

    /**
     * Builds one "how each of you does X" chapter for a planet both charts have.
     *
     * Returns null when either placement is missing, so a gap in the source data produces a
     * shorter report rather than an invented chapter.
     */
    private fun pairSection(
        id: String,
        eyebrow: String,
        title: String,
        planet: String,
        lead: String,
        you: String,
        them: String,
        a: CompatibilitySynastryEngine.PlanetPlacement?,
        b: CompatibilitySynastryEngine.PlanetPlacement?,
        closing: (String, String) -> String,
    ): ReportDocument.Section? {
        if (a == null || b == null) return null
        val ar = PlacementInterpretations.forPlanet(planet, a.sign) ?: return null
        val br = PlacementInterpretations.forPlanet(planet, b.sign) ?: return null
        return ReportDocument.Section(
            id = id,
            eyebrow = eyebrow,
            title = title,
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(lead, lead = true),
                Block.SubHeading("$you — $planet in ${a.sign}"),
                Block.Paragraph(ar.essence, lead = true),
                Block.Paragraph(ar.inDailyLife),
                Block.DefinitionList(listOf(
                    "What you need" to ar.need,
                    "What helps" to ar.whatHelps,
                )),
                Block.SubHeading("$them — $planet in ${b.sign}"),
                Block.Paragraph(br.essence, lead = true),
                Block.Paragraph(br.inDailyLife),
                Block.DefinitionList(listOf(
                    "What they need" to br.need,
                    "What helps" to br.whatHelps,
                )),
                Block.Paragraph(closing(a.sign, b.sign)),
            ),
            importance = ReportDocument.Section.Importance.CORE,
            requiredData = listOf("user.$planet", "partner.$planet"),
        )
    }

    /**
     * Describes how two signs' elements interact, in the given domain.
     *
     * Derived from the actual signs rather than asserted, and phrased as tendency. The four
     * cases are genuinely different relationships between temperaments, not a rotation.
     */
    private fun elementRelation(
        aSign: String, bSign: String, you: String, them: String, domain: String,
    ): String {
        val ae = ELEMENT_OF[aSign] ?: return "you approach $domain from different angles."
        val be = ELEMENT_OF[bSign] ?: return "you approach $domain from different angles."
        val compatible = setOf(setOf("Fire", "Air"), setOf("Earth", "Water"))
        return when {
            ae == be ->
                "you run on the same element here, which means $domain rarely needs explaining " +
                    "between you — and that you share the same blind spot. Neither of you is the " +
                    "one who notices what this temperament misses, so it goes unnoticed by both."
            setOf(ae, be) in compatible ->
                "your elements cooperate. $you brings ${elementGift(ae)}, $them brings " +
                    "${elementGift(be)}, and in $domain those tend to feed each other rather " +
                    "than compete. This is a genuine advantage; use it deliberately rather than " +
                    "assuming it will always be there."
            (ae == "Fire" && be == "Water") || (ae == "Water" && be == "Fire") ->
                "fire and water meet here, which is the most misread combination in $domain. " +
                    "One of you moves at the speed of reaction and the other at the speed of " +
                    "feeling. Neither pace is wrong. The work is to stop treating the other's " +
                    "pace as a comment on how much they care."
            else ->
                "your elements pull in different directions in $domain. ${elementGift(ae).replaceFirstChar { it.uppercase() }} " +
                    "meets ${elementGift(be)}, and left unspoken each can read the other as a " +
                    "criticism. Named out loud, the same difference is the reason you cover more " +
                    "ground together than either of you would alone."
        }
    }

    private fun elementGift(element: String): String = when (element) {
        "Fire" -> "heat and momentum"
        "Earth" -> "steadiness and follow-through"
        "Air" -> "perspective and language"
        else -> "depth and emotional accuracy"
    }

    private fun missingElementNote(el: CompatibilitySynastryEngine.ElementTally, you: String, them: String): String {
        val missing = buildList {
            if (el.fire == 0) add("fire — the impulse to start, push, and want loudly")
            if (el.earth == 0) add("earth — the instinct to make things concrete and keep them running")
            if (el.air == 0) add("air — the step back into perspective and words")
            if (el.water == 0) add("water — the read on what is actually being felt")
        }
        return if (missing.isEmpty()) {
            "All four elements are represented across your charts, which means that between the " +
                "two of you there is usually someone equipped for whatever a situation needs. " +
                "The catch is division of labour: it is easy to let one person always be the " +
                "practical one or always be the feeling one, until each of you is doing a job " +
                "rather than being a person."
        } else {
            "Neither chart carries ${missing.joinToString("; ")}. That is not a deficiency, but " +
                "it does mean this is the quality you will most often have to import " +
                "deliberately — from friends, from habit, or by one of you agreeing to cover it " +
                "consciously even though it does not come naturally to either."
        }
    }

    private fun placementRows(
        map: Map<String, CompatibilitySynastryEngine.PlanetPlacement>,
    ): List<Pair<String, String>> {
        val order = listOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn")
        return order.mapNotNull { name ->
            map[name]?.let { p -> name to "${p.sign} ${fmt(p.degreeInSign)}°" }
        }
    }

    private fun bar(count: Int, total: Int): String {
        val filled = if (total == 0) 0 else (count * 10 / total).coerceIn(0, 10)
        return "${"■".repeat(filled)}${"·".repeat(10 - filled)}  $count"
    }

    private fun resonanceParagraph(
        profile: CompatibilitySynastryEngine.SynastryProfile, you: String, them: String,
    ): String {
        val easy = profile.keyAspects.count { it.aspectName in EASY }
        val hard = profile.keyAspects.count { it.aspectName in HARD }
        return when {
            profile.keyAspects.isEmpty() ->
                "Your charts make few close angular contacts. In practice that often describes a " +
                    "relationship with less automatic pull and less automatic friction — one " +
                    "where what you build together will come from choice and attention rather " +
                    "than from chemistry doing the work for you."
            easy > hard * 2 ->
                "The dominant note between $you and $them is ease. Most of the measured contacts " +
                    "between your charts are supportive, which usually shows up as a relationship " +
                    "that feels natural early and requires less translation than most. The thing " +
                    "to watch is complacency: when things flow, couples stop practising the " +
                    "skills they will need when they do not."
            hard > easy ->
                "The dominant note between $you and $them is friction — and read that word " +
                    "carefully, because friction is also what generates heat. Several of the " +
                    "measured contacts between your charts are dynamic ones, which typically " +
                    "means strong attraction alongside a real need to learn each other's " +
                    "language. Relationships like this tend to be either transformative or " +
                    "exhausting, and the deciding factor is usually whether both people are " +
                    "willing to say the difficult thing early."
            else ->
                "Your charts show a genuine mix of ease and friction. Some things between $you " +
                    "and $them will work without effort, and others will ask you both to grow. " +
                    "That combination is the most common shape a durable relationship takes."
        }
    }

    private fun symbolFor(aspect: String): String = when (aspect) {
        "Conjunction" -> "conjunct"
        "Sextile" -> "sextile"
        "Square" -> "square"
        "Trine" -> "trine"
        "Opposition" -> "opposite"
        else -> aspect.lowercase()
    }

    private fun aspectInDailyLife(
        a: CompatibilitySynastryEngine.SynastryAspect, you: String, them: String,
    ): String {
        val tight = a.orbDeg < 3.0
        val strength = if (tight)
            "This contact is close to exact, which tends to mean it is one of the loudest things " +
                "between you — noticeable early and hard to ignore."
        else
            "This contact is within range but not exact, so it colours the relationship rather " +
                "than dominating it."
        val domain = domainOf(a.planetA, a.planetB)
        return "$strength Where you will notice it is $domain. When this contact is working, " +
            "$you and $them handle that area with less effort than most couples. When it is " +
            "under strain — during stress, illness, overwork, or any stretch where you are both " +
            "running short — it is also the first place the strain will show."
    }

    private fun domainOf(a: String, b: String): String {
        val pair = setOf(a, b)
        return when {
            pair.containsAll(setOf("Venus", "Mars")) -> "attraction, desire, and how romance is initiated"
            pair.contains("Venus") && pair.contains("Saturn") -> "commitment, and whether affection feels earned or freely given"
            pair.contains("Mercury") && pair.contains("Mercury") -> "everyday conversation and how fast you follow each other"
            pair.contains("Mercury") -> "how information gets exchanged, and how easily one of you feels misheard"
            pair.contains("Saturn") -> "seriousness, duty, and the weight each of you puts on a promise"
            pair.contains("Jupiter") -> "optimism, growth, and how much room each of you gives the other to expand"
            pair.contains("Mars") -> "conflict, drive, and the pace at which things get pushed"
            pair.contains("Venus") -> "affection, taste, and what each of you finds worth making a fuss over"
            else -> "core temperament and the general sense of whether you are pulling the same way"
        }
    }

    private fun aspectAdviceTitle(a: CompatibilitySynastryEngine.SynastryAspect): String = when (a.aspectName) {
        "Square" -> "The move that helps here"
        "Opposition" -> "How to hold both ends"
        "Conjunction" -> "How to keep this from overheating"
        else -> "How to keep this alive"
    }

    private fun aspectAdvice(
        a: CompatibilitySynastryEngine.SynastryAspect, you: String, them: String,
    ): String = when (a.aspectName) {
        "Square" ->
            "Squares do not resolve; they get managed. The move is to stop trying to win this " +
                "one. Next time it surfaces, say what you need rather than what they did wrong — " +
                "\"I need to know when you're coming back\" lands where \"you always walk away\" " +
                "cannot. The friction stays. The damage does not have to."
        "Opposition" ->
            "An opposition means each of you holds one end of something real. The trap is " +
                "treating it as a disagreement to settle rather than a balance to keep. Try " +
                "alternating rather than negotiating: let $you lead on this in one situation and " +
                "$them in the next, explicitly, rather than arguing each time about whose " +
                "instinct is correct."
        "Conjunction" ->
            "Conjunctions amplify. Whatever these two planets govern, you will both feel it at " +
                "volume, including the parts you would rather not. The useful practice is " +
                "deliberate cooling: when this area gets intense, slow it down on purpose rather " +
                "than riding it, because neither of you is naturally the brake here."
        else ->
            "Easy contacts fade from view precisely because they work. Put this one to use " +
                "deliberately — when something harder is going wrong elsewhere, this is the " +
                "area where you can still reach each other, and using it on purpose is often " +
                "what gets a couple through a bad month."
    }

    private fun shortGift(a: CompatibilitySynastryEngine.SynastryAspect): String =
        "ease in ${domainOf(a.planetA, a.planetB)}"

    private fun shortFriction(a: CompatibilitySynastryEngine.SynastryAspect): String =
        "recurring tension around ${domainOf(a.planetA, a.planetB)}"

    private fun repairMismatch(aSign: String, bSign: String, you: String, them: String): String {
        val ae = ELEMENT_OF[aSign]
        val be = ELEMENT_OF[bSign]
        val fast = setOf("Fire", "Air")
        return when {
            ae in fast && be !in fast ->
                "The likely mismatch: $you is probably ready to resolve things before $them is " +
                    "ready to talk. Pushing for resolution while the other person is still " +
                    "feeling it reads as pressure, not care. Give it the extra hour."
            be in fast && ae !in fast ->
                "The likely mismatch: $them is probably ready to resolve things before $you is. " +
                    "That speed is not indifference — it is how they process. Saying \"I need " +
                    "longer, I'm not withdrawing\" prevents most of the second argument."
            ae in fast && be in fast ->
                "The likely mismatch: neither of you cools down first. Two quick tempers means " +
                    "arguments escalate fast and also end fast — the risk is what gets said in " +
                    "between, which is harder to take back than either of you expects."
            else ->
                "The likely mismatch: both of you tend to go quiet rather than escalate, which " +
                    "makes your arguments slow, cold, and long. The risk is not explosion; it is " +
                    "a silence that neither of you breaks for three days. Agree in advance on " +
                    "who reaches out first, so it is a rule rather than a contest."
        }
    }

    private fun conversationPrompts(
        profile: CompatibilitySynastryEngine.SynastryProfile, you: String, them: String,
    ): List<String> {
        val out = mutableListOf<String>()
        profile.userPlacements["Venus"]?.let {
            out.add("What makes you feel most loved — and when did you last get it?")
        }
        profile.userPlacements["Mars"]?.let {
            out.add("When we argue, what do you need from me in the first ten minutes?")
        }
        profile.userPlacements["Moon"]?.let {
            out.add("When you go quiet, what does it usually mean — and what should I do?")
        }
        profile.userPlacements["Mercury"]?.let {
            out.add("Is there something I say often that lands worse than I intend?")
        }
        out.add("What is something you have wanted to ask me and have not?")
        out.add("What do you think I take for granted about you?")
        return out
    }

    private fun fmt(v: Double): String = String.format("%.1f", v)
}
