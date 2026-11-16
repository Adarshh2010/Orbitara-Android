package com.orbitara.astrology

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Nothing in the app overshoots and comes back: no page, sheet, tab, button or number.
 *
 * A spring bounces when its damping ratio is below 1, and a curve bounces when it is one of
 * the "back", "bounce" or "elastic" family. This reads the sources and fails on either, so a
 * bounce cannot come back by way of one new animation.
 */
class NoBounceAuditTest {

    private val bouncy = listOf(
        Regex("""dampingRatio\s*=\s*0?\.\d"""),
        Regex("""Spring\.DampingRatio(Low|Medium|High)Bouncy"""),
        Regex("""\bspring(<[^>]+>)?\(\s*0?\.\d"""),
        Regex("""OvershootInterpolator|BounceInterpolator|AnticipateOvershootInterpolator"""),
        Regex("""EaseOutBack|EaseInOutBack|EaseOutBounce|EaseOutElastic|EaseInOutElastic"""),
    )

    private val main: File get() = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }

    @Test
    fun noSpringOrCurveOvershoots() {
        val hits = mutableListOf<String>()
        main.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            file.readLines().forEachIndexed { i, line ->
                val t = line.trim()
                if (t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")) return@forEachIndexed
                if (bouncy.any { it.containsMatchIn(line) }) hits += "${file.name}:${i + 1}: $t"
            }
        }
        assertTrue("Animations that overshoot:\n" + hits.joinToString("\n"), hits.isEmpty())
    }
}
