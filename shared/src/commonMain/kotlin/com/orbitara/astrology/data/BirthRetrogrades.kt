package com.orbitara.astrology.data

/**
 * A planet that looked as if it moved backwards on the day the reader was born. Astrologers agree
 * it turns that planet's work inward; what that is like in a life is said plainly.
 */
object BirthRetrogrades {
    fun meaning(planet: String): String? = lines[planet.trim().lowercase()]

    private val lines = mapOf(
        "mercury" to "You think things over again and again before you speak. You may reread a message five times, and your way of seeing things is often original.",
        "venus" to "Love runs deep and shows slowly. You may doubt that you are lovable, or find that romance comes in its own time and its own way.",
        "mars" to "Your anger and drive work from inside. You may hold back, then act all at once. Saying what you want early makes it easier.",
        "jupiter" to "You find your own beliefs through what you live, more than from what you were taught. Your luck often grows after you trust your own judgment.",
        "saturn" to "You are hard on yourself and feel responsible early. You can carry guilt that is not yours, and you grow steadier with every year.",
    )
}
