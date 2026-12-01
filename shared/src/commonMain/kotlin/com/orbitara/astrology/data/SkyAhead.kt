package com.orbitara.astrology.data

import kotlin.math.floor
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * What is coming for one reader: the sign changes of the planets and the New and Full Moons,
 * placed in the reader's own houses. Three surfaces read from here, on both apps:
 *
 *  - "Your sky ahead" (Pro): the slow planets over two years, Mars and Venus over twelve months.
 *  - "Your week": the next seven days, one reading, one practice, one journal prompt.
 *  - The Moon ritual: the next New or Full Moon, what it lights in the reader's chart, and
 *    three small steps.
 *
 * Houses are whole-sign from the sidereal (Lahiri) rising sign, the frame Ask already uses,
 * so a date named here is the date Ask names for the same question. Without a rising sign
 * every item still has its date and sign; only the house (and so the personal line) is left
 * out, and [Item.needsBirthTime] says so.
 *
 * The backend mirrors this for the weekly email (backend/functions/src/services/weeklySky.js);
 * keep the copy tables in step.
 */
object SkyAhead {

    enum class Kind { INGRESS, NEW_MOON, FULL_MOON }

    data class Item(
        val kind: Kind,
        /** "Jupiter" for an ingress, "Moon" for a lunation. */
        val planet: String,
        /** Sidereal sign the planet enters, or the sign the Moon stands in, 0 = Aries. */
        val signIndex: Int,
        val signName: String,
        /** Whole-sign house from the rising sign, 1–12, or null without a rising sign. */
        val house: Int?,
        val on: LocalDate,
        /** A planet backing into the sign it just left. */
        val retrograde: Boolean,
        val title: String,
        val body: String,
        /** One question to write about, for the Journal. */
        val prompt: String,
        /** How long the planet stays, said plainly ("about a year"). Empty for lunations. */
        val lasts: String,
    ) {
        val needsBirthTime: Boolean get() = house == null
        val isMoon: Boolean get() = kind != Kind.INGRESS
    }

    data class Ritual(
        val item: Item,
        val steps: List<String>,
        /** The wellness page that fits: "orba" for a New Moon, "sound" for a Full Moon. */
        val practicePage: String,
    )

    data class Week(
        val from: LocalDate,
        val items: List<Item>,
        val headline: String,
        val lines: List<String>,
        val practice: String,
        val practicePage: String,
        val prompt: String,
    )

    val SIGNS = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    /** What each house is about, in plain words. */
    val HOUSE_THEMES = listOf(
        "you, your body and how you meet the world",
        "money, what you value and what you own",
        "messages, siblings, short trips and how you think",
        "home, family and what makes you feel safe",
        "joy, romance, creativity and play",
        "work routines, health and daily habits",
        "partners, close ties and agreements",
        "intimacy, shared money and deep change",
        "travel, study, beliefs and the bigger picture",
        "career, reputation and what you are building",
        "friends, groups and hopes for the future",
        "rest, endings and your inner life",
    )

    /** One journal question per house. */
    val HOUSE_PROMPTS = listOf(
        "What do I want people to notice about me now?",
        "What am I spending on that no longer matches what I value?",
        "What conversation have I been putting off?",
        "What would make home feel safer this month?",
        "When did I last do something only because it was fun?",
        "Which small habit would change my week the most?",
        "What do I need from the people closest to me?",
        "What am I holding on to that I am ready to change?",
        "What would I learn if nobody was watching?",
        "What am I building, and is it still mine?",
        "Who makes my future feel bigger?",
        "What do I need to rest from?",
    )

    /** What a day with the Moon in a sign is like, and what it suits: the weekly email's words. */
    data class MoonDay(val mood: String, val goodFor: String, val goEasyOn: String)

    /** One per sidereal sign, 0 = Aries. */
    val MOON_DAYS = listOf(
        MoonDay("quick and direct", "starting things, a hard workout, saying the sentence you have been holding back", "rushing, or arguing to win"),
        MoonDay("slow and steady", "cooking, money admin, anything you can touch and finish", "digging in your heels, comfort spending"),
        MoonDay("curious and talkative", "calls, writing, errands, learning one small thing", "scattering yourself across ten tabs"),
        MoonDay("tender and homeward", "family, home, cooking for someone, an early night", "taking things personally"),
        MoonDay("warm and expressive", "making things, dates, being seen, play", "needing applause"),
        MoonDay("precise and useful", "lists, health habits, fixing what is broken", "picking at yourself or others"),
        MoonDay("social and fair-minded", "making up, meetings, anything that needs both sides", "people-pleasing, putting off a decision"),
        MoonDay("deep and private", "honest talks, research, letting something go", "suspicion and old grudges"),
        MoonDay("restless and hopeful", "travel plans, study, the bigger picture", "promising more than the week holds"),
        MoonDay("serious and steady", "work that matters, planning, a clear boundary", "working straight through your rest"),
        MoonDay("clear and independent", "friends, groups, new ideas, sorting your tech", "stepping away from your own feelings"),
        MoonDay("soft and dreamy", "rest, music, art, small kindnesses", "escaping, or vague promises"),
    )

    private val VERBS = mapOf(
        "Sun" to "puts the light on",
        "Mercury" to "turns your thinking towards",
        "Venus" to "brings ease and affection to",
        "Mars" to "brings energy, and some friction, to",
        "Jupiter" to "opens doors in",
        "Saturn" to "asks for patience and structure in",
    )

    private val LASTS = mapOf(
        "Sun" to "about a month",
        "Mercury" to "about three weeks",
        "Venus" to "about four weeks",
        "Mars" to "about six weeks",
        "Jupiter" to "about a year",
        "Saturn" to "about two and a half years",
    )

    /** How much an item matters, so the biggest change leads. */
    private val WEIGHT = mapOf(
        "Saturn" to 0, "Jupiter" to 1, "Moon" to 2, "Mars" to 3, "Venus" to 4, "Mercury" to 5, "Sun" to 6,
    )

    private val STEP_DAYS = mapOf(
        "Sun" to 1.0, "Mercury" to 1.0, "Venus" to 1.0, "Mars" to 2.0, "Jupiter" to 5.0, "Saturn" to 5.0,
    )

    fun ordinal(n: Int): String {
        val suffix = if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
        return "$n$suffix"
    }

    /** Whole-sign house of [signIndex] counted from [risingSign]. */
    fun houseOf(signIndex: Int, risingSign: Int?): Int? =
        risingSign?.let { ((signIndex - it + 12) % 12) + 1 }

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * The next [days] of sign changes for [planets] and of New and Full Moons, earliest first.
     * [risingSign] is the sidereal rising sign, 0 = Aries, or null when the birth time is unknown.
     */
    fun items(
        risingSign: Int?,
        fromMs: Long,
        days: Int,
        planets: List<String> = listOf("Sun", "Mercury", "Venus", "Mars", "Jupiter", "Saturn"),
        includeMoons: Boolean = true,
        timeZone: TimeZone = TimeZone.currentSystemDefault(),
    ): List<Item> {
        val start = PlanetaryTransitEngine.julianDay(fromMs)
        val end = start + days
        val out = mutableListOf<Item>()
        for (planet in planets) out += ingresses(planet, start, end, risingSign, timeZone)
        if (includeMoons) out += lunations(start, end, risingSign, timeZone)
        return out.sortedWith(compareBy<Item>({ it.on }, { WEIGHT[it.planet] ?: 9 }))
    }

    /** "Your sky ahead": Jupiter and Saturn over two years, Mars and Venus over twelve months. */
    fun ahead(risingSign: Int?, fromMs: Long, timeZone: TimeZone = TimeZone.currentSystemDefault()): List<Item> {
        val slow = items(risingSign, fromMs, 730, listOf("Jupiter", "Saturn"), includeMoons = false, timeZone = timeZone)
        val year = items(risingSign, fromMs, 365, listOf("Mars", "Venus"), includeMoons = false, timeZone = timeZone)
        return (slow + year).sortedWith(compareBy<Item>({ it.on }, { WEIGHT[it.planet] ?: 9 }))
    }

    /**
     * A long stay of a slow planet in one sign: the chapter the reader is living through now.
     * [since] and [until] are the days it entered and will leave (retrograde returns included,
     * so a chapter is the whole stay, not one pass).
     */
    data class Chapter(
        val planet: String,
        val signIndex: Int,
        val signName: String,
        val house: Int?,
        val since: LocalDate,
        val until: LocalDate,
        val title: String,
        val body: String,
        val prompt: String,
    )

    /**
     * Where Saturn and Jupiter stand for the reader today, Saturn first: the two chapters that
     * set the tone for months and years. Computed from the planets' real positions; nothing is
     * looked up or written by anyone.
     */
    fun chapters(risingSign: Int?, fromMs: Long, timeZone: TimeZone = TimeZone.currentSystemDefault()): List<Chapter> {
        val now = PlanetaryTransitEngine.julianDay(fromMs)
        return listOf("Saturn", "Jupiter").mapNotNull { planet ->
            val sign = siderealSign(planet, now) ?: return@mapNotNull null
            val since = edge(planet, sign, now, -1) ?: return@mapNotNull null
            val until = edge(planet, sign, now, +1) ?: return@mapNotNull null
            val house = houseOf(sign, risingSign)
            val signName = SIGNS[sign]
            val verb = VERBS[planet] ?: "moves through"
            Chapter(
                planet = planet,
                signIndex = sign,
                signName = signName,
                house = house,
                since = dateOf(since, timeZone),
                until = dateOf(until, timeZone),
                title = if (house != null) "$planet in your ${ordinal(house)} house" else "$planet in $signName",
                body = if (house != null) "$planet $verb ${HOUSE_THEMES[house - 1]}."
                else "$planet $verb the part of your chart in $signName. Add your birth time to see which part of your life it is.",
                prompt = house?.let { HOUSE_PROMPTS[it - 1] } ?: "What is $planet in $signName asking of me?",
            )
        }
    }

    /**
     * The first moment, going [direction] (-1 back, +1 forward) from [jd], at which [planet] is
     * outside [sign] for good: a retrograde dip back into the sign keeps the chapter open.
     */
    private fun edge(planet: String, sign: Int, jd: Double, direction: Int): Double? {
        val step = (STEP_DAYS[planet] ?: return null) * direction
        val limit = 1600.0
        var t = jd
        var lastInside = jd
        while (kotlin.math.abs(t - jd) < limit) {
            t += step
            val s = siderealSign(planet, t) ?: return null
            if (s == sign) lastInside = t
            // Out of the sign and not coming back within a retrograde loop (about 140 days).
            else if (kotlin.math.abs(t - lastInside) > 160) break
        }
        var inside = lastInside
        var outside = lastInside + step
        repeat(30) {
            val mid = (inside + outside) / 2
            if (siderealSign(planet, mid) == sign) inside = mid else outside = mid
        }
        return outside
    }

    /** The next New or Full Moon from [fromMs], with its three steps. */
    fun nextRitual(risingSign: Int?, fromMs: Long, timeZone: TimeZone = TimeZone.currentSystemDefault()): Ritual? {
        val start = PlanetaryTransitEngine.julianDay(fromMs)
        val moon = lunations(start, start + 32, risingSign, timeZone).firstOrNull() ?: return null
        return ritualFor(moon)
    }

    fun ritualFor(moon: Item): Ritual {
        val theme = moon.house?.let { HOUSE_THEMES[it - 1] }
        return if (moon.kind == Kind.NEW_MOON) Ritual(
            item = moon,
            steps = listOf(
                "Sit for five minutes with the Moon meditation.",
                if (theme != null) "Write one sentence about $theme that begins “This month I will…”."
                else "Write one sentence that begins “This month I will…”.",
                "Read it again on the Full Moon in two weeks.",
            ),
            practicePage = "orba",
        ) else Ritual(
            item = moon,
            steps = listOf(
                "Play a calm sound for ten minutes and let the day settle.",
                if (theme != null) "Write down what has grown around $theme since the New Moon."
                else "Write down what has grown since the New Moon.",
                "Name one thing you are ready to let go of, and cross it out.",
            ),
            practicePage = "sound",
        )
    }

    /** "Your week": the next seven days, the biggest change first. */
    fun week(risingSign: Int?, fromMs: Long, timeZone: TimeZone = TimeZone.currentSystemDefault()): Week {
        val all = items(risingSign, fromMs, 7, timeZone = timeZone)
        val from = Instant.fromEpochMilliseconds(fromMs).toLocalDateTime(timeZone).date
        val lead = all.minByOrNull { WEIGHT[it.planet] ?: 9 }
        val ritual = all.firstOrNull { it.isMoon }?.let { ritualFor(it) }
        return Week(
            from = from,
            items = all,
            headline = lead?.title ?: "A quiet week in the sky",
            lines = if (all.isEmpty()) listOf("No planet changes sign this week. It is a good week to finish what you started.")
            else all.map { "${dayLabel(it.on)}: ${it.title}. ${it.body}" },
            practice = ritual?.steps?.first() ?: "Five minutes of the breathing meditation, once this week.",
            practicePage = ritual?.practicePage ?: "orba",
            prompt = lead?.prompt ?: HOUSE_PROMPTS[(from.dayOfYear / 7) % 12],
        )
    }

    // ── Search ────────────────────────────────────────────────────────────────

    private fun siderealSign(planet: String, jd: Double): Int? {
        val tropical = PlanetaryTransitEngine.tropicalLongitudeOf(planet, jd) ?: return null
        val sidereal = PlanetaryTransitEngine.norm360(tropical - PlanetaryTransitEngine.ayanamsaAt(jd))
        return floor(sidereal / 30.0).toInt() % 12
    }

    private fun dateOf(jd: Double, timeZone: TimeZone): LocalDate {
        val ms = ((jd - 2_440_587.5) * 86_400_000.0).toLong()
        return Instant.fromEpochMilliseconds(ms).toLocalDateTime(timeZone).date
    }

    private fun ingresses(planet: String, start: Double, end: Double, rising: Int?, tz: TimeZone): List<Item> {
        val step = STEP_DAYS[planet] ?: return emptyList()
        val out = mutableListOf<Item>()
        var jd = start
        var sign = siderealSign(planet, jd) ?: return emptyList()
        while (jd < end) {
            val next = minOf(jd + step, end)
            val nextSign = siderealSign(planet, next) ?: break
            if (nextSign != sign) {
                var lo = jd
                var hi = next
                repeat(30) {
                    val mid = (lo + hi) / 2
                    if (siderealSign(planet, mid) == sign) lo = mid else hi = mid
                }
                val backwards = ((nextSign - sign + 12) % 12) == 11
                out += ingressItem(planet, nextSign, dateOf(hi, tz), backwards, rising)
                sign = nextSign
            }
            jd = next
        }
        return out
    }

    private fun elongation(jd: Double): Double = PlanetaryTransitEngine.norm360(
        (PlanetaryTransitEngine.tropicalLongitudeOf("Moon", jd) ?: 0.0) -
            (PlanetaryTransitEngine.tropicalLongitudeOf("Sun", jd) ?: 0.0)
    )

    private fun lunations(start: Double, end: Double, rising: Int?, tz: TimeZone): List<Item> {
        val out = mutableListOf<Item>()
        var jd = start
        var prev = elongation(jd)
        while (jd < end) {
            val next = jd + 0.5
            val now = elongation(next)
            val crossedNew = prev > 300 && now < 60
            val crossedFull = prev < 180 && now >= 180
            if (crossedNew || crossedFull) {
                var lo = jd
                var hi = next
                repeat(30) {
                    val mid = (lo + hi) / 2
                    val e = elongation(mid)
                    val past = if (crossedNew) e < 60 else e >= 180
                    if (past) hi = mid else lo = mid
                }
                val sign = siderealSign("Moon", hi) ?: 0
                out += lunationItem(if (crossedNew) Kind.NEW_MOON else Kind.FULL_MOON, sign, dateOf(hi, tz), rising)
            }
            prev = now
            jd = next
        }
        return out
    }

    // ── Copy ──────────────────────────────────────────────────────────────────

    private fun ingressItem(planet: String, sign: Int, on: LocalDate, retro: Boolean, rising: Int?): Item {
        val house = houseOf(sign, rising)
        val signName = SIGNS[sign]
        val verb = VERBS[planet] ?: "moves through"
        val lasts = LASTS[planet] ?: ""
        val again = if (retro) " again" else ""
        val title = if (house != null) "$planet enters your ${ordinal(house)} house$again"
        else "$planet enters $signName$again"
        val body = if (house != null) "$planet $verb ${HOUSE_THEMES[house - 1]}. It stays $lasts."
        else "$planet $verb the part of your chart in $signName. It stays $lasts. Add your birth time to see which part of your life it touches."
        val prompt = house?.let { HOUSE_PROMPTS[it - 1] } ?: "What would I like to begin while $planet is in $signName?"
        return Item(Kind.INGRESS, planet, sign, signName, house, on, retro, title, body, prompt, lasts)
    }

    private fun lunationItem(kind: Kind, sign: Int, on: LocalDate, rising: Int?): Item {
        val house = houseOf(sign, rising)
        val signName = SIGNS[sign]
        val name = if (kind == Kind.NEW_MOON) "New Moon" else "Full Moon"
        val title = if (house != null) "$name in your ${ordinal(house)} house" else "$name in $signName"
        val theme = house?.let { HOUSE_THEMES[it - 1] }
        val body = when {
            kind == Kind.NEW_MOON && theme != null -> "A fresh start for $theme. Plant one small intention."
            kind == Kind.NEW_MOON -> "A fresh start. Plant one small intention."
            theme != null -> "Something around $theme comes to light. Notice it, then let one thing go."
            else -> "Something comes to light. Notice it, then let one thing go."
        }
        val prompt = house?.let { HOUSE_PROMPTS[it - 1] }
            ?: if (kind == Kind.NEW_MOON) "What do I want to begin this month?" else "What am I ready to let go of?"
        return Item(kind, "Moon", sign, signName, house, on, false, title, body, prompt, "")
    }

    private val WEEKDAYS = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    private fun dayLabel(date: LocalDate): String = WEEKDAYS[date.dayOfWeek.ordinal]
}
