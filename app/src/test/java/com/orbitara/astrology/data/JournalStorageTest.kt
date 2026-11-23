package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.*

class JournalStorageTest {
    private val context = mock(Context::class.java)
    private val prefs = mock(SharedPreferences::class.java)
    private val cache = JournalManager::class.java.getDeclaredField("cachedPrefs").apply { isAccessible = true }

    @Before fun useTestStorage() { cache.set(JournalManager, prefs) }
    @After fun resetStorage() { cache.set(JournalManager, null) }

    @Test fun damagedJournalCannotBeReplacedByANewEntry() {
        `when`(prefs.getString("journal_entries", null)).thenReturn("{damaged")
        val entry = SavedReading.entry("one", "My question", "My answer")
        assertTrue(runCatching { JournalManager.saveEntry(context, entry) }.isFailure)
        verify(prefs, never()).edit()
        verify(context, never()).deleteSharedPreferences(anyString())
    }

    @Test fun damagedJournalCannotOverwriteTheCloudCopy() {
        `when`(prefs.getString("journal_entries", null)).thenReturn("{damaged")
        assertTrue(runCatching { JournalManager.exportJson(context) }.isFailure)
    }

    @Test fun invalidRestoreDateLeavesExistingEntriesAlone() {
        val invalid = """[{"id":"one","dateIso":"not-a-date","content":"words","moodName":"CALM","astrologicalContext":""}]"""
        JournalManager.importJson(context, invalid)
        verify(prefs, never()).edit()
    }

    @Test fun failedDiskCommitDoesNotSignalASuccessfulSave() {
        val editor = mock(SharedPreferences.Editor::class.java)
        `when`(prefs.getString("journal_entries", null)).thenReturn("[]")
        `when`(prefs.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), anyString())).thenReturn(editor)
        `when`(editor.commit()).thenReturn(false)
        val before = JournalManager.revision.value
        assertTrue(runCatching { JournalManager.saveEntry(context, SavedReading.entry("one", "Question", "Answer")) }.isFailure)
        assertEquals(before, JournalManager.revision.value)
    }

    @Test fun logoutRemovesBothEncryptedAndLegacyJournalFilesWithoutOpeningThem() {
        JournalManager.clear(context)
        verify(context).deleteSharedPreferences("journal_prefs")
        verify(context).deleteSharedPreferences("journal_prefs_fallback")
        verifyNoInteractions(prefs)
        assertNull(cache.get(JournalManager))
    }

    @Test fun recoveryMergesNewLocalWordsAndPreservesLocalEdits() {
        val editor = mock(SharedPreferences.Editor::class.java)
        val local = """[{"id":"same","dateIso":"2026-10-12T10:00:00","content":"My newer edit","moodName":"CALM","astrologicalContext":""}]"""
        val remote = """[{"id":"same","dateIso":"2026-10-11T10:00:00","content":"Old text","moodName":"CALM","astrologicalContext":""},{"id":"cloud","dateIso":"2026-10-10T10:00:00","content":"Recovered words","moodName":"CALM","astrologicalContext":""}]"""
        `when`(prefs.getString("journal_entries", null)).thenReturn(local)
        `when`(prefs.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), anyString())).thenReturn(editor)
        `when`(editor.commit()).thenReturn(true)
        JournalManager.mergeRestoredJson(context, remote)
        val written = org.mockito.ArgumentCaptor.forClass(String::class.java)
        verify(editor).putString(eq("journal_entries"), written.capture())
        val entries = JournalManager.decodeEntries(written.value)
        assertEquals(listOf("same", "cloud"), entries.map { it.id })
        assertEquals("My newer edit", entries.first().content)
        assertEquals("Recovered words", entries.last().content)
    }

    @Test fun malformedCloudRecoveryThrowsBeforeWritingAnything() {
        assertTrue(runCatching { JournalManager.mergeRestoredJson(context, "{bad") }.isFailure)
        verify(prefs, never()).edit()
    }


    @Test fun aRecoveryRetryCannotResurrectALocallyDeletedEntry() {
        val editor = mock(SharedPreferences.Editor::class.java)
        val remote = """[{"id":"deleted","dateIso":"2026-10-11T10:00:00","content":"Removed words","moodName":"CALM","astrologicalContext":""}]"""
        `when`(prefs.getString("journal_entries", null)).thenReturn("[]")
        `when`(prefs.getStringSet("deleted_entry_ids", emptySet())).thenReturn(setOf("deleted"))
        `when`(prefs.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), anyString())).thenReturn(editor)
        `when`(editor.commit()).thenReturn(true)
        JournalManager.mergeRestoredJson(context, remote)
        verify(editor).putString("journal_entries", "[]")
    }

    @Test fun draftFailureDoesNotPretendTheWordsWereKept() {
        val editor = mock(SharedPreferences.Editor::class.java)
        `when`(prefs.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), anyString())).thenReturn(editor)
        `when`(editor.commit()).thenReturn(false)
        assertTrue(runCatching {
            JournalManager.saveDraft(context, JournalManager.Draft("Still writing", "CALM", "Question"))
        }.isFailure)
    }

    @Test fun editingAndNewEntryDraftsHaveSeparateStorage() {
        val editor = mock(SharedPreferences.Editor::class.java)
        `when`(prefs.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), anyString())).thenReturn(editor)
        `when`(editor.commit()).thenReturn(true)
        val draft = JournalManager.Draft("Still writing", "CALM", "Question")
        JournalManager.saveDraft(context, draft)
        JournalManager.saveDraft(context, draft, "existing")
        verify(editor).putString(eq("draft_new"), anyString())
        verify(editor).putString(eq("draft_existing"), anyString())
    }

    @Test fun failedEntrySaveKeepsItsDraftAndRevisionUnchanged() {
        val editor = mock(SharedPreferences.Editor::class.java)
        `when`(prefs.getString("journal_entries", null)).thenReturn("[]")
        `when`(prefs.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), anyString())).thenReturn(editor)
        `when`(editor.putStringSet(anyString(), anySet())).thenReturn(editor)
        `when`(editor.remove(anyString())).thenReturn(editor)
        `when`(editor.commit()).thenReturn(false)
        val before = JournalManager.revision.value
        assertTrue(runCatching {
            JournalManager.saveWrittenEntry(context, SavedReading.entry("one", "Question", "Words"), null)
        }.isFailure)
        verify(editor).remove("draft_new")
        assertEquals(before, JournalManager.revision.value)
    }

    @Test fun staleSessionsCannotReadOrWriteJournalDrafts() {
        val stale = JournalManager.session().let { it.copy(epoch = it.epoch - 1) }
        assertTrue(runCatching { JournalManager.getEntries(context, stale) }.isFailure)
        assertTrue(runCatching {
            JournalManager.saveDraft(context, JournalManager.Draft("Private", "CALM", ""), session = stale)
        }.isFailure)
        verifyNoInteractions(prefs)
    }

    @Test fun aSavedReadingCannotBeEdited() {
        val encoded = """[{"id":"ask:one","dateIso":"2026-10-12T10:00:00","content":"Saved answer","moodName":"CALM","astrologicalContext":"Question"}]"""
        val saved = JournalManager.decodeEntries(encoded).single()
        `when`(prefs.getString("journal_entries", null)).thenReturn(encoded)
        assertTrue(runCatching {
            JournalManager.saveWrittenEntry(context, saved.copy(content = "Replacement"), saved.id, saved)
        }.exceptionOrNull() is JournalManager.EntryChanged)
        verify(prefs, never()).edit()
    }

    @Test fun aStaleEditCanBeSavedAsACopyWithoutReplacingTheCurrentEntry() {
        val newer = """[{"id":"same","dateIso":"2026-10-12T10:00:00","content":"Synced edit","moodName":"CALM","astrologicalContext":""}]"""
        val original = JournalManager.decodeEntries(newer).single().copy(content = "Previous words")
        val edited = original.copy(content = "My unfinished words")
        `when`(prefs.getString("journal_entries", null)).thenReturn(newer)
        assertTrue(runCatching {
            JournalManager.saveWrittenEntry(context, edited, original.id, original)
        }.exceptionOrNull() is JournalManager.EntryChanged)
        verify(prefs, never()).edit()

        val editor = mock(SharedPreferences.Editor::class.java)
        `when`(prefs.edit()).thenReturn(editor)
        `when`(editor.putString(anyString(), anyString())).thenReturn(editor)
        `when`(editor.putStringSet(anyString(), anySet())).thenReturn(editor)
        `when`(editor.remove(anyString())).thenReturn(editor)
        `when`(editor.commit()).thenReturn(true)
        JournalManager.saveWrittenEntry(context, edited.copy(id = "copy"), original.id, original, asCopy = true)
        val written = org.mockito.ArgumentCaptor.forClass(String::class.java)
        verify(editor).putString(eq("journal_entries"), written.capture())
        val words = JournalManager.decodeEntries(written.value).associate { it.id to it.content }
        assertEquals(mapOf("same" to "Synced edit", "copy" to "My unfinished words"), words)
        verify(editor).remove("draft_same")
    }

}
