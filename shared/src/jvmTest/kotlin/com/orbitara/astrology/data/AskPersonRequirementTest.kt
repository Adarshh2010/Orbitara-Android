package com.orbitara.astrology.data

import com.orbitara.astrology.reference.AskQuestionBank as AndroidBank
import kotlin.test.Test
import kotlin.test.assertEquals

class AskPersonRequirementTest {
    @Test fun specificPersonClassificationMatchesActiveAndroidAndKeepsSoloLoveOpen() {
        val cases = mapOf(
            "When will I get married?" to false,
            "Will I find love this year?" to false,
            "What should I focus on at work?" to false,
            "Why do I repeat the same dating patterns?" to false,
            "How can I feel more confident?" to false,
            "Is my boyfriend serious?" to true,
            "How can my relationship improve?" to true,
            "Are my partner and I compatible?" to true,
            "Does my crush like me?" to true,
            "Will my ex contact me?" to true,
            "How can I understand my husband better?" to true,
            "How can I support my wife?" to true,
            "Can you read our synastry?" to true,
            "IS MY GIRLFRIEND HAPPY?" to true,
        )
        cases.forEach { (question, expected) ->
            assertEquals(expected, AskQuestionBank.isAboutSpecificPerson(question), question)
            assertEquals(AndroidBank.isAboutSpecificPerson(question), AskQuestionBank.isAboutSpecificPerson(question), question)
        }
    }
}
