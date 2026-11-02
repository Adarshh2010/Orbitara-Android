package com.orbitara.astrology.data.moments

/** Profile/context matching is independent of UI, network, platform clocks and gender stereotypes. */
object MomentEngine {
    enum class Part(val label: String) { MORNING("Morning"), AFTERNOON("Afternoon"), EVENING("Evening"), NIGHT("Night") }
    enum class Dimension { PART, FOCUS, AGE, WORK, MONTH, WEEKDAY, GENDER, BIRTHDAY, MOON, RETROGRADE, CONTACT }
    data class Contact(val moving: String, val natal: String, val aspect: String)
    data class Context(
        val identity: String, val year: Int, val month: Int, val day: Int, val dayNumber: Long,
        val weekday: Int, val hour: Int, val age: Int? = null, val gender: String = "",
        val work: String = "", val focus: String = "", val birthday: Boolean = false,
        val moonPhase: String? = null, val retrogrades: Set<String> = emptySet(),
        val contacts: List<Contact> = emptyList(), val minutes: Int = 5,
    ) {
        val part: Part get() = when (hour) { in 5..11 -> Part.MORNING; in 12..16 -> Part.AFTERNOON; in 17..21 -> Part.EVENING; else -> Part.NIGHT }
        val ageBand: String? get() = age?.takeIf { it in 13..110 }?.let { when (it) { in 13..17 -> "teen"; in 18..24 -> "young"; in 25..39 -> "adult"; in 40..59 -> "midlife"; else -> "later" } }
        val genderKey: String get() = when (gender.trim().lowercase()) {
            "male", "man" -> "man"; "female", "woman" -> "woman"; "non-binary", "nonbinary", "non binary" -> "nonbinary"; else -> ""
        }
        val workKey: String get() {
            val text = work.trim().lowercase()
            return when {
                "student" in text || "studying" in text -> "student"
                "retired" in text -> "retired"
                "self-employed" in text || "self employed" in text || "business" in text || "freelanc" in text || "entrepreneur" in text -> "independent"
                "looking" in text || "seeking" in text || "unemployed" in text || "between" in text -> "seeking"
                "employed" in text || "working" in text || "professional" in text -> "employed"
                else -> ""
            }
        }
        val interests: Set<String> get() = setOf("love", "money", "work", "mind", "path").filter { it in focus.lowercase() }.toSet() + if ("calm" in focus.lowercase()) setOf("mind") else emptySet()
        /** Changes at meaningful boundaries, not every opening or every ephemeris decimal. */
        val slot: String get() = "$dayNumber:${part.name}:${minutes.coerceIn(1, 10)}:" + listOf(identity, ageBand, genderKey, workKey, interests.sorted(), birthday, moonPhase, retrogrades.sorted(), contacts.sortedBy { it.toString() }).hashCode()
    }
    data class Note(
        val id: String, val dimension: Dimension, val key: String, val title: String, val body: String,
        val action: String, val question: String, val related: String, val minutes: Int = 3,
        val adultOnly: Boolean = false,
    )
    data class Pick(val note: Note, val why: String, val evidence: String? = null)

    fun ageOn(year: Int, month: Int, day: Int, birthYear: Int?, birthMonth: Int, birthDay: Int): Int? {
        fun valid(y: Int, m: Int, d: Int): Boolean {
            if (y !in 1..9999 || m !in 1..12) return false
            val max = when (m) { 2 -> if (y % 4 == 0 && (y % 100 != 0 || y % 400 == 0)) 29 else 28; 4, 6, 9, 11 -> 30; else -> 31 }
            return d in 1..max
        }
        if (birthYear == null || !valid(year, month, day) || !valid(birthYear, birthMonth, birthDay)) return null
        val age = year - birthYear - if (month < birthMonth || (month == birthMonth && day < birthDay)) 1 else 0
        return age.takeIf { it in 0..110 }
    }

    fun eligible(note: Note, context: Context): Boolean {
        if (context.hour !in 0..23 || context.month !in 1..12 || context.weekday !in 1..7) return false
        if (note.minutes > context.minutes.coerceIn(1, 10)) return false
        if (note.adultOnly && (context.age == null || context.age !in 18..110)) return false
        return when (note.dimension) {
            Dimension.PART -> note.key == context.part.name
            Dimension.FOCUS -> note.key in context.interests
            Dimension.AGE -> note.key == context.ageBand
            Dimension.WORK -> note.key == context.workKey && (note.key == "student" || context.age?.let { it in 18..110 } == true)
            Dimension.MONTH -> note.key == context.month.toString()
            Dimension.WEEKDAY -> note.key == context.weekday.toString()
            Dimension.GENDER -> context.age?.let { it in 18..110 } == true && note.key == context.genderKey
            Dimension.BIRTHDAY -> context.birthday && (note.key != "adult" || context.age?.let { it in 18..110 } == true)
            Dimension.MOON -> note.key == context.moonPhase
            Dimension.RETROGRADE -> note.key in context.retrogrades
            Dimension.CONTACT -> context.contacts.any { it.moving == note.key && validContact(it) }
        }
    }

    private fun validContact(contact: Contact): Boolean =
        contact.moving in setOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn") &&
            contact.natal in setOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn") &&
            contact.aspect in setOf("conjunct", "sextile", "square", "trine", "opposite")

    fun choose(context: Context, recent: Set<String> = emptySet(), pinned: List<String> = emptyList()): List<Pick> {
        if (ageOn(context.year, context.month, context.day, context.year, context.month, context.day) != 0) return emptyList()
        val eligible = MomentCatalog.notes.filter { eligible(it, context) }
        val byId = eligible.associateBy { it.id }
        // An old plan cannot smuggle a time, age or sky mismatch through a profile change.
        if (pinned.size == 3 && pinned.distinct().size == 3 && pinned.all { it in byId }) return pinned.map { explain(byId.getValue(it), context) }
        val chosen = mutableListOf<Note>()
        fun take(pool: List<Note>, salt: String) {
            val remaining = pool.filter { candidate -> chosen.none { it.id == candidate.id } }
            val fresh = remaining.filter { it.id !in recent }
                .ifEmpty { eligible.filter { candidate -> candidate.id !in recent && chosen.none { it.id == candidate.id } } }
                .ifEmpty { remaining }
            if (fresh.isNotEmpty()) {
                val hash = "${context.identity}|${context.dayNumber}|${context.part}|$salt".hashCode().toLong()
                chosen += fresh[((hash % fresh.size + fresh.size) % fresh.size).toInt()]
            }
        }
        val profile = eligible.filter { it.dimension in setOf(Dimension.FOCUS, Dimension.AGE, Dimension.WORK, Dimension.GENDER, Dimension.BIRTHDAY) }
        val birthday = profile.filter { it.dimension == Dimension.BIRTHDAY }
        val allGroups = profile.groupBy { it.dimension }.values.toList()
        val groups = allGroups.filter { group -> group.any { it.id !in recent } }.ifEmpty { allGroups }
        val profileGroup = if (groups.isEmpty()) emptyList() else groups[((context.dayNumber % groups.size + groups.size) % groups.size).toInt()]
        take(birthday.filter { it.id !in recent }.ifEmpty { profileGroup }, "profile")
        val part = eligible.filter { it.dimension == Dimension.PART }
        take(part.filter { it.id !in recent }.ifEmpty { eligible.filter { it.id !in recent } }.ifEmpty { part }, "local_time")
        val sky = eligible.filter { it.dimension in setOf(Dimension.CONTACT, Dimension.RETROGRADE, Dimension.MOON) }
        val contacts = sky.filter { it.dimension == Dimension.CONTACT }
        take(contacts.filter { it.id !in recent }.ifEmpty { sky.filter { it.id !in recent } }.ifEmpty { contacts.ifEmpty { sky } }, "sky")
        val calendar = eligible.filter { it.dimension in setOf(Dimension.MONTH, Dimension.WEEKDAY) }
        while (chosen.size < 3) {
            val before = chosen.size
            take(calendar + eligible, "fill_${chosen.size}")
            if (before == chosen.size) break
        }
        return chosen.map { explain(it, context) }
    }

    private fun explain(note: Note, c: Context): Pick {
        val reason = when (note.dimension) {
            Dimension.PART -> "For your ${c.part.label.lowercase()}"
            Dimension.FOCUS -> "For your focus: ${when (note.key) { "love" -> "connection"; "mind" -> "calm"; "path" -> "direction"; else -> note.key }}"
            Dimension.AGE -> when (note.key) { "teen" -> "For your school-age years"; "young" -> "For your early adult years"; "adult" -> "For this stage of adulthood"; "midlife" -> "A perspective for midlife"; else -> "A perspective for later life" }
            Dimension.WORK -> "For the work or study situation you shared"
            Dimension.MONTH -> "A reflection for this part of the year"
            Dimension.WEEKDAY -> "For this day of the week"
            Dimension.GENDER -> "A reflection on the identity you shared"
            Dimension.BIRTHDAY -> "For your birthday"
            Dimension.MOON -> "An optional practice for the current Moon phase"
            Dimension.RETROGRADE -> "A reflection on the current shared sky"
            Dimension.CONTACT -> "A current contact with your birth chart"
        }
        val evidence = when (note.dimension) {
            Dimension.MOON -> "Tonight's Moon: ${c.moonPhase?.lowercase()}"
            Dimension.RETROGRADE -> "${note.key} is moving backwards in the sky right now"
            Dimension.CONTACT -> c.contacts.firstOrNull { it.moving == note.key && validContact(it) }?.let { MomentLines.sky(it) }
            else -> null
        }
        return Pick(note, reason, evidence)
    }
}
