package com.orbitara.astrology.data

import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Builds the "Your 2027" report as a structured [ReportDocument].
 *
 * ## What this replaces
 *
 * [YearForecast2027Data] carried its astronomy as literal strings, and its own documentation
 * called them "verified 2027 astronomical transits". Three were not:
 *
 *  - "Saturn in Aries Ingress / April 2027 – Ongoing" — sidereally Saturn enters Aries on
 *    2027-06-06, retrogrades back into Pisces on 2027-10-16, and does not settle until 2028.
 *    Tropically it entered Aries in early 2026. April 2027 is right in neither frame.
 *  - "Total Lunar Eclipse (Blood Moon) / February 20, 2027" — the Moon sits 0.95° from the
 *    ecliptic at that full moon. A total umbral eclipse needs under 0.47°. 2027 contains no
 *    total lunar eclipse at all.
 *
 * A forecast whose dates are wrong is not a forecast with a small defect; it is the one kind of
 * error a reader can catch unaided, and catching it retroactively discredits every page they
 * had believed. So every date in this document is computed at generation time by
 * [Transit2027Engine] from the app's own ephemeris. Where a boundary falls outside the scan
 * window, the report says the span continues rather than inventing an end.
 *
 * ## The monthly schema
 *
 * Each of the twelve months answers the same eleven questions — how it tends to feel, what it
 * is good for, where to put attention, relationships, work, personal life, what to watch, what
 * to avoid, one practical move, one reflection question, one line to remember. The repetition
 * is deliberate: a reader who returns to this document in August wants the August page to be
 * laid out exactly like the March page they have already learned to read.
 *
 * What varies month to month is sourced, not decorative — the Sun's sidereal sign, which
 * retrogrades are active, which stations and eclipses fall inside the month, and which
 * ingresses occur. A month with nothing in it is described as quiet, because that is what it is.
 */
object YearForecast2027DocumentBuilder {

    const val MIN_SECTIONS = 26

    private val MONTH_NAMES = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    private val DATE_FMT = DateTimeFormatter.ofPattern("d MMMM")

    fun availableData(sky: Transit2027Engine.Sky2027, natal: Map<String, CompatibilitySynastryEngine.PlanetPlacement>): Set<String> {
        val keys = mutableSetOf("transits.jupiter", "transits.saturn", "transits.mars", "transits.stations")
        if (sky.eclipses.isNotEmpty()) keys.add("transits.eclipses")
        if (sky.retrogrades.isNotEmpty()) keys.add("transits.retrogrades")
        for ((name, _) in natal) keys.add("natal.$name")
        return keys
    }

    fun build(
        name: String,
        birthLabel: String,
        natal: Map<String, CompatibilitySynastryEngine.PlanetPlacement>,
        sky: Transit2027Engine.Sky2027,
    ): ReportDocument {
        val sections = mutableListOf<ReportDocument.Section>()
        val sun = natal["Sun"]
        val moon = natal["Moon"]

        // ── 1. How to read this ───────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "how-to-read",
            eyebrow = "Before you start",
            title = "How to read this year",
            blocks = listOf(
                Block.Paragraph(
                    "This is not a list of things that will happen to you. Nothing in astrology " +
                        "can deliver that, and a document that pretends otherwise is either " +
                        "guessing or flattering you.",
                    lead = true,
                ),
                Block.Paragraph(
                    "What it is: a description of the year's weather, and of how that weather " +
                        "tends to interact with the particular chart you were born with. Weather " +
                        "does not decide what you do. It decides what will be easier and what " +
                        "will take more out of you — which is genuinely useful if you are " +
                        "choosing when to push and when to consolidate.",
                ),
                Block.Paragraph(
                    "Read the month you are in. Read the one ahead of it near the end of a month. " +
                        "Do not read all twelve in one sitting looking for the good ones; that " +
                        "turns a planning document into a lottery ticket.",
                ),
                Block.Callout(
                    eyebrow = "How the dates were made",
                    title = "Every date here was calculated, not copied",
                    body = "The ingresses, retrograde windows, stations and eclipses in this " +
                        "report were computed from planetary positions at generation time, in " +
                        "the sidereal Lahiri frame this app uses throughout. They will therefore " +
                        "differ by roughly one sign from a Western tropical almanac — that is a " +
                        "difference of reference frame, not an error. Where a span runs past the " +
                        "edge of the calculation window, the report says it continues rather " +
                        "than inventing an end date.",
                ),
            ),
            importance = ReportDocument.Section.Importance.CORE,
        ))

        // ── 2. The sky in 2027 ────────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "sky-2027",
            eyebrow = "The year's structure",
            title = "What is actually happening in 2027",
            startsOnNewPage = true,
            blocks = buildList {
                add(Block.Paragraph(
                    "Two planets set the tone of any year: Jupiter, which describes where things " +
                        "expand, and Saturn, which describes where they are tested and " +
                        "consolidated. Here is where each of them sits during 2027.",
                    lead = true,
                ))
                add(Block.SubHeading("Jupiter — where the year opens up"))
                add(Block.DataTable(
                    header = "Sign" to "Dates (sidereal)",
                    rows = sky.jupiter.map { w -> w.sign to windowLabel(w) },
                    monoValue = true,
                ))
                add(Block.Paragraph(jupiterNarrative(sky)))
                add(Block.SubHeading("Saturn — where the year asks for proof"))
                add(Block.DataTable(
                    header = "Sign" to "Dates (sidereal)",
                    rows = sky.saturn.map { w -> w.sign to windowLabel(w) },
                    monoValue = true,
                ))
                add(Block.Paragraph(saturnNarrative(sky)))
            },
            importance = ReportDocument.Section.Importance.CORE,
            requiredData = listOf("transits.jupiter", "transits.saturn"),
        ))

        // ── 3. Retrogrades ────────────────────────────────────────────────────
        if (sky.retrogrades.isNotEmpty()) {
            sections.add(ReportDocument.Section(
                id = "retrogrades",
                eyebrow = "The year's structure",
                title = "The retrograde windows",
                blocks = listOf(
                    Block.Paragraph(
                        "A retrograde is an apparent backward motion — a planet does not reverse, " +
                            "but from where we stand it looks that way as Earth overtakes it. " +
                            "Traditionally these are read as review periods rather than " +
                            "catastrophes, and that is the reading used here. Nothing on this " +
                            "list is a reason to postpone your life.",
                        lead = true,
                    ),
                    Block.DataTable(
                        header = "Planet" to "Window (sidereal)",
                        rows = sky.retrogrades.map { r ->
                            "${r.planet} in ${r.sign}" to
                                "${r.begins.format(DATE_FMT)} – ${r.ends?.format(DATE_FMT) ?: "continues past year end"}"
                        },
                        monoValue = true,
                    ),
                    Block.Paragraph(retrogradeNarrative(sky)),
                    Block.Callout(
                        eyebrow = "A calibration",
                        title = "What a retrograde is not",
                        body = "It is not a prohibition. People sign contracts, start jobs, move " +
                            "house and get married during Mercury retrograde constantly, and " +
                            "most of it works out. The practical value of knowing the window is " +
                            "smaller and more useful than superstition suggests: build in more " +
                            "checking time, confirm arrangements twice, and expect that the " +
                            "thing you thought was settled may need one more conversation.",
                    ),
                ),
                importance = ReportDocument.Section.Importance.STANDARD,
                requiredData = listOf("transits.retrogrades"),
            ))
        }

        // ── 4. Eclipses ───────────────────────────────────────────────────────
        if (sky.eclipses.isNotEmpty()) {
            sections.add(ReportDocument.Section(
                id = "eclipses",
                eyebrow = "The year's structure",
                title = "The eclipses",
                blocks = listOf(
                    Block.Paragraph(
                        "Eclipses are the year's punctuation — moments when something that has " +
                            "been building becomes visible. They are traditionally read as " +
                            "turning points, and they tend to be remembered in hindsight rather " +
                            "than felt on the day.",
                        lead = true,
                    ),
                    Block.DataTable(
                        header = "Date" to "Event",
                        rows = sky.eclipses.map { e -> e.date.format(DATE_FMT) to eclipseLabel(e) },
                        monoValue = true,
                    ),
                    Block.Paragraph(eclipseNarrative(sky)),
                    Block.Paragraph(
                        "Each eclipse above was classified from the Moon's computed distance from " +
                            "the ecliptic at that exact moment. Where that distance fell close " +
                            "enough to a boundary that the classification could not be trusted, " +
                            "the event is described as a significant lunation rather than given " +
                            "a type it may not have.",
                        italic = true,
                    ),
                ),
                importance = ReportDocument.Section.Importance.STANDARD,
                requiredData = listOf("transits.eclipses"),
            ))
        }

        // ── 5. Your year's shape ──────────────────────────────────────────────
        if (sun != null) {
            sections.add(ReportDocument.Section(
                id = "your-year",
                eyebrow = "Your chart, this year",
                title = "The shape of your 2027",
                startsOnNewPage = true,
                blocks = buildList {
                    add(Block.Paragraph(
                        "Your Sun is in ${sun.sign}, which is the part of you that does not " +
                            "reshape itself to suit circumstances. " +
                            PlacementInterpretations.sun(sun.sign).essence,
                        lead = true,
                    ))
                    add(Block.Paragraph(PlacementInterpretations.sun(sun.sign).inDailyLife))
                    add(Block.DefinitionList(listOf(
                        "What you need in any year" to PlacementInterpretations.sun(sun.sign).need,
                        "What helps" to PlacementInterpretations.sun(sun.sign).whatHelps,
                    )))
                    if (moon != null) {
                        add(Block.Paragraph(
                            "Your Moon is in ${moon.sign}, which governs recovery rather than " +
                                "drive. In a demanding stretch, this is the part of you that " +
                                "needs attending to first. " +
                                PlacementInterpretations.moon(moon.sign).need,
                        ))
                    }
                    add(Block.Paragraph(yearShapeNarrative(sky, sun.sign)))
                },
                importance = ReportDocument.Section.Importance.CORE,
                requiredData = listOf("natal.Sun"),
            ))
        }

        // ── 6-17. The twelve months ───────────────────────────────────────────
        for (m in 1..12) {
            sections.add(monthSection(m, sky, natal))
        }

        // ── 18. Growing into ──────────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "growing-into",
            eyebrow = "The arc of the year",
            title = "What you are growing into",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    growthNarrative(sky, sun?.sign),
                    lead = true,
                ),
                Block.Checklist(
                    title = "WORTH PRACTISING THIS YEAR",
                    items = growthPractices(sky, sun?.sign),
                ),
                Block.Paragraph(
                    "None of this arrives on a date. Growth of this kind is noticed in retrospect " +
                        "— you realise in November that something which would have rattled you " +
                        "in February no longer does.",
                ),
            ),
            importance = ReportDocument.Section.Importance.STANDARD,
        ))

        // ── 19. Leaving behind ────────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "leaving-behind",
            eyebrow = "The arc of the year",
            title = "What is ready to be put down",
            blocks = listOf(
                Block.Paragraph(
                    "Every year asks for something back. Saturn's position this year points at " +
                        "where effort has been going into something that has stopped returning " +
                        "it — a commitment kept out of habit, a standard you set for yourself at " +
                        "a time when it made sense.",
                    lead = true,
                ),
                Block.Paragraph(releaseNarrative(sky)),
                Block.Callout(
                    eyebrow = "A caution",
                    title = "Putting something down is not the same as quitting",
                    body = "The question worth asking is not \"should I stop?\" but \"is this " +
                        "still mine, or am I carrying it because I picked it up once?\" Those " +
                        "have different answers, and only one of them is about the thing itself.",
                ),
            ),
            importance = ReportDocument.Section.Importance.STANDARD,
        ))

        // ── 20-23. Life areas ─────────────────────────────────────────────────
        sections.add(lifeAreaSection(
            id = "relationships-2027",
            title = "Relationships this year",
            eyebrow = "Life areas",
            lead = "This section is about how you relate, not about who you will meet. No chart " +
                "predicts a person arriving, and any report that claims to is guessing with your " +
                "hope as collateral.",
            body = relationshipsNarrative(sky, natal),
            practices = listOf(
                "Say the thing you have been rehearsing. The rehearsal is the delay, not the preparation.",
                "Notice which relationships you maintain out of loyalty to who you used to be.",
                "Ask one person this year what they need from you. Do not guess it.",
            ),
            startsNew = true,
        ))

        sections.add(lifeAreaSection(
            id = "work-2027",
            title = "Work and direction",
            eyebrow = "Life areas",
            lead = "Work here means the thing you put your effort into, whether or not it pays.",
            body = workNarrative(sky, natal),
            practices = listOf(
                "Pick the one project that would matter most if finished, and protect time for it before anything else takes that time.",
                "Write down what you would need to see to call this year a success. Vague goals cannot be met.",
                "Ask for the thing — the raise, the brief, the introduction — in a month you feel steady rather than a month you feel desperate.",
            ),
        ))

        sections.add(lifeAreaSection(
            id = "money-2027",
            title = "Money and resources",
            eyebrow = "Life areas",
            lead = "This section is about your relationship with resources — how you decide, what " +
                "you avoid looking at — and not about what markets will do. Nothing here is " +
                "financial advice, and no chart forecasts returns.",
            body = moneyNarrative(sky),
            practices = listOf(
                "Look at the number you have been avoiding looking at. Once. The avoidance costs more than the number does.",
                "Decide one spending rule you will actually keep, rather than five you will not.",
                "Separate the decisions that are reversible from the ones that are not, and spend your caution on the second kind.",
            ),
        ))

        sections.add(lifeAreaSection(
            id = "energy-2027",
            title = "Energy and rhythm",
            eyebrow = "Life areas",
            lead = "This is about pacing and rhythm across the year — where your energy is likely " +
                "to be plentiful and where it may need protecting. It is not medical guidance, " +
                "makes no claims about your health, and is not a substitute for a doctor.",
            body = energyNarrative(sky),
            practices = listOf(
                "Identify your two heaviest months from the pages above and put less in them on purpose.",
                "Protect one hour a day that belongs to nobody else. This is the first thing to go and the most expensive to lose.",
                "Notice the difference between tired and depleted. The first wants rest; the second wants something to change.",
            ),
        ))

        // ── 24. Priorities ────────────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "priorities",
            eyebrow = "Practical",
            title = "Three priorities, in order",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    "A year with twelve priorities has none. These three are ordered, drawn from " +
                        "the year's actual structure, and deliberately few enough to remember " +
                        "without rereading this page.",
                    lead = true,
                ),
                Block.DefinitionList(priorities(sky, sun?.sign)),
                Block.Paragraph(
                    "If you do only the first of these, the year will have gone well.",
                    italic = true,
                ),
            ),
            importance = ReportDocument.Section.Importance.CORE,
        ))

        // ── 25. Quarterly checkpoints ─────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "checkpoints",
            eyebrow = "Practical",
            title = "Four checkpoints",
            blocks = listOf(
                Block.Paragraph(
                    "Put these four dates somewhere you will see them. Each is a twenty-minute " +
                        "review, not a reckoning.",
                    lead = true,
                ),
                Block.DefinitionList(listOf(
                    "End of March" to
                        "What did the first quarter actually produce, as opposed to what did you " +
                            "intend? Adjust the plan to the evidence rather than the reverse.",
                    "End of June" to
                        "Halfway. One question: is the thing you said mattered in January still " +
                            "getting your time? If not, either it did not matter or something " +
                            "needs moving.",
                    "End of September" to
                        "What is worth finishing before the year closes, and what is worth " +
                            "abandoning cleanly rather than carrying into next year out of guilt?",
                    "Mid-December" to
                        "Write down three things that changed. You will forget them otherwise, " +
                            "and the forgetting is why years feel like they contained less than " +
                            "they did.",
                )),
            ),
            importance = ReportDocument.Section.Importance.STANDARD,
        ))

        // ── 26. Pitfalls ──────────────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "pitfalls",
            eyebrow = "Practical",
            title = "What to watch for",
            blocks = listOf(
                Block.Paragraph(
                    "These are tendencies, not warnings. Each is drawn from the year's structure " +
                        "rather than from a general list of human failings.",
                    lead = true,
                ),
                Block.Checklist(items = pitfalls(sky, sun?.sign)),
                Block.Paragraph(
                    "Naming a tendency in advance is most of what it takes to catch it in the act. " +
                        "That is the entire practical value of a page like this.",
                ),
            ),
            importance = ReportDocument.Section.Importance.STANDARD,
        ))

        // ── 27. Limits ────────────────────────────────────────────────────────
        sections.add(ReportDocument.Section(
            id = "limits",
            eyebrow = "Closing",
            title = "What this report could not see",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    "Being clear about the limits is what makes the rest of it worth reading.",
                    lead = true,
                ),
                Block.DefinitionList(buildList {
                    add("No houses, no rising sign" to
                        "Every sign placement behind this report was cast for noon on your birth " +
                            "date, and this year-reading is built from sign placements alone. It " +
                            "uses no houses and no rising sign, so it cannot say which area of " +
                            "your life a given transit lands in. That is the single biggest " +
                            "thing a birth time and place would add — and it is where your natal " +
                            "report goes deeper.")
                    add("The Moon is approximate" to
                        "It moves about thirteen degrees a day, and the placements here were " +
                            "cast for noon, so its sign is an informed estimate rather than a " +
                            "certainty. If the emotional descriptions do not fit, this is the " +
                            "most likely reason.")
                    add("Sidereal frame" to
                        "All positions are sidereal on the Lahiri ayanamsa. A Western tropical " +
                            "almanac will give different dates for the same events — about one " +
                            "sign apart. Neither is wrong; they measure from different starting " +
                            "points.")
                    add("No events, no outcomes" to
                        "This report describes conditions and tendencies. It does not forecast " +
                            "events, and it makes no claims about health, employment, " +
                            "relationships, money, or any other outcome.")
                    if (sky.eclipses.any { !it.confident }) {
                        add("One or more eclipses are near a boundary" to
                            "Where the Moon's distance from the ecliptic fell too close to a " +
                                "classification limit for the calculation to be decisive, the " +
                                "event is described without naming a type.")
                    }
                }),
                Block.PullQuote(
                    "A forecast is a description of the weather, not a decision about what you " +
                        "do in it. The second part was always yours.",
                ),
            ),
            importance = ReportDocument.Section.Importance.SUPPORTING,
        ))

        return ReportDocument(
            kind = ReportDocument.Kind.YEAR_AHEAD,
            fileTitle = com.orbitara.astrology.utils.report.ReportPdfRenderer
                .fileName(ReportDocument.Kind.YEAR_AHEAD, name),
            cover = ReportDocument.Cover(
                title = "Your 2027",
                subtitle = "A month-by-month reading of the year ahead — what it is good for, " +
                    "where to put your attention, and what to leave alone.",
                subjectLine = name,
                dateLine = "Born $birthLabel",
                eyebrow = "Orbitara Year Ahead",
            ),
            frameNote = sky.ayanamsaNote,
            provenance = listOf(
                "Every date in this report — ingresses, retrograde windows, stations and " +
                    "eclipses — was computed at generation time from Orbitara's own ephemeris, " +
                    "the same routines behind the app's natal charts and transit alerts. None of " +
                    "it was copied from a table or written by hand.",
                "Eclipses were classified from the Moon's computed ecliptic latitude at the " +
                    "exact moment of each new and full moon. Events too close to a " +
                    "classification boundary to call are described without a type rather than " +
                    "assigned one.",
                "Positions are sidereal on the Lahiri ayanamsa, matching the rest of the app. " +
                    "Dates will differ from a Western tropical almanac by close to one sign.",
                "Your sign placements were cast for 12:00 UTC on your birth date. This " +
                    "year-reading uses no houses and no rising sign, so no part of it depends " +
                    "on a birth time.",
            ),
            sections = sections,
        )
    }

    // ── The monthly page ──────────────────────────────────────────────────────

    /**
     * One month, answering the same eleven questions as every other month.
     *
     * Everything that varies here is derived from [Transit2027Engine.transitsInMonth] plus the
     * Sun's computed sidereal sign for the month. A month with no stations, eclipses or
     * ingresses is described as structurally quiet rather than padded to match its neighbours —
     * an honest quiet month is more useful than twelve months of manufactured significance.
     */
    private fun monthSection(
        month: Int,
        sky: Transit2027Engine.Sky2027,
        natal: Map<String, CompatibilitySynastryEngine.PlanetPlacement>,
    ): ReportDocument.Section {
        val t = Transit2027Engine.transitsInMonth(sky, month)
        val label = MONTH_NAMES[month - 1]
        val solarSign = sunSignFor(month)
        val busy = t.stations.size + t.eclipses.size + t.ingresses.size
        val mercRetro = t.activeRetrogrades.any { it.planet == "Mercury" }

        val events = buildList {
            for (i in t.ingresses) {
                i.entered?.takeIf { it.monthValue == month }?.let {
                    add("${i.planet} enters ${i.sign} on ${it.format(DATE_FMT)}")
                }
            }
            for (s in t.stations) {
                add("${s.planet} turns ${if (s.retrograde) "retrograde" else "direct"} on " +
                    "${s.date.format(DATE_FMT)} at ${fmt(s.degreeInSign)}° ${s.sign}")
            }
            for (e in t.eclipses) {
                add("${eclipseLabel(e)} on ${e.date.format(DATE_FMT)}")
            }
        }

        return ReportDocument.Section(
            id = "month-${"%02d".format(month)}",
            eyebrow = "$label 2027",
            title = monthTitle(month, t, solarSign),
            subtitle = "Sun in $solarSign for most of the month",
            startsOnNewPage = true,
            blocks = buildList {
                add(Block.Paragraph(monthFeeling(month, t, solarSign), lead = true))

                if (events.isNotEmpty()) {
                    add(Block.Checklist(title = "WHAT THE SKY DOES THIS MONTH", items = events))
                } else {
                    add(Block.Paragraph(
                        "No ingresses, stations or eclipses fall in $label. Structurally this is " +
                            "one of the year's quieter months, which makes it good for the kind " +
                            "of work that needs uninterrupted attention rather than momentum.",
                        italic = true,
                    ))
                }

                if (t.activeRetrogrades.isNotEmpty()) {
                    add(Block.Paragraph(
                        "Running in the background: " + t.activeRetrogrades.joinToString("; ") {
                            "${it.planet} retrograde in ${it.sign}"
                        } + ".",
                        italic = true,
                    ))
                }

                add(Block.DefinitionList(listOf(
                    "Good for" to monthGoodFor(month, t, solarSign),
                    "Where to put your attention" to monthFocus(month, t, solarSign),
                    "Relationships" to monthRelationships(month, t, natal),
                    "Work" to monthWork(month, t, mercRetro),
                    "Personal life" to monthPersonal(month, t, solarSign),
                    "What to watch" to monthWatch(month, t, mercRetro),
                    "What to avoid" to monthAvoid(month, t, mercRetro),
                )))

                add(Block.Callout(
                    eyebrow = "One practical move",
                    title = monthMoveTitle(month, t),
                    body = monthMove(month, t, mercRetro),
                ))

                add(Block.Paragraph(
                    "Something to sit with: " + monthQuestion(month, t, solarSign),
                    italic = true,
                ))

                add(Block.PullQuote(monthLine(month, t, busy)))
            },
            importance = ReportDocument.Section.Importance.CORE,
            requiredData = listOf("transits.stations"),
        )
    }

    // ── Monthly field generators ──────────────────────────────────────────────
    //
    // Each reads the month's computed transits. The branches are genuinely different
    // situations — an eclipse month, a station month, a retrograde month, a quiet month —
    // rather than one sentence with the month name substituted in.

    private fun monthTitle(month: Int, t: Transit2027Engine.MonthTransits, solarSign: String): String = when {
        t.eclipses.isNotEmpty() -> "A month with a turning point in it"
        t.stations.any { it.retrograde } -> "A month that asks you to slow down"
        t.stations.any { !it.retrograde } -> "A month when something starts moving again"
        t.ingresses.isNotEmpty() -> "A month of changing ground"
        else -> "A quiet month, and what to do with it"
    }

    private fun monthFeeling(month: Int, t: Transit2027Engine.MonthTransits, solarSign: String): String {
        val name = MONTH_NAMES[month - 1]
        val base = when {
            t.eclipses.isNotEmpty() ->
                "$name carries an eclipse, and eclipse months tend to feel consequential in " +
                    "retrospect more than dramatic at the time. Something that has been building " +
                    "quietly becomes hard to keep ignoring."
            t.stations.count { it.retrograde } > 0 ->
                "$name contains a planet turning retrograde, which usually registers as a " +
                    "stalling sensation — plans that were moving need revisiting, and pushing " +
                    "harder is less effective than usual."
            t.stations.count { !it.retrograde } > 0 ->
                "$name contains a planet turning direct. Whatever has felt stuck in that area " +
                    "tends to loosen, though not instantly; the release is usually felt a few " +
                    "weeks after the date rather than on it."
            t.ingresses.isNotEmpty() ->
                "$name is a month of transition, with a planet changing sign. The texture of " +
                    "things shifts partway through rather than holding steady."
            else ->
                "$name is structurally quiet. Nothing in the sky forces your hand, which makes " +
                    "it one of the better months for deliberate work rather than reactive work."
        }
        return "$base With the Sun in $solarSign for most of the month, the general emphasis " +
            "falls on ${solarEmphasis(solarSign)}."
    }

    private fun solarEmphasis(sign: String): String = when (sign) {
        "Aries" -> "initiative and getting something off the ground"
        "Taurus" -> "consolidation, comfort, and what you actually own"
        "Gemini" -> "information, conversation, and keeping options open"
        "Cancer" -> "home, family, and what makes you feel safe"
        "Leo" -> "visibility, creative output, and being seen doing it"
        "Virgo" -> "craft, correction, and getting the details right"
        "Libra" -> "relationships, fairness, and negotiation"
        "Scorpio" -> "depth, privacy, and what you have not been saying"
        "Sagittarius" -> "perspective, travel, and questions larger than the week"
        "Capricorn" -> "structure, ambition, and the long timeline"
        "Aquarius" -> "independence, ideas, and the group you belong to"
        else -> "rest, imagination, and letting something be unresolved"
    }

    private fun monthGoodFor(month: Int, t: Transit2027Engine.MonthTransits, solarSign: String): String = when {
        t.activeRetrogrades.any { it.planet == "Mercury" } ->
            "Revisiting rather than launching. Editing, finishing, reconnecting, going back over " +
                "the thing you rushed. Work that involves review is favoured over work that " +
                "involves commitment."
        t.stations.any { !it.retrograde } ->
            "Restarting something you shelved. This is one of the better months of the year for " +
                "picking up an abandoned project, because the resistance that stopped it is easing."
        t.eclipses.isNotEmpty() ->
            "Honesty, mostly with yourself. Eclipse months are poor for forcing decisions and " +
                "good for noticing which way you have already been leaning."
        t.ingresses.isNotEmpty() ->
            "Adjusting your approach. The ground shifts this month, so flexibility pays better " +
                "than a plan defended past its usefulness."
        else ->
            "Sustained, unglamorous progress. A quiet month is where most real work actually " +
                "happens, and it is usually wasted waiting for a more significant one."
    }

    private fun monthFocus(month: Int, t: Transit2027Engine.MonthTransits, solarSign: String): String {
        val ing = t.ingresses.firstOrNull { it.entered?.monthValue == month }
        return when {
            ing != null && ing.planet == "Jupiter" ->
                "Jupiter changes sign this month, which shifts where the year's opportunity sits. " +
                    "Put your attention on what has just become easier rather than on what was " +
                    "working last quarter."
            ing != null && ing.planet == "Saturn" ->
                "Saturn changes sign this month. Where you have been putting effort is about to " +
                    "be tested differently — worth reviewing your commitments before the test " +
                    "arrives rather than during."
            t.eclipses.isNotEmpty() ->
                "On whatever you have been postponing a decision about. You do not need to decide " +
                    "this month, but you would benefit from admitting what you already know."
            else ->
                "On ${solarEmphasis(solarSign)} — and on one thing rather than several. Months " +
                    "with less structure to them reward focus and punish scatter."
        }
    }

    private fun monthRelationships(
        month: Int, t: Transit2027Engine.MonthTransits,
        natal: Map<String, CompatibilitySynastryEngine.PlanetPlacement>,
    ): String {
        val venus = natal["Venus"]?.sign
        val venusNote = venus?.let {
            " Your Venus in $it means you tend to " +
                PlacementInterpretations.venus(it).essence.removePrefix("You show love as ")
                    .replaceFirstChar { c -> c.lowercase() }.trimEnd('.') + "."
        } ?: ""
        val base = when {
            t.activeRetrogrades.any { it.planet == "Mercury" } ->
                "Misunderstandings are likelier this month than usual, and most of them will be " +
                    "about wording rather than substance. Ask what someone meant before " +
                    "responding to what you heard."
            t.eclipses.isNotEmpty() ->
                "Something unspoken in a close relationship tends to surface around an eclipse. " +
                    "It is usually not new — it is the thing both people have been avoiding " +
                    "naming."
            t.activeRetrogrades.any { it.planet == "Mars" } ->
                "Conflict runs cooler and slower this month. Frustration is likelier to be " +
                    "swallowed than expressed, which is worth watching because swallowed " +
                    "frustration does not stay swallowed."
            else ->
                "No particular pressure on relationships this month, which makes it a good time " +
                    "for the ordinary maintenance that gets skipped during busier stretches."
        }
        return base + venusNote
    }

    private fun monthWork(month: Int, t: Transit2027Engine.MonthTransits, mercRetro: Boolean): String = when {
        mercRetro ->
            "Double-check anything you sign, send, or schedule. Not because of superstition — " +
                "because this is a documented review window and the practical cost of one extra " +
                "read-through is near zero."
        t.stations.any { !it.retrograde && it.planet == "Mars" } ->
            "Momentum returns this month. If something at work has been stalled, this is when " +
                "pushing starts to produce movement again rather than resistance."
        t.stations.any { it.retrograde && it.planet == "Saturn" } ->
            "A structural review period begins. Worth auditing what you have committed to rather " +
                "than adding to it."
        t.eclipses.isNotEmpty() ->
            "Avoid making an irreversible career decision in the same week as the eclipse. Wait " +
                "two weeks and see whether the urgency was real."
        else ->
            "A steady month for work. Use it for the task you keep deferring because it needs a " +
                "long uninterrupted run at it."
    }

    private fun monthPersonal(month: Int, t: Transit2027Engine.MonthTransits, solarSign: String): String = when {
        t.eclipses.isNotEmpty() ->
            "Expect a slightly heightened month internally. Sleep, solitude and lower commitments " +
                "help more than analysis does."
        t.activeRetrogrades.size >= 2 ->
            "Two retrogrades overlap this month, which often feels like moving through water. " +
                "Reduce what you have promised rather than doubling your effort."
        else ->
            "A reasonable month for ${solarEmphasis(solarSign)} in your own life rather than " +
                "your work. The personal projects that get dropped are rarely dropped for lack " +
                "of time; they are dropped for lack of a decision."
    }

    private fun monthWatch(month: Int, t: Transit2027Engine.MonthTransits, mercRetro: Boolean): String = when {
        mercRetro -> "Assumed agreements. The thing you both think was settled may not have been."
        t.eclipses.isNotEmpty() -> "Acting on the first strong feeling. Eclipse-week certainty has a short shelf life."
        t.stations.any { it.retrograde } -> "Pushing harder against something that has stopped moving. The resistance is the information."
        t.ingresses.isNotEmpty() -> "Running last month's strategy in a month that has changed shape."
        else -> "Drift. Quiet months pass without incident and also without progress unless you decide otherwise."
    }

    private fun monthAvoid(month: Int, t: Transit2027Engine.MonthTransits, mercRetro: Boolean): String = when {
        mercRetro -> "Sending the important message in anger, unread, at speed. Write it; send it tomorrow."
        t.eclipses.isNotEmpty() -> "Ultimatums. Anything declared in an eclipse week tends to need walking back."
        t.activeRetrogrades.any { it.planet == "Mars" } -> "Letting a small irritation go unsaid for the fourth time."
        else -> "Filling the month with small obligations because nothing large is demanding attention."
    }

    private fun monthMoveTitle(month: Int, t: Transit2027Engine.MonthTransits): String = when {
        t.eclipses.isNotEmpty() -> "Do this in the week after, not before"
        t.stations.isNotEmpty() -> "Do this around the station date"
        else -> "Do this early in the month"
    }

    private fun monthMove(month: Int, t: Transit2027Engine.MonthTransits, mercRetro: Boolean): String = when {
        t.eclipses.isNotEmpty() ->
            "Write down, privately, what you think you already know and have not said. Do not " +
                "act on it this month. Read it again in four weeks and see whether it held. " +
                "Eclipse clarity is real about half the time, and the four weeks tell you which half."
        mercRetro ->
            "Pick one unfinished thing and finish it. Not a new thing — an old one. This is the " +
                "month that rewards that, and finishing something stalled changes how the rest " +
                "of the year feels more than starting something new would."
        t.stations.any { !it.retrograde } ->
            "Restart the specific thing you abandoned. Send the email, reopen the file, make the " +
                "call. The resistance that stopped it is lifting this month, and momentum is " +
                "easier to find now than it will be in six weeks."
        t.ingresses.isNotEmpty() ->
            "Review one commitment you made under different circumstances and decide, " +
                "deliberately, whether to keep it. The ground has moved; the commitment was " +
                "made on the old ground."
        else ->
            "Block three hours for the thing that genuinely matters and is never urgent. Quiet " +
                "months are the only ones where this is possible, and they are usually spent on " +
                "admin instead."
    }

    private fun monthQuestion(month: Int, t: Transit2027Engine.MonthTransits, solarSign: String): String = when {
        t.eclipses.isNotEmpty() -> "What do I already know that I have not admitted to myself?"
        t.activeRetrogrades.any { it.planet == "Mercury" } -> "Where have I assumed agreement instead of asking for it?"
        t.stations.any { !it.retrograde } -> "What did I stop doing, and was the reason still true?"
        t.ingresses.isNotEmpty() -> "What am I still doing because it worked a year ago?"
        else -> "If nothing external forced my hand this month, what would I choose to move?"
    }

    private fun monthLine(month: Int, t: Transit2027Engine.MonthTransits, busy: Int): String = when {
        t.eclipses.isNotEmpty() -> "What surfaces this month was already there. That is the useful part."
        t.activeRetrogrades.any { it.planet == "Mercury" } -> "Go back before you go forward. The month is built for it."
        t.stations.any { !it.retrograde } -> "The thing that stopped moving was not finished. It was waiting."
        busy == 0 -> "A quiet month is not an empty one. It is the only kind you get to direct."
        else -> "Change the approach, not the destination."
    }

    // ── Narrative helpers for the structural sections ─────────────────────────

    private fun windowLabel(w: Transit2027Engine.SignWindow): String {
        val from = w.entered?.format(DATE_FMT) ?: "from before the year"
        val to = w.leaves?.format(DATE_FMT) ?: "past year end"
        val retro = if (w.leavesRetrograde) " (leaves retrograde)" else ""
        return "$from – $to$retro"
    }

    private fun jupiterNarrative(sky: Transit2027Engine.Sky2027): String {
        val signs = sky.jupiter.map { it.sign }.distinct()
        return if (signs.size <= 1) {
            "Jupiter stays in ${signs.firstOrNull() ?: "one sign"} across the year, which makes " +
                "2027 a year of sustained emphasis rather than shifting opportunity. Where things " +
                "open up early tends to keep opening up."
        } else {
            "Jupiter moves through ${signs.joinToString(", then ")} during 2027. Each change " +
                "relocates where the year's easier openings are, which is worth knowing because " +
                "the strategy that worked in the first stretch is often the wrong one for the " +
                "next. Expansion is not constant; it moves, and it rewards people who move with it."
        }
    }

    private fun saturnNarrative(sky: Transit2027Engine.Sky2027): String {
        val moves = sky.saturn.count { it.entered != null }
        val retroExit = sky.saturn.any { it.leavesRetrograde }
        return buildString {
            append(
                if (moves == 0)
                    "Saturn holds one sign through 2027, which means the year's central test is a " +
                        "consistent one. That is easier than a moving target, provided you are " +
                        "honest about what is being tested."
                else
                    "Saturn changes sign during 2027, and that matters more than Jupiter's " +
                        "movement does, because Saturn marks where effort is required rather " +
                        "than where it is rewarded."
            )
            if (retroExit) {
                append(
                    " Note that Saturn leaves a sign while retrograde this year — it crosses the " +
                        "boundary, turns back, and returns later. Practically that means a theme " +
                        "you thought was finished comes back for a second pass. That is normal " +
                        "and it is not a failure; the second pass is usually where the thing " +
                        "actually gets learned."
                )
            }
        }
    }

    private fun retrogradeNarrative(sky: Transit2027Engine.Sky2027): String {
        val merc = sky.retrogrades.count { it.planet == "Mercury" }
        val others = sky.retrogrades.filterNot { it.planet == "Mercury" }.map { it.planet }.distinct()
        return buildString {
            append(
                if (merc > 0)
                    "Mercury turns retrograde $merc times in 2027 — the usual count for any year. " +
                        "These are the windows where communication, paperwork and travel " +
                        "arrangements benefit from a second look."
                else
                    "No Mercury retrograde falls inside the calculation window this year, which " +
                        "is unusual and worth double-checking against another source if you plan " +
                        "around them."
            )
            if (others.isNotEmpty()) {
                append(
                    " ${others.joinToString(" and ")} also " +
                        "${if (others.size == 1) "turns" else "turn"} retrograde during the year. " +
                        "Slower planets retrograding for months at a time are not events so much " +
                        "as seasons: they describe a long review of whatever that planet governs " +
                        "rather than a few awkward weeks."
                )
            }
        }
    }

    private fun eclipseLabel(e: Transit2027Engine.Eclipse): String {
        if (!e.confident) {
            return "Significant lunation near the nodes (type too close to a boundary to call)"
        }
        return when (e.kind) {
            Transit2027Engine.EclipseKind.SOLAR_CENTRAL -> "Central solar eclipse, Sun in ${e.sunSign}"
            Transit2027Engine.EclipseKind.SOLAR_PARTIAL -> "Partial solar eclipse, Sun in ${e.sunSign}"
            Transit2027Engine.EclipseKind.LUNAR_TOTAL -> "Total lunar eclipse, Moon in ${e.moonSign}"
            Transit2027Engine.EclipseKind.LUNAR_PARTIAL -> "Partial lunar eclipse, Moon in ${e.moonSign}"
            Transit2027Engine.EclipseKind.LUNAR_PENUMBRAL -> "Penumbral lunar eclipse, Moon in ${e.moonSign}"
        }
    }

    private fun eclipseNarrative(sky: Transit2027Engine.Sky2027): String {
        val solar = sky.eclipses.count { it.solar }
        val lunar = sky.eclipses.size - solar
        val hasTotalLunar = sky.eclipses.any { it.kind == Transit2027Engine.EclipseKind.LUNAR_TOTAL }
        return buildString {
            append("2027 contains $solar solar and $lunar lunar eclipse events by this " +
                "calculation. ")
            if (!hasTotalLunar && lunar > 0) {
                append(
                    "None of the lunar eclipses this year is total — the Moon does not pass close " +
                        "enough to the centre of Earth's shadow. If you see 2027 described " +
                        "elsewhere as containing a \"blood moon\", that description does not " +
                        "match the geometry. "
                )
            }
            append(
                "Eclipses are worth noting as markers rather than treating as deadlines. The " +
                    "useful practice is to look back two weeks either side of one and notice " +
                    "what shifted, rather than waiting on the day for something to happen."
            )
        }
    }

    private fun yearShapeNarrative(sky: Transit2027Engine.Sky2027, sunSign: String): String {
        val jupiterSigns = sky.jupiter.map { it.sign }.distinct()
        val saturnSigns = sky.saturn.map { it.sign }.distinct()
        val jupiterOnYou = jupiterSigns.contains(sunSign)
        val saturnOnYou = saturnSigns.contains(sunSign)
        return when {
            jupiterOnYou && saturnOnYou ->
                "Both Jupiter and Saturn touch your own sign during 2027, which is an unusual " +
                    "combination: opportunity and obligation arriving in the same territory. " +
                    "Years like this tend to be productive and tiring in equal measure, and the " +
                    "deciding factor is usually whether you protect your recovery rather than " +
                    "spending it on the opportunity."
            jupiterOnYou ->
                "Jupiter passes through your own sign during 2027. Traditionally this is read as " +
                    "one of the more favourable transits — a stretch where doors open with less " +
                    "pushing. The caveat worth knowing is that Jupiter expands whatever it finds, " +
                    "including habits you would rather not scale up."
            saturnOnYou ->
                "Saturn contacts your own sign during 2027. This is the transit with the worst " +
                    "reputation and the best long-term record: it is demanding, it removes what " +
                    "was not structurally sound, and people generally look back on it as the " +
                    "period they became more competent. It asks for patience rather than effort."
            else ->
                "Neither Jupiter nor Saturn occupies your own sign during 2027, which means the " +
                    "year's pressure and opportunity land in other areas of your life rather " +
                    "than on your sense of self. Practically, that tends to make for a steadier " +
                    "year — less internal upheaval, and more scope to work on something outside " +
                    "yourself."
        }
    }

    private fun growthNarrative(sky: Transit2027Engine.Sky2027, sunSign: String?): String {
        val jupiterEnd = sky.jupiter.lastOrNull()?.sign
        return "By the end of 2027 the part of you most likely to have developed is the part " +
            "that handles ${jupiterEnd?.let { growthDomain(it) } ?: "unfamiliar territory"}. " +
            "Growth in a year is rarely the thing you set out to improve; it is usually a " +
            "by-product of whatever you were forced to keep doing. Pay attention to the skill " +
            "you are building by accident."
    }

    private fun growthDomain(sign: String): String = when (sign) {
        "Aries" -> "starting without a guarantee"
        "Taurus" -> "holding steady while other people panic"
        "Gemini" -> "taking in more information without losing the thread"
        "Cancer" -> "letting people close enough to help"
        "Leo" -> "being visible without needing the reassurance"
        "Virgo" -> "doing careful work without punishing yourself for the errors"
        "Libra" -> "staying in a difficult conversation"
        "Scorpio" -> "saying the true thing while it is still a question"
        "Sagittarius" -> "committing to one direction long enough to get somewhere"
        "Capricorn" -> "carrying responsibility without carrying it alone"
        "Aquarius" -> "belonging to something without losing yourself in it"
        else -> "rest without guilt"
    }

    private fun growthPractices(sky: Transit2027Engine.Sky2027, sunSign: String?): List<String> = buildList {
        add("Say the difficult thing while it is still small. Almost every large conflict this " +
            "year will be a small one that was left alone.")
        if (sky.retrogrades.any { it.planet == "Mercury" }) {
            add("Use the review windows deliberately rather than resenting them. Three times this " +
                "year the sky is set up for finishing rather than starting.")
        }
        if (sky.saturn.any { it.leavesRetrograde }) {
            add("Expect one theme to come back for a second pass. Treat the return as the real " +
                "attempt rather than as evidence you failed the first.")
        }
        add("Keep a record. Three lines a month is enough, and in December it will be the only " +
            "reason the year does not feel like it vanished.")
        sunSign?.let { add(PlacementInterpretations.sun(it).whatHelps) }
    }

    private fun releaseNarrative(sky: Transit2027Engine.Sky2027): String {
        val saturnSign = sky.saturn.firstOrNull()?.sign
        return "Saturn's position this year points toward " +
            (saturnSign?.let { releaseDomain(it) } ?: "commitments that have outlasted their reason") +
            ". The pattern to watch for is effort that continues on momentum — something you " +
            "keep up because stopping would require a conversation, or because you would have " +
            "to admit it is not working. Saturn does not usually take things away " +
            "dramatically; it makes the cost of continuing visible until you choose."
    }

    private fun releaseDomain(sign: String): String = when (sign) {
        "Aries" -> "impulses you follow out of habit rather than desire"
        "Taurus" -> "comforts that have quietly become constraints"
        "Gemini" -> "commitments you said yes to because saying no felt awkward"
        "Cancer" -> "a caretaking role nobody asked you to keep"
        "Leo" -> "an image of yourself you are maintaining for an audience that moved on"
        "Virgo" -> "standards you hold yourself to that you would never impose on anyone else"
        "Libra" -> "keeping the peace at your own expense"
        "Scorpio" -> "a grievance you have been holding privately rather than raising"
        "Sagittarius" -> "an escape route you keep open so you never have to fully arrive"
        "Capricorn" -> "responsibility you took on temporarily and never handed back"
        "Aquarius" -> "distance you keep out of habit rather than preference"
        else -> "a story about yourself that stopped being true some time ago"
    }

    private fun relationshipsNarrative(
        sky: Transit2027Engine.Sky2027,
        natal: Map<String, CompatibilitySynastryEngine.PlanetPlacement>,
    ): String {
        val venus = natal["Venus"]?.sign
        val eclipseCount = sky.eclipses.size
        return buildString {
            venus?.let {
                val r = PlacementInterpretations.venus(it)
                append("Your Venus is in $it. ${r.essence} ${r.inDailyLife} ${r.whatHelps} ")
            }
            append(
                "Across 2027 the months to pay most attention to relationally are the eclipse " +
                    "months — there ${if (eclipseCount == 1) "is one" else "are $eclipseCount"} " +
                    "this year — because that is when unspoken things tend to surface. Nothing " +
                    "about that is a forecast of trouble. Most of what surfaces at an eclipse " +
                    "was already known by both people and simply had no moment."
            )
        }
    }

    private fun workNarrative(
        sky: Transit2027Engine.Sky2027,
        natal: Map<String, CompatibilitySynastryEngine.PlanetPlacement>,
    ): String {
        val mars = natal["Mars"]?.sign
        val marsRetro = sky.retrogrades.firstOrNull { it.planet == "Mars" }
        return buildString {
            mars?.let {
                append("Your Mars is in $it, which describes how you push. " +
                    "${PlacementInterpretations.mars(it).inDailyLife} ")
            }
            if (marsRetro != null) {
                append(
                    "Mars is retrograde from ${marsRetro.begins.format(DATE_FMT)}" +
                        (marsRetro.ends?.let { " until ${it.format(DATE_FMT)}" } ?: "") +
                        ", which is the year's clearest low-drive window. Forcing things through " +
                        "that stretch costs more than it returns; it is better used for " +
                        "preparation than for launches. "
                )
            }
            append(
                "The broader point about work in any year: the months that feel productive and " +
                    "the months that are productive are often different. Quiet months are where " +
                    "the unglamorous groundwork gets laid, and they rarely feel like progress " +
                    "while you are in them."
            )
        }
    }

    private fun moneyNarrative(sky: Transit2027Engine.Sky2027): String {
        val mercWindows = sky.retrogrades.filter { it.planet == "Mercury" }
        return buildString {
            append(
                "There is no chart reading that forecasts income, and this section does not " +
                    "attempt one. What a year's structure can usefully describe is when your own " +
                    "decision-making is likelier to be rushed. "
            )
            if (mercWindows.isNotEmpty()) {
                append(
                    "The Mercury review windows this year — " +
                        mercWindows.joinToString("; ") {
                            "${it.begins.format(DATE_FMT)} to ${it.ends?.format(DATE_FMT) ?: "year end"}"
                        } +
                        " — are reasonable periods to re-read contracts, check renewal dates, and " +
                        "postpone anything that can wait a fortnight without cost. "
                )
            }
            append(
                "That is a habit recommendation, not a prediction, and it would be sound advice " +
                    "in any year. Decisions about money should rest on your own circumstances " +
                    "and, where the stakes warrant it, on a qualified professional rather than " +
                    "on a chart."
            )
        }
    }

    private fun energyNarrative(sky: Transit2027Engine.Sky2027): String {
        val heavy = (1..12).filter { m ->
            val t = Transit2027Engine.transitsInMonth(sky, m)
            t.eclipses.isNotEmpty() || t.activeRetrogrades.size >= 2
        }.map { MONTH_NAMES[it - 1] }
        return buildString {
            append(
                "Energy across a year is not evenly distributed, and planning as though it is is " +
                    "how people arrive at December depleted. "
            )
            if (heavy.isNotEmpty()) {
                append(
                    "By this year's structure, the months carrying the most at once are " +
                        "${heavy.joinToString(", ")}. That does not mean they will be difficult — " +
                        "it means they have more in them, and are the ones worth not " +
                        "over-committing. "
                )
            }
            append(
                "The rest of the year is comparatively open. Nothing here describes your health, " +
                    "and nothing here should be weighed against medical advice: if something " +
                    "about how you feel concerns you, that is a question for a doctor and not " +
                    "for a forecast."
            )
        }
    }

    private fun priorities(sky: Transit2027Engine.Sky2027, sunSign: String?): List<Pair<String, String>> {
        val out = mutableListOf<Pair<String, String>>()
        val jupiterFirst = sky.jupiter.firstOrNull()?.sign
        out.add(
            "First — finish one thing" to
                "Pick the single unfinished thing whose completion would change how the rest of " +
                    "the year feels, and finish it before starting anything new. Most years are " +
                    "lost to accumulation rather than to any particular failure."
        )
        out.add(
            "Second — use the review windows" to
                (if (sky.retrogrades.any { it.planet == "Mercury" })
                    "Three times this year the sky is structurally suited to going back over " +
                        "things rather than pushing forward. Put the editing, the tidying and " +
                        "the reconnecting in those windows instead of resenting them."
                else
                    "Set your own review points if the year does not supply them. A quarter " +
                        "without a look back is a quarter you cannot learn from.")
        )
        out.add(
            "Third — protect the quiet months" to
                "The structurally quiet months in the pages above are the only time you get to " +
                    "choose what to work on. They fill up with other people's priorities unless " +
                    "you claim them first" +
                    (jupiterFirst?.let { ", which is where ${growthDomain(it)} actually gets practised." } ?: ".")
        )
        return out
    }

    private fun pitfalls(sky: Transit2027Engine.Sky2027, sunSign: String?): List<String> = buildList {
        if (sky.eclipses.isNotEmpty()) {
            add("Treating eclipse-week certainty as permanent. Write the decision down, wait a " +
                "fortnight, read it again.")
        }
        if (sky.retrogrades.any { it.planet == "Mercury" }) {
            add("Fighting the review windows instead of using them. Three stretches this year are " +
                "built for finishing; spending them launching things is working against the grain.")
        }
        if (sky.saturn.any { it.leavesRetrograde }) {
            add("Reading a returning theme as failure. Saturn crossing back is a second pass, not " +
                "a verdict.")
        }
        add("Planning the year as though energy were flat. Look at which months carry the most " +
            "and commit less in those.")
        add("Reading twelve months at once looking for good news. It turns a planning document " +
            "into a horoscope, which is a worse use of it.")
        sunSign?.let { add(PlacementInterpretations.sun(it).whatHelps) }
    }

    private fun lifeAreaSection(
        id: String,
        title: String,
        eyebrow: String,
        lead: String,
        body: String,
        practices: List<String>,
        startsNew: Boolean = false,
    ): ReportDocument.Section = ReportDocument.Section(
        id = id,
        eyebrow = eyebrow,
        title = title,
        startsOnNewPage = startsNew,
        blocks = listOf(
            Block.Paragraph(lead, lead = true),
            Block.Paragraph(body),
            Block.Checklist(title = "THINGS TO ACTUALLY DO", items = practices),
        ),
        importance = ReportDocument.Section.Importance.STANDARD,
    )

    // ── Small utilities ───────────────────────────────────────────────────────

    /**
     * The Sun's sidereal sign at mid-month, computed rather than assumed.
     *
     * Tropical month/sign mappings are the usual shortcut here and would be wrong by roughly a
     * whole sign in this frame — the exact error that made the old forecast's dates
     * indefensible. Mid-month is used because the Sun changes sidereal sign around the middle
     * of a calendar month, so the 15th is the most representative single sample.
     */
    private fun sunSignFor(month: Int): String {
        val jd = CompatibilitySynastryEngine.computeJulianDay(Transit2027Engine.YEAR, month, 15)
        val sun = PlanetaryTransitEngine.currentPositions(jd).firstOrNull { it.name == "Sun" }
        return sun?.rashiName ?: "Capricorn"
    }

    private fun fmt(v: Double): String = String.format("%.1f", v)
}
