package android.text.format

import java.util.Locale

// Stand-in for the Android date-pattern helper the reference CosmicEventsRepository mentions in
// its display formatters. The parity tests never format dates, so the skeleton is returned as is.
object DateFormat {
    @Suppress("UNUSED_PARAMETER")
    fun getBestDateTimePattern(locale: Locale, skeleton: String): String = skeleton
}
