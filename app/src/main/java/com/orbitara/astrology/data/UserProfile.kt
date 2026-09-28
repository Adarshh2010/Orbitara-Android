package com.orbitara.astrology.data

import androidx.compose.runtime.Immutable

/**
 * Collapses internal whitespace runs and trims the ends of a typed display name.
 *
 * A name is typed once and then read everywhere: the Ask greeting, the Profile header, the
 * initials in the avatar, the Chart Print Studio poster. A second space between first and last
 * name — one stray thumb on a phone keyboard — therefore reached all of them, and it did more
 * than look untidy: `name.split(" ").take(2)` sees ["Adarsh", ""] for "Adarsh  upadhyay", so the
 * avatar rendered a single initial instead of two.
 *
 * It lives here, as a pure function on the data layer, rather than inside UserManager, so that
 * the rule can be tested without a Context and so display sites can apply it to a name that
 * arrived from somewhere other than local prefs — a cloud restore, for instance.
 */
fun normalizeDisplayName(raw: String): String = raw.trim().replace(Regex("\\s+"), " ")

/**
 * Up to two uppercase initials for an avatar, derived from a name that may be untidy.
 *
 * Blank parts are dropped rather than mapped to nothing, so extra spacing cannot silently cost
 * the user an initial, and the "?" fallback keeps the avatar from collapsing when no name is set.
 */
fun initialsFor(name: String): String = normalizeDisplayName(name)
    .split(" ")
    .filter { it.isNotBlank() }
    .take(2)
    .mapNotNull { it.firstOrNull()?.uppercase() }
    .joinToString("")
    .ifEmpty { "?" }

@Immutable
data class UserProfile(
    val name: String = "",
    val birthDay: Int = 0,
    val birthMonth: Int = 0,
    val birthYear: String = "",
    val birthTime: String = "",
    val birthPlace: String = "",
    val zodiacSign: ZodiacSign? = null,
    val gender: String = "",
    val professionalStatus: String = "",
    val coreFocus: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val avatarId: String = "",
    /**
     * The 0–10 answer from onboarding's self-rating step ("how is life right now"), or -1
     * when the user never gave one. -1 rather than a middle value because "did not answer"
     * and "answered 5" are different facts, and the AI features must not personalise around
     * a number the user never chose.
     */
    val lifeScore: Int = -1,
)
