package com.orbitara.astrology.ui.home.today

import androidx.compose.ui.graphics.Color
import com.orbitara.astrology.data.RecommendedQuestions.InsightCategory

/**
 * The few colours Home uses besides ink and gold: earth pigments, the kind printed on paper,
 * each dusty enough to sit next to the others without shouting.
 *
 * Every colour has a day and a night value. The day value is deep enough to read as text on
 * parchment; the night value is lifted and slightly desaturated so it does not glow on black.
 * No neon, no gradients between them, no purple-to-blue "AI" ramp.
 */
object TodayPalette {
    private data class Pigment(val day: Color, val night: Color)

    private val sage = Pigment(Color(0xFF5E7A58), Color(0xFFA9C3A2))
    private val rose = Pigment(Color(0xFFA8514F), Color(0xFFE3A5A0))
    private val ochre = Pigment(Color(0xFF9C7224), Color(0xFFE0BD72))
    private val dustyBlue = Pigment(Color(0xFF4C6C92), Color(0xFFA2BAD8))
    private val teal = Pigment(Color(0xFF2F7471), Color(0xFF8CC7C2))
    private val terracotta = Pigment(Color(0xFFB0562F), Color(0xFFEBA884))
    private val lavender = Pigment(Color(0xFF6A5D98), Color(0xFFBBB0E0))
    private val wine = Pigment(Color(0xFF86334F), Color(0xFFDE95AD))

    fun category(category: InsightCategory, dark: Boolean): Color = when (category) {
        InsightCategory.SELF -> terracotta
        InsightCategory.LOVE -> rose
        InsightCategory.WORK -> ochre
        InsightCategory.MONEY -> sage
        InsightCategory.FUTURE -> dustyBlue
        InsightCategory.FAMILY -> teal
        InsightCategory.FRIENDS -> sage
        InsightCategory.MIND -> lavender
        InsightCategory.INTIMACY -> wine
    }.pick(dark)

    /** The five areas under the reading. */
    fun area(label: String, dark: Boolean): Color = when (label.lowercase()) {
        "love" -> rose
        "work" -> ochre
        "money" -> sage
        "health" -> teal
        "mind" -> lavender
        else -> ochre
    }.pick(dark)

    private fun Pigment.pick(dark: Boolean) = if (dark) night else day
}
