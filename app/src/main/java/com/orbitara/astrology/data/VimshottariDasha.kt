package com.orbitara.astrology.data

import java.time.LocalDate
import java.time.LocalDateTime

/**
 * Vimshottari dasha: which planetary period a chart is currently running.
 *
 * ## Why this exists
 *
 * The natal chart paywall sold this. `NatalChartUnlockScreen` offers the reader "the same
 * houses, yogas and dashas the old texts work from", and `ModelClassifier` routes questions
 * containing "raja dasha" to the deep-reasoning tier. Nothing computed a dasha. The word
 * appeared in marketing copy and in prompt text, and the language model was left to talk
 * about the reader's dasha from planet positions alone — which means it was guessing, in a
 * paid feature, about the single most load-bearing timing technique in Vedic astrology.
 *
 * For an Indian audience that is not a missing nice-to-have. Dasha is *the* answer to "when",
 * and it is the first thing a reader who knows the subject will check. Being wrong about it
 * is worse than being silent about it.
 *
 * ## The method
 *
 * Vimshottari assigns a 120-year cycle across nine planets in a fixed order and with fixed
 * lengths. The cycle is anchored on the Moon's position at birth:
 *
 *  - The zodiac's 360° is divided into 27 nakshatras of 13°20' each.
 *  - Each nakshatra has a ruling planet, repeating in the dasha order every nine.
 *  - The mahadasha at birth is ruled by the Moon's nakshatra lord.
 *  - It is already partly elapsed: the fraction of the nakshatra the Moon has traversed is
 *    the fraction of that period already spent. This "balance of dasha" is what makes two
 *    people born the same week run different timelines.
 *
 * Each mahadasha subdivides into nine antardashas in the same planetary order, starting with
 * the mahadasha lord itself, each proportional to its own share of the 120-year cycle.
 *
 * ## Precision
 *
 * The Moon's longitude must be **sidereal**, which is what Prokerala returns with
 * `ayanamsa=1` and what [PlanetaryTransitEngine] now publishes. Feeding a tropical longitude
 * here shifts the nakshatra by roughly two positions and produces a confidently wrong
 * timeline — so [fromChart] reads the chart's own Moon rather than accepting a bare number
 * from an unknown frame.
 *
 * Years are treated as 365.25 days. That is the conventional savana-year approximation and
 * is accurate to within a few days over a full 120-year cycle, which is far inside the
 * resolution at which dasha periods are actually interpreted.
 */
object VimshottariDasha {

    /** Days in a dasha year. The conventional 365.25, not a calendar year. */
    private const val DAYS_PER_YEAR = 365.25

    /** Total cycle length in years. The nine period lengths sum to this. */
    const val CYCLE_YEARS = 120

    /** One nakshatra spans 13°20'. */
    private const val NAKSHATRA_SPAN_DEG = 360.0 / 27.0

    /**
     * The nine lords in Vimshottari order, with their period lengths in years.
     *
     * Order and lengths are both fixed by the system and must not be sorted or reordered —
     * the sequence *is* the technique. Ketu and Rahu are the lunar nodes; they are lords in
     * this scheme even though they are not physical bodies.
     */
    val LORDS: List<Pair<String, Int>> = listOf(
        "Ketu" to 7,
        "Venus" to 20,
        "Sun" to 6,
        "Moon" to 10,
        "Mars" to 7,
        "Rahu" to 18,
        "Jupiter" to 16,
        "Saturn" to 19,
        "Mercury" to 17,
    )

    /**
     * The 27 nakshatras in zodiacal order.
     *
     * Index modulo 9 gives the position in [LORDS], which is the whole reason the dasha can
     * be derived from a nakshatra at all: the lordship cycle repeats every nine nakshatras,
     * three times across the zodiac.
     */
    val NAKSHATRAS: List<String> = listOf(
        "Ashwini", "Bharani", "Krittika", "Rohini", "Mrigashira", "Ardra",
        "Punarvasu", "Pushya", "Ashlesha", "Magha", "Purva Phalguni", "Uttara Phalguni",
        "Hasta", "Chitra", "Swati", "Vishakha", "Anuradha", "Jyeshtha",
        "Mula", "Purva Ashadha", "Uttara Ashadha", "Shravana", "Dhanishta", "Shatabhisha",
        "Purva Bhadrapada", "Uttara Bhadrapada", "Revati",
    )

    /** One mahadasha or antardasha period, with the dates it runs between. */
    data class Period(
        val lord: String,
        val start: LocalDate,
        val end: LocalDate,
        /** Nested antardashas. Empty for an antardasha itself. */
        val subPeriods: List<Period> = emptyList(),
    ) {
        fun contains(date: LocalDate): Boolean =
            !date.isBefore(start) && date.isBefore(end)

        val lengthYears: Double
            get() = java.time.temporal.ChronoUnit.DAYS.between(start, end) / DAYS_PER_YEAR
    }

    /** A chart's full dasha timeline, plus where it is today. */
    data class Timeline(
        val nakshatra: String,
        val nakshatraLord: String,
        /** Fraction of the birth nakshatra already traversed, 0..1. */
        val elapsedFractionAtBirth: Double,
        val mahadashas: List<Period>,
    ) {
        fun mahadashaOn(date: LocalDate): Period? = mahadashas.firstOrNull { it.contains(date) }

        fun antardashaOn(date: LocalDate): Period? =
            mahadashaOn(date)?.subPeriods?.firstOrNull { it.contains(date) }

        /**
         * One line naming the current period, for a prompt or a chart header.
         *
         * This is the string that finally makes the paywall's "dashas" claim true, so it
         * states the actual periods rather than gesturing at them.
         */
        fun summaryOn(date: LocalDate = LocalDate.now()): String {
            val maha = mahadashaOn(date) ?: return "Dasha timeline unavailable for this date."
            val antar = antardashaOn(date)
            val until = maha.end
            return buildString {
                append("${maha.lord} mahadasha")
                if (antar != null) append(" / ${antar.lord} antardasha")
                append(" (Moon in $nakshatra, lord $nakshatraLord). ")
                append("${maha.lord} period runs to ${until.year}.")
            }
        }
    }

    /** Zero-based nakshatra index for a **sidereal** longitude in degrees. */
    fun nakshatraIndex(siderealLongitude: Double): Int {
        val normalised = ((siderealLongitude % 360.0) + 360.0) % 360.0
        return (normalised / NAKSHATRA_SPAN_DEG).toInt().coerceIn(0, 26)
    }

    /** Nakshatra name for a **sidereal** longitude. */
    fun nakshatraName(siderealLongitude: Double): String =
        NAKSHATRAS[nakshatraIndex(siderealLongitude)]

    /** Ruling planet of the nakshatra containing [siderealLongitude]. */
    fun nakshatraLord(siderealLongitude: Double): String =
        LORDS[nakshatraIndex(siderealLongitude) % 9].first

    /**
     * Build the timeline from the Moon's sidereal longitude at birth.
     *
     * @param moonSiderealLongitude Moon's longitude in degrees, Lahiri sidereal.
     * @param birth Date of birth. Time of day is not required: the balance of dasha is
     *   carried by the Moon's longitude, which already encodes it far more precisely than a
     *   date could.
     * @param cycles How many 120-year cycles to project. One is enough for a human lifetime;
     *   two exists so a period boundary near the end of life is still bracketed rather than
     *   truncated, which would otherwise make [mahadashaOn] return null for a centenarian.
     */
    fun forMoon(
        moonSiderealLongitude: Double,
        birth: LocalDate,
        cycles: Int = 2,
    ): Timeline {
        val index = nakshatraIndex(moonSiderealLongitude)
        val lordIndex = index % 9

        // How far into the nakshatra the Moon already is. This is the balance of dasha, and
        // it is the only reason two charts a day apart run different timelines.
        val normalised = ((moonSiderealLongitude % 360.0) + 360.0) % 360.0
        val intoNakshatra = normalised - index * NAKSHATRA_SPAN_DEG
        val elapsedFraction = (intoNakshatra / NAKSHATRA_SPAN_DEG).coerceIn(0.0, 1.0)

        val mahadashas = mutableListOf<Period>()

        // The first mahadasha is already partly spent, so the timeline is anchored by
        // back-dating its notional start before birth. Starting it *at* birth is the common
        // implementation error: it discards the balance of dasha and pushes every subsequent
        // period years late.
        val firstLordYears = LORDS[lordIndex].second.toDouble()
        var cursor: LocalDateTime = birth.atStartOfDay()
            .minusDays((firstLordYears * elapsedFraction * DAYS_PER_YEAR).toLong())

        for (cycle in 0 until cycles) {
            for (step in 0 until 9) {
                val (lord, yearsInt) = LORDS[(lordIndex + step) % 9]
                val years = yearsInt.toDouble()
                val start = cursor
                val end = cursor.plusDays((years * DAYS_PER_YEAR).toLong())
                mahadashas += Period(
                    lord = lord,
                    start = start.toLocalDate(),
                    end = end.toLocalDate(),
                    subPeriods = antardashasFor(lord, start, years),
                )
                cursor = end
            }
        }

        return Timeline(
            nakshatra = NAKSHATRAS[index],
            nakshatraLord = LORDS[lordIndex].first,
            elapsedFractionAtBirth = elapsedFraction,
            mahadashas = mahadashas,
        )
    }

    /**
     * The nine antardashas inside a mahadasha of [mahaLord] lasting [mahaYears].
     *
     * Each sub-period is the mahadasha length scaled by the sub-lord's own share of the
     * 120-year cycle, and the sequence begins with the mahadasha lord itself — so a Saturn
     * mahadasha opens with Saturn/Saturn. Getting that starting point wrong rotates every
     * sub-period by one, which is the most common way a hand-rolled dasha table disagrees
     * with a published one.
     */
    private fun antardashasFor(
        mahaLord: String,
        mahaStart: LocalDateTime,
        mahaYears: Double,
    ): List<Period> {
        val startIndex = LORDS.indexOfFirst { it.first == mahaLord }
        if (startIndex < 0) return emptyList()

        val periods = mutableListOf<Period>()
        var cursor = mahaStart
        for (step in 0 until 9) {
            val (subLord, subYears) = LORDS[(startIndex + step) % 9]
            val lengthDays = (mahaYears * subYears / CYCLE_YEARS * DAYS_PER_YEAR).toLong()
            val end = cursor.plusDays(lengthDays)
            periods += Period(subLord, cursor.toLocalDate(), end.toLocalDate())
            cursor = end
        }
        return periods
    }

    /**
     * Build the timeline from a cast chart, or null when the Moon is not usable.
     *
     * Returns null rather than substituting a longitude, for the same reason the rest of
     * this codebase refuses to invent chart data: a dasha derived from a guessed Moon is a
     * precise, confident, wrong answer about the reader's life, and it is indistinguishable
     * from a real one on screen.
     *
     * A longitude of exactly 0.0 is treated as absent. It is a legal position, but it is
     * also what an unpopulated field deserialises to, and the debug placeholder chart in
     * `getNatalChart` produces exactly that — so accepting it would mean debug builds
     * displaying an Ashwini timeline for every user.
     */
    fun fromChart(chart: NatalChartData, birth: LocalDate): Timeline? {
        val moon = chart.getPlanet("Moon") ?: return null
        if (moon.longitude == 0.0) return null
        return forMoon(moon.longitude, birth)
    }

    /**
     * Timeline for a profile, or null when its birth date is not a real date.
     *
     * The convenience overload callers actually want: every call site already holds a
     * [UserProfile] and would otherwise repeat this same date assembly, and repeating it is
     * how one site ends up accepting 31 February. [java.time.LocalDate.of] is the validation —
     * three integers in plausible ranges are not a date, and a dasha computed from a fictional
     * birthday is wrong in a way nothing downstream can detect.
     */
    fun fromChart(chart: NatalChartData, profile: UserProfile): Timeline? {
        // An unknown birth time cannot produce a dasha, even though it can produce a chart.
        //
        // `getNatalChart` casts an unknown-time chart for noon, which is a standard,
        // defensible convention: it is right for every planet's *sign* except the Moon's,
        // which is why `UnknownBirthTimeNotice` exists to label the chart rather than hide
        // it. Dasha is the one output where that convention breaks down, because the whole
        // timeline hangs off the Moon's exact longitude.
        //
        // The Moon travels ~13.2°/day, so ~0.55°/hour. Against a true midnight birth, a
        // noon cast is off by ~6.6° — half of a 13°20' nakshatra. That is routinely enough
        // to land in the neighbouring nakshatra, which changes the ruling lord and
        // therefore the *entire* sequence, not just its phase. The reader would be told
        // they are in a Venus mahadasha until 2031 when they are in a Sun mahadasha that
        // ended years ago.
        //
        // So this returns null. Everywhere else in this file the rule is that a guessed
        // input must not yield a confident answer, and a noon Moon is a guessed input for
        // this specific purpose. Callers already render nothing on null.
        if (profile.hasUnknownBirthTime()) return null

        val year = profile.birthYear.toIntOrNull() ?: return null
        val birth = runCatching {
            LocalDate.of(year, profile.birthMonth, profile.birthDay)
        }.getOrNull() ?: return null
        return fromChart(chart, birth)
    }

    /**
     * The dasha block for a prompt, or an empty string when there is no timeline.
     *
     * Empty rather than null, and a plain string rather than a formatted table, because the
     * caller concatenates it into a system prompt. A null would have to be guarded at every
     * site, and a table would spend the model's attention on transcription instead of
     * interpretation — the periods and their boundaries are the whole of what it needs.
     *
     * Explicitly labelled as computed. The model is told elsewhere never to invent chart
     * detail, so it needs to know which numbers it is allowed to state as fact.
     */
    fun promptLines(timeline: Timeline?, today: LocalDate = LocalDate.now()): String {
        if (timeline == null) return ""
        val maha = timeline.mahadashaOn(today) ?: return ""
        val antar = timeline.antardashaOn(today)
        val next = timeline.mahadashas.firstOrNull { it.start.isAfter(today) }

        return buildString {
            appendLine("Vimshottari Dasha (computed, not estimated):")
            appendLine("Birth Moon nakshatra: ${timeline.nakshatra} (lord ${timeline.nakshatraLord})")
            appendLine("Current mahadasha: ${maha.lord}, ${maha.start} to ${maha.end}")
            if (antar != null) {
                appendLine("Current antardasha: ${antar.lord}, ${antar.start} to ${antar.end}")
            }
            if (next != null) {
                append("Next mahadasha: ${next.lord} from ${next.start}")
            }
        }.trimEnd()
    }

    /**
     * The sub-periods ahead, for long-range timing: every antardasha from today to [years]
     * ahead, with its mahadasha. All computed from the birth Moon, none estimated. This is what
     * lets "when will I marry?" be answered with a real window in 2030 rather than stopping at
     * the end of the current sub-period.
     */
    fun periodsAhead(timeline: Timeline?, today: LocalDate = LocalDate.now(), years: Long = 10): String {
        if (timeline == null) return ""
        val until = today.plusYears(years)
        val month = java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.US)
        val lines = timeline.mahadashas
            .filter { it.end.isAfter(today) && it.start.isBefore(until) }
            .flatMap { maha ->
                maha.subPeriods
                    .filter { it.end.isAfter(today) && it.start.isBefore(until) }
                    .map { antar -> "${maha.lord}-${antar.lord}: ${antar.start.format(month)} to ${antar.end.format(month)}" }
            }
        if (lines.isEmpty()) return ""
        return buildString {
            appendLine("Dasha sub-periods ahead (mahadasha-antardasha, computed):")
            lines.forEach { appendLine(it) }
        }.trimEnd()
    }

    /**
     * The sub-sub-periods (pratyantardashas) for the next [months]: a few weeks to a few months
     * each, so a near question ("this year", "the next few months", "when does money ease")
     * gets a month-level window instead of the end of the running sub-period. The same
     * arithmetic as the antardashas, one level down, starting from the antardasha's own lord.
     */
    fun pratyantarAhead(timeline: Timeline?, today: LocalDate = LocalDate.now(), months: Long = 18): String {
        if (timeline == null) return ""
        val until = today.plusMonths(months)
        val month = java.time.format.DateTimeFormatter.ofPattern("MMM yyyy", java.util.Locale.US)
        fun overlaps(p: Period) = p.end.isAfter(today) && p.start.isBefore(until)
        val lines = timeline.mahadashas.filter(::overlaps).flatMap { maha ->
            maha.subPeriods.filter(::overlaps).flatMap { antar ->
                pratyantarsOf(antar).filter(::overlaps).map { p ->
                    val from = p.start.format(month)
                    val to = p.end.format(month)
                    "${maha.lord}-${antar.lord}-${p.lord}: " + if (from == to) from else "$from to $to"
                }
            }
        }
        if (lines.isEmpty()) return ""
        return buildString {
            appendLine("Dasha sub-sub-periods, next $months months (mahadasha-antardasha-pratyantardasha, computed; use them for near timing in months):")
            lines.forEach { appendLine(it) }
        }.trimEnd()
    }

    /** The nine pratyantardashas inside one antardasha, the last ending exactly where it ends. */
    internal fun pratyantarsOf(antar: Period): List<Period> {
        val startIndex = LORDS.indexOfFirst { it.first == antar.lord }
        if (startIndex < 0) return emptyList()
        val totalDays = java.time.temporal.ChronoUnit.DAYS.between(antar.start, antar.end).toDouble()
        val out = mutableListOf<Period>()
        var cursor = antar.start
        for (step in 0 until 9) {
            val (lord, years) = LORDS[(startIndex + step) % 9]
            val end = if (step == 8) antar.end else cursor.plusDays((totalDays * years / CYCLE_YEARS).toLong())
            out += Period(lord, cursor, end)
            cursor = end
        }
        return out
    }

    /**
     * The dasha context handed to the language model, or null when no chart supports it.
     *
     * Short on purpose. It names the periods and their boundaries and stops, because the
     * model's job is to interpret them — and the more raw table it is given, the more of the
     * answer becomes recitation.
     */
    fun promptContext(chart: NatalChartData, birth: LocalDate, today: LocalDate = LocalDate.now()): String? {
        val timeline = fromChart(chart, birth) ?: return null
        val maha = timeline.mahadashaOn(today) ?: return null
        val antar = timeline.antardashaOn(today)
        val next = timeline.mahadashas.firstOrNull { it.start.isAfter(today) }

        return buildString {
            append("Vimshottari dasha (computed, not estimated): ")
            append("birth Moon in ${timeline.nakshatra}, lord ${timeline.nakshatraLord}. ")
            append("Current mahadasha ${maha.lord} from ${maha.start} to ${maha.end}. ")
            if (antar != null) {
                append("Current antardasha ${antar.lord} from ${antar.start} to ${antar.end}. ")
            }
            if (next != null) {
                append("Next mahadasha ${next.lord} begins ${next.start}.")
            }
        }
    }
}
