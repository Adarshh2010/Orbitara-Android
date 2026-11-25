package com.orbitara.astrology.data.reports

import kotlinx.datetime.LocalDate

/*
 * Shared shapes for Orbitara's two paid reports ("Your 2027" and the compatibility report).
 *
 * Three layers, kept apart on purpose:
 *
 *  1. FACTS: everything that is calculated. Signs, dates, houses, aspects. Computed on the
 *     phone from the app's ephemeris in the Western (tropical) zodiac, the same zodiac as the
 *     reader's Sun sign, their big three and the free compatibility score. Nothing in a fact
 *     is written by a model.
 *  2. PROSE: the writing. GPT-4o (server side, /report-writing) turns the facts into the
 *     reader's own report. It never adds a date, a sign or an event: dates are laid out by the
 *     document next to the prose, and the server strips any sentence that contains a date.
 *  3. DOCUMENT: ReportDocument, laid out by ReportPdfRenderer. Built from facts plus prose, or
 *     from facts plus the on-device template when the writing is not available yet.
 */

// ─────────────────────────────────────────────────────────────────────────────
// Charts
// ─────────────────────────────────────────────────────────────────────────────

/** One body in a Western chart. [longitude] is tropical, 0 until 360. */
data class WesternPlacement(
    val body: String,
    val sign: String,
    val degreeInSign: Double,
    val longitude: Double,
)

/**
 * A Western birth chart, as far as the birth details allow.
 *
 * [rising] is null without a birth time and place. [moonCertain] is false when the Moon
 * changes sign during the birth day and no birth time is known: then the Moon's sign is not
 * stated anywhere in a report.
 */
data class WesternChart(
    val name: String,
    val birthDate: LocalDate,
    /** Sun, Moon, Mercury, Venus, Mars, Jupiter, Saturn. */
    val placements: Map<String, WesternPlacement>,
    val rising: WesternPlacement?,
    val moonCertain: Boolean,
    val hasBirthTime: Boolean,
) {
    val sun: WesternPlacement get() = placements.getValue("Sun")
    val moon: WesternPlacement? get() = placements["Moon"]?.takeIf { moonCertain }
}

// ─────────────────────────────────────────────────────────────────────────────
// Your 2027: facts
// ─────────────────────────────────────────────────────────────────────────────

enum class Tone { GOOD, CARE, NEUTRAL }

/** A dated sky event with a plain-English label, e.g. "Mercury turns retrograde in Pisces". */
data class SkyEvent(val date: LocalDate, val label: String, val tone: Tone)

/** A slow planet's stay in one sign, with the house it falls in for this reader. */
data class SignStay(
    val planet: String,
    val sign: String,
    val from: LocalDate?,   // null = began before 2027
    val to: LocalDate?,     // null = continues past 2027
    val house: Int,
)

data class RetrogradeSpan(val planet: String, val sign: String, val from: LocalDate, val to: LocalDate?)

data class EclipseFact(val date: LocalDate, val type: String, val sign: String, val house: Int)

/** A New or Full Moon, with the house it lights for this reader. */
data class Lunation(val date: LocalDate, val full: Boolean, val sign: String, val house: Int)

/**
 * A transit to the reader's own chart: e.g. "Jupiter trine your Sun", exact on [date].
 * [natalPoint] is "Sun", "Moon", "Venus" or "Rising".
 */
data class PersonalHit(
    val date: LocalDate,
    val transiting: String,
    val aspect: String,          // conjunct, sextile, square, trine, opposite
    val natalPoint: String,
    val tone: Tone,
) {
    val label: String get() = "$transiting $aspect your ${if (natalPoint == "Rising") "rising sign" else natalPoint}"
}

data class MonthFacts(
    val month: Int,                  // 1..12
    val sunSigns: List<String>,      // the Sun's signs during the month, in order
    val newMoon: Lunation?,
    val fullMoon: Lunation?,
    val events: List<SkyEvent>,      // ingresses, stations, eclipses in the month
    val retrogradesActive: List<RetrogradeSpan>,
    val personal: List<PersonalHit>,
    val bestDays: List<SkyEvent>,    // at most 3, drawn from GOOD events and hits
    val careDays: List<SkyEvent>,    // at most 3, drawn from CARE events and hits
)

data class YearFacts(
    val name: String,
    val locale: String,              // "en-US", "en-GB", ... for spelling
    val chart: WesternChart,
    /** "rising" when houses are counted from the rising sign, else "sun" (solar houses). */
    val houseBasis: String,
    val jupiter: List<SignStay>,
    val saturn: List<SignStay>,
    val retrogrades: List<RetrogradeSpan>,
    val eclipses: List<EclipseFact>,
    val yearHits: List<PersonalHit>,  // Jupiter and Saturn to the reader's chart, whole year
    val months: List<MonthFacts>,     // exactly 12
)

// ─────────────────────────────────────────────────────────────────────────────
// Compatibility: facts
// ─────────────────────────────────────────────────────────────────────────────

/** A contact between the two charts, e.g. "your Venus trine their Mars". */
data class CrossAspect(
    val userBody: String,
    val partnerBody: String,
    val aspect: String,       // conjunct, sextile, square, trine, opposite
    val orb: Double,
    val tone: Tone,
    val theme: String,        // "attraction", "feelings", "talking", "love", "friction", "long run"
)

data class CompatFacts(
    val locale: String,
    val user: WesternChart,
    val partner: WesternChart,
    /** Same number as the free screen (CompatibilityEngine.read on the two Sun signs). */
    val score: Int,
    val verdict: String,
    val sunAspect: String,    // how the two Sun signs relate, from CompatibilityEngine
    val elements: Map<String, Int>,   // combined Fire/Earth/Air/Water counts over 7 bodies each
    val aspects: List<CrossAspect>,   // strongest first, at most 12
)

// ─────────────────────────────────────────────────────────────────────────────
// Prose (returned by /report-writing; every field may be blank if a part failed)
// ─────────────────────────────────────────────────────────────────────────────

data class TitledText(val title: String, val body: String)

data class YearMonthProse(
    val month: Int,
    val title: String,
    val feel: String,        // two short paragraphs, separated by "\n\n"
    val love: String,
    val work: String,
    val money: String,
    val wellbeing: String,
    val bestDaysNote: String,
    val careDaysNote: String,
    val doThis: String,
    val line: String,
)

data class AreaProse(val body: String, val moves: List<String>)

data class YearProse(
    val openingTitle: String,
    val opening: List<String>,          // 3 paragraphs
    val themes: List<TitledText>,       // 3
    val months: List<YearMonthProse>,   // 12
    val love: AreaProse,
    val work: AreaProse,
    val money: AreaProse,
    val growth: AreaProse,
    val priorities: List<TitledText>,   // 3
    val letter: String,
)

data class ChapterProse(val title: String, val body: String, val extras: List<String>)

data class CompatProse(
    val openingTitle: String,
    val opening: List<String>,          // 3 paragraphs
    val attraction: ChapterProse,       // extras: 2 "try this" lines
    val feelings: ChapterProse,
    val talking: ChapterProse,
    val love: ChapterProse,
    val friction: ChapterProse,         // extras: 3 repair steps
    val longRun: ChapterProse,
    val together: ChapterProse,         // extras: 5 ideas made for these two
    val questions: List<String>,        // 5
    val letter: String,
    /** Closeness, chemistry and desire, tasteful and never graphic. Null in reports written before it. */
    val intimacy: ChapterProse? = null,
)
