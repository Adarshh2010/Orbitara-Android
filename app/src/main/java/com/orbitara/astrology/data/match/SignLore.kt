package com.orbitara.astrology.data.match

/**
 * Two kinds of small reward between the longer paragraphs: the moments a reader recognises
 * ("you've typed a paragraph, deleted it, and sent 'haha'"), and one true thing about the
 * stars behind each sign. The first is written with [LoveSigns] tokens so it reads as "you" or
 * "they"; the second is plain astronomy and myth, checked against the usual references.
 */
object SignLore {

    fun recognise(sign: String): List<String> = RECOGNISE[sign].orEmpty()

    fun sky(sign: String): String? = SKY[sign]

    private val RECOGNISE = mapOf(
        "Aries" to listOf(
            "{They} have replied to a message so fast it was basically a reflex, then got annoyed waiting eleven seconds for an answer.",
            "{They} apologise by doing something, rarely by saying it.",
            "Boredom is the one thing {they} cannot forgive on a date.",
            "{They} have started an argument and finished it before the other person realised it had begun.",
        ),
        "Taurus" to listOf(
            "{They} remember exactly what was ordered on the first date.",
            "{They} have stayed somewhere a year too long because leaving felt like losing.",
            "Being rushed is the quickest way to lose {them}.",
            "A proper hug fixes about seventy percent of {their} problems.",
        ),
        "Gemini" to listOf(
            "{They} have typed a whole paragraph, deleted it, and sent 'haha'.",
            "{They} hold three opinions about the same feeling, and all three are true.",
            "Small talk bores {them}; the strange question at midnight is where {they} fall.",
            "{They} can quote something said months ago, word for word.",
        ),
        "Cancer" to listOf(
            "{They} have kept screenshots of conversations from years ago, just in case.",
            "{They} feed people before telling them anything important.",
            "One careless sentence can stay with {them} for a week.",
            "{They} can read an entire day from a one-word reply.",
        ),
        "Leo" to listOf(
            "{They} have planned someone else's birthday better than {their} own.",
            "Being ignored stings {them} more than being criticised.",
            "Anyone who insults {their} people meets a very different side of {them}.",
            "{They} want one person clapping loudest, and quietly, that is the whole point.",
        ),
        "Virgo" to listOf(
            "{They} have noticed the typo in a love letter and loved it anyway.",
            "{They} worry in the form of advice, and love in the form of help.",
            "{They} have reorganised a whole cupboard just to calm down.",
            "A sincere thank-you keeps {them} going for weeks.",
        ),
        "Libra" to listOf(
            "{They} have taken forty minutes to choose a restaurant, then loved every bite.",
            "{They} can see the other side of an argument in the middle of the argument.",
            "{They} say 'I don't mind' and mind, a little.",
            "A beautiful room changes {their} whole mood.",
        ),
        "Scorpio" to listOf(
            "{They} have known something was wrong before a word was said.",
            "{They} test people quietly, and keep the results.",
            "{They} would rather hear a hard truth than a soft lie.",
            "Once {they} are loyal, it is for life.",
        ),
        "Sagittarius" to listOf(
            "{They} have booked a trip on a whim and regretted nothing.",
            "{They} have said the honest thing at dinner and watched the table go quiet.",
            "A few days of feeling fenced in and {they} get restless.",
            "{They} laugh at exactly the wrong moment, and it usually helps.",
        ),
        "Capricorn" to listOf(
            "{They} have a five-year plan, and a backup plan for the plan.",
            "{They} show love by making sure the future is safe.",
            "{They} are much funnier in private than anyone would guess.",
            "{They} find it hard to rest until the work is done, and it is never quite done.",
        ),
        "Aquarius" to listOf(
            "{They} have friends from worlds that would never otherwise meet.",
            "{They} go quiet when a feeling gets too big, then come back with a theory about it.",
            "Being told what to do is the quickest way to lose {them}.",
            "{They} care about the wider world in a way that surprises people.",
        ),
        "Pisces" to listOf(
            "{They} have cried at an advert and denied it.",
            "{They} know what someone is feeling before that person does.",
            "{They} have imagined a whole future from one good conversation.",
            "Kindness, from anyone, disarms {them} completely.",
        ),
    )

    private val SKY = mapOf(
        "Aries" to "The ram in the sky is the golden ram of Greek myth, the one whose fleece Jason sailed to find. " +
            "Two thousand years ago the Sun stood in Aries at the spring equinox, which is why astronomers still " +
            "call that point in the sky the First Point of Aries.",
        "Taurus" to "Taurus carries the Pleiades, the Seven Sisters, one of the few star clusters you can see " +
            "with your bare eyes. The bull's red eye, Aldebaran, takes its name from the Arabic for 'the " +
            "follower', because it follows the Pleiades across the sky. Near one horn sits the Crab Nebula, " +
            "the wreck of a star that was seen exploding in 1054.",
        "Gemini" to "The twins are two bright stars, Castor and Pollux. Pollux, an orange giant, is the brighter " +
            "of the pair. Look at Castor through a telescope and it turns out to be not one star but six, all " +
            "bound together.",
        "Cancer" to "Cancer is the faintest constellation of the zodiac, yet it hides the Beehive Cluster, a soft " +
            "smudge of light that Galileo's telescope was the first to break into dozens of stars. The Tropic " +
            "of Cancer is named after it: two thousand years ago, the Sun stood here at the June solstice.",
        "Leo" to "Leo's brightest star is Regulus, 'the little king'. It sits almost exactly on the Sun's path, " +
            "so every so often the Moon slides right in front of it. Every November, the Leonid meteors seem " +
            "to pour out of the lion's head.",
        "Virgo" to "Virgo is the largest constellation of the zodiac. Its brightest star, Spica, means 'ear of " +
            "wheat'. By comparing old records of Spica's position, the Greek astronomer Hipparchus discovered " +
            "that the whole sky slowly drifts, a wobble that takes about 26,000 years to come full circle.",
        "Libra" to "Libra is the only sign of the zodiac that is an object rather than a living creature. Its stars " +
            "were once the claws of the Scorpion next door, and its two brightest still carry Arabic names " +
            "meaning 'the southern claw' and 'the northern claw'.",
        "Scorpio" to "The scorpion's heart is Antares, a red supergiant so vast that, set where the Sun is, it would " +
            "reach past the orbit of Mars. Its name means 'rival of Mars', because the two glow the same red.",
        "Sagittarius" to "Look towards Sagittarius and you are looking at the centre of our galaxy. Hidden there is a " +
            "black hole about four million times the mass of the Sun, first photographed in 2022. Stargazers " +
            "know the archer's brightest stars by a homelier name: the Teapot.",
        "Capricorn" to "The sea-goat is one of the oldest constellations we know of, traced back to Babylonian star " +
            "lists about three thousand years old. The Tropic of Capricorn takes its name from it: in ancient " +
            "times, the Sun stood here at the December solstice.",
        "Aquarius" to "Aquarius is home to the Helix Nebula, the glowing shell of a dying star that some call the " +
            "Eye of God. Every May, the Eta Aquariid meteors, dust left behind by Halley's Comet, streak out of " +
            "the water-bearer's jar.",
        "Pisces" to "The spring equinox point, where the Sun crosses the equator each March, now sits in Pisces and " +
            "is drifting, very slowly, towards Aquarius. That drift is where the phrase 'the Age of Aquarius' " +
            "comes from.",
    )
}
