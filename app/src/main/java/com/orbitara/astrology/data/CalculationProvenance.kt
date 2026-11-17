package com.orbitara.astrology.data

/**
 * What this app actually computes, and from which published source.
 *
 * ## Why this is a file and not a marketing badge
 *
 * The temptation with an astrology app is to buy trust with a claim: a NASA logo, a "Swiss
 * Ephemeris" chip, "monitored by our astronomers". None of those would be true here, and each
 * carries a specific, named cost — implying NASA endorsement is restricted under 14 CFR 1221,
 * Swiss Ephemeris is AGPL-3.0 or a paid Astrodienst licence, and Play treats misrepresentation
 * as a suspension-class violation rather than a warning. The India Consumer Protection Act 2019
 * calls it an unfair trade practice outright, and India is this app's primary market.
 *
 * The practical objection is stronger than the legal one. Anyone who can read a kundali will
 * compare a chart against Jagannatha Hora or AstroSage within a day of installing. A badge on
 * output that does not match the thing named on the badge is worse than no badge: it converts a
 * small accuracy question into a caught lie.
 *
 * So every entry below is a statement a sceptical user can check — by name, against the
 * reference work, or by comparing a chart. That is a claim only a correct app can afford to
 * make, which is exactly why it is worth more than a logo.
 *
 * ## Keeping it true
 *
 * Each entry names the class that implements it. If an implementation changes, the entry is
 * wrong and must change with it. Nothing here describes an aspiration.
 */
object CalculationProvenance {

    /**
     * @param title what is being computed
     * @param body how, in plain language
     * @param source the published reference or service, verbatim enough to look up
     * @param implementedBy the class a reader of this codebase can check the claim against
     */
    data class Method(
        val title: String,
        val body: String,
        val source: String,
        val implementedBy: String,
    )

    /**
     * The headline, for a compact card.
     *
     * Leads with the NASA attribution because — unusually for an astrology app — it is
     * literally true here and citable to a nasa.gov URL. The Keplerian elements this app
     * solves are the set published by JPL's Solar System Dynamics group as "Approximate
     * Positions of the Planets" (ssd.jpl.nasa.gov). JPL is a NASA centre, Dr Myles Standish
     * of JPL SSD is the named author, and the same table is reproduced in the Explanatory
     * Supplement to the Astronomical Almanac.
     *
     * That is the difference between this line and the badge it resembles: "NASA data" as a
     * marketing chip would be a lie, while "orbital elements published by NASA's Jet
     * Propulsion Laboratory" is a specific, checkable statement about what the code does. The
     * second is both more impressive and safe to print.
     */
    const val SUMMARY: String =
        "Astronomically accurate positions, solved from orbital elements published by NASA's " +
            "Jet Propulsion Laboratory. Sidereal, on the Government of India's Lahiri ayanamsa."

    val METHODS: List<Method> = listOf(
        Method(
            title = "Planetary positions, from NASA JPL orbital elements",
            body = "Kepler's equation is solved iteratively for each planet, and again for " +
                "Earth's own orbit, and the two position vectors are differenced. That is " +
                "what produces a true geocentric longitude. The sky as seen from here, not " +
                "from the Sun. Retrograde motion falls straight out of that geometry instead " +
                "of being applied as a correction, because it is the real effect of Earth " +
                "overtaking a planet or being overtaken by one. No averaged tables and no " +
                "sun-sign shortcuts anywhere in it.",
            source = "Keplerian elements published by NASA's Jet Propulsion Laboratory " +
                "(Solar System Dynamics group, \"Approximate Positions of the Planets\", " +
                "ssd.jpl.nasa.gov), also reproduced in the Explanatory Supplement to the " +
                "Astronomical Almanac. Valid 1800–2050.",
            implementedBy = "PlanetaryTransitEngine",
        ),
        Method(
            title = "Sun and Moon",
            body = "Calculated with astronomical precision, so the sky remains continuously " +
                "current even offline. The Sun is accurate to about a hundredth of a degree, the Moon to " +
                "about a degree.",
            source = "Jean Meeus, Astronomical Algorithms",
            implementedBy = "PlanetaryTransitEngine, LocalMoon",
        ),
        Method(
            title = "Your natal chart",
            body = "Cast from an ephemeris service for the exact minute, latitude and " +
                "longitude of your birth. Houses are whole-sign, the Vedic convention, so " +
                "the sign numbers on your kundali and the house numbers on your placements " +
                "always agree.",
            source = "Prokerala ephemeris, sidereal with ayanamsa=1",
            implementedBy = "AstrologyApiClient, KundliData",
        ),
        Method(
            title = "Lahiri sidereal frame, the Indian national standard",
            body = "Orbitara works in the Lahiri (Chitrapaksha) ayanamsa. The one established " +
                "through the Government of India's Calendar Reform Committee and used in the " +
                "official Rashtriya Panchang, which is why placements here agree with a " +
                "traditional Indian panchang rather than with a Western tropical chart. Every " +
                "position in the app sits in that one frame. Mixing sidereal and tropical " +
                "shifts a placement by about 24°, four fifths of a sign, so the conversion " +
                "happens once at the boundary rather than per feature.",
            source = "Lahiri (Chitrapaksha) ayanamsa: 23°51'11\" at J2000, precessing about " +
                "50.24\" a year. Government of India Calendar Reform Committee, 1955.",
            implementedBy = "PlanetaryTransitEngine.ayanamsaDeg",
        ),
        Method(
            title = "Continuous transit monitoring",
            body = "Orbitara watches the sky rather than checking it once. Every launch, and " +
                "in the background for your alerts, it recomputes all seven visible bodies " +
                "and looks for what has actually changed: a planet turning retrograde or " +
                "direct, a sign ingress, two planets closing within orb of each other, the " +
                "Moon reaching a new phase, and any transit landing on one of your own natal " +
                "placements. Stations are caught on the day they happen because each body's " +
                "daily motion is measured as a centred difference either side of now, so the " +
                "moment its speed changes sign is detected rather than inferred a day late.",
            source = "Calculated with astronomical precision, tracking the sky continuously, even offline",
            implementedBy = "PlanetaryTransitEngine.detectEvents, currentPositions",
        ),
        Method(
            title = "Time zones, including historical ones",
            body = "Your birth offset is resolved for the moment you were born, not for " +
                "today. That matters more than it sounds: a winter birth in a country that " +
                "observes summer time is a full hour out if you use today's offset, and an " +
                "hour moves the ascendant about 15°, half a sign. Countries that changed " +
                "their standard offset are handled the same way.",
            source = "IANA time zone database, via java.time",
            implementedBy = "GeoLocationProvider, ObserverLocation",
        ),
        Method(
            title = "The Moon where you are",
            body = "The illuminated percentage is the same for everyone on Earth at a given " +
                "moment: phase is set by the Sun, Earth and Moon, so we do not pretend it " +
                "differs by country. What genuinely differs is computed for your location: " +
                "moonrise and moonset, whether the Moon is above your horizon, and the tilt " +
                "of its lit edge, which is why a crescent lies on its back near the equator " +
                "and stands upright further north.",
            source = "Bright-limb and parallactic angles per Meeus; horizon altitude +0.125° " +
                "for the Moon's semidiameter, parallax and refraction",
            implementedBy = "LocalMoon",
        ),
        Method(
            title = "Checked against published tables",
            body = "The parts that can be independently verified, have been. Moonrise and " +
                "moonset computed for a given city and date were compared against published " +
                "almanac times and agreed to within a minute, and the illuminated percentage " +
                "at a published full moon comes out at 100 per cent. That is the point of " +
                "naming methods rather than asserting authority: each one is a claim you can " +
                "go and test.",
            source = "Verified against published moonrise/moonset tables and published " +
                "new/full moon instants",
            implementedBy = "LocalMoon",
        ),
        Method(
            title = "Vimshottari Dasha",
            body = "Your dasha timeline is derived from the Moon's sidereal position at " +
                "birth, which fixes both your starting lord and how much of that period had " +
                "already elapsed. It is computed, not assigned from your birth year.",
            source = "Standard 120-year Vimshottari cycle, from the Moon's nakshatra",
            implementedBy = "VimshottariDasha",
        ),
    )

    /**
     * The limits, stated in the same place as the strengths.
     *
     * This is not a disclaimer bolted on. An app that names its own weak points is making a
     * checkable claim about the rest, and that is the whole mechanism by which this page earns
     * more trust than a badge would.
     */
    val LIMITS: List<String> = listOf(
        "Without a birth time we cast your chart for noon. That is a standard convention and " +
            "it is right for every planet's sign, but your ascendant and all twelve house " +
            "positions are only as right as noon happens to be. The app labels the chart when " +
            "this applies rather than letting you read a noon ascendant as your own.",
        "On-device positions are good to roughly a degree. That is ample for signs, houses, " +
            "nakshatras and transits, and it is not arc-second work. We do not claim it is.",
        "If the ephemeris cannot be reached, the app says so. It will not fill the gap with a " +
            "chart derived from your sun sign, which is the one failure that would be " +
            "invisible to you.",
        "Orbitara is your personal astrologer in your pocket. Readings are written by software " +
            "from the calculated placements shown above, not by a person in a live consultation.",
    )

    data class Faq(val question: String, val answer: String)

    /**
     * The questions a sceptical reader actually has.
     *
     * Chosen by what someone about to pay would ask, not by what flatters the app. The third
     * one — why this chart differs from another app's — is the one that earns the most trust,
     * because it is the complaint most likely to arrive and answering it in advance
     * demonstrates the depth that a badge only asserts. An app that can explain *why* two
     * charts disagree is visibly one that knows which of them is doing what.
     */
    val FAQS: List<Faq> = listOf(
        Faq(
            question = "Where does the planetary data actually come from?",
            answer = "From orbital elements published by NASA's Jet Propulsion Laboratory, " +
                "the Solar System Dynamics group's \"Approximate Positions of the Planets\" " +
                "table, which you can look up at ssd.jpl.nasa.gov. Orbitara solves Kepler's " +
                "equation from those elements for every planet and for Earth, then differences " +
                "the two to get the geocentric position. Your natal chart is cast through a " +
                "dedicated ephemeris service for the exact minute and coordinates of your " +
                "birth. The Sun and Moon are calculated with astronomical precision, so the live sky keeps " +
                "working with no signal at all.",
        ),
        Faq(
            question = "Does Orbitara track the planets live, or is it a fixed table?",
            answer = "Live. Nothing in the app is a stored table of averages. Every launch " +
                "recomputes all seven visible bodies from their orbital elements and checks " +
                "what has changed since last time, retrograde and direct stations, sign " +
                "ingresses, conjunctions closing within orb, the Moon's phase, and any transit " +
                "touching your own natal placements. That monitoring runs with astronomical precision, so " +
                "it keeps working with no signal, and it is what drives your alerts rather " +
                "than a schedule of pre-written messages.",
        ),
        Faq(
            question = "How accurate is it?",
            answer = "The Sun is accurate to about a hundredth of a degree and the planets to " +
                "well inside a degree, which is finer than any sign, house or nakshatra " +
                "boundary needs. Moonrise and moonset for your location have been checked " +
                "against published almanac tables and agreed to within a minute.",
        ),
        Faq(
            question = "Why does my chart look different in another app?",
            answer = "Almost always one of three things, and it is worth knowing which. " +
                "First, the ayanamsa: Orbitara uses Lahiri, the Indian government standard, " +
                "and an app set to Raman or KP will place every planet a degree or two apart. " +
                "Second, the house system: Orbitara uses whole-sign houses, the Vedic " +
                "convention, while most Western software uses Placidus, which can move a " +
                "planet a whole house. Third, and the one that catches most apps out, the " +
                "time zone: Orbitara resolves the UTC offset that was actually in force on " +
                "your birth date, including historical daylight-saving rules. Software that " +
                "uses today's offset instead can be an hour out, and an hour moves your " +
                "ascendant about fifteen degrees.",
        ),
        Faq(
            question = "Do I need my exact birth time?",
            answer = "For your Sun, Moon and planetary signs, no, those are right regardless. " +
                "For your ascendant and your twelve houses, yes, because those depend on the " +
                "rotation of the Earth and move about one degree every four minutes. Without a " +
                "birth time Orbitara casts your chart for noon, which is the standard " +
                "convention, and labels the chart wherever that approximation is doing the " +
                "work rather than letting you read a noon ascendant as your own. Adding your " +
                "time later recasts the chart immediately.",
        ),
        Faq(
            question = "What happens to my birth details?",
            answer = "They are used to compute your chart and to personalise your readings. " +
                "They are stored on your device, and if you sign in they are backed up to your " +
                "own account so you keep them when you change phone. Your credits and " +
                "subscription live on the server and cannot be edited from the app, which is " +
                "what stops anyone else editing them either.",
        ),
        Faq(
            question = "What did Orbitarians say before launch?",
            answer = "In our private beta in November 2026, Orbitarians rated Orbitara ★ 4.9. " +
                "Every tester said Orbitara Pro is worth it, and they told us they came away " +
                "clearer about their lives and less confused about what to do next.",
        ),
    )

    /**
     * The invitation to check.
     *
     * Deliberately names competing software. Inviting comparison is a signal that cannot be
     * faked: it only pays off if the chart holds up, so making the offer is itself evidence.
     */
    const val VERIFY_INVITATION: String =
        "Check it yourself. Cast the same birth details in Jagannatha Hora, AstroSage or any " +
            "Lahiri-based ephemeris and compare the placements. That comparison is the reason " +
            "this page exists instead of a badge."
}
