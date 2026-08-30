package com.orbitara.astrology
 
import com.orbitara.astrology.data.QuickQuestionsPool
import com.orbitara.astrology.data.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickQuestionsPoolTest {

    @Test
    fun `verify each category has at least 50 questions across age brackets`() {
        for (category in QuickQuestionsPool.QuestionCategory.entries) {
            val questions = QuickQuestionsPool.getCategoryQuestions(category)
            assertTrue(
                "Category ${category.name} should have at least 50 questions, found ${questions.size}",
                questions.size >= 50
            )
        }
    }

    @Test
    fun `verify each age group has between 150 and 200 questions`() {
        val youngAdultCount = QuickQuestionsPool.youngAdultQuestions.size
        val primeAdultCount = QuickQuestionsPool.primeAdultQuestions.size
        val matureCount = QuickQuestionsPool.matureQuestions.size

        assertTrue(
            "Young adult pool should have between 150 and 200 questions, got $youngAdultCount",
            youngAdultCount in 150..200
        )
        assertTrue(
            "Prime adult pool should have between 150 and 200 questions, got $primeAdultCount",
            primeAdultCount in 150..200
        )
        assertTrue(
            "Mature adult pool should have between 150 and 200 questions, got $matureCount",
            matureCount in 150..200
        )
    }

    @Test
    fun `verify age bracket deduction based on birth year`() {
        assertEquals(
            QuickQuestionsPool.AgeBracket.YOUNG_ADULT,
            QuickQuestionsPool.getAgeBracket("2003")
        )
        assertEquals(
            QuickQuestionsPool.AgeBracket.PRIME_ADULT,
            QuickQuestionsPool.getAgeBracket("1992")
        )
        assertEquals(
            QuickQuestionsPool.AgeBracket.MATURE_ADULT,
            QuickQuestionsPool.getAgeBracket("1970")
        )
    }

    @Test
    fun `verify getShuffledQuickQuestions returns requested count and respects category`() {
        val userProfile = UserProfile(
            name = "Sarah",
            birthDay = 15,
            birthMonth = 8,
            birthYear = "1994" // Prime adult
        )

        val loveQuestions = QuickQuestionsPool.getShuffledQuickQuestions(
            userProfile = userProfile,
            count = 4,
            category = QuickQuestionsPool.QuestionCategory.LOVE
        )
        assertEquals(4, loveQuestions.size)
        assertEquals(4, loveQuestions.distinct().size)

        val careerQuestions = QuickQuestionsPool.getShuffledQuickQuestions(
            userProfile = userProfile,
            count = 4,
            category = QuickQuestionsPool.QuestionCategory.CAREER
        )
        assertEquals(4, careerQuestions.size)
        assertEquals(4, careerQuestions.distinct().size)
    }

    @Test
    fun `verify partner name personalization replaces placeholder text`() {
        val personalized = QuickQuestionsPool.getShuffledQuickQuestions(
            userProfile = null,
            count = 10,
            category = QuickQuestionsPool.QuestionCategory.PARTNER,
            partnerName = "Aarav"
        )
        assertTrue(
            "At least some partner questions should contain partner name 'Aarav'",
            personalized.any { it.contains("Aarav") }
        )
    }
}
