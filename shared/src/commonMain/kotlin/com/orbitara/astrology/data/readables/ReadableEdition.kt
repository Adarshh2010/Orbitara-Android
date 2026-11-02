package com.orbitara.astrology.data.readables

/** Original editorial extensions. Sources are attached to facts, not to the reflective exercises. */
internal object ReadableEdition {
    data class Essay(val opening: String, val depth: String, val impact: String, val prompt: String)
    private val essays by lazy { SignReadingDepth.all }
    private val constellations = Readable.Source("International Astronomical Union", "https://iauarchive.eso.org/public/themes/constellations/", "Constellation names, charts and boundaries")
    private val history = Readable.Source("Ptolemy · Tetrabiblos", "https://penelope.uchicago.edu/Thayer/E/Roman/Texts/Ptolemy/Tetrabiblos/", "A historical source for astrological symbolism; not scientific evidence")

    fun expand(page: Readable): Readable {
        // Keep the complete original article when an extended edition has not been authored.
        // Missing editorial content must not crash a planet, house or angle reader.
        val essay = essays[page.id] ?: return PlanetHouseReadingDepth.expand(page)
        val inherited = when (page.kind) {
            Readable.Kind.SIGN -> page.sections.take(3).mapIndexed { index, section ->
                if (index == 2) "In the language of astrology, these images become a symbolic portrait. ${section.body}" else section.body
            }
            Readable.Kind.PLANET -> page.sections.take(3).mapIndexed { index, section ->
                var body = section.body
                if (page.id == "planet_sun" && index == 0) body = body.replace("Every culture that has watched the sky has worshipped the Sun.", "Many cultures have given the Sun a central place in their stories.")
                if (page.id == "planet_uranus") body = body.replace("the first planet ever discovered", "the first planet discovered with a telescope")
                if (page.id == "planet_neptune") body = body.replace("a deep blue ice giant", "an ice giant")
                if (page.id == "planet_moon") body = body.replace("always shows us the same face", "keeps nearly the same face turned towards us")
                if (index == 2) "Astrologers give the physical body a symbolic role in a chart. $body" else body
            }
            Readable.Kind.HOUSE -> page.sections.take(2).map { it.body }
            Readable.Kind.ANGLE -> emptyList()
            Readable.Kind.MOTION -> emptyList()
            else -> emptyList()
        }
        val sources = when (page.kind) {
            Readable.Kind.SIGN -> listOf(constellations, history)
            Readable.Kind.PLANET -> {
                val key = page.id.removePrefix("planet_")
                val path = when (key) { "venus" -> "venus/venus-facts"; "jupiter" -> "jupiter/jupiter-facts"; "neptune" -> "neptune/neptune-facts"; "pluto" -> "dwarf-planets/pluto/facts"; else -> "$key/facts" }
                listOf(Readable.Source("NASA Science · ${page.title}", "https://science.nasa.gov/$path/", "Physical properties, orbit and exploration"), history)
            }
            Readable.Kind.HOUSE -> listOf(history, Readable.Source("Whipple Museum · Starry Messenger", "https://www.sites.hps.cam.ac.uk/starry/", "The historical uses of astronomy and astrological charts"))
            Readable.Kind.ANGLE -> listOf(history)
            Readable.Kind.MOTION -> listOf(Readable.Source("NASA · Apparent retrograde motion", "https://starchild.gsfc.nasa.gov/docs/StarChild/questions/question46.html", "Why planets appear to reverse direction from Earth"))
            else -> page.sources
        }
        return page.copy(
            sections = listOf(
                Readable.Section(null, essay.opening),
                Readable.Section(null, inherited.joinToString("\n\n")),
                Readable.Section(null, essay.depth.trimIndent()),
                Readable.Section("What this can mean in your life", essay.impact.trimIndent()),
            ),
            sources = sources,
            reflectionPrompt = essay.prompt,
        )
    }
}
