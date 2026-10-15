# Ask answers: no more "your chart can't tell", the reader's language, longer answers (15 Oct 2026)

## What readers saw

- Love questions about another person ("Does Rahul love me?", "Is he thinking about me?", "Will
  my ex come back?") were answered with "I can't tell from your chart alone…", "pakka nahi kaha
  ja sakta". In a 25-question test on the production model, about 16 answers carried such a line.
- The answer language followed the language the question was typed in, not the reader's setting.
  A Hinglish reader who typed in English got English; a Hindi reader got Hinglish back. 5 of 5
  language cases were wrong.
- Answers averaged 73 words.

The model was obeying the prompts: three layers (the app persona, the app's love rule and the
server floor) told it to "say what cannot be inferred", to separate "a symbolic reading" from
the other person's thoughts, and to mirror the reader's language and script.

## What changed

| Where | Change |
|---|---|
| `OrbitaraPrompt.kt` READING_CRAFT | Every question gets a lean. Shape: answer first, the chart story (two or three facts), their real life, the timing, one line they keep. No sentences about what the chart cannot tell. Other people are read through the reader's chart (7th house and lord, Venus, 5th, Moon, 4th/9th for parents, running dasha and transits), said as a reading, never as fact. |
| `OrbitaraPrompt.kt` SAFETY | Kept, lighter: crisis support; no diagnosis, medicine, illness/accident/death prediction; no guaranteed money or court result; never a baby's sex or a death date; never "he is cheating" or "she is pregnant" as fact; no invented placements or dates. |
| `OrbitaraPrompt.language()` | The reader's setting decides: Hinglish (Latin letters), Hindi (pure Devanagari, Hindi planet and sign names), English, whatever the question's language. An explicit request in the message ("answer in English") wins for that answer. |
| `CosmicOracleManager` | Love rule without "Your person": read the person through the reader's chart, clear lean; the "add them under Your person" line at most once, at the end. Answer shapes: 120 to 260 words in two messages (Deep 250 to 400). The language goes with every /ask request. |
| `ProfileScreen` | Hinglish and Hindi are offered only in India (a reader who already chose one keeps it). |
| `aiService.js` | Server floor rewritten to match. The `language` field closes the prompt and is repeated after the question (`<reply_language>`). Answers with a "chart can't tell" line get one retry on the same model with a rewrite note when the time budget allows; the version with fewer such lines is kept. |
| `pricing.js` | Answer ceilings free 950 / standard 1100 to 1250 tokens (a 260-word Hindi answer plus follow-ups is about 850). Every plan still funds 50+ Deep answers; worst-case margin 62%. |
| Follow-ups | Real life: the names, people and dates from the conversation ("Will Rahul propose before October 2027?", "Should I message him tonight or wait for the weekend?"); four different doors; at most one "Why do I…". |

## Test

`backend/functions/scripts/ask-answer-test.js`: the real prompts (read from the app source and the
server), a sample chart and a no-birth-time chart, 25 questions (love about others, ex, cheating,
marriage timing, parents, promotion, business, money, crypto, mother's health, pregnancy, court
case, house, abroad, 6 language cases), production model `openai/gpt-6-luna`.

| | Before | After (the 6 answers that ran before the account ran out) |
|---|---|---|
| "Chart can't tell" lines | ~16 of 25 | 0 of 6 |
| Average length | 72 words (same 6 questions) | 187 words |
| Follow-ups | 4 each, often a generic "Why do I…" | 4 each, about the named person and the dates |
| Cost per answer | | $0.00053 average |

The OpenRouter account ran out of credit during the after-run (purchased $11.00, used $11.16), so
19 of the 25 after-questions, including all language cases, returned 402. Rerun after a top-up:

```bash
cd backend/functions
export OPENROUTER_API_KEY="$(firebase functions:secrets:access OPENROUTER_API_KEY --project astrocat-22bb8)"
node scripts/ask-answer-test.js "$(git rev-parse --show-toplevel)" /tmp/after.json after
```

The summary prints hedged answers, answers under 120 words, wrong language and follow-up counts.

Model check on the same prompts: Claude Haiku 5.5 wrote vividly but misstated chart facts (house
rulers), dropped follow-ups on 3 of 6 and cost about 5 times more; Gemini 3.6 Flash cut answers off
mid-sentence at about $0.011 each. GPT-6 Luna stays.

### Sample, before and after

"Does Rahul actually love me or is he just passing time?"

Before: "I can't tell from your chart alone whether Rahul truly loves you or is passing time. Your
chart does show that you can invest deeply in relationships… Add his name and birth date under
'Your person' for a reading of the two of you together."

After: "It leans toward genuine feeling, but not yet the steady commitment you need. Your Vedic 7th
house of partnership holds Rahu, which often brings strong attraction and an intense, sometimes
confusing bond. Your Venus… is in Capricorn in the 12th house, pointing to affection that can stay
private… If he is warm in person yet vague about plans, labels, or making space for you, that
uncertainty is the part to take seriously… The bond gets a stronger partnership window from
October 2027, when Jupiter enters your 7th house. Until then, ask directly…: 'I care about you,
but I need to know whether you're building this with me.'"
Follow-ups: "Will Rahul make this relationship official before October 2027?", "Should I ask him
directly this week or give him more time?"

Installed apps before 2.3.3 send the old rules and no language field; the server rewrites
those lines and reads the language from their context (`upgradeLegacyContext`, fixtures in
`src/services/testdata/`), so a backend deploy alone fixes answers and language for everyone.
Only the India-only language list needs the new app.

Backend tests: 335 passing (new: language resolution and placement, hedge detection in English,
Hinglish and Hindi, the same-model retry, `/ask` passing the language).
