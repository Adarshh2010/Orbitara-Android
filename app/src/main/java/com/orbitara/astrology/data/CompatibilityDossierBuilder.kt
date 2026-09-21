package com.orbitara.astrology.data

/**
 * Structured content for a single page in the 30-Page Compatibility Blueprint Dossier.
 */
data class DossierPage(
    val pageNumber: Int,
    val sectionTag: String,
    val title: String,
    val subtitle: String,
    val leadParagraph: String,
    val paragraphs: List<String> = emptyList(),
    val bulletPoints: List<Pair<String, String>> = emptyList(),
    val calloutTitle: String? = null,
    val calloutBody: String? = null,
    val footerQuote: String? = null,
    val checklist: List<String> = emptyList(),
    val discoveries: List<String> = emptyList(),
    val thingsToDo: List<String> = emptyList(),
    val thingsToAvoid: List<String> = emptyList(),
    val dateIdeas: List<Pair<String, String>> = emptyList(),
)

/**
 * Builds the complete 30-page dossier data from a [CompatibilitySynastryEngine.SynastryProfile].
 */
object CompatibilityDossierBuilder {

    fun build30Pages(
        profile: CompatibilitySynastryEngine.SynastryProfile,
        baseReport: CompatibilityReportData,
    ): List<DossierPage> {
        val you = profile.userName
        val them = profile.partnerName
        val uSun = profile.userPlacements["Sun"]?.sign ?: baseReport.userSign
        val pSun = profile.partnerPlacements["Sun"]?.sign ?: baseReport.partnerSign
        val uMoon = profile.userPlacements["Moon"]?.sign ?: uSun
        val pMoon = profile.partnerPlacements["Moon"]?.sign ?: pSun
        val uVen = profile.userPlacements["Venus"]?.sign ?: uSun
        val pVen = profile.partnerPlacements["Venus"]?.sign ?: pSun
        val uMars = profile.userPlacements["Mars"]?.sign ?: uSun
        val pMars = profile.partnerPlacements["Mars"]?.sign ?: pSun
        val uMerc = profile.userPlacements["Mercury"]?.sign ?: uSun
        val pMerc = profile.partnerPlacements["Mercury"]?.sign ?: pSun
        val uSat = profile.userPlacements["Saturn"]?.sign ?: "Capricorn"
        val pSat = profile.partnerPlacements["Saturn"]?.sign ?: "Capricorn"

        val pages = mutableListOf<DossierPage>()

        // ── PAGE 1: TITLE & COVER ────────────────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 1,
                sectionTag = "ORBITARA • PERSONALIZED COMPATIBILITY REPORT",
                title = "YOUR CONNECTION",
                subtitle = "$you & $them",
                leadParagraph = "A Personalized Compatibility Report",
                paragraphs = listOf(
                    "A private field guide to understanding this relationship — how you connect, where you misunderstand each other, what makes each other feel loved, and how to navigate friction with intention.",
                    "Prepared with astronomical precision from Keplerian orbital ephemerides for $you ($uSun Sun, $uMoon Moon) and $them ($pSun Sun, $pMoon Moon)."
                ),
                calloutTitle = "RELATIONSHIP MANDATE",
                calloutBody = "This report is not an astrology textbook. It is a practical guide designed to help you understand your partner, understand yourself, and know what to do differently in everyday life.",
                footerQuote = "Two distinct orbits discovering how to build an enduring, conscious partnership.",
            )
        )

        // ── PAGE 2: EXECUTIVE OVERVIEW ────────────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 2,
                sectionTag = "CHAPTER I • EXECUTIVE SYNTHESIS",
                title = "The Gravitational Signature",
                subtitle = "Composite score: ${profile.overallScore}% • ${profile.coreResonance}",
                leadParagraph = "When $you and $them stand in the same room, your mutual atmosphere carries immediate gravitational density. Your synastry is marked by ${profile.gravitationalArchetype.lowercase()}.",
                paragraphs = listOf(
                    "Your composite harmony registers at an exceptional ${profile.overallScore}%. What distinguishes your connection from fleeting infatuation is the underlying alignment of fundamental values and complementary nervous systems.",
                    "While spontaneous chemistry is strong, the true architecture of your bond lies in your shared capacity for psychological depth. Where one of you moves with structural discipline, the other introduces perceptive agility.",
                ),
                bulletPoints = listOf(
                    "Primary Elemental Weight" to "${profile.combinedElements.fire} Fire, ${profile.combinedElements.earth} Earth, ${profile.combinedElements.air} Air, ${profile.combinedElements.water} Water",
                    "Dominant Dynamic" to "High reciprocal impact with ${profile.keyAspects.size} major planetary cross-aspects active.",
                    "Generational Anchors" to "Saturnian alignment between $uSat and $pSat supports multi-year maturation rather than rapid burnout.",
                ),
                calloutTitle = "CORE SYNASTRY PRINCIPLE",
                calloutBody = "Friction in this partnership is not evidence of incompatibility; it is the natural friction of two complete worlds negotiating a shared orbit.",
            )
        )

        // ── PAGE 3: THE CORE DYNAMIC ─────────────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 3,
                sectionTag = "CHAPTER II • ESSENTIAL MECHANICS",
                title = "The Core Dynamic",
                subtitle = "Fundamental Resonance & Interlocking Gravitational Poles",
                leadParagraph = "At the bedrock of this relationship sits the interplay between $uSun and $pSun. Your connection does not thrive on superficial pleasantries; it requires genuine emotional presence.",
                paragraphs = listOf(
                    "You ($you) naturally approach connection through an orientation shaped by $uSun: clarity, personal sovereignty, and internal loyalty. Meanwhile, $them navigates the world through $pSun: perceptive observation, relational resonance, and quiet calculation.",
                    "Because of this, neither of you can easily deceive the other. There is an unspoken psychic transparency: even when words are guarded, your nervous systems register each other's shifts in temperature instantly.",
                ),
                bulletPoints = listOf(
                    "The Magnetic Draw" to "Instant recognition of competence and interior depth upon first meeting.",
                    "The Unspoken Rule" to "Never play performative emotional games; authenticity is non-negotiable.",
                    "The Natural Rhythm" to "Bursts of close collaborative intimacy alternating with sovereign autonomy.",
                ),
                calloutTitle = "THE GRAVITATIONAL RULE",
                calloutBody = "When either partner withdraws into self-preservation, direct curiosity dissolves defense far faster than defensive counter-withdrawal.",
            )
        )

        // ── PAGE 4: YOU IN LOVE ──────────────────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 4,
                sectionTag = "CHAPTER III • YOUR RELATIONAL ORIENTATION",
                title = "You in Love",
                subtitle = "How $you Moves, Desires, and Protects Vulnerability",
                leadParagraph = "With the Sun in $uSun and Moon in $uMoon, love for you is not a casual diversion. It is an intentional sanctuary built on trust, intellectual dignity, and profound private loyalty.",
                paragraphs = listOf(
                    "You do not give your allegiance away lightly. Before someone earns the key to your interior sanctuary, you observe how they handle pressure, whether they honor agreements, and how gently they hold delicate truths.",
                    "Once committed, your generosity is steady and protective. You tend to show devotion through tangible reliability, anticipating needs, and creating an organized perimeter around the person you cherish.",
                ),
                bulletPoints = listOf(
                    "Your Love Language" to "Attentive presence, structural loyalty, and shared philosophical depth.",
                    "Your Defense Mechanism" to "Cool analytical detachment or quiet withdrawal when overwhelmed or dismissed.",
                    "Your Core Growth Edge" to "Allowing $them to see your unresolved doubts before you have packaged them into neat solutions.",
                ),
                footerQuote = "True intimacy begins where your need to appear invulnerable ends.",
            )
        )

        // ── PAGE 5: THEM IN LOVE ─────────────────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 5,
                sectionTag = "CHAPTER IV • THEIR RELATIONAL ORIENTATION",
                title = "Them in Love",
                subtitle = "How $them Naturally Experiences and Expresses Devotion",
                leadParagraph = "Carrying the Sun in $pSun alongside the Moon in $pMoon, $them experiences devotion as an all-encompassing emotional reality that blends protective intuition with quiet loyalty.",
                paragraphs = listOf(
                    "When $them cares for someone, their focus is observant and wholehearted. They perceive what is unsaid, noticing micro-expressions, shifts in voice cadence, and emotional fatigue long before they are verbally acknowledged.",
                    "However, their heart is heavily guarded. If they suspect judgment, sarcasm, or emotional coldness, they pull back into their shell, waiting to see if you will pursue them with warmth or leave them stranded in silence.",
                ),
                bulletPoints = listOf(
                    "Their Love Language" to "Emotional attunement, domestic warmth, and unforced shared safety.",
                    "Their Defense Mechanism" to "Sullen retreat, quiet testing of your patience, or passive emotional deflection.",
                    "Their Greatest Gift" to "A devotion that never abandons you when the world outside turns chaotic.",
                ),
                calloutTitle = "INSIGHT FOR $you",
                calloutBody = "$them does not need you to solve every emotional tremor. They need to know that their sensitivity is welcomed as sacred, not treated as an inconvenience.",
            )
        )

        // ── PAGE 6: WHAT YOU NEED ────────────────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 6,
                sectionTag = "CHAPTER V • YOUR EMOTIONAL ANCHORS",
                title = "What You Need to Thrive",
                subtitle = "The Non-Negotiable Conditions for $you's Relational Peace",
                leadParagraph = "To remain open, generous, and emotionally invested, you require a specific psychological environment that respects both your sovereignty and your tenderness.",
                paragraphs = listOf(
                    "You need absolute psychological safety. When you share an unfinished thought or an unhealed wound, being met with mockery, defensive argumentation, or dismissive casualness will cause you to shut your inner doors for weeks.",
                    "You also need intellectual and strategic respect. You need $them to recognize your wisdom, seek your perspective, and meet you as an equal partner in building life.",
                ),
                bulletPoints = listOf(
                    "Predictability & Consistency" to "Broken promises damage your nervous system more than honest delays.",
                    "Sovereign Space" to "Uninterrupted hours for mental recovery without guilt or emotional interrogation.",
                    "Direct Recognition" to "Explicit verbal appreciation for what you build, organize, and quietly solve.",
                ),
                calloutTitle = "ESSENTIAL BOUNDARY",
                calloutBody = "You cannot respect a partner who demands unconditional submission or who refuses to take personal accountability during disagreements.",
            )
        )

        // ── PAGE 7: WHAT THEY NEED ───────────────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 7,
                sectionTag = "CHAPTER VI • THEIR EMOTIONAL ANCHORS",
                title = "What They Need to Thrive",
                subtitle = "The Unspoken Foundations for $them's Complete Trust",
                leadParagraph = "$them requires an emotional anchor that is steady, unhurried, and genuinely welcoming of their sensitive tides.",
                paragraphs = listOf(
                    "First and foremost, $them needs emotional validation before logic is introduced. If you immediately offer practical solutions before acknowledging how hurt they feel, they will experience your logic as a dismissal.",
                    "They need to know that their place in your life is secure. Threatening the relationship during heat, or using the threat of withdrawal as leverage, creates deep panic in their attachment system.",
                ),
                bulletPoints = listOf(
                    "Reassuring Physical Touch" to "A gentle hand on the shoulder or an unprompted embrace resets their nervous system.",
                    "Patient Listening" to "Letting them speak through their thoughts without cutting them off to correct minor details.",
                    "Unshakable Loyalty" to "Knowing that in public and private, you stand firmly in their corner.",
                ),
                footerQuote = "When safety is established, their capacity for devotion is boundless.",
            )
        )

        // ── PAGE 8: HOW YOU NATURALLY CONNECT ────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 8,
                sectionTag = "CHAPTER VII • INTIMATE AFFINITY",
                title = "How You Naturally Connect",
                subtitle = "The Intuitive Affinity Channels Shared Between You",
                leadParagraph = "Despite your distinct constitutional differences, there is a natural bridge where you slide into effortless communion.",
                paragraphs = listOf(
                    "Your most natural connection occurs in quiet, unhurried environments where the external noise of the world is turned down. Late-night conversations, shared walks in nature, or unscripted road trips reveal your best chemistry.",
                    "You share a dry, observant humor. You often catch each other's eyes across a crowded room and exchange a complete thought without uttering a single word.",
                ),
                bulletPoints = listOf(
                    "The Culinary & Domestic Bridge" to "Sharing a leisurely meal or creating an aesthetic living space restores your mutual bond.",
                    "The Creative Fellowship" to "Brainstorming travel, home projects, or joint ventures electrifies your mutual imagination.",
                    "The Quiet Sanctuary" to "Being together in the same room while reading or working in companionable silence.",
                ),
                dateIdeas = listOf(
                    "Quiet Dinner in an Unhurried Setting" to "Allows ambient mental chatter to subside so your natural observational humor can resurface.",
                    "Spontaneous Day Trip or Nature Walk" to "Shifting physical environments resets your nervous systems and breaks repetitive domestic loops.",
                    "Shared Creative or Building Project" to "Engages your complementary problem-solving styles without performance pressure.",
                    "Late-Night Companionable Sanctuary" to "Unwinding in the same room without demanding conversation restores mutual physiological safety."
                ),
                calloutTitle = "KEY CATALYST",
                calloutBody = "When you step out of routine and enter sacred stillness together, your connection naturally recharges its battery.",
            )
        )

        // ── PAGE 9: WHAT MAKES THEM FEEL LOVED ────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 9,
                sectionTag = "CHAPTER VIII • THEIR RECEPTIVITY MATRIX",
                title = "What Makes Them Feel Loved",
                subtitle = "Actionable Ways for $you to Reach $them's Heart",
                leadParagraph = "Loving $them effectively does not require grand theatrical gestures; it requires small, consistent signals of attentive remembrance.",
                paragraphs = listOf(
                    "Remembering a small detail they mentioned three weeks ago proves to them that they are central in your mental orbit. They notice every time you bring their favorite tea or handle a domestic friction without being asked.",
                    "Giving them unhurried eye contact when they speak, putting down your screen, and asking: 'How are you really feeling today?' will disarm their defenses faster than any expensive present.",
                ),
                bulletPoints = listOf(
                    "Small Daily Inquiries" to "Checking in midday without an operational agenda, purely to ask how their spirit feels.",
                    "Gentle Physical Anchor" to "Holding their hand during ordinary car rides or resting an arm around them at home.",
                    "Protecting Their Rest" to "Noticing when they are depleted and stepping forward to shield them from additional demands.",
                ),
                calloutTitle = "ACTIONABLE RULE FOR $you",
                calloutBody = "Never dismiss their worries as irrational. First embrace the feeling; once the nervous system settles, the worry usually evaporates on its own.",
            )
        )

        // ── PAGE 10: WHAT MAKES YOU FEEL LOVED ───────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 10,
                sectionTag = "CHAPTER IX • YOUR RECEPTIVITY MATRIX",
                title = "What Makes You Feel Loved",
                subtitle = "Actionable Ways for $them to Nourish $you's Spirit",
                leadParagraph = "For $you, feeling loved is inextricably linked to being respected, appreciated, and met with psychological clarity.",
                paragraphs = listOf(
                    "You feel profoundly cherished when $them vocally acknowledges the invisible labor you perform: the planning, the problem-solving, the mental load you carry to ensure stability.",
                    "You also feel deeply loved when they grant you peaceful latitude without taking your silence personally. Knowing you can take an hour to recharge and return to a warm, welcoming partner is your highest luxury.",
                ),
                bulletPoints = listOf(
                    "Genuine Verbal Respect" to "Hearing: 'I trust your judgment on this' or 'Thank you for handling that so well.'",
                    "Calm, Unmanipulated Space" to "Allowing you to express your thoughts without turning every difference into a moral trial.",
                    "Warm, Grounding Sensuality" to "Physical affection that expects nothing in return other than mutual relaxation.",
                ),
                footerQuote = "You blossom when your partner is both your proudest champion and your peaceful shelter.",
            )
        )

        // ── PAGE 11: THE EMOTIONAL DYNAMIC ───────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 11,
                sectionTag = "CHAPTER X • MOON-MOON ALCHEMY",
                title = "The Emotional Dynamic",
                subtitle = "Nervous System Synchronization: $uMoon and $pMoon",
                leadParagraph = "The Moon represents the subconscious pulse, childhood conditioning, and nocturnal nervous system. Your lunar connection reveals how you digest stress together.",
                paragraphs = listOf(
                    "With $uMoon and $pMoon, your emotional tides interact like a sheltered bay and the open sea. One of you absorbs atmosphere like a sponge, while the other processes emotion through deliberate structural containment.",
                    "When stress strikes, one partner tends to externalize through verbal processing, while the other retreats into solitary contemplation. Understanding this gap prevents you from misinterpreting space as indifference.",
                ),
                bulletPoints = listOf(
                    "Your Recovery Speed" to "You require cognitive synthesis before you can express vulnerability comfortably.",
                    "Their Recovery Speed" to "They require emotional resonance and physiological safety before words can form.",
                    "The Danger Zone" to "Demanding that the other partner process emotions at your speed.",
                ),
                calloutTitle = "NERVOUS SYSTEM PROTOCOL",
                calloutBody = "Agree in advance: 'I am not abandoning this conversation; I am taking twenty minutes so I can show up with an open heart.'",
            )
        )

        // ── PAGE 12: THEIR INTERNAL EMOTIONAL WORLD ──────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 12,
                sectionTag = "CHAPTER XI • PRIVATE SANCTUARY",
                title = "Their Private Emotional World",
                subtitle = "Understanding What $them Shields from the Outside World",
                leadParagraph = "Behind $them's public demeanor lies a sensitive, complex emotional landscape that very few people are ever permitted to witness.",
                paragraphs = listOf(
                    "They harbor a secret fear of being 'too much' or 'not enough' for the people they love. When they sense that their moods create strain for you, they will often swallow their hurt, allowing it to ferment into quiet melancholy.",
                    "They have a profound need for belonging. When you invite them into your life, introduce them to your world, and openly celebrate their presence, you heal deep historical self-doubts.",
                ),
                bulletPoints = listOf(
                    "Hidden Insecurity" to "Worrying that your affection is contingent on their ability to please you or stay cheerful.",
                    "Secret Wish" to "To be cherished completely on their most imperfect, exhausted days.",
                    "Safe Harbor" to "Knowing that their tears or confusion will never be used against them in a later argument.",
                ),
                footerQuote = "A partner's heart is not a puzzle to be solved, but a sanctuary to be honored.",
            )
        )

        // ── PAGE 13: COMMUNICATION & MENTAL SYNC ─────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 13,
                sectionTag = "CHAPTER XII • MERCURY SYNCHRONIZATION",
                title = "Communication & Logic",
                subtitle = "Cognitive Chemistry between $uMerc and $pMerc",
                leadParagraph = "Mercury governs information processing, argumentative tone, and the pace at which thoughts are translated into spoken truth.",
                paragraphs = listOf(
                    "Your mental wiring is sharp, insightful, and oriented toward clarity. You want conversations to have a trajectory and a grounded conclusion. Meanwhile, $them communicates through metaphor, narrative, and feeling-tone.",
                    "If you critique their word choice or argue semantics while they are trying to share a tender feeling, the conversation will instantly derail. Listen for the underlying emotional melody, not just the clinical lyrics.",
                ),
                bulletPoints = listOf(
                    "The Cognitive Superpower" to "When aligned, you can plan, strategize, and navigate complex life decisions with extraordinary precision.",
                    "The Linguistic Pitfall" to "Using sharp surgical wit that cuts deeper than intended during moments of irritation.",
                    "The Golden Rule" to "Never debate facts until feelings have been fully heard and reflected.",
                ),
                calloutTitle = "PRACTICAL PHRASE TO USE",
                calloutBody = "Try saying: 'Help me understand what this feels like for you right now, without me trying to fix it.'",
            )
        )

        // ── PAGE 14: HOW FRICTION & ARGUMENTS BEGIN ──────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 14,
                sectionTag = "CHAPTER XIII • TRIGGER ANATOMY",
                title = "How Arguments Begin",
                subtitle = "The Unconscious Sparks That Ignite Conflict in This Pair",
                leadParagraph = "Conflict between $you and $them rarely originates from hatred or malice; it almost always begins as an unexpressed bid for connection.",
                paragraphs = listOf(
                    "The cycle typically starts when one partner feels neglected, overwhelmed, or spoken to with an edge of irritation. Instead of stating the vulnerable need ('I feel disconnected from you today'), the tension surfaces as criticism of chores, schedules, or money.",
                    "Because both of you possess high pride, a defensive shield goes up instantly. What was a thirty-second misunderstanding can rapidly spiral into a two-day cold war if neither partner steps down from the high horse.",
                ),
                bulletPoints = listOf(
                    "Trigger #1: The Tone of Voice" to "A sharp, impatient sigh or condescending delivery triggers immediate emotional shutdown.",
                    "Trigger #2: Feeling Taken for Granted" to "Assuming the other person will absorb domestic or emotional strain without gratitude.",
                    "Trigger #3: Unilateral Decision Making" to "Making choices that impact both of you without checking in first.",
                ),
                footerQuote = "The issue on the surface is almost never the real issue underneath.",
            )
        )

        // ── PAGE 15: THE REPAIR PROTOCOL ─────────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 15,
                sectionTag = "CHAPTER XIV • DE-ESCALATION ARCHITECTURE",
                title = "The Conflict & Repair Protocol",
                subtitle = "A Step-by-Step Emergency Blueprint for De-escalation",
                leadParagraph = "The health of a long-term relationship is not measured by the absence of arguments, but by the speed and grace of its repairs.",
                paragraphs = listOf(
                    "When an argument catches fire, do not attempt to win the debate. In an intimate partnership, if one person 'wins,' the relationship has lost. Your objective is always mutual emotional restoration.",
                    "Follow the three-stage de-escalation protocol below whenever you feel the temperature rising past productive bounds.",
                ),
                bulletPoints = listOf(
                    "Stage 1: The Circuit Breaker" to "Either person calls a pause: 'I love you, but our nervous systems are spiked. Let us pause for thirty minutes.'",
                    "Stage 2: Somatic Regulation" to "Drink cold water, breathe deeply, walk outside. Never text or analyze the argument during the timeout.",
                    "Stage 3: The Humble Re-entry" to "Reconvene not to litigate who was right, but to apologize for your own share of the sharp tone.",
                ),
                calloutTitle = "THE REPAIR MANTRA",
                calloutBody = "'I care more about our connection than about being right in this moment.'",
            )
        )

        // ── PAGE 16: CHEMISTRY & POLARITY ────────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 16,
                sectionTag = "CHAPTER XV • VENUS-MARS POLARITY",
                title = "Chemistry, Passion & Magnetism",
                subtitle = "The Erotic & Magnetic Architecture ($uVen / $uMars with $pVen / $pMars)",
                leadParagraph = "The dance between your Venus and Mars placements creates a distinct, rhythmic polarity that keeps attraction alive beneath daily obligations.",
                paragraphs = listOf(
                    "Your physical chemistry is rooted in polarity: the interplay between receptivity and initiative, softness and deliberate pursuit. When you step out of logistical co-management and into your masculine/feminine poles, attraction snaps right back into place.",
                    "For this pair, intimacy begins hours before the bedroom. Anticipation, flirtatious banter, unhurried appreciation, and mutual physical grooming create the psychological runway that allows desire to ignite without pressure.",
                ),
                bulletPoints = listOf(
                    "The Magnetic Spark" to "Sustained mutual attraction that deepens with emotional trust.",
                    "The Erotic Obstacle" to "Allowing exhaustion, domestic co-parenting, or unspoken resentment to extinguish romantic anticipation.",
                    "The Golden Practice" to "Protecting weekly date nights where talking about finances, chores, or logistics is strictly forbidden.",
                ),
                footerQuote = "Desire needs space to breathe; familiarity without mystery leads to companionable stagnation.",
            )
        )

        // ── PAGE 17: WHAT YOU BRING OUT IN EACH OTHER ────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 17,
                sectionTag = "CHAPTER XVI • THE CATALYTIC MIRROR",
                title = "What You Bring Out in Each Other",
                subtitle = "How This Union Evolves Your Highest Potential",
                leadParagraph = "A truly powerful partnership acts as a crucible: it burns away petty illusions and summons forth your most courageous, grounded self.",
                paragraphs = listOf(
                    "Being with $them softens your edges, $you. They teach you that strength is not merely endurance and armor, but the bravery to be gentle, patient, and emotionally receptive.",
                    "In turn, you give $them a backbone of steel. Your steady presence, strategic clarity, and unwavering belief in their gifts inspire them to stand taller in the world and pursue their highest ambitions without apology.",
                ),
                bulletPoints = listOf(
                    "What $them Awakens in You" to "Greater emotional depth, somatic intuition, and the ability to soften under pressure.",
                    "What You Awaken in $them" to "Unshakable self-confidence, long-term discipline, and practical courage.",
                    "The Joint Superpower" to "Together, you form an formidable team capable of weathering any economic or social storm.",
                ),
                calloutTitle = "THE CATALYTIC TRUTH",
                calloutBody = "You are not together merely to be comfortable; you are together to become whole.",
            )
        )

        // ── PAGE 18: GREATEST NATURAL STRENGTHS ──────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 18,
                sectionTag = "CHAPTER XVII • UNBREAKABLE PILLARS",
                title = "Your Greatest Natural Strengths",
                subtitle = "The Five Pillars That Anchor This Connection in Reality",
                leadParagraph = "Every great alliance is supported by unshakeable strengths. These are the built-in advantages granted by your celestial blueprint.",
                paragraphs = listOf(
                    "Whenever doubt or external chaos threatens your equilibrium, lean directly into these structural virtues. They are innate to your dynamic and will never fail you if cultivated intentionally.",
                ),
                bulletPoints = listOf(
                    "1. Fierce Mutual Loyalty" to "Once your pact is sealed, neither of you tolerates external betrayal or disrespect toward the other.",
                    "2. Complementary Intuition" to "Where one partner analyzes the map, the other feels the weather. Your combined vision leaves no blind spots.",
                    "3. Generational Vision" to "You think in terms of decades, legacies, and enduring structures, not fleeting short-term whims.",
                    "4. Shared Aesthetic Dignity" to "You both value beauty, self-respect, and intentionality in your environment and lifestyle.",
                    "5. Emotional Resilience" to "You have the grit to walk through dark valleys and emerge stronger on the other side.",
                ),
                footerQuote = "A cord of three strands is not easily broken; lean into what you do effortlessly.",
            )
        )

        // ── PAGE 19: PRIMARY FRICTION POINTS ─────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 19,
                sectionTag = "CHAPTER XVIII • PRESSURE ZONES",
                title = "Your Primary Friction Points",
                subtitle = "The Recurrent Obstacles You Will Face Again and Again",
                leadParagraph = "To master a relationship, you must identify its recurrent failure modes with unflinching clinical honesty.",
                paragraphs = listOf(
                    "These friction points are not signs that you chose the wrong person; they are the natural consequence of combining your astrological temperaments. Forewarned is forearmed.",
                ),
                bulletPoints = listOf(
                    "1. Stubborn Entrenchment" to "When hurt, both of you can dig your heels into the ground, waiting for the other to break first.",
                    "2. Emotional Speed Discrepancy" to "One partner wants to resolve issues immediately; the other needs thirty-six hours to process.",
                    "3. Unspoken Expectations" to "Assuming the other person knows what you need, and punishing them when they fail to read your mind.",
                    "4. The Balance of Control" to "Struggling over who holds the steering wheel in decisions regarding home, routine, and finances.",
                ),
                calloutTitle = "CRITICAL DIAGNOSTIC",
                calloutBody = "When you notice these patterns recurring, call them by name: 'Our stubborn loop is running right now; let's not let it waste our evening.'",
            )
        )

        // ── PAGE 20: ESSENTIAL THINGS TO AVOID ───────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 20,
                sectionTag = "CHAPTER XIX • CODE OF SANCTITY",
                title = "Essential Things to Avoid",
                subtitle = "Behaviors That Will Quietly Poison Trust in This Pair",
                leadParagraph = "Trust takes years to construct and seconds to fracture. In your specific synastry, certain behaviors carry toxic potency.",
                paragraphs = listOf(
                    "Commit to eliminating these four habits from your relational vocabulary entirely. They are dangerous shortcuts that offer temporary relief at the expense of lifelong reverence.",
                ),
                bulletPoints = listOf(
                    "Never Weaponize Vulnerability" to "Never bring up an intimate confession made in tears as ammunition during a heated debate.",
                    "Never Practice Stonewalling" to "Walking away without stating when you will return creates severe abandonment terror.",
                    "Never Mock Each Other in Public" to "Sarcastic digs at your partner's expense in front of friends or family erode fundamental safety.",
                    "Never Compare to Exes or Others" to "Comparison is the thief of devotion; honor the unique path you are forging together.",
                ),
                footerQuote = "Protect your partner's dignity as fiercely as you protect your own.",
            )
        )

        // ── PAGE 21: THINGS TO CULTIVATE ─────────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 21,
                sectionTag = "CHAPTER XX • HIGH-LEVERAGE RITUALS",
                title = "High-Leverage Things to Cultivate",
                subtitle = "Daily & Weekly Micro-Practices That Deepen Closeness",
                leadParagraph = "Great relationships are not built on monumental romantic gestures once a year; they are forged in the tiny micro-rituals of daily existence.",
                paragraphs = listOf(
                    "Implement these simple, high-leverage practices to keep your bond luminous, resilient, and immune to creeping domestic apathy.",
                ),
                bulletPoints = listOf(
                    "The Six-Second Kiss" to "Never leave or enter the house with a routine peck. Six seconds allows oxytocin to flood your nervous system.",
                    "The Weekly Sync (The State of the Union)" to "Every Sunday, spend twenty minutes reviewing the calendar, finances, and asking: 'How can I love you better this week?'",
                    "The Evening Screen Blackout" to "Dedicate the final thirty minutes before sleep to conversation, touch, or silence—no glowing phones.",
                    "Unsolicited Admiration" to "Send one message every day that simply praises something specific and admirable about their character.",
                ),
                checklist = listOf(
                    "Ask what they actually need before jumping in with logical solutions.",
                    "Plan one quiet experience this week that gives both of you room to breathe.",
                    "Notice your reaction when disagreement begins — slow the conversation down.",
                    "Say one genuine appreciation out loud every single day."
                ),
                calloutTitle = "THIS WEEK'S PRACTICAL FOCUS",
                calloutBody = "Small consistent waterings produce an unbreakable cedar; neglect kills even the hardiest rose.",
            )
        )

        // ── PAGE 22: WHAT THEY NEED IN HARD MOMENTS ──────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 22,
                sectionTag = "CHAPTER XXI • PRIVATE FIELD GUIDE FOR $you",
                title = "What They Need From You in Hard Moments",
                subtitle = "How to Anchor $them When They Are Overwhelmed or Distressed",
                leadParagraph = "When life crumbles around $them, their cognitive processing slows down and their emotional storm takes over. Here is your roadmap to being their safe harbor.",
                paragraphs = listOf(
                    "Your instinct will often be to analyze the problem, offer three logical solutions, and tell them why they shouldn't be stressed. Resist this with all your might. It makes them feel completely alone in the storm.",
                ),
                bulletPoints = listOf(
                    "Step 1: Offer Physical Grounding" to "Open your arms. Wrap them in a firm, steady embrace and let them breathe against your chest in silence.",
                    "Step 2: Validate the Reality" to "Say softly: 'I see how heavy this is for you. You don't have to carry it alone. I've got your back.'",
                    "Step 3: Remove Minor Pressures" to "Quietly take care of dinner, make the phone call, or dim the lights. Practical kindness soothes their spirit.",
                    "Step 4: Hold Off on Advice" to "Only offer solutions when they explicitly ask: 'What do you think I should do?'",
                ),
                footerQuote = "Be the steady mountain when they are the tempest.",
            )
        )

        // ── PAGE 23: WHAT YOU NEED IN HARD MOMENTS ───────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 23,
                sectionTag = "CHAPTER XXII • PRIVATE FIELD GUIDE FOR $them",
                title = "What You Need From Them in Hard Moments",
                subtitle = "How $them Can Anchor $you When Your Reserves Run Low",
                leadParagraph = "When $you is depleted, stressed, or carrying an overwhelming burden, the manifestation looks very different.",
                paragraphs = listOf(
                    "You do not typically collapse into tears; you become quiet, intensely focused, and emotionally austere. $them needs to understand that your silence is not anger—it is your system conserving vital energy.",
                ),
                bulletPoints = listOf(
                    "Step 1: Do Not Take Silence Personally" to "Recognize that your quietness is mental processing, not rejection or withdrawal of love.",
                    "Step 2: Provide Low-Demand Warmth" to "Bring a warm beverage, place a gentle hand on the back of the neck, and leave the room without demanding conversation.",
                    "Step 3: Vocalize Unwavering Trust" to "Say: 'I know how hard you are working on this. I believe in you completely.' That simple sentence revitalizes you.",
                    "Step 4: Keep the Home Atmosphere Peaceful" to "Minimizing emotional drama and domestic friction allows you to recover twice as fast.",
                ),
                calloutTitle = "A MESSAGE FOR $them",
                calloutBody = "$you carries immense unseen weight. When you offer them peace instead of demands, they will move mountains for you.",
            )
        )

        // ── PAGE 24: KARMIC ARCHITECTURE & LONG-TERM BOND ────────────────────
        pages.add(
            DossierPage(
                pageNumber = 24,
                sectionTag = "CHAPTER XXIII • SATURNIAN LESSONS",
                title = "The Karmic Architecture & Long-Term Bond",
                subtitle = "Destiny, Saturnian Endurance, and Soul Evolution",
                leadParagraph = "Astrology teaches that relationships of this depth do not occur by accident. Your charts reveal strong Saturnian and nodal ties, indicating an ancient contract.",
                paragraphs = listOf(
                    "You did not meet solely to have an effortless romance; you met to hold up a mirror of maturity for one another. The Saturnian influence between your charts means this bond improves with age. Like fine oak, your love grows denser and more resilient as the years pass.",
                    "The karmic task of this union is to balance independence with sacred interdependence. You are learning that relying on someone else is not weakness, and holding space for another does not diminish your freedom.",
                ),
                bulletPoints = listOf(
                    "Year 1–3 Focus" to "Untangling defensive baggage, establishing boundaries, and mastering basic repair.",
                    "Year 4–7 Focus" to "Co-creating material, financial, and creative foundations with shared purpose.",
                    "The Decadal Horizon" to "Becoming an ancestral sanctuary that provides wisdom and safety for family and community.",
                ),
                footerQuote = "What is built with patience withstands the test of time.",
            )
        )

        // ── PAGE 25: EVERYDAY LIFE & DOMESTIC RHYTHMS ────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 25,
                sectionTag = "CHAPTER XXIV • DOMESTIC GEOMETRY",
                title = "Everyday Life & Domestic Rhythms",
                subtitle = "Navigating Schedules, Money, Shared Space & Decision-Making",
                leadParagraph = "A relationship survives on grand love, but it lives or dies in the kitchen, the grocery aisle, and the monthly bank balance.",
                paragraphs = listOf(
                    "Your shared domestic ecosystem requires explicit organizational clarity. Because one of you naturally values order and systematic pacing while the other favors organic flow, leaving household roles ambiguous invites constant quiet resentment.",
                ),
                bulletPoints = listOf(
                    "Financial Blueprint" to "Maintain transparent accounts. Agree on a discretionary spending threshold above which you always consult each other.",
                    "Domestic Territory" to "Divide home responsibilities by domain of interest rather than keeping a tally score of chore minutes.",
                    "Social Pacing" to "Respect each other's social battery. Agree on an exit signal before attending parties or family gatherings.",
                ),
                calloutTitle = "DOMESTIC WISDOM",
                calloutBody = "Clutter in the physical home creates immediate turbulence in this pair's emotional connection. Keep your shared sanctuary ordered and serene.",
            )
        )

        // ── PAGE 26: PRACTICAL FIELD GUIDE MATRIX ────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 26,
                sectionTag = "CHAPTER XXV • OPERATIONAL COMPASS",
                title = "Practical Relationship Field Guide",
                subtitle = "A Quick-Reference Matrix for Daily Alignment",
                leadParagraph = "When in doubt, use this quick-reference matrix to realign your actions with your synastry strengths.",
                paragraphs = listOf(
                    "Keep these operational rules front of mind during your daily interactions.",
                ),
                bulletPoints = listOf(
                    "When $them is anxious" to "Listen without fixing; offer a long hug; validate the feeling before presenting logic.",
                    "When $you is withdrawn" to "Give uninterrupted quiet time; do not interrogate; offer quiet reassurance that you are there.",
                    "When a decision is stalled" to "Sleep on it; list the non-negotiables; alternate who takes final ownership.",
                    "When intimacy feels distant" to "Plan a change of scenery; ban screens; initiate gentle, non-demanding physical touch.",
                    "When old hurts resurface" to "Name the trigger; apologize for the impact regardless of your intent; renew your devotion.",
                ),
                footerQuote = "Mastery is simply the relentless execution of fundamentals.",
            )
        )

        // ── PAGE 27: CORE TRUTHS DISTILLED ───────────────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 27,
                sectionTag = "CHAPTER XXVI • CORE WISDOM",
                title = "The Most Important Relationship Insights",
                subtitle = "The Unbreakable Laws of $you & $them's Union",
                leadParagraph = "If you remember only three principles from this thirty-page dossier, let them be these foundational truths.",
                paragraphs = listOf(
                    "These three maxims capture the essence of your synastry and will guide you back to center whenever life knocks you off balance.",
                ),
                bulletPoints = listOf(
                    "Law 1: Never Let Night Settle on Unspoken Resentment" to "Even if the issue cannot be resolved before bed, hold hands and say: 'We are okay, and we will figure this out together tomorrow.'",
                    "Law 2: Honor the Other's Speed of Being" to "Do not force an ocean to move like a river, and do not expect a mountain to bend like grass. Treasure your differences.",
                    "Law 3: Your Partner is Not Your Enemy" to "In every disagreement, remember you are on the same side of the table against the problem.",
                ),
                calloutTitle = "CENTRAL PRINCIPLE",
                calloutBody = "Devotion is not a feeling that happens to you; it is a vow you re-choose every single morning.",
            )
        )

        // ── PAGE 28: BLIND SPOTS & HIDDEN ASSUMPTIONS ────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 28,
                sectionTag = "CHAPTER XXVII • THE SHADOW MIRROR",
                title = "Things You May Not Have Realized",
                subtitle = "Unconscious Blind Spots & Hidden Projections",
                leadParagraph = "Every human brings childhood baggage, hidden expectations, and unexamined assumptions into adult love.",
                paragraphs = listOf(
                    "Here are the subtle unconscious blind spots operating beneath the surface of your partnership.",
                ),
                bulletPoints = listOf(
                    "Blind Spot 1: The 'Mind Reader' Trap" to "Assuming your partner knows exactly why you are upset, and growing resentful because they haven't addressed it.",
                    "Blind Spot 2: Projecting Your Worst Past Hurts" to "Viewing your partner through the lens of someone who betrayed you years before you ever met them.",
                    "Blind Spot 3: Over-Functioning" to "One partner taking on so much logistical responsibility that they begin treating the other like a child rather than a lover.",
                ),
                footerQuote = "Awareness dissolves the shadow; what is brought into the light can be transformed.",
            )
        )

        // ── PAGE 29: TEN QUESTIONS TO ASK EACH OTHER ─────────────────────────
        pages.add(
            DossierPage(
                pageNumber = 29,
                sectionTag = "CHAPTER XXVIII • DEEP INQUIRIES",
                title = "Ten Questions Worth Asking Each Other",
                subtitle = "An Evening Inquest for Intimate Discovery",
                leadParagraph = "Pour two glasses, light a candle, turn off all devices, and ask each other these ten questions without rushing or judging the answers.",
                bulletPoints = listOf(
                    "1." to "What is one thing I do that makes you feel deeply loved and appreciated?",
                    "2." to "When was the last time you felt unheard or misunderstood by me?",
                    "3." to "What is a secret dream for the next three years you haven't dared share yet?",
                    "4." to "How can I support you better when you are overwhelmed with life?",
                    "5." to "What is your favorite memory of us from this past year?",
                    "6." to "Is there any area of our domestic life where you feel you carry too much weight?",
                    "7." to "What is one adventure or trip you long to take with me before we grow old?",
                    "8." to "What part of yourself do you feel most comfortable revealing in front of me?",
                    "9." to "How has our relationship changed you for the better since we met?",
                    "10." to "What does our life look like ten years from today if everything goes right?",
                ),
                calloutTitle = "SACRED DIALOGUE",
                calloutBody = "Listen with the intent to understand, not with the intent to reply.",
            )
        )

        // ── PAGE 30: FINAL REFLECTION & ARCHIVAL BLESSING ─────────────────────
        pages.add(
            DossierPage(
                pageNumber = 30,
                sectionTag = "CHAPTER XXX • SYNTHESIS & REFLECTION",
                title = "Final Relationship Reflection",
                subtitle = "The Five Discoveries, Three Laws & The Sacred Seal",
                leadParagraph = "You hold in your hands a private field guide to understanding this relationship. The beauty of this union is written not merely in the stars, but in the micro-decisions you make each day.",
                paragraphs = listOf(
                    "One thing to remember about $them: Their emotional world responds to patience, atmosphere, and knowing they are cherished without condition.",
                    "One thing to remember about yourself: Your strength is steady, but your heart needs clarity and vocal appreciation to stay open.",
                ),
                discoveries = listOf(
                    "You communicate through structure and clarity; they communicate through emotional resonance and narrative tone.",
                    "Your quietness under stress is nervous-system self-preservation, not emotional abandonment.",
                    "Their sensitivity is not fragility — it is an acute radar for the emotional atmosphere between you.",
                    "Conflict in this pairing is almost always an unexpressed bid for closeness, not proof of incompatibility.",
                    "Small, consistent signals of daily remembrance mean far more to both of you than rare theatrical gestures."
                ),
                thingsToDo = listOf(
                    "Ask before assuming: state your curiosity rather than litigating your interpretation.",
                    "Give each other time to process: slow the conversation down when adrenaline spikes.",
                    "Say what you appreciate out loud: spoken recognition dissolves defensiveness instantly."
                ),
                thingsToAvoid = listOf(
                    "Using silence or stonewalling as leverage during disagreements.",
                    "Expecting your partner to read your mind and punishing them when they fail.",
                    "Turning minor operational friction into a test of fundamental devotion."
                ),
                calloutTitle = "ONE CONVERSATION WORTH HAVING",
                calloutBody = "\"What is one way I can support your peace of mind this month that I might not have noticed?\"",
                footerQuote = "This relationship doesn't need to fit a perfect pattern to be meaningful. The useful part is knowing where you naturally understand each other — and where a little more intention can change everything.",
            )
        )

        return pages
    }

    /**
     * Attempts LLM-personalised dossier first, falls back to template pages.
     *
     * The LLM generates deeply unique prose for the most impactful sections:
     * executive overview, emotional language, communication, conflict patterns,
     * intimacy dynamics, long-term potential, and practical advice.
     *
     * On failure, returns the template-only pages — the dossier is never empty.
     */
    suspend fun buildPersonalized(
        profile: CompatibilitySynastryEngine.SynastryProfile,
        baseReport: CompatibilityReportData,
    ): List<DossierPage> {
        val templatePages = build30Pages(profile, baseReport)

        val result = try {
            BackendApiClient.generateCompatibilityDossier(profile, baseReport)
        } catch (_: Exception) { null }

        if (result == null) return templatePages

        return try {
            val json = org.json.JSONObject(result.dossierJson)
            applyLlmDossier(templatePages, json)
        } catch (_: Exception) {
            templatePages
        }
    }

    /**
     * Overlays LLM prose onto the template pages where it adds the most value.
     * Only modifies leadParagraph and paragraphs — structural elements (titles,
     * section tags, bullet points, checklists) keep their template values.
     */
    private fun applyLlmDossier(
        pages: List<DossierPage>,
        json: org.json.JSONObject
    ): List<DossierPage> {
        val mutablePages = pages.toMutableList()

        fun splitIntoParagraphs(text: String): List<String> {
            return text.split("\n\n", "\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
        }

        fun overlayPage(index: Int, proseKey: String) {
            if (index >= mutablePages.size) return
            val prose = json.optString(proseKey).trim()
            if (prose.isEmpty()) return
            val paragraphs = splitIntoParagraphs(prose)
            if (paragraphs.isEmpty()) return
            val page = mutablePages[index]
            mutablePages[index] = page.copy(
                leadParagraph = paragraphs.first(),
                paragraphs = if (paragraphs.size > 1) paragraphs.drop(1) else page.paragraphs,
            )
        }

        // Map LLM sections to dossier page indices (0-based)
        overlayPage(1, "executiveOverview")    // Page 2: Executive Synthesis
        overlayPage(4, "emotionalLanguage")    // Page 5: Your Emotional Anchors
        overlayPage(5, "emotionalLanguage")    // Page 6: Their Emotional Anchors (second half)
        overlayPage(11, "communicationStyle")  // Page 12: Mercury Synchronization
        overlayPage(12, "conflictPatterns")    // Page 13: Trigger Anatomy
        overlayPage(13, "conflictPatterns")    // Page 14: De-Escalation Architecture
        overlayPage(14, "intimacyDynamics")    // Page 15: Venus-Mars Polarity
        overlayPage(16, "longTermPotential")   // Page 17: Unbreakable Pillars

        // Practical advice overlay on the final pages
        val adviceJson = json.optJSONObject("practicalAdvice")
        if (adviceJson != null && mutablePages.size >= 30) {
            val holdOnto = adviceJson.optString("holdOnto").trim()
            val watchFor = adviceJson.optString("watchFor").trim()
            val dailyPractice = adviceJson.optString("dailyPractice").trim()

            if (holdOnto.isNotEmpty() || watchFor.isNotEmpty()) {
                val page = mutablePages[29]  // Page 30: Synthesis & Reflection
                val adviceParagraphs = mutableListOf<String>()
                if (holdOnto.isNotEmpty()) adviceParagraphs.add(holdOnto)
                if (watchFor.isNotEmpty()) adviceParagraphs.add(watchFor)
                if (dailyPractice.isNotEmpty()) adviceParagraphs.add(dailyPractice)
                mutablePages[29] = page.copy(
                    paragraphs = adviceParagraphs + page.paragraphs,
                )
            }
        }

        // Closing blessing
        val closing = json.optString("closingBlessing").trim()
        if (closing.isNotEmpty() && mutablePages.size >= 30) {
            val page = mutablePages[29]
            mutablePages[29] = page.copy(
                footerQuote = closing,
            )
        }

        return mutablePages
    }
}
