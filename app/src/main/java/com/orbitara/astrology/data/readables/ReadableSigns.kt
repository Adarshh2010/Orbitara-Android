package com.orbitara.astrology.data.readables

import com.orbitara.astrology.data.readables.Readable.Kind
import com.orbitara.astrology.data.readables.Readable.Quote
import com.orbitara.astrology.data.readables.Readable.Section

/** The twelve signs: the story behind each figure, the stars themselves, and the sign in a life. */
internal object ReadableSigns {

    private fun sign(
        key: String, title: String, eyebrow: String, quote: Quote,
        story: String, sky: String, astrology: String, life: String, related: List<String>,
    ) = Readable(
        id = "sign_$key", kind = Kind.SIGN, title = title, eyebrow = eyebrow, quote = quote,
        sections = listOf(
            Section("The old story", story),
            Section("In the sky", sky),
            Section("In astrology", astrology),
            Section("In a life", life),
        ),
        related = related, plate = key,
    )

    val all = listOf(
        sign(
            "aries", "Aries, the Ram", "Fire · Cardinal · Ruled by Mars",
            Quote("Hitch your wagon to a star.", "Ralph Waldo Emerson, Society and Solitude, 1870"),
            story = "The Greeks said the Ram was the golden-fleeced animal sent to rescue two children, Phrixus and Helle, from a stepmother who wanted them dead. It flew them east over the sea. Helle slipped and fell into the strait that still carries her name, the Hellespont, but Phrixus reached Colchis safely. The fleece was hung in a grove of the war god, guarded by a dragon that never slept, until Jason and the Argonauts sailed to take it. The ram itself was lifted into the sky. It is a story about rescue, nerve and going first into the unknown, which is exactly what astrologers came to read in the sign.",
            sky = "Aries is a small, faint constellation; its brightest star is Hamal, from the Arabic for \"the lamb\". Two thousand years ago the Sun stood here at the spring equinox, which is why the zodiac still begins with Aries and why the equinox point is called the first point of Aries, even though precession has since carried it into Pisces.",
            astrology = "Aries is the first sign, cardinal fire: the start of spring and the start of everything. Its ruler is Mars, the planet of drive, and in the old body charts it rules the head. In Vedic astrology it is Mesha, also ruled by Mars, and the Sun is exalted here, at its strongest. The sign's nature is beginnings: courage, speed, honesty, a short fuse and a quick recovery.",
            life = "Strong Aries in a chart tends to show up as the person who starts the project, says the uncomfortable thing and moves before others have finished discussing it. Their gift is momentum; their challenge is the middle of things, when the excitement of starting has worn off and patience is needed. In love they chase and are chased honestly. Under stress they act, sometimes too fast. At their best they make other people braver.",
            related = listOf("planet_mars", "sign_libra", "house_1", "sign_leo"),
        ),
        sign(
            "taurus", "Taurus, the Bull", "Earth · Fixed · Ruled by Venus",
            Quote("Heaven is under our feet as well as over our heads.", "Henry David Thoreau, Walden, 1854"),
            story = "Zeus fell in love with Europa, a princess of Tyre, and took the form of a white bull so gentle and beautiful that she climbed onto its back while picking flowers by the shore. The bull walked into the sea and swam her to Crete, where she became queen and mother of kings; the continent of Europe is named after her. Older still, the Bull of Heaven appears in the Epic of Gilgamesh, sent by the goddess Ishtar. In both, the bull is power that looks calm until it moves.",
            sky = "Taurus holds two of the most famous star clusters in the sky: the Pleiades, the Seven Sisters, called Krittika in India, and the Hyades, which make the V of the bull's face. Its eye is Aldebaran, an orange giant whose name means \"the follower\", because it rises after the Pleiades.",
            astrology = "Taurus is fixed earth, the middle of spring, when the fields are planted and growth is steady. Its ruler is Venus, in her earthy role as pleasure, comfort and value, and it rules the throat and neck. In Vedic astrology it is Vrishabha, and the Moon is exalted here. The sign's nature is patience, loyalty, the senses and the long view of money and love.",
            life = "Strong Taurus shows up as someone you can rely on: the friend who has been there for twenty years, the one who saves, plants, cooks and builds. They care about quality and are rarely in a hurry. Their gift is staying power; their challenge is change, which they resist until it is undeniable. In love they are physical, faithful and slow to begin. Under stress they dig in. At their best they make a home of wherever they are.",
            related = listOf("planet_venus", "sign_scorpio", "house_2", "sign_virgo"),
        ),
        sign(
            "gemini", "Gemini, the Twins", "Air · Mutable · Ruled by Mercury",
            Quote("There are more things in heaven and earth, Horatio, than are dreamt of in your philosophy.", "William Shakespeare, Hamlet"),
            story = "Castor and Pollux were twin brothers with different fathers: Castor was mortal, Pollux the son of Zeus and immortal. They sailed with the Argonauts and were inseparable. When Castor was killed, Pollux begged his father to let him share his immortality, so the two now spend alternate days among the gods and in the underworld, always together. Sailors prayed to them for calm seas. The myth holds the whole sign: two sides of one person, a bond made of conversation and the need to be in two places at once.",
            sky = "The constellation's two bright stars, Castor and Pollux, sit side by side like two heads on a pillow. Pollux, the brighter, is an orange giant with a planet of its own. Gemini is home to the Geminid meteor shower every December, one of the richest of the year.",
            astrology = "Gemini is mutable air, the end of spring, when everything is in bloom and moving. Its ruler is Mercury, the messenger, and it rules the hands, arms and lungs. In Vedic astrology it is Mithuna, the couple. The sign's nature is curiosity, words, wit, siblings, neighbours and short trips: the mind in motion.",
            life = "Strong Gemini shows up as the person who knows a little about everything, talks to everyone and has three projects open at once. They learn fast and get bored faster. Their gift is connection: of people, ideas and facts nobody else had put together. Their challenge is depth and follow-through. In love they need to be entertained and listened to in equal measure. Under stress they overthink. At their best they make the world feel interesting.",
            related = listOf("planet_mercury", "sign_sagittarius", "house_3", "sign_aquarius"),
        ),
        sign(
            "cancer", "Cancer, the Crab", "Water · Cardinal · Ruled by the Moon",
            Quote("Home is the sailor, home from sea, and the hunter home from the hill.", "Robert Louis Stevenson, Requiem, 1887"),
            story = "When Heracles fought the many-headed Hydra in the swamps of Lerna, the goddess Hera, who hated him, sent a giant crab to nip at his feet. He crushed it with one step. Hera, moved by its loyalty, set it among the stars. A small, faithful creature that took on a hero for the one it served: astrologers have read Cancer ever since as the sign that protects, with a hard shell over a soft heart, and that moves sideways rather than straight at a problem.",
            sky = "Cancer is the faintest of the zodiac constellations, but at its centre is the Beehive Cluster, Praesepe, a soft glow of about a thousand stars visible to the naked eye on a dark night. Two thousand years ago the Sun stood here at the June solstice, which is why the northern tropic is still called the Tropic of Cancer.",
            astrology = "Cancer is cardinal water, the start of summer and the longest day. Its ruler is the Moon, and it rules the chest and stomach. In Vedic astrology it is Karka, and Jupiter is exalted here. The sign's nature is home, family, mothers, memory, food, safety and feeling: the instinct to protect what is ours.",
            life = "Strong Cancer shows up as the person who remembers birthdays, keeps old photographs and checks that everyone has eaten. They read moods instantly and take things to heart. Their gift is care; their challenge is letting go of the past and of hurt. In love they are devoted and need to feel safe before they open. Under stress they withdraw into their shell. At their best they make people feel at home anywhere.",
            related = listOf("planet_moon", "sign_capricorn", "house_4", "sign_pisces"),
        ),
        sign(
            "leo", "Leo, the Lion", "Fire · Fixed · Ruled by the Sun",
            Quote("Some are born great, some achieve greatness, and some have greatness thrust upon 'em.", "William Shakespeare, Twelfth Night"),
            story = "The Nemean lion was a beast whose golden hide no weapon could pierce. Killing it was the first of the twelve labours of Heracles: when his arrows bounced off, he wrestled it with his bare hands, then skinned it with its own claw and wore the pelt as armour for the rest of his life. Zeus placed the lion in the sky in its honour. In Egypt the Sun's height of summer coincided with the Nile's flood, and lion-headed fountains were built to celebrate it. Leo is courage worn openly, and the heart that goes with it.",
            sky = "Leo is one of the few constellations that looks like its name: the backwards question mark called the Sickle is the lion's mane, ending in Regulus, \"the little king\", one of the four royal stars of Persia. The Leonid meteor shower radiates from here every November.",
            astrology = "Leo is fixed fire, the height of summer. Its ruler is the Sun, and it rules the heart and spine. In Vedic astrology it is Simha. The sign's nature is warmth, pride, generosity, creativity, play, children and the need to be seen and appreciated for who you are.",
            life = "Strong Leo shows up as the person who lights up a room, organises the celebration and defends their people fiercely. They are generous with praise and need some back. Their gift is warmth and courage; their challenge is pride, and the hurt they hide when they feel overlooked. In love they are loyal, romantic and expressive. Under stress they perform confidence they do not feel. At their best they make everyone around them feel more alive.",
            related = listOf("planet_sun", "sign_aquarius", "house_5", "sign_aries"),
        ),
        sign(
            "virgo", "Virgo, the Maiden", "Earth · Mutable · Ruled by Mercury",
            Quote("Waste no more time talking about what a good person should be. Be one.", "Marcus Aurelius, Meditations"),
            story = "The Maiden has many names. To the Greeks she was Astraea, goddess of justice, the last of the immortals to live among people; when the age of gold gave way to the age of iron and humans grew cruel, she left the earth and became these stars. To others she was Demeter or her daughter Persephone, holding a sheaf of wheat, the harvest goddess whose grief brings winter. In every version she is careful, pure of purpose and in service of something larger than herself.",
            sky = "Virgo is the largest zodiac constellation. In her hand is Spica, from the Latin for \"ear of grain\", a blue-white star that ancient astronomers used to measure the slow drift of the equinoxes. In Indian astronomy Spica is Chitra, \"the bright one\", the star the Vedic zodiac is anchored to: in the Lahiri system it sits exactly at the start of Libra.",
            astrology = "Virgo is mutable earth, the end of summer and the harvest. Its ruler is Mercury, here in its practical role, and it rules digestion and the nervous system. In Vedic astrology it is Kanya, and Mercury is both ruler and exalted here. The sign's nature is skill, health, service, routine, detail and the quiet satisfaction of a job done well.",
            life = "Strong Virgo shows up as the person who notices the error, fixes the system and remembers what everyone is allergic to. They show love by being useful. Their gift is competence; their challenge is perfectionism and the worry that comes with it, especially about themselves. In love they are attentive and slow to say it out loud. Under stress they clean, plan and criticise. At their best they make life run better for everyone.",
            related = listOf("planet_mercury", "sign_pisces", "house_6", "sign_taurus"),
        ),
        sign(
            "libra", "Libra, the Scales", "Air · Cardinal · Ruled by Venus",
            Quote("Beauty is truth, truth beauty, that is all ye know on earth, and all ye need to know.", "John Keats, Ode on a Grecian Urn, 1819"),
            story = "Libra is the only sign of the zodiac that is an object rather than a creature. For a long time it was not a sign of its own at all: the Greeks saw its stars as the claws of the Scorpion. The Romans gave it the scales, perhaps of Astraea, the justice goddess next door in Virgo, and its brightest stars still carry Arabic names meaning \"the southern claw\" and \"the northern claw\". It is fitting that the sign of fairness was made by weighing one story against another.",
            sky = "Libra's two main stars, Zubenelgenubi and Zubeneschamali, mark the pans of the scale. Two thousand years ago the Sun stood here at the autumn equinox, when day and night are equal everywhere on Earth: the balance in the sky that gave the sign its meaning.",
            astrology = "Libra is cardinal air, the start of autumn and the equinox. Its ruler is Venus, in her social role as harmony, beauty and partnership, and it rules the kidneys and lower back. In Vedic astrology it is Tula, the balance, and Saturn is exalted here, the planet of justice in the sign of fairness. The sign's nature is relationships, diplomacy, taste and the search for balance.",
            life = "Strong Libra shows up as the person who sees both sides, keeps the peace and notices when a room is beautiful or ugly. They are charming, fair and often find it hard to choose. Their gift is grace and partnership; their challenge is saying what they want when it might upset someone. In love they are romantic and need a true partner. Under stress they please. At their best they bring people together.",
            related = listOf("planet_venus", "sign_aries", "house_7", "sign_gemini"),
        ),
        sign(
            "scorpio", "Scorpio, the Scorpion", "Water · Fixed · Ruled by Mars and Pluto",
            Quote("Your pain is the breaking of the shell that encloses your understanding.", "Kahlil Gibran, The Prophet, 1923"),
            story = "Orion, the great hunter, boasted that he would kill every animal on Earth. The Earth goddess sent a scorpion to stop him, and its sting killed him. Both were placed in the sky, on opposite sides, so that they never meet: as Scorpius rises in the east, Orion sets in the west, still running from it. In Egypt and Mesopotamia the scorpion guarded doorways to the underworld. Scorpio has always been the sign of what lies under the surface, and of transformation through loss.",
            sky = "Scorpius is one of the few constellations that really looks like its creature, a long curving tail with a sting. At its heart glows Antares, a red supergiant so large it would swallow the orbit of Mars; its name means \"rival of Mars\" for its colour. In India it is Jyeshtha, \"the eldest\".",
            astrology = "Scorpio is fixed water, the middle of autumn, when the leaves fall and life goes underground. Its traditional ruler is Mars, its modern co-ruler Pluto, and it rules the reproductive organs. In Vedic astrology it is Vrishchika, ruled by Mars. The sign's nature is intensity, intimacy, secrets, shared money, endings and rebirth.",
            life = "Strong Scorpio shows up as the person who sees through people, keeps confidences and never does anything halfway. They are loyal to the end and slow to forgive. Their gift is depth and the courage to face what others avoid; their challenge is trust, control and old wounds. In love they want all or nothing. Under stress they go silent. At their best they help others through their darkest hours.",
            related = listOf("planet_pluto", "planet_mars", "sign_taurus", "house_8"),
        ),
        sign(
            "sagittarius", "Sagittarius, the Archer", "Fire · Mutable · Ruled by Jupiter",
            Quote("If one advances confidently in the direction of his dreams, and endeavors to live the life which he has imagined, he will meet with a success unexpected in common hours.", "Henry David Thoreau, Walden, 1854"),
            story = "The Archer is a centaur, half human and half horse. Many say he is Chiron, the wisest of the centaurs, who taught medicine, music and archery to heroes including Achilles and Asclepius. Wounded by a poisoned arrow that could not kill him, he gave up his immortality to end his pain and was placed among the stars. His arrow is aimed at Antares, the heart of the Scorpion next door. Sagittarius is the teacher, the traveller and the seeker, always aiming at something beyond the horizon.",
            sky = "Look towards Sagittarius and you are looking at the centre of our galaxy: the Milky Way is at its thickest and brightest here. Its brightest stars form an asterism shaped like a teapot, with the Milky Way rising from its spout like steam.",
            astrology = "Sagittarius is mutable fire, the end of autumn. Its ruler is Jupiter, the planet of growth and belief, and it rules the hips and thighs. In Vedic astrology it is Dhanu, the bow. The sign's nature is travel, higher learning, philosophy, faith, honesty, humour and the hunger for meaning and freedom.",
            life = "Strong Sagittarius shows up as the person who has been everywhere or wants to, quotes philosophers and tells the truth with a laugh. They are optimistic, restless and generous. Their gift is vision and faith in life; their challenge is commitment, tact and the details. In love they need a partner in adventure. Under stress they run, literally or in their minds. At their best they make others believe something bigger is possible.",
            related = listOf("planet_jupiter", "sign_gemini", "house_9", "sign_aries"),
        ),
        sign(
            "capricorn", "Capricorn, the Sea-Goat", "Earth · Cardinal · Ruled by Saturn",
            Quote("To every thing there is a season, and a time to every purpose under the heaven.", "Ecclesiastes 3:1, King James Bible"),
            story = "Capricorn is a strange creature: a goat with the tail of a fish. One story says it is Pan, who when the monster Typhon attacked the gods leapt into the Nile to escape; the half of him in the water became a fish, the half above stayed a goat. Another says it is Amalthea, the goat who nursed the infant Zeus, whose broken horn became the horn of plenty. The image is older than both, going back to Babylon's god Enki. It is the climber who can also swim in deep water.",
            sky = "Capricornus is a faint triangle of stars. Two thousand years ago the Sun stood here at the December solstice, the shortest day in the north, which is why the southern tropic is still called the Tropic of Capricorn. From here the days begin, slowly, to grow longer.",
            astrology = "Capricorn is cardinal earth, the start of winter. Its ruler is Saturn, the planet of time and structure, and it rules the bones, knees and teeth. In Vedic astrology it is Makara, a sea creature, and Mars is exalted here. The sign's nature is ambition, duty, discipline, reputation, patience and the long climb to the top.",
            life = "Strong Capricorn shows up as the person who grew up early, works steadily and gets where they meant to go. They are reliable, dry-humoured and private about their feelings. Their gift is endurance and mastery; their challenge is rest, softness and asking for help. In love they are loyal and serious and show it through effort. Under stress they work harder. At their best they build things that last generations.",
            related = listOf("planet_saturn", "sign_cancer", "house_10", "sign_taurus"),
        ),
        sign(
            "aquarius", "Aquarius, the Water-Bearer", "Air · Fixed · Ruled by Saturn and Uranus",
            Quote("Where the mind is without fear and the head is held high; where knowledge is free.", "Rabindranath Tagore, Gitanjali, 1912"),
            story = "Ganymede was a Trojan prince so beautiful that Zeus sent his eagle to carry him up to Olympus, where he became cupbearer to the gods, pouring their drink of immortality. The eagle is in the sky too, as the constellation Aquila. Long before, the Babylonians called these stars the Great One, a figure pouring water from a jar, linked to the winter rains and floods. Aquarius is the one who pours out what they have been given for everyone: knowledge, water, ideas.",
            sky = "Aquarius is a wide, faint constellation in the part of the sky the ancients called the Sea, full of watery figures. The Eta Aquariid meteor shower, made of dust from Halley's Comet, radiates from here every May.",
            astrology = "Aquarius is fixed air, the middle of winter. Its traditional ruler is Saturn and its modern co-ruler Uranus, the planet of sudden change, and it rules the ankles and circulation. In Vedic astrology it is Kumbha, the water pot, ruled by Saturn. The sign's nature is friendship, community, ideals, originality, science and the future.",
            life = "Strong Aquarius shows up as the person who thinks differently, has friends from every walk of life and cares about fairness for everyone. They are independent and sometimes detached. Their gift is vision and principle; their challenge is intimacy, letting one person all the way in. In love they need a friend first. Under stress they go cool and logical. At their best they change things for the better.",
            related = listOf("planet_uranus", "planet_saturn", "sign_leo", "house_11"),
        ),
        sign(
            "pisces", "Pisces, the Fishes", "Water · Mutable · Ruled by Jupiter and Neptune",
            Quote("If you shed tears when you miss the sun, you also miss the stars.", "Rabindranath Tagore, Stray Birds, 1916"),
            story = "When the monster Typhon attacked the gods, Aphrodite and her son Eros escaped by turning into fish and diving into the Euphrates. So they would not lose each other in the water, they tied themselves together with a cord. In the sky the two fish swim in different directions, joined at their tails by a ribbon of stars. Pisces is the sign of love that holds on in deep water, and of being pulled two ways at once, towards the world and away from it.",
            sky = "Pisces is faint and sprawling. The star at the knot of the cord is Alrescha, Arabic for \"the cord\". Today the Sun stands in Pisces at the March equinox: precession has moved the start of spring from Aries into the Fishes, which is why people speak of the age of Pisces giving way to the age of Aquarius.",
            astrology = "Pisces is mutable water, the end of winter and the last sign of the zodiac, where everything dissolves before beginning again in Aries. Its traditional ruler is Jupiter and its modern co-ruler Neptune, and it rules the feet. In Vedic astrology it is Meena, and Venus is exalted here. The sign's nature is compassion, imagination, faith, art, dreams and letting go.",
            life = "Strong Pisces shows up as the person who feels everything, forgives quickly and lives half in a daydream. They are artistic, intuitive and kind. Their gift is empathy and imagination; their challenge is boundaries and staying grounded in practical life. In love they are devoted and romantic. Under stress they escape, into sleep, screens or fantasy. At their best they heal people just by listening.",
            related = listOf("planet_neptune", "planet_jupiter", "sign_virgo", "house_12"),
        ),
    )
}
