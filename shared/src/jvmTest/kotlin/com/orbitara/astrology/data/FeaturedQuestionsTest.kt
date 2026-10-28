package com.orbitara.astrology.data

import kotlin.test.*
import com.orbitara.astrology.reference.FeaturedQuestions as AndroidFeatured
import com.orbitara.astrology.reference.AskQuestionBank as AndroidBank

class FeaturedQuestionsTest {
    @Test fun completeOriginalEditionsHaveStableIdsAndCategories() {
        assertEquals(24, FeaturedQuestions.all.size)
        assertEquals(24, FeaturedQuestions.all.map { it.id }.toSet().size)
        for (topic in AskQuestionBank.Topic.entries) {
            val questions = FeaturedQuestions.all.filter { it.topic == topic }
            assertEquals(6, questions.size, topic.name)
            assertTrue(questions.all { q -> q.editions.size == 7 && q.editions.all { it.isNotBlank() && it.endsWith('?') } })
        }
        assertTrue(FeaturedQuestions.all.all { it.text("Unknown") == it.canonical })
    }
    @Test fun androidAndSharedQuestionsMatchInEveryLanguageAcrossTheYear() {
        for (language in FeaturedQuestions.languages) for (day in 1..366) for (topic in AskQuestionBank.Topic.entries) {
            assertEquals(AndroidFeatured.forTopic(AndroidBank.Topic.valueOf(topic.name), language, day),
                FeaturedQuestions.forTopic(topic, language, day), "$language $day $topic")
            assertEquals(6, FeaturedQuestions.forTopic(topic, language, day).distinct().size)
        }
    }
    @Test fun translatedEditionsRetainTheFourCurrentFreeRoutes() {
        assertEquals(listOf("Self", "Love", "Work", "Social"), AskQuestionBank.topics.map { it.label })
        assertEquals(listOf("Growth", "Love", "Career", "Family"), AskQuestionBank.askTabs)
        for (language in FeaturedQuestions.languages) {
            assertTrue(FeaturedQuestions.all.all { !it.topic.isPro && it.text(language).isNotBlank() })
            val discovery = FeaturedQuestions.discovery(AskQuestionBank.Topic.LOVE, null, language, 12, 8)
            // English can deduplicate to six; translated editions may add distinct library
            // choices up to the requested cap. Compare the actual Android merge in every case.
            assertTrue(discovery.size in 6..8)
            assertEquals(discovery.size, discovery.distinct().size)
            assertEquals(AndroidFeatured.discovery(AndroidBank.Topic.LOVE, null, language, 12, 8), discovery)
        }
    }
}
