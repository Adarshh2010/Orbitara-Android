package com.orbitara.astrology.data

/** Only chapters the reader owns may leave the palm page through Ask or sharing. */
internal fun visiblePalmSections(result: PalmReadingResult, isPro: Boolean): List<Pair<String, String>> =
    listOf("heart" to result.heartLine, "head" to result.headLine,
        "life" to result.lifeLine, "mounts" to result.mounts)
        .filter { (area, text) -> PalmReadingAccess.canRead(area, isPro) && text.isNotBlank() }

internal fun palmFollowUpQuestion(result: PalmReadingResult, isPro: Boolean): String {
    val labels = mapOf("heart" to "Heart line", "head" to "Head line", "life" to "Life line", "mounts" to "Mounts")
    return "Here is my palm reading. " + visiblePalmSections(result, isPro)
        .joinToString(" ") { (area, text) -> "${labels.getValue(area)}: $text" } +
        " What should I take from it right now?"
}
