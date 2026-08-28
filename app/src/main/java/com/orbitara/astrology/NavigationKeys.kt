package com.orbitara.astrology

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object Onboarding : NavKey
@Serializable data object Login : NavKey
@Serializable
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

@Serializable data object Tarot : NavKey
@Serializable data object Void : NavKey
@Serializable data object NatalWheel : NavKey

@Serializable
data class TarotReading(val spreadType: String) : NavKey
