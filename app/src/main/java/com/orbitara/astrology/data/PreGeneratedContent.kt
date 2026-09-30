package com.orbitara.astrology.data

import com.orbitara.astrology.R

object PreGeneratedContent {

    private val dailyGuidanceBySign = mapOf(
        "Aries" to "Today brings positive momentum in your professional life. An important task or discussion with superiors will lean in your favor by afternoon. In business, double-check contracts before signing. Personal life remains harmonious, but avoid impulsive arguments over small domestic matters in the evening. Finances are steady, though unexpected expenses regarding travel or gadgets may arise. Favorable Color: Warm Terracotta. Focus Practice: Take 5 minutes of quiet breathwork before major conversations to balance bold initiative with thoughtful composure.",
        "Taurus" to "A productive and reassuring day for career and financial planning. Steady effort will be recognized at work, and pending payments or dues are likely to clear. In love and family life, your partner will offer strong emotional support, plan a quiet dinner together. Health is sound, but watch your diet and prioritize clean nutrition today. Favorable Color: Soft Cream Ivory. Focus Practice: Take a grounding walk in nature or declutter your workspace to invite calm, steady focus.",
        "Gemini" to "Favorable day for communications, networking, and creative presentations. A new contact or email received before noon may open doors to a fresh opportunity. Be mindful of multitasking, finishing one priority yields immediate financial relief. In relationships, honest and clear dialogue will resolve a lingering misunderstanding. Health remains energetic. Favorable Color: Emerald Green. Focus Practice: Journal your morning thoughts for 5 minutes to channel scattered curiosity into sharp, singular focus.",
        "Cancer" to "A day of intuitive clarity and domestic comfort. At work, your calm and composed nature will help resolve a workplace tension. Financial matters require conservative planning, avoid high-risk speculative investments today. Family support will be your greatest strength this evening. Take time to relax and stay hydrated. Favorable Color: Pearl Silver / White. Focus Practice: Set clear boundaries around your evening time with a relaxing, screen-free wind-down ritual.",
        "Leo" to "Your leadership and creative authority shine brightly today. Seniors and colleagues will look to you for direction on a critical project. If dealing with government or administrative tasks, success is indicated. On the personal front, spend quality time with loved ones and avoid dominating family conversations. Health is vigorous. Favorable Color: Radiant Gold. Focus Practice: Pause before group discussions; let your natural warmth and presence inspire others effortlessly.",
        "Virgo" to "A highly organized and detail-oriented day. You will successfully clear pending backlogs and bring order to your finances. Those seeking new job opportunities or promotions will receive encouraging news. In relationships, avoid over-analyzing your partner's words, warmth matters more than precision. Maintain good posture during work. Favorable Color: Sage Green. Focus Practice: Embrace intentional stillness for 10 minutes, releasing the impulse to critique small details.",
        "Libra" to "Balance, diplomacy, and profitable partnerships define your day. A business collaboration or joint venture will make promising progress. Financial gains through creative work or secondary sources are indicated. In love, romance is highlighted, an honest gesture of affection will strengthen your bond. Health is stable. Favorable Color: Rose Quartz / Pastel Blue. Focus Practice: Practice diaphragmatic breathwork before social commitments to anchor your internal equilibrium.",
        "Scorpio" to "A powerful day for breakthroughs and overcoming obstacles. Your focus is sharp, allowing you to solve complex technical or strategic problems that others struggled with. Keep business plans confidential until executed. In relationships, deep emotional bonding is favored, speak from the heart. Favorable Color: Deep Plum / Obsidian. Focus Practice: Engage in physical stretching or mindfulness to release tension held in the lower back and shoulders.",
        "Sagittarius" to "An optimistic, expansive day filled with good fortune and learning. Opportunities regarding higher education, travel, or long-term investments will present themselves. Your guidance will be sought by friends or younger colleagues. Domestic atmosphere remains joyful and supportive. Moderate exercise will keep energy high. Favorable Color: Warm Amber / Gold. Focus Practice: Spend 15 minutes immersed in a book or insightful longform article outside your usual domain.",
        "Capricorn" to "A rewarding day for career ambitions and long-term milestones. Hard work done in the past will yield tangible recognition or financial stability. A senior authority figure will support your vision. In family life, fulfill your domestic commitments on time to avoid friction. Stay active to prevent stiffness. Favorable Color: Slate Charcoal. Focus Practice: Acknowledge three tangible milestones you achieved recently before setting your next goals.",
        "Aquarius" to "An inventive and socially rewarding day. Innovative solutions will earn you appreciation from peers and clients. Teamwork and group discussions will be especially fruitful. Financial inflows look promising, but avoid impulsive online shopping. An old friend may reach out with exciting news. Favorable Color: Celestial Cobalt. Focus Practice: Step away from screens during midday to give your mind spacious, uninterrupted contemplation.",
        "Pisces" to "Intuition and creative imagination are at their peak today. You will find clarity regarding an important personal or artistic decision. At work, follow your instincts, they will guide you through complex interpersonal dynamics. Financial situation improves steadily. In romance, warmth and compassion create deep harmony. Favorable Color: Sea Green / Aquamarine. Focus Practice: Hydrate deeply and spend 10 minutes in quiet visualization, channeling your intuition into grounded action."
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

    private val luckyColors = listOf("Radiant Gold", "Sage Green", "Warm Saffron", "Pearl White", "Indigo Blue", "Rose Quartz", "Sunset Amber", "Emerald Green", "Celestial Cobalt", "Terracotta Gold", "Silver Quartz", "Deep Amethyst")

    // Headlines rotate deterministically every day so no sign ever sees the same headline two days in a row
    private val headlinesBySign = mapOf(
        "Aries" to listOf(
            "Strategic Initiative & Purposeful Timing",
            "Bold Breakthroughs & Financial Clarity",
            "Decisive Action in Career & Partnerships",
            "Vital Energy & Pioneering Momentum",
            "Clear Boundaries & Disciplined Focus",
            "Courageous Dialogue & Creative Direction",
            "Balanced Strength & Grounded Ambition"
        ),
        "Taurus" to listOf(
            "Grounded Abundance & Enduring Clarity",
            "Financial Steadiness & Creative Value",
            "Patient Mastery & Trust in Process",
            "Sensory Harmony & Relationship Warmth",
            "Solid Foundations & Practical Strides",
            "Unwavering Resilience in Decision-Making",
            "Rewarding Milestones & Calm Confidence"
        ),
        "Gemini" to listOf(
            "Fresh Perspectives & Eloquent Connections",
            "Strategic Networking & Idea Synthesis",
            "Focused Curiosity & Swift Resolutions",
            "Clever Problem-Solving & Social Grace",
            "Creative Agility & Clear Agreements",
            "Sharp Mental Discernment & Fresh Openings",
            "Informed Choices & Adaptable Energy"
        ),
        "Cancer" to listOf(
            "Intuitive Flow & Emotional Equilibrium",
            "Domestic Harmony & Inner Authority",
            "Heart-Centered Clarity & Protected Peace",
            "Subtle Wisdom & Reassuring Support",
            "Sanctuary Focus & Authentic Boundaries",
            "Nurturing Strength & Relational Depth",
            "Calm Certainty & Grounded Intuition"
        ),
        "Leo" to listOf(
            "Radiant Authority & Creative Spark",
            "Heart-Centered Leadership & Generous Warmth",
            "Authentic Visibility & Purposeful Projects",
            "Noble Confidence & Loyal Alliances",
            "Dynamic Self-Expression & Inspiring Flow",
            "Courageous Generosity & Lasting Respect",
            "Sovereign Poise & Focused Ambition"
        ),
        "Virgo" to listOf(
            "Organized Purpose & Meticulous Refinement",
            "Mindful Precision & Efficient Order",
            "Practical Wisdom & Steady Backlog Relief",
            "Holistic Vitality & Discriminating Focus",
            "Constructive Systems & Relaxed Mastery",
            "Methodical Clarity & Professional Order",
            "Grounding Discipline & Gentle Perspective"
        ),
        "Libra" to listOf(
            "Harmonious Dialogue & Graceful Balance",
            "Strategic Collaboration & Fair Resolutions",
            "Aesthetic Alignment & Relational Truth",
            "Diplomatic Precision & Internal Peace",
            "Equitable Agreements & Creative Grace",
            "Harmonic Equilibrium & Decisive Poise",
            "Elevated Partnerships & Mutual Clarity"
        ),
        "Scorpio" to listOf(
            "Deep Breakthroughs & Unwavering Focus",
            "Transformative Insight & Rebirth Energy",
            "Strategic Discretion & Resilient Power",
            "Psychological Mastery & Trust in Truth",
            "Quiet Authority & Invulnerable Focus",
            "Profound Intuition & Eliminating Noise",
            "Sustained Momentum & Piercing Clarity"
        ),
        "Sagittarius" to listOf(
            "Expansive Horizons & Purposeful Optimism",
            "Philosophical Courage & Learning Strides",
            "Fearless Vision & Pragmatic Exploration",
            "Joyful Discovery & Broadened Perspective",
            "Honest Direction & Inspiring Guidance",
            "Spiritual Clarity & Intellectual Adventure",
            "Boundless Energy & Anchored Principles"
        ),
        "Capricorn" to listOf(
            "Disciplined Mastery & Tangible Milestones",
            "Strategic Endurance & Architectural Focus",
            "Executive Authority & Measured Ambition",
            "Long-Term Security & Structural Order",
            "Patience Rewarded & Concrete Achievements",
            "Steadfast Leadership & Uncompromising Quality",
            "Climbing High & Anchoring Foundations"
        ),
        "Aquarius" to listOf(
            "Innovative Vision & Collaborative Insight",
            "Original Solutions & Progressive Flow",
            "Humane Ideals & Unconventional Clarity",
            "Intellectual Liberation & Group Harmony",
            "Future-Focused Strategy & Authentic Voice",
            "Creative Autonomy & Collective Elevation",
            "Visionary Precision & Electrifying Insight"
        ),
        "Pisces" to listOf(
            "Intuitive Clarity & Creative Inspiration",
            "Empathetic Depth & Peaceful Boundaries",
            "Imaginative Flow & Grounded Compassion",
            "Subtle Transits & Elevated Awareness",
            "Gentle Certainty & Spiritual Recharge",
            "Artistic Resonance & Heart-Level Truth",
            "Serene Alignment & Luminous Inner Peace"
        )
    )

    fun defaultHeadlineForSign(sign: String?, date: java.time.LocalDate = java.time.LocalDate.now()): String {
        val list = headlinesBySign[sign] ?: return "Cosmic Alignment & Clarity"
        val idx = kotlin.math.abs((date.dayOfYear + (sign?.hashCode() ?: 0)) % list.size)
        return list[idx]
    }

    fun dailyHoroscope(
        userProfile: UserProfile,
        date: java.time.LocalDate = java.time.LocalDate.now()
    ): CosmicOracleManager.DailyHoroscopeResult {
        val sign = userProfile.zodiacSign?.name.orEmpty() // unknown sign reads the general text
        return dailyHoroscopeForSign(sign, date)
    }

    fun dailyHoroscopeForSign(
        sign: String,
        date: java.time.LocalDate = java.time.LocalDate.now()
    ): CosmicOracleManager.DailyHoroscopeResult {
        val dayOfWeekIndex = date.dayOfWeek.value % 7 // 0..6
        val phaseIndex = (date.dayOfYear / 7) % 4      // 0..3 (lunar cycle variation)
        val cycleIndex = (dayOfWeekIndex + phaseIndex * 7) % 28

        val headline = defaultHeadlineForSign(sign, date)
        val color = luckyColors[kotlin.math.abs((date.dayOfYear + sign.hashCode()) % luckyColors.size)]
        val dailyNumber = (kotlin.math.abs(sign.hashCode() + date.dayOfYear) % 9) + 1

        // Deterministic scores tailored per sign and calendar date
        fun signScore(salt: Int): Float {
            val raw = "${sign}|${date.year}|${date.dayOfYear}|${salt}"
            val value = kotlin.math.abs(raw.hashCode() % 35)
            return (0.62f + value / 100f).coerceIn(0.62f, 0.94f)
        }

        // Daily transit readings by sign and day of the week
        val readingsForSign = dailyReadingsMatrix[sign] ?: emptyList()
        val template = if (readingsForSign.isNotEmpty()) {
            val dynamicIndex = kotlin.math.abs((dayOfWeekIndex + (date.dayOfYear / 7)) % readingsForSign.size)
            readingsForSign[dynamicIndex]
        } else {
            val whisper = cosmicWhisperForSign(sign, date)
            val baseGuidance = dailyGuidanceBySign[sign] ?: "Keep the day simple. Focus on what strengthens your purpose and choose one useful action you can complete today."
            DailyTransitTemplate(
                text = "$whisper\n\n$baseGuidance",
                why = "The Moon harmonizes with your ruling planetary placements, creating favorable conditions for steady progress.",
                todo = "Spend 10 minutes in intentional reflection before diving into major commitments.",
                mood = "Focused Clarity",
                embrace = listOf("Purposeful action", "Clean communication"),
                release = listOf("Impatience", "Overthinking")
            )
        }

        return CosmicOracleManager.DailyHoroscopeResult(
            headline = headline,
            text = template.text,
            why = template.why,
            todo = template.todo,
            mood = template.mood,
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
            embrace = template.embrace,
            release = template.release,
            isGeneralGuidance = true, // Preset daily guidance before live transit reading is loaded
        )
    }

    private data class DailyTransitTemplate(
        val text: String,
        val why: String,
        val todo: String,
        val mood: String,
        val embrace: List<String>,
        val release: List<String>
    )

    private val dailyReadingsMatrix: Map<String, List<DailyTransitTemplate>> = mapOf(
        "Aries" to listOf(
            DailyTransitTemplate(
                text = "Today brings strategic momentum to your career and long-term milestones. A conversation with superiors or collaborators around midday leans heavily in your favor if you present facts calmly. Financial decisions require disciplined review, avoid impulsive purchases before verifying long-term utility. In romance, warmth replaces impatience when you invite your partner to share their perspective. Take 15 minutes this evening for brisk movement or stretching to channel physical energy into deep rest.",
                why = "The Sun illuminates your career sector while Mars aligns harmoniously, granting decisive authority without friction.",
                todo = "Finalize your top work deliverable before 2 PM; practice 5 minutes of measured breathwork before critical calls.",
                mood = "Decisive Authority",
                embrace = listOf("Strategic timing", "Clear delegation"),
                release = listOf("Impulsive reactions", "Premature conclusions")
            ),
            DailyTransitTemplate(
                text = "Intuitive clarity guides your domestic and personal affairs today. If a subtle disagreement occurred recently, honest dialogue spoken with gentleness will dissolve lingering tension completely. Workplace initiatives benefit from quiet behind-the-scenes planning rather than immediate public launches. Finances remain steady, with a positive signal regarding an investment or pending refund. Prioritize clean hydration and mindful posture to maintain vital energy.",
                why = "The Moon moves through a supportive water trine to your chart, balancing your bold fire with emotional discernment.",
                todo = "Tackle paperwork or administrative backlogs early; enjoy a quiet, screen-free dinner with loved ones.",
                mood = "Calm Insight",
                embrace = listOf("Empathetic listening", "Structural planning"),
                release = listOf("Unnecessary urgency", "Defensive postures")
            ),
            DailyTransitTemplate(
                text = "Your vitality is running at peak capacity today, making it ideal for tackling ambitious physical or professional hurdles. In business meetings, your conviction inspires confidence; just make sure to confirm all written commitments. A surprise message from an associate could spark a promising secondary income idea. Personal connections thrive when you celebrate small mutual wins. Protect your bedtime from late-night screens to preserve tomorrow's stamina.",
                why = "Mars charges your sector of personal agency, magnifying stamina, courage, and executive initiative.",
                todo = "Commit to one bold task you've postponed; engage in 20 minutes of cardio or outdoor walking.",
                mood = "Bold Momentum",
                embrace = listOf("Courageous initiative", "Direct accountability"),
                release = listOf("Micromanagement", "Scattered priorities")
            ),
            DailyTransitTemplate(
                text = "Communications, contracts, and strategic negotiations take center stage today. Your mental agility allows you to spot details and loopholes that others overlooked. In joint ventures, clarify expectations early to keep enthusiasm high and misunderstandings zero. In love, an unexpected gesture of affection creates a joyful spark. Evening hours are best reserved for light reading or creative hobbies that refresh your mental clarity.",
                why = "Mercury's sharp aspect to your rising energy stimulates persuasive negotiations and quick cognitive synthesis.",
                todo = "Send that important proposal or pitch before midday; declutter your digital workspace.",
                mood = "Sharp Eloquence",
                embrace = listOf("Articulate negotiations", "Organized notes"),
                release = listOf("Multitasking chaos", "Speaking over others")
            ),
            DailyTransitTemplate(
                text = "Expansive energy surrounds your financial planning and higher learning today. An opportunity to expand your skill set or collaborate on a broader platform presents itself. In personal relationships, generosity of spirit bridges any recent gaps, be the first to offer an encouraging word. Finances look promising, though budgeting for upcoming travel or education is wise. Maintain a balanced diet rich in fresh nutrition to sustain your high output.",
                why = "Jupiter casts a beneficent ray into your solar ninth house, opening doors of wisdom and fortuitous timing.",
                todo = "Map out your three-month learning or investment goals; spend 15 minutes outside under open skies.",
                mood = "Expansive Vision",
                embrace = listOf("Philosophical optimism", "Mentoring others"),
                release = listOf("Overpromising", "Careless expenditures")
            ),
            DailyTransitTemplate(
                text = "Social grace and diplomatic charm unlock doors that pure effort could not budge today. Collaboration with partners yields inspiring creative solutions. In romance, this is one of the most harmonious days of the cycle, plan something memorable together or express heartfelt appreciation. Finances stabilize as an anticipated payment clears smoothly. Conclude your workday on time to savor relaxing personal moments.",
                why = "Venus transits your relationship angle, softening competitive edges and drawing mutual goodwill.",
                todo = "Compliment a colleague genuinely; create a warm, inviting environment for your evening unwind.",
                mood = "Harmonious Warmth",
                embrace = listOf("Generous cooperation", "Aesthetic appreciation"),
                release = listOf("Stubborn resistance", "Workplace cynicism")
            ),
            DailyTransitTemplate(
                text = "Disciplined focus and milestone consolidation define today's planetary tone. This is the optimal window to organize your schedule, finalize budgets, and review long-term commitments. A senior mentor or trusted advisor provides invaluable perspective if you ask directly. Personal life is tranquil when boundaries are honored. Take time tonight to acknowledge how much progress you have built over recent weeks.",
                why = "Saturn anchors your foundational houses, rewarding methodical patience and structured dedication.",
                todo = "Audit weekly expenses; complete one tangible chore that restores physical order to your home.",
                mood = "Grounded Mastery",
                embrace = listOf("Patient discipline", "Honoring boundaries"),
                release = listOf("Self-criticism", "Rushing the harvest")
            )
        ),
        "Gemini" to listOf(
            DailyTransitTemplate(
                text = "Dynamic mental agility and social connections characterize today's celestial atmosphere. A discussion before early afternoon opens doors to an inventive collaboration or fresh professional proposal. Clarify all project details in writing to ensure mutual enthusiasm stays grounded in realistic timelines. In personal connections, a lighthearted conversation bridges any recent distance. Dedicate 15 minutes tonight to an inspirational book or podcast outside your routine.",
                why = "Mercury harmonizes with your solar third house of communication, sharpening conversational synthesis and intellectual timing.",
                todo = "Reach out to one key contact you have been intending to message; organize your incoming correspondence early.",
                mood = "Sparkling Curiosity",
                embrace = listOf("Articulate dialogue", "Active curiosity"),
                release = listOf("Scattered attention", "Premature commitments")
            ),
            DailyTransitTemplate(
                text = "Intuitive contemplation and domestic harmony set the stage today. Organizing your digital files or living space will bring surprising mental clarity and lightness. At work, quiet focus behind the scenes will achieve far more than noisy group meetings. In romance, gentle vulnerability deepens trust; share what you truly need without over-explaining. Hydrate thoroughly and enjoy a calming herbal beverage before bed.",
                why = "The Moon moves through your solar angle of inner equilibrium, balancing your lively intellect with steady emotional grounding.",
                todo = "Declutter your desktop or workspace drawers; practice 5 minutes of intentional breathwork before evening rest.",
                mood = "Quiet Insight",
                embrace = listOf("Thoughtful stillness", "Domestic calm"),
                release = listOf("Nervous restlessness", "Endless scrolling")
            ),
            DailyTransitTemplate(
                text = "Courageous initiative and decisive career momentum highlight your day. You have the persuasive confidence to advocate for your ideas and secure buy-in from collaborators. Financial prospects are bright, particularly when you negotiate based on your unique versatility and skills. Celebrate small victories with someone close to you. Step outside for brisk midday movement to keep physical vitality running high.",
                why = "Mars energizes your sector of executive action, granting decisive follow-through without cognitive hesitation.",
                todo = "Send that proposal or pitch before 2 PM; take a 20-minute brisk walk outdoors to circulate energy.",
                mood = "Bold Momentum",
                embrace = listOf("Direct advocacy", "Decisive follow-through"),
                release = listOf("Second-guessing", "Over-analyzing simple steps")
            ),
            DailyTransitTemplate(
                text = "Curiosity, networking, and creative problem-solving peak under today's transits. A spontaneous idea or unexpected message sparks an exciting secondary project. Keep team discussions transparent and document action items clearly so nothing slips through the cracks. In love, shared laughter and witty banter restore a joyful spark. Spend unhurried time tonight engaging in a creative hobby.",
                why = "Ruling planet Mercury forms a brilliant trine to your ascendant, illuminating pattern recognition and eloquent persuasion.",
                todo = "Jot down three unconventional solutions to an ongoing dilemma; share a sincere compliment with a colleague.",
                mood = "Creative Wit",
                embrace = listOf("Playful problem-solving", "Clear documentation"),
                release = listOf("Multitasking chaos", "Cutting others off")
            ),
            DailyTransitTemplate(
                text = "Expansion, higher wisdom, and commercial fortune surround your pursuits today. An opportunity to learn a sophisticated skill or broaden your platform presents itself with promising long-term upside. In personal relationships, your generous optimism uplifts everyone in your presence. Financial planning favors sensible long-range investments over speculative quick-wins. Nourish your body with wholesome meals.",
                why = "Jupiter casts an auspicious ray upon your sector of horizons, expanding your vision and fortuitous synchronicity.",
                todo = "Outline your key milestones for the upcoming quarter; spend 15 minutes immersed in thoughtful longform reading.",
                mood = "Expansive Vision",
                embrace = listOf("Philosophical optimism", "Mentoring rising talent"),
                release = listOf("Over-promising capacity", "Neglecting fine print")
            ),
            DailyTransitTemplate(
                text = "Grace, artistic sensibility, and charming diplomacy open avenues that effort alone could not reach. Negotiations and collaborative ventures flow with remarkable mutual goodwill. In romance, tender appreciation and thoughtful gestures make this an exceptionally warm evening. Finances receive encouraging support through collaborative ventures or unexpected savings. Conclude your tasks on time to savor relaxing personal hours.",
                why = "Venus elevates your angle of partnership, softening boundaries and cultivating magnetic resonance.",
                todo = "Express heartfelt appreciation to a collaborator; create a serene, fragrant atmosphere for your evening wind-down.",
                mood = "Harmonious Grace",
                embrace = listOf("Warm diplomacy", "Aesthetic appreciation"),
                release = listOf("Cynical detachment", "Flippant dismissals")
            ),
            DailyTransitTemplate(
                text = "Disciplined mental focus and milestone consolidation anchor today's planetary currents. This is the optimal window to audit schedules, organize budgets, and finalize commitments. A senior advisor or seasoned mentor offers invaluable perspective if you ask directly. Personal life feels peaceful when you honor personal boundaries. Take time tonight to acknowledge how much mental progress you have cultivated.",
                why = "Saturn grounds your solar houses, rewarding methodical patience, intellectual rigor, and structured follow-through.",
                todo = "Complete your top analytical backlog task before midday; set your three essential priorities for the week ahead.",
                mood = "Grounded Mastery",
                embrace = listOf("Methodical patience", "Respecting healthy limits"),
                release = listOf("Self-criticism", "Rushing the process")
            )
        ),
        "Cancer" to listOf(
            DailyTransitTemplate(
                text = "A radiant day for creative expression, authentic leadership, and personal warmth. Superiors and peers notice your steady emotional authority and genuine care on an important initiative. In financial matters, conservative budgeting protects recent progress while keeping options open. Family and personal connections thrive when you create a warm, inviting space for honest dialogue. Protect your evening for a nourishing homemade meal.",
                why = "The Sun illuminates your sector of self-worth and genuine joy, empowering you to share your unique gifts with confidence.",
                todo = "Speak with calm conviction in group settings; prepare a nourishing meal with loved ones this evening.",
                mood = "Radiant Warmth",
                embrace = listOf("Authentic leadership", "Generous warmth"),
                release = listOf("Hiding your light", "Defensive retreat")
            ),
            DailyTransitTemplate(
                text = "Profound intuitive depth and emotional discernment guide your steps today. You will sense subtle undercurrents in conversations before words are even spoken, trust your instincts when navigating workplace or family dynamics. At work, behind-the-scenes planning yields superior results to rushing public announcements. Financial inflows look stable. Spend quiet evening time near water or in gentle reflection to restore vitality.",
                why = "Ruling planet Moon glides through a sympathetic water trine, amplifying your empathetic radar and personal sanctuary.",
                todo = "Protect 20 minutes for quiet meditation or reflective journaling; establish clear boundaries around your evening hours.",
                mood = "Intuitive Sanctuary",
                embrace = listOf("Empathetic wisdom", "Sanctuary protection"),
                release = listOf("Absorbing others' anxiety", "Unspoken grievances")
            ),
            DailyTransitTemplate(
                text = "Courageous resolve and purposeful energy invigorate your day. Where you previously hesitated out of consideration for others, you now find the steady conviction to set healthy, non-negotiable boundaries. Workplace projects receive a dynamic boost from your determined follow-through. In personal matters, direct honesty spoken with kindness clears away old ambiguities. Enjoy vigorous physical movement to channel energy.",
                why = "Mars charges your sector of personal agency, providing protective fortitude and unwavering commitment to your needs.",
                todo = "State a clear boundary calmly and without apology; dedicate 20 minutes to physical movement or brisk walking.",
                mood = "Protective Strength",
                embrace = listOf("Courageous clarity", "Healthy boundaries"),
                release = listOf("Passive resentment", "Over-accommodating others")
            ),
            DailyTransitTemplate(
                text = "Clear communication, financial organization, and practical agreements take center stage today. A discussion regarding shared expenses or contract terms leads to satisfying balance and security. Your mental clarity allows you to explain complex emotional or technical realities in soothing, accessible terms. Personal relationships bloom through heartfelt, unhurried conversations. Enjoy light reading or calming music tonight.",
                why = "Mercury stimulates your second house of security and assets, favoring transparent agreements and measured communication.",
                todo = "Review and balance your weekly finances; send a kind, validating message to someone who has supported you.",
                mood = "Clear Serenity",
                embrace = listOf("Financial clarity", "Compassionate articulation"),
                release = listOf("Worrying about what-ifs", "Indirect hinting")
            ),
            DailyTransitTemplate(
                text = "Expansion, philosophical clarity, and fortunate synchronicity illuminate your world today. An inspiring perspective on your long-term life path dissolves lingering doubts and elevates your spirit. In professional circles, your mentorship or supportive guidance earns deep loyalty from peers. Financial matters show encouraging signs of growth or pending validation. Step outside under open skies to expand your perspective.",
                why = "Jupiter casts a beneficent ray into your solar ninth house, opening horizons of wisdom, optimism, and fortunate timing.",
                todo = "Write down your grandest vision for the coming year; offer guidance or encouragement to someone younger or newer.",
                mood = "Expansive Hope",
                embrace = listOf("Spiritual faith", "Generous mentorship"),
                release = listOf("Scarcity mindset", "Clinging to the familiar")
            ),
            DailyTransitTemplate(
                text = "Sweet harmony, tender romance, and domestic comfort make today exceptionally nurturing. Intimate connections feel effortless, warm, and deeply reassuring as mutual appreciation flows freely. If working on a creative endeavor, stepping into a beautiful environment triggers immediate inspiration. Financial conditions are steady, with favorable timing for home comfort improvements. Celebrate love in all its forms.",
                why = "Venus graces your relationship angle, softening all friction and surrounding you with genuine affection.",
                todo = "Surround yourself with soft lighting and comforting scents; tell someone you love exactly why they matter to you.",
                mood = "Tender Harmony",
                embrace = listOf("Loving presence", "Sensory comfort"),
                release = listOf("Holding old emotional armor", "Self-sacrificing")
            ),
            DailyTransitTemplate(
                text = "Grounded discipline, patience, and unshakeable inner resilience define today's astrological weather. Methodically attending to your responsibilities creates a profound sense of self-respect and lasting security. A senior peer or family elder offers wise counsel that validates your trajectory. Health is strong when you honor consistent sleep and clean nutrition. Rest tonight knowing your foundations are solid.",
                why = "Saturn anchors your foundational houses, rewarding steady devotion, patient boundaries, and enduring emotional maturity.",
                todo = "Tackle one domestic or organizational task you've postponed; get to bed early with screen-free wind-down time.",
                mood = "Steadfast Anchor",
                embrace = listOf("Patient maturity", "Honoring your pace"),
                release = listOf("Martyrdom complex", "Dwelling on the past")
            )
        ),
        "Leo" to listOf(
            DailyTransitTemplate(
                text = "Magnificent vitality, natural authority, and creative brilliance shine brightly throughout your day. Superiors, clients, and peers look to your radiant presence for direction on a critical project. Business initiatives and administrative proposals gain favorable momentum under your confident advocacy. Personal relationships blossom when you share the spotlight and uplift others with generous compliments. Health is vigorous.",
                why = "Ruling planet Sun illuminates your ascendant with golden clarity, magnifying executive stamina and personal charisma.",
                todo = "Champion your top idea in your morning meeting; give sincere, public praise to a teammate.",
                mood = "Radiant Majesty",
                embrace = listOf("Generous leadership", "Magnanimous warmth"),
                release = listOf("Needing constant applause", "Dominating discussions")
            ),
            DailyTransitTemplate(
                text = "Introspective wisdom and emotional restoration take priority today. Stepping away from external demands to reflect quietly reveals an elegant solution to a long-standing challenge. In personal matters, deep empathy bridges any subtle misunderstandings with loved ones. Financial planning favors prudent consolidation rather than flashy spending. Take an unhurried evening walk under starlight to recharge your fiery spirit.",
                why = "The Moon moves through your twelfth house of sanctuary, inviting restorative retreat and spiritual rejuvenation.",
                todo = "Spend 15 minutes in silent contemplation or journaling; decline non-essential social commitments tonight.",
                mood = "Quiet Dignity",
                embrace = listOf("Spiritual depth", "Restorative solitude"),
                release = listOf("FOMO anxiety", "Performative energy")
            ),
            DailyTransitTemplate(
                text = "Audacious drive, athletic stamina, and competitive success dominate your astrological forecast. You have the raw courage to tackle the most demanding hurdle on your plate and see it through to completion. In career dealings, your decisive clarity disarms skeptics and secures key agreements. In romance, playful passion reignites joy and excitement. Channel surplus physical energy into a dedicated workout or brisk run.",
                why = "Mars energizes your sector of executive ambition, fueling stamina, bold initiative, and courageous triumph.",
                todo = "Conquer your most challenging deliverable before 1 PM; engage in 25 minutes of invigorating physical exercise.",
                mood = "Unstoppable Drive",
                embrace = listOf("Courageous boldness", "Direct accountability"),
                release = listOf("Impatient temper", "Dismissing practical details")
            ),
            DailyTransitTemplate(
                text = "Eloquent eloquence, sharp business strategy, and intellectual clarity define today's transits. A pitch, presentation, or negotiation delivered with genuine warmth wins enthusiastic support from decision-makers. In partnerships, transparent dialogue about shared responsibilities builds lasting alignment. Finances look promising, with a positive lead on a creative or secondary venture. Enjoy witty, stimulating conversation tonight.",
                why = "Mercury activates your sector of creative communication, sharpening your persuasive rhetoric and commercial insight.",
                todo = "Deliver your key message or pitch with poise; organize your digital files and priority calendar.",
                mood = "Eloquent Impact",
                embrace = listOf("Persuasive eloquence", "Clear collaboration"),
                release = listOf("Dramatic exaggeration", "Ignoring constructive notes")
            ),
            DailyTransitTemplate(
                text = "Expansive fortune, noble generosity, and professional expansion grace your path today. Recognition for past dedication arrives from an influential mentor or executive authority. In romance and friendships, your buoyant spirit creates an atmosphere of festive celebration wherever you go. Finances are favored for long-range investments and legacy planning. Share your good fortune with an encouraging word or gift.",
                why = "Jupiter casts a majestic trine into your sector of recognition and higher wisdom, bestowing auspicious synchronicity.",
                todo = "Celebrate a milestone achieved this month; mentor someone who admires your journey and craft.",
                mood = "Golden Fortune",
                embrace = listOf("Noble generosity", "Long-range mastery"),
                release = listOf("Arrogant assumptions", "Careless expenditures")
            ),
            DailyTransitTemplate(
                text = "Irresistible charm, artistic inspiration, and romantic warmth illuminate your world today. Connections with loved ones feel effortless, tender, and deeply celebratory. If navigating a creative project, your aesthetic instincts are operating at peak brilliance, trust your taste implicitly. Financial matters flow smoothly, with delightful perks or gifts indicated. Enjoy a glamorous, joyful dinner or cultural outing.",
                why = "Venus highlights your sector of creative romance and beauty, drawing adoration and aesthetic abundance.",
                todo = "Dress in a way that honors your regal confidence; plan a memorable evening date or celebration with close friends.",
                mood = "Regal Romance",
                embrace = listOf("Aesthetic brilliance", "Playful affection"),
                release = listOf("Superficial posturing", "Taking loved ones for granted")
            ),
            DailyTransitTemplate(
                text = "Disciplined leadership, patient structure, and legacy building anchor your energy today. This is the optimal window to review contractual commitments, organize finances, and solidify long-term goals. Your steady reliability inspires confidence in team members and family alike. Health is resilient when you protect your sleep architecture. Rest tonight with the deep satisfaction of work well done.",
                why = "Saturn stabilizes your career foundations, rewarding methodical patience, ethical integrity, and structured excellence.",
                todo = "Review your financial accounts and long-term milestones; complete one tangible task that brings order to your home.",
                mood = "Architect of Legacy",
                embrace = listOf("Disciplined patience", "Enduring craftsmanship"),
                release = listOf("Prideful stubbornness", "Impatience with the process")
            )
        ),
        "Virgo" to listOf(
            DailyTransitTemplate(
                text = "Superb analytical clarity, pragmatic problem-solving, and professional excellence highlight your day. You will effortlessly spot discrepancies and optimize workflows that had confused others for days. In personal conversations, balance sharp logic with genuine warmth, kindness will achieve far more than surgical precision. Finances remain solid as pending receivables or accounts settle smoothly. Maintain upright posture while working.",
                why = "The Sun lights your sector of analytical craftsmanship and daily service, magnifying precision and mental clarity.",
                todo = "Streamline one recurring workflow or spreadsheet before midday; take a conscious 5-minute stretch every two hours.",
                mood = "Flawless Precision",
                embrace = listOf("Pragmatic mastery", "Kind communication"),
                release = listOf("Over-critiquing others", "Paralysis by analysis")
            ),
            DailyTransitTemplate(
                text = "Communal support, collaborative breakthroughs, and shared vision define today's currents. An insightful discussion with trusted allies or teammates simplifies a complex initiative. In personal matters, open yourself to receiving practical help instead of carrying the entire burden alone. Financial planning benefits from conservative adjustments. Enjoy a calm, screen-free dinner that nourishes your digestive system.",
                why = "The Moon moves through your eleventh house of community alliances, creating harmonious flow among trusted collaborators.",
                todo = "Delegate one task to a capable collaborator; write down three things that went remarkably well today.",
                mood = "Harmonious Alliance",
                embrace = listOf("Gracious delegation", "Collaborative trust"),
                release = listOf("Martyrdom instincts", "Micro-managing others")
            ),
            DailyTransitTemplate(
                text = "Focused determination, physical stamina, and milestone breakthroughs propel you forward today. You have the energetic drive to tackle lingering administrative backlogs, organize physical spaces, and resolve technical issues decisively. In business, sticking to hard data gives you an unshakeable advantage. In love, practical acts of service speak volumes. Recharge with clean hydration and a brisk evening walk.",
                why = "Mars charges your sector of daily craft and execution, granting tireless stamina and methodical victory.",
                todo = "Clear your top three operational backlogs before 2 PM; prepare a nutrient-dense, home-cooked evening meal.",
                mood = "Methodical Power",
                embrace = listOf("Relentless execution", "Practical helpfulness"),
                release = listOf("Workplace irritability", "Perfectionist anxiety")
            ),
            DailyTransitTemplate(
                text = "Peak mental acuity, articulate writing, and strategic negotiations take center stage today. Ruling planet Mercury operates at maximum efficiency, making this the best day of the week for contracts, reports, and clear-eyed decisions. In relationships, an honest, transparent talk clears up a long-standing misunderstanding completely. Evening hours bring tranquil satisfaction through reading or creative study.",
                why = "Ruling Mercury forms a pristine aspect to your ascendant, illuminating mental clarity and lucid synthesis.",
                todo = "Draft and send your most critical correspondence before noon; tidy your digital folders and inbox.",
                mood = "Lucid Mastery",
                embrace = listOf("Articulate clarity", "Elegant simplification"),
                release = listOf("Obsessive nitpicking", "Fretting over minor flaws")
            ),
            DailyTransitTemplate(
                text = "Fortunate expansion, professional recognition, and collaborative prosperity surround your day. Influential decision-makers appreciate your reliability and thoroughness, potentially offering an expanded scope of authority. In personal connections, mutual generosity and emotional warmth deepen your bond. Financial investments in tools, education, or wellness yield outstanding long-term value. Savor a peaceful evening under the sky.",
                why = "Jupiter casts an auspicious trine across your angle of professional mastery, opening doors of lasting abundance.",
                todo = "Present your strategic findings to stakeholders; allocate a portion of your budget toward personal development.",
                mood = "Abundant Validation",
                embrace = listOf("Generous optimism", "Recognizing your worth"),
                release = listOf("Imposter syndrome", "Excessive frugality")
            ),
            DailyTransitTemplate(
                text = "Sensory grace, soothing aesthetics, and heartfelt affection soften your demanding routines today. Stepping away from productivity pressures to enjoy beautiful art, fragrant tea, or a walk in nature restores your soul. In romance, gentle vulnerability brings deep intimacy, allow someone to pamper you for a change. Finances flow smoothly, with unexpected savings or discounts indicated. Treat yourself with loving compassion.",
                why = "Venus graces your solar sector of personal equilibrium, harmonizing mental focus with deep emotional pleasure.",
                todo = "Indulge in a warm aromatic bath or calming tea ritual; accept a compliment gracefully without downplaying it.",
                mood = "Serene Grace",
                embrace = listOf("Sensory mindfulness", "Gentle self-love"),
                release = listOf("Guilt over resting", "Self-deprecating humor")
            ),
            DailyTransitTemplate(
                text = "Methodical consolidation, structural integrity, and unshakeable inner peace anchor your weekend. All the careful effort you invested over recent weeks now forms a stable, dependable foundation. In personal affairs, honoring your commitments on time brings profound mutual trust. Health is resilient when you maintain regular sleep and wholesome nutrition. Sleep deeply, knowing everything is in order.",
                why = "Saturn reinforces your foundational structures, rewarding patient craft, unwavering consistency, and quiet excellence.",
                todo = "Organize one high-use living space; set your top three realistic goals for the upcoming week.",
                mood = "Tranquil Order",
                embrace = listOf("Patient craftsmanship", "Unshakeable peace"),
                release = listOf("Worrying about tomorrow", "Excessive vigilance")
            )
        ),
        "Libra" to listOf(
            DailyTransitTemplate(
                text = "Elegance, diplomatic mastery, and profitable partnerships define your day. A collaborative initiative or joint venture makes remarkable progress when you facilitate balanced dialogue between differing perspectives. Financial gains through creative work, royalties, or secondary channels are indicated. In romance, heartfelt gestures and aesthetic harmony create an unforgettable spark. Health is sound; protect your energy from noisy environments.",
                why = "The Sun lights up your eleventh house of community alliances and visionary projects, magnifying social grace and leadership.",
                todo = "Facilitate a win-win agreement in your primary project; arrange fresh flowers or beautiful accents in your home.",
                mood = "Diplomatic Elegance",
                embrace = listOf("Equitable balance", "Social grace"),
                release = listOf("People-pleasing hesitation", "Passive indecision")
            ),
            DailyTransitTemplate(
                text = "Intuitive tact, professional poise, and emotional composure highlight your day. You will effortlessly navigate cross-functional workplace tensions by speaking with measured grace and calm neutrality. In personal connections, listening deeply to your partner's unspoken needs builds enduring trust. Financial matters favor conservative planning. Conclude your workday on time to enjoy unhurried personal stillness.",
                why = "The Moon transits your Midheaven of public stature, endowing your words with intuitive authority and soothing presence.",
                todo = "Listen attentively without immediately offering a fix; take 15 minutes of quiet time to center your heart before rest.",
                mood = "Poised Authority",
                embrace = listOf("Intuitive diplomacy", "Emotional composure"),
                release = listOf("Internalizing others' drama", "Avoiding necessary conflict")
            ),
            DailyTransitTemplate(
                text = "Decisive initiative, passionate conviction, and bold relationship clarity energize your day. Where you previously hesitated to disrupt artificial peace, you now find the courage to express your authentic needs cleanly and without apology. At work, taking the lead on a stagnant project breaks through the impasse instantly. Personal magnetism is at an all-time high. Enjoy vigorous movement to keep stamina vibrant.",
                why = "Mars energizes your partnership axis, demanding authentic truth-telling over surface-level compromise.",
                todo = "Address one delicate topic directly and warmly; engage in 20 minutes of rhythmic cardio or dance.",
                mood = "Courageous Truth",
                embrace = listOf("Decisive boundaries", "Authentic passion"),
                release = listOf("Faux harmony", "Resentful acquiescence")
            ),
            DailyTransitTemplate(
                text = "Intellectual equilibrium, articulate negotiations, and brilliant aesthetic design peak today. You can spot the exact balance point in contractual language or design aesthetics that satisfies all stakeholders. In romance, witty banter and mutual intellectual curiosity reignite shared joy. Finances look favorable for acquiring lasting, well-crafted essentials. Spend the evening indulging in fine music or poetry.",
                why = "Mercury sharpens your ninth house of higher ideas and legal balance, favoring clean contracts and lucid synthesis.",
                todo = "Finalize terms on an important agreement before midday; write a thoughtful note to an admired collaborator.",
                mood = "Harmonious Intellect",
                embrace = listOf("Lucid communication", "Artistic discrimination"),
                release = listOf("Over-thinking choices", "Sugar-coating tough facts")
            ),
            DailyTransitTemplate(
                text = "Auspicious growth, legal validation, and expansive prosperity surround your endeavors today. A mentor, partner, or business associate offers valuable resources that elevate your creative trajectory. In personal relationships, generous goodwill bridges any recent divides, be the first to offer an encouraging perspective. Financial prospects look remarkably bright. Step out under open skies to absorb the universe's abundant flow.",
                why = "Jupiter casts a beneficent ray into your sector of horizons, expanding your vision, fortune, and relational blessings.",
                todo = "Map out your next artistic or professional milestone; express gratitude to those who open doors for you.",
                mood = "Fortunate Abundance",
                embrace = listOf("Expansive gratitude", "Cultivating mentors"),
                release = listOf("False modesty", "Doubting your deservingness")
            ),
            DailyTransitTemplate(
                text = "Radiant magnetism, tender romance, and sublime artistic inspiration define today's astrological weather. Ruling planet Venus showers your sign in grace, drawing admirers, creative epiphanies, and heartfelt affection with effortless ease. Connections with loved ones feel tender, joyful, and deeply restorative. Financial benefits or delightful gifts arrive unexpectedly. Treat yourself to sensory beauty and loving kindness.",
                why = "Ruling planet Venus radiates at peak strength in your ascendant, illuminating your natural charm, aesthetic genius, and love.",
                todo = "Express heartfelt affection to someone special; dress in colors and fabrics that make you feel truly luminous.",
                mood = "Luminous Allure",
                embrace = listOf("Aesthetic genius", "Tender affection"),
                release = listOf("Self-deprecating thoughts", "Codependent tendencies")
            ),
            DailyTransitTemplate(
                text = "Disciplined self-care, healthy boundaries, and foundational stability anchor your weekend. This is the optimal window to organize domestic spaces, establish financial budgets, and set firm limits around your personal availability. True peace comes from honoring your internal equilibrium rather than pleasing everyone else. Health is resilient; honor your body with deep, uninterrupted rest tonight.",
                why = "Saturn anchors your foundational fourth house, rewarding emotional maturity, patient boundaries, and structured inner peace.",
                todo = "Declutter your living sanctuary; set firm boundaries on your work devices starting early this evening.",
                mood = "Grounded Equilibrium",
                embrace = listOf("Firm boundaries", "Honoring your needs"),
                release = listOf("Guilt over saying no", "Over-extending your time")
            )
        ),
        "Scorpio" to listOf(
            DailyTransitTemplate(
                text = "Strategic authority, executive breakthroughs, and unyielding focus highlight your day. You have the razor-sharp discernment to solve complex logistical or technical problems that baffled others. Keep confidential business strategies private until execution is complete. In relationships, genuine emotional vulnerability spoken with calm honesty opens the door to profound intimacy. Financial conditions remain strong and steady.",
                why = "The Sun lights your solar tenth house of achievement, spotlighting your competence and commanding respect from peers.",
                todo = "Deliver your key deliverable with quiet confidence; practice 5 minutes of focused breathwork before high-stakes talks.",
                mood = "Strategic Mastery",
                embrace = listOf("Quiet authority", "Strategic timing"),
                release = listOf("Premature disclosure", "Unnecessary suspicion")
            ),
            DailyTransitTemplate(
                text = "Visionary intuition, spiritual discernment, and emotional renewal set the tone today. A hunch regarding an investment, career pivot, or personal connection proves remarkably accurate, honor your inner knowing. At work, behind-the-scenes research yields valuable leverage. In love, deep empathy dissolves old defenses and restores passionate closeness. Conclude your day with relaxing music or quiet contemplation near water.",
                why = "The Moon moves through a sympathetic water trine in your ninth house, granting uncanny foresight and profound emotional peace.",
                todo = "Write down your intuitive impressions before acting; enjoy an unhurried, screen-free dinner with someone you trust.",
                mood = "Profound Insight",
                embrace = listOf("Intuitive trust", "Emotional regeneration"),
                release = listOf("Brooding on the past", "Refusing to forgive")
            ),
            DailyTransitTemplate(
                text = "Unstoppable drive, transformative courage, and competitive dominance energize your day. Ruling planet Mars grants you the stamina to break through barriers and complete ambitious tasks that require fearless determination. In professional negotiations, your conviction inspires confidence; just make sure to confirm all commitments in writing. Physical energy is surging, channel it into an intense workout or outdoor run.",
                why = "Ruling planet Mars charges your sector of personal power, giving you the force to conquer obstacles decisively.",
                todo = "Tackle the single most intimidating task on your agenda before noon; engage in 25 minutes of vigorous physical movement.",
                mood = "Fierce Resolve",
                embrace = listOf("Fearless courage", "Decisive breakthrough"),
                release = listOf("Controlling every detail", "Harboring grudges")
            ),
            DailyTransitTemplate(
                text = "Confidential communications, financial auditing, and strategic negotiations take center stage today. Your penetrating mind spots details, fine-print clauses, and hidden synergies that others completely missed. In partnerships, clear agreements regarding shared resources prevent future confusion. In romance, quiet, honest conversations forge unshakeable bonds. Evening is ideal for deep investigative reading or journaling.",
                why = "Mercury activates your eighth house of shared assets and strategic insight, favoring shrewd analysis and transparent agreements.",
                todo = "Review contractual terms and financial balances thoroughly; clear digital clutter and old message archives.",
                mood = "Penetrating Clarity",
                embrace = listOf("Thorough investigation", "Transparent agreements"),
                release = listOf("Cynical paranoia", "Holding back honest feelings")
            ),
            DailyTransitTemplate(
                text = "Creative brilliance, passionate romance, and expansive fortune bless your path today. An innovative idea regarding your creative portfolio or commercial venture receives enthusiastic validation. In love, your magnetic presence inspires deep devotion and joyful passion. Financial prospects are bright, particularly when backed by your disciplined expertise. Celebrate life's magic with someone who truly appreciates your depth.",
                why = "Jupiter casts an auspicious trine into your solar fifth house, unlocking floods of creative joy and romantic fortune.",
                todo = "Dedicate an hour to a passionate personal project; express sincere appreciation to someone who honors your soul.",
                mood = "Passionate Triumph",
                embrace = listOf("Creative ecstasy", "Magnanimous trust"),
                release = listOf("Fear of vulnerability", "Emotional scarcity")
            ),
            DailyTransitTemplate(
                text = "Healing grace, intimate understanding, and profound renewal soften your world today. Releasing past resentments acts like an instant weight lifted from your spirit, recharging your vitality immediately. In personal relationships, tender trust and emotional safety make this an exceptionally nourishing evening. Financial matters flow smoothly, with unexpected perks or savings indicated. Treat yourself with deep compassion.",
                why = "Venus graces your sector of intimate transformation, melting old barriers and inviting profound emotional abundance.",
                todo = "Practice conscious forgiveness of an old slight; create a peaceful, softly-lit sanctuary for your evening wind-down.",
                mood = "Sacred Healing",
                embrace = listOf("Vulnerable trust", "Emotional release"),
                release = listOf("Clinging to past wounds", "Self-protective isolation")
            ),
            DailyTransitTemplate(
                text = "Mental fortitude, methodical planning, and structural mastery anchor your weekend. All the strategic ground you claimed over recent weeks now settles into an unshakeable fortress of progress. This is the optimal window to organize weekly schedules, review financial portfolios, and establish firm boundaries. Health is robust when you honor regular sleep cycles. Rest tonight with unshakeable peace.",
                why = "Saturn stabilizes your third house of intellect, rewarding disciplined thinking, clear boundaries, and methodical patience.",
                todo = "Finalize your top three strategic milestones for the coming week; enjoy an early, screen-free night of deep rest.",
                mood = "Unshakeable Citadel",
                embrace = listOf("Disciplined patience", "Emotional self-sovereignty"),
                release = listOf("Ruminating on problems", "Premature panic")
            )
        ),
        "Sagittarius" to listOf(
            DailyTransitTemplate(
                text = "Expansive vision, joyful optimism, and fortuitous timing define your astrological climate today. An exciting opportunity regarding higher education, international collaboration, or long-term investments presents itself with tremendous potential. Your infectious enthusiasm inspires collaborators and family members alike. Financial conditions look promising, though budgeting for upcoming travel is wise. Spend time outside under open skies to expand your spirit.",
                why = "The Sun illuminates your ninth house of higher horizons, casting bright illumination on your grandest life aspirations.",
                todo = "Map out your next three-month adventure or learning milestone; share an uplifting perspective in team discussions.",
                mood = "Expansive Optimism",
                embrace = listOf("Philosophical vision", "Infectious joy"),
                release = listOf("Careless over-promising", "Neglecting operational details")
            ),
            DailyTransitTemplate(
                text = "Financial discernment, intuitive clarity, and joint resource strategy take priority today. A thoughtful discussion regarding shared investments, insurance, or commercial terms reveals a profitable path forward. In personal matters, listening to a partner's quiet concerns deepens emotional security. At work, steady research behind the scenes beats impulsive launches. Hydrate thoroughly and enjoy a calming evening at home.",
                why = "The Moon moves through your eighth house of shared resources, granting sharp intuitive instincts around wealth and trust.",
                todo = "Audit your shared expenses or recurring subscriptions; take 10 minutes of quiet breathing to center your thoughts.",
                mood = "Grounded Insight",
                embrace = listOf("Financial strategy", "Empathetic listening"),
                release = listOf("Impulsive expenditures", "Evading serious talks")
            ),
            DailyTransitTemplate(
                text = "Dynamic energy, creative courage, and athletic vitality surge through your chart today. You have the fiery stamina to champion an ambitious pitch, initiate a bold creative venture, and tackle physical hurdles with joy. In romance, playful banter and spontaneous adventure create a thrilling spark. Channel your high spirits into an invigorating outdoor workout or sporting activity.",
                why = "Mars charges your sector of passionate action, giving you the courage and vitality to conquer ambitious frontiers.",
                todo = "Launch that bold idea or pitch before midday; spend 30 minutes in vigorous physical activity outdoors.",
                mood = "Fiery Velocity",
                embrace = listOf("Audacious initiative", "Joyful spontaneity"),
                release = listOf("Blunt tactlessness", "Abandoning tasks halfway")
            ),
            DailyTransitTemplate(
                text = "Lucid dialogue, strategic negotiations, and relationship harmony take center stage today. In business partnerships, clear expectations set early will keep morale high and misunderstandings zero. In love, a frank, humorous conversation resolves a lingering ambiguity instantly. Financial prospects look favorable for joint agreements. Conclude your workday on time to enjoy witty conversation with friends.",
                why = "Mercury activates your seventh house of partnership, promoting balanced agreements and transparent communication.",
                todo = "Send clear follow-up notes after all key discussions; invite your partner or close friend to an engaging conversation.",
                mood = "Transparent Flow",
                embrace = listOf("Clear communication", "Balanced agreements"),
                release = listOf("Exaggerating facts", "Speaking over others")
            ),
            DailyTransitTemplate(
                text = "Grand blessings, noble generosity, and commercial expansion shower your day with auspicious grace. Ruling planet Jupiter radiates benevolence across your chart, opening doors of opportunity and uplifting everyone in your orbit. Influential peers seek your philosophical guidance on major decisions. Finances look remarkably strong. Celebrate your progress and share your abundance through generous encouragement.",
                why = "Ruling planet Jupiter casts a magnificent aspect upon your ascendant, opening golden doors of fortune and serendipity.",
                todo = "Celebrate a major milestone achieved recently; mentor a rising peer who could benefit from your wisdom.",
                mood = "Golden Abundance",
                embrace = listOf("Magnanimous generosity", "Unwavering faith"),
                release = listOf("Arrogant complacency", "Reckless over-extension")
            ),
            DailyTransitTemplate(
                text = "Social fellowship, charming camaraderie, and romantic warmth illuminate your world today. Group gatherings, celebratory dinners, and communal collaborations feel effortless, uplifting, and deeply fun. If navigating an artistic block, stepping into a lively social or cultural setting will trigger instant inspiration. Finances stabilize as an anticipated payment clears smoothly. Enjoy a festive, memorable evening.",
                why = "Venus elevates your sector of friendships and communal joy, surrounding you with genuine affection and laughter.",
                todo = "Organize a spontaneous dinner or gathering with close friends; express sincere gratitude to someone who uplifts you.",
                mood = "Joyful Camaraderie",
                embrace = listOf("Warm fellowship", "Cultural appreciation"),
                release = listOf("Aloof detachment", "Taking friends for granted")
            ),
            DailyTransitTemplate(
                text = "Pragmatic discipline, financial consolidation, and steady foundations anchor your weekend. Balancing your grand visions with methodical budgeting and organized routines brings immense peace of mind. A seasoned elder or financial advisor provides invaluable perspective if you ask directly. Personal life is tranquil when commitments are honored faithfully. Sleep deeply with the knowledge that your future is secure.",
                why = "Saturn stabilizes your second house of wealth, rewarding patient discipline, steady savings, and grounded mastery.",
                todo = "Review your financial accounts and set an intentional savings goal; complete one tangible domestic chore.",
                mood = "Grounded Sovereign",
                embrace = listOf("Patient discipline", "Honoring commitments"),
                release = listOf("Restless impatience", "Financial impulsiveness")
            )
        ),
        "Capricorn" to listOf(
            DailyTransitTemplate(
                text = "Formidable resilience, executive mastery, and milestone breakthroughs define your day. Hard work invested over previous months now receives tangible validation from senior decision-makers and clients. In business, your methodical preparation gives you an unshakeable advantage in any negotiation. Personal connections thrive when you offer practical support and quiet warmth. Take 15 minutes tonight to unwind without work thoughts.",
                why = "The Sun illuminates your sector of transformative achievement, magnifying your strategic authority and executive stamina.",
                todo = "Finalize your top work deliverable before 2 PM; practice 5 minutes of measured breathing before important calls.",
                mood = "Executive Mastery",
                embrace = listOf("Strategic timing", "Quiet authority"),
                release = listOf("Micromanagement", "Cold emotional detachment")
            ),
            DailyTransitTemplate(
                text = "Partnership harmony, empathetic dialogue, and shared goals take center stage today. In business or personal ventures, listening attentively to your collaborator's perspective reveals a creative compromise that benefits both sides. In romance, gentle vulnerability deepens intimacy, let down your guard and share what brings you peace. Financial matters favor conservative long-term investments. Enjoy a tranquil dinner with loved ones.",
                why = "The Moon transits your seventh house of partnership, softening boundaries and cultivating mutual loyalty and trust.",
                todo = "Invite your partner or top collaborator to share their thoughts first; enjoy an unhurried, home-cooked evening meal.",
                mood = "Harmonious Trust",
                embrace = listOf("Empathetic partnership", "Loyal collaboration"),
                release = listOf("Defensive walls", "Assuming the worst")
            ),
            DailyTransitTemplate(
                text = "Dynamic energy, domestic upgrades, and purposeful action invigorate your day. You have the stamina to clear stubborn backlogs, streamline physical spaces, and resolve complex administrative hurdles with calm efficiency. In family life, taking the initiative on a shared responsibility restores harmony completely. Health is vigorous; engage in physical stretching or strength exercise to maintain stamina.",
                why = "Mars charges your foundational fourth house, providing determined energy to fortify your home, physical vitality, and boundaries.",
                todo = "Tackle the most demanding organizational task on your plate; engage in 20 minutes of physical stretching or exercise.",
                mood = "Purposeful Drive",
                embrace = listOf("Decisive action", "Fortifying foundations"),
                release = listOf("Internalizing stress", "Curt impatience with family")
            ),
            DailyTransitTemplate(
                text = "Sharp analytical acumen, streamlined workflows, and clear contracts peak under today's transits. Your meticulous attention to detail allows you to catch errors and optimize operational processes with remarkable precision. In professional meetings, concise, data-driven presentations earn immediate respect. Financial inflows look steady, with a positive update on a pending contract. Evening brings peace when you step away from screens.",
                why = "Mercury activates your sixth house of craftsmanship and systems, favoring operational excellence and clear documentation.",
                todo = "Audit your weekly deliverables and documentation; declutter your workspace before leaving your desk.",
                mood = "Pragmatic Precision",
                embrace = listOf("Operational excellence", "Clear documentation"),
                release = listOf("Perfectionist paralysis", "Overworking beyond limits")
            ),
            DailyTransitTemplate(
                text = "Wealth expansion, commercial blessings, and structural triumph surround your pursuits today. An investment, real estate milestone, or business project yields encouraging evidence of enduring growth. In personal relationships, your steadfast loyalty makes you an unshakeable anchor for those you care about. Financial planning favors building generational security. Take time under the open sky to appreciate how far you have climbed.",
                why = "Jupiter casts an auspicious trine into your sector of tangible assets and security, expanding your long-term prosperity.",
                todo = "Celebrate a milestone achieved through patient discipline; review your budget for upcoming capital investments.",
                mood = "Prosperous Stature",
                embrace = listOf("Generous leadership", "Long-range vision"),
                release = listOf("Scarcity fears", "All-work-no-play mindset")
            ),
            DailyTransitTemplate(
                text = "Career prestige, diplomatic elegance, and magnetic respect define today's astrological weather. Influential peers and leadership recognize your poise, dependable integrity, and exceptional taste. In romance, heartfelt appreciation and reliable follow-through build unshakeable emotional security. Financial matters flow smoothly, with unexpected perks or savings indicated. Treat yourself with loving dignity.",
                why = "Venus illuminates your Midheaven of career reputation, bestowing charm, diplomatic grace, and professional acclaim.",
                todo = "Accept congratulations or praise with graceful dignity; create a soothing, beautiful environment for your evening wind-down.",
                mood = "Diplomatic Prestige",
                embrace = listOf("Professional poise", "Aesthetic refinement"),
                release = listOf("Rigid self-denial", "Dismissing emotional needs")
            ),
            DailyTransitTemplate(
                text = "Sovereign mastery, patient discipline, and enduring resilience anchor your weekend. Ruling planet Saturn rewards your unwavering consistency with profound peace of mind and tangible stability. This is the optimal window to review long-term roadmaps, organize financial records, and honor personal boundaries. Health is robust when you prioritize deep, restorative sleep tonight.",
                why = "Ruling planet Saturn anchors your ascendant, bestowing quiet authority, unshakeable stamina, and enduring wisdom.",
                todo = "Reflect on the major milestones you have conquered this year; get to bed early with screen-free relaxation.",
                mood = "Sovereign Anchor",
                embrace = listOf("Patient mastery", "Unshakeable integrity"),
                release = listOf("Harsh self-criticism", "Rushing the harvest")
            )
        ),
        "Aquarius" to listOf(
            DailyTransitTemplate(
                text = "Innovative vision, intellectual brilliance, and collaborative insight highlight your day. You will spot unconventional patterns and technological solutions that bypass stale bureaucratic hurdles effortlessly. In business partnerships, transparent dialogue about shared vision keeps team enthusiasm running high. In romance, a spontaneous, intellectually stimulating date sparks joyful closeness. Step outside midday to give your mind spacious breathing room.",
                why = "The Sun lights your seventh house of visionary partnership, bringing inspiring allies and collaborative breakthroughs.",
                todo = "Share your most unconventional idea with a trusted collaborator; step away from screens for a 15-minute midday walk.",
                mood = "Visionary Spark",
                embrace = listOf("Original solutions", "Intellectual equality"),
                release = listOf("Aloof contrarianism", "Impatience with convention")
            ),
            DailyTransitTemplate(
                text = "Mindful routines, bodily wellness, and ergonomic harmony take priority today. Streamlining your daily schedule and eliminating digital clutter creates an immediate sense of mental liberation. In personal connections, your empathetic support offers comfort to a friend navigating uncertainty. Financial planning favors prudent, automated savings. Conclude your evening with light reading or calming meditation.",
                why = "The Moon transits your sixth house of daily craft and vitality, guiding you to anchor your inventive mind in clean routines.",
                todo = "Automate or simplify one repetitive daily task; enjoy a nutritious, wholesome dinner away from glowing screens.",
                mood = "Streamlined Calm",
                embrace = listOf("Mindful wellness", "Practical simplification"),
                release = listOf("Over-thinking systems", "Neglecting bodily needs")
            ),
            DailyTransitTemplate(
                text = "Electrifying momentum, courageous advocacy, and rapid creative synthesis propel you forward. You have the fearless drive to champion progressive ideas, publish thought leadership, and rally collaborators behind a noble cause. In career matters, quick cognitive agility helps you resolve sudden changes with composure. Channel your abundant mental energy into dedicated writing or an intense workout.",
                why = "Mars energizes your third house of communication, granting sharp persuasion, rapid execution, and bold advocacy.",
                todo = "Publish that article, post, or pitch before 1 PM; engage in 25 minutes of brisk outdoor exercise to release tension.",
                mood = "Electrifying Drive",
                embrace = listOf("Bold advocacy", "Authentic expression"),
                release = listOf("Argumentative rebelliousness", "Scattered priorities")
            ),
            DailyTransitTemplate(
                text = "Creative breakthroughs, playful brainstorming, and intellectual agility take center stage today. An innovative idea regarding your home, portfolio, or technological setup proves both elegant and functional. In personal relationships, shared curiosity and witty banter restore a joyful spark. Finances look promising, with an encouraging signal regarding a collaborative venture. Evening hours bring deep creative satisfaction.",
                why = "Mercury activates your fifth house of creative expression, unlocking floods of ingenious ideas and playful banter.",
                todo = "Sketch or write down an inventive concept that arrived out of nowhere; compliment someone on their original thinking.",
                mood = "Ingenious Play",
                embrace = listOf("Creative originality", "Playful wit"),
                release = listOf("Over-intellectualizing feelings", "Sarcastic detachment")
            ),
            DailyTransitTemplate(
                text = "Expansive community fortune, visionary alliances, and collective blessing surround your day. An open-source initiative, community project, or professional network opens extraordinary doors for your unique voice. In personal connections, your broad-minded generosity uplifts everyone around you. Financial conditions are favorable for long-range, forward-looking investments. Celebrate life's magic with fellow dreamers.",
                why = "Jupiter casts an auspicious glow across your sector of community and visionary networks, multiplying collective reach.",
                todo = "Connect with an innovative community or group; write down your boldest vision for collective human elevation.",
                mood = "Collective Elevation",
                embrace = listOf("Broad-minded generosity", "Inspiring community"),
                release = listOf("Cynical disillusionment", "Elitist isolation")
            ),
            DailyTransitTemplate(
                text = "Philosophical inspiration, cross-cultural charm, and romantic resonance grace your world today. Exploring new concepts, art forms, or international perspectives triggers profound creative clarity. In love, deep emotional connection blooms through shared ideals and mutual intellectual respect. Financial matters flow smoothly, with unexpected savings or gift benefits indicated. Treat yourself to inspiring cultural experiences.",
                why = "Venus elevates your ninth house of higher wisdom, bringing aesthetic beauty, harmonious connections, and philosophical grace.",
                todo = "Immerse yourself in a book or documentary outside your usual genre; express heartfelt affection to someone special.",
                mood = "Philosophical Grace",
                embrace = listOf("Expansive curiosity", "Heartfelt idealism"),
                release = listOf("Dogmatic theories", "Emotional detachment")
            ),
            DailyTransitTemplate(
                text = "Quiet internal alignment, strategic discipline, and long-range consolidation anchor your weekend. Stepping into peaceful solitude to review your technological and personal roadmap will leave your spirit deeply grounded. In personal life, respecting your need for spacious downtime restores mental vitality completely. Health is resilient; honor your body with deep, uninterrupted rest tonight.",
                why = "Saturn anchors your twelfth house of inner mastery, rewarding contemplative stillness, firm boundaries, and structured rest.",
                todo = "Audit your weekly tech habits and set screen-free windows; complete one tangible chore that restores physical order.",
                mood = "Contemplative Peace",
                embrace = listOf("Restorative solitude", "Long-range vision"),
                release = listOf("Mental exhaustion", "Guilt over taking downtime")
            )
        ),
        "Pisces" to listOf(
            DailyTransitTemplate(
                text = "Creative purpose, practical craftsmanship, and intuitive vitality highlight your day. You will effortlessly direct your compassionate vision into organized, tangible outcomes that benefit everyone involved. In professional tasks, following your calm instincts guides you through complex interpersonal undercurrents smoothly. Financial situation improves steadily as pending matters settle favorably. Take time this evening for deep hydration and restorative rest.",
                why = "The Sun illuminates your sector of daily service and craft, helping you anchor your mystical vision in organized execution.",
                todo = "Complete your top practical priority before early afternoon; enjoy 10 minutes of quiet visualization before dinner.",
                mood = "Grounded Vision",
                embrace = listOf("Tangible artistry", "Calm discernment"),
                release = listOf("Drifting into escapism", "Absorbing others' worry")
            ),
            DailyTransitTemplate(
                text = "Luminous creative inspiration, romantic tenderness, and empathetic depth set the tone today. A breakthrough regarding an artistic project, musical interest, or personal decision arrives in quiet moments. In romance and close friendships, warmth and compassionate listening create unshakeable emotional harmony. Financial planning favors patient security. Spend unhurried evening time near water or in creative contemplation.",
                why = "The Moon moves through a sympathetic water trine in your fifth house of joy, unlocking creative inspiration and romantic harmony.",
                todo = "Dedicate 20 minutes to an artistic or musical endeavor; express tender gratitude to someone who protects your peace.",
                mood = "Luminous Serenity",
                embrace = listOf("Artistic inspiration", "Tender compassion"),
                release = listOf("Self-sacrificing patterns", "Second-guessing your feelings")
            ),
            DailyTransitTemplate(
                text = "Courageous financial clarity, material grounding, and purposeful determination invigorate your day. You find the quiet confidence to state your professional worth, send pending invoices, and protect your material interests decisively. In relationships, direct honesty spoken with warmth dissolves lingering doubts. Physical energy is resilient, enjoy a brisk nature walk or mindful movement to ground your spirit.",
                why = "Mars charges your second house of value and income, granting determined follow-through and healthy self-worth boundaries.",
                todo = "Follow up on a financial or contractual matter with calm confidence; engage in 20 minutes of grounding physical exercise.",
                mood = "Grounded Worth",
                embrace = listOf("Financial sovereignty", "Healthy self-advocacy"),
                release = listOf("Undervaluing your gifts", "Hesitating to ask for your worth")
            ),
            DailyTransitTemplate(
                text = "Heart-centered dialogue, relationship clarity, and diplomatic understanding take center stage today. In partnerships, transparent and gentle communication resolves a past misunderstanding with effortless grace. A business collaborator or trusted friend offers wise advice that simplifies an ongoing project. In romance, sweet conversations restore deep emotional trust. Evening hours bring tranquil satisfaction.",
                why = "Mercury activates your seventh house of partnership, promoting clear, empathetic communication and balanced agreements.",
                todo = "Initiate an honest, heart-to-heart conversation with a collaborator or loved one; write down three things you are grateful for.",
                mood = "Empathetic Clarity",
                embrace = listOf("Heart-centered dialogue", "Transparent agreements"),
                release = listOf("Indirect communication", "Bottling up feelings")
            ),
            DailyTransitTemplate(
                text = "Auspicious spiritual synchronicity, creative expansion, and fortunate timing shower your day. Ruling planet Jupiter casts a radiant glow across your chart, blessing your intuition and guiding you toward serendipitous encounters. Professional and personal ventures backed by your genuine compassion receive warm validation. Financial inflows look promising. Step outside to breathe deeply and celebrate the cosmos's abundant flow.",
                why = "Ruling planet Jupiter casts a magnificent aspect upon your ascendant, opening golden doors of intuitive wisdom and luck.",
                todo = "Trust a strong intuitive nudge regarding a personal decision; share an encouraging, uplifting word with a peer.",
                mood = "Mystical Fortune",
                embrace = listOf("Intuitive trust", "Generous compassion"),
                release = listOf("Imposter syndrome", "Worrying about external validation")
            ),
            DailyTransitTemplate(
                text = "Deep emotional healing, intimate trust, and transformative tenderness define today's astrological weather. Releasing old emotional burdens acts like a sacred breath of fresh air, filling your heart with serene peace. In romance, profound soul-level bonding creates an unforgettable atmosphere of mutual sanctuary. Financial conditions flow smoothly, with unexpected perks or savings indicated. Treat yourself with loving tenderness.",
                why = "Venus graces your eighth house of intimate transformation, surrounding you with deep emotional safety and affection.",
                todo = "Take a soothing, aromatic bath or tea ritual; tell someone you deeply care about how much they mean to you.",
                mood = "Sacred Sanctuary",
                embrace = listOf("Vulnerable intimacy", "Emotional rejuvenation"),
                release = listOf("Guarded cynicism", "Fear of letting love in")
            ),
            DailyTransitTemplate(
                text = "Disciplined boundaries, personal sovereignty, and unshakeable inner peace anchor your weekend. Methodically protecting your time and space allows your sensitive spirit to recharge completely. A senior mentor or spiritual elder offers comforting counsel that validates your life journey. Health is strong when you honor consistent, screen-free sleep routines. Rest tonight with unshakeable serenity.",
                why = "Saturn anchors your first house of self, empowering you to hold firm, loving boundaries and build lasting peace.",
                todo = "Declutter your sleeping sanctuary; enjoy an unhurried, screen-free evening of meditation or restorative music.",
                mood = "Serene Sovereign",
                embrace = listOf("Loving boundaries", "Sacred rest"),
                release = listOf("Over-extending your energy", "Guilt over taking solitude")
            )
        )
,
        "Taurus" to listOf(
            DailyTransitTemplate(
                text = "Steady, grounding energy highlights your financial and career sectors today. A long-awaited project or financial transaction receives encouraging validation from decision-makers. In partnerships, practical support speaks louder than grandiose promises, cook a wholesome meal or assist with a practical matter. Physical health is strong, but avoid skipping meals during busy hours. Evening brings profound peace when you step away from productivity pressures.",
                why = "Venus forms a grounded trine to your ascendant, harmonizing material security and emotional calm.",
                todo = "Review your financial accounts calmly; spend 15 minutes walking barefoot or connecting with nature.",
                mood = "Steadfast Abundance",
                embrace = listOf("Organized finances", "Grounded presence"),
                release = listOf("Resisting necessary pivots", "Hoarding stress")
            ),
            DailyTransitTemplate(
                text = "Creative instincts and sensory enjoyment flourish under today's planetary currents. An innovative idea regarding your home or professional portfolio proves both elegant and practical. In romance, gentle honesty deepens emotional intimacy; share what brings you comfort. Finances are favorable for purchasing enduring, high-quality essentials. Hydrate thoroughly and practice gentle neck and shoulder stretches to release residual tension.",
                why = "The Moon glides through your sector of creativity and self-worth, heightening your appreciation for lasting beauty.",
                todo = "Decorate or organize your personal workspace; write down three sensory things you are grateful for today.",
                mood = "Creative Grace",
                embrace = listOf("Sensory mindfulness", "Emotional honesty"),
                release = listOf("Overindulgence", "Stubborn silence")
            ),
            DailyTransitTemplate(
                text = "Determination and strategic stamina are your superpowers today. Where others see obstacles, your patient persistence methodically works out the solution. Professional negotiations favor conservative, well-documented proposals over speculative gambles. In family matters, your calm presence acts as an anchor for others experiencing turbulence. End your day with relaxing music or quiet contemplative reading.",
                why = "Mars provides disciplined drive to your solar sector of tangible outcomes, empowering unwavering follow-through.",
                todo = "Execute your most demanding analytical task before noon; enjoy an unhurried, nourishing evening meal.",
                mood = "Resilient Strength",
                embrace = listOf("Methodical execution", "Calm reassurance"),
                release = listOf("Inflexibility", "Holding old grudges")
            ),
            DailyTransitTemplate(
                text = "Productive dialogue and clarity in joint ventures dominate today's astrological weather. Clarifying shared responsibilities and financial expectations now prevents future complications. A colleague or partner offers a fresh insight that simplifies an ongoing project. In personal life, plan a thoughtful conversation where both voices are heard equally. Health remains sound; prioritize clean sleep habits tonight.",
                why = "Mercury stimulates clear, practical communication in your partnership house, favoring balanced agreements.",
                todo = "Confirm all meeting action items in writing; take 10 minutes of quiet breathing before evening rest.",
                mood = "Practical Clarity",
                embrace = listOf("Transparent agreements", "Active listening"),
                release = listOf("Assumption-making", "Passive resistance")
            ),
            DailyTransitTemplate(
                text = "Fortuitous circumstances surround long-term investments, real estate, and professional growth today. Your hard work over previous months catches the attention of influential peers. In relationships, loyalty and mutual respect create deep emotional contentment. Celebrate small victories without overextending your budget. An evening walk in fresh air grounds your spirit and resets your thoughts.",
                why = "Jupiter casts an expansive glow over your security sector, opening doors to sustained prosperity.",
                todo = "Celebrate a milestone achieved recently; plan your budget for next month's personal growth.",
                mood = "Fortunate Flow",
                embrace = listOf("Generous gratitude", "Long-range vision"),
                release = listOf("Scarcity mindset", "Unnecessary frugality")
            ),
            DailyTransitTemplate(
                text = "Your ruling planet Venus radiates harmony, romance, and artistic appreciation throughout your chart today. Connections with loved ones feel effortless, tender, and deeply nourishing. If navigating a creative block, stepping away to enjoy art or nature will trigger instant inspiration. Financial matters flow smoothly, with unexpected savings or gift benefits indicated. Treat yourself with loving kindness.",
                why = "Venus reigns in peak strength, illuminating your charm, natural diplomacy, and personal magnetism.",
                todo = "Express heartfelt appreciation to someone who supports you; indulge in a comforting, aromatic bath or tea ritual.",
                mood = "Radiant Harmony",
                embrace = listOf("Artistic expression", "Tender affection"),
                release = listOf("Self-deprecating thoughts", "Guilt over resting")
            ),
            DailyTransitTemplate(
                text = "Organization and structural integrity bring immense satisfaction today. Sorting through administrative tasks, organizing domestic spaces, and outlining weekly priorities will leave your mind remarkably light. In relationships, reliable support and follow-through build unshakeable trust. Health is resilient; honor your body's need for consistent sleep schedules.",
                why = "Saturn supports your practical determination, rewarding thoughtful planning with lasting peace of mind.",
                todo = "Declutter one high-traffic drawer or desk surface; set your top three priorities for the week ahead.",
                mood = "Orderly Peace",
                embrace = listOf("Structural simplicity", "Reliable follow-through"),
                release = listOf("Perfectionist anxiety", "Overcommitting time")
            )
        )
    )

    fun cosmicWhisper(userProfile: UserProfile, date: java.time.LocalDate = java.time.LocalDate.now()): String {
        val sign = userProfile.zodiacSign?.name.orEmpty() // unknown sign reads the general text
        return cosmicWhisperForSign(sign, date)
    }

    private fun cosmicWhisperForSign(sign: String, date: java.time.LocalDate = java.time.LocalDate.now()): String {
        val whispers = cosmicWhispersBySign[sign] ?: listOf(
            "A calm reading is active for your sign today: protect your focus, speak clearly, and choose the action that leaves your mind lighter."
        )
        val idx = kotlin.math.abs((date.dayOfYear + sign.hashCode()) % whispers.size)
        return whispers[idx]
    }

    private val cosmicWhispersBySign = mapOf(
        "Aries" to listOf(
            "Mars urges you to lead with deliberate courage today: pausing to listen before acting ensures your victory is complete.",
            "Your strength is undeniable, but today your greatest power lies in measured restraint and strategic patience.",
            "A bold opening appears when you speak clearly and leave unnecessary defensiveness behind.",
            "Energy flows where intention goes: direct your fiery passion toward one worthy creation today.",
            "Trust your timing. You do not need to rush what the universe is already aligning in your favor.",
            "Lead by quiet example today; your authentic confidence inspires without raising its voice.",
            "Take one conscious breath before speaking your truth: clarity carries ten times the force of urgency."
        ),
        "Taurus" to listOf(
            "Venus reminds you that slow, steady growth creates the most enduring abundance in your world.",
            "Your roots run deep today: stay anchored in your core values and let the passing storms blow past.",
            "Real peace is not the absence of movement; it is the presence of unshakeable inner trust.",
            "Honor the pace of your own unfolding. What is meant for you will not pass you by.",
            "Simplicity is your luxury today: declutter your space and your mind will instantly follow.",
            "A gentle word spoken from the heart dissolves weeks of silent tension.",
            "True wealth is knowing your worth without waiting for anyone else's validation."
        ),
        "Gemini" to listOf(
            "Mercury lightens your mind today, encouraging clean communication and focused curiosity.",
            "Your words carry creative magic: choose phrases that build bridges and illuminate solutions.",
            "Turn scattered curiosity into singular mastery by giving your full attention to one priority at a time.",
            "Listen between the lines today; the unspoken truth holds the key to the breakthrough you seek.",
            "A fresh perspective is waiting just outside your routine: welcome the unexpected invitation.",
            "Speak your boundaries with calm brevity; clarity needs no lengthy defense.",
            "Your intellect thrives when anchored in heart-level compassion: let both guide your choices today."
        ),
        "Cancer" to listOf(
            "The Moon honors your intuitive depth: protect your peace while offering gentle care to those you love.",
            "Your vulnerability is not a weakness; it is the very doorway to the authentic connection you crave.",
            "Create a sanctuary within yourself today: no external chaos can disturb a quiet, centered spirit.",
            "Honor your feelings without being ruled by them: let them flow like water, leaving wisdom in their wake.",
            "Set loving boundaries around your energy: you cannot pour from an empty cup.",
            "A quiet revelation arrives in stillness: give yourself ten screen-free minutes this evening.",
            "Trust the subtle whispers of your body: it knows what nourishes you long before your mind catches up."
        ),
        "Leo" to listOf(
            "The Sun magnifies your natural warmth: let your creative light illuminate the room without needing applause.",
            "Authentic royalty is measured by how safely others can stand in your presence.",
            "Your heart is your compass today: choose the path that expands your generosity and joy.",
            "Step into your authority with quiet grace; real power never needs to shout.",
            "Celebrate the achievements of those around you; generous praise returns tenfold in loyalty.",
            "Your creative spark is ready to catch fire: give yourself permission to play without judgment.",
            "Radiate your truth boldly, but leave room for others to shine alongside you."
        ),
        "Virgo" to listOf(
            "Mercury offers sharp clarity today: focus on small practical steps and release the pressure of perfection.",
            "Order is the foundation of freedom: one organized corner brings instant peace to your day.",
            "Give yourself the same patient grace you so readily extend to others.",
            "Your discerning eye is a superpower: use it to refine your creations, not to critique your worth.",
            "Trust that your best effort is already more than enough: breathe and let the rest unfold.",
            "Mindful simplicity is your medicine today: strip away the non-essentials.",
            "A quiet habit repeated with devotion achieves far more than sudden frantic bursts of effort."
        ),
        "Libra" to listOf(
            "Venus seeks balance in your connections: speak your truth decisively to build authentic harmony.",
            "Peace purchased at the cost of your self-respect is not harmony; it is simply self-abandonment.",
            "Your aesthetic vision brings healing to the world: surround yourself with beauty that restores your soul.",
            "Make the decision you have been postponing: clarity arrives the moment you commit.",
            "Balance giving with receiving today: allow someone else the pleasure of supporting you.",
            "True diplomacy begins inside: make peace with your own choices before seeking outside approval.",
            "Stand gracefully in your center: balance is not freezing in place, it is dancing with the wind."
        ),
        "Scorpio" to listOf(
            "Pluto calls for deep emotional renewal: release what is past to step into your full, unshakeable strength.",
            "Your intuition is razor-sharp today: trust the first impression before your mind begins to analyze.",
            "True power is quiet: speak with calm authority and let your actions deliver the impact.",
            "Every ending you have navigated was simply clearing the ground for a more authentic beginning.",
            "Keep your sacred plans confidential until they are ready to stand on their own foundation.",
            "Let down your guard with those who have earned your trust; intimacy requires the courage to be seen.",
            "You are not the pain of your past; you are the alchemist who turned it into wisdom."
        ),
        "Sagittarius" to listOf(
            "Jupiter expands your spirit today: seek fresh knowledge and share your natural, infectious optimism.",
            "The greatest adventure is living aligned with your highest principles: take the noble path today.",
            "Your vision is vast, but ground it in one concrete action you can finish before sunset.",
            "Laugh easily today; humor is your secret medicine that restores perspective in an instant.",
            "Speak your truth with kindness: honest words wrapped in warmth can heal deep wounds.",
            "Trust the journey even when the trail is unfamiliar: your inner compass knows the way.",
            "Expand your horizons through quiet study, meaningful dialogue, or time spent in open nature."
        ),
        "Capricorn" to listOf(
            "Saturn rewards your patient discipline: every intentional step you take today builds lasting success.",
            "The mountain is conquered one deliberate step at a time: celebrate how far you have already climbed.",
            "Balance your high ambitions with gentle self-kindness: rest is a vital component of mastery.",
            "Your word is your bond: lead with integrity and the rewards will outlast any quick shortcut.",
            "Release responsibility for what you cannot control: focus your immense power where you have agency.",
            "Build your foundations deep today; great heights require unshakeable roots.",
            "Acknowledge your progress tonight: you are becoming the mentor you once looked up to."
        ),
        "Aquarius" to listOf(
            "Uranus sparks original thinking today: embrace your unique perspective to solve old challenges.",
            "You were not made to fit into outdated molds: your authentic difference is your greatest contribution.",
            "Connect with your community today: collaborative vision multiplies your creative reach.",
            "Let intuition leap ahead of logic; write down the idea that seems too unconventional to work.",
            "Stay centered in human empathy even as you navigate complex, abstract systems.",
            "Freedom begins in your mind: release the need for consensus and follow your inner conviction.",
            "Share your vision generously; your forward-looking insight inspires those who feel stuck."
        ),
        "Pisces" to listOf(
            "Neptune deepens your intuition: channel your rich inner vision into creative and compassionate expression.",
            "Your gentle heart is a sanctuary: protect your boundaries so you can continue offering light.",
            "Trust the creative whisper that arrives in quiet moments: it is the voice of your soul.",
            "Let go of trying to solve everything today: allow the cosmic currents to carry you with ease.",
            "Ground your mystical dreams in one tangible daily habit: magic lives in ordinary routines.",
            "Forgiveness is a gift you give yourself: release the weight and watch your spirit soar.",
            "Quiet waters run deepest: spend peaceful time near water or in meditation to recharge your vitality."
        )
    )

    fun askResponse(category: String): String {
        return when (category.lowercase()) {
            "love", "relationship", "relationships", "partner" ->
                "You are holding an expectation that someone else will read what you are afraid to voice directly. Real intimacy does not come from waiting for telepathy. It comes from surviving the awkwardness of naming what hurts.\n" +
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
                "Your 10th house tension and active transit cycle demand leverage, not longer hours. Stop doing the low-stakes busywork that keeps you safely hidden from real scrutiny. A strategic opening emerges in your chart over the coming months, prepare your proposal now.\n\n" +
                "[\"What am I ready to walk away from?\", \"When is my best window to pivot?\", \"How to negotiate my worth?\", \"What is my true career ambition?\"]"

            "money", "finance", "wealth" ->
                "Your anxiety around money rarely comes from the actual numbers on your screen. It comes from using financial security to compensate for feelings of instability elsewhere in your life.\n" +
                "[[NEXT]]\n" +
                "Saturn and Jupiter transits indicate a need to consolidate rather than gamble on quick shortcuts. Eliminate the silent financial leaks that drain you, set clean boundaries with shared resources, and build the foundation that lets you breathe easily at night.\n\n" +
                "[\"What is my money blindspot?\", \"Best timing for long-term investments?\", \"How to build sustainable wealth?\", \"Why do I feel financial panic?\"]"

            "pressure", "stress", "anxiety" ->
                "You are carrying responsibility for outcomes you never had the power to control. The pressure you feel right now is the friction between reality and the impossible standard you silently hold yourself to.\n" +
                "[[NEXT]]\n" +
                "Your chart's Saturn influence is asking you to differentiate between what is yours to carry and what belongs to others. Drop the urgency: nothing has to be resolved at midnight. Take one conscious breath and let the non-essentials fall away.\n\n" +
                "[\"What can I put down today?\", \"Where am I over-functioning?\", \"How to reset my nervous system?\", \"What is this stress teaching me?\"]"

            "communication" ->
                "Notice what you edit out before you hit send. The hesitation is not politeness. It is the fear that your unvarnished opinion will cost you belonging.\n" +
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
                "Your lunar nakshatra thrives when you give yourself deliberate silence. You do not need an elaborate ritual or another book. You need ten minutes of stillness without reaching for your phone.\n\n" +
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
        val name = userProfile.name.trim().ifBlank { null }
        val sign = userProfile.zodiacSign?.name
        val mysteryText = hiddenMysteryBySign[sign]
            ?: "your general revelation is about discipline. The path opening for you is not hidden in drama; it is hidden in the habit you repeat when nobody is watching."
        return if (name != null) "$name, $mysteryText" else mysteryText.replaceFirstChar { it.uppercase() }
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
