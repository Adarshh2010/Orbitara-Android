/**
 * Things nearly everyone feels about themselves and rarely hears said out loud. An astrologer
 * who names one, tied to a placement, makes the reader feel seen ("is that me?"). Used sparingly
 * by Ask and the daily horoscope: one or two at most, never as a list, never the same twice
 * in a conversation. Gender- and age-neutral on purpose.
 */
const RELATABLE_TRUTHS = [
  'You notice things other people walk straight past.',
  'You put in more effort than anyone ever sees.',
  'People feel comfortable around you without knowing why.',
  'You read a room within seconds of walking into it.',
  'You are the one people call when it really matters.',
  'You know more than you let on, and you keep it to yourself.',
  'People take time to understand you, and the ones who do, stay.',
  'You avoid conflict, but you never forget what was said.',
  'You give second chances more often than people deserve them.',
  'You stand out in a crowd even when you are trying not to.',
  'Your charm works quietly; people remember you after you leave.',
  'You think about other people\'s feelings before your own.',
  'You are harder on yourself than anyone else is on you.',
  'There is a side of you very few people have seen.',
  'You can be the life of the room and still need a quiet night after.',
  'You sense something is off long before anyone says it.',
  'You care deeply, and you show it in what you do more than in words.',
  'You have plans you have not told anyone about yet.',
  'You remember small things about people that they forgot telling you.',
  'You want to be understood more than you want to be agreed with.',
  'You are loyal, sometimes more than is good for you.',
  'You rewrite a message three times before you send it.',
  'You often know the answer and wait for someone else to say it.',
  'People come to you for advice, and you rarely ask for it yourself.',
  'You hold it together in front of others and let it out in private.',
  'You have outgrown people you still love.',
  'You are more capable than your current situation shows.',
  'You light up when someone truly listens to you.',
  'You trusted the wrong person once, and it taught you to read people.',
  'You value your independence, and you still want someone who stays.',
  'You see what people could be before they see it themselves.',
  'You quietly carry more than your share.',
  'You can tell when someone is being fake.',
  'You do your best work when someone believes in you.',
  'You are warmer than your first impression.',
  'Your instincts about people are usually right.',
  'You keep promises even when nobody would notice if you broke them.',
  'Your humour is the kind only the people close to you fully get.',
  'You had to grow up faster than most.',
  'Part of you is always planning the next chapter.',
  'You make other people feel better about themselves without trying.',
  'You lead without asking for the title, and people follow.',
  'You are the friend who remembers the birthday.',
  'You need time alone to come back to yourself.',
  'You hate being rushed into a decision you have not felt yet.',
];

/** The rule text that hands the list to a prompt. */
function relatableTruthsRule() {
  return [
    'THE THINGS THEY FEEL BUT NEVER HEAR SAID. Weave in one, at most two, observations that make the reader feel seen, chosen to fit their chart and what they asked, said to them in your own words and tied to a placement when you can ("that Moon in Scorpio is why you notice what others miss"). Never as a list, never the same one twice in a conversation, and never more than two in an answer. Draw from these, or from your own reading in the same spirit:',
    RELATABLE_TRUTHS.map((t) => `- ${t}`).join('\n'),
  ].join('\n');
}

module.exports = { RELATABLE_TRUTHS, relatableTruthsRule };
