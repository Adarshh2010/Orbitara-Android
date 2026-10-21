package com.orbitara.astrology.data

import kotlin.math.abs
import kotlin.math.floor

/**
 * [value] with two decimals, rounding halves up, as `String.format(Locale.US, "%.2f", value)`
 * prints it on the JVM; common Kotlin has no String.format.
 */
internal fun formatTwoDecimals(value: Double): String {
    val negative = value < 0
    val hundredths = floor(abs(value) * 100.0 + 0.5).toLong()
    val whole = hundredths / 100
    val fraction = (hundredths % 100).toString().padStart(2, '0')
    return (if (negative && hundredths != 0L) "-" else "") + "$whole.$fraction"
}

/** [value] with one decimal, rounding halves up, as `String.format(Locale.US, "%.1f", value)`. */
internal fun formatOneDecimal(value: Double): String {
    val negative = value < 0
    val tenths = floor(abs(value) * 10.0 + 0.5).toLong()
    return (if (negative && tenths != 0L) "-" else "") + "${tenths / 10}.${tenths % 10}"
}
