package com.orbitara.astrology.data

import java.io.Serializable

/**
 * Complete data model representing the 8-page 2027 Celestial Year-Ahead Dossier.
 *
 * Grounded in Orbitara's core principle (BRAND.md): real ephemeris math, exact natal
 * placements, and verified 2027 astronomical transits.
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
    val quarter1Timeline: String,
    val quarter2Timeline: String,
    val quarter3Timeline: String,
    val quarter4Timeline: String,
    val keyDates2027: List<KeyDate2027>,
    val personalAffirmation: String,
    val blessingProse: String,
    val coordinatesProvenance: List<CoordinateRecord>
) : Serializable

data class MacroTransitHighlight(
    val transitName: String,
    val window: String,
    val esotericMeaning: String
) : Serializable

data class KeyDate2027(
    val dateString: String,
    val eventTitle: String,
    val personalImpact: String
) : Serializable

data class CoordinateRecord(
    val celestialBody: String,
    val sign: String,
    val degreeDisplay: String,
    val house: String
) : Serializable
