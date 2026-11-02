package com.orbitara.astrology.data

import com.orbitara.astrology.reference.JournalMutation
import com.orbitara.astrology.reference.JournalPayload
import com.orbitara.astrology.reference.shouldPublishJournalMutation
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class JournalSyncPolicyTest {
    @Test fun publicationMatchesCurrentAndroidIncludingLegacyDeletionAndReplay() {
        for (migration in listOf(false, true)) for (seen in listOf(false, true))
            for (exists in listOf(false, true)) for (origin in listOf(null, "legacy", "app", "unknown")) {
                val operation = JournalMutation(entryId = "fixture", payload = "[]", migration = migration)
                assertEquals(shouldPublishJournalMutation(operation, seen, exists, origin),
                    JournalSyncPolicy.shouldPublish(migration, seen, exists, origin))
            }
        assertTrue(JournalSyncPolicy.shouldPublish(true, false, true, "legacy"))
    }

    @Test fun chunksMatchActualAndroidAtUnicodeAndBatchBoundaries() {
        val cases = listOf("", "words", "a".repeat(50_000), "a".repeat(49_999) + "🌙" + "b",
            "🌙".repeat(50_001), "हिन्दी 日本語 العربية\n".repeat(8_000))
        for (text in cases) {
            val chunks = JournalSyncPolicy.chunks(text)
            assertEquals(JournalPayload.chunks(text), chunks)
            assertEquals(text, chunks.joinToString(""))
            assertTrue(chunks.all { it.length <= 50_000 && it.toByteArray(Charsets.UTF_8).size <= 150_000 })
        }
    }
}
