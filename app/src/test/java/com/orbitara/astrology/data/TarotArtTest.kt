package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TarotArtTest {
    @Test fun everyCardHasItsPainting() {
        val dir = listOf(File("src/main/assets/tarot"), File("app/src/main/assets/tarot")).first { it.isDirectory }
        FULL_TAROT_DECK.forEach { card ->
            val name = if (card.type == TarotType.MAJOR) "major_%02d".format(card.number) else "%s_%02d".format(card.suit!!.name.lowercase(), card.number)
            assertTrue(card.name, File(dir, "$name.webp").length() > 5_000)
        }
        assertEquals(78, FULL_TAROT_DECK.size)
    }
}
