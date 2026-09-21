package com.orbitara.astrology.data

/**
 * Behavioural interpretation library, keyed to placements that are actually computed.
 *
 * ## Why this exists
 *
 * The previous dossier builder produced a paragraph like this for page 3:
 *
 *     "You ($you) naturally approach connection through an orientation shaped by $uSun:
 *      clarity, personal sovereignty, and internal loyalty"
 *
 * Everything after the colon is fixed. A Pisces and a Capricorn receive the same sentence with
 * a different word substituted into it, which means the document is not a reading of anyone —
 * it is a mail merge. Swap the buyer's name and it is sellable to a stranger, which is the
 * explicit failure the brief's final test names.
 *
 * This library is the fix. Every entry below is a *distinct* behavioural description of one
 * placement, written to the chain the brief specifies: placement, then what it looks like in
 * ordinary life, then the need underneath it, then what helps. No entry is a rotation of its
 * neighbour.
 *
 * ## What is deliberately absent
 *
 * There are no house interpretations and no ascendant behaviour here, because the compatibility
 * product collects a name and a date and nothing else — no birth time, therefore no houses and
 * no rising sign. There is no Moon *aspect* vocabulary for the same reason
 * ([CompatibilitySynastryEngine.computeAspects] excludes the Moon: it moves ~13 deg a day, so a
 * noon approximation carries an error larger than the orb). The Moon's *sign* is interpreted,
 * with the noon assumption disclosed, because it is stable for roughly two and a half days at a
 * time and is right far more often than not — but the report says so rather than implying a
 * precision it does not have.
 */
object PlacementInterpretations {

    /** One placement's meaning, as the four-part chain the report renders. */
    data class Reading(
        /** What the placement inclines the person toward. One sentence, no jargon. */
        val essence: String,
        /** Where a reader would actually notice it in their week. */
        val inDailyLife: String,
        /** The emotional need underneath the behaviour. */
        val need: String,
        /** One concrete thing that helps. Actionable, not aspirational. */
        val whatHelps: String,
    )

    private const val UNKNOWN_SIGN = "Aries"

    // ── VENUS: how a person gives and receives affection ───────────────────────
    //
    // Venus is the single most useful placement in a relationship reading, because it
    // describes the *mechanism* of feeling loved rather than the wish for it. Two people who
    // both want closeness can miss each other entirely if one reads it in words and the other
    // reads it in presence.

    private val VENUS: Map<String, Reading> = mapOf(
        "Aries" to Reading(
            essence = "You show love as pursuit — direct, immediate, and unembarrassed about wanting someone.",
            inDailyLife = "You text first. You suggest the plan. If you are interested, the other person rarely has to guess, and if you have gone quiet, something is wrong.",
            need = "To be chosen back with the same directness. Ambiguity reads to you as rejection even when it isn't.",
            whatHelps = "When you feel the urge to chase harder, say the direct thing instead: 'I want more of you than I'm getting.' The pursuit instinct is fine; unspoken it turns into pressure.",
        ),
        "Taurus" to Reading(
            essence = "You show love as steadiness — the same person on Tuesday as on the good day.",
            inDailyLife = "You remember how they take their coffee. You keep the plans you made a month ago. Grand gestures interest you less than a routine that holds.",
            need = "Physical presence and predictability. Sudden change, even good change, reads to your body as instability before your mind catches up.",
            whatHelps = "Say the reassurance out loud occasionally. You assume consistency speaks for itself; people who need words do not hear it.",
        ),
        "Gemini" to Reading(
            essence = "You show love as attention — you find the other person genuinely interesting and keep asking.",
            inDailyLife = "You send the link that made you think of them. Your affection lives in conversation, in-jokes, and the running commentary between you.",
            need = "Mental aliveness. Boredom hurts you more than conflict does, and a relationship that goes quiet feels to you like one that has ended.",
            whatHelps = "Stay through the dull stretch instead of going looking for stimulation elsewhere. Depth arrives after novelty leaves, and you are usually gone by then.",
        ),
        "Cancer" to Reading(
            essence = "You show love as care — noticing what someone needs slightly before they ask.",
            inDailyLife = "You feed people. You remember the hard anniversary. You track their mood the way most people track weather.",
            need = "To be let in, and to know the care is wanted rather than tolerated.",
            whatHelps = "Ask directly for what you give: 'Can you check in on me this week?' You give care fluently and request it almost never, then feel unseen.",
        ),
        "Libra" to Reading(
            essence = "You show love as attunement — adjusting toward the other person, often before you have checked what you wanted.",
            inDailyLife = "You are the one who suggests the restaurant they'd prefer. Conflict makes you conciliatory fast, sometimes faster than is honest.",
            need = "Harmony, and a partner who asks what you actually think rather than accepting the agreeable answer.",
            whatHelps = "Notice the moment you say 'either is fine.' Half the time it is true. The other half is where resentment starts, and it compounds silently.",
        ),
        "Scorpio" to Reading(
            essence = "You show love as depth — all of it or none, with very little comfortable middle.",
            inDailyLife = "You do not do small talk with people who matter. You notice everything, including what someone is not saying, and you remember it.",
            need = "Absolute honesty. You would rather hear something painful than be managed, and you can tell when you're being managed.",
            whatHelps = "Say the suspicion out loud early, while it is still a question. Held privately it hardens into certainty, and by then you're not asking, you're confirming.",
        ),
        "Sagittarius" to Reading(
            essence = "You show love as expansion — the person you love becomes someone you want to go somewhere with.",
            inDailyLife = "You make plans for next year. You want them to meet your friends, see the place you loved, and come along.",
            need = "Room. Affection that arrives as obligation stops feeling like affection to you almost immediately.",
            whatHelps = "Distinguish 'I need space' from 'I am leaving' out loud. You know the difference; the person watching you pack usually does not.",
        ),
        "Capricorn" to Reading(
            essence = "You show love as investment — time, effort, and practical weight, offered slowly.",
            inDailyLife = "You are not effusive early. You are present at the hard thing, handle what needs handling, and stay when it stops being fun.",
            need = "To be taken seriously, and for your effort to be recognised as the affection it is.",
            whatHelps = "Name the effort occasionally. 'I moved my week to be here' is not bragging; to someone who reads love in words, silence about it reads as indifference.",
        ),
        "Aquarius" to Reading(
            essence = "You show love as acceptance — you like people as they are and expect the same freedom in return.",
            inDailyLife = "You do not police a partner's choices. You are loyal but not clingy, and you can look detached at exactly the moment someone wanted you close.",
            need = "Independence without it being read as coldness, and a partner who can be a friend first.",
            whatHelps = "Move toward someone when they are upset, even if your instinct is to give them room. Your restraint is respect; it often lands as absence.",
        ),
        "Pisces" to Reading(
            essence = "You show love as merging — the boundary between your mood and theirs gets thin.",
            inDailyLife = "You absorb the emotional temperature of the room. You forgive early, sometimes before anything has actually changed.",
            need = "Tenderness, and someone who does not take the softness as an invitation to take more than they give.",
            whatHelps = "Before forgiving, ask what has actually changed. Your forgiveness is real; without that question it becomes a pattern rather than a choice.",
        ),
        "Leo" to Reading(
            essence = "You show love as warmth — generous, visible, and a little theatrical.",
            inDailyLife = "You make a fuss of birthdays. You praise people in front of others. Your affection is not subtle and is not meant to be.",
            need = "To be appreciated out loud. Being taken for granted lands harder on you than most, and you hate that it does.",
            whatHelps = "Ask for the appreciation rather than performing until it arrives. The performance works, which is the problem — it gets you applause when you wanted reassurance.",
        ),
        "Virgo" to Reading(
            essence = "You show love as usefulness — you fix, prepare, and anticipate.",
            inDailyLife = "You notice the thing that needs doing and do it. You give practical help rather than speeches, and you are quietly critical when you are anxious.",
            need = "To know the help is wanted, and to be loved on the days you are not being useful.",
            whatHelps = "When you catch yourself correcting something small, ask what you are actually worried about. The correction is rarely about the dishwasher.",
        ),
    )

    // ── MARS: how a person fights, wants, and asserts ──────────────────────────

    private val MARS: Map<String, Reading> = mapOf(
        "Aries" to Reading(
            essence = "You argue fast and forget fast.",
            inDailyLife = "You say it in the moment, at volume if necessary, and are genuinely ready to move on twenty minutes later.",
            need = "Directness. A partner who goes silent leaves you with nothing to push against, which you find unbearable.",
            whatHelps = "Give the other person the twenty minutes you don't need. Your recovery time is not universal, and treating it as universal is what turns your arguments into two arguments.",
        ),
        "Taurus" to Reading(
            essence = "You are slow to anger and immovable once there.",
            inDailyLife = "You absorb a great deal without comment, then reach a point past which nothing will shift you — not logic, not apology, not time.",
            need = "To not be rushed, and to not have your patience read as consent.",
            whatHelps = "Say the small irritation while it is small. You are so tolerant of the first nine that the tenth arrives as an eruption nobody saw coming.",
        ),
        "Gemini" to Reading(
            essence = "You argue with words, quickly, and often win in ways that cost you.",
            inDailyLife = "You can reframe anything mid-sentence. In conflict you get articulate rather than loud, which is more effective and sometimes more wounding.",
            need = "To be understood precisely. Being misquoted upsets you more than being disagreed with.",
            whatHelps = "Stop making the better argument for a moment and ask what they are feeling. You can usually win; winning is rarely what either of you needed.",
        ),
        "Cancer" to Reading(
            essence = "You withdraw rather than confront, and the withdrawal is the message.",
            inDailyLife = "You go quiet, tidy something, answer in short sentences. The hurt is visible from space and never stated.",
            need = "To be pursued gently when you have gone quiet — but to be asked, not interrogated.",
            whatHelps = "Name the retreat as it happens: 'I'm pulling back and I need an hour.' The retreat is legitimate; unexplained it looks like punishment.",
        ),
        "Leo" to Reading(
            essence = "You fight about respect, whatever the argument is nominally about.",
            inDailyLife = "You escalate when you feel dismissed, and you can be magnanimous within minutes if the other person concedes the point warmly.",
            need = "Dignity. You can lose an argument; you cannot be made small in one.",
            whatHelps = "Separate 'they disagreed' from 'they disrespected me.' Most of your worst arguments began with that conflation.",
        ),
        "Virgo" to Reading(
            essence = "You fight with specifics, and your specifics are usually accurate.",
            inDailyLife = "You come with examples, dates, and a pattern you noticed weeks ago. It is devastating and rarely feels fair to the person on the other end.",
            need = "To be taken seriously rather than told you are overthinking.",
            whatHelps = "Lead with the feeling before the evidence. The evidence makes your case; it also makes the other person a defendant.",
        ),
        "Libra" to Reading(
            essence = "You avoid conflict until avoidance costs more than the conflict would have.",
            inDailyLife = "You smooth, defer, and change the subject. Then something disproportionate comes out over something trivial.",
            need = "Peace that is real rather than maintained.",
            whatHelps = "Raise things at 3 out of 10 rather than waiting for 8. You are excellent in a calm conversation and poor in a crisis, so have the calm one.",
        ),
        "Scorpio" to Reading(
            essence = "You go quiet, go deep, and remember.",
            inDailyLife = "You rarely shout. You withdraw strategically, and you are capable of a coldness that is far more frightening than anger.",
            need = "Loyalty, tested and proven. Once you suspect betrayal the argument is no longer about the topic.",
            whatHelps = "Give the grievance a hearing before it becomes a verdict. Your judgements are usually sound and almost always delivered too late to be repaired.",
        ),
        "Sagittarius" to Reading(
            essence = "You say the blunt true thing and are surprised it landed hard.",
            inDailyLife = "You argue honestly, sometimes brutally, with no malice whatsoever — which is exactly why it is confusing to be on the other side of.",
            need = "Freedom to speak plainly, and a partner who does not make you tiptoe.",
            whatHelps = "Add the second sentence. 'That dress doesn't work' is honest; 'and I love the blue one on you' is the part you skipped, and it was true too.",
        ),
        "Capricorn" to Reading(
            essence = "You get cold and competent rather than loud.",
            inDailyLife = "In conflict you become efficient — solving, managing, controlling the situation. It reads as strength and functions as distance.",
            need = "Control over outcomes when things feel unstable.",
            whatHelps = "Admit the thing is upsetting before you fix it. Competence used as armour is still armour, and people can tell.",
        ),
        "Aquarius" to Reading(
            essence = "You detach and analyse, which infuriates people who wanted you present.",
            inDailyLife = "You rise above the argument and look at it from outside. Your read is often correct and almost always badly timed.",
            need = "Not to be emotionally coerced. Pressure makes you cooler, not warmer.",
            whatHelps = "Stay in the room at the temperature the other person is at, for five minutes, before offering the aerial view.",
        ),
        "Pisces" to Reading(
            essence = "You dissolve rather than fight — apologise, absorb, or disappear.",
            inDailyLife = "You concede quickly to end the discomfort, then feel the unfairness of it days later with no way back into the conversation.",
            need = "Gentleness, and to not be steamrolled by someone more certain than you.",
            whatHelps = "Say 'I need to think and come back to this' instead of apologising to end it. It buys you the time to find out what you actually think.",
        ),
    )

    // ── MERCURY: how a person communicates ─────────────────────────────────────

    private val MERCURY: Map<String, Reading> = mapOf(
        "Aries" to Reading("You say it immediately and unedited.", "You interrupt, you think out loud, and your first draft is spoken.", "To be heard now, not scheduled in.", "Flag it as a draft: 'thinking aloud, not a conclusion.'"),
        "Taurus" to Reading("You speak slowly and mean what you said.", "You take a long pause before answering, and you dislike being hurried through a decision.", "Time to reach the answer rather than produce one.", "Say 'I need a day' rather than going silent — the silence gets read as disagreement."),
        "Gemini" to Reading("You talk to think, and you change your mind mid-sentence.", "You have four tabs open in conversation and can hold all of them. It looks like inconsistency from outside.", "Movement. A slow conversation is physically uncomfortable.", "Mark conclusions explicitly: 'this one I actually mean.'"),
        "Cancer" to Reading("You speak in mood more than in content.", "You communicate a great deal through tone, timing, and what you leave out. Your 'fine' has a range.", "To be read accurately without having to spell it out.", "Spell it out anyway, once. Most people are worse at reading you than you assume."),
        "Leo" to Reading("You speak warmly and with an audience in mind.", "You're a good storyteller and a generous one. You can also take a correction as a downgrade in public.", "Warmth in return, and not to be corrected in front of others.", "Ask for the note privately: 'tell me after, not in front of them.'"),
        "Virgo" to Reading("You are precise and you notice the error.", "You correct small inaccuracies almost reflexively, which reads as pedantry when you meant accuracy.", "To get it right.", "Ask 'does this matter?' before correcting. Often it genuinely doesn't, and the relationship costs more than the fact is worth."),
        "Libra" to Reading("You phrase things to keep the peace.", "You soften, hedge, and present both sides — sometimes so evenly that nobody knows your position.", "Not to be the cause of friction.", "State the preference once, plainly, before offering the balanced view."),
        "Scorpio" to Reading("You say little and mean all of it.", "You hold back information as a matter of instinct, and you ask questions you already know the answer to.", "To not be lied to, in any size.", "Ask the real question directly rather than testing. The test usually damages more than the answer would."),
        "Sagittarius" to Reading("You are frank, funny, and occasionally tactless.", "You exaggerate for effect and are genuinely startled when someone took the exaggeration literally.", "To speak without editing yourself.", "Check the landing when it mattered: 'that came out blunter than I meant.'"),
        "Capricorn" to Reading("You are economical and understated.", "You say less than you think, and you dislike emotional conversation that has no resolution in sight.", "Conversation that goes somewhere.", "Allow one that doesn't. Some things need airing before they need solving."),
        "Aquarius" to Reading("You are conceptual and a little impersonal.", "You'd rather discuss the principle than the incident, which can feel like a dodge to the person holding the incident.", "Intellectual honesty.", "Address the specific event first. The principle will still be there afterwards."),
        "Pisces" to Reading("You speak in impressions rather than points.", "You circle a feeling rather than name it, and you can be genuinely hard to pin down on what you want.", "To not be cross-examined.", "Offer one concrete sentence per conversation: 'the thing I actually want is ___.'"),
    )

    // ── MOON: emotional needs and recovery ─────────────────────────────────────
    //
    // Interpreted by sign only, and disclosed as such. See the class note.

    private val MOON: Map<String, Reading> = mapOf(
        "Aries" to Reading("You feel things fast and move through them fast.", "Upset arrives at full volume and is often gone by evening.", "To react without being told you are overreacting.", "Ask for ten minutes before responding to anything that stung."),
        "Taurus" to Reading("You settle slowly and unsettle slowly.", "Comfort is physical for you — food, familiar places, the same blanket. Upheaval takes weeks to metabolise.", "Stability, and warning before change.", "Ask for the heads-up: 'tell me before, not as it happens.'"),
        "Gemini" to Reading("You process by talking it through.", "You need to say it out loud several times, in slightly different words, before you know what you feel.", "A listener, not a solver.", "Say 'I'm thinking aloud, don't fix it' at the start."),
        "Cancer" to Reading("You feel everything and remember the feeling.", "Your moods have tides. Old hurts resurface with their original intensity years later.", "Safety, and not to be made to justify a feeling.", "Name the tide when you're in it: 'this is a low week, it isn't about you.'"),
        "Leo" to Reading("You need to matter to someone, visibly.", "Being overlooked wounds you quickly, and you'd rather be argued with than ignored.", "Recognition, warmly given.", "Ask for it plainly instead of escalating until you get noticed."),
        "Virgo" to Reading("You manage anxiety by doing.", "When upset you clean, list, organise, optimise. The tidying is the tell.", "Order, and permission to be imperfect.", "Let someone see the mess once. The performance of coping is lonelier than the coping."),
        "Libra" to Reading("Your equilibrium depends on the room being okay.", "Tension between other people affects you physically, even when it has nothing to do with you.", "Peace, and a fair hearing.", "Leave the room sometimes. You are not required to hold it together."),
        "Scorpio" to Reading("You feel deeply and privately.", "You process alone, thoroughly, and emerge with a conclusion rather than a conversation.", "Trust, earned and unbroken.", "Share the process once, not just the verdict. The verdict arrives as a fact and leaves no room."),
        "Sagittarius" to Reading("You need motion to feel well.", "When low you want out — a trip, a change, a new plan. Confinement makes everything worse.", "Room to move, literally.", "Go for the walk before the conversation, not instead of it."),
        "Capricorn" to Reading("You cope by carrying it.", "You handle hard things competently and rarely mention the cost until well afterwards.", "To be relied upon — and occasionally relieved.", "Tell one person while it is happening, not after it's resolved."),
        "Aquarius" to Reading("You step back from your own feelings to look at them.", "You can describe your emotional state with unusual accuracy and still not be in it.", "Space, and not to be pressed for intimacy on demand.", "Come back within a day. The distance helps you and reads as abandonment to others."),
        "Pisces" to Reading("You absorb other people's weather.", "You often cannot tell whose mood you're in, and you need solitude to find out.", "Quiet, and gentleness.", "Ask 'is this mine?' before acting on a feeling you picked up in a room."),
    )

    // ── SUN: core identity ──────────────────────────────────────────────────────

    private val SUN: Map<String, Reading> = mapOf(
        "Aries" to Reading("You are built to start things.", "You have more beginnings than finishes, and more energy than patience.", "A challenge that is yours.", "Pick one thing to finish this season, even badly."),
        "Taurus" to Reading("You are built to sustain things.", "You are hard to start and almost impossible to stop, which is a strength until it is a rut.", "Security you can feel.", "Change one small thing deliberately, so change stays something you do rather than something done to you."),
        "Gemini" to Reading("You are built to connect ideas.", "You are curious, quick, and scattered, and you know more about more things than nearly anyone you meet.", "Variety and mental company.", "Finish one thread before opening the next. You lose more to abandonment than to difficulty."),
        "Cancer" to Reading("You are built to care for what is yours.", "You form deep attachments to people and places, and you defend them fiercely.", "Belonging.", "Let someone care for you badly rather than doing it yourself perfectly."),
        "Leo" to Reading("You are built to be seen.", "You are generous, warm, and more sensitive to indifference than you let on.", "To matter.", "Give the credit away once and notice it costs you nothing."),
        "Virgo" to Reading("You are built to improve things.", "You see what's wrong immediately, in work and in yourself, and the inner critic is louder than the outer one.", "Usefulness, and a standard met.", "Let one thing be good enough on purpose and observe that the sky holds."),
        "Libra" to Reading("You are built for relationship.", "You think through others, decide with others, and can lose track of your own preference entirely.", "Balance, and beauty.", "Decide one thing this week with no consultation."),
        "Scorpio" to Reading("You are built to go deep.", "You do not do surfaces. You want the truth of a thing even when it costs you comfort.", "Intensity and trust.", "Tell someone something before you're certain of them. That's the risk you avoid."),
        "Sagittarius" to Reading("You are built to expand.", "You need a horizon — a trip, a subject, a belief — and you shrink without one.", "Meaning and freedom.", "Commit to one thing long enough to get past the interesting part."),
        "Capricorn" to Reading("You are built to build.", "You are patient with long timelines and impatient with people who aren't.", "Respect, and something to show for the effort.", "Take the credit out loud once. You have been waiting for it to be offered."),
        "Aquarius" to Reading("You are built to see differently.", "You are the person in the room who notices the assumption everyone else is standing on.", "Autonomy.", "Let yourself belong to something ordinary without irony."),
        "Pisces" to Reading("You are built to feel across boundaries.", "You are porous, imaginative, and easily flooded by other people.", "Beauty, meaning, and rest.", "Protect one hour a day that belongs to nobody else."),
    )

    // ── JUPITER: where and how a person expands, seeks wisdom, and finds grace ───────────

    private val JUPITER: Map<String, Reading> = mapOf(
        "Aries" to Reading("You expand through courage and initiative.", "You back yourself in high-risk beginnings. You'd rather gamble on your own instincts than follow a safe playbook.", "Autonomy in adventure, and challenges that test your mettle.", "Anchor bold starts with stamina. The thrill is in launching; the actual blessing arrives when you stay to harvest."),
        "Taurus" to Reading("You expand through deliberate cultivation and tangible abundance.", "You invest in quality, comfort, and physical security. You grow best when surrounded by stability and sensory beauty.", "Tangible evidence of growth and peace in your sanctuary.", "Take one calculated risk with your resources. Your caution protects you, but extreme caution becomes a cage."),
        "Gemini" to Reading("You expand through insatiable curiosity and connecting ideas.", "You read widely, ask disarming questions, and synthesize concepts from unrelated fields into fresh wisdom.", "Intellectual room to breathe and diverse conversational partners.", "Deepen one study before pivoting to the next. Breadth gives you agility; depth gives you authority."),
        "Cancer" to Reading("You expand through emotional hospitality and protective care.", "Your intuition for what others need creates instant trust. You make people feel like they belong.", "A sacred home base that feels emotionally inviolable.", "Set clear boundaries on your generosity. Feeding everyone leaves you depleted if you forget to feed yourself."),
        "Leo" to Reading("You expand through creative radiance and generous leadership.", "You lead with warmth, magnanimity, and dramatic heart. People feel more confident simply standing in your presence.", "To express your gifts without having to apologize for being seen.", "Celebrate others' milestones with the same fervor as your own. True royalty creates equals, not subjects."),
        "Virgo" to Reading("You expand through sacred craft and practical service.", "You optimize, heal, and bring order to chaos. You show mastery in doing small things impeccably.", "To feel genuinely useful and to see systems run smoothly.", "Celebrate messy progress. Perfectionism is fear dressed as a high standard; allow room for human error."),
        "Libra" to Reading("You expand through diplomacy, justice, and elevated partnership.", "You are a natural mediator. You see the merit in both sides and create bridges where others see walls.", "Aesthetic beauty, mutual respect, and reciprocal partnerships.", "Take a stand even if it disrupts the surface peace. Authentic harmony requires truth, not avoidance."),
        "Scorpio" to Reading("You expand through psychological depth and transformative truth.", "You see beneath social masks. You are drawn to intense, hidden, and regenerative experiences.", "Unconditional truth and emotional authenticity in all commitments.", "Practice conscious forgiveness. Holding grudges traps your power in the past; release is your true rebirth."),
        "Sagittarius" to Reading("You expand through cosmic vision, philosophy, and uncharted horizons.", "You possess infectious optimism and a hunger for meaning. You view life as an open-ended pilgrimage.", "Philosophical freedom and the space to explore without dogma.", "Commit to the local journey. Chasing distant horizons can be a sophisticated escape from everyday responsibility."),
        "Capricorn" to Reading("You expand through disciplined mastery and building lasting institutions.", "You respect time, structure, and legacy. You earn your luck through relentless, steady preparation.", "Real-world competence and visible achievement that withstands time.", "Allow joy during the ascent, not just at the summit. The milestone is momentary; the climb is your life."),
        "Aquarius" to Reading("You expand through visionary reform and collective evolution.", "You champion unconventional ideas and egalitarian communities. You think 50 years ahead of your peers.", "Freedom to break tradition and build a more equitable future.", "Connect to individual humans, not just 'humanity'. Large ideals stay sterile without personal empathy."),
        "Pisces" to Reading("You expand through boundless compassion and mystic imagination.", "You perceive subtle currents and spiritual dimensions. Your creativity flows when you surrender control.", "Transcendence, artistic solitude, and emotional gentleness.", "Anchor your visions in tangible daily routines. The mystic without an anchor gets carried away by the tide.")
    )

    // ── SATURN: where life demands discipline, accountability, and earned mastery ────────

    private val SATURN: Map<String, Reading> = mapOf(
        "Aries" to Reading("Your lesson is patience in initiation.", "You fear hesitation yet hit walls when rushing. You are challenged to develop strategic, sustained discipline.", "Self-reliance forged through earned, steady triumphs.", "Measure success by endurance rather than instant victory. The race belongs to the one who paces."),
        "Taurus" to Reading("Your lesson is inner self-worth beyond material security.", "Anxiety about resources makes you hold on too tight. You learn that true stability is within.", "Unshakeable values that do not fluctuate with bank balances.", "Practice conscious giving. Holding resources with an open hand proves you trust your ability to generate more."),
        "Gemini" to Reading("Your lesson is mental rigor and focused communication.", "You fear being seen as superficial or uninformed. You are challenged to master one discipline deeply.", "Clarity of communication and mental accountability.", "Silence the noise. Dedicate uninterrupted time to single-tasking; quiet focus is your alchemy."),
        "Cancer" to Reading("Your lesson is emotional self-parenting and internal safety.", "You fear emotional vulnerability and may wear a hard shell to protect your soft interior.", "Deep safety that you grant to yourself before asking it of others.", "Let your guard down with trusted allies. Armor protects you from injury, but it also starves you of warmth."),
        "Leo" to Reading("Your lesson is authentic sovereignty without need for applause.", "You feel heavy pressure around performance and being recognized. You fear being ordinary.", "Internal confidence that needs no audience to know its worth.", "Create quietly without sharing the process. When your art satisfies your own soul, public opinion loses its grip."),
        "Virgo" to Reading("Your lesson is grace in imperfection and sustainable craft.", "You carry a chronic feeling that things are never quite clean or correct enough. Worry burns energy.", "Permission to be human and to rest without guilt.", "Adopt the rule of 80%: ship the work when it is solidly good. The final 20% is perfectionism wasting time."),
        "Libra" to Reading("Your lesson is relational integrity over artificial peace.", "You fear conflict so much you sacrifice your own needs, breeding silent resentment.", "Real partnership built on mutual truth and clear contracts.", "Voice disagreement early. A relationship that breaks from an honest boundary was already broken."),
        "Scorpio" to Reading("Your lesson is surrendered trust over defensive control.", "You hold grievances tightly and maintain hyper-vigilance. Trust is given slowly, if at all.", "Psychological sovereignty and safe vulnerability.", "Let people show you who they are without setting traps. Control is an illusion; discernment is your true shield."),
        "Sagittarius" to Reading("Your lesson is lived ethics over sweeping philosophy.", "You struggle with dogmatism or spiritual cynicism when the world fails to match your high expectations.", "A worldview tested by real-world adversity, not theory.", "Practice what you preach in the mundane details. Wisdom is lived truth, not recited dogma."),
        "Capricorn" to Reading("Your lesson is softened authority and carrying responsibility with grace.", "You felt adult responsibilities early in life. You are hyper-competent and rarely ask for help.", "To be valued for who you are, not solely for what you produce or achieve.", "Delegate and ask for help. Carrying everything yourself is not nobility; it is fear of losing control."),
        "Aquarius" to Reading("Your lesson is belonging to the collective without detachment.", "You fear conformity and can isolate yourself in intellectual superiority or detachment.", "Community that respects your uniqueness while keeping you connected.", "Show your human flaws to your tribe. People connect to vulnerability, not your intellectual armor."),
        "Pisces" to Reading("Your lesson is spiritual boundaries and grounded compassion.", "You absorb suffering and struggle to say 'no'. You escape into fantasy when reality gets cold.", "Firm energetic containers to protect your psychic gifts.", "Say 'no' as a spiritual practice. Setting a clean boundary is an act of love for yourself and the other.")
    )

    // ── URANUS: where you break patterns, innovate, and claim radical originality ─────────

    private val URANUS: Map<String, Reading> = mapOf(
        "Aries" to Reading("You liberate through impulsive breakthroughs.", "You shatter inertia with sudden, daring moves that shock more conventional peers.", "Absolute freedom of action.", "Warn your collaborators before you change course mid-flight."),
        "Taurus" to Reading("You liberate through revolutionizing values and physical security.", "You disrupt established habits around money, food, or possessions to build true autonomy.", "Self-sovereignty independent of material systems.", "Ground your disruptions slowly so you don't destroy your own foundation."),
        "Gemini" to Reading("You liberate through electric thought and paradigm shifts.", "Your mind moves at lightning speed, connecting disparate insights ahead of everyone else.", "Freedom of expression without censorship.", "Slow down your speech so others have time to follow your orbit."),
        "Cancer" to Reading("You liberate through redefining family and emotional belonging.", "You break ancestral cycles and establish unconventional emotional support structures.", "Freedom to feel without traditional expectations.", "Honor where you came from even while rewriting your family script."),
        "Leo" to Reading("You liberate through radical creative self-expression.", "You express yourself unconventionally and refuse to shrink to fit societal molds.", "Freedom to be authentically visible.", "Share the spotlight with other rebels and visionaries."),
        "Virgo" to Reading("You liberate through reinventing daily work and holistic health.", "You design eccentric, highly efficient personal workflows and holistic healing methods.", "Freedom from rigid corporate or medical routines.", "Keep your methods practical enough to sustain in ordinary life."),
        "Libra" to Reading("You liberate through non-traditional relationship dynamics.", "You challenge conventional relationship norms, valuing egalitarian friendship over possessiveness.", "Relational freedom without codependency.", "Communicate your need for space before your partner interprets it as disinterest."),
        "Scorpio" to Reading("You liberate through psychological liberation and taboo-breaking.", "You dismantle hidden power dynamics and confront uncomfortable truths directly.", "Absolute psychological freedom.", "Channel your volcanic insights into healing rather than burning bridges."),
        "Sagittarius" to Reading("You liberate through borderless exploration and unconventional truths.", "You reject conventional dogmas in favor of lived, experimental philosophies.", "Freedom to roam physically and intellectually.", "Anchor your revelations with practical commitments."),
        "Capricorn" to Reading("You liberate through restructuring outdated institutions.", "You see where hierarchies have grown brittle and design innovative structural alternatives.", "Freedom to build on your own terms.", "Respect the foundations that worked before replacing them with new blueprints."),
        "Aquarius" to Reading("You liberate through electric humanitarian vision and cosmic insight.", "You operate as an agent of the future, unburdened by traditional social expectations.", "Total intellectual and social sovereignty.", "Remember that real human connection requires emotional warmth, not just visionary ideals."),
        "Pisces" to Reading("You liberate through mystical awakening and dissolving illusions.", "You tap into collective dreams and spiritual movements that transcend the material world.", "Freedom to merge with higher consciousness.", "Maintain clean daily anchors so spiritual sensitivity doesn't lead to dissociation.")
    )

    // ── NEPTUNE: where you dream, surrender, dissolve, and touch the transcendent ─────────

    private val NEPTUNE: Map<String, Reading> = mapOf(
        "Aries" to Reading("You dream through pioneering spiritual visions.", "You are inspired to fight for ideals and defend vulnerable dreams with spiritual zeal.", "A noble cause that transcends personal ego.", "Ground your idealism before launching crusades based on incomplete facts."),
        "Taurus" to Reading("You dream through sensory grace and earthly sanctuary.", "You bring poetic, spiritual warmth into tangible spaces, gardens, and music.", "Physical peace and sanctuary from the harsh noise of the world.", "Separate spiritual detachment from neglecting necessary financial realities."),
        "Gemini" to Reading("You dream through poetic language and intuitive perception.", "You communicate through metaphor, rhythm, and intuitive hunches that bypass logic.", "Subtle mental connection without rigid definitions.", "Clarify agreements in writing when precision is required."),
        "Cancer" to Reading("You dream through ancestral memory and oceanic empathy.", "You hold immense psychic sensitivity to the feelings and memories of those you cherish.", "Sacred sanctuary and emotional unconditional love.", "Cleanse your energetic space regularly to release grief that is not yours."),
        "Leo" to Reading("You dream through mythic romance and theatrical magic.", "You bring glamour, artistic soul, and romantic idealism into everything you touch.", "To be loved with fairy-tale devotion.", "Distinguish between the real human before you and the fantasy you projected onto them."),
        "Virgo" to Reading("You dream through humble devotion and healing arts.", "You bring spiritual intention into detailed service, herbalism, and daily care.", "Purity of purpose and quiet usefulness.", "Forgive the flaws in yourself and others; perfection is not of this world."),
        "Libra" to Reading("You dream through transcendent beauty and idealized partnership.", "You seek the divine in art, music, and the sacred reflection of a beloved.", "Soulmate harmony and aesthetic grace.", "Accept the mundane negotiations of love alongside the poetry."),
        "Scorpio" to Reading("You dream through deep spiritual alchemy and psychic surrender.", "You perceive unseen dimensions, occult currents, and hidden emotional rebirth.", "Absolute spiritual merging and emotional truth.", "Release the temptation to use psychological insight as a weapon of defense."),
        "Sagittarius" to Reading("You dream through universal spirituality and mystical horizons.", "You seek the unified truth that underlies all religious and philosophical traditions.", "Cosmic faith and boundless spiritual meaning.", "Ground your spiritual wanderlust in grounded community service."),
        "Capricorn" to Reading("You dream through manifesting visions into tangible stone.", "You possess the rare gift of anchoring idealistic dreams into durable real-world structures.", "To leave behind a legacy of enduring beauty and integrity.", "Do not sacrifice your inner soul life solely for tangible worldly output."),
        "Aquarius" to Reading("You dream through collective utopia and spiritual egalitarianism.", "You envision a world united by cosmic awareness, empathy, and collective progress.", "Spiritual fellowship and universal brotherhood.", "Honor individual human messiness as part of the sacred whole."),
        "Pisces" to Reading("You dream through oceanic communion with the divine source.", "You exist in close proximity to the realm of music, dreams, poetry, and mystic oneness.", "Spiritual sanctuary and unconditional love.", "Establish firm daily boundaries to avoid being swept away by collective tides.")
    )

    // ── PLUTO: where you confront the shadow, transform, and access primal power ─────────

    private val PLUTO: Map<String, Reading> = mapOf(
        "Aries" to Reading("You transform through rebirth of will and primal courage.", "You regenerate when stripped of external support, discovering unstoppable survival instinct.", "Absolute sovereignty over your destiny.", "Channel volcanic drive into building rather than conquering."),
        "Taurus" to Reading("You transform through the destruction and rebirth of what you value.", "You are forced to release reliance on material security to discover unshakeable internal worth.", "Power that cannot be bought or confiscated.", "Trust that releasing what is dead clears fertile soil for true abundance."),
        "Gemini" to Reading("You transform through the power of forbidden knowledge and truth.", "You expose secrets and perceive the hidden psychological subtext beneath social speech.", "To know what is really being concealed.", "Use knowledge to heal and illuminate rather than manipulate."),
        "Cancer" to Reading("You transform through emotional purging and ancestral healing.", "You break deep generational patterns of trauma, control, and emotional survival.", "Emotional safety forged through absolute self-truth.", "Release ancient family burdens; they belong to the past, not your future."),
        "Leo" to Reading("You transform through the death and rebirth of the ego.", "You undergo trials that dismantle false pride, revealing genuine heart-centered sovereignty.", "Unborrowed authority and creative power.", "Lead by empowering others to shine rather than dominating the room."),
        "Virgo" to Reading("You transform through rigorous purification and deep somatic healing.", "You eliminate toxicity from body, mind, and workflow with surgical thoroughness.", "Complete mastery over your daily vessel and craft.", "Shift from obsessive control of details to trusting your body's natural wisdom."),
        "Libra" to Reading("You transform through the crucible of relationship dynamics.", "You confront deep themes of equality, power struggles, and projection in partnerships.", "Partnership that survives absolute truth.", "Refuse to surrender your sovereignty in exchange for peace."),
        "Scorpio" to Reading("You transform through total psychological death and resurrection.", "You are familiar with the underworld. You survive crises and emerge with increased magnetism and power.", "Absolute authenticity and fearless regeneration.", "Surrender the need to control. Your real power is in letting go and rising from the ash."),
        "Sagittarius" to Reading("You transform through the destruction and rebirth of belief systems.", "You shatter obsolete dogmas and reconstruct an unshakeable, battle-tested philosophy of life.", "Truth that survives every trial and doubt.", "Welcome honest doubt as the necessary furnace that refines real faith."),
        "Capricorn" to Reading("You transform through the collapse and rebuilding of worldly authority.", "You deconstruct corrupt hierarchies and rebuild structures with uncompromising integrity.", "Enduring power rooted in earned moral authority.", "Measure power by how many people you liberate, not how many you control."),
        "Aquarius" to Reading("You transform through revolutionary awakening and collective power.", "You participate in dismantling obsolete social paradigms to awaken collective empowerment.", "Total liberation from ideological control.", "Ground revolutionary zeal in personal empathy and humble service."),
        "Pisces" to Reading("You transform through spiritual surrender and dissolving the illusion of separation.", "You experience profound ego-death, discovering that your individual soul is one with the ocean of being.", "Transcendence and ultimate spiritual liberation.", "Anchor in the physical body; the mystic lives in both worlds simultaneously.")
    )

    // ── Lookup ────────────────────────────────────────────────────────────────

    fun venus(sign: String): Reading = VENUS[sign] ?: VENUS.getValue(UNKNOWN_SIGN)
    fun mars(sign: String): Reading = MARS[sign] ?: MARS.getValue(UNKNOWN_SIGN)
    fun mercury(sign: String): Reading = MERCURY[sign] ?: MERCURY.getValue(UNKNOWN_SIGN)
    fun moon(sign: String): Reading = MOON[sign] ?: MOON.getValue(UNKNOWN_SIGN)
    fun sun(sign: String): Reading = SUN[sign] ?: SUN.getValue(UNKNOWN_SIGN)
    fun jupiter(sign: String): Reading = JUPITER[sign] ?: JUPITER.getValue(UNKNOWN_SIGN)
    fun saturn(sign: String): Reading = SATURN[sign] ?: SATURN.getValue(UNKNOWN_SIGN)
    fun uranus(sign: String): Reading = URANUS[sign] ?: URANUS.getValue(UNKNOWN_SIGN)
    fun neptune(sign: String): Reading = NEPTUNE[sign] ?: NEPTUNE.getValue(UNKNOWN_SIGN)
    fun pluto(sign: String): Reading = PLUTO[sign] ?: PLUTO.getValue(UNKNOWN_SIGN)

    fun forPlanet(planet: String, sign: String): Reading? = when (planet) {
        "Sun" -> sun(sign)
        "Moon" -> moon(sign)
        "Mercury" -> mercury(sign)
        "Venus" -> venus(sign)
        "Mars" -> mars(sign)
        "Jupiter" -> jupiter(sign)
        "Saturn" -> saturn(sign)
        "Uranus" -> uranus(sign)
        "Neptune" -> neptune(sign)
        "Pluto" -> pluto(sign)
        else -> null
    }

    /** True when this library has genuine behavioural content for the planet. */
    fun covers(planet: String): Boolean =
        planet in setOf("Sun", "Moon", "Mercury", "Venus", "Mars", "Jupiter", "Saturn", "Uranus", "Neptune", "Pluto")

    // ── Element and modality synthesis ────────────────────────────────────────

    /**
     * What a shared or dominant element means for two people in practice.
     *
     * Element balance is one of the few things the engine computes across the *whole* chart
     * rather than a single placement, so it earns a genuine synthesis rather than a label.
     */
    fun elementDynamic(dominant: String, count: Int, total: Int): Reading = when (dominant) {
        "Fire" -> Reading(
            essence = "Between you there is more heat than ballast — $count of $total placements in fire.",
            inDailyLife = "You energise each other quickly. Plans get made fast, enthusiasm is mutual, and neither of you is the one saying 'let's wait and see.'",
            need = "Momentum, and someone who matches your appetite rather than managing it.",
            whatHelps = "Appoint a deliberate pause before big decisions — not because either of you is wrong, but because neither of you is the brake.",
        )
        "Earth" -> Reading(
            essence = "Between you there is more ground than spark — $count of $total placements in earth.",
            inDailyLife = "You build something workable. Bills get paid, plans hold, and the relationship has real infrastructure under it.",
            need = "Reliability, and tangible evidence that things are sound.",
            whatHelps = "Schedule the frivolous thing. Left to its own devices this pairing becomes efficient and slightly joyless, and neither of you will suggest the trip.",
        )
        "Air" -> Reading(
            essence = "Between you there is more thought than weather — $count of $total placements in air.",
            inDailyLife = "You talk well. The friendship underneath is real, and you can discuss almost anything, including the relationship itself.",
            need = "Mental company and room to think.",
            whatHelps = "Move toward each other physically when something is wrong. You will both reach for conversation, and some things do not resolve in language.",
        )
        "Water" -> Reading(
            essence = "Between you there is more depth than distance — $count of $total placements in water.",
            inDailyLife = "You read each other without explanation. The bond is intuitive and the moods are contagious, in both directions.",
            need = "Emotional safety, and to be understood without a full account.",
            whatHelps = "Say the obvious thing out loud sometimes. Understanding each other this well makes you both lazy about checking, and assumptions accumulate.",
        )
        else -> Reading(
            essence = "Your placements spread fairly evenly across the elements.",
            inDailyLife = "Neither of you dominates the temperature of the relationship. Different situations bring out different leaders.",
            need = "Flexibility, and the willingness to let whoever is better suited take the lead.",
            whatHelps = "Name who is leading on what, explicitly. Balance is an advantage only when it isn't mistaken for indecision.",
        )
    }

    /** Modality balance: how the pair handles starting, holding, and adapting. */
    fun modalityDynamic(cardinal: Int, fixed: Int, mutable: Int): Reading {
        val max = maxOf(cardinal, fixed, mutable)
        return when (max) {
            fixed -> Reading(
                essence = "You are both more fixed than flexible.",
                inDailyLife = "You commit hard and you dig in hard. Once either of you has taken a position, it takes a great deal to move it.",
                need = "To not be forced, on either side.",
                whatHelps = "Agree in advance on how you climb down. A phrase you both accept — 'I want to revisit this' — is worth more than being right.",
            )
            cardinal -> Reading(
                essence = "You are both starters.",
                inDailyLife = "There is no shortage of initiative here. There may be a shortage of follow-through, and two people used to leading do not automatically make a team.",
                need = "Agency, and not to be organised by someone else.",
                whatHelps = "Divide ownership explicitly rather than by instinct. Your friction is rarely about direction; it's about who decided.",
            )
            else -> Reading(
                essence = "You are both adaptable.",
                inDailyLife = "You accommodate each other easily and change plans without drama. What you lack is the person who insists.",
                need = "Room to adjust.",
                whatHelps = "Put the important things on a calendar. Two flexible people can defer something indefinitely without either ever saying no.",
            )
        }
    }
}
