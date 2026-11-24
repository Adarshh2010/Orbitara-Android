package com.orbitara.astrology.data.reports

import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPdfRenderer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * "Your 2027": the document.
 *
 * Layout, in the order a reader meets it:
 *
 *  1. Cover, with the engraving of their Sun sign.
 *  2. Your year at a glance (free preview). Where growth and patience sit in their chart this
 *     year, their turning points and their strongest months, all calculated.
 *  3. Your key dates (free preview). The personal dates of the year, each with what it means.
 *  4. Opening letter, three threads through the year, twelve month pages, four life areas,
 *     priorities with checkpoints, and a closing letter. Written by GPT-4o from the facts when
 *     the writing is available, otherwise from the warm template below, so a reader is never
 *     handed an empty page.
 *
 * Every date and sign on every page comes from [YearFacts]. The writing never adds one.
 */
object YearReportBuilder {

    /** Free preview: the cover plus these two sections. */
    const val FREE_PAGES = 3

    const val MIN_SECTIONS = 20

    fun availableData(): Set<String> = emptySet()

    fun build(facts: YearFacts, prose: YearProse?, birthLabel: String): ReportDocument {
        val c = facts.chart
        val you = facts.name.ifBlank { "You" }
        val sections = mutableListOf<ReportDocument.Section>()
        val sunKey = c.sun.sign.lowercase()

        // ── 2. At a glance (free) ────────────────────────────────────────────
        sections += ReportDocument.Section(
            id = "glance",
            eyebrow = "Your 2027 at a glance",
            title = glanceTitle(facts),
            plate = sunKey,
            blocks = buildList {
                add(Block.Paragraph(glanceLead(facts), lead = true))
                add(Block.DefinitionList(glanceRows(facts)))
                val (best, gentle) = rankMonths(facts)
                add(Block.Callout(
                    eyebrow = "Your strongest months",
                    title = best.joinToString(", ") { monthName(it) },
                    body = "These months carry the most support for you: more of the year's " +
                        "helpful contacts to your own chart land in them. Put the things that " +
                        "matter most here. Go more gently in " +
                        gentle.joinToString(" and ") { monthName(it) } + ".",
                ))
                add(Block.Paragraph(houseBasisNote(facts), italic = true))
            },
            importance = ReportDocument.Section.Importance.CORE,
        )

        // ── 3. Key dates (free) ──────────────────────────────────────────────
        sections += ReportDocument.Section(
            id = "key-dates",
            eyebrow = "Your 2027 at a glance",
            title = "The dates that are yours",
            startsOnNewPage = true,
            blocks = buildList {
                add(Block.Paragraph(
                    "Circle these. They are the days 2027 gets personal: when the year's slow " +
                        "planets meet your own chart, plus the eclipses and slow-down spells worth " +
                        "planning around.",
                    lead = true,
                ))
                val rows = keyDateRows(facts)
                if (rows.isNotEmpty()) {
                    add(Block.DataTable(header = "When" to "What it means for you", rows = rows))
                }
                if (facts.retrogrades.isNotEmpty()) {
                    add(Block.SubHeading("Slow-down spells"))
                    add(Block.DataTable(
                        header = null,
                        rows = facts.retrogrades.map { r ->
                            "${r.planet} retrograde" to "${range(r.from, r.to)}: ${retroAdvice(r.planet)}"
                        },
                    ))
                }
            },
            importance = ReportDocument.Section.Importance.CORE,
        )

        // ── 4. Opening letter ────────────────────────────────────────────────
        val opening = prose?.opening?.takeIf { it.size >= 2 } ?: templateOpening(facts)
        sections += ReportDocument.Section(
            id = "opening",
            eyebrow = "For $you",
            title = prose?.openingTitle?.ifBlank { null } ?: "The year ahead of you",
            startsOnNewPage = true,
            plate = "lyra",
            blocks = opening.mapIndexed { i, p -> Block.Paragraph(p, lead = i == 0) },
            importance = ReportDocument.Section.Importance.CORE,
        )

        // ── 5. Three threads ─────────────────────────────────────────────────
        val themes = prose?.themes?.filter { it.body.isNotBlank() }?.takeIf { it.size >= 2 } ?: templateThemes(facts)
        sections += ReportDocument.Section(
            id = "threads",
            eyebrow = "The shape of your year",
            title = "Three threads through your 2027",
            blocks = themes.flatMap { t -> listOf(Block.SubHeading(t.title), Block.Paragraph(t.body)) },
            importance = ReportDocument.Section.Importance.CORE,
        )

        // ── 6–17. Months ─────────────────────────────────────────────────────
        val repeated = repeatedMonthLines(prose)
        for (m in facts.months) sections += monthSection(facts, m, prose?.months?.getOrNull(m.month - 1), repeated)

        // ── 18–21. Life areas ────────────────────────────────────────────────
        val areas = listOf(
            Triple("love", "Love and the people close to you", prose?.love),
            Triple("work", "Work and direction", prose?.work),
            Triple("money", "Money and security", prose?.money),
            Triple("growth", "Who you are becoming", prose?.growth),
        )
        areas.forEachIndexed { i, (id, title, area) ->
            val body = area?.body?.ifBlank { null } ?: templateArea(facts, id)
            val moves = area?.moves?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() } ?: templateMoves(id)
            sections += ReportDocument.Section(
                id = "area-$id",
                eyebrow = "Your year, by area",
                title = title,
                startsOnNewPage = i == 0,
                plate = if (i == 0) "cygnus" else null,
                blocks = body.split("\n\n").filter { it.isNotBlank() }.map { Block.Paragraph(it.trim()) } +
                    Block.Checklist(title = "THREE MOVES", items = moves.take(3)),
                importance = ReportDocument.Section.Importance.STANDARD,
            )
        }

        // ── 22. Priorities and checkpoints ───────────────────────────────────
        val priorities = prose?.priorities?.filter { it.title.isNotBlank() }?.takeIf { it.size >= 2 } ?: templatePriorities(facts)
        sections += ReportDocument.Section(
            id = "priorities",
            eyebrow = "Keep it simple",
            title = "Three priorities, in order",
            startsOnNewPage = true,
            blocks = listOf(
                Block.DefinitionList(priorities.map { it.title to it.body }),
                Block.SubHeading("Four check-ins"),
                Block.DefinitionList(listOf(
                    "End of March" to "What has the year actually given you so far? Adjust the plan to what happened, not the other way round.",
                    "End of June" to "Is the thing you said mattered in January still getting your time? If not, decide which one to change.",
                    "End of September" to "Choose what to finish before the year closes, and what to let go of cleanly.",
                    "Mid-December" to "Write down three things that changed in you this year. Keep the page.",
                )),
            ),
            importance = ReportDocument.Section.Importance.CORE,
        )

        // ── 23. Letter ───────────────────────────────────────────────────────
        val letter = prose?.letter?.ifBlank { null } ?: templateLetter(facts)
        sections += ReportDocument.Section(
            id = "letter",
            eyebrow = "To close",
            title = "A letter for your year",
            startsOnNewPage = true,
            plate = "pegasus",
            blocks = letter.split("\n\n").filter { it.isNotBlank() }.map { Block.Paragraph(it.trim()) },
            importance = ReportDocument.Section.Importance.STANDARD,
        )

        val stats = buildList {
            add("Sun" to c.sun.sign)
            c.moon?.let { add("Moon" to it.sign) }
            c.rising?.let { add("Rising" to it.sign) }
            add("Year" to "2027")
        }

        return ReportDocument(
            kind = ReportDocument.Kind.YEAR_AHEAD,
            fileTitle = ReportPdfRenderer.fileName(ReportDocument.Kind.YEAR_AHEAD, you),
            cover = ReportDocument.Cover(
                title = "Your 2027",
                subtitle = "",
                subjectLine = you,
                dateLine = if (birthLabel.isNotBlank()) "Born $birthLabel" else "",
                eyebrow = "Orbitara · Year ahead",
                plates = listOf(sunKey),
                stats = stats,
            ),
            frameNote = "Every date and sign in this report was calculated from the real positions " +
                "of the planets; none was written by hand.",
            provenance = listOf(
                "Planet positions, sign changes, retrograde dates, New and Full Moons and eclipses " +
                    "were calculated by Orbitara's own ephemeris for 2027.",
                if (facts.houseBasis == "rising")
                    "Houses are counted from your rising sign, found from your birth time and place."
                else
                    "Houses are counted from your Sun sign (solar houses), the classical method " +
                        "for a chart read by sign.",
                if (prose != null)
                    "The writing was composed for you from those calculations. It never adds a date or a placement of its own."
                else
                    "This copy uses Orbitara's own text. Your personal writing will appear the next time you open the report online.",
            ),
            sections = sections,
        )
    }

    // ── Month page ───────────────────────────────────────────────────────────

    private fun monthSection(
        facts: YearFacts,
        m: MonthFacts,
        p: YearMonthProse?,
        repeated: Set<String>,
    ): ReportDocument.Section {
        val name = monthName(m.month)
        val plate = m.sunSigns.firstOrNull()?.lowercase()
        val subtitle = m.newMoon?.let { "New Moon in ${it.sign}, in your ${ordinal(it.house)} house of ${houseShort(it.house)}" }

        // Written lines are used only when they belong to this month. A line that recurs
        // word for word in another month says nothing about either, so it is dropped and the
        // month's own calculated line (or nothing) takes its place.
        fun own(text: String?): String? = text?.trim()?.ifBlank { null }?.takeUnless { it in repeated }

        return ReportDocument.Section(
            id = "month-${m.month.toString().padStart(2, '0')}",
            eyebrow = "$name 2027",
            title = own(p?.title) ?: templateMonthTitle(m),
            subtitle = subtitle,
            startsOnNewPage = true,
            plate = plate,
            blocks = buildList {
                val feel = own(p?.feel) ?: templateMonthFeel(m)
                feel.split("\n\n").filter { it.isNotBlank() }.forEachIndexed { i, para ->
                    add(Block.Paragraph(para.trim(), lead = i == 0))
                }
                val areas = listOf("love" to "Love", "work" to "Work", "money" to "Money", "wellbeing" to "Wellbeing")
                    .mapNotNull { (id, label) ->
                        val written = when (id) {
                            "love" -> p?.love
                            "work" -> p?.work
                            "money" -> p?.money
                            else -> p?.wellbeing
                        }
                        (own(written) ?: templateArea4(m, id))?.let { label to it }
                    }
                // The month's New Moon, as a labelled fact rather than a line under the title.
                val moonRow = m.newMoon?.let { listOf("New Moon" to "In ${it.sign}, your ${ordinal(it.house)} house of ${houseShort(it.house)}") }.orEmpty()
                if (areas.isNotEmpty() || moonRow.isNotEmpty()) add(Block.DefinitionList(moonRow + areas, marker = false))
                if (m.bestDays.isNotEmpty()) {
                    add(Block.SubHeading("Your best days"))
                    add(Block.DataTable(header = null, rows = m.bestDays.map { day(it.date) to it.label }))
                    own(p?.bestDaysNote)?.let { add(Block.Paragraph(it, italic = true)) }
                }
                if (m.careDays.isNotEmpty()) {
                    add(Block.SubHeading("Go gently on"))
                    add(Block.DataTable(header = null, rows = m.careDays.map { day(it.date) to it.label }))
                    own(p?.careDaysNote)?.let { add(Block.Paragraph(it, italic = true)) }
                }
                (own(p?.doThis) ?: templateDoThis(m))?.let {
                    add(Block.Callout(eyebrow = "This month", title = "One thing to do", body = it))
                }
                if (m.retrogradesActive.isNotEmpty()) {
                    add(Block.Paragraph(
                        "In the background: " + m.retrogradesActive.joinToString("; ") { r ->
                            "${r.planet} retrograde in ${r.sign} (${range(r.from, r.to)}), so ${retroAdvice(r.planet)}"
                        } + ".",
                        italic = true,
                    ))
                }
                own(p?.line)?.let { add(Block.PullQuote(it)) }
            },
            importance = ReportDocument.Section.Importance.CORE,
        )
    }

    /** Every written month line that appears in more than one month. */
    private fun repeatedMonthLines(prose: YearProse?): Set<String> {
        val months = prose?.months.orEmpty()
        val all = months.flatMap { p ->
            listOf(p.title, p.feel, p.love, p.work, p.money, p.wellbeing, p.bestDaysNote, p.careDaysNote, p.doThis, p.line)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
        return all.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
    }

    // ── Calculated summaries ─────────────────────────────────────────────────

    private fun glanceTitle(f: YearFacts): String {
        val jup = f.jupiter.lastOrNull { (it.from ?: LocalDate.MIN).year <= 2027 }
        return if (jup != null) "A year that opens up ${houseShort(jup.house)}" else "Your year, in one page"
    }

    private fun glanceLead(f: YearFacts): String {
        val you = f.name.ifBlank { "You" }
        val j = f.jupiter
        val s = f.saturn.firstOrNull()
        val jText = when (j.size) {
            0 -> ""
            1 -> "Jupiter, the planet of growth, spends 2027 in your ${ordinal(j[0].house)} house of ${houseLong(j[0].house)}."
            else -> "Jupiter, the planet of growth, starts the year in your ${ordinal(j[0].house)} house of ${houseLong(j[0].house)}" +
                (j[1].from?.let { ", then moves on ${day(it)} into your ${ordinal(j[1].house)} house of ${houseLong(j[1].house)}." } ?: ".")
        }
        val sText = s?.let {
            " Saturn, the planet of structure and long effort, works through your ${ordinal(it.house)} house of ${houseLong(it.house)}" +
                (if (f.saturn.size > 1) " for much of the year." else " all year.")
        } ?: ""
        return "$you, this is where 2027 meets your chart. $jText$sText Growth comes easily where Jupiter is; " +
            "Saturn's area rewards patience and steady work more than speed."
    }

    private fun glanceRows(f: YearFacts): List<Pair<String, String>> = buildList {
        f.jupiter.forEach { add("Where it opens up" to "${houseShort(it.house).replaceFirstChar { c -> c.uppercase() }} (${it.sign}, ${range(it.from, it.to, clipYear = true)})") }
        f.saturn.forEach { add("Where it asks for patience" to "${houseShort(it.house).replaceFirstChar { c -> c.uppercase() }} (${it.sign}, ${range(it.from, it.to, clipYear = true)})") }
        if (f.eclipses.isNotEmpty()) {
            add("Turning points" to f.eclipses.joinToString("; ") { "${day(it.date)}: ${houseShort(it.house)}" })
        }
    }

    /** The three best and two gentlest months, from the helpful and hard contacts to the reader's chart. */
    private fun rankMonths(f: YearFacts): Pair<List<Int>, List<Int>> {
        val score = f.months.associate { m ->
            val good = m.personal.count { it.tone == Tone.GOOD } + m.bestDays.size * 0.5
            val care = m.personal.count { it.tone == Tone.CARE } + m.careDays.size * 0.5
            val slow = f.yearHits.filter { it.date.monthValue == m.month }
                .sumOf { if (it.tone == Tone.GOOD) 2.0 else if (it.tone == Tone.CARE) -2.0 else 0.0 }
            m.month to (good - care + slow)
        }
        val ordered = score.entries.sortedByDescending { it.value }.map { it.key }
        return ordered.take(3).sorted() to ordered.takeLast(2).sorted()
    }

    private fun keyDateRows(f: YearFacts): List<Pair<String, String>> {
        val rows = mutableListOf<Pair<LocalDate, Pair<String, String>>>()
        f.yearHits.forEach { h -> rows += h.date to (day(h.date) to "${h.label}: ${hitMeaning(h)}") }
        f.eclipses.forEach { e ->
            rows += e.date to (day(e.date) to "${e.type.replaceFirstChar { it.uppercase() }} in ${e.sign}: a turning point for ${houseShort(e.house)}")
        }
        return rows.sortedBy { it.first }.map { it.second }.take(16)
    }

    private fun houseBasisNote(f: YearFacts): String =
        if (f.houseBasis == "rising") "Houses are counted from your rising sign, ${f.chart.rising?.sign}."
        else "Houses are counted from your Sun sign, ${f.chart.sun.sign}. Add your birth time in Profile to count them from your rising sign."

    // ── Template writing (used until the personal writing is ready) ──────────

    private fun templateOpening(f: YearFacts): List<String> {
        val you = f.name.ifBlank { "You" }
        val sun = f.chart.sun.sign
        return listOf(
            "$you, a year is not something that happens to you. It is weather you walk through, " +
                "and some weeks the wind is at your back. This report is about knowing which weeks those are.",
            "As a $sun, you tend to ${sunVerb(sun)}. 2027 asks you to keep that, and to add one thing: " +
                "patience with ${houseShort(f.saturn.firstOrNull()?.house ?: 10)}, where the year is slow on purpose.",
            "Read the month you are in. Glance at the next one near the end of each month. " +
                "Come back to the dates page when you are planning something that matters.",
        )
    }

    private fun templateThemes(f: YearFacts): List<TitledText> = buildList {
        f.jupiter.firstOrNull()?.let {
            add(TitledText("Room to grow in ${houseShort(it.house)}",
                "Jupiter brings opportunity and generosity wherever it goes. This year it moves through " +
                    "your ${ordinal(it.house)} house, the part of life about ${houseLong(it.house)}. Doors open " +
                    "here more easily than usual. Say yes to the good invitations and ask for more than you normally would."))
        }
        f.saturn.firstOrNull()?.let {
            add(TitledText("Slow, solid work in ${houseShort(it.house)}",
                "Saturn tests what is real. In your ${ordinal(it.house)} house it asks for steady effort in " +
                    "${houseLong(it.house)}. Progress here is quieter, but what you build lasts. Choose one " +
                    "commitment in this area and keep showing up for it."))
        }
        if (f.eclipses.isNotEmpty()) {
            val houses = f.eclipses.map { it.house }.distinct()
            add(TitledText("Turning points",
                "The year's eclipses fall in your " + houses.joinToString(" and ") { "${ordinal(it)} house of ${houseShort(it)}" } +
                    ". Eclipses tend to bring things to the surface that were already on their way. Expect " +
                    "clarity rather than drama, and let what has run its course go."))
        }
    }

    private fun templateMonthTitle(m: MonthFacts): String {
        val good = m.bestDays.size + m.personal.count { it.tone == Tone.GOOD }
        val care = m.careDays.size + m.personal.count { it.tone == Tone.CARE }
        val area = m.newMoon?.let { houseShort(it.house) } ?: "your own pace"
        return when {
            m.events.any { it.label.contains("eclipse", true) } -> "A turning point for $area"
            good >= care + 2 -> "A generous month for $area"
            care > good -> "A month to move carefully"
            else -> "A fresh start in $area"
        }
    }

    /**
     * The month's opening, built only from that month's lunations, its strongest personal
     * transits and the sky events that fall in it. Nothing here is the same in two months
     * unless the sky is.
     */
    private fun templateMonthFeel(m: MonthFacts): String {
        val nm = m.newMoon?.let {
            "The New Moon on ${day(it.date)} in ${it.sign} lands in your ${ordinal(it.house)} house, so this month's " +
                "fresh start is about ${houseLong(it.house)}."
        }
        val fm = m.fullMoon?.let {
            "The Full Moon on ${day(it.date)} in ${it.sign} brings ${houseShort(it.house)} to a head: something there " +
                "becomes clear, finished or ready to celebrate."
        }
        val first = listOfNotNull(nm, fm).joinToString(" ").ifBlank {
            "There is no New or Full Moon of note this month; the dates below carry it."
        }
        val second = buildList {
            m.personal.sortedBy { it.date }.take(2).forEach { h ->
                add("${day(h.date)}: ${h.label}. ${hitMeaning(h).replaceFirstChar { it.uppercase() }}.")
            }
            m.events.filter { it.label.contains("eclipse", true) || it.label.contains("enters", true) }
                .take(2)
                .forEach { add("${day(it.date)}: ${it.label}.") }
        }.joinToString(" ")
        return if (second.isBlank()) first else "$first\n\n$second"
    }

    /** One area's line for one month, or null when nothing in that month's sky bears on it. */
    private fun templateArea4(m: MonthFacts, area: String): String? {
        val lunations = listOfNotNull(m.newMoon, m.fullMoon)
        val houses = when (area) {
            "love" -> setOf(5, 7, 8)
            "work" -> setOf(6, 10)
            "money" -> setOf(2, 8)
            else -> setOf(1, 6, 12)
        }
        val lit = lunations.firstOrNull { it.house in houses }
        val planets = when (area) {
            "love" -> setOf("Venus")
            "work" -> setOf("Saturn", "Mars")
            "money" -> setOf("Jupiter", "Venus")
            else -> setOf("Mars")
        }
        val hit = m.personal.firstOrNull { it.transiting in planets }
        val retro = m.retrogradesActive.firstOrNull {
            when (area) {
                "love" -> it.planet == "Venus"
                "work" -> it.planet == "Mercury"
                "money" -> it.planet == "Venus" || it.planet == "Jupiter"
                else -> false
            }
        }
        val parts = buildList {
            lit?.let {
                val house = "your ${ordinal(it.house)} house of ${houseShort(it.house)}"
                add(
                    if (it.full) "The Full Moon on ${day(it.date)} brings $house to a head."
                    else "The New Moon on ${day(it.date)} starts a fresh chapter in $house."
                )
            }
            hit?.let { add("${day(it.date)}: ${it.label}, ${hitMeaning(it)}.") }
            retro?.let { add("${it.planet} is retrograde in ${it.sign}, so ${retroAdvice(it.planet)}.") }
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    private fun templateDoThis(m: MonthFacts): String? {
        val nm = m.newMoon
        val fm = m.fullMoon
        return when {
            nm != null && fm != null && fm.date.isAfter(nm.date) ->
                "Choose one thing you want from ${houseShort(nm.house)} at the New Moon on ${day(nm.date)}, and take " +
                    "the first step before the Full Moon on ${day(fm.date)}."
            nm != null -> "Choose one thing you want from ${houseShort(nm.house)} at the New Moon on ${day(nm.date)}, " +
                "and take the first step within the week."
            m.bestDays.isNotEmpty() -> m.bestDays.first().let {
                "Keep ${day(it.date)} (${it.label}) for the thing you most want to go well."
            }
            else -> null
        }
    }

    private fun templateArea(f: YearFacts, id: String): String {
        val j = f.jupiter.firstOrNull()?.house
        val s = f.saturn.firstOrNull()?.house
        return when (id) {
            "love" -> "Love this year follows the rhythm of your months more than any single date. " +
                "Look at the months where the New or Full Moon falls in your 5th, 7th or 8th house: those are " +
                "when feelings surface and conversations matter. " +
                (if (j == 7 || j == 5) "With Jupiter in your ${ordinal(j)} house, love has real room to grow this year. " else "") +
                "Whatever your situation, the year rewards honesty spoken kindly over hints and waiting."
            "work" -> "Your work year is shaped by Saturn in your ${ordinal(s ?: 10)} house: steady effort in " +
                "${houseLong(s ?: 10)} pays back more than bursts of activity. " +
                (if (j == 10 || j == 6) "Jupiter in your ${ordinal(j)} house adds real opportunity; say yes to it. " else "") +
                "Use your best days for asks, pitches and first meetings, and your gentle days for editing and preparation."
            "money" -> "Money this year is less about luck and more about decisions. Make them on your best days, " +
                "with the numbers in front of you. The retrograde spells are good for reviewing subscriptions, " +
                "contracts and budgets rather than signing new ones. Nothing here is financial advice."
            else -> "The deepest change of 2027 is quiet: learning to trust your own pace. Where Saturn sits, you " +
                "are building something that will hold. Where Jupiter sits, you are learning to receive. " +
                "By December you may notice that what once rattled you no longer does."
        }
    }

    private fun templateMoves(id: String): List<String> = when (id) {
        "love" -> listOf("Say the thing you have been rehearsing.", "Ask someone close what they need from you this year.", "Plan one unhurried day together each season.")
        "work" -> listOf("Choose one project to finish before anything new.", "Ask for the raise, the brief or the introduction on a best day.", "Protect two hours a week for work that builds your future.")
        "money" -> listOf("Look at the number you have been avoiding, once.", "Set one spending rule you will actually keep.", "Review contracts and subscriptions during a retrograde spell.")
        else -> listOf("Keep a one-line note at the end of each month.", "Let go of one habit that no longer fits.", "Notice what no longer rattles you, and thank yourself.")
    }

    private fun templatePriorities(f: YearFacts): List<TitledText> = listOf(
        TitledText("Grow where it is easy", "Jupiter's house, ${houseShort(f.jupiter.firstOrNull()?.house ?: 1)}, is where effort goes furthest this year. Put your hopes there first."),
        TitledText("Build where it is slow", "Saturn's house, ${houseShort(f.saturn.firstOrNull()?.house ?: 10)}, asks for patience. One steady commitment beats five eager ones."),
        TitledText("Use your dates", "Plan important asks and starts for your best days, and give your gentle days more room. It is simple, and it works."),
    )

    private fun templateLetter(f: YearFacts): String {
        val you = f.name.ifBlank { "you" }
        return "Dear $you,\n\nBy the time you reach December, 2027 will have asked a few things of you and " +
            "given you a few more. Some of it will arrive on the days in this report; most of it will arrive " +
            "because of how you chose to meet those days.\n\nBe generous where the year is generous, patient " +
            "where it is slow, and kind to yourself in between. That is the whole of it.\n\nWith you all year,\nOrbitara"
    }

    // ── Wording helpers ──────────────────────────────────────────────────────

    private fun hitMeaning(h: PersonalHit): String {
        val what = when (h.transiting) {
            "Jupiter" -> if (h.tone == Tone.CARE) "too much of a good thing; choose carefully" else "a door opens; say yes"
            "Saturn" -> if (h.tone == Tone.GOOD) "hard work starts paying off" else "a test of what is solid; go steady"
            "Venus" -> "warmth, affection and ease"
            "Mars" -> if (h.tone == Tone.GOOD) "drive and courage to act" else "heat and impatience; pause before reacting"
            else -> "visibility and vitality"
        }
        val where = when (h.natalPoint) {
            "Sun" -> "your sense of direction"
            "Moon" -> "your feelings and home life"
            "Venus" -> "love and what you value"
            "Rising" -> "how you show up"
            else -> "you"
        }
        return "$what, around $where"
    }

    private fun retroAdvice(planet: String): String = when (planet) {
        "Mercury" -> "double-check plans, messages and travel"
        "Venus" -> "revisit relationships and spending before new ones"
        "Mars" -> "finish before you start; tempers run short"
        "Jupiter" -> "growth turns inward; consolidate"
        "Saturn" -> "review your commitments"
        else -> "review rather than begin"
    }

    private fun sunVerb(sign: String): String = when (sign) {
        "Aries" -> "move first and think on the way"
        "Taurus" -> "build slowly and hold on to what is good"
        "Gemini" -> "follow your curiosity wherever it leads"
        "Cancer" -> "look after the people you love before yourself"
        "Leo" -> "lead with your heart and want to be seen"
        "Virgo" -> "notice what could be better, and fix it"
        "Libra" -> "look for balance and fairness in everything"
        "Scorpio" -> "go deep or not at all"
        "Sagittarius" -> "chase meaning and room to roam"
        "Capricorn" -> "play the long game and keep your word"
        "Aquarius" -> "think differently and stand for something"
        else -> "feel everything and imagine more"
    }

    fun houseShort(h: Int): String = when (h) {
        1 -> "yourself"; 2 -> "money"; 3 -> "conversations"; 4 -> "home and family"
        5 -> "romance and creativity"; 6 -> "daily work and health"; 7 -> "partnership"
        8 -> "intimacy and shared money"; 9 -> "travel and learning"; 10 -> "career"
        11 -> "friends and hopes"; else -> "rest and the inner life"
    }

    fun houseLong(h: Int): String = when (h) {
        1 -> "you: how you come across and how you begin things"
        2 -> "money, what you own and what you are worth to yourself"
        3 -> "conversations, siblings, neighbours and learning"
        4 -> "home, family and your roots"
        5 -> "romance, creativity, play and children"
        6 -> "daily work, routines and health habits"
        7 -> "partners and one-to-one relationships"
        8 -> "shared money, intimacy and deep change"
        9 -> "travel, study and big ideas"
        10 -> "career, reputation and public life"
        11 -> "friends, groups and hopes for the future"
        else -> "rest, solitude and the inner life"
    }

    fun ordinal(n: Int) = when {
        n % 100 in 11..13 -> "${n}th"
        n % 10 == 1 -> "${n}st"; n % 10 == 2 -> "${n}nd"; n % 10 == 3 -> "${n}rd"
        else -> "${n}th"
    }

    private val DAY_FMT = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)

    fun day(d: LocalDate): String = d.format(DAY_FMT)

    private fun range(from: LocalDate?, to: LocalDate?, clipYear: Boolean = false): String {
        val a = from?.takeUnless { clipYear && it.year < 2027 }?.let(::day) ?: if (clipYear) "January" else "before 2027"
        val b = to?.takeUnless { clipYear && it.year > 2027 }?.let(::day) ?: if (clipYear) "December" else "into 2028"
        return if (clipYear && from != null && from.year < 2027 && (to == null || to.year > 2027)) "all year" else "$a – $b"
    }

    fun monthName(m: Int): String = java.time.Month.of(m).getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH)
}
