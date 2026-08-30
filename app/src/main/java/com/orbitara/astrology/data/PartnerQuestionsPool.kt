package com.orbitara.astrology.data

/**
 * 30 Pre-Hardcoded Viral Relationship & Soulmate Questions.
 *
 * Designed using relationship psychology, attachment styles, and astrological curiosity.
 * Injected with partner's real name dynamically and shuffled 3-4 at a time.
 */
object PartnerQuestionsPool {

    private val VIRAL_TEMPLATES = listOf(
        "Does {partner} secretly love me as much as I love them?",
        "How long will our bond really last according to our charts?",
        "Is {partner} my true karmic soulmate or a temporary lesson?",
        "What does {partner} secretly find most attractive about me?",
        "Are we destined for marriage or will family create hurdles?",
        "What is {partner} hiding or hesitating to tell me right now?",
        "Will our financial prosperity bloom after coming together?",
        "Who loves more deeply and passionately between us two?",
        "Is there any past memory or hesitation distracting {partner}?",
        "What is the cosmic key to keeping {partner} completely loyal to me?",
        "When will our next major breakthrough or commitment talk happen?",
        "Will {partner} stand firmly by me when times get tough?",
        "What is the biggest karmic mistake I should never make with {partner}?",
        "Does {partner} talk about me to their closest friends and circle?",
        "Why do we experience intense passion followed by sudden silence?",
        "Will our planetary charts protect our peace, home, and future?",
        "Is our physical and emotional chemistry aligned in destiny?",
        "Does {partner} see a permanent, lifelong future with me in 2026-2027?",
        "What unspoken fear or hesitation does {partner} carry about us?",
        "Will distance, career ambitions, or travel ever test our bond?",
        "Who will soften and apologize first when our egos clash?",
        "What does our 7th House overlay reveal about our marriage compatibility?",
        "Are we destined to build great wealth and stability together?",
        "What was {partner} really thinking the last time we looked at each other?",
        "How will our love endure difficult planetary transits like Rahu or Saturn?",
        "Does {partner} feel truly safe, understood, and at home with me?",
        "Will our families genuinely embrace and celebrate our union?",
        "What is the one thing {partner} secretly craves from me right now?",
        "Is our connection a once-in-a-lifetime bond or will it fade?",
        "What is the most auspicious planetary window for our wedding?"
    )

    fun getShuffledQuestions(partnerName: String?, count: Int = 4): List<String> {
        val target = if (!partnerName.isNullOrBlank()) partnerName.trim() else "my partner"
        return VIRAL_TEMPLATES
            .shuffled()
            .take(count)
            .map { it.replace("{partner}", target) }
    }

    val totalCount: Int get() = VIRAL_TEMPLATES.size
}
