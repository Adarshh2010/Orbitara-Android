package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import com.orbitara.astrology.data.readables.Readables
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.Mockito

class LibraryResumeTest {
    private val context = Mockito.mock(Context::class.java)
    private val values = mutableMapOf<String, Any?>()
    private val prefs = Mockito.mock(SharedPreferences::class.java) { call ->
        val key = call.arguments.firstOrNull() as? String
        when (call.method.name) {
            "getAll" -> values.toMap()
            "getString", "getStringSet" -> values[key] ?: call.arguments[1]
            "edit" -> {
                val pending = mutableMapOf<String, Any?>()
                Mockito.mock(SharedPreferences.Editor::class.java) { edit ->
                    when (edit.method.name) {
                        "putLong", "putString", "putStringSet" -> {
                            pending[edit.arguments[0] as String] = edit.arguments[1]
                            edit.mock
                        }
                        "apply" -> {
                            values.putAll(pending)
                            null
                        }
                        else -> Mockito.RETURNS_DEFAULTS.answer(edit)
                    }
                }
            }
            else -> Mockito.RETURNS_DEFAULTS.answer(call)
        }
    }

    init {
        Mockito.`when`(context.applicationContext).thenReturn(context)
        Mockito.`when`(context.getSharedPreferences(LibraryProgress.PREFS, Context.MODE_PRIVATE)).thenReturn(prefs)
    }

    @Test fun finishingTheCurrentReadRevealsThePreviousUnfinishedOneAfterReload() {
        val library = LibraryProgress(context, "reader")
        library.open("planet_venus", 20_758)
        library.open("planet_moon", 20_758)
        library.open("house_4", 20_758)
        library.toggleCompleted("house_4")
        assertEquals("planet_moon", LibraryProgress(context, "reader").snapshot().resumeId)
        library.toggleCompleted("planet_moon")
        assertEquals("planet_venus", library.snapshot().resumeId)
        assertNull(LibraryProgress(context, "other-reader").snapshot().resumeId)
    }

    @Test fun legacyHistoryFindsAnUnfinishedReadByDay() {
        val legacy = LibraryProgress.Snapshot(
            emptySet(), setOf("house_4"), mapOf("house_4" to 20_758L, "planet_moon" to 20_757L), "house_4",
        )
        assertEquals("planet_moon", legacy.resumeId)
    }

    @Test fun editingAnotherReadDoesNotDestroyProgressForAnUnpublishedArticle() {
        val existing = Readables.editorialIds().mapNotNull(Readables::get)
        val article = requireNotNull(Readables.get("planet_venus")).copy(id = "editorial_library_resume_check")
        val library = LibraryProgress(context, "reader")
        try {
            Readables.replaceEditorial(existing + article)
            library.toggleSaved(article.id)
            library.toggleCompleted(article.id)
            library.open(article.id)
            Readables.replaceEditorial(existing)
            assertEquals(emptySet<String>(), library.snapshot().saved)
            assertNull(library.snapshot().resumeId)
            library.toggleSaved("planet_moon")
            library.toggleCompleted("planet_moon")
            Readables.replaceEditorial(existing + article)
            assertEquals(setOf(article.id, "planet_moon"), library.snapshot().saved)
            assertEquals(setOf(article.id, "planet_moon"), library.snapshot().completed)
            library.toggleCompleted(article.id)
            assertEquals(article.id, library.snapshot().resumeId)
        } finally {
            Readables.replaceEditorial(existing)
        }
    }
}
