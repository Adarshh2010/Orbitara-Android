package com.orbitara.astrology.data.reports

// Stand-in for the Android app's NatalSigns, which the reference copy of WesternChartView names
// in withEnglishSigns (not part of the shared module). Only needs to compile.
object NatalSigns {
    fun english(name: String): String = name
}
