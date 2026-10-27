package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.ArgumentMatchers.nullable
import org.mockito.Mockito.*

/** Exercise committed storage across saves/retries, rather than mirroring the upload code. */
class JournalSyncStorageTest {
    private val context = mock(Context::class.java)
    private val prefs = mock(SharedPreferences::class.java)
    private val values = mutableMapOf<String, Any>()
    private var commitSucceeds = true
    private val cache = JournalManager::class.java.getDeclaredField("cachedPrefs").apply { isAccessible = true }

    @Before fun storage() {
        cache.set(JournalManager, prefs)
        `when`(prefs.getString(anyString(), nullable(String::class.java))).thenAnswer { values[it.getArgument<String>(0)] as? String ?: it.getArgument<String?>(1) }
        `when`(prefs.getBoolean(anyString(), anyBoolean())).thenAnswer { values[it.getArgument<String>(0)] as? Boolean ?: it.getArgument<Boolean>(1) }
        `when`(prefs.getStringSet(anyString(), anySet())).thenAnswer { values[it.getArgument<String>(0)] ?: it.getArgument<Set<String>>(1) }
        `when`(prefs.edit()).thenAnswer {
            val editor = mock(SharedPreferences.Editor::class.java)
            val staged = mutableMapOf<String, Any>()
            val removed = mutableSetOf<String>()
            `when`(editor.putString(anyString(), nullable(String::class.java))).thenAnswer { inv -> staged[inv.getArgument(0)] = inv.getArgument<String>(1); editor }
            `when`(editor.putBoolean(anyString(), anyBoolean())).thenAnswer { inv -> staged[inv.getArgument(0)] = inv.getArgument<Boolean>(1); editor }
            `when`(editor.putStringSet(anyString(), anySet())).thenAnswer { inv -> staged[inv.getArgument(0)] = inv.getArgument<Set<String>>(1); editor }
            `when`(editor.remove(anyString())).thenAnswer { inv -> removed += inv.getArgument<String>(0); editor }
            `when`(editor.commit()).thenAnswer {
                if (commitSucceeds) { removed.forEach(values::remove); values.putAll(staged) }
                commitSucceeds
            }
            editor
        }
    }

    @After fun cleanup() { cache.set(JournalManager, null) }

    @Test fun savedWordsAndTheirUploadCommitTogetherAndFailedDiskWritesKeepBothUnchanged() {
        JournalManager.saveEntry(context, SavedReading.entry("one", "Question", "Original words"))
        val before = values.toMap()
        assertEquals("Original words", JournalManager.decodeEntries(JournalManager.pending(context).single().payload).single().content.substringAfterLast("\n\n"))
        commitSucceeds = false
        assertTrue(runCatching { JournalManager.saveEntry(context, SavedReading.entry("two", "Question", "Later words")) }.isFailure)
        assertEquals(before, values)
    }

    @Test fun acknowledgingAnOlderUploadDoesNotRemoveANewerEdit() {
        JournalManager.saveEntry(context, SavedReading.entry("one", "Question", "First"))
        val older = JournalManager.pending(context).single()
        JournalManager.saveEntry(context, SavedReading.entry("one", "Question", "Second"))
        JournalManager.acknowledge(context, older, older.revisionId)
        assertEquals(1, JournalManager.pending(context).size)
        assertTrue(JournalManager.pending(context).single().payload.contains("Second"))
        JournalManager.applyCloud(context, SavedReading.id("one"), "remote_old", SavedReading.entry("one", "Question", "Old cloud text"))
        assertTrue(JournalManager.getEntries(context).single().content.contains("Second"))
    }

    @Test fun migrationPreservesAllEntriesBeyondTheOldSingleDocumentLimit() {
        val entries = (1..4).map { SavedReading.entry("entry$it", "Prompt", "x".repeat(250000)) }
        entries.forEach { JournalManager.saveEntry(context, it) }
        values.remove("journal_pending_v1") // Simulate entries written by the old app.
        JournalManager.prepareMigration(context)
        val pending = JournalManager.pending(context)
        assertEquals(entries.map { it.id }.toSet(), pending.map { it.entryId }.toSet())
        assertTrue(pending.all { it.migration })
        JournalManager.prepareMigration(context)
        assertEquals(4, JournalManager.pending(context).size)
    }

    @Test fun aRemoteDeletionIsAppliedAfterAcknowledgementAndDoesNotEraseTheSavedVersion() {
        JournalManager.saveEntry(context, SavedReading.entry("one", "Question", "Words"))
        val saved = JournalManager.pending(context).single()
        JournalManager.acknowledge(context, saved, saved.revisionId)
        JournalManager.applyCloud(context, SavedReading.id("one"), "remote_delete", null)
        assertTrue(JournalManager.getEntries(context).isEmpty())
        assertTrue(saved.payload.contains("Words"))
    }

    @Test fun unicodeChunksRoundTripWithoutBrokenSurrogatesAndAccountsUseDifferentVaults() {
        val text = "a".repeat(49999) + "🌙" + "語".repeat(100000)
        val chunks = JournalPayload.chunks(text)
        assertEquals(text, chunks.joinToString(""))
        assertTrue(chunks.all { it.toByteArray(Charsets.UTF_8).size < 200000 })
        assertTrue(chunks.none { it.last().isHighSurrogate() || it.first().isLowSurrogate() })
        assertNotEquals(JournalPayload.storeName("alice"), JournalPayload.storeName("bob"))
        assertFalse(JournalPayload.storeName("alice").contains("alice"))
    }

    @Test fun migrationKeepsADevicesDeletionOverAnOldBackupButNeverReplacesAnAppHead() {
        val removedOnDevice = JournalMutation(entryId = "old", payload = "[]", deleted = true, migration = true)
        assertTrue(shouldPublishJournalMutation(removedOnDevice, seen = false, headExists = true, headOrigin = "legacy"))
        assertFalse(shouldPublishJournalMutation(removedOnDevice, seen = false, headExists = true, headOrigin = "app"))
        assertFalse(shouldPublishJournalMutation(removedOnDevice, seen = true, headExists = true, headOrigin = "legacy"))
        val oldEdit = removedOnDevice.copy(deleted = false)
        assertTrue(shouldPublishJournalMutation(oldEdit, seen = false, headExists = true, headOrigin = "legacy"))
    }
}
