package com.orbitara.astrology.data

/** The versioned journal wire rules used by both native transports. No platform or user state. */
object JournalSyncPolicy {
    const val chunkCharacters = 50_000

    fun shouldPublish(migration: Boolean, revisionExists: Boolean, headExists: Boolean, headOrigin: String?): Boolean =
        !revisionExists && (!migration || !headExists || headOrigin == "legacy")

    /** Kotlin/Firestore count UTF-16 units. Never cut a supplementary character in half. */
    fun chunks(text: String): List<String> {
        val result = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(text.length, start + chunkCharacters)
            if (end < text.length && text[end - 1].isHighSurrogate() && text[end].isLowSurrogate()) end--
            result += text.substring(start, end)
            start = end
        }
        return result
    }
}
