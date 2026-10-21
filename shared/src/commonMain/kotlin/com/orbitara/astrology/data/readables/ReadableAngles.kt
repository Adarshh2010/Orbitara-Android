package com.orbitara.astrology.data.readables

import com.orbitara.astrology.data.readables.Readable.Kind
import com.orbitara.astrology.data.readables.Readable.Quote
import com.orbitara.astrology.data.readables.Readable.Section
import com.orbitara.astrology.data.formatOneDecimal

/** The five classic angles between planets, and the backward motion of retrogrades. */
object ReadableAngles {

    private fun angle(
        key: String, title: String, eyebrow: String, quote: Quote,
        old: String, feels: String, life: String, most: String, related: List<String>,
    ) = Readable(
        id = "angle_$key", kind = Kind.ANGLE, title = title, eyebrow = eyebrow, quote = quote,
        sections = listOf(
            Section("The old idea", old),
            Section("How it feels", feels),
            Section("In a life", life),
            Section("Making the most of it", most),
            Section("Between two people", BETWEEN.getValue(key)),
        ),
        related = related,
    )

    /** The same angle between one person's planet and another's, as compatibility reads it. */
    private val BETWEEN = mapOf(
        "conjunction" to "When one person's planet sits on another's, the contact is instant and hard to ignore. Sun on Moon is one of the classic marks of a lasting bond; Venus on Mars, of strong attraction; Saturn on someone's personal planet, of a serious and sometimes heavy commitment. These are the contacts people describe as \"we just clicked\" or \"I couldn't stop thinking about them\".",
        "sextile" to "Between two charts, sextiles make friendship easy: shared jokes, ideas that build on each other, a relationship that grows with small efforts on both sides. They rarely create drama, which is exactly why they are underrated. Many long marriages have more sextiles than fireworks.",
        "square" to "Between two people, squares bring spark and friction at once: the attraction that comes with arguments, the colleague who pushes you to be better, the friend who challenges you. Couples with squares often stay together because the tension keeps things alive, as long as both are willing to work on it rather than win.",
        "trine" to "Between two charts, trines are the feeling of being understood without having to explain. They make a relationship comfortable and easy from the first meeting. The only risk is that ease turns into taking each other for granted, so the couples who do best with trines keep choosing each other on purpose.",
        "opposition" to "Between two people, oppositions are the classic pull of opposites: you have what they lack, and the attraction can be strong. Each sees in the other a side of life they have not lived. The work is to learn from each other rather than argue over which way is right.",
    )

    val all = listOf(
        angle(
            "conjunction", "The conjunction", "0° · Planets side by side",
            Quote("I know that I am mortal, a creature of a day; but when I follow the circling stars, my feet no longer touch the earth.", "Claudius Ptolemy, 2nd century"),
            old = "Ptolemy, the Alexandrian astronomer whose books shaped astrology for fifteen hundred years, counted the angles between planets by dividing the circle: in half, in three, in four, in six. The conjunction is not a division at all. It is two planets in the same place, seen from Earth as one point of light, and astrologers have always treated it as the strongest link two planets can have.",
            feels = "Planets in conjunction act as one. You cannot feel one without the other: when the Moon sits with Saturn, every feeling arrives with a sense of duty; when Venus sits with Mars, love and desire are the same thing. The pairing becomes a defining part of who you are, for better and for harder.",
            life = "People with a tight conjunction often recognise it immediately once it is named: \"that's why I always…\". It can be a gift that others notice first, or a pattern that keeps repeating until it is understood.",
            most = "Learn what each planet wants on its own, so you can give both what they need. The closer the two are in degrees, the louder the conjunction speaks.",
            related = listOf("angle_opposition", "angle_trine", "planet_sun", "planet_venus"),
        ),
        angle(
            "sextile", "The sextile", "60° · A friendly opening",
            Quote("The stars incline; they do not compel.", "Latin proverb, Astra inclinant, non necessitant"),
            old = "The sextile divides the circle into six. Ptolemy counted it as a harmonious angle, the gentler cousin of the trine. In practice it links signs of compatible elements, fire with air, earth with water, which naturally understand each other.",
            feels = "Two planets at a sextile are on friendly terms. They help each other whenever you make a small effort: a talent that grows if you practise it, a door that opens if you knock. Unlike the trine, it does not happen by itself.",
            life = "Sextiles often show up as opportunities: an introduction that leads somewhere, a skill that combines two interests, an easy friendship between two sides of yourself.",
            most = "Take the hint. When something comes easily in the area these two planets describe, put a little work behind it; that is when a sextile pays off.",
            related = listOf("angle_trine", "angle_square", "sign_gemini", "planet_mercury"),
        ),
        angle(
            "square", "The square", "90° · Friction that drives you",
            Quote("Iron sharpeneth iron; so a man sharpeneth the countenance of his friend.", "Proverbs 27:17, King James Bible"),
            old = "The square divides the circle into four, the same angle as the four corners of the chart and the four seasons' turning points. Old astrologers called it an aspect of struggle. Modern ones note that many of the most driven, accomplished people have charts full of squares.",
            feels = "Two planets at a square pull against each other, wanting different things at the same moment. Mars square Saturn wants to go and is told to wait; Venus square Uranus wants closeness and freedom at once. The friction is uncomfortable, and it does not go away.",
            life = "Squares show up as the inner conflict you keep running into, the same argument with different people, the obstacle that keeps appearing. They are also where your drive comes from: the itch that makes you work, build and change.",
            most = "Don't try to make one planet win. Find work that needs both: the square becomes an engine when you give its tension somewhere useful to go.",
            related = listOf("angle_opposition", "angle_conjunction", "planet_mars", "planet_saturn"),
        ),
        angle(
            "trine", "The trine", "120° · A natural gift",
            Quote("A thing of beauty is a joy for ever.", "John Keats, Endymion, 1818"),
            old = "The trine divides the circle into three and joins signs of the same element: fire with fire, water with water. Ptolemy and every tradition after him read it as the most harmonious angle of all. In Indian astrology the three houses of fortune, the 1st, 5th and 9th, sit at trines to each other.",
            feels = "Two planets at a trine flow together without effort. Each supports the other, so the area they describe comes easily: a Moon trine Venus is naturally affectionate, a Mercury trine Jupiter naturally wise with words.",
            life = "Trines are talents you may not even notice, because you have never had to work for them. Other people see them before you do.",
            most = "Use it on purpose. A trine left alone becomes comfort; a trine put to work becomes mastery.",
            related = listOf("angle_sextile", "angle_conjunction", "planet_jupiter", "house_9"),
        ),
        angle(
            "opposition", "The opposition", "180° · Two sides of you",
            Quote("Do I contradict myself? Very well then I contradict myself, (I am large, I contain multitudes.)", "Walt Whitman, Song of Myself"),
            old = "The opposition divides the circle in half: two planets on opposite sides of the sky, one rising as the other sets. The full Moon is an opposition of the Moon and the Sun. In Indian astrology every planet casts its full sight, drishti, on the 7th house from itself, the house directly opposite.",
            feels = "Two planets in opposition face each other, and you swing between them: independence and partnership, home and career, saving and spending. Neither side can win for long.",
            life = "Oppositions often play out through other people. You may find yourself attracted to, or arguing with, people who act out the other side of you, until you recognise it as your own.",
            most = "Hold both. The opposition is resolved not by choosing but by balance, the way a full Moon is the Sun's light reflected back.",
            related = listOf("angle_square", "angle_conjunction", "house_7", "planet_moon"),
        ),
        Readable(
            id = Readables.RETROGRADE, kind = Kind.MOTION, title = "Retrogrades", eyebrow = "When planets seem to go backwards",
            quote = Quote("The thing that hath been, it is that which shall be; and that which is done is that which shall be done: and there is no new thing under the sun.", "Ecclesiastes 1:9, King James Bible"),
            sections = listOf(
                Section("The old puzzle", "For thousands of years the backward loops of the planets were the great puzzle of astronomy. Every so often Mars would slow, stop, drift backwards against the stars for weeks, then turn and carry on. Ptolemy explained it with epicycles, circles riding on circles. In 1543 Copernicus gave the simpler answer: the Earth is moving too, and when we overtake a slower planet, it appears to slip backwards, the way a car seems to go backwards as you pass it on a motorway."),
                Section("What really happens", "No planet ever reverses. Mercury and Venus turn retrograde when they pass between us and the Sun; the outer planets when Earth passes between them and the Sun, which is also when they are closest and brightest. Mercury does it three or four times a year for about three weeks, Venus every eighteen months for about six weeks, Mars every two years for about ten weeks, and the slow outer planets for several months every year."),
                Section("In astrology", "A retrograde planet's affairs turn inward and backward: time to review, repair, return and finish rather than start. In Indian astrology a retrograde planet is called vakri, and it is considered strong, not weak, because it is closest to Earth; its results can be unusual or delayed but are rarely small."),
                Section("In a life", "During Mercury retrograde, messages go astray and old contacts return; during Venus retrograde, old loves and old spending come back to be looked at; during Mars retrograde, effort slows and old arguments flare. If you were born with a planet retrograde, its gifts tend to develop later and more privately, and often more deeply."),
            ),
            related = listOf("planet_mercury", "planet_venus", "planet_mars", "planet_saturn"),
        ),
    )

    private val PHRASES = mapOf(
        "sun" to "who you are at the core",
        "moon" to "what you need to feel safe",
        "mercury" to "the way you think and talk",
        "venus" to "how you love and what you enjoy",
        "mars" to "how you go after what you want",
        "jupiter" to "where you grow and get lucky",
        "saturn" to "where you're tested and grow strong",
        "uranus" to "your need to be free",
        "neptune" to "your dreams and sensitivity",
        "pluto" to "your deepest drives",
        "ascendant" to "how people meet you",
        "chiron" to "your oldest hurt and how you heal it",
        "rahu" to "what you hunger for",
        "ketu" to "what you've already mastered",
    )

    /**
     * The opening paragraph for one close angle in the reader's chart: which two planets, what
     * each one is in plain words, and what this angle does between them.
     */
    fun pairLead(type: String, first: String, second: String, orb: Double): String {
        val a = first.trim().replaceFirstChar { it.uppercase() }
        val b = second.trim().replaceFirstChar { it.uppercase() }
        val how = when (type.lowercase()) {
            "conjunction" -> "side by side, a conjunction"
            "sextile" -> "at a sextile, 60° apart"
            "square" -> "at a square, 90° apart"
            "trine" -> "at a trine, 120° apart"
            "opposition" -> "opposite each other, 180° apart"
            else -> "at a ${type.lowercase()}"
        }
        val meaning = when (type.lowercase()) {
            "conjunction" -> "Planets this close act as one: you can't feel one without the other, and the pair is a defining part of you."
            "sextile" -> "The two are on friendly terms and help each other whenever you make a small effort. It's an opening, not a guarantee."
            "square" -> "The two pull against each other, wanting different things at the same moment. The friction is uncomfortable, and it's also what drives you to grow."
            "trine" -> "The two flow together without effort. It's a natural gift, so natural you may not notice it, and worth using on purpose."
            "opposition" -> "The two face each other across your chart, and you swing between them until you learn to hold both."
            else -> ""
        }
        val describe = listOfNotNull(
            PHRASES[a.lowercase()]?.let { "$a is $it" },
            PHRASES[b.lowercase()]?.let { "$b is $it" },
        ).joinToString("; ")
        val closeness = if (orb < 1.5) " At ${formatOneDecimal(orb)}° from exact, you'll feel this one strongly." else ""
        return buildString {
            append("In your chart, $a and $b are $how.")
            if (describe.isNotEmpty()) append(" $describe.")
            if (meaning.isNotEmpty()) append(" $meaning")
            append(closeness)
        }
    }
}
