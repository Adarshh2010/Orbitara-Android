package com.orbitara.astrology.data.match

/**
 * How each sign loves, written once and read two ways: as "you" in the reader's own chapter
 * and as "they" in their person's. Tokens carry the grammar:
 *
 *  - {they} {They} {them} {their} {Their} {themselves}: the person of this sign.
 *  - {you} {your}: the one they love, only ever as object or possessive, so a first name can
 *    stand in without breaking a verb.
 *
 * Singular "they" and "you" conjugate alike ("they love", "you love"), which is what lets one
 * paragraph serve both chapters. Nothing in here uses "they" for anyone else.
 */
object LoveSigns {

    data class Profile(
        val sign: String,
        /** The line that goes on the pull quote. */
        val tagline: String,
        /** Three quick facts for the little table: how fast they fall, how love shows, what they crave. */
        val falls: String,
        val shows: String,
        val craves: String,
        val opening: String,
        val falling: String,
        val needs: String,
        val hurt: String,
        val wayBack: String,
    )

    fun of(sign: String): Profile? = ALL[sign.trim().lowercase().replaceFirstChar { it.uppercase() }]

    /**
     * Resolves the tokens. [self] reads it as the reader ("you love"); otherwise as their person
     * ("they love"). [beloved] is named the first time they appear in each paragraph.
     */
    fun render(text: String, self: Boolean, beloved: String): String {
        var named = false
        val out = StringBuilder()
        val token = Regex("""\{(they|They|them|their|Their|themselves|you|your)\}""")
        var last = 0
        for (m in token.findAll(text)) {
            out.append(text, last, m.range.first)
            out.append(
                when (val t = m.groupValues[1]) {
                    "you" -> if (!self) "you" else if (!named) { named = true; beloved } else "them"
                    "your" -> if (!self) "your" else if (!named) { named = true; "$beloved's" } else "their"
                    else -> if (self) SELF.getValue(t) else t
                },
            )
            last = m.range.last + 1
        }
        out.append(text, last, text.length)
        return out.toString()
    }

    private val SELF = mapOf(
        "they" to "you", "They" to "You", "them" to "you",
        "their" to "your", "Their" to "Your", "themselves" to "yourself",
    )

    private val ALL: Map<String, Profile> = listOf(
        Profile(
            sign = "Aries",
            tagline = "Aries falls first, falls fast, and calls it a decision.",
            falls = "Fast, and on purpose",
            shows = "By doing, right now",
            craves = "To be chosen just as quickly",
            opening = "{They} love the way {they} do everything else: first, fast and out loud. There is no slow " +
                "fade-in. One day {they} are curious, and by the end of the week {they} have decided, and " +
                "{they} will say so, probably at a slightly inconvenient moment. Affection, for {them}, is a " +
                "verb. It looks like turning up, fixing the thing, picking the fight on someone else's behalf.",
            falling = "The tell is the chase. When {they} like someone, things start happening: plans appear, " +
                "messages arrive before the last one has been answered, and every small obstacle in the way " +
                "begins to look like a personal challenge {they} fully intend to win.",
            needs = "{They} need a partner who can keep up and who will push back. Easy agreement bores {them}; " +
                "a little resistance proves the other person is real. Underneath the speed is a simple wish: " +
                "to be wanted on purpose, chosen with the same certainty {they} gave.",
            hurt = "Hurt comes out of {them} as heat. The temper flares in a minute and, almost as quickly, it " +
                "is gone, which is why {they} can be honestly confused that the other person is still upset " +
                "about something {they} forgot an hour ago.",
            wayBack = "Directness brings {them} back. Say the true thing plainly, skip the hints, then do " +
                "something together that moves: a walk, a drive, a late run for food. {They} forgive faster " +
                "on their feet than on a sofa.",
        ),
        Profile(
            sign = "Taurus",
            tagline = "Taurus doesn't fall in love. Taurus settles into it, and stays.",
            falls = "Slowly, then completely",
            shows = "With food, touch and time",
            craves = "The same good thing, for years",
            opening = "{They} love slowly, and then completely. {They} take {their} time deciding, testing the " +
                "ground the way you test ice: one careful step, then another. But once {they} are in, it is " +
                "with the whole body, and the love becomes something to lean on, like a wall that was built " +
                "properly the first time.",
            falling = "The tell is food. When {they} start feeding someone, remembering how {your} tea is taken, " +
                "saving the last piece, cooking the thing mentioned once in passing back in March, that person " +
                "is already inside the circle.",
            needs = "{They} need steadiness: the same good thing, reliably, for a long time. Surprises unsettle " +
                "{them} more than {they} let on. Touch matters enormously. A hand on the back says more to " +
                "{them} than a page of feelings ever could.",
            hurt = "Hurt makes {them} go still. {They} do not slam doors; {they} simply stop moving towards the " +
                "other person, and the silence can outlast the argument by days. Underneath it sits one " +
                "stubborn question: can I trust this again?",
            wayBack = "Patience and the body bring {them} back. Not a speech, a gesture: the favourite meal, a " +
                "long hug that asks for nothing, an ordinary evening that feels safe again. Consistency is " +
                "the only apology {they} fully believe.",
        ),
        Profile(
            sign = "Gemini",
            tagline = "Gemini falls for a mind first, and the rest follows.",
            falls = "Mid-conversation",
            shows = "In messages, jokes and ideas",
            craves = "To never be bored",
            opening = "{They} love through conversation. The first kiss, for {them}, is usually a sentence: the " +
                "moment someone said something that made {them} laugh, or think, or argue happily until two " +
                "in the morning. The affection is quick, curious and playful, and it keeps changing shape, " +
                "which is exactly how {they} like it.",
            falling = "The tell is the messages. When {they} like someone, out come the voice notes, the " +
                "screenshots, the 'this made me think of you' at strange hours. {They} start sharing thoughts " +
                "while {they} are still having them.",
            needs = "{They} need a partner who stays interesting and stays interested. Variety is not a luxury " +
                "for {them}; it is oxygen. {They} also need room to wander around in {their} own head without " +
                "it being read as wandering away.",
            hurt = "Hurt makes {them} talk faster, or vanish. {They} either explain the feeling from six angles " +
                "at once, or go lightly, cleverly quiet, joking about everything except the one thing that " +
                "actually stung.",
            wayBack = "Curiosity brings {them} back. Ask what {they} were really thinking, then listen to all of " +
                "it. Bring a new idea, a new place, a reason to laugh. {They} return to the person who makes " +
                "life feel unfinished in the best possible way.",
        ),
        Profile(
            sign = "Cancer",
            tagline = "Cancer loves like a home: warm inside, guarded at the door.",
            falls = "Carefully, then for life",
            shows = "By looking after you",
            craves = "To feel safe enough to be soft",
            opening = "{They} love by looking after people. Before {they} say a word about feelings, {they} have " +
                "already noticed someone was cold, tired, quiet or hungry, and done something about it. The " +
                "love is protective and memory-keeping: the date, the song, the exact thing that was said on " +
                "the night it began.",
            falling = "The tell is the invitation inward. In love, {they} start letting someone see the soft " +
                "parts: the family stories, the old photographs, the real fears. Anyone who has been shown " +
                "{their} childhood has been let all the way in.",
            needs = "{They} need emotional safety above everything. Reassurance is not neediness for {them}; it " +
                "is how {they} know the floor is solid. Small, repeated signs of staying mean more to {them} " +
                "than one grand gesture.",
            hurt = "Hurt sends {them} sideways, like the crab. {They} pull back into the shell, go moody and " +
                "quiet, and wait to see whether anyone notices. Sometimes {they} test, a little, to see who " +
                "will come after {them}.",
            wayBack = "Tenderness brings {them} back. Come close, name the feeling for {them}, and never make " +
                "{them} argue for {their} own hurt. {They} soften the moment {they} feel held rather than " +
                "handled.",
        ),
        Profile(
            sign = "Leo",
            tagline = "Leo loves like a spotlight: warm, generous, and very hard to miss.",
            falls = "Boldly, in public",
            shows = "Generously and out loud",
            craves = "To be adored, and told so",
            opening = "{They} love generously and on purpose. In love, {they} put on a show of devotion: the big " +
                "birthday, the public compliment, the way someone gets introduced as if they were the best " +
                "news of the year. The heart is loyal and theatrical in equal measure, and both halves are " +
                "completely sincere.",
            falling = "The tell is pride. When {they} start showing someone off, posting {you}, telling every " +
                "friend, wanting that person on {their} arm, it is serious. {They} never put {their} name next " +
                "to anything {they} are not proud of.",
            needs = "{They} need to be adored, and to hear it. Admiration is not vanity for {them}; it is how " +
                "love reaches {them}. {They} also need a partner with a light of their own, someone who will " +
                "not disappear in the glow.",
            hurt = "Hurt shows up as wounded pride. Feeling overlooked, {they} go regal and cold, or turn the " +
                "drama up to check whether anyone is still watching. Under the roar is one plain fear: that " +
                "{they} were not special after all.",
            wayBack = "Specific praise brings {them} back. Not 'you're great', but the exact thing that is loved " +
                "about {them}, said out loud, ideally in front of someone. {They} forgive the person who makes " +
                "{them} feel seen again.",
        ),
        Profile(
            sign = "Virgo",
            tagline = "Virgo says 'I love you' by fixing your Wi-Fi.",
            falls = "Quietly, in the details",
            shows = "Through small, exact acts of care",
            craves = "To be useful, and thanked",
            opening = "{They} love through care that is practical, precise and quietly enormous. {They} will not " +
                "always say it, but {they} notice the phone on four percent, book the appointment that keeps " +
                "getting put off, and remember which painkiller actually works. Every small service is a love " +
                "letter in {their} language.",
            falling = "The tell is attention to detail. When {they} start learning someone's routines, " +
                "preferences and small daily inefficiencies, and quietly solving them, {they} have started " +
                "building a life around that person.",
            needs = "{They} need to feel useful and appreciated for it. Thanks matters to {them} far more than " +
                "{they} admit. {They} also need calm: a partner who keeps promises and never mistakes help for " +
                "criticism.",
            hurt = "Hurt turns inward and becomes analysis. {They} replay the conversation forty times, find the " +
                "flaw, often in {themselves}, and grow critical, tidy and distant until it is solved.",
            wayBack = "Specific thanks and a real plan bring {them} back. Thank {them} for the thing nobody " +
                "noticed. Then show the fix: the changed habit, the concrete step. Words are lovely; {they} " +
                "trust follow-through.",
        ),
        Profile(
            sign = "Libra",
            tagline = "Libra falls in love with the way two people look together.",
            falls = "Charmingly, and as a pair",
            shows = "With beauty, grace and gestures",
            craves = "Harmony, and an equal",
            opening = "{They} love in partnership. {They} are most {themselves} as half of a pair, and love brings " +
                "out the best of {them}: the charm, the fairness, the gift for making a room beautiful and a " +
                "person feel chosen. The romance is a little old-fashioned in the loveliest way: flowers, good " +
                "restaurants, a compliment timed to the second.",
            falling = "The tell is the 'we'. When {they} start saying 'we should go there' and 'we'd love that', " +
                "{they} have already pictured the two of you together, and {they} rather like the picture.",
            needs = "{They} need harmony, beauty and fairness. Raised voices rattle {them} for days. {They} need " +
                "to feel like an equal, consulted and considered, and a partner who helps {them} decide " +
                "without deciding for {them}.",
            hurt = "Hurt makes {them} keep the peace at {their} own expense. {They} smile, say it's fine, and " +
                "quietly keep score. The resentment surfaces later, beautifully phrased and very precise.",
            wayBack = "Fairness and grace bring {them} back. Acknowledge {their} side before making your own. " +
                "Lower the temperature, make the space lovely, go somewhere pretty. {They} return to balance " +
                "the way a compass needle returns to north.",
        ),
        Profile(
            sign = "Scorpio",
            tagline = "Scorpio doesn't do casual. Scorpio does everything, or nothing.",
            falls = "Deeply, and only once",
            shows = "With loyalty and total focus",
            craves = "The whole truth",
            opening = "{They} love with {their} whole depth. {They} do not hand out a heart; {they} hand over a " +
                "key, and only once. The love is intense, private and fiercely loyal. It wants the truth of a " +
                "person, the parts nobody posts, and it gives the same in return.",
            falling = "The tell is the look and the questions. Falling, {they} hold eye contact a beat too long " +
                "and ask what other people are too polite to ask. Anyone {they} have told a real secret to is " +
                "already in.",
            needs = "{They} need trust {they} can test, and honesty without edits. A half-truth feels like " +
                "betrayal to {them}. {They} need a partner who can hold intensity without flinching, and who " +
                "will never use {their} softness against {them}.",
            hurt = "Hurt makes {them} go quiet and very watchful. {They} withdraw, remember everything, and " +
                "decide privately whether it was a wound or a warning. The sting, when it comes, is exact.",
            wayBack = "Complete honesty brings {them} back. Tell the whole truth, the uncomfortable part " +
                "included, before {they} find it out. Then stay through the intensity. {They} forgive the " +
                "person who never made {them} guess.",
        ),
        Profile(
            sign = "Sagittarius",
            tagline = "Sagittarius loves you most when you're both going somewhere.",
            falls = "Laughing, mid-adventure",
            shows = "By sharing the world",
            craves = "Freedom, and someone to roam with",
            opening = "{They} love like an adventure. In love, {they} want to show someone things: the place, the " +
                "book, the idea, the street-food stall nobody else knows about. The affection is warm, funny " +
                "and wide open, and it is happiest in motion.",
            falling = "The tell is the plan. When {they} start making plans that include someone, a trip next " +
                "spring, a festival next year, {they} are picturing a future, which for {them} is the most " +
                "romantic thing there is.",
            needs = "{They} need freedom inside the relationship: room to grow, roam and change {their} mind. " +
                "{They} need honesty, even blunt honesty, and a partner who laughs easily and never mistakes " +
                "restlessness for doubt.",
            hurt = "Hurt makes {them} joke, then leave the room, sometimes the city. {They} reach for distance " +
                "and perspective, and can say something brutally honest on the way out of the door.",
            wayBack = "Lightness and truth bring {them} back. Say it straight, then make {them} laugh. Suggest " +
                "something new together: a road, a plan, a change of scene. {They} come home to the person " +
                "who never made home feel like a cage.",
        ),
        Profile(
            sign = "Capricorn",
            tagline = "Capricorn loves like they're building something to outlast them both.",
            falls = "After careful thought, for good",
            shows = "With time, effort and loyalty",
            craves = "Respect, and somewhere real to go",
            opening = "{They} love seriously. {They} do not fall carelessly; {they} weigh it, decide, and then " +
                "commit with the kind of reliability other signs only promise. The love is a long game: steady " +
                "effort, quiet sacrifices, and a dry sense of humour only the closest people ever get to see.",
            falling = "The tell is time. {Their} diary is precious, so when {they} start making room in it for " +
                "someone, moving work around, keeping weekends free, making introductions to the people who " +
                "matter, that person is being taken very seriously indeed.",
            needs = "{They} need respect and reliability. {They} need {their} ambitions taken seriously and the " +
                "relationship to be going somewhere real. Under the composure, {they} also need someone who " +
                "lets {them} stop being responsible for one evening.",
            hurt = "Hurt makes {them} retreat into work and control. {They} go formal and busy, keep the feelings " +
                "behind a very professional door, and act as though everything is handled. It usually is not.",
            wayBack = "Respect and steadiness bring {them} back. Show up when promised. Acknowledge what {they} " +
                "carry. Then give {them} permission to put it down: a quiet dinner, no agenda. {They} soften " +
                "for the person who proves, over time, that the staying is real.",
        ),
        Profile(
            sign = "Aquarius",
            tagline = "Aquarius loves you as a person first, and means it as the highest compliment.",
            falls = "As a friend first",
            shows = "With loyalty, ideas and honesty",
            craves = "Space, and no rules about who to be",
            opening = "{They} love as a friend first. The best romance, for {them}, is a meeting of minds between " +
                "two people who stay fully themselves. The affection is unusual, loyal and a little cool on the " +
                "surface, but the friendship underneath is built to last.",
            falling = "The tell is the invitation into {their} world of ideas. When {they} start sharing the odd " +
                "theories, the causes, the strange playlists, and actually want an opinion back, {they} have " +
                "chosen someone.",
            needs = "{They} need space, independence and a partner who never tries to make {them} ordinary. " +
                "{They} need intellectual respect, room for friends and causes, and a love that does not feel " +
                "like a contract.",
            hurt = "Hurt makes {them} go cool and logical. {They} detach, analyse the situation as if it " +
                "happened to someone else, and may disappear into friends or projects until {they} have " +
                "worked it out.",
            wayBack = "Freedom and honesty bring {them} back. Talk it through as equals, without drama or " +
                "ultimatums. Give {them} space, and trust {them} with it. {They} return to the person who " +
                "never asked {them} to be anyone else.",
        ),
        Profile(
            sign = "Pisces",
            tagline = "Pisces falls for who you could be, and somehow helps you become it.",
            falls = "Softly, and all at once",
            shows = "With tenderness and imagination",
            craves = "Gentleness, and a shared dream",
            opening = "{They} love with imagination and tenderness. In love, {they} see the best version of a " +
                "person, sometimes before that person does, and love that version into being. The affection " +
                "is gentle, romantic and intuitive: {they} often know how someone feels before a word is said.",
            falling = "The tell is the dreaming. When {they} start sending songs that 'sound like you', writing " +
                "little notes, and describing a future that plays like a film, {they} have already fallen, " +
                "softly and completely.",
            needs = "{They} need depth and gentleness. Harshness bruises {them} for a long time. {They} need a " +
                "partner who honours {their} sensitivity, makes room for moods and dreams, and keeps one foot " +
                "on the ground for two.",
            hurt = "Hurt makes {them} drift. {They} escape into music, sleep, daydreams, a friend's sympathy. " +
                "{They} may forgive too quickly on the outside while the hurt keeps swimming underneath.",
            wayBack = "Gentleness brings {them} back. Speak softly, hold {them}, and say out loud how much " +
                "{they} matter, in words {they} can keep. {They} return to the person who makes the real world feel as kind as " +
                "the one {they} dream about.",
        ),
    ).associateBy { it.sign }
}
