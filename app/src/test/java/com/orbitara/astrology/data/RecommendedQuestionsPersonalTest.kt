package com.orbitara.astrology.data

import com.orbitara.astrology.data.RecommendedQuestions.InsightCategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendedQuestionsPersonalTest {

    @Test
    fun theReadersGoalLeadsAndAgeShapesTheQuestions() {
        val work = RecommendedQuestions.forToday(dayOfYear = 100, isPremium = false, goal = "Work, ambition & next steps", age = 30)
        assertEquals(InsightCategory.WORK, work.first().category)
        // Even days show the age question for the leading topic.
        assertTrue(work.first().question, work.first().question in RecommendedQuestions.ageQuestions(InsightCategory.WORK, 30))

        val student = RecommendedQuestions.forToday(dayOfYear = 100, isPremium = false, goal = "Work", age = 19)
        assertTrue(student.first().question, student.first().question in RecommendedQuestions.ageQuestions(InsightCategory.WORK, 19))

        val noGoal = RecommendedQuestions.forToday(dayOfYear = 100, isPremium = false)
        assertEquals(6, noGoal.size)
        assertEquals(noGoal.size, noGoal.map { it.category }.toSet().size)
        assertTrue(RecommendedQuestions.ageQuestions(InsightCategory.FAMILY, 52).any { it.contains("children") })
        assertTrue(RecommendedQuestions.ageQuestions(InsightCategory.LOVE, null).isEmpty())
    }

    @Test
    fun lifeRatingLeadsWithAQuestionForWhereTheirLifeIs() {
        val hard = RecommendedQuestions.forToday(dayOfYear = 5, isPremium = false, lifeScore = 2)
        assertTrue(hard.first().question, hard.first().question in RecommendedQuestions.lifeQuestions(2))
        assertEquals(InsightCategory.MIND, hard.first().category)
        assertEquals(1, hard.count { it.category == InsightCategory.MIND })
        val good = RecommendedQuestions.forToday(dayOfYear = 5, isPremium = false, lifeScore = 9, language = "Hinglish")
        assertTrue(good.first().question, good.first().question in RecommendedQuestions.lifeQuestions(9, hinglish = true))
        val none = RecommendedQuestions.forToday(dayOfYear = 5, isPremium = false)
        assertTrue(none.none { it.question in RecommendedQuestions.lifeQuestions(2) + RecommendedQuestions.lifeQuestions(5) + RecommendedQuestions.lifeQuestions(9) })
    }
}
