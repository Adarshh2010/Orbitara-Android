package com.orbitara.astrology.data.reports

import com.orbitara.astrology.data.PlanetaryTransitEngine
import com.orbitara.astrology.data.Transit2027Engine
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos

/**
 * The facts of "Your 2027", in the Western (tropical) zodiac.
 *
 * Pure arithmetic over [PlanetaryTransitEngine]'s series: no network, deterministic, a few
 * hundred thousand longitude evaluations at most. Run it on Dispatchers.Default.
 *
 * The sky itself (stays, stations, retrogrades, ingresses, lunations, eclipses) does not depend
 * on the reader and is computed once per process; only houses and personal hits are per chart.
 */
object Year2027Facts {

    const val YEAR = 2027
    private val YEAR_START: LocalDate = LocalDate.of(YEAR, 1, 1)
    private val YEAR_END: LocalDate = LocalDate.of(YEAR, 12, 31)

    /** Most personal hits listed in one month; the Sun's are dropped first when over. */
    private const val MAX_PERSONAL_PER_MONTH = 10

    private val ASPECTS: List<Pair<Double, String>> = listOf(
        0.0 to "conjunct",
        60.0 to "sextile",
        90.0 to "square",
        120.0 to "trine",
        180.0 to "opposite",
    )

    private val STATION_PLANETS = listOf("Mercury", "Venus", "Mars", "Jupiter", "Saturn")
    private val INGRESS_PLANETS = listOf("Sun", "Mercury", "Venus", "Mars")
    private val TRANSITING = listOf("Sun", "Venus", "Mars", "Jupiter", "Saturn")

    // ── Plumbing ────────────────────────────────────────────────────────────────

    private fun lon(body: String, jd: Double): Double =
        PlanetaryTransitEngine.tropicalLongitudeOf(body, jd) ?: 0.0

    private fun speed(body: String, jd: Double): Double = PlanetaryTransitEngine.tropicalSpeed(body, jd)

    private fun noon(date: LocalDate): Double = WesternCharts.jdOf(date, 12.0)

    private fun dateOf(jd: Double): LocalDate = WesternCharts.dateOfJd(jd)

    private fun signIdx(longitude: Double): Int = WesternCharts.signIndexOf(longitude)

    private fun inYear(d: LocalDate): Boolean = !d.isBefore(YEAR_START) && !d.isAfter(YEAR_END)

    // ── Chart-independent sky ────────────────────────────────────────────────────

    private data class Segment(val planet: String, val signIndex: Int, val fromJd: Double?, val toJd: Double?)

    private data class Station(val planet: String, val jd: Double, val retrograde: Boolean, val sign: String) {
        val date: LocalDate get() = WesternCharts.dateOfJd(jd)
    }

    private data class Ingress(val planet: String, val date: LocalDate, val sign: String, val backwards: Boolean)

    private data class Lun(val jd: Double, val date: LocalDate, val full: Boolean, val sign: String)

    private data class Ecl(val date: LocalDate, val type: String, val sign: String, val newMoon: Boolean)

    private data class Sky(
        val jupiter: List<Segment>,
        val saturn: List<Segment>,
        val stations: List<Station>,
        val retrogrades: List<RetrogradeSpan>,
        val ingresses: List<Ingress>,
        val lunations: List<Lun>,
        val eclipses: List<Ecl>,
        val sunSigns: List<List<String>>,   // index 0 = January
    )

    private val sky: Sky by lazy { computeSky() }

    /** Every sign stay of [planet] across [from]..[to] (daily scan at noon UTC, bisected). */
    private fun segments(planet: String, from: LocalDate, to: LocalDate): List<Segment> {
        val out = mutableListOf<Segment>()
        var prevJd = noon(from)
        var current = signIdx(lon(planet, prevJd))
        var segStart: Double? = null
        var d = from.plusDays(1)
        while (!d.isAfter(to)) {
            val t = noon(d)
            val s = signIdx(lon(planet, t))
            if (s != current) {
                var lo = prevJd
                var hi = t
                repeat(30) {
                    val mid = (lo + hi) / 2.0
                    if (signIdx(lon(planet, mid)) == current) lo = mid else hi = mid
                }
                out += Segment(planet, current, segStart, hi)
                segStart = hi
                current = s
            }
            prevJd = t
            d = d.plusDays(1)
        }
        out += Segment(planet, current, segStart, null)
        return out
    }

    /** Stations of [planet] across [from]..[to], plus whether it was retrograde at [from]. */
    private fun stations(planet: String, from: LocalDate, to: LocalDate): Pair<List<Station>, Boolean> {
        val out = mutableListOf<Station>()
        var prevJd = noon(from)
        var prev = speed(planet, prevJd)
        val startRetro = prev < 0.0
        var d = from.plusDays(1)
        while (!d.isAfter(to)) {
            val t = noon(d)
            val cur = speed(planet, t)
            if ((prev > 0.0 && cur <= 0.0) || (prev < 0.0 && cur >= 0.0)) {
                val retrograde = prev > 0.0
                var lo = prevJd
                var hi = t
                repeat(30) {
                    val mid = (lo + hi) / 2.0
                    val s = speed(planet, mid)
                    if ((retrograde && s > 0.0) || (!retrograde && s < 0.0)) lo = mid else hi = mid
                }
                out += Station(planet, hi, retrograde, WesternCharts.signOf(lon(planet, hi)))
            }
            if (cur != 0.0) {
                prev = cur
                prevJd = t
            }
            d = d.plusDays(1)
        }
        return out to startRetro
    }

    private fun retrogradeSpans(planet: String, list: List<Station>, startRetro: Boolean, scanStart: LocalDate): List<RetrogradeSpan> {
        val out = mutableListOf<RetrogradeSpan>()
        var retro = startRetro
        var openFrom: LocalDate? = if (startRetro) scanStart else null
        var openSign: String = WesternCharts.signOf(lon(planet, noon(scanStart)))
        for (st in list.sortedBy { it.jd }) {
            if (st.retrograde && !retro) {
                retro = true
                openFrom = st.date
                openSign = st.sign
            } else if (!st.retrograde && retro) {
                openFrom?.let { out += RetrogradeSpan(planet, openSign, it, st.date) }
                retro = false
                openFrom = null
            }
        }
        if (retro) openFrom?.let { out += RetrogradeSpan(planet, openSign, it, null) }
        return out
    }

    private fun elongation(jd: Double): Double =
        WesternCharts.norm360(lon("Moon", jd) - lon("Sun", jd))

    /** Every New and Full Moon whose UTC date falls in 2027. */
    private fun lunations(): List<Lun> {
        val out = mutableListOf<Lun>()
        val step = 0.05
        var t = WesternCharts.jdOf(YEAR_START.minusDays(2), 0.0)
        val end = WesternCharts.jdOf(YEAR_END.plusDays(2), 0.0)
        var prev = elongation(t)
        while (t + step <= end) {
            val next = t + step
            val cur = elongation(next)
            if (cur < prev && prev - cur > 180.0) {
                // New Moon: elongation wraps from ~360 to ~0.
                var lo = t
                var hi = next
                repeat(40) {
                    val mid = (lo + hi) / 2.0
                    if (elongation(mid) > 180.0) lo = mid else hi = mid
                }
                out += Lun(hi, dateOf(hi), false, WesternCharts.signOf(lon("Moon", hi)))
            } else if (prev < 180.0 && cur >= 180.0) {
                var lo = t
                var hi = next
                repeat(40) {
                    val mid = (lo + hi) / 2.0
                    if (elongation(mid) < 180.0) lo = mid else hi = mid
                }
                out += Lun(hi, dateOf(hi), true, WesternCharts.signOf(lon("Moon", hi)))
            }
            prev = cur
            t = next
        }
        return out.filter { inYear(it.date) }.sortedBy { it.jd }
    }

    /** Geocentric Moon distance in km, main terms of Meeus ch. 47. */
    private fun moonDistanceKm(jd: Double): Double {
        val t = (jd - 2_451_545.0) / 36_525.0
        val d = Math.toRadians(297.8501921 + 445267.1114034 * t)
        val m = Math.toRadians(357.5291092 + 35999.0502909 * t)
        val mp = Math.toRadians(134.9633964 + 477198.8675055 * t)
        val f = Math.toRadians(93.2720950 + 483202.0175233 * t)
        val sum = -20905355.0 * cos(mp) -
            3699111.0 * cos(2 * d - mp) -
            2955968.0 * cos(2 * d) -
            569925.0 * cos(2 * mp) +
            48888.0 * cos(m) -
            3149.0 * cos(2 * f) +
            246158.0 * cos(2 * d - 2 * mp) -
            152138.0 * cos(2 * d - m - mp) -
            170733.0 * cos(2 * d + mp) -
            204586.0 * cos(2 * d - m) -
            129620.0 * cos(mp - m) +
            108743.0 * cos(d) +
            104755.0 * cos(m + mp)
        return 385000.56 + sum / 1000.0
    }

    /** Earth–Sun distance in AU. */
    private fun sunDistanceAu(jd: Double): Double {
        val g = Math.toRadians(357.529 + 0.98560028 * (jd - 2_451_545.0))
        return 1.00014 - 0.01671 * cos(g) - 0.00014 * cos(2 * g)
    }

    /**
     * Total or annular, from the ratio of the Moon's apparent size to the Sun's at the New
     * Moon. Inside a 1% band either way (a hybrid, or too close for this series) it stays a
     * plain "solar eclipse".
     */
    private fun centralSolarType(jd: Double): String {
        val moonSd = asin(1737.4 / moonDistanceKm(jd))
        val sunSd = asin(695_700.0 / (sunDistanceAu(jd) * 149_597_870.7))
        val k = moonSd / sunSd
        return when {
            k >= 1.01 -> "total solar eclipse"
            k <= 0.99 -> "annular solar eclipse"
            else -> "solar eclipse"
        }
    }

    private fun eclipses(lunations: List<Lun>): List<Ecl> {
        val raw = runCatching { Transit2027Engine.compute().eclipses }.getOrDefault(emptyList())
        return raw.mapNotNull { e ->
            if (!inYear(e.date)) return@mapNotNull null
            val solar = e.solar
            // An unconfident syzygy beyond the outer eclipse limit is most likely no eclipse at
            // all (2027-01-22 is one): leave it out rather than call it an eclipse season.
            if (!e.confident && abs(e.latitudeDeg) > (if (solar) 1.57 else 1.55)) return@mapNotNull null
            val lun = lunations
                .filter { it.full == !solar && abs(ChronoUnit.DAYS.between(it.date, e.date)) <= 1 }
                .minByOrNull { abs(ChronoUnit.DAYS.between(it.date, e.date)) }
            val jd = lun?.jd ?: noon(e.date)
            val date = lun?.date ?: e.date
            // A solar eclipse sits in the Sun's sign; a lunar one is named by the Moon's, which
            // is opposite the Sun. Both from the tropical Sun, so the eclipse and its lunation
            // can never disagree.
            val sunLon = lon("Sun", jd)
            val sign = WesternCharts.signOf(if (solar) sunLon else sunLon + 180.0)
            val type = if (!e.confident) {
                if (solar) "eclipse season New Moon" else "eclipse season Full Moon"
            } else when (e.kind) {
                Transit2027Engine.EclipseKind.SOLAR_CENTRAL -> centralSolarType(jd)
                Transit2027Engine.EclipseKind.SOLAR_PARTIAL -> "partial solar eclipse"
                Transit2027Engine.EclipseKind.LUNAR_TOTAL -> "total lunar eclipse"
                Transit2027Engine.EclipseKind.LUNAR_PARTIAL -> "partial lunar eclipse"
                Transit2027Engine.EclipseKind.LUNAR_PENUMBRAL -> "penumbral lunar eclipse"
            }
            Ecl(date, type, sign, newMoon = solar)
        }.distinctBy { it.date }.sortedBy { it.date }
    }

    private fun computeSky(): Sky {
        val wideFrom = LocalDate.of(2026, 1, 1)
        val wideTo = LocalDate.of(2028, 12, 31)
        val jupiter = segments("Jupiter", wideFrom, wideTo)
        val saturn = segments("Saturn", wideFrom, wideTo)

        val stationFrom = LocalDate.of(2026, 6, 1)
        val stationTo = LocalDate.of(2028, 6, 30)
        val allStations = mutableListOf<Station>()
        val spans = mutableListOf<RetrogradeSpan>()
        for (p in STATION_PLANETS) {
            val (list, startRetro) = stations(p, stationFrom, stationTo)
            allStations += list
            spans += retrogradeSpans(p, list, startRetro, stationFrom)
        }
        val retrogrades = spans
            .filter { !it.from.isAfter(YEAR_END) && (it.to == null || !it.to.isBefore(YEAR_START)) }
            .sortedWith(compareBy<RetrogradeSpan> { it.from }.thenBy { it.planet })

        val ingresses = mutableListOf<Ingress>()
        for (p in INGRESS_PLANETS) {
            val segs = segments(p, YEAR_START.minusDays(3), YEAR_END.plusDays(3))
            for (i in 1 until segs.size) {
                val b = segs[i].fromJd ?: continue
                val date = dateOf(b)
                if (!inYear(date)) continue
                ingresses += Ingress(p, date, WesternCharts.SIGNS[segs[i].signIndex], speed(p, b) < 0.0)
            }
        }
        for (segs in listOf(jupiter, saturn)) {
            for (s in segs) {
                val b = s.fromJd ?: continue
                val date = dateOf(b)
                if (!inYear(date)) continue
                ingresses += Ingress(s.planet, date, WesternCharts.SIGNS[s.signIndex], speed(s.planet, b) < 0.0)
            }
        }

        val luns = lunations()

        val sunSigns = (1..12).map { m ->
            val start = LocalDate.of(YEAR, m, 1)
            val end = start.plusMonths(1).minusDays(1)
            val out = mutableListOf<String>()
            var d = start
            while (!d.isAfter(end)) {
                val s = WesternCharts.signOf(lon("Sun", noon(d)))
                if (out.lastOrNull() != s) out += s
                d = d.plusDays(1)
            }
            out.toList()
        }

        return Sky(
            jupiter = jupiter,
            saturn = saturn,
            stations = allStations.filter { inYear(it.date) }.sortedBy { it.jd },
            retrogrades = retrogrades,
            ingresses = ingresses.sortedWith(compareBy<Ingress> { it.date }.thenBy { it.planet }),
            lunations = luns,
            eclipses = eclipses(luns),
            sunSigns = sunSigns,
        )
    }

    // ── Per reader ───────────────────────────────────────────────────────────────

    internal fun toneFor(transiting: String, aspect: String): Tone = when (aspect) {
        "trine", "sextile" -> Tone.GOOD
        "square", "opposite" -> Tone.CARE
        else -> if (transiting == "Mars" || transiting == "Saturn") Tone.CARE else Tone.GOOD
    }

    private fun orbLimit(transiting: String): Double =
        if (transiting == "Jupiter" || transiting == "Saturn") 1.5 else 1.0

    /** Every exact transit to the reader's Sun, Venus, Moon (if certain) and Rising (if known) in 2027. */
    private fun personalHits(chart: WesternChart): List<PersonalHit> {
        val natal = LinkedHashMap<String, Double>()
        natal["Sun"] = chart.sun.longitude
        chart.placements["Venus"]?.let { natal["Venus"] = it.longitude }
        if (chart.moonCertain) chart.placements["Moon"]?.let { natal["Moon"] = it.longitude }
        chart.rising?.let { natal["Rising"] = it.longitude }

        val days = ArrayList<LocalDate>()
        var d = YEAR_START.minusDays(1)
        while (!d.isAfter(YEAR_END.plusDays(1))) {
            days += d
            d = d.plusDays(1)
        }

        val out = mutableListOf<PersonalHit>()
        for (t in TRANSITING) {
            val lons = DoubleArray(days.size) { i -> lon(t, noon(days[i])) }
            val limit = orbLimit(t)
            for ((point, natalLon) in natal) {
                for ((angle, name) in ASPECTS) {
                    val orb = DoubleArray(days.size) { i ->
                        abs(PlanetaryTransitEngine.angularSeparation(lons[i], natalLon) - angle)
                    }
                    for (i in 1 until days.size - 1) {
                        if (orb[i] < limit && orb[i] <= orb[i - 1] && orb[i] < orb[i + 1]) {
                            out += PersonalHit(days[i], t, name, point, toneFor(t, name))
                        }
                    }
                }
            }
        }
        return out.filter { inYear(it.date) }
            .sortedWith(compareBy<PersonalHit> { it.date }.thenBy { it.transiting }.thenBy { it.natalPoint })
    }

    private fun stationLabel(s: Station): String =
        "${s.planet} turns ${if (s.retrograde) "retrograde" else "direct"} in ${s.sign}"

    private fun ingressLabel(i: Ingress): String =
        if (i.backwards) "${i.planet} moves back into ${i.sign}" else "${i.planet} enters ${i.sign}"

    private fun eclipseLabel(e: Ecl): String =
        "${e.type.replaceFirstChar { it.uppercase() }} in ${e.sign}"

    private fun hitEvent(h: PersonalHit): SkyEvent = SkyEvent(h.date, h.label, h.tone)

    /** Up to three items, in priority order, no two within three days, then by date. */
    private fun pickSpread(candidates: List<SkyEvent>): List<SkyEvent> {
        val chosen = mutableListOf<SkyEvent>()
        for (c in candidates) {
            if (chosen.size >= 3) break
            if (chosen.any { it.label == c.label && it.date == c.date }) continue
            if (chosen.any { abs(ChronoUnit.DAYS.between(it.date, c.date)) <= 3 }) continue
            chosen += c
        }
        return chosen.sortedBy { it.date }
    }

    private val GOOD_HIT_RANK = mapOf("Jupiter" to 0, "Venus" to 1, "Sun" to 2, "Saturn" to 3, "Mars" to 4)
    private val CARE_HIT_RANK = mapOf("Saturn" to 0, "Mars" to 1, "Sun" to 2, "Jupiter" to 3, "Venus" to 4)
    private val PERSONAL_KEEP_RANK = mapOf("Venus" to 0, "Mars" to 1, "Sun" to 2)

    fun build(chart: WesternChart, locale: String): YearFacts {
        val s = sky
        val rising = chart.rising
        val baseSign = rising?.sign ?: chart.sun.sign
        val houseBasis = if (rising != null) "rising" else "sun"
        fun house(sign: String): Int = WesternCharts.houseFrom(baseSign, sign)

        fun stays(segs: List<Segment>, planet: String): List<SignStay> {
            val yearStartJd = WesternCharts.jdOf(YEAR_START, 0.0)
            val yearEndJd = WesternCharts.jdOf(YEAR_END.plusDays(1), 0.0)
            return segs.filter { seg ->
                (seg.toJd == null || seg.toJd > yearStartJd) && (seg.fromJd == null || seg.fromJd < yearEndJd)
            }.map { seg ->
                val sign = WesternCharts.SIGNS[seg.signIndex]
                SignStay(
                    planet = planet,
                    sign = sign,
                    from = seg.fromJd?.let(::dateOf),
                    to = seg.toJd?.let(::dateOf),
                    house = house(sign),
                )
            }
        }

        val jupiter = stays(s.jupiter, "Jupiter")
        val saturn = stays(s.saturn, "Saturn")

        val eclipses = s.eclipses.map { EclipseFact(it.date, it.type, it.sign, house(it.sign)) }
        val eclipseDates = s.eclipses.map { it.date }.toSet()

        val allHits = personalHits(chart)
        val yearHits = allHits.filter { it.transiting == "Jupiter" || it.transiting == "Saturn" }
        val fastHits = allHits.filter { it.transiting == "Sun" || it.transiting == "Venus" || it.transiting == "Mars" }

        val stationEvents = s.stations.map { st ->
            SkyEvent(st.date, stationLabel(st), if (st.retrograde) Tone.CARE else Tone.GOOD)
        }
        val ingressEvents = s.ingresses.map { i ->
            val tone = if (i.planet == "Venus" || i.planet == "Jupiter") Tone.GOOD else Tone.NEUTRAL
            SkyEvent(i.date, ingressLabel(i), tone)
        }
        val eclipseEvents = s.eclipses.map { SkyEvent(it.date, eclipseLabel(it), Tone.CARE) }

        val months = (1..12).map { m ->
            val start = LocalDate.of(YEAR, m, 1)
            val end = start.plusMonths(1).minusDays(1)
            fun inMonth(d: LocalDate): Boolean = !d.isBefore(start) && !d.isAfter(end)

            val luns = s.lunations.filter { inMonth(it.date) }
            val news = luns.filter { !it.full }
            val fulls = luns.filter { it.full }
            val newMoon = news.firstOrNull()?.let { Lunation(it.date, false, it.sign, house(it.sign)) }
            val fullMoon = fulls.firstOrNull()?.let { Lunation(it.date, true, it.sign, house(it.sign)) }
            val extraLunations = news.drop(1).map { SkyEvent(it.date, "New Moon in ${it.sign}", Tone.GOOD) } +
                fulls.drop(1).map { SkyEvent(it.date, "Full Moon in ${it.sign}", Tone.NEUTRAL) }

            val events = (ingressEvents + stationEvents + eclipseEvents + extraLunations)
                .filter { inMonth(it.date) }
                .sortedWith(compareBy<SkyEvent> { it.date }.thenBy { it.label })

            val retroActive = s.retrogrades.filter { r ->
                !r.from.isAfter(end) && (r.to == null || !r.to.isBefore(start))
            }

            var personal = fastHits.filter { inMonth(it.date) }
            if (personal.size > MAX_PERSONAL_PER_MONTH) {
                personal = personal
                    .sortedWith(compareBy<PersonalHit> { PERSONAL_KEEP_RANK[it.transiting] ?: 9 }.thenBy { it.date })
                    .take(MAX_PERSONAL_PER_MONTH)
            }
            personal = personal.sortedWith(compareBy<PersonalHit> { it.date }.thenBy { it.transiting })

            val monthHits = allHits.filter { inMonth(it.date) }

            // Best days: the New Moon (unless it is an eclipse), then good transits to the
            // reader's chart (Jupiter and Venus first), then the month's good sky events.
            val bestCandidates = mutableListOf<SkyEvent>()
            newMoon?.takeIf { nm -> eclipseDates.none { abs(ChronoUnit.DAYS.between(it, nm.date)) <= 1 } }
                ?.let { bestCandidates += SkyEvent(it.date, "New Moon in ${it.sign}", Tone.GOOD) }
            monthHits.filter { it.tone == Tone.GOOD }
                .sortedWith(compareBy<PersonalHit> { GOOD_HIT_RANK[it.transiting] ?: 9 }.thenBy { it.date })
                .forEach { bestCandidates += hitEvent(it) }
            events.filter { it.tone == Tone.GOOD }.forEach { bestCandidates += it }

            // Care days: eclipses, then hard transits (Saturn and Mars first), then
            // retrograde stations and any other care events.
            val careCandidates = mutableListOf<SkyEvent>()
            events.filter { it.tone == Tone.CARE && it.date in eclipseDates }.forEach { careCandidates += it }
            val careHits = monthHits.filter { it.tone == Tone.CARE }
                .sortedWith(compareBy<PersonalHit> { CARE_HIT_RANK[it.transiting] ?: 9 }.thenBy { it.date })
            careHits.filter { it.transiting == "Saturn" || it.transiting == "Mars" }.forEach { careCandidates += hitEvent(it) }
            events.filter { it.tone == Tone.CARE && it.date !in eclipseDates }.forEach { careCandidates += it }
            careHits.filter { it.transiting != "Saturn" && it.transiting != "Mars" }.forEach { careCandidates += hitEvent(it) }

            MonthFacts(
                month = m,
                sunSigns = s.sunSigns[m - 1],
                newMoon = newMoon,
                fullMoon = fullMoon,
                events = events,
                retrogradesActive = retroActive,
                personal = personal,
                bestDays = pickSpread(bestCandidates),
                careDays = pickSpread(careCandidates),
            )
        }

        return YearFacts(
            name = chart.name,
            locale = locale,
            chart = chart,
            houseBasis = houseBasis,
            jupiter = jupiter,
            saturn = saturn,
            retrogrades = s.retrogrades,
            eclipses = eclipses,
            yearHits = yearHits,
            months = months,
        )
    }
}

// ── JSON (the year2027 facts block of POST /report-writing) ─────────────────────

internal fun Tone.jsonName(): String = name.lowercase()

private fun LocalDate?.jsonOrNull(): Any = this?.toString() ?: JSONObject.NULL

private fun SkyEvent.toJson(): JSONObject = JSONObject()
    .put("date", date.toString())
    .put("text", label)
    .put("tone", tone.jsonName())

private fun PersonalHit.toJson(): JSONObject = JSONObject()
    .put("date", date.toString())
    .put("text", label)
    .put("tone", tone.jsonName())

private fun Lunation?.lunationJson(): Any = this?.let {
    JSONObject().put("date", it.date.toString()).put("sign", it.sign).put("house", it.house)
} ?: JSONObject.NULL

private fun <T> List<T>.jsonArray(map: (T) -> Any): JSONArray {
    val arr = JSONArray()
    for (item in this) arr.put(map(item))
    return arr
}

fun YearFacts.toJson(): JSONObject {
    val c = chart
    fun body(name: String): Any = c.placements[name]?.sign ?: JSONObject.NULL
    val natal = JSONObject()
        .put("sun", c.sun.sign)
        .put("moon", if (c.moonCertain) body("Moon") else JSONObject.NULL)
        .put("rising", c.rising?.sign ?: JSONObject.NULL)
        .put("mercury", body("Mercury"))
        .put("venus", body("Venus"))
        .put("mars", body("Mars"))
        .put("jupiter", body("Jupiter"))
        .put("saturn", body("Saturn"))

    fun stay(s: SignStay): JSONObject = JSONObject()
        .put("sign", s.sign)
        .put("from", s.from.jsonOrNull())
        .put("to", s.to.jsonOrNull())
        .put("house", s.house)

    return JSONObject()
        .put("name", name)
        .put("locale", locale)
        .put("houseBasis", houseBasis)
        .put("natal", natal)
        .put("jupiter", jupiter.jsonArray { stay(it) })
        .put("saturn", saturn.jsonArray { stay(it) })
        .put("retrogrades", retrogrades.jsonArray { r ->
            JSONObject()
                .put("planet", r.planet)
                .put("sign", r.sign)
                .put("from", r.from.toString())
                .put("to", r.to.jsonOrNull())
        })
        .put("eclipses", eclipses.jsonArray { e ->
            JSONObject()
                .put("date", e.date.toString())
                .put("type", e.type)
                .put("sign", e.sign)
                .put("house", e.house)
        })
        .put("yearHits", yearHits.jsonArray { it.toJson() })
        .put("months", months.jsonArray { m ->
            JSONObject()
                .put("month", m.month)
                .put("sunSigns", m.sunSigns.jsonArray { it })
                .put("newMoon", m.newMoon.lunationJson())
                .put("fullMoon", m.fullMoon.lunationJson())
                .put("events", m.events.jsonArray { it.toJson() })
                .put("retrogradesActive", m.retrogradesActive.jsonArray { "${it.planet} in ${it.sign}" })
                .put("personal", m.personal.jsonArray { it.toJson() })
                .put("bestDays", m.bestDays.jsonArray { it.toJson() })
                .put("careDays", m.careDays.jsonArray { it.toJson() })
        })
}
