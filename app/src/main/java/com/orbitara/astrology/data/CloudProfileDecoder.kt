package com.orbitara.astrology.data

import java.time.LocalDate

internal enum class ProfileRestoreResult { RESTORED, MISSING, FAILED, ACCOUNT_CHANGED }

internal object CloudProfileDecoder {
    fun profile(fields: Map<String, Any?>, fallbackName: String? = null): UserProfile? {
        val date = birthDate(fields) ?: return null
        val name = fields.text("profile_name", "name") ?: fallbackName?.trim()?.takeIf(String::isNotEmpty)
            ?: return null
        return UserProfile(
            name = name,
            birthDay = date.dayOfMonth,
            birthMonth = date.monthValue,
            birthYear = date.year.toString(),
            birthTime = fields.text("profile_birthTime", "birthTime").orEmpty(),
            birthPlace = fields.text("profile_birthPlace", "birthPlace").orEmpty(),
            zodiacSign = getZodiacByMonth(date.monthValue, date.dayOfMonth),
            gender = fields.text("profile_gender", "gender").orEmpty(),
            professionalStatus = fields.text("profile_prof_status", "professionalStatus").orEmpty(),
            coreFocus = fields.text("profile_coreFocus", "coreFocus").orEmpty(),
            lifeScore = fields["profile_lifeScore"].intValue()?.takeIf { it in 0..10 } ?: -1,
        )
    }

    fun recover(backup: Map<String, Any?>, mirror: Map<String, Any?>, displayName: String?): UserProfile? {
        val accountName = displayName?.trim()?.takeIf(String::isNotEmpty) ?: "Reader"
        return profile(backup, mirror.text("profile_name", "name") ?: accountName)
            ?: profile(mirror, backup.text("profile_name", "name") ?: accountName)
    }

    fun hasBirthDetails(fields: Map<String, Any?>): Boolean = birthKeys.any { key ->
        when (val value = fields[key]) {
            null -> false
            is String -> value.isNotBlank()
            else -> true
        }
    }

    internal fun validDate(year: Int?, month: Int?, day: Int?): LocalDate? {
        if (year == null || year !in 1..9999 || month == null || day == null) return null
        return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }

    private val dateKeys = listOf("profile_birthDate", "birthDate", "dateOfBirth")
    private val birthKeys = dateKeys + listOf(
        "profile_birthDay", "profile_birthMonth", "profile_birthYear", "profile_birthTime", "profile_birthPlace",
        "birthDay", "birthMonth", "birthYear", "birthTime", "birthPlace",
    )

    private fun birthDate(fields: Map<String, Any?>): LocalDate? {
        for (prefix in listOf("profile_", "")) {
            validDate(
                fields[prefix + "birthYear"].intValue(),
                fields[prefix + "birthMonth"].intValue(),
                fields[prefix + "birthDay"].intValue(),
            )?.let { return it }
        }
        for (key in dateKeys) {
            val parts = fields.text(key)?.split("-") ?: continue
            if (parts.size == 3 && parts[0].length == 4) {
                validDate(parts[0].toIntOrNull(), parts[1].toIntOrNull(), parts[2].toIntOrNull())?.let { return it }
            }
        }
        return null
    }

    private fun Map<String, Any?>.text(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> (this[key] as? String)?.trim()?.takeIf(String::isNotEmpty) }

    private fun Any?.intValue(): Int? = when (this) {
        is Int -> this
        is Long -> toInt().takeIf { it.toLong() == this }
        is String -> trim().toIntOrNull()
        else -> null
    }
}
