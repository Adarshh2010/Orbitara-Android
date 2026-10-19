package com.orbitara.astrology

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The words that make the app read as generated (cosmic, celestial, universe, journey,
 * manifest, energy, sacred, aura) stay out of every string a reader can see.
 *
 * Scans string literals with a space in them (copy, not keys or ids) and the values resources.
 * Allowed: the lists that tell a model not to use these words, admin-only screens, the image
 * credits (a library is called d3-celestial), and screens no route reaches.
 */
class BannedWordsAuditTest {

    private val banned = Regex("""\b(cosmic|celestial|universe|journeys?|manifest\w*|energy|energies|energetic|sacred|auras?)\b""", RegexOption.IGNORE_CASE)

    private val allowed = setOf(
        "OrbitaraPrompt.kt", "AstrologerPersona.kt", "ClaudeApiClient.kt", // model ban lists
        "AdminPanelScreen.kt", "ImageCreditsSheet.kt",
        "CinematicLaunchScreen.kt", "CosmicInsightBanner.kt", "CompatibilityDossierBuilder.kt",
        "DailyMysteryBlessingCard.kt", "PassionScreen.kt", "PastLivesScreen.kt",
        "CelestialCoordinateLock.kt", "DimensionalAstrolabe.kt", "DailyHoroscopeRepository.kt",
    )

    @Test
    fun noReaderFacingStringUsesABannedWord() {
        val root = listOf(File("src/main"), File("app/src/main")).first { it.isDirectory }
        val hits = mutableListOf<String>()
        root.walkTopDown().filter { it.isFile }.forEach { file ->
            if (file.name in allowed) return@forEach
            when {
                file.extension == "kt" -> file.readLines().forEachIndexed { i, line ->
                    val t = line.trim()
                    if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")) return@forEachIndexed
                    Regex(""""((?:[^"\\]|\\.)*)"""").findAll(line).map { it.groupValues[1] }
                        .filter { ' ' in it && banned.containsMatchIn(it) }
                        .forEach { hits += "${file.name}:${i + 1}: $it" }
                }
                file.extension == "xml" && file.parentFile.name.startsWith("values") -> file.readLines().forEachIndexed { i, line ->
                    Regex(">([^<]*)<").find(line)?.groupValues?.get(1)?.takeIf { banned.containsMatchIn(it) }
                        ?.let { hits += "${file.name}:${i + 1}: $it" }
                }
            }
        }
        assertTrue("Banned words in reader-facing copy:\n" + hits.joinToString("\n"), hits.isEmpty())
    }
}
