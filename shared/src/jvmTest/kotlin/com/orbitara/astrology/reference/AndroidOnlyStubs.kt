package com.orbitara.astrology.reference

// Stand-ins for the Android-only types the reference copies of LocalNatalChart and
// WesternChartView mention in functions the shared module leaves out (castForProfile,
// birthDateOrNull). They only need to compile; the parity tests never call them.

class UserProfile(
    val birthYear: String = "",
    val birthMonth: Int = 0,
    val birthDay: Int = 0,
    val birthTime: String = "",
    val birthPlace: String = "",
)

class GeoCoordinates(val latitude: Double, val longitude: Double, val timezoneOffset: String)

object GeoLocationProvider {
    @Suppress("UNUSED_PARAMETER")
    suspend fun getCoordinates(place: String, at: java.time.LocalDateTime? = null): GeoCoordinates? = null
}

@Suppress("UNUSED_PARAMETER")
fun parseBirthTimeTo24Hour(raw: String): String? = null
