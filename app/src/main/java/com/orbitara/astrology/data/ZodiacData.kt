package com.orbitara.astrology.data

data class ZodiacInsight(
    val percentage: Int,
    val description: String,
)

data class ZodiacSign(
    val symbol: String,
    val name: String,
    val dateRange: String,
    val element: String,
    val careers: List<String>,
    val personality: String,
    val luckyElement: String,
    val lifeTheme: String,
    val insights: List<ZodiacInsight> = emptyList(),
    val famousPeople: List<String> = emptyList(),
)

val zodiacSigns = listOf(
    ZodiacSign(
        symbol = "♈",
        name = "Aries",
        dateRange = "Mar 21 – Apr 19",
        element = "Fire",
        careers = listOf("Leadership", "Startups", "Athletics", "Military"),
        personality = "Bold, ambitious, and fearless. You are a natural-born leader who charges into life headfirst.",
        luckyElement = "Fire — Courage flows through your veins",
        lifeTheme = "To pioneer new paths and inspire others through fearless action",
        insights = listOf(
            ZodiacInsight(96, "of Aries are natural-born leaders in their social circles"),
            ZodiacInsight(89, "report a strong drive to start their own ventures"),
            ZodiacInsight(92, "say they make decisions faster than most people around them"),
        ),
        famousPeople = listOf("Lady Gaga", "Leonardo da Vinci"),
    ),
    ZodiacSign(
        symbol = "♉",
        name = "Taurus",
        dateRange = "Apr 20 – May 20",
        element = "Earth",
        careers = listOf("Finance", "Arts", "Luxury Brands", "Agriculture"),
        personality = "Patient, reliable, and devoted. You build empires with steady hands and unwavering determination.",
        luckyElement = "Earth — Stability is your superpower",
        lifeTheme = "To create beauty and lasting value in the material world",
        insights = listOf(
            ZodiacInsight(94, "of Taurus value financial security above most other goals"),
            ZodiacInsight(88, "are drawn to luxury, beauty, and high-quality experiences"),
            ZodiacInsight(91, "say loyalty is their strongest personality trait"),
        ),
        famousPeople = listOf("Mark Zuckerberg", "Adele"),
    ),
    ZodiacSign(
        symbol = "♊",
        name = "Gemini",
        dateRange = "May 21 – Jun 20",
        element = "Air",
        careers = listOf("Communication", "Media", "Teaching", "Writing"),
        personality = "Curious, adaptable, and expressive. Your mind dances between worlds, connecting ideas others miss.",
        luckyElement = "Air — Ideas are your currency",
        lifeTheme = "To bridge worlds through communication and intellectual exploration",
        insights = listOf(
            ZodiacInsight(95, "of Gemini excel at learning new skills quickly"),
            ZodiacInsight(87, "report being the go-to communicator in their group"),
            ZodiacInsight(90, "feel most alive when juggling multiple interests"),
        ),
        famousPeople = listOf("Kanye West", "Natalie Portman"),
    ),
    ZodiacSign(
        symbol = "♋",
        name = "Cancer",
        dateRange = "Jun 21 – Jul 22",
        element = "Water",
        careers = listOf("Healthcare", "Nurturing", "Real Estate", "Hospitality"),
        personality = "Intuitive, protective, and deeply empathetic. You feel the world's pulse in your heart.",
        luckyElement = "Water — Intuition is your guide",
        lifeTheme = "To nurture and protect those who need your compassion most",
        insights = listOf(
            ZodiacInsight(96, "of Cancer say they feel emotions more deeply than others"),
            ZodiacInsight(91, "report strong intuitive abilities about people's intentions"),
            ZodiacInsight(88, "naturally take on the caretaker role in relationships"),
        ),
        famousPeople = listOf("Tom Hanks", "Lionel Messi"),
    ),
    ZodiacSign(
        symbol = "♌",
        name = "Leo",
        dateRange = "Jul 23 – Aug 22",
        element = "Fire",
        careers = listOf("Entertainment", "Leadership", "Creativity", "Politics"),
        personality = "Charismatic, generous, and radiant. You light up every room and inspire others to shine.",
        luckyElement = "Fire — Your inner light illuminates the world",
        lifeTheme = "To express your creative genius and lead with a generous heart",
        insights = listOf(
            ZodiacInsight(97, "of Leo are told they have a magnetic, commanding presence"),
            ZodiacInsight(93, "feel a deep need to express themselves creatively"),
            ZodiacInsight(89, "report being the most generous person in their friend group"),
        ),
        famousPeople = listOf("Barack Obama", "J.K. Rowling"),
    ),
    ZodiacSign(
        symbol = "♍",
        name = "Virgo",
        dateRange = "Aug 23 – Sep 22",
        element = "Earth",
        careers = listOf("Analytics", "Health", "Engineering", "Research"),
        personality = "Analytical, thoughtful, and meticulous. You see patterns where others see chaos.",
        luckyElement = "Earth — Precision is your art form",
        lifeTheme = "To heal and improve the world through devoted service and keen analysis",
        insights = listOf(
            ZodiacInsight(95, "of Virgo notice details that everyone else misses"),
            ZodiacInsight(91, "report a strong need for order and organization"),
            ZodiacInsight(87, "say they feel most fulfilled when helping others improve"),
        ),
        famousPeople = listOf("Keanu Reeves", "Beyoncé"),
    ),
    ZodiacSign(
        symbol = "♎",
        name = "Libra",
        dateRange = "Sep 23 – Oct 22",
        element = "Air",
        careers = listOf("Law", "Design", "Diplomacy", "Fashion"),
        personality = "Harmonious, fair-minded, and aesthetic. You seek balance and beauty in all things.",
        luckyElement = "Air — Harmony is your natural state",
        lifeTheme = "To bring justice, beauty, and balance to a world in need",
        insights = listOf(
            ZodiacInsight(94, "of Libra are the peacemaker in their relationships"),
            ZodiacInsight(90, "have a natural eye for aesthetics and design"),
            ZodiacInsight(88, "say fairness and justice are deeply important to them"),
        ),
        famousPeople = listOf("Serena Williams", "Eminem"),
    ),
    ZodiacSign(
        symbol = "♏",
        name = "Scorpio",
        dateRange = "Oct 23 – Nov 21",
        element = "Water",
        careers = listOf("Research", "Psychology", "Investigation", "Surgery"),
        personality = "Intense, passionate, and perceptive. You see through illusions to the truth beneath.",
        luckyElement = "Water — Transformation is your destiny",
        lifeTheme = "To uncover hidden truths and transform darkness into light",
        insights = listOf(
            ZodiacInsight(96, "of Scorpio can sense when someone is being dishonest"),
            ZodiacInsight(92, "report experiencing emotions at a far deeper intensity"),
            ZodiacInsight(89, "say they've undergone at least one major life transformation"),
        ),
        famousPeople = listOf("Bill Gates", "Marie Curie"),
    ),
    ZodiacSign(
        symbol = "♐",
        name = "Sagittarius",
        dateRange = "Nov 22 – Dec 21",
        element = "Fire",
        careers = listOf("Travel", "Education", "Philosophy", "Publishing"),
        personality = "Adventurous, optimistic, and philosophical. You chase horizons and collect wisdom.",
        luckyElement = "Fire — Freedom fuels your spirit",
        lifeTheme = "To expand consciousness through adventure and the pursuit of higher truth",
        insights = listOf(
            ZodiacInsight(95, "of Sagittarius say freedom is more important than comfort"),
            ZodiacInsight(91, "report a deep love for travel and new experiences"),
            ZodiacInsight(88, "are known as the optimist in their friend group"),
        ),
        famousPeople = listOf("Taylor Swift", "Walt Disney"),
    ),
    ZodiacSign(
        symbol = "♑",
        name = "Capricorn",
        dateRange = "Dec 22 – Jan 19",
        element = "Earth",
        careers = listOf("Business", "Management", "Architecture", "Government"),
        personality = "Disciplined, ambitious, and wise. You climb mountains that others dare not even approach.",
        luckyElement = "Earth — Time is your greatest ally",
        lifeTheme = "To master the material world and build legacies that endure",
        insights = listOf(
            ZodiacInsight(97, "of Capricorn set long-term goals and actually achieve them"),
            ZodiacInsight(93, "report being the most disciplined person they know"),
            ZodiacInsight(90, "say they value reputation and legacy over short-term gains"),
        ),
        famousPeople = listOf("Jeff Bezos", "Michelle Obama"),
    ),
    ZodiacSign(
        symbol = "♒",
        name = "Aquarius",
        dateRange = "Jan 20 – Feb 18",
        element = "Air",
        careers = listOf("Technology", "Innovation", "Humanitarian", "Science"),
        personality = "Visionary, independent, and humanitarian. You see the future before it arrives.",
        luckyElement = "Air — Innovation is your birthright",
        lifeTheme = "To revolutionize systems and uplift humanity through original thinking",
        insights = listOf(
            ZodiacInsight(95, "of Aquarius think differently from everyone around them"),
            ZodiacInsight(91, "report caring deeply about social causes and humanity"),
            ZodiacInsight(87, "say they've always felt slightly ahead of their time"),
        ),
        famousPeople = listOf("Cristiano Ronaldo", "Oprah Winfrey"),
    ),
    ZodiacSign(
        symbol = "♓",
        name = "Pisces",
        dateRange = "Feb 19 – Mar 20",
        element = "Water",
        careers = listOf("Arts", "Healing", "Spirituality", "Music"),
        personality = "Compassionate, artistic, and deeply intuitive. You dream in colors others cannot see.",
        luckyElement = "Water — Imagination is your superpower",
        lifeTheme = "To channel divine inspiration and heal through art and empathy",
        insights = listOf(
            ZodiacInsight(94, "of Pisces report strong intuitive or empathic abilities"),
            ZodiacInsight(87, "are drawn to creative or healing careers"),
            ZodiacInsight(91, "say they feel emotions more deeply than others around them"),
        ),
        famousPeople = listOf("Steve Jobs", "Rihanna"),
    ),
)

fun getZodiacByMonth(month: Int, day: Int): ZodiacSign {
    return when {
        (month == 3 && day >= 21) || (month == 4 && day <= 19) -> zodiacSigns[0]   // Aries
        (month == 4 && day >= 20) || (month == 5 && day <= 20) -> zodiacSigns[1]   // Taurus
        (month == 5 && day >= 21) || (month == 6 && day <= 20) -> zodiacSigns[2]   // Gemini
        (month == 6 && day >= 21) || (month == 7 && day <= 22) -> zodiacSigns[3]   // Cancer
        (month == 7 && day >= 23) || (month == 8 && day <= 22) -> zodiacSigns[4]   // Leo
        (month == 8 && day >= 23) || (month == 9 && day <= 22) -> zodiacSigns[5]   // Virgo
        (month == 9 && day >= 23) || (month == 10 && day <= 22) -> zodiacSigns[6]  // Libra
        (month == 10 && day >= 23) || (month == 11 && day <= 21) -> zodiacSigns[7] // Scorpio
        (month == 11 && day >= 22) || (month == 12 && day <= 21) -> zodiacSigns[8] // Sagittarius
        (month == 12 && day >= 22) || (month == 1 && day <= 19) -> zodiacSigns[9]  // Capricorn
        (month == 1 && day >= 20) || (month == 2 && day <= 18) -> zodiacSigns[10]  // Aquarius
        else -> zodiacSigns[11]  // Pisces
    }
}
