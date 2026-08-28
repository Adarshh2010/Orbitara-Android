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
    val reverseMeaning: String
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

    majorArcana.forEachIndexed { index, data ->
        add(TarotCard(
            id = "major_$index",
            name = data.first,
            type = TarotType.MAJOR,
            suit = null,
            number = index,
            shortMeaning = data.second.split(",").first(),
            detailedMeaning = data.second,
            reverseMeaning = data.third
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

            add(TarotCard(
                id = "${suit.name.lowercase()}_$num",
                name = cardName,
                type = TarotType.MINOR,
                suit = suit,
                number = num,
                shortMeaning = upright.split(",").first(),
                detailedMeaning = upright,
                reverseMeaning = reversed
            ))
        }
    }
}
