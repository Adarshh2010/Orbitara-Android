package com.orbitara.astrology.data

/**
 * What the reader's Sun, Moon and Rising sign mean in everyday life.
 *
 * Written for the reader, not for an astrologer: one line they'll recognise themselves in, a
 * short paragraph, and three moments from ordinary life (a group chat, a menu, a bad day) so the
 * placement reads as true rather than as a horoscope. Shared by the birth chart's first-open
 * introduction and Explore's big three.
 */
object SignReadings {

    enum class Point(val label: String, val meaning: String) {
        SUN("Sun", "the core of you"),
        MOON("Moon", "your inner world"),
        RISING("Rising", "how people meet you"),
    }

    data class Reading(val line: String, val body: String, val inLife: List<String>)

    fun of(point: Point, sign: String?): Reading? {
        val key = sign?.trim()?.lowercase()?.takeIf { it.isNotEmpty() } ?: return null
        val readings = SIGNS[key] ?: return null
        return when (point) {
            Point.SUN -> readings.sun
            Point.MOON -> readings.moon
            Point.RISING -> readings.rising
        }
    }

    private class Three(val sun: Reading, val moon: Reading, val rising: Reading)

    private val SIGNS: Map<String, Three> = mapOf(
        "aries" to Three(
            sun = Reading(
                "You were built to go first, and you feel most alive when you do.",
                "Aries Sun people decide fast and start before the plan is finished. You are honest to the point of bluntness, quick to anger and quicker to forgive. Waiting drains you more than hard work does. At your best you are the one who gets things moving: at work, in the family group chat, in a friendship that went quiet. Your lesson is finishing what you start.",
                listOf(
                    "You reply first and think about it on the way.",
                    "A slow week tires you more than a busy one.",
                    "You'd rather hear the hard truth today than a soft one next month.",
                ),
            ),
            moon = Reading(
                "You feel things fast and hot, and you need them out, not held in.",
                "With the Moon in Aries your feelings arrive like weather: sudden, strong, then gone. You calm down by doing something, a walk, a workout, cleaning the whole kitchen at night. Sulking and the silent treatment confuse you; you would rather have the argument and be done. You need someone who can take your heat without taking it personally, and who gives you room to cool off.",
                listOf(
                    "When upset, you need to move, not talk it through.",
                    "You forget a fight hours before the other person does.",
                    "Being told to calm down makes it worse, every time.",
                ),
            ),
            rising = Reading(
                "People meet you as direct, quick and a little fearless.",
                "Aries Rising walks into a room like it has somewhere to be. People read you as confident and straightforward, sometimes as impatient, even when you are nervous inside. You tend to have a quick walk, a strong face and a way of saying what others were only thinking. First impressions of you are rarely neutral, which is why people remember you.",
                listOf(
                    "Strangers ask you for directions, or to take charge.",
                    "You get called intimidating before people know you.",
                    "You fix the problem while others are still discussing it.",
                ),
            ),
        ),
        "taurus" to Three(
            sun = Reading(
                "You build slowly and you build to last, in money, love and habits.",
                "Taurus Sun people trust what they can touch: a steady job, a good meal, a person who keeps showing up. You are patient, loyal and harder to move than anyone expects. A change has to make sense to you before you'll take it. Comfort is not laziness for you; it is how you recharge. Your lesson is letting go of something once it has stopped being good for you.",
                listOf(
                    "You'll eat at the same place for years if it's good.",
                    "Once you choose someone, you're in it for the long haul.",
                    "Pressure makes you slower, not faster.",
                ),
            ),
            moon = Reading(
                "You feel safe through your senses: food, touch, a calm home.",
                "With the Moon in Taurus your feelings move slowly and run deep. You don't fall apart in public; you go quiet and steady yourself. A warm meal, a long shower, your own bed and familiar music fix more than any talk. You need someone reliable over someone flashy, and you show love by feeding people and remembering what they like.",
                listOf(
                    "A bad day ends better with good food than with advice.",
                    "You hold a grudge quietly, and for a long time.",
                    "A sudden change of plans can spoil your whole mood.",
                ),
            ),
            rising = Reading(
                "People meet you as calm, warm and easy to trust.",
                "Taurus Rising gives a grounded, unhurried first impression. People feel settled around you and often tell you things they haven't told anyone. You care about how things feel and look: good fabric, a nice scent, a clean space. You may come across as easy-going, but people learn that once your mind is made up, it stays made up.",
                listOf(
                    "People say you have a calming voice.",
                    "You dress for comfort first, and still look put together.",
                    "You're rarely the first to speak, and often the one remembered.",
                ),
            ),
        ),
        "gemini" to Three(
            sun = Reading(
                "Your mind is your gift: quick, curious and always making connections.",
                "Gemini Sun people learn by talking, reading and asking one more question. You can hold two opinions at once and see both sides of nearly anything, which makes you a good friend and a hard person to pin down. Routine bores you fast. You do your best work with variety, people around you and room to change your mind. Your lesson is depth: staying with one thing long enough to master it.",
                listOf(
                    "You have twelve tabs open, in your browser and in your head.",
                    "You can talk to anyone, from a child to a CEO.",
                    "You know a little about everything, and a lot about a few things.",
                ),
            ),
            moon = Reading(
                "You settle a feeling by putting it into words.",
                "With the Moon in Gemini you need to say a feeling before you can let it go. Texting a friend, writing it down or a long late-night chat helps you more than silence. Your mood can change quickly, and you're often more anxious than you look. You need someone who is also a friend: who talks with you, laughs with you and never makes you feel like too much.",
                listOf(
                    "You overthink at night, then feel fine in the morning.",
                    "A good conversation fixes a bad mood fast.",
                    "You joke about the things that actually hurt.",
                ),
            ),
            rising = Reading(
                "People meet you as bright, chatty and younger than your age.",
                "Gemini Rising makes a lively first impression. People see quick eyes, expressive hands and someone who can talk about anything. You often look younger than you are, and you put people at ease by asking questions. Some mistake your lightness for not being serious; they find out later how much you notice and remember.",
                listOf(
                    "You're the one who keeps the group chat alive.",
                    "People think you're relaxed when you're actually nervous.",
                    "You're good at small talk, and secretly prefer deep talk.",
                ),
            ),
        ),
        "cancer" to Three(
            sun = Reading(
                "You protect what you love, and you love more deeply than you show.",
                "Cancer Sun people lead with care. You remember birthdays, notice when someone is off and make any place feel like home. Under the soft side is a strong one: you will fight for your family and your people without a second thought. Your moods move with what is happening around you. Your lesson is caring for yourself as well as you care for everyone else.",
                listOf(
                    "Your friends call you when something goes wrong.",
                    "You keep old messages, photos and cards for years.",
                    "You need home to feel safe before you can relax.",
                ),
            ),
            moon = Reading(
                "You feel everything, and you need a safe place to set it down.",
                "The Moon is at home in Cancer, so your feelings are strong and honest. You pick up the mood of a room before anyone speaks. When hurt, you pull back into your shell, and it takes gentleness, not logic, to bring you out. Family, food and familiar faces settle you. You need someone who is emotionally present and makes home the safest place in the world.",
                listOf(
                    "You cry at films, adverts and other people's good news.",
                    "You remember exactly how someone made you feel.",
                    "Home-cooked food helps you more than going out.",
                ),
            ),
            rising = Reading(
                "People meet you as gentle, caring and easy to open up to.",
                "Cancer Rising gives a soft, kind first impression. People feel looked after around you, and you often end up being the one who checks everyone has eaten. You can be shy with new people and take time to show your true self. Your face tends to show what you feel, so a bad day is hard to hide.",
                listOf(
                    "Strangers tell you their life story within minutes.",
                    "You're careful with new people until you feel safe.",
                    "Your mood is easy to read on your face.",
                ),
            ),
        ),
        "leo" to Three(
            sun = Reading(
                "You were made to be seen, and to make others feel seen.",
                "Leo Sun people have a warmth that fills a room. You're generous, loyal and proud, and you want your life to mean something. You love big, give big, and get hurt when that effort goes unnoticed. Creating, leading, performing, or simply being admired for what you do keeps you alive. Your lesson is knowing your worth even on the days no one is clapping.",
                listOf(
                    "You remember who showed up for your big moments.",
                    "You can't do anything halfway, least of all love.",
                    "Being ignored hurts you more than being criticised.",
                ),
            ),
            moon = Reading(
                "You need to feel special to the people who matter to you.",
                "With the Moon in Leo your heart is warm and dramatic, in the best way. You feel loved when someone makes an effort: a surprise, a compliment in front of others, choosing you first. When hurt, your pride steps in and you may act like you don't care. Play, laughter and making things restore you. You need someone who is proud to be with you, and shows it.",
                listOf(
                    "A small gesture from the right person makes your week.",
                    "You'd rather go out than sulk at home.",
                    "You hide hurt behind a confident face.",
                ),
            ),
            rising = Reading(
                "People meet you as confident, warm and impossible to miss.",
                "Leo Rising walks in and people look up. Your hair, your smile or simply your presence stands out, even when you're tired. People see you as confident and sunny, and expect you to lead. You care how you present yourself, and it shows. Underneath, you want to be liked more than you let on.",
                listOf(
                    "People assume you're the most confident one in the room.",
                    "You light up when someone notices your style.",
                    "You're handed the lead in group plans without asking.",
                ),
            ),
        ),
        "virgo" to Three(
            sun = Reading(
                "You make things better, one careful detail at a time.",
                "Virgo Sun people notice what others miss and quietly fix it. You're practical, useful and kinder than your critical streak suggests. You feel calm when your days have order, your list is under control and you're good at what you do. You worry more than you say. Your lesson is accepting good enough, in your work and in yourself.",
                listOf(
                    "You re-read a message three times before sending it.",
                    "You show love by helping, not by saying it.",
                    "You're your own harshest critic, by far.",
                ),
            ),
            moon = Reading(
                "You feel calmer when life is in order, and your feelings are too.",
                "With the Moon in Virgo you handle feelings by sorting them. When upset you clean, plan, make lists or solve someone else's problem. You can be hard on yourself when things go wrong and feel guilty resting. Routine, a tidy space and small useful tasks settle you. You need someone who notices your quiet efforts and lets you be imperfect.",
                listOf(
                    "You clean when you're stressed.",
                    "You worry about health, money and details at 2 a.m.",
                    "A thank-you means more to you than a gift.",
                ),
            ),
            rising = Reading(
                "People meet you as composed, neat and quietly clever.",
                "Virgo Rising gives a clean, careful first impression. People see someone tidy, reliable and a little reserved, who probably has a plan. You come across as modest even when you're the most capable person in the room. You read people fast and catch small details, and you tend to look younger than your age.",
                listOf(
                    "People trust you with the important paperwork.",
                    "You spot a typo or a stain before anyone else.",
                    "You look calm while running through every scenario inside.",
                ),
            ),
        ),
        "libra" to Three(
            sun = Reading(
                "You bring balance, beauty and fairness wherever you go.",
                "Libra Sun people are made for partnership. You see every side, can't stand unfairness and smooth over tension without anyone noticing. You care about how things look and feel: a good room, good clothes, kind words. Decisions can be hard because you weigh everything and everyone. Your lesson is choosing what you want, even when someone may be disappointed.",
                listOf(
                    "You take ages to choose from a menu.",
                    "You're the peacemaker in your friend group.",
                    "Rude people and ugly places drain you fast.",
                ),
            ),
            moon = Reading(
                "You feel safe when there's peace, and someone to share life with.",
                "With the Moon in Libra, conflict upsets you more than you show. You need harmony around you to relax, and you may keep the peace at your own expense. Beauty calms you: music, art, a lovely space, someone to talk to. You do better in pairs than alone. You need someone fair and gentle, willing to talk things through without raising their voice.",
                listOf(
                    "You agree to keep the peace, then regret it later.",
                    "A tense home makes it hard to think.",
                    "Talking it out with one person helps more than writing it down.",
                ),
            ),
            rising = Reading(
                "People meet you as charming, graceful and easy to like.",
                "Libra Rising has a natural charm. People see a pleasant face, good manners and a sense of style, and feel comfortable around you. You make a good first impression, and make others feel attractive and heard. Behind the smile you're weighing everyone up, and you rarely show irritation in public.",
                listOf(
                    "People call you so nice within the first meeting.",
                    "You hate arriving looking messy.",
                    "You find it hard to say no face to face.",
                ),
            ),
        ),
        "scorpio" to Three(
            sun = Reading(
                "You feel deeply, see clearly and never do anything halfway.",
                "Scorpio Sun people live at full intensity. You notice what people hide and want the truth more than comfort. You are fiercely loyal and slow to trust, and once betrayed, you rarely forget. You take on what would break other people and often come back stronger from loss. Your lesson is letting people in before you are completely sure of them.",
                listOf(
                    "You can tell when someone is lying, and you remember it.",
                    "You'd rather have three real friends than thirty easy ones.",
                    "You go quiet when you're most hurt.",
                ),
            ),
            moon = Reading(
                "You feel things powerfully and privately, and trust takes time.",
                "With the Moon in Scorpio your feelings run deep and you keep most of them hidden. You need to trust someone completely before you show them who you really are. When hurt, you withdraw, and you may test people to see if they'll stay. Time alone, honesty and real closeness heal you. You need someone who doesn't play games and isn't scared of your depth.",
                listOf(
                    "You remember small betrayals years later.",
                    "You need time alone to process, not company.",
                    "Small talk tires you; real talk wakes you up.",
                ),
            ),
            rising = Reading(
                "People meet you as magnetic, private and hard to read.",
                "Scorpio Rising gives an intense first impression. People notice your eyes, and a stillness that makes them want to know more. You come across as private, even mysterious, and you choose carefully what you reveal. Some find you intimidating at first. Those who get close discover how loyal and protective you are.",
                listOf(
                    "People say they couldn't read you at first.",
                    "You notice everything in a room without saying much.",
                    "You keep your private life truly private.",
                ),
            ),
        ),
        "sagittarius" to Three(
            sun = Reading(
                "You need room to grow, roam and believe in something bigger.",
                "Sagittarius Sun people are optimists with restless feet. You're honest, funny and always looking for the next place, idea or teacher. You need freedom more than security, and feeling trapped is the one thing you can't stand. You tell the truth even when it's awkward. Your lesson is commitment: staying long enough for something good to grow.",
                listOf(
                    "You plan the next trip on the way home from this one.",
                    "You laugh at the wrong moment, often.",
                    "Big ideas come easily; routine does not.",
                ),
            ),
            moon = Reading(
                "You feel better with space, movement and something to look forward to.",
                "With the Moon in Sagittarius you don't stay down for long. You bounce back with a plan, a joke or a change of scene. Heavy feelings can make you restless, and you may avoid them by staying busy. Travel, learning, the outdoors and laughter heal you. You need someone who is also your partner in adventure, and who doesn't hold you too tightly.",
                listOf(
                    "You book something to look forward to when you feel low.",
                    "Being told what to do makes you want the opposite.",
                    "You need your own space, even when you're happy together.",
                ),
            ),
            rising = Reading(
                "People meet you as friendly, open and up for anything.",
                "Sagittarius Rising makes a cheerful, open first impression. People see a big smile, an easy laugh and someone who'll say yes to a plan. You carry yourself loosely and talk with your hands. You can be blunt without meaning to. Strangers feel like old friends around you, and you collect friends from everywhere.",
                listOf(
                    "You make friends on trains, on planes and in queues.",
                    "People say you're so easy to talk to.",
                    "You say what you think, and apologise later.",
                ),
            ),
        ),
        "capricorn" to Three(
            sun = Reading(
                "You climb steadily, and you get where you mean to go.",
                "Capricorn Sun people take life seriously, and themselves less seriously than people think. You're responsible, ambitious and patient, and you often grew up early. You respect effort, keep your word and plan years ahead. Your dry humour surprises people. You tend to get better with age, more relaxed and more yourself. Your lesson is enjoying the climb, not only the summit.",
                listOf(
                    "You were the mature one as a child.",
                    "You'd rather earn it than be handed it.",
                    "Rest feels wrong until the work is done.",
                ),
            ),
            moon = Reading(
                "You feel safe through effort, control and getting things right.",
                "With the Moon in Capricorn you keep your feelings to yourself and handle problems on your own. Showing emotion can feel like weakness to you, so you work, plan or fix instead. You're deeply loyal and show love through responsibility. You need someone dependable, who respects your ambitions and gently reminds you that you're allowed to rest.",
                listOf(
                    "You'd rather solve it alone than ask for help.",
                    "Being useful makes you feel loved.",
                    "You worry about the future more than the present.",
                ),
            ),
            rising = Reading(
                "People meet you as serious, capable and older than your years.",
                "Capricorn Rising gives a composed, mature first impression. People take you seriously from the first meeting, and many assume you're older or more senior than you are. You can seem reserved, even strict, until you relax and your dry humour comes out. You often look better and younger as the years go on.",
                listOf(
                    "People ask you to lead without you asking.",
                    "Strangers think you're strict until they hear you joke.",
                    "You're the one who arrives early and prepared.",
                ),
            ),
        ),
        "aquarius" to Three(
            sun = Reading(
                "You think differently, and the world needs that more than it admits.",
                "Aquarius Sun people are original, independent and focused on the bigger picture. You care about people as a whole and want fairness for everyone, while needing plenty of space for yourself. You question rules that don't make sense. Friends matter hugely to you. Your lesson is closeness: letting one person all the way in, not only the group.",
                listOf(
                    "You have friends from every kind of background.",
                    "You can't follow a rule you don't understand.",
                    "People call you a bit of a puzzle, in a good way.",
                ),
            ),
            moon = Reading(
                "You understand your feelings by stepping back from them.",
                "With the Moon in Aquarius you think about a feeling before you let yourself feel it. You stay calm in a crisis and may seem detached when you're actually overwhelmed. In love you need freedom and friendship more than drama. Time alone, ideas and good friends restore you. You need someone who is also your best friend and gives you room to be yourself.",
                listOf(
                    "You stay calm when everyone else panics.",
                    "Clingy people make you pull back.",
                    "You'd rather talk about ideas than about feelings.",
                ),
            ),
            rising = Reading(
                "People meet you as friendly, unusual and a little hard to place.",
                "Aquarius Rising makes an original first impression. People see someone friendly but a little detached, with their own style and their own opinions. You get on with everyone and belong to no one, at first. You may look calm while thinking about something else entirely. People find you interesting, and only later realise how much you care.",
                listOf(
                    "People call you different within minutes.",
                    "You have a style no one else could pull off.",
                    "You're friendly with everyone, and close to very few.",
                ),
            ),
        ),
        "pisces" to Three(
            sun = Reading(
                "You feel the world deeply and carry more kindness than most.",
                "Pisces Sun people are intuitive, imaginative and gentle. You pick up on other people's feelings and sometimes can't tell them apart from your own. Music, art, faith and dreams are real to you. You forgive easily, sometimes too easily. Your lesson is boundaries: keeping your kindness while protecting your time, your money and your heart.",
                listOf(
                    "You feel other people's sadness in your own body.",
                    "You daydream through meetings and still know what was said.",
                    "Saying no makes you feel guilty.",
                ),
            ),
            moon = Reading(
                "You feel everything, often before anyone says a word.",
                "With the Moon in Pisces your inner world is rich and very sensitive. You absorb the moods around you, so crowded or tense places tire you fast. Music, water, sleep, prayer or quiet creative time restore you. You may escape into daydreams when life feels harsh. You need someone gentle and emotionally safe, who helps you keep your feet on the ground.",
                listOf(
                    "A sad song can change your whole day.",
                    "You need extra sleep after days full of people.",
                    "You know how someone feels before they tell you.",
                ),
            ),
            rising = Reading(
                "People meet you as soft, dreamy and easy to confide in.",
                "Pisces Rising gives a gentle, otherworldly first impression. People notice your eyes and a softness that makes them open up. You adapt to whoever you're with, so different people describe you very differently. You can seem distracted or far away. People feel understood by you, and you often attract those who need help.",
                listOf(
                    "People tell you secrets they've told no one else.",
                    "Your style changes with your mood.",
                    "Strangers say you look kind.",
                ),
            ),
        ),
    )
}
