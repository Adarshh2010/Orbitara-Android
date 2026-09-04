package com.orbitara.astrology.data

/**
 * Handcrafted prose for the compatibility report PDF.
 *
 * Every paragraph here was written by hand, not generated. The report PDF assembles
 * them from the reading's scores, aspects, and elements so the document reads like a
 * letter from someone who knows both people — never like a horoscope column and never
 * like a machine wrote it.
 *
 * The text is intentionally warm, specific, and grounded. It names real behaviour
 * rather than vague cosmic forces, and it speaks to two people in particular rather
 * than to a sign in general.
 */
object CompatibilityPoetry {

    // ── Facet Deep-Dives ─────────────────────────────────────────────────────

    data class FacetProse(
        val heading: String,
        val high: String,
        val mid: String,
        val low: String,
    ) {
        fun forScore(score: Int): String = when {
            score >= 88 -> high
            score >= 76 -> mid
            else -> low
        }
    }

    val passion = FacetProse(
        heading = "Passion — The Pull Between You",
        high = "This is the kind of attraction that does not need engineering. " +
            "You felt it before either of you had decided anything, and it has not dimmed " +
            "since. The danger is not that the spark goes out — it is that you mistake " +
            "intensity for compatibility and skip the slower work of knowing each other. " +
            "But the fire is real, and it is yours.",
        mid = "The chemistry between you is a slow-burning thing, the kind that " +
            "surprises you on an ordinary Tuesday rather than announcing itself on " +
            "the first date. It deepens with familiarity rather than fading into it. " +
            "What you build together will outlast what merely ignites, and there is " +
            "a quiet confidence in that.",
        low = "Passion here is not absent — it is patient. It arrives in gestures " +
            "rather than grand declarations, in the hand on the shoulder rather than " +
            "the swept-off-feet. The couples who last longest often start here: with " +
            "warmth instead of wildfire, so there is something left to burn when the " +
            "years have had their say.",
    )

    val trust = FacetProse(
        heading = "Trust — What You Can Lean On",
        high = "You would both rather be told the difficult thing than be " +
            "protected from it. That instinct — to choose honesty over comfort — " +
            "is rarer than it sounds, and it is the reason your bond can carry weight " +
            "that other couples quietly rearrange their lives to avoid. You trust each " +
            "other with the version of yourselves that is not ready yet.",
        mid = "Trust between you is earned rather than assumed, which means it " +
            "has an actual foundation underneath it. You do not hand over your whole " +
            "self on faith; you hand it over piece by piece, and each piece that is " +
            "held carefully makes the next one easier. The pace is the point. What is " +
            "built this slowly tends to be built to last.",
        low = "This is the axis that asks the most of you both. Reassurance is " +
            "not a sign of weakness here — it is maintenance, the same way watering " +
            "a garden is not a sign that the soil is bad. Say the obvious thing out " +
            "loud. Say it again next week. The bond can carry real weight once the " +
            "foundation is set; it just needs to be set deliberately.",
    )

    val communication = FacetProse(
        heading = "Communication — How You Hear Each Other",
        high = "You finish each other's reasoning, not just each other's sentences. " +
            "There is a shorthand between you that other people in the room can feel — " +
            "a glance that replaces a paragraph, a pause that says more than an argument " +
            "would. You understand what the other person means, even when what they said " +
            "was not exactly it.",
        mid = "You talk well when the weather is fair. Under pressure, one of you " +
            "tends to go quiet and the other tends to fill the silence with words " +
            "that land harder than they were meant to. Name that pattern early — not " +
            "as a flaw, but as a habit you both already know about. The conversations " +
            "that follow the naming are the ones that change things.",
        low = "You speak different dialects of the same language. What sounds " +
            "like indifference to one of you is composure to the other; what sounds " +
            "like pressure to one is care to the other. The translation work is real " +
            "work, and it never entirely finishes — but the couples who do it learn " +
            "things about each other that easier pairs never discover.",
    )

    val longevity = FacetProse(
        heading = "Longevity — What Time Will Make of You",
        // No planet is named here, and that is deliberate. The engine knows two sun signs
        // and nothing else, so the report's AI body is explicitly forbidden from writing
        // "your Saturn" — see buildReportPrompt in compatibilityReportService.js. Prose
        // written by hand does not get a different licence: a reader cannot tell which
        // sentences were generated, so one invented placement anywhere discredits all six
        // pages. "The years" says the same thing and is true.
        high = "The years will be kind to this pairing. Time will add weight to " +
            "what you have in the good sense — the sense where a house settles into " +
            "its foundation rather than sinking into it. You are the couple whose " +
            "friends quietly point to when someone asks whether the real thing exists. " +
            "It does. You are already in it.",
        mid = "This can go the distance, provided neither of you mistakes " +
            "routine for the end of it. The danger is not a dramatic exit — it is " +
            "a slow mutual neglect, the kind where you stop choosing each other " +
            "because you assume the choice was already made. Keep choosing. The bond " +
            "repays every deliberate renewal.",
        low = "The long game needs deliberate effort here — chosen, not assumed. " +
            "That is not a verdict; it is a design constraint. The couples who know " +
            "their bond requires tending are the ones who actually tend it, and " +
            "the ones who tend it are the ones who are still here in ten years, " +
            "saying things like 'we almost didn't make it' with a calm that " +
            "proves they did.",
    )

    val allFacets = listOf(passion, trust, communication, longevity)

    // ── Aspect Narratives ────────────────────────────────────────────────────

    fun aspectNarrative(aspect: String): String = when (aspect) {
        "Conjunction" ->
            "Same sign — the rarest mirror. You recognise each other instantly, " +
                "including the parts you would rather not see. The gift is understanding " +
                "without explanation; the work is remembering that understanding is not " +
                "the same as agreement. Two people standing in the same place still face " +
                "different directions."

        "Semi-sextile" ->
            "Neighbouring signs, one step apart on the wheel. You want similar " +
                "things and go about them just differently enough to grate — like two " +
                "people trying to dance to the same song at slightly different tempos. " +
                "The adjustment is small, but it never entirely stops. The reward is " +
                "a breadth of perspective no single sign can hold alone."

        "Sextile" ->
            "Two signs apart — the easy angle, the friendly one. There is a " +
                "natural compatibility here that does not need to be manufactured, a " +
                "kind of mutual goodwill that survives disagreements because neither " +
                "of you has to translate yourself to be heard. The friendship underneath " +
                "the romance is the part that survives a bad year."

        "Square" ->
            "Three signs apart — the square, the creative tension. This is the " +
                "angle that produces friction and refuses to apologise for it. You push " +
                "each other in ways that are uncomfortable and occasionally transformative. " +
                "The couples who survive a square do not eliminate the tension; they learn " +
                "to use it, the way a river uses a bend to gather force."

        "Trine" ->
            "Four signs apart — the trine, the kindest angle in the zodiac. " +
                "Things that cost other couples real effort cost you almost none: " +
                "the rhythm of your days, the way you handle money, the unspoken " +
                "agreement about what matters. The only caution is complacency — " +
                "ease this natural deserves to be appreciated, not taken for granted."

        "Quincunx" ->
            "Five signs apart — the quincunx, the awkward angle. You do not " +
                "share an element or a modality, which means almost nothing about " +
                "the other person's way of moving through the world feels instinctive " +
                "to you. But the couples who cross this distance end up unusually close, " +
                "because they had to build the bridge on purpose and they know exactly " +
                "where every plank is."

        "Opposition" ->
            "Opposite signs — six apart, the full diameter of the wheel. You " +
                "hold the half of life the other one dropped, and the pull between " +
                "you never fully settles. It is magnetic and exhausting in equal measure. " +
                "The gift is completion; the work is accepting that completion means " +
                "living with your own opposite, who will never see the world the way " +
                "you do and was never supposed to."

        else ->
            "Your signs stand at an uncommon angle — neither the easiest path " +
                "nor the hardest, but one that asks you both to pay attention."
    }

    // ── Element Pairing Stories ──────────────────────────────────────────────

    fun elementStory(elemA: String, elemB: String): String = when {
        elemA == elemB -> when (elemA) {
            "Fire" ->
                "Two fires together. The energy in the room when you are both present " +
                    "is unmistakable — it is loud and bright and occasionally too much for " +
                    "everyone else. The work is making sure the flames warm rather than consume."
            "Earth" ->
                "Two earths together. You build slowly, carefully, and what you build " +
                    "stays built. The danger is inertia — mistaking stillness for stability. " +
                    "Shake something loose now and then. The foundation can take it."
            "Air" ->
                "Two airs together. The conversation never stops — ideas beget ideas, " +
                    "plans beget plans, and the two of you can talk yourselves into or out of " +
                    "anything. Ground the best ideas in action before the wind carries them away."
            "Water" ->
                "Two waters together. The emotional depth between you is oceanic — you " +
                    "feel what the other person feels before they have said a word. The work is " +
                    "surfacing: making sure all that feeling turns into language before it turns " +
                    "into assumption."
            else -> "A shared element creates natural understanding without translation needed."
        }

        (elemA == "Fire" && elemB == "Air") || (elemA == "Air" && elemB == "Fire") ->
            "Fire and Air — the accelerant and the breath. You ignite each other: ideas " +
                "turn into passionate momentum quickly, and the energy between you can fill " +
                "a room or burn through a plan in a single evening. The gift is velocity; " +
                "the discipline is knowing when to let the fire bank down to embers."

        (elemA == "Earth" && elemB == "Water") || (elemA == "Water" && elemB == "Earth") ->
            "Earth and Water — the riverbed and the river. You nourish each other: practical " +
                "stability meets emotional depth, and between you there is both the container " +
                "and the thing contained. Over time this pairing grows the quietest kind of " +
                "abundance, the kind that looks effortless from the outside."

        (elemA == "Fire" && elemB == "Water") || (elemA == "Water" && elemB == "Fire") ->
            "Fire and Water — steam. The intensity is real and so is the volatility. " +
                "One of you leads with action, the other with feeling, and the translation " +
                "between those two languages is the central project of the bond. When it " +
                "works, it is transformative. When it doesn't, the kitchen is a mess."

        (elemA == "Fire" && elemB == "Earth") || (elemA == "Earth" && elemB == "Fire") ->
            "Fire and Earth — the forge. One of you moves fast and the other moves " +
                "carefully, and neither pace is wrong. The tension between urgency and " +
                "patience is what shapes raw material into something that lasts. You will " +
                "teach each other things about timing that neither could learn alone."

        (elemA == "Air" && elemB == "Water") || (elemA == "Water" && elemB == "Air") ->
            "Air and Water — the mist. One of you thinks in ideas, the other feels in " +
                "currents, and the space between those two modes is where most of your " +
                "misunderstandings live. But it is also where the most surprising " +
                "intimacies are — the moment you understand how the other's mind works " +
                "is the moment the bond deepens past anything logic could have built."

        (elemA == "Earth" && elemB == "Air") || (elemA == "Air" && elemB == "Earth") ->
            "Earth and Air — the landscape and the weather. One of you builds structures; " +
                "the other questions them. One of you trusts what can be measured; the other " +
                "trusts what can be imagined. The partnership works when each stops trying " +
                "to convert the other and starts borrowing what they need."

        else -> "Your elements create a distinctive dynamic — one that balances contrasts " +
            "with mutual curiosity."
    }

    // ── Closing Blessings ────────────────────────────────────────────────────

    fun closingBlessing(overallScore: Int): String = when {
        overallScore >= 92 ->
            "Some bonds arrive already knowing what they are. Yours is one of them. " +
                "What the chart measures in angles and elements, you have already felt in the " +
                "room when both of you are in it. The work ahead is not to build the connection " +
                "— it is to honour the one that is already here, quietly and consistently, on " +
                "the days when the stars are not doing anything dramatic at all."

        overallScore >= 85 ->
            "This is a rare alignment — not the effortless kind, but the kind that " +
                "earns itself. The chart says you have real material to work with, and the best " +
                "use of that material is attention: the small, repeated act of noticing what " +
                "the other person needs before they have to ask for it. That is the whole of " +
                "astrology, in the end — paying attention to what is already there."

        overallScore >= 78 ->
            "A strong match does not mean an easy one. It means the bond has the tensile " +
                "strength to hold what you put into it — the ordinary weight of shared days, " +
                "the occasional heavy thing that arrives without warning. You will argue. You " +
                "will also come back. And every return teaches the bond something new about " +
                "what it can carry."

        overallScore >= 70 ->
            "The chart says this is worth the work, and the chart is being precise. Worth " +
                "the work means exactly that — not effortless, not doomed, but deserving of " +
                "the patience and honesty it asks for. The couples who stay are rarely the " +
                "ones who had it easiest. They are the ones who decided, in full daylight, " +
                "that this particular person was worth the particular effort."

        else ->
            "A slow burn is not a small burn. It is the kind that outlasts the ones " +
                "that started brighter, because it was never running on adrenaline in the " +
                "first place. What you have is quieter and more deliberate than what the " +
                "movies promised, and it is also more real. Tend it. What is built slowly " +
                "is built to stay."
    }

    // ── Hold / Watch Advice ──────────────────────────────────────────────────

    data class HoldAndWatch(
        val holdOnto: String,
        val watchFor: String,
    )

    fun holdAndWatch(aspect: String, @Suppress("UNUSED_PARAMETER") overallScore: Int): HoldAndWatch = when (aspect) {
        "Conjunction" -> HoldAndWatch(
            holdOnto = "The instant recognition — the feeling that this person already knows " +
                "what you mean before you finish the sentence. That shorthand is the gift of " +
                "the conjunction, and it does not dull with time.",
            watchFor = "Projection. When you share a sign, it is easy to assume the other " +
                "person thinks exactly the way you do. They don't. Same sign, different life — " +
                "leave room for the difference."
        )
        "Semi-sextile" -> HoldAndWatch(
            holdOnto = "The breadth. Together you cover more ground than either of you could " +
                "alone — different approaches to the same destination means twice the options " +
                "when one route is blocked.",
            watchFor = "The small irritations. Neighbouring signs grate in small, daily ways " +
                "— the toothpaste cap, the thermostat, the tone of voice. Name them small and " +
                "they stay small."
        )
        "Sextile" -> HoldAndWatch(
            holdOnto = "The friendship. Everything else about this bond is built on the fact " +
                "that you genuinely like each other — not just love, but like. That is the " +
                "part that survives everything.",
            watchFor = "Taking the ease for granted. A sextile is so comfortable that it can " +
                "drift into autopilot. Schedule the adventures. Keep surprising each other."
        )
        "Square" -> HoldAndWatch(
            holdOnto = "The growth. No other angle produces this much forward motion. You " +
                "will become better, braver, more honest versions of yourselves — not because " +
                "you chose to, but because this bond will not let you stay still.",
            watchFor = "Keeping score. Squares produce arguments, and arguments produce " +
                "tallies. Let the small ones go. The big ones deserve a real conversation, " +
                "not a ledger."
        )
        "Trine" -> HoldAndWatch(
            holdOnto = "The grace. A trine means you do not have to work at the basics — " +
                "the rhythm, the values, the quiet agreement about what a good life looks like. " +
                "That is a gift most couples never receive.",
            watchFor = "Complacency. The easiest angle in the zodiac is also the one most " +
                "likely to coast. The bond repays every investment; it just does not demand one, " +
                "which means you have to make the choice yourself."
        )
        "Quincunx" -> HoldAndWatch(
            holdOnto = "The depth of what you learn from each other. No one else will show " +
                "you the world from this particular angle, and the things you discover through " +
                "this person cannot be discovered any other way.",
            watchFor = "Exhaustion from translating. The adjustment is constant and it costs " +
                "energy. Build rest into the relationship — time apart is not distance, " +
                "it is maintenance."
        )
        "Opposition" -> HoldAndWatch(
            holdOnto = "The completeness. Between you, you hold every tool life requires — " +
                "what one lacks, the other carries. That is the pull you feel, and it is real.",
            watchFor = "Polarisation. Under stress, opposites exaggerate. You become more " +
                "of yourself and less of the compromise, and the middle ground empties. " +
                "Stay in the middle. That is where the bond lives."
        )
        else -> HoldAndWatch(
            holdOnto = "The curiosity that drew you to each other in the first place.",
            watchFor = "Assuming you already know everything about how the other person works."
        )
    }

    // ── Report Title Lines ───────────────────────────────────────────────────

    fun titleLine(overallScore: Int): String = when {
        overallScore >= 92 -> "A bond written in the chart"
        overallScore >= 85 -> "A rare and deliberate alignment"
        overallScore >= 78 -> "A strong match, honestly measured"
        overallScore >= 70 -> "Worth every effort"
        else -> "The slow burn"
    }
}
