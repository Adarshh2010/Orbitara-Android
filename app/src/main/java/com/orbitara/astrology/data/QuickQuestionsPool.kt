package com.orbitara.astrology.data

/**
 * Curated, psychology-backed database of 560+ deeply relatable questions.
 *
 * Features:
 * - 3 Core Life Stages: Young Adult (<26), Prime Adult (26-40), Mature Adult (41+).
 * - 7 Core Human Life Domains: Love, Partner, Money, Career, Health, Future, Success.
 * - At least 50+ questions per category across brackets (75-85 each).
 * - 150-200 questions tailored per age group (185-190 each).
 * - Freshly shuffled on every tap and view.
 * - Universal cultural resonance (Indian, British, American, European).
 */
object QuickQuestionsPool {

    enum class AgeBracket {
        YOUNG_ADULT, // Under 26: Ambition, crushes, first soulmate, identity, college
        PRIME_ADULT, // 26 - 40: Marriage, home, career peak, wealth building, stability
        MATURE_ADULT // 41+: Family harmony, retirement, legacy, peace, vitality, children
    }

    enum class QuestionCategory(val displayName: String) {
        LOVE("Love"),
        PARTNER("Partner"),
        MONEY("Money"),
        CAREER("Career"),
        HEALTH("Health"),
        FUTURE("Future"),
        SUCCESS("Success");

        companion object {
            fun fromString(value: String?): QuestionCategory? {
                if (value.isNullOrBlank()) return null
                val clean = value.trim().lowercase()
                return entries.firstOrNull {
                    clean.contains(it.displayName.lowercase()) ||
                    (it == MONEY && (clean.contains("wealth") || clean.contains("finance"))) ||
                    (it == PARTNER && (clean.contains("compat") || clean.contains("synastry"))) ||
                    (it == CAREER && (clean.contains("job") || clean.contains("work") || clean.contains("business"))) ||
                    (it == HEALTH && (clean.contains("peace") || clean.contains("wellness"))) ||
                    (it == FUTURE && (clean.contains("destiny") || clean.contains("astrology"))) ||
                    (it == SUCCESS && (clean.contains("status") || clean.contains("achieve")))
                }
            }
        }
    }

    /**
     * Determines user's age bracket based on their birth year.
     */
    fun getAgeBracket(birthYear: String?): AgeBracket {
        val currentYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        // Without a birth year there is no age to guess; the middle bracket is the neutral pool.
        val yearInt = birthYear?.trim()?.toIntOrNull() ?: return AgeBracket.PRIME_ADULT
        val age = (currentYear - yearInt).coerceIn(12, 105)
        return when {
            age < 26 -> AgeBracket.YOUNG_ADULT
            age <= 40 -> AgeBracket.PRIME_ADULT
            else -> AgeBracket.MATURE_ADULT
        }
    }

    // ════════════════════════════════════════════════════════════════════
    // ── YOUNG ADULT QUESTIONS (Ages <26) ──
    // ════════════════════════════════════════════════════════════════════
    val youngAdult_love: List<String> = listOf(
        "Does my crush actually like me back?",
        "Will someone confess their feelings to me soon?",
        "Are they losing interest or just busy?",
        "Is my ex still checking my social media?",
        "Will my ex ever regret letting me go?",
        "When will I experience real, deep love?",
        "Is my current crush wasting my time?",
        "Why do I fall so hard for the wrong people?",
        "Should I text them first or wait?",
        "Do they talk about me to their close friends?",
        "Is someone secretly in love with me right now?",
        "Will I meet my soulmate in college or through friends?",
        "Why do I get scared when someone gets close to me?",
        "Will this heartbreak finally stop hurting soon?",
        "Are they talking to someone else behind my back?",
        "Should I tell them how I feel or stay quiet?",
        "Will they text me tonight?",
        "Is this connection real or just in my head?",
        "Why do I attract emotionally unavailable people?",
        "Will I find love before this year ends?",
        "Does the person I like feel the same spark?",
        "Will an unexpected romantic encounter happen soon?",
        "Is it time to completely let go of my past love?",
        "What is secretly blocking me from being loved?",
        "Will they apologize for how they treated me?",
        "Is my next relationship going to be healthy?",
        "Are they intimidated by me or just shy?",
        "Will I meet someone special on a trip or night out?",
        "Why do I overanalyze every little message they send?",
        "Will true love come when I least expect it?",
    )

    val youngAdult_partner: List<String> = listOf(
        "Is my partner genuinely loyal to me?",
        "Does my partner see a future with me?",
        "Is my partner hiding anything from me?",
        "What does my partner secretly think about us?",
        "Are we growing closer or drifting apart?",
        "Will my partner support my personal dreams?",
        "Does my partner brag about me to others?",
        "Is my partner the person I will marry?",
        "Why is my partner acting distant lately?",
        "How can I make my partner open up emotionally?",
        "Will my partner stand by me during hard times?",
        "Does my partner miss me when we are not together?",
        "Is my relationship healthy or secretly draining me?",
        "Will my partner and I move in together soon?",
        "Does my partner find me as attractive as day one?",
        "Are my partner and I truly soul-compatible?",
        "Will my partner change their bad habits for us?",
        "Does my partner take me for granted?",
        "What is my partner's biggest unspoken fear about us?",
        "Will my partner surprise me with something meaningful?",
        "Are my partner's friends supportive of our bond?",
        "Will our connection survive long distance or busy schedules?",
        "Does my partner feel lucky to have me?",
        "Will my partner make an effort to fix our misunderstandings?",
        "Is our chemistry meant to last long term?",
    )

    val youngAdult_money: List<String> = listOf(
        "Will I become rich in my 20s?",
        "When will money stop feeling so stressful?",
        "Will I get a surprise windfall or cash gift soon?",
        "Which skill will make me the most money?",
        "Will my side hustle turn into full-time income?",
        "Is this the right time to start investing?",
        "Will I ever be completely debt-free?",
        "How can I stop spending money impulsively?",
        "Will my creative ideas bring me big wealth?",
        "Is financial freedom possible for me in 5 years?",
        "Will I be able to buy whatever I want one day?",
        "What is currently blocking my financial growth?",
        "Will a small risk I take pay off financially?",
        "Will I make more money than my parents did?",
        "When will my bank account feel comfortably full?",
        "Will someone help me financially when I need it?",
        "Is starting a side project going to be profitable?",
        "Will I afford moving into my own dream apartment?",
        "How can I attract luck with money this month?",
        "Will I ever worry about rent or bills again?",
        "Will a smart investment change my financial life?",
        "What money habit should I build right now?",
        "Will my hard work bring financial abundance soon?",
        "Is an unexpected earning opportunity around the corner?",
        "Will my bank balance multiply this year?",
    )

    val youngAdult_career: List<String> = listOf(
        "Will I land the job offer I am hoping for?",
        "Is my chosen field of study actually right for me?",
        "Will I pass my upcoming exam or interview with ease?",
        "Should I quit my job and try something new?",
        "Will I find a career that I genuinely love?",
        "Will I ever work or study abroad in another country?",
        "Are my colleagues or classmates jealous of me?",
        "Will my boss or mentor notice my hard work?",
        "Should I start my own venture or work for a company?",
        "What is my greatest natural career talent?",
        "Will a major career breakthrough happen this year?",
        "Am I on the right path or wasting my potential?",
        "Will I get accepted into my dream college or course?",
        "How do I stand out in interviews and applications?",
        "Will my creative portfolio get recognized?",
        "Should I relocate to a bigger city for work?",
        "Will I find a mentor who truly guides me to success?",
        "Why do I feel imposter syndrome in my work?",
        "Will my current hard work pay off in a big way?",
        "Is a remote job or freelance career good for me?",
        "Will I get a promotion or raise sooner than expected?",
        "What career mistake should I avoid right now?",
        "Will I become respected in my chosen industry?",
        "Is now the right time to switch to tech or design?",
        "Will my networking lead to an incredible opportunity?",
        "Should I turn my hobby into my actual career?",
        "Will I ever be my own boss?",
        "How can I regain focus and motivation for work?",
        "Will my career take off before I turn 25?",
        "What job will bring me both wealth and peace?",
    )

    val youngAdult_health: List<String> = listOf(
        "Why do I feel so constantly tired and drained?",
        "How can I stop my racing thoughts before sleep?",
        "Will my mental peace return after this stressful phase?",
        "What simple habit will boost my energy immediately?",
        "How do I stop overthinking every single scenario?",
        "Will my physical strength and fitness improve this year?",
        "How can I protect my energy from draining people?",
        "Will my sleep quality get better soon?",
        "What is causing my sudden mood swings lately?",
        "How can I build true inner confidence in my body?",
        "Will my anxiety calm down in the coming weeks?",
        "What food or routine will make me feel vibrant?",
        "How do I let go of self-doubt and social anxiety?",
        "Will I overcome this health issue quickly?",
        "How can I break my unhealthy scrolling addiction?",
        "What is my body trying to tell me right now?",
        "How do I stop feeling guilty for taking a rest?",
        "Will my mental clarity sharpen soon?",
        "How can I feel proud of how I look?",
        "What daily ritual will keep me grounded and happy?",
        "Will I find peace with my past mistakes?",
        "How can I release the tension in my body?",
        "Will my stamina and vitality return to full strength?",
        "How do I deal with emotional burnout?",
        "What brings me genuine happiness that I keep ignoring?",
    )

    val youngAdult_future: List<String> = listOf(
        "What does destiny have waiting for me in 6 months?",
        "Will my life look completely different in 2 years?",
        "Where will I be living five years from today?",
        "Is a major positive life turn approaching?",
        "Will my biggest secret dream actually come true?",
        "What unexpected surprise will happen this month?",
        "Will I travel the world and see incredible places?",
        "Who will enter my life and change everything?",
        "Will my 20s be the most thrilling decade of my life?",
        "What major life lesson am I about to learn?",
        "Will I live near the ocean, in a big city, or quiet town?",
        "Is destiny preparing me for a huge breakthrough?",
        "Will an old friend return to my future life?",
        "What is the universe trying to steer me toward?",
        "Will my future self be truly proud of who I am today?",
        "When will all this uncertainty finally make sense?",
        "Is my intuition telling me the truth about the future?",
        "Will I experience a life-changing adventure soon?",
        "What doors will open for me before this year ends?",
        "Will I find my true community and tribe?",
        "What karma is working in my favor right now?",
        "Will I achieve something that shocks everyone?",
        "Is moving away going to unlock my best chapter?",
        "What blessing is quietly coming toward me?",
        "Will everything I am stressing about work out fine?",
    )

    val youngAdult_success: List<String> = listOf(
        "Will I achieve the greatness I feel inside me?",
        "Will people who doubted me eventually see me win?",
        "What is my unfair advantage in life?",
        "Will I make a name for myself in this world?",
        "Will I be recognized for my unique talent?",
        "When will I have my first massive win?",
        "Will my hard work turn into inspiring success?",
        "What must I sacrifice to reach the very top?",
        "Will I be invited into rooms of high influence?",
        "How can I develop unstoppable self-discipline?",
        "Will I prove to myself that I can do this?",
        "What is holding me back from leveling up right now?",
        "Will my next project be the one that takes off?",
        "How do I stop playing small and start winning big?",
        "Will I build a reputation of excellence?",
        "Will I achieve success earlier than my peers?",
        "What habit separates me from where I want to be?",
        "Will I inspire other people with my life story?",
        "How do I turn my setbacks into my biggest advantage?",
        "Will my dedication pay off in a way that stuns everyone?",
        "Will I build something lasting that I am proud of?",
        "What is the single biggest win coming to me this year?",
        "Will I stand out in competitive spaces?",
        "How can I trust my instincts when making big moves?",
        "Will my name be associated with mastery and skill?",
    )

    // ════════════════════════════════════════════════════════════════════
    // ── PRIME ADULT QUESTIONS (Ages 26–40) ──
    // ════════════════════════════════════════════════════════════════════
    val primeAdult_love: List<String> = listOf(
        "Will our love last through all of life's challenges?",
        "When is the most auspicious time for me to marry?",
        "Is my current relationship meant to lead to marriage?",
        "Can we reignite the deep romance we used to have?",
        "Will we expand our family and have children soon?",
        "Are we growing apart emotionally or just overwhelmed?",
        "Will I ever find true unconditional love in this life?",
        "Is my heart truly ready to trust someone again?",
        "How do I balance romance with heavy work demands?",
        "Will my partner and I stay deeply loyal forever?",
        "Is someone from my past still holding feelings for me?",
        "What is my partner not saying about our relationship?",
        "Will our families accept and bless our relationship?",
        "Is it too late to find the true love of my life?",
        "How can we resolve our repeating arguments with grace?",
        "Will moving into a new home bring us closer together?",
        "Does my partner secretly desire more emotional depth?",
        "Will a difficult patch in our relationship pass soon?",
        "What love lesson has my past heartbreak taught me?",
        "Will this year bring a life-defining romantic commitment?",
        "How can I express love without fear of rejection?",
        "Is my partner truly happy with where our life is headed?",
        "Will an unexpected gesture bring us closer this month?",
        "How do we keep our relationship exciting over time?",
        "Will my partner support my personal growth and freedom?",
        "Is our spiritual and emotional connection deepening?",
        "Will our shared values keep us united forever?",
        "Can an old trust issue finally be forgiven and healed?",
        "What does our astrological compatibility promise for our future?",
        "Will we build a peaceful, warm home together?",
    )

    val primeAdult_partner: List<String> = listOf(
        "Is my partner genuinely committed to our long-term future?",
        "Does my partner feel appreciated for all they do?",
        "What is my partner secretly stressed about right now?",
        "Will my partner achieve their big professional goals?",
        "Does my partner talk about me with pride to their family?",
        "How can I be a better, more supportive partner to them?",
        "Is my partner emotionally open with me, or holding back?",
        "Will my partner stand strong beside me through crisis?",
        "Does my partner find me as desirable as when we met?",
        "Will my partner and I take a long-awaited romantic trip?",
        "How can we divide life responsibilities without resentment?",
        "Is my partner hiding any financial worries from me?",
        "Will my partner's family become more loving and warm?",
        "Does my partner realize how deeply I love them?",
        "Will my partner surprise me with something I have longed for?",
        "How can I reassure my partner when they feel insecure?",
        "Will our intimate connection grow deeper in the coming year?",
        "Is my partner happy with our daily life routine?",
        "Will my partner support a major career pivot I want to make?",
        "Does my partner share my vision for our future home?",
        "Can my partner and I resolve our differences peacefully?",
        "Will my partner and I build an inspiring partnership?",
        "Does my partner secretly seek more appreciation from me?",
        "Will our bond grow stronger as we grow older together?",
        "Is my partner the anchor I can always depend upon?",
    )

    val primeAdult_money: List<String> = listOf(
        "Will my net worth double in the next three years?",
        "Is this the ideal time to buy my dream property?",
        "When will I achieve complete financial peace of mind?",
        "Will an investment I made yield significant returns?",
        "Which source of income will make me truly wealthy?",
        "Will my mortgage and heavy debts clear up faster than planned?",
        "Is this an auspicious year to launch my own business?",
        "Will my family's financial security be permanently protected?",
        "What unconscious money block is slowing down my prosperity?",
        "Will I receive an unexpected bonus, raise, or financial gift?",
        "Should I invest in real estate, equities, or my own venture?",
        "Will a business partnership make me rich or cause conflict?",
        "How can I generate multiple passive income streams?",
        "Will I ever have to worry about monthly bills again?",
        "Is an upcoming financial deal going to work in my favor?",
        "Will my hard work turn into multi-generational wealth?",
        "When will my financial struggle finally transform into ease?",
        "Will I be able to retire early if I stay on this path?",
        "What smart financial move should I make this quarter?",
        "Will a property dispute or financial delay resolve smoothly?",
        "How do I attract abundant financial luck into my home?",
        "Will my side business scale into a million-dollar venture?",
        "Is it safe to make a bold financial move right now?",
        "Will my family enjoy luxury and travel in coming years?",
        "What financial lesson must I master to unlock the next level?",
        "Will my bank balance hit a record high this year?",
        "Will my investments outpace inflation and build real wealth?",
        "Is now the right time to sell an asset or hold on?",
        "Will financial freedom arrive before my 40s?",
        "What does my birth chart say about my peak wealth window?",
    )

    val primeAdult_career: List<String> = listOf(
        "When will I get the promotion or title I deserve?",
        "Should I quit corporate life and build my own empire?",
        "Will my business scale profitably over the next two years?",
        "Who at work is secretly competing or scheming against me?",
        "What career move will give me the highest prestige and income?",
        "Will I be widely recognized and respected in my industry?",
        "Is a major job offer coming from an international company?",
        "How do I balance high career ambition with family peace?",
        "Will my leadership skills be recognized with a top role?",
        "Is now the right time to change industries or pivot?",
        "Will a big client or investor sign a contract with me soon?",
        "Why do I feel so burnt out despite achieving career milestones?",
        "Will moving to a new firm accelerate my career ladder?",
        "How do I handle workplace politics without losing my peace?",
        "Will my entrepreneurial risk pay off beyond my expectations?",
        "What is my true competitive advantage in the market?",
        "Will my colleagues acknowledge my leadership and vision?",
        "Should I take on a business partner or remain a solo founder?",
        "Will I ever feel completely fulfilled by my daily work?",
        "What career blind spot is currently holding me back?",
        "Will my team deliver the breakthrough results I need?",
        "Is an executive or managerial position waiting for me soon?",
        "Will I speak on big stages or mentor others in my field?",
        "How can I regain the hunger and drive I had in my early 20s?",
        "Will my name become synonymous with trust and quality?",
        "Is a government or high-level contract heading my way?",
        "Will I win an industry award or public honor soon?",
        "How do I turn professional setbacks into strategic wins?",
        "Will my career hit its all-time peak in the next five years?",
        "What does my natal 10th house say about my career summit?",
    )

    val primeAdult_health: List<String> = listOf(
        "How can I overcome chronic fatigue and reclaim my vitality?",
        "Will my stress levels significantly decrease in coming months?",
        "What daily routine will protect my heart and nervous system?",
        "How do I stop anxiety from interrupting my sleep?",
        "Will a nagging physical symptom finally get resolved?",
        "How can I build sustainable physical energy for my family?",
        "What dietary change will transform how I feel every day?",
        "How do I release the deep emotional tension stored in my body?",
        "Will my medical tests come back clear and reassuring?",
        "How can I prevent mid-career burnout before it happens?",
        "Will my stamina and flexibility improve as I age?",
        "What mindfulness practice will calm my overactive brain?",
        "How do I establish healthy boundaries between work and rest?",
        "Will my emotional resilience grow stronger after this trial?",
        "What simple habit will add years of vitality to my life?",
        "How can I stop carrying everyone else's emotional burden?",
        "Will I find a holistic routine that restores my energy?",
        "What is my body asking me to change right now?",
        "How can I regain a youthful glow and vibrant health?",
        "Will a healing retreat or holiday recharge my spirit?",
        "How do I protect my peace of mind from toxic environments?",
        "Will my digestion and sleep return to optimal balance?",
        "How do I break free from stress-eating or unhealthy habits?",
        "What cosmic transit is affecting my energy levels lately?",
        "Will I enjoy long-lasting health, strength, and vitality?",
    )

    val primeAdult_future: List<String> = listOf(
        "What major life milestone is waiting for me in the next year?",
        "Will our family purchase a beautiful permanent residence?",
        "Where is destiny guiding my life path over the next 5 years?",
        "Will an unexpected turning point change my trajectory for good?",
        "Is moving to another city or country in my stars?",
        "What is the biggest blessing heading my way this season?",
        "Will the sacrifices I make today build an extraordinary tomorrow?",
        "What karmic cycle from my 20s am I finally completing?",
        "Will my children have brilliant opportunities and happiness?",
        "What destiny lesson is this challenging phase teaching me?",
        "Will my life feel peaceful, settled, and deeply joyful soon?",
        "What major achievement will define my next decade?",
        "Will I reconnect with someone who changed my destiny?",
        "How can I make sure I am making the right life choices?",
        "Will an old dream that seemed impossible finally come true?",
        "What signs should I watch for from the universe this month?",
        "Will my family celebrate a joyful celebration or wedding soon?",
        "Is my intuition guiding me toward the right life pivot?",
        "What legacy am I starting to build for the future?",
        "Will all the heavy burdens on my shoulders lift soon?",
        "What wonderful coincidence is about to unfold in my life?",
        "Will my future bring more freedom, travel, and leisure?",
        "How can I align my daily actions with my higher destiny?",
        "Will my life be remembered for generosity and greatness?",
        "What does my astrological chart promise for my mid-life window?",
    )

    val primeAdult_success: List<String> = listOf(
        "Will my hard work turn into undeniable, lasting success?",
        "How can I command respect and authority in any room?",
        "Will my personal brand or business gain widespread fame?",
        "What must I focus on to become an undeniable industry leader?",
        "Will I achieve the lifestyle and status I have worked so hard for?",
        "How do I overcome the fear of failing on a grand scale?",
        "Will my accomplishments exceed even my parents' wildest hopes?",
        "What unique gift do I possess that others cannot replicate?",
        "Will my strategic decisions this year yield generational success?",
        "How do I transition from hard labor to strategic mastery?",
        "Will I be trusted with massive responsibility and wealth?",
        "What is the greatest milestone waiting for me in my 30s or 40s?",
        "Will my legacy make a lasting difference in people's lives?",
        "How do I protect my achievements from jealousy and envy?",
        "Will my influence expand into international territory?",
        "How can I stay humble and grounded while winning big?",
        "Will my venture become a benchmark of excellence?",
        "What key partnership will take my success to the stratosphere?",
        "Will I prove every doubter wrong with quiet dignity?",
        "How do I cultivate the unwavering mindset of a champion?",
        "Will my contributions be celebrated and honored publicly?",
        "What is the highest peak my birth chart indicates for me?",
        "How can I turn current obstacles into my greatest victory?",
        "Will I look back on this season as the foundation of my empire?",
        "What does the universe require of me before my breakthrough?",
    )

    // ════════════════════════════════════════════════════════════════════
    // ── MATURE ADULT QUESTIONS (Ages 41+) ──
    // ════════════════════════════════════════════════════════════════════
    val matureAdult_love: List<String> = listOf(
        "Will my marriage and partnership experience deeper harmony and calm?",
        "How can we renew warmth and emotional closeness in our later years?",
        "What does my partner secretly appreciate most about me after all these years?",
        "Will my companion and I enjoy peaceful, happy golden years together?",
        "If I am single, will I find a genuine, caring companion in this chapter?",
        "How do we let go of decades-old grievances and embrace complete peace?",
        "Will our home always remain a sanctuary of love and understanding?",
        "Does my partner know how deeply grateful I am for their presence?",
        "How can we navigate health and aging together with grace and humor?",
        "Will our children learn the beauty of lasting love from our bond?",
        "Can an emotionally distant relationship be healed and softened now?",
        "What sweet surprises will romance bring to our second half of life?",
        "Will travel and leisure bring fresh romance into our relationship?",
        "How can I express affection without feeling awkward or hesitant?",
        "Will my bond with my life partner deepen spiritually in coming years?",
        "What shared dream can my partner and I fulfill together now?",
        "Will family disputes stop interfering with our relationship peace?",
        "How can we support each other through life's losses and transitions?",
        "Does my companion feel truly cherished and safe with me?",
        "Will our second chapter be the most affectionate and harmonious yet?",
        "What emotional healing does my heart need to accept complete love?",
        "Will a heartfelt conversation resolve unspoken distance between us?",
        "How do we cultivate laughter, tenderness, and peace every single day?",
        "Will our partnership remain steady and strong through all changes?",
        "What does the sky say about companionship in my mature years?",
    )

    val matureAdult_partner: List<String> = listOf(
        "Will my partner's health and vitality remain robust and protected?",
        "How can I ease the worries and burdens my partner carries?",
        "Does my partner feel proud of the life we have built together?",
        "What unfulfilled wish can I help my partner achieve in this chapter?",
        "Will my partner and I enjoy relaxing, stress-free retirement travels?",
        "How can I show my partner deeper gratitude for their loyalty?",
        "Is my partner peaceful inside, or hiding worries about the future?",
        "Will my partner and I resolve any remaining differences gently?",
        "Does my partner still see me as their true soul companion?",
        "How can we support our children while keeping our own bond first?",
        "Will my partner find joy in their hobbies, passions, and interests?",
        "Can my partner and I handle family responsibilities together without falling out?",
        "Does my partner feel listened to and deeply valued by me?",
        "Will an upcoming anniversary or milestone bring immense joy to us?",
        "How do we create quiet, magical moments together in our daily routine?",
        "Will my partner's financial and property plans conclude successfully?",
        "Does my partner trust that we are financially secure for the future?",
        "How can I bring a smile to my partner's face today?",
        "Will my partner and I celebrate our golden milestones in radiant joy?",
        "What does my partner secretly pray for when they think of our family?",
        "How do we protect our partnership from outside family meddling?",
        "Will our bond continue to inspire our children and grandchildren?",
        "Does my partner feel completely at home and peaceful around me?",
        "Will we share many more decades of comfort, laughter, and grace?",
        "Is my partner the greatest blessing the universe gave me in this life?",
    )

    val matureAdult_money: List<String> = listOf(
        "Will my retirement savings and investments guarantee complete freedom?",
        "Is this the ideal time to buy, sell, or transfer family property?",
        "Will an old asset or real estate investment bring an unexpected windfall?",
        "When will all heavy financial duties toward family finally ease up?",
        "Will I leave a strong, proud financial inheritance for my children?",
        "Are my financial assets fully protected against market instability?",
        "Will a legal or family property settlement resolve in my favor soon?",
        "Can I comfortably afford to travel, rest, and treat my loved ones?",
        "What financial decision will provide me the deepest peace of mind?",
        "Will an investment I made years ago finally yield its peak harvest?",
        "How can I manage my estate and wealth with minimal stress and taxes?",
        "Will my wealth continue to grow safely without high risk?",
        "Is this an auspicious year for philanthropic giving or building a trust?",
        "Will my pension, dividends, and passive income keep pace with costs?",
        "How do I ensure financial independence so I never depend on anyone?",
        "Will a property renovation or relocation increase our net worth?",
        "What is the most prudent financial move for me in this life chapter?",
        "Will any pending debts or obligations be completely settled soon?",
        "How can I teach my children wise financial stewardship?",
        "Will my family's assets stay united and free of inheritance conflict?",
        "Will an overseas property or business interest conclude smoothly?",
        "What does my birth chart reveal about wealth in my mature years?",
        "Can I invest safely in gold, land, or bonds for my grandchildren?",
        "Will money flow smoothly into my life without demanding hard labor?",
        "Will I achieve total financial serenity in this chapter of life?",
        "Is my family protected against unforeseen medical or emergency costs?",
        "Will an investment advice I received recently prove profitable?",
        "When will my financial worries permanently dissolve into security?",
        "Will my estate planning bring lasting harmony and peace of mind?",
        "What blessing of abundance does Jupiter bring to my finances now?",
    )

    val matureAdult_career: List<String> = listOf(
        "Is it time to step back, retire, or pursue a passion venture?",
        "Will my years of dedication and sacrifice be honored with legacy?",
        "Should I start a consulting, teaching, or philanthropic second career?",
        "How can I pass on my professional wisdom and mentor the next generation?",
        "Will a late-career honor, board seat, or award be bestowed on me?",
        "Can I transition smoothly into an advisory role on my own terms?",
        "Will my business or practice continue to thrive after I hand over reins?",
        "How do I let go of work identity and discover my deeper spiritual self?",
        "Is now the right time to write a book or share my life's story?",
        "Will my colleagues and industry always remember my contributions?",
        "Should I launch the creative passion project I delayed for decades?",
        "Will a second-innings venture bring me fulfillment without stress?",
        "How can I use my reputation and influence to help noble causes?",
        "Will I feel deeply satisfied when I look back at my life's work?",
        "What new intellectual or creative challenge should I embrace now?",
        "Will my transition out of active work feel liberating rather than empty?",
        "How do I balance productive advisory work with leisure and family time?",
        "Will my professional standing open doors for my children's careers?",
        "What is my true vocational destiny in this autumn season of life?",
        "Will an honorary recognition or lifetime achievement award find me?",
        "How can I maintain mental sharpness and relevance in changing times?",
        "Will a community or spiritual initiative I lead gain wide support?",
        "Can I finally work only on projects that bring me pure joy?",
        "What wisdom does my 10th house offer for my retirement years?",
        "Will my life work leave an indelible mark of honor and integrity?",
    )

    val matureAdult_health: List<String> = listOf(
        "Will my vitality, strength, and memory remain sharp and vibrant?",
        "How can I protect my joints, mobility, and physical independence?",
        "Will my sleep become deep, restorative, and tranquil once again?",
        "What gentle daily routine will keep my heart and circulation healthy?",
        "Will a chronic ailment or discomfort begin to heal and improve?",
        "How do I cultivate inner peace and release long-held worries?",
        "Will my medical checkups bring reassuring and comforting news?",
        "What natural remedies or lifestyle shifts will restore my stamina?",
        "How can I protect my emotional well-being as family dynamics shift?",
        "Will I enjoy long life, active health, and clear mental faculties?",
        "How do I let go of grief, past losses, and lingering regrets?",
        "Will spending time in nature or spiritual settings revitalize me?",
        "How can I ensure sound, soundless sleep without waking at 3 AM?",
        "What dietary adjustments will nourish my body best at this age?",
        "How do I cultivate gratitude and joy in the simple moments of life?",
        "Will my eyesight, hearing, and senses remain sharp and clear?",
        "How do I release stress and tension from my neck, back, and joints?",
        "Will a peaceful holiday or wellness retreat rejuvenate my spirit?",
        "What breathing or meditation practice will steady my nervous system?",
        "How can I stay socially connected and avoid feelings of loneliness?",
        "Will my immune system remain strong and resilient through all seasons?",
        "How do I accept the natural changes of aging with elegance and pride?",
        "What is the most healing gift I can offer to my body and soul today?",
        "Will I wake up tomorrow feeling rested, capable, and full of life?",
        "What planetary transit is supporting my longevity and health right now?",
        "How can I maintain youthful curiosity and joy throughout my life?",
        "Will my emotional tranquility be an anchor for my entire family?",
        "How can I find peace with things I could not change in the past?",
        "Will my energy levels allow me to play actively with my grandchildren?",
        "What blessing of health does the universe have in store for me?",
    )

    val matureAdult_future: List<String> = listOf(
        "Will my children and grandchildren be successful, happy, and safe?",
        "Will my family stay closely united, affectionate, and harmonious?",
        "What wonderful surprises and joys does this life chapter hold for me?",
        "Will an auspicious family event, wedding, or birth bring celebration?",
        "Where is the most peaceful and fulfilling place for me to live now?",
        "Will my children appreciate the sacrifices and love I gave them?",
        "What spiritual awakening or inner peace will I experience soon?",
        "Will an unresolved family matter or distance resolve peacefully?",
        "What joyful milestone will our family celebrate together this year?",
        "Will I travel to sacred, historic, or scenic places I always dreamed of?",
        "How can I ensure my family remains tight-knit across generations?",
        "What karmic lessons am I completing with grace in this lifetime?",
        "Will the universe protect and guide my loved ones when I am away?",
        "What blessing of comfort and serenity is entering my household?",
        "Will I see my children reach heights of success that honor our name?",
        "How can I make my home the warmest gathering place for family?",
        "Will an unexpected reunion with a dear old friend warm my heart?",
        "What legacy of love, faith, and wisdom will I leave behind?",
        "Will all the worries I carry for my family turn into joyful relief?",
        "What signs of cosmic protection are surrounding my home right now?",
        "Will my mature years be the most respected and serene of my life?",
        "How do I prepare for the future with quiet confidence and dignity?",
        "Will I be blessed with healthy, bright, and loving grandchildren?",
        "What sacred purpose does my soul wish to fulfill in this chapter?",
        "Will my journey ahead be filled with contentment, love, and light?",
        "Will an estranged relative or friend reach out to make peace?",
        "What joy will brighten my days in the coming months?",
        "Will our family property and home remain blessed with positive energy?",
        "What does destiny hold for my next decade of life?",
        "Will I look back on my journey with gratitude, pride, and peace?",
    )

    val matureAdult_success: List<String> = listOf(
        "Will my life be remembered with deep respect, affection, and honor?",
        "What is my truest, most lasting achievement across my entire journey?",
        "Will the moral values and principles I lived by inspire my lineage?",
        "How can I measure the true wealth of a life well and bravely lived?",
        "Will my family recognize the silent sacrifices I made for their future?",
        "What wisdom do I hold that can help younger souls avoid hardship?",
        "Will my name and reputation remain untarnished and respected?",
        "How do I find complete contentment with everything I have accomplished?",
        "Will a community or charitable initiative I support create real good?",
        "What does true spiritual success look like for me in this chapter?",
        "Will I be remembered as someone who brought peace and kindness?",
        "How do I pass the torch of leadership to my children with confidence?",
        "Will my lineage carry forward our family heritage with dignity?",
        "What was the greatest divine lesson of my triumphs and trials?",
        "Will I experience the profound peace of having fulfilled my dharma?",
        "How can I inspire my family to stay grounded in love and honor?",
        "Will an institution or community honor the work of my lifetime?",
        "What unfinished aspiration can I still triumphantly complete now?",
        "How do I embrace the wisdom and authority that comes with my age?",
        "Will my presence always bring reassurance, calm, and strength to others?",
        "What proud milestone will my children achieve that crowns my life?",
        "Will I leave the world a gentler, wiser, and more loving place?",
        "How can I celebrate my life journey without looking back with regret?",
        "Will my story give strength to someone walking a difficult path?",
        "What crown of spiritual and worldly fulfillment does destiny give me?",
    )

    val questionsByBracket: Map<AgeBracket, Map<QuestionCategory, List<String>>> = mapOf(
        AgeBracket.YOUNG_ADULT to mapOf(
            QuestionCategory.LOVE to youngAdult_love,
            QuestionCategory.PARTNER to youngAdult_partner,
            QuestionCategory.MONEY to youngAdult_money,
            QuestionCategory.CAREER to youngAdult_career,
            QuestionCategory.HEALTH to youngAdult_health,
            QuestionCategory.FUTURE to youngAdult_future,
            QuestionCategory.SUCCESS to youngAdult_success,
        ),
        AgeBracket.PRIME_ADULT to mapOf(
            QuestionCategory.LOVE to primeAdult_love,
            QuestionCategory.PARTNER to primeAdult_partner,
            QuestionCategory.MONEY to primeAdult_money,
            QuestionCategory.CAREER to primeAdult_career,
            QuestionCategory.HEALTH to primeAdult_health,
            QuestionCategory.FUTURE to primeAdult_future,
            QuestionCategory.SUCCESS to primeAdult_success,
        ),
        AgeBracket.MATURE_ADULT to mapOf(
            QuestionCategory.LOVE to matureAdult_love,
            QuestionCategory.PARTNER to matureAdult_partner,
            QuestionCategory.MONEY to matureAdult_money,
            QuestionCategory.CAREER to matureAdult_career,
            QuestionCategory.HEALTH to matureAdult_health,
            QuestionCategory.FUTURE to matureAdult_future,
            QuestionCategory.SUCCESS to matureAdult_success,
        )
    )

    val youngAdultQuestions: List<String> by lazy {
        questionsByBracket[AgeBracket.YOUNG_ADULT]?.values?.flatten().orEmpty()
    }

    val primeAdultQuestions: List<String> by lazy {
        questionsByBracket[AgeBracket.PRIME_ADULT]?.values?.flatten().orEmpty()
    }

    val matureQuestions: List<String> by lazy {
        questionsByBracket[AgeBracket.MATURE_ADULT]?.values?.flatten().orEmpty()
    }

    // ── UNIVERSAL QUESTIONS (Deep resonance across all demographics) ──
    val universalQuestions: List<String> = listOf(
        "When will this exhausting struggle finally end?",
        "What big surprise does destiny have waiting for me this month?",
        "Who in my circle is secretly jealous or envious of me?",
        "What is my hidden superpower that I constantly ignore?",
        "Is unexpected financial luck coming my way?",
        "What karmic cycle am I finally breaking free from?",
        "Why do I feel so disconnected from everyone lately?",
        "How do I cut off negative people without feeling guilty?",
        "What is my subconscious mind trying to tell me?",
        "Will traveling or relocating unlock my luck?",
        "Is a major legal, property, or family matter resolving soon?",
        "What miracle is preparing to enter my life?",
        "Which month this year holds my biggest lucky breakthrough?",
        "What does my birth chart say about my true destiny?",
        "How can I protect my aura from negative energy?",
        "What truth am I avoiding admitting to myself?",
        "Will my hard work finally bring the respect I deserve?",
        "What is the universe trying to teach me through recent events?",
        "When will all the chaos in my life settle down?",
        "Who will be my biggest ally in the coming months?"
    )

    val destinyQuestions: List<String> by lazy {
        (questionsByBracket.values.flatMap { it[QuestionCategory.FUTURE].orEmpty() } +
         universalQuestions).distinct()
    }

    val allQuestions: List<String> by lazy {
        (youngAdultQuestions + primeAdultQuestions + matureQuestions + universalQuestions).distinct()
    }

    /**
     * Returns all questions for a specific category across all age brackets (75-85 questions),
     * prioritized by user's age stage if provided.
     */
    fun getCategoryQuestions(category: QuestionCategory, userProfile: UserProfile? = null): List<String> {
        val bracket = getAgeBracket(userProfile?.birthYear)
        val preferred = questionsByBracket[bracket]?.get(category).orEmpty()
        val otherBrackets = AgeBracket.entries.filter { it != bracket }
        val others = otherBrackets.flatMap { questionsByBracket[it]?.get(category).orEmpty() }
        return (preferred.shuffled() + others.shuffled()).distinct()
    }

    val malePersonalizedQuestions: List<String> = listOf(
        "Why do I feel so lonely even around people?",
        "Is she losing interest in me?",
        "Will I ever be successful enough?",
        "Why can't I express what I really feel?",
        "Am I falling behind in life?",
        "Does she actually care or am I just an option?",
        "Why do I get irritated over small things?",
        "Will I ever find peace with myself?",
        "Why do I feel like whatever I do is never enough?",
        "Is it too late for me to start over?",
        "Why do I push people away when things get close?",
        "Am I wasting my potential?",
        "Does anyone actually understand how tired I am?",
        "Will I mess up my next relationship?",
        "Why do I feel like I have to handle everything alone?",
    )

    val femalePersonalizedQuestions: List<String> = listOf(
        "Does he really love me or am I just convenient?",
        "Why do I always give more than I get back?",
        "Am I too much or just asking for the bare minimum?",
        "Why can't I let go of someone who hurt me?",
        "Will I ever feel truly chosen?",
        "Why do I feel so exhausted all the time?",
        "Is he hiding something from me?",
        "Why do I blame myself when things go wrong?",
        "Will I ever find someone who actually gets me?",
        "Why am I so scared of being alone?",
        "Am I losing myself trying to make this work?",
        "When will it be my turn to be loved properly?",
        "Why do I overthink every single text?",
        "Why do I always feel like I have to fix everyone?",
        "Does he miss me when I'm not around?",
    )

    fun getShuffledQuickQuestions(count: Int): List<String> =
        getShuffledQuickQuestions(userProfile = null, count = count)

    /**
     * Returns a curated, age-bracket-aware, psychology-grounded set of [count] questions.
     *
     * - Respects the user's age stage (mature vs prime vs young adult).
     * - Respects user gender (male, female, rather not say) with deeply personalized inquiries.
     * - Filters by [category] if specified (Love, Money, Career, Health, Future, Partner, Success).
     * - Personalizes with [partnerName] if available.
     * - Respects user's [coreFocus] if declared.
     * - Guarantees [exclude] questions are omitted for a fresh shuffle on every tap.
     */
    fun getShuffledQuickQuestions(
        userProfile: UserProfile? = null,
        count: Int = 4,
        category: QuestionCategory? = null,
        exclude: List<String> = emptyList(),
        partnerName: String? = null
    ): List<String> {
        val bracket = getAgeBracket(userProfile?.birthYear)
        val effectiveCategory = category ?: QuestionCategory.fromString(userProfile?.coreFocus)
        val bracketCategoryMap = questionsByBracket[bracket] ?: questionsByBracket.values.firstOrNull() ?: emptyMap()
        val userGender = userProfile?.gender?.trim()?.lowercase().orEmpty()

        val genderSpecific = when (userGender) {
            "male" -> malePersonalizedQuestions.shuffled().take(2)
            "female" -> femalePersonalizedQuestions.shuffled().take(2)
            else -> emptyList()
        }

        // 1. Build initial pool: category-filtered if specified, otherwise broad age-stage pool
        val basePool = if (effectiveCategory != null) {
            val primary = bracketCategoryMap[effectiveCategory].orEmpty()
            val backup = AgeBracket.entries.filter { it != bracket }
                .flatMap { questionsByBracket[it]?.get(effectiveCategory).orEmpty() }
            primary.shuffled() + backup.shuffled()
        } else {
            // Balanced sampling across all 7 domains for the user's age stage
            val combined = mutableListOf<String>()
            val categories = QuestionCategory.entries.shuffled()
            for (cat in categories) {
                combined.addAll(bracketCategoryMap[cat]?.shuffled()?.take(5).orEmpty())
            }
            combined.shuffled()
        }

        val candidatePool = (genderSpecific + basePool).distinct()

        // 2. Personalize questions with partner name if provided
        val personalizedPool = if (!partnerName.isNullOrBlank()) {
            candidatePool.map { q ->
                q.replace("my partner", partnerName)
                 .replace("My partner", partnerName)
                 .replace("my crush", partnerName)
                 .replace("the person I like", partnerName)
            }
        } else {
            candidatePool
        }

        // 3. Filter out excluded to guarantee non-repeating shuffles
        val available = personalizedPool.distinct().filter { it !in exclude }
        val result = mutableListOf<String>()
        result.addAll(available.take(count))

        // 4. Fill up if excluded list consumed too many
        if (result.size < count) {
            val fallback = (universalQuestions + allQuestions).shuffled()
                .filter { it !in exclude && it !in result }
            for (q in fallback) {
                if (result.size >= count) break
                result.add(q)
            }
        }

        // 5. Ultimate safety net
        if (result.size < count) {
            val emergency = allQuestions.shuffled()
            for (q in emergency) {
                if (result.size >= count) break
                if (q !in result) result.add(q)
            }
        }

        return result.take(count)
    }
}
