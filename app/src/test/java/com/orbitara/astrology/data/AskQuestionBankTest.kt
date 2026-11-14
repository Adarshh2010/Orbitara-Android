package com.orbitara.astrology.data

import com.orbitara.astrology.data.AskQuestionBank.Topic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AskQuestionBankTest {

    @Test
    fun fourDoorsMapToTheExistingCategoryIds() {
        assertEquals(listOf(Topic.SELF, Topic.LOVE, Topic.WORK, Topic.SOCIAL), AskQuestionBank.topics)
        assertEquals(listOf("Growth", "Love", "Career", "Family"), AskQuestionBank.askTabs)
        assertEquals(listOf("Self", "Love", "Work", "Social"), AskQuestionBank.askTabs.map { AskQuestionBank.tabLabel(it) })
        assertEquals(Topic.WORK, AskQuestionBank.topicForTab("Career"))
        assertEquals(Topic.WORK, AskQuestionBank.topicForTab("Work"))
        assertEquals("Career", AskQuestionBank.tabFor("Money"))
        assertEquals("Growth", AskQuestionBank.tabFor("Health"))
        assertEquals("Family", AskQuestionBank.tabFor("Friends"))
        assertEquals("Intimacy", AskQuestionBank.tabFor("Intimacy"))
        assertEquals("Astrology", AskQuestionBank.tabLabel("Astrology"))
    }

    @Test
    fun everyDoorHoldsTwelveToTwentyShortFirstPersonQuestions() {
        // First person, said or implied ("Is it time to quit?").
        val firstPerson = Regex("\\b(I|I'm|me|my|myself)\\b|^Is it time\\b")
        AskQuestionBank.topics.forEach { topic ->
            listOf(null, "Rahul Mehta").forEach { person ->
                val qs = AskQuestionBank.questions(topic, person)
                assertTrue("${topic.name}: ${qs.size}", qs.size in 12..20)
                assertEquals(qs.size, qs.distinct().size)
                qs.forEach { q ->
                    assertTrue(q, q.split(" ").size <= 9)
                    assertTrue(q, q.endsWith("?"))
                    assertTrue(q, firstPerson.containsMatchIn(q))
                }
            }
        }
    }

    @Test
    fun loveWithoutAPersonNeverNamesOne() {
        AskQuestionBank.questions(Topic.LOVE, null).forEach { assertFalse(it, AskQuestionBank.isAboutSpecificPerson(it)) }
        assertTrue(AskQuestionBank.questions(Topic.LOVE, "Rahul Mehta").all { "Rahul" in it && "Mehta" !in it })
    }

    @Test
    fun everyFeaturedEditionIsALibraryQuestionInEveryLanguage() {
        AskQuestionBank.topics.forEach { topic ->
            val featured = FeaturedQuestions.all.filter { it.topic == topic }
            assertEquals(topic.name, 6, featured.size)
            featured.forEach { q ->
                assertTrue(q.canonical, q.canonical in AskQuestionBank.questions(topic, null))
                assertEquals(FeaturedQuestions.languages.size, q.editions.size)
                assertTrue(q.id, q.editions.all { it.isNotBlank() })
            }
        }
    }

    @Test
    fun intimacyIsItsOwnAdultOnlyTabWithShortPlainQuestions() {
        assertEquals(listOf("Growth", "Love", "Career", "Family"), AskQuestionBank.askTabsFor(adult = false))
        assertEquals("Intimacy", AskQuestionBank.askTabsFor(adult = true).last())
        assertFalse(AskQuestionBank.isAdult(17)); assertFalse(AskQuestionBank.isAdult(null)); assertTrue(AskQuestionBank.isAdult(18))
        val qs = AskQuestionBank.intimacy
        assertTrue("${qs.size}", qs.size in 20..30)
        assertEquals(qs.size, qs.distinct().size)
        val explicit = Regex("\\b(sex|sexual|orgasm|nude|naked|porn|horny|kink)\\b", RegexOption.IGNORE_CASE)
        qs.forEach { q ->
            assertTrue(q, q.split(" ").size <= 9)
            assertTrue(q, q.endsWith("?"))
            assertFalse(q, explicit.containsMatchIn(q))
            assertFalse(q, AskQuestionBank.isAboutSpecificPerson(q))
        }
    }
}
