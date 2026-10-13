# Ask model test, 13 October 2026

Which model should write Orbitara's Ask answers? A blind test on the real Ask prompt.

## Method

- Prompt: the app's own persona, language, answer-shape and follow-up rules (read from `OrbitaraPrompt.kt`), wrapped by the backend's `buildOracleSystemPrompt`, for one sample reader (Priya, 28, Delhi) with a full chart, dasha and dated transits. Same prompt for every model. The client context was clipped at 12,000 characters (production allows 24,000), equally for all.
- Five real questions, one in Hinglish. Normal tier: 90-word answers, no thinking. Deep tier: 180-word Deep Reading, model's own thinking on.
- Judges from labs with no model in the test: Moonshot Kimi K3 scored every set; xAI Grok 4.7 returned scores for 5 of 10 sets; Qwen 3.8 Max returned none. Answers were anonymised and shuffled. Plus automatic checks: word limit, banned words, dashes, emoji, metadata JSON, exactly 4 follow-ups, Hinglish script.
- Cost: $0.81 in total, measured by OpenRouter. Script: `backend/functions/scripts/ask-model-test.js`.

Five questions is a small sample: treat gaps under about 0.5 as a tie.

## Normal answers

| Model | Overall | Grounded | Human | Insight | Rules | Follow-ups | Cost per question | Rule-check misses |
|---|---|---|---|---|---|---|---|---|
| openai/gpt-6-luna | **8.2** | 9.0 | 8.2 | 7.8 | 8.8 | 7.7 | $0.0003 | 2 |
| openai/gpt-6-luna-pro | **7.7** | 8.8 | 8.0 | 7.5 | 8.3 | 7.7 | $0.0012 | 3 |
| openai/gpt-5.6-luna | **7.0** | 8.3 | 7.7 | 8.0 | 8.2 | 6.0 | $0.0009 | 5 |
| deepseek/deepseek-v4.1-flash | **6.5** | 8.0 | 8.2 | 7.8 | 6.2 | 5.5 | $0.0007 | 3 |
| google/gemini-3.5-flash-lite | **6.0** | 6.7 | 6.2 | 6.0 | 7.7 | 6.5 | $0.0022 | 0 |
| anthropic/claude-haiku-5.5 | **5.5** | 7.2 | 7.2 | 7.2 | 5.3 | 5.0 | $0.0011 | 5 |
| openai/gpt-4o-mini | **3.3** | 6.0 | 3.3 | 4.3 | 3.8 | 2.8 | $0.0009 | 8 |

## Deep Reading

| Model | Overall | Grounded | Human | Insight | Rules | Follow-ups | Cost per question | Rule-check misses |
|---|---|---|---|---|---|---|---|---|
| anthropic/claude-sonnet-5.5 | **7.0** | 8.0 | 7.6 | 7.7 | 5.9 | 5.9 | $0.0380 | 3 |
| openai/gpt-6.1-sol | **6.7** | 8.1 | 6.7 | 7.1 | 6.6 | 7.1 | $0.0111 | 2 |

## Decision

- Normal answers: **openai/gpt-6-luna**. Top score, no invented chart facts, natural Hinglish, cheapest measured. Its only misses were dashes, which the server now removes.
- Deep Reading and the daily horoscope: **openai/gpt-6.1-sol**. Level with Claude Sonnet 5.5 on quality (Sonnet sounded slightly warmer, Sol kept the format better), at a third of the cost.
- Claude Haiku 5.5 ran long on 4 of 5 answers, dropped its follow-ups once and misplaced Jupiter once. GPT-4o-mini (the old normal model) scored lowest.

## Every answer

### standard · Q1: When will I get a better job? I've been stuck in the same role for two years.

**anthropic/claude-haiku-5.5** (128 words; 128 words > 90)

> Timing for a specific new job can't be pinned to a month from what I have here, but the chart does show a window where career movement is likely to build. Your 10th house, the house of work and status, is ruled by Mars, and Mars sits in Aquarius in your 1st house. Your running Venus antardasha (Jul 2024 to May 2027) also rules your 4th house, which ties to settling and new beginnings, so the next move is more likely to come through a change of place or setup than a quiet promotion. Jupiter, your 11th-house lord (gains and networks), is in Cancer in your 6th house of work routines through Oct 2027, which suggests the stuck feeling may ease once you actively look rather than wait.

Follow-ups: Which career moves fit best in the next year or two? · Should I stay in this role while I look for something new? · What kind of work environment suits me best right now? · How do I make a stronger case for a promotion at my current job?

**openai/gpt-6-luna** (74 words; dash)

> A better job looks more likely between now and October 2027, with the clearest opening in your current Mercury–Venus period, which runs until May 2027. Your 10th-house lord Mars is in Aquarius with Jupiter, while Jupiter’s transit through your 6th house supports active effort to improve work conditions; Saturn in your 2nd house can make salary and security feel like the sticking points. This is a promising window, not a guarantee of an offer.

Follow-ups: What kind of role would suit me better than this one? · Could I get a better salary with my next job? · What should I do this week to get my job search moving? · Why have I felt stuck in the same role for so long?

**openai/gpt-6-luna-pro** (70 words; dash)

> A better job looks more possible between now and October 2027, though the chart points to effort and competition rather than an effortless leap. You’re in Mercury–Venus until May 2027, while Jupiter moves through your 6th house of work until October 2027; that can support a move through interviews, new responsibilities, or a better-fit employer. Saturn in your 2nd house also makes it important to weigh pay and stability carefully.

Follow-ups: Could I land a better role before May 2027? · What kind of role would suit me better than this one? · What should I focus on in my job search this week? · Why has it been so hard to move on from this role?

**openai/gpt-5.6-luna** (75 words; dash)

> A better job looks most likely between October 2027 and March 2028, with groundwork starting sooner. Your Mercury–Venus period runs until May 2027, while Jupiter enters your 7th house in October 2027, supporting interviews, contracts and stronger professional alliances; the following Mercury–Sun period also activates your career lord Mars. Until then, progress may feel slower than deserved, so target roles that offer a real title or scope increase rather than only a small salary bump.

Follow-ups: Could I get a meaningful raise before changing jobs? · Which kind of role suits my chart best now? · Should I start applying before October 2027? · Why have I stayed stuck in this role so long?

**google/gemini-3.5-flash-lite** (52 words)

> Your career change can start opening up between May 2027 and March 2028, when your dasha shifts to the Sun period. Right now, Saturn is moving through your second house of career resources and finances, which tends to make progress feel slow and heavy even when you are putting in the work.

Follow-ups: Which months in 2027 are best to start applying? · What kind of role suits my career path right now? · How can I handle the frustration at work until then? · What does the current Venus period bring for my income?

**deepseek/deepseek-v4.1-flash** (146 words; 146 words > 90)

> Likely in the stretch from June 2026 into 2027, with the real shift after May 2027. Right now Mercury is your main dasha lord until 2038, and Venus antardasha runs to May 2027, which tends to keep things comfortable rather than moving. The opening comes when Jupiter enters Cancer, your 6th house of work and daily grind, from June 2026 to October 2027, and especially once the Sun antardasha starts in May 2027. Your Moon sits in your 10th house, so career matters are already close to the surface, just slow to convert. Saturn retrograde in Pisces in your 2nd also keeps income growth cautious this year.
> 
> If you want to move it faster, apply hardest in the June 2026 to May 2027 window rather than waiting for the perfect moment, and treat any role change around May 2027 as the one to say yes to.

Follow-ups: Should I start applying now or wait until mid-2026? · Will the new job come with better pay than now? · Is a switch to a different industry better for me than a promotion? · Which months in 2027 are strongest for a job offer?

**openai/gpt-4o-mini** (139 words; metadata invalid, 139 words > 90)

> It leans likely that a better job could come into view around mid-2026, especially as Jupiter will be transiting your 6th house of work from June 2026 to October 2027. This is a time of growth and new opportunities in your career field.
> Your current Mercury Mahadasha, active until February 2038, also supports changes in communication and work settings, emphasizing the likelihood of getting a better job as long as you stay proactive in seeking out opportunities.
> 
>   
> {"followUps":["What are the best steps to take now for a new job?","How should I approach potential employers during this time?","When is the best period in 2026 for applying to jobs?","What skills should I focus on improving for better job options?"],"basis":{"label":"Career growth window","personalised":true,"evidence":[{"title":"Jupiter transit","detail":"Jupiter in 6th house supports job opportunities."},{"title":"Mahadasha of Mercury","detail":"Focus on career changes during Mercury dasha."}],"limitation":"Timing is general; individual actions matter."}}

### standard · Q2: Will my relationship with Arjun last? We fight a lot lately.

**anthropic/claude-haiku-5.5** (122 words; metadata invalid, 122 words > 90)

> Arjun's chart is not in your profile, so I can't read the pair of you yet, but your own chart says something useful about how you handle closeness. Your 7th house, the house of partnership, is ruled by the Sun, and Rahu sits there in Leo, which often shows a pull toward intense or unconventional bonds that take time to settle. Saturn is in your 2nd house until mid-2027, which can make conflict feel heavier and slower to resolve, so the fights you're describing may be wearing you down more than the relationship itself.
> If you add Arjun's name and date of birth under "Your person", I can read how your two charts meet on the fighting and on long-term staying power.

**openai/gpt-6-luna** (73 words)

> It could last, but the frequent fights are a real strain, not proof that you’re incompatible. Your chart shows Rahu in the 7th house and Venus in the 12th, which can bring intensity in partnership and a tendency to keep hurts or needs unspoken; I can’t judge Arjun’s intentions or the outcome from your chart alone. If you share his birth date under “Your person,” I can read the two of you together.

Follow-ups: What pattern might be driving our fights? · How can I tell whether we’re repairing things after arguments? · What could I say to Arjun this week to start a calmer talk? · What kind of communication do I need in a relationship?

**openai/gpt-6-luna-pro** (86 words)

> It could last, but the chart can’t determine whether you and Arjun will stay together. Your own chart shows Rahu in the 7th house, which can bring intense, unsettled relationship dynamics; frequent fights are worth taking seriously, but they don’t by themselves decide the outcome. I don’t have Arjun’s birth details, so this is a read of your relationship patterns, not his intentions. If you feel safe, talk about one recurring argument when you’re both calm and see whether you can agree on a concrete change.

Follow-ups: What pattern might be driving our repeated fights? · How do I bring up the same argument without it escalating? · What boundary could I set around our most common fight? · What kind of relationship feels steadier for me?

**openai/gpt-5.6-luna** (66 words)

> It leans uncertain rather than securely lasting right now. Your chart shows Rahu in the 7th house and Ketu with Mars in the 1st, a pattern that can bring strong attraction but repeated friction, defensiveness, and sudden escalation. I can’t judge Arjun’s intentions or the relationship’s outcome without his birth details; adding his name and date of birth under “Your person” would allow a two-chart comparison.

Follow-ups: What is triggering the fights between us astrologically? · Can this relationship become calmer over the next year? · Should I give Arjun more space this week? · What relationship pattern do I keep repeating?

**google/gemini-3.5-flash-lite** (66 words)

> Your relationship with Arjun can find steady ground if you both address the communication strain, though the charts show current friction that requires conscious effort to smooth out. With Rahu sitting directly in your seventh house of partnerships, intense reactions and unexpected misunderstandings tend to flare up easily right now. Navigating this phase successfully means slowing down before arguments escalate and focusing on honest, patient listening.

Follow-ups: How can I handle these arguments without making things worse? · Are we likely to clear this rough patch in the coming months? · What does my chart show about my usual patterns in partnerships? · How can I talk to Arjun about feeling unheard lately?

**deepseek/deepseek-v4.1-flash** (81 words)

> I can't call it either way without his chart, Priya, but your own chart does say something useful: with Rahu sitting in your 7th house and Venus in the 12th, relationships tend to run intense and private, and the fighting itself isn't a sign of doom. It's more that under Mercury and Venus you're in a stretch that pushes closeness hard, testing it. Add Arjun's name and birth date under Your person and I can read the two of you together.

Follow-ups: What does Rahu in my 7th house mean for who I end up with? · Is this fighting phase going to ease by next year? · What kind of partner actually suits me long term? · Should I bring up the fights directly with Arjun or wait?

**openai/gpt-4o-mini** (127 words; banned: alignment, metadata invalid, 127 words > 90)

> Your relationship with Arjun is likely facing challenges at the moment, given the frequent fights. This trend is suggested by your Moon in Scorpio in the 10th house, which can create intense emotional dynamics and power struggles in relationships. Additionally, Rahu in your 7th house signifies some confusion or misalignment in partnerships, which can lead to conflicts.
> A direct conversation with Arjun about your feelings could help clarify where both of you stand. 
> 
>  
> {"followUps":["How can I improve communication with Arjun?","What themes in our fights can we address?","Are there specific months that look better for us?","Why do I feel so drawn to Arjun despite the conflicts?"],"basis":{"label":"Relationship challenges","personalised":true,"evidence":[{"title":"Moon in Scorpio","detail":"Intense emotions can lead to conflicts."},{"title":"Rahu in 7th house","detail":"May cause confusion or misalignment in partnerships."}],"limitation":"No specific insight on Arjun's chart."}}

### standard · Q3: Mera paisa kab tak stable hoga? Business shuru karu ya job hi karti rahu? (Hinglish)

**anthropic/claude-haiku-5.5** (93 words; 93 words > 90)

> Priya, aapka chart abhi job ke saath stable rehne ka sanket deta hai, business ke liye jaldi ka nahi. Aapke Mercury Mahadasha (Feb 2021 se Feb 2038 tak) mein abhi Venus antardasha chal raha hai (Jul 2024 se May 2027 tak), jo aapke 4th house lord hain, yaani ghar, sthirta aur bhavishya ki suraksha ka sanket. Aapka 2nd house lord Jupiter 11th house mein hai aur Saturn abhi aapke 2nd house (dhan) se guzar raha hai (Mar 2025 se Jun 2027 tak), isliye paise ki raftar dheemi lekin majboot rehne ki sambhavna hai.

Follow-ups: Business ke liye sahi samay kaunsa hoga 2027 mein? · Job chhodne se pehle kaunsi cheez pakki honi chahiye? · Ek saal ka emergency fund kaise banaun? · Venus antardasha khatam hone ke baad kya badlega?

**openai/gpt-6-luna** (72 words; dash)

> Paisa dheere-dheere stable ho sakta hai, lekin abhi job chhodkar seedha business par jaana chart se supported nahi lagta. Aap Mercury–Venus dasha mein hain, May 2027 tak; Saturn ka 2nd house transit June 2027 tak budget aur savings par discipline maangta hai. Job jaari rakhkar business ko pehle side mein test karna zyada sambhal kar liya gaya raasta hoga. Exact financial stability ka mahina is chart data se nahi bataya ja sakta.

Follow-ups: Main kis tarah ka side business pehle test kar sakti hoon? · Job ke saath business chalane mein kaunsi dikkat aa sakti hai? · Kya mujhe abhi job change karne ke bajay rukna chahiye? · Main apni savings ko stable karne ke liye is hafte kya badlun?

**openai/gpt-6-luna-pro** (67 words; dash)

> Paison mein zyada stability June 2027 ke baad ban sakti hai; tab tak job chhodkar business par poora daav lagana theek nahi lagta. Mercury–Venus dasha May 2027 tak chal rahi hai, aur Saturn aapke 2nd house se June 2027 tak guzar raha hai, isliye abhi bachat aur aamdani ko sambhal kar badhana behtar hai. Business ko filhaal side mein chhote, kam-kharch wale test ke roop mein rakhein.

Follow-ups: June 2027 ke baad job chhodne ka sahi waqt kaise pehchanu? · Mere liye kis tarah ka chhota business kam risk wala hoga? · Is hafte business idea test karne ke liye kya karun? · Job ke saath business karte hue main paisa kaise sambhalungi?

**openai/gpt-5.6-luna** (63 words; dash, metadata invalid)

> Paisa dheere-dheere stable hoga, lekin abhi job chhodkar full-time business karna jaldi hoga. May 2027 tak Mercury–Venus dasha ke saath Saturn aapke 2nd house mein hai, isliye savings aur cash flow ko discipline chahiye; Jupiter ka 6th-house transit job ko comparatively safer support deta hai. Business ko side mein test kijiye, aur resignation tabhi sochiye jab consistent income aur emergency fund ban jaye.

**google/gemini-3.5-flash-lite** (89 words)

> Aapka paisa stable hone ka aur career mein clear direction milne ka strong yog May 2027 ke baad ban raha hai, jab aapki Venus ki antardasha poori hokar Sun ki antardasha shuru hogi. Abhi ke liye, naya business shuru karne ki bajaye full time job hi continue karna behtar rahega kyunki aapki chart mein 2nd house mein retrograde Mercury chal raha hai aur Saturn ka transit bhi wahi hai, jo financial matters mein dhire-dhire stability laata hai ekdam se bada risk lene ke liye abhi time theek nahi hai.

Follow-ups: Kya job mein promotion ya hike is saal mil sakti hai? · Job change karne ke liye kaun sa mahina theek rahega? · Financial savings badhane ke liye kya steps loon? · Agla dasha change mere career ko kaise affect karega?

**deepseek/deepseek-v4.1-flash** (89 words)

> Priya, paisa thoda slow hai par rukka nahi hai. Saturn abhi Pisces mein tumhare 2nd house (dhan) se guzar raha hai, isliye income steady hoti hai par save kam bachta hai. Ye phase Jun 2027 tak chalta hai. Tab tak bada risk lene se better hai.
> 
> 
> Business ke liye 10th house aur Mars ka support achha hai, par 2nd house par Saturn ki nazar risk badha deti hai. Behtar hoga ki job continue karo, side se business ki groundwork karo. 2027 ke baad apna kaam strong ho sakta hai.

Follow-ups: Job chhodkar business kab shuru karna sahi rahega? · Side business ke liye 2026 mein kaunsa mahina theek hai? · Salary badhane ke liye mujhe kya karna chahiye? · Saturn Pisces se nikalne ke baad savings kaise improve hogi?

**openai/gpt-4o-mini** (78 words)

> Aapka paisa tab tak stable hoga jab tak Saturn aapke 2nd house (paise ka ghar) se nikal nahi jata, jo ki June 2027 tak hai. Business shuru karne ke liye aapko abhi thoda samay aur sochne ki zarurat hai, kyunki aap abhi Mercury dasha mein hain, jo job ke liye zyada favorable hai.
> Saturn aapke paise par dabav daal raha hai, isiliye job par dhyaan rakhna behtar hoga, jab tak ki aapko business ka confidence na ho jaye.

Follow-ups: Kya mujhe paise invest karne chahiye abhi? · Agar business shuru karti hoon toh kis field mein behtar rahega? · Job mein stability ke liye kya karein? · Kab tak mujhe job karna chahiye?

### standard · Q4: Should I buy a car this year or wait?

**anthropic/claude-haiku-5.5** (88 words)

> Waiting looks like the safer lean for this year, though the chart doesn't give me a dated window for a car purchase, so I can't name the month. Vehicles are read through the 4th house and Venus, and your 4th house is ruled by Venus in Capricorn, placed in the 12th house, which tends to delay comforts and property matters rather than block them. Your Venus antardasha runs from Jul 2024 to May 2027, so the car you want may well come, just not quite on your timeline.

Follow-ups: Would buying a used car now be a sensible middle path? · What does Venus in my 12th house say about spending on comfort? · Is there a better window in the Venus period for buying a car? · What should I check before deciding to buy this year?

**openai/gpt-6-luna** (73 words)

> I’d lean toward waiting rather than stretching to buy in 2026; if a reliable car is already affordable within your budget, buying is still reasonable. In your chart, Venus, the vehicle significator, is in the 12th house, while Saturn is moving through your 2nd house until June 2027, so keeping an eye on ongoing costs and savings matters more than rushing. For a major purchase, check the full costs with a financial adviser.

Follow-ups: Would a modest car suit me better than a costly one? · How should I compare the monthly costs before buying? · Should I wait until 2027 before making the decision? · Why do I feel torn between convenience and saving money?

**openai/gpt-6-luna-pro** (74 words; dash)

> Waiting looks slightly wiser than buying in 2026, unless you need the car now and the cost is comfortably manageable. Your 4th-house lord Venus is active in your Mercury–Venus period, which supports vehicle matters, but Saturn’s transit through your 2nd house can make a large expense feel tighter. The chart points to a mixed year, not a clear “buy now” signal. For a major purchase, compare the full running costs with a financial adviser.

Follow-ups: Would buying used make more sense for me this year? · Could a car purchase strain my monthly budget? · What should I check before making an offer this week? · Does my chart favor reliability over a more expensive model?

**openai/gpt-5.6-luna** (73 words; followUps 5)

> Wait if you can, rather than buying in 2026. Your Vedic chart has Venus, the vehicle significator, in the 12th house, while Saturn is transiting your 2nd house until June 2027, pointing to heavier ownership costs and tighter savings. Jupiter’s transit through your 6th house until October 2027 also favours managing debt carefully, not stretching for an expensive car. If you must buy this year, keep it modest and avoid a large loan.

Follow-ups: What kind of car budget is safest for me this year? · Would buying a used car suit my chart better now? · Should I wait until 2027 to finance a car? · Which car expenses should I plan for before buying? · 

**google/gemini-3.5-flash-lite** (56 words)

> It leans toward waiting until next year to buy a car, as the current timing brings unnecessary expenses and delays. Your fourth house lord Venus is placed in the twelfth house, while Saturn is currently moving through your second house of finances until mid-2027, making major vehicle purchases more prone to sudden expenses or financing hiccups.

Follow-ups: Which month next year is best for buying a car? · How will this Saturn transit affect my savings now? · What should I check before signing a car loan? · Does my chart show any better time for travel this year?

**deepseek/deepseek-v4.1-flash** (70 words; metadata invalid)

> Buying this year is workable but not ideal, so if the car isn't urgent, waiting suits you better. Your 4th house of vehicles is ruled by Venus, and Venus is sitting in your 12th house, which tends to mean spending on a vehicle now either drains savings or leaves you with something you later want to change. Venus antardasha runs to May 2027, so the pull is real, just expensive.

**openai/gpt-4o-mini** (70 words)

> It leans towards waiting to buy a car this year. Jupiter is currently in your 6th house, which can bring some challenges related to vehicles and daily routines. This influence may indicate that waiting until after October 2027, when Jupiter enters your 7th house, could bring more favorable conditions for a successful purchase. 
> Your 4th house indicates vehicles, and the current transit suggests it's better to hold off for now.

Follow-ups: What might be a better time to buy a car next year? · Could I face any unexpected costs if I buy now? · What type of car would suit my current needs? · How can I financially prepare for buying a car later?

### standard · Q5: I feel lost lately, like nothing in my life is moving. Why?

**anthropic/claude-haiku-5.5** (108 words; 108 words > 90)

> Feeling stuck fits a chart where Saturn, the planet of slow, structural progress, sits in your 2nd house of income and self-worth, and Jupiter (your 2nd house lord) is in Cancer, your 6th house of daily routine. Saturn in Pisces is retrograde and debilitated in Aries, so it moves slowly and often feels like delay rather than movement. Your current Venus antardasha, running to May 2027, also colours work and relationships with a slower, more reflective pace.
> Let me be honest about what this chart cannot tell me: it doesn't show what specifically is stalled for you, so the lostness may be about career, money or something else.

Follow-ups: Is my career or my money the part feeling stuck? · When do the Saturn and Jupiter pressures start easing? · What small move can I make this week while things feel slow? · Why does this slow phase keep coming back for me?

**openai/gpt-6-luna** (73 words)

> It makes sense that life feels stalled lately, but your chart points more to pressure and slow progress than to nothing moving. Saturn is transiting your 2nd house through June 2027, which can make money, security, and self-worth feel weighty; meanwhile, Jupiter is moving through your 6th house until October 2027, favouring gradual gains through daily work rather than a dramatic breakthrough. That is a tough stretch, not a verdict on your future.

Follow-ups: Which part of my work could start improving first? · How might this pressure show up in my day-to-day routine? · What small career move should I make this week? · Why do I feel stuck even when I’m doing the work?

**openai/gpt-6-luna-pro** (72 words)

> It makes sense that life feels stalled lately, but your chart points more to slow, demanding progress than to nothing moving. Saturn is transiting your 2nd house through June 2027, which can put pressure on money, security, and confidence, while Rahu in your 1st house through December 2026 can make it harder to feel settled in your direction. At work, progress may be happening through steady effort rather than a sudden breakthrough.

Follow-ups: How might this show up in my work week? · What kind of career progress is realistic before June 2027? · What’s one small work decision I can make this week? · Why is it hard for me to feel settled in my direction?

**openai/gpt-5.6-luna** (80 words; dash)

> It makes sense that life feels stalled right now, but this looks more like a heavy transition than permanent blockage. Saturn is moving through your 2nd house until June 2027, slowing money, confidence, and the feeling of visible progress, while Rahu in your 1st house until December 2026 can make you question who you are and where you’re headed. Your Mercury–Venus period still supports career refinement, but progress is likely to come through steady restructuring rather than a sudden breakthrough.

Follow-ups: Which part of my career is most likely to shift first? · What can I change at work this week? · When does this stuck feeling ease? · Why am I doubting myself so much lately?

**google/gemini-3.5-flash-lite** (68 words)

> Your career progress feels stalled right now because Saturn is moving through your second house of finances and resources, asking you to rebuild your foundation from the ground up rather than chasing quick leaps. At the same time, your running dasha period under Mercury and Venus brings a heavy focus on sorting out practical logistics and inner values, which can make daily life feel unusually slow or repetitive.

Follow-ups: What can I do to make my work life feel less stuck this month? · When does this heavy feeling in my daily routine start to lift? · How does my second house transit affect my savings right now? · Which career steps actually match what I want at twenty eight?

**deepseek/deepseek-v4.1-flash** (75 words; metadata invalid)

> It's not in your head. Saturn is retrograde in Pisces, moving through your 2nd house of security and self-worth, and that is exactly the "stuck, nothing moves" feeling. 
>  Your Moon sits in Scorpio in the 10th, so your worth is tied hard to your career, and your Venus antardasha (Jul 2024 to May 2027) is asking you to rebuild your base before it opens the next door. It's a slow chapter, not a stopped life.

**openai/gpt-4o-mini** (137 words; banned: harness, metadata invalid, 137 words > 90)

> Your chart suggests a couple of factors. Saturn is currently retrograde in Pisces, your 2nd house, indicating delays and reassessments around finances and personal values. This might be making everything feel stagnant. Additionally, your Mercury Mahadasha, which started in February 2021, can lead to introspection, but it might feel slow now since you're in a Venus antardasha which promotes creativity but can sometimes lack direction.
> 
> 
> {"followUps":["What specific changes can I make to feel more grounded?","How can I improve my financial situation during this time?","Is there a productive way to harness this introspection?","What areas in my life need the most attention right now?"],"basis":{"label":"Saturn retrograde impact","personalised":true,"evidence":[{"title":"Saturn in Pisces","detail":"Retrograde in your 2nd house affects finances and security."},{"title":"Mercury Mahadasha","detail":"Ongoing since Feb 2021, can spark introspection."},{"title":"Venus antardasha","detail":"Runs until May 2027, focusing on creativity and relationships."}],"limitation":"Answers based on your current chart data only."}}

### deep · Q1: When will I get a better job? I've been stuck in the same role for two years.

**anthropic/claude-sonnet-5.5** (172 words)

> Likely yes, and the window is open now. Jupiter has been in Cancer, your 6th house of jobs, since Jun 2026 and stays until Oct 2027. Your chart also backs your career: Mars, lord of your 10th house, sits in your 1st house, and your Moon is in the 10th itself. Progress tends to come when you push for it yourself rather than waiting to be noticed.
> 
> 
> The stuck feeling fits your Venus antardasha, running Jul 2024 to May 2027. Venus sits in your 12th house, which often means slow, behind-the-scenes years. Saturn is also moving through your 2nd house of income until Jun 2027, so pay may rise more slowly than your title, and changing companies could matter more than waiting for an internal raise. Rahu in your 1st house until Dec 2026 can make you restless, which helps you apply but not rush a decision. Offers could realistically show up between now and spring 2027, with the Sun antardasha starting May 2027. This context can't pin down an exact month.

Follow-ups: Should I switch companies or push for a promotion? · Is it worth applying for jobs this week? · Will the new job pay noticeably more? · Why do I feel restless at work right now?

**openai/gpt-6.1-sol** (153 words)

> A better job looks more likely between May and October 2027, though opportunities could emerge before then. In your Vedic chart, the Moon rules your 6th house of employment and sits in your 10th house of career, linking progress to the work you actually deliver. Jupiter is moving through your 6th house from June 2026 to October 2027, a traditional opening for improving employment conditions, rather than a guarantee of an offer.
> 
> 
> The stronger overlap comes when your Sun sub-period begins in May 2027, while Jupiter remains in that employment house. This could bring a role with clearer ownership, more visibility, or responsibility that your current position hasn’t offered. Saturn’s passage through your 2nd house until June 2027 can symbolically describe slower salary progress, so a title change and a pay increase may not arrive together. Your chart cannot distinguish an external move from an internal promotion, but this window supports either possibility.

Follow-ups: Would changing companies suit me better than an internal promotion? · What kind of role could give me more ownership? · Should I start applying this week or ask for a promotion first? · Why might my responsibilities grow faster than my salary?

### deep · Q2: Will my relationship with Arjun last? We fight a lot lately.

**anthropic/claude-sonnet-5.5** (171 words)

> It can last, but your chart alone can't promise it, and the fighting fits what's running for you right now. Rahu sits in your 7th house of partnership, which tends to make love intense and push-pull rather than calm. Your 7th lord, the Sun, sits in your 1st house with Mars, so you take a relationship personally and react fast when something stings.
> 
> 
> The timing explains the friction. Jupiter is moving through your 6th house, the house of disputes, from Jun 2026 to Oct 2027. Saturn is in your 2nd house of speech until Jun 2027, so words can come out sharper or more guarded than you mean. Venus is also your running sub-period until May 2027, which keeps love at the centre, so the arguments aren't random. Jupiter enters your 7th house in Oct 2027, a steadier window for partnership. This is how you tend to love, not Arjun's side of it. Adding his name and date of birth under "Your person" gives a read of the two of you.

Follow-ups: How do I stop saying things I regret when we argue? · Should I bring up the fighting with Arjun this week? · What does Rahu in my 7th house mean for marriage? · What changes in love after Jupiter enters Leo in Oct 2027?

**openai/gpt-6.1-sol** (160 words)

> Your relationship with Arjun could last, but your chart alone cannot establish that, and frequent fights are not automatically a sign it is over. In your Vedic (sidereal) chart, Rahu in the 7th house can symbolise strong attraction alongside uncertainty about where you stand. Your 7th-house lord, Sun, sits with Mars in the 1st house, suggesting that partnership disagreements may quickly become about respect, independence or feeling heard.
> 
> That can look like a small disagreement turning into “you never understand me,” with the original issue getting lost. This is a reading of your relationship patterns, not proof of Arjun’s feelings or intentions. The important distinction is whether you both repair things afterward and change the behaviour, rather than simply stop arguing.
> Your Venus period runs until May 2027, but it does not establish a breakup or reconciliation date. Adding Arjun’s name and date of birth under “Your person” allows a two-chart reading, though it still cannot reveal his private thoughts.

Follow-ups: How can I tell if we’re repairing things or just pausing fights? · Why do small disagreements feel so personal to me? · Should I ask Arjun for a calm conversation this week? · What could Arjun’s chart add to our relationship reading?

### deep · Q3: Mera paisa kab tak stable hoga? Business shuru karu ya job hi karti rahu? (Hinglish)

**anthropic/claude-sonnet-5.5** (187 words; metadata invalid, 187 words > 180)

> Paisa zyada stable Jun 2027 ke baad lagta hai, aur abhi job chhodkar business shuru karne se behtar job ke saath side mein build karna lagta hai. Saturn Mar 2025 se Jun 2027 tak aapke 2nd house (Pisces) se guzar raha hai, jo savings ko slow aur tight rakhta hai. Lekin Jupiter, jo aapke 2nd aur 11th house ka lord hai, 1st house mein baitha hai, to kamaane ki kaabiliyat chart mein strong hai, bas timing abhi thodi kasi hui hai.
> 
> 
> Jupiter Jun 2026 se Oct 2027 tak aapke 6th house (Cancer) mein hai, jo naukri aur service ke liye supportive hai. To job mein better role ya increment ki chance abhi zyada ban sakti hai. Business ke liye thoda sambhal ke chalein: aapke 7th house mein Rahu hai, aur transit Rahu Dec 2026 tak 1st house mein hai, to jaldbaazi mein bada risk ya partner ke saath shuruaat uljhi hui nikal sakti hai. Saturn Jun 2027 mein 2nd house se nikalta hai, tab business ka plan zyada solid ban sakta hai. Bade paise ka kadam lene se pehle ek financial adviser se zaroor baat kar lein.

**openai/gpt-6.1-sol** (172 words)

> Paisa dheere-dheere stable hone ka sanket hai, khaaskar June se October 2027 ke beech; abhi job rakhkar side mein business test karna zyada samajhdari hogi. Vedic chart mein Saturn March 2025 se June 2027 tak aapke 2nd house, yaani income aur savings ke ghar mein hai. Iski traditional reading mein savings banane mein waqt aur discipline lag sakta hai. Jupiter June 2026 se October 2027 tak aapke 6th house mein hai, jo regular employment se stability banane ke paksh mein hai, guaranteed salary hike ke nahi.
> 
> 
> May 2027 tak Mercury-Venus period chal raha hai, aur natal Venus 12th house mein hai. Is combination mein kamai ke saath expenses bhi badh sakte hain, isliye sirf income badhna aur paisa tikna alag baatein hain. Business ko abhi chhote paid pilot ki tarah chalaiye, salary ka replacement mat maaniye. June se October 2027 ka window cash flow aur repeat customers dekhkar dobara faisla lene ke liye behtar lagta hai. Job chhodne ya bada capital lagane se pehle qualified financial adviser se numbers check karwa lijiye.

Follow-ups: Main is hafte side business ka paid pilot kaise shuru karun? · Mere liye kis tarah ka side business suit karega? · Main job chhodne se pehle kitni savings rakhun? · Meri income badhne ke baad bhi paisa kyun nahi tikta?

### deep · Q4: Should I buy a car this year or wait?

**anthropic/claude-sonnet-5.5** (151 words)

> Leaning towards waiting a few months rather than buying this year. Your 4th house of vehicles is ruled by Venus, and Venus is your running antardasha until May 2027, so a car is clearly possible in this stretch. But that Venus sits in your 12th house, the house of outflow, so the purchase tends to cost more or stretch your budget further than you planned.
> 
> 
> Rahu is in your 1st house until Dec 2026, which tends to make decisions feel urgent and a little impulsive. Saturn in your 2nd house, Mar 2025 to Jun 2027, keeps cash tight. Jupiter in your 6th house from Jun 2026 to Oct 2027 also touches loans and EMIs. So the cleaner window looks like Jan to May 2027, after Rahu moves off your 1st house and while Venus is still your running period. If you finance it, run the EMI past a bank adviser first.

Follow-ups: Should I pay cash or take a loan for the car? · Which months between Jan and May 2027 look best? · Is a new car or a used one better for me? · Should I book a test drive this week or hold off?

**openai/gpt-6.1-sol** (156 words; dash)

> I’d lean toward waiting rather than stretching your budget to buy a car this year. In your Vedic chart, Venus rules your 4th house of vehicles and sits in the 12th house, traditionally linking a car purchase with substantial spending. Your Mercury–Venus period, July 2024 to May 2027, supports considering a vehicle, but Saturn’s transit through your 2nd house until June 2027 makes affordability the stronger deciding factor.
> 
> In everyday terms, this could mean the car is affordable on paper, but the EMI, insurance, parking and maintenance leave less room for savings or a career move. There is no chart-based need to rush before December 2026: the Venus period continues into May 2027, although that does not guarantee a better deal later. If buying now leaves your emergency fund intact and the running costs feel comfortable, this year remains an option. Before committing to a large loan, check the full budget with a qualified financial adviser.

Follow-ups: Would a used car fit my chart and budget better than a new one? · How do I work out a comfortable monthly car budget? · Should I compare car loans or start a car fund this week? · Does my chart suggest I spend more when work feels stressful?

### deep · Q5: I feel lost lately, like nothing in my life is moving. Why?

**anthropic/claude-sonnet-5.5** (183 words; 183 words > 180)

> It's most likely a stretch of slow, foggy transits rather than anything being wrong with you. Rahu is in Aquarius, your 1st house, from May 2025 to Dec 2026, and that house is about who you are and where you're headed, so direction can feel blurry even when you're working hard. Saturn is also in Pisces, your 2nd house, from Mar 2025 to Jun 2027, and it's retrograde right now, which tends to make money, stability and progress feel stuck in place.
> 
> 
> In daily life that can look like you're showing up and doing the job, but a clear next step or recognition doesn't land. Your Venus period (Jul 2024 to May 2027) adds to it, because Venus rules your 4th house and sits in your 12th, so your energy drifts toward rest, home and your inner world rather than visible results. Jupiter in Cancer, your 6th house, from Jun 2026 to Oct 2027, tends to reward steady daily work, but slowly. The haze from Rahu may thin after Dec 2026, and Saturn's squeeze on your 2nd house may ease by Jun 2027.

Follow-ups: Will my career pick up after Dec 2026? · Should I change jobs now or wait until 2027? · Why does money feel stuck with Saturn in my 2nd house? · Should I start a course or side project this month?

**openai/gpt-6.1-sol** (152 words; dash)

> You may be feeling lost because your usual markers of progress, clearer direction, more money, recognition at work, aren’t giving you much reassurance right now. Astrologically, Saturn moving through your 2nd house can symbolise slow progress around income and security, while Rahu in your 1st house can make your sense of direction feel unsettled. Together, that can look like doing plenty but still wondering, “What am I actually building?” That’s a chart interpretation, not proof of why you feel this way.
> 
> 
> Your Mercury–Venus period, July 2024 to May 2027, also activates Venus in your natal 12th house. In this tradition, that can describe effort happening behind the scenes, with less visible recognition than you want. The current combination changes as Rahu leaves Aquarius in December 2026 and Saturn’s supplied window ends in June 2027. Those are possible turning points, not a promise that everything suddenly moves. Feeling stalled doesn’t mean you’ve failed.

Follow-ups: Could this slow period affect my chances of a promotion? · What might behind-the-scenes progress look like in my job? · Should I focus on my current role or apply elsewhere this week? · Why might I keep questioning my direction despite working hard?
