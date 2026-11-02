package com.orbitara.astrology.data

import com.orbitara.astrology.data.moments.MomentCatalog
import com.orbitara.astrology.data.moments.MomentEngine
import com.orbitara.astrology.data.readables.LibraryCatalog
import com.orbitara.astrology.data.readables.Readables
import com.orbitara.astrology.reference.moments.MomentCatalog as AndroidCatalog
import com.orbitara.astrology.reference.moments.MomentEngine as AndroidEngine
import java.io.File
import kotlin.random.Random
import kotlin.test.*
import kotlinx.serialization.json.*

class MomentEngineTest {
    private val base = MomentEngine.Context("reader-A", 2026, 11, 1, 20758, 7, 9, age = 28, gender = "Female", work = "Working professional", focus = "Work, ambition & next steps", moonPhase = "Waning Gibbous")
    @Test fun allOneHundredSixtyEightExperiencesAreDistinctLinkedAndMirrored() {
        assertEquals(168, MomentCatalog.notes.size)
        assertEquals(168, MomentCatalog.notes.map { it.id }.toSet().size)
        assertEquals(168, MomentCatalog.notes.map { it.body + it.action + it.question }.toSet().size)
        assertEquals(AndroidCatalog.notes.map { it.toString() }, MomentCatalog.notes.map { it.toString() })
        assertEquals(setOf(1, 3, 5, 10), MomentCatalog.notes.map { it.minutes }.toSet())
        val banned = Regex("\\b(cosmic|celestial|universe|journey|energy|sacred|aura)\\b", RegexOption.IGNORE_CASE)
        MomentCatalog.notes.forEach { note ->
            assertNotNull(Readables.get(note.related), "${note.id} links to ${note.related}")
            assertTrue(note.title.isNotBlank() && note.body.isNotBlank() && note.action.isNotBlank() && note.question.endsWith('?'), note.id)
            assertFalse(banned.containsMatchIn(note.body + note.action + note.question), note.id)
        }
        assertEquals(11, MomentCatalog.notes.map { it.dimension }.toSet().size)
    }
    @Test fun ageIsExactAtBirthdaysAndLeapDaysAndNeverInferredFromAYearAlone() {
        assertEquals(17, MomentEngine.ageOn(2026, 11, 1, 2008, 11, 2))
        assertEquals(18, MomentEngine.ageOn(2026, 11, 2, 2008, 11, 2))
        assertEquals(25, MomentEngine.ageOn(2026, 2, 28, 2000, 2, 29))
        assertEquals(26, MomentEngine.ageOn(2026, 3, 1, 2000, 2, 29))
        assertNull(MomentEngine.ageOn(2026, 11, 1, 2008, 0, 0))
        assertNull(MomentEngine.ageOn(2026, 11, 1, null, 1, 1))
        assertNull(MomentEngine.ageOn(2026, 11, 1, 2027, 1, 1))
        assertNull(MomentEngine.ageOn(2026, 2, 30, 2000, 1, 1))
        assertNull(MomentEngine.ageOn(2026, 1, 1, 1900, 1, 1))
    }
    @Test fun localTimeChangesAtDefinedBoundariesAndSelectionsStaySteadyWithinAPart() {
        val expected = mapOf(4 to "NIGHT", 5 to "MORNING", 11 to "MORNING", 12 to "AFTERNOON", 16 to "AFTERNOON", 17 to "EVENING", 21 to "EVENING", 22 to "NIGHT")
        expected.forEach { (hour, part) -> assertEquals(part, base.copy(hour = hour).part.name) }
        val morning = MomentEngine.choose(base)
        assertEquals(morning, MomentEngine.choose(base.copy(hour = 11)))
        assertNotEquals(base.slot, base.copy(hour = 18).slot)
        assertNotEquals(morning.map { it.note.id }, MomentEngine.choose(base.copy(hour = 18)).map { it.note.id })
        assertNotEquals(base.slot, base.copy(month = 12, dayNumber = 20788).slot)
        assertTrue(MomentEngine.choose(base.copy(hour = 24)).isEmpty())
        assertTrue(MomentEngine.choose(base.copy(month = 2, day = 30)).isEmpty())
    }
    @Test fun demographicAndSkyClaimsOnlyAppearWhenTheirInputsActuallyMatch() {
        val teen = base.copy(age = 17, gender = "Male", work = "Self-employed")
        MomentCatalog.notes.filter { it.dimension == MomentEngine.Dimension.GENDER || it.dimension == MomentEngine.Dimension.WORK && it.key != "student" }.forEach { assertFalse(MomentEngine.eligible(it, teen), it.id) }
        val unknown = base.copy(age = null, gender = "Prefer not to say", work = "", moonPhase = null, retrogrades = emptySet(), contacts = emptyList())
        val targeted = setOf(MomentEngine.Dimension.AGE, MomentEngine.Dimension.GENDER, MomentEngine.Dimension.WORK, MomentEngine.Dimension.MOON, MomentEngine.Dimension.RETROGRADE, MomentEngine.Dimension.CONTACT)
        MomentCatalog.notes.filter { it.dimension in targeted }.forEach { assertFalse(MomentEngine.eligible(it, unknown), it.id) }
        assertEquals("seeking", base.copy(work = "Unemployed").workKey)
        assertEquals("independent", base.copy(work = "Self-employed").workKey)
        assertEquals("", base.copy(gender = "Other").genderKey)
        val contact = MomentCatalog.notes.first { it.dimension == MomentEngine.Dimension.CONTACT && it.key == "Saturn" }
        assertTrue(MomentEngine.eligible(contact, base.copy(contacts = listOf(MomentEngine.Contact("Saturn", "Sun", "square")))))
        assertFalse(MomentEngine.eligible(contact, base.copy(contacts = listOf(MomentEngine.Contact("Saturn", "Dragon", "square")))))
        assertFalse(MomentEngine.eligible(contact, base.copy(contacts = listOf(MomentEngine.Contact("Saturn", "Sun", "destined")))))
        val female = MomentCatalog.notes.first { it.dimension == MomentEngine.Dimension.GENDER && it.key == "woman" }
        assertTrue(MomentEngine.eligible(female, base))
        assertFalse(MomentEngine.eligible(female, base.copy(gender = "Male")))
    }
    @Test fun durationAndContextGatesHoldAcrossTwoThousandReaderMoments() {
        val random = Random(48)
        val seenDimensions = mutableSetOf<MomentEngine.Dimension>()
        repeat(2000) { index ->
            val context = base.copy(identity = "reader-$index", dayNumber = 20000L + index, month = index % 12 + 1, weekday = index % 7 + 1,
                hour = random.nextInt(24), age = listOf(null, 13, 17, 18, 24, 25, 39, 40, 59, 60, 110).random(random),
                gender = listOf("Male", "Female", "Non-binary", "").random(random),
                work = listOf("Student", "Employed", "Self-employed", "Looking for work", "Retired", "").random(random),
                focus = listOf("love", "work", "money", "mind", "path", "").random(random), birthday = index % 17 == 0,
                moonPhase = listOf(null, "New Moon", "Full Moon", "Waxing Crescent", "First Quarter", "Waxing Gibbous", "Waning Gibbous", "Last Quarter", "Waning Crescent").random(random),
                retrogrades = if (index % 3 == 0) setOf("Mercury") else emptySet(),
                contacts = if (index % 5 == 0) listOf(MomentEngine.Contact("Saturn", "Sun", "square")) else emptyList(), minutes = listOf(1, 5, 10).random(random))
            val picks = MomentEngine.choose(context)
            assertEquals(3, picks.size, "$index")
            assertEquals(3, picks.map { it.note.id }.toSet().size)
            picks.forEach { pick ->
                assertTrue(MomentEngine.eligible(pick.note, context), "${pick.note.id} / $context")
                assertTrue(pick.note.minutes <= context.minutes)
                assertTrue(pick.why.isNotBlank())
                if (pick.note.dimension in setOf(MomentEngine.Dimension.CONTACT, MomentEngine.Dimension.MOON, MomentEngine.Dimension.RETROGRADE)) assertFalse(pick.evidence.isNullOrBlank())
                seenDimensions += pick.note.dimension
            }
            assertEquals(picks, MomentEngine.choose(context))
            assertEquals(picks, MomentEngine.choose(context, recent = picks.map { it.note.id }.toSet(), pinned = picks.map { it.note.id }))
            val androidContext = AndroidEngine.Context(context.identity, context.year, context.month, context.day, context.dayNumber, context.weekday, context.hour, context.age, context.gender, context.work, context.focus, context.birthday, context.moonPhase, context.retrogrades, context.contacts.map { AndroidEngine.Contact(it.moving, it.natal, it.aspect) }, context.minutes)
            assertEquals(AndroidEngine.choose(androidContext).map { it.toString() }, picks.map { it.toString() })
        }
        assertEquals(MomentEngine.Dimension.entries.toSet(), seenDimensions)
    }
    @Test fun historyAvoidsAvailableRecentMaterialAndPinsCannotBypassChangedContext() {
        val first = MomentEngine.choose(base)
        val next = MomentEngine.choose(base, recent = first.map { it.note.id }.toSet())
        assertTrue(next.none { pick -> first.any { it.note.id == pick.note.id } })
        val changed = base.copy(hour = 22, minutes = 1, age = 16)
        val picks = MomentEngine.choose(changed, pinned = first.map { it.note.id })
        assertTrue(picks.all { MomentEngine.eligible(it.note, changed) })
        assertEquals(3, MomentEngine.choose(base, recent = MomentCatalog.notes.map { it.id }.toSet()).size)
        assertTrue((0..10).map { MomentEngine.choose(base.copy(identity = "reader-$it")).map { it.note.id } }.distinct().size > 3)
        val reads = LibraryCatalog.contextual(base, mapOf("Sun" to "Libra"))
        assertEquals(3, reads.size)
        assertEquals(3, reads.map { it.id }.toSet().size)
        assertTrue(reads.all { Readables.get(it.id) != null })
    }
    @Test fun exportAnAuditableContentInventory() {
        val json = buildJsonObject {
            put("count", MomentCatalog.notes.size)
            putJsonObject("dimensions") { MomentCatalog.notes.groupingBy { it.dimension.name }.eachCount().forEach { (key, count) -> put(key, count) } }
            putJsonArray("notes") { MomentCatalog.notes.forEach { note -> add(buildJsonObject {
                put("id", note.id); put("dimension", note.dimension.name); put("key", note.key); put("title", note.title)
                put("body", note.body); put("action", note.action); put("question", note.question); put("minutes", note.minutes); put("related", note.related)
            }) } }
        }
        File("build/moment-audit").mkdirs()
        File("build/moment-audit/catalog.json").writeText(Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), json))
        assertEquals(168, (Json.parseToJsonElement(File("build/moment-audit/catalog.json").readText()).jsonObject["notes"] as JsonArray).size)
    }
}
