package com.orbitara.astrology.data

import android.content.Context
import android.content.SharedPreferences
import com.orbitara.astrology.data.ZodiacSign
import com.orbitara.astrology.data.getZodiacByMonth

data class PartnerProfile(
    val name: String,
    val birthDay: Int,
    val birthMonth: Int,
    val birthYear: String,
    val birthTime: String = "",
    val birthPlace: String = "",
    val zodiacSign: ZodiacSign? = null
)

object PartnerManager {
    private const val PREFS_NAME = "orbitara_partner_prefs"
    private const val KEY_NAME = "partner_name"
    private const val KEY_DAY = "partner_day"
    private const val KEY_MONTH = "partner_month"
    private const val KEY_YEAR = "partner_year"
    private const val KEY_TIME = "partner_time"
    private const val KEY_PLACE = "partner_place"

    private fun getPrefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun savePartner(context: Context, partner: PartnerProfile) {
        val zodiac = if (partner.zodiacSign != null) {
            partner.zodiacSign
        } else if (partner.birthMonth in 1..12 && partner.birthDay in 1..31) {
            getZodiacByMonth(partner.birthMonth, partner.birthDay)
        } else null

        getPrefs(context).edit().apply {
            putString(KEY_NAME, partner.name.trim())
            putInt(KEY_DAY, partner.birthDay)
            putInt(KEY_MONTH, partner.birthMonth)
            putString(KEY_YEAR, partner.birthYear.trim())
            putString(KEY_TIME, partner.birthTime.trim())
            putString(KEY_PLACE, partner.birthPlace.trim())
            apply()
        }
    }

    fun getPartner(context: Context): PartnerProfile? {
        val prefs = getPrefs(context)
        val name = prefs.getString(KEY_NAME, null)?.takeIf { it.isNotBlank() } ?: return null
        val day = prefs.getInt(KEY_DAY, 0)
        val month = prefs.getInt(KEY_MONTH, 0)
        val year = prefs.getString(KEY_YEAR, "") ?: ""
        val time = prefs.getString(KEY_TIME, "") ?: ""
        val place = prefs.getString(KEY_PLACE, "") ?: ""

        val zodiac = if (month in 1..12 && day in 1..31) {
            getZodiacByMonth(month, day)
        } else null

        return PartnerProfile(
            name = name,
            birthDay = day,
            birthMonth = month,
            birthYear = year,
            birthTime = time,
            birthPlace = place,
            zodiacSign = zodiac
        )
    }

    fun hasPartner(context: Context): Boolean {
        return getPartner(context) != null
    }

    fun clearPartner(context: Context) {
        getPrefs(context).edit().clear().apply()
    }
}
