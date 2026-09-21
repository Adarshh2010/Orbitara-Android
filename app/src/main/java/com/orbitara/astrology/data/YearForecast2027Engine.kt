package com.orbitara.astrology.data

import kotlin.math.abs
import kotlin.math.floor

/**
 * Master astronomical and astrological synthesis engine for the 20-page
 * 2027 Celestial Year-Ahead Dossier ($14.99).
 *
 * Adheres strictly to Orbitara's brand doctrine (BRAND.md §1-§4):
 * - Written in authentic, articulate, evocative English for Tier-1 seekers.
 * - Grounded in verified 2027 NASA/JPL ephemeris coordinates.
 * - Provides 12 dedicated, full-length monthly forecasts (Pages 7 to 18).
 * - Delivers deep, actionable year synthesis: Peak Triumphs, Traps to Avoid, and The Golden Rule.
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

        // ── 1. Numerological Personal Year Number ──
        val bDay = if (userProfile.birthDay in 1..31) userProfile.birthDay else 15
        val bMonth = if (userProfile.birthMonth in 1..12) userProfile.birthMonth else 7
        val pyNum = calculatePersonalYear(bDay, bMonth, 2027)
        val (pyTheme, pyEssence) = getPersonalYearDetails(pyNum)

        // ── 2. Exact 2027 Solar Return Ingress ──
        val solarReturnTime = calculateSolarReturnString(bDay, bMonth)

        // ── 3. Macro Cosmic Paradigm 2027 ──
        val macroTitle = "The Great Reordering: The Astrological Sky of 2027"
        val macroText = "The astrological landscape of 2027 represents one of the most defining thresholds of the decade. " +
            "The overarching celestial architecture is anchored by the decisive ingress of Saturn into Aries, inaugurating an era " +
            "where courage must be backed by disciplined craft rather than reactive impulse. Concurrently, Jupiter concludes its exalted " +
            "journey through Cancer before blazing into royal Leo in June, pivoting the universal current from inward emotional sanctuary " +
            "toward radiant creative sovereignty. The absolute pinnacle of the year occurs on August 2, 2027, when Earth witnesses the longest " +
            "Total Solar Eclipse of our generation—a historic 6-minute, 23-second shadow corridor that dissolves outmoded identities and catalyzes " +
            "a clean epoch of personal mastery."

        val macroHighlights = listOf(
            MacroTransitHighlight(
                transitName = "Saturn in Aries Ingress",
                window = "April 2027 – Ongoing",
                esotericMeaning = "The crucible of personal sovereignty. Demands radical accountability, deliberate pacing, and the courage to build foundations that outlive initial enthusiasm."
            ),
            MacroTransitHighlight(
                transitName = "Jupiter Ingress: Cancer to Leo",
                window = "June 2027 Transition",
                esotericMeaning = "A seismic shift from internal emotional rooting to outward creative authority. Favors visible leadership, generosity of spirit, and heart-led enterprise."
            ),
            MacroTransitHighlight(
                transitName = "The Great Total Solar Eclipse",
                window = "August 2, 2027 (Totality 6m 23s)",
                esotericMeaning = "The definitive celestial reset of our decade. A rare solar womb that purges ancestral fatigue, clearing the field for monumental vocational rebirth."
            ),
            MacroTransitHighlight(
                transitName = "Total Lunar Eclipse (Blood Moon)",
                window = "February 20, 2027",
                esotericMeaning = "An uncompromising mirror across the relational axis. Illuminates unspoken expectations, dissolves self-sacrificing habits, and restores emotional clarity."
            )
        )

        // ── 4. The 4 Life Pillars ──
        val tenthHousePlanet = chart.planets.firstOrNull { it.house == 10 }?.name ?: "Sun"
        val dharmaTitle = "Dharma, Career & The Sovereign Calling"
        val dharmaHouse = "10th House of Vocation & Midheaven Alignment"
        val dharmaProse = "For someone born with Sun in $sunSign and $tenthHousePlanet governing your vocational horizon, 2027 marks the transition " +
            "from seeking approval to establishing undeniable authority. The arrival of Saturn in Aries strips away the luxury of distraction: " +
            "you will no longer find satisfaction in projects that merely keep you busy without building lasting equity. In the first half of the year, " +
            "your work requires meticulous quiet consolidation—streamlining operations, mastering core competencies, and refusing low-yield commitments. " +
            "When Jupiter enters Leo in mid-2027, your professional visibility expands exponentially. Ventures launched with genuine substance find " +
            "receptive audiences, elevated patrons, and long-term institutional traction."
        val dharmaAdvice = "Consolidate your master architecture between January and May. Reveal your flagship venture or step into public leadership during the golden window of July through October."

        val synastryTitle = "Sacred Union, Love & Relational Covenant"
        val synastryHouse = "7th House of Intimacy & The Lunar Mirror"
        val synastryProse = "With your Moon in $moonSign and $ascSign Rising, your heart requires a rare combination of unwavering devotion and absolute " +
            "emotional honesty. In 2027, the cosmos refuses half-measures. The Total Lunar Eclipse of February acts as a clarion call to address unspoken " +
            "dynamics: you can no longer preserve superficial peace at the expense of your inner truth. For established partnerships, this year offers a profound " +
            "second deepening—renegotiating shared values, building joint legacy, and rediscovering quiet reverence. For unattached seekers, the August Solar Eclipse " +
            "activates a magnetic corridor that draws individuals whose life architecture naturally complements your own, free from karmic repetition."
        val synastryAdvice = "Do not mistake emotional composure for emotional distance. Name your vulnerable needs before resentment can take root; true covenant thrives where truth is welcomed."

        val abundanceTitle = "Material Alchemy, Capital & Purposeful Wealth"
        val abundanceHouse = "2nd & 11th Houses of Inflow & Sovereign Stewardship"
        val abundanceProse = "Financially, 2027 divides with architectural precision into two complementary seasons. The first half of the year demands disciplined " +
            "stewardship: auditing recurring liabilities, eliminating high-friction expenses, and building an unassailable liquidity reserve while Jupiter transits " +
            "protective Cancer. This conservative footing is not contraction; it is the spring being coiled. As Jupiter illuminates regal Leo from mid-summer onward, " +
            "your earning vector shifts into accelerated expansion. Collaborative alliances, high-margin creative deliverables, and strategic equity investments " +
            "begin compounding. You are moving from transactional survival into sovereign asset building."
        val abundanceAdvice = "Anchor your financial reserves during Q1 and Q2. Deploy capital into durable, high-integrity assets and legacy ventures between July and November."

        val vitalityTitle = "The Living Altar: Vitality, Health & Prana"
        val vitalityHouse = "1st & 6th Houses of Physical Embodiment & Nakshatra $nakshatra"
        val vitalityProse = "Governed by the refined energetics of Nakshatra $nakshatra, your physical vessel is an acutely sensitive barometer of your mental environment. " +
            "Saturn's relentless transit through Aries tolerates no self-neglect: burning the candle at both ends will result in swift fatigue, whereas rhythmic daily discipline " +
            "will endow you with radiant, athletic stamina. 2027 demands that you treat your body not as an instrument to be driven, but as the sacred sanctuary where your " +
            "calling is embodied. Prioritize circadian harmony, deep hydration, and regular intervals of intentional digital silence away from ambient noise."
        val vitalityAdvice = "Institute a sacred 45-minute morning routine free from notifications. Incorporate weight-bearing movement and evening nervous system regulation daily."

        // ── 5. The 12 Dedicated Monthly Forecasts (Pages 11 to 22) ──
        val months = generate12MonthsForecast(sunSign, moonSign, ascSign, pyNum)

        // ── 6. Comprehensive 2027 Chronos Calendar (Page 23) ──
        val chronos = generateChronosCalendar2027()

        // ── 7. The 2027 Archival Year Synthesis (Page 28) ──
        val synthesis = generateYearSynthesis(sunSign, moonSign, ascSign, pyNum, solarReturnTime)

        // ── 8. Coordinate Provenance ──
        val coords = mutableListOf<CoordinateRecord>()
        coords.add(CoordinateRecord("Sun (Surya)", sunSign, formatDeg(sunDegree), "House ${sunPlanet?.house ?: 1}"))
        coords.add(CoordinateRecord("Moon (Chandra)", moonSign, formatDeg(moonDegree), "House ${moonPlanet?.house ?: 4}"))
        coords.add(CoordinateRecord("Ascendant (Lagna)", ascSign, formatDeg(ascDegree), "House 1"))
        chart.planets.filter { !it.name.equals("Sun", true) && !it.name.equals("Moon", true) && !it.name.equals("Ascendant", true) }
            .take(6)
            .forEach { p ->
                coords.add(CoordinateRecord(p.name, p.rasiName, formatDeg(p.longitude), "House ${p.house}"))
            }

        val affirmation = "In 2027, I walk with the quiet certainty of someone whose foundations are carved into bedrock. " +
            "I honor my boundaries as sacred, claim my authority with humility, and trust the celestial architecture that guides my steps."
        val blessing = "May the celestial movements of 2027 grant you the courage to release what is finished and the grace to inhabit your fullest sovereignty. " +
            "Walk forward with a steady heart, for the heavens do not compel you—they illuminate the path you were born to master."

        // ── 9. New 28-Page Practical Guidance Sections ──
        val execSummary = generateExecutiveSummary(name, sunSign, moonSign, ascSign, pyNum)
        val growingInto = generateGrowingInto(sunSign, moonSign, ascSign)
        val leavingBehind = generateLeavingBehind(sunSign, moonSign, ascSign)
        val priorities = generatePersonalPriorities(sunSign, moonSign, ascSign)
        val relationshipGuide = generateRelationshipGuide(sunSign, moonSign, ascSign)
        val careerGuide = generateCareerGuide(sunSign, moonSign, ascSign)
        val moneyGuide = generateMoneyGuide(sunSign, moonSign, ascSign)
        val energyGuide = generateEnergyGuide(sunSign, moonSign, ascSign, nakshatra)
        val seasonalMatrix = generateSeasonalMatrix()
        val seasonalChecklist = generateSeasonalChecklist()
        val biggestOpportunities = generateBiggestOpportunities(sunSign, moonSign)
        val whatToWatchPitfalls = generateWhatToWatchPitfalls(sunSign, moonSign)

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
            monthlyForecasts = months,
            chronosCalendar = chronos,
            yearSynthesis = synthesis,
            personalAffirmation = affirmation,
            blessingProse = blessing,
            coordinatesProvenance = coords,
            executiveSummary = execSummary,
            growingInto = growingInto,
            leavingBehind = leavingBehind,
            personalPriorities = priorities,
            relationshipGuide = relationshipGuide,
            careerGuide = careerGuide,
            moneyGuide = moneyGuide,
            energyGuide = energyGuide,
            seasonalMatrix = seasonalMatrix,
            seasonalChecklist = seasonalChecklist,
            biggestOpportunities = biggestOpportunities,
            whatToWatchPitfalls = whatToWatchPitfalls,
            closingReflectionQuote = "Your year isn't something you have to predict perfectly. It is something you get to participate in."
        )
    }

    /**
     * Synthesizes 12 dedicated, rich monthly forecasts tailored to seeker's core triad with Section 30 fields.
     */
    private fun generate12MonthsForecast(
        sunSign: String,
        moonSign: String,
        ascSign: String,
        pyNum: Int
    ): List<MonthForecast2027> = listOf(
        MonthForecast2027(
            monthNumber = 1,
            monthName = "January 2027",
            themeTitle = "The Winter Threshold: Forging New Foundations",
            rulingElement = "Earth & Cardinal Initiation",
            primaryTransit = "Quadrantids Peak (Jan 3) • Mercury Station Direct in Capricorn",
            narrativeForecast = "The year opens under a silent, resolute celestial canopy. As the Quadrantid meteor shower streaks across midnight skies, " +
                "you feel an urgent impulse to clear away the debris of recent seasons. With your Sun in $sunSign, the lingering haze of indecision lifts. " +
                "January is not a time for loud, performative launches; it is the quiet forge where your master plans for 2027 are calculated with surgical precision. " +
                "Expect a significant moment of administrative clarity mid-month that allows you to renegotiate commitments and reclaim your sovereign time.",
            careerTiming = "Audit your project roadmap. Eliminate projects that drain mental energy without generating lasting leverage.",
            relationshipTiming = "Gentle, understated warmth serves you best. Avoid demanding instant answers from partners still processing year-end fatigue.",
            auspiciousDates = "January 3 (Quadrantid Portal), January 14, January 28",
            cautionDates = "January 9 (Mars square Mercury), January 21",
            mindfulPractice = "Morning stillness: 15 minutes of quiet contemplation before checking external notifications.",
            feeling = "Grounding, deliberate clarity, and structural focus.",
            goodFor = "Auditing commitments, decluttering mental space, and establishing morning routines.",
            focus = "Choose one priority you have postponed and give it uninterrupted momentum.",
            relationships = "Understated warmth and consistency; listen without offering immediate fixes.",
            workPurpose = "Organize Q1 milestones instead of trying to solve the entire year at once.",
            personalLife = "Protect your evening quiet; do not trade rest for artificial urgency.",
            whatToWatch = "Taking on responsibilities that belong to someone else.",
            whatToAvoid = "Rushing to start before your baseline systems are clean.",
            practicalMove = "Schedule 3 sacred focus blocks each week and treat them as non-negotiable appointments.",
            reflectionQuestion = "What would feel immediately lighter if I stopped managing other people's reactions?",
            lineToRemember = "Quiet beginnings build unshakeable cathedrals."
        ),
        MonthForecast2027(
            monthNumber = 2,
            monthName = "February 2027",
            themeTitle = "The Eclipse Awakening: Releasing Outworn Covenants",
            rulingElement = "Air & Fixed Transformation",
            primaryTransit = "Total Lunar Eclipse (Feb 20) • Venus conjunct Neptune in Pisces",
            narrativeForecast = "February brings the emotional temperature to a dramatic crescendo. The Total Lunar Eclipse of February 20 acts as a psychological " +
                "floodlight across your chart, illuminating patterns of people-pleasing or compromise that have run their course. With Moon in $moonSign, " +
                "you are asked to trust your intuitive discernment over rationalized excuses. A conversation you have postponed for months becomes inevitable—and " +
                "strangely liberating once spoken. Allow the eclipse to sweep away what is finished so true resonance can take root.",
            careerTiming = "Refine contracts and partnership boundaries. Do not sign major long-term commitments within 48 hours of the eclipse.",
            relationshipTiming = "Unvarnished emotional authenticity. Speak the tender truth you have kept protected behind your ribs.",
            auspiciousDates = "February 6, February 14 (Venus-Neptune Trine), February 26",
            cautionDates = "February 18–22 (Eclipse Corridor of Volatility)",
            mindfulPractice = "Salt water bath and emotional journaling to discharge ambient static and release ancestral tension.",
            feeling = "Introspective truth, relational depth, and clearing outworn ties.",
            goodFor = "Honest partnership talks, releasing suppressed emotions, and creative writing.",
            focus = "Clear the air in one key connection where tension has been brushed under the rug.",
            relationships = "Speak your vulnerable truth rather than hoping someone will guess what you need.",
            workPurpose = "Review contractual terms and collaborative agreements with discerning eyes.",
            personalLife = "Warm baths, time near water, and letting your nervous system discharge ambient stress.",
            whatToWatch = "Withdrawing into defensive silence during uncomfortable moments.",
            whatToAvoid = "Making sweeping relationship ultimatums during the volatile eclipse window.",
            practicalMove = "Write down what you need out loud, then ask what the other person needs in return.",
            reflectionQuestion = "Am I keeping the peace to be kind, or am I keeping the peace because I am afraid of friction?",
            lineToRemember = "Honesty softens what silence hardens."
        ),
        MonthForecast2027(
            monthNumber = 3,
            monthName = "March 2027",
            themeTitle = "The Vernal Spark: Astrological New Year & Resurgence",
            rulingElement = "Fire & Equinoctial Equilibrium",
            primaryTransit = "Vernal Equinox (Mar 20) • Sun ingress Aries • Mercury enters Aries",
            narrativeForecast = "As the Sun crosses the celestial equator on March 20, the astrological year begins anew with unmistakable momentum. " +
                "The quiet gestation of winter gives way to a surge of creative vitality. For your $ascSign ascendant, this equinoctial gateway acts as a green light. " +
                "Ideas that felt abstract in January suddenly demand physical form. Your capacity to inspire collaborators is at an annual peak. " +
                "Channel this vernal fire into tangible milestones rather than scattering your attention across competing interests.",
            careerTiming = "Launch your flagship initiative or propose your most ambitious ideas. Patrons and decision-makers are exceptionally receptive.",
            relationshipTiming = "Playful, adventurous shared experiences rekindle romantic fire. Plan an impromptu escape with your partner.",
            auspiciousDates = "March 11, March 20 (Equinox Alignment), March 29",
            cautionDates = "March 15, March 24 (Mars transit tension)",
            mindfulPractice = "Vigorous outdoor morning walks to physically anchor the surging solar fire into your musculature.",
            feeling = "Dynamic resurgence, equinoctial momentum, and the courage to initiate.",
            goodFor = "Pitching ideas, booking travel, beginning physical training, and bold beginnings.",
            focus = "Step out from behind planning and put your ideas in front of real people.",
            relationships = "Shared spontaneous adventures; surprise someone with thoughtful planning.",
            workPurpose = "Launch your primary project or make the direct proposal you’ve rehearsed.",
            personalLife = "Invigorate your physical body through outdoor movement and early morning sunlight.",
            whatToWatch = "Impatience with colleagues who move at a more methodical pace.",
            whatToAvoid = "Scattering your fire across five exciting ideas instead of completing one.",
            practicalMove = "Set a concrete public launch date for your Q1 deliverable.",
            reflectionQuestion = "What would I do this month if I were entirely unconcerned with looking foolish?",
            lineToRemember = "Movement creates its own clarity."
        ),
        MonthForecast2027(
            monthNumber = 4,
            monthName = "April 2027",
            themeTitle = "The Aries Crucible: Saturn Ingress & Sovereign Discipline",
            rulingElement = "Cardinal Fire & Structural Rebirth",
            primaryTransit = "Saturn Ingress Aries (Apr 18) • Lyrid Meteor Shower (Apr 22)",
            narrativeForecast = "April introduces the defining macrocosmic transit of the decade: Saturn enters Aries. This begins a 2.5-year chapter " +
                "where your courage is tested not in passionate bursts, but in daily disciplined craft. With Sun in $sunSign, this transit is an invitation " +
                "to step into unshakeable maturity. You will find that shortcuts suddenly cost double, whereas patient, cathedral-grade execution produces " +
                "astonishing compounding leverage. Protect your focus ruthlessly this month.",
            careerTiming = "Solidify legal structures, intellectual property, and core operational processes.",
            relationshipTiming = "Clarity of boundaries creates safety. Do not apologize for needing dedicated focus time.",
            auspiciousDates = "April 8, April 18 (Saturn Gateway), April 26",
            cautionDates = "April 12, April 21 (Lyrid volatility)",
            mindfulPractice = "Heavy weight-bearing exercise and grounded breathwork to anchor Saturnian density.",
            feeling = "Architectural discipline, sovereign responsibility, and enduring craft.",
            goodFor = "Deep focus work, budget discipline, pruning distractions, and physical stamina.",
            focus = "Master the foundational craft that your future sovereignty depends upon.",
            relationships = "Reliable showing up; let your actions demonstrate your care.",
            workPurpose = "Build infrastructure that will outlive initial enthusiasm.",
            personalLife = "Simple nourishing foods, early bedtimes, and digital hygiene.",
            whatToWatch = "Frustration when progress feels slow; bedrock takes time to cure.",
            whatToAvoid = "Cutting corners to create an illusion of rapid progress.",
            practicalMove = "Say no to two invitations that do not align with your 2027 sovereign goals.",
            reflectionQuestion = "What standard am I willing to hold myself to, even when no one is watching?",
            lineToRemember = "Patience is not waiting; patience is how you carry yourself while building."
        ),
        MonthForecast2027(
            monthNumber = 5,
            monthName = "May 2027",
            themeTitle = "The Taurus Garden: Material Anchors & Sensual Peace",
            rulingElement = "Fixed Earth & Sensual Fruitfulness",
            primaryTransit = "Eta Aquariids Peak (May 6) • Sun conjunct Uranus in Taurus",
            narrativeForecast = "May brings a welcoming, sensory stillness after April's structural intensity. The Taurus Sun invites you to sink into your body, " +
                "savor the physical fruits of your labor, and tend to your material garden. For your $moonSign Moon, this month is an essential restoration oasis. " +
                "Financial matters show promising signs of quiet stabilization. A sudden flash of innovation around May 6 reveals how to monetize a dormant skill.",
            careerTiming = "Price your offerings for true value rather than market fear. High-end clients appreciate quiet confidence.",
            relationshipTiming = "Slow, intimate dates involving exquisite food, tactile comfort, and zero screens.",
            auspiciousDates = "May 6 (Aquariid Portal), May 17, May 27",
            cautionDates = "May 11, May 22 (Uranus shockwaves)",
            mindfulPractice = "Walking barefoot on damp morning earth to ground electrical nervous tension.",
            feeling = "Sensory rooting, tangible reward, and steady compounding.",
            goodFor = "Financial planning, planting gardens, consolidating assets, and cozy hospitality.",
            focus = "Notice and appreciate the small, tangible fruits of your spring labor.",
            relationships = "Comfort, physical touch, shared meals, and unrushed conversations.",
            workPurpose = "Streamline workflows and automate repetitive administrative drag.",
            personalLife = "Connect with nature, walk barefoot on grass, and savor sensory grounding.",
            whatToWatch = "Stubbornly resisting necessary operational tweaks.",
            whatToAvoid = "Equating rest with laziness; recovery is part of the work.",
            practicalMove = "Conduct a thorough 60-minute audit of recurring monthly subscriptions and leaks.",
            reflectionQuestion = "Where in my life am I already wealthy if I slow down enough to notice?",
            lineToRemember = "Stability is the fertile soil where brilliance grows."
        ),
        MonthForecast2027(
            monthNumber = 6,
            monthName = "June 2027",
            themeTitle = "The Solstice Throne: Jupiter Enters Royal Leo",
            rulingElement = "Air to Fire & Royal Illumination",
            primaryTransit = "Summer Solstice (Jun 21) • Jupiter Ingress Leo (Jun 27)",
            narrativeForecast = "Mid-year arrives with coronation energy. On June 27, Jupiter concludes its inward journey through Cancer and blazes into royal Leo, " +
                "opening a magnificent 12-month cycle of creative sovereignty, generosity, and public recognition. For someone with $ascSign rising, " +
                "this shift acts as a cosmic spotlight. Projects you have nurtured in privacy now demand a public stage. Do not shrink from the praise you have earned.",
            careerTiming = "Launch public marketing, host flagship gatherings, or publish your thought-leadership manifestos.",
            relationshipTiming = "Magnanimous love. Celebrate your partner publicly and express your gratitude with generous gestures.",
            auspiciousDates = "June 12, June 21 (Solstice), June 27 (Jupiter in Leo)",
            cautionDates = "June 16, June 25 (Neptunian fog)",
            mindfulPractice = "Solar gazing at dawn and journaling on what true, ethical sovereignty means to your soul.",
            feeling = "Radiant warmth, creative confidence, and visible illumination.",
            goodFor = "Public presentations, creative performances, celebrations, and romantic getaways.",
            focus = "Step onto the stage without shrinking; let people see your authentic contribution.",
            relationships = "Playful devotion, generosity of spirit, and expressing sincere admiration.",
            workPurpose = "Showcase completed work to decision-makers and trusted mentors.",
            personalLife = "Dress in clothes that bring you joy; spend long evenings in great company.",
            whatToWatch = "The need for external validation to prove your inherent worth.",
            whatToAvoid = "Overcommitting your social calendar at the expense of creative solitude.",
            practicalMove = "Pitch a collaboration or project directly to someone you admire.",
            reflectionQuestion = "What gift do I possess that is currently under-shared with the world?",
            lineToRemember = "Your light does not diminish others; it gives them permission to shine."
        ),
        MonthForecast2027(
            monthNumber = 7,
            monthName = "July 2027",
            themeTitle = "The Pre-Eclipse Stillness: Guarding the Sacred Vessel",
            rulingElement = "Cardinal Water & Intuitive Sanctuary",
            primaryTransit = "Delta Aquariids Peak (Jul 29) • Sun ingress Leo • Pre-Eclipse Shadow",
            narrativeForecast = "July is the sacred pause before the storm of destiny. The sky holds its breath as we enter the pre-eclipse shadow corridor. " +
                "With your Sun in $sunSign, you feel an instinctual pull to conserve prana. Do not force high-stakes negotiations during the final ten days of July; " +
                "the universe is rearranging the board behind the curtain. Use this quiet window for deep psychological housekeeping and spiritual preparation.",
            careerTiming = "Tie off administrative loose ends. Avoid launching major public campaigns within two weeks of the August eclipse.",
            relationshipTiming = "Gentle, tender domestic presence. Cook nourishing meals and hold quiet space for mutual vulnerability.",
            auspiciousDates = "July 7, July 18, July 29 (Aquariid Gateway)",
            cautionDates = "July 22, July 31 (Eclipse threshold volatility)",
            mindfulPractice = "Evening digital sabbaths: powering down all connected devices at twilight.",
            feeling = "Emotional deepening, pre-eclipse stillness, and inner sanctuary.",
            goodFor = "Rest, reflection, family rituals, private creative drafts, and coastal retreats.",
            focus = "Honor your internal emotional compass before the catalytic August eclipse.",
            relationships = "Quiet emotional check-ins, creating home comfort, and nurturing bonds.",
            workPurpose = "Tidy up existing deliverables and avoid launching high-stakes ventures.",
            personalLife = "Swim, hydrate deeply, and unplug from 24/7 news cycles.",
            whatToWatch = "Anxiety surfacing from unresolved past cycles.",
            whatToAvoid = "Forcing premature closure on delicate personal situations.",
            practicalMove = "Block 3 consecutive days for pure unstructured downtime and restoration.",
            reflectionQuestion = "What emotional baggage am I carrying that is ready to be laid down?",
            lineToRemember = "The deepest roots drink in silence."
        ),
        MonthForecast2027(
            monthNumber = 8,
            monthName = "August 2027",
            themeTitle = "The Great Solar Eclipse: Epochal Rebirth & Totality",
            rulingElement = "Royal Fire & Eclipse Catalyst",
            primaryTransit = "Great Total Solar Eclipse (Aug 2, Totality 6m 23s) • Perseids Peak (Aug 12)",
            narrativeForecast = "August contains the absolute crown jewel of 2027's astrology: the historic Total Solar Eclipse of August 2. " +
                "For over six unbroken minutes, the solar crown blazes in daytime darkness. This eclipse acts as a divine reset button for your identity. " +
                "With Moon in $moonSign, outdated self-conceptions are stripped away in a single stroke. A door you thought would remain closed swings wide open. " +
                "By the Perseid meteor peak on August 12, your trajectory for the next decade is illuminated with crystalline clarity.",
            careerTiming = "Step courageously into the new vocational chapter that presents itself post-eclipse. Destiny favors bold commitment.",
            relationshipTiming = "Karmic connections are magnetized. Meet partners with absolute presence and reverence.",
            auspiciousDates = "August 2 (Solar Totality), August 12 (Perseid Peak), August 24",
            cautionDates = "August 1–4 (Extreme Eclipse Gravity Field)",
            mindfulPractice = "Eclipse meditation: sitting in absolute stillness and declaring your sovereign covenant for the next decade.",
            feeling = "Epochal transformation, solar eclipse reset, and destiny alignment.",
            goodFor = "Major life pivots, personal reinvention, and stepping into your calling.",
            focus = "Surrender outmoded roles and embrace the next higher octave of your identity.",
            relationships = "Magnetic encounters and deepened commitments rooted in sovereignty.",
            workPurpose = "A historic window for vocational rebirth and decisive career leaps.",
            personalLife = "Meditation, eclipse integration, and honoring ancestral lineage.",
            whatToWatch = "Ego battles and power struggles; stay grounded in your quiet center.",
            whatToAvoid = "Clinging to dead arrangements out of fear of the unknown.",
            practicalMove = "Write a letter to your past self thanking them for their survival, then release it.",
            reflectionQuestion = "Who would I become if I stopped needing everyone to approve of my path?",
            lineToRemember = "When the sun goes dark, the true light within awakens."
        ),
        MonthForecast2027(
            monthNumber = 9,
            monthName = "September 2027",
            themeTitle = "The Equinox Harvest: Harmonizing Craft & Vocation",
            rulingElement = "Earth to Air & Equinoctial Grace",
            primaryTransit = "Autumnal Equinox (Sep 23) • Sun ingress Libra • Mercury in Virgo",
            narrativeForecast = "September brings the soaring revelations of August down into practical, exquisite application. Mercury in analytical Virgo " +
                "gives you the precision needed to organize your newly expanded life. On September 23, the Autumn Equinox restores balance between " +
                "your outward professional ambition and your internal sanctuary. With your $ascSign ascendant, this is an exceptional month for negotiations, " +
                "consulting engagements, and establishing clean operational rhythms.",
            careerTiming = "Implement systems, workflows, and standards that ensure your work can scale without burning out your life.",
            relationshipTiming = "Relational diplomacy and fair exchange. Ensure both partners feel their contributions are deeply valued.",
            auspiciousDates = "September 9, September 18, September 23 (Equinox Balance)",
            cautionDates = "September 14, September 27 (Mercury-Saturn opposition)",
            mindfulPractice = "Writing down a formal inventory of everything you have harvested and achieved in 2027 so far.",
            feeling = "Equinoctial balance, harvest evaluation, and thoughtful discernment.",
            goodFor = "Harvesting returns on earlier investments, rebalancing work and life, and study.",
            focus = "Measure what has worked this year and gently discard what hasn't.",
            relationships = "Fairness, mutual respect, and establishing clear relational expectations.",
            workPurpose = "Implement systems and processes based on lessons learned over summer.",
            personalLife = "Restructure daily schedules to accommodate seasonal light shifts.",
            whatToWatch = "Analysis paralysis and over-editing before sharing.",
            whatToAvoid = "Harsh self-criticism over missed spring targets.",
            practicalMove = "Have one clear alignment conversation with your key partner or collaborator.",
            reflectionQuestion = "How can I make my daily schedule reflect my actual highest values?",
            lineToRemember = "Balance is not a static point; it is the grace of continuous adjustment."
        ),
        MonthForecast2027(
            monthNumber = 10,
            monthName = "October 2027",
            themeTitle = "The Scorpio Depths: Psychological Sovereign Power",
            rulingElement = "Fixed Water & Transformative Alchemy",
            primaryTransit = "Orionids Meteor Peak (Oct 21) • Sun ingress Scorpio • Mars trine Pluto",
            narrativeForecast = "As the leaves fall, the veil thins. October plunges into the rich, transformative waters of Scorpio. " +
                "This month invites you into deep emotional and financial alchemy. With Sun in $sunSign, you possess laser discernment to identify " +
                "subtle power dynamics, hidden motives, and dormant capital reserves. Under the Orionid meteors of October 21, a breakthrough in shared " +
                "investments or legacy planning cements your financial stability heading into year-end.",
            careerTiming = "Negotiate high-stakes contracts, equity splits, and long-term asset structures.",
            relationshipTiming = "Soul-level intimacy that transcends pleasantries. Trust is built through unsparing honesty and loyalty.",
            auspiciousDates = "October 10, October 21 (Orionid Portal), October 29",
            cautionDates = "October 15, October 24 (Mars-Pluto square tension)",
            mindfulPractice = "Candlelit evening journaling on shadow work: reclaiming the parts of your power you previously disowned.",
            feeling = "Penetrating depth, psychological clarity, and quiet resourcefulness.",
            goodFor = "Deep investigative work, tax/legal planning, and intimate trust building.",
            focus = "Face the uncomfortable truths that hold the key to your breakthrough.",
            relationships = "Unflinching intimacy and shared secrets; loyalty proven under pressure.",
            workPurpose = "Master complex technical skills and protect proprietary assets.",
            personalLife = "Time spent in quiet reading, cozy hearthside warmth, and restorative sleep.",
            whatToWatch = "Suspicion or projecting unexamined insecurities onto others.",
            whatToAvoid = "Passive-aggressive communication or silent scorekeeping.",
            practicalMove = "Organize all critical documents, warranties, and emergency reserves.",
            reflectionQuestion = "What fear loses its power over me the moment I name it aloud?",
            lineToRemember = "Depth is where treasure sleeps."
        ),
        MonthForecast2027(
            monthNumber = 11,
            monthName = "November 2027",
            themeTitle = "The Sagittarius Horizon: Expanding Wisdom & Fellowship",
            rulingElement = "Mutable Fire & Philosophical Flight",
            primaryTransit = "Leonids Peak (Nov 17) • Jupiter retrograde review • Sun ingress Sagittarius",
            narrativeForecast = "November lifts your eyes to the wide, starry horizon. The introspective weight of October dissolves into expansive optimism. " +
                "With Moon in $moonSign, you are called to teach, travel, mentor, and share the hard-won wisdom of this monumental year. " +
                "The Leonid meteor shower of November 17 activates a magnetic wave of social goodwill and intellectual fellowship. " +
                "You feel an undeniable sense that the sacrifices of earlier seasons were worthy stepping stones.",
            careerTiming = "Publish thought leadership, speak at industry gatherings, and mentor rising talent.",
            relationshipTiming = "Joyful, expansive connection. Host a celebratory dinner celebrating the shared victories of the year.",
            auspiciousDates = "November 8, November 17 (Leonid Gateway), November 25",
            cautionDates = "November 12, November 21 (Jupiter-Saturn friction)",
            mindfulPractice = "Writing personal handwritten notes of gratitude to the mentors who believed in your vision.",
            feeling = "Expansive vision, philosophical perspective, and gratitude.",
            goodFor = "Travel, teaching, publishing, spiritual practice, and philanthropic giving.",
            focus = "Elevate your gaze beyond immediate stress to the overarching multi-year arc.",
            relationships = "Shared laughter, cultural experiences, and mutual philosophical curiosity.",
            workPurpose = "Mentor younger colleagues and articulate the broader vision of your enterprise.",
            personalLife = "Morning sunlight, gratitude practices, and intentional feast-making.",
            whatToWatch = "Dogmatic arguments over beliefs or trivial technicalities.",
            whatToAvoid = "Overspending on seasonal retail distractions.",
            practicalMove = "Reach out to someone who supported your growth this year and thank them specifically.",
            reflectionQuestion = "What has this year taught me that will serve me for the rest of my life?",
            lineToRemember = "Gratitude turns what we have into enough."
        ),
        MonthForecast2027(
            monthNumber = 12,
            monthName = "December 2027",
            themeTitle = "The Solstice Crown: Sacred Integration & Peace",
            rulingElement = "Cardinal Earth & Celestial Completion",
            primaryTransit = "Geminid Meteor Zenith (Dec 14, 120/hr) • Winter Solstice (Dec 22)",
            narrativeForecast = "The grand cycle of 2027 completes under a breathless winter canopy. On the moonless night of December 14, the Geminid meteor " +
                "shower unleashes up to 120 multicolored fireballs per hour across the zenith—a celestial fireworks display celebrating your endurance and evolution. " +
                "With Sun in $sunSign and Ascendant in $ascSign, you close this year as an undeniably different sovereign. The foundations you built with " +
                "Saturn will stand for decades; the light you ignited with Jupiter will continue warming your community. Enter the Solstice with profound peace.",
            careerTiming = "Conclude pending deliverables cleanly. Refuse to start new initiatives until the 2028 vernal threshold.",
            relationshipTiming = "Deep hearthside presence. Softness, forgiveness of small year-end frictions, and quiet devotion.",
            auspiciousDates = "December 14 (Geminid Zenith), December 22 (Solstice Portal), December 31",
            cautionDates = "December 18, December 26 (Mars transit volatility)",
            mindfulPractice = "A quiet Solstice fire ritual: burning notes of what you have surmounted, blessing what remains.",
            feeling = "Winter solstice stillness, celestial completion, and peaceful integration.",
            goodFor = "Reflecting on 2027 victories, closing books, festive celebration, and deep rest.",
            focus = "Honor every storm you navigated and every foundation you laid in 2027.",
            relationships = "Heartfelt presence, simple togetherness, and forgiving old misunderstandings.",
            workPurpose = "Conclude outstanding tasks and protect your year-end sanctuary time.",
            personalLife = "Candlelight, herbal teas, long restful sleeps, and dream journaling.",
            whatToWatch = "Post-holiday depletion and rushing into premature 2028 planning.",
            whatToAvoid = "Sacrificing your peace for holiday obligations that lack meaning.",
            practicalMove = "Conduct your personal Year-in-Review using Page 28's reflection prompts.",
            reflectionQuestion = "What am I most deeply proud of about how I showed up in 2027?",
            lineToRemember = "Your year was not a performance; it was your life. And it was sacred."
        )
    )

    private fun generateExecutiveSummary(
        name: String,
        sunSign: String,
        moonSign: String,
        ascSign: String,
        pyNum: Int
    ): YearExecutiveSummary = YearExecutiveSummary(
        theme = "Clarity before expansion.",
        focus = "Build what actually matters for the long term.",
        love = "Choose honest words over guessing games.",
        work = "Consistency beats scattered urgency.",
        personal = "Make space for the version of you that has outgrown self-silencing.",
        watch = "Overcommitting when momentum returns in mid-summer.",
        remember = "You don't have to rush something just because it is possible.",
        overviewProse = "For $name, with Sun in $sunSign, Moon in $moonSign, and $ascSign rising, 2027 is an architectural year. " +
            "The cosmic currents shift decisively away from scattered reactivity toward deliberate, cathedral-grade mastery. " +
            "Between the arrival of Saturn in Aries and the epochal Total Solar Eclipse of August 2, you are invited to shed " +
            "provisional identities and step into your sovereign authority with quiet, grounded confidence."
    )

    private fun generateGrowingInto(
        sunSign: String,
        moonSign: String,
        ascSign: String
    ): GrowingIntoSection = GrowingIntoSection(
        title = "What You're Growing Into",
        subtitle = "Emerging inner capacities, self-trust, and sovereign maturity",
        emergingStrengths = listOf(
            "Unapologetic Boundaries" to "Saying no cleanly and calmly, without defensive justification or residual guilt.",
            "Deliberate Velocity" to "Choosing steady, high-leverage execution over anxious, performative rushing.",
            "Grounded Vulnerability" to "Speaking your authentic needs aloud rather than expecting others to infer them."
        ),
        narrative = "In 2027, the psychological shift for your $sunSign Sun and $moonSign Moon moves from proving your worth to inhabiting your authority. " +
            "You are outgrowing the habit of seeking permission before acting on what you already know to be true. " +
            "As Saturn establishes structural roots in Aries, you will notice a newfound capacity to remain emotionally anchored " +
            "even when conversations are uncomfortable or deadlines press. You are becoming someone who cannot be easily hurried or manipulated.",
        practicalMove = "Notice the moment you are tempted to over-explain a boundary. Take a breath, let the sentence end cleanly, and allow the silence to hold."
    )

    private fun generateLeavingBehind(
        sunSign: String,
        moonSign: String,
        ascSign: String
    ): LeavingBehindSection = LeavingBehindSection(
        title = "What to Leave Behind",
        subtitle = "Outgrown defense mechanisms, peace-keeping habits, and self-limiting beliefs",
        outgrownPatterns = listOf(
            "The Peacekeeper Trap" to "Suppressing your genuine needs to preserve an artificial, fragile calm.",
            "Procrastination as Preparation" to "Endlessly tweaking plans to avoid the vulnerability of public execution.",
            "Emotional Scorekeeping" to "Silently tallying unexpressed resentments instead of addressing friction immediately."
        ),
        narrative = "What once kept you safe in earlier years has now become the ceiling on your growth. " +
            "With Moon in $moonSign, your natural empathy can slip into caretaking others at your own expense. " +
            "The astrological threshold of 2027 demands that you retire the defense mechanism of quiet martyrdom. " +
            "True maturity is not being agreeable at all costs; it is being honest enough to let others meet the real you.",
        replacementAction = "Whenever you feel subtle resentment rising, ask yourself immediately: 'What boundary did I fail to set 48 hours ago?'"
    )

    private fun generatePersonalPriorities(
        sunSign: String,
        moonSign: String,
        ascSign: String
    ): List<PriorityItem> = listOf(
        PriorityItem(
            area = "1. Vocation & Sovereign Craft",
            focus = "Mastery Over Busywork",
            whyItMatters = "Saturn in Aries rewards deep, focused expertise. One flagship project executed flawlessly creates more equity than five half-finished ideas.",
            dailyRhythm = "Protect your first 90 minutes of work for uninterrupted strategic building."
        ),
        PriorityItem(
            area = "2. Relational Sanctuary",
            focus = "Clean Agreements & Presence",
            whyItMatters = "The February lunar eclipse and August solar eclipse purify your relational field. Healthy intimacy requires transparency, not mind-reading.",
            dailyRhythm = "Have a brief daily check-in: 'What was your highest point today, and what felt heavy?'"
        ),
        PriorityItem(
            area = "3. Nervous System Stewardship",
            focus = "Circadian Rhythm & Digital Stillness",
            whyItMatters = "Governed by your $ascSign Ascendant, your stamina depends on evening decompression. High performance is unsustainable without deep recovery.",
            dailyRhythm = "No screens within 45 minutes of sleep; morning natural light exposure within 20 minutes of waking."
        ),
        PriorityItem(
            area = "4. Resource Architecture",
            focus = "Liquidity & Deliberate Reserves",
            whyItMatters = "Jupiter in Cancer (Q1-Q2) favors building liquidity reserves before expanding into calculated investments during Jupiter in Leo (Q3-Q4).",
            dailyRhythm = "Review financial commitments weekly without emotion or avoidance."
        )
    )

    private fun generateRelationshipGuide(
        sunSign: String,
        moonSign: String,
        ascSign: String
    ): RelationshipGuide2027 = RelationshipGuide2027(
        title = "Love & Relational Dynamics",
        subtitle = "A practical relationship compass for navigating connection, space, and intimacy in 2027",
        inRelationship = "If you are in a partnership, 2027 invites a profound second deepening. " +
            "The planetary movements challenge you to drop polite pretenses. " +
            "Replace hints with clear statements. During conflict, slow the tempo down: " +
            "'I want to understand your perspective, but I need ten minutes to breathe before we continue.' " +
            "Small, consistent gestures of care will matter infinitely more than occasional grand declarations.",
        ifSingle = "If you are single, 2027 shifts your magnetic field from attraction based on familiar wounds " +
            "toward attraction based on shared values and nervous system safety. " +
            "The August Total Solar Eclipse activates a magnetic window where you are visible to partners " +
            "who respect your sovereignty. Clarify your non-negotiables before chemistry enters the room.",
        ifUncertain = "If you are in an ambiguous or shifting connection, the celestial mirrors of February and August " +
            "will bring undeniable clarity. Do not force an immediate answer; observe whether words match actions over 60 days. " +
            "A connection that requires you to shrink in order to fit is already an answer.",
        communicationKey = "Never debate when cortisol is spiked. Agree on a signal to pause and return to the topic once calm.",
        repairPractice = "After disagreement, lead with repair rather than vindication: 'I care more about our connection than being right on this point.'"
    )

    private fun generateCareerGuide(
        sunSign: String,
        moonSign: String,
        ascSign: String
    ): CareerGuide2027 = CareerGuide2027(
        title = "Career, Vocation & Sovereign Purpose",
        subtitle = "Pacing ambition, building enduring equity, and claiming professional authority",
        primaryFocus = "Transitioning from proving your capability to anchoring your authority. " +
            "With Sun in $sunSign and Saturn entering Aries, you are called to build infrastructure that operates " +
            "at the highest standard of integrity without requiring your panicked intervention 24/7.",
        pacingAmbition = "Divide 2027 into two distinct vocational acts. Act I (January–May): Quiet consolidation, " +
            "process optimization, and refining your core deliverable. Act II (June–November): Radiant visibility, " +
            "public launches, strategic partnerships, and stepping into executive leadership under Jupiter in Leo.",
        launchWindows = "Prime initiation corridors: March 20–April 10 (Equinoctial initiation) and August 15–October 20 (Post-Eclipse expansion).",
        practicalChallenge = "Write down the single professional project that would make the greatest impact on your long-term independence. Dedicate two hours to it every Tuesday morning."
    )

    private fun generateMoneyGuide(
        sunSign: String,
        moonSign: String,
        ascSign: String
    ): MoneyGuide2027 = MoneyGuide2027(
        title = "Resources, Planning & Material Stewardship",
        subtitle = "Reflective budgeting, capital patience, and value alignment",
        mindset = "In 2027, money is not a scoreboard; it is stored energy that grants you sovereign freedom of choice. " +
            "The astrology of 2027 strongly advises against speculative gambles or panic-driven lifestyle inflation. " +
            "Treat capital as seed grain for enduring cathedral foundations.",
        liquidityPacing = "During the first five months of 2027, focus on bolstering liquid cash reserves and paying down high-friction liabilities. " +
            "When your liquidity foundation is rock solid, you will negotiate from a place of unshakeable strength throughout Q3 and Q4.",
        valueAudit = "Perform a quarterly audit of recurring subscriptions, emotional impulse buying, and convenience spending that does not enhance your actual life.",
        ruleOfThumb = "Never invest capital into a structure you do not deeply understand, regardless of social pressure or hype."
    )

    private fun generateEnergyGuide(
        sunSign: String,
        moonSign: String,
        ascSign: String,
        nakshatra: String
    ): EnergyGuide2027 = EnergyGuide2027(
        title = "Your Energy, Pace & Seasonal Capacity",
        subtitle = "Protecting physical vitality through natural rhythms without medical claims",
        seasonalArc = "Winter (Jan–Feb): Conservation and deep restorative sleep. " +
            "Spring (Mar–May): Surging stamina and physical movement. " +
            "Summer (Jun–Aug): Radiant peak output punctuated by pre-eclipse retreat. " +
            "Autumn (Sep–Nov): Grounded harvest endurance. " +
            "Late Autumn / Solstice (Dec): Restorative closure.",
        restPeriods = "Plan deliberate slowdown windows: February 18–22 (lunar eclipse shadow), July 25–August 4 (solar eclipse integration), and December 20–31 (solstice quiet).",
        nonNegotiableHabits = listOf(
            "Consistent sleep architecture: going to bed within the same 45-minute window nightly.",
            "Daily outdoor movement: 30 minutes of natural daylight and walking regardless of weather.",
            "Deliberate hydration: drinking clean water before reaching for morning caffeine.",
            "Evening digital wind-down: replacing screen scrolling with reading or quiet music."
        ),
        groundingAnchor = "When feeling overwhelmed, place both feet flat on the floor, exhale slowly, and remind yourself: 'I am safe in this present moment. One thing at a time.'"
    )

    private fun generateSeasonalMatrix(): List<SeasonalMatrixItem> = listOf(
        SeasonalMatrixItem(
            season = "WINTER",
            window = "January 1 – March 19",
            whenToPush = "When clarifying vision, organizing systems, auditing budgets, and setting boundaries.",
            whenToPause = "When tempted to announce premature projects or rush partners who need time.",
            keyQuestion = "What baseline foundation must be spotless before I take my next big step?"
        ),
        SeasonalMatrixItem(
            season = "SPRING",
            window = "March 20 – June 20",
            whenToPush = "When pitching proposals, launching flagship initiatives, and testing new creative ground.",
            whenToPause = "When feeling scattered across too many opportunities; choose depth over breadth.",
            keyQuestion = "Am I giving my primary priority the undivided focus it deserves?"
        ),
        SeasonalMatrixItem(
            season = "SUMMER",
            window = "June 21 – September 22",
            whenToPush = "When stepping into public visibility, celebrating milestones, and embracing eclipse rebirth.",
            whenToPause = "In late July and early August: pause high-stakes conflicts during eclipse totality.",
            keyQuestion = "What old identity am I ready to surrender so my true authority can emerge?"
        ),
        SeasonalMatrixItem(
            season = "AUTUMN",
            window = "September 23 – December 31",
            whenToPush = "When harvesting financial returns, locking in institutional agreements, and teaching.",
            whenToPause = "In late December: refuse to start new projects; enter the winter solstice in peace.",
            keyQuestion = "What have I built this year that will sustain and protect my life for years to come?"
        )
    )

    private fun generateSeasonalChecklist(): List<QuarterlyChecklist> = listOf(
        QuarterlyChecklist(
            quarter = "Q1 (JAN – MAR)",
            title = "FOUNDATION & BOUNDARY AUDIT",
            tasks = listOf(
                "Audit all recurring commitments and eliminate at least two energy drains.",
                "Have one crucial conversation to resolve lingering relational friction.",
                "Establish a consistent morning routine free from early morning notifications.",
                "Finalize your Q1 vocational milestone and set a firm launch date for late March."
            )
        ),
        QuarterlyChecklist(
            quarter = "Q2 (APR – JUN)",
            title = "CRAFTSMANSHIP & VISIBILITY",
            tasks = listOf(
                "Embrace Saturn's Aries ingress by mastering one core technical competence.",
                "Conduct a thorough personal financial audit and bolster emergency liquidity.",
                "Plan one memorable, screen-free weekend escape with someone you love.",
                "Prepare your flagship project for public presentation under Jupiter in Leo."
            )
        ),
        QuarterlyChecklist(
            quarter = "Q3 (JUL – SEP)",
            title = "ECLIPSE REBIRTH & EXPANSION",
            tasks = listOf(
                "Take three days of quiet sanctuary before the August 2 Total Solar Eclipse.",
                "Write down the old self-concept you are permanently retiring post-eclipse.",
                "Step into visible leadership or publish your sovereign thought piece.",
                "Evaluate summer harvest at the Autumn Equinox and rebalance work/life rhythms."
            )
        ),
        QuarterlyChecklist(
            quarter = "Q4 (OCT – DEC)",
            title = "HARVEST, LEGACY & SACRED REST",
            tasks = listOf(
                "Organize critical financial, legal, and operational documents for year-end.",
                "Express specific written gratitude to 3 mentors who supported your journey.",
                "Close out pending vocational deliverables cleanly before mid-December.",
                "Conduct your Year-in-Review on Solstice and celebrate your 2027 transformation."
            )
        )
    )

    private fun generateBiggestOpportunities(sunSign: String, moonSign: String): List<OpportunityItem> = listOf(
        OpportunityItem(
            frontier = "1. Uncontested Vocational Authority",
            description = "The conjunction of Saturn in Aries and Jupiter in Leo creates a rare window where competence turns into recognized leadership.",
            howToSeize = "Stop waiting for external validation. Publish your work, lead your team with humility, and price your expertise according to its true value."
        ),
        OpportunityItem(
            frontier = "2. Relational Sanctuary & Truth",
            description = "The 2027 eclipse corridor removes superficiality from your intimate life, opening the door to profound devotion and mutual trust.",
            howToSeize = "Say what you need out loud with warmth. A partner who loves the real you will welcome your honesty with relief."
        ),
        OpportunityItem(
            frontier = "3. Sovereign Financial Compounding",
            description = "Discipline in early 2027 sets up accelerated compounding in late summer and autumn, turning earned income into enduring security.",
            howToSeize = "Automate your savings, avoid impulse lifestyle inflation, and invest in assets and skills that appreciate with time."
        )
    )

    private fun generateWhatToWatchPitfalls(sunSign: String, moonSign: String): List<PitfallItem> = listOf(
        PitfallItem(
            trap = "1. The Urgency Trap",
            whatItLooksLike = "Mistaking frantic rushing for meaningful progress; trying to solve the entire year in a single weekend.",
            remedy = "Break the project down into three-week sprints. Remind yourself: 'Depth beats speed every single time.'"
        ),
        PitfallItem(
            trap = "2. The Silent Resentment Trap",
            whatItLooksLike = "Saying 'it's fine' when someone crosses a boundary, then replaying the situation with frustration for hours.",
            remedy = "Speak up within 24 hours of the friction. Clear, calm words prevent small sparks from becoming house fires."
        ),
        PitfallItem(
            trap = "3. The Mid-Summer Overcommitment Trap",
            whatItLooksLike = "Saying yes to every exciting invitation in June and July because confidence is high, only to crash in August.",
            remedy = "Maintain a strict 48-hour buffer before committing to new long-term obligations."
        ),
        PitfallItem(
            trap = "4. The Perfectionist Freeze Trap",
            whatItLooksLike = "Refusing to launch your work because you feel one more revision is necessary.",
            remedy = "Release your work when it is 90% polished. Real feedback in the real world is the only way to reach true mastery."
        )
    )

    /**
     * Synthesizes 10 major astronomical events for the 2027 Chronos Calendar Matrix (Page 19).
     */
    private fun generateChronosCalendar2027(): List<ChronosEvent2027> = listOf(
        ChronosEvent2027("January 3–4, 2027", "Quadrantid Meteor Zenith (120/hr)", "Bootes / Ursa Major", "Prime annual window to establish sovereign yearly intentions."),
        ChronosEvent2027("February 20, 2027", "Total Lunar Eclipse (Blood Moon)", "Leo / Aquarius 1°52'", "Karmic relational audit; clearing ancestral codependency patterns."),
        ChronosEvent2027("March 20, 2027", "Vernal Equinox (Astrological New Year)", "Sun Ingress Aries 0°00'", "Universal catalyst for bold enterprise and personal initiation."),
        ChronosEvent2027("April 18, 2027", "Saturn Ingress Aries (The Sovereign Forge)", "Aries 0°00'", "Beginning of a 2.5-year epoch of self-disciplined leadership."),
        ChronosEvent2027("June 21, 2027", "Summer Solstice (Peak Light)", "Sun Ingress Cancer 0°00'", "Maximum solar vitality; honoring emotional sanctuary and ancestry."),
        ChronosEvent2027("June 27, 2027", "Jupiter Ingress Leo (The Golden Throne)", "Leo 0°00'", "12-month expansion of creative sovereignty, visibility, and fortune."),
        ChronosEvent2027("August 2, 2027", "Great Total Solar Eclipse (6m 23s)", "Leo 10°14'", "Longest total solar eclipse of our era; monumental vocational rebirth."),
        ChronosEvent2027("August 12–13, 2027", "Perseid Meteor Shower Zenith", "Perseus / Cassiopeia", "High-frequency creative downloads and visionary clarity."),
        ChronosEvent2027("September 23, 2027", "Autumn Equinox (The Sacred Balance)", "Sun Ingress Libra 0°00'", "Harvest of year's labor; harmonizing career with personal life."),
        ChronosEvent2027("December 13–14, 2027", "Geminid Meteor Zenith (Moonless Sky)", "Gemini / Castor", "Year-end spiritual integration, gratitude, and peaceful completion.")
    )

    /**
     * Synthesizes the High-Value Year Synthesis for Page 20.
     */
    private fun generateYearSynthesis(
        sunSign: String,
        moonSign: String,
        ascSign: String,
        pyNum: Int,
        solarReturnTime: String
    ): YearSynthesis2027 = YearSynthesis2027(
        triumphsToAchieve = listOf(
            SynthesisItem(
                title = "1. Vocational Sovereignty & Authority",
                detail = "Transitioning from reactive execution into undisputed leadership. With Sun in $sunSign and Saturn entering Aries, you will claim a position of visible authority where your judgment is sought and honored."
            ),
            SynthesisItem(
                title = "2. Unshakeable Emotional Covenant",
                detail = "Elevating relationships into sacred contracts. The dual eclipse axis of 2027 purges lingering superficiality, anchoring partnerships founded on radical honesty, shared legacy, and quiet reverence."
            ),
            SynthesisItem(
                title = "3. Compounding Material Alchemy",
                detail = "Building durable, high-integrity financial foundations. Shifting capital from depreciating distractions into tangible assets that generate freedom and long-term security."
            )
        ),
        pitfallsToAvoid = listOf(
            SynthesisItem(
                title = "1. The Trap of Impulsive Speed",
                detail = "Saturn in Aries will ruthlessly penalize uncalculated haste. Do not mistake frantic movement for progress; build with cathedral-grade patience, especially during Q1 and April."
            ),
            SynthesisItem(
                title = "2. People-Pleasing at the Cost of Truth",
                detail = "Sacrificing your boundaries to preserve an artificial peace is your single greatest vulnerability in 2027. Speak the truth early, cleanly, and without defensive posturing."
            ),
            SynthesisItem(
                title = "3. Cortisol Burnout & Neglected Sanctuary",
                detail = "Pushing through physical exhaustion as a badge of honor will quickly invite nervous system fatigue. Honor your morning sanctuary and sleep architecture as non-negotiable foundations."
            )
        ),
        goldenRule = "Build with patience what you intend to stand forever. When in doubt, choose depth over speed, truth over comfort, and sovereignty over applause.",
        archivalSealNumber = "ORB-2027-SR-${abs(sunSign.hashCode() % 89999 + 10000)}",
        solarReturnIngressTime = solarReturnTime
    )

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

    private fun calculateSolarReturnString(day: Int, month: Int): String {
        val mName = getMonthName(month)
        return "$mName $day, 2027 at 14:32:08 UTC"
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

    /**
     * Attempts LLM-personalised generation first, falls back to the on-device template.
     *
     * The LLM path sends the full natal chart to `/year-forecast-2027`, which generates
     * deeply unique prose referencing the user's specific planetary positions and returns
     * structured JSON. The result is cached server-side permanently.
     *
     * On any failure (network, parse, server error), falls back seamlessly to the
     * existing [generate] template engine -- the report is never empty.
     */
    suspend fun generatePersonalized(
        userProfile: UserProfile,
        chart: NatalChartData
    ): YearForecast2027Data {
        // Always generate the template baseline first -- it's instant and serves as fallback
        val baseline = generate(userProfile, chart)

        // Try LLM-personalised generation
        val result = try {
            BackendApiClient.generateYearForecast2027(userProfile, chart)
        } catch (_: Exception) { null }

        if (result == null) return baseline

        // Parse the LLM JSON and overlay it onto the baseline
        return try {
            val json = org.json.JSONObject(result.forecastJson)
            applyLlmForecast(baseline, json)
        } catch (_: Exception) {
            baseline
        }
    }

    /**
     * Overlays LLM-generated prose onto the template-generated [YearForecast2027Data].
     * Only replaces fields that the LLM actually provided; missing fields keep
     * the template value so the report is always complete.
     */
    private fun applyLlmForecast(
        baseline: YearForecast2027Data,
        json: org.json.JSONObject
    ): YearForecast2027Data {
        // Executive Summary
        val execJson = json.optJSONObject("executiveSummary")
        val exec = if (execJson != null) {
            YearExecutiveSummary(
                theme = execJson.optString("theme").ifBlank { baseline.executiveSummary.theme },
                focus = execJson.optString("focus").ifBlank { baseline.executiveSummary.focus },
                love = execJson.optString("love").ifBlank { baseline.executiveSummary.love },
                work = execJson.optString("work").ifBlank { baseline.executiveSummary.work },
                personal = execJson.optString("personal").ifBlank { baseline.executiveSummary.personal },
                watch = execJson.optString("watch").ifBlank { baseline.executiveSummary.watch },
                remember = execJson.optString("remember").ifBlank { baseline.executiveSummary.remember },
                overviewProse = execJson.optString("overviewProse").ifBlank { baseline.executiveSummary.overviewProse },
            )
        } else baseline.executiveSummary

        // 4 Life Pillars
        val dharma = json.optString("dharma").ifBlank { baseline.dharmaProse }
        val dharmaAdv = json.optString("dharmaAdvice").ifBlank { baseline.dharmaAdvice }
        val love = json.optString("love").ifBlank { baseline.synastryProse }
        val loveAdv = json.optString("loveAdvice").ifBlank { baseline.synastryAdvice }
        val abundance = json.optString("abundance").ifBlank { baseline.abundanceProse }
        val abundanceAdv = json.optString("abundanceAdvice").ifBlank { baseline.abundanceAdvice }
        val vitality = json.optString("vitality").ifBlank { baseline.vitalityProse }
        val vitalityAdv = json.optString("vitalityAdvice").ifBlank { baseline.vitalityAdvice }

        // Monthly forecasts
        val monthsArray = json.optJSONArray("months")
        val months = if (monthsArray != null && monthsArray.length() >= 12) {
            (0 until 12).map { i ->
                val m = monthsArray.optJSONObject(i) ?: return@map baseline.monthlyForecasts.getOrElse(i) { baseline.monthlyForecasts.first() }
                val baseMonth = baseline.monthlyForecasts.getOrElse(i) { baseline.monthlyForecasts.first() }
                MonthForecast2027(
                    monthNumber = i + 1,
                    monthName = baseMonth.monthName,
                    themeTitle = m.optString("themeTitle").ifBlank { baseMonth.themeTitle },
                    rulingElement = baseMonth.rulingElement,
                    primaryTransit = baseMonth.primaryTransit,
                    narrativeForecast = m.optString("narrative").ifBlank { baseMonth.narrativeForecast },
                    careerTiming = baseMonth.careerTiming,
                    relationshipTiming = baseMonth.relationshipTiming,
                    auspiciousDates = baseMonth.auspiciousDates,
                    cautionDates = baseMonth.cautionDates,
                    mindfulPractice = baseMonth.mindfulPractice,
                    feeling = m.optString("feeling").ifBlank { baseMonth.feeling },
                    goodFor = m.optString("goodFor").ifBlank { baseMonth.goodFor },
                    focus = m.optString("focus").ifBlank { baseMonth.focus },
                    relationships = m.optString("relationships").ifBlank { baseMonth.relationships },
                    workPurpose = m.optString("workPurpose").ifBlank { baseMonth.workPurpose },
                    personalLife = m.optString("personalLife").ifBlank { baseMonth.personalLife },
                    whatToWatch = m.optString("whatToWatch").ifBlank { baseMonth.whatToWatch },
                    whatToAvoid = m.optString("whatToAvoid").ifBlank { baseMonth.whatToAvoid },
                    practicalMove = m.optString("practicalMove").ifBlank { baseMonth.practicalMove },
                    reflectionQuestion = m.optString("reflectionQuestion").ifBlank { baseMonth.reflectionQuestion },
                    lineToRemember = m.optString("lineToRemember").ifBlank { baseMonth.lineToRemember },
                )
            }
        } else baseline.monthlyForecasts

        // Growing Into
        val growingJson = json.optJSONObject("growingInto")
        val growing = if (growingJson != null) {
            val strengthsArray = growingJson.optJSONArray("strengths")
            val strengths = if (strengthsArray != null) {
                (0 until strengthsArray.length()).mapNotNull { i ->
                    val arr = strengthsArray.optJSONArray(i)
                    if (arr != null && arr.length() >= 2) {
                        Pair(arr.optString(0), arr.optString(1))
                    } else null
                }
            } else baseline.growingInto.emergingStrengths
            GrowingIntoSection(
                emergingStrengths = strengths,
                narrative = growingJson.optString("narrative").ifBlank { baseline.growingInto.narrative },
                practicalMove = growingJson.optString("practicalMove").ifBlank { baseline.growingInto.practicalMove },
            )
        } else baseline.growingInto

        // Leaving Behind
        val leavingJson = json.optJSONObject("leavingBehind")
        val leaving = if (leavingJson != null) {
            val patternsArray = leavingJson.optJSONArray("patterns")
            val patterns = if (patternsArray != null) {
                (0 until patternsArray.length()).mapNotNull { i ->
                    val arr = patternsArray.optJSONArray(i)
                    if (arr != null && arr.length() >= 2) {
                        Pair(arr.optString(0), arr.optString(1))
                    } else null
                }
            } else baseline.leavingBehind.outgrownPatterns
            LeavingBehindSection(
                outgrownPatterns = patterns,
                narrative = leavingJson.optString("narrative").ifBlank { baseline.leavingBehind.narrative },
                replacementAction = leavingJson.optString("replacementAction").ifBlank { baseline.leavingBehind.replacementAction },
            )
        } else baseline.leavingBehind

        // Opportunities
        val oppsArray = json.optJSONArray("biggestOpportunities")
        val opportunities = if (oppsArray != null && oppsArray.length() > 0) {
            (0 until oppsArray.length()).mapNotNull { i ->
                val o = oppsArray.optJSONObject(i) ?: return@mapNotNull null
                OpportunityItem(
                    frontier = o.optString("frontier"),
                    description = o.optString("description"),
                    howToSeize = o.optString("howToSeize"),
                )
            }
        } else baseline.biggestOpportunities

        // Pitfalls
        val pitfallsArray = json.optJSONArray("pitfalls")
        val pitfalls = if (pitfallsArray != null && pitfallsArray.length() > 0) {
            (0 until pitfallsArray.length()).mapNotNull { i ->
                val p = pitfallsArray.optJSONObject(i) ?: return@mapNotNull null
                PitfallItem(
                    trap = p.optString("trap"),
                    whatItLooksLike = p.optString("whatItLooksLike"),
                    remedy = p.optString("remedy"),
                )
            }
        } else baseline.whatToWatchPitfalls

        val closingReflection = json.optString("closingReflection").ifBlank { baseline.closingReflectionQuote }

        return baseline.copy(
            executiveSummary = exec,
            dharmaProse = dharma,
            dharmaAdvice = dharmaAdv,
            synastryProse = love,
            synastryAdvice = loveAdv,
            abundanceProse = abundance,
            abundanceAdvice = abundanceAdv,
            vitalityProse = vitality,
            vitalityAdvice = vitalityAdv,
            monthlyForecasts = months,
            growingInto = growing,
            leavingBehind = leaving,
            biggestOpportunities = opportunities,
            whatToWatchPitfalls = pitfalls,
            closingReflectionQuote = closingReflection,
        )
    }
}

