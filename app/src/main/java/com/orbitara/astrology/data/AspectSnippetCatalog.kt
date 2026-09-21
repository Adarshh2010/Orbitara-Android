package com.orbitara.astrology.data

/**
 * High-Craft Astrological Aspect Interpretation Catalog.
 *
 * Implements the Co-Star / The Pattern standard for planetary geometry:
 * Translating classical angular aspects (Conjunction, Square, Trine, Opposition, Sextile)
 * into rich, relatable psychological dynamics, relational friction, and practical mastery.
 */
data class AspectInterpretation(
    val title: String,
    val dynamic: String,
    val inDailyLife: String,
    val growthEdge: String
)

object AspectSnippetCatalog {

    /**
     * Resolves a rich psychological aspect interpretation for two planets and their aspect type.
     */
    fun getInterpretation(p1: String, p2: String, type: AspectType): AspectInterpretation {
        val names = listOf(p1.lowercase().trim(), p2.lowercase().trim()).sorted()
        val pair = "${names[0]}_${names[1]}"
        val aspectName = type.name.lowercase()
        val key = "${pair}_$aspectName"

        return ASPECT_MAP[key] ?: getGenericInterpretation(p1, p2, type)
    }

    private fun getGenericInterpretation(p1: String, p2: String, type: AspectType): AspectInterpretation {
        return when (type) {
            AspectType.CONJUNCTION -> AspectInterpretation(
                title = "$p1 Conjunct $p2: Concentrated Fusion",
                dynamic = "$p1 and $p2 merge into a single, unified force where conscious identity and instinctual impulse act as one.",
                inDailyLife = "You do not experience these two drives separately; when one is activated, the other responds instantly.",
                growthEdge = "Learn to distinguish between the two energies so one does not overpower the nuanced gifts of the other."
            )
            AspectType.SQUARE -> AspectInterpretation(
                title = "$p1 Square $p2: Catalytic Friction",
                dynamic = "$p1 and $p2 operate at a 90-degree internal angle, creating intense creative tension that demands resolution.",
                inDailyLife = "You feel pulled in two opposing directions under stress, forcing you to develop resilience and character.",
                growthEdge = "Stop treating internal conflict as a defect. The friction is the exact engine driving your greatest personal breakthroughs."
            )
            AspectType.TRINE -> AspectInterpretation(
                title = "$p1 Trine $p2: Effortless Grace",
                dynamic = "$p1 and $p2 flow in harmonic elemental resonance, providing natural gifts, ease, and spontaneous luck.",
                inDailyLife = "Things in this area come so naturally to you that you often assume everyone finds them equally effortless.",
                growthEdge = "Apply conscious discipline to your natural talents; an uncultivated gift remains a pleasant hobby rather than mastery."
            )
            AspectType.OPPOSITION -> AspectInterpretation(
                title = "$p1 Opposite $p2: The Polarity Mirror",
                dynamic = "$p1 and $p2 sit across the wheel from each other, playing out as a lifelong dance between self and others.",
                inDailyLife = "You frequently project one side of this polarity onto partners or colleagues until you learn to own both halves.",
                growthEdge = "Recognize that the person triggering you is holding up a mirror to a disowned part of your own psyche."
            )
            AspectType.SEXTILE -> AspectInterpretation(
                title = "$p1 Sextile $p2: Fertile Opportunity",
                dynamic = "$p1 and $p2 stimulate supportive collaboration, offering doors that open whenever initiative is taken.",
                inDailyLife = "You have an innate knack for making constructive moves when you decide to invest deliberate effort.",
                growthEdge = "Take the first step. A sextile offers golden opportunities, but unlike a trine, it requires you to knock on the door."
            )
        }
    }

    private val ASPECT_MAP: Map<String, AspectInterpretation> = mapOf(
        // ── SUN - MOON (Conscious Will & Emotional Instinct) ──────────────────────────
        "moon_sun_conjunction" to AspectInterpretation(
            title = "Sun Conjunct Moon: The New Moon Seal",
            dynamic = "Your conscious purpose and emotional desires are fused into a single stream of conviction.",
            inDailyLife = "You know what you want without second-guessing. You do not suffer from the classic split between what your head decides and what your heart feels.",
            growthEdge = "Cultivate objectivity. Because you feel your perspective so completely, it takes deliberate effort to understand people whose minds operate differently."
        ),
        "moon_sun_square" to AspectInterpretation(
            title = "Sun Square Moon: The Crucible of Purpose",
            dynamic = "A structural tension between your outward ambitions and your private emotional security.",
            inDailyLife = "When your career moves fast, your personal life feels neglected; when you rest, ambition whispers that you are falling behind.",
            growthEdge = "Schedule recovery as an essential component of ambition, not its enemy. The tension between your drive and your rest is what forges your strength."
        ),
        "moon_sun_trine" to AspectInterpretation(
            title = "Sun Trine Moon: The Inner Sanctuary",
            dynamic = "Harmonious balance between your inner emotional landscape and your outward identity.",
            inDailyLife = "You possess natural self-acceptance. In crisis you remain grounded because your emotional foundation supports your conscious choices.",
            growthEdge = "Beware of complacency. Ease can keep you comfortable in situations that smaller frictions would push you to transcend."
        ),
        "moon_sun_opposition" to AspectInterpretation(
            title = "Sun Opposite Moon: The Full Moon Mirror",
            dynamic = "Conscious will and subconscious emotion stand on opposite sides of the room, illuminating each other.",
            inDailyLife = "You experience life with heightened emotional perception. Relationships are your primary classroom; you understand yourself through another.",
            growthEdge = "Avoid oscillating between emotional sacrifice and sudden self-assertion. Integrate both into a steady rhythm."
        ),

        // ── VENUS - MARS (Attraction, Passion & Relational Fire) ──────────────────────
        "mars_venus_conjunction" to AspectInterpretation(
            title = "Venus Conjunct Mars: Primal Magnetism",
            dynamic = "The drive to desire (Mars) and the capacity to attract (Venus) operate as an inseparable creative current.",
            inDailyLife = "You possess effortless charm and strong romantic presence. You pursue what you love with immediate, tactile passion.",
            growthEdge = "Separate authentic connection from the adrenaline of mutual pursuit. Chemistry is instantaneous; partnership is built over time."
        ),
        "mars_venus_square" to AspectInterpretation(
            title = "Venus Square Mars: Passionate Friction",
            dynamic = "A spicy, restless tension between what you value in peace and what excites you in pursuit.",
            inDailyLife = "You are drawn to people who challenge you, occasionally confusing drama with emotional depth. Romance is rarely boring.",
            growthEdge = "Learn to distinguish between healthy creative sparks and exhausting emotional turbulence. You do not need to fight to feel passion."
        ),
        "mars_venus_trine" to AspectInterpretation(
            title = "Venus Trine Mars: Romantic Elegance",
            dynamic = "Effortless synthesis of social grace, romantic magnetism, and proactive warmth.",
            inDailyLife = "You know how to ask for what you want without alienating people, and you receive affection without defensive hesitation.",
            growthEdge = "Take emotional risks on worthy partnerships. Having things come easily in attraction can make you quick to discard bonds when minor effort is required."
        ),
        "mars_venus_opposition" to AspectInterpretation(
            title = "Venus Opposite Mars: Electric Chemistry",
            dynamic = "A perpetual dance of attraction across the polarity between tender devotion and fiery independence.",
            inDailyLife = "Relationships are intensely magnetic. You either draw partners who embody your unexpressed fire or find yourself playing the pursuer.",
            growthEdge = "Own both your warrior drive and your tender vulnerability inside yourself, rather than delegating one to your partner."
        ),

        // ── SUN - SATURN (Discipline, Authority & Self-Worth) ──────────────────────────
        "saturn_sun_conjunction" to AspectInterpretation(
            title = "Sun Conjunct Saturn: The Master Builder",
            dynamic = "A profound sense of personal responsibility, seriousness of purpose, and earned authority.",
            inDailyLife = "You felt old when you were young. You take promises seriously, hold yourself to exacting standards, and build achievements that last.",
            growthEdge = "Disarm the internal judge. Self-worth is not a balance sheet that resets to zero every evening you fail to complete your checklist."
        ),
        "saturn_sun_square" to AspectInterpretation(
            title = "Sun Square Saturn: The Bedrock of Resilience",
            dynamic = "Early obstacles and self-doubt that force the cultivation of unshakeable inner bedrock.",
            inDailyLife = "You frequently feel you must work twice as hard as others to receive recognition. You fear failure, which becomes your greatest motivator.",
            growthEdge = "Recognize when you have already arrived. You often keep grinding in survival mode long after the danger has passed."
        ),
        "saturn_sun_trine" to AspectInterpretation(
            title = "Sun Trine Saturn: Quiet Authority",
            dynamic = "Steady patience, practical integrity, and natural endurance for long-term vision.",
            inDailyLife = "You do not need to make noise to be respected. Authority figures trust you naturally because your actions consistently back your word.",
            growthEdge = "Take bolder creative chances. Your conservative instinct keeps you safe, but greatness requires stepping outside established parameters."
        ),

        // ── MOON - SATURN (Emotional Maturity & Boundaries) ───────────────────────────
        "moon_saturn_conjunction" to AspectInterpretation(
            title = "Moon Conjunct Saturn: Emotional Stoicism",
            dynamic = "Deep emotional self-containment, privacy, and self-reliance under stress.",
            inDailyLife = "You rarely break down in public. You handle crises with calm efficiency, keeping vulnerability hidden behind a capable mask.",
            growthEdge = "Let trusted people witness you when you are tired or hurting. Competence is admirable; emotional intimacy requires shared vulnerability."
        ),
        "moon_saturn_square" to AspectInterpretation(
            title = "Moon Square Saturn: The Solitary Heart",
            dynamic = "A recurring struggle with feelings of emotional isolation, guilt, or fear of being a burden.",
            inDailyLife = "You find it hard to ask for comfort, assuming people will find your needs excessive. You carry heavy burdens in silence.",
            growthEdge = "You are worthy of care simply because you exist, not because you earned it through suffering. Let people show up for you."
        ),
        "moon_saturn_trine" to AspectInterpretation(
            title = "Moon Saturn Trine: Emotional Equilibrium",
            dynamic = "Mature emotional intelligence, healthy psychological boundaries, and quiet resilience.",
            inDailyLife = "You provide an anchor for friends during turbulence. You absorb difficulties without losing your emotional center.",
            growthEdge = "Allow spontaneous, unstructured joy into your domestic world. You don't need a justification to celebrate."
        ),

        // ── VENUS - PLUTO (Soul Depth, Magnetism & Transformation) ─────────────────────
        "pluto_venus_conjunction" to AspectInterpretation(
            title = "Venus Conjunct Pluto: Transcendent Intimacy",
            dynamic = "Intense, magnetic love that demands absolute emotional honesty and soul-level transformation.",
            inDailyLife = "You do not do casual connection. You see straight through superficial charm, demanding total depth or total distance.",
            growthEdge = "Release the urge to test love through crisis. Trust is nurtured in peaceful daily consistency, not through trials by fire."
        ),
        "pluto_venus_square" to AspectInterpretation(
            title = "Venus Square Pluto: The Crucible of Love",
            dynamic = "High-stakes relational dynamics centering on power, vulnerability, and fear of betrayal.",
            inDailyLife = "Attraction is intoxicating and all-consuming. You fear being vulnerable, sometimes preempting hurt by emotionally withdrawing.",
            growthEdge = "True power in love is the courage to remain unguarded with someone who has earned your trust. Vulnerability is your ultimate mastery."
        ),
        "pluto_venus_trine" to AspectInterpretation(
            title = "Venus Trine Pluto: Regenerative Allure",
            dynamic = "Deep hypnotic magnetism, profound emotional loyalty, and the power to heal through love.",
            inDailyLife = "People reveal their deepest secrets to you without knowing why. You bring emotional rebirth to those you cherish.",
            growthEdge = "Use your magnetic influence consciously. Your insight into others' emotional wounds carries immense responsibility."
        ),

        // ── MARS - SATURN (Controlled Force & Unstoppable Will) ────────────────────────
        "mars_saturn_conjunction" to AspectInterpretation(
            title = "Mars Conjunct Saturn: The Iron Will",
            dynamic = "Immeasurable endurance: the heat of action (Mars) tempered by the cool steel of discipline (Saturn).",
            inDailyLife = "You are capable of working tirelessly toward a distant goal long after everyone else has quit. You thrive under pressure.",
            growthEdge = "Avoid harsh self-punishment when progress slows. Pace your output; even diamonds require time to form under pressure."
        ),
        "mars_saturn_square" to AspectInterpretation(
            title = "Mars Square Saturn: The Anvil of Will",
            dynamic = "Alternating between driving forward with intense heat and hitting an immovable brick wall of restriction.",
            inDailyLife = "Frustration occurs when timing is blocked. You learn through hard experience that brute force fails where strategic patience succeeds.",
            growthEdge = "When blocked, stop pushing against the stone wall. Step back, re-evaluate the architecture, and find the lever."
        ),
        "mars_saturn_trine" to AspectInterpretation(
            title = "Mars Trine Saturn: Precision Execution",
            dynamic = "Mastery of timing: knowing exactly when to strike and when to conserve energy.",
            inDailyLife = "You turn complex plans into tangible execution with zero wasted movement. Your work ethic is dependable and admired.",
            growthEdge = "Allow spontaneous play that serves no productive purpose. Rest is not a reward to be earned; it is maintenance for your machine."
        ),
        // ── SUN - JUPITER (Optimism, Faith & Expansive Vision) ────────────────────────
        "jupiter_sun_conjunction" to AspectInterpretation(
            title = "Sun Conjunct Jupiter: The Golden Touch",
            dynamic = "Radiant self-confidence, natural authority, and expansive belief in positive outcomes.",
            inDailyLife = "You bring enthusiasm into any room. Opportunities open doors for you because your optimism makes people want to bet on you.",
            growthEdge = "Beware of over-extension. Having luck on your side can make you promise more than you can realistically deliver."
        ),
        "jupiter_sun_square" to AspectInterpretation(
            title = "Sun Square Jupiter: The Grand Visionary",
            dynamic = "A restless urge for grandeur and big achievements that struggles against daily mundane limits.",
            inDailyLife = "You think on a monumental scale. You get impatient with small beginnings and can overestimate your capacity or budget.",
            growthEdge = "Master the mundane steps. Great empires are built through daily discipline, not just sweeping vision."
        ),
        "jupiter_sun_trine" to AspectInterpretation(
            title = "Sun Trine Jupiter: Natural Grace",
            dynamic = "Effortless abundance of spirit, generosity, and philosophical resilience in the face of setbacks.",
            inDailyLife = "You bounce back from disappointment rapidly. You inspire confidence and cultivate goodwill wherever you go.",
            growthEdge = "Do not rely solely on natural good fortune. Cultivate intentional rigor so your gifts result in tangible legacy."
        ),
        "jupiter_sun_opposition" to AspectInterpretation(
            title = "Sun Opposite Jupiter: The Generous Gambler",
            dynamic = "Oscillation between humble self-restraint and extravagant, boundary-pushing grandiosity.",
            inDailyLife = "You swing between taking on the world and questioning whether you bit off more than you could chew.",
            growthEdge = "Learn the quiet art of moderation. True nobility is found in sustainable balance, not constant excess."
        ),

        // ── SUN - MARS (Vitality, Courage & Warrior Drive) ────────────────────────────
        "mars_sun_conjunction" to AspectInterpretation(
            title = "Sun Conjunct Mars: Pure Solar Force",
            dynamic = "Uncompromising vitality, direct initiative, and an instinctive hunger to lead from the front.",
            inDailyLife = "You do not wait for things to happen; you make them happen. You have high energy and zero patience for passive hesitation.",
            growthEdge = "Channel raw drive into strategic patience. Blasting through obstacles works until the obstacle is a delicate relationship."
        ),
        "mars_sun_square" to AspectInterpretation(
            title = "Sun Square Mars: The Crucible of Will",
            dynamic = "A sharp, combative fire that turns every obstacle into a personal challenge to be conquered.",
            inDailyLife = "You are quick to anger when blocked and fiercely competitive. You thrive when you have something challenging to push against.",
            growthEdge = "Not every disagreement is a declaration of war. Save your firepower for the battles that actually matter."
        ),
        "mars_sun_trine" to AspectInterpretation(
            title = "Sun Trine Mars: Fluid Courage",
            dynamic = "Effortless confidence, physical stamina, and natural alignment between desire and execution.",
            inDailyLife = "You take action without agonizing doubt. You lead decisively and inspire others through your calm, fearless demeanor.",
            growthEdge = "Challenge yourself deliberately. Because action comes easily, you can settle for easy victories instead of greatness."
        ),
        "mars_sun_opposition" to AspectInterpretation(
            title = "Sun Opposite Mars: The Polarized Challenger",
            dynamic = "A dynamic polarity where inner drive often collides with external opposition from others.",
            inDailyLife = "You frequently feel challenged by competitors or partners who bring out your defensive, combative edge.",
            growthEdge = "Realize that the competitor outside is reflecting your own internal doubts. Master yourself, and rivals lose their power."
        ),

        // ── MERCURY - SUN (Intellectual Identity & Clear Voice) ──────────────────────
        "mercury_sun_conjunction" to AspectInterpretation(
            title = "Sun Conjunct Mercury: The Sovereign Voice",
            dynamic = "Your intellect and communication are inextricably bound to your core identity.",
            inDailyLife = "You think out loud, express your thoughts with unmistakable personal authority, and value intellectual autonomy.",
            growthEdge = "Step back from your ideas. When someone critiques your proposal, they are evaluating the plan, not attacking your soul."
        ),

        // ── SUN - PLUTO (Soul Power, Shadow & Regeneration) ───────────────────────────
        "pluto_sun_conjunction" to AspectInterpretation(
            title = "Sun Conjunct Pluto: The Phoenix Soul",
            dynamic = "Intense personal presence, piercing psychological insight, and unyielding regenerative power.",
            inDailyLife = "You transform completely after major life crises. You command respect effortlessly and cannot tolerate superficiality.",
            growthEdge = "Surrender the need to control every outcome. Real power is knowing you will survive and rise no matter what collapses."
        ),
        "pluto_sun_square" to AspectInterpretation(
            title = "Sun Square Pluto: The Trial of Will",
            dynamic = "Intense struggles with authority and power dynamics that forge unshakeable inner resilience.",
            inDailyLife = "You fear being controlled or manipulated, prompting you to adopt a hyper-defensive, guarded posture in high-stakes environments.",
            growthEdge = "Drop the armor with trusted allies. True invulnerability comes from emotional truth, not from dominating the room."
        ),
        "pluto_sun_trine" to AspectInterpretation(
            title = "Sun Trine Pluto: Quiet Magnetism",
            dynamic = "Profound depth, natural healing presence, and the ability to navigate crises with calm mastery.",
            inDailyLife = "You perceive the unspoken motivations of others instantly. You influence situations subtly from behind the scenes.",
            growthEdge = "Use your immense psychological influence for collective healing. Your words carry transformative weight."
        ),

        // ── MOON - JUPITER (Emotional Abundance & Generous Heart) ──────────────────────
        "jupiter_moon_conjunction" to AspectInterpretation(
            title = "Moon Conjunct Jupiter: The Emotional Benefactor",
            dynamic = "Boundless emotional generosity, protective warmth, and deep faith in human goodness.",
            inDailyLife = "You welcome people into your emotional world with open arms. You process feelings through optimism and philosophical meaning.",
            growthEdge = "Establish realistic emotional boundaries. Giving more than you have leads to quiet emotional exhaustion."
        ),
        "jupiter_moon_square" to AspectInterpretation(
            title = "Moon Square Jupiter: The Restless Seeker",
            dynamic = "Emotional restlessness and an appetite for grand emotional experiences that outpaces ordinary daily routines.",
            inDailyLife = "You swing between overflowing emotional generosity and needing complete space to roam free. Routine can feel stifling.",
            growthEdge = "Find the sacred in the mundane. You don't need a grand drama or cross-country move to feel emotional aliveness."
        ),
        "jupiter_moon_trine" to AspectInterpretation(
            title = "Moon Trine Jupiter: Emotional Serenity",
            dynamic = "Natural emotional resilience, joyful domestic instincts, and a comforting aura that puts others at ease.",
            inDailyLife = "You handle stress with calm perspective, knowing intuitively that difficult emotional seasons always pass.",
            growthEdge = "Channel emotional buoyancy into steady support for those who find optimism harder to access."
        ),

        // ── MOON - MARS (Raw Emotional Heat & Fierce Loyalty) ─────────────────────────
        "mars_moon_conjunction" to AspectInterpretation(
            title = "Moon Conjunct Mars: The Warrior Heart",
            dynamic = "Immediate emotional reactivity, fierce protectiveness of loved ones, and passionate instincts.",
            inDailyLife = "When you feel something, you act on it instantly. You have zero poker face when hurt or angry, and you fight fiercely for your clan.",
            growthEdge = "Take ten deep breaths before responding to perceived slights. Your first instinct is fiery; a short pause adds wisdom."
        ),
        "mars_moon_square" to AspectInterpretation(
            title = "Moon Square Mars: Emotional Combustion",
            dynamic = "Internal friction between emotional vulnerability and the impulse to defend yourself with aggression.",
            inDailyLife = "You can be touchy or easily defensive, interpreting gentle questions as challenges to your autonomy.",
            growthEdge = "Acknowledge the tender vulnerability beneath the anger. Anger is just the bodyguard of hurt."
        ),
        "mars_moon_trine" to AspectInterpretation(
            title = "Moon Trine Mars: Emotional Courage",
            dynamic = "Healthy integration of emotional instinct and bold action, giving you emotional stamina and decisiveness.",
            inDailyLife = "You speak up for your emotional needs cleanly without guilt or drama, and you back up your feelings with tangible support.",
            growthEdge = "Use your emotional bravery to initiate difficult, healing conversations that others are afraid to begin."
        ),

        // ── MERCURY - MARS (Sharp Wit, Incisive Tongue & Mental Agility) ──────────────
        "mars_mercury_conjunction" to AspectInterpretation(
            title = "Mercury Conjunct Mars: The Razor Intellect",
            dynamic = "Lightning mental speed, razor-sharp wit, and fearless communication in intellectual debate.",
            inDailyLife = "You think, speak, and write with high velocity. You cut straight to the core of complex arguments without wasting words.",
            growthEdge = "Soften your delivery in personal matters. A razor intellect is an asset in debate and a weapon in love."
        ),
        "mars_mercury_square" to AspectInterpretation(
            title = "Mercury Square Mars: The Debater's Fire",
            dynamic = "Restless, combative mental energy that is quick to challenge assumptions and debate every point.",
            inDailyLife = "You can speak faster than you edit, occasionally saying blunt truths that wound more than intended.",
            growthEdge = "Ask yourself: does this need to be said, does it need to be said by me, and does it need to be said right now?"
        ),
        "mars_mercury_trine" to AspectInterpretation(
            title = "Mercury Trine Mars: Articulate Drive",
            dynamic = "Constructive mental focus that easily translates intellectual ideas into practical, decisive action.",
            inDailyLife = "You write persuasive proposals, negotiate agreements with confidence, and coordinate complex tasks effortlessly.",
            growthEdge = "Apply mental clarity to long-term creative projects that require sustained intellectual initiative."
        ),

        // ── VENUS - SATURN (Enduring Devotion & Earned Intimacy) ──────────────────────
        "saturn_venus_conjunction" to AspectInterpretation(
            title = "Venus Conjunct Saturn: The Vow of Devotion",
            dynamic = "Deep commitment, emotional maturity, and the valuation of loyalty far above fleeting infatuation.",
            inDailyLife = "You do not fall in love lightly. You show love through tangible responsibility, fidelity, and showing up when things are hard.",
            growthEdge = "Let yourself receive tenderness without feeling you must earn it through continuous labor and duty."
        ),
        "saturn_venus_square" to AspectInterpretation(
            title = "Venus Square Saturn: The Guarded Heart",
            dynamic = "A struggle between the deep craving for affection and the defensive fear of rejection or inadequacy.",
            inDailyLife = "You can appear aloof or self-sufficient when interested, hiding your vulnerability behind an impenetrable wall.",
            growthEdge = "Take small, intentional emotional risks. Love cannot enter where no vulnerability is permitted."
        ),
        "saturn_venus_trine" to AspectInterpretation(
            title = "Venus Trine Saturn: Enduring Harmony",
            dynamic = "Quiet elegance, lasting relational bonds, and unshakeable loyalty that deepens with age.",
            inDailyLife = "Your relationships improve with time. You handle shared finances and domestic agreements with wisdom and respect.",
            growthEdge = "Celebrate the romance in ordinary daily life. Reliability is your superpower; sprinkle it with spontaneous sweetness."
        ),

        // ── VENUS - URANUS (Electric Magnetism & Radical Freedom) ─────────────────────
        "uranus_venus_conjunction" to AspectInterpretation(
            title = "Venus Conjunct Uranus: Electric Romance",
            dynamic = "Magnetic originality, unconventional charm, and a craving for total authenticity in relationships.",
            inDailyLife = "You fall for eccentric, brilliant, or unusual people. Traditional dating rules bore you; you need intellectual sparks.",
            growthEdge = "Balance freedom with commitment. True freedom in partnership is creating your own rules together, not running away at the first routine."
        ),
        "uranus_venus_square" to AspectInterpretation(
            title = "Venus Square Uranus: The Maverick Lover",
            dynamic = "Restless tension between intimacy and autonomy, causing sudden shifts in romantic appetite.",
            inDailyLife = "When a relationship feels too predictable, you get claustrophobic. You crave excitement and may disrupt peace to feel alive.",
            growthEdge = "Learn to find novelty within deep commitment rather than swapping partners when the initial novelty fades."
        ),
        "uranus_venus_trine" to AspectInterpretation(
            title = "Venus Trine Uranus: Refreshing Charm",
            dynamic = "Effortless social magnetism, open-minded love, and the ability to give partners total freedom without jealousy.",
            inDailyLife = "You are exciting to be around. You reinvent your style and connections with playful, creative independence.",
            growthEdge = "Ground your creative and relational experiments with steady, reliable presence for those who cherish you."
        ),

        // ── JUPITER - SATURN (The Master Architect & Great Balance) ───────────────────
        "jupiter_saturn_conjunction" to AspectInterpretation(
            title = "Jupiter Conjunct Saturn: The Great Chronocrator",
            dynamic = "The supreme balance between visionary expansion (Jupiter) and practical reality (Saturn).",
            inDailyLife = "You possess the rare ability to dream monumental dreams and execute them stone by stone with realistic patience.",
            growthEdge = "Trust your timing. You are built for generational milestones, not overnight viral fads."
        ),
        "jupiter_saturn_square" to AspectInterpretation(
            title = "Jupiter Square Saturn: The Tension of Growth",
            dynamic = "A cyclical push-pull between wanting to expand rapidly and feeling restricted by duties or material limits.",
            inDailyLife = "You alternate between aggressive optimism and cautious pessimism until you learn to pace growth responsibly.",
            growthEdge = "Use Saturn as the structural scaffolding for Jupiter's vision, rather than viewing duty as the enemy of joy."
        ),
        "jupiter_saturn_trine" to AspectInterpretation(
            title = "Jupiter Trine Saturn: Grounded Wisdom",
            dynamic = "Steady progress, moral authority, and the gift of turning big aspirations into sustainable, profitable reality.",
            inDailyLife = "You make prudent long-term investments and build lasting reputation. People trust your counsel in business and life.",
            growthEdge = "Share your strategic wisdom through mentorship. You have the blueprint for durable worldly success."
        )
    )
}
