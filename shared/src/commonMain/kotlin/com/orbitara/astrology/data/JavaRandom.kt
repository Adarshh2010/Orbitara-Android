package com.orbitara.astrology.data

/**
 * java.util.Random's generator and Collections.shuffle, exactly, for common code.
 *
 * The question lists are shuffled with `java.util.Random(seed)` so every reader sees the same
 * questions on the same day. Kotlin's own Random is a different generator, so iOS reproduces the
 * JDK's: the 48-bit linear congruential generator and its nextInt(bound), and the shuffle that
 * swaps from the end of the list down.
 */
internal class JavaRandom(seed: Long) {
    private var state = (seed xor MULTIPLIER) and MASK

    private fun next(bits: Int): Int {
        state = (state * MULTIPLIER + ADDEND) and MASK
        return (state ushr (48 - bits)).toInt()
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0)
        var r = next(31)
        val m = bound - 1
        if (bound and m == 0) {
            r = ((bound.toLong() * r.toLong()) shr 31).toInt()
        } else {
            var u = r
            while (true) {
                r = u % bound
                if (u - r + m < 0) u = next(31) else break
            }
        }
        return r
    }

    private companion object {
        const val MULTIPLIER = 0x5DEECE66DL
        const val ADDEND = 0xBL
        const val MASK = (1L shl 48) - 1
    }
}

/** This list shuffled as `shuffled(java.util.Random(seed))` shuffles it on the JVM. */
internal fun <T> List<T>.shuffledLikeJava(seed: Long): List<T> = shuffledWith(JavaRandom(seed))

/**
 * This list shuffled with [random], continuing its sequence, as `shuffled(random)` does with a
 * java.util.Random that has already been used.
 */
internal fun <T> List<T>.shuffledWith(random: JavaRandom): List<T> {
    val out = toMutableList()
    for (i in out.size downTo 2) {
        val j = random.nextInt(i)
        val tmp = out[i - 1]
        out[i - 1] = out[j]
        out[j] = tmp
    }
    return out
}
