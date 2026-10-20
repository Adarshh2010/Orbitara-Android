package com.orbitara.astrology.data

// java.lang.Math.toRadians and toDegrees, which common Kotlin lacks. The JDK's own constants, so
// the shared engine gives the same longitudes as the Android one to the last bit on the JVM.
private const val DEGREES_TO_RADIANS = 0.017453292519943295
private const val RADIANS_TO_DEGREES = 57.29577951308232

internal fun toRadians(deg: Double): Double = deg * DEGREES_TO_RADIANS

internal fun toDegrees(rad: Double): Double = rad * RADIANS_TO_DEGREES
