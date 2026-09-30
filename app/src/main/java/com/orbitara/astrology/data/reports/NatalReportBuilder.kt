package com.orbitara.astrology.data.reports

import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlacementInterpretations
import com.orbitara.astrology.data.PlanetHouseInterpretations
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.hasUnknownBirthTime
import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPdfRenderer

/**
 * The full birth-chart reading as a multi-page document: an overview, one page for every
 * planet (its sign, its house, and what that means in real life), and all twelve houses.
 *
 * Built on the device from the calculated chart and Orbitara's own written interpretations
 * ([PlanetHouseInterpretations], [PlacementInterpretations]), so it is instant, works offline,
 * costs nothing per copy and reads the same every time it is opened. Nothing in it is invented:
 * a planet without a real sign or house is left out rather than filled in.
 *
 * The first [FREE_PAGES] pages are readable before purchase; the natal chart unlock opens the
 * rest and the download.
 */
object NatalReportBuilder {

    /** Pages readable before purchase: the cover, the overview, and the first planet. */
    const val FREE_PAGES = 3

    /** Minimum sections for a document worth rendering (overview + planets + houses). */
    const val MIN_SECTIONS = 4

    private val ORDER = listOf(
        "Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn",
        "Rahu", "Ketu", "Uranus", "Neptune", "Pluto",
    )

    private val WHAT_IT_RULES = mapOf(
        "Sun" to "who you are at the centre: identity, confidence and what you are here to build",
        "Moon" to "your inner life: moods, needs and what makes you feel safe",
        "Mercury" to "how you think, learn, talk and decide",
        "Venus" to "how you love, what you value and what you find beautiful",
        "Mars" to "your drive: how you act, compete, desire and deal with anger",
        "Jupiter" to "where life expands for you: growth, luck, teachers and faith",
        "Saturn" to "where you are tested and where you build lasting strength through patience",
        "Rahu" to "the hunger your life keeps pulling you toward, and the new ground you are meant to break",
        "Ketu" to "what you already know by heart, and what you are learning to let go of",
        "Uranus" to "where you break from convention and need freedom",
        "Neptune" to "where you dream, idealise and sense what others miss",
        "Pluto" to "where you go through deep change and find your real power",
    )

    private val SIGNS = listOf(
        "Aries" to listOf("aries", "mesha"),
        "Taurus" to listOf("taurus", "vrishabha", "vrishabh", "vrushabha"),
        "Gemini" to listOf("gemini", "mithuna", "mithun"),
        "Cancer" to listOf("cancer", "karka", "karkata", "karkataka"),
        "Leo" to listOf("leo", "simha"),
        "Virgo" to listOf("virgo", "kanya"),
        "Libra" to listOf("libra", "tula", "thula"),
        "Scorpio" to listOf("scorpio", "vrishchika", "vrischika", "vrishchik"),
        "Sagittarius" to listOf("sagittarius", "dhanu", "dhanus"),
        "Capricorn" to listOf("capricorn", "makara", "makar"),
        "Aquarius" to listOf("aquarius", "kumbha", "kumbh"),
        "Pisces" to listOf("pisces", "meena", "mina", "meen"),
    )

    /** English sign name for a Western or Vedic spelling, or null when it is not a sign. */
    fun englishSign(raw: String?): String? {
        val key = raw?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        return SIGNS.firstOrNull { (_, names) -> names.any { key == it || key.startsWith(it) } }?.first
    }

    private fun canonicalPlanet(name: String): String? =
        ORDER.firstOrNull { it.equals(name.trim(), ignoreCase = true) }

    /** The planets this report can honestly read: a known body, a real sign and a real house. */
    fun readablePlanets(chart: NatalChartData): List<PlanetPosition> =
        chart.planets
            .filter { canonicalPlanet(it.name) != null && englishSign(it.rasiName) != null && it.house in 1..12 }
            .distinctBy { canonicalPlanet(it.name) }
            .sortedBy { ORDER.indexOf(canonicalPlanet(it.name)) }

    /** The document, or null when the chart has too little real data to read. */
    fun build(profile: UserProfile, chart: NatalChartData): ReportDocument? {
        val planets = readablePlanets(chart)
        if (planets.size < 3) return null

        val sun = planets.firstOrNull { canonicalPlanet(it.name) == "Sun" }
        val moon = planets.firstOrNull { canonicalPlanet(it.name) == "Moon" }
        val sunSign = englishSign(sun?.rasiName)
        val moonSign = englishSign(moon?.rasiName)
        val rising = englishSign(chart.ascendant)
        val timeUnknown = profile.hasUnknownBirthTime()
        val who = profile.name.trim().ifBlank { sunSign?.let { "$it Sun" } ?: "Your chart" }

        val sections = mutableListOf<ReportDocument.Section>()

        // ── Overview ──────────────────────────────────────────────────────────
        sections += ReportDocument.Section(
            id = "overview",
            title = "Your chart at a glance",
            startsOnNewPage = true,
            plate = sunSign?.lowercase(),
            importance = ReportDocument.Section.Importance.CORE,
            blocks = buildList {
                add(Block.Paragraph(
                    "This is the sky at the moment you were born, read planet by planet. Each page " +
                        "that follows takes one planet: the sign it was in, the part of life (house) " +
                        "it lands in, and how that shows up in your days.",
                    lead = true,
                ))
                val bigThree = buildList {
                    sunSign?.let { add("Sun" to "$it. ${PlacementInterpretations.sun(it).essence}") }
                    moonSign?.let { add("Moon" to "$it. ${PlacementInterpretations.moon(it).essence}") }
                    if (rising != null && !timeUnknown) {
                        add("Rising" to "$rising. The first impression you give and how you meet new situations.")
                    }
                }
                if (bigThree.isNotEmpty()) {
                    add(Block.SubHeading("Your big three"))
                    add(Block.DefinitionList(bigThree, marker = false))
                }
                add(Block.SubHeading("Where everything sits"))
                add(Block.DataTable(
                    header = "Planet" to "Sign and house",
                    rows = planets.map { p ->
                        val name = canonicalPlanet(p.name)!!
                        val retro = if (p.isRetrograde) " (retrograde)" else ""
                        name to "${englishSign(p.rasiName)}, ${YearReportBuilder.ordinal(p.house)} house$retro"
                    },
                ))
                if (timeUnknown) {
                    add(Block.Callout(
                        title = "About your birth time",
                        body = "Your birth time was not given, so the chart is cast for noon. Planet " +
                            "signs are reliable; the houses and rising sign are approximate.",
                    ))
                }
            },
        )

        // ── One page per planet ───────────────────────────────────────────────
        planets.forEach { p ->
            val name = canonicalPlanet(p.name)!!
            val sign = englishSign(p.rasiName)!!
            val insight = PlanetHouseInterpretations.getInsight(name, p.house)
            val signReading = PlacementInterpretations.forPlanet(name, sign)
            val house = PlanetHouseInterpretations.getHouseOverview(p.house)
            sections += ReportDocument.Section(
                id = "planet-${name.lowercase()}",
                eyebrow = "$name in $sign · ${YearReportBuilder.ordinal(p.house)} house",
                title = insight.title,
                startsOnNewPage = true,
                plate = sign.lowercase(),
                importance = ReportDocument.Section.Importance.CORE,
                blocks = buildList {
                    add(Block.Paragraph(
                        "$name describes ${WHAT_IT_RULES[name]}. In your chart it sits in $sign, in the " +
                            "${YearReportBuilder.ordinal(p.house)} house of ${house.title.lowercase()}.",
                        lead = true,
                    ))
                    signReading?.let { r ->
                        add(Block.Paragraph(r.essence))
                        add(Block.SubHeading("How it shows up"))
                        add(Block.Paragraph(r.inDailyLife))
                    }
                    add(Block.Paragraph(insight.prediction))
                    add(Block.DefinitionList(
                        buildList {
                            add("Your strength" to insight.superpower)
                            add("Watch for" to insight.watchOut)
                            add("Work and money" to insight.wealthAndCareer)
                            signReading?.let { add("What you need" to it.need) }
                        },
                        marker = false,
                    ))
                    add(Block.Callout(
                        title = "What helps",
                        body = signReading?.whatHelps?.let { "$it ${insight.karmicAdvice}" } ?: insight.karmicAdvice,
                    ))
                    if (p.isRetrograde && name !in listOf("Rahu", "Ketu", "Sun", "Moon")) {
                        add(Block.Paragraph(
                            "$name was retrograde when you were born: its themes turn inward first and " +
                                "often mature later in life, after you have worked them out on your own terms.",
                            italic = true,
                        ))
                    }
                },
            )
        }

        // ── The twelve houses ─────────────────────────────────────────────────
        val byHouse = planets.groupBy { it.house }
        fun houseSection(range: IntRange, id: String, title: String) = ReportDocument.Section(
            id = id,
            title = title,
            startsOnNewPage = true,
            importance = ReportDocument.Section.Importance.STANDARD,
            blocks = range.flatMap { h ->
                val overview = PlanetHouseInterpretations.getHouseOverview(h)
                val here = byHouse[h].orEmpty().map { canonicalPlanet(it.name)!! }
                listOf(
                    Block.SubHeading("${YearReportBuilder.ordinal(h)} house · ${overview.title}"),
                    Block.Paragraph(
                        overview.summary + " " + if (here.isEmpty())
                            "No planets sit here, so these themes run quietly in the background of your life."
                        else
                            "${joinNames(here)} ${if (here.size == 1) "sits" else "sit"} here, so this part of life gets a lot of your attention.",
                    ),
                )
            },
        )
        sections += houseSection(1..6, "houses-1", "Your twelve houses: 1 to 6")
        sections += houseSection(7..12, "houses-2", "Your twelve houses: 7 to 12")

        val birthLabel = listOfNotNull(
            profile.birthDay.takeIf { it in 1..31 }?.toString(),
            profile.birthMonth.takeIf { it in 1..12 }?.let { java.time.Month.of(it).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH) },
            profile.birthYear.trim().ifBlank { null },
        ).joinToString(" ")

        return ReportDocument(
            kind = ReportDocument.Kind.NATAL_CHART,
            fileTitle = ReportPdfRenderer.fileName(ReportDocument.Kind.NATAL_CHART, who),
            cover = ReportDocument.Cover(
                title = "Your Birth Chart",
                subtitle = "Every planet in your chart, where it sits and what it means in your real life.",
                subjectLine = who,
                dateLine = if (birthLabel.isNotBlank()) {
                    val place = profile.birthPlace.trim()
                    if (place.isNotEmpty()) "Born $birthLabel in $place" else "Born $birthLabel"
                } else "",
                eyebrow = "Orbitara · Natal chart",
                plates = listOfNotNull(sunSign?.lowercase()),
                stats = buildList {
                    sunSign?.let { add("Sun" to it) }
                    moonSign?.let { add("Moon" to it) }
                    if (rising != null && !timeUnknown) add("Rising" to rising)
                    add("Planets" to planets.size.toString())
                },
            ),
            frameNote = "Vedic sidereal zodiac (Lahiri). Every sign and house in this report was " +
                "calculated from your birth date, time and place; none was written by hand.",
            provenance = listOf(
                "Planet positions were calculated from your birth details in the Vedic sidereal zodiac.",
                if (timeUnknown)
                    "Without a birth time the chart is cast for noon, so houses and the rising sign are approximate."
                else
                    "Houses are counted from your rising sign, found from your birth time and place.",
                "The interpretations are Orbitara's own writing for each planet, sign and house.",
            ),
            sections = sections,
        )
    }

    private fun joinNames(names: List<String>): String = when (names.size) {
        0 -> ""
        1 -> names[0]
        2 -> "${names[0]} and ${names[1]}"
        else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
    }
}
