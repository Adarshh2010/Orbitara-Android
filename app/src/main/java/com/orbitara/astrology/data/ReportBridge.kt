package com.orbitara.astrology.data

import android.content.Context
import com.orbitara.astrology.data.reports.PersonalHit
import com.orbitara.astrology.data.reports.SignStay
import com.orbitara.astrology.data.reports.WesternChart
import com.orbitara.astrology.data.reports.YearFacts
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * The one line at the end of an answer that points to a report — Your 2027, the compatibility
 * report or the full birth chart — when, and only when, the question was about exactly that.
 *
 * What makes it worth reading rather than an ad:
 *  - It is written from the reader's own computed sky. "Work: Jupiter enters your 10th house on
 *    30 Jun 2027" comes from [YearFacts]; nothing is claimed that the report does not contain.
 *    With no matching fact, the line says only what the report does, never a made-up shift.
 *  - It is a line under the answer, never a popup, and it never hides or cuts the answer.
 *
 * And what keeps it from being overshown (the category's top complaint is feeling sold to):
 *  - nothing in a reader's first [FIRST_ANSWERS_FREE] answers;
 *  - at least [ANSWERS_BETWEEN] answers between two offers, one a day, three a week;
 *  - a report rests [REPORT_REST_DAYS] days once offered and [CLOSED_REST_DAYS] once closed;
 *    three closes pause every offer for [PAUSE_DAYS] days;
 *  - never on a painful question (a breakup, a loss, an illness), never for health, and never
 *    for a report the reader already owns.
 */
object ReportBridge {

    enum class Report { YEAR_2027, COMPATIBILITY, NATAL }

    /** A life area and the houses that carry it, counted from the rising sign (or the Sun). */
    enum class Area(val noun: String, val label: String, val houses: Set<Int>, val natalPoints: Set<String>) {
        WORK("your work", "WORK", setOf(10, 6), setOf("Sun")),
        LOVE("your love life", "LOVE", setOf(7, 5), setOf("Venus")),
        MONEY("your money", "MONEY", setOf(2, 8, 11), setOf("Venus")),
        HOME("home and family", "HOME", setOf(4), setOf("Moon")),
        GROWTH("study and travel", "STUDY + TRAVEL", setOf(9, 3), setOf("Sun")),
        FRIENDS("your friendships", "FRIENDS", setOf(11, 3), setOf("Moon")),
    }

    /** What the line says. [receipt] is the fact it rests on, set in mono; null when there is none. */
    data class Offer(
        val report: Report,
        val eyebrow: String,
        val line: String,
        val receipt: String?,
        val action: String,
    )

    data class Match(val report: Report, val area: Area?)

    private const val PREFS = "orbitara_report_bridge"
    internal const val FIRST_ANSWERS_FREE = 3
    internal const val ANSWERS_BETWEEN = 3
    internal const val MAX_PER_WEEK = 3
    internal const val REPORT_REST_DAYS = 4L
    internal const val CLOSED_REST_DAYS = 14L
    private const val CLOSES_BEFORE_PAUSE = 3
    internal const val PAUSE_DAYS = 30L

    // ── Reading the question ──────────────────────────────────────────────────

    private val PAINFUL = listOf(
        "breakup", "break up", "broke up", "broken up", "divorce", "cheated", "cheating on me", "died", "passed away",
        "death", "dying", "grief", "funeral", "miscarriage", "cancer", "hospital", "surgery", "diagnos", "illness",
        "sick", "abuse", "suicid", "kill myself", "self harm", "depress", "lost my job", "fired", "laid off",
        "mar gaya", "mar gayi", "guzar", "talaak", "dhokha",
    )
    private val HEALTH = listOf("health", "disease", "pregnan", "fertility", "baby", "doctor", "medical", "sehat", "bimari")

    private val PERSON = listOf(
        "crush", "boyfriend", "girlfriend", "my partner", " my ex", "marry him", "marry her", "marriage with",
        "relationship with", "husband", "wife", "does he", "does she", "will he", "will she", "is he", "is she",
        "propose", "our relationship", "between us", "he loves", "she loves", "this guy", "this girl", "us two",
    )
    private val NATAL = listOf(
        "my chart", "birth chart", "natal", "my placements", "my moon", "my rising", "ascendant", "my sun sign",
        "who am i", "my personality", "my nature", "what am i like", "my strengths", "my weakness", "my purpose",
        "life purpose", "my houses", "kundli", "kundali", "my big three", "why am i like", "why do i always",
    )
    private val FUTURE = listOf(
        "will i", "will my", "when will", "when do i", "when is", "when am i", "next year", "2027", "future",
        "coming year", "coming months", "this year", "going to", "ever get", "ever find", "kab ", "hoga", "hogi",
        "milegi", "milega", "agle saal", "aage", "next few months", "by the end of",
    )
    private val AREA_WORDS: List<Pair<Area, List<String>>> = listOf(
        Area.WORK to listOf("job", "career", "promotion", "boss", "business", "naukri", "office", "startup", "work", "interview", "raise", "manager", "client"),
        Area.LOVE to listOf("love", "marriage", "married", "marry", "soulmate", "relationship", "shaadi", "pyaar", "dating", "single", "partner", "romance"),
        Area.MONEY to listOf("money", "wealth", "rich", "salary", "income", "paisa", "debt", "finance", "savings", "property"),
        Area.HOME to listOf("home", "house", "family", "move house", "relocat", "parents", "ghar", "flat", "apartment"),
        Area.GROWTH to listOf("study", "studies", "exam", "abroad", "travel", "visa", "college", "university", "foreign", "videsh", "masters", "degree"),
        Area.FRIENDS to listOf("friend", "friendship", "social", "dost"),
    )

    /** The report a question is really about, or null. Only a clear match counts. */
    fun match(question: String): Match? {
        val q = " ${question.lowercase(Locale.ROOT)} "
        if (q.trim().length < 10) return null
        fun has(words: List<String>) = words.any { q.contains(it) }
        if (has(PAINFUL) || has(HEALTH)) return null
        if (has(PERSON)) return Match(Report.COMPATIBILITY, Area.LOVE)
        if (has(NATAL)) return Match(Report.NATAL, null)
        val area = AREA_WORDS.firstOrNull { (_, words) -> has(words) }?.first
        val future = has(FUTURE)
        return when {
            future && area != null -> Match(Report.YEAR_2027, area)
            q.contains("2027") || q.contains("next year") || q.contains("agle saal") -> Match(Report.YEAR_2027, null)
            else -> null
        }
    }

    // ── Writing the line ──────────────────────────────────────────────────────

    private fun ordinal(n: Int): String = n.toString() + when {
        n % 100 in 11..13 -> "th"
        n % 10 == 1 -> "st"
        n % 10 == 2 -> "nd"
        n % 10 == 3 -> "rd"
        else -> "th"
    }

    private fun date(d: LocalDate, locale: Locale): String =
        d.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))

    private fun month(d: LocalDate, locale: Locale): String =
        d.format(DateTimeFormatter.ofPattern("MMM", locale))

    private val YEAR_START = LocalDate.of(2027, 1, 1)
    private val YEAR_END = LocalDate.of(2027, 12, 31)
    private fun in2027(d: LocalDate?) = d != null && !d.isBefore(YEAR_START) && !d.isAfter(YEAR_END)

    private fun cap(s: String) = s.replaceFirstChar { it.titlecase(Locale.ROOT) }

    /**
     * The 2027 line for [area], from the reader's own year. Strongest evidence first: a slow planet
     * changing sign into the area's houses during 2027, then one staying there, then a dated
     * Jupiter or Saturn contact to the point that rules the area, then an eclipse in its houses.
     */
    fun yearOffer(area: Area?, facts: YearFacts?, turn: Int = 0, locale: Locale = Locale.getDefault()): Offer {
        val action = "See your 2027"
        val eyebrow = if (area != null) "YOUR 2027 · ${area.label}" else "YOUR 2027"
        if (area == null || facts == null) {
            return Offer(
                Report.YEAR_2027, eyebrow,
                if (area == null) "Your 2027, month by month: the dates that move things, read from your chart."
                else "${cap(area.noun)} in 2027, month by month: the dates that move it, read from your chart.",
                null, action,
            )
        }
        val slow: List<SignStay> = facts.jupiter + facts.saturn
        val entering = slow.filter { it.house in area.houses && in2027(it.from) }
            .sortedWith(compareBy<SignStay>({ it.planet != "Jupiter" }, { it.from }))
            .firstOrNull()
        if (entering != null) {
            val lines = listOf(
                "A big shift is coming for ${area.noun} in 2027.",
                "${cap(area.noun)} changes gear in 2027.",
                "2027 moves ${area.noun} into a new chapter.",
            )
            return Offer(
                Report.YEAR_2027, eyebrow, lines[turn.mod(lines.size)],
                "${entering.planet.uppercase(locale)} ENTERS YOUR ${ordinal(entering.house).uppercase(locale)} HOUSE · ${date(entering.from!!, locale)}",
                action,
            )
        }
        val staying = slow.firstOrNull { it.house in area.houses }
        if (staying != null) {
            val from = staying.from?.takeIf { in2027(it) } ?: YEAR_START
            val to = staying.to?.takeIf { in2027(it) } ?: YEAR_END
            val span = if (from == YEAR_START && to == YEAR_END) "ALL OF 2027" else "${month(from, locale)}–${month(to, locale)} 2027".uppercase(locale)
            val lines = listOf(
                "2027 does its real work on ${area.noun}.",
                "${cap(area.noun)} is where 2027 asks the most of you.",
            )
            return Offer(
                Report.YEAR_2027, eyebrow, lines[turn.mod(lines.size)],
                "${staying.planet.uppercase(locale)} IN YOUR ${ordinal(staying.house).uppercase(locale)} HOUSE · $span",
                action,
            )
        }
        val hit: PersonalHit? = facts.yearHits
            .filter { it.natalPoint in area.natalPoints && in2027(it.date) }
            .minByOrNull { it.date }
        if (hit != null) {
            return Offer(
                Report.YEAR_2027, eyebrow,
                "${cap(area.noun)} reaches a turning point in 2027.",
                "${hit.label.uppercase(locale)} · ${date(hit.date, locale)}",
                action,
            )
        }
        val eclipse = facts.eclipses.firstOrNull { it.house in area.houses && in2027(it.date) }
        if (eclipse != null) {
            return Offer(
                Report.YEAR_2027, eyebrow,
                "An eclipse lands on ${area.noun} in 2027.",
                "ECLIPSE IN YOUR ${ordinal(eclipse.house).uppercase(locale)} HOUSE · ${date(eclipse.date, locale)}",
                action,
            )
        }
        return Offer(
            Report.YEAR_2027, eyebrow,
            "${cap(area.noun)} in 2027, month by month: the dates that move it, read from your chart.",
            null, action,
        )
    }

    fun compatibilityOffer(person: String?, turn: Int = 0): Offer {
        val name = person?.trim()?.substringBefore(' ')?.takeIf { it.isNotBlank() }
        return if (name != null) {
            val lines = listOf(
                "Where you and $name are easy, where it costs you, and the months that test it.",
                "You and $name, read chart to chart: the pull, the friction, the timing.",
            )
            Offer(Report.COMPATIBILITY, "YOU + ${name.uppercase(Locale.getDefault())}", lines[turn.mod(lines.size)], null, "Read your match")
        } else {
            Offer(
                Report.COMPATIBILITY, "COMPATIBILITY",
                "Their birthday is enough to read the two of you in full: chemistry, friction, timing.",
                null, "Compare your charts",
            )
        }
    }

    fun natalOffer(chart: WesternChart?, turn: Int = 0): Offer {
        val receipt = chart?.let { c ->
            listOfNotNull(
                "SUN ${c.sun.sign.uppercase(Locale.ROOT)}",
                c.moon?.let { "MOON ${it.sign.uppercase(Locale.ROOT)}" },
                c.rising?.let { "RISING ${it.sign.uppercase(Locale.ROOT)}" },
            ).joinToString(" · ")
        }
        val lines = listOf(
            "That answer drew on part of your chart. The full reading covers every planet and house.",
            "Ten planets, twelve houses, one reading: the whole of your chart, written for you.",
        )
        return Offer(Report.NATAL, "YOUR FULL CHART", lines[turn.mod(lines.size)], receipt, "Open your full chart")
    }

    // ── When to show it ───────────────────────────────────────────────────────

    /**
     * The offer for this answer, or usually null. Counts the answer either way.
     * [facts] and [chart] may be null while they are still being computed; the line then says
     * only what the report does.
     */
    fun after(
        context: Context,
        question: String,
        person: String?,
        owned: Set<Report>,
        facts: YearFacts?,
        chart: WesternChart?,
        today: LocalDate = LocalDate.now(),
    ): Offer? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val answers = prefs.getInt("answers", 0) + 1
        val since = prefs.getInt("since", ANSWERS_BETWEEN) + 1
        prefs.edit().putInt("answers", answers).putInt("since", since).apply()

        val match = match(question) ?: return null
        if (match.report in owned) return null
        val day = today.toEpochDay()
        fun daysSince(key: String): Long =
            prefs.getLong(key, Long.MIN_VALUE).let { if (it == Long.MIN_VALUE) Long.MAX_VALUE else day - it }
        if (answers <= FIRST_ANSWERS_FREE) return null
        if (since <= ANSWERS_BETWEEN) return null
        if (daysSince("shown_day") < 1) return null
        if (daysSince("paused_day") < PAUSE_DAYS) return null
        if (daysSince("shown_${match.report.name}") < REPORT_REST_DAYS) return null
        if (daysSince("closed_${match.report.name}") < CLOSED_REST_DAYS) return null
        val week = prefs.getString("week", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }.filter { day - it < 7 }
        if (week.size >= MAX_PER_WEEK) return null

        val turn = prefs.getInt("turn_${match.report.name}", 0)
        val offer = when (match.report) {
            Report.YEAR_2027 -> yearOffer(match.area, facts, turn)
            Report.COMPATIBILITY -> compatibilityOffer(person, turn)
            Report.NATAL -> natalOffer(chart, turn)
        }
        prefs.edit()
            .putInt("since", 0)
            .putLong("shown_day", day)
            .putLong("shown_${match.report.name}", day)
            .putInt("turn_${match.report.name}", turn + 1)
            .putString("week", (week + day).joinToString(","))
            .apply()
        return offer
    }

    /** The reader closed it: that report rests two weeks; three closes pause every offer for a month. */
    fun closed(context: Context, report: Report, today: LocalDate = LocalDate.now()) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val closes = prefs.getInt("closes", 0) + 1
        prefs.edit().apply {
            putLong("closed_${report.name}", today.toEpochDay())
            if (closes >= CLOSES_BEFORE_PAUSE) {
                putLong("paused_day", today.toEpochDay())
                putInt("closes", 0)
            } else {
                putInt("closes", closes)
            }
        }.apply()
    }
}
