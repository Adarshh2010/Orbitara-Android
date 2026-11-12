package com.orbitara.astrology.data

/** Written placement readings shared by both apps. Chart positions remain visible to all. */
object ChartReadingAccess {
    private val freePlanets = setOf("sun", "moon", "mercury", "venus", "ascendant")
    const val FREE_HOUSES = 4

    fun unlocked(isPro: Boolean, natalUnlocked: Boolean): Boolean = isPro || natalUnlocked

    fun planetOpen(name: String, unlocked: Boolean): Boolean =
        unlocked || name.trim().lowercase() in freePlanets

    fun houseOpen(house: Int, unlocked: Boolean): Boolean =
        unlocked || house in 1..FREE_HOUSES
}
