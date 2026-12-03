package com.orbitara.astrology.data

/**
 * How a day tends to feel with the Moon passing through one of the reader's houses, counted from
 * their Rising sign. The life areas are the classical ones (the bhava table); the feel follows what
 * astrologers who write about the Moon's transits agree on. Where sources disagree, or promise
 * illness, loss or money, nothing is said.
 */
object MoonHouses {
    data class Day(val feels: String, val shows: String, val goodFor: String, val goEasyOn: String)

    /** [house] is 1 to 12. */
    fun day(house: Int): Day? = days.getOrNull(house - 1)

    private val days = listOf(
        Day("Everything feels personal.", "You react faster and want to do things your way. People notice your mood, so dress, speak and begin as you want the day to go.", "a fresh start, a haircut, speaking up for yourself", "reacting before you think"),
        Day("You want things steady.", "Money, food and familiar comforts are on your mind. You may check your balance twice, or crave a home-cooked meal with family.", "sorting money, cooking, family meals", "comfort spending"),
        Day("Your mind is busy.", "Messages, errands and quick trips fill the hours. A sibling, neighbor or old contact may come up, and talking helps more than thinking.", "calls, writing, errands, short trips", "starting too many things at once"),
        Day("You want to be home.", "You may feel more private and a little nostalgic. A call with your mother or family, or a quiet evening in, settles you.", "home, family, an early night", "bringing old hurts into today"),
        Day("You want to enjoy yourself.", "Play, romance, children and creative work come more easily. You feel like being seen, so share the thing you made or ask someone out.", "dates, hobbies, time with children, creative work", "needing everyone’s approval"),
        Day("You want to get things done.", "Small jobs, health habits and unfinished work catch your eye. You may be picky today, with others or yourself.", "finishing tasks, exercise, cleaning up your routine", "criticizing yourself or others"),
        Day("Other people matter more.", "A partner, close friend or client shapes your day. You want company and fairness, and you see yourself more clearly through them.", "time with your partner, making up, agreements", "saying yes just to keep the peace"),
        Day("Feelings run deep.", "You may want privacy and react more strongly than usual. Trust, secrets or shared money can come up. Go slowly with big talks.", "honest private talks, research, clearing out", "suspicion, or pushing for an answer"),
        Day("You want something bigger.", "Routine feels tight. You may look up trips or courses, talk about beliefs, or want advice from a teacher or your father.", "studying, planning a trip, asking for advice", "promising more than you can do"),
        Day("You feel watched, in a good way.", "Work and reputation come first. You want to do things properly and be noticed for it, and someone senior may be paying attention.", "important work, meetings, asking to be noticed", "working through your rest"),
        Day("You want your people.", "Friends, groups and future plans lift you. A helpful introduction or a warm chat is more likely if you say yes to company.", "friends, groups, planning ahead", "following the crowd when you disagree"),
        Day("You need rest.", "You may feel quiet, sleepy or a bit far away. Spending can slip, and your dreams may be vivid. Keep some hours empty.", "rest, prayer or quiet, finishing what is old", "big decisions and extra spending"),
    )
}
