package com.orbitara.astrology.data

/**
 * Pre-generated 3-paragraph readings for all 78 classical Rider-Waite-Smith Tarot cards.
 *
 * Each reading is structured as:
 *   §1 — The Archetypal Mirror: universal symbolism and core essence.
 *   §2 — Present Manifestation: how this energy is operating right now.
 *   §3 — Sacred Counsel: grounding advice and contemplative wisdom.
 *
 * These readings are intentionally timeless — they describe the card's archetypal
 * meaning rather than claiming to channel specific personal data. This eliminates
 * network latency and avoids synthetic "personalization" claims.
 */
object TarotReadingsDatabase {

    /**
     * Returns the full 3-paragraph reading for the given card ID.
     * Falls back to the card's [TarotCard.detailedMeaning] if the ID is unrecognized.
     */
    fun getReading(cardId: String): String =
        readings[cardId] ?: FULL_TAROT_DECK.firstOrNull { it.id == cardId }?.detailedMeaning ?: ""

    /**
     * Returns a contextual reading for a 3-card spread position.
     * [position] should be "past", "present", or "future".
     */
    fun getSpreadReading(cardId: String, position: String): String {
        val base = getReading(cardId)
        val positionIntro = when (position.lowercase()) {
            "past" -> "In the position of the Past, this card illuminates the forces that shaped your path to this moment.\n\n"
            "present" -> "In the position of the Present, this card reveals the energies actively surrounding you now.\n\n"
            "future" -> "In the position of the Future, this card shows the currents gathering on the horizon ahead.\n\n"
            else -> ""
        }
        return positionIntro + base
    }

    // ═══════════════════════════════════════════════════════════════════
    //  COMPLETE 78-CARD READING DATABASE
    // ═══════════════════════════════════════════════════════════════════

    private val readings: Map<String, String> = mapOf(

        // ─────────────────────────────────────────────────────────────
        //  MAJOR ARCANA (22 Cards)
        // ─────────────────────────────────────────────────────────────

        "major_0" to """The Fool stands at the edge of the precipice, eyes lifted toward the sky rather than fixed on the ground below. This is the archetype of pure potential — the moment before the first step, when every road is still possible and the universe holds its breath in anticipation. In the Rider-Waite tradition, the white rose in the Fool's hand symbolizes innocence untouched by cynicism, while the small dog at their heels represents the instinctual wisdom that follows even when the rational mind cannot yet see the path.

Right now, this card suggests you are standing at a genuine threshold. Something in your life — a relationship, a creative impulse, a career direction — is asking you to step forward without a guaranteed outcome. You may feel the pull of excitement mixed with a tremor of fear, and that is exactly right. The Fool does not appear when the territory is mapped and safe; it appears when the soul is ready to expand beyond what it already knows. Trust the restlessness you feel — it is not recklessness but readiness.

Let yourself begin. Not with a grand declaration, but with a single honest step in the direction that makes your chest feel lighter. Release the need to know how the story ends before you start writing it. The Fool's deepest teaching is that the willingness to be a beginner is itself a form of mastery. Carry what you need, leave what weighs you down, and remember: the cliff is only terrifying from the edge. Once you leap, it becomes a horizon.""",

        "major_1" to """The Magician stands before an altar bearing the four elemental tools — Wand, Cup, Sword, and Pentacle — while one hand points toward heaven and the other toward the earth. This is the archetype of conscious manifestation: the moment when inspiration descends and meets skillful action. The lemniscate (infinity symbol) above the Magician's head reminds us that true creative power is not a finite resource but an inexhaustible current we learn to channel.

In your present circumstances, the Magician signals that you have everything you need to create something real. The tools are already on your table — the passion (Wands), the emotional clarity (Cups), the intellectual framework (Swords), and the practical means (Pentacles). What has been missing is not another resource but the deliberate decision to combine them. If you have been waiting for permission or a sign, this card is that sign. You are more prepared than you think, and the gap between your vision and your reality is smaller than it appears.

Focus your intention with absolute clarity. Name exactly what you want to create, then act with precision and follow-through. The Magician is not a dreamer — the Magician is a doer who dreams with open eyes. Eliminate distractions, consolidate your energy, and direct it like a beam of light through a lens. What you focus on now will multiply. Choose wisely, act decisively, and watch how quickly the universe rearranges itself around a clear intention.""",

        "major_2" to """The High Priestess sits between two pillars — one black (Boaz), one white (Jachin) — guarding the threshold to the inner temple. Behind her hangs a veil embroidered with pomegranates and palms, concealing the deeper mysteries that can only be accessed through stillness and receptivity. She holds the scroll of the Torah partially hidden in her robes, symbolizing knowledge that reveals itself gradually to those patient enough to listen below the noise.

In your present circumstances, this card asks you to trust what you cannot yet prove. There is a knowing rising within you — quiet, persistent, wordless — and it is more reliable than any external advice you could seek right now. If you have been gathering opinions and data but still feel uncertain, it is because the answer you need does not live in facts. It lives in the silence between your thoughts. Pay attention to your dreams, your body's subtle signals, and the thoughts that arrive when you are not trying to think.

Resist the urge to force clarity through action. The High Priestess teaches that some truths only emerge in the pause between effort and surrender. Sit with the unknown a little longer. Let the question deepen before you demand an answer. When the veil parts — and it will — you will not merely understand the situation; you will understand yourself within it. Wisdom does not announce itself loudly. It whispers, and the only way to hear it is to become very, very still.""",

        "major_3" to """The Empress reclines in a lush garden overflowing with wheat, roses, and flowing water. A crown of twelve stars rests upon her head — one for each sign of the zodiac — and her scepter bears the orb of earthly dominion. She is the archetype of creative abundance: the mother, the artist, the gardener who knows that every living thing grows in its own time and that beauty is not a luxury but a necessity.

Right now, this card signals a period of natural growth and fertile creation. Something you have planted — an idea, a relationship, a project — is beginning to take root and push toward the light. Your role is not to force the bloom but to tend the soil: nourish the conditions, protect the tender growth, and trust the organic intelligence of the process. The Empress does not rush harvest. She waters, she watches, and she celebrates each small green shoot as evidence of the miracle already underway.

Surround yourself with beauty and comfort. This is not indulgence — it is fuel. The Empress reminds us that creativity flows most freely through a body that is rested, a heart that is full, and a life that is rich in sensory pleasure. Cook something nourishing, walk somewhere beautiful, touch something real. Let the world in through your senses, and what you create from that fullness will carry the unmistakable warmth of something made with genuine love.""",

        "major_4" to """The Emperor sits upon a stone throne carved with the heads of rams — the symbol of Aries, the initiator. Mountains rise behind him, solid and immovable, and he holds the ankh of life in one hand and the orb of dominion in the other. He represents the archetype of structure, authority, and protective discipline: the force that builds kingdoms not through conquest alone but through the patient laying of stone upon stone.

In your present life, this card calls for clarity of command — not over others, but over yourself. Where have you allowed chaos to masquerade as freedom? Where has a lack of structure eroded something that matters to you? The Emperor appears when it is time to establish order, set boundaries, and take full responsibility for the shape of your world. He is not cold; he is clear. He does not dominate; he organizes. And in that organization, he creates the safety within which growth can happen.

Build something that will outlast your mood. Make a plan, keep your word, and hold yourself to the standards you would set for someone you respect deeply. The Emperor's gift is the understanding that true freedom is not the absence of structure — it is the presence of a structure you chose deliberately. Discipline today creates sovereignty tomorrow. Decide what you are building, draw the blueprint, and begin.""",

        "major_5" to """The Hierophant sits between the pillars of the sacred temple, wearing the triple crown of spiritual authority and raising two fingers in the sign of benediction. Two acolytes kneel before him, representing the transmission of wisdom from teacher to student, from tradition to seeker. He holds the keys that unlock not worldly power but spiritual understanding — the kind of knowledge that is passed hand to hand through lineage, ritual, and devoted practice.

This card appears in your reading at a moment when you may benefit from seeking guidance from someone who has walked the path before you. Not blind obedience to authority, but the humility to recognize that certain forms of wisdom cannot be self-taught. A mentor, a tradition, a course of study, or a community of practice may hold the next key you need. The Hierophant reminds us that reinventing every wheel is not independence — sometimes it is just stubbornness.

Consider what traditions, teachings, or practices have nourished you in the past, and whether it is time to return to them — or to find new ones. There is deep power in shared ritual, in sitting with others who seek the same truths. At the same time, remember that the greatest Hierophants always pointed beyond themselves to the direct experience of the sacred. Take what resonates, leave what constrains, and build your own relationship with the eternal while honoring the lineage that made it possible.""",

        "major_6" to """The Lovers stand beneath the angel Raphael, whose name means "Healer of God." Behind them, the Tree of Knowledge and the Tree of Life frame the choice that defines every human heart: the choice between what is easy and what is true, between desire and devotion, between the self we project and the self we are. This is not merely a card of romance — it is the archetype of alignment, of choosing to bring your inner values into harmony with your outer actions.

In your current situation, a significant choice is presenting itself — one that cannot be made by logic alone. This decision involves your values, your heart, and your sense of who you are becoming. It may involve another person, but even if it does, the deepest question is not "Do I choose them?" but "Do I choose the version of myself that this path asks me to become?" The Lovers card asks for radical honesty: not what looks good, not what feels safe, but what is true.

Choose from your center, not from your fear. When you feel the pull in two directions, the answer usually lives in the direction that requires more courage and more vulnerability. The Lovers remind us that every authentic relationship — with a person, a calling, or a path — begins with the willingness to be fully seen. Let yourself be known. The connection that follows genuine honesty is the only kind worth building a life around.""",

        "major_7" to """The Chariot surges forward, drawn by two sphinxes — one black, one white — representing the opposing forces that the Charioteer must harness and direct through sheer force of will. There are no reins; control comes from the driver's inner alignment, not from external constraint. The canopy of stars above and the city walls behind signify that the Charioteer has already mastered the inner world and now rides forth to meet the outer one.

Right now, this card tells you it is time to move — not tentatively, not with half-measures, but with the full force of your focused intention. You have deliberated long enough. The obstacles in your way are real, but they are not larger than your determination. The Chariot does not promise an easy road; it promises that you have what it takes to navigate it. The key is disciplined willpower: not anger, not aggression, but the calm, relentless forward motion of someone who knows exactly where they are going.

Commit to your direction and refuse to be pulled apart by competing impulses. Hold the tension between what you want and what you fear, and let that tension propel you rather than paralyze you. Victory belongs to the one who moves with clarity, who channels both shadow and light into a single trajectory. You are not a passenger in your life — you are the driver. Take the reins of your will and ride.""",

        "major_8" to """Strength depicts a woman gently closing the jaws of a lion, not through force but through patience, compassion, and the quiet authority of an open heart. The lemniscate floats above her head — the same infinity symbol worn by the Magician — reminding us that true power is not finite and aggressive but infinite and tender. The lion does not fight her because she does not fight the lion. She meets its wildness with unwavering gentleness, and in doing so, transforms it.

In your present life, this card speaks to a situation that requires you to lead with grace rather than force. Something wild is present — an intense emotion, a challenging personality, a circumstance that triggers your most primal reactions. The instinct may be to fight, flee, or control. Strength asks you instead to stand still, breathe deeply, and respond from the calm center of your being. You are stronger than you think, and that strength shows itself most clearly when you refuse to be reactive.

Meet what is difficult with compassion — including your own difficulty. The lion within you is not your enemy; it is your vitality, your passion, your raw life force. It does not need to be conquered; it needs to be loved into cooperation. When you stop resisting your own nature and start working with it, you discover a power that no external circumstance can take from you. Be gentle with yourself. Be patient with the process. The breakthrough you seek will come through softness, not severity.""",

        "major_9" to """The Hermit stands alone on a mountain peak, holding a lantern containing a six-pointed star — the Seal of Solomon, symbol of integrated wisdom. His grey cloak signifies invisibility to the worldly eye, and his staff represents the authority earned through solitary practice rather than institutional power. He has climbed above the noise, not to escape the world but to see it clearly.

This card appears when your soul is asking for solitude — not loneliness, but the deliberate, nourishing silence in which deeper understanding can crystallize. You may feel pulled away from social obligations, less interested in small talk, more drawn to reflection, journaling, long walks, or quiet contemplation. Honor that pull. It is not antisocial; it is evolutionary. Something inside you is recalibrating, and it needs space and stillness to complete its work.

Withdraw from the noise long enough to hear your own voice again. Not the voice that reacts, performs, or people-pleases, but the deeper voice that knows what matters and what does not. The Hermit's lantern does not illuminate the whole mountain — only the next step. That is enough. Trust the wisdom that comes through patience and introspection. When you return to the world — and you will — you will carry a light that others recognize, not because you announce it, but because it shines quietly from within.""",

        "major_10" to """The Wheel of Fortune turns eternally, carrying figures upward and downward in an endless cycle of rise and fall. At the four corners sit the fixed signs of the zodiac — the angel (Aquarius), the eagle (Scorpio), the lion (Leo), and the bull (Taurus) — representing the stable truths that endure while everything else changes. At the center of the wheel sits the sphinx of equilibrium, the consciousness that observes the turning without being turned.

In your life right now, the Wheel signals that a significant shift is underway. Circumstances are changing — perhaps suddenly, perhaps in ways you did not initiate — and the landscape of your life is rearranging itself. If you have been in a difficult period, the Wheel brings the promise that it is turning toward something better. If you have been comfortable, it gently reminds you that all seasons pass. This is not punishment or reward; it is the natural rhythm of existence.

Find your center. The Wheel teaches that the only place of true stability is the still point at the hub — the awareness that watches life change without losing itself in the change. You cannot control the turn of the Wheel, but you can control where you stand in relation to it. Practice equanimity. Meet good fortune with gratitude rather than grasping, and meet difficulty with resilience rather than despair. What is turning now is turning for you, even if you cannot yet see how.""",

        "major_11" to """Justice sits upon her throne, holding the upright sword of truth in her right hand and the balanced scales in her left. Her gaze is direct, impartial, and unwavering. She wears no blindfold — unlike the secular figure of Justice, the Tarot's Justice sees everything and weighs it all. The purple veil behind her suggests that true justice operates at a level deeper than human law: it is the cosmic principle of cause and effect, the understanding that every action carries consequences that eventually find their balance.

In your current situation, Justice asks you to look honestly at the equation of your life. What have you put in? What are you receiving? Where have you been generous, and where have you been careless? This card is not about punishment — it is about clarity. If a decision is pending, Justice says: choose the path that is fair, even if it is not the easiest. If a consequence is arriving, Justice says: accept it with dignity, learn from it, and trust that the scales are balancing something larger than you can see.

Act with integrity, even when no one is watching. Speak the truth, even when it is inconvenient. The sword of Justice is sharp, but it cuts cleanly — it separates what is real from what is pretended, what is earned from what is assumed. If you align yourself with honesty now, the outcomes that follow will be ones you can stand behind without regret. The universe has a long memory and a perfect sense of balance. Trust it.""",

        "major_12" to """The Hanged Man dangles upside down from the living wood of the World Tree, suspended by one foot with the other leg crossed behind the knee, forming a figure-four — the symbol of earthly completion seen from a reversed perspective. His face is serene, illuminated by a golden halo. He is not suffering; he is seeing. By willingly surrendering his normal orientation, he has gained access to a vision that the upright world cannot offer.

Right now, this card suggests that the situation you are trying to force or fix may need something radically different from more effort. It may need your surrender. Not giving up — surrendering is not the same as quitting. It is the deliberate release of your grip on how things "should" be, so that you can finally see how they actually are. Something that looks like a problem from your current angle may look entirely different if you are willing to hang in the discomfort of not-knowing long enough for a new perspective to emerge.

Let go of the timeline. Stop pushing. Allow yourself to dangle in the uncertainty without reaching for a premature conclusion. The Hanged Man's deepest gift is the realization that some of the most transformative moments in life come not from doing but from waiting — not from grasping but from releasing. The wisdom you need is on its way, but it can only arrive if you create the space for it by letting go of the answer you already decided was correct.""",

        "major_13" to """Death rides a white horse across a field where a king has already fallen and a bishop pleads for mercy. A child offers flowers to the approaching figure, and in the distance, the sun rises between two towers. This is not an ending — it is a threshold. Death in the Tarot represents the necessary decomposition of what has completed its cycle so that new life can emerge from the fertile ground of what was. The white rose on Death's banner is the same rose the Fool carries: innocence reborn through transformation.

In your life right now, something is ending — or needs to end — so that something truer can take its place. This may be a relationship pattern, a belief about yourself, a job, or an identity you have outgrown. The resistance you feel is natural. The ego clings to the familiar even when the familiar has become a cage. But look closely: the part of you that is afraid of this ending is not the part of you that is being reborn. The caterpillar does not become a butterfly by holding on to being a caterpillar.

Allow the old form to dissolve. Grieve it if you must — grief is the love we feel for what we are releasing — but do not let grief become an anchor. The sun is rising behind the towers. The new chapter cannot begin until you close this one with honesty and grace. What you are losing is smaller than what you are gaining, even though right now the loss feels enormous and the gain is still invisible. Trust the process. On the other side of this transformation is a version of you that could not exist without it.""",

        "major_14" to """Temperance stands with one foot on land and one in the flowing water, pouring liquid between two cups in a continuous, impossible stream. The path behind the angel leads to a distant golden crown on the horizon — the promise of integration for those who learn the art of balance. The triangle within the square on the angel's chest represents the spirit operating within the material world, the sacred within the ordinary, the eternal patience of forces that work slowly and perfectly.

Right now, this card asks you to find the middle way. Something in your life has been swinging between extremes — too much and too little, action and passivity, hope and despair — and Temperance appears to remind you that the healing does not live at either pole. It lives in the blend, in the careful mixing of opposites, in the patient work of bringing fire and water into a combination that neither element could achieve alone.

Practice moderation in all things, including moderation itself. Temperance is not bland neutrality — it is the alchemist's art of combining disparate elements into something golden. Be patient with processes that seem slow. Trust that the right ingredients are being mixed in the right proportions, even if you cannot see the final result yet. The path to your destination is not a sprint; it is a pilgrimage. Walk it with the steady, graceful rhythm of someone who knows they will arrive exactly when they are meant to.""",

        "major_15" to """The Devil sits enthroned above two chained figures — a man and a woman — whose chains hang so loosely they could remove them at any time. The inverted pentagram above the Devil's head represents spirit submerged beneath matter, consciousness enslaved by compulsion. Yet look again: the figures' tails bear flames and grapes, symbols of the life force and pleasure that exist even within the shadow. The Devil does not create chains; it reveals the chains we have created for ourselves.

In your present situation, this card shines a light on something that is binding you — a pattern, an attachment, a belief, or a relationship dynamic that feels necessary but is actually optional. It may be a habit you return to for comfort even though it costs you. It may be a fear that keeps you small. It may be a story you tell yourself about who you are that prevents you from becoming who you could be. The Devil's greatest trick is convincing you that you have no choice.

Name the chain. Say it out loud if you must. The moment you recognize that a pattern is a choice rather than a fate, its power over you begins to dissolve. You are not broken, addicted, or trapped — you are asleep to your own freedom, and the Devil has appeared in your reading specifically to wake you up. The exit door is not locked. It never was. You simply need to decide that you are done sitting in a cage you built for yourself, and stand up.""",

        "major_16" to """The Tower is struck by lightning, its crown blown off, and two figures fall through the burning air. This is the archetype of sudden, radical dismantling — the moment when a structure built on a false foundation is shattered by the force of truth. The lightning bolt is divine clarity, arriving not as punishment but as liberation. What falls was never solid. What remains after the fall is the bedrock upon which something authentic can finally be built.

In your life right now, something may be shaking — or about to shake — in a way that feels destructive. A belief may be crumbling, a relationship may be rupturing, a plan may be collapsing. The Tower does not appear to terrify you; it appears to free you. The structure that is falling was never going to hold. Better it falls now, while you still have the strength and the time to build something real in its place. The pain is not the point — the liberation is.

Let it fall. Do not try to prop up what the lightning has struck. The ego's first response to the Tower is to scramble, to patch, to deny. But the soul knows better. Somewhere beneath the shock, there is a part of you that is relieved — the part that always knew this tower was built on sand. Stand in the rubble, catch your breath, and look around. The sky above you is wider than you have ever seen it. That is not destruction. That is the view from freedom.""",

        "major_17" to """The Star kneels by the pool of the collective unconscious, pouring water from two jugs — one onto the earth to nourish the physical world, one into the pool to replenish the psychic realm. Above her, one large star and seven smaller ones shine with the steady light of hope restored after crisis. She is naked, having shed all pretense, all armor, all the false structures the Tower destroyed. What remains is essential, beautiful, and true.

After whatever storm you have weathered recently, this card arrives as a promise: renewal is not just possible; it is already underway. The Star does not promise that the pain never happened — it promises that the pain was not the end of the story. Something quiet and luminous is growing in you now, a new clarity, a new tenderness, a new willingness to trust life again. Let it grow. Do not rush it or question it. Just let it be.

Pour yourself into what matters. The Star's two streams remind us that healing happens when we give as generously as we receive — when we nourish both our inner world and the outer world that needs our gifts. You have survived something, and that survival has made you more compassionate, more real, more capable of genuine hope. Share that. The light you carry now is not just for you. It is the lantern the Hermit raised on the mountain — and it shines brightest when you hold it up for someone else who is still in the dark.""",

        "major_18" to """The Moon hangs low between two towers, illuminating a winding path that leads from a pool where a crayfish emerges into the unknown landscape beyond. A dog and a wolf howl at the moonlight — the tame and the wild, the civilized and the instinctual — both responding to the pull of forces they cannot name. This is the card of the subconscious, of dreams, of illusions that feel like reality and realities that feel like dreams.

In your present life, something is not quite as it appears. The Moon does not say you are being deceived — it says that the full truth has not yet surfaced, and that your perception is being filtered through fear, projection, or wishful thinking. Pay attention to the emotional undertow: anxiety you cannot explain, attraction that does not make logical sense, a vague feeling that something important is being hidden — not necessarily by someone else, but possibly by your own psyche.

Navigate by feel, not by sight. The Moon's path is winding, and the landmarks are unreliable. Trust your instincts over your interpretations. If something feels wrong, it probably is — even if you cannot articulate why. But also remember that the Moon distorts: not everything that frightens you in the dark is actually dangerous. Some of the shadows are your own, cast large by the strange light. Walk carefully, keep your senses open, and know that the sun is already approaching the horizon. Clarity will come with dawn.""",

        "major_19" to """The Sun blazes above a garden wall where a child rides a white horse with arms spread wide in unguarded joy. Sunflowers turn their faces toward the light, and the banner in the child's hand streams behind them in a warm breeze. This is the archetype of authentic happiness, vitality, and creative success — not the brittle optimism of someone who is avoiding pain, but the radiant confidence of someone who has passed through the night and found the morning.

Right now, this card is a resounding yes. Whatever you are hoping for, working toward, or asking about — the Sun says the energy is with you. Clarity is available, warmth is present, and the conditions are aligned for something genuinely good. If you have been feeling lost or uncertain, the Sun tells you that the fog is lifting. If you have been working hard without recognition, the Sun promises that your efforts are about to be seen and celebrated.

Celebrate openly. Let yourself feel joy without immediately bracing for the next difficulty. The Sun's teaching is deceptively simple: happiness is not naive; it is brave. It takes courage to be happy in a world that insists on cynicism. Shine without apology. Share your warmth generously. The Sun does not hoard its light — it gives to everything equally, and in doing so, makes everything grow. Be that generous with your own radiance today. You have earned it.""",

        "major_20" to """Judgement depicts the angel Gabriel blowing the trumpet of awakening while the dead rise from their coffins — not in fear but in wonder, their arms raised in the universal gesture of reception and praise. This is not the judgment of punishment; it is the judgment of recognition — the moment when you hear the call of your deepest purpose and answer it. The coffins are the old identities, the spent chapters, the versions of yourself you have outgrown. Rising from them is the self you were always becoming.

In your life right now, something is calling to you — a purpose, a vocation, a relationship, a truth you have been avoiding or postponing. Judgement says: the time for postponement is over. The trumpet is sounding, and it is sounding for you. This is not about being perfect or ready — it is about being willing. You do not have to have all the answers. You just have to stand up, raise your arms, and say: I hear you. I am ready.

Answer the call. Whatever it is that keeps returning to your mind, your dreams, your quiet moments — stop treating it as a someday fantasy and start treating it as a present-tense reality. The angel does not blow the trumpet for the people who are prepared; the angel blows the trumpet for the people who are brave enough to rise before they feel ready. You are being called to your next chapter. Do not keep the story waiting.""",

        "major_21" to """The World is framed by an oval laurel wreath — the symbol of completion and triumph — while a dancer floats within it, holding two wands that channel the energy of creation and reception in perfect balance. The four fixed signs of the zodiac occupy the corners, the same figures that appeared on the Wheel of Fortune, but now they are at rest. The cycle is complete. The journey that began with the Fool's first step has arrived at its destination — not an endpoint but a moment of wholeness from which a new spiral begins.

In your life, this card announces the arrival of a milestone: a completion, an integration, a moment when the pieces of a long journey finally come together. You may feel a deep sense of fulfillment, of having arrived somewhere you have been traveling toward for a long time. This is not the end — the World card is both the final card and the doorway back to the Fool — but it is the moment of pause where you can look back at everything you have learned, survived, and become, and feel the full weight of your accomplishment.

Celebrate your wholeness. You are not incomplete, broken, or missing a piece. Right now, in this moment, you are exactly the person your journey has made you. Honor that. And then, when you are ready, lift your eyes to the next horizon. The World does not ask you to stop — it asks you to recognize that you are already dancing, already whole, already free. The next adventure begins from this place of completion, and it will be even more expansive than the one that brought you here.""",

        // ─────────────────────────────────────────────────────────────
        //  MINOR ARCANA — WANDS (Fire)
        // ─────────────────────────────────────────────────────────────

        "wands_1" to """The Ace of Wands appears as a single living branch, held by a hand emerging from a cloud, bursting with green leaves and fiery potential. In the distance, a castle crowns a hill — the promise of what can be built from this single spark of inspiration. This is the seed of all creative fire: the moment when a new passion ignites, when an idea arrives with such force that it changes the temperature of your entire inner world.

Right now, something is sparking to life within you. A creative urge, a new direction, a passionate interest that feels urgent and alive. This is not a vague wish — the Ace of Wands carries the quality of genuine inspiration, the kind that makes you want to start immediately, to build, to express, to move. Pay attention to what excites you right now, because that excitement is not random. It is the universe offering you a torch.

Act on the inspiration while it is hot. The Ace does not promise that the fire will sustain itself without effort — it promises the ignition. What you do with the flame in the first hours and days determines whether it becomes a bonfire or a memory. Start the project, make the call, write the first page. The creative force wants to move through you, and the only thing it asks is that you give it a channel. Say yes to the spark.""",

        "wands_2" to """The Two of Wands shows a figure standing atop a castle wall, holding a small globe in one hand and a staff in the other, gazing out toward the distant sea. One wand is mounted behind them — representing what has already been established — while the globe represents the wider world that beckons. This is the moment between vision and venture, between having an idea and committing to its pursuit.

You stand at the edge of a decision. The foundation has been laid, the initial spark has been proven, and now the question is: do you stay within the walls of what you know, or do you step out into the vastness of what is possible? The Two of Wands does not appear when the choice is trivial. It appears when the stakes are real and the horizon is calling.

Plan boldly, then move. The globe in your hand is not a decoration — it is an invitation to think bigger than your current circumstances. Map out the journey, assess the resources, and then commit. The castle behind you will not disappear while you are gone, but the opportunity before you will not wait forever. Fortune favors the one who has the courage to cross the water.""",

        "wands_3" to """The Three of Wands depicts a merchant standing on a cliff, watching ships sail toward the horizon — vessels carrying goods to distant markets, investments returning with profit. The three wands planted firmly behind the figure represent the solid foundation from which expansion is possible. This is the card of foresight, enterprise, and the patient confidence of someone who has done the work and now watches it multiply.

In your life right now, seeds you planted earlier are beginning to show returns. Projects are gaining traction, relationships are deepening, and the trajectory you set in motion is carrying you forward. The Three of Wands does not demand frantic effort — it asks for watchful patience and strategic thinking about the next phase of growth.

Expand your vision. You have proven your concept; now it is time to scale it. Look beyond your immediate circle for allies, opportunities, and markets. The ships are sailing in your favor, and the winds of momentum are at your back. Think about where you want this enterprise to be in six months, a year, and begin positioning yourself accordingly. You have earned this expansion. Receive it with open arms.""",

        "wands_4" to """The Four of Wands shows a celebratory scene: a flower-garlanded canopy stretched between four sturdy wands, with figures dancing and a castle in the background. This is the card of homecoming, celebration, and the joy of milestones reached. It marks a moment of communal happiness — a wedding, a housewarming, a graduation, or simply the warm satisfaction of arriving at a place of belonging.

Something in your life is worth celebrating right now. A phase has been completed, a foundation has been established, or a relationship has reached a new level of commitment and joy. The Four of Wands invites you to pause the striving long enough to honor what you have built and share that joy with the people who matter to you.

Celebrate without reservation. You do not need to wait until everything is perfect to be grateful for what is already good. Gather your people, mark the occasion, and let yourself feel the warmth of belonging. The Four of Wands reminds us that the purpose of building is not just to finish — it is to create spaces where love and laughter can live.""",

        "wands_5" to """The Five of Wands shows five figures wielding staffs in what appears to be a chaotic skirmish — but look closely: no one is injured. This is not war; it is competition, creative friction, the vigorous clash of ideas and ambitions that produces heat and, eventually, clarity. Each figure holds their wand differently, representing diverse approaches to the same challenge.

Right now, you may be experiencing conflict — at work, in a creative project, or within a group — that feels frustrating but is actually productive. Different perspectives are colliding, egos are jostling for position, and the noise level is high. The Five of Wands assures you that this turbulence is not destructive; it is the necessary friction that sharpens your position and tests your ideas.

Engage the competition rather than avoiding it. Stand your ground, argue your point, and let the sparring make you stronger. But remember: the goal is not to win the battle — it is to emerge with a clearer understanding of what you are fighting for. Let the friction refine your vision. The strongest steel is forged in the hottest fire.""",

        "wands_6" to """The Six of Wands depicts a victorious rider crowned with a laurel wreath, carried through the streets on horseback while admirers wave wands in celebration. This is the card of public recognition, hard-earned triumph, and the moment when your efforts are finally seen and celebrated by others. The horse — symbol of disciplined power — reminds us that this victory was not an accident; it was built through dedication and skill.

A moment of recognition is arriving — or has recently arrived — in your life. Others are beginning to see what you have accomplished, and the validation feels both earned and affirming. Whether it comes as a promotion, an accolade, a public acknowledgment, or simply the respect of your peers, the Six of Wands says: you deserve this.

Receive the recognition gracefully. Let yourself enjoy the victory without immediately deflecting or diminishing it. At the same time, remain humble enough to remember everyone who helped you get here. The Six of Wands is a peak moment, and like all peaks, it leads to the next valley and the next climb. Enjoy the view from the top, then prepare for the next chapter with the same dedication that brought you here.""",

        "wands_7" to """The Seven of Wands shows a figure standing on high ground, defending their position against six wands rising from below. The stance is defiant, the footing is uncertain, and the opposition is real — but the figure has the advantage of elevation and the fire of conviction. This is the card of standing your ground when the pressure to back down is intense.

You are being challenged. Someone — or something — is questioning your position, your authority, or your right to the ground you have claimed. The Seven of Wands does not promise that the challenge will be easy, but it assures you that your position is defensible and your cause is worth fighting for. Do not retreat simply because the opposition is loud.

Hold your ground with the knowledge that you earned your place. The wands rising from below may outnumber yours, but you have the higher ground — morally, strategically, or both. Defend what matters to you with clarity and courage, but choose your battles wisely. Not every challenge requires a war; some require only the calm confidence of someone who knows their own worth.""",

        "wands_8" to """The Eight of Wands shows eight staffs flying through the air in perfect parallel, arcing across an open sky toward the ground below. There are no figures, no obstacles, no hesitation — only pure momentum. This is the card of swift action, rapid communication, and events that accelerate beyond the speed of deliberation. What was stuck is now moving. What was slow is now fast.

Things are about to move quickly in your life. Messages will arrive, decisions will crystallize, and events will unfold with a speed that may catch you off guard. The Eight of Wands does not ask you to slow down — it asks you to be ready. Align yourself with the momentum rather than fighting it. The direction has been set; the time for deliberation has passed.

Act decisively and communicate clearly. The energy of this card is direct, fast, and purposeful. If you have been waiting for news, it is coming. If you have been waiting for the right moment to act, this is it. Remove every obstacle between your intention and its execution, and let the wands fly. Speed is your ally right now — use it.""",

        "wands_9" to """The Nine of Wands depicts a weary figure leaning on a staff, bandaged and bruised, with eight wands standing behind them like a wall of past battles survived. The figure's eyes are watchful, guarded, and tired — but they are still standing. This is the card of resilience, of the last stand, of the courage it takes to keep going when every part of you wants to rest.

You have been through a great deal, and the fatigue is real. The Nine of Wands acknowledges your exhaustion without minimizing it. You have fought, you have endured, and you have survived things that would have broken someone less determined. The card does not ask you to pretend you are not tired — it asks you to recognize that you are closer to the finish line than you think.

Rest if you can, but do not quit. The Nine of Wands promises that one final effort is all that separates you from breakthrough. Guard your boundaries, protect your energy, and remember why you started. The wall of wands behind you is not just a barrier — it is evidence of everything you have already overcome. You are stronger than this last stretch, and the finish line is closer than it appears.""",

        "wands_10" to """The Ten of Wands shows a figure bowed under the weight of ten heavy staffs, struggling to carry them toward a distant town. The burden is immense, the posture is strained, and the destination seems far. This is the card of overcommitment, responsibility overload, and the heavy price of taking on too much.

You are carrying too much. Whether it is work, emotional responsibility, obligations, or the accumulated weight of promises you made when you had more energy, the Ten of Wands says: this load is not sustainable. The fact that you can carry it does not mean you should. Something needs to be set down, delegated, or released.

Lighten the load deliberately. Not by dropping everything, but by honestly assessing which burdens are yours and which you have taken on out of habit, guilt, or the inability to say no. You are not helping anyone by burning out. Set down the wands that are not yours to carry, and walk the remaining distance with only what truly belongs to you. The town is closer than it looks when your back is straight.""",

        "wands_11" to """The Page of Wands stands in a barren landscape, gazing at the living staff in their hands with curiosity and wonder. The salamanders on their tunic — creatures of fire — represent the untamed, enthusiastic energy of someone who is discovering their creative power for the first time. This is the card of the eager beginner, the adventurous spirit, the person who says yes to the unknown with excitement rather than fear.

A new creative opportunity, adventure, or message is arriving in your life. The Page of Wands carries fresh energy and a willingness to explore without needing guarantees. If you have been feeling stagnant, this card signals the arrival of something that reignites your curiosity and your sense of possibility.

Follow the spark of enthusiasm wherever it leads. You do not need a complete plan — you need the willingness to begin. The Page of Wands reminds you that every master was once a beginner, and the only way to discover your fire is to start playing with it. Be bold, be curious, and let yourself be excited about something again.""",

        "wands_12" to """The Knight of Wands charges forward on a rearing horse, plumes streaming, cloak billowing, wand held high. The desert landscape stretches behind him, and his gaze is fixed on the horizon. This is the archetype of passionate action, bold initiative, and the fearless pursuit of whatever sets the soul ablaze. The Knight does not deliberate — the Knight rides.

Right now, you are being called to act with courage and speed. An opportunity is presenting itself that rewards boldness over caution. The Knight of Wands does not promise a smooth ride — knights never do — but the card promises that forward movement is better than standing still. If you have been overthinking a decision, this is your signal to stop planning and start doing.

Channel your passion into focused action. The Knight's weakness is burnout from scattered enthusiasm, so direct your fire at a single target. Move quickly, commit fully, and trust that your energy and charisma will carry you through obstacles that would stop a more timid approach. Fortune favors the brave — ride toward what ignites you.""",

        "wands_13" to """The Queen of Wands sits upon her throne with a sunflower in one hand and a wand in the other, a black cat at her feet. She radiates warmth, confidence, and magnetic creative authority. The sunflower represents joy and vitality; the cat represents her comfort with the shadow, the mysterious, the parts of herself that others might hide. She is fully integrated: light and dark, fierce and tender, powerful and approachable.

This card calls you to embody your own creative sovereignty. You have gifts, warmth, and a natural magnetism that draws people and opportunities toward you. The Queen of Wands does not compete for attention — she commands it by being fully, unapologetically herself. If you have been dimming your light to make others comfortable, this card says: stop.

Own your power with grace. Be generous with your warmth but firm with your boundaries. The Queen's black cat reminds you that true confidence includes the willingness to embrace your complexity — your shadow as well as your sunshine. Lead from your passion, inspire through your presence, and remember that the brightest fire in the room is never the one that apologizes for its heat.""",

        "wands_14" to """The King of Wands sits on a throne adorned with lions and salamanders, holding a living, leafy wand — symbol of his authority rooted in authentic creative vision rather than mere position. He gazes forward with the calm intensity of a leader who knows where he is going and trusts his ability to get there. This is the archetype of visionary leadership: the entrepreneur, the creative director, the person who builds empires from inspiration.

In your life right now, this card calls you to lead — not from ego, but from vision. You have the experience, the passion, and the strategic intelligence to take command of a situation and direct it toward something extraordinary. People are looking to you for direction, and the King of Wands says: give it to them with confidence and generosity.

Lead with fire tempered by wisdom. The King does not rule through fear or control — he inspires through the sheer force of his vision and the integrity of his follow-through. Make bold decisions, set ambitious goals, and hold yourself to the highest standard of creative excellence. The kingdom you are building will reflect the quality of your leadership. Make it worthy of the fire you carry.""",

        // ─────────────────────────────────────────────────────────────
        //  MINOR ARCANA — CUPS (Water)
        // ─────────────────────────────────────────────────────────────

        "cups_1" to """The Ace of Cups appears as a golden chalice overflowing with five streams of living water, held by a hand emerging from a luminous cloud. A dove descends bearing a communion wafer marked with a cross — the union of spirit and matter, the sacred entering the ordinary through the vessel of the heart. Lotus blossoms float on the water below, symbols of beauty rising from the depths.

A new emotional beginning is presenting itself to you. This may be the start of a love relationship, a deepening of an existing bond, a creative project infused with genuine feeling, or a spiritual awakening that opens your heart in ways you did not expect. The Ace of Cups carries the energy of emotional abundance — the feeling of being filled from within, of having enough love to overflow.

Open your heart to receive. The Ace asks nothing of you except willingness — the willingness to feel, to be moved, to allow something tender and beautiful to enter your life without immediately protecting yourself against its loss. Love is not a finite resource to be hoarded. It is a spring that renews itself each time you drink from it. Let the cup fill. Let it overflow. Let the excess water everything around you.""",

        "cups_2" to """The Two of Cups shows two figures facing each other, exchanging golden chalices in a gesture of mutual devotion. Above them, the caduceus of Hermes surmounted by a winged lion's head symbolizes the healing, transformative power of genuine partnership. This is the card of soul connection — not the fantasy of romance, but the reality of two hearts meeting in honesty and choosing to pour into each other.

A meaningful connection is forming or deepening in your life. This may be romantic, but it can also be a profound friendship, a creative partnership, or any relationship built on mutual respect, shared values, and emotional reciprocity. The Two of Cups does not describe infatuation — it describes the real thing.

Honor the connection by showing up with your whole self. The Two of Cups only works when both parties bring their authentic cup to the exchange — not the version they think the other person wants to see, but the real vessel with its cracks and its depth. Be honest, be present, and be willing to receive as generously as you give. The partnership forming now has the potential to become something rare and beautiful, but only if both people choose truth over performance.""",

        "cups_3" to """The Three of Cups depicts three women raising their chalices together in a dance of celebration, garlands of flowers and fruit at their feet. This is the card of friendship, community, sisterhood, and the particular joy that comes from being truly seen and celebrated by your people. The harvest around them suggests abundance shared, not hoarded.

Joy is available to you right now through connection with others. A celebration, a reunion, a moment of shared laughter and mutual support is calling you out of isolation and into the warmth of community. The Three of Cups reminds you that some of life's deepest pleasures are collective — that happiness multiplies when it is shared.

Reach out to the people who make you feel like yourself. Plan the gathering, make the call, send the message. Community is not a luxury — it is a necessity. The Three of Cups says: you do not have to carry everything alone, and you do not have to celebrate alone either. Let the people who love you raise a glass to the beautiful, imperfect, resilient person you are.""",

        "cups_4" to """The Four of Cups shows a figure sitting beneath a tree, arms crossed, staring at three cups on the ground while a fourth cup is offered by a hand emerging from a cloud — unseen, unaccepted. This is the card of contemplative dissatisfaction, of being so absorbed in what is lacking or familiar that you miss the gift being offered from beyond your current frame of reference.

Right now, you may be feeling emotionally flat — not in crisis, but not engaged either. A subtle apathy has settled in, and the things that used to excite you feel muted. The Four of Cups does not judge this feeling; it acknowledges it as a legitimate phase. But it also gently points out that something new is being offered to you that you are not seeing because you are looking in the wrong direction.

Lift your gaze. The opportunity, the invitation, the unexpected offer — it is there, but it requires you to look beyond the three cups you already know. Sometimes boredom is not a sign that nothing is available; it is a sign that you have outgrown what used to satisfy you and need to open your eyes to something unfamiliar. Take the cup being offered. It may contain exactly what you did not know you needed.""",

        "cups_5" to """The Five of Cups shows a cloaked figure standing before three spilled cups, head bowed in grief, while two full cups stand upright behind them, unseen. A bridge in the background leads to a safe haven. This is the card of mourning, of focusing on what has been lost while the resources for recovery remain available but unnoticed.

You are grieving something — a loss, a disappointment, a betrayal, a version of the future that will never happen. That grief is valid. The Five of Cups does not ask you to pretend the spilled cups do not matter. They do. But the card gently asks: when you are ready, can you turn around?

Grieve fully, then look behind you. The two standing cups represent what remains — the love, the strength, the possibilities that survived the loss. The bridge in the background represents the path forward. You do not have to take it today. But know that it is there, waiting for you with patience and without judgment. Loss is not the end of the story unless you refuse to turn the page.""",

        "cups_6" to """The Six of Cups shows a scene of childhood sweetness: an older child offers a cup filled with flowers to a younger one in a garden of a familiar home. Nostalgia, innocence, and the warmth of uncomplicated love radiate from the image. This is the card of happy memories, reunion, and the healing power of reconnecting with the pure-hearted part of yourself that existed before the world taught you to guard your heart.

Something from your past is returning — a person, a feeling, a memory that carries the warmth of a simpler time. The Six of Cups invites you to receive it with an open heart. This may be a literal reunion with someone from your childhood or past, or it may be an inner reconnection with a joy, a dream, or a quality you set aside long ago.

Let yourself be young again, even for a moment. Not naive, but open. The Six of Cups reminds you that your inner child still lives within you, carrying gifts of wonder, playfulness, and unconditional love that your adult self desperately needs. Visit the garden of your innocence. What you find there may be exactly the medicine your present self requires.""",

        "cups_7" to """The Seven of Cups presents a figure silhouetted against seven chalices floating in the clouds, each containing a different vision: a castle, jewels, a laurel wreath, a dragon, a glowing figure, a snake, and a veiled mystery. This is the card of imagination, fantasy, temptation, and the dizzying array of possibilities that can lead to either inspiration or paralysis.

You are facing many options, and not all of them are what they appear to be. Some of the cups contain genuine opportunities; others contain illusions, distractions, or desires that would leave you empty once obtained. The Seven of Cups does not tell you which cup to choose — it warns you to choose with discernment rather than impulse.

Ground your fantasies in reality before committing to them. Ask yourself: which of these visions would I still want if it required real effort and sacrifice? The cup that passes that test is probably the real one. Let go of the ones that appeal only to your escapism. The most beautiful dream is the one you are willing to work for — everything else is just clouds.""",

        "cups_8" to """The Eight of Cups shows a figure walking away from a carefully stacked arrangement of eight cups, heading toward a mountainous landscape under a waning moon. The cups are not broken or empty — they are simply no longer enough. This is the card of sacred departure: the moment when you choose to leave something that is good but not complete, in search of something that is truly fulfilling.

Something in your life — a relationship, a job, a way of living — has served you well, but you can feel that it is no longer aligned with the person you are becoming. The Eight of Cups does not describe an escape from pain; it describes the harder, braver choice to walk away from comfort in pursuit of meaning. The ache you feel is not a warning to stay. It is the growing pains of your soul.

Honor what you are leaving, then walk. The Eight of Cups asks for courage of the most quiet, private kind — not the dramatic burning of bridges but the solitary midnight departure toward a truth that only you can see. The path ahead is steep and the moon gives only partial light, but you are not lost. You are finding yourself for the first time.""",

        "cups_9" to """The Nine of Cups shows a figure seated contentedly before an arc of nine golden chalices, arms crossed in satisfaction, a broad smile on their face. This is the "wish card" — the card of emotional fulfillment, sensory pleasure, and the gratifying experience of having what you wanted and finding that it is, indeed, as good as you imagined.

Something you have wished for is arriving — or has already arrived — and it brings genuine satisfaction. The Nine of Cups does not deliver hollow victories; it delivers the real thing. Enjoy it without guilt or suspicion. Not every good thing comes with a hidden cost. Sometimes the universe simply says yes.

Receive the gift with gratitude and savor it fully. You earned this satisfaction, and you deserve to enjoy it without immediately worrying about what comes next. The Nine of Cups reminds you that contentment is not complacency — it is the well-deserved rest of someone who has done the inner and outer work to create a life that feels genuinely good.""",

        "cups_10" to """The Ten of Cups shows a couple embracing beneath a rainbow of ten luminous cups while two children dance joyfully nearby. A peaceful home stands in a green valley. This is the card of lasting emotional harmony, deep family connection, and the fulfillment of the heart's truest wish: to love and be loved in return, enduringly and without condition.

The deepest form of happiness is available to you now — not the excitement of new beginnings but the warm, steady glow of relationships that have been tended with care over time. The Ten of Cups points to family harmony, partnership contentment, and the particular peace that comes from knowing you are exactly where you belong.

Nurture what you have. The rainbow of the Ten of Cups is not a destination — it is the natural result of countless small acts of love, patience, and forgiveness. If this level of harmony feels distant, the card encourages you to begin building it one honest conversation, one generous gesture, one moment of genuine presence at a time. The home of your heart is not a place — it is a practice.""",

        "cups_11" to """The Page of Cups stands at the water's edge, gazing with gentle surprise at a fish emerging from the golden chalice in their hands. The fish — an emissary from the unconscious — offers an unexpected message: a creative inspiration, an emotional insight, a whisper from the depths of the psyche that arrives in the form of a feeling rather than a thought.

A gentle emotional message is arriving in your life. It may come as a creative spark, a dream, an unexpected feeling of tenderness, or a quiet intuition that nudges you toward something your rational mind had not considered. The Page of Cups carries the energy of emotional openness and imaginative receptivity.

Listen to the quiet voice. The Page of Cups asks you to take your feelings seriously — not as problems to be solved but as messages to be received. The fish in the cup is strange and beautiful, and it has traveled a long distance to reach you. Whatever it whispers, honor it with your attention. The most profound creative breakthroughs and emotional healings begin with the willingness to listen to what the heart is really saying.""",

        "cups_12" to """The Knight of Cups rides slowly on a white horse, holding a golden chalice before him with the care and reverence of someone carrying a sacred offering. Unlike the charging Knight of Wands, this knight moves with grace and intention — a romantic, a poet, a dreamer who follows the heart's compass rather than the sword's imperative.

A romantic or creative proposition is approaching you. Someone — perhaps you — is following their heart toward a meaningful offering. The Knight of Cups represents the pursuit of emotional truth, the willingness to be vulnerable, and the courage to express what the heart genuinely feels without hiding behind irony or indifference.

Follow your heart, but carry it carefully. The Knight of Cups reminds you that emotional courage is not recklessness — it is the deliberate choice to lead with your feelings, knowing you might be rejected, knowing the offering might not be received as intended, and choosing to extend it anyway. The beauty is not in the outcome; it is in the sincerity of the gesture.""",

        "cups_13" to """The Queen of Cups sits upon a throne at the edge of the sea, holding an ornate, closed chalice — the only closed cup in the entire Tarot deck. She gazes at it with deep concentration, as though the mysteries it contains are visible only to her inner sight. The water laps at her feet but does not touch her throne, symbolizing her mastery over the emotional realm: she feels everything but is not overwhelmed by anything.

This card calls you to embody emotional intelligence and compassionate mastery. The Queen of Cups sees beneath surfaces — she reads the room, senses the unspoken, and holds space for others' pain without losing herself in it. If you are in a caregiving role, a counseling situation, or any dynamic that requires deep empathy, the Queen is your archetype.

Feel deeply but maintain your boundaries. The closed cup in the Queen's hands is her secret: she knows that the most powerful empathy is the kind that does not sacrifice the self. You can hold space for others without absorbing their emotions. You can be compassionate without being consumed. Protect your inner sanctuary even as you offer its warmth to the world.""",

        "cups_14" to """The King of Cups sits upon a throne floating in the turbulent sea, holding a cup in one hand and a scepter in the other. Despite the waves churning around him, his posture is calm, his expression composed. A ship sails in the background, and a fish leaps from the water — symbols of the emotional depths he has mastered. He does not deny the storm; he simply does not let it capsize him.

You are being called to lead from emotional maturity — to be the calm center in a swirling situation. The King of Cups does not suppress feeling; he channels it. He makes decisions that honor both the head and the heart, and he creates environments where others feel safe enough to be honest and vulnerable.

Master your emotions by fully feeling them. The King's secret is not detachment but integration — he has felt the full depth of joy, grief, anger, and love, and he has learned to sit with all of it without being carried away. Lead with emotional intelligence, respond rather than react, and remember that the most powerful person in any room is the one who is fully present, fully feeling, and fully in control of how they express it.""",

        // ─────────────────────────────────────────────────────────────
        //  MINOR ARCANA — SWORDS (Air)
        // ─────────────────────────────────────────────────────────────

        "swords_1" to """The Ace of Swords rises from a cloud as a single upright blade, crowned with a golden diadem from which olive and palm branches hang — victory and peace earned through the power of a clear mind. The mountains below are formidable but distant, conquered by the sheer height of the blade. This is the card of mental breakthrough: the moment when confusion lifts, truth cuts through, and you see the situation with devastating clarity.

Right now, a breakthrough in understanding is available to you. The fog of uncertainty, the tangle of conflicting narratives, the confusion that has kept you circling — all of it can be cut through with a single clear thought. The Ace of Swords does not offer comfortable truths; it offers real ones. And real truths, even when they are sharp, are always more useful than comfortable lies.

Think clearly and speak directly. The Ace's gift is intellectual honesty — the willingness to see what is actually true, even when the truth is inconvenient or painful. Strip away the rationalizations, the polite fictions, and the stories you have been telling yourself, and look at the bare blade of reality. What you see there may be challenging, but it will also be liberating. The truth cuts, but it also frees.""",

        "swords_2" to """The Two of Swords shows a blindfolded figure seated before a body of water, holding two crossed swords in perfect balance. The moon above is a crescent — partial illumination, not full — and the rocks in the water represent obstacles that are felt but not yet seen. This is the card of stalemate, of a decision that refuses to be made, of the protective numbness that descends when the heart and the mind are at war.

You are caught between two options, and neither path feels safe enough to choose. The blindfold is not ignorance — it is a deliberate refusal to see, a temporary protection against a truth that feels too painful or too complicated to face. The Two of Swords acknowledges that sometimes the most honest thing you can say is "I don't know yet."

The blindfold must eventually come off. The Two of Swords grants you temporary respite but not permanent avoidance. The decision will not make itself, and the longer you sit between the blades, the more the inaction itself becomes a choice. When you are ready, lower the swords, remove the blindfold, and look at the situation with your own eyes. The rocks in the water are navigable. The moon will wax. You will see enough to move.""",

        "swords_3" to """The Three of Swords is one of the Tarot's most visceral images: three blades piercing a red heart, rain falling from heavy clouds. There is no figure, no landscape — just the heart and the swords, raw and unmediated. This is the card of heartbreak, emotional pain, and the sorrow that comes when truth pierces the defenses we have built to protect our tender places.

You are in pain. Something — a rejection, a betrayal, a difficult truth, a loss — has pierced through your emotional armor and hit you where you are most vulnerable. The Three of Swords does not soften this blow or promise that it will not hurt. It acknowledges the hurt as real, valid, and important. Your heart is not broken because it is weak; it is broken because it was brave enough to be open.

Let yourself feel the pain fully, without numbing or bypassing it. Grief that is felt is grief that moves through. Grief that is suppressed becomes a wound that festers. Cry if you need to, talk to someone who can hold space for your pain, and know that the rain in the image is not just sorrow — it is also cleansing. The clouds will pass. The heart will heal. But it will heal faster and more completely if you let the storm move through you rather than around you.""",

        "swords_4" to """The Four of Swords shows a knight lying in peaceful repose within a chapel, hands clasped in prayer, three swords mounted on the wall above and one beneath the effigy. A stained-glass window depicts a scene of blessing. This is the card of sacred rest, deliberate withdrawal, and the wisdom of stepping back from the battle to recuperate before the next engagement.

You need rest. Not just sleep — soul rest. The kind of deep, restorative pause that allows your nervous system to reset, your thoughts to settle, and your energy to rebuild. The Four of Swords does not appear when you are being lazy; it appears when you have been fighting hard and your body, mind, and spirit are all asking for a ceasefire.

Give yourself permission to stop. Put down the sword, close the door, and let the silence heal you. The battle will be there when you return, but you will return to it stronger, clearer, and more capable if you honor the pause your system is requesting. Rest is not retreat. It is the strategic preparation of a warrior who knows that the next engagement requires full strength.""",

        "swords_5" to """The Five of Swords shows a figure collecting swords from the ground while two defeated opponents walk away, heads bowed. The sky is turbulent, and the victory, if it can be called that, feels hollow. This is the card of winning at too high a cost, of conflict where the prize was not worth what it destroyed.

You may be involved in a conflict where "winning" is costing you more than the victory is worth. A relationship damaged, trust broken, dignity compromised — the Five of Swords asks: is this battle really worth the price you are paying to win it? Sometimes the bravest thing is not to fight harder but to put down the sword and walk away.

Choose your battles with fierce discernment. Not every argument needs to be won, not every slight needs to be avenged, and not every competition needs a victor. If you have already "won" something that feels empty, consider what you lost in the process and whether it can be repaired. If you are still fighting, consider whether the prize is worth the wreckage. Sometimes peace is the greatest victory.""",

        "swords_6" to """The Six of Swords shows a cloaked figure and a child being ferried across choppy water toward a calmer shore. Six swords stand upright in the bow of the boat, carried forward as lessons learned rather than weapons brandished. The water behind them is rough; the water ahead is smooth. This is the card of necessary transition — leaving difficulty behind and moving toward something quieter, even if the journey itself is bittersweet.

You are in transit between a difficult past and a calmer future. The move may be physical, emotional, or psychological, but the direction is clear: away from turbulence and toward peace. The Six of Swords does not promise that the crossing will be comfortable — transitions rarely are — but it promises that the other shore exists and that you will reach it.

Keep moving forward, even if the passage is quiet and somber. Not every departure comes with fanfare. Some are simply the quiet decision to leave a place that has hurt you, taking with you the wisdom you paid for with your pain. The swords in the boat are not weapons now — they are the lessons you carry. You earned them, and they will serve you well on the other side.""",

        "swords_7" to """The Seven of Swords shows a figure tiptoeing away from a military camp, carrying five swords while two remain planted behind. The posture is furtive, the glance is over the shoulder, and the entire scene carries the energy of a heist — clever, daring, but shadowed by the knowledge that what is being taken was not freely given.

Something in your situation involves strategy, discretion, or possibly deception. This card does not automatically mean someone is lying to you — it may mean that you are being strategic about how much to reveal, or that a situation requires cunning rather than brute force. But it also asks: are you being entirely honest? Is someone else?

Examine your tactics. The Seven of Swords can represent brilliant strategy or dishonest manipulation, and the difference lies in intention. If you are acting with integrity but using intelligence to navigate a delicate situation, the card supports your approach. If you are cutting corners, withholding truth, or operating from a place of fear rather than wisdom, reconsider. In the long run, the swords you leave behind always tell the story you tried to hide.""",

        "swords_8" to """The Eight of Swords shows a blindfolded, bound figure standing in a circle of eight planted swords, with water pooling at their feet. A castle looms in the background, distant but visible. The image is one of imprisonment — but look closely: the ropes are loose, the swords form a cage but not a sealed one, and the path to freedom, while not easy, is there. This is the card of self-imposed limitation, of feeling trapped by beliefs rather than by reality.

You feel stuck, but the cage you are in is not as solid as it appears. The blindfold is your own perception — the story you are telling yourself about why you cannot move, why you have no options, why escape is impossible. The Eight of Swords does not minimize your suffering, but it points out that much of it is being generated by your own thoughts rather than by your actual circumstances.

Remove the blindfold. Question the thoughts that tell you there is no way out. Are they facts or fears? Are the swords real walls or just intimidating perceptions? Often, the moment you decide to move — even one small step — the entire cage dissolves, because it was never made of steel. It was made of belief. Change the belief, and you change the cage.""",

        "swords_9" to """The Nine of Swords shows a figure sitting up in bed, face in hands, nine swords hanging on the dark wall behind them. This is the card of anxiety, insomnia, and the particular torment of a mind that will not stop generating worst-case scenarios in the small hours of the night. The darkness is not literal — it is the darkness of a mind at war with itself.

You are suffering from mental anguish — worry, guilt, dread, or obsessive thinking that feels impossible to stop. The Nine of Swords validates your pain without reinforcing it. The thoughts that haunt you at 3am feel absolutely real, but they are amplified by exhaustion, isolation, and the distortion of a mind that has lost its perspective.

Speak the fears out loud to someone you trust. The Nine of Swords loses much of its power when the thoughts move from the echo chamber of your mind into the open air of shared conversation. What feels catastrophic in the dark often reveals itself as manageable in the light of compassionate companionship. You are not going crazy. You are tired, afraid, and in need of connection. Reach for it. The dawn is closer than you think.""",

        "swords_10" to """The Ten of Swords depicts a figure lying face down on the ground, ten swords embedded in their back, while a golden dawn breaks over the distant horizon. The scene is stark, dramatic, and final — yet the sunrise is unmistakable. This is the card of the absolute ending, the rock bottom from which the only direction is up.

Something has come to a definitive end. The Ten of Swords does not sugarcoat it: this hurts, and the finality is real. A chapter has closed, a hope has been extinguished, a situation has reached its irreversible conclusion. But — and this is the card's essential teaching — the dawn is breaking. The worst is over. It can only get better from here.

Let the old story die completely. Do not try to revive what the ten swords have laid to rest. The sunrise behind the figure is not a consolation prize — it is the promise that life continues, that new beginnings emerge from complete endings, and that the human spirit is built to survive even this. You have hit the bottom. Now, slowly, gently, begin to rise.""",

        "swords_11" to """The Page of Swords stands on windswept terrain, holding a sword upright with both hands, eyes alert, body poised for action. The clouds churn behind the Page, and the wind tosses their hair — but the blade is steady. This is the card of mental sharpness, inquisitive communication, and the keen-eyed alertness of a young mind eager to uncover the truth.

New information is incoming — a message, a piece of data, a conversation that changes your understanding of a situation. The Page of Swords carries the energy of the investigator, the questioner, the person who asks "Why?" until the real answer emerges. If you have been accepting surface explanations, this card urges you to dig deeper.

Stay sharp and stay curious. Ask the questions that others are afraid to ask, and listen carefully to the answers. The Page of Swords reminds you that intellectual courage — the willingness to think independently and challenge comfortable assumptions — is just as important as emotional or physical bravery. Sharpen your mind. The truth is there for those who are willing to look for it.""",

        "swords_12" to """The Knight of Swords charges at full gallop, sword raised, clouds streaming behind, the landscape a blur of speed and urgency. This is the archetype of relentless intellectual force — the debater, the crusader, the person who pursues truth and justice with a speed and ferocity that leaves others breathless.

Events are accelerating, and a situation demands swift, decisive action. The Knight of Swords does not wait for consensus or comfort — the Knight acts, argues, cuts through red tape and ambiguity with the sharp edge of conviction. If you have been hesitating, this card is a catalyst: move now, speak now, decide now.

Act with speed but not without aim. The Knight of Swords' greatest vulnerability is cutting so fast that allies become casualties of friendly fire. Be fierce, be fast, be direct — but maintain enough self-awareness to ensure your blade is hitting the right target. Speed without direction is just chaos. Direct your intellectual force with precision, and you will cut through obstacles that seemed immovable.""",

        "swords_13" to """The Queen of Swords sits upon her cloud-adorned throne, holding an upright sword in her right hand and extending her left hand in a gesture that is both welcoming and warning. She has known loss — the butterflies and clouds around her speak of sorrow transformed into wisdom — and her gaze is clear, penetrating, and utterly without illusion.

This card calls you to embody the clarity of a mind that has been refined by experience and, perhaps, by suffering. The Queen of Swords does not deal in comfortable platitudes or emotional bypassing. She tells the truth, she demands the truth, and she holds space for the truth even when it is painful. If you need to make a difficult decision or have a hard conversation, the Queen is your guide.

Speak with compassion but without compromise. The Queen of Swords has learned that kindness and honesty are not opposites — they are partners. You can tell someone the truth without being cruel, and you can be gentle without being dishonest. Find that blade-edge balance, and use it. The world needs people who are brave enough to be both wise and kind.""",

        "swords_14" to """The King of Swords sits upon a throne of authority, holding an upright sword that symbolizes the power of a disciplined, discerning intellect. Butterflies and sylphs adorn his throne — symbols of air and transformation — and his expression is one of calm, impartial judgment. He does not rule through force; he rules through clarity of thought and the integrity of his word.

You are being called to make a decision that requires intellectual rigor, ethical clarity, and the willingness to be the final authority. The King of Swords does not hedge, equivocate, or defer to popular opinion. He assesses the facts, applies his principles, and acts with the quiet confidence of someone who has done the work of thinking clearly.

Lead with your mind, informed by your values. The King's strength is not coldness but precision — the ability to separate emotion from analysis without losing access to either. Make the decision that is right, not the one that is easy. Hold yourself and others to high standards, and communicate your position with clarity and dignity. The best decisions are made by clear minds and clean consciences.""",

        // ─────────────────────────────────────────────────────────────
        //  MINOR ARCANA — PENTACLES (Earth)
        // ─────────────────────────────────────────────────────────────

        "pentacles_1" to """The Ace of Pentacles shows a luminous golden coin resting in a hand that emerges from a cloud, held above a lush garden with an arched hedge opening onto a mountain path. The pentacle gleams with the five-pointed star of earthly mastery, and the garden below is rich with flowers and growth. This is the card of material opportunity — a new financial prospect, a solid offer, or the seed of a venture that has real-world potential.

A tangible opportunity is presenting itself — a job offer, a financial windfall, a chance to invest in something real and lasting. The Ace of Pentacles does not deal in fantasies; it deals in concrete, earthy beginnings. This is something you can build on, something that has weight, substance, and the potential to grow into material security.

Take the opportunity and treat it with respect. Plant the seed carefully, tend it with diligence, and let it grow at its natural pace. The Ace of Pentacles rewards patience, planning, and consistent effort — not get-rich-quick schemes or shortcuts. Build on solid ground, invest in quality, and trust that what you plant with integrity will yield a harvest that sustains you for years to come.""",

        "pentacles_2" to """The Two of Pentacles shows a figure juggling two coins connected by a lemniscate (infinity symbol), while ships ride the waves in the background. The posture is dynamic, the expression is focused, and the entire image conveys the art of managing multiple priorities without dropping any of them. The ocean waves reflect the ups and downs that are natural to any balancing act.

You are managing multiple responsibilities, priorities, or financial demands right now, and the juggle requires all of your attention and agility. The Two of Pentacles does not promise that the balancing act will get easier — it promises that you are capable of maintaining it as long as you stay present and flexible.

Adapt and flow rather than trying to control every variable. The figure in the card dances because rigidity would cause the coins to fall. When circumstances shift — and they will — shift with them. Prioritize ruthlessly, delegate what you can, and remember that the secret to successful juggling is not holding everything at once but knowing exactly when to release and when to catch.""",

        "pentacles_3" to """The Three of Pentacles shows a master craftsman working on a cathedral while two figures — an architect and a monk — consult plans nearby. Three pentacles are carved into the stone above. This is the card of skilled collaboration, craftsmanship, and the kind of excellent work that requires both individual mastery and respectful teamwork.

A collaborative project or creative endeavor is reaching a stage where quality matters more than speed. The Three of Pentacles values expertise, attention to detail, and the willingness to submit your work to the scrutiny of colleagues who share your commitment to excellence. This is not competition — this is co-creation at the highest level.

Do your finest work and seek feedback from those you respect. The Three of Pentacles reminds you that masterpieces are not created in isolation — they emerge from the dialogue between skill, vision, and constructive critique. Be humble enough to learn from collaborators, and confident enough to bring your unique expertise to the table. The cathedral is built stone by stone, and each stone matters.""",

        "pentacles_4" to """The Four of Pentacles shows a figure seated on a stone block, clutching a pentacle to their chest, with one coin under each foot and one balanced on their head. The city lies behind them, distant and separate. This is the card of material security achieved through conservation — but also of the tension between healthy saving and fearful hoarding.

You are in a phase of financial or material consolidation. Resources are being protected, boundaries are being established, and there is a healthy impulse to safeguard what you have worked hard to build. The Four of Pentacles validates the importance of security and prudent management of your resources.

Hold what is yours, but do not let it hold you. The danger of the Four of Pentacles is that the grip becomes so tight it prevents new opportunities from arriving. Money, time, love — these things need to circulate to stay healthy. Protect your foundation, but remain open to investment, generosity, and the understanding that true security comes not from hoarding but from the confidence that you can always create more.""",

        "pentacles_5" to """The Five of Pentacles shows two figures trudging through snow, one on crutches, past a lit stained-glass window of a church — a sanctuary they either cannot see or believe they cannot enter. The five pentacles gleam in the window above, representing abundance that exists but feels inaccessible. This is the card of material hardship, financial worry, and the feeling of being left out in the cold.

Times are difficult right now. Financial strain, health concerns, or the experience of being excluded from a community or support system may be weighing heavily on you. The Five of Pentacles does not minimize this difficulty — poverty, illness, and isolation are real forms of suffering.

Look for the door you have been walking past. The stained-glass window in the image is lit — there is warmth, community, and help available, but you may need to ask for it. Pride, shame, or exhaustion may be preventing you from reaching out, but the Five of Pentacles specifically encourages you to seek assistance. You are not as alone as you feel, and the sanctuary is not as inaccessible as it appears. Ask for help. Accept it when it comes. This season of scarcity will pass.""",

        "pentacles_6" to """The Six of Pentacles shows a prosperous merchant weighing coins on a balanced scale while giving alms to two kneeling figures. The six pentacles float above the scene, symbolizing the cyclical nature of wealth — sometimes you give, sometimes you receive, and the balance between the two defines the health of your material life.

Generosity is a key theme right now — either as the giver or the receiver. If you are in a position of abundance, the Six of Pentacles calls you to share with discernment and genuine compassion. If you are in a position of need, it encourages you to receive with dignity and without shame. The universe operates on reciprocity, and what goes around comes around.

Give and receive with equal grace. The scales in the merchant's hand remind us that true generosity is balanced — it neither depletes the giver nor creates dependency in the receiver. If you give, give from overflow rather than obligation. If you receive, receive with gratitude and the intention to pay it forward when your season of abundance returns. Every act of genuine generosity sets the wheel of reciprocity in motion.""",

        "pentacles_7" to """The Seven of Pentacles shows a farmer leaning on a hoe, gazing at a bush bearing seven pentacles — the fruit of patient, sustained labor. The figure's posture is contemplative, perhaps a little weary, assessing whether the harvest is unfolding as hoped. This is the card of evaluation, of stepping back from the work to examine progress and decide whether to continue, adjust, or redirect.

You have invested considerable time and effort in something — a career, a relationship, a financial plan, a personal growth process — and the Seven of Pentacles invites you to pause and honestly assess the results so far. Is the harvest growing as you intended? Are the fruits worth the labor? This is not doubt; it is strategic reflection.

Be patient but not passive. If the growth is healthy and aligned with your goals, continue tending the garden with faith that the full harvest will come in its own time. If something is not yielding what you expected, this is the moment to prune, redirect, or replant — before you invest another season in soil that will not bear fruit. Honest assessment now saves you from bitter disappointment later.""",

        "pentacles_8" to """The Eight of Pentacles shows a craftsman on a bench, carefully carving pentacles one by one, each one more refined than the last. The town is behind them — they have withdrawn from distraction to focus entirely on their craft. This is the card of dedicated apprenticeship, diligent practice, and the deep satisfaction of improving through repetition and attention to detail.

You are in a phase of learning and skill-building. The Eight of Pentacles appears when it is time to put in the hours, practice the fundamentals, and commit to mastery. There are no shortcuts here — only the honest, often unglamorous work of getting better one repetition at a time.

Commit to the craft. The Eight of Pentacles promises that quality work done consistently will produce tangible results. Whether you are learning a new skill, refining an existing one, or building expertise in a particular domain, this card says: keep going. The excellence you seek is not achieved through inspiration alone but through the discipline of showing up every day and doing the work with care.""",

        "pentacles_9" to """The Nine of Pentacles shows an elegantly dressed figure standing in a abundant vineyard, a hooded falcon perched on one gloved hand. The garden is lush, the robe is embroidered, and the entire scene radiates refined self-sufficiency. This is the card of material independence, cultivated luxury, and the deep satisfaction of having built a beautiful life through your own effort and discipline.

You have created something beautiful and sustainable. The Nine of Pentacles celebrates the material security, personal freedom, and quiet luxury that come from years of smart decisions, disciplined effort, and the willingness to invest in quality over quantity. If you have been working toward financial independence or a particular lifestyle, this card says: you are arriving.

Enjoy the fruits of your labor with full permission. You do not need to apologize for your success, downplay your accomplishments, or feel guilty about comfort that was honestly earned. The hooded falcon on your hand represents the wild, instinctual part of you that has been trained and integrated — your discipline has not tamed your spirit; it has given your spirit the freedom to soar within a life of beauty and purpose.""",

        "pentacles_10" to """The Ten of Pentacles shows a multi-generational family scene: an elder sits in the courtyard of a grand estate, dogs at their feet, while a younger couple and a child move through the archway. Ten pentacles are arranged in the pattern of the Tree of Life, signifying not just material wealth but the spiritual and emotional inheritance that passes from generation to generation. This is the card of legacy, lasting prosperity, and the fulfillment of building something that outlasts a single lifetime.

You are thinking about — or being called to think about — what you will leave behind. The Ten of Pentacles transcends personal gain and asks: What am I building that will matter after I am gone? This may involve family wealth, a business legacy, a tradition, a value system, or simply the quality of relationships you nurture and pass forward.

Build for the long term. The Ten of Pentacles rewards patience, foresight, and the willingness to invest in something that benefits not just you but the people who come after you. Consider your choices through the lens of legacy: Will this decision look wise in twenty years? Am I building on a foundation that can support the next generation? The most meaningful wealth is the kind that compounds across lifetimes.""",

        "pentacles_11" to """The Page of Pentacles stands in a green meadow, holding a single pentacle with both hands and gazing at it with focused attention and quiet ambition. The ground beneath the Page's feet is solid, the sky is clear, and the entire image conveys the energy of a student who takes their studies seriously — someone at the beginning of a practical path, learning the fundamentals with dedication and care.

A new learning opportunity, financial prospect, or practical venture is presenting itself. The Page of Pentacles carries the energy of the serious beginner — someone who approaches new territory with respect, curiosity, and the willingness to start at the bottom and build methodically.

Invest in your education and your foundation. The Page of Pentacles reminds you that mastery begins with fundamentals, and that the most impressive buildings are built on the most boring, solid, deeply dug foundations. Take the course, read the book, learn the skill. The payoff may not be immediate, but the Page's patient approach builds the kind of competence that no shortcut can replicate.""",

        "pentacles_12" to """The Knight of Pentacles rides a heavy draft horse at a deliberate pace, holding a single pentacle with a steady hand. Unlike the dramatic charges of the other Knights, this one moves slowly, methodically, and with absolute reliability. The plowed field behind the Knight speaks of work already done; the path ahead speaks of work still to do. This is the archetype of steadfast perseverance.

A project or responsibility in your life requires unwavering commitment and methodical effort right now. The Knight of Pentacles does not promise excitement — it promises results through consistency. If you have been looking for a dramatic breakthrough, this card says: the breakthrough comes through showing up, every day, without fail, and doing the work.

Be the most reliable person in the room. The Knight of Pentacles' superpower is not brilliance or charisma — it is dependability. Follow through on your commitments, meet your deadlines, and deliver quality work consistently. In a world of flash and promises, the person who simply does what they said they would do is more valuable than any amount of inspiration without execution.""",

        "pentacles_13" to """The Queen of Pentacles sits upon a throne adorned with carvings of fruit trees and goats, holding a golden pentacle in her lap and surrounded by roses and a flourishing garden. A rabbit — symbol of fertility — sits at her feet. She embodies practical nurturing, financial wisdom, and the ability to create warm, abundant environments through a combination of hard work and genuine care.

This card calls you to embody the art of grounded abundance — the ability to create material security while maintaining warmth, generosity, and a deep connection to the natural world. The Queen of Pentacles is the person whose home always feels welcoming, whose finances are always in order, and whose care for others is expressed through tangible acts of service rather than abstract sentiments.

Nurture your world with practical love. Cook the meal, balance the budget, tend the garden, create the environment where people feel safe, fed, and cared for. The Queen's gift is understanding that love is a verb, and that the most profound expressions of devotion often come in the form of a warm dinner, a well-kept home, or a savings account that ensures the people you love will be protected.""",

        "pentacles_14" to """The King of Pentacles sits upon a throne adorned with bull carvings, draped in a robe embroidered with grapes and vines. He holds a golden pentacle in one hand and a scepter in the other, and his feet rest on more pentacles. The castle and the garden behind him represent the empire he has built through decades of patient, shrewd, and principled stewardship.

You are being called to lead in the material realm — to make financial decisions, business strategies, or practical plans with the authority and wisdom of someone who understands that real wealth is built slowly, managed carefully, and shared generously. The King of Pentacles does not take reckless risks; he takes calculated ones, always ensuring that the foundation is secure before expanding.

Build your empire with integrity. The King's wealth is not just monetary — it is the accumulated trust, reputation, and respect of someone who has always delivered on their promises and treated people fairly. Make decisions that are not just profitable but sustainable. Invest in quality, pay people what they are worth, and remember that the most successful enterprises are the ones built on honest ground. Your legacy is not your balance sheet; it is the world you created and the lives you improved along the way."""
    )
}
