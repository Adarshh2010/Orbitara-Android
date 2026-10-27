package com.orbitara.astrology.data

import kotlinx.serialization.Serializable
import java.security.MessageDigest
import java.util.UUID

/** A durable operation committed with the local entry, then acknowledged by its exact id. */
@Serializable
internal data class JournalMutation(
    val revisionId: String = UUID.randomUUID().toString(),
    val entryId: String,
    val payload: String,
    val deleted: Boolean = false,
    val migration: Boolean = false,
)

/** A real device's old edits/deletions supersede legacy snapshots, but not a newer app head. */
internal fun shouldPublishJournalMutation(op: JournalMutation, seen: Boolean, headExists: Boolean, headOrigin: String?): Boolean =
    !seen && (!op.migration || !headExists || headOrigin == "legacy")

internal object JournalPayload {
    // A UTF-16 character consumes at most three UTF-8 bytes; keep well below Firestore's 1 MiB.
    const val ChunkChars = 50_000
    fun chunks(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        val result = mutableListOf<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(text.length, start + ChunkChars)
            if (end < text.length && text[end - 1].isHighSurrogate() && text[end].isLowSurrogate()) end--
            result += text.substring(start, end)
            start = end
        }
        return result
    }
    fun hash(text: String): String = MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    fun storeName(uid: String?) = if (uid == null) "journal_prefs" else "journal_account_${hash(uid)}"
}
