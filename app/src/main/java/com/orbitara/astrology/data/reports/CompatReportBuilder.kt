package com.orbitara.astrology.data.reports

import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPdfRenderer

/**
 * The compatibility report: the document.
 *
 *  1. Cover, with both Sun-sign engravings facing each other and the score.
 *  2. You two at a glance (free preview): the score and what it measures, and both charts
 *     side by side.
 *  3. Where it flows, where it rubs (free preview): the strongest real contacts between the
 *     two charts, in plain words.
 *  4. Opening letter, then chapters on attraction, feelings, talking, love, friction and
 *     repair, the long run, things to do together, questions, and a closing letter. Written
 *     by GPT-4o from the calculated contacts, or from the template below until that writing
 *     is available.
 */
object CompatReportBuilder {

    const val FREE_PAGES = 3
    const val MIN_SECTIONS = 11

    fun availableData(): Set<String> = emptySet()

    fun build(f: CompatFacts, prose: CompatProse?): ReportDocument {
        val you = f.user.name.ifBlank { "You" }
        val them = f.partner.name.ifBlank { "your partner" }
        val pair = "$you & ${f.partner.name.ifBlank { "Partner" }}"
        val uSun = f.user.sun.sign
        val pSun = f.partner.sun.sign
        val sections = mutableListOf<ReportDocument.Section>()

        // ── 2. At a glance (free) ────────────────────────────────────────────
        sections += ReportDocument.Section(
            id = "glance",
            eyebrow = "You two at a glance",
            title = "$uSun and $pSun",
            subtitle = "${f.score} out of 100 · ${f.verdict}",
            plate = uSun.lowercase(),
            blocks = buildList {
                add(Block.Paragraph(glanceLead(f, you, them), lead = true))
                add(Block.DataTable(header = "" to "$you · $them", rows = placementRows(f)))
                add(Block.Paragraph(elementLine(f), italic = true))
                add(Block.Paragraph(
                    "The score compares your two Sun signs: the angle between them, their elements and " +
                        "their rhythms. It is the same number the app shows. The chapters that follow go " +
                        "further, into the contacts between all of your planets.",
                    italic = true,
                ))
            },
            importance = ReportDocument.Section.Importance.CORE,
        )

        // ── 3. Flows and rubs (free) ─────────────────────────────────────────
        val good = f.aspects.filter { it.tone == Tone.GOOD }.take(4)
        val care = f.aspects.filter { it.tone == Tone.CARE }.take(3)
        sections += ReportDocument.Section(
            id = "flows",
            eyebrow = "You two at a glance",
            title = "Where it flows, where it rubs",
            startsOnNewPage = true,
            blocks = buildList {
                add(Block.Paragraph(
                    "Every relationship has places where things come easily and places that take more " +
                        "care. These are yours, taken from where your planets sit against each other.",
                    lead = true,
                ))
                if (good.isNotEmpty()) add(Block.Checklist(title = "WHERE IT FLOWS", items = good.map { aspectLine(it, you, them) }))
                if (care.isNotEmpty()) add(Block.Checklist(title = "WHERE IT RUBS", items = care.map { aspectLine(it, you, them) }))
                if (good.isEmpty() && care.isEmpty()) add(Block.Paragraph(
                    "Your charts make few close contacts, which usually means an easy, low-drama bond " +
                        "that grows through shared time rather than instant sparks.",
                ))
            },
            importance = ReportDocument.Section.Importance.CORE,
        )

        // ── 4. Opening ───────────────────────────────────────────────────────
        val opening = prose?.opening?.takeIf { it.size >= 2 } ?: templateOpening(f, you, them)
        sections += ReportDocument.Section(
            id = "opening",
            eyebrow = "For $pair",
            title = prose?.openingTitle?.ifBlank { null } ?: "The story of you two",
            startsOnNewPage = true,
            plate = "lyra",
            blocks = opening.mapIndexed { i, p -> Block.Paragraph(p, lead = i == 0) },
            importance = ReportDocument.Section.Importance.CORE,
        )

        // ── 5–11. Chapters ───────────────────────────────────────────────────
        val chapters = listOf(
            Chapter("attraction", "What draws you together", "attraction", prose?.attraction, "TRY THIS", "cygnus"),
            Chapter("feelings", "How you feel", "feelings", prose?.feelings, "TRY THIS", null),
            Chapter("talking", "How you talk", "talking", prose?.talking, "TRY THIS", null),
            Chapter("love", "How you each show love", "love", prose?.love, "TRY THIS", "dove"),
            Chapter("friction", "Where you clash, and how to repair", "friction", prose?.friction, "HOW TO REPAIR", null),
            Chapter("long-run", "The long run", "long run", prose?.longRun, "TRY THIS", "pegasus"),
            Chapter("together", "Made for you two", "together", prose?.together, "IDEAS FOR YOU TWO", "dolphin"),
        )
        for (ch in chapters) {
            val body = ch.prose?.body?.ifBlank { null } ?: templateChapter(f, ch.theme, you, them)
            val extras = ch.prose?.extras?.filter { it.isNotBlank() }?.takeIf { it.isNotEmpty() } ?: templateExtras(f, ch.theme)
            val facts = f.aspects.filter { it.theme == ch.theme }.take(3)
            sections += ReportDocument.Section(
                id = ch.id,
                eyebrow = "$you & $them",
                title = ch.prose?.title?.ifBlank { null } ?: ch.title,
                subtitle = facts.takeIf { it.isNotEmpty() }?.joinToString(" · ") { contactName(it) },
                startsOnNewPage = true,
                plate = ch.plate,
                blocks = body.split("\n\n").filter { it.isNotBlank() }.mapIndexed { i, p -> Block.Paragraph(p.trim(), lead = i == 0) } +
                    Block.Checklist(title = ch.extrasTitle, items = extras),
                importance = ReportDocument.Section.Importance.CORE,
            )
        }

        // ── 12. Questions ────────────────────────────────────────────────────
        val questions = prose?.questions?.filter { it.isNotBlank() }?.takeIf { it.size >= 3 } ?: templateQuestions()
        sections += ReportDocument.Section(
            id = "questions",
            eyebrow = "For a quiet evening",
            title = "Questions to ask each other",
            startsOnNewPage = true,
            blocks = listOf(
                Block.Paragraph(
                    "Take turns. Answer honestly, listen without fixing, and don't rush to the next one.",
                    lead = true,
                ),
                Block.Checklist(items = questions),
            ),
            importance = ReportDocument.Section.Importance.STANDARD,
        )

        // ── 13. Letter ───────────────────────────────────────────────────────
        val letter = prose?.letter?.ifBlank { null } ?: templateLetter(you, them)
        sections += ReportDocument.Section(
            id = "letter",
            eyebrow = "To close",
            title = "A letter to you both",
            plate = pSun.lowercase(),
            blocks = letter.split("\n\n").filter { it.isNotBlank() }.map { Block.Paragraph(it.trim()) } +
                Block.PullQuote("Two charts are a starting point. What you build between them is yours."),
            importance = ReportDocument.Section.Importance.STANDARD,
        )

        return ReportDocument(
            kind = ReportDocument.Kind.COMPATIBILITY,
            fileTitle = ReportPdfRenderer.fileName(ReportDocument.Kind.COMPATIBILITY, f.user.name, f.partner.name),
            cover = ReportDocument.Cover(
                title = pair,
                subtitle = "How you two fit, where it comes easily, and how to make the rest easier.",
                subjectLine = pair,
                dateLine = "${f.user.sun.sign} and ${f.partner.sun.sign}",
                eyebrow = "Orbitara · Compatibility",
                plates = listOf(uSun.lowercase(), pSun.lowercase()),
                stats = listOf(you to uSun, f.partner.name.ifBlank { "Partner" } to pSun, "Score" to "${f.score} / 100"),
            ),
            frameNote = "Western (tropical) zodiac. Planet positions were calculated for each birth " +
                "date; contacts between the two charts were measured, not guessed.",
            provenance = listOf(
                "Both charts were calculated by Orbitara's ephemeris from the two birth dates, in the Western zodiac.",
                "Without birth times, positions are taken at midday. The Moon moves about 13 degrees a day, so a Moon " +
                    "sign is only named where it could not have changed sign during the birth day.",
                "The score is the same Sun-sign score the app shows. Contacts between the charts use standard orbs.",
                if (prose != null) "The writing was composed for you two from those contacts. It never adds a placement of its own."
                else "This copy uses Orbitara's own text. Your personal writing will appear the next time you open the report online.",
            ),
            sections = sections,
        )
    }

    private data class Chapter(
        val id: String,
        val title: String,
        val theme: String,
        val prose: ChapterProse?,
        val extrasTitle: String,
        val plate: String?,
    )

    // ── Calculated pieces ────────────────────────────────────────────────────

    private fun placementRows(f: CompatFacts): List<Pair<String, String>> =
        listOf("Sun", "Moon", "Mercury", "Venus", "Mars").mapNotNull { body ->
            val a = if (body == "Moon") f.user.moon?.sign else f.user.placements[body]?.sign
            val b = if (body == "Moon") f.partner.moon?.sign else f.partner.placements[body]?.sign
            if (a == null && b == null) null else body to "${a ?: "unknown"} · ${b ?: "unknown"}"
        }

    private fun elementLine(f: CompatFacts): String {
        val sorted = f.elements.entries.sortedByDescending { it.value }
        val top = sorted.firstOrNull()?.key ?: return ""
        val low = sorted.lastOrNull()?.takeIf { it.value <= 1 }?.key
        return "Together you lean $top: ${elementGift(top)}." +
            (low?.let { " There is little $it between you, so ${elementGap(it)}." } ?: "")
    }

    private fun glanceLead(f: CompatFacts, you: String, them: String): String =
        "$you, you are a ${f.user.sun.sign} and $them is a ${f.partner.sun.sign}. " +
            sunAspectLine(f.sunAspect) + " Your score is ${f.score} out of 100: ${f.verdict.lowercase()}."

    private fun sunAspectLine(a: String): String = when (a.lowercase()) {
        "conjunct", "conjunction" -> "Same sign: you recognise each other instantly, including each other's blind spots."
        "sextile" -> "Your signs are friendly by nature: easy conversation, shared curiosity."
        "square" -> "Your signs push each other: real spark, and real work to understand each other."
        "trine" -> "Your signs share an element: an easy, natural understanding."
        "opposite", "opposition" -> "Your signs are opposites: strong pull, and each of you holds what the other lacks."
        else -> "Your signs are different in rhythm, which means you learn a lot from each other."
    }

    private fun aspectLine(a: CrossAspect, you: String, them: String): String =
        "${possessive(you)} ${a.userBody} ${a.aspect} ${possessive(them)} ${a.partnerBody}: ${contactMeaning(a)}"

    private fun contactName(a: CrossAspect) = "${a.userBody}–${a.partnerBody} ${a.aspect}"

    private fun possessive(n: String) = if (n == "You") "Your" else if (n.endsWith("s")) "$n'" else "$n's"

    private fun contactMeaning(a: CrossAspect): String {
        val pair = setOf(a.userBody, a.partnerBody)
        val good = a.tone == Tone.GOOD
        return when {
            pair == setOf("Venus", "Mars") -> if (good) "natural attraction and easy affection" else "strong attraction with some friction"
            "Moon" in pair -> if (good) "you feel at home with each other" else "feelings can be misread; ask, don't assume"
            "Mercury" in pair -> if (good) "conversation comes easily" else "you think differently; slow down when it matters"
            "Venus" in pair -> if (good) "you enjoy the same things and show love in ways the other understands" else "different ideas of love; name what you need"
            "Saturn" in pair -> if (good) "a steady bond that can last" else "one of you can feel held back; keep expectations spoken"
            "Jupiter" in pair -> if (good) "you bring out each other's optimism" else "you can encourage each other's excesses"
            "Mars" in pair -> if (good) "you get things done together" else "tempers can flare; cool off before you talk"
            else -> if (good) "you strengthen each other" else "a place to be patient with each other"
        }
    }

    private fun elementGift(e: String) = when (e) {
        "Fire" -> "warmth, courage and fun"; "Earth" -> "loyalty and a shared practical sense"
        "Air" -> "ideas, talk and friendship"; else -> "feeling and closeness"
    }

    private fun elementGap(e: String) = when (e) {
        "Fire" -> "plan things that are purely for fun"; "Earth" -> "give your plans a practical shape"
        "Air" -> "talk things through instead of assuming"; else -> "make room for feelings, not just logistics"
    }

    // ── Template writing ─────────────────────────────────────────────────────

    private fun templateOpening(f: CompatFacts, you: String, them: String): List<String> = listOf(
        "$you and $them: a ${f.user.sun.sign} and a ${f.partner.sun.sign}. ${sunAspectLine(f.sunAspect)}",
        "No chart decides whether two people belong together. What a chart can do is show where you " +
            "meet easily and where you will need to reach for each other. Both are worth knowing.",
        "Read this together if you can. Stop at the questions near the end. They are the best part.",
    )

    private fun templateChapter(f: CompatFacts, theme: String, you: String, them: String): String {
        val lines = f.aspects.filter { it.theme == theme }.take(3).map { aspectLine(it, you, them) + "." }
        val intro = when (theme) {
            "attraction" -> "Attraction lives between your Venus and Mars signs: what each of you finds beautiful, and how each of you goes after it."
            "feelings" -> "Feelings run on the Moon: what makes each of you feel safe, and what you need after a hard day."
            "talking" -> "Talking runs on Mercury: how each of you thinks, listens and argues."
            "love" -> "${possessive(you)} Venus is in ${f.user.placements["Venus"]?.sign ?: "a different sign"} and ${possessive(them)} is in ${f.partner.placements["Venus"]?.sign ?: "another"}. That is how each of you shows love, and how each of you most wants to receive it."
            "friction" -> "Every couple has places where they rub. The point is not to avoid them but to know them in advance."
            "long run" -> "The long run is about Saturn and Jupiter: what steadies you, and what helps you grow together."
            else -> "Your elements say a lot about how you like to spend time together. ${elementLine(f)}"
        }
        return if (lines.isEmpty()) intro else intro + "\n\n" + lines.joinToString(" ")
    }

    private fun templateExtras(f: CompatFacts, theme: String): List<String> = when (theme) {
        "friction" -> listOf(
            "When it gets heated, name a pause and agree when you will come back to it.",
            "Start with what you felt, not what they did.",
            "End every hard talk with one thing you appreciate about each other.",
        )
        "together" -> when (f.elements.entries.maxByOrNull { it.value }?.key) {
            "Fire" -> listOf("A spontaneous day trip with no plan.", "Learn a new sport together.", "Cook something ambitious and laugh when it fails.", "Go dancing.", "Plan an adventure for next season.")
            "Earth" -> listOf("A long walk somewhere green.", "Cook a slow Sunday meal together.", "Build or fix something at home.", "Visit a market and pick dinner.", "Start a small savings goal for a shared treat.")
            "Air" -> listOf("A bookshop date: choose a book for each other.", "Try a class neither of you has done.", "A late talk with no phones.", "A museum, then coffee to argue about it.", "Plan a trip to a city new to both of you.")
            else -> listOf("A night in with a film you both loved as kids.", "Write each other a letter.", "Go to the sea or a lake.", "Cook a meal from one of your childhoods.", "A slow morning with no plans.")
        }
        else -> listOf("Ask one question about this this week, and just listen.", "Tell each other one thing you noticed and liked.")
    }

    private fun templateQuestions() = listOf(
        "When do you feel most loved by me?",
        "What is something small I do that means more than I know?",
        "What do you need from me when you've had a hard day?",
        "What is one thing you want us to do together this year?",
        "What did your family teach you about love that you want to keep, or change?",
    )

    private fun templateLetter(you: String, them: String) =
        "Dear $you and $them,\n\nYou already know more about each other than any chart could. What this " +
            "report adds is a map of the easy roads and the steeper ones, so you can choose them on purpose.\n\n" +
            "Be curious about each other for a long time. That is most of it.\n\nWith warmth,\nOrbitara"
}
