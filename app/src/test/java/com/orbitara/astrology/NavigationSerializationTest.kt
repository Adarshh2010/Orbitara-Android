package com.orbitara.astrology

import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class NavigationSerializationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun testOnboardingSerializerResolvable() {
        val serializer = serializer<Onboarding>()
        assertNotNull(serializer)
        val encoded = json.encodeToString(Onboarding)
        val decoded = json.decodeFromString<Onboarding>(encoded)
        assertEquals(Onboarding, decoded)
    }

    @Test
    fun testLoginSerializerResolvable() {
        val serializer = serializer<Login>()
        assertNotNull(serializer)
        val encoded = json.encodeToString(Login)
        val decoded = json.decodeFromString<Login>(encoded)
        assertEquals(Login, decoded)
    }

    @Test
    fun testMainAppSerializerResolvable() {
        val mainApp = MainApp(
            name = "Astra",
            birthDay = 15,
            birthMonth = 8,
            birthYear = "1995",
            birthTime = "14:30",
            birthPlace = "San Francisco, CA",
            gender = "Non-binary",
            professionalStatus = "Creative",
            coreFocus = "Purpose"
        )
        val serializer = serializer<MainApp>()
        assertNotNull(serializer)
        val encoded = json.encodeToString(mainApp)
        val decoded = json.decodeFromString<MainApp>(encoded)
        assertEquals(mainApp, decoded)
    }

    @Test
    fun testTarotAndVoidSerializersResolvable() {
        assertEquals(Tarot, json.decodeFromString<Tarot>(json.encodeToString(Tarot)))
        assertEquals(Void, json.decodeFromString<Void>(json.encodeToString(Void)))
        assertEquals(NatalWheel, json.decodeFromString<NatalWheel>(json.encodeToString(NatalWheel)))
    }

    @Test
    fun testTarotReadingSerializerResolvable() {
        val reading = TarotReading(spreadType = "ThreeCardSpread")
        val encoded = json.encodeToString(reading)
        val decoded = json.decodeFromString<TarotReading>(encoded)
        assertEquals(reading, decoded)
    }
}
