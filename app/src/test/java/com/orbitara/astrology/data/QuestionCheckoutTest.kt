package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class QuestionCheckoutTest {
    @get:Rule val temp = TemporaryFolder()
    private val receipt = QuestionCheckout.Receipt("reader-a", "pack", 4, setOf("old"))

    @Test fun `pending checkout survives reopening and belongs to one account`() {
        val folder = temp.newFolder()
        QuestionCheckout(folder).begin(receipt)
        val reopened = QuestionCheckout(folder)
        assertEquals(receipt, reopened.read("reader-a"))
        assertNull(reopened.read("reader-b"))
        assertTrue(runCatching { reopened.begin(receipt.copy(productId = "another")) }.isFailure)
    }

    @Test fun `delivery requires the pack transaction and its full question count`() {
        assertFalse(receipt.delivered(14, setOf("old"), 10))
        assertFalse(receipt.delivered(13, setOf("new"), 10))
        assertTrue(receipt.delivered(14, setOf("old", "new"), 10))
    }

    @Test fun `exact confirmation settles after spending and overrides unrelated wallet changes`() {
        assertTrue(receipt.delivered(1, setOf("old", "new"), 10, confirmed = true))
        assertFalse(receipt.delivered(50, setOf("old", "new"), 10, confirmed = false))
        assertFalse(receipt.delivered(50, setOf("old"), 10, confirmed = true))
    }

    @Test fun `an earlier result cannot clear a later checkout`() {
        val storage = QuestionCheckout(temp.newFolder())
        storage.begin(receipt)
        assertTrue(storage.finish(receipt))
        val next = QuestionCheckout.Receipt("reader-a", "pack", 4, setOf("old"))
        storage.begin(next)
        assertFalse(storage.finish(receipt))
        assertEquals(next, storage.read("reader-a"))
        storage.erase("reader-a")
        assertNull(storage.read("reader-a"))
    }
}
