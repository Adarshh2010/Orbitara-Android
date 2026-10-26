package com.orbitara.astrology.data

/**
 * The longer read behind each Big Three placement: strengths, blind spots, love, work.
 *
 * [SignReadings] already holds the lead line, the portrait and three everyday moments for every
 * Sun, Moon and Rising sign; [PlacementInterpretations] holds the need and one practice for the
 * Sun and the Moon. Neither had the four sections the onboarding reveal expands into, so they
 * live here, written to the same rules: plain words, no prediction, no fate. "Often", "can" and
 * "may" are deliberate; a sign describes a tendency, not a verdict. Rising also carries its own
 * practice, because [PlacementInterpretations] deliberately has no ascendant entries.
 */
internal object BigThreeDepth {

    data class Depth(
        val strengths: String,
        val blindSpot: String,
        val inLove: String,
        val atWork: String,
        /** Only for Rising; the Sun and Moon practices come from [PlacementInterpretations]. */
        val practice: String? = null,
    )

    fun of(point: RevealPoint, sign: String): Depth? {
        val key = ChartMath.SIGNS.firstOrNull { it.equals(sign.trim(), ignoreCase = true) } ?: return null
        return when (point) {
            RevealPoint.Sun -> SUN[key]
            RevealPoint.Moon -> MOON[key]
            RevealPoint.Rising -> RISING[key]
        }
    }

    private val SUN = mapOf(
        "Aries" to Depth(
            "Courage on short notice. You will make the first call, ask the first question, take the first risk.",
            "Mistaking speed for certainty. A decision made fast can still be the wrong one, and you may not stay long enough to find out.",
            "You tend to pursue openly and lose interest in games. Directness from a partner reads to you as respect.",
            "You are often at your best at the start of something: the pitch, the launch, the rescue. Long maintenance stretches go better with a structure you set for yourself.",
        ),
        "Taurus" to Depth(
            "Staying power. You can keep a promise, a budget or a routine long after others have drifted.",
            "Holding on past the point of use: a job, an opinion, a person.",
            "You show commitment through presence and reliability more than declarations. Consistency from a partner matters to you more than grand gestures.",
            "You do well where results compound: craft, finance, anything that rewards patience. Sudden reorganisations cost you more than they cost others.",
        ),
        "Gemini" to Depth(
            "Range. You learn a new subject quickly, translate between people, and see links others miss.",
            "Leaving before depth arrives. Boredom can feel like a signal to move on when it is only the middle.",
            "Conversation is closeness for you. A partner who stays curious, about you and about the world, keeps you interested.",
            "Variety suits you: writing, teaching, selling, connecting. Repetitive work goes better in short, timed blocks.",
        ),
        "Cancer" to Depth(
            "Loyalty and memory. You notice what people need and remember what matters to them.",
            "Using care to manage the room, or retreating into a shell instead of saying what hurt.",
            "You bond deeply and protect what you love. You may need to ask for care as plainly as you give it.",
            "You build teams that feel like a home. Protect your time from people who confuse your kindness with availability.",
        ),
        "Leo" to Depth(
            "Warmth that lifts a room, and the nerve to be visible when it counts.",
            "Needing applause to know a thing was worth doing.",
            "Generous and loyal, you like to be chosen out loud. Indifference stings you more than an argument.",
            "You lead well when the work has a face, yours or the team's. Credit you share tends to come back to you.",
        ),
        "Virgo" to Depth(
            "Precision. You see the flaw, the missing step, the better method, and you fix it.",
            "Turning that same eye on yourself until nothing feels good enough to finish.",
            "You show love through practical help. You may need a partner who notices the effort, not only the result.",
            "Editing, analysis, health, operations: work that rewards accuracy. Decide what 'done' means before you start, or the polishing never ends.",
        ),
        "Libra" to Depth(
            "Fairness and taste. You can see both sides and make a room, a deal or a conversation work.",
            "Delaying a choice so nobody is displeased, until the delay becomes the choice.",
            "Partnership matters to you, and you work to keep it balanced. Saying what you want, early, protects that balance.",
            "You are strong in negotiation, design and anything client-facing. Write your own view down before the meeting, so it survives the room.",
        ),
        "Scorpio" to Depth(
            "Depth and nerve. You can stay with a hard truth and see what is under the surface.",
            "Testing people instead of trusting them, and keeping score in silence.",
            "You want all of a person or none. Trust is slow to build in you, and once given it is serious.",
            "Research, strategy, crisis work: anywhere others stop at the surface. Share what you know sooner; secrecy can read as threat.",
        ),
        "Sagittarius" to Depth(
            "Optimism with a reason behind it. You look for meaning and bring other people along.",
            "Promising more than the calendar holds, or leaving when commitment starts to feel like a fence.",
            "You need a partner who is also going somewhere. Freedom inside the relationship is what keeps you in it.",
            "Teaching, travel, publishing, any field with a big picture. Pair yourself with someone who loves the details.",
        ),
        "Capricorn" to Depth(
            "Discipline and long sight. You can plan years ahead and keep showing up.",
            "Measuring your worth only by what you have achieved, and postponing rest until it feels earned.",
            "You commit carefully and take it seriously. Let a partner see the softer side before they have to guess it exists.",
            "Management, building, anything with a long ladder. Mark the milestones; you tend to skip straight to the next one.",
        ),
        "Aquarius" to Depth(
            "Independent thinking. You notice the assumption everyone else is standing on.",
            "Keeping people at a thoughtful distance and calling it objectivity.",
            "Friendship is the ground love grows from for you. You need room to be yourself, and you give the same.",
            "Technology, reform, communities, systems that could work better. Explain the idea in human terms; logic alone rarely moves a team.",
        ),
        "Pisces" to Depth(
            "Empathy and imagination. You sense what is unspoken and can turn it into art, care or comfort.",
            "Absorbing other people's moods until you lose track of your own, or drifting when things get hard.",
            "Devoted and tender, you may idealise a partner. Keep one foot on the ground about who they actually are.",
            "Creative, healing or service work can suit you. Clear edges around your time keep the sensitivity useful rather than draining.",
        ),
    )

    private val MOON = mapOf(
        "Aries" to Depth(
            "Your feelings are honest and quick, and you rarely hold a grudge for long.",
            "Reacting before you know what you feel, then regretting the tone more than the point.",
            "You need a partner who can hear heat without taking it as a verdict on the relationship.",
            "Under pressure you want to act. A short walk before replying to a hard message can save you a second conversation.",
        ),
        "Taurus" to Depth(
            "Steadiness. You stay calm when others are rattled, and you are a comfort to be near.",
            "Resisting a change you need, because familiar feels safe even when it isn't good for you.",
            "Touch, food, time together: love is physical for you. Predictability isn't dull to you; it is how trust grows.",
            "You work best with routine and a pleasant space. Surprise deadlines unsettle you, so ask for notice.",
        ),
        "Gemini" to Depth(
            "You can name a feeling and talk it through, which helps you and the people around you.",
            "Thinking about a feeling so that you don't have to feel it.",
            "You need to be heard, often, and in words. Silence from a partner tends to make you more anxious, not less.",
            "You settle by talking. A colleague you can think aloud with is worth more to you than a quiet office.",
        ),
        "Cancer" to Depth(
            "Emotional memory and care. People feel looked after around you.",
            "Moods that rise and fall like tides, and retreating instead of saying what you need.",
            "Home and belonging are central. You need to know you are wanted, not only needed.",
            "You can carry work feelings home. A small end-of-day ritual helps you leave the office at the office.",
        ),
        "Leo" to Depth(
            "Warmth, generosity and a big heart for the people you love.",
            "Feeling overlooked quickly, and turning up the volume until you are noticed.",
            "You need to feel special to someone, openly. Appreciation said out loud goes a long way with you.",
            "Recognition keeps you going. Ask for feedback directly rather than waiting for it to be offered.",
        ),
        "Virgo" to Depth(
            "You steady yourself by being useful, and you are quietly reliable in a crisis.",
            "Worry dressed up as preparation, and an inner critic louder than anyone else's.",
            "You show care by doing things. Let a partner help you sometimes; it is how they show it too.",
            "Lists and order calm you. When anxious, finish one small task before you plan the rest.",
        ),
        "Libra" to Depth(
            "You restore calm, read the room and make others feel considered.",
            "Swallowing your own view to keep the peace, then resenting it later.",
            "You feel best in a fair, gentle partnership. Conflict unsettles you physically, so set a time for hard talks instead of avoiding them.",
            "Tension between colleagues reaches you even when it isn't yours. You don't have to fix every room.",
        ),
        "Scorpio" to Depth(
            "Emotional depth and loyalty. You can stay present for someone in their worst moment.",
            "Keeping hurt private until it hardens, and expecting people to guess.",
            "You love intensely and need trust that is earned and kept. Share the process, not only the conclusion.",
            "You read people well, sometimes too well. Check your read with a question before you act on it.",
        ),
        "Sagittarius" to Depth(
            "Resilience and humour. You bounce back and look for the lesson.",
            "Leaving, physically or in your head, when a feeling gets heavy.",
            "You need space and a shared adventure. Feeling fenced in is the quickest way to lose you.",
            "Something to look forward to keeps your mood up. Plan the next goal before the current one ends.",
        ),
        "Capricorn" to Depth(
            "Composure. You carry responsibility and stay steady under weight.",
            "Handling everything alone and mentioning the cost only afterwards.",
            "You show love through reliability. Letting someone see you tired is a form of trust, not a failure.",
            "You may feel safest when you are productive. Rest belongs in the plan, not after it.",
        ),
        "Aquarius" to Depth(
            "Perspective. You can step back from a feeling and see it clearly.",
            "Stepping back so far that people think you don't care.",
            "You need a partner who is also a friend and doesn't press for closeness on demand. Coming back after you withdraw matters.",
            "You recharge alone or with a few like-minded people. Too much emotional noise at work makes you detach.",
        ),
        "Pisces" to Depth(
            "Compassion and imagination. You feel with people, and music or art can move you deeply.",
            "Taking on moods that aren't yours, and escaping into sleep, screens or daydreams when it's too much.",
            "You give tenderly and may idealise. A partner who is gentle and honest helps you feel safe.",
            "Loud, harsh spaces drain you. Ten quiet minutes between demands can reset you.",
        ),
    )

    private val RISING = mapOf(
        "Aries" to Depth(
            "You come across as capable and quick, so people trust you to get things started.",
            "Your speed can read as impatience, even when you are simply eager.",
            "Interest shows on you; you don't hide attraction well, and people tend to like that.",
            "You are often handed the first move on something new. One question before you charge saves rework.",
            "In your next first meeting, let the other person speak first and wait a breath before you answer.",
        ),
        "Taurus" to Depth(
            "You come across as calm and dependable, which settles a nervous room.",
            "Calm can read as stubbornness, or as not caring, when you are only taking your time.",
            "People feel at ease with you quickly. Your steadiness is part of the attraction.",
            "You give an impression of reliability, so people bring you the thing that has to be right.",
            "When pushed to decide fast, say 'give me ten minutes' instead of a flat no.",
        ),
        "Gemini" to Depth(
            "You come across as bright, curious and easy to talk to.",
            "Quick talk can read as surface-level, or as nerves.",
            "Banter is how you flirt. People remember the conversation more than the place.",
            "You are good at first contact: interviews, introductions, networking. Follow up in writing so the depth shows.",
            "In a first conversation, ask one follow-up question before you change the subject.",
        ),
        "Cancer" to Depth(
            "You come across as kind and safe to be around; strangers often open up to you.",
            "You can seem shy or guarded at first, and caution can be misread as coolness.",
            "People sense warmth in you. Letting them see your interest helps, because you can hide it well.",
            "Colleagues bring you their problems. Decide in advance how much of that you can carry.",
            "Before a new social situation, choose one person to check in with, so you arrive with a purpose.",
        ),
        "Leo" to Depth(
            "You come across as warm, confident and easy to remember.",
            "Presence can read as performance, as if you need the spotlight, when you simply enjoy people.",
            "You get noticed. Being generous with your attention is what makes the first impression land.",
            "You are often taken for a natural presenter or lead. Leave room for others to shine too.",
            "In a group, credit someone else's idea by name before you add your own.",
        ),
        "Virgo" to Depth(
            "You come across as composed, observant and competent.",
            "Reserve can read as judgement; people may assume you are critical when you are only thinking.",
            "People notice your care in small details. Saying the warm thing out loud helps them see it.",
            "You make a strong first impression in detailed work. Let people see a draft, not only the finished piece.",
            "In your next first meeting, offer one compliment you mean, early on.",
        ),
        "Libra" to Depth(
            "You come across as gracious, balanced and easy to like.",
            "Agreeableness can read as having no opinion of your own.",
            "Charm comes easily. Showing a clear preference makes you easier to know.",
            "You smooth first meetings and are good with clients. State your view once, plainly, even if it may not please.",
            "When someone asks what you think, answer before you ask what they think.",
        ),
        "Scorpio" to Depth(
            "You come across as focused and perceptive; people feel you notice a lot.",
            "Intensity can read as distance or suspicion, even when you are relaxed.",
            "There is pull in your reserve. Letting someone in a little sooner than usual can surprise you both.",
            "You are taken seriously quickly. One small, open personal detail makes you easier to approach.",
            "In a new room, share one ordinary thing about yourself in the first five minutes.",
        ),
        "Sagittarius" to Depth(
            "You come across as open, funny and up for things.",
            "Frankness can read as tactless, and enthusiasm as not taking things seriously.",
            "People are drawn to your warmth and stories. Listening as much as you tell keeps them close.",
            "You bring momentum to a launch or a pitch. Back it with one specific number or plan.",
            "Before you speak in a new group, ask yourself what they already know, and start there.",
        ),
        "Capricorn" to Depth(
            "You come across as serious, capable and often older than your years.",
            "Formality can read as cold or hard to reach.",
            "People respect you before they warm to you. Humour, shown early, closes the gap.",
            "You are trusted with responsibility quickly. Watch that it doesn't become everything.",
            "In a first meeting, smile before you get to the point.",
        ),
        "Aquarius" to Depth(
            "You come across as original, friendly and a little unpredictable.",
            "Detachment can read as aloofness, as if you are watching rather than joining in.",
            "People are intrigued. Showing a feeling, not only an idea, makes you easier to approach.",
            "You are seen as the one with the unusual idea. Frame it by the problem it solves.",
            "In a new group, ask someone a personal question and stay with their answer.",
        ),
        "Pisces" to Depth(
            "You come across as gentle, open and easy to confide in.",
            "Softness can read as vagueness, and people may underestimate how much you notice.",
            "People feel understood by you quickly. Keep your own edges clear as closeness grows.",
            "You are approachable, which brings trust and also requests. A clear 'not this week' protects you.",
            "Before a new situation, decide one thing you want from it, and keep hold of it.",
        ),
    )
}
