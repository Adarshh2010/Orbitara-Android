package com.orbitara.astrology.data

import kotlinx.serialization.Serializable

@Serializable
data class TarotCard(
    val id: String,
    val name: String,
    val type: TarotType, // Major or Minor Arcana
    val suit: TarotSuit?, // Wands, Cups, Swords, Pentacles (null for Major)
    val number: Int, // 0-21 for Major, 1-14 for Minor
    val shortMeaning: String,
    val detailedMeaning: String,
    val reverseMeaning: String,
    val howToUseToday: String = "",
    val questionToSitWith: String = "",
)

enum class TarotType { MAJOR, MINOR }
enum class TarotSuit { WANDS, CUPS, SWORDS, PENTACLES }

/**
 * A rich, authentic, esoteric 78-card Tarot deck based on the classical Rider-Waite-Smith tradition.
 */
val FULL_TAROT_DECK: List<TarotCard> = buildList {
    // ═══════════════════════════════════════════════════════════
    //  1. MAJOR ARCANA (22 Archetypal Keys)
    // ═══════════════════════════════════════════════════════════
    val majorArcana = listOf(
        Triple("The Fool", "New beginnings, innocence, spontaneity, and leaping into the unknown with an open heart.", "Recklessness, fear of taking a risk, holding back, or foolish impulse."),
        Triple("The Magician", "Manifestation, resourcefulness, willpower, and aligning divine inspiration with action.", "Untapped power, manipulation, poor planning, or blocked potential."),
        Triple("The High Priestess", "Intuition, sacred mysteries, the subconscious mind, and divine inner knowing.", "Secrets, disconnected from intuition, surface noise, and withdrawal."),
        Triple("The Empress", "Abundance, fertility, sensual beauty, nurturing creation, and maternal nature.", "Creative blockage, over-dependence, neglect of self, or smothering energy."),
        Triple("The Emperor", "Authority, structural foundation, protective discipline, and sovereign leadership.", "Domination, rigid inflexibility, misuse of power, or chaotic lack of discipline."),
        Triple("The Hierophant", "Spiritual wisdom, sacred tradition, higher learning, and esoteric mentorship.", "Challenging dogma, personal truth, unconventional beliefs, and personal freedom."),
        Triple("The Lovers", "Harmonious union, deep connection, alignment of core values, and decisive soul choices.", "Disharmony, misalignment of values, internal conflict, or relational imbalance."),
        Triple("The Chariot", "Triumph, determined willpower, focused ambition, and conquering opposition through discipline.", "Loss of control, self-discipline collapse, aggressive force, or lack of direction."),
        Triple("Strength", "Gentle courage, compassionate influence, mastering base instincts, and enduring inner fortitude.", "Raw emotion, self-doubt, vulnerability, inner weakness, or suppressed anger."),
        Triple("The Hermit", "Soul-searching introspection, solitary wisdom, meditative retreat, and following the inner lantern.", "Loneliness, bitter isolation, refusing guidance, or lost in the dark."),
        Triple("Wheel of Fortune", "Karmic destiny, seasonal cycles, unexpected turning points, and evolutionary luck.", "Bad fortune, resisting the turning wheel, clinging to control, or repeating past cycles."),
        Triple("Justice", "Truth, karmic fairness, objective clarity, cause and effect, and ethical integrity.", "Unfairness, dishonesty, escaping accountability, or harsh self-condemnation."),
        Triple("The Hanged Man", "Surrender, enlightened pause, releasing control, and seeing the world through new perspectives.", "Futile resistance, stalling, unnecessary martyrdom, or fear of sacrifice."),
        Triple("Death", "Profound transformation, necessary endings, shedding the obsolete, and fertile rebirth.", "Fear of change, stagnation, lingering in dead situations, or resisting natural release."),
        Triple("Temperance", "Alchemical balance, patient moderation, inner peace, and divine timing.", "Imbalance, excess, conflicting energies, impatience, or inner turbulence."),
        Triple("The Devil", "Shadow integration, material bondage, unhealthy attachments, and breaking psychological chains.", "Releasing limiting beliefs, reclaiming personal power, detachment, and freedom from illusions."),
        Triple("The Tower", "Sudden breakthrough, radical upheaval, tearing down false structures, and lightning awakening.", "Averting disaster, delaying inevitable collapse, fear of suffering, or personal crisis."),
        Triple("The Star", "Renewed hope, spiritual faith, celestial inspiration, peace, and serenity after the storm.", "Despair, loss of faith, disillusionment, fatigue, or self-doubt."),
        Triple("The Moon", "Intuitive illumination, navigating subconscious fears, dream realms, and uncovering the unseen.", "Lifting of illusions, emerging from confusion, repressed anxiety, or clarity returning."),
        Triple("The Sun", "Radiant joy, vitality, success, authentic warmth, and sovereign celebration.", "Temporary clouds, over-optimism, inner child wounds, or blocked joy."),
        Triple("Judgement", "Spiritual awakening, answering the higher calling, absolution, and karmic rebirth.", "Self-criticism, ignoring the call, lingering regret, or fear of stepping forward."),
        Triple("The World", "Cosmic completion, wholeness, evolutionary mastery, triumphant integration, and travel.", "Seeking personal closure, delayed milestones, shortcuts, or unfinished lessons.")
    )

    val majorActions = listOf(
        "Take one spontaneous, small step today that feels fresh rather than calculated." to "Where am I holding back out of habit rather than real necessity?",
        "Start the project or task you have all the tools for right now." to "What resource do I already have that I am not actively using?",
        "Spend ten quiet minutes in silence before making your biggest decision today." to "What is my quiet gut instinct saying underneath the chatter?",
        "Nurture your physical environment or prepare a nourishing meal with full presence." to "How can I be kinder and more patient with my own process today?",
        "Set a clear boundary or bring order to one messy corner or schedule." to "Where in my life is structure an act of care rather than control?",
        "Consult a proven mentor, book, or grounded tradition before improvising." to "Which core value is guiding my current choices?",
        "Make one conscious choice that aligns directly with your deeper values." to "Am I choosing from harmony and mutual respect, or convenience?",
        "Focus entirely on one single objective today and eliminate minor distractions." to "Where is disciplined focus needed most in my life right now?",
        "Respond with calm gentleness where you would normally feel reactive." to "How can quiet patience accomplish more than force today?",
        "Take a walk alone or turn off your phone for an hour tonight to reflect." to "What truth becomes clear only when everything else goes quiet?",
        "Accept today's unexpected shifts with curiosity rather than resistance." to "What lesson is this recurring cycle inviting me to finally understand?",
        "Be completely honest and fair in one difficult conversation or financial matter." to "Am I looking at this situation with objective clarity and self-accountability?",
        "Step back from pushing an outcome and view the problem from the opposite angle." to "What happens if I stop trying to control this and simply observe?",
        "Clear out one physical, digital, or emotional thing you have outgrown." to "What chapter am I ready to peacefully close so something new can begin?",
        "Practice moderation in your speech, spending, and energy expenditure today." to "Where is balance needed between what I give and what I keep for myself?",
        "Notice a compulsive habit today without judgment, and choose one conscious pause." to "What belief or attachment is keeping me feeling stuck or restricted?",
        "Embrace a sudden change as clearing the way for a more honest foundation." to "What outdated assumption is ready to be completely dismantled?",
        "Do one hopeful, generous act that restores your sense of peace and optimism." to "What gives me quiet faith when things feel uncertain?",
        "Pay close attention to your gut feelings; delay signing until clarity arrives." to "What subconscious fear might be clouding my perception right now?",
        "Celebrate a small win openly and share your warmth with someone nearby." to "Where can I bring more honest joy and lightness into my day?",
        "Forgive yourself for a past misstep and answer the calling to start fresh." to "What is my higher self asking me to step up and claim?",
        "Acknowledge a completed cycle or project with genuine gratitude today." to "How has this past journey shaped the person I am today?",
    )

    majorArcana.forEachIndexed { index, data ->
        val guidance = majorActions.getOrElse(index) {
            "Act with conscious clarity today." to "What lesson is present for me today?"
        }
        add(TarotCard(
            id = "major_$index",
            name = data.first,
            type = TarotType.MAJOR,
            suit = null,
            number = index,
            shortMeaning = data.second.split(",").first(),
            detailedMeaning = data.second,
            reverseMeaning = data.third,
            howToUseToday = guidance.first,
            questionToSitWith = guidance.second,
        ))
    }

    // ═══════════════════════════════════════════════════════════
    //  2. MINOR ARCANA (56 Elemental Cards)
    // ═══════════════════════════════════════════════════════════

    // ── SUIT OF WANDS (Fire: Passion, Willpower, Vision) ──
    val wandsData = listOf(
        Pair("Inspiration, creative spark, new passion, and bold courage.", "Creative delays, lack of spark, hesitation, or misdirected enthusiasm."),
        Pair("Future planning, expanding horizons, strategic decisions, and world discovery.", "Fear of the unknown, hesitation to act, lack of foresight, or playing small."),
        Pair("Foresight, expansion, enterprise, and waiting for ships to return with rewards.", "Delays in return, obstacles to growth, missed opportunities, or frustration."),
        Pair("Joyful celebration, homecoming, community harmony, and milestone completion.", "Domestic tension, canceled celebrations, transition turbulence, or feeling unwelcome."),
        Pair("Competition, creative friction, conflicting ambitions, and dynamic sparring.", "Avoiding conflict, harmony restored, resolution of disputes, or intense hostility."),
        Pair("Public triumph, victory, recognition, acclaim, and justified self-confidence.", "Ego downfall, lack of recognition, private fall from grace, or imposter syndrome."),
        Pair("Standing your ground, defending your integrity, resilience, and unwavering conviction.", "Overwhelmed by opposition, giving up, compromised principles, or defensive burnout."),
        Pair("Swift momentum, rapid alignment, sudden news, fast travel, and direct acceleration.", "Delays, frustrating halts, scattered energy, miscommunication, or acting too fast."),
        Pair("Resilience, last stand, grit, protective boundaries, and nearing the finish line.", "Exhaustion, defensive paranoia, dropping your shield, or chronic fatigue."),
        Pair("Heavy burden, carrying excessive responsibility, duty overload, and burnout.", "Releasing burdens, delegating, collapse under pressure, or carrying what is not yours."),
        Pair("Enthusiastic messenger, creative exploration, fresh ideas, and playful spirit.", "Restless energy, unreliability, childish outbursts, or lack of commitment."),
        Pair("Passionate action, bold adventure, daring initiative, and charismatic drive.", "Recklessness, hot temper, scattered impulsiveness, or burning out too quickly."),
        Pair("Vibrant confidence, magnetic warmth, fierce independence, and creative sovereignty.", "Jealousy, insecurity, demanding control, or fiery temper."),
        Pair("Visionary leadership, entrepreneurial mastery, inspiring authority, and creative honor.", "Autocratic tyranny, unrealistic demands, impulsive aggression, or arrogance.")
    )

    // ── SUIT OF CUPS (Water: Emotion, Intuition, Connection) ──
    val cupsData = listOf(
        Pair("New love, emotional overflow, intuitive awakening, and compassionate blessing.", "Emotional blockage, repressed feelings, heartbreak, or feeling drained."),
        Pair("Soul partnership, mutual attraction, emotional harmony, and unified connection.", "Misalignment, relational tension, codependency, or broken trust."),
        Pair("Friendship, joyful sisterhood, celebration, collaboration, and community abundance.", "Gossip, third-party interference, isolation, or overindulgence."),
        Pair("Contemplation, apathy, meditation, introspection, and noticing missed blessings.", "Awakening from withdrawal, seizing new opportunities, and renewed interest."),
        Pair("Grief, emotional sorrow, focusing on spilled cups, and mourning what was lost.", "Emotional healing, acceptance, forgiving the past, and seeing the remaining cups."),
        Pair("Nostalgia, childhood innocence, reunion, sweet memories, and pure kindness.", "Stuck in the past, childishness, rose-tinted illusions, or releasing old baggage."),
        Pair("Multitude of choices, fantasy, illusion, daydreaming, and creative possibilities.", "Clarity of vision, dispelling illusions, reality check, and decisive commitment."),
        Pair("Walking away, seeking higher truth, leaving the familiar behind, and sacred pilgrimage.", "Fear of leaving, wandering aimlessly, stagnation, or clinging to what no longer serves."),
        Pair("Emotional contentment, wish fulfillment, sensual satisfaction, and gratitude.", "Smugness, superficial happiness, unfulfilled desires, or over-indulgence."),
        Pair("Divine love, family harmony, emotional peace, lasting joy, and sacred home.", "Broken harmony, family conflict, domestic strain, or shattered ideals."),
        Pair("Intuitive whisper, poetic message, creative inspiration, and gentle curiosity.", "Emotional immaturity, creative blocks, hypersensitivity, or neglected intuition."),
        Pair("Romantic pursuit, poetic charm, following the heart's calling, and heartfelt invitation.", "Moodiness, unrealistic romanticism, manipulation, or broken promises."),
        Pair("Deep empathy, psychic intuition, compassionate grace, and emotional security.", "Emotional codependency, martyrdom, overwhelming mood swings, or emotional burnout."),
        Pair("Emotional balance, wise diplomacy, compassionate calm, and mastery of the heart.", "Emotional volatility, cold manipulation, mood swings, or ungrounded turmoil.")
    )

    // ── SUIT OF SWORDS (Air: Truth, Intellect, Clarity) ──
    val swordsData = listOf(
        Pair("Mental breakthrough, sharp truth, intellectual clarity, and cutting through illusion.", "Confusion, distorted perception, harsh cruelty, or intellectual arrogance."),
        Pair("Stalemate, difficult choice, weighing opposites, and protective detachment.", "Indecision paralysis, truth revealed, emotional overwhelm, or broken deadlock."),
        Pair("Heartbreak, emotional grief, painful truth, sorrow, and necessary release.", "Healing, forgiveness, releasing pain, and moving through the storm."),
        Pair("Rest, sacred retreat, sanctuary, mental restoration, and quiet recuperation.", "Restlessness, exhaustion, forced burnout, or emerging from isolation."),
        Pair("Hollow victory, prideful conflict, deceitful competition, and winning at too high a cost.", "Reconciliation, moving past conflict, letting go of pride, or cutting losses."),
        Pair("Transition to calmer waters, leaving distress behind, recovery, and journey.", "Emotional baggage carried forward, turbulent crossing, or resisting healing."),
        Pair("Tactical strategy, stealth, self-reliance, clever ingenuity, and acting discreetly.", "Secrets exposed, imposter syndrome, confessing truth, or self-deception."),
        Pair("Trapped by limiting beliefs, mental prison, perceived helplessness, and anxiety.", "Opening eyes to freedom, breaking mental chains, and stepping into empowerment."),
        Pair("Nightmare, insomnia, mental anguish, obsessive worry, and despair in the dark.", "Reaching for help, dawn after night, dispelling irrational dread, and recovery."),
        Pair("Painful rock bottom, unavoidable ending, absolute release, and the dawn arriving.", "Rising from ruins, surviving the worst, slow recovery, or resisting the finish."),
        Pair("Inquisitive mind, thirst for truth, mental sharpness, and watchful communication.", "Deceitful talk, defensive paranoia, sharp gossip, or scatterbrained thoughts."),
        Pair("Swift intellect, relentless drive, ambitious action, and fierce truth-telling.", "Reckless speed, abrasive cruelty, impulsive thoughtlessness, or arguing blindly."),
        Pair("Unbiased truth, sharp discernment, clear boundaries, and fierce intellectual independence.", "Cold bitterness, hyper-critical judgment, emotional aloofness, or cruel sarcasm."),
        Pair("Intellectual authority, judicial clarity, executive truth, and strategic brilliance.", "Tyrannical intellect, manipulation, cold calculation, or rigid dogmatism.")
    )

    // ── SUIT OF PENTACLES (Earth: Material Abundance, Work, Physical Realm) ──
    val pentaclesData = listOf(
        Pair("Financial opportunity, material abundance, solid foundation, and grounded prosperity.", "Missed financial chance, poor investment, lack of planning, or scarcity mindset."),
        Pair("Adaptability, balancing priorities, financial flow, agility, and dynamic juggling.", "Overwhelmed balance, dropped priorities, financial disarray, or poor management."),
        Pair("Master craftsmanship, creative collaboration, building excellence, and teamwork.", "Lack of teamwork, poor workmanship, unappreciated effort, or solo struggle."),
        Pair("Material security, conservative savings, healthy boundaries, and financial stability.", "Greed, hoarding, fear of loss, scarcity mindset, or stubborn clinging."),
        Pair("Hardship, material lack, feeling left in the cold, and seeking sanctuary.", "Recovery from loss, spiritual shelter found, financial relief, and returning warmth."),
        Pair("Generosity, equitable sharing, charity, balanced reciprocity, and mutual aid.", "Strings attached, power imbalance, unpaid debts, or one-sided charity."),
        Pair("Long-term harvest, patient growth, evaluating progress, and sustainable reward.", "Impatience, lack of long-term reward, wasted effort, or poor returns."),
        Pair("Diligence, apprenticeship, technical mastery, craftsmanship, and dedicated focus.", "Lack of ambition, shortcuts, burnout from repetitive work, or poor quality."),
        Pair("Self-reliance, material refinement, luxury, independent fruit of your labors, and grace.", "Superficial status, over-spending, loneliness at the top, or material traps."),
        Pair("Generational legacy, ancestral wealth, lasting family security, and holistic prosperity.", "Family disputes over wealth, financial ruin, loss of legacy, or broken tradition."),
        Pair("Practical ambition, grounded study, financial news, and manifest potential.", "Lack of follow-through, missed financial lessons, laziness, or bad money news."),
        Pair("Steadfast reliability, methodical routine, dedicated work, and unwavering persistence.", "Stubborn inflexibility, boring stagnation, laziness, or working without soul."),
        Pair("Nurturing abundance, financial security, down-to-earth luxury, and domestic warmth.", "Financial imbalance, over-indulgence, neglect of responsibilities, or smothering."),
        Pair("Enterprise mastery, financial abundance, worldly authority, security, and provider.", "Greed, financial corruption, material arrogance, or stubborn authoritarianism.")
    )

    val minorActions: Map<Pair<TarotSuit, Int>, Pair<String, String>> = mapOf(
        // ── Wands ──
        (TarotSuit.WANDS to 1) to ("Channel fresh creative energy into one bold beginning." to "What idea genuinely lights me up right now?"),
        (TarotSuit.WANDS to 2) to ("Plan your next move with a long-term perspective." to "Where is fear of the unknown keeping me too small?"),
        (TarotSuit.WANDS to 3) to ("Keep momentum steady while waiting for recent efforts to mature." to "What signs of progress can I celebrate today?"),
        (TarotSuit.WANDS to 4) to ("Celebrate harmony at home or with close friends tonight." to "Who creates a sense of safe belonging for me?"),
        (TarotSuit.WANDS to 5) to ("Pick your battles carefully and stay grounded in disputes." to "Is this conflict worth my energy or better walked away from?"),
        (TarotSuit.WANDS to 6) to ("Acknowledge your progress with healthy confidence." to "Can I receive genuine recognition without defensiveness?"),
        (TarotSuit.WANDS to 7) to ("Stand up calmly for your boundaries without aggression." to "What core principle is non-negotiable for me today?"),
        (TarotSuit.WANDS to 8) to ("Act swiftly on clear news and clear out lingering messages." to "Where is prompt action needed to clear the path?"),
        (TarotSuit.WANDS to 9) to ("Draw on your quiet resilience; you are closer than you feel." to "How can I protect my energy while finishing this stretch?"),
        (TarotSuit.WANDS to 10) to ("Delegate or drop one unnecessary responsibility today." to "What heavy expectation am I carrying that isn't mine?"),
        (TarotSuit.WANDS to 11) to ("Explore a playful new curiosity with an open mind." to "What would I try if I wasn't worried about looking clumsy?"),
        (TarotSuit.WANDS to 12) to ("Direct your drive toward one tangible target without rushing." to "Is my enthusiasm focused, or scattered across too much?"),
        (TarotSuit.WANDS to 13) to ("Lead with vibrant warmth and unapologetic self-trust." to "How can I radiate confidence without seeking external approval?"),
        (TarotSuit.WANDS to 14) to ("Take decisive, visionary responsibility for your path." to "What does principled leadership look like in my daily routine?"),

        // ── Cups ──
        (TarotSuit.CUPS to 1) to ("Open your heart to fresh compassion and emotional renewal." to "Where can I bring more tenderness to myself or others?"),
        (TarotSuit.CUPS to 2) to ("Share an honest, vulnerable conversation with someone you trust." to "Where is mutual understanding ready to deepen?"),
        (TarotSuit.CUPS to 3) to ("Gather, laugh, or connect with community and friends." to "How can I share joy with the people in my circle today?"),
        (TarotSuit.CUPS to 4) to ("Notice the quiet gifts right in front of you that you've overlooked." to "What blessing am I ignoring while focusing on what's missing?"),
        (TarotSuit.CUPS to 5) to ("Acknowledge feelings of loss, then turn toward what remains." to "What remaining goodness is waiting for my attention?"),
        (TarotSuit.CUPS to 6) to ("Reconnect with a sweet memory or an old friend who feels like home." to "What childhood innocence or joy is ready to return?"),
        (TarotSuit.CUPS to 7) to ("Ground your daydreams in one real, practical choice." to "Which option actually aligns with my reality, not just fantasy?"),
        (TarotSuit.CUPS to 8) to ("Walk away with dignity from what has served its time." to "What am I continuing to hold onto simply out of familiarity?"),
        (TarotSuit.CUPS to 9) to ("Allow yourself to savor a moment of genuine satisfaction." to "What quiet wish has already come true in my life?"),
        (TarotSuit.CUPS to 10) to ("Cherish the simple peace of home, family, or lasting bonds." to "Where do I feel deeply anchored and emotionally secure?"),
        (TarotSuit.CUPS to 11) to ("Listen closely to an intuitive whisper or gentle prompt." to "What is my heart quietly trying to tell me today?"),
        (TarotSuit.CUPS to 12) to ("Follow an authentic romantic or creative impulse." to "How can I express what I truly feel without pretense?"),
        (TarotSuit.CUPS to 13) to ("Honor your deep empathy while keeping healthy emotional bounds." to "Am I holding emotional space for others at my own expense?"),
        (TarotSuit.CUPS to 14) to ("Respond to emotional turbulence with steady, compassionate calm." to "How can I anchor peace in the room when others feel ungrounded?"),

        // ── Swords ──
        (TarotSuit.SWORDS to 1) to ("Cut through confusion with one clear, decisive truth." to "What fact am I avoiding that would set me free if faced?"),
        (TarotSuit.SWORDS to 2) to ("Weigh opposing views calmly, then break indecision." to "What am I afraid of deciding right now?"),
        (TarotSuit.SWORDS to 3) to ("Give yourself permission to grieve and begin healing." to "How can I treat my tender spots with gentle care today?"),
        (TarotSuit.SWORDS to 4) to ("Step back into mental stillness and protect quiet rest." to "Where is stepping back the most constructive thing to do?"),
        (TarotSuit.SWORDS to 5) to ("Walk away from petty arguments; winning an ego battle costs too much." to "Would I rather be right, or would I rather have peace?"),
        (TarotSuit.SWORDS to 6) to ("Trust that calmer waters lie ahead as you transition." to "What emotional baggage can I leave behind on this crossing?"),
        (TarotSuit.SWORDS to 7) to ("Act with discretion and keep your plans private for now." to "Where do I need to be more strategic and observant?"),
        (TarotSuit.SWORDS to 8) to ("Recognize that the mental walls keeping you trapped are self-made." to "What limiting story about myself am I ready to stop believing?"),
        (TarotSuit.SWORDS to 9) to ("Turn on the light: discuss anxious worries with someone grounded." to "Is this dread based on actual facts or night-time fear?"),
        (TarotSuit.SWORDS to 10) to ("Accept that a difficult phase is over; dawn is arriving." to "What ending can I finally surrender to so new life can grow?"),
        (TarotSuit.SWORDS to 11) to ("Ask thoughtful questions and observe without jumping to conclusions." to "What can I learn by simply watching and listening today?"),
        (TarotSuit.SWORDS to 12) to ("Speak up clearly and courageously for what is true." to "Am I being direct, or am I letting frustration make me sharp?"),
        (TarotSuit.SWORDS to 13) to ("Discern facts from feelings with fair, clear boundaries." to "Where is clean honesty needed without unnecessary harshness?"),
        (TarotSuit.SWORDS to 14) to ("Make a principled decision based on logic, ethics, and clarity." to "What is the most fair and objective path forward here?"),

        // ── Pentacles ──
        (TarotSuit.PENTACLES to 1) to ("Take a practical step toward financial or physical well-being." to "What realistic seed can I plant today for long-term security?"),
        (TarotSuit.PENTACLES to 2) to ("Stay adaptable with priorities; keep your daily schedule flexible." to "Which balls in the air need to be caught, and which can pause?"),
        (TarotSuit.PENTACLES to 3) to ("Work collaboratively and respect the skills of teammates." to "How does pooled craftsmanship elevate what I build today?"),
        (TarotSuit.PENTACLES to 4) to ("Hold healthy financial boundaries without falling into scarcity fear." to "Am I saving out of wisdom, or clinging out of fear?"),
        (TarotSuit.PENTACLES to 5) to ("Reach out for support if you need it; you are not alone." to "Where is shelter or warmth available that I haven't asked for?"),
        (TarotSuit.PENTACLES to 6) to ("Give or receive help with grace, fairness, and mutual dignity." to "How can I practice generous reciprocity in my interactions?"),
        (TarotSuit.PENTACLES to 7) to ("Evaluate your progress with patience; real growth takes time." to "Can I trust the slow, quiet harvest of my daily efforts?"),
        (TarotSuit.PENTACLES to 8) to ("Dedicate focused craftsmanship to your work without cutting corners." to "Where does disciplined daily practice bring quiet mastery?"),
        (TarotSuit.PENTACLES to 9) to ("Enjoy the self-reliant fruits of your honest labor in comfort." to "What independence have I built that deserves quiet appreciation?"),
        (TarotSuit.PENTACLES to 10) to ("Invest in lasting family foundations and long-term security." to "What legacy of stability and care am I contributing to?"),
        (TarotSuit.PENTACLES to 11) to ("Study a new practical skill or review your personal accounts." to "What useful lesson is waiting for me in the physical realm?"),
        (TarotSuit.PENTACLES to 12) to ("Show up reliably and complete the methodical tasks on your desk." to "Where does steady persistence beat fast shortcuts today?"),
        (TarotSuit.PENTACLES to 13) to ("Create a grounded, comfortable, and nurturing physical space." to "How can I care for my physical body with simple luxury today?"),
        (TarotSuit.PENTACLES to 14) to ("Manage resources with generous authority and reliable stewardship." to "Where can my stability provide a foundation for others to thrive?")
    )

    val minorSuits = listOf(
        Triple(TarotSuit.WANDS, "Wands", wandsData),
        Triple(TarotSuit.CUPS, "Cups", cupsData),
        Triple(TarotSuit.SWORDS, "Swords", swordsData),
        Triple(TarotSuit.PENTACLES, "Pentacles", pentaclesData)
    )

    val courtTitles = listOf("Page", "Knight", "Queen", "King")

    minorSuits.forEach { (suit, suitName, suitList) ->
        suitList.forEachIndexed { idx, (upright, reversed) ->
            val num = idx + 1
            val cardName = when (num) {
                1 -> "Ace of $suitName"
                11 -> "${courtTitles[0]} of $suitName"
                12 -> "${courtTitles[1]} of $suitName"
                13 -> "${courtTitles[2]} of $suitName"
                14 -> "${courtTitles[3]} of $suitName"
                else -> "$num of $suitName"
            }

            val guidance = minorActions[suit to num] ?: (
                "Act with mindful care in this area today." to "What is this moment calling for?"
            )

            add(TarotCard(
                id = "${suit.name.lowercase()}_$num",
                name = cardName,
                type = TarotType.MINOR,
                suit = suit,
                number = num,
                shortMeaning = upright.split(",").first(),
                detailedMeaning = upright,
                reverseMeaning = reversed,
                howToUseToday = guidance.first,
                questionToSitWith = guidance.second,
            ))
        }
    }
}
