package com.orbitara.astrology.data.readables

import com.orbitara.astrology.data.PlacementInterpretations
import com.orbitara.astrology.data.SignReadings

/** Makes the existing, individually authored placement readings discoverable outside reports. */
internal object ReadablePlacements {
    private val signs = listOf("Aries", "Taurus", "Gemini", "Cancer", "Leo", "Virgo", "Libra", "Scorpio", "Sagittarius", "Capricorn", "Aquarius", "Pisces")
    private val subjects = mapOf(
        "Sun" to ("Identity and direction" to setOf("self", "path")),
        "Moon" to ("Needs and familiar responses" to setOf("mind", "self")),
        "Mercury" to ("Thinking and communication" to setOf("work", "love")),
        "Venus" to ("Affection and connection" to setOf("love", "self")),
        "Mars" to ("Desire and taking action" to setOf("work", "love")),
        "Jupiter" to ("Growth and perspective" to setOf("path", "work")),
        "Saturn" to ("Commitment and limits" to setOf("work", "mind")),
    )

    /** Different experiments for the twelve styles; compare with behaviour rather than a label. */
    private val experiments = mapOf(
        "Aries" to "Notice the next time you want to act before the discussion is finished. Write down what feels urgent, what genuinely has a deadline and what could wait for one more question. Choose a first action that leaves room for another person's answer. Afterwards, check whether the pause changed your choice or simply made the agreement clearer.",
        "Taurus" to "Choose one familiar arrangement that works well and one that has become inconvenient. What keeps each in place: comfort, a practical benefit, loyalty or the effort of changing it? Try a small adjustment to the second arrangement while keeping the first. Notice whether the change becomes easier when it does not ask you to abandon everything familiar.",
        "Gemini" to "Recall a conversation in which you found a useful idea and then moved quickly to another. Return to the first idea and write the part worth keeping. Ask one follow-up question or make one small thing from it. The experiment is to give curiosity a second visit, long enough to learn whether the thread still interests you.",
        "Cancer" to "Think of a recent moment when you anticipated what somebody needed. Did you check with them, and did you leave room for your own needs? Next time, ask before taking over and name one thing that would help you too. Notice whether a clearer exchange makes the care feel easier for both people involved.",
        "Leo" to "Choose something you enjoyed doing and separate the enjoyment from the response it received. What would you keep doing privately? What kind of recognition would you still like to ask for? Let both answers exist. Try sharing one specific wish for appreciation with someone you trust, without making the whole activity depend on their reaction.",
        "Virgo" to "Choose a task with a clear purpose and write what finished would look like. Complete that version before making extra improvements. Then ask whether another revision would help the person using the result or mainly quiet your discomfort with leaving it alone. Keep the useful correction, and practise stopping when the work serves its purpose.",
        "Libra" to "At the next small choice you share with somebody, notice your own preference before hearing theirs. Say it plainly, then ask what they prefer. Agreement does not require that both people began with the same answer. Compare the result with occasions when you said either was fine before checking whether that was true.",
        "Scorpio" to "When you notice an unexplained detail, write the observation separately from the conclusion you are drawing. Decide whether you need more information, a direct question or a boundary based on conduct you have already seen. You can take a concern seriously without treating every private suspicion as a settled fact about another person.",
        "Sagittarius" to "Choose a possibility that excites you and describe the ordinary day inside it. What repeated work, practical limit or responsibility would come with the bigger picture? Try one small part of that day before committing to a larger plan. Notice whether learning the details makes the possibility more attractive, less attractive or simply more real.",
        "Capricorn" to "Look at one responsibility you handle well and name what makes it possible: time, practice, help or a workable routine. Identify the part you could share or renegotiate. Ask for that specific change and observe the result. Competence can include arranging support, rather than becoming the reason a task can never belong to anybody else.",
        "Aquarius" to "Think of an idea you can explain clearly and a person directly affected by it. Ask what their day looks like inside the proposal. Listen for a detail your explanation missed. Revise one part if needed. You can keep a principle while changing how you put it into practice with particular people and circumstances.",
        "Pisces" to "After a conversation that stays with you, separate what the person actually said from what you felt or imagined. Name one response you want to offer and one limit you need to keep. Ask whether the response would be welcome. Care can remain warm while becoming specific enough for both people to understand.",
    )

    val all: List<Readable> by lazy {
        subjects.flatMap { (planet, subject) -> signs.map { sign ->
            val reading = checkNotNull(PlacementInterpretations.forPlanet(planet, sign))
            val point = when (planet) { "Sun" -> SignReadings.Point.SUN; "Moon" -> SignReadings.Point.MOON; else -> null }
            val detail = point?.let { SignReadings.of(it, sign) }
            Readable(
                id = id(planet, sign), kind = Readable.Kind.PLACEMENT,
                title = "$planet in $sign", eyebrow = subject.first, quote = null,
                sections = listOf(
                    Readable.Section("The symbolic reading", "Astrologers use this placement to explore ${subject.first.lowercase()}. Treat the description as a possibility to compare with your experience. A single placement cannot describe a whole person. ${reading.essence}"),
                    Readable.Section("In everyday life", detail?.body ?: reading.inDailyLife),
                    Readable.Section("The need underneath", reading.need),
                    Readable.Section("Something to try", reading.whatHelps),
                    Readable.Section("Compare it with a real moment", experiments.getValue(sign)),
                ),
                related = listOf("planet_${planet.lowercase()}", "sign_${sign.lowercase()}", "guide_reading_placements"),
                plate = sign.lowercase(), topics = subject.second,
                searchTerms = setOf("natal", "birth chart", planet.lowercase(), sign.lowercase()),
                reflectionPrompt = "When has this description of $planet in $sign fitted your life, and when has it missed something?",
            )
        } } + signs.map { sign ->
            val reading = checkNotNull(SignReadings.of(SignReadings.Point.RISING, sign))
            Readable(
                id = id("Rising", sign), kind = Readable.Kind.PLACEMENT,
                title = "$sign Rising", eyebrow = "First impressions and beginnings", quote = null,
                sections = listOf(
                    Readable.Section("The first impression", "In astrology the rising sign describes a way of meeting the world, rather than a complete identity. This is a general interpretation of $sign Rising; it only belongs to your chart when a reliable birth time supports it. ${reading.line}"),
                    Readable.Section("What the tradition notices", reading.body),
                    Readable.Section("Moments to compare", reading.inLife.joinToString("\n\n")),
                    Readable.Section("Room to be different", "Compare the description with a recent introduction or unfamiliar setting. What did people assume about you, and what did they learn later? A first impression can change with trust, context and practice. Keep the parts that help you understand that difference, and leave the rest."),
                ),
                related = listOf("sign_${sign.lowercase()}", "house_1", "guide_birth_time"),
                plate = sign.lowercase(), topics = setOf("self", "path"), searchTerms = setOf("ascendant", "rising", sign.lowercase()),
                reflectionPrompt = "What do people assume about you before they know you well?",
            )
        }
    }

    fun id(planet: String, sign: String): String = "placement_${planet.lowercase()}_${sign.lowercase()}"
}
