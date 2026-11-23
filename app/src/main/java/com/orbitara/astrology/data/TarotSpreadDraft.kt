package com.orbitara.astrology.data

/** A frozen three-card reading and its reveals, restored together after screen recreation. */
internal data class TarotSpreadDraft(
    val question: String,
    val cardIDs: List<String>,
    val moonSign: String?,
    val revealMask: Int = 0,
) {
    fun save(sessionKey: String): ArrayList<String> =
        arrayListOf(sessionKey, question, moonSign.orEmpty(), revealMask.toString(), *cardIDs.toTypedArray())

    companion object {
        fun restore(saved: List<String>, sessionKey: String, knownCards: Set<String>): TarotSpreadDraft? {
            if (saved.size != 7 || saved[0] != sessionKey) return null
            val ids = saved.takeLast(3)
            if (ids.toSet().size != 3 || ids.any { it !in knownCards }) return null
            val mask = saved[3].toIntOrNull()?.takeIf { it in 0..7 } ?: return null
            return TarotSpreadDraft(saved[1], ids, saved[2].ifBlank { null }, mask)
        }
    }
}
