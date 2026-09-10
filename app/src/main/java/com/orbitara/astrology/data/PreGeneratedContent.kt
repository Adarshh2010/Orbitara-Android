package com.orbitara.astrology.data

import com.orbitara.astrology.R

object PreGeneratedContent {

    private val dailyGuidanceBySign = mapOf(
        "Aries" to "Today brings positive momentum in your professional life. An important task or discussion with superiors will lean in your favor by afternoon. In business, double-check contracts before signing. Personal life remains harmonious, but avoid impulsive arguments over small domestic matters in the evening. Finances are steady, though unexpected expenses regarding travel or gadgets may arise. Favorable Color: Warm Terracotta. Focus Practice: Take 5 minutes of quiet breathwork before major conversations to balance bold initiative with thoughtful composure.",
        "Taurus" to "A productive and reassuring day for career and financial planning. Steady effort will be recognized at work, and pending payments or dues are likely to clear. In love and family life, your partner will offer strong emotional support—plan a quiet dinner together. Health is sound, but watch your diet and prioritize clean nutrition today. Favorable Color: Soft Cream Ivory. Focus Practice: Take a grounding walk in nature or declutter your workspace to invite calm, steady focus.",
        "Gemini" to "Favorable day for communications, networking, and creative presentations. A new contact or email received before noon may open doors to a fresh opportunity. Be mindful of multitasking—finishing one priority yields immediate financial relief. In relationships, honest and clear dialogue will resolve a lingering misunderstanding. Health remains energetic. Favorable Color: Emerald Green. Focus Practice: Journal your morning thoughts for 5 minutes to channel scattered curiosity into sharp, singular focus.",
        "Cancer" to "A day of intuitive clarity and domestic comfort. At work, your calm and composed nature will help resolve a workplace tension. Financial matters require conservative planning—avoid high-risk speculative investments today. Family support will be your greatest strength this evening. Take time to relax and stay hydrated. Favorable Color: Pearl Silver / White. Focus Practice: Set clear boundaries around your evening time with a relaxing, screen-free wind-down ritual.",
        "Leo" to "Your leadership and creative authority shine brightly today. Seniors and colleagues will look to you for direction on a critical project. If dealing with government or administrative tasks, success is indicated. On the personal front, spend quality time with loved ones and avoid dominating family conversations. Health is vigorous. Favorable Color: Radiant Gold. Focus Practice: Pause before group discussions; let your natural warmth and presence inspire others effortlessly.",
        "Virgo" to "A highly organized and detail-oriented day. You will successfully clear pending backlogs and bring order to your finances. Those seeking new job opportunities or promotions will receive encouraging news. In relationships, avoid over-analyzing your partner's words—warmth matters more than precision. Maintain good posture during work. Favorable Color: Sage Green. Focus Practice: Embrace intentional stillness for 10 minutes, releasing the impulse to critique small details.",
        "Libra" to "Balance, diplomacy, and profitable partnerships define your day. A business collaboration or joint venture will make promising progress. Financial gains through creative work or secondary sources are indicated. In love, romance is highlighted—an honest gesture of affection will strengthen your bond. Health is stable. Favorable Color: Rose Quartz / Pastel Blue. Focus Practice: Practice diaphragmatic breathwork before social commitments to anchor your internal equilibrium.",
        "Scorpio" to "A powerful day for breakthroughs and overcoming obstacles. Your focus is sharp, allowing you to solve complex technical or strategic problems that others struggled with. Keep business plans confidential until executed. In relationships, deep emotional bonding is favored—speak from the heart. Favorable Color: Deep Plum / Obsidian. Focus Practice: Engage in physical stretching or mindfulness to release tension held in the lower back and shoulders.",
        "Sagittarius" to "An optimistic, expansive day filled with good fortune and learning. Opportunities regarding higher education, travel, or long-term investments will present themselves. Your guidance will be sought by friends or younger colleagues. Domestic atmosphere remains joyful and supportive. Moderate exercise will keep energy high. Favorable Color: Warm Amber / Gold. Focus Practice: Spend 15 minutes immersed in a book or insightful longform article outside your usual domain.",
        "Capricorn" to "A rewarding day for career ambitions and long-term milestones. Hard work done in the past will yield tangible recognition or financial stability. A senior authority figure will support your vision. In family life, fulfill your domestic commitments on time to avoid friction. Stay active to prevent stiffness. Favorable Color: Slate Charcoal. Focus Practice: Acknowledge three tangible milestones you achieved recently before setting your next goals.",
        "Aquarius" to "An inventive and socially rewarding day. Innovative solutions will earn you appreciation from peers and clients. Teamwork and group discussions will be especially fruitful. Financial inflows look promising, but avoid impulsive online shopping. An old friend may reach out with exciting news. Favorable Color: Celestial Cobalt. Focus Practice: Step away from screens during midday to give your mind spacious, uninterrupted contemplation.",
        "Pisces" to "Intuition and creative imagination are at their peak today. You will find clarity regarding an important personal or artistic decision. At work, follow your instincts—they will guide you through complex interpersonal dynamics. Financial situation improves steadily. In romance, warmth and compassion create deep harmony. Favorable Color: Sea Green / Aquamarine. Focus Practice: Hydrate deeply and spend 10 minutes in quiet visualization, channeling your intuition into grounded action."
    )

    private val cosmicWhisperBySign = mapOf(
        "Aries" to "Mars urges you to lead with courage today, but pausing to listen before acting ensures your victory is complete.",
        "Taurus" to "Venus reminds you that slow, steady growth creates the most enduring abundance in your world.",
        "Gemini" to "Mercury lightens your mind today, encouraging clean communication and focused curiosity.",
        "Cancer" to "The Moon honors your intuitive depth; protect your peace while offering gentle care to those you love.",
        "Leo" to "The Sun magnifies your natural warmth; let your creative light illuminate the room without overshadowing others.",
        "Virgo" to "Mercury offers sharp clarity today; focus on small practical steps and release the pressure of perfection.",
        "Libra" to "Venus seeks balance in your connections; speak your truth decisively to build authentic harmony.",
        "Scorpio" to "Pluto calls for deep emotional renewal; release what is past to step into your full strength.",
        "Sagittarius" to "Jupiter expands your spirit today; seek fresh knowledge and share your natural optimism.",
        "Capricorn" to "Saturn rewards your patient discipline; every intentional step you take today builds lasting success.",
        "Aquarius" to "Uranus sparks original thinking; embrace your unique perspective to solve old challenges.",
        "Pisces" to "Neptune deepens your intuition; channel your rich inner vision into creative and compassionate expression."
    )

    private val hiddenMysteryBySign = mapOf(
        "Aries" to "your hidden strength lies in strategic patience. Driven by cardinal Mars, your power doubles when you temper instant action with deliberate timing.",
        "Taurus" to "your secret gift is unwavering resilience. Ruled by fixed Venus, your true mastery is found in staying calm and rooted when others panic.",
        "Gemini" to "your inner mystery is synthesizing wisdom. Under mutable Mercury, your mind shines brightest when you turn scattered curiosity into quiet mastery.",
        "Cancer" to "your deep revelation centers on emotional authority. Guided by the cardinal Moon, your vulnerability is actually your strongest protective armor.",
        "Leo" to "your core truth is quiet heart power. Sustained by the fixed Sun, your real influence radiates when you uplift others without needing applause.",
        "Virgo" to "your hidden revelation is self-compassion. Shaped by mutable Mercury, your highest intelligence blooms when you treat your own efforts with gentle grace.",
        "Libra" to "your true mystery is inner alignment. Balanced by cardinal Venus, your ultimate power emerges when your internal truth matters more than external approval.",
        "Scorpio" to "your sacred revelation is rebirth. Transformed by fixed Pluto, every release of old control activates a deeper layer of invulnerability.",
        "Sagittarius" to "your hidden truth is rooted faith. Inspired by mutable Jupiter, your greatest adventures begin when your high ideals meet steady daily practice.",
        "Capricorn" to "your secret revelation is soft strength. Built by cardinal Saturn, true mastery arrives when your strong ambition is balanced with self-kindness.",
        "Aquarius" to "your inner mystery is heart-centered innovation. Awakened by fixed Uranus, your genius truly transforms the world when fueled by deep empathy.",
        "Pisces" to "your profound revelation is grounded vision. Blessed by mutable Neptune, your intuitive dreams turn into living reality when anchored in daily habits."
    )

    private val vastuInsightBySign = mapOf(
        "Aries" to "South-East Focus|Channel your cardinal Mars energy by keeping the South-East corner clean and brightly lit.|Place an active work lamp or warm accent here to stimulate purposeful drive.",
        "Taurus" to "South-West Focus|Ground your fixed Venus energy in the South-West area to build stability and peace.|Use heavy furniture, warm earthy tones, and tidy arrangements to anchor long-term security.",
        "Gemini" to "North-West Focus|Activate your mutable Mercury energy in the North-West zone to enhance fresh ideas and dialogue.|Keep windows unblocked, paper clutter cleared, and air circulating freely.",
        "Cancer" to "North-East Focus|Nurture your cardinal Moon instincts in the North-East sanctuary of your space.|Keep this corner quiet and sacred with clean water elements and minimal clutter.",
        "Leo" to "East Focus|Honor your fixed Sun presence in the East area to invite vital energy and clarity.|Ensure early sunlight enters this zone and keep it open for positive morning focus.",
        "Virgo" to "North Focus|Refine your mutable Mercury precision in the North zone to support career and organization.|Keep file storage neat, desk spaces spotless, and functional items well-organized.",
        "Libra" to "West Focus|Harmonize your cardinal Venus aesthetics in the West area to foster balance and partnership.|Arrange art or symmetrical decor here to cultivate peaceful and beautiful surroundings.",
        "Scorpio" to "South Focus|Protect your fixed Pluto depth in the South quadrant to preserve privacy and strength.|Keep this area uncluttered, secure, and grounded with solid, calming elements.",
        "Sagittarius" to "North-East Focus|Expand your mutable Jupiter vision in the North-East corner dedicated to study and wisdom.|Keep books organized, spiritual tools accessible, and space open for reflection.",
        "Capricorn" to "South-West Focus|Fortify your cardinal Saturn discipline in the South-West sector for career stability.|Maintain clean structural lines, sturdy furniture, and order to support lasting progress.",
        "Aquarius" to "North-West Focus|Spark your fixed Uranus innovation in the North-West area focused on networks and tech.|Keep electronics organized, cables tidy, and space flexible for creative ideas.",
        "Pisces" to "North-East Focus|Deepen your mutable Neptune serenity in the North-East quiet zone of your home.|Decorate with soft light, peaceful images, and minimal noise to recharge your spirit."
    )

    private val gemstoneBySign = mapOf(
        "Aries" to "Red Jasper|A grounding support stone for cardinal Mars energy, promoting sustained stamina without burnout.|Keep it near your workspace to maintain steady momentum throughout demanding tasks.",
        "Taurus" to "Emerald|A classic stone for fixed Venus harmony, supporting patience, prosperity, and emotional balance.|Place it in your quiet corner as a physical reminder of steady organic growth.",
        "Gemini" to "Citrine|A bright stone for mutable Mercury focus, helping channel mental activity into clear creative results.|Use it while planning or writing to maintain mental clarity and cheerful focus.",
        "Cancer" to "Moonstone|An intuitive stone for cardinal Moon rhythms, helping balance emotional depth with peaceful boundaries.|Keep it near your rest area to soothe your nervous system after long days.",
        "Leo" to "Sunstone|A radiant stone for fixed Sun confidence, encouraging generous leadership and authentic self-expression.|Hold it during creative sessions to anchor your inner vitality and warmth.",
        "Virgo" to "Amazonite|A calming stone for mutable Mercury precision, easing perfectionist worry and encouraging clear self-expression.|Keep it nearby during detail work to maintain perspective and relaxed focus.",
        "Libra" to "Lapis Lazuli|A stone of truth for cardinal Venus diplomacy, aiding decisive communication and inner alignment.|Use it when making important choices to stay true to your personal core values.",
        "Scorpio" to "Malachite|A transformative stone for fixed Pluto depth, supporting emotional clearing and healthy boundaries.|Place it near your reflective space to encourage positive renewal and self-trust.",
        "Sagittarius" to "Turquoise|An uplifting stone for mutable Jupiter vision, fostering wisdom, protection, and joyful exploration.|Carry it during travel or study as a symbol of expanding horizons.",
        "Capricorn" to "Garnet|A resilient stone for cardinal Saturn discipline, reinforcing patient dedication and practical vitality.|Keep it at your desk to sustain energy and focus through long-term endeavors.",
        "Aquarius" to "Amethyst|A visionary stone for fixed Uranus insight, promoting mental calm and higher spiritual connection.|Use it during quiet reflection to clear mental fog and inspire original thoughts.",
        "Pisces" to "Aquamarine|A soothing stone for mutable Neptune sensitivity, encouraging peaceful emotional flow and intuition.|Keep it in your meditation or creative space to foster quiet inspiration."
    )

    private val luckyColors = listOf("Radiant Gold", "Sage Green", "Warm Saffron", "Pearl White", "Indigo Blue", "Rose Quartz", "Sunset Amber")

    private val defaultHeadlines = mapOf(
        "Aries" to "Courageous Initiative & Strategic Momentum",
        "Taurus" to "Grounded Abundance & Enduring Clarity",
        "Gemini" to "Fresh Perspectives & Creative Connections",
        "Cancer" to "Intuitive Flow & Emotional Harmony",
        "Leo" to "Radiant Leadership & Creative Authority",
        "Virgo" to "Organized Purpose & Mindful Precision",
        "Libra" to "Harmonious Partnerships & Graceful Balance",
        "Scorpio" to "Deep Breakthroughs & Unwavering Focus",
        "Sagittarius" to "Expansive Horizons & Purposeful Optimism",
        "Capricorn" to "Disciplined Mastery & Concrete Milestones",
        "Aquarius" to "Innovative Vision & Collaborative Insight",
        "Pisces" to "Intuitive Clarity & Creative Inspiration"
    )

    fun defaultHeadlineForSign(sign: String?): String =
        defaultHeadlines[sign] ?: "Cosmic Alignment & Clarity"

    fun dailyHoroscope(
        userProfile: UserProfile,
        date: java.time.LocalDate = java.time.LocalDate.now()
    ): CosmicOracleManager.DailyHoroscopeResult {
        val sign = userProfile.zodiacSign?.name ?: "Aries"
        return dailyHoroscopeForSign(sign, date)
    }

    fun dailyHoroscopeForSign(
        sign: String,
        date: java.time.LocalDate = java.time.LocalDate.now()
    ): CosmicOracleManager.DailyHoroscopeResult {
        val baseGuidance = dailyGuidanceBySign[sign]
            ?: "Keep the day simple. Notice what strengthens your focus, what interrupts it, and choose one useful action you can complete."
        val dayIndex = (date.dayOfYear + sign.hashCode()) % 7
        val color = luckyColors[kotlin.math.abs(dayIndex % luckyColors.size)]
        val signHash = kotlin.math.abs(sign.hashCode())
        val dailyNumber = ((signHash + date.dayOfYear) % 9) + 1
        val headline = defaultHeadlineForSign(sign)

        // Deterministic scores strictly per sign and date so all users of the same sign see identical numbers
        fun signScore(salt: Int): Float {
            val raw = "${sign}|${date.year}|${date.dayOfYear}|${salt}"
            val value = kotlin.math.abs(raw.hashCode() % 32)
            return (0.60f + value / 100f).coerceIn(0.60f, 0.92f)
        }

        return CosmicOracleManager.DailyHoroscopeResult(
            headline = headline,
            text = baseGuidance,
            loveScore = signScore(11),
            mindScore = signScore(23),
            careerScore = signScore(37),
            categoryScores = mapOf(
                "relationship" to signScore(11),
                "mind" to signScore(23),
                "career" to signScore(37),
                "finances" to signScore(41),
                "health" to signScore(53),
                "family" to signScore(67)
            ),
            luckyColor = color,
            luckyNumber = dailyNumber,
            isGeneralGuidance = true,
        )
    }

    fun cosmicWhisper(userProfile: UserProfile): String {
        val sign = userProfile.zodiacSign?.name
        return cosmicWhisperBySign[sign]
            ?: "A calm reading is active for your sign today: protect your focus, speak clearly, and choose the action that leaves your mind lighter."
    }

    fun askResponse(category: String): String {
        return when (category.lowercase()) {
            "love", "relationship", "relationships", "partner" ->
                "You are holding an expectation that someone else will read what you are afraid to voice directly. Real intimacy does not come from waiting for telepathy — it comes from surviving the awkwardness of naming what hurts.\n" +
                "[[NEXT]]\n" +
                "Your chart points to a tension between emotional safety and passion. As your current cycle tests your boundaries, stop evaluating whether they are worthy and ask whether you are actually showing up honestly. The shift begins when you speak before resentment builds.\n\n" +
                "[\"Why do I hide what I want?\", \"What pattern keeps repeating in love?\", \"When will this connection clarify?\", \"Am I ready for deep commitment?\"]"

            "intimacy" ->
                "The wall you put up when someone gets close is not protection; it is an echo of an old dynamic where being known felt dangerous. You crave depth, but you retreat the second someone actually sees past your composed exterior.\n" +
                "[[NEXT]]\n" +
                "Look at how you test people to see if they will leave before they even unpack their bags. Your 8th house and lunar placements demand truth over performance. The breakthrough you want requires dropping the armor while you are still trembling.\n\n" +
                "[\"What am I truly guarding?\", \"How do I stop testing people?\", \"What is my shadow in romance?\", \"How to let someone fully in?\"]"

            "career", "work", "job", "success" ->
                "You are confusing motion with progress. You have been grinding against an old benchmark of success that no longer reflects what you actually care about, and that misalignment is what feels like exhaustion.\n" +
                "[[NEXT]]\n" +
                "Your 10th house tension and active transit cycle demand leverage, not longer hours. Stop doing the low-stakes busywork that keeps you safely hidden from real scrutiny. A strategic opening emerges in your chart over the coming months — prepare your proposal now.\n\n" +
                "[\"What am I ready to walk away from?\", \"When is my best window to pivot?\", \"How to negotiate my worth?\", \"What is my true career ambition?\"]"

            "money", "finance", "wealth" ->
                "Your anxiety around money rarely comes from the actual numbers on your screen — it comes from using financial security to compensate for feelings of instability elsewhere in your life.\n" +
                "[[NEXT]]\n" +
                "Saturn and Jupiter transits indicate a need to consolidate rather than gamble on quick shortcuts. Eliminate the silent financial leaks that drain you, set clean boundaries with shared resources, and build the foundation that lets you breathe easily at night.\n\n" +
                "[\"What is my money blindspot?\", \"Best timing for long-term investments?\", \"How to build sustainable wealth?\", \"Why do I feel financial panic?\"]"

            "pressure", "stress", "anxiety" ->
                "You are carrying responsibility for outcomes you never had the power to control. The pressure you feel right now is the friction between reality and the impossible standard you silently hold yourself to.\n" +
                "[[NEXT]]\n" +
                "Your chart's Saturn influence is asking you to differentiate between what is yours to carry and what belongs to others. Drop the urgency: nothing has to be resolved at midnight. Take one conscious breath and let the non-essentials fall away.\n\n" +
                "[\"What can I put down today?\", \"Where am I over-functioning?\", \"How to reset my nervous system?\", \"What is this stress teaching me?\"]"

            "communication" ->
                "Notice what you edit out before you hit send. The hesitation is not politeness — it is the fear that your unvarnished opinion will cost you belonging.\n" +
                "[[NEXT]]\n" +
                "Mercury's placement in your chart functions best when you are concise, direct, and unhurried. Stop over-explaining your boundaries. One clear, steady sentence carries ten times the authority of an apology dressed as an explanation.\n\n" +
                "[\"What conversation am I avoiding?\", \"Why do I over-explain myself?\", \"How to speak without apologizing?\", \"What truth needs to be said?\"]"

            "creativity" ->
                "You are waiting for inspiration when what you actually need is permission to make something imperfect. Perfectionism is just fear in a tailored suit.\n" +
                "[[NEXT]]\n" +
                "Your creative planets want play, not evaluation. Stop thinking about how the finished work will be received by strangers on the internet. Return to the raw curiosity that made you want to build this in the first place.\n\n" +
                "[\"What project is calling me?\", \"How to unblock my creative flow?\", \"Why am I afraid of being seen?\", \"What is my authentic voice?\"]"

            "spirituality" ->
                "The quiet ache you feel is not a deficit; it is an invitation to withdraw from the noise and listen to what has been drowned out by your daily notifications.\n" +
                "[[NEXT]]\n" +
                "Your lunar nakshatra thrives when you give yourself deliberate silence. You do not need an elaborate ritual or another book — you need ten minutes of stillness without reaching for your phone.\n\n" +
                "[\"What is my soul asking for?\", \"How to cultivate inner stillness?\", \"What transit is activating my spirit?\", \"How to trust my intuition?\"]"

            else ->
                "Whatever question brought you here today, notice what you already know to be true that you have been hoping someone else would contradict.\n" +
                "[[NEXT]]\n" +
                "Your chart is not a script written in stone; it is a map of the currents currently running beneath your feet. Trust your discernment, name what is real, and make the choice that gives you the most peace.\n\n" +
                "[\"What is my clearest next step?\", \"What transit is guiding me now?\", \"Where should I focus my energy?\", \"What truth am I ready for?\"]"
        }
    }

    fun compatibilityInsight(userZodiac: String, partnerZodiac: String): String {
        return "You two share a uniquely supportive cosmic connection between $userZodiac and $partnerZodiac. When you communicate openly, your strengths balance each other naturally. Trust the mutual care and understanding growing between you."
    }

    fun hiddenMystery(userProfile: UserProfile): String {
        val name = userProfile.name.ifBlank { "Seeker" }
        val sign = userProfile.zodiacSign?.name
        val mysteryText = hiddenMysteryBySign[sign]
            ?: "your general revelation is about discipline. The path opening for you is not hidden in drama; it is hidden in the habit you repeat when nobody is watching."
        return "$name, $mysteryText"
    }

    fun vastuInsight(userProfile: UserProfile): String {
        val sign = userProfile.zodiacSign?.name
        return vastuInsightBySign[sign]
            ?: "Center Focus|Keep the center of your home open and easy to move through. This supports balance while your exact room guidance is being prepared.|Remove clutter from the middle area and keep it clean."
    }

    fun gemstoneRecommendation(userProfile: UserProfile): String {
        val sign = userProfile.zodiacSign?.name
        return gemstoneBySign[sign]
            ?: "Amethyst|A general support stone for calm, reflection, and spiritual focus.|Keep it near your rest or meditation space."
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════
    //  DELETED: soulMetrics(userProfile)
    //
    //  It returned three numbers out of 100 — Intuition, Grounding, Aura Strength — computed as
    //  `abs("name|year|month|day|sign|salt".hashCode() % 32)` rescaled into the range 55..91, and
    //  they were rendered as scores on the Soul Metrics screen. A string hash is not a
    //  measurement of anything. Worse, it is *stable* per user, so it had the one property that
    //  makes fabricated data convincing: it never changed, which reads as a real attribute rather
    //  than as noise.
    //
    //  Nothing replaces it. `ClaudeApiClient.getSoulMetrics` now returns null on failure, and
    //  `SoulMetricsScreen` already computes `realNumerologySlides(userProfile)` from the birth
    //  date up front and only overwrites it when a response parses — so the failure path now
    //  shows genuinely derived numerology instead of hashes.
    //
    //  `scoreFromProfile` below is still used by `dailyHoroscope`, where the numbers it produces
    //  are overwritten with real ones by `DailyHoroscopeRepository.withLocalScoreFallback`
    //  (computed from the live sky by LocalEnergyScores) on every path that reaches the reader.
    //  It should not gain new callers.
    // ═══════════════════════════════════════════════════════════════════════════════════════

    fun transitStories(userProfile: UserProfile): List<PlanetTransitStory> {
        val sign = userProfile.zodiacSign?.name ?: "Your sign"
        return listOf(
            PlanetTransitStory(
                id = "general-sun",
                name = "Sun",
                symbol = "☉",
                placement = "Daily Solar Focus",
                isPremium = false,
                backgroundImageRes = R.drawable.planet_sun,
                slides = listOf(StorySlide("Solar Focus", "Use today for one visible action that supports your confidence."))
            ),
            PlanetTransitStory(
                id = "general-moon",
                name = "Moon",
                symbol = "☽",
                placement = "Daily Moon Rhythm",
                isPremium = false,
                backgroundImageRes = R.drawable.planet_moon,
                slides = listOf(StorySlide("Emotional Rhythm", "Notice what drains you before you commit your energy today."))
            ),
            PlanetTransitStory(
                id = "general-mars",
                name = "Mars",
                symbol = "♂",
                placement = "Daily Drive",
                isPremium = false,
                backgroundImageRes = R.drawable.planet_mars,
                slides = listOf(StorySlide("Action & Drive", "Channel your energy into productive tasks instead of conflicts."))
            ),
            PlanetTransitStory(
                id = "general-mercury",
                name = "Mercury",
                symbol = "☿",
                placement = "Daily Mind Signal",
                isPremium = false,
                backgroundImageRes = R.drawable.planet_mercury,
                slides = listOf(StorySlide("Clear Communication", "Choose clean words and clean plans today."))
            ),
            PlanetTransitStory(
                id = "general-jupiter",
                name = "Jupiter",
                symbol = "♃",
                placement = "Daily Expansion",
                isPremium = true,
                backgroundImageRes = R.drawable.planet_jupiter,
                slides = listOf(StorySlide("Growth & Luck", "Look for small opportunities that expand your perspective."))
            ),
            PlanetTransitStory(
                id = "general-venus",
                name = "Venus",
                symbol = "♀",
                placement = "Daily Harmony",
                isPremium = true,
                backgroundImageRes = R.drawable.planet_venus,
                slides = listOf(StorySlide("Love & Values", "Focus on what brings you peace and genuine connection."))
            ),
            PlanetTransitStory(
                id = "general-saturn",
                name = "Saturn",
                symbol = "♄",
                placement = "Daily Discipline",
                isPremium = true,
                backgroundImageRes = R.drawable.planet_saturn,
                slides = listOf(StorySlide("Structure & Lessons", "Embrace the slow, steady progress required for mastery."))
            ),
            PlanetTransitStory(
                id = "general-rahu",
                name = "Rahu",
                symbol = "☊",
                placement = "Daily Desire",
                isPremium = true,
                backgroundImageRes = R.drawable.transit_rahu,
                slides = listOf(StorySlide("Ambition & Illusion", "Be mindful of obsessive pursuits that distract from your core goals."))
            ),
            PlanetTransitStory(
                id = "general-ketu",
                name = "Ketu",
                symbol = "☋",
                placement = "Daily Release",
                isPremium = true,
                backgroundImageRes = R.drawable.transit_ketu,
                slides = listOf(StorySlide("Detachment & Past", "Let go of a habit that no longer serves your spiritual growth."))
            ),
            PlanetTransitStory(
                id = "general-uranus",
                name = "Uranus",
                symbol = "♅",
                placement = "Daily Innovation",
                isPremium = true,
                backgroundImageRes = R.drawable.planet_uranus,
                slides = listOf(StorySlide("Sudden Insights", "Stay open to unconventional ideas that disrupt your routine."))
            ),
            PlanetTransitStory(
                id = "general-neptune",
                name = "Neptune",
                symbol = "♆",
                placement = "Daily Intuition",
                isPremium = true,
                backgroundImageRes = R.drawable.planet_neptune,
                slides = listOf(StorySlide("Dreams & Mysticism", "Trust the subtle intuitive nudges over hard logic today."))
            ),
            PlanetTransitStory(
                id = "general-pluto",
                name = "Pluto",
                symbol = "♇",
                placement = "Daily Transformation",
                isPremium = true,
                backgroundImageRes = R.drawable.planet_pluto,
                slides = listOf(StorySlide("Power & Rebirth", "Acknowledge the deep shifts happening beneath the surface."))
            )
        )
    }

    fun transitSummary(userProfile: UserProfile?): String {
        val signName = userProfile?.zodiacSign?.name ?: "your sign"
        return "General cosmic rhythm for $signName: Moon energy favors emotional balance, Sun energy supports clear intent, and Mercury energy clarifies communication."
    }

    // ═══════════════════════════════════════════════════════════════════════════════════════
    //  DELETED: weatherPlanets(userProfile)
    //
    //  It returned five bodies — Sun, Moon, Mars, Mercury, Venus — every one of them placed in
    //  the user's own sun sign, with longitude 0.0 and negative sentinel ids:
    //
    //      PlanetPosition(-1, "Sun",   0.0, false, sign, ...)
    //      PlanetPosition(-2, "Moon",  0.0, false, sign, ...)
    //      PlanetPosition(-3, "Mars",  0.0, false, sign, ...)
    //      ...
    //
    //  It was the *initial* value of the `livePlanets` state on both Home and Explore, so it
    //  rendered on the first frame before any fetch was attempted, and was re-seeded on every
    //  failure. A Pisces user offline read "Sun in Pisces / Moon in Pisces / Mars in Pisces /
    //  Mercury in Pisces / Venus in Pisces" under a heading reading COSMIC WEATHER, in the same
    //  card component that shows genuine positions. Five bodies in one sign is astronomically
    //  impossible — Mercury never exceeds 28° from the Sun and Venus 47° — so it read as obvious
    //  nonsense to anyone who knows the sky and as authoritative fact to everyone else.
    //
    //  It also falsified CalculationProvenance.LIMITS, which promises in the app's own trust
    //  page: "If the ephemeris cannot be reached, the app says so. It will not fill the gap with
    //  a chart derived from your sun sign, which is the one failure that would be invisible to
    //  you." That was the exact failure, shipped by default.
    //
    //  Nothing replaces it, because nothing needed to. PlanetaryTransitEngine.currentPositions
    //  solves the JPL Keplerian elements on the device for all of these bodies, needs no network,
    //  and was already in the app driving the transit alerts. LiveSkyRepository now uses the
    //  ephemeris service when reachable and that solver otherwise; LiveSkyState.Unavailable
    //  covers the case where neither works, and says so on screen.
    //
    //  Do not reintroduce a sign-only placeholder here. A zodiac sign is not a substitute for a
    //  planetary longitude, and the failure is invisible to precisely the users who trust it.
    // ═══════════════════════════════════════════════════════════════════════════════════════

    private fun scoreFromProfile(
        userProfile: UserProfile,
        salt: Int,
        date: java.time.LocalDate = java.time.LocalDate.now()
    ): Float {
        val raw = listOf(
            userProfile.name,
            userProfile.birthYear,
            userProfile.birthMonth.toString(),
            userProfile.birthDay.toString(),
            userProfile.zodiacSign?.name.orEmpty(),
            date.year.toString(),
            date.dayOfYear.toString(),
            salt.toString()
        ).joinToString("|")
        val value = kotlin.math.abs(raw.hashCode() % 32)
        return (0.58f + value / 100f).coerceIn(0.55f, 0.90f)
    }
}
