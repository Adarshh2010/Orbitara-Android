package com.orbitara.astrology.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FreshSuggestionsTest {
    @Test
    fun recentlyShownAndAskedQuestionsGoLastSoEachVisitIsNew() {
        val topic = AskQuestionBank.Topic.WORK
        val first = FeaturedQuestions.fresh(topic, null, "English", seed = 7, count = 3)
        // The same seed would give the same three; the ones just shown must not come back.
        val next = FeaturedQuestions.fresh(topic, null, "English", seed = 7, count = 3, exclude = first)
        assertEquals(3, next.size)
        assertTrue("$first vs $next", next.none { it in first })
        // Wording differences do not make a question new.
        val asked = first.first().uppercase().replace("?", " ? ")
        assertTrue(FeaturedQuestions.fresh(topic, null, "English", 7, 3, listOf(asked)).none { it == first.first() })
        // A nearly exhausted topic still fills three, repeating only then.
        val all = FeaturedQuestions.fresh(topic, null, "English", 1)
        assertEquals(3, FeaturedQuestions.fresh(topic, null, "English", 1, 3, all.drop(1)).size)
    }
}
