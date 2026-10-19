package com.orbitara.astrology.data

/**
 * What a retrograde means in ordinary life, and where it lands in the reader's own chart.
 *
 * The event's own text says what the sky is doing. This adds what people actually want to know:
 * what the planet looks after, what the weeks are good for, what to hold off on, what it tends to
 * look like day to day, and which part of *their* life it passes through, counted from their
 * Rising sign (or Sun sign without a birth time) to the sign the planet is in.
 */
object RetrogradeGuide {

    data class Guide(
        val planet: String,
        val rules: String,
        val goodFor: List<String>,
        val waitOn: List<String>,
        val inLife: List<String>,
        val rhythm: String,
    )

    private val GUIDES = mapOf(
        "mercury" to Guide(
            planet = "Mercury",
            rules = "Mercury looks after messages, plans, paperwork, travel and the way you think. When it turns back, those are the things that slip, stall and come round again.",
            goodFor = listOf(
                "Editing, finishing and tidying what you've already started",
                "Getting back in touch with people from your past",
                "Re-reading contracts and backing up your phone",
                "Returning to an old idea that deserves a second look",
            ),
            waitOn = listOf(
                "Signing a big contract, if it can wait",
                "Buying a phone, a laptop or a car",
                "Launching something brand new",
                "Sending the message you might regret",
            ),
            inLife = listOf(
                "A delivery goes to the wrong address.",
                "Someone from years ago messages out of nowhere.",
                "A plan changes twice before it happens.",
            ),
            rhythm = "Three or four times a year, for about three weeks each time. The two weeks either side are its shadow: what slips in the run-up tends to come back to be fixed afterwards.",
        ),
        "venus" to Guide(
            planet = "Venus",
            rules = "Venus looks after love, beauty, pleasure and the money you spend. When it turns back, old feelings and old habits with money come up to be looked at again.",
            goodFor = listOf(
                "Being honest about what you really want in love",
                "Going through your spending and subscriptions",
                "Repairing a relationship that went quiet",
                "Rediscovering music, clothes or a hobby you once loved",
            ),
            waitOn = listOf(
                "Rushing into a new relationship",
                "A drastic change of look",
                "Expensive luxury buys",
                "Engagements and weddings, by tradition",
            ),
            inLife = listOf(
                "An ex comes back to mind, or into your messages.",
                "You question a relationship you were sure about.",
                "Something you bought suddenly feels like a mistake.",
            ),
            rhythm = "About once every eighteen months, for around six weeks. Feelings that surface now are usually old ones, asking to be settled rather than acted on.",
        ),
        "mars" to Guide(
            planet = "Mars",
            rules = "Mars looks after drive, anger, effort and how you go after what you want. When it turns back, pushing harder stops working and old frustrations flare up.",
            goodFor = listOf(
                "Reworking a plan instead of forcing it",
                "Rebuilding fitness slowly and safely",
                "Finishing projects that stalled",
                "Looking honestly at what really makes you angry",
            ),
            waitOn = listOf(
                "Fights you don't need to have",
                "Risky sport and fast driving",
                "A big push or a bold launch at work",
                "Quitting anything in a temper",
            ),
            inLife = listOf(
                "Your effort feels like it's going nowhere for a while.",
                "An old argument flares up again.",
                "Tempers run shorter, at home and on the road.",
            ),
            rhythm = "About once every two years, for around ten weeks. Progress is slower, not gone: what you rebuild now tends to hold.",
        ),
        "jupiter" to Guide(
            planet = "Jupiter",
            rules = "Jupiter looks after growth, luck, learning and belief. When it turns back, growth turns inward: less outer luck, more inner understanding.",
            goodFor = listOf(
                "Studying, reflecting and planning the next step",
                "Revisiting a goal you dropped",
                "Being generous with your time",
            ),
            waitOn = listOf(
                "Over-promising or overspending",
                "Expanding faster than you can manage",
            ),
            inLife = listOf(
                "A lucky streak pauses.",
                "You question what you believe, or who you learn from.",
            ),
            rhythm = "Every year, for about four months. A quiet season for growing roots rather than branches.",
        ),
        "saturn" to Guide(
            planet = "Saturn",
            rules = "Saturn looks after duty, time, limits and the long work of building a life. When it turns back, unfinished responsibilities come round again.",
            goodFor = listOf(
                "Finishing what you've been putting off",
                "Fixing the foundations: health, money, routine",
                "Setting a boundary you've avoided",
            ),
            waitOn = listOf(
                "Cutting corners",
                "Taking on new commitments you can't keep",
            ),
            inLife = listOf(
                "An old responsibility lands back on your desk.",
                "Delays test your patience, then teach you something.",
            ),
            rhythm = "Every year, for about four and a half months. Slow and serious, and worth the effort.",
        ),
    )

    private val SIGNS = listOf(
        "aries", "taurus", "gemini", "cancer", "leo", "virgo",
        "libra", "scorpio", "sagittarius", "capricorn", "aquarius", "pisces",
    )

    private val AREAS = listOf(
        "yourself and the way you come across",
        "money and what you own",
        "messages, siblings and short trips",
        "home and family",
        "love, fun and creativity",
        "work routines and health",
        "partners and close relationships",
        "shared money and intimacy",
        "travel, study and big ideas",
        "career and reputation",
        "friends and plans for the future",
        "rest and what you keep private",
    )

    /** The guide for a retrograde event ("Mercury retrograde"), or null for anything else. */
    fun forEvent(event: CosmicEventsRepository.CelestialEvent): Guide? {
        if (event.type != CosmicEventsRepository.EventType.RETROGRADE) return null
        return GUIDES[event.title.substringBefore(' ').lowercase()]
    }

    /** The first sign the planet goes back through, from "In Scorpio and Libra". */
    internal fun signOf(subtitle: String): String? {
        val text = subtitle.lowercase()
        return SIGNS.filter { text.contains(it) }.minByOrNull { text.indexOf(it) }
    }

    /** Whole-sign house of [sign] counted from [fromSign], 1 to 12. */
    internal fun house(sign: String, fromSign: String): Int? {
        val a = SIGNS.indexOf(sign.lowercase()).takeIf { it >= 0 } ?: return null
        val b = SIGNS.indexOf(fromSign.trim().lowercase()).takeIf { it >= 0 } ?: return null
        return ((a - b + 12) % 12) + 1
    }

    /**
     * One paragraph for this reader: where the planet goes back in their chart and what that
     * usually looks like. [rising] is preferred; without a birth time, the Sun sign stands in.
     */
    fun forYou(guide: Guide, event: CosmicEventsRepository.CelestialEvent, sun: String?, rising: String?): String? {
        val sign = signOf(event.subtitle) ?: return null
        val from = rising ?: sun ?: return null
        val n = house(sign, from) ?: return null
        val area = AREAS[n - 1]
        val signName = sign.replaceFirstChar { it.uppercase() }
        val fromName = from.trim().lowercase().replaceFirstChar { it.uppercase() }
        val who = if (rising != null) "$fromName Rising" else "$fromName Sun"
        val what = when (guide.planet) {
            "Mercury" -> "Plans, messages and paperwork around $area are the ones most likely to need a second look. Double-check them before you commit."
            "Venus" -> "Old feelings and old spending around $area come back to be looked at again. Settle them before you start something new."
            "Mars" -> "Effort around $area slows down, and pushing harder won't help. Rework the plan rather than force it."
            "Jupiter" -> "Growth around $area turns inward for a while: learn, review and plan rather than expand."
            else -> "Unfinished duties around $area come round again. Finish them properly and they stay finished."
        }
        return "As a $who, you'll feel ${guide.planet} going back through $signName in your ${ordinal(n)} house: $area. $what"
    }

    private fun ordinal(n: Int) = when (n) {
        1 -> "1st"; 2 -> "2nd"; 3 -> "3rd"; else -> "${n}th"
    }
}
