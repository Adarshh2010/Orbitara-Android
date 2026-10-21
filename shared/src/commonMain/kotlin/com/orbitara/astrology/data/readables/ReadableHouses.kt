package com.orbitara.astrology.data.readables

import com.orbitara.astrology.data.readables.Readable.Kind
import com.orbitara.astrology.data.readables.Readable.Quote
import com.orbitara.astrology.data.readables.Readable.Section

/**
 * The twelve houses. Medieval astrologers learned them by a Latin chant, Vita, Lucrum, Fratres,
 * Genitor, Nati, Valetudo, Uxor, Mors, Pietas, Regnum, Benefacta, Carcer; Indian astrology has its
 * own Sanskrit names. Both are given, with what each house holds in a modern life.
 */
internal object ReadableHouses {

    private val SIGNS = listOf(
        "aries", "taurus", "gemini", "cancer", "leo", "virgo",
        "libra", "scorpio", "sagittarius", "capricorn", "aquarius", "pisces",
    )
    private val RULERS = listOf(
        "mars", "venus", "mercury", "moon", "sun", "mercury",
        "venus", "pluto", "jupiter", "saturn", "uranus", "neptune",
    )

    /** What the slow planets' passage through each house tends to bring, the way transits are read. */
    private val PASSAGES = listOf(
        "When Jupiter crosses your 1st house, about once every twelve years, you tend to feel more confident and more visible; it is a classic year for a fresh start, a new look or a new direction. When Saturn crosses it, about every 29 years, life asks you to take yourself seriously: a more grown-up role, new responsibility, and sometimes a tiredness that tells you to slow down and rebuild.",
        "Jupiter here is traditionally a year of better income, a raise or a valuable purchase. Saturn here is a time to budget, clear debts and build savings slowly; money is rarely lost so much as made to work harder. Eclipses in this house often mark a change in how you earn, or in what you are willing to be paid.",
        "When Jupiter passes through, you write, learn and travel more, and often get on better with brothers and sisters; it is a good year for a course, a side project or a move across town. Saturn here can make communication heavy or a sibling need support, and rewards practice, study and saying less but meaning it.",
        "Jupiter here often brings a move to a bigger home, a family addition or a feeling of finally settling. Saturn here asks you to repair the foundations: a parent who needs care, a renovation, a decision about where you truly belong. Both make home the centre of the year.",
        "Jupiter here is one of the classic signs of romance, a pregnancy or a creative breakthrough, and of simply enjoying life more. Saturn here makes love serious: a relationship is tested or committed to, a hobby becomes real work, and children may bring new responsibility.",
        "Jupiter here often brings more work, a better job or an improvement in health. Saturn here asks for discipline: a stricter routine, the health check you have put off, a heavy workload that builds real skill. It is the best time to change a habit for good.",
        "Jupiter passing through the 7th house is the classic transit for marriage and partnership: commitments, contracts, a meeting that matters. Saturn here tests relationships, ending what is not working and making what is solid more serious; many people marry, or part, under it.",
        "Jupiter here can bring an inheritance, a partner's good fortune, a loan approved or a deep healing. Saturn here is a time of serious change: debts to settle, endings to accept, fears to face. People often come out of it stronger, and less afraid of what once frightened them.",
        "Jupiter here is perhaps its happiest passage: travel abroad, higher study, a teacher who changes you, a wider faith. Saturn here makes beliefs practical: a degree finished the hard way, a move abroad with plenty of paperwork, a philosophy tested by real life.",
        "Jupiter crossing the top of the chart often brings a promotion, public recognition or the career move people remember. Saturn here, about every 29 years, is the peak of a long effort: real authority if the groundwork was done, and a hard correction if it wasn't.",
        "Jupiter here is classically a year of gains: wishes coming true, helpful friends, income from past effort. Saturn here thins your circle down to the friends who matter and turns vague hopes into concrete plans with deadlines.",
        "Jupiter here is a quiet blessing: rest, retreat, help arriving from behind the scenes, and inner growth before a new cycle begins. Saturn here, at the end of its 29-year round, is a time to finish, let go and rest before starting again; it often feels like a long goodbye that makes room for what comes next.",
    )

    private fun ordinal(n: Int) = when (n) { 1 -> "1st"; 2 -> "2nd"; 3 -> "3rd"; else -> "${n}th" }

    private fun house(
        n: Int, name: String, latin: String, sanskrit: String, quote: Quote,
        names: String, holds: String, life: String, planets: String,
    ): Readable {
        val opposite = (n + 5) % 12 + 1
        val group = when (n) {
            1, 4, 7, 10 -> "Angular"
            2, 5, 8, 11 -> "Succedent"
            else -> "Cadent"
        }
        return Readable(
            id = "house_$n", kind = Kind.HOUSE, title = "The ${ordinal(n)} house, $name",
            eyebrow = "$latin · $sanskrit · $group",
            quote = quote,
            sections = listOf(
                Section("The old names", names),
                Section("What it holds", holds),
                Section("In a life", life),
                Section("Planets here", planets),
                Section("When planets pass through", PASSAGES[n - 1]),
            ),
            related = listOf("sign_${SIGNS[n - 1]}", "planet_${RULERS[n - 1]}", "house_$opposite", "house_${n % 12 + 1}"),
            plate = SIGNS[n - 1],
        )
    }

    val all = listOf(
        house(
            1, "the self", "Vita", "Tanu bhava", Quote("Know thyself.", "Inscription at the Temple of Apollo, Delphi"),
            names = "The Latin chant begins with Vita, life, because the 1st house is where you begin: the sign rising on the eastern horizon at the minute you were born. In India it is Tanu bhava, the house of the body. Both traditions treat it as the most personal point in the chart, which is why the rising sign changes every two hours and needs an accurate birth time.",
            holds = "Your body, your appearance, your temperament and the first impression you make; how you start things and how you meet the world. It is one of the four angular houses, the corners of the chart, and in Vedic astrology it is both a kendra and a trikona, a house of strength and of fortune.",
            life = "When people meet you, they meet your 1st house before they meet your Sun. It shapes the way you walk into a room, how you dress, how you react before you think, and often your build and face. Life events touching this house tend to be personal reinventions: a new look, a new name, a fresh start.",
            planets = "A planet in the 1st house colours your whole personality and is usually obvious to others: Mars here makes you direct and athletic, Venus charming, Saturn serious beyond your years, Jupiter warm and larger than life, the Moon sensitive and changeable.",
        ),
        house(
            2, "money and worth", "Lucrum", "Dhana bhava", Quote("For where your treasure is, there will your heart be also.", "Matthew 6:21, King James Bible"),
            names = "Lucrum means gain or profit; Dhana bhava means the house of wealth. In Vedic astrology this house also governs speech, the face, food and the family you are born into, so it is sometimes called Kutumba, the household.",
            holds = "Your money, possessions and income; what you value and how you value yourself; your voice and the way you speak; your early family and the food you grew up on.",
            life = "The 2nd house shows how you earn and keep money, and also how secure you feel in yourself, because the two are linked: people who feel unworthy often struggle to ask for what they are owed. A strong 2nd house is someone who builds steadily and knows their price.",
            planets = "Venus or Jupiter here is classically good for money; Saturn makes you careful and slow to build but solid in the end; Mars earns through effort and may spend fast; the Moon's income goes up and down. Mercury here can earn through words and trade.",
        ),
        house(
            3, "words and siblings", "Fratres", "Sahaja bhava", Quote("A word fitly spoken is like apples of gold in pictures of silver.", "Proverbs 25:11, King James Bible"),
            names = "Fratres means brothers; Sahaja bhava means the house of those born with you, your siblings. In India it is also the house of courage, Parakrama, because it shows the effort you make with your own hands.",
            holds = "Brothers and sisters, neighbours, cousins; communication, writing, messages, the phone; short trips and your daily surroundings; skills, hobbies and courage. It is an upachaya house, one of those that improve with age and effort.",
            life = "The 3rd house is the life of your neighbourhood and your group chat: who you talk to every day, how you write and text, how you learn. It shows the bond with siblings, and the boldness to try something by yourself.",
            planets = "Mercury here is at home: a quick writer and talker. Mars gives courage and sometimes sharp words, and is classically strong here. Saturn can mean a serious or distant sibling, or a slow but deep learner. Jupiter brings good fortune through communication and teaching.",
        ),
        house(
            4, "home and roots", "Genitor", "Sukha bhava", Quote("Be it ever so humble, there's no place like home.", "John Howard Payne, Home! Sweet Home!, 1823"),
            names = "Genitor means the parent; in India this is Sukha bhava, the house of happiness, and also Bandhu, the house of relatives. Both names point to the same place: where you come from, and the inner contentment that grows there.",
            holds = "Home, family, mother (in Vedic astrology), roots, ancestry, property, land and vehicles; your private self and emotional foundations; the end of life. It sits at the very bottom of the chart, the deepest point, an angular house.",
            life = "The 4th house is what you go back to at the end of the day, physically and emotionally. It shows the home you grew up in and the one you will make, how you feel about family, and whether you feel settled in yourself.",
            planets = "The Moon here is at home: a deep attachment to family. Venus makes a beautiful home; Jupiter a large or lucky one; Mars can mean conflict at home or a lot of activity there; Saturn early responsibility for family and a home earned slowly.",
        ),
        house(
            5, "love and joy", "Nati", "Putra bhava", Quote("Your children are not your children. They are the sons and daughters of Life's longing for itself.", "Kahlil Gibran, The Prophet, 1923"),
            names = "Nati means the children; Putra bhava, the house of offspring. In Vedic astrology it is a trikona, a house of fortune, and it also governs intelligence, learning and the merit carried from past lives, purva punya.",
            holds = "Children, romance, dating, pleasure, creativity, play, art, sport, speculation and luck; your intelligence and what you love to do for its own sake.",
            life = "The 5th house is everything you do for joy: the crush, the hobby, the game, the art, the child you raise or the project you pour yourself into. It shows how you flirt and fall in love before commitment, and how freely you let yourself enjoy life.",
            planets = "The Sun here loves to create and be admired; Venus is romantic and artistic; Jupiter is classically blessed for children and wisdom; Mars brings passion and competitiveness in love and sport; Saturn can mean caution in romance or responsibilities around children.",
        ),
        house(
            6, "work and health", "Valetudo", "Ari bhava", Quote("Whatsoever thy hand findeth to do, do it with thy might.", "Ecclesiastes 9:10, King James Bible"),
            names = "Valetudo means health; Ari or Ripu bhava means the house of enemies. Indian astrology counts it among the dusthanas, the difficult houses, but also among the upachayas that improve with effort: the problems found here are the ones you can overcome by work.",
            holds = "Daily work, routines, service, colleagues and employees; health, illness, diet and habits; pets; debts, competition, enemies and obstacles.",
            life = "The 6th house is your ordinary Tuesday: the job you do, the routine you keep, the way you look after your body, and the problems you solve one by one. It shows how you handle stress, criticism and rivals.",
            planets = "Mars, Saturn and Rahu are classically strong here, good at defeating obstacles and competitors. Mercury here is meticulous; Venus brings pleasant colleagues; the Moon makes health and mood closely linked. Many doctors, nurses and people in service have a strong 6th house.",
        ),
        house(
            7, "partners", "Uxor", "Kalatra bhava", Quote("Let there be spaces in your togetherness.", "Kahlil Gibran, The Prophet, 1923"),
            names = "Uxor means the wife; Kalatra or Yuvati bhava means the house of the spouse. It is the point setting in the west as you were born, exactly opposite the rising sign: the self in the 1st, the other in the 7th.",
            holds = "Marriage, committed partnerships, business partners, contracts and open enemies: anyone you deal with one to one. It is an angular house and one of the most read houses in Indian matchmaking.",
            life = "The 7th house shows what you look for in a partner and what you attract, often qualities you have not yet owned in yourself. It describes marriage, business partnerships and how you handle agreements and conflict face to face.",
            planets = "Venus here is classically good for marriage and charm; Jupiter brings a wise or fortunate partner; Saturn delays marriage but makes it lasting; Mars brings passion and arguments; the Sun a strong partner or a need to shine through partnership.",
        ),
        house(
            8, "intimacy and change", "Mors", "Ayu bhava", Quote("Set me as a seal upon thine heart, as a seal upon thine arm: for love is strong as death.", "Song of Solomon 8:6, King James Bible"),
            names = "Mors means death; Ayu bhava means the house of longevity, and it is also called Randhra, the opening. The old names are frightening, but the house is less about dying than about everything hidden, shared and transforming.",
            holds = "Intimacy and sex, shared money, inheritance, taxes, insurance, debts and other people's resources; secrets, research, the occult; crises, endings, rebirth and the length of life.",
            life = "The 8th house is what happens when two lives merge: shared bank accounts, physical closeness, trust and betrayal. It shows how you go through crisis and come out changed, and your interest in what is under the surface.",
            planets = "Scorpio's planets, Mars and Pluto, feel at home here: intense and probing. Jupiter can bring inheritance or protection in crisis; Saturn a long life with serious lessons; the Moon deep, private feelings. Psychologists, researchers and investigators often have a strong 8th house.",
        ),
        house(
            9, "meaning and travel", "Pietas", "Dharma bhava", Quote("To strive, to seek, to find, and not to yield.", "Alfred, Lord Tennyson, Ulysses, 1842"),
            names = "Pietas means devotion; Dharma or Bhagya bhava means the house of duty and of fortune. In Vedic astrology it is considered the most fortunate house of all, a trikona, the house of the father and the guru.",
            holds = "Higher education, philosophy, religion, law, long-distance travel and foreign countries; teachers, gurus and (in Vedic astrology) the father; publishing; luck and your sense of what life means.",
            life = "The 9th house is the part of you that wants to go further: the degree, the pilgrimage, the move abroad, the book that changes how you see things. It shows what you believe and who taught you to believe it.",
            planets = "Jupiter here is at home: wise, lucky, drawn to teaching or travel. The Sun brings strong principles and a strong father figure; Mercury a love of study; Venus love found abroad or through learning; Saturn faith earned the hard way.",
        ),
        house(
            10, "career and name", "Regnum", "Karma bhava", Quote("Lives of great men all remind us we can make our lives sublime, and, departing, leave behind us footprints on the sands of time.", "Henry Wadsworth Longfellow, A Psalm of Life, 1838"),
            names = "Regnum means the kingdom; Karma bhava means the house of action. It sits at the top of the chart, the Midheaven, the highest point the Sun reaches: the most public point in your life.",
            holds = "Career, vocation, status, reputation, achievements and public life; authority figures and bosses; in Western astrology often one of the parents. It is an angular house and an upachaya, rising with effort over time.",
            life = "The 10th house is what you are known for: your work, your title, your name in the world. It shows what kind of career fulfils you and how ambition and recognition play out over a lifetime.",
            planets = "The Sun and Mars are classically strong here: leadership and drive. Saturn builds a career slowly to real authority; Jupiter brings respect and opportunity; Venus success in art, beauty or diplomacy; the Moon a public career or one that changes often.",
        ),
        house(
            11, "friends and hopes", "Benefacta", "Labha bhava", Quote("And let your best be for your friend.", "Kahlil Gibran, The Prophet, 1923"),
            names = "Benefacta means good deeds or benefits; Labha bhava means the house of gains. Both see it as a fortunate house: what comes to you through others and through the long run of your efforts.",
            holds = "Friends, groups, networks, communities, social causes; hopes, wishes and long-term goals; income from work and gains of every kind; elder siblings in Vedic astrology.",
            life = "The 11th house is your circle and your future: the friends who open doors, the groups you belong to, the goals you are working towards. It shows whether your wishes come true and who helps them along.",
            planets = "Almost any planet is welcome here in Vedic astrology, which counts it as a house of gain. Jupiter brings generous friends; Saturn a few loyal, older ones; Venus social charm; Mars ambitious goals; Uranus unusual friends and sudden changes in direction.",
        ),
        house(
            12, "the hidden life", "Carcer", "Vyaya bhava", Quote("Be still, and know that I am God.", "Psalm 46:10, King James Bible"),
            names = "Carcer means prison; Vyaya bhava means the house of loss or expense. The last house is where things go out of sight: into sleep, into retreat, into faith, or simply away.",
            holds = "Sleep, dreams, solitude, rest, retreats, hospitals, ashrams and places of confinement; spending, losses and foreign lands; secrets, the unconscious, spiritual life and letting go. In Vedic astrology also moksha, liberation.",
            life = "The 12th house is the life no one else sees: what you do when you are alone, what you dream, what you give without being asked. It shows where you need quiet and how you recover, and the parts of yourself you have not yet met.",
            planets = "Venus is classically happy here: pleasures in private, generosity. Jupiter brings spiritual protection; Saturn a need for solitude; the Moon a rich dream life and a need to withdraw; Neptune deep sensitivity. Many artists, healers and people who live or work abroad have a strong 12th house.",
        ),
    )
}
