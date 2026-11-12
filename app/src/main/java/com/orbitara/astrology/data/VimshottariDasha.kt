package com.orbitara.astrology.data

import kotlinx.datetime.LocalDate

/** A noon reference chart has no usable birth Moon for the dasha timeline. */
internal fun VimshottariDasha.fromChart(chart: NatalChartData, profile: UserProfile): VimshottariDasha.Timeline? {
    if (profile.hasUnknownBirthTime()) return null
    val year = profile.birthYear.toIntOrNull() ?: return null
    val birth = runCatching { LocalDate(year, profile.birthMonth, profile.birthDay) }.getOrNull() ?: return null
    return fromChart(chart, birth)
}
