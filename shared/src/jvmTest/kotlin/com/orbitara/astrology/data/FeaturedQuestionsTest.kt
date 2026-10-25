package com.orbitara.astrology.data

import kotlin.test.*
import com.orbitara.astrology.reference.FeaturedQuestions as AndroidFeatured
import com.orbitara.astrology.reference.AskQuestionBank as AndroidBank

class FeaturedQuestionsTest {
    @Test fun completeOriginalEditionsHaveStableIdsAndCategories() {
        assertEquals(64, FeaturedQuestions.all.size)
        assertEquals(64, FeaturedQuestions.all.map { it.id }.toSet().size)
        for (topic in AskQuestionBank.Topic.entries) {
            val questions = FeaturedQuestions.all.filter { it.topic == topic }
            assertEquals(8, questions.size, topic.name)
            assertTrue(questions.all { q -> q.editions.size == 7 && q.editions.all { it.isNotBlank() && it.endsWith('?') } })
        }
        assertTrue(FeaturedQuestions.all.all { it.text("Unknown") == it.canonical })
    }
    @Test fun androidAndSharedQuestionsMatchInEveryLanguageAcrossTheYear() {
        for (language in FeaturedQuestions.languages) for (day in 1..366) for (topic in AskQuestionBank.Topic.entries) {
            assertEquals(AndroidFeatured.forTopic(AndroidBank.Topic.valueOf(topic.name), language, day),
                FeaturedQuestions.forTopic(topic, language, day), "$language $day $topic")
            assertEquals(8, FeaturedQuestions.forTopic(topic, language, day).distinct().size)
        }
    }
    @Test fun translatedEditionsRetainTheirOriginalRoutingAndProGate() {
        for (language in FeaturedQuestions.languages) {
            val intimacy = FeaturedQuestions.all.filter { it.topic == AskQuestionBank.Topic.INTIMACY }
            assertTrue(intimacy.all { it.topic.isPro && it.text(language).isNotBlank() })
            assertEquals(8, FeaturedQuestions.discovery(AskQuestionBank.Topic.LOVE, null, language, 12, 8).size)
        }
    }
}
