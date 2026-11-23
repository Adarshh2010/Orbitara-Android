package com.orbitara.astrology.data.readables

/**
 * Long reads: the signs, the planets, the houses, the close angles and retrogrades, each as a
 * page with its old story, what astrology makes of it, what it looks like in a life, and a line
 * from an old book. Every page ends with three or four others to read next, so one page leads
 * into the next the way a good book does.
 *
 * Quotes are public domain (Shakespeare, the King James Bible, Tagore, Emerson, Thoreau, Keats,
 * Whitman, Gibran's The Prophet, classical sources in our own rendering) and attributed. Facts
 * about the sky are real: discovery dates, orbits, star names.
 */
data class Readable(
    val id: String,
    val kind: Kind,
    val title: String,
    /** Small caps above the title: "Fire · Cardinal · Ruled by Mars". */
    val eyebrow: String,
    val quote: Quote?,
    val sections: List<Section>,
    /** Ids of pages to read next. */
    val related: List<String>,
    /** Engraved plate key (a sign, or a constellation tied to the planet), if any. */
    val plate: String? = null,
    /** Sources support the sky facts or historical context, never personality predictions. */
    val sources: List<Source> = emptyList(),
    val reflectionPrompt: String = "",
    /** Subjects and synonyms used by library discovery; these are never chart facts. */
    val topics: Set<String> = emptySet(),
    val searchTerms: Set<String> = emptySet(),
) {
    enum class Kind(val label: String) { SIGN("The signs"), PLANET("The planets"), HOUSE("The houses"), ANGLE("Close angles"), MOTION("The sky"),
        GUIDE("Reading your chart"), PLACEMENT("Your placements"), PRACTICE("Everyday practices"), REFERENCE("The reference desk") }
    data class Quote(val text: String, val source: String)
    data class Section(val heading: String?, val body: String)
    data class Source(val title: String, val url: String, val scope: String)

    /** How a sentence names it: "Libra", "the Sun", "the 7th house", "the square", "retrogrades". */
    val shortName: String
        get() = when (kind) {
            Kind.SIGN -> title.substringBefore(',')
            Kind.HOUSE -> title.substringBefore(',').replaceFirst("The ", "the ")
            Kind.PLANET, Kind.ANGLE -> title.replaceFirst("The ", "the ")
            Kind.MOTION -> title.lowercase()
            Kind.GUIDE, Kind.PLACEMENT, Kind.PRACTICE, Kind.REFERENCE -> title
        }

    val minutes: Int
        get() = ((sections.sumOf { it.body.split(' ').size } + (quote?.text?.split(' ')?.size ?: 0)) / 200.0)
            .let { kotlin.math.ceil(it).toInt().coerceAtLeast(1) }
}

object Readables {

    private val all: Map<String, Readable> by lazy {
        (ReadableSigns.all + ReadablePlanets.all + ReadableHouses.all + ReadableAngles.all + ReadableSky.all +
            ReadablePlacements.all + ReadableFieldGuides.all + ReadablePractices.all + ReadableMoonCycle.all + ReadableReferenceDesk.all)
            .map(ReadableEdition::expand).also { pages ->
                check(pages.map { it.id }.distinct().size == pages.size) { "Duplicate library id" }
            }.associateBy { it.id }
    }

    @kotlin.concurrent.Volatile private var editorial: Map<String, Readable> = emptyMap()

    /** Replace the published snapshot, including removals. Bundled ids cannot be overridden. */
    fun replaceEditorial(pages: List<Readable>): Boolean {
        val eligible = pages.filter { it.id.startsWith("editorial_") && it.id !in all }.associateBy { it.id }
        val valid = all.keys + eligible.keys
        val next = eligible.mapValues { (_, page) -> page.copy(related = page.related.filter { it in valid && it != page.id }) }
        if (editorial == next && editorial.keys.toList() == next.keys.toList()) return false
        editorial = next
        return true
    }
    fun editorialIds(): Set<String> = editorial.keys
    fun get(id: String): Readable? = all[id] ?: editorial[id]

    fun ids(): Set<String> = all.keys + editorial.keys

    /** "sign_libra" for "Libra", whatever its case. */
    fun signId(sign: String?): String? = sign?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }?.let { "sign_$it" }?.takeIf { it in all }

    /** "planet_venus" for "Venus"; null for points without a page (nodes, the Ascendant). */
    fun planetId(planet: String?): String? = planet?.trim()?.lowercase()?.let { "planet_$it" }?.takeIf { it in all }

    fun houseId(house: Int): String? = "house_$house".takeIf { it in all }

    /** The page for a close angle by its English name: "Trine", "Square", "Conjunction"… */
    fun angleId(type: String?): String? = type?.trim()?.lowercase()?.let { "angle_$it" }?.takeIf { it in all }

    const val RETROGRADE = "motion_retrograde"
}
