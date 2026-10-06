package com.orbitara.astrology.data.reports

import com.orbitara.astrology.data.AspectEngine
import com.orbitara.astrology.data.AspectType
import com.orbitara.astrology.data.NatalChartData
import com.orbitara.astrology.data.PlacementInterpretations
import com.orbitara.astrology.data.PlanetHouseInterpretations
import com.orbitara.astrology.data.PlanetPosition
import com.orbitara.astrology.data.UserProfile
import com.orbitara.astrology.data.hasUnknownBirthTime
import com.orbitara.astrology.data.plottableBodies
import com.orbitara.astrology.utils.report.Block
import com.orbitara.astrology.utils.report.ReportDocument
import com.orbitara.astrology.utils.report.ReportPdfRenderer
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.floor

/*
 * "Your Birth Chart": the multi-page reading that ships with the natal chart PDF.
 *
 * Three layers, as for the other paid reports (see ReportContracts.kt):
 *  1. Facts, calculated on the phone from the reader's cached chart. Nothing is estimated.
 *  2. Prose, written once by /report-writing (kind "natal") from those facts, cached forever.
 *  3. The document, built here. When the prose is not available (offline, first open before
 *     the network answers) the document is built from Orbitara's own hand-written placement
 *     library instead, so the PDF is always complete.
 */

// ─────────────────────────────────────────────────────────────────────────── signs

object NatalSigns {
    val SIGNS = listOf(
        "Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo",
        "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces",
    )

    private val SANSKRIT = mapOf(
        "mesha" to "Aries", "vrishabha" to "Taurus", "vrishabh" to "Taurus", "mithuna" to "Gemini",
        "karka" to "Cancer", "karkata" to "Cancer", "kataka" to "Cancer", "simha" to "Leo",
        "kanya" to "Virgo", "tula" to "Libra", "vrischika" to "Scorpio", "vrishchika" to "Scorpio",
        "dhanu" to "Sagittarius", "dhanus" to "Sagittarius", "makara" to "Capricorn",
        "kumbha" to "Aquarius", "meena" to "Pisces", "mina" to "Pisces",
    )

    private val ELEMENT = mapOf(
        "Aries" to "Fire", "Leo" to "Fire", "Sagittarius" to "Fire",
        "Taurus" to "Earth", "Virgo" to "Earth", "Capricorn" to "Earth",
        "Gemini" to "Air", "Libra" to "Air", "Aquarius" to "Air",
        "Cancer" to "Water", "Scorpio" to "Water", "Pisces" to "Water",
    )

    /** The English sign for a body: from its longitude when real, else from its sign name. */
    fun signOf(p: PlanetPosition): String? {
        if (p.longitude != 0.0 && p.longitude.isFinite()) {
            val idx = floor(((p.longitude % 360.0) + 360.0) % 360.0 / 30.0).toInt().coerceIn(0, 11)
            return SIGNS[idx]
        }
        return normalise(p.rasiName)
    }

    fun normalise(name: String): String? {
        val n = name.trim()
        SIGNS.firstOrNull { it.equals(n, ignoreCase = true) }?.let { return it }
        return SANSKRIT[n.lowercase()]
    }

    // ── Display: English first, Sanskrit as optional secondary ──────────────────────────
    //
    // Every sign a reader sees is the familiar English name. The chart service can answer in
    // Sanskrit ("Vrischika"), which put "Moon in Vrischika" next to "Pisces Sun" and read as two
    // different apps. Sanskrit stays available as secondary depth (birth chart detail, kundali),
    // and only for sidereal positions, where the rashi name is accurate.

    /** Label for the sidereal (Lahiri) frame the kundali and live sky use. */
    const val SYSTEM_VEDIC = "Vedic (sidereal)"

    /** Label for the seasonal frame the daily horoscope, Big Three and reports use. */
    const val SYSTEM_WESTERN = "Western (tropical)"

    private val SANSKRIT_NAMES = listOf(
        "Mesha", "Vrishabha", "Mithuna", "Karka", "Simha", "Kanya",
        "Tula", "Vrischika", "Dhanu", "Makara", "Kumbha", "Meena",
    )

    /** The English sign name for any spelling ("Vrischika" → "Scorpio"); unknown input unchanged. */
    fun english(name: String?): String {
        val n = name?.trim().orEmpty()
        return normalise(n) ?: n
    }

    /** The Sanskrit rashi name for a sign in either language, or null when unknown. */
    fun sanskritOf(name: String?): String? =
        normalise(name.orEmpty())?.let { SANSKRIT_NAMES[SIGNS.indexOf(it)] }

    /** "Scorpio · Vrischika" — for sidereal positions only. Falls back to the English name. */
    fun withSanskrit(name: String?): String {
        val en = english(name)
        val sa = sanskritOf(en) ?: return en
        return "$en · $sa"
    }

    fun elementOf(sign: String?): String? = sign?.let { ELEMENT[it] }

    /** Degrees within the sign, 0 until 30, or null when there is no real longitude. */
    fun degreeInSign(p: PlanetPosition): Double? =
        p.longitude.takeIf { it != 0.0 && it.isFinite() }?.let { ((it % 30.0) + 30.0) % 30.0 }
}

// ─────────────────────────────────────────────────────────────────────────── facts

data class NatalPlacementFact(
    val body: String,
    val sign: String,
    val house: Int?,
    val degree: Double?,
    val retrograde: Boolean,
    val nakshatra: String,
)

data class NatalAspectFact(val a: String, val b: String, val aspect: AspectType, val orb: Double)

data class NatalFacts(
    val name: String,
    val birthTimeKnown: Boolean,
    val rising: String?,
    val placements: List<NatalPlacementFact>,
    val elements: Map<String, Int>,
    val aspects: List<NatalAspectFact>,
) {
    fun placement(body: String): NatalPlacementFact? = placements.firstOrNull { it.body == body }

    /** The facts block for /report-writing. Bounds mirror the server's validation. */
    fun toJson(profile: UserProfile): JSONObject {
        val json = JSONObject()
        json.put("name", name.trim().substringBefore(' ').take(60))
        json.put("locale", java.util.Locale.getDefault().toLanguageTag().take(12))
        json.put("birthTimeKnown", birthTimeKnown)
        rising?.let { json.put("rising", it) }
        json.put("placements", JSONArray().apply {
            placements.forEach { p ->
                put(JSONObject().apply {
                    put("body", p.body)
                    put("sign", p.sign)
                    if (birthTimeKnown && p.house != null) put("house", p.house)
                    p.degree?.let { put("degree", Math.round(it * 10.0) / 10.0) }
                    if (p.retrograde) put("retrograde", true)
                    if (p.nakshatra.isNotBlank()) put("nakshatra", p.nakshatra.take(30))
                })
            }
        })
        json.put("elements", JSONObject().apply { elements.forEach { (k, v) -> put(k, v) } })
        json.put("aspects", JSONArray().apply {
            aspects.take(14).forEach { a ->
                put(JSONObject().apply {
                    put("a", a.a); put("b", a.b)
                    put("aspect", a.aspect.label.lowercase())
                    put("orb", Math.round(a.orb * 10.0) / 10.0)
                })
            }
        })
        val reader = JSONObject()
        profile.birthYear.trim().toIntOrNull()?.let { y ->
            val age = java.time.LocalDate.now().year - y
            if (age in 13..110) reader.put("age", age)
        }
        profile.gender.trim().take(20).takeIf { it.isNotEmpty() }?.let { reader.put("gender", it) }
        profile.coreFocus.trim().take(60).takeIf { it.isNotEmpty() }?.let { reader.put("goal", it) }
        profile.lifeScore.takeIf { it in 0..10 }?.let { reader.put("lifeScore", it) }
        if (reader.length() > 0) json.put("reader", reader)
        return json
    }
}

object NatalFactsBuilder {

    /** Reading order. Chart angles are not bodies. */
    val ORDER = listOf(
        "Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn",
        "Rahu", "Ketu", "Uranus", "Neptune", "Pluto",
    )

    fun build(profile: UserProfile, chart: NatalChartData): NatalFacts? {
        val timeKnown = !profile.hasUnknownBirthTime()
        val bodies = chart.plottableBodies()
        val placements = ORDER.mapNotNull { name ->
            val p = bodies.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: return@mapNotNull null
            val sign = NatalSigns.signOf(p) ?: return@mapNotNull null
            NatalPlacementFact(
                body = name,
                sign = sign,
                house = p.house.takeIf { timeKnown && it in 1..12 },
                degree = NatalSigns.degreeInSign(p),
                retrograde = p.isRetrograde && name != "Rahu" && name != "Ketu",
                nakshatra = p.nakshatraName.trim(),
            )
        }
        if (placements.none { it.body == "Sun" }) return null

        val rising = if (timeKnown) {
            chart.planets.firstOrNull { it.name.equals("Ascendant", ignoreCase = true) }
                ?.let { NatalSigns.signOf(it) }
                ?: NatalSigns.normalise(chart.ascendant)
        } else null

        val elementCount = mutableMapOf("Fire" to 0, "Earth" to 0, "Air" to 0, "Water" to 0)
        (placements.filter { it.body in ORDER.take(7) }.map { it.sign } + listOfNotNull(rising))
            .forEach { s -> NatalSigns.elementOf(s)?.let { elementCount[it] = (elementCount[it] ?: 0) + 1 } }

        val aspects = runCatching {
            AspectEngine.calculateAspects(bodies.filter { it.longitude != 0.0 })
                .filter { a ->
                    val pair = setOf(a.planet1.name.lowercase(), a.planet2.name.lowercase())
                    pair != setOf("rahu", "ketu") && a.planet1.name in ORDER.map { it } && a.planet2.name in ORDER.map { it }
                }
                .map { NatalAspectFact(a = it.planet1.name, b = it.planet2.name, aspect = it.type, orb = it.orb) }
        }.getOrDefault(emptyList())

        return NatalFacts(
            name = profile.name,
            birthTimeKnown = timeKnown,
            rising = rising,
            placements = placements,
            elements = elementCount,
            aspects = aspects,
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────── prose

data class NatalPlanetProse(
    val title: String,
    val essence: String,
    val inLife: String,
    val gift: String,
    val watch: String,
    val move: String,
)

data class NatalProse(
    val openingTitle: String,
    val opening: List<String>,
    val bigThree: String,
    val elements: String,
    val strengths: List<TitledText>,
    val growth: List<TitledText>,
    val love: String,
    val work: String,
    val money: String,
    val planets: Map<String, NatalPlanetProse>,
    val letter: String,
)

object NatalProseParser {
    // A JSON null reads back from optString as "null", which the report validator then
    // refuses as placeholder text; treat it as absent.
    private fun JSONObject.s(n: String) =
        if (isNull(n)) "" else optString(n, "").trim().takeUnless { it.equals("null", true) }.orEmpty()

    private fun JSONObject.paragraphs(n: String): List<String> {
        optJSONArray(n)?.let { a -> return (0 until a.length()).mapNotNull { (if (a.isNull(it)) "" else a.optString(it, "").trim()).takeIf { t -> t.isNotEmpty() && !t.equals("null", true) } } }
        return s(n).split("\n\n").map { it.trim() }.filter { it.isNotEmpty() }
    }

    private fun JSONObject.titled(n: String): List<TitledText> {
        val a = optJSONArray(n) ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val t = o.s("title"); val b = o.s("body")
            if (t.isEmpty() && b.isEmpty()) null else TitledText(t, b)
        }
    }

    fun parse(json: JSONObject): NatalProse {
        val planets = mutableMapOf<String, NatalPlanetProse>()
        json.optJSONObject("planets")?.let { obj ->
            obj.keys().forEach { k ->
                val o = obj.optJSONObject(k) ?: return@forEach
                planets[k] = NatalPlanetProse(o.s("title"), o.s("essence"), o.s("inLife"), o.s("gift"), o.s("watch"), o.s("move"))
            }
        }
        return NatalProse(
            openingTitle = json.s("openingTitle"),
            opening = json.paragraphs("opening"),
            bigThree = json.s("bigThree"),
            elements = json.s("elements"),
            strengths = json.titled("strengths"),
            growth = json.titled("growth"),
            love = json.s("love"),
            work = json.s("work"),
            money = json.s("money"),
            planets = planets,
            letter = json.s("letter"),
        )
    }
}

// ─────────────────────────────────────────────────────────────────────────── document

object NatalReportBuilder {

    const val MIN_SECTIONS = 6

    fun availableData(f: NatalFacts): Set<String> = buildSet {
        add("placements")
        if (f.birthTimeKnown) add("houses")
        if (f.rising != null) add("rising")
        if (f.aspects.isNotEmpty()) add("aspects")
    }

    private val PLANET_ROLE = mapOf(
        "Sun" to "who you are at the core, and what makes you feel alive",
        "Moon" to "your feelings, your needs and how you recharge",
        "Mercury" to "how you think, learn and talk",
        "Venus" to "how you love, what you value and what you find beautiful",
        "Mars" to "your drive, your courage and how you handle conflict",
        "Jupiter" to "where you grow, get lucky and find meaning",
        "Saturn" to "where you work hardest and build what lasts",
        "Rahu" to "where life pulls you to grow, even when it feels unfamiliar",
        "Ketu" to "what already comes easily to you, and what you can let go of",
        "Uranus" to "where you break the mould",
        "Neptune" to "where you dream, imagine and sometimes blur the edges",
        "Pluto" to "where you go deep and transform",
    )

    private val ASPECT_PLAIN = mapOf(
        AspectType.CONJUNCTION to "fused: these two act as one voice",
        AspectType.SEXTILE to "friendly: an easy opening when you use it",
        AspectType.SQUARE to "friction that pushes you to act and grow",
        AspectType.TRINE to "a natural gift that flows without effort",
        AspectType.OPPOSITION to "a push-pull you learn to balance",
    )

    private val SIGN_RULER = mapOf(
        "Aries" to "Mars", "Taurus" to "Venus", "Gemini" to "Mercury", "Cancer" to "Moon",
        "Leo" to "Sun", "Virgo" to "Mercury", "Libra" to "Venus", "Scorpio" to "Mars",
        "Sagittarius" to "Jupiter", "Capricorn" to "Saturn", "Aquarius" to "Saturn", "Pisces" to "Jupiter",
    )

    private val ELEMENT_SOLO = mapOf(
        "Fire" to "You run on enthusiasm and momentum. You start fast, inspire others and feel most alive when something is moving. Rest and follow-through are where you grow.",
        "Earth" to "You run on steadiness and results. You trust what you can see and build things that last. Leaving room for play and spontaneity is where you grow.",
        "Air" to "You run on ideas and conversation. You see patterns, connect people and think things through. Staying with feelings, not only thoughts, is where you grow.",
        "Water" to "You run on feeling and intuition. You read people and rooms quickly and care deeply. Protecting your energy and naming your needs is where you grow.",
    )

    /** First impression, everyday life, one move. Plain language, one set per rising sign. */
    private val RISING = mapOf(
        "Aries" to Triple("With Aries rising you come across as direct, quick and ready to act.", "You tend to jump in first and figure it out as you go. People see you as brave, sometimes as impatient. You do your best work when there is something to start.", "Before you react this week, take one breath and ask what you actually want from the moment."),
        "Taurus" to Triple("With Taurus rising you come across as calm, grounded and easy to trust.", "You take your time, and people feel safe around you. Change can feel uncomfortable at first, but once you commit you stay. Comfort, good food and beauty matter to you.", "Pick one small change you have been putting off and make it in a slow, comfortable way."),
        "Gemini" to Triple("With Gemini rising you come across as curious, chatty and quick-witted.", "You notice everything and can talk to anyone. You keep many threads going at once and get bored by routine. People remember you as lively and clever.", "Choose one idea you keep talking about and finish the first real step of it."),
        "Cancer" to Triple("With Cancer rising you come across as warm, caring and a little protective.", "You sense how others feel before they say it, and you look after people. You open up slowly, so new people may find you reserved at first.", "Tell one person close to you what you need, instead of only asking what they need."),
        "Leo" to Triple("With Leo rising you come across as confident, warm and hard to miss.", "You light up a room without trying, and people look to you to lead. You need to feel appreciated, and you give generously when you do.", "Share something you made or did this week, without waiting to be asked."),
        "Virgo" to Triple("With Virgo rising you come across as thoughtful, capable and modest.", "You spot what needs fixing and quietly fix it. People rely on you for details. You can be hard on yourself when things are not quite right.", "Finish one task at good enough, not perfect, and notice that nothing breaks."),
        "Libra" to Triple("With Libra rising you come across as charming, fair and easy to be around.", "You keep the peace and make people feel at ease. Choosing can be hard because you see every side. Beauty and balance matter to you.", "Make one decision today without asking anyone else what they think."),
        "Scorpio" to Triple("With Scorpio rising you come across as intense, private and magnetic.", "People sense depth in you even when you say little. You trust slowly and notice what others hide. Once loyal, you are loyal for life.", "Let one trusted person see something you usually keep to yourself."),
        "Sagittarius" to Triple("With Sagittarius rising you come across as open, upbeat and adventurous.", "You say what you think and are always looking for the next horizon: a trip, a course, a big idea. Feeling boxed in drains you fast.", "Plan one small adventure for this month and put a date on it."),
        "Capricorn" to Triple("With Capricorn rising you come across as serious, capable and composed.", "People assume you have it together, and often you do. You take responsibility early and build slowly. You tend to relax and grow lighter with age.", "Schedule one hour this week with no goal at all, and keep it."),
        "Aquarius" to Triple("With Aquarius rising you come across as original, friendly and a little detached.", "You think differently and are not afraid to show it. You care about people and causes, but need space to be yourself.", "Share one unusual idea with someone who can help you act on it."),
        "Pisces" to Triple("With Pisces rising you come across as gentle, dreamy and kind.", "You soak up the mood around you and adapt easily. People open up to you. Clear boundaries help you keep your own shape.", "Notice one moment this week when you take on someone else's mood, and step back from it."),
    )

    private fun ordinal(n: Int) = when {
        n % 100 in 11..13 -> "${n}th"
        n % 10 == 1 -> "${n}st"
        n % 10 == 2 -> "${n}nd"
        n % 10 == 3 -> "${n}rd"
        else -> "${n}th"
    }

    private fun degreeLabel(d: Double?): String? = d?.let {
        val deg = it.toInt()
        val min = ((it - deg) * 60).toInt().coerceIn(0, 59)
        "$deg° ${min.toString().padStart(2, '0')}'"
    }

    private fun placementLine(p: NatalPlacementFact): String = listOfNotNull(
        p.sign,
        degreeLabel(p.degree),
        p.house?.let { "${ordinal(it)} house" },
        p.nakshatra.takeIf { it.isNotBlank() },
        if (p.retrograde) "retrograde" else null,
    ).joinToString(" · ")

    fun build(
        facts: NatalFacts,
        prose: NatalProse?,
        birthLine: String,
    ): ReportDocument {
        val first = facts.name.trim().substringBefore(' ').ifBlank { "You" }
        val sun = facts.placement("Sun")!!
        val moon = facts.placement("Moon")
        val sections = mutableListOf<ReportDocument.Section>()

        // ── 1. The whole chart at a glance ──
        val openingParas = prose?.opening?.takeIf { it.isNotEmpty() } ?: fallbackOpening(facts, first)
        sections += ReportDocument.Section(
            id = "glance",
            eyebrow = "Your chart at a glance",
            title = prose?.openingTitle?.takeIf { it.isNotBlank() } ?: "$first, this is your sky",
            blocks = buildList {
                openingParas.forEachIndexed { i, para -> add(Block.Paragraph(para, lead = i == 0)) }
                add(Block.Space(6f))
                add(
                    Block.DataTable(
                        header = "Placement" to "Where it sits",
                        rows = buildList {
                            facts.rising?.let { add("Rising sign" to it) }
                            facts.placements.forEach { add(it.body to placementLine(it)) }
                        },
                    ),
                )
            },
            importance = ReportDocument.Section.Importance.CORE,
            plate = sun.sign.lowercase(),
        )

        // ── 2. Sun, Moon and Rising ──
        sections += ReportDocument.Section(
            id = "big_three",
            eyebrow = "The three that matter most",
            title = listOfNotNull("Sun in ${sun.sign}", moon?.let { "Moon in ${it.sign}" }, facts.rising?.let { "$it rising" })
                .joinToString(" · "),
            blocks = buildList {
                val body = prose?.bigThree?.takeIf { it.isNotBlank() } ?: fallbackBigThree(facts)
                body.split("\n\n").filter { it.isNotBlank() }.forEach { add(Block.Paragraph(it)) }
                add(
                    Block.DefinitionList(
                        buildList {
                            add("Sun" to "the core of you: ${PlacementInterpretations.sun(sun.sign).essence}")
                            moon?.let { add("Moon" to "your inner world: ${PlacementInterpretations.moon(it.sign).essence}") }
                            facts.rising?.let { add("Rising" to "how people first meet you, and how you begin things, coloured by $it.") }
                        },
                    ),
                )
            },
            importance = ReportDocument.Section.Importance.CORE,
            startsOnNewPage = true,
        )

        // ── 3. Balance ──
        val dominant = facts.elements.maxByOrNull { it.value }?.key ?: "Fire"
        val total = facts.elements.values.sum().coerceAtLeast(1)
        sections += ReportDocument.Section(
            id = "balance",
            eyebrow = "Your balance",
            title = "Mostly $dominant",
            blocks = buildList {
                val body = prose?.elements?.takeIf { it.isNotBlank() }
                    ?: "${facts.elements[dominant] ?: 0} of your $total main placements are in $dominant signs. ${ELEMENT_SOLO[dominant].orEmpty()}"
                add(Block.Paragraph(body))
                add(Block.DataTable(
                    header = "Element" to "Planets and points",
                    rows = listOf("Fire", "Earth", "Air", "Water").map { el ->
                        el to "${facts.elements[el] ?: 0} of $total"
                    },
                ))
            },
            startsOnNewPage = true,
        )

        // ── 4. Strengths and growing edges ──
        val strengths = prose?.strengths?.takeIf { it.isNotEmpty() } ?: fallbackStrengths(facts)
        val growth = prose?.growth?.takeIf { it.isNotEmpty() } ?: fallbackGrowth(facts)
        sections += ReportDocument.Section(
            id = "gifts",
            eyebrow = "Gifts and growing edges",
            title = "What you bring, and where you grow",
            blocks = buildList {
                add(Block.SubHeading("Your strengths"))
                add(Block.DefinitionList(strengths.map { it.title to it.body }))
                add(Block.SubHeading("Your growing edges"))
                add(Block.DefinitionList(growth.map { it.title to it.body }))
            },
            importance = ReportDocument.Section.Importance.CORE,
            startsOnNewPage = true,
        )

        // ── 5. One chapter per planet ──
        facts.placements.forEach { p ->
            val pp = prose?.planets?.get(p.body)
            val lib = PlacementInterpretations.forPlanet(p.body, p.sign)
            val houseInsight = p.house?.let { PlanetHouseInterpretations.getInsight(p.body, it) }
            val essence = pp?.essence?.takeIf { it.isNotBlank() }
                ?: listOfNotNull(
                    "Your ${p.body} is about ${PLANET_ROLE[p.body] ?: "a part of your life"}. In ${p.sign}${p.house?.let { ", in your ${ordinal(it)} house" } ?: ""}, it works like this.",
                    lib?.essence,
                ).joinToString(" ")
            val inLife = pp?.inLife?.takeIf { it.isNotBlank() }
                ?: listOfNotNull(lib?.inDailyLife, houseInsight?.prediction).joinToString(" ").ifBlank { nodeText(p) }
            val gift = pp?.gift?.takeIf { it.isNotBlank() } ?: houseInsight?.superpower ?: lib?.need ?: ""
            val watch = pp?.watch?.takeIf { it.isNotBlank() } ?: houseInsight?.watchOut ?: ""
            val move = pp?.move?.takeIf { it.isNotBlank() } ?: lib?.whatHelps ?: houseInsight?.karmicAdvice ?: ""

            sections += ReportDocument.Section(
                id = "planet_${p.body.lowercase()}",
                eyebrow = listOfNotNull("Your ${p.body}", p.house?.let { "${ordinal(it)} house" }).joinToString(" · "),
                title = "${p.body} in ${p.sign}",
                subtitle = pp?.title?.takeIf { it.isNotBlank() },
                blocks = buildList {
                    add(Block.Paragraph(essence, lead = true))
                    add(Block.SubHeading("In your real life"))
                    add(Block.Paragraph(inLife))
                    if (gift.isNotBlank() || watch.isNotBlank()) {
                        add(Block.TwoUp(
                            leftTitle = "Your gift",
                            leftItems = listOf(gift).filter { it.isNotBlank() }.ifEmpty { listOf("A steady strength you can lean on.") },
                            rightTitle = "Watch for",
                            rightItems = listOf(watch).filter { it.isNotBlank() }.ifEmpty { listOf("Overdoing a good thing.") },
                        ))
                    }
                    if (move.isNotBlank()) add(Block.Callout(title = "Try this", body = move, eyebrow = "One move"))
                    add(Block.Paragraph(placementLine(p), italic = true, spaceAfter = false))
                },
                importance = if (p.body in listOf("Sun", "Moon", "Venus", "Mars")) {
                    ReportDocument.Section.Importance.CORE
                } else ReportDocument.Section.Importance.STANDARD,
                startsOnNewPage = true,
                requiredData = if (p.house != null) listOf("placements", "houses") else listOf("placements"),
            )
        }

        // ── 5b. The Ascendant: its own chapter, as the door the whole chart is entered by ──
        facts.rising?.let { rising ->
            val r = RISING[rising]
            val ruler = SIGN_RULER[rising]
            val rulerPlacement = ruler?.let { facts.placement(it) }
            sections += ReportDocument.Section(
                id = "ascendant",
                eyebrow = "Your Ascendant · 1st house",
                title = "$rising rising",
                blocks = buildList {
                    add(Block.Paragraph(
                        "Your rising sign is the sign that was coming up over the eastern horizon at the moment you were born. " +
                            "It sets the tone of your 1st house: your first impression, your instinctive style, and the way you begin anything new. " +
                            (r?.first ?: "It colours how people first meet you."),
                        lead = true,
                    ))
                    add(Block.SubHeading("In your real life"))
                    add(Block.Paragraph(r?.second ?: "People often read you through this sign before they know your Sun or Moon."))
                    rulerPlacement?.let { rp ->
                        add(Block.Paragraph(
                            "$rising is ruled by $ruler, so your $ruler steers the whole chart. Yours is in ${rp.sign}" +
                                (rp.house?.let { ", in your ${ordinal(it)} house" } ?: "") +
                                ", which is where your life tends to pull your attention first.",
                        ))
                    }
                    r?.third?.let { add(Block.Callout(title = "Try this", body = it, eyebrow = "One move")) }
                },
                importance = ReportDocument.Section.Importance.CORE,
                startsOnNewPage = true,
                requiredData = listOf("rising"),
            )
        }

        // ── 6. Love, work, money ──
        listOf(
            Triple("love", "Love and closeness", prose?.love?.takeIf { it.isNotBlank() } ?: fallbackArea(facts, "Venus", "Moon")),
            Triple("work", "Work and calling", prose?.work?.takeIf { it.isNotBlank() } ?: fallbackArea(facts, "Saturn", "Mars")),
            Triple("money", "Money and security", prose?.money?.takeIf { it.isNotBlank() } ?: fallbackArea(facts, "Jupiter", "Venus")),
        ).forEach { (id, title, body) ->
            sections += ReportDocument.Section(
                id = "area_$id",
                eyebrow = "Your chart and your life",
                title = title,
                blocks = body.split("\n\n").filter { it.isNotBlank() }.map { Block.Paragraph(it) },
                startsOnNewPage = true,
            )
        }

        // ── 7. How your planets talk to each other ──
        if (facts.aspects.isNotEmpty()) {
            sections += ReportDocument.Section(
                id = "aspects",
                eyebrow = "Conversations in your chart",
                title = "How your planets talk to each other",
                blocks = listOf(
                    Block.Paragraph(
                        "When two planets sit at a classic angle to each other, the parts of life they govern start " +
                            "working together. These are yours, closest first; the closer the angle, the louder the conversation.",
                    ),
                    Block.DataTable(
                        header = "Pair" to "What it feels like",
                        rows = facts.aspects.take(10).map { a ->
                            "${a.a} ${a.aspect.label.lowercase()} ${a.b}" to
                                "${ASPECT_PLAIN[a.aspect] ?: ""} (${String.format(java.util.Locale.US, "%.1f", a.orb)}° from exact)"
                        },
                    ),
                ),
                requiredData = listOf("aspects"),
                startsOnNewPage = true,
                importance = ReportDocument.Section.Importance.SUPPORTING,
            )
        }

        // ── 8. The twelve houses ──
        val risingIdx = facts.rising?.let { NatalSigns.SIGNS.indexOf(it) }?.takeIf { it >= 0 }
        if (facts.birthTimeKnown && risingIdx != null) {
            sections += ReportDocument.Section(
                id = "houses",
                eyebrow = "The rooms of your life",
                title = "Your twelve houses",
                blocks = listOf(
                    Block.Paragraph(
                        "Each house is one area of life. The sign on it sets the tone; a planet inside it puts that area in the spotlight.",
                    ),
                    Block.DataTable(
                        header = "House" to "Sign, theme and planets",
                        rows = (1..12).map { h ->
                            val signOn = NatalSigns.SIGNS[(risingIdx + h - 1) % 12]
                            val inside = facts.placements.filter { it.house == h }.joinToString(", ") { it.body }
                            val theme = PlanetHouseInterpretations.getHouseOverview(h).title
                            "${ordinal(h)} house" to listOf(signOn, theme, inside.ifBlank { "no planets" }).joinToString(" · ")
                        },
                    ),
                ),
                requiredData = listOf("houses", "rising"),
                startsOnNewPage = true,
                importance = ReportDocument.Section.Importance.SUPPORTING,
            )
        }

        // ── 9. The letter ──
        sections += ReportDocument.Section(
            id = "letter",
            eyebrow = "To keep",
            title = "A letter to you",
            blocks = buildList {
                val letter = prose?.letter?.takeIf { it.isNotBlank() } ?: fallbackLetter(facts, first)
                letter.split("\n\n").filter { it.isNotBlank() }.forEach { add(Block.Paragraph(it)) }
            },
            startsOnNewPage = true,
        )

        val stats = buildList {
            add("Sun" to sun.sign)
            moon?.let { add("Moon" to it.sign) }
            facts.rising?.let { add("Rising" to it) }
        }
        return ReportDocument(
            kind = ReportDocument.Kind.NATAL,
            fileTitle = ReportPdfRenderer.fileName(ReportDocument.Kind.NATAL, facts.name),
            cover = ReportDocument.Cover(
                title = "Your Birth Chart",
                subtitle = "Every placement in your chart, read for your real life.",
                subjectLine = facts.name.ifBlank { "Your chart" },
                dateLine = if (birthLine.isNotBlank()) "Born $birthLine" else "",
                eyebrow = "Orbitara · Birth chart",
                plates = listOf(sun.sign.lowercase()),
                stats = stats,
            ),
            sections = sections,
            frameNote = if (facts.birthTimeKnown) {
                "Every placement was calculated from your exact birth date, time and place."
            } else {
                "Calculated from your birth date and place. With no birth time, houses and rising sign are left out."
            },
            provenance = listOfNotNull(
                "Planet positions were calculated from your birth details by Orbitara's ephemeris.",
                if (facts.birthTimeKnown) "Houses are whole-sign houses counted from your rising sign."
                else "Your birth time is not recorded, so this reading uses signs only and leaves out houses and the rising sign.",
                if (prose != null) "The writing was composed for you from these placements. It never adds a placement of its own."
                else "This copy uses Orbitara's own placement library. Your personal writing appears the next time you download online.",
            ),
        )
    }

    // ── Fallback text, from the hand-written library ──

    private fun fallbackOpening(f: NatalFacts, first: String): List<String> {
        val sun = f.placement("Sun")!!
        val moon = f.placement("Moon")
        val s = PlacementInterpretations.sun(sun.sign)
        return listOfNotNull(
            "$first, this reading walks through every planet in your birth chart and what it means for your everyday life. " +
                "It starts with your Sun in ${sun.sign}: ${s.essence.replaceFirstChar { it.lowercase() }}",
            moon?.let { "Your Moon in ${it.sign} is the other half of the picture. ${PlacementInterpretations.moon(it.sign).need}" },
            "Read it in order, or jump to the planet you are curious about. Each chapter ends with one thing to try this week.",
        )
    }

    private fun fallbackBigThree(f: NatalFacts): String {
        val sun = f.placement("Sun")!!
        val moon = f.placement("Moon")
        return listOfNotNull(
            "Your Sun in ${sun.sign} is what you are becoming: ${PlacementInterpretations.sun(sun.sign).inDailyLife}",
            moon?.let { "Your Moon in ${it.sign} is what you need to feel safe: ${PlacementInterpretations.moon(it.sign).inDailyLife}" },
            f.rising?.let { "Your rising sign, $it, is the door people walk through first. It shapes first impressions and how you start new things." },
        ).joinToString("\n\n")
    }

    private fun fallbackStrengths(f: NatalFacts): List<TitledText> = f.placements
        .filter { it.body in listOf("Sun", "Jupiter", "Venus", "Moon") }
        .take(3)
        .map { p ->
            val ins = p.house?.let { PlanetHouseInterpretations.getInsight(p.body, it).superpower }
            TitledText("${p.body} in ${p.sign}", ins ?: PlacementInterpretations.forPlanet(p.body, p.sign)?.essence.orEmpty())
        }

    private fun fallbackGrowth(f: NatalFacts): List<TitledText> = f.placements
        .filter { it.body in listOf("Saturn", "Mars", "Mercury", "Rahu") }
        .take(3)
        .map { p ->
            val ins = p.house?.let { PlanetHouseInterpretations.getInsight(p.body, it).watchOut }
            TitledText("${p.body} in ${p.sign}", ins ?: PlacementInterpretations.forPlanet(p.body, p.sign)?.whatHelps ?: nodeText(p))
        }

    private fun fallbackArea(f: NatalFacts, a: String, b: String): String = listOfNotNull(
        f.placement(a)?.let { p -> PlacementInterpretations.forPlanet(a, p.sign)?.let { "Your $a in ${p.sign}: ${it.essence} ${it.inDailyLife}" } },
        f.placement(b)?.let { p -> PlacementInterpretations.forPlanet(b, p.sign)?.let { "Your $b in ${p.sign}: ${it.need} ${it.whatHelps}" } },
    ).joinToString("\n\n").ifBlank { "This area of your life is read through its planets in the chapters above." }

    private fun nodeText(p: NatalPlacementFact): String = when (p.body) {
        "Rahu" -> "Rahu in ${p.sign} points to the skills and experiences that feel new and a little uncomfortable, and that grow you the most."
        "Ketu" -> "Ketu in ${p.sign} marks what already comes naturally to you. It is a place to rest on, not a place to hide in."
        else -> "Your ${p.body} in ${p.sign} adds its own colour to ${PLANET_ROLE[p.body] ?: "your chart"}."
    }

    private fun fallbackLetter(f: NatalFacts, first: String): String {
        val sun = f.placement("Sun")!!
        return "Dear $first,\n\nYou have now read your whole chart, planet by planet. None of it is a rule. It is a description of " +
            "the way you are built: where you shine easily, where you have to work, and where you are still growing.\n\n" +
            "Come back to it on the days you forget. Your Sun in ${sun.sign} will still be there, and so will everything it knows about you."
    }
}
