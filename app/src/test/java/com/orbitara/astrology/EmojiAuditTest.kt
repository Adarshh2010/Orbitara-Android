package com.orbitara.astrology

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class EmojiAuditTest {

    private val allowedSymbols = setOf(
        '♈'.code, '♉'.code, '♊'.code, '♋'.code, '♌'.code, '♍'.code, '♎'.code, '♏'.code, '♐'.code, '♑'.code, '♒'.code, '♓'.code,
        '☉'.code, '☽'.code, '☾'.code, '☿'.code, '♀'.code, '♂'.code, '♃'.code, '♄'.code, '♅'.code, '♆'.code, '♇'.code, '♁'.code, '⛢'.code, '☄'.code, '☊'.code, '☋'.code,
        '☌'.code, '⚹'.code, '☍'.code, '△'.code, '□'.code,
        '•'.code, '✧'.code, '★'.code /* Black star ★ for beta reader rating line & provenance */, 0x26B7 /* Chiron ⚷ */, 0x26B8 /* Lilith ⚸ */,
        0x1F311, 0x1F312, 0x1F313, 0x1F314, 0x1F315, 0x1F316, 0x1F317, 0x1F318, // Astronomical moon phases for widget & lunar sheet
        '↑'.code, '─'.code, '═'.code, '✕'.code
    )

    private fun isPictographicEmoji(codePoint: Int): Boolean {
        if (allowedSymbols.contains(codePoint)) return false

        // Check Unicode ranges for pictographic emojis
        // U+1F300-U+1FAFF (Misc Symbols and Pictographs, Emoticons, Transport, Supplemental, etc.)
        // U+2600-U+27BF (Misc Symbols, Dingbats, except allowed astro symbols)
        // U+FE0F (Variation Selector-16)
        if (codePoint in 0x1F300..0x1FAFF) return true
        if (codePoint in 0x2600..0x27BF && !allowedSymbols.contains(codePoint)) return true
        if (codePoint in 0x2B00..0x2BFF && !allowedSymbols.contains(codePoint)) return true
        if (codePoint == 0xFE0F) return true

        return false
    }

    @Test
    fun `audit Kotlin source files for pictographic emojis`() {
        val root = File("src/main/java")
        var scanned = 0
        val violations = mutableListOf<String>()

        root.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            scanned++
            val lines = file.readLines()
            lines.forEachIndexed { index, line ->
                var i = 0
                while (i < line.length) {
                    val cp = line.codePointAt(i)
                    if (isPictographicEmoji(cp)) {
                        violations.add("${file.name}:${index + 1} -> '${String(Character.toChars(cp))}' ($cp)")
                    }
                    i += Character.charCount(cp)
                }
            }
        }

        // Without this the whole audit passes vacuously if the working directory ever
        // changes and the walk resolves nothing — a green test that checked no files.
        assertTrue(
            "Audit resolved no Kotlin sources under ${root.absolutePath} — the scan did not run.",
            scanned > 50
        )
        assertTrue("Found ${violations.size} emoji violations:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    /**
     * res/ holds the strings the user actually reads. Scanning only .kt would miss an
     * emoji pasted into strings.xml, which is the easiest place for one to reappear.
     */
    @Test
    fun `audit res XML for pictographic emojis`() {
        val res = File("src/main/res")
        var scanned = 0
        val violations = mutableListOf<String>()

        res.walkTopDown().filter { it.isFile && it.extension == "xml" }.forEach { file ->
            scanned++
            file.readLines().forEachIndexed { index, line ->
                var i = 0
                while (i < line.length) {
                    val cp = line.codePointAt(i)
                    if (isPictographicEmoji(cp)) {
                        violations.add("${file.name}:${index + 1} -> '${String(Character.toChars(cp))}' ($cp)")
                    }
                    i += Character.charCount(cp)
                }
            }
        }

        assertTrue(
            "Audit resolved no XML under ${res.absolutePath} — the scan did not run.",
            scanned > 0
        )
        assertTrue("Found ${violations.size} emoji violations in res:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    @Test
    fun `audit backend prompt files for pictographic emojis`() {
        // vercel-backend is deprecated but still deployable, so its prompts are held to
        // the same rule — a stray emoji there would ship if anyone ever redeployed it.
        val dirs = listOf(File("../backend"), File("../vercel-backend")).filter { it.exists() }
        assertTrue("Neither backend directory resolved — the scan did not run.", dirs.isNotEmpty())

        val violations = mutableListOf<String>()

        dirs.forEach { dir ->
            dir.walkTopDown()
                .filter { it.isFile && (it.extension == "js" || it.extension == "ts") && !it.path.contains("node_modules") && !it.path.contains("/website") && !it.name.endsWith(".test.js") && !it.name.endsWith(".test.ts") }
                .forEach { file ->
                    file.readLines().forEachIndexed { index, line ->
                        var i = 0
                        while (i < line.length) {
                            val cp = line.codePointAt(i)
                            if (isPictographicEmoji(cp)) {
                                violations.add("${file.name}:${index + 1} -> '${String(Character.toChars(cp))}' ($cp)")
                            }
                            i += Character.charCount(cp)
                        }
                    }
                }
        }

        assertTrue("Found ${violations.size} emoji violations in backend:\n${violations.joinToString("\n")}", violations.isEmpty())
    }
}
