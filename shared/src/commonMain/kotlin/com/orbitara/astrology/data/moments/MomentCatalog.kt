package com.orbitara.astrology.data.moments

import com.orbitara.astrology.data.moments.MomentEngine.Dimension
import com.orbitara.astrology.data.moments.MomentEngine.Note

/** Individually written short experiences, rather than multiplying template substitutions. */
object MomentCatalog {
    internal fun group(dimension: Dimension, key: String, text: String): List<Note> = text.trimIndent().lineSequence().filter { it.isNotBlank() }.map { line ->
        val fields = line.split('|').map(String::trim)
        require(fields.size in 7..8) { "Invalid moment row: ${fields.firstOrNull()}" }
        Note("moment_${dimension.name.lowercase()}_${key.lowercase().replace(' ', '_')}_${fields[0]}", dimension, key,
            fields[2], fields[3], fields[4], fields[5], fields[6], fields[1].toInt(), fields.getOrNull(7) == "adult")
    }.toList()
    val notes: List<Note> by lazy {
        (MomentDayparts.all + MomentFocus.all + MomentLife.all + MomentCalendar.all + MomentSky.all).also {
            check(it.map { note -> note.id }.distinct().size == it.size) { "Duplicate moment id" }
        }
    }
    fun get(id: String): Note? = notes.firstOrNull { it.id == id }
}
