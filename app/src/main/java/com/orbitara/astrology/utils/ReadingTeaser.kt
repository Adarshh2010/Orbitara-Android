package com.orbitara.astrology.utils

/**
 * How much of a reading a free user sees.
 *
 * WHAT THIS REPLACES
 *
 * The daily reading used to be cut at "the first full stop at or after character 100". That
 * rule had three problems, all of which showed up on real readings:
 *
 *  1. It was not half of anything. On a 380-character reading it revealed about a quarter; on a
 *     140-character one it revealed everything.
 *  2. `indexOf('.', 100)` returns -1 when there is no full stop after character 100, and the
 *     code then fell through to showing the *entire* reading. So the shortest-sentenced readings
 *     leaked in full, which is the opposite of what a paywall is for.
 *  3. It cut mid-thought. The free half ended in the middle of an idea rather than at a natural
 *     stopping point, which reads as broken rather than as withheld.
 *
 * The reading is now written as titled sections (what today feels like, why, what to do), so
 * the split can land on a section boundary instead of inside a sentence. The free reader gets
 * whole, complete thoughts and can see exactly how many are behind the lock.
 */
object ReadingTeaser {

    /**
     * The sections a free reader sees, and how many are withheld.
     *
     * [lockedCharacters] is what sizes the shimmer placeholder, so the reader can see the shape
     * of what they are not being shown. It is a length, never the text itself — the withheld
     * strings are deliberately not carried here, so a caller cannot accidentally compose them.
     */
    data class Split<T>(
        val visible: List<T>,
        val lockedCount: Int,
        val lockedCharacters: Int,
    )

    /**
     * Split [sections] as close to half the total length as a section boundary allows.
     *
     * Chooses the boundary whose running total is nearest to 50%, rather than the last boundary
     * under 50%. On a typical three-part reading — a long opening, a shorter reason, a short
     * action — stopping under 50% would reveal only the opening, while the nearest boundary is
     * often that same opening anyway; on a reading with a short opening the nearest boundary
     * takes in the second part too. Either way the reader gets close to half rather than
     * whatever an arbitrary character offset happened to land on.
     *
     * Always reveals at least one section: a paywall that shows nothing is not a teaser, and the
     * reader has no way to judge whether the rest is worth paying for.
     *
     * When there is only one section, everything is visible and nothing is locked. That is
     * deliberate — the alternative is locking a reader out of the entire reading, and a single
     * section means the model returned only the headline part, which is the degraded case.
     */
    fun <T> half(
        sections: List<T>,
        lengthOf: (T) -> Int,
        splitSingle: ((T) -> Pair<T, Int>)? = null,
    ): Split<T> {
        val usable = sections.filter { lengthOf(it) > 0 }
        
        if (usable.size == 1 && splitSingle != null) {
            val (visiblePart, lockedChars) = splitSingle(usable.first())
            return Split(visible = listOf(visiblePart), lockedCount = 1, lockedCharacters = lockedChars)
        }

        if (usable.size <= 1) {
            return Split(visible = usable, lockedCount = 0, lockedCharacters = 0)
        }

        val total = usable.sumOf { lengthOf(it) }
        val target = total / 2.0

        var best = 1
        var bestDistance = Double.MAX_VALUE
        var running = 0
        // Boundaries after each section except the last: cutting after the last section locks
        // nothing, which is the "everything visible" case and is handled by the size check above.
        for (index in 0 until usable.size - 1) {
            running += lengthOf(usable[index])
            val distance = kotlin.math.abs(running - target)
            if (distance < bestDistance) {
                bestDistance = distance
                best = index + 1
            }
        }

        val visible = usable.take(best)
        val locked = usable.drop(best)
        return Split(
            visible = visible,
            lockedCount = locked.size,
            lockedCharacters = locked.sumOf { lengthOf(it) },
        )
    }
}
