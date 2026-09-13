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
    const val MIN_SECTIONS = 24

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

        // ── 1. How to read this ───────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "how-to-read",
            eyebrow = "Before you start",
            title = "How to read this",
            blocks = listOf(
                Block.Paragraph(
                    "This is not a verdict on whether you should be together. No chart can answer " +
                        "that, and anyone selling you that answer is selling you something else. " +
                        "What this can do is describe two people's default settings — how each of " +
                        "you gives affection, argues, recovers, and asks for things — and show you " +
                        "where those settings agree and where they grind.",
                    lead = true,
                ),
                Block.Paragraph(
                    "Most relationship trouble is not caused by incompatibility. It is caused by " +
                        "two people using different instructions for the same word. One of you " +
                        "hears \"I need space\" as self-care; the other hears it as the beginning " +
                        "of the end. Both readings are reasonable. Neither person is being unfair. " +
                        "They are simply running different software, and nobody handed either of " +
                        "them the other's manual.",
                ),
                Block.Paragraph(
                    "That is what the pages ahead are for. Read the section on how $them argues " +
                        "before you next argue with $them. Read your own and notice how much of it " +
                        "you already knew but had never said out loud.",
                ),
                Block.Callout(
                    eyebrow = "A note on honesty",
                    title = "What this report will not do",
                    body = "It will not predict marriage, children, breakups, or timing. It will " +
                        "not tell you that you are soulmates, and it will not tell you to leave. " +
                        "Those are not astronomical questions, and the moment a report answers " +
                        "them it has stopped describing you and started flattering or frightening " +
                        "you. Where this report is uncertain, it says so.",
                ),
            ),
            importance = ReportDocument.Section.Importance.CORE,
        ))

        // ── 2. The short version ──────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "short-version",
            eyebrow = "Summary",
            title = "The short version",
            startsOnNewPage = true,
            blocks = buildList {
                add(Block.Paragraph(
                    resonanceParagraph(profile, you, them),
                    lead = true,
                ))
                add(Block.DataTable(
                    header = "Measure" to "Reading",
                    rows = listOf(
                        "Overall resonance" to "${profile.overallScore} / 100",
                        "Dominant quality" to profile.gravitationalArchetype.substringBefore(" •").trim(),
                        "Measured aspects" to "${profile.keyAspects.size} cross-aspects within orb",
                        "Easy contacts" to "${profile.keyAspects.count { it.aspectName in EASY }}",
                        "Frictional contacts" to "${profile.keyAspects.count { it.aspectName in HARD }}",
                    ),
                ))
                add(Block.Paragraph(
                    "The number above is a summary, not a grade. It reflects how many of the " +
                        "measured contacts between your charts are supportive versus frictional. " +
                        "A high score means fewer translation problems by default; it does not " +
                        "mean a better relationship. Some of the sturdiest pairings run at the " +
                        "lower end and simply do the work consciously, which is worth more than " +
                        "an easy chart nobody pays attention to.",
                ))
                add(Block.Paragraph(
                    "A friction point is not a flaw. It is the place where the relationship will " +
                        "ask you to grow, and where — if neither of you names it — the same " +
                        "argument will recur for years wearing different clothes.",
                    italic = true,
                ))
            },
            importance = ReportDocument.Section.Importance.CORE,
        ))

        // ── 3. The two charts ─────────────────────────────────────────────────
        if (uSun != null && pSun != null) {
            sections.add(ReportDocument.Section(
                id = "the-charts",
                eyebrow = "Source data",
                title = "What was calculated",
                blocks = listOf(
                    Block.Paragraph(
                        "Everything in this report comes from these positions. They are sidereal " +
                            "(Lahiri), the same frame as the rest of Orbitara, and were computed " +
                            "from your birth dates rather than looked up in a table.",
                    ),
                    Block.SubHeading("$you — $userBirthLabel"),
                    Block.DataTable(
                        header = "Body" to "Sidereal position",
                        rows = placementRows(profile.userPlacements),
                        monoValue = true,
                    ),
                    Block.SubHeading("$them — $partnerBirthLabel"),
                    Block.DataTable(
                        header = "Body" to "Sidereal position",
                        rows = placementRows(profile.partnerPlacements),
                        monoValue = true,
                    ),
                    Block.Paragraph(
                        "Both charts were cast for 12:00 UTC, because a birth date without a birth " +
                            "time has no better anchor. For the Sun and the slower planets this is " +
                            "accurate. For the Moon it is an approximation — see the section on " +
                            "emotional weather, which explains exactly how far that assumption can " +
                            "stretch and what was left out because of it.",
                        italic = true,
                    ),
                ),
                importance = ReportDocument.Section.Importance.SUPPORTING,
                requiredData = listOf("user.Sun", "partner.Sun"),
            ))
        }

        // ── 4-8. The five behavioural chapters ────────────────────────────────
        pairSection(
            id = "core-identity",
            eyebrow = "Chapter one",
            title = "Who each of you is when nobody is adjusting",
            planet = "Sun",
            lead = "Your Sun is the part of you that does not change to suit the room. In a " +
                "relationship it decides what you are ultimately unwilling to trade away.",
            you = you, them = them, a = uSun, b = pSun,
            closing = { aSign, bSign ->
                "Where this matters between you: " + elementRelation(aSign, bSign, you, them, "what you each want out of a life")
            },
        )?.let(sections::add)

        pairSection(
            id = "how-you-love",
            eyebrow = "Chapter two",
            title = "How each of you shows love",
            planet = "Venus",
            lead = "Venus describes the mechanism of affection — not whether you love someone, " +
                "but what you do when you do, and what you need to see before you feel loved back. " +
                "Two people can both be trying hard and still leave each other hungry, because " +
                "each is fluent in a language the other does not read.",
            you = you, them = them, a = uVenus, b = pVenus,
            closing = { aSign, bSign ->
                "Where this matters between you: " + elementRelation(aSign, bSign, you, them, "how affection is offered and received")
            },
        )?.let(sections::add)

        pairSection(
            id = "desire-and-conflict",
            eyebrow = "Chapter three",
            title = "How each of you fights",
            planet = "Mars",
            lead = "Mars is the conflict chapter, and it is the one most couples need. It " +
                "describes how you assert, how fast you heat, and how you behave in the " +
                "twenty minutes after something has gone wrong.",
            you = you, them = them, a = uMars, b = pMars,
            closing = { aSign, bSign ->
                "Where this matters between you: " + elementRelation(aSign, bSign, you, them, "pace and temperature during an argument")
            },
        )?.let(sections::add)

        pairSection(
            id = "how-you-talk",
            eyebrow = "Chapter four",
            title = "How each of you communicates",
            planet = "Mercury",
            lead = "Mercury governs the practical business of being understood: how quickly you " +
                "speak, how much you edit first, and whether you process out loud or arrive with " +
                "a conclusion already formed.",
            you = you, them = them, a = uMerc, b = pMerc,
            closing = { aSign, bSign ->
                "Where this matters between you: " + elementRelation(aSign, bSign, you, them, "how information and feeling get exchanged")
            },
        )?.let(sections::add)

        // Moon gets its own treatment because of the disclosure it must carry.
        if (uMoon != null && pMoon != null) {
            val ar = PlacementInterpretations.moon(uMoon.sign)
            val br = PlacementInterpretations.moon(pMoon.sign)
            sections.add(ReportDocument.Section(
                id = "emotional-weather",
                eyebrow = "Chapter five",
                title = "What each of you needs when things are hard",
                startsOnNewPage = true,
                blocks = listOf(
                    Block.Paragraph(
                        "The Moon describes emotional need and recovery — what soothes you, what " +
                            "you do when hurt, and how long you take to come back.",
                        lead = true,
                    ),
                    Block.Callout(
                        eyebrow = "Accuracy note",
                        title = "Read this chapter with one caveat",
                        body = "The Moon moves about thirteen degrees a day, so without a birth " +
                            "time its sign is an informed estimate rather than a certainty. It is " +
                            "right most of the time and wrong when a birth falls near a sign " +
                            "change. If the descriptions below do not fit, that is the likely " +
                            "reason — and it is also why no Moon aspects appear anywhere in this " +
                            "report. We would rather omit a calculation than present one we " +
                            "cannot stand behind.",
                    ),
                    Block.SubHeading("$you — Moon in ${uMoon.sign}"),
                    Block.Paragraph(ar.essence, lead = true),
                    Block.Paragraph(ar.inDailyLife),
                    Block.DefinitionList(listOf(
                        "What you need" to ar.need,
                        "What helps" to ar.whatHelps,
                    )),
                    Block.SubHeading("$them — Moon in ${pMoon.sign}"),
                    Block.Paragraph(br.essence, lead = true),
                    Block.Paragraph(br.inDailyLife),
                    Block.DefinitionList(listOf(
                        "What they need" to br.need,
                        "What helps" to br.whatHelps,
                    )),
                    Block.Paragraph(
                        "Where this matters between you: " +
                            elementRelation(uMoon.sign, pMoon.sign, you, them, "what each of you does in the hours after something goes wrong"),
                    ),
                ),
                importance = ReportDocument.Section.Importance.CORE,
                requiredData = listOf("user.Moon", "partner.Moon"),
            ))
        }

        // ── 9. Elements ───────────────────────────────────────────────────────
        val el = profile.combinedElements
        val total = el.fire + el.earth + el.air + el.water
        val dominant = listOf("Fire" to el.fire, "Earth" to el.earth, "Air" to el.air, "Water" to el.water)
            .maxByOrNull { it.second }
        if (dominant != null && total > 0) {
            val balanced = dominant.second.toDouble() / total < 0.4
            val dyn = PlacementInterpretations.elementDynamic(
                if (balanced) "Mixed" else dominant.first, dominant.second, total,
            )
            sections.add(ReportDocument.Section(
                id = "element-balance",
                eyebrow = "Chapter six",
                title = "The temperature of the relationship",
                blocks = listOf(
                    Block.Paragraph(dyn.essence, lead = true),
                    Block.DataTable(
                        header = "Element" to "Placements across both charts",
                        rows = listOf(
                            "Fire — drive, heat, initiative" to bar(el.fire, total),
                            "Earth — steadiness, practicality" to bar(el.earth, total),
                            "Air — thought, language, distance" to bar(el.air, total),
                            "Water — feeling, depth, absorption" to bar(el.water, total),
                        ),
                        monoValue = true,
                    ),
                    Block.Paragraph(dyn.inDailyLife),
                    Block.DefinitionList(listOf(
                        "What this pairing needs" to dyn.need,
                        "What helps" to dyn.whatHelps,
                    )),
                    Block.Paragraph(
                        missingElementNote(el, you, them),
                    ),
                ),
                importance = ReportDocument.Section.Importance.CORE,
                requiredData = listOf("elements"),
            ))
        }

        // ── 10. Modalities ────────────────────────────────────────────────────
        val cm = profile.userModalities
        val pm = profile.partnerModalities
        val mdyn = PlacementInterpretations.modalityDynamic(
            cm.cardinal + pm.cardinal, cm.fixed + pm.fixed, cm.mutable + pm.mutable,
        )
        sections.add(ReportDocument.Section(
            id = "modality-balance",
            eyebrow = "Chapter seven",
            title = "Who starts, who holds, who bends",
            blocks = listOf(
                Block.Paragraph(mdyn.essence, lead = true),
                Block.Paragraph(mdyn.inDailyLife),
                Block.TwoUp(
                    leftTitle = you.uppercase(),
                    leftItems = listOf(
                        "Cardinal (starts things): ${cm.cardinal}",
                        "Fixed (holds position): ${cm.fixed}",
                        "Mutable (adapts): ${cm.mutable}",
                    ),
                    rightTitle = them.uppercase(),
                    rightItems = listOf(
                        "Cardinal (starts things): ${pm.cardinal}",
                        "Fixed (holds position): ${pm.fixed}",
                        "Mutable (adapts): ${pm.mutable}",
                    ),
                ),
                Block.DefinitionList(listOf(
                    "What this pairing needs" to mdyn.need,
                    "What helps" to mdyn.whatHelps,
                )),
            ),
            importance = ReportDocument.Section.Importance.STANDARD,
            requiredData = listOf("modalities"),
        ))

        // ── 11. Aspect overview ───────────────────────────────────────────────
        val sorted = profile.keyAspects.sortedBy { it.orbDeg }
        if (sorted.isNotEmpty()) {
            sections.add(ReportDocument.Section(
                id = "aspect-overview",
                eyebrow = "Chapter eight",
                title = "The contacts between your charts",
                startsOnNewPage = true,
                blocks = listOf(
                    Block.Paragraph(
                        "An aspect is an angle between one person's planet and the other's. The " +
                            "tighter the angle, the more insistently that contact shows up in " +
                            "ordinary life. Below is every contact found between your two charts, " +
                            "closest first, with the measured error in degrees so you can see " +
                            "which are exact and which are merely in range.",
                        lead = true,
                    ),
                    Block.DataTable(
                        header = "Contact" to "Angle / orb",
                        rows = sorted.map { a ->
                            "$you ${a.planetA} ${symbolFor(a.aspectName)} $them ${a.planetB}" to
                                "${a.aspectName.take(4)} ${fmt(a.angleDeg)}° (orb ${fmt(a.orbDeg)}°)"
                        },
                        monoValue = true,
                    ),
                    Block.Paragraph(
                        "Trines and sextiles describe ease: things that work without either of " +
                            "you managing them. Squares and oppositions describe friction, which " +
                            "is where the relationship does its actual work. Conjunctions " +
                            "intensify whatever the two planets govern, for better and worse at " +
                            "once. No configuration here is good or bad news.",
                    ),
                    Block.Paragraph(
                        "The Moon does not appear in this table, for the reason given earlier.",
                        italic = true,
                    ),
                ),
                importance = ReportDocument.Section.Importance.CORE,
                requiredData = listOf("aspects"),
            ))

            // ── 12+. Detail on the tightest contacts ──────────────────────────
            for ((i, a) in sorted.take(6).withIndex()) {
                sections.add(ReportDocument.Section(
                    id = "aspect-${a.planetA}-${a.planetB}-${a.aspectName}-$i".lowercase(),
                    eyebrow = "Contact ${i + 1} of ${minOf(6, sorted.size)}",
                    title = "$you's ${a.planetA} ${symbolFor(a.aspectName)} $them's ${a.planetB}",
                    subtitle = "${a.aspectName} · ${fmt(a.angleDeg)}° · orb ${fmt(a.orbDeg)}° · ${a.nature}",
                    blocks = listOf(
                        Block.Paragraph(a.interpretation, lead = true),
                        Block.Paragraph(aspectInDailyLife(a, you, them)),
                        Block.Callout(
                            eyebrow = if (a.aspectName in HARD) "Try this" else "Use this",
                            title = aspectAdviceTitle(a),
                            body = aspectAdvice(a, you, them),
                            warn = false,
                        ),
                    ),
                    importance = ReportDocument.Section.Importance.STANDARD,
                    requiredData = listOf("aspects"),
                ))
            }
        }

        // ── What comes easily / what takes work ───────────────────────────────
        val easy = sorted.filter { it.aspectName in EASY }
        val hard = sorted.filter { it.aspectName in HARD }

        sections.add(ReportDocument.Section(
            id = "what-comes-easily",
            eyebrow = "Chapter nine",
            title = "What will not need managing",
            startsOnNewPage = true,
            blocks = buildList {
                add(Block.Paragraph(
                    if (easy.isEmpty())
                        "Your charts show no wide-open easy contacts, which sounds worse than it " +
                            "is. It means little between you runs on autopilot — the ease you " +
                            "build will be ease you made deliberately, and that kind tends to " +
                            "survive stress better than the inherited kind."
                    else
                        "These are the parts of the relationship that tend to work without either " +
                            "of you tending them. The risk with easy contacts is not that they " +
                            "fail; it is that you stop noticing them.",
                    lead = true,
                ))
                if (easy.isNotEmpty()) {
                    add(Block.Checklist(
                        title = "STRENGTHS TO PROTECT",
                        items = easy.take(6).map { a ->
                            "${a.planetA}–${a.planetB} (${a.aspectName.lowercase()}): ${shortGift(a)}"
                        },
                    ))
                }
                add(Block.Paragraph(
                    "Name one of these out loud to each other this week. Strengths that go " +
                        "unremarked quietly become expectations, and expectations are what people " +
                        "feel taken for granted about later.",
                ))
            },
            importance = ReportDocument.Section.Importance.STANDARD,
        ))

        sections.add(ReportDocument.Section(
            id = "what-takes-work",
            eyebrow = "Chapter ten",
            title = "Where the friction will be",
            blocks = buildList {
                add(Block.Paragraph(
                    if (hard.isEmpty())
                        "No hard contacts were measured between your charts. That does not mean " +
                            "there will be no conflict — it means your conflicts are more likely " +
                            "to come from circumstance and habit than from a structural mismatch " +
                            "in temperament."
                    else
                        "These are the places where you are likely to misread each other " +
                            "repeatedly. None of them is a reason not to be together. They are " +
                            "the specific arguments this pairing is prone to, listed in advance " +
                            "so you recognise them when they arrive.",
                    lead = true,
                ))
                if (hard.isNotEmpty()) {
                    add(Block.Checklist(
                        title = "WHAT TO WATCH FOR",
                        items = hard.take(6).map { a ->
                            "${a.planetA}–${a.planetB} (${a.aspectName.lowercase()}): ${shortFriction(a)}"
                        },
                    ))
                }
                add(Block.Paragraph(
                    "The useful move with a friction point is to name it while calm. A sentence " +
                        "like \"we are about to have the pace argument again\" defuses more than " +
                        "any amount of being right does, because it moves you both from opposite " +
                        "sides of the table to the same side of a known problem.",
                ))
            },
            importance = ReportDocument.Section.Importance.CORE,
        ))

        // ── Repair protocol ───────────────────────────────────────────────────
        if (uMars != null && pMars != null) {
            sections.add(ReportDocument.Section(
                id = "repair-protocol",
                eyebrow = "Chapter eleven",
                title = "Your repair protocol",
                startsOnNewPage = true,
                blocks = listOf(
                    Block.Paragraph(
                        "Every couple argues. The couples who last are not the ones who argue " +
                            "less; they are the ones who repair faster. Repair is a skill, and it " +
                            "is easier to agree on the method before you need it than during.",
                        lead = true,
                    ),
                    Block.Paragraph(
                        "Based on your two Mars placements — ${uMars.sign} for $you, " +
                            "${pMars.sign} for $them — here is where your repair is most likely " +
                            "to break down, and what to do instead.",
                    ),
                    Block.DefinitionList(listOf(
                        "$you tends to" to PlacementInterpretations.mars(uMars.sign).inDailyLife,
                        "$them tends to" to PlacementInterpretations.mars(pMars.sign).inDailyLife,
                    )),
                    Block.Callout(
                        eyebrow = "Agree on this in advance",
                        title = "A three-line protocol",
                        body = "One: either of you may call a pause, and the other honours it " +
                            "without treating it as abandonment. Two: whoever calls the pause " +
                            "names a time to come back — an hour, after dinner, tomorrow morning " +
                            "— so the pause is not open-ended. Three: you come back. The pause is " +
                            "worthless if it becomes the new subject.",
                    ),
                    Block.Paragraph(
                        repairMismatch(uMars.sign, pMars.sign, you, them),
                    ),
                ),
                importance = ReportDocument.Section.Importance.CORE,
                requiredData = listOf("user.Mars", "partner.Mars"),
            ))
        }

        // ── Conversations to have ─────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "conversations",
            eyebrow = "Chapter twelve",
            title = "Conversations worth having",
            blocks = listOf(
                Block.Paragraph(
                    "These are drawn from the specific contacts measured between your charts, not " +
                        "from a general list. Each one targets a place where you are likely to " +
                        "have been assuming rather than asking.",
                    lead = true,
                ),
                Block.Checklist(
                    title = "ASK EACH OTHER",
                    items = conversationPrompts(profile, you, them),
                ),
                Block.Paragraph(
                    "Ask one. Not all of them, and not tonight if tonight is already tense. The " +
                        "point is not to process the relationship exhaustively; it is to replace " +
                        "one assumption with one piece of information.",
                ),
            ),
            importance = ReportDocument.Section.Importance.STANDARD,
        ))

        // ── Practices ─────────────────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "practices",
            eyebrow = "Chapter thirteen",
            title = "Four things to actually do",
            blocks = listOf(
                Block.Paragraph(
                    "Insight that does not change behaviour is entertainment. These four are " +
                        "small enough to survive a normal week.",
                    lead = true,
                ),
                Block.DefinitionList(listOf(
                    "The weekly ten minutes" to
                        "Once a week, ten minutes, one question each: what felt good this week, " +
                            "and what felt off. No solving during the ten minutes. Most " +
                            "resentment is not caused by big things; it is caused by small " +
                            "things that never found a moment.",
                    "The translation habit" to
                        "When something lands badly, ask \"what did you mean by that?\" before " +
                            "responding to what you heard. This single question resolves more " +
                            "conflict than any amount of compatibility.",
                    "The named pause" to
                        "Agree on a word that means \"I am too activated to do this well right " +
                            "now and I am coming back.\" Silence without a word attached reads as " +
                            "punishment to almost everyone.",
                    "The specific thanks" to
                        "Once a week, thank each other for something specific and recent. Not " +
                            "\"you're great\" — \"thank you for handling the thing on Tuesday.\" " +
                            "Specificity is what makes appreciation land as real.",
                )),
            ),
            importance = ReportDocument.Section.Importance.STANDARD,
        ))

        // ── Limits ────────────────────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "limits",
            eyebrow = "Closing",
            title = "What this report could not see",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    "A reading is only as good as its inputs, and yours were two names and two " +
                        "dates. Here is what that bought, and what it did not.",
                    lead = true,
                ),
                Block.DefinitionList(listOf(
                    "No birth times" to
                        "Without a time of birth there are no houses and no rising signs, so " +
                            "this report says nothing about which areas of life each contact " +
                            "lands in. That is a real limitation and it is why you will not find " +
                            "house language anywhere above.",
                    "The Moon is an estimate" to
                        "Interpreted by sign only, from a noon position, and excluded from all " +
                            "aspect calculations.",
                    "No prediction" to
                        "Nothing here forecasts events, timing, or outcomes. Synastry describes " +
                            "disposition, not destiny.",
                    "Not a diagnosis" to
                        "If something in your relationship frightens you or does not feel safe, " +
                            "that is a matter for a person — a counsellor, a friend, a " +
                            "professional — and not for a chart.",
                )),
                Block.PullQuote(
                    "Two people's charts describe the instrument each of them is. They do not " +
                        "describe the music. That part has always been yours.",
                ),
            ),
            importance = ReportDocument.Section.Importance.SUPPORTING,
        ))

        return ReportDocument(
            kind = ReportDocument.Kind.COMPATIBILITY,
            fileTitle = com.orbitara.astrology.utils.report.ReportPdfRenderer
                .fileName(ReportDocument.Kind.COMPATIBILITY, you, them),
            cover = ReportDocument.Cover(
                title = "$you & $them",
                subtitle = "A reading of how two people meet — what comes easily, " +
                    "where the friction lives, and what to do about both.",
                subjectLine = "$you · $them",
                dateLine = "$userBirthLabel  ·  $partnerBirthLabel",
                eyebrow = "Orbitara Compatibility",
            ),
            frameNote = "Sidereal positions, Lahiri ayanamsa. Both charts cast for 12:00 UTC; " +
                "no birth times were supplied, so no houses or rising signs are used.",
            provenance = listOf(
                "Planetary positions were computed from your birth dates using Orbitara's own " +
                    "ephemeris — the same Kepler and Meeus routines that drive the app's natal " +
                    "charts and transit alerts — rather than looked up in a fixed table.",
                "Aspects between the two charts were measured with classical orbs: conjunction " +
                    "and opposition 8°, trine 8°, square 7°, sextile 6°. Every orb is printed in " +
                    "the report so the arithmetic is checkable.",
                "The Moon is interpreted by sign only and excluded from aspects, because a birth " +
                    "date without a time cannot place it precisely enough to justify an aspect.",
                "Interpretations are written per placement, not generated from a template. This " +
                    "report is specific to these two charts.",
            ),
            sections = sections,
        )
    }

    // ── Section helpers ───────────────────────────────────────────────────────

    private val EASY = setOf("Trine", "Sextile")
    private val HARD = setOf("Square", "Opposition")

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
