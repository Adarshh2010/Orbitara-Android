package com.orbitara.astrology

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable @SerialName("Onboarding") data object Onboarding : NavKey
@Serializable @SerialName("Login") data object Login : NavKey
@Serializable @SerialName("MainApp")
data class MainApp(
    val name: String,
    val birthDay: Int,
    val birthMonth: Int,
    val birthYear: String,
    val birthTime: String,
    val birthPlace: String,
    val gender: String = "",
    val professionalStatus: String = "",
    val coreFocus: String = "",
) : NavKey

@Serializable @SerialName("Tarot") data object Tarot : NavKey
@Serializable @SerialName("Void") data object Void : NavKey
@Serializable @SerialName("NatalWheel") data object NatalWheel : NavKey

@Serializable @SerialName("TarotReading")
data class TarotReading(val spreadType: String) : NavKey
