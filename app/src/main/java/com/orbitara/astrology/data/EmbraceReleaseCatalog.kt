package com.orbitara.astrology.data

/**
 * Hand-curated Embrace / Release pairs — Orbitara's signature daily guidance format.
 *
 * Inspired by Co-Star's "Do / Don't" but written in Orbitara's voice: warm, specific,
 * a little poetic, never preachy. "The person in line behind you" instead of "Strangers".
 *
 * ## Writing Rules
 * - Specific imagery, not abstract virtues ("A longer walk home tonight" not "Exercise")
 * - Warm, not bossy — Embrace is an invitation, Release is a gentle nudge
 * - Slightly surprising — at least one pair per set should make you pause
 * - Under 8 words per item
 * - No spiritual jargon
 *
 * ~120 sets = ~4 months of daily variety before repeating.
 */
object EmbraceReleaseCatalog {

    data class EmbraceReleaseSet(
        val embrace: List<String>,
        val release: List<String>,
    )

    /**
     * The full hand-curated pool. Each set contains 3 Embrace and 3 Release items.
     */
    val allSets: List<EmbraceReleaseSet> = listOf(
        EmbraceReleaseSet(
            embrace = listOf("The person in line behind you", "A longer walk home tonight", "Saying it badly"),
            release = listOf("Scrolling their page at 2am", "The shortcut", "Rehearsing it perfectly"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Cold water first thing", "That friend you haven't called", "The messy first draft"),
            release = listOf("The snooze button", "The group chat you're muting", "The fear of being bad at it"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Cooking something slow", "Wearing the good outfit today", "Asking for help"),
            release = listOf("Ordering out of boredom", "Saving it for later", "Doing it all yourself again"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The random playlist", "Sitting with the feeling", "An honest 'I don't know'"),
            release = listOf("The algorithm", "Numbing it", "Pretending you're fine"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The conversation you're dreading", "Getting off your phone", "The outfit that makes you feel like you"),
            release = listOf("The silence that replaces it", "One more scroll", "The one that makes you blend in"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Saying no without explaining", "The book on your nightstand", "Starting before you're ready"),
            release = listOf("Over-explaining your boundaries", "The show you've already seen", "Waiting for the perfect moment"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Eye contact", "That thing you keep postponing", "Morning sunlight"),
            release = listOf("Looking away first", "The excuse you keep using", "Screen light before sunrise"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The uncomfortable chair", "Your actual opinion", "An early night"),
            release = listOf("The comfortable lie", "What you think they want to hear", "The revenge bedtime scroll"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The handwritten note", "Eating at the table", "Complimenting a stranger"),
            release = listOf("The drafted DM you won't send", "Eating over the sink", "Comparing yourself to a stranger"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The drive with no destination", "Saying 'I was wrong'", "The rain"),
            release = listOf("The route you always take", "Saying 'I'm sorry you feel that way'", "The umbrella today"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The friend who challenges you", "Natural light", "Doing nothing on purpose"),
            release = listOf("The friend who only agrees", "Blue light after midnight", "Doing nothing by accident"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your morning face", "The park bench", "Answering the phone"),
            release = listOf("The filter", "The desk chair", "Reading the text and closing the app"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The awkward pause", "Your childhood hobby", "Walking in the door slowly"),
            release = listOf("Filling every silence", "Your current distraction", "Rushing to the next thing"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The full glass of water", "Leaving the party early", "Telling someone what they mean to you"),
            release = listOf("The third coffee", "Staying out of obligation", "Assuming they already know"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your hands", "The slower route", "Being wrong out loud"),
            release = listOf("Your phone", "The fastest option", "Being right in your head"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The open window", "Your body's first answer", "Something analog"),
            release = listOf("The closed curtain", "Your brain's second-guessing", "Something with a screen"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The meal you used to love", "Walking without headphones", "Texting back immediately"),
            release = listOf("The meal you eat because it's fast", "Walking to a podcast", "The calculated wait time"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your real laugh", "The thing that scares you a little", "Making plans with one person"),
            release = listOf("Your polite laugh", "The thing that bores you completely", "Making plans with everyone"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Buying the flowers", "The deep breath before you speak", "Bare feet"),
            release = listOf("Walking past the flowers", "The word that comes out first", "Shoes you don't need"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Stretching in the doorway", "An old photo", "The thing you'd tell your best friend to do"),
            release = listOf("Sitting in the same position", "Your camera roll", "The thing you won't do yourself"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The long hug", "Cleaning one surface", "Your weird side"),
            release = listOf("The side hug", "Scrolling cleaning content", "Your curated side"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Singing badly in the car", "The cheaper option", "Going first"),
            release = listOf("Mouthing the words", "The option that impresses", "Waiting for someone else to go"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your grandmother's advice", "Getting lost", "Sleeping with the window open"),
            release = listOf("The internet's advice", "Google Maps", "Sleeping with the TV on"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Drawing on a napkin", "Leftovers", "The neighbourhood you've never explored"),
            release = listOf("Scrolling Pinterest", "Ubereats again", "The neighbourhood you always stick to"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The voice note", "Your reflection without fixing anything", "Saying grace"),
            release = listOf("The edited text", "Your reflection followed by a product", "Eating while scrolling"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The nap you need", "Forgiving them without telling them", "Doing the dishes by hand"),
            release = listOf("The nap you're avoiding", "Holding it over them", "Adding them to the pile"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Watching the sunset for real", "Your 'no' without the reason", "Taking yourself out"),
            release = listOf("Watching the sunset for the photo", "Your 'no' with the novel", "Waiting to be taken out"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Paper and pen", "The jeans that fit", "A phone call instead"),
            release = listOf("Another app", "The jeans you'll fit into eventually", "Another text thread"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Making your bed slowly", "The silence after a good cry", "Trying the new thing alone"),
            release = listOf("Rushing past the morning", "The distraction after a good cry", "Waiting until someone joins you"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your untidy desk", "Being seen mid-process", "The library"),
            release = listOf("The Instagram-ready desk", "Being seen only finished", "The laptop in bed"),
        ),
        // ── 30 more sets for variety ──────────────────────────────────
        EmbraceReleaseSet(
            embrace = listOf("A handshake", "The smaller plate", "Something green"),
            release = listOf("The wave from across the room", "The bigger plate out of habit", "Something packaged"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The compliment you received", "A candle", "Saying 'that hurt'"),
            release = listOf("The compliment you deflected", "Another notification", "Saying 'it's fine'"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Reading the whole article", "Unplugging for an hour", "Your own company"),
            release = listOf("Reading the headline", "Refreshing every five minutes", "The need to be entertained"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Cold air on your face", "Rearranging one room", "Writing without publishing"),
            release = listOf("Central heating all day", "Buying something new for it", "Writing for the likes"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The neighbour you've never spoken to", "A bath", "Wearing less"),
            release = listOf("The follower you've never met", "Another quick shower", "Layering out of habit"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your original plan", "Fruit", "The scenic detour"),
            release = listOf("Their counter-proposal", "Sugar", "The efficient route"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Asking twice", "Sleeping on it", "The analogue clock"),
            release = listOf("Assuming the first answer", "Reacting tonight", "The phone clock"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Telling the whole story", "Your natural hair", "Arriving early"),
            release = listOf("The highlight reel", "The styling routine", "Arriving exactly on time"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Water before coffee", "That apology you owe", "A documentary"),
            release = listOf("Coffee before anything", "That grudge you're feeding", "Another episode"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your actual bedtime", "Being the first to say 'I love you'", "A pen you like"),
            release = listOf("The bedtime you tell people", "Waiting for them to say it", "The closest pen"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Boredom", "Your childhood room", "Saying 'I need you'"),
            release = listOf("Filling every gap", "Your current aesthetic", "Saying 'I'm good on my own'"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your elbows on the table", "Trusting the stranger", "Making it from scratch"),
            release = listOf("Performing table manners", "Googling the stranger", "The premade version"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Slow music", "Your honest answer", "Planting something"),
            release = listOf("Background noise", "Your diplomatic answer", "Ordering something"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The second attempt", "Watching them sleep", "Chalk on the sidewalk"),
            release = listOf("The polished debut", "Checking your phone near them", "Content for the grid"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your accent", "Eating with your fingers", "The cheap wine"),
            release = listOf("The voice you use at work", "Eating with the right fork", "The label"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("A map you can fold", "Crying in the car", "The corner seat"),
            release = listOf("A route on your phone", "Crying only at home", "The centre of attention"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The old jacket", "Sharing the last bite", "Getting rained on"),
            release = listOf("The jacket in the cart", "Keeping the last bite", "Checking the weather app again"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Ink on your hands", "Your mother's recipe", "Trusting your body"),
            release = listOf("Clean screens", "The trending recipe", "Trusting your FitBit"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The crooked picture frame", "Letting them see you cry", "Burnt toast"),
            release = listOf("Straightening everything", "Only crying alone", "Starting over on principle"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Dancing in the kitchen", "Tomorrow", "The imperfect gift"),
            release = listOf("Dancing only when invited", "Right now", "The Amazon gift card"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your shadow", "The harder conversation", "Bread and butter"),
            release = listOf("Your highlight reel", "The easier exit", "Bread and spectacle"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Resting before you're exhausted", "A secret", "Morning without a plan"),
            release = listOf("Crashing after burnout", "A status update", "Morning with 12 alarms"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The thank you note", "Your legs", "Eating outside"),
            release = listOf("The thumbs up emoji", "Your step count", "Eating at your desk"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Arriving with nothing", "Your quiet voice", "Linen"),
            release = listOf("Arriving with a gift to compensate", "Your loud voice", "Polyester"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Old friends", "Writing by hand", "A cloudy day"),
            release = listOf("New followers", "Typing faster", "The pursuit of perfect weather"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Unfinished things", "The long answer", "Sleeping past your alarm"),
            release = listOf("Only finished things", "The clever answer", "Guilt about sleeping in"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Soup", "Their vulnerability", "Sweating"),
            release = listOf("Takeout packaging", "Their performance", "Air conditioning"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your real name", "The unplanned evening", "Picking up the phone"),
            release = listOf("Your online handle", "The packed calendar", "Sending a voice note instead"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Giving without counting", "Silence between songs", "The thing you keep restarting"),
            release = listOf("Keeping score", "Autoplay", "The thing you keep abandoning"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your first instinct", "The bookshop", "Saying 'I miss you' first"),
            release = listOf("Your second-guessing", "The bestseller list", "Waiting for them to say it"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("A walk without a destination", "Daylight", "The truth, even gently"),
            release = listOf("A walk to hit the step count", "Screen brightness", "The lie, even kindly"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Second-hand things", "Your real hunger", "Going to bed angry"),
            release = listOf("New things to feel new", "Your scheduled meal", "Resolving it for the sake of it"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The slow morning", "An empty evening", "Your friend's cooking"),
            release = listOf("The productive morning", "A packed evening", "Restaurant standards"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your own pace", "Sitting on the floor", "Remembering their birthday"),
            release = listOf("Their pace", "Sitting where you're expected", "Facebook remembering for you"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("That one song on repeat", "Your strange dream", "Less"),
            release = listOf("The curated playlist", "The interpreted dream", "More"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Keeping the receipt", "Your afternoon slump", "Soft things"),
            release = listOf("The impulse return", "Caffeine through the slump", "Hard edges"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your questions", "Salt", "Arriving underdressed"),
            release = listOf("Your certainties", "Sweetener", "Arriving overdressed"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Laughing at yourself", "The stained mug", "What you actually want for dinner"),
            release = listOf("Taking yourself too seriously", "The matching set", "What's easiest"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Holding the door", "Loose plans", "Your body right now"),
            release = listOf("Letting it close", "Tight itineraries", "Your body goals"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The thank-you call", "Leftovers for breakfast", "Looking up"),
            release = listOf("The thank-you text", "Skipping breakfast", "Looking down"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Bare walls", "Your 10pm self", "Small talk with depth"),
            release = listOf("Decorating for visitors", "Your 10am self", "Deep talk without listening"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The dog walk", "Their flaws", "One tab open"),
            release = listOf("The doom scroll", "Your projection", "Twenty-three tabs open"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Handwriting that's hard to read", "Your shadow side", "An actual alarm clock"),
            release = listOf("The perfect font", "Your curated side", "Your phone as alarm"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Crumbs on the counter", "Their timeline", "A real hello"),
            release = listOf("The spotless surface", "Your timeline for them", "The performative wave"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Staring out the window", "Your strange taste", "Saying less"),
            release = listOf("Staring at the screen", "The mainstream choice", "Saying more than needed"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Cold hands, warm drink", "Showing up anyway", "Wool"),
            release = listOf("Central heating and iced coffee", "Only showing up when you feel ready", "Fast fashion"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The voicemail", "Imperfect fruit", "Ending early"),
            release = listOf("The callback anxiety", "Only the perfect ones", "Dragging it out"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Clay", "Your real answer to 'how are you?'", "Walking to the shop"),
            release = listOf("Plastic", "The automatic 'good, you?'", "Next-day delivery"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The older sibling's advice", "Rewatching your comfort film", "Hugging first"),
            release = listOf("The internet stranger's take", "The film everyone's talking about", "Waiting to be hugged"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Paper bags", "Your shaky voice", "An afternoon off"),
            release = listOf("Plastic ones", "Your rehearsed voice", "An afternoon off guilt"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The good plates", "A 9pm walk", "Your real opinion"),
            release = listOf("Saving them for guests", "A 9pm doom scroll", "The safe opinion"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("A postcard", "Dancing like no one's there", "Leaving the read receipt on"),
            release = listOf("A story post", "Dancing for the camera", "Playing games with grey ticks"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your unmade bed", "Saying 'I changed my mind'", "The scenic route home"),
            release = listOf("Making it for the photo", "Sticking with a bad decision", "The fastest route home"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Getting it wrong today", "Milk in the pan", "Their silence as an answer"),
            release = listOf("Getting it perfect never", "Milk from the carton", "Chasing their silence"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Dust in the sunlight", "Being the student", "The cheap seats"),
            release = listOf("Cleaning before you enjoy", "Being the expert", "The expensive version"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Burnt sugar", "Holding space", "Your bedside drawer"),
            release = listOf("Artificial sweetness", "Filling space", "Your cloud storage"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Moss", "Dropping the subject", "Fingerprints on the glass"),
            release = listOf("Concrete", "Bringing it up again", "A spotless surface"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Wrinkled linen", "The question that has no answer", "Dusk"),
            release = listOf("Pressed polyester", "The answer that has no question", "Midnight"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Your reflection in a window", "Oversharing once", "Home-cooked anything"),
            release = listOf("Your reflection in a filter", "Under-sharing always", "Restaurant standards"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("Wax", "Collecting nothing", "The dog-eared page"),
            release = listOf("LED", "Collecting everything", "The bookmark you never use"),
        ),
        EmbraceReleaseSet(
            embrace = listOf("The unrehearsed compliment", "Soil under your nails", "Fewer tabs"),
            release = listOf("The rehearsed small talk", "Hand sanitiser", "More research"),
        ),
    )

    /**
     * Returns today's Embrace / Release set.
     *
     * Deterministic for the same day and sign element, so re-opening the app
     * shows the same set. Rotates daily.
     */
    fun forDay(dayOfYear: Int, elementHint: String? = null): EmbraceReleaseSet {
        if (allSets.isEmpty()) return EmbraceReleaseSet(emptyList(), emptyList())
        val hash = elementHint?.hashCode() ?: 0
        val index = Math.floorMod(dayOfYear * 7 + hash, allSets.size)
        return allSets[index]
    }
}
