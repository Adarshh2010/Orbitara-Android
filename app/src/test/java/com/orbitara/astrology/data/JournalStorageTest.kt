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
}
