package com.orbitara.astrology.data

import android.content.SharedPreferences
import org.junit.Assert.*
import org.junit.Test
import org.mockito.ArgumentMatchers.anyString
import org.mockito.ArgumentMatchers.nullable
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import java.util.UUID

class AskRecoveryStoreTest {
    private val preferences = mock(SharedPreferences::class.java)
    private val editor = mock(SharedPreferences.Editor::class.java)
    private val data = mutableMapOf<String, String>()
    private var commitSucceeds = true

    init {
        `when`(preferences.edit()).thenReturn(editor)
        `when`(preferences.getString(anyString(), nullable(String::class.java))).thenAnswer {
            data[it.getArgument<String>(0)]
        }
        `when`(editor.putString(anyString(), anyString())).thenAnswer {
            data[it.getArgument(0)] = it.getArgument(1)
            editor
        }
        `when`(editor.remove(anyString())).thenAnswer {
            data.remove(it.getArgument<String>(0))
            editor
        }
        `when`(editor.commit()).thenAnswer { commitSucceeds }
    }

    private val original = SavedAsk(
        owner = "reader-a", id = UUID.randomUUID().toString(), question = "How do I move forward?",
        category = "Growth", deep = true, history = listOf("What changed?" to "A prior reply."),
        context = "Original chart context", language = "Hindi",
    )

    @Test
    fun `a restarted client has the original request and only a confirmed release rotates its ID`() {
        AskRecoveryStore(preferences).begin(original)
        val restarted = AskRecoveryStore(preferences)
        val awaiting = checkNotNull(restarted.read(original.owner))
        assertEquals(original, awaiting.retry { error("A pending request must preserve its ID") })
        assertNull(restarted.read("reader-b"))
        assertThrows(IllegalStateException::class.java) {
            restarted.begin(original.copy(id = UUID.randomUUID().toString()))
        }

        assertThrows(IllegalStateException::class.java) {
            restarted.replace(awaiting, awaiting.copy(id = UUID.randomUUID().toString()))
        }
        val returned = awaiting.copy(stage = SavedAsk.Stage.RELEASED)
        restarted.replace(awaiting, returned)
        val persistedReturn = checkNotNull(AskRecoveryStore(preferences).read(original.owner))
        val nextId = UUID.randomUUID().toString()
        val retry = persistedReturn.retry { nextId }
        assertEquals(original.copy(id = nextId), retry)
        restarted.replace(persistedReturn, retry)
        assertThrows(IllegalStateException::class.java) { restarted.replace(awaiting, awaiting.completed("Old reply")) }
        assertEquals(retry, restarted.read(original.owner))
    }

    @Test
    fun `completed reply survives a restart without retaining the chart or other turns`() {
        val store = AskRecoveryStore(preferences)
        store.begin(original)
        val completed = original.completed("The completed reading")
        store.replace(original, completed)
        assertEquals(completed, AskRecoveryStore(preferences).read(original.owner))
        assertTrue(completed.context.isEmpty())
        assertTrue(completed.history.isEmpty())
        assertNull(completed.language)
        assertEquals(original.id, completed.id)
        assertFalse(data.getValue(original.owner).contains("Original chart context"))
        store.erase(original.owner)
        assertNull(AskRecoveryStore(preferences).read(original.owner))
    }

    @Test
    fun `retrying a failed storage write preserves the confirmed outcome`() {
        val store = AskRecoveryStore(preferences)
        store.begin(original)
        val complete = original.completed("Already received reply")
        commitSucceeds = false
        assertThrows(java.io.IOException::class.java) { store.replace(original, complete) }
        assertThrows(IllegalStateException::class.java) { store.retryStorage(original.owner) { false } }

        commitSucceeds = true
        assertEquals(complete, store.retryStorage(original.owner) { true })
        assertEquals(complete, AskRecoveryStore(preferences).read(original.owner))
    }

    @Test
    fun `corruption and failed commits cannot authorize a fresh charge`() {
        val store = AskRecoveryStore(preferences)
        commitSucceeds = false
        assertThrows(java.io.IOException::class.java) { store.begin(original) }
        assertThrows(IllegalStateException::class.java) { store.matches(original) }
        commitSucceeds = true
        store.remove(original.owner, null)
        assertFalse(store.matches(original))
        assertThrows(IllegalStateException::class.java) { store.begin(original) { false } }
        assertNull(store.read(original.owner))

        data[original.owner] = "{broken"
        assertThrows(IllegalArgumentException::class.java) { store.begin(original) }
        assertEquals("{broken", data[original.owner])
        store.remove(original.owner, null)
        assertNull(store.read(original.owner))
    }
}
