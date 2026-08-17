package com.orbitara.astrology.data

/**
 * Explicitly general, traditional content used only where a screen labels it as guidance.
 *
 * This object deliberately contains no natal placements, live planets, transits, degrees,
 * aspects, houses, scores, or time-specific forecasts. Those values must come from a real
 * calculation and must become unavailable when that calculation cannot run.
 */
object PreGeneratedContent {

    private val cosmicWhisperBySign = mapOf(
        "Aries" to "Lead with courage today, but listen once before acting.",
        "Taurus" to "Slow, steady attention can create more stability than urgency.",
        "Gemini" to "Give one clear idea your full attention before chasing the next.",
        "Cancer" to "Protect your peace while offering care without overextending.",
        "Leo" to "Let your warmth make room for someone else to shine too.",
        "Virgo" to "Choose one practical improvement and release the demand for perfection.",
        "Libra" to "A clear boundary can create more harmony than another delay.",
        "Scorpio" to "Put intensity into renewal instead of holding an old grievance.",
        "Sagittarius" to "Let curiosity expand you, then ground the insight in one action.",
        "Capricorn" to "One intentional step can strengthen the foundation you are building.",
        "Aquarius" to "Use your original perspective on one concrete problem today.",
        "Pisces" to "Give an intuitive idea a practical shape before it drifts away.",
    )

    private val vastuInsightBySign = mapOf(
        "Aries" to "South-East Focus|Keep the South-East corner clean and well lit.|Use an active work lamp or warm accent as a traditional Vastu cue for purposeful action.",
        "Taurus" to "South-West Focus|Use stable furniture and uncluttered arrangements in the South-West.|Treat this as traditional spatial guidance, not a reading of your home.",
        "Gemini" to "North-West Focus|Keep windows unblocked and paper clutter controlled in the North-West.|Open circulation can serve as a practical prompt for clearer communication.",
        "Cancer" to "North-East Focus|Keep a quiet, uncluttered corner in the North-East.|Use it as a reflective space rather than as a guaranteed remedy.",
        "Leo" to "East Focus|Let morning light reach the East side where practical.|An open morning area can support a clear start to the day.",
        "Virgo" to "North Focus|Keep work materials organised in the North area.|Use the arrangement as a cue for focus, not as a prediction of career outcomes.",
        "Libra" to "West Focus|Try balanced or symmetrical arrangements in the West.|Use beauty as a prompt for calm without treating it as a guaranteed result.",
        "Scorpio" to "South Focus|Keep the South area secure and uncluttered.|Let the space support privacy and concentration in a practical way.",
        "Sagittarius" to "North-East Focus|Keep books and study tools accessible in the North-East.|Use the area as a consistent invitation to learn and reflect.",
        "Capricorn" to "South-West Focus|Use clear lines, sturdy furniture, and order in the South-West.|Treat this as traditional guidance for structure, not a personal forecast.",
        "Aquarius" to "North-West Focus|Keep electronics and cables organised in the North-West.|A flexible layout can make experimentation easier.",
        "Pisces" to "North-East Focus|Create a quiet North-East corner with soft light and low clutter.|Use it as a practical place to pause and reset.",
    )

    private val gemstoneBySign = mapOf(
        "Aries" to "Red Jasper|Traditionally associated with grounding and steady effort.|Keep it as a symbolic reminder to pace demanding work.",
        "Taurus" to "Emerald|Traditionally associated with harmony and patient growth.|Use it as a reflective symbol, not a medical or financial remedy.",
        "Gemini" to "Citrine|Traditionally associated with clarity and creative focus.|Keep it near planning or writing as a visual intention cue.",
        "Cancer" to "Moonstone|Traditionally associated with emotional reflection and boundaries.|Use it as a symbolic reminder to rest after demanding days.",
        "Leo" to "Sunstone|Traditionally associated with confidence and generous expression.|Use it as a reminder to lead without crowding out others.",
        "Virgo" to "Amazonite|Traditionally associated with calm and clear expression.|Let it prompt perspective during detail-heavy work.",
        "Libra" to "Lapis Lazuli|Traditionally associated with truth and clear decisions.|Use it as a reminder to name your own priorities.",
        "Scorpio" to "Malachite|Traditionally associated with change and boundaries.|Treat it as a symbol for reflection, never as a health intervention.",
        "Sagittarius" to "Turquoise|Traditionally associated with learning and exploration.|Carry it as a symbolic cue to stay curious and prepared.",
        "Capricorn" to "Garnet|Traditionally associated with patient dedication.|Keep it as a reminder to sustain effort without ignoring rest.",
        "Aquarius" to "Amethyst|Traditionally associated with reflection and mental calm.|Use it as a non-medical symbol for creating quiet attention.",
        "Pisces" to "Aquamarine|Traditionally associated with calm expression and creativity.|Keep it as a symbolic prompt to give ideas a concrete form.",
    )

    fun cosmicWhisper(userProfile: UserProfile): String =
        cosmicWhisperBySign[userProfile.zodiacSign?.name]
            ?: "Protect your attention, speak clearly, and choose one grounded next step."

    fun vastuInsight(userProfile: UserProfile): String =
        vastuInsightBySign[userProfile.zodiacSign?.name]
            ?: "Center Focus|Keep the center of your home open and easy to move through.|This is general traditional guidance, not a reading of your home."

    fun gemstoneRecommendation(userProfile: UserProfile): String =
        gemstoneBySign[userProfile.zodiacSign?.name]
            ?: "Amethyst|Traditionally associated with calm and reflection.|Use it only as a symbolic reminder, not as medical advice."
}
