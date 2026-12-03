package com.orbitara.astrology.data.readings

/** Original, offline readings for the profile numbers from SoulNumbers. */
object NumberStories {
    enum class Kind { LIFE_PATH, SOUL_URGE, DESTINY }
    data class Chapter(val title: String, val opening: String, val turningPoint: String, val practice: String)
    private data class Profile(val title: String, val wish: String, val turn: String, val practice: String)
    val supportedNumbers = setOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 11, 22, 33)

    fun chapter(number: Int, kind: Kind): Chapter? = profiles[number]?.let { p ->
        val detail = NumberInterpretations.readings.getValue(number)
        Chapter(
            p.title,
            when (kind) {
                Kind.LIFE_PATH -> detail.life
                Kind.SOUL_URGE -> detail.soul
                Kind.DESTINY -> detail.expression
            },
            when (kind) {
                Kind.LIFE_PATH -> p.turn
                Kind.SOUL_URGE -> depth.getValue(number).soul
                Kind.DESTINY -> depth.getValue(number).gift
            },
            when (kind) {
                Kind.LIFE_PATH -> p.practice
                Kind.SOUL_URGE -> depth.getValue(number).soulPractice
                Kind.DESTINY -> depth.getValue(number).giftPractice
            },
        )
    }

    fun together(name: String, path: Int?, soul: Int?, destiny: Int?): String? {
        val a = profiles[path] ?: return null
        val b = profiles[soul] ?: return null
        val c = profiles[destiny] ?: return null
        val first = name.trim().split(Regex("\\s+")).firstOrNull().orEmpty()
        val address = if (first.isBlank()) "Look" else "$first, look"
        val shared = if (path == soul && soul == destiny)
            "The same number runs through all three chapters. What you reach for, what you want privately, and what you bring to others keep returning to the same theme: ${a.wish}. You feel most settled when your choices leave room for it."
        else if (path == soul)
            "Your Life Path and Soul Urge meet at $path. The direction you keep exploring also speaks to a private wish for ${b.wish}. Your Destiny number, $destiny, adds another way to express it: ${c.title.lowercase()}."
        else if (soul == destiny)
            "Your Soul Urge and Destiny meet at $soul. The wish for ${b.wish} sits close to what you bring to other people. Your Life Path, $path, adds a different chapter: ${a.title.lowercase()}. You can make room for both."
        else if (path == destiny)
            "Your Life Path and Destiny meet at $path, while your Soul Urge, $soul, asks for ${b.wish}. You can be brilliant at the part other people see and still need something different when you get home. Neither side has to disappear."
        else
            "Your Life Path, $path, opens with ${a.title.lowercase()}. Your Soul Urge, $soul, asks for ${b.wish}. And your Destiny, $destiny, brings ${c.title.lowercase()} into the way you contribute. Notice which of those gets the most space in your week, and which keeps waiting."
        return "$address at the three numbers side by side. $shared"
    }

    /** Short mathematical observations, without invented historical or rarity claims. */
    fun lore(number: Int): String? = LORE[number]

    private val LORE = mapOf(
        1 to "Multiplying a number by one leaves it unchanged. One is the starting unit, the small whole from which a larger count begins.",
        2 to "Two is the only even prime. It is also the first number that lets us speak of a pair: two separate things with a relationship between them.",
        3 to "Three points that do not lie on one straight line make a triangle. With the third point, a line becomes a shape and begins to enclose a space.",
        4 to "A square has four equal sides. Turn it a quarter of a full circle and its outline fits into the same place again.",
        5 to "A regular pentagon has five sides and five corners. Join its alternating corners and a five-pointed star appears inside it.",
        6 to "Six is the smallest perfect number. Its positive divisors smaller than itself are one, two and three, and together they add up to six.",
        7 to "Seven is a prime number: its only positive divisors are one and seven. It has no smaller whole-number factors to break into.",
        8 to "Eight is two cubed: two multiplied by two multiplied by two. It is the first cube larger than one, a small number with three dimensions tucked inside it.",
        9 to "The digits of every positive multiple of nine add back to nine when reduced to a single digit. For example, nine times seven is sixty-three, and six plus three is nine.",
        11 to "Eleven holds two readings together: eleven itself and two, the sum of its digits. That is why an Eleven chapter also returns to the themes of Two.",
        22 to "Twenty-two carries Four within it: two plus two. The master-builder reading keeps that practical foundation alongside the larger vision of Twenty-two.",
        33 to "Thirty-three carries Six within it: three plus three. The teaching theme of Thirty-three rests alongside Six's everyday concerns with care, responsibility and home.",
    )

    private data class Depth(val soul: String, val soulPractice: String, val gift: String, val giftPractice: String)
    private val depth = mapOf(
        1 to Depth(
            "You know what you don’t want, but naming what you do want is harder. So you may push people away when you only needed a choice.",
            "Make one choice for yourself this week and don’t ask anyone first.",
            "Because you go first so often, people stop offering. Letting someone else lead for once gives you rest and may show you a better way.",
            "Ask someone “How would you do it?” before you share your plan.",
        ),
        2 to Depth(
            "A late reply can feel like someone is losing interest. Often they are just busy. Asking plainly works better than looking for signs.",
            "Turn one hint into a clear sentence: “I’d like you to call me tonight.”",
            "You understand everyone’s side, so choosing feels unfair. People still need to hear what you think is right.",
            "In your next group talk, give your opinion before the end.",
        ),
        3 to Depth(
            "When you are always the funny one, people miss it when you are sad. You may need to say it without a joke.",
            "Tell one person what is on your mind, with no joke at the end.",
            "You wait until you can explain it perfectly. One simple example is usually enough for people to get it.",
            "Explain one idea to a friend in three sentences.",
        ),
        4 to Depth(
            "You want to be sure before you try. But some things only become clear once you start, and you can stop if it goes wrong.",
            "Try one small change for a week, then decide.",
            "People hand you more and more because you never drop anything. Being reliable should not mean doing everyone’s share.",
            "For one task, say clearly what you will do and what you won’t.",
        ),
        5 to Depth(
            "You fear being stuck, so you may leave before you know if something was good. The right people give you closeness and space.",
            "Tell someone close what helps you feel free with them.",
            "You adjust to everything, so people change plans on you. You are allowed to say what cannot move.",
            "In one plan this week, name the part that must stay the same.",
        ),
        6 to Depth(
            "You try to make everything nice before you can relax. Home feels better when you can be honest in it, even if it is messy.",
            "Leave one chore and sit with someone you love.",
            "You often help before anyone asks. Some people wanted you to listen, so your effort goes unnoticed.",
            "Ask “Do you want help, or do you want me to listen?”",
        ),
        7 to Depth(
            "Your silence makes sense to you, but others may think you are upset with them. One sentence can save a fight.",
            "Tell someone “I need some quiet, I’ll call you at eight.”",
            "At some point more reading stops helping. You already know enough to try, and trying will teach you the rest.",
            "Pick one small question and find out by doing it.",
        ),
        8 to Depth(
            "Each win moves the goal further. If you never decide what is enough, you never get to enjoy it.",
            "Describe your perfect normal day, with no job title or salary in it.",
            "You check everything because you care about the result. Trusting someone feels slow at first, then frees your time.",
            "Give someone a task and let them do it their way.",
        ),
        9 to Depth(
            "Every problem feels like yours to solve. You help more by doing one thing regularly than by worrying about ten.",
            "Choose one small way to help, and repeat it each week.",
            "You see the big picture clearly. Others need to know what to do on Monday, or the idea stays only a nice talk.",
            "Turn one big hope into one step with a date.",
        ),
        11 to Depth(
            "You want life to feel meaningful, so ordinary days can make you feel lost. They are not a sign you are on the wrong path.",
            "Spend fifteen minutes on something that matters to you.",
            "You sense things about people and are often right. You can also be wrong, so ask before you decide.",
            "Check one feeling with a kind question: “Are you okay with this?”",
        ),
        22 to Depth(
            "You may be waiting for something big enough to be worth it. A small thing that helps one person counts.",
            "Ask one person what would make their day easier.",
            "You see ten steps ahead, and others get lost. They can help you only if they understand the plan.",
            "Show someone your next three steps and let them ask questions.",
        ),
        33 to Depth(
            "You may feel angry at people you love, then guilty about it. That anger often means you need rest or fairness.",
            "Say one thing you need out loud, in plain words.",
            "You want people to learn fast because you can see the answer. They need their own time, and that is not your fault.",
            "Ask “What would make the next step easier?” and only listen.",
        ),
    )

    private val profiles = mapOf(
        1 to Profile(
            "The first step",
            "room to choose",
            "The hard part is asking for help. You may think it makes you look weak, so you end up tired and a little angry that nobody helped.",
            "Choose one thing you have been waiting to feel ready for. Give it ten honest minutes."
        ),
        2 to Profile(
            "The space between people",
            "closeness without guessing",
            "The hard part is saying no. You agree to keep the peace, then feel a small ache because it was not what you wanted.",
            "Say one preference out loud today, while it is still small and easy to say."
        ),
        3 to Profile(
            "Something worth saying",
            "space to express yourself",
            "The hard part is finishing. A new idea feels more exciting, so good work stays half done and nobody gets to see it.",
            "Finish one small thing and share it with someone who pays attention."
        ),
        4 to Profile(
            "The things that hold",
            "something you can rely on",
            "The hard part is change. When plans move, you can hold on to the old way long after it stopped helping you.",
            "Keep the part of a routine that helps you. Change one part that only makes you tired."
        ),
        5 to Profile(
            "The open door",
            "room for something new",
            "The hard part is staying. When something gets ordinary, you feel restless, even if it is good for you.",
            "Bring one new experience into a commitment you already want to keep."
        ),
        6 to Profile(
            "A place to come home to",
            "care that comes back to you",
            "The hard part is receiving. You look after everyone, then feel hurt that nobody looks after you, though you never asked.",
            "Ask for one specific thing that would help you, without apologising for needing it."
        ),
        7 to Profile(
            "The question underneath",
            "time to understand",
            "The hard part is sharing feelings. You wait until you have worked it all out, so people close to you feel kept outside.",
            "Tell someone one real thing before you have polished the explanation."
        ),
        8 to Profile(
            "What you want to build",
            "a say in your own future",
            "The hard part is resting. A day with nothing achieved feels wasted to you, even when your body needed it.",
            "Write down what you want your hard work to make room for. Protect a little of it today."
        ),
        9 to Profile(
            "What you leave behind",
            "a life that means something",
            "The hard part is letting go. You keep old people, chats and hurts close, because ending it feels like not caring.",
            "Finish one small obligation that has been following you around. Let finished be enough."
        ),
        11 to Profile(
            "The feeling before the words",
            "meaning you can live with",
            "The hard part is calming down. You notice so much that your mind stays busy, even late at night.",
            "Write down one strong impression, then return to it after a quiet break."
        ),
        22 to Profile(
            "A dream with a doorstep",
            "something lasting and useful",
            "The hard part is starting small. You wait for the right time, money or people, and the dream stays in your head.",
            "Make the smallest useful version of one idea. Let someone try it before you expand it."
        ),
        33 to Profile(
            "What care can teach",
            "a kinder way to be together",
            "The hard part is resting without guilt. You understand everyone so well that nobody asks how you are.",
            "Let someone do a small kindness for you. Resist the urge to repay it immediately."
        )
    )
}
