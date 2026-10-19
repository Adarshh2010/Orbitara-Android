package com.orbitara.astrology.data.readables

import com.orbitara.astrology.data.readables.Readable.Kind
import com.orbitara.astrology.data.readables.Readable.Quote
import com.orbitara.astrology.data.readables.Readable.Section

/** The ten planets of the birth chart: their gods, the real worlds, and what each does in a chart. */
internal object ReadablePlanets {

    private fun planet(
        key: String, title: String, eyebrow: String, quote: Quote,
        story: String, sky: String, astrology: String, chart: String, related: List<String>, plate: String,
    ) = Readable(
        id = "planet_$key", kind = Kind.PLANET, title = title, eyebrow = eyebrow, quote = quote,
        sections = listOf(
            Section("The old story", story),
            Section("In the sky", sky),
            Section("In astrology", astrology),
            Section("In your chart", chart),
        ),
        related = related, plate = plate,
    )

    val all = listOf(
        planet(
            "sun", "The Sun", "Who you are · Rules Leo",
            Quote("Tat savitur varenyam, bhargo devasya dhimahi, dhiyo yo nah prachodayat. We hold in mind the radiant light of the Sun; may it wake our understanding.", "Gayatri mantra, Rig Veda 3.62.10"),
            story = "Every culture that has watched the sky has worshipped the Sun. The Greeks saw Helios driving a chariot of fire across the heavens each day; in India Surya rides a chariot drawn by seven horses, one for each day of the week, and the Gayatri, perhaps the most recited verse on Earth, is addressed to him at dawn. In Egypt Ra sailed through the underworld every night and was reborn each morning. The Sun is the one light everything else depends on.",
            sky = "The Sun is a middle-aged yellow star about 4.6 billion years old, holding 99.8 percent of all the mass in the solar system. Its light takes about eight minutes to reach us. Over a year it appears to travel once around the zodiac, spending about a month in each sign: that is your Sun sign, the sign the Sun was in on the day you were born.",
            astrology = "The Sun is the centre of the chart: your core self, will, vitality and the person you are becoming. It rules Leo and is exalted in Aries. In Vedic astrology Surya is the soul, the father, authority and government. A strong Sun gives confidence and presence; a strained one can show up as doubting your own worth.",
            chart = "Your Sun's sign describes your basic nature and how you shine; its house shows the part of life where you most need to be yourself and be recognised. Someone with the Sun in the 10th house wants to be known for their work; in the 4th, their deepest identity is tied to home and family. When people say \"I'm a Leo\", this is the placement they mean.",
            related = listOf("sign_leo", "planet_moon", "house_5", "house_1"),
            plate = "leo",
        ),
        planet(
            "moon", "The Moon", "What you need · Rules Cancer",
            Quote("O, swear not by the moon, th' inconstant moon, that monthly changes in her circled orb.", "William Shakespeare, Romeo and Juliet"),
            story = "In India the Moon god Chandra married the twenty-seven daughters of Daksha, who are the twenty-seven nakshatras, the lunar mansions. He loved only one of them, Rohini, and his father-in-law cursed him to waste away. The gods pleaded, and Shiva placed the dying Moon in his hair, so the curse was softened: the Moon would fade for half the month and grow back for the other half. That is why it waxes and wanes, and why it spends a day in each mansion as it circles the sky.",
            sky = "The Moon is Earth's only natural satellite, about a quarter of Earth's width, and always shows us the same face. It circles the zodiac in about 27 days, spending roughly two and a half days in each sign, which is why your Moon sign depends so precisely on the time you were born. Its pull raises the tides.",
            astrology = "The Moon is your inner life: feelings, instincts, needs, habits and the way you look after yourself and others. It rules Cancer and is exalted in Taurus. In Vedic astrology Chandra is the mind itself, and the Moon sign, your rashi, matters as much as the Sun sign does in the West. It is the mother, the home and the past.",
            chart = "Your Moon's sign shows what makes you feel safe and how you react when you are not; its house shows where you look for comfort and belonging. A Moon in Aries needs to act on feelings at once; in Capricorn it holds them in and gets on with things. Two people whose Moons get on tend to feel at home with each other without knowing why.",
            related = listOf("sign_cancer", "planet_sun", "house_4", "sign_taurus"),
            plate = "cancer",
        ),
        planet(
            "mercury", "Mercury", "How you think · Rules Gemini and Virgo",
            Quote("Words, words, words.", "William Shakespeare, Hamlet"),
            story = "Hermes, whom the Romans called Mercury, was the fastest and cleverest of the gods. On the day he was born he made the first lyre from a tortoise shell and then stole fifty of Apollo's cattle, walking them backwards so their tracks would lead the wrong way. He talked his way out of trouble by giving Apollo the lyre. He became the messenger of the gods and the patron of travellers, merchants, writers and thieves. In India he is Budha, the wise son of the Moon.",
            sky = "Mercury is the smallest planet and the closest to the Sun, circling it every 88 days. It never strays more than about 28 degrees from the Sun, so it is only seen low in the twilight, just after sunset or before sunrise. Three or four times a year it appears to move backwards: Mercury retrograde.",
            astrology = "Mercury is the mind: how you think, learn, speak, write, buy and sell, and the small trips and messages of daily life. It rules Gemini and Virgo and is exalted in Virgo. In Vedic astrology Budha governs intelligence, speech, business and youth. A strong Mercury gives a quick, clear mind; a pressured one can bring nervous overthinking.",
            chart = "Your Mercury's sign shows the way your mind works: fast and blunt in Aries, slow and thorough in Taurus, poetic in Pisces. Its house shows what you think and talk about most. When two people's Mercuries get on, conversation is easy; when they clash, every discussion feels like a negotiation.",
            related = listOf("sign_gemini", "sign_virgo", "motion_retrograde", "house_3"),
            plate = "gemini",
        ),
        planet(
            "venus", "Venus", "How you love · Rules Taurus and Libra",
            Quote("Doubt thou the stars are fire; doubt that the sun doth move; doubt truth to be a liar; but never doubt I love.", "William Shakespeare, Hamlet"),
            story = "Aphrodite, the Romans' Venus, rose fully grown from the foam of the sea and stepped ashore on Cyprus, and wherever she walked flowers grew. She was the goddess of love, beauty and desire, and even the gods could not resist her. In India the planet is Shukra, the brilliant teacher of the asuras, who alone knew the secret of bringing the dead back to life. Love and beauty, and a strange power over life itself.",
            sky = "Venus is the brightest object in the night sky after the Moon, so bright it can cast shadows. It is the morning star and the evening star, once thought to be two different bodies. Every eight years its meetings with the Sun trace a near-perfect five-pointed figure around the zodiac. Beneath its clouds it is the hottest planet, hotter than Mercury.",
            astrology = "Venus is love, attraction, pleasure, beauty, art, money and what you value. It rules Taurus and Libra and is exalted in Pisces. In Vedic astrology Shukra governs marriage, comforts, luxury and the arts. A happy Venus brings charm and ease in love; a strained one can bring the wrong attractions or trouble with spending.",
            chart = "Your Venus's sign shows how you love and what you find beautiful: loyal and sensual in Taurus, free and flirtatious in Gemini, devoted in Cancer. Its house shows where you find pleasure and where money and love tend to flow. In compatibility, one person's Venus touching the other's Mars or Moon is one of the classic signs of attraction.",
            related = listOf("sign_taurus", "sign_libra", "planet_mars", "house_7"),
            plate = "libra",
        ),
        planet(
            "mars", "Mars", "How you act · Rules Aries and Scorpio",
            Quote("Cowards die many times before their deaths; the valiant never taste of death but once.", "William Shakespeare, Julius Caesar"),
            story = "Ares to the Greeks, Mars to the Romans: the god of war, of courage, of blood up and swords out. The Romans honoured him above all except Jupiter, and named the month of March, when campaigns began, after him; he was said to be the father of Romulus and Remus, the founders of Rome. In India the planet is Mangala, son of the Earth goddess Bhumi, a red warrior with four arms. Its two moons are named Phobos and Deimos: fear and dread.",
            sky = "Mars is red because its surface is covered in iron oxide, the same as rust. It has the tallest volcano in the solar system, Olympus Mons, about two and a half times the height of Everest. It circles the Sun every 687 days, and about every two years it turns retrograde as Earth overtakes it, when it shines brightest.",
            astrology = "Mars is drive, desire, anger, courage, competition and the body in action. It rules Aries and Scorpio and is exalted in Capricorn. In Vedic astrology Mangala governs drive, land and property, brothers and conflict, and its placement is checked closely for marriage, as Manglik dosha. A strong Mars gets things done; a strained one picks fights.",
            chart = "Your Mars's sign shows how you go after what you want and how you get angry: head-on in Aries, slow and unstoppable in Taurus, with words in Gemini. Its house shows where you push hardest. In love Mars is desire; how two people's Mars and Venus meet says a lot about their chemistry.",
            related = listOf("sign_aries", "sign_scorpio", "planet_venus", "angle_square"),
            plate = "aries",
        ),
        planet(
            "jupiter", "Jupiter", "Where you grow · Rules Sagittarius and Pisces",
            Quote("Watch the stars in their courses as though you ran with them.", "Marcus Aurelius, Meditations"),
            story = "Zeus, Jupiter to the Romans, was king of the gods, lord of the sky and thunder, who kept the order of the world and judged between gods and people. In India the planet is Brihaspati, the guru of the gods, their priest and teacher, so revered that Thursday, Guruvar, is his day. Both are figures of wisdom, generosity and rightful authority: the one who blesses, teaches and expands.",
            sky = "Jupiter is the largest planet, more than twice the mass of all the others combined; its Great Red Spot is a storm bigger than Earth that has raged for centuries. It takes about twelve years to circle the Sun, so it spends roughly a year in each sign, which is why a year's horoscope so often begins with where Jupiter is.",
            astrology = "Jupiter is growth, luck, faith, wisdom, teachers, travel, generosity and plenty. It rules Sagittarius and Pisces and is exalted in Cancer. In Vedic astrology Guru is the great benefic: children, knowledge, dharma and good fortune. Where Jupiter goes, things expand, including, sometimes, waistlines and spending.",
            chart = "Your Jupiter's house shows where life is most generous to you and where you are most generous in return. Each time Jupiter returns to where it was at your birth, about every twelve years, at 12, 24, 36 and so on, a new chapter of growth tends to open. When Jupiter passes over your Sun or Moon, doors open.",
            related = listOf("sign_sagittarius", "sign_pisces", "house_9", "planet_saturn"),
            plate = "sagittarius",
        ),
        planet(
            "saturn", "Saturn", "Where you're tested · Rules Capricorn and Aquarius",
            Quote("Karmanye vadhikaraste ma phaleshu kadachana. Your right is to the work alone, never to its fruits.", "Bhagavad Gita 2.47"),
            story = "The Greeks' Kronos was the titan of time who swallowed his children so none could overthrow him; the Romans' Saturn was gentler, a god of farming whose festival, the Saturnalia, turned the world upside down every December. In India Shani is the son of the Sun and his wife Chhaya, the shadow. His gaze is feared because it brings each person the results of their own actions. He walks slowly, with a limp, which is why he is called Shanaishchara, the slow mover.",
            sky = "Saturn, with its rings of ice, is the most distant planet easily seen with the naked eye, and for most of history it marked the edge of the known solar system. It takes about 29 and a half years to circle the Sun, spending around two and a half years in each sign.",
            astrology = "Saturn is time, discipline, responsibility, limits, fear, maturity and the rewards of patience. It rules Capricorn and Aquarius and is exalted in Libra. In Vedic astrology Shani is the great teacher of karma; his seven-and-a-half-year passage over the Moon, Sade Sati, is one of the most watched periods of life. Saturn is hard, fair and slow, and what he builds lasts.",
            chart = "Your Saturn's house shows where you feel tested, late or not good enough, and where, with years of effort, you become an authority. Around ages 29 and 58 Saturn returns to its birth position, the Saturn return, a well-known time of growing up, ending what is not working and committing to what is.",
            related = listOf("sign_capricorn", "sign_aquarius", "house_10", "planet_jupiter"),
            plate = "capricorn",
        ),
        planet(
            "uranus", "Uranus", "Where you break free · Rules Aquarius",
            Quote("Till rising and gliding out I wander'd off by myself, in the mystical moist night-air, and from time to time, look'd up in perfect silence at the stars.", "Walt Whitman, When I Heard the Learn'd Astronomer, 1865"),
            story = "Uranus was the first planet ever discovered. On 13 March 1781 William Herschel, a musician turned astronomer, saw through his homemade telescope in Bath a small disc that moved. It doubled the size of the known solar system overnight. It was named for Ouranos, the primordial god of the sky, father of Kronos. For astrologers, a planet found by surprise, in an age of revolutions in America and France, became the planet of sudden change.",
            sky = "Uranus is an ice giant that spins on its side, tipped over at 98 degrees, so each pole has 42 years of day and then 42 years of night. It takes 84 years to circle the Sun, about seven years in each sign, so whole generations share its sign.",
            astrology = "Uranus is freedom, rebellion, invention, shock, awakening and the future. It is the modern co-ruler of Aquarius. Because it moves slowly, its sign speaks for a generation, while its house in your chart is personal: the part of life where you need to do things your own way and where change comes suddenly.",
            chart = "Your Uranus's house shows where you are unconventional and restless. Around age 42 Uranus stands opposite its birth position, a time many people recognise as a mid-life awakening, when the life you built is shaken to see what is truly yours.",
            related = listOf("sign_aquarius", "house_11", "planet_saturn", "planet_neptune"),
            plate = "aquarius",
        ),
        planet(
            "neptune", "Neptune", "What you dream · Rules Pisces",
            Quote("We are such stuff as dreams are made on, and our little life is rounded with a sleep.", "William Shakespeare, The Tempest"),
            story = "Neptune was found by mathematics before it was ever seen. Uranus was wandering from its predicted path, and in 1846 the French mathematician Urbain Le Verrier calculated where an unseen planet must be pulling it from. He sent his prediction to Johann Galle in Berlin, who found Neptune that same night, within a degree of where the numbers said. It was named for the Roman god of the sea, the god of everything deep, vast and hidden.",
            sky = "Neptune is a deep blue ice giant with the fastest winds in the solar system, over 2,000 kilometres an hour. It takes 165 years to circle the Sun, so since its discovery it has made just one full orbit, completed in 2011. It spends about fourteen years in each sign.",
            astrology = "Neptune is dreams, imagination, compassion, music, faith, illusion and escape. It is the modern co-ruler of Pisces. Where Neptune falls, the edges blur: it can bring inspiration and spiritual feeling, or confusion and self-deception. It asks for faith without losing sight of the facts.",
            chart = "Your Neptune's house shows where you are most idealistic and most easily fooled, where you feel things you cannot explain and long for something perfect. Artists, healers and dreamers often have Neptune strongly placed.",
            related = listOf("sign_pisces", "house_12", "planet_uranus", "planet_pluto"),
            plate = "pisces",
        ),
        planet(
            "pluto", "Pluto", "What transforms you · Rules Scorpio",
            Quote("You could not step twice into the same river.", "Heraclitus, as quoted by Plato in the Cratylus"),
            story = "Pluto was found in 1930 by Clyde Tombaugh, a 24-year-old farm boy from Kansas, comparing photographs of the sky night after night at Lowell Observatory. The name was suggested by an eleven-year-old schoolgirl in Oxford, Venetia Burney: Pluto, Roman god of the underworld, who rules the dead and the riches buried in the ground. In 2006 astronomers reclassified it as a dwarf planet, but astrologers still read it as a powerful force.",
            sky = "Pluto is smaller than our Moon, with a heart-shaped plain of nitrogen ice photographed by the New Horizons spacecraft in 2015. Its orbit is so stretched that it spends between about twelve and thirty years in a sign, and takes 248 years to circle the Sun.",
            astrology = "Pluto is power, intensity, obsession, death and rebirth: the force that breaks something down so something truer can grow. It is the modern co-ruler of Scorpio. Its sign marks a generation; its house in your chart shows where you go through deep, irreversible change.",
            chart = "Your Pluto's house shows where you feel things most intensely and where life asks you, more than once, to let go completely and start again. When Pluto passes over a personal planet, the change it brings is slow and total; people often say afterwards that they became a different person.",
            related = listOf("sign_scorpio", "house_8", "planet_mars", "planet_neptune"),
            plate = "scorpio",
        ),
    )
}
