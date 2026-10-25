package com.orbitara.astrology.data.reports

import com.orbitara.astrology.data.BirthClock
import com.orbitara.astrology.data.PlanetaryTransitEngine
import com.orbitara.astrology.data.LocalNatalChart
import com.orbitara.astrology.data.westernView
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.datetime.offsetAt
import kotlinx.datetime.UtcOffset
import kotlinx.serialization.json.*

/** Platform boundary for report facts. Coordinates and the historical time zone come from iOS. */
object ReportFacts {
    fun year(chart: WesternChart, locale: String): YearFacts = Year2027Facts.build(chart, locale)

    fun natal(name: String, birthDate: String, time24: String?, zoneId: String?, latitude: Double?, longitude: Double?): NatalFacts? {
        val western = chart(name, birthDate, time24, zoneId, latitude, longitude) ?: return null
        val date = western.birthDate
        val known = western.hasBirthTime
        val time = if (known) LocalTime.parse(BirthClock.normalize(time24)!!) else LocalTime(12, 0)
        val offset = if (known) TimeZone.of(zoneId!!).offsetAt(LocalDateTime(date, time).toInstant(TimeZone.of(zoneId))) else UtcOffset.ZERO
        val cast = LocalNatalChart.cast(date, time.toString(), offset, if (known) latitude!! else 0.0, if (known) longitude!! else 0.0)
            ?.westernView(date) ?: return null
        if (!western.moonCertain) cast.planets = cast.planets.filterNot { it.name == "Moon" }
        return NatalFactsBuilder.build(name, known, cast)
    }

    fun natalJson(f: NatalFacts, locale: String): String = buildJsonObject {
        put("name", f.name.trim().substringBefore(' ').take(60)); put("locale", locale.take(12)); put("birthTimeKnown", f.birthTimeKnown)
        f.rising?.let { put("rising", it) }
        put("placements", buildJsonArray { f.placements.forEach { p -> add(buildJsonObject {
            put("body", p.body); put("sign", p.sign)
            if (f.birthTimeKnown) p.house?.let { put("house", it) }
            p.degree?.let { put("degree", kotlin.math.floor(it * 10.0 + 0.5) / 10.0) }
            if (p.retrograde) put("retrograde", true)
            if (p.nakshatra.isNotBlank()) put("nakshatra", p.nakshatra.take(30))
        }) } })
        put("elements", buildJsonObject { f.elements.forEach { (k, v) -> put(k, v) } })
        put("aspects", buildJsonArray { f.aspects.take(14).forEach { a -> add(buildJsonObject {
            put("a", a.a); put("b", a.b); put("aspect", a.aspect.label.lowercase()); put("orb", kotlin.math.floor(a.orb * 10.0 + 0.5) / 10.0)
        }) } })
    }.toString()

    fun yearJson(f: YearFacts): String = buildJsonObject {
        fun date(d: LocalDate?) = d?.toString()?.let(::JsonPrimitive) ?: JsonNull
        fun event(d: LocalDate, label: String, tone: Tone) = buildJsonObject {
            put("date", d.toString()); put("text", label); put("tone", tone.name.lowercase())
        }
        fun lunation(l: Lunation?): JsonElement = l?.let { buildJsonObject { put("date", it.date.toString()); put("sign", it.sign); put("house", it.house) } } ?: JsonNull
        fun stays(stays: List<SignStay>) = buildJsonArray { stays.forEach { s -> add(buildJsonObject {
            put("sign", s.sign); put("from", date(s.from)); put("to", date(s.to)); put("house", s.house)
        }) } }
        put("name", f.name); put("locale", f.locale); put("houseBasis", f.houseBasis)
        put("natal", buildJsonObject {
            WesternCharts.BODIES.forEach { body ->
                put(body.lowercase(), (if (body == "Moon" && !f.chart.moonCertain) null else f.chart.placements[body]?.sign)?.let(::JsonPrimitive) ?: JsonNull)
            }
            put("rising", f.chart.rising?.sign?.let(::JsonPrimitive) ?: JsonNull)
        })
        put("jupiter", stays(f.jupiter)); put("saturn", stays(f.saturn))
        put("retrogrades", buildJsonArray { f.retrogrades.forEach { r -> add(buildJsonObject {
            put("planet", r.planet); put("sign", r.sign); put("from", date(r.from)); put("to", date(r.to))
        }) } })
        put("eclipses", buildJsonArray { f.eclipses.forEach { e -> add(buildJsonObject {
            put("date", e.date.toString()); put("type", e.type); put("sign", e.sign); put("house", e.house)
        }) } })
        put("yearHits", JsonArray(f.yearHits.map { event(it.date, it.label, it.tone) }))
        put("months", buildJsonArray { f.months.forEach { m -> add(buildJsonObject {
            put("month", m.month); put("sunSigns", JsonArray(m.sunSigns.map(::JsonPrimitive)))
            put("newMoon", lunation(m.newMoon)); put("fullMoon", lunation(m.fullMoon))
            put("events", JsonArray(m.events.map { event(it.date, it.label, it.tone) }))
            put("retrogradesActive", JsonArray(m.retrogradesActive.map { JsonPrimitive("${it.planet} in ${it.sign}") }))
            put("personal", JsonArray(m.personal.map { event(it.date, it.label, it.tone) }))
            put("bestDays", JsonArray(m.bestDays.map { event(it.date, it.label, it.tone) }))
            put("careDays", JsonArray(m.careDays.map { event(it.date, it.label, it.tone) }))
        }) } })
    }.toString()
    fun chart(name: String, birthDate: String, time24: String?, zoneId: String?, latitude: Double?, longitude: Double?): WesternChart? {
        val date = runCatching { LocalDate.parse(birthDate) }.getOrNull() ?: return null
        if (date.year !in 1900..2100) return null
        val time = BirthClock.normalize(time24)?.let { LocalTime.parse(it) }
        val zone = zoneId?.let { runCatching { TimeZone.of(it) }.getOrNull() }
        if (time == null || zone == null || latitude == null || longitude == null ||
            !latitude.isFinite() || !longitude.isFinite() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            return WesternCharts.castDate(name.trim(), date)
        }
        val epochMs = LocalDateTime(date, time).toInstant(zone).toEpochMilliseconds()
        val jd = PlanetaryTransitEngine.julianDay(epochMs)
        val placements = PlanetaryTransitEngine.tropicalLongitudes(jd).mapValues { (body, lon) -> WesternCharts.placement(body, lon) }
        val asc = WesternCharts.norm360(PlanetaryTransitEngine.ascendantSiderealDeg(jd, latitude, longitude) + PlanetaryTransitEngine.ayanamsaAt(jd))
        return WesternChart(name.trim(), date, placements, WesternCharts.placement("Rising", asc), true, true)
    }

    fun compatibility(user: WesternChart, partner: WesternChart, locale: String): CompatFacts =
        CompatibilityFactsBuilder.build(user, partner, locale)

    private fun person(c: WesternChart): JsonObject = buildJsonObject {
        put("name", c.name)
        put("birthDate", c.birthDate.toString())
        for (body in WesternCharts.BODIES) {
            val sign = if (body == "Moon" && !c.moonCertain) null else c.placements[body]?.sign
            put(body.lowercase(), sign?.let(::JsonPrimitive) ?: JsonNull)
        }
    }

    /** The same facts contract as Android CompatFacts.toJson; no calculated facts live in Swift. */
    fun json(f: CompatFacts): String = buildJsonObject {
        put("locale", f.locale)
        put("user", person(f.user))
        put("partner", person(f.partner))
        put("score", f.score)
        put("verdict", f.verdict)
        put("sunAspect", f.sunAspect)
        put("elements", buildJsonObject { f.elements.forEach { (key, value) -> put(key, value) } })
        put("aspects", buildJsonArray {
            f.aspects.forEach { a -> add(buildJsonObject {
                put("user", a.userBody); put("partner", a.partnerBody); put("aspect", a.aspect)
                put("orb", a.orb); put("tone", a.tone.name.lowercase()); put("theme", a.theme)
            }) }
        })
    }.toString()
}
