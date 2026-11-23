package com.orbitara.astrology

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerialName

@Serializable @SerialName("Onboarding") data object Onboarding : NavKey, java.io.Serializable
@Serializable @SerialName("Login") data object Login : NavKey, java.io.Serializable
@Serializable @SerialName("ProfileRecovery") data object ProfileRecovery : NavKey, java.io.Serializable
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
) : NavKey, java.io.Serializable

@Serializable @SerialName("Tarot") data object Tarot : NavKey, java.io.Serializable
@Serializable @SerialName("Void") data object Void : NavKey, java.io.Serializable
@Serializable @SerialName("NatalWheel") data object NatalWheel : NavKey, java.io.Serializable

@Serializable @SerialName("TarotReading")
data class TarotReading(val spreadType: String) : NavKey, java.io.Serializable
