package com.orbitara.astrology.data

import kotlin.test.Test
import kotlin.test.assertEquals
import com.orbitara.astrology.reference.RecommendedQuestions as AndroidQuestions

/**
 * The day's questions on iOS against the Android app's own picker, for every day of the year and
 * every kind of reader: same questions, same order. Proves JavaRandom reproduces
 * java.util.Random and Collections.shuffle, including a generator shared across two shuffles.
 */
class QuestionsParityTest {

    private val genders = listOf("", "Female", "Male", "Non-binary")
    private val goals = listOf(
        "", "Love & that one person", "Money, wealth & security", "Figuring out my life path",
        "Calming my overactive mind", "Work, ambition & next steps",
    )
    private val ages = listOf(null, 19, 31, 52)

    @Test
    fun forTodayMatchesForEveryDayAndReader() {
        for (day in 1..366) {
            for (gender in genders) for (goal in goals) for (age in ages) for (premium in listOf(false, true)) {
                val shared = RecommendedQuestions.forToday(day, premium, count = 8, gender = gender, goal = goal, age = age)
                val android = AndroidQuestions.forToday(day, premium, count = 8, gender = gender, goal = goal, age = age)
                assertEquals(
                    android.map { "${it.category.name}: ${it.question}" },
                    shared.map { "${it.category.name}: ${it.question}" },
                    "day $day, $gender, $goal, $age, premium $premium",
                )
            }
        }
    }

    @Test
    fun eachTopicListMatchesForEveryDay() {
        for (day in 1..366) {
            for (gender in genders) {
                for (category in RecommendedQuestions.InsightCategory.entries) {
                    val android = AndroidQuestions.questionsForCategory(
                        AndroidQuestions.InsightCategory.valueOf(category.name), day, gender,
                    )
                    assertEquals(android, RecommendedQuestions.questionsForCategory(category, day, gender), "$category day $day $gender")
                    // The Home card's topic list seeds with dayOfYear + topicSeed * 53.
                    val seeded = day + 997 * 53
                    assertEquals(
                        AndroidQuestions.questionsForCategory(AndroidQuestions.InsightCategory.valueOf(category.name), seeded, gender),
                        RecommendedQuestions.questionsForCategory(category, seeded, gender),
                    )
                }
            }
        }
    }

    @Test
    fun javaRandomMatchesTheJdkGenerator() {
        for (seed in listOf(0L, 1L, 42L, -7L, 123_456_789_012L, Long.MAX_VALUE)) {
            val jdk = java.util.Random(seed)
            val ours = JavaRandom(seed)
            for (bound in listOf(1, 2, 3, 7, 8, 10, 31, 64, 100, 1000, Int.MAX_VALUE)) {
                repeat(50) { assertEquals(jdk.nextInt(bound), ours.nextInt(bound), "seed $seed bound $bound") }
            }
        }
    }
}
