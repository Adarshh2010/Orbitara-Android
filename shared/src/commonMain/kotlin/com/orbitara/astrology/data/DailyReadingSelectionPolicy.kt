package com.orbitara.astrology.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable data class ReadingSignOption(val basis: String, val label: String, val sign: String?)
@Serializable data class DailyReadingChoice(val requested: String, val selected: String, val sign: String?, val options: List<ReadingSignOption>)

/** Android's saved Sun/Moon/Rising preference and available-sign fallback, without platform IO. */
object DailyReadingSelectionPolicy {
    fun resolve(saved: String?, legacyRising: Boolean, sun: String?, moon: String?, rising: String?): DailyReadingChoice {
        val bases = listOf("SUN" to "Sun", "MOON" to "Moon", "RISING" to "Rising")
        val requested = saved?.takeIf { value -> bases.any { it.first == value } } ?: if (legacyRising) "RISING" else "SUN"
        val signs = listOf(sun, moon, rising)
        val options = bases.mapIndexed { index, (basis, label) ->
            ReadingSignOption(basis, label, zodiacSigns.firstOrNull { it.name.equals(signs[index], ignoreCase = true) }?.name)
        }
        val selected = options.firstOrNull { it.basis == requested && it.sign != null } ?: options.first()
        return DailyReadingChoice(requested, selected.basis, selected.sign, options)
    }
    fun resolveJson(saved: String?, legacyRising: Boolean, sun: String?, moon: String?, rising: String?): String =
        Json.encodeToString(resolve(saved, legacyRising, sun, moon, rising))
}
