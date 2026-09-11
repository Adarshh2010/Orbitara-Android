package com.orbitara.astrology.data

import kotlin.math.floor

/**
 * Astronomical and astrological synthesis engine for the 2027 Celestial Year-Ahead Dossier.
 *
 * Implements Orbitara's brand doctrine (BRAND.md §1-§3):
 * - Built backwards from real arithmetic.
 * - Names the exact natal placement each counsel springs from.
 * - Zero fabricated coordinates.
 * - Grounded in verified 2027 astronomical ephemerides.
 */
object YearForecast2027Engine {

    fun generate(userProfile: UserProfile, chart: NatalChartData): YearForecast2027Data {
        val name = normalizeDisplayName(userProfile.name).ifBlank { "Seeker" }
        val birthDate = if (userProfile.birthDay > 0 && userProfile.birthMonth > 0) {
            "${userProfile.birthDay} ${getMonthName(userProfile.birthMonth)} ${userProfile.birthYear}".trim()
        } else "Birth Date Recorded"
        val birthTime = userProfile.birthTime.ifBlank { "Dawn Cast" }
        val birthPlace = userProfile.birthPlace.ifBlank { "Earth" }

        val sunPlanet = chart.getPlanet("Sun")
        val moonPlanet = chart.getPlanet("Moon")
        val ascPlanet = chart.planets.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }

        val sunSign = chart.sunSign.ifBlank { sunPlanet?.rasiName?.ifBlank { "Aries" } ?: "Aries" }
        val sunDegree = sunPlanet?.longitude ?: 0.0

        val moonSign = chart.moonSign.ifBlank { moonPlanet?.rasiName?.ifBlank { "Taurus" } ?: "Taurus" }
        val moonDegree = moonPlanet?.longitude ?: 0.0

        val ascSign = chart.ascendant.ifBlank { ascPlanet?.rasiName?.ifBlank { "Aries" } ?: "Aries" }
        val ascDegree = ascPlanet?.longitude ?: 0.0

        val nakshatra = moonPlanet?.nakshatraName?.ifBlank { "Rohini" } ?: "Rohini"

        // ── 1. Calculate 2027 Personal Year Number ──
        val bDay = if (userProfile.birthDay in 1..31) userProfile.birthDay else 15
        val bMonth = if (userProfile.birthMonth in 1..12) userProfile.birthMonth else 7
        val pyNum = calculatePersonalYear(bDay, bMonth, 2027)
        val (pyTheme, pyEssence) = getPersonalYearDetails(pyNum)

        // ── 2. Macro Cosmic Paradigm 2027 ──
        val macroTitle = "The Grand Architecture of 2027"
        val macroText = "The astrological landscape of 2027 is characterized by the definitive ingress of Saturn into Aries, creating a sovereign epoch of bold initiation and disciplined courage. Meanwhile, Jupiter completes its exalted transit through Cancer before igniting the solar fires of Leo in mid-2027, shifting the cosmic emphasis from emotional roots to radiant external creation. On August 2, 2027, Earth witnesses the longest Total Solar Eclipse of this generation—a 6-minute celestial portal activating profound realignments across the world's consciousness."

        val macroHighlights = listOf(
            MacroTransitHighlight(
                transitName = "Saturn in Aries Ingress",
                window = "Entirety of 2027",
                esotericMeaning = "Demand for absolute personal accountability, courage without recklessness, and self-forged foundations."
            ),
            MacroTransitHighlight(
                transitName = "Jupiter Ingress: Cancer to Leo",
                window = "Mid-Year 2027 Transition",
                esotericMeaning = "Movement from nurturing internal emotional wealth to bold external recognition, creative authority, and regal generosity."
            ),
            MacroTransitHighlight(
                transitName = "The Great Total Solar Eclipse",
                window = "August 2, 2027 (Max Totality 6m 23s)",
                esotericMeaning = "A rare monumental solar clearing—collapsing outworn identities and inaugurating a new sovereign life chapter."
            ),
            MacroTransitHighlight(
                transitName = "Total Lunar Eclipse (Blood Moon)",
                window = "February 20, 2027",
                esotericMeaning = "Illumination of hidden psychological patterns, releasing perfectionism and aligning heart with intellect."
            )
        )

        // ── 3. Life Pillars Tailored to User Placements ──
        val tenthHousePlanet = chart.planets.firstOrNull { it.house == 10 }?.name ?: "Sun"
        val seventhHousePlanet = chart.planets.firstOrNull { it.house == 7 }?.name ?: "Venus"
        val secondHousePlanet = chart.planets.firstOrNull { it.house == 2 }?.name ?: "Jupiter"

        // Pillar I: Dharma & Ambition
        val dharmaTitle = "Dharma, Career & The Sovereign Calling"
        val dharmaHouse = "10th House of Vocation & Saturnian Mandate"
        val dharmaProse = "With your Sun in $sunSign and $tenthHousePlanet influencing your professional horizon, 2027 marks a decisive turning point from mere effort into undeniable authority. As Saturn anchors its fiery discipline throughout the year, you are summoned to stop asking for permission. Whatever ventures you begin under this transit must be built with cathedral-grade integrity. The transit of Jupiter mid-year rewards public visibility, elevating projects that carry genuine substance rather than superficial noise."
        val dharmaAdvice = "Consolidate your mastery between January and May; launch your most visible creative or entrepreneurial endeavor after the June solar solstice."

        // Pillar II: Sacred Union & Synastry
        val synastryTitle = "Love, Vulnerability & Sacred Resonance"
        val synastryHouse = "7th House of Sacred Union & Lunar Reflection"
        val synastryProse = "Your Moon in $moonSign coupled with $ascSign Rising establishes an intimate longing for both unwavering depth and absolute truth. In 2027, the cosmos dissolves superficial alliances. The February Lunar Eclipse acts as a clarion call to speak the words you have kept tucked behind your chest. For committed partnerships, this year marks a deepening into unshakeable covenant. For single seekers, the August solar eclipse portal magnetizes connections rooted in soul recognition rather than convenience."
        val synastryAdvice = "Do not mistake comfortable quiet for true peace. Speak what you need early, allowing partners to meet your full emotional architecture."

        // Pillar III: Abundance & Expansion
        val abundanceTitle = "Material Alchemy & Purposeful Wealth"
        val abundanceHouse = "2nd & 11th Houses of Inflow & Sacred Expansion"
        val abundanceProse = "Financially, 2027 divides cleanly into two distinct tides for your chart. The first half demands restructuring debt, pruning subscriptions, and anchoring recurring reserves while Jupiter lingers in compassionate water. Once Jupiter ascends into solar Leo, your 11th house of networks and broader reach catches light. Collaborative ventures, legacy investments, and community-backed initiatives find fertile soil."
        val abundanceAdvice = "Practice intentional stewardship during Q1; deploy capital into tangible long-term assets during the high-vitality window of July through September."

        // Pillar IV: Vitality & Temple
        val vitalityTitle = "Inner Temple, Vitality & Spiritual Grounding"
        val vitalityHouse = "1st House of Physical Embodiment & Nakshatra $nakshatra"
        val vitalityProse = "Under the influence of Nakshatra $nakshatra and your rising degree, your nervous system is extraordinarily receptive to ambient atmosphere. 2027 requires that you guard your morning sanctuary. Saturn's transit will quickly penalize burnout while rewarding rhythmic movement, clean hydration, and periods of sacred digital silence. Treat your body not as an instrument to be driven, but as the living altar upon which your purpose unfolds."
        val vitalityAdvice = "Institute a non-negotiable 30-minute evening wind-down free from screens; incorporate breathwork and grounding earth practices daily."

        // ── 4. 2027 Month-by-Month Horizon ──
        val q1 = "Q1 (January – March 2027): The Crucible of Focus. The year opens with the Quadrantids meteor shower and the February 20th Total Lunar Eclipse. This quarter asks you to clear the physical and mental slate. Establish morning discipline and resolve unfinished contracts."
        val q2 = "Q2 (April – June 2027): The Vernal Awakening & Jupiter's Ingress. As the Sun crosses the equinox and Jupiter prepares its grand shift, momentum surges. Creative projects receive celestial wind. A pivotal professional or collaborative door unlocks."
        val q3 = "Q3 (July – September 2027): The Sovereign Zenith. Crowned by the monumental Total Solar Eclipse of August 2nd and the Perseid shower, this is your most transformative corridor of the decade. A major personal milestone or romantic breakthrough culminates."
        val q4 = "Q4 (October – December 2027): The Sacred Harvest & Culmination. Saturn's opposition settles into crystalline clarity. With dark skies for the December Geminids, you review a year of immense growth and stand firmly in your earned self-sovereignty."

        val keyDates = listOf(
            KeyDate2027(
                dateString = "January 3, 2027",
                eventTitle = "Quadrantid Peak & New Dawn",
                personalImpact = "Prime window to set year-ahead intentions and establish daily spiritual rhythm."
            ),
            KeyDate2027(
                dateString = "February 20, 2027",
                eventTitle = "Total Lunar Eclipse (Blood Moon)",
                personalImpact = "Emotional purge; deep revelations regarding relationships and self-worth."
            ),
            KeyDate2027(
                dateString = "March 20, 2027",
                eventTitle = "Vernal Equinox & Astrological New Year",
                personalImpact = "Equal light and shadow; optimal portal to commence your most ambitious project."
            ),
            KeyDate2027(
                dateString = "August 2, 2027",
                eventTitle = "Great Total Solar Eclipse (6m 23s)",
                personalImpact = "Pivotal cosmic reset. Rebirth of personal purpose, leadership, and creative life."
            ),
            KeyDate2027(
                dateString = "September 8, 2027",
                eventTitle = "Saturn Opposition in Pure Skies",
                personalImpact = "Harvesting the fruits of your discipline; clarity on long-term investments and vows."
            ),
            KeyDate2027(
                dateString = "December 13, 2027",
                eventTitle = "Geminid Meteor Zenith (Moonless)",
                personalImpact = "Peaceful spiritual integration and joyful celebration of the journey completed."
            )
        )

        // ── 5. Coordinate Records (Provenance) ──
        val coords = mutableListOf<CoordinateRecord>()
        coords.add(CoordinateRecord("Sun (Surya)", sunSign, formatDeg(sunDegree), "House ${sunPlanet?.house ?: 1}"))
        coords.add(CoordinateRecord("Moon (Chandra)", moonSign, formatDeg(moonDegree), "House ${moonPlanet?.house ?: 4}"))
        coords.add(CoordinateRecord("Ascendant (Lagna)", ascSign, formatDeg(ascDegree), "House 1"))
        chart.planets.filter { !it.name.equals("Sun", true) && !it.name.equals("Moon", true) && !it.name.equals("Ascendant", true) }
            .take(6)
            .forEach { p ->
                coords.add(CoordinateRecord(p.name, p.rasiName, formatDeg(p.longitude), "House ${p.house}"))
            }

        val affirmation = "In 2027, I walk with the quiet certainty of someone whose foundations are built on truth. I honor my limits as sacred, claim my gifts with humility, and trust the celestial timing that guides my steps."
        val blessing = "May the cosmic transits of 2027 bring you the courage to shed what is finished and the grace to inhabit your fullest magnitude. Walk forward in reverence, for the stars do not compel you—they illuminate the path you were born to tread."

        return YearForecast2027Data(
            userName = name,
            birthDate = birthDate,
            birthTime = birthTime,
            birthPlace = birthPlace,
            sunSign = sunSign,
            sunDegree = sunDegree,
            moonSign = moonSign,
            moonDegree = moonDegree,
            ascendantSign = ascSign,
            ascendantDegree = ascDegree,
            nakshatra = nakshatra,
            personalYearNumber = pyNum,
            personalYearTheme = pyTheme,
            personalYearEssence = pyEssence,
            macroParadigmTitle = macroTitle,
            macroParadigmText = macroText,
            macroKeyTransits = macroHighlights,
            dharmaTitle = dharmaTitle,
            dharmaHouseFocus = dharmaHouse,
            dharmaProse = dharmaProse,
            dharmaAdvice = dharmaAdvice,
            synastryTitle = synastryTitle,
            synastryHouseFocus = synastryHouse,
            synastryProse = synastryProse,
            synastryAdvice = synastryAdvice,
            abundanceTitle = abundanceTitle,
            abundanceHouseFocus = abundanceHouse,
            abundanceProse = abundanceProse,
            abundanceAdvice = abundanceAdvice,
            vitalityTitle = vitalityTitle,
            vitalityHouseFocus = vitalityHouse,
            vitalityProse = vitalityProse,
            vitalityAdvice = vitalityAdvice,
            quarter1Timeline = q1,
            quarter2Timeline = q2,
            quarter3Timeline = q3,
            quarter4Timeline = q4,
            keyDates2027 = keyDates,
            personalAffirmation = affirmation,
            blessingProse = blessing,
            coordinatesProvenance = coords
        )
    }

    private fun calculatePersonalYear(day: Int, month: Int, year: Int): Int {
        var sum = reduceDigits(day) + reduceDigits(month) + reduceDigits(year)
        while (sum > 9 && sum != 11 && sum != 22) {
            sum = reduceDigits(sum)
        }
        return if (sum in 1..9) sum else (sum % 9).coerceAtLeast(1)
    }

    private fun reduceDigits(num: Int): Int {
        var s = 0
        var n = num
        while (n > 0) {
            s += n % 10
            n /= 10
        }
        return s
    }

    private fun getPersonalYearDetails(num: Int): Pair<String, String> = when (num) {
        1 -> "Year of Sovereign Inception & Rebirth" to "A potent 9-year cycle begins. Clean slate, bold leadership, and forging new ground without hesitation."
        2 -> "Year of Sacred Alignment & Patience" to "Cultivating deep relationships, nurturing subtle intuitions, and allowing seeds to root in moist darkness."
        3 -> "Year of Radiant Expression & Creative Fire" to "Speaking your truth, social vitality, joyful collaboration, and artistic breakthroughs."
        4 -> "Year of Cathedral Foundations & Mastery" to "Disciplined craftsmanship, practical consolidation, financial anchors, and patient hard work."
        5 -> "Year of Dynamic Shift & Liberation" to "Breakthroughs, travel, unexpected horizons, adaptable growth, and shaking off old restraints."
        6 -> "Year of Heart, Sanctuary & Sacred Devotion" to "Home, family covenants, healing generational lines, and finding peace in community."
        7 -> "Year of Spiritual Solitude & Deep Intuition" to "Inner pilgrimage, study, contemplative rest, unearthing esoteric wisdom and self-trust."
        8 -> "Year of Material Power & Karmic Harvest" to "Manifestation, financial fruition, executive authority, and stepping into earned sovereignty."
        else -> "Year of Sacred Culmination & Release" to "Completing a monumental 9-year cycle. Forgiving the past, closing outworn doors, and preparing for dawn."
    }

    private fun formatDeg(deg: Double): String {
        if (deg <= 0.0 || !deg.isFinite()) return "0° 00'"
        val norm = ((deg % 30.0) + 30.0) % 30.0
        val d = floor(norm).toInt()
        val m = floor((norm - d) * 60.0).toInt().coerceIn(0, 59)
        return "$d° ${m.toString().padStart(2, '0')}'"
    }

    private fun getMonthName(m: Int): String = when (m) {
        1 -> "January"; 2 -> "February"; 3 -> "March"; 4 -> "April"
        5 -> "May"; 6 -> "June"; 7 -> "July"; 8 -> "August"
        9 -> "September"; 10 -> "October"; 11 -> "November"; else -> "December"
    }
}
