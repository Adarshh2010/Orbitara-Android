package com.orbitara.astrology.data

/**
 * The 27 nakshatras as a birth star: where the Moon stood when the reader was born.
 *
 * Symbol and deity are the traditional ones (two sources or more agree on each). The readings use
 * the traits those sources share; the everyday scene and the thing to watch are our own words.
 * Nothing here promises health, money or an event.
 */
object BirthStars {
    data class Star(val name: String, val symbol: String, val deity: String, val you: String, val watch: String)

    /** By its name, however it is spelt in the chart; null when it is not one of the 27. */
    fun named(name: String): Star? {
        val key = plain(name)
        return stars.firstOrNull { plain(it.name) == key }
    }

    /** The star of a sidereal longitude: 27 equal parts, starting at Aries. */
    fun at(siderealLongitude: Double): Star? {
        if (!siderealLongitude.isFinite()) return null
        val degrees = ((siderealLongitude % 360.0) + 360.0) % 360.0
        return stars[(degrees * 27.0 / 360.0).toInt().coerceIn(0, 26)]
    }

    private fun plain(s: String): String = s.lowercase().filter { it.isLetter() }
        .replace("shth", "sht").replace("aa", "a").replace("ee", "i").replace("oo", "u").replace("sh", "s")
        .replace("th", "t").replace("dh", "d").replace("bh", "b").replace("v", "w").trimEnd('a')
        .let { if (it == "mool") "mul" else it }

    val stars: List<Star> = listOf(
        Star("Ashwini", "a horse’s head", "the Ashvins, healers of the gods",
            "You move first. While others are still deciding, you have already made the call or booked the ticket, and you like to help people quickly.",
            "Starting fast and leaving the last part to someone else."),
        Star("Bharani", "the womb", "Yama",
            "You feel things strongly and carry a lot without complaining. People trust you with hard news because you do not look away.",
            "Holding everything in until it comes out all at once."),
        Star("Krittika", "a blade", "Agni, the fire",
            "You cut to the point. You see what is wrong with a plan quickly, and once you decide on something you go after it.",
            "Words that are true but sharper than you meant."),
        Star("Rohini", "a cart", "Brahma",
            "You make things grow: a home, a plant, a friendship, a savings account. People are drawn to you, and you like beauty around you.",
            "Keeping the peace so long that nobody knows what you want."),
        Star("Mrigashira", "a deer’s head", "Soma, the Moon",
            "You are curious and always looking. One search leads to ten, and you often feel that something better is just around the corner.",
            "Restlessness that makes you leave a good thing too soon."),
        Star("Ardra", "a teardrop", "Rudra, the storm",
            "You have been changed by hard times and came back stronger. You can sit with a friend who is crying without needing to fix it.",
            "Letting one bad feeling decide the whole day."),
        Star("Punarvasu", "a quiver of arrows", "Aditi, mother of the gods",
            "You bounce back. After a loss or a fight you find your way home again, and your hope rubs off on people near you.",
            "Going back to the same person or habit because it is familiar."),
        Star("Pushya", "a cow’s udder", "Brihaspati, the teacher",
            "You are calm when others panic. Family and friends lean on you for food, advice and a steady voice.",
            "Giving so much that you forget to ask for anything."),
        Star("Ashlesha", "a coiled serpent", "the Nagas",
            "You read people well. You often know what someone is hiding, and you are drawn to secrets, psychology and how things really work.",
            "Guarding yourself so closely that people cannot reach you."),
        Star("Magha", "a throne", "the ancestors",
            "You carry yourself with pride. Family name, respect and tradition matter to you, and people often expect you to take charge.",
            "Feeling hurt when respect is slow to come."),
        Star("Purva Phalguni", "a hammock", "Bhaga, god of delight",
            "You know how to enjoy life. Music, good food, romance and laughter come naturally, and people relax around you.",
            "Putting off the boring job until it becomes a worry."),
        Star("Uttara Phalguni", "a bed", "Aryaman, god of promises",
            "You keep your word. When you say you will be there, you are, and you help without keeping score.",
            "Staying out of duty after the feeling has gone."),
        Star("Hasta", "an open hand", "Savitar, the Sun",
            "You are good with your hands and quick with your mind. You fix, make, cook, type or draw, and you find a clever way through.",
            "Trying to control every small detail."),
        Star("Chitra", "a bright jewel", "Tvashtar, the maker",
            "You have an eye for how things look. Your clothes, photos or work stand out, and you want to make something people remember.",
            "Worrying how it looks when it is already good."),
        Star("Swati", "a coral", "Vayu, the wind",
            "You need freedom. You bend with changes that upset other people, and you like to learn and earn in your own way.",
            "Spreading yourself across too many things."),
        Star("Vishakha", "an archway", "Indra and Agni",
            "You want to get there. Once a goal has your heart, you can work for years and talk others into joining you.",
            "Comparing your progress with someone else’s."),
        Star("Anuradha", "a lotus", "Mitra, god of friendship",
            "You are a loyal friend. You stay in touch, bring people together, and do well far from where you began.",
            "Feeling left out when others love less deeply."),
        Star("Jyeshtha", "an umbrella", "Indra, king of the gods",
            "You protect your people. You grew up fast in some way, and others come to you when a serious problem needs a clear head.",
            "Acting strong when you need someone to lean on."),
        Star("Mula", "a bunch of roots", "Nirriti",
            "You go to the root. Easy answers do not satisfy you, and you would rather know a hard truth than live with a nice story.",
            "Tearing something down before you have something to put in its place."),
        Star("Purva Ashadha", "a fan", "the Waters",
            "You do not give up easily. You can talk people round, and your belief in a thing makes others believe too.",
            "Arguing on after the point is won."),
        Star("Uttara Ashadha", "an elephant’s tusk", "the Vishvedevas",
            "You win slowly and fairly. You plan, keep your standards, and people remember you as someone decent to work with.",
            "Being so hard on yourself that you never feel finished."),
        Star("Shravana", "an ear", "Vishnu",
            "You listen. You remember what people told you months ago, learn quickly by hearing, and give advice that fits.",
            "Taking one careless comment too much to heart."),
        Star("Dhanishta", "a drum", "the Vasus",
            "You have rhythm: in music, in work, in how you get a room going. You like being busy and part of something.",
            "Keeping so busy that the people close to you get what is left."),
        Star("Shatabhisha", "an empty circle", "Varuna",
            "You think alone and heal alone. You enjoy your own company, ask deep questions, and often help others understand themselves.",
            "Disappearing when you are hurt instead of saying so."),
        Star("Purva Bhadrapada", "a sword", "Aja Ekapada",
            "You are intense under a calm face. You see through pretending and care about big ideas more than small talk.",
            "Going to extremes when a middle way would do."),
        Star("Uttara Bhadrapada", "twins", "Ahir Budhnya, serpent of the deep",
            "You are calm deep down. You think before you act, carry responsibility well, and people feel safe telling you things.",
            "Staying quiet so long that others decide for you."),
        Star("Revati", "a pair of fish", "Pushan, who guides travelers",
            "You are gentle. You look after lost people and animals, feel music and stories deeply, and notice who needs help.",
            "Believing everyone means as well as you do."),
    )
}
