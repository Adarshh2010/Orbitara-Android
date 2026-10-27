package com.orbitara.astrology.data.readings

/** Original, offline readings. Calculation stays in SoulMetricsScreen; no invented inputs. */
object NumberStories {
    enum class Kind { LIFE_PATH, SOUL_URGE, DESTINY }
    data class Chapter(val title: String, val opening: String, val turningPoint: String, val practice: String)
    private data class Profile(val title: String, val wish: String, val path: String, val soul: String, val gift: String, val turn: String, val practice: String)
    val supportedNumbers = setOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 11, 22, 33)

    fun chapter(number: Int, kind: Kind): Chapter? = profiles[number]?.let { p ->
        val detail = NumberInterpretations.readings.getValue(number)
        val lens = when (kind) {
            Kind.LIFE_PATH -> "Your Life Path is read through the choices and lessons that return throughout your life."
            Kind.SOUL_URGE -> "Your Soul Urge is the heart's desire: what makes an experience feel satisfying from the inside."
            Kind.DESTINY -> "Your Destiny, also called your Expression number, is read through the abilities you develop and the way you contribute."
        }
        val story = when (kind) {
            Kind.LIFE_PATH -> p.path
            Kind.SOUL_URGE -> p.soul
            Kind.DESTINY -> p.gift
        }
        val everyday = when (kind) {
            Kind.LIFE_PATH -> detail.life
            Kind.SOUL_URGE -> detail.soul
            Kind.DESTINY -> detail.expression
        }
        Chapter(p.title, "$lens ${detail.meaning}\n\n$story\n\n$everyday", when (kind) {
            Kind.LIFE_PATH -> p.turn
            Kind.SOUL_URGE -> depth.getValue(number).soul
            Kind.DESTINY -> depth.getValue(number).gift
        } + "\n\n" + detail.line, when (kind) {
            Kind.LIFE_PATH -> p.practice
            Kind.SOUL_URGE -> depth.getValue(number).soulPractice
            Kind.DESTINY -> depth.getValue(number).giftPractice
        })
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
            "It is often easier for you to say what you do not want than to name the thing you would choose. Freedom needs a direction sometimes. Start with the choice that feels like yours, even if nobody else would have picked it.",
            "Name a decision you can make for yourself this week.",
            "Going first can become a role you feel trapped in. Letting somebody else lead gives you a chance to learn, and it gives them a chance to surprise you. Initiative is still yours when you choose to use it.",
            "Ask someone how they would approach a task before you offer your own plan."
        ),
        2 to Depth(
            "You cannot always tell how close you are by how quickly someone replies. When you need reassurance, asking plainly can be kinder than quietly gathering clues. Give the other person a chance to meet a need they can actually hear.",
            "Turn one hint into a clear, gentle request.",
            "You see both sides so clearly that choosing feels unfair. But understanding everybody does not mean agreeing with everybody. A useful contribution can be thoughtful and definite at the same time.",
            "Offer your own recommendation after you have heard the other views."
        ),
        3 to Depth(
            "If you are always the funny one, a serious feeling can seem hard to bring into the room. You can start simply. You do not owe anyone a clever version of something that matters to you.",
            "Tell someone what has been on your mind without turning it into a joke.",
            "An idea changes when you put it into words someone else can understand. Do not wait until you can say everything. The one example that makes a person nod is often the best place to start.",
            "Explain one idea using the simplest example you can find."
        ),
        4 to Depth(
            "Certainty is comforting, but waiting for it can make a good possibility feel dangerous. You might need a little room to try something without promising it will last forever. A trial is a choice too.",
            "Try one small change for a week before deciding whether it belongs.",
            "When people trust you to handle things, they may stop noticing how much they hand over. Reliability works better with clear agreements. You can explain what a task needs without quietly absorbing every extra part.",
            "Make one vague responsibility specific: what, when, and whose help you need."
        ),
        5 to Depth(
            "Freedom can mean choosing where to stay as much as choosing when to leave. Notice which relationships make you feel more yourself. Those may be the places where a promise gives you something, instead of taking something away.",
            "Tell someone what would help you feel both close and free.",
            "Being able to adapt does not mean you must accept every last-minute change. Your flexibility is a skill, and it deserves a little support. Decide what can move and what needs to remain steady.",
            "Name the one part of a changing plan that you need to keep."
        ),
        6 to Depth(
            "The home you want may depend less on getting everything right than on being able to be honest there. Try leaving one small imperfection alone. Notice whether the evening still holds affection when you stop arranging it.",
            "Choose company over one nonessential chore.",
            "Helping works best when you know what help is wanted. The answer may be different from the solution you had ready. Asking first makes space for the other person's choices as well as your care.",
            "Ask, ‘Would you like ideas, a hand, or someone to listen?’"
        ),
        7 to Depth(
            "Quiet and closeness can live in the same relationship, but another person may need to know what your silence means. A few clear words can keep time alone from feeling like a closed door.",
            "Tell someone when you need quiet and when you would like to reconnect.",
            "There is a point when more research stops improving a decision. You already have enough to try a small step. Let the result give you information that thinking alone cannot provide.",
            "Choose one low-stakes question you can answer by trying."
        ),
        8 to Depth(
            "Having a say in your future starts with knowing what enough would look like. Otherwise each achievement quietly moves the finish line. Think about the life you want around the goal, not just the goal itself.",
            "Describe a satisfying ordinary day without mentioning a job title or a number.",
            "A good plan gives people enough clarity to act without you checking every move. Handing over responsibility can feel slower at first. Over time it lets your work become bigger than your own available hours.",
            "Explain the outcome you need, then let someone choose how to get there."
        ),
        9 to Depth(
            "Wanting to help can make every need feel like yours to answer. Choose a place where your care has a clear shape. Doing one useful thing steadily can feel better than carrying ten worries you cannot act on.",
            "Choose one small, repeatable way to support something you care about.",
            "Seeing the wider picture is valuable, but people may need a next step as well as a vision. Bring the idea down to a conversation, a date, or a task. Meaning becomes easier to share when it has something to do.",
            "Give one broad hope a practical next step."
        ),
        11 to Depth(
            "A life that feels meaningful will still contain errands and dull afternoons. You do not need every moment to confirm that you are on the right path. Sometimes the thing you care about grows quietly while you attend to ordinary life.",
            "Give a small amount of time to something meaningful, without asking it to change everything.",
            "A strong impression is a starting point for a conversation. Ask a question before deciding you know what another person feels. Sensitivity becomes more useful when it leaves room to be corrected.",
            "Check one impression with a kind, direct question."
        ),
        22 to Depth(
            "Part of you is waiting for a project large enough to deserve your effort. Look closer. Something modest can matter deeply to the people who use it. Lasting work often begins with one person whose day becomes easier.",
            "Ask who your idea could help first, and what they actually need.",
            "You can see many steps ahead, but a team needs the next few clearly. Let other people understand the work well enough to improve it. A plan becomes stronger when it can survive someone asking why.",
            "Show someone the next three steps and invite their questions."
        ),
        33 to Depth(
            "It can be hard to admit resentment when you think of yourself as caring. Listen before judging it. That feeling may be asking for rest, a fairer arrangement, or a kindness you have been giving without receiving.",
            "Notice where care has become an unspoken obligation. Put one need into words.",
            "A lesson belongs to the learner too. The person you help may need more time or a different approach than you expected. Their pace is not a verdict on your ability to care or teach.",
            "Ask what would make the next step easier, then listen to the answer."
        )
    )

    private val profiles = mapOf(
        1 to Profile(
            "The first step",
            "room to choose",
            "Everyone is still talking about it. You have already opened the door. In the story of One, life keeps returning to that small moment before anything begins: someone has to go first. You can be brave in public and full of questions afterwards. Both can be true. Starting does not mean you never feel afraid.",
            "Imagine a whole afternoon with nobody deciding what you should do. No advice to follow. No quiet expectation to meet. Just a choice that belongs to you. That is the wish at the heart of One. You can love people deeply and still need a corner of life where you do not have to ask permission.",
            "There is a moment in a stuck conversation when someone finally says, “What if we try this?” One gives that moment a voice. Your gift is turning a vague idea into a first move. People may notice the confidence before they notice the work it took to speak. You do not have to explain all of it to begin.",
            "The difficult part arrives when doing things your way becomes doing everything alone. Someone offering help may be trying to stand beside you, not take over. Try leaving one small piece of the plan in another pair of hands. Notice whether sharing the work actually takes anything away from you.",
            "Choose one thing you have been waiting to feel ready for. Give it ten honest minutes."
        ),
        2 to Profile(
            "The space between people",
            "closeness without guessing",
            "You notice the pause before someone says they are fine. The chair left slightly outside the circle. The joke that did not land quite right. Two begins in those small spaces between people. Its story is about learning how to bring people closer without becoming responsible for every feeling in the room.",
            "A message that says “made it home?” can mean more than a grand speech. The wish inside Two is to be remembered in the ordinary hours. You want a closeness that does not have to be tested every day. Someone who notices when you go quiet, and gives you time to find the words.",
            "Two is good at hearing the sentence underneath the sentence. In a disagreement, you are usually the one who finds what both sides were trying to say. That is a useful gift at a kitchen table, in a meeting, or between old friends. It works best when your own voice gets a seat at the table too.",
            "Keeping the peace can become a habit of saying yes before you have checked how you feel. The moment to watch is the little ache after agreeing. It may be asking for a smaller promise, a clearer limit, or the chance to say what you wanted in the first place.",
            "Say one preference out loud today, while it is still small and easy to say."
        ),
        3 to Profile(
            "Something worth saying",
            "space to express yourself",
            "You tell the story, and suddenly an ordinary afternoon is funny. Three lives in that exchange: something happens, you find words for it, and someone else feels less alone. Your path keeps asking what you want to make of what you notice. A conversation, a meal, a song, a page. It does not have to be impressive to be yours.",
            "There is a difference between being liked and being heard. Three wants the second, even when it settles for making everyone laugh. Under the good story may be a simpler wish: let me say what this felt like, and stay interested when I stop making it entertaining. You deserve room for more than your brightest mood.",
            "A dry explanation becomes clear when you find the right example. A tense room loosens after one well-timed line. Three brings feeling into things that might otherwise stay flat. Your ability to connect ideas is useful well beyond a stage or a blank page. It can help someone understand something they had almost given up on.",
            "The unfinished things can pile up because beginnings are so inviting. Sometimes the next idea is easier than letting someone see the current one. Choose a small ending. The imperfect page you finish can teach you more than the brilliant one you keep imagining.",
            "Finish one small thing and share it with someone who pays attention."
        ),
        4 to Profile(
            "The things that hold",
            "something you can rely on",
            "The cupboard closes properly because someone fixed it. The trip works because someone checked the last train. Four is the part of the story people sometimes miss until it is gone. Your path is about making life hold together, one ordinary act at a time. There is care in that steadiness, even when nobody thinks to call it care.",
            "You can relax differently when you know where you stand. Four longs for promises that survive the weekend, plans with enough room to breathe, and a home that feels like somewhere to land. You do not need every day to look the same. You need to know the important things will still be there when the day changes.",
            "Give Four a messy idea and it starts finding the edges. What comes first? What do we need? Who will remember the awkward detail? You can make a plan other people can actually use. The gift is not simply working hard. It is seeing how small pieces can become something dependable.",
            "A plan can quietly turn into a rule nobody is allowed to question, including you. Watch for the moment you keep doing something only because changing it feels untidy. A strong foundation can survive a different arrangement of the furniture. You are allowed to make room for an easier way.",
            "Keep the part of a routine that helps you. Change one part that only makes you tired."
        ),
        5 to Profile(
            "The open door",
            "room for something new",
            "The plan changes, and a small part of you wakes up. Five begins where the familiar road bends. It asks you to learn by getting involved: try the class, take the conversation further, discover what happens when the day is not quite what you expected. Some of your best stories may begin with “I nearly didn’t go.”",
            "Sometimes you want to leave before you even know where you want to go. Under that restlessness, Five is asking for room. Room to be curious. Room to change an opinion. Room to have a life that still surprises you. The wish is not always for somewhere else; sometimes it is for a little more space right here.",
            "When the usual way stops working, Five can find another. You can connect with a new person, improvise with what is available, or spot a possibility nobody had put on the list. Your gift is useful when life refuses to follow the instructions. Experience gives you material that a perfect plan could never provide.",
            "A fresh start feels good quickly. Staying long enough to find depth takes a different kind of nerve. Before leaving something, ask whether it has become wrong for you or simply familiar. There may be a new part of the same place that you have not explored yet.",
            "Bring one new experience into a commitment you already want to keep."
        ),
        6 to Profile(
            "A place to come home to",
            "care that comes back to you",
            "Someone arrives hungry, and you start looking for food. Someone sounds worn out, and you make space. Six tells a story of care that becomes visible in everyday life. Your path asks how to make a place feel welcoming, and how to remain a person inside that place rather than becoming the one who keeps everything running.",
            "You might imagine a table where everyone can sit down and stop pretending. That is the private wish inside Six: somewhere love can feel ordinary and safe. Yet being needed is not quite the same as being held. Part of you is waiting for someone to notice what would make your own evening easier.",
            "Six sees what could make a situation kinder or more comfortable. You bring patience to teaching, care to making things, or attention to the details that help people settle. The gift is making concern practical. You do not just hope someone will be all right; you think about what might help.",
            "Care gets heavy when it becomes a job you never agreed to finish alone. Watch for the urge to solve a problem before anyone has asked. Sometimes love is making dinner. Sometimes it is letting another adult learn to make their own. You can stay close without carrying every task.",
            "Ask for one specific thing that would help you, without apologising for needing it."
        ),
        7 to Profile(
            "The question underneath",
            "time to understand",
            "The conversation has moved on, but one detail stays with you. Seven follows it. Why did that happen? Does that answer really make sense? Your path gives thought room to deepen. You can enjoy people and still need quiet afterwards, the way a page needs a margin before you can see what is written on it.",
            "A free evening. Your phone out of reach. Enough time to follow a thought without having to turn it into a useful answer. Seven wants that kind of quiet. Beneath it is a wish to be understood without explaining every part of yourself at once. Closeness feels different when silence is allowed to belong in it.",
            "Seven is willing to look again. Where others accept the first explanation, you notice the loose thread. Your gift can show up in research, careful listening, solving a stubborn problem, or asking the question everyone else has stepped around. You help by making things clearer, even when the answer takes a little longer.",
            "Thinking can become a place to hide when a feeling has no tidy answer. Not every conversation needs a conclusion before it begins. Try letting someone hear the unfinished version: what you suspect, what you cannot name yet, what you are still working out. You can be understood while you are uncertain.",
            "Tell someone one real thing before you have polished the explanation."
        ),
        8 to Profile(
            "What you want to build",
            "a say in your own future",
            "You look at an idea and start wondering how it could work in real life. Eight brings the story to choices, resources, and responsibility. Its path asks what you want to do with the influence you gain. Success feels more personal when you can name what it gives you: time, independence, a useful project, a chance to help.",
            "Imagine being able to say no without worrying that everything will fall apart. Eight often wants the freedom that comes from having enough room to choose. The private wish may look like ambition from outside. Inside, it can be much simpler: I want to stand on my own feet, and have something left to give.",
            "Eight can see where effort needs to go. You are good at making a difficult decision, organising people around a goal, or noticing which part of a plan will need more support. Your gift is turning intention into something that can last beyond the first burst of enthusiasm. Clear priorities make that gift easier to use.",
            "It is easy to start measuring a whole day by what it produced. Then rest feels like falling behind, and praise becomes hard to believe unless it comes with a result. Leave a little space for the parts of life that do not report back in numbers. They still belong to you.",
            "Write down what you want your hard work to make room for. Protect a little of it today."
        ),
        9 to Profile(
            "What you leave behind",
            "a life that means something",
            "The thing that stays with you is the person everyone else hurried past. Nine notices the wider story. Your path asks how to care about a world that you cannot hold all at once. There is generosity here, but also the quieter work of choosing where your attention can do something real.",
            "You want to feel that your time has touched something beyond your own to-do list. Nine can long for a cause, a creative work, or a simple way of leaving a place better than it was. The scale matters less than the feeling: this meant something to me, and it reached someone else.",
            "Nine can connect a personal experience to something other people recognise. You help by telling a story, bringing different people together, or seeing dignity where others only see a problem. Your gift is perspective with feeling in it. It can make a person feel included without asking them to become like everybody else.",
            "Sometimes you keep holding on because letting go feels like admitting you did not care enough. A finished chapter can still have mattered. You can thank an old hope for what it taught you without giving it the rest of your life. Making room is a kind of care too.",
            "Finish one small obligation that has been following you around. Let finished be enough."
        ),
        11 to Profile(
            "The feeling before the words",
            "meaning you can live with",
            "You sense there is more to a moment before you can say what it is. Eleven gives that sensitivity a place in the story, alongside the patience of Two. The path is learning when to listen to a feeling and when to give it time. You do not have to turn every strong impression into an immediate decision.",
            "You want a life that feels right from the inside, even when it looks ordinary from the street. Eleven’s wish is for meaning you can recognise in the way you spend a day. A good conversation. Work you believe in. A little quiet. Something that helps what you feel become something you can actually live.",
            "Eleven can put words around something another person has felt but never managed to explain. Your gift may show up through art, teaching, listening, or one sentence that makes someone stop and breathe. It becomes useful through practice. An impression needs a form before someone else can hold it.",
            "Noticing a great deal can make everything feel equally urgent. You are allowed to leave some thoughts unanswered until morning. Small, ordinary habits can give a sensitive mind somewhere to rest. Having an idea is one moment; deciding what to do with it is another.",
            "Write down one strong impression, then return to it after a quiet break."
        ),
        22 to Profile(
            "A dream with a doorstep",
            "something lasting and useful",
            "You can picture the finished thing before the first piece is in place. Twenty-two pairs a large idea with the patience of Four. Its story lives between the sketch and the workbench: what would it take to make this useful? The path becomes easier when the next step is small enough to do on an ordinary day.",
            "You want to make something that will still matter after the excitement settles. A place, a project, a way of helping that does not depend on you being there every minute. Twenty-two wants a dream with a doorstep: something another person can enter. It is a tender wish, even when it comes dressed as a practical plan.",
            "Twenty-two looks for a way to make good intentions work at scale. You see how tasks, people, and ideas could support one another. Your gift is giving a large ambition a usable shape. It grows when you explain the plan clearly enough that someone else can add to it, instead of waiting for you to do every part.",
            "A big vision can make a small beginning feel embarrassing. It is tempting to wait for enough time, enough help, or a version of yourself who feels more ready. Start with the part that can be useful now. A modest first attempt gives the bigger idea somewhere to stand.",
            "Make the smallest useful version of one idea. Let someone try it before you expand it."
        ),
        33 to Profile(
            "What care can teach",
            "a kinder way to be together",
            "You explain something again, a little differently, because you can see the other person is nearly there. Thirty-three brings the care of Six into teaching and encouragement. Its story asks how to help someone grow without making their progress a test of your worth. The best lesson may be the patience you show while they are learning.",
            "You wish for a world where people do not have to earn tenderness by getting everything right. Thirty-three holds that hope close. It can begin at home, in a friendship, or in the way you speak to someone who made a mistake. The more private question is whether you can offer yourself the same welcome.",
            "Thirty-three can make a difficult lesson feel human. You find the example, the kind word, or the practical support that lets someone try again. Your gift is not having all the answers. It is helping another person feel able to look for their own, and knowing when to step back so they can.",
            "Being the understanding one can leave little room for your own bad days. You do not have to turn every struggle into a lesson for someone else. Sometimes you need a friend, a meal, and an evening with nothing to fix. Receiving care belongs in this story as much as giving it.",
            "Let someone do a small kindness for you. Resist the urge to repay it immediately."
        )
    )
}
