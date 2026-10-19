package com.orbitara.astrology.data

import java.io.Serializable

/**
 * Presentation model for the "Your 2027" screens.
 *
 * ## This type is no longer the report's source of astronomy
 *
 * It once was, and its own documentation called the transits it carried "verified". They were
 * not. Two of the three it named do not survive checking:
 *
 *  - **"Saturn in Aries"** dated to April 2027 — sidereally Saturn enters Aries on 2027-06-06,
 *    retrogrades back into Pisces on 2027-10-16, and does not settle until 2028-02-26.
 *    Tropically it entered Aries in early 2026. April 2027 is right in neither frame.
 *  - **"Total Lunar Eclipse (Blood Moon)"** on 2027-02-20 — the Moon sits 0.95° from the
 *    ecliptic at that full moon, and a total umbral eclipse requires under 0.47°. 2027 contains
 *    no total lunar eclipse at all; February's event is penumbral.
 *
 * The August 2 solar eclipse is real. But a date a reader can check is the one kind of error
 * they can catch unaided, and catching one retroactively discredits every page they believed.
 *
 * So the PDF no longer reads its astronomy from here. [Transit2027Engine] computes the year's
 * ingresses, stations, retrograde windows and eclipses at generation time from the app's own
 * ephemeris, and [YearForecast2027DocumentBuilder] writes only from that. The fields below
 * drive in-app screens; anything astronomical in them is display copy, not a source of truth.
 */
data class YearForecast2027Data(
    val userName: String,
    val birthDate: String,
    val birthTime: String,
    val birthPlace: String,
    val sunSign: String,
    val sunDegree: Double,
    val moonSign: String,
    val moonDegree: Double,
    val ascendantSign: String,
    val ascendantDegree: Double,
    val nakshatra: String,
    val personalYearNumber: Int,
    val personalYearTheme: String,
    val personalYearEssence: String,
    val macroParadigmTitle: String,
    val macroParadigmText: String,
    val macroKeyTransits: List<MacroTransitHighlight>,
    val dharmaTitle: String,
    val dharmaHouseFocus: String,
    val dharmaProse: String,
    val dharmaAdvice: String,
    val synastryTitle: String,
    val synastryHouseFocus: String,
    val synastryProse: String,
    val synastryAdvice: String,
    val abundanceTitle: String,
    val abundanceHouseFocus: String,
    val abundanceProse: String,
    val abundanceAdvice: String,
    val vitalityTitle: String,
    val vitalityHouseFocus: String,
    val vitalityProse: String,
    val vitalityAdvice: String,
    val monthlyForecasts: List<MonthForecast2027>,
    val chronosCalendar: List<ChronosEvent2027>,
    val yearSynthesis: YearSynthesis2027,
    val personalAffirmation: String,
    val blessingProse: String,
    val coordinatesProvenance: List<CoordinateRecord>,
    // ── 28-Page Practical Guidance Upgrades ──
    val executiveSummary: YearExecutiveSummary = YearExecutiveSummary(),
    val growingInto: GrowingIntoSection = GrowingIntoSection(),
    val leavingBehind: LeavingBehindSection = LeavingBehindSection(),
    val personalPriorities: List<PriorityItem> = emptyList(),
    val relationshipGuide: RelationshipGuide2027 = RelationshipGuide2027(),
    val careerGuide: CareerGuide2027 = CareerGuide2027(),
    val moneyGuide: MoneyGuide2027 = MoneyGuide2027(),
    val energyGuide: EnergyGuide2027 = EnergyGuide2027(),
    val seasonalMatrix: List<SeasonalMatrixItem> = emptyList(),
    val seasonalChecklist: List<QuarterlyChecklist> = emptyList(),
    val biggestOpportunities: List<OpportunityItem> = emptyList(),
    val whatToWatchPitfalls: List<PitfallItem> = emptyList(),
    val closingReflectionQuote: String = "Your year isn't something you have to predict perfectly. It is something you get to participate in."
) : Serializable

/**
 * Dedicated month-by-month forecast model for Pages 11 through 22.
 * Each month occupies one full archival page answering practical life questions.
 */
data class MonthForecast2027(
    val monthNumber: Int, // 1..12
    val monthName: String, // e.g. "January 2027"
    val themeTitle: String, // e.g. "The Winter Solstice Threshold: Forging New Foundations"
    val rulingElement: String, // e.g. "Earth & Cardinal Initiation"
    val primaryTransit: String, // e.g. "Saturn ingress preparation, Mars-Jupiter sextile"
    val narrativeForecast: String, // Rich Tier-1 narrative covering vocation, relationships, and internal timing
    val careerTiming: String, // Vocation and practical manifestation advice
    val relationshipTiming: String, // Relational dynamics and emotional climate
    val auspiciousDates: String, // Exact dates for initiation, signing, and connection
    val cautionDates: String, // Exact dates to exercise patience and restraint
    val mindfulPractice: String, // Concrete contemplative / grounding practice
    // ── Section 30: 11 Practical Living Elements ──
    val feeling: String = "",
    val goodFor: String = "",
    val focus: String = "",
    val relationships: String = "",
    val workPurpose: String = "",
    val personalLife: String = "",
    val whatToWatch: String = "",
    val whatToAvoid: String = "",
    val practicalMove: String = "",
    val reflectionQuestion: String = "",
    val lineToRemember: String = "",
) : Serializable

data class YearExecutiveSummary(
    val theme: String = "Clarity before expansion.",
    val focus: String = "Build what actually matters.",
    val love: String = "Choose honesty over guessing.",
    val work: String = "Consistency beats scattered effort.",
    val personal: String = "Make space for a version of yourself that has outgrown old habits.",
    val watch: String = "Overcommitting because everything suddenly feels possible.",
    val remember: String = "You don't have to rush something just because it is possible.",
    val overviewProse: String = ""
) : Serializable

data class GrowingIntoSection(
    val title: String = "What You're Growing Into",
    val subtitle: String = "Evolutionary trajectory and emerging inner strengths",
    val emergingStrengths: List<Pair<String, String>> = emptyList(),
    val narrative: String = "",
    val practicalMove: String = ""
) : Serializable

data class LeavingBehindSection(
    val title: String = "What to Leave Behind",
    val subtitle: String = "Outgrown coping patterns, habits, and self-limiting beliefs",
    val outgrownPatterns: List<Pair<String, String>> = emptyList(),
    val narrative: String = "",
    val replacementAction: String = ""
) : Serializable

data class PriorityItem(
    val area: String,
    val focus: String,
    val whyItMatters: String,
    val dailyRhythm: String
) : Serializable

data class RelationshipGuide2027(
    val title: String = "Love & Relational Dynamics",
    val subtitle: String = "Navigating intimacy, space, and emotional clarity in 2027",
    val inRelationship: String = "",
    val ifSingle: String = "",
    val ifUncertain: String = "",
    val communicationKey: String = "",
    val repairPractice: String = ""
) : Serializable

data class CareerGuide2027(
    val title: String = "Career, Vocation & Sovereign Purpose",
    val subtitle: String = "Pacing ambition, building enduring equity, and avoiding burnout",
    val primaryFocus: String = "",
    val pacingAmbition: String = "",
    val launchWindows: String = "",
    val practicalChallenge: String = ""
) : Serializable

data class MoneyGuide2027(
    val title: String = "Resources, Planning & Material Stewardship",
    val subtitle: String = "Reflective budgeting, capital patience, and value alignment",
    val mindset: String = "",
    val liquidityPacing: String = "",
    val valueAudit: String = "",
    val ruleOfThumb: String = ""
) : Serializable

data class EnergyGuide2027(
    val title: String = "Your Vitality, Pace & Seasonal Capacity",
    val subtitle: String = "Protecting physical vitality without medical prescription",
    val seasonalArc: String = "",
    val restPeriods: String = "",
    val nonNegotiableHabits: List<String> = emptyList(),
    val groundingAnchor: String = ""
) : Serializable

data class SeasonalMatrixItem(
    val season: String,
    val window: String,
    val whenToPush: String,
    val whenToPause: String,
    val keyQuestion: String
) : Serializable

data class QuarterlyChecklist(
    val quarter: String,
    val title: String,
    val tasks: List<String>
) : Serializable

data class OpportunityItem(
    val frontier: String,
    val description: String,
    val howToSeize: String
) : Serializable

data class PitfallItem(
    val trap: String,
    val whatItLooksLike: String,
    val remedy: String
) : Serializable

/**
 * Visual Chronos Calendar entry for Page 23.
 */
data class ChronosEvent2027(
    val dateString: String,
    val phenomenon: String,
    val zodiacLocation: String,
    val personalImpact: String
) : Serializable

/**
 * High-value synthesis for Page 28: What to achieve, what to avoid, and the sacred anchor.
 */
data class YearSynthesis2027(
    val triumphsToAchieve: List<SynthesisItem>,
    val pitfallsToAvoid: List<SynthesisItem>,
    val goldenRule: String,
    val archivalSealNumber: String,
    val solarReturnIngressTime: String
) : Serializable

data class SynthesisItem(
    val title: String,
    val detail: String
) : Serializable

data class MacroTransitHighlight(
    val transitName: String,
    val window: String,
    val esotericMeaning: String
) : Serializable

data class CoordinateRecord(
    val celestialBody: String,
    val sign: String,
    val degreeDisplay: String,
    val house: String
) : Serializable
