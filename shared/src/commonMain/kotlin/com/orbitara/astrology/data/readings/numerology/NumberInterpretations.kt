package com.orbitara.astrology.data.readings

/**
 * What each number looks like in an ordinary life, one short reading for each of its three places.
 * The traits are the ones numerologists agree on (One independence and stubbornness, Two tact and
 * indecision, and so on); the scenes are our own. Two short paragraphs: how it shows, then its effect.
 */
internal object NumberInterpretations {
    data class Reading(val life: String, val soul: String, val expression: String)

    val readings = mapOf(
        1 to Reading(
            "You like to decide for yourself. At work you are often the one who says “let’s just start” while others are still talking.\n\nIn real life this makes you brave and quick. It can also make you stubborn, and asking for help can feel harder than doing it all alone.",
            "Inside, you want a say in your own life. A day planned by someone else tires you, even when the plan is nice.\n\nIn love you need a partner who asks what you want first. When you get to choose, you become much easier to be close to.",
            "You are good at getting things moving. Give you a blank page or a stuck group and you find the first step.\n\nYou do well where you can lead or build something of your own. The habit that helps most is finishing what you were excited to start.",
        ),
        2 to Reading(
            "You notice how people feel before they say it. In a family fight or a tense meeting, you are often the one who calms it down.\n\nIn real life people trust you quickly. The cost is that you may say “I don’t mind” when you do, then feel hurt that nobody knew.",
            "Inside, you want to be remembered. A “reached home?” text can mean more to you than an expensive gift.\n\nIn love you need steady attention, with no guessing games. Saying plainly what makes you feel cared for saves you many quiet, unhappy evenings.",
            "You are good at working with people. You hear what both sides mean and can put it into words they both accept.\n\nYou do well in teams, teaching, support or anything built on trust. Your next step is to share your own opinion before everyone else has finished.",
        ),
        3 to Reading(
            "You make things lighter. You are the one who tells the story, plans the outing, or finds the words everyone was looking for.\n\nIn real life people remember you. Your test is focus: many ideas begin with energy, then wait half done while a newer one takes over.",
            "Inside, you want to be heard, and not only when you are being funny. You feel best with someone who stays when the jokes stop.\n\nIn love you need talk, play and real interest in your day. Silence from a partner can hurt you more than an argument.",
            "You are good at explaining. You can turn a dull or confusing idea into something people enjoy hearing.\n\nWriting, design, teaching, sales and anything with an audience suit you. Pick one idea and finish it, because your finished work opens more doors than your plans.",
        ),
        4 to Reading(
            "You are the one people can count on. You pay on time, keep your word and quietly fix what others forgot.\n\nIn real life this builds a solid home and career, slowly and surely. Your test is change: when plans shift at the last minute, you can get tense or dig in.",
            "Inside, you want to know where you stand. A clear answer, even a hard one, lets you sleep better than a maybe.\n\nIn love you need someone who does what they said. Small kept promises make you feel safer than any big speech.",
            "You are good at making ideas work. Where others see a dream, you see the steps, the cost and the missing piece.\n\nBuilding, finance, planning, health and technical work suit you. Let others carry part of the load, so being reliable never turns into being worn out.",
        ),
        5 to Reading(
            "You learn by doing. A new city, a new job or a stranger’s story teaches you more than any book.\n\nIn real life you adapt fast and rarely stay stuck. Your test is staying: when something gets routine, you may leave just before it would have paid off.",
            "Inside, you want room to breathe. You can love deeply and still need an evening that belongs only to you.\n\nIn love you need trust and some space. Asking for that time early works far better than pulling away when you feel crowded.",
            "You are good with change. When a plan falls apart, you are often the first to find another way.\n\nTravel, media, sales, events and fast-moving work suit you. Keep one thing steady, like your savings or one skill, and your freedom lasts longer.",
        ),
        6 to Reading(
            "You take care of people. Friends call you when things go wrong, and home runs better when you are in it.\n\nIn real life you are deeply loved for this. Your test is doing too much: you fix, plan and worry for everyone, then wonder who looks after you.",
            "Inside, you want a warm home and people who stay. A shared meal can do more for you than a big night out.\n\nIn love you give a lot and need some of it back. Ask for one small thing directly, so nobody has to guess.",
            "You are good at making people feel looked after. You notice what a room, a child or a tired friend needs.\n\nTeaching, health, food, design and family work suit you. Help without taking over, and people grow stronger around you.",
        ),
        7 to Reading(
            "You think before you speak. While others accept the first answer, you go home and look it up.\n\nIn real life this makes you wise and hard to fool. Your test is getting stuck in your head: you may think about a choice for weeks when one small try would tell you.",
            "Inside, you want quiet and honesty. Small talk drains you, but one real conversation can carry you for days.\n\nIn love you need someone who does not panic when you go silent. Saying “I need an hour, then I’m yours” keeps you both close.",
            "You are good at finding the real reason. You spot the mistake, the pattern, the detail that does not fit.\n\nResearch, technology, writing, health and analysis suit you. Share what you learn in simple words, because people value your mind most when they can follow it.",
        ),
        8 to Reading(
            "You want to build something that counts. Money, respect and results matter to you, and you are ready to work for them.\n\nIn real life you can rise far and carry big responsibility. Your test is balance: work can take the hours that your health and family needed.",
            "Inside, you want to feel in control of your life. Having savings and a say at work helps you relax.\n\nIn love you need respect, and someone who sees the person behind the strength. Letting them help you is also a way of trusting them.",
            "You are good at running things. You can set a price, make a hard call and keep people moving to a goal.\n\nBusiness, finance, law and leadership suit you. Be as fair as you are firm, because people work hardest for someone they trust.",
        ),
        9 to Reading(
            "You care about more than yourself. Unfair things bother you, and strangers often tell you their whole story.\n\nIn real life you are generous and people feel it. Your test is letting go: old friends, old hurts and old plans can stay with you long after they ended.",
            "Inside, you want your life to mean something to others. A thank-you from someone you helped stays with you for years.\n\nIn love you give easily and forgive a lot. You need a person who gives back, so your kindness does not turn into tiredness.",
            "You are good at understanding all kinds of people. You can speak for those who are not heard.\n\nTeaching, art, medicine, law and social work suit you. Choose one cause or one project at a time, because finishing one helps more people than worrying about ten.",
        ),
        11 to Reading(
            "You sense things early. You often know something is wrong before anyone says it, and your first feeling is often worth checking.\n\nIn real life you can inspire people without trying. Your test is nerves: so much feeling can turn into worry, poor sleep or doubting yourself.",
            "Inside, you want a deep bond and a life with meaning. Ordinary talk can leave you lonely in a full room.\n\nIn love you need a gentle person who takes your feelings seriously. Time alone each day helps you know which feelings are truly yours.",
            "You are good at giving people hope. You put into words what others only feel.\n\nTeaching, counselling, art, music and writing suit you. Turn one idea into something real this month, since inspiration helps others only when it leaves your head.",
        ),
        22 to Reading(
            "You dream big and can also build. You see the whole plan, and then the first ten steps.\n\nIn real life you can make things that last, like a business, a school or a strong family. Your test is pressure: you may feel that anything small is not worth doing.",
            "Inside, you want to leave something behind that helps people. Easy success does not satisfy you for long.\n\nIn love you need a partner who believes in your plans and also makes you stop for dinner. Rest is part of the building.",
            "You are good at turning a big idea into a working plan that others can join.\n\nConstruction, business, government and large projects suit you. Start with a small version that works, because people will back what they can already see.",
        ),
        33 to Reading(
            "You lead with kindness. People bring you their problems, and they often leave feeling lighter.\n\nIn real life you can heal families and guide many people. Your test is limits: you may carry everyone’s pain and feel guilty for resting.",
            "Inside, you want to love people well and see them happy. It can be hard to enjoy your day when someone close is sad.\n\nIn love you need someone who looks after you too. Saying no at times keeps your love warm instead of tired.",
            "You are good at teaching by example. People copy your patience more than your advice.\n\nTeaching, care work, counselling and art suit you. Help people learn to do it themselves, and your kindness keeps working after you leave the room.",
        ),
    )
}
