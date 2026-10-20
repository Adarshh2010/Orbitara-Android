package com.orbitara.astrology.data

/** One policy for tabs, scorecard selection, and the complete chapter list. */
object PalmReadingAccess {
    fun canRead(area: String, isPro: Boolean): Boolean =
        area in setOf("heart", "head") || (isPro && area in setOf("life", "mounts"))
}
