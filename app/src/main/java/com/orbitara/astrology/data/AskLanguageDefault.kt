package com.orbitara.astrology.data

/**
 * The Ask language a reader starts with, before they pick one in Profile (owner, Nov 2026):
 * Hinglish in India, the country's own language where one language is spoken (French in
 * France, Spanish in Spain and Latin America, German, Portuguese), the phone's language in a
 * country with several, English everywhere else. iOS: ReadingPreferences.defaultLanguage.
 */
object AskLanguageDefault {
    private val byCountry: Map<String, String> = buildMap {
        put("IN", "Hinglish")
        listOf("FR", "MC", "LU", "SN", "CI", "CM", "ML", "BF", "NE", "TG", "BJ", "GA", "CG", "CD", "MG", "HT")
            .forEach { put(it, "French") }
        listOf("ES", "MX", "AR", "CO", "CL", "PE", "VE", "EC", "GT", "CU", "BO", "DO", "HN", "PY", "SV", "NI", "CR", "PA", "UY", "PR", "GQ")
            .forEach { put(it, "Spanish") }
        listOf("DE", "AT", "LI").forEach { put(it, "German") }
        listOf("PT", "BR", "AO", "MZ", "CV", "GW", "ST", "TL").forEach { put(it, "Portuguese") }
    }
    private val byPhoneLanguage = mapOf("fr" to "French", "es" to "Spanish", "de" to "German", "pt" to "Portuguese")

    /** [country] is an ISO code ("IN", "FR"), [phoneLanguage] the phone's language ("fr"). */
    fun forRegion(country: String?, phoneLanguage: String?): String {
        val iso = country?.trim()?.uppercase().orEmpty()
        byCountry[iso]?.let { return it }
        // Belgium, Switzerland, Canada and the rest: the language the phone is set to.
        return byPhoneLanguage[phoneLanguage?.trim()?.lowercase()?.take(2)] ?: "English"
    }
}
