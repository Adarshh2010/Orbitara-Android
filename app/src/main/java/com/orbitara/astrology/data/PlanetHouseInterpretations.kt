package com.orbitara.astrology.data

/**
 * Clean, Minimal, Indian/British English Interpretations
 * for Every Planet in Every House (1–12).
 *
 * Uses clear, simple language without heavy jargon, making
 * the 360-degree wheel chart minimal, addictive, and easy to understand.
 */
data class PlanetHouseInsight(
    val title: String,
    val prediction: String,
    val superpower: String,
    val watchOut: String,
    val wealthAndCareer: String,
    val karmicAdvice: String
)

object PlanetHouseInterpretations {

    /**
     * Resolves the clean, minimal prediction for a given planet in a specific house (1..12).
     */
    fun getInsight(planetName: String, house: Int): PlanetHouseInsight {
        val key = "${planetName.lowercase().trim()}_$house"
        return PLACEMENTS_MAP[key] ?: getDefaultInsight(planetName, house)
    }

    /**
     * Clear, simple overview for each of the 12 houses.
     */
    fun getHouseOverview(house: Int): HouseOverview = when (house) {
        1 -> HouseOverview(
            sanskrit = "Tanu Bhava",
            title = "Self, Personality & Health",
            summary = "The 1st House is all about you: your physical health, your natural confidence, how you start projects, and the first impression you make on others.",
            keyThemes = listOf("Personality", "Health", "Confidence", "Life Path")
        )
        2 -> HouseOverview(
            sanskrit = "Dhana Bhava",
            title = "Wealth, Family & Speech",
            summary = "The 2nd House rules your saved money, how you speak in daily life, family values, and the tangible assets you build over time.",
            keyThemes = listOf("Saved Money", "Speech", "Family Values", "Assets")
        )
        3 -> HouseOverview(
            sanskrit = "Sahaja Bhava",
            title = "Courage, Skills & Communication",
            summary = "The 3rd House drives your everyday courage, writing and media skills, relationship with siblings, short trips, and taking initiative.",
            keyThemes = listOf("Courage", "Communication", "Skills", "Initiative")
        )
        4 -> HouseOverview(
            sanskrit = "Sukha Bhava",
            title = "Home, Peace of Mind & Mother",
            summary = "The 4th House rules your home comfort, peace of mind, relationship with your mother, real estate properties, and your private sanctuary.",
            keyThemes = listOf("Peace of Mind", "Property", "Mother", "Home Sanctuary")
        )
        5 -> HouseOverview(
            sanskrit = "Putra Bhava",
            title = "Creativity, Romance & Smart Ideas",
            summary = "The 5th House sparks your creative talent, stock market and trading instincts, romance, intelligence, and joy with children.",
            keyThemes = listOf("Trading & Stocks", "Creativity", "Romance", "Sharp Intellect")
        )
        6 -> HouseOverview(
            sanskrit = "Ari Bhava",
            title = "Daily Work, Health & Beating Competition",
            summary = "The 6th House manages your daily job routines, health habits, solving tough workplace problems, and winning over competitors.",
            keyThemes = listOf("Beating Rivals", "Health Habits", "Daily Work", "Problem Solving")
        )
        7 -> HouseOverview(
            sanskrit = "Yuvati Bhava",
            title = "Marriage, Partnerships & Business Deals",
            summary = "The 7th House rules your life partner, marriage harmony, business partnerships, legal agreements, and public client dealings.",
            keyThemes = listOf("Marriage", "Business Deals", "Partnerships", "Public Trust")
        )
        8 -> HouseOverview(
            sanskrit = "Randhra Bhava",
            title = "Deep Research, Hidden Wealth & Life Changes",
            summary = "The 8th House rules sudden changes, hidden money or inheritances, intuition, research, and bouncing back stronger from hard times.",
            keyThemes = listOf("Inner Strength", "Hidden Wealth", "Intuition", "Big Changes")
        )
        9 -> HouseOverview(
            sanskrit = "Dharma Bhava",
            title = "Higher Wisdom, Good Luck & Travel",
            summary = "The 9th House brings good fortune, spiritual wisdom, advice from mentors, higher education, and rewarding foreign journeys.",
            keyThemes = listOf("Good Luck", "Higher Studies", "Mentors", "Foreign Travel")
        )
        10 -> HouseOverview(
            sanskrit = "Karma Bhava",
            title = "Career Success, Status & Fame",
            summary = "The 10th House governs your career peak, leadership authority, public reputation, and the lasting achievements you build.",
            keyThemes = listOf("Career Success", "Leadership", "Public Fame", "Authority")
        )
        11 -> HouseOverview(
            sanskrit = "Labha Bhava",
            title = "Big Profits, Friends & Dreams",
            summary = "The 11th House is the house of gains: large profits, helpful friends, social networks, and turning your biggest life hopes into reality.",
            keyThemes = listOf("Big Profits", "Helpful Friends", "Reaching Goals", "Networks")
        )
        12 -> HouseOverview(
            sanskrit = "Moksha Bhava",
            title = "Peaceful Sleep, Travel Abroad & Meditation",
            summary = "The 12th House connects you to quiet peace of mind, foreign lands, creative solitude, dreams, and spiritual contentment.",
            keyThemes = listOf("Spiritual Calm", "Foreign Lands", "Good Sleep", "Quiet Peace")
        )
        else -> HouseOverview(
            sanskrit = "Bhava",
            title = "Life Sector",
            summary = "Governs this sector of your astrological chart.",
            keyThemes = listOf("Destiny", "Life Purpose", "Balance")
        )
    }

    data class HouseOverview(
        val sanskrit: String,
        val title: String,
        val summary: String,
        val keyThemes: List<String>
    )

    private fun getDefaultInsight(planet: String, house: Int): PlanetHouseInsight {
        val p = planet.replaceFirstChar { it.uppercase() }
        val overview = getHouseOverview(house)
        return PlanetHouseInsight(
            title = "$p in House $house • ${overview.title}",
            prediction = "$p brings its natural energy into your House $house (${overview.sanskrit}). This gives you special focus in ${overview.keyThemes.joinToString(", ")}, helping you learn and succeed here.",
            superpower = "Natural talent with $p in House $house.",
            watchOut = "Keeping balance so other life areas are not neglected.",
            wealthAndCareer = "Good career growth through steady work in this area.",
            karmicAdvice = "Use $p's energy with patience and simple daily focus."
        )
    }

    private val PLACEMENTS_MAP: Map<String, PlanetHouseInsight> = buildMap {
        put("ascendant_1", PlanetHouseInsight(
            title = "The Life Foundation",
            prediction = "Your Ascendant is the main anchor of your chart. It sets your personal presence, vitality, temperament, and life direction. Every planetary cycle revolves around this key point.",
            superpower = "Core vitality, clear direction, and personal authority.",
            watchOut = "Resisting necessary life changes.",
            wealthAndCareer = "Self-driven business, personal branding, and direct leadership.",
            karmicAdvice = "Keep your daily habits simple and aligned with your real values."
        ))

        put("jupiter_1", PlanetHouseInsight(
            title = "The Wise Guide",
            prediction = "One of the most fortunate placements in astrology. You have natural warmth, wisdom, and genuine optimism that makes people trust you. You carry invisible good luck through hard times and attract helpful mentors.",
            superpower = "Natural optimism, wise counsel, and magnetic respect.",
            watchOut = "Over-promising or taking good fortune for granted.",
            wealthAndCareer = "Consulting, teaching, law, advisory boards, diplomacy, and publishing.",
            karmicAdvice = "Your good luck grows when you share knowledge and help others grow."
        ))

        put("jupiter_10", PlanetHouseInsight(
            title = "The Respected Leader",
            prediction = "You build your career on honesty, competence, and fair leadership. People in your industry respect you because you treat others fairly rather than just chasing quick profits. Honors and recognition come naturally.",
            superpower = "Honest leadership, executive mentoring, and lasting public respect.",
            watchOut = "Feeling frustrated in workplaces that cut corners.",
            wealthAndCareer = "Senior management, educational heads, judicial roles, and ethical business.",
            karmicAdvice = "Never compromise on your honesty; your good name is your greatest wealth."
        ))

        put("jupiter_11", PlanetHouseInsight(
            title = "The Wealth Multiplier",
            prediction = "A fantastic placement for steady income, high profits, and reaching life goals. Money flows to you through multiple channels and supportive social circles. You attract generous friends who genuinely want to see you win.",
            superpower = "Easy wealth flow, helpful friendships, and fulfilling big dreams.",
            watchOut = "Spreading investments too thin or lending casually.",
            wealthAndCareer = "Tech platforms, investment syndicates, NGOs, and education ventures.",
            karmicAdvice = "Give to good causes regularly; a generous hand always stays full."
        ))

        put("jupiter_12", PlanetHouseInsight(
            title = "The Peaceful Mystic",
            prediction = "You have a deep spiritual nature and feel great peace in foreign cities, quiet retreats, and calm meditation. You are protected by unseen good luck and find real joy in helping people quietly without showing off.",
            superpower = "Spiritual peace, good foreign luck, and quiet contentment.",
            watchOut = "Careless spending habits or avoiding practical chores.",
            wealthAndCareer = "International development, foreign business, retreat centers, and institutions.",
            karmicAdvice = "Bring your spiritual peace into everyday life; be kind in small daily ways."
        ))

        put("jupiter_2", PlanetHouseInsight(
            title = "The Golden Voice",
            prediction = "Blessed with steady money luck, kind speech, and financial growth. Your family supports your goals, and you speak with warmth and truth. When you speak kindly, good opportunities naturally come your way.",
            superpower = "Attracting steady wealth, kind speech, and family prosperity.",
            watchOut = "Over-optimistic investments or overeating sweet foods.",
            wealthAndCareer = "Wealth management, banking, consulting, education, and family business.",
            karmicAdvice = "Speak truth with kindness; warm words build lasting respect and wealth."
        ))

        put("jupiter_3", PlanetHouseInsight(
            title = "The Inspiring Writer",
            prediction = "You express wise ideas in simple, uplifting words. You motivate friends, colleagues, and readers through writing, teaching, and speaking. You enjoy learning new things from every trip and conversation.",
            superpower = "Inspiring communication, helpful writing, and friendly guidance.",
            watchOut = "Sounding preachy instead of having a regular friendly chat.",
            wealthAndCareer = "Educational media, publishing, motivational speaking, and advisory.",
            karmicAdvice = "Keep ideas simple; the greatest wisdom is easy for anyone to understand."
        ))

        put("jupiter_4", PlanetHouseInsight(
            title = "The Happy Home",
            prediction = "A peaceful, spacious, and warm home is your birthright. You attract comfortable living spaces, good land, and emotional blessings from maternal figures. Your home is a welcoming place where guests feel relaxed.",
            superpower = "Domestic peace, property luck, and generous hospitality.",
            watchOut = "Getting too comfortable and avoiding necessary outside work.",
            wealthAndCareer = "Real estate, education institutions, hospitality, and architecture.",
            karmicAdvice = "Welcome friends and family warmly; hospitality brings divine blessings."
        ))

        put("jupiter_5", PlanetHouseInsight(
            title = "The Sharp Visionary",
            prediction = "A classic mark of high intelligence and past good karma. You have a great mind for strategic planning, teaching, creative arts, and profitable investments. Children, students, and creative projects bring you immense joy.",
            superpower = "Sharp intellect, investment foresight, and inspiring mentorship.",
            watchOut = "Relying purely on gut feeling without checking numbers.",
            wealthAndCareer = "Portfolio management, creative enterprise, academic research, and advising.",
            karmicAdvice = "Use your intelligence to build things that educate and help people."
        ))

        put("jupiter_6", PlanetHouseInsight(
            title = "The Wise Peacemaker",
            prediction = "You know how to turn workplace conflicts into peaceful solutions. You excel at resolving disputes, helping sick people, and offering sensible advice to those under stress. Even competitors respect your fairness.",
            superpower = "Calm dispute resolution, healing wisdom, and winning respect.",
            watchOut = "Over-helping ungrateful people or ignoring your own diet.",
            wealthAndCareer = "Medical fields, legal mediation, human rights, NGOs, and counseling.",
            karmicAdvice = "Keep healthy boundaries; wise helping means knowing when to say no."
        ))

        put("jupiter_7", PlanetHouseInsight(
            title = "The Blessed Partner",
            prediction = "A very happy placement for marriage and business partnerships. You attract a partner who is kind, educated, and supportive of your career. In business, your joint ventures enjoy good trust, fairness, and steady profits.",
            superpower = "Attracting supportive partners and fair, honest business deals.",
            watchOut = "Expecting absolute perfection from partners.",
            wealthAndCareer = "Corporate law, international trade, consulting, and joint ventures.",
            karmicAdvice = "Respect your partner as your equal companion; mutual care keeps love strong."
        ))

        put("jupiter_8", PlanetHouseInsight(
            title = "The Protected Mystic",
            prediction = "You have special inner protection during life's unexpected crises. You understand hidden wealth, family inheritances, psychology, and spiritual subjects deeply. Tough times only awaken your inner calm and wisdom.",
            superpower = "Deep inner wisdom, crisis protection, and unexpected wealth.",
            watchOut = "Lack of daily exercise and being too relaxed about paperwork.",
            wealthAndCareer = "Inheritances, research grants, insurance, trusts, and esoteric studies.",
            karmicAdvice = "Share your knowledge generously; good fortune flows to those who help."
        ))

        put("jupiter_9", PlanetHouseInsight(
            title = "The Blessed Pilgrim",
            prediction = "Jupiter is at home in the 9th house. Good fortune, high principles, and wisdom flow naturally into your life. Doors open for you through foreign travel, good teachers, and keeping an honest, generous heart.",
            superpower = "High good luck, philosophical wisdom, and global travel.",
            watchOut = "Being too sure that only your viewpoint is correct.",
            wealthAndCareer = "Higher education, legal fields, global travel, publishing, and mentoring.",
            karmicAdvice = "Stay humble as you grow wiser; the best teacher is always a student."
        ))

        put("ketu_1", PlanetHouseInsight(
            title = "The Quiet Thinker",
            prediction = "You have a quiet, mysterious persona and don't care much for showing off. You have sharp intuition, see through flattery instantly, and carry an air of deep inner maturity. People respect your calm depth.",
            superpower = "Deep intuition, self-sufficiency, and seeing through pretense.",
            watchOut = "Feeling detached or doubting your own abilities.",
            wealthAndCareer = "Research, coding, independent consulting, mathematics, and spiritual advisory.",
            karmicAdvice = "Own your space; you have unique gifts to share with the world."
        ))

        put("ketu_10", PlanetHouseInsight(
            title = "The Humble Leader",
            prediction = "You achieve career success without aggressive office politics. You view job titles simply as roles to do well. People respect you because you work without ego and focus entirely on getting the job done right.",
            superpower = "Egoless leadership, quiet competence, and moral independence.",
            watchOut = "Losing interest in career growth and stepping back too soon.",
            wealthAndCareer = "Specialized research, independent consulting, ethics, and institutions.",
            karmicAdvice = "Stay active in your career; your honest leadership is needed in the workplace."
        ))

        put("ketu_11", PlanetHouseInsight(
            title = "The Detached Achiever",
            prediction = "Wealth and opportunities arrive smoothly when you work with detached focus. You don't hoard money anxiously. You connect with eccentric, visionary, and spiritual people who think differently from the crowd.",
            superpower = "Easy manifestation through calm focus and meaningful friendships.",
            watchOut = "Cutting off friends abruptly or ignoring good professional networks.",
            wealthAndCareer = "Decentralized tech, humanitarian funds, and independent advisory.",
            karmicAdvice = "Use your financial gains to help good causes; wealth flows when shared."
        ))

        put("ketu_12", PlanetHouseInsight(
            title = "The Liberated Soul (Moksha Karaka)",
            prediction = "The premier Vedic mark of spiritual liberation and deep inner wisdom. You have natural peace of mind and don't crave temporary status. Quiet meditation, travel abroad, and peaceful sleep recharge your energy.",
            superpower = "Spiritual peace, deep intuitive dreams, and rising above stress.",
            watchOut = "Daydreaming or ignoring practical daily responsibilities.",
            wealthAndCareer = "Foreign work, retreat leadership, spiritual teaching, and remote research.",
            karmicAdvice = "Live peacefully in the world; do your daily work with love and detached focus."
        ))

        put("ketu_2", PlanetHouseInsight(
            title = "The Straight Speaker",
            prediction = "You are naturally detached about material status; money often comes when you stop stressing over it. When you speak, you say the unvarnished truth. You see right through empty social status and showy wealth.",
            superpower = "Honest speech, financial detachment, and piercing insight.",
            watchOut = "Speaking too bluntly with family members, which can sting.",
            wealthAndCareer = "Auditing, data checks, linguistics, research, and advisory.",
            karmicAdvice = "Deliver honest advice with love and care; truth heals when spoken kindly."
        ))

        put("ketu_3", PlanetHouseInsight(
            title = "The Quiet Craftsman",
            prediction = "You don't like bragging about what you can do; you let your work speak for itself. You have sharp technical or hand skills, intuitive problem-solving, and quiet courage that shows up during real crises.",
            superpower = "Quiet technical skill, steady hands, and calm nerves.",
            watchOut = "Not advertising your skills or keeping to yourself too much.",
            wealthAndCareer = "Software architecture, independent research, engineering, and investigative writing.",
            karmicAdvice = "Don't hide your skills; sharing your work helps your community."
        ))

        put("ketu_4", PlanetHouseInsight(
            title = "The Inner Seeker",
            prediction = "You learn early that real happiness comes from inside, not from houses or traditional expectations. You build an inner sanctuary of peace in your own heart. You may travel often or live away from your birth city.",
            superpower = "Inner self-reliance, quiet calm, and spiritual roots.",
            watchOut = "Feeling detached from family or restless in one place.",
            wealthAndCareer = "Remote work, environmental roles, research, and overseas properties.",
            karmicAdvice = "Home is wherever your mind is peaceful; cultivate quiet calm every day."
        ))

        put("ketu_5", PlanetHouseInsight(
            title = "The Intuitive Mind",
            prediction = "You have deep intellectual intuition and grasp complex topics without needing long explanations. You understand math, logic, coding, or spiritual philosophy easily. In romance, you look for deep soul connection.",
            superpower = "Fast intuitive learning, logical recall, and spiritual depth.",
            watchOut = "Feeling detached in casual dating or bored with standard schooling.",
            wealthAndCareer = "Data algorithms, research science, astrology, philosophy, and writing.",
            karmicAdvice = "Explain your intuitive insights in simple steps so others can learn too."
        ))

        put("ketu_6", PlanetHouseInsight(
            title = "The Natural Healer",
            prediction = "A celebrated classical placement. Competitors and rivals find it hard to trouble you because you stay unbothered. You have a natural instinct for holistic health, natural healing, and solving tricky disputes quietly.",
            superpower = "Triumph over rivals, intuitive health instincts, and fearlessness.",
            watchOut = "Ignoring minor health symptoms or skipping checkups.",
            wealthAndCareer = "Alternative medicine, conflict resolution, healing arts, and animal care.",
            karmicAdvice = "Look after your physical body with daily simple habits; keep it healthy."
        ))

        put("ketu_7", PlanetHouseInsight(
            title = "The Independent Partner",
            prediction = "Relationships are your greatest learning ground. You value personal space and independence in relationships. You do best with a mature partner who gives you freedom and shares your deep, sensible outlook on life.",
            superpower = "Honest relationship clarity and seeing through surface games.",
            watchOut = "Pulling away emotionally or fearing close commitment.",
            wealthAndCareer = "Independent consulting, specialized advisory, and overseas contracts.",
            karmicAdvice = "Love deeply without fear; giving freedom to your partner makes love grow."
        ))

        put("ketu_8", PlanetHouseInsight(
            title = "The Occult Master",
            prediction = "You have natural mastery over subtle sciences, research, psychology, and hidden energies. You see through worldly illusions easily. Crises that shake others only make your mind calmer and clearer.",
            superpower = "Deep psychological insight, occult mastery, and courage in the unknown.",
            watchOut = "Feeling disconnected from practical everyday routines.",
            wealthAndCareer = "Deep research, forensic investigations, psychology, and spiritual teaching.",
            karmicAdvice = "Use your insights to help everyday people solve real problems."
        ))

        put("ketu_9", PlanetHouseInsight(
            title = "The Independent Seeker",
            prediction = "You prefer your own direct spiritual experience over rigid rituals. You have deep natural wisdom about life. Mentors who try to control you soon realize you follow your own honest moral compass.",
            superpower = "Direct spiritual understanding, moral independence, and wisdom.",
            watchOut = "Being overly skeptical of good teachers.",
            wealthAndCareer = "Independent research, philosophy, publishing, and international work.",
            karmicAdvice = "Walk your independent path with quiet dignity and respect for all traditions."
        ))

        put("mars_1", PlanetHouseInsight(
            title = "The Dynamic Trailblazer",
            prediction = "You have high physical energy, courage, and a proactive personality. You don't wait around for permission; you take initiative and get moving. You love sports, action, and leading from the front.",
            superpower = "Instant initiative, physical drive, and fearless confidence.",
            watchOut = "Getting angry quickly or rushing into decisions without thinking.",
            wealthAndCareer = "Entrepreneurship, fitness, surgery, engineering, and defense.",
            karmicAdvice = "Channel your fiery energy with cool patience; strategic action brings lasting victory."
        ))

        put("mars_10", PlanetHouseInsight(
            title = "The Chief Commander (Digbala)",
            prediction = "Mars achieves peak directional power in the 10th house. You have unmatched work stamina, executive drive, and competitive edge in your career. You don't just do your job; you lead, improve systems, and dominate your field.",
            superpower = "Executive command, high stamina, and fearless leadership.",
            watchOut = "Workplace impatience or being too strict with colleagues.",
            wealthAndCareer = "Top executive authority, engineering, business ownership, surgery, and defense.",
            karmicAdvice = "Help your team grow with patience; respect earned through kindness lasts forever."
        ))

        put("mars_11", PlanetHouseInsight(
            title = "The High Achiever",
            prediction = "Mars in the 11th house is a powerhouse for making money and hitting big life targets. You surround yourself with ambitious people. You turn your energy into growing businesses, multiple income streams, and real wealth.",
            superpower = "Hitting financial targets and scaling profitable projects.",
            watchOut = "Arguments with older friends or treating friendships only as business.",
            wealthAndCareer = "Tech startups, real estate projects, venture funds, and scaling businesses.",
            karmicAdvice = "Celebrate your wins with your team; shared success builds lifelong loyalty."
        ))

        put("mars_12", PlanetHouseInsight(
            title = "The Focused Strategist",
            prediction = "Your drive works best in quiet settings, foreign countries, or behind the scenes. You don't need to show off your plans to everyone. You work quietly and surprise people with finished, high-quality results.",
            superpower = "Quiet execution, foreign operations, and personal discipline.",
            watchOut = "Bottling up frustration or irregular sleeping habits.",
            wealthAndCareer = "Foreign projects, medical research, maritime roles, and security tech.",
            karmicAdvice = "Daily physical exercise or running keeps your mind calm and focused."
        ))

        put("mars_2", PlanetHouseInsight(
            title = "The Bold Earner",
            prediction = "You are driven to build financial independence and earn well. You speak directly and honestly, saying exactly what you mean without beating around the bush. You work hard to protect your family's savings.",
            superpower = "Direct negotiation, financial drive, and fierce loyalty.",
            watchOut = "Speaking too bluntly when upset, which can hurt feelings.",
            wealthAndCareer = "Engineering, property trading, finance, and technical commerce.",
            karmicAdvice = "A gentle tone works wonders; you can be honest without being sharp."
        ))

        put("mars_3", PlanetHouseInsight(
            title = "The Tactical Mind",
            prediction = "Mars is brilliant in the 3rd house. You have fast reflexes, sharp hands, and fearless communication. You love learning technical skills, coding, and building things. You never back down from a fair challenge.",
            superpower = "Fast action, technical skill, and persuasive debate.",
            watchOut = "Arguing with close friends or getting impatient over small delays.",
            wealthAndCareer = "Software engineering, digital skills, sales leadership, and media.",
            karmicAdvice = "Use your words to solve problems and inspire, not to win petty arguments."
        ))

        put("mars_4", PlanetHouseInsight(
            title = "The Property Builder",
            prediction = "You put intense drive into property, real estate, and protecting your home. While early domestic life can have strong personalities, you become a great builder of property and take immense pride in your house.",
            superpower = "Real estate skill, domestic protection, and construction planning.",
            watchOut = "Short temper at home or arguing over family matters.",
            wealthAndCareer = "Real estate development, construction, agriculture, and engineering.",
            karmicAdvice = "Keep your home environment peaceful; calmness at home brings success outside."
        ))

        put("mars_5", PlanetHouseInsight(
            title = "The Passionate Creator",
            prediction = "You bring high energy and passion to your creative projects, hobbies, and sports. You hate boring, repetitive work and love competitive challenges where you can prove your skill and speed.",
            superpower = "Fast creative execution, competitive gaming/trading, and energetic drive.",
            watchOut = "Rushing into risky financial bets or arguing in romance.",
            wealthAndCareer = "Tech products, trading, sports, cinema, and modern business.",
            karmicAdvice = "Pair your bold ideas with solid research; patience makes courage profitable."
        ))

        put("mars_6", PlanetHouseInsight(
            title = "The Crisis Winner",
            prediction = "One of Mars's best houses. You have immense stamina to crush competition, workplace hurdles, and stressful deadlines. When a crisis occurs, you take control and resolve it with surgical precision.",
            superpower = "Winning over competition and solving high-stress challenges.",
            watchOut = "Working until exhaustion or creating unnecessary friction.",
            wealthAndCareer = "Litigation, surgery, corporate dispute resolution, and cybersecurity.",
            karmicAdvice = "Fight only battles that truly matter; save your energy for what builds your future."
        ))

        put("mars_7", PlanetHouseInsight(
            title = "The Dynamic Partner",
            prediction = "You bring passion and energy into your relationships and business deals. You need an equally ambitious, active partner. In business, you are a tough negotiator who works hard to secure the best deal.",
            superpower = "Tough negotiation and dynamic joint business.",
            watchOut = "Quick tempers in partnerships or competing with your partner.",
            wealthAndCareer = "Contract law, business partnerships, commercial brokerage, and trade.",
            karmicAdvice = "Work as a team with your partner; winning together is true partnership."
        ))

        put("mars_8", PlanetHouseInsight(
            title = "The Emergency Leader",
            prediction = "You have steady nerves in emergencies and difficult situations. Where others panic, you stay focused and take decisive action. You are great at handling deep research, crisis management, and complex financial problems.",
            superpower = "Staying calm in emergencies, mental grit, and quick recovery.",
            watchOut = "Taking physical risks or holding onto irritation.",
            wealthAndCareer = "Forensic audit, emergency work, venture assets, and research.",
            karmicAdvice = "Exercise regularly to release physical tension; a calm mind makes you invincible."
        ))

        put("mars_9", PlanetHouseInsight(
            title = "The Principled Crusader",
            prediction = "You are passionate about justice, fairness, and your core life principles. You take bold action to defend what is right. You love adventure sports, long-distance road trips, and challenging journeys.",
            superpower = "Passionate advocacy, courage of conviction, and ethical drive.",
            watchOut = "Getting into heated debates over beliefs or clashing with teachers.",
            wealthAndCareer = "International law, investigative work, engineering projects, and leadership.",
            karmicAdvice = "Stand for truth with calm wisdom; anger weakens a good argument."
        ))

        put("mercury_1", PlanetHouseInsight(
            title = "The Quick Wit",
            prediction = "You are youthful, smart, funny, and quick on your feet. Your brain processes information rapidly, and you express ideas with charm and humor. People love your conversational skills and curiosity.",
            superpower = "Fast thinking, charming speech, and quick learning.",
            watchOut = "Restless nerves or talking too fast without listening.",
            wealthAndCareer = "Media, writing, speaking, software development, marketing, and comedy.",
            karmicAdvice = "Take deep breaths; pairing your quick mind with calm listening makes you brilliant."
        ))

        put("mercury_10", PlanetHouseInsight(
            title = "The Articulate Manager",
            prediction = "Mercury in the 10th house makes you an articulate, organized professional. You excel at managing teams, corporate communications, and planning workflows. People respect your competence and clear presentation.",
            superpower = "Clear presentations, organized management, and professional communication.",
            watchOut = "Career anxiety or switching jobs too quickly.",
            wealthAndCareer = "Tech management, media, corporate strategy, public policy, and marketing.",
            karmicAdvice = "Speak calmly and clearly; a relaxed tone inspires confidence in your team."
        ))

        put("mercury_11", PlanetHouseInsight(
            title = "The Community Networker",
            prediction = "An awesome placement for making money through online communities, tech platforms, and smart alliances. You connect good people together and turn shared ideas into profitable digital ventures.",
            superpower = "Monetizing online networks and scaling commercial ideas.",
            watchOut = "Treating friendships solely as networking contacts.",
            wealthAndCareer = "Fintech platforms, digital agencies, angel syndicates, and online communities.",
            karmicAdvice = "Invest in real friendships; good friends are your greatest life support."
        ))

        put("mercury_12", PlanetHouseInsight(
            title = "The Creative Thinker",
            prediction = "Your mind works in intuitive, poetic, and creative ways. You do your best thinking in quiet rooms, research labs, or peaceful studios. You have a natural gift for fiction writing, creative arts, and research.",
            superpower = "Creative intuition, imaginative writing, and focused quiet research.",
            watchOut = "Worrying in bed before sleep or keeping ideas to yourself.",
            wealthAndCareer = "Creative writing, film editing, foreign trade, scientific research, and design.",
            karmicAdvice = "Write down your ideas in a notebook before bed to keep your mind calm."
        ))

        put("mercury_2", PlanetHouseInsight(
            title = "The Financial Mind",
            prediction = "You have a sharp brain for numbers, money, and commercial deals. You understand pricing, trading, and budgeting easily. When you speak, you are polite, practical, and very persuasive in business.",
            superpower = "Smart financial thinking, persuasive speech, and bookkeeping.",
            watchOut = "Overthinking small expenses or worrying over market numbers.",
            wealthAndCareer = "Banking, accounting, wealth consulting, voice artistry, and trading.",
            karmicAdvice = "Honesty in commerce creates trusted wealth that keeps compounding."
        ))

        put("mercury_3", PlanetHouseInsight(
            title = "The Digital Communicator",
            prediction = "Mercury is at home in the 3rd house. You have great talent for writing, social media, coding, and networking. You understand internet culture and algorithms, turning ideas into engaging content effortlessly.",
            superpower = "Writing, digital media skills, and easy networking.",
            watchOut = "Information overload, gossiping, or doing too many things at once.",
            wealthAndCareer = "Journalism, blogging, software coding, publishing, and digital marketing.",
            karmicAdvice = "Focus deeply on one master project at a time to create something great."
        ))

        put("mercury_4", PlanetHouseInsight(
            title = "The Scholarly Mind",
            prediction = "Your home is full of books, laptops, and interesting ideas. You have a close intellectual bond with your family and love studying market trends or design from the comfort of your desk at home.",
            superpower = "Smart property analysis, studying, and organized home planning.",
            watchOut = "Overthinking emotional family matters with pure logic.",
            wealthAndCareer = "Remote tech work, online education, real estate analysis, and interior design.",
            karmicAdvice = "Listen with your heart at home; family feelings need warmth, not debate."
        ))

        put("mercury_5", PlanetHouseInsight(
            title = "The Smart Strategist",
            prediction = "You have a brilliant mind that combines creativity with logic. You excel at coding, stock market analysis, strategic games, and creative writing. You love clever humor and learning new skills.",
            superpower = "Strategic thinking, market analysis, and witty writing.",
            watchOut = "Over-analyzing romance or treating feelings like math problems.",
            wealthAndCareer = "Stock trading, algorithmic coding, game design, writing, and education.",
            karmicAdvice = "Leave room for feelings; the best parts of life cannot always be calculated."
        ))

        put("mercury_6", PlanetHouseInsight(
            title = "The Precision Problem Solver",
            prediction = "Mercury is exalted in the 6th house. You have sharp analytical accuracy and problem-solving skill. You spot the tiny mistake in a contract, budget, or code that everyone else missed in seconds.",
            superpower = "Catching small details, solving work disputes, and debugging systems.",
            watchOut = "Being too critical of colleagues or stressing over tiny flaws.",
            wealthAndCareer = "Legal consulting, medical diagnosis, cybersecurity, audit, and quality control.",
            karmicAdvice = "Celebrate progress instead of demanding 100% perfection every single day."
        ))

        put("mercury_7", PlanetHouseInsight(
            title = "The Fair Negotiator",
            prediction = "You value lively conversation, mental connection, and fairness in marriage and business. You are a natural mediator who understands both sides of an argument, making you great at customer deals and contracts.",
            superpower = "Friendly negotiation, mediation, and customer communication.",
            watchOut = "Indecisiveness or playing devil's advocate too often.",
            wealthAndCareer = "Business consulting, corporate law, public relations, and trade partnerships.",
            karmicAdvice = "Listen with empathy; genuine understanding closes deals faster than logic."
        ))

        put("mercury_8", PlanetHouseInsight(
            title = "The Data Detective",
            prediction = "Your mind loves digging into hidden facts, data analytics, research, and mysteries. You uncover confidential patterns, decode market trends, and handle research that others find too complicated.",
            superpower = "Research depth, data analytics, and spotting hidden patterns.",
            watchOut = "Overthinking hidden motives or getting mentally exhausted.",
            wealthAndCareer = "Data science, cybersecurity, forensic accounting, insurance, and research.",
            karmicAdvice = "Use your analytical gift to help and heal; clarity brings peace."
        ))

        put("mercury_9", PlanetHouseInsight(
            title = "The Broad Scholar",
            prediction = "You have a broad, curious mind that loves learning about world cultures, law, languages, and philosophies. You enjoy writing, publishing, and explaining deep concepts in simple, enjoyable words.",
            superpower = "Higher studies, language skills, and clear philosophical writing.",
            watchOut = "Reading too many topics without applying them practically.",
            wealthAndCareer = "University teaching, law, publishing, translation, and cultural travel.",
            karmicAdvice = "Turn knowledge into simple action; a little practice is worth a library of books."
        ))

        put("moon_1", PlanetHouseInsight(
            title = "The Empathetic Soul",
            prediction = "You have a gentle, magnetic personality and expressive eyes. You can instantly feel the mood of any room you enter. People feel comfortable opening up to you. Your creativity and imagination are rich and boundless.",
            superpower = "High emotional intelligence, creative charm, and intuitive people skills.",
            watchOut = "Mood swings or taking on other people's emotional worries.",
            wealthAndCareer = "Public relations, design, hospitality, psychology, and creative arts.",
            karmicAdvice = "Set healthy emotional boundaries; protect your own peace while caring for others."
        ))

        put("moon_10", PlanetHouseInsight(
            title = "The Respected Leader",
            prediction = "Moon at the top of your chart gives strong public charm and a respected name. People like working with you because you treat your team with empathy and fairness. Your career grows through public trust and genuine care.",
            superpower = "Public charm, empathetic leadership, and building trust.",
            watchOut = "Taking work criticisms too personally.",
            wealthAndCareer = "Public management, media, healthcare leadership, branding, and education.",
            karmicAdvice = "Lead with both kindness and clarity; clear boundaries earn lasting respect."
        ))

        put("moon_11", PlanetHouseInsight(
            title = "The Social Magnet",
            prediction = "A wonderful placement for wealth and happy friendships. You attract warm, supportive friends who treat you like family. Money comes through community projects, collaborative work, and fulfilling your life hopes.",
            superpower = "Building warm friendships and attracting collaborative wealth.",
            watchOut = "Getting caught in friend drama or lending money impulsively.",
            wealthAndCareer = "Community businesses, online platforms, networking, and creative groups.",
            karmicAdvice = "Keep your friendships genuine; loyal friends are the real wealth of life."
        ))

        put("moon_12", PlanetHouseInsight(
            title = "The Quiet Dreamer",
            prediction = "You have a gentle, artistic soul that needs quiet time alone to recharge. Your dream life is rich and meaningful. You feel very peaceful in foreign cities, near water, or during calm evening walks in nature.",
            superpower = "Deep creativity, good sleep intuition, and peaceful solitude.",
            watchOut = "Feeling distant from everyday tasks or oversleeping.",
            wealthAndCareer = "Creative writing, film, music, foreign companies, and wellness retreats.",
            karmicAdvice = "Make quiet time a daily joy; peaceful silence recharges your creativity."
        ))

        put("moon_2", PlanetHouseInsight(
            title = "The Caring Earner",
            prediction = "You have a warm, pleasant voice and care deeply about family well-being. Your finances stay healthy through family support and careful savings. When you speak, people find your words comforting and sensible.",
            superpower = "Comforting speech, sound savings instincts, and family harmony.",
            watchOut = "Shopping when feeling emotional or worrying over monthly budgets.",
            wealthAndCareer = "Family business, finance, food, voice work, and counseling.",
            karmicAdvice = "Trust that life provides what you need; focus on gratitude every day."
        ))

        put("moon_3", PlanetHouseInsight(
            title = "The Creative Storyteller",
            prediction = "Your mind is curious, quick, and full of imaginative ideas. You are great at expressing feelings through writing, talking, and digital media. You love short road trips, exploring new places, and staying in touch with close friends.",
            superpower = "Engaging storytelling, friendly communication, and quick ideas.",
            watchOut = "Restless thoughts or reacting quickly to small criticisms.",
            wealthAndCareer = "Content writing, journalism, marketing, social media, and podcasting.",
            karmicAdvice = "Finish one creative project before starting the next; focus makes ideas real."
        ))

        put("moon_4", PlanetHouseInsight(
            title = "The Peaceful Sanctuary",
            prediction = "Moon is in its happiest home here. You have a deep bond with your mother, home, and roots. You create a warm, comfortable living space where everyone feels peaceful. Your intuition is gentle, wise, and grounded.",
            superpower = "Creating a loving home, emotional calm, and property luck.",
            watchOut = "Worrying too much about family or holding onto past memories.",
            wealthAndCareer = "Real estate, interior design, education, hospitality, and home business.",
            karmicAdvice = "Keep your home calm and clutter-free; a peaceful home brings a peaceful mind."
        ))

        put("moon_5", PlanetHouseInsight(
            title = "The Intuitive Creator",
            prediction = "You have a playful, artistic soul with great intuition. You love cinema, music, arts, and joyful hobbies. Your gut feeling about people and investments is often surprisingly accurate. Children and creative work bring you deep joy.",
            superpower = "Creative imagination, good gut instincts, and warmth with people.",
            watchOut = "Getting overly emotional in romance or making bets on pure mood.",
            wealthAndCareer = "Entertainment, arts, teaching, content design, and early-stage investments.",
            karmicAdvice = "Practice your creative skills regularly; regular habits make talent shine."
        ))

        put("moon_6", PlanetHouseInsight(
            title = "The Caring Helper",
            prediction = "You have a natural urge to help people, care for others, and solve practical daily problems. You are great at healthcare, client service, and team care. You feel best when your daily work makes someone's life easier.",
            superpower = "Caring problem solving and keeping daily routines smooth.",
            watchOut = "Taking work stress home or neglecting your own diet.",
            wealthAndCareer = "Healthcare, human resources, dispute care, and wellness consulting.",
            karmicAdvice = "Take care of your own health first; you can only help others when you feel well."
        ))

        put("moon_7", PlanetHouseInsight(
            title = "The Loving Partner",
            prediction = "You look for deep emotional care, friendship, and mutual respect in relationships. You are very popular with the public and customers because you genuinely listen. A happy relationship gives you huge confidence in your career.",
            superpower = "Gentle diplomacy, public popularity, and building loving bonds.",
            watchOut = "Depending too much on others for your happiness.",
            wealthAndCareer = "Customer experience, public consulting, partnership business, and counseling.",
            karmicAdvice = "Love yourself first; when you are content inside, your relationships thrive."
        ))

        put("moon_8", PlanetHouseInsight(
            title = "The Deep Mystic",
            prediction = "You have incredible psychic intuition and understand what people feel without them saying a word. While life tests your emotions with sudden changes early on, you build unmatched inner strength and emotional wisdom.",
            superpower = "Deep intuition, emotional healing, and spotting hidden truths.",
            watchOut = "Overthinking or worrying about things going wrong.",
            wealthAndCareer = "Research, data analysis, psychology, wealth management, and astrology.",
            karmicAdvice = "Trust the journey of life; every big change makes room for a better chapter."
        ))

        put("moon_9", PlanetHouseInsight(
            title = "The Hopeful Traveler",
            prediction = "You have a hopeful, philosophical outlook on life. You love foreign travel, learning about different cultures, and seeking life wisdom. Good luck often comes through mentors, journeys, and keeping a positive attitude.",
            superpower = "Positive outlook, spiritual wisdom, and good travel fortune.",
            watchOut = "Daydreaming too much instead of taking practical action.",
            wealthAndCareer = "Higher education, travel, publishing, consulting, and mentoring.",
            karmicAdvice = "Practice simple daily kindness; it is the most powerful philosophy in the world."
        ))

        put("neptune_1", PlanetHouseInsight(
            title = "The Creative Dreamer",
            prediction = "You have a gentle, artistic presence with deep imagination. Your sensitivity to music, visual art, and feelings is profound. You are a channel for creative and peaceful inspiration.",
            superpower = "Artistic imagination, musical sensitivity, and deep empathy.",
            watchOut = "Daydreaming too much or losing touch with practical routines.",
            wealthAndCareer = "Cinema, music, photography, design, and healing arts.",
            karmicAdvice = "Keep your feet on the ground while you let your imagination soar."
        ))

        put("pluto_1", PlanetHouseInsight(
            title = "The Resilient Power",
            prediction = "You have magnetic personal presence and strong psychological depth. You go through big personal renewals in life, coming out of every challenge with immense power and wisdom.",
            superpower = "Inner resilience, psychological depth, and uncovering truth.",
            watchOut = "Trying to control everything or holding onto suspicion.",
            wealthAndCareer = "Executive leadership, deep research, crisis turnaround, and forensics.",
            karmicAdvice = "True power is calm mastery over yourself, not controlling others."
        ))

        put("rahu_1", PlanetHouseInsight(
            title = "The Bold Rebel",
            prediction = "You have a unique personal style and a magnetic presence. You do not like following old rules and love inventing your own way. You want to make a big name in the world, and people remember you wherever you go.",
            superpower = "Strong charisma and fearless self-reinvention.",
            watchOut = "Overthinking your image or feeling restless.",
            wealthAndCareer = "Media, tech, personal brands, and independent business.",
            karmicAdvice = "True confidence comes from within; just be yourself."
        ))

        put("rahu_10", PlanetHouseInsight(
            title = "The Ambitious Trailblazer",
            prediction = "You have a strong drive to build a successful career and make your family proud. You don't want an ordinary 9-to-5 job; you want leadership, authority, and influence. You often rise fast by thinking outside the box.",
            superpower = "High ambition, leadership drive, and modern work style.",
            watchOut = "Work stress and forgetting to spend time with family.",
            wealthAndCareer = "Business leadership, technology management, politics, and media.",
            karmicAdvice = "Work with clean ethics; a clean name is your biggest lifelong asset."
        ))

        put("rahu_11", PlanetHouseInsight(
            title = "The Network Multiplier",
            prediction = "One of the best placements for big money and high income. You know how to connect with influential people and turn networks into profitable opportunities. Wealth comes to you through multiple income streams and smart teamwork.",
            superpower = "Turning connections into big profits and reaching major life goals.",
            watchOut = "Relying on fake friends or chasing money without a break.",
            wealthAndCareer = "Tech platforms, investment groups, large businesses, and social networks.",
            karmicAdvice = "Share your good fortune; helping friends grow keeps your own income steady."
        ))

        put("rahu_12", PlanetHouseInsight(
            title = "The Global Visionary",
            prediction = "You have deep imagination, vivid dreams, and a natural attraction to foreign countries and quiet places. While you can sometimes spend money quickly, you feel most peaceful when you take quiet time to reflect and recharge.",
            superpower = "Deep creativity, good intuition, and thriving in foreign cities.",
            watchOut = "Overspending on whims and irregular sleep routines.",
            wealthAndCareer = "Foreign jobs, film, animation, remote tech, and spiritual work.",
            karmicAdvice = "A simple 10-minute meditation each morning gives you calm focus all day."
        ))

        put("rahu_2", PlanetHouseInsight(
            title = "The Wealth Builder",
            prediction = "You have a sharp eye for making money and building assets. You can earn through modern avenues, online businesses, foreign trade, or investments. When you speak in meetings or deals, your words carry persuasive power.",
            superpower = "Clever money management and persuasive talking.",
            watchOut = "Impulsive spending or speaking too harshly when angry.",
            wealthAndCareer = "Online businesses, international trade, investments, and voice work.",
            karmicAdvice = "Speak kindly; honest speech builds wealth that lasts for generations."
        ))

        put("rahu_3", PlanetHouseInsight(
            title = "The Tech Communicator",
            prediction = "You are brave, mentally sharp, and quick with your hands and words. You love digital tools, internet culture, writing, and networking. You are never scared of taking smart risks and love finding clever shortcuts to success.",
            superpower = "Quick thinking, digital skills, and fearless initiative.",
            watchOut = "Arguments with close peers or doing too many things at once.",
            wealthAndCareer = "Startups, media, IT, digital marketing, and sales.",
            karmicAdvice = "Focus your energy on one big goal at a time to get real results."
        ))

        put("rahu_4", PlanetHouseInsight(
            title = "The Modern Homemaker",
            prediction = "You love modern, tech-enabled homes and comfortable living spaces. You may live away from your hometown or travel abroad often. You like breaking away from strict family traditions to design your own modern lifestyle.",
            superpower = "Building modern homes and thriving in new cities.",
            watchOut = "Feeling emotionally unsettled or restless at home.",
            wealthAndCareer = "Property, interior design, cars, and foreign investments.",
            karmicAdvice = "Peace of mind starts inside; take quiet time daily to relax."
        ))

        put("rahu_5", PlanetHouseInsight(
            title = "The Speculative Innovator",
            prediction = "You have a sharp, restless mind that loves modern ideas. You are drawn to new technology, machine learning, coding, and stock or crypto trading. You spot market trends years ahead of others. In love, you prefer exciting, unconventional connections.",
            superpower = "Spotting market trends and thinking 5 years ahead.",
            watchOut = "Impulsive gambling, trading on hype, or getting overly attached.",
            wealthAndCareer = "Fintech, stock market trading, machine learning, media, and tech startups.",
            karmicAdvice = "Patience and risk management turn quick gains into real wealth."
        ))

        put("rahu_6", PlanetHouseInsight(
            title = "The Problem Solver",
            prediction = "You have huge stamina to fight tough situations, work pressure, and competitors. When a crisis happens, you stay calm and find a clever way out. Rivals usually back off because you simply outwork and outsmart them.",
            superpower = "Beating competition and solving tough work problems.",
            watchOut = "Working too much and ignoring rest or stomach health.",
            wealthAndCareer = "Law, medical fields, cybersecurity, auditing, and corporate crisis roles.",
            karmicAdvice = "Help those who need support; kindness makes your victories sweeter."
        ))

        put("rahu_7", PlanetHouseInsight(
            title = "The Global Partner",
            prediction = "You are drawn to partners who are unique, open-minded, or from different cultural backgrounds. You get bored of predictable routines. In business, you are great at making deals, partnerships, and understanding public demand.",
            superpower = "Spotting good business deals and understanding people.",
            watchOut = "Expectations that are too high, or rushing into relationships.",
            wealthAndCareer = "Consulting, public relations, joint ventures, and international trade.",
            karmicAdvice = "Keep communication simple and honest with your partner every day."
        ))

        put("rahu_8", PlanetHouseInsight(
            title = "The Deep Investigator",
            prediction = "You love digging deep into secrets, hidden facts, research, and how money works behind the scenes. You have strong gut feelings and can instantly tell when someone is lying. You bounce back stronger from every hard phase in life.",
            superpower = "Strong intuition, crisis handling, and seeing hidden patterns.",
            watchOut = "Getting suspicious easily or keeping too many secrets.",
            wealthAndCareer = "Research, data analytics, venture capital, audit, and astrology.",
            karmicAdvice = "Trust your inner strength; every challenge in life clears the way for a fresh start."
        ))

        put("rahu_9", PlanetHouseInsight(
            title = "The Free Thinker",
            prediction = "You like to question beliefs and find your own life truth. You love foreign travel, learning from diverse cultures, and picking up useful knowledge from everywhere. Your worldview is modern, open-minded, and friendly.",
            superpower = "Open-minded learning and connecting with diverse people.",
            watchOut = "Arguing over small beliefs or lacking patience with teachers.",
            wealthAndCareer = "Higher education, travel, publishing, and international consulting.",
            karmicAdvice = "Respect old wisdom while you explore new horizons."
        ))

        put("saturn_1", PlanetHouseInsight(
            title = "The Steady Achiever",
            prediction = "You are mature, dependable, and sensible. Life taught you responsibility early on, making you very strong inside. While things might start slowly in your twenties, your success, respect, and confidence grow massively with age.",
            superpower = "Rock-solid discipline and long-term patience.",
            watchOut = "Being too hard on yourself or worrying too much.",
            wealthAndCareer = "Engineering, management, administration, law, and building long-term business.",
            karmicAdvice = "Celebrate small wins; life is a journey to enjoy, not just a duty to carry."
        ))

        put("saturn_10", PlanetHouseInsight(
            title = "The Executive Pillar",
            prediction = "Saturn is in its natural home here. You are born to climb the ladder of career success through pure merit and hard work. You earn every promotion with real competence, building a strong, lasting reputation by your late thirties.",
            superpower = "Natural executive leadership and building lasting organizations.",
            watchOut = "Becoming too strict at work or ignoring your personal life.",
            wealthAndCareer = "Top management, government work, large enterprise, and institutional head roles.",
            karmicAdvice = "Lead with kindness and support your juniors; people remember leaders who lifted them up."
        ))

        put("saturn_11", PlanetHouseInsight(
            title = "The Compounding Master",
            prediction = "An excellent placement for wealth. Saturn in the 11th house grows your income and investments steadily over time. You prefer a small circle of loyal, genuine friends rather than big crowds, and your elder mentors support you well.",
            superpower = "Steady compounding of wealth and trusted long-term friendships.",
            watchOut = "Feeling left out in social groups or expecting returns too fast.",
            wealthAndCareer = "Blue-chip investments, real estate funds, big companies, and industry bodies.",
            karmicAdvice = "Support younger people in your field; mentoring others brings lasting good karma."
        ))

        put("saturn_12", PlanetHouseInsight(
            title = "The Peaceful Contemplative",
            prediction = "You have a deep inner mind that does great work in quiet spaces and behind the scenes. You don't need constant social noise to feel happy. You like peaceful reflection, research, and travel to serene places.",
            superpower = "Working well in solitude and staying calm during quiet phases.",
            watchOut = "Isolating yourself too much when feeling low.",
            wealthAndCareer = "Research labs, foreign institutions, hospitals, and silent investments.",
            karmicAdvice = "Quiet time is your strength; use it to recharge your energy every week."
        ))

        put("saturn_2", PlanetHouseInsight(
            title = "The Careful Saver",
            prediction = "You respect money and never like wasting it on silly things. You prefer safe, long-term investments like property, fixed savings, and steady compounding. When you speak, you choose your words carefully and mean what you say.",
            superpower = "Smart saving, disciplined budgeting, and trustworthy speech.",
            watchOut = "Worrying unnecessarily about money even when you have enough.",
            wealthAndCareer = "Banking, finance, property, traditional business, and accounting.",
            karmicAdvice = "Spend a little on small joys with family; wealth is meant to bring comfort."
        ))

        put("saturn_3", PlanetHouseInsight(
            title = "The Patient Craftsman",
            prediction = "You believe in hard work, practice, and practical skills. You don't depend on quick luck, you prepare so well that you naturally succeed. You are great with technical details, coding, research, or structured writing.",
            superpower = "Deep concentration, practical skills, and calm courage.",
            watchOut = "Overthinking before starting or being blunt with siblings.",
            wealthAndCareer = "Software coding, engineering, technical writing, and logistics.",
            karmicAdvice = "Trust what you have prepared and share your ideas without hesitating."
        ))

        put("saturn_4", PlanetHouseInsight(
            title = "The Quiet Rock",
            prediction = "You learned emotional independence early, often carrying family responsibilities young. Real peace of mind, property ownership, and home comfort bloom solidly in your thirties and forties. You love having a private, quiet sanctuary.",
            superpower = "Inner emotional strength and smart, patient property buying.",
            watchOut = "Holding onto old family hurt or feeling lonely at home.",
            wealthAndCareer = "Real estate, construction, manufacturing, and agricultural assets.",
            karmicAdvice = "Let go of childhood worries; the home you build in adulthood will be happy and peaceful."
        ))

        put("saturn_5", PlanetHouseInsight(
            title = "The Disciplined Creator",
            prediction = "You treat creative work, studies, and investments seriously. Instead of relying on random guesses, you study hard and follow proven systems. In love, you prefer loyal, long-term commitment over casual dating.",
            superpower = "Mastering difficult subjects and disciplined long-term investing.",
            watchOut = "Being too strict with creative ideas or keeping your feelings too guarded.",
            wealthAndCareer = "Long-term stock holding, teaching, research, and technical fields.",
            karmicAdvice = "Allow yourself to have fun and make small mistakes; creativity loves a light heart."
        ))

        put("saturn_6", PlanetHouseInsight(
            title = "The Tireless Worker",
            prediction = "One of the best houses for Saturn. You have incredible stamina to handle daily routines, work pressure, and tough problems without complaining. Rivals and workplace challenges slowly fade away against your steady determination.",
            superpower = "Strong daily discipline and handling hard problems with calm.",
            watchOut = "Working too late and forgetting to take breaks.",
            wealthAndCareer = "Healthcare, dispute resolution, law, operations, and team leadership.",
            karmicAdvice = "Rest is also part of productivity; give your body proper sleep every night."
        ))

        put("saturn_7", PlanetHouseInsight(
            title = "The Loyal Partner",
            prediction = "You look for loyalty, honesty, and maturity in marriage and business. You may marry slightly later or choose a partner who is grounded and career-minded. Once committed, your relationship is built to last through thick and thin.",
            superpower = "Absolute loyalty and fair, honest agreements.",
            watchOut = "Being too cold or treating personal relationships like business deals.",
            wealthAndCareer = "Legal contracts, commercial partnerships, and long-term joint ventures.",
            karmicAdvice = "Express warmth and affection openly; small sweet words keep love alive."
        ))

        put("saturn_8", PlanetHouseInsight(
            title = "The Resilient Survivor",
            prediction = "Saturn here gives you a long life, strong nerves, and the ability to stay calm in big crises. You know how to manage finances, taxes, and family assets sensibly. When life throws sudden changes, you adapt and come out stronger.",
            superpower = "Staying calm in emergencies and managing complex assets.",
            watchOut = "Worrying about the future or trying to control everything.",
            wealthAndCareer = "Risk management, auditing, family trusts, taxation, and research.",
            karmicAdvice = "Accept changes naturally; when one door closes, a better one always opens."
        ))

        put("saturn_9", PlanetHouseInsight(
            title = "The Wise Scholar",
            prediction = "You build your principles on real experience rather than blind belief. You respect honesty, tradition, and good education. Your luck and career respect grow steadily as you earn your credentials step by step.",
            superpower = "High moral standing, reliable knowledge, and practical wisdom.",
            watchOut = "Being too strict or cynical about new ideas.",
            wealthAndCareer = "Teaching, university roles, law, ethics, and book publishing.",
            karmicAdvice = "Stay humble as you learn; the wisest person is always ready to learn something new."
        ))

        put("sun_1", PlanetHouseInsight(
            title = "The Natural Leader",
            prediction = "You have a bright aura, natural authority, and a proud sense of self-respect. You hate being micro-managed and love taking the lead. People instinctively look to you for direction when decisions need to be made.",
            superpower = "Strong leadership, dignified presence, and clear decision-making.",
            watchOut = "Being too proud or getting impatient with slower colleagues.",
            wealthAndCareer = "Business owner, executive manager, administrative head, and public roles.",
            karmicAdvice = "Lead with generosity and a warm smile; a true leader makes others feel strong too."
        ))

        put("sun_10", PlanetHouseInsight(
            title = "The Peak Authority (Digbala)",
            prediction = "The Sun at the top of your chart gives peak directional strength. You are born to lead, hold authority, and build a respected name in your career. You do not settle for average work and naturally rise to senior roles.",
            superpower = "Executive command, high reputation, and strategic leadership.",
            watchOut = "Being too strict with juniors or working all the time.",
            wealthAndCareer = "C-suite leadership, government administration, and top business roles.",
            karmicAdvice = "Use your authority to help your team grow; a good leader creates more leaders."
        ))

        put("sun_11", PlanetHouseInsight(
            title = "The Big Ambition Achiever",
            prediction = "One of the best wealth houses for the Sun. You easily attract influential, successful friends and mentors who help you reach your goals. Your career earns you strong profits and the ability to fulfill big life dreams.",
            superpower = "Achieving big life goals and building profitable networks.",
            watchOut = "Choosing friends only for business benefit.",
            wealthAndCareer = "Large companies, business networks, venture funds, and social leadership.",
            karmicAdvice = "Use your success to support your community; shared prosperity grows the fastest."
        ))

        put("sun_12", PlanetHouseInsight(
            title = "The Quiet Sovereign",
            prediction = "Your true strength is internal and reflective. You do your best work behind the scenes, in foreign countries, or in peaceful research settings. You find real happiness through meditation, quiet travel, and helping people quietly.",
            superpower = "Inner peace, independent strength, and thriving abroad.",
            watchOut = "Feeling misunderstood in your hometown or escaping into daydreaming.",
            wealthAndCareer = "Foreign companies, remote research, institutions, and spiritual work.",
            karmicAdvice = "Spend time in quiet nature regularly; your inner calm is your greatest power."
        ))

        put("sun_2", PlanetHouseInsight(
            title = "The Respected Provider",
            prediction = "You have a clear, firm voice and take pride in your family honor and financial strength. You want to build solid assets and earn through honest, reputable work. People listen attentively when you speak in family or business meetings.",
            superpower = "Authoritative speaking and steady wealth creation.",
            watchOut = "Sounding blunt at home or being overly proud of wealth.",
            wealthAndCareer = "Finance, management, family business, and government commerce.",
            karmicAdvice = "Speak gently with loved ones; kind words protect family harmony."
        ))

        put("sun_3", PlanetHouseInsight(
            title = "The Brave Initiator",
            prediction = "You have huge courage, energy, and a bold communication style. You don't wait for luck to strike, you take initiative and get things done. You do very well in competitive work where quick decisions bring success.",
            superpower = "Taking bold initiative and inspiring people with words.",
            watchOut = "Getting impatient or dominating close peers.",
            wealthAndCareer = "Media, digital content, sales leadership, sports, and business ventures.",
            karmicAdvice = "Use your courage to stand up for people who cannot fight for themselves."
        ))

        put("sun_4", PlanetHouseInsight(
            title = "The Family Anchor",
            prediction = "Your self-respect is closely tied to your home, family reputation, and property. You want a dignified, spacious living space where everyone feels secure. You protect your loved ones fiercely and value ancestral traditions.",
            superpower = "Family leadership and building valuable property assets.",
            watchOut = "Trying to control everything at home or getting defensive.",
            wealthAndCareer = "Real estate, construction, family assets, and public administration.",
            karmicAdvice = "A warm home runs on love, not rules; listen openly to your family's feelings."
        ))

        put("sun_5", PlanetHouseInsight(
            title = "The Creative Mind",
            prediction = "The Sun shines brightly in the 5th house. You have a sharp brain, natural creative flair, and an instinct for smart investments. You love learning, mentoring, and being appreciated for your original ideas.",
            superpower = "Creative intelligence, strategic planning, and natural teaching ability.",
            watchOut = "Taking risky bets just on pride, or ego clashes with loved ones.",
            wealthAndCareer = "Investments, creative direction, education, cinema, and leadership.",
            karmicAdvice = "Create things that inspire and help people; true talent speaks for itself."
        ))

        put("sun_6", PlanetHouseInsight(
            title = "The Problem Crusher",
            prediction = "A powerful Vedic placement. The Sun here easily clears away rivals, debts, and workplace obstacles. You have a strong work ethic and shine brightest when fixing difficult problems that others gave up on.",
            superpower = "Overcoming competition and solving high-pressure crises.",
            watchOut = "Taking on unnecessary arguments just to prove a point.",
            wealthAndCareer = "Law, medical administration, public dispute management, and consulting.",
            karmicAdvice = "Forgiving someone is a sign of strength; win hearts, not just arguments."
        ))

        put("sun_7", PlanetHouseInsight(
            title = "The Dignified Partner",
            prediction = "You seek partners who have strong character, good social standing, and self-respect. In business, you do well in public deals and partnerships. Your growth lies in sharing power equally with your partner without ego clashes.",
            superpower = "Public relations and building respected partnerships.",
            watchOut = "Ego friction in marriage or wanting to have the final say.",
            wealthAndCareer = "Business alliances, consulting, corporate law, and trade.",
            karmicAdvice = "Respect your partner's opinions; two equal partners make an unstoppable team."
        ))

        put("sun_8", PlanetHouseInsight(
            title = "The Resilient Transformer",
            prediction = "You have a deep, quiet personal power that grows through life's trials. You understand secrets, hidden finances, and psychology well. When sudden challenges happen, you handle them with dignity and come out stronger.",
            superpower = "Mental toughness, crisis management, and seeing through secrets.",
            watchOut = "Holding grudges or trying to keep too much inside.",
            wealthAndCareer = "Research, corporate restructuring, wealth trusts, and forensics.",
            karmicAdvice = "Let go of things you cannot control; your inner strength will always carry you through."
        ))

        put("sun_9", PlanetHouseInsight(
            title = "The Principled Guide",
            prediction = "A very fortunate placement. You have a natural respect for honesty, higher education, and good morals. People trust your guidance, and good opportunities open for you through mentors, travel, and honest living.",
            superpower = "High moral standing, good luck, and inspiring guidance.",
            watchOut = "Being overly rigid about personal opinions.",
            wealthAndCareer = "Higher education, law, publishing, and international roles.",
            karmicAdvice = "Live by your values quietly; your actions inspire people more than words."
        ))

        put("uranus_1", PlanetHouseInsight(
            title = "The Bold Innovator",
            prediction = "You bring fresh originality into every room and hate being ordinary. You think years ahead of your time, love personal freedom, and enjoy modern technological breakthroughs.",
            superpower = "Creative disruption, original ideas, and inventive thinking.",
            watchOut = "Acting on sudden impulse or rebelling just for the sake of it.",
            wealthAndCareer = "Frontier tech, software, aviation, and progressive innovation.",
            karmicAdvice = "Pair your bold ideas with practical execution to make real change."
        ))

        put("uranus_2", PlanetHouseInsight(
            title = "The Unconventional Earner",
            prediction = "Your relationship with money is non-traditional. You may experience sudden shifts in income, but you also possess remarkable genius for monetizing cutting-edge skills, digital inventions, and modern freelance economies.",
            superpower = "Inventive income generation, financial adaptability, and valuing freedom over material clutter.",
            watchOut = "Erratic spending spikes or resisting sound financial budgeting.",
            wealthAndCareer = "Tech ventures, electronic trading, digital media, and independent consulting.",
            karmicAdvice = "True financial freedom is built on self-discipline, not unpredictable swings."
        ))

        put("uranus_3", PlanetHouseInsight(
            title = "The Electric Thinker",
            prediction = "Your mind operates at lightning speed, connecting disparate ideas with startling originality. Your communication is frank, progressive, and intellectually provocative, making you an exceptional voice for modern concepts.",
            superpower = "Rapid conceptual synthesis, inventive writing, and speaking ahead of your time.",
            watchOut = "Restless mental exhaustion or speaking with blunt impatience.",
            wealthAndCareer = "Digital publishing, software architecture, podcasting, journalism, and tech communications.",
            karmicAdvice = "Slow your speech so others have time to absorb your visionary insights."
        ))

        put("uranus_4", PlanetHouseInsight(
            title = "The Autonomous Anchor",
            prediction = "Your concept of home is unique and untethered from convention. You need personal space and modern autonomy in your domestic life, often creating living environments that feel futuristic, artistic, or cosmopolitan.",
            superpower = "Emotional self-sufficiency, building an unconventional sanctuary, and breaking outmoded ancestral patterns.",
            watchOut = "Domestic restlessness or feeling perpetually uprooted.",
            wealthAndCareer = "Smart home tech, sustainable architecture, remote global living, and design.",
            karmicAdvice = "Home is an internal state of peace; anchor yourself from within."
        ))

        put("uranus_5", PlanetHouseInsight(
            title = "The Radical Creator",
            prediction = "Your creative impulses are bold, eccentric, and thoroughly modern. In romance, you are attracted to people who break the mold, valuing mental stimulation and individual freedom far above traditional courtship rituals.",
            superpower = "Avant-garde artistic expression, playful genius, and unconventional creative risk-taking.",
            watchOut = "Emotional detachment in romantic bonds or getting bored too quickly.",
            wealthAndCareer = "Game design, modern arts, speculative tech investing, cinema, and digital entertainment.",
            karmicAdvice = "Allow your heart to be as vulnerable as your imagination is daring."
        ))

        put("uranus_6", PlanetHouseInsight(
            title = "The Workflow Disruptor",
            prediction = "You cannot thrive inside rigid, clock-punching corporate routines. You excel when given autonomy to overhaul broken workflows, automate repetitive tasks, and pioneer forward-thinking health and wellness routines.",
            superpower = "Workflow automation, systemic troubleshooting, and unconventional problem-solving.",
            watchOut = "Nervous tension from erratic schedules or chronic over-stimulation.",
            wealthAndCareer = "Systems engineering, bio-hacking, freelance consulting, and operations optimization.",
            karmicAdvice = "Structure your day to give your nervous system regular stillness."
        ))

        put("uranus_7", PlanetHouseInsight(
            title = "The Liberated Partner",
            prediction = "You require total intellectual freedom and mutual respect in partnerships. You are drawn to brilliant, unconventional partners who have their own distinct life missions, refusing to be stifled by standard societal expectations.",
            superpower = "Non-possessive love, egalitarian partnership, and stimulating alliances.",
            watchOut = "Creating distance whenever emotional intimacy demands vulnerability.",
            wealthAndCareer = "Strategic joint ventures, progressive legal mediation, and international partnerships.",
            karmicAdvice = "Commitment and personal freedom can coexist when communication is completely transparent."
        ))

        put("uranus_8", PlanetHouseInsight(
            title = "The Intuitive Codebreaker",
            prediction = "You have an uncanny ability to dissect hidden systems, taboos, and complex psychological undercurrents. When sudden life disruptions arrive, you adapt with electric speed, transforming challenges into breakthrough reinventions.",
            superpower = "Crisis agility, psychological penetration, and uncovering hidden technological or financial patterns.",
            watchOut = "Sudden financial splits or keeping secret emotional walls.",
            wealthAndCareer = "Cryptocurrency, forensic investigation, depth psychology, and venture restructuring.",
            karmicAdvice = "Release the urge to anticipate every shock; trust your resilience."
        ))

        put("uranus_9", PlanetHouseInsight(
            title = "The Paradigm Shifter",
            prediction = "You question orthodox doctrines and traditional belief systems instinctively. You are drawn to futuristic philosophies, unconventional global travel, and cutting-edge academic paradigms that expand human consciousness.",
            superpower = "Visionary worldviews, cultural boundary crossing, and intellectual fearlessness.",
            watchOut = "Intellectual dogmatism masked as open-mindedness.",
            wealthAndCareer = "Cross-border tech ethics, academic innovation, global philosophy, and progressive publishing.",
            karmicAdvice = "Wisdom is proven through compassionate action, not theoretical brilliance."
        ))

        put("uranus_10", PlanetHouseInsight(
            title = "The Maverick Leader",
            prediction = "Your career path defies traditional corporate ladders. You build reputation by challenging obsolete hierarchies and establishing yourself as an independent pioneer who introduces modern innovations to your industry.",
            superpower = "Pioneering industry changes, independent authority, and fearless vision.",
            watchOut = "Clashing with authority purely out of rebellion.",
            wealthAndCareer = "Frontier technology executive, startup founder, scientific pioneer, and digital disruption.",
            karmicAdvice = "Work with existing structures enough to transform them effectively from within."
        ))

        put("uranus_11", PlanetHouseInsight(
            title = "The Community Architect",
            prediction = "Uranus is at home here. You possess a natural magnetic affinity for progressive communities, humanitarian networks, and collaborative circles dedicated to making the world more equitable and technologically advanced.",
            superpower = "Mobilizing collective movements, visionary networking, and egalitarian leadership.",
            watchOut = "Feeling alienated from ordinary social groups.",
            wealthAndCareer = "Open-source ecosystems, global NGOs, social networks, and community leadership.",
            karmicAdvice = "True community begins by valuing each unique individual within it."
        ))

        put("uranus_12", PlanetHouseInsight(
            title = "The Subconscious Alchemist",
            prediction = "Your most revolutionary ideas arrive during quiet solitude, dreams, or meditation. You have a profound subconscious ability to dismantle inherited psychic fears and tap into universal collective consciousness.",
            superpower = "Lucid intuition, spiritual liberation, and quiet creative epiphany.",
            watchOut = "Escapist isolation or anxiety from ungrounded mental sensitivity.",
            wealthAndCareer = "Behind-the-scenes research, computational neuroscience, music, and quiet therapy.",
            karmicAdvice = "Ground your mystical insights in daily acts of simple presence."
        ))

        put("neptune_1", PlanetHouseInsight(
            title = "The Luminous Chameleon",
            prediction = "You possess an ethereal, magnetic aura that people find quietly enchanting. Your empathy is boundless; you absorb the feelings of any room you enter. Others easily project their highest ideals onto you.",
            superpower = "Artistic charisma, telepathic empathy, and inspiring poetic presence.",
            watchOut = "Losing your personal identity in other people's expectations.",
            wealthAndCareer = "Cinema, fine arts, photography, brand storytelling, and compassionate leadership.",
            karmicAdvice = "Establish clear energetic boundaries; you can care deeply without losing yourself."
        ))

        put("neptune_2", PlanetHouseInsight(
            title = "The Intuitive Resource Weaver",
            prediction = "You view money not as cold numbers, but as an energetic exchange aligned with your ideals. You can attract resources through creative and spiritual channels, but you benefit from rigorous practical bookkeeping.",
            superpower = "Manifesting through creative inspiration, generosity, and valuing intangible beauty.",
            watchOut = "Vague financial boundaries or neglecting practical budgets.",
            wealthAndCareer = "Creative arts, music production, nonprofit fundraising, and holistic wellness retail.",
            karmicAdvice = "Clarity with money honors your creative talent; keep clear ledgers."
        ))

        put("neptune_3", PlanetHouseInsight(
            title = "The Poetic Storyteller",
            prediction = "Your communication style is evocative, metaphorical, and deeply intuitive. You think in rich imagery and mood rather than dry logic, making you a mesmerizing writer, poet, or compassionate speaker.",
            superpower = "Poetic language, intuitive listening, and visual storytelling.",
            watchOut = "Overlooking concrete factual details or vague commitments.",
            wealthAndCareer = "Creative writing, lyricism, audio arts, graphic design, and empathetic consulting.",
            karmicAdvice = "Pair your poetic imagination with factual precision for lasting impact."
        ))

        put("neptune_4", PlanetHouseInsight(
            title = "The Sanctuary of Calm",
            prediction = "Your home is a sacred retreat from the noise of the world. You have a tender emotional core and a deep spiritual connection to your living space, often preferring soft lighting, music, and proximity to water.",
            superpower = "Creating deeply peaceful sanctuaries, emotional sensitivity, and domestic grace.",
            watchOut = "Retreating into seclusion when external challenges arise.",
            wealthAndCareer = "Interior sanctuary design, spiritual retreat hosting, coastal properties, and writing.",
            karmicAdvice = "Let your home be a recharge station that prepares you to meet the world with courage."
        ))

        put("neptune_5", PlanetHouseInsight(
            title = "The Inspired Muse",
            prediction = "Romance and creativity are deeply romanticized, mystical realms for you. You fall in love with the soul and potential of people, channeling transcendent emotional depth into your art, music, or passions.",
            superpower = "Pure artistic inspiration, romantic devotion, and magical imaginative flair.",
            watchOut = "Falling in love with illusions or ignoring red flags in romance.",
            wealthAndCareer = "Cinematography, theater, musical performance, fine arts, and creative entertainment.",
            karmicAdvice = "Love people as they actually are right now, not just as you imagine them to be."
        ))

        put("neptune_6", PlanetHouseInsight(
            title = "The Empathetic Healer",
            prediction = "You feel the physical and emotional vibrations of your work environment deeply. You excel in roles that involve healing, restoring harmony, and offering selfless service, provided your daily routines stay grounded.",
            superpower = "Compassionate care, holistic health intuition, and calming chaotic environments.",
            watchOut = "Martyring yourself at work or absorbing colleagues' stress into your body.",
            wealthAndCareer = "Integrative medicine, animal welfare, sound healing, and supportive care administration.",
            karmicAdvice = "Self-care is not selfish; you cannot pour healing from an empty vessel."
        ))

        put("neptune_7", PlanetHouseInsight(
            title = "The Soulmate Seeker",
            prediction = "You seek a spiritual union in relationships, a bond of unconditional love and soulful understanding. Your challenge and greatest victory lie in loving real human beings with healthy boundaries rather than seeking fantasy perfection.",
            superpower = "Unconditional compassion, romantic forgiveness, and deep partnership empathy.",
            watchOut = "Sacrificing your needs to rescue a partner or overlooking incompatibility.",
            wealthAndCareer = "Artistic collaborations, diplomatic mediation, and client counseling.",
            karmicAdvice = "Real love is grounded in mutual honesty and mutual respect, not self-erasure."
        ))

        put("neptune_8", PlanetHouseInsight(
            title = "The Mystic Transformer",
            prediction = "You have profound psychic sensitivity and an intuitive grasp of life's unseen mysteries. You understand grief, rebirth, and emotional surrender intimately, helping others navigate their deepest psychological transitions.",
            superpower = "Deep intuitive empathy, spiritual resilience, and navigating complex emotional depths.",
            watchOut = "Blurred financial partnerships or secrecy around shared assets.",
            wealthAndCareer = "Depth psychology, hospice or grief care, metaphysical research, and creative trusts.",
            karmicAdvice = "Bring clear light and rigorous honesty into all shared financial and emotional commitments."
        ))

        put("neptune_9", PlanetHouseInsight(
            title = "The Universal Pilgrim",
            prediction = "You are drawn to mystical spirituality, ancient philosophy, and journeys that dissolve cultural borders. You seek a truth that embraces all humanity, feeling deep reverence for sacred arts and cosmic unity.",
            superpower = "Spiritual vision, cross-cultural empathy, and inspiring philosophical grace.",
            watchOut = "Following charismatic spiritual teachers without healthy discernment.",
            wealthAndCareer = "Spiritual literature, documentary filmmaking, global pilgrimages, and comparative religion.",
            karmicAdvice = "Anchor your spiritual ideals in simple everyday acts of kindness."
        ))

        put("neptune_10", PlanetHouseInsight(
            title = "The Cultural Visionary",
            prediction = "Your public image carries a touch of glamour, intrigue, and inspiration. You are called to a career where you can touch people's imaginations, whether through creative arts, cinema, charitable movements, or brand magic.",
            superpower = "Public charisma, inspiring cultural resonance, and visionary career leadership.",
            watchOut = "Feeling adrift without a concrete career roadmap.",
            wealthAndCareer = "Film production, creative direction, luxury branding, philanthropy, and artistic performance.",
            karmicAdvice = "Pair your ethereal vision with solid operational partners to ground your dreams."
        ))

        put("neptune_11", PlanetHouseInsight(
            title = "The Idealistic Dreamer",
            prediction = "You dream of a harmonious world and attract friends who share your compassionate vision. You thrive in collective movements dedicated to artistic beauty, humanitarian relief, and universal connection.",
            superpower = "Unifying diverse communities, collective idealism, and heartfelt social warmth.",
            watchOut = "Trusting untrustworthy acquaintances who take advantage of your generosity.",
            wealthAndCareer = "Humanitarian foundations, cultural arts collectives, and social impact ventures.",
            karmicAdvice = "Surround yourself with grounded allies who protect your gentle spirit."
        ))

        put("neptune_12", PlanetHouseInsight(
            title = "The Ocean of Stillness (Domicile)",
            prediction = "Neptune resides in its natural home. You possess profound spiritual sensitivity, rich dreamscapes, and an innate connection to the divine. Solitude is not loneliness for you; it is the spring where your soul is renewed.",
            superpower = "Transcendent meditation, psychic intuition, and boundless creative stillness.",
            watchOut = "Escaping reality through isolation or daydreams when stress strikes.",
            wealthAndCareer = "Behind-the-scenes music, spiritual teaching, screenwriting, and monastery retreats.",
            karmicAdvice = "Bring the peace of your quiet solitude out into the living world."
        ))

        put("pluto_1", PlanetHouseInsight(
            title = "The Sovereign Transformer",
            prediction = "You possess an intense, magnetic presence that commands respect without saying a word. Your life is marked by monumental personal transformations; you rise from setbacks with unbreakable willpower and deeper dignity.",
            superpower = "Unshakable personal resilience, penetrating presence, and total reinvention.",
            watchOut = "Projecting suspicion or keeping emotional armor up at all times.",
            wealthAndCareer = "Executive turnaround leadership, corporate restructuring, investigative work, and entrepreneurship.",
            karmicAdvice = "Vulnerability is true strength; you do not need to fight every battle alone."
        ))

        put("pluto_2", PlanetHouseInsight(
            title = "The Hidden Wealth Builder",
            prediction = "You have an iron determination to achieve financial independence and sovereign security. You see right through empty financial schemes, knowing how to generate wealth from undervalued or overlooked resources.",
            superpower = "Strategic financial accumulation, resourcefulness, and psychological leverage in business.",
            watchOut = "Equating personal worth with financial control or obsessing over scarcity.",
            wealthAndCareer = "Private equity, mergers and acquisitions, precious commodities, and wealth protection.",
            karmicAdvice = "True security comes from your inner resourcefulness, which can never be taken away."
        ))

        put("pluto_3", PlanetHouseInsight(
            title = "The Penetrating Intellect",
            prediction = "Your mind is a surgical instrument. You read between the lines instantly, detecting lies and hidden motives with uncanny precision. Your words carry immense psychological weight and persuasion.",
            superpower = "Psychological discernment, investigative reporting, and deeply persuasive communication.",
            watchOut = "Obsessive thinking or using words to sting in arguments.",
            wealthAndCareer = "Investigative journalism, forensic analysis, strategic communications, and psychology.",
            karmicAdvice = "Use your razor-sharp words to heal and illuminate rather than disarm."
        ))

        put("pluto_4", PlanetHouseInsight(
            title = "The Unshakable Foundation",
            prediction = "Your domestic life and ancestral lineage run deep with intense life lessons. You have done the hard work of confronting familial conditioning, transforming your home into a secure, loyal, and impregnable sanctuary.",
            superpower = "Generational healing, deep emotional endurance, and protecting loved ones.",
            watchOut = "Trying to control everything at home or holding ancient grievances.",
            wealthAndCareer = "Land acquisition, private estate management, architecture, and family trusts.",
            karmicAdvice = "Forgive the past; peace enters your home when you release the need to control it."
        ))

        put("pluto_5", PlanetHouseInsight(
            title = "The Relentless Creator",
            prediction = "You do not do anything halfway in creativity or romance. You pour your total soul into your art, and in love, you crave all-consuming emotional honesty. Half-hearted superficial connections bore you immediately.",
            superpower = "Electrifying creative passion, charismatic artistry, and intense romantic devotion.",
            watchOut = "Dramatic power struggles or possessiveness in love.",
            wealthAndCareer = "Performing arts, film direction, game development, and high-conviction investing.",
            karmicAdvice = "Let love be light as well as intense; freedom makes devotion genuine."
        ))

        put("pluto_6", PlanetHouseInsight(
            title = "The Systemic Healer",
            prediction = "You have an extraordinary capacity to fix broken organizations and eliminate inefficiency. You thrive in high-stakes environments where problems must be tackled at their root cause, refusing superficial band-aids.",
            superpower = "Root-cause diagnostics, rigorous work ethic, and revitalizing failing systems.",
            watchOut = "Workaholism or demanding absolute perfection from colleagues.",
            wealthAndCareer = "Crisis management, surgical medicine, enterprise security, and organizational turnaround.",
            karmicAdvice = "Patience with others' learning curves is the mark of a master."
        ))

        put("pluto_7", PlanetHouseInsight(
            title = "The Evolutionary Partner",
            prediction = "Relationships are your greatest school of personal growth. You attract powerful, intense partners who challenge you to evolve. Through learning to share power equally, you forge bonds of unbreakable loyalty.",
            superpower = "Deep interpersonal loyalty, psychological synergy, and transformative alliances.",
            watchOut = "Power struggles, jealousy, or silent testing of your partner's loyalty.",
            wealthAndCareer = "High-stakes negotiations, corporate partnerships, legal defense, and marriage counseling.",
            karmicAdvice = "Trust is built through transparency; drop the defenses and let your partner in."
        ))

        put("pluto_8", PlanetHouseInsight(
            title = "The Master of Rebirth (Domicile)",
            prediction = "Pluto is at peak power here. You are completely fearless in the face of life's deepest mysteries, financial transformations, and psychological truths. You can navigate severe crises with icy clarity and emerge victorious.",
            superpower = "Supreme psychological insight, financial alchemy, and unmatched crisis leadership.",
            watchOut = "Holding onto resentment or keeping excessive secrets.",
            wealthAndCareer = "Venture restructuring, asset recovery, forensic pathology, and private intelligence.",
            karmicAdvice = "Your greatest power is surrender; release what is finished to welcome what is born."
        ))

        put("pluto_9", PlanetHouseInsight(
            title = "The Relentless Truthseeker",
            prediction = "You are on an uncompromising quest for absolute truth. You tear down hypocritical dogmas and superficial philosophies, seeking spiritual and intellectual frameworks that withstand the harshest reality checks.",
            superpower = "Philosophical courage, academic depth, and tearing down obsolete beliefs.",
            watchOut = "Fanaticism or imposing your convictions aggressively on others.",
            wealthAndCareer = "Constitutional law, investigative academia, geopolitical analysis, and philosophy.",
            karmicAdvice = "Allow others their own pace of discovery; truth needs no forced defense."
        ))

        put("pluto_10", PlanetHouseInsight(
            title = "The Supreme Strategist",
            prediction = "You have monumental career ambition and the patience to execute decade-long strategies. You are built to hold serious authority, transforming institutions and establishing a legacy of enduring power and integrity.",
            superpower = "Strategic long-range vision, commanding executive authority, and reforming institutions.",
            watchOut = "Ruthlessness or sacrificing personal happiness for career status.",
            wealthAndCareer = "C-suite executive, government head, venture titan, and heavy industry leader.",
            karmicAdvice = "Lead with honor; real authority protects and elevates those who follow."
        ))

        put("pluto_11", PlanetHouseInsight(
            title = "The Power Network Catalyst",
            prediction = "You gravitate toward powerful circles, secret societies, and vanguard collective movements. You know how to align influential groups toward massive systemic change, wielding quiet leverage behind the scenes.",
            superpower = "Strategic networking, reforming associations, and mobilizing collective power.",
            watchOut = "Cynical networking or paranoia within team structures.",
            wealthAndCareer = "Policy lobbying, international consortia, large venture networks, and tech platforms.",
            karmicAdvice = "Use your collective leverage for the common good; shared power endures."
        ))

        put("pluto_12", PlanetHouseInsight(
            title = "The Shadow Alchemist",
            prediction = "Your deepest battles and victories happen within your private psyche. You have the rare gift of transmuting hidden fears, family traumas, and subconscious blocks into radiant spiritual strength and psychic immunity.",
            superpower = "Subconscious mastery, deep psychological healing, and quiet spiritual armor.",
            watchOut = "Harboring self-doubt or feeling isolated in your private thoughts.",
            wealthAndCareer = "Depth psychoanalysis, covert security, creative solitude, and spiritual alchemy.",
            karmicAdvice = "Bring your shadows into the light; what you face and understand loses all power over you."
        ))

        put("venus_1", PlanetHouseInsight(
            title = "The Charming Presence",
            prediction = "You have natural charm, good taste, and an attractive, friendly personality. People love your warmth, pleasant style, and polite manners. You naturally bring elegance and harmony into every room you enter.",
            superpower = "Magnetic charm, aesthetic eye, and easy social warmth.",
            watchOut = "Worrying too much about appearances or pleasing others too much.",
            wealthAndCareer = "Fashion, design, luxury goods, creative arts, and client-facing roles.",
            karmicAdvice = "Real beauty comes from a peaceful heart; be comfortable being you."
        ))

        put("venus_10", PlanetHouseInsight(
            title = "The Public Favorite",
            prediction = "A wonderful placement for career fame and professional charm. People admire your style, taste, and diplomatic manners. You do great in fields where presentation, branding, and harmony are valued.",
            superpower = "Public popularity, brand style, and polite management.",
            watchOut = "Worrying too much about public opinion over honest work.",
            wealthAndCareer = "Fashion, media, luxury brands, entertainment, and public leadership.",
            karmicAdvice = "Use your popularity to promote kindness and fairness in your field."
        ))

        put("venus_11", PlanetHouseInsight(
            title = "The Affluent Networker",
            prediction = "A classic signature of steady income and happy social circles. You are surrounded by cultured, helpful friends who open doors to good financial opportunities. Wealth flows smoothly through team collaborations.",
            superpower = "Making good friends, easy money flow, and reaching lifestyle goals.",
            watchOut = "Spending too much on parties or superficial social events.",
            wealthAndCareer = "Media networks, luxury commerce, event production, and creative business.",
            karmicAdvice = "Choose friends who share your values; true friends enrich your life."
        ))

        put("venus_12", PlanetHouseInsight(
            title = "The Creative Visionary (Exalted)",
            prediction = "Venus is exalted in the 12th house in Vedic astrology. You have rich artistic imagination, deep compassion, and an eye for spiritual beauty. Foreign cities, film, music, and quiet luxury bring you great joy and wealth.",
            superpower = "Rich creative vision, deep empathy, and great fortune abroad.",
            watchOut = "Impulsive luxury shopping or romantic daydreaming.",
            wealthAndCareer = "Film, international brands, luxury hospitality, and creative retreats.",
            karmicAdvice = "Use your creative talent to bring joy to others; kindness is true beauty."
        ))

        put("venus_2", PlanetHouseInsight(
            title = "The Sweet Voice",
            prediction = "You have a melodious, persuasive voice, attractive features, and an eye for luxury assets, art, and good investments. Wealth accumulates steadily through creative work, family support, and polite speech.",
            superpower = "Polite speaking, eye for value, and steady asset growth.",
            watchOut = "Spending too much on luxury splurges or sweets.",
            wealthAndCareer = "Luxury retail, jewelry, finance, interior design, and hospitality.",
            karmicAdvice = "Simple comforts bring lasting peace; let your speech bring joy to others."
        ))

        put("venus_3", PlanetHouseInsight(
            title = "The Artistic Voice",
            prediction = "You have a natural gift for creative writing, graphic design, voice arts, and friendly communications. Your relationship with siblings and close friends is warm. You love making your surroundings look neat and pretty.",
            superpower = "Creative writing, friendly chats, and eye for visual design.",
            watchOut = "Using superficial compliments or avoiding honest talks.",
            wealthAndCareer = "Graphic design, advertising, content creation, music, and social media.",
            karmicAdvice = "Speak honestly and kindly; real harmony includes friendly truth."
        ))

        put("venus_4", PlanetHouseInsight(
            title = "The Beautiful Home (Digbala)",
            prediction = "Venus has directional strength here. You attract beautiful homes, comfortable vehicles, and stylish living spaces. Your mother gives you good taste and emotional blessings. Your house is a cozy, elegant sanctuary.",
            superpower = "Creating stylish homes, real estate luck, and domestic joy.",
            watchOut = "Overspending on home decor and luxury gadgets.",
            wealthAndCareer = "Real estate, boutique hospitality, architecture, and interior decor.",
            karmicAdvice = "Keep your home warm with love; simple comfort is the true luxury."
        ))

        put("venus_5", PlanetHouseInsight(
            title = "The Romantic Muse",
            prediction = "A delightful placement for romance, creative arts, and joyful hobbies. You have great taste, social charm, and romantic warmth. In investments, you have a sharp eye for trending lifestyle brands and popular design.",
            superpower = "Creative flair, romantic charm, and spotting popular trends.",
            watchOut = "Getting swept up in romantic daydreams.",
            wealthAndCareer = "Arts, cinema, music, lifestyle investments, and fashion design.",
            karmicAdvice = "Channel your romantic passion into real creative projects; creativity is love made visible."
        ))

        put("venus_6", PlanetHouseInsight(
            title = "The Gentle Peacemaker",
            prediction = "You bring calm, neatness, and politeness into busy work environments. You are great at solving team misunderstandings and managing human relations. Colleagues love your fair-minded, gentle way of working.",
            superpower = "Workplace friendliness, neat organization, and resolving team issues.",
            watchOut = "Sacrificing your needs for others or avoiding necessary confrontations.",
            wealthAndCareer = "Human resources, aesthetic medicine, client wellness, and care roles.",
            karmicAdvice = "Keep firm, polite boundaries; saying no politely protects your energy."
        ))

        put("venus_7", PlanetHouseInsight(
            title = "The Devoted Partner",
            prediction = "Venus is at home here. You attract a partner who is attractive, kind, and cultured. Marriage and business partnerships are big sources of happiness, social status, and financial growth in your life.",
            superpower = "Loving partnership, polite negotiation, and win-win deals.",
            watchOut = "Expecting a fairytale relationship with zero disagreements.",
            wealthAndCareer = "Public relations, fashion, lifestyle partnerships, and trade.",
            karmicAdvice = "Love grows when two partners walk side by side with mutual respect."
        ))

        put("venus_8", PlanetHouseInsight(
            title = "The Secret Asset Holder",
            prediction = "You have deep romantic feelings, magnetic personal mystery, and an eye for hidden value. You often gain from spousal assets, family trusts, or unexpected windfalls. Hard relationship lessons turn into deep wisdom.",
            superpower = "Magnetic allure, uncovering value, and deep emotional wisdom.",
            watchOut = "Jealousy or keeping secret financial worries.",
            wealthAndCareer = "Family assets, trust funds, investments, and luxury research.",
            karmicAdvice = "Open, honest communication with your partner brings true security."
        ))

        put("venus_9", PlanetHouseInsight(
            title = "The Cultured Traveler",
            prediction = "Good luck visits you through international travel, foreign arts, and friendly mentors. You are drawn to beautiful heritage, international friends, and philosophies that celebrate joy and art. You enjoy a refined life.",
            superpower = "Appreciating diverse cultures, charm abroad, and good travel luck.",
            watchOut = "Overspending on luxury holidays.",
            wealthAndCareer = "Tourism, international cultural trade, arts, and higher education.",
            karmicAdvice = "Appreciate the beauty in all cultures; art connects every human heart."
        ))

    }
}
