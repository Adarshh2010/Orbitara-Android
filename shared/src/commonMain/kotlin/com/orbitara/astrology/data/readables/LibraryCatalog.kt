package com.orbitara.astrology.data.readables

/** Deterministic discovery shared with native clients. No fabricated positions or date claims. */
object LibraryCatalog {
    const val EDITION = "2026.11"
    data class Path(val id: String, val title: String, val description: String, val ids: List<String>)
    data class Pick(val id: String, val reason: String)
    enum class Shelf(val label: String) { ALL("All reads"), SAVED("Saved"), UNREAD("Unread") }
    val subjects = linkedMapOf("" to "All subjects", "self" to "Self", "love" to "Connection", "work" to "Work", "money" to "Money", "mind" to "Calm", "path" to "Direction")
    val paths = listOf(
        Path("reference", "Go beyond the basics", "Dignity, reception, sect and timing, with sources you can follow.", listOf("reference_domicile", "reference_exaltation", "reference_debility", "reference_sect", "reference_reception", "reference_profections")),
        Path("real_sky", "Behind the chart symbols", "Twelve field notes about the objects and motions being measured.", listOf("reference_mercury_day", "reference_venus_phases", "reference_mars_colour", "reference_jupiter_clouds", "reference_saturn_rings", "reference_uranus_tilt", "reference_neptune_discovery", "reference_pluto_category", "reference_moon_rotation", "reference_tides", "reference_eclipse_geometry", "reference_moon_distance")),
        Path("start", "Learn your chart", "Five steps from symbols to a reading you can question.", listOf("guide_showing_work", "guide_sun_moon_rising", "guide_reading_placements", "guide_houses", "guide_aspects")),
        Path("connection", "Closer, with clearer words", "Care, requests, boundaries and repair.", listOf("guide_relationship_needs", "practice_request", "practice_listening", "practice_boundary", "practice_repair")),
        Path("direction", "A direction you can act on", "Values, decisions and a manageable first step.", listOf("practice_values", "guide_work_chart", "practice_decision", "practice_starting", "practice_weekly_review")),
        Path("moon", "A month with the Moon", "Eight phases, eight optional reflections.", listOf("sky_new_moon", "moon_waxing_crescent", "moon_first_quarter", "moon_waxing_gibbous", "sky_full_moon", "moon_waning_gibbous", "moon_last_quarter", "moon_waning_crescent")),
        Path("enough", "When you are carrying too much", "Make the work visible, ask for help and leave room to rest.", listOf("practice_workload", "practice_asking_help", "practice_commitments", "practice_rest", "practice_evening")),
        Path("resources", "What enough means to you", "Money reflection grounded in your actual circumstances.", listOf("guide_money_chart", "house_2", "practice_money", "practice_values", "practice_commitments")),
        Path("discernment", "Read without giving away your choices", "Uncertainty, compatibility and the limits of a forecast.", listOf("guide_birth_time", "guide_synastry", "guide_retrograde_without_fear", "practice_uncertainty", "guide_reading_rhythm")),
    )

    fun all(): List<Readable> = Readables.ids().mapNotNull(Readables::get)

    /** Match all query words, in any order. Includes article text, subjects and common aliases. */
    private fun searchText(page: Readable): String =
        (listOf(page.title, page.eyebrow, page.kind.label) + page.searchTerms + topics(page) + page.sections.map { it.body }).joinToString(" ").lowercase()
    private val aliases = mapOf("ascendant" to "rising", "career" to "work", "relationship" to "love", "relationships" to "love", "anxiety" to "mind", "calm" to "mind", "lunar" to "moon", "finance" to "money", "finances" to "money")

    fun topics(page: Readable): Set<String> = page.topics.ifEmpty {
        when (page.id) {
            "planet_venus", "house_7", "house_11" -> setOf("love", "self")
            "planet_mercury", "planet_mars", "house_3", "house_6", "house_10" -> setOf("work", "path")
            "house_2", "house_8" -> setOf("money", "self")
            "planet_moon", "house_4", "house_12" -> setOf("mind", "self")
            "planet_saturn", "planet_jupiter", "house_9", "sky_saturn_return", "sky_jupiter_return" -> setOf("path", "work")
            else -> setOf("self")
        }
    }

    fun browse(query: String = "", subject: String = "", kind: Readable.Kind? = null, shelf: Shelf = Shelf.ALL, saved: Set<String> = emptySet(), completed: Set<String> = emptySet()): List<Readable> {
        val words = query.lowercase().split(Regex("[^\\p{L}\\p{N}]+" )).filter(String::isNotBlank).map { aliases[it] ?: it }
        return all().filter { page ->
            (kind == null || page.kind == kind) && (subject.isBlank() || subject in topics(page)) &&
                (shelf != Shelf.SAVED || page.id in saved) && (shelf != Shelf.UNREAD || page.id !in completed) &&
                (words.isEmpty() || searchText(page).let { text -> words.all { it in text } })
        }.sortedWith(compareBy<Readable> { it.kind.ordinal }.thenBy { it.title })
    }

    /** Only caller-confirmed chart facts. Invalid input never falls through to an Aries default. */
    fun placementId(planet: String?, sign: String?): String? {
        val body = planet?.trim()?.lowercase() ?: return null
        val zodiac = sign?.trim()?.lowercase() ?: return null
        return "placement_${body}_$zodiac".takeIf { Readables.get(it)?.kind == Readable.Kind.PLACEMENT }
    }

    fun personal(placements: Map<String, String>): List<Pick> = placements.mapNotNull { (planet, sign) ->
        placementId(planet, sign)?.let { Pick(it, "From your chart · ${Readables.get(it)!!.title}") }
    }.distinctBy { it.id }

    /** Civil-day rotation stays stable across launches and advances through the entire pool. */
    fun daily(day: Long, focus: String = "", placements: Map<String, String> = emptyMap(), recent: Set<String> = emptySet(), completed: Set<String> = emptySet()): List<Pick> {
        val result = mutableListOf<Pick>()
        fun select(pool: List<Pick>, allowRecent: Boolean = false) {
            if (pool.isEmpty()) return
            val available = pool.filter { it.id !in recent && it.id !in completed && result.none { p -> p.id == it.id } }
                .ifEmpty { pool.filter { it.id !in recent && result.none { p -> p.id == it.id } } }
                .ifEmpty { if (allowRecent) pool.filter { candidate -> result.none { it.id == candidate.id } } else emptyList() }
            if (available.isNotEmpty()) result += available[floorMod(day, available.size)]
        }
        val personal = personal(placements)
        select(personal)
        val interests = subjects.keys.filter { it.isNotBlank() && it in focus.lowercase() }.toSet() +
            if ("calm" in focus.lowercase()) setOf("mind") else emptySet()
        select(all().filter { it.kind == Readable.Kind.GUIDE || it.kind == Readable.Kind.PRACTICE }
            .filter { interests.isEmpty() || topics(it).any(interests::contains) }
            .map { Pick(it.id, if (interests.isEmpty()) "A small practice or a new perspective" else "For what matters to you") })
        select(all().filter { it.kind != Readable.Kind.PLACEMENT || it.id in personal.map { p -> p.id } }
            .map { Pick(it.id, "Something to discover") })
        val general = all().filter { it.kind != Readable.Kind.PLACEMENT }.map { Pick(it.id, "Keep exploring") }
        repeat(3 - result.size) { select(general) }
        repeat(3 - result.size) { select(general, allowRecent = true) }
        return result.take(3)
    }

    /** Confirmed placements plus context-matched follow-ups, with the same reading-history rules. */
    fun contextual(context: com.orbitara.astrology.data.moments.MomentEngine.Context, placements: Map<String, String> = emptyMap(), recent: Set<String> = emptySet(), completed: Set<String> = emptySet()): List<Pick> {
        val moments = com.orbitara.astrology.data.moments.MomentEngine.choose(context)
        val chart = personal(placements).filter { it.id !in recent && it.id !in completed }
        val candidates = chart.take(1) + moments.map { Pick(it.note.related, it.why) } + daily(context.dayNumber, context.focus, placements, recent, completed)
        val fresh = candidates.filter { it.id !in recent && it.id !in completed && Readables.get(it.id) != null }.distinctBy { it.id }
        return (fresh + candidates).distinctBy { it.id }.take(3)
    }

    private fun floorMod(value: Long, size: Int): Int = ((value % size + size) % size).toInt()
}
