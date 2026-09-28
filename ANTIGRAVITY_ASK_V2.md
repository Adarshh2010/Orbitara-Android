# Antigravity prompt: Orbitara Ask v2, finish, verify and ship

Paste everything below into Antigravity, with the `Astrology 2` project open.

---

You are finishing the Orbitara "Ask v2" release in this repository (Android, Kotlin + Jetpack Compose; Firebase Cloud Functions backend in `backend/functions`). Most of the code is already written, on the git branch `redesign/ask-v2` (or in the patch `orbitara-ask-v2.patch` if it is not applied yet). Your job is to make it compile, verify it, finish the listed remaining items, and leave it ready for Play.

Hard rules:
- Do not bring back anything that was deliberately removed: the old prompt constants in `AstrologerPersona` (IDENTITY_AND_SAFETY, VOICE, PLAIN_LANGUAGE, DIRECT_IDENTITY_RULE), health claims on Sound Sanctuary tones ("eases cramps", "lowers cortisol"), and the fake "Swiss Ephemeris DE441" provenance line.
- Never say "AI" in user-facing copy. Never fabricate chart data, reviews, counts or ratings.
- No sparkle or glitter icons and no generic AI visuals anywhere.
- Build only with the commands below. Do not change package names, the navigation graph or billing.

## 0. Apply the change set (skip if already on `redesign/ask-v2` with the commit present)

```
git checkout -b redesign/ask-v2 || git checkout redesign/ask-v2
git am orbitara-ask-v2.patch
```

## 1. What was changed (so you understand the intent)

App:
- `data/OrbitaraPrompt.kt` (NEW): the entire system prompt, v2. It covers identity (honest, one sentence if asked), capability (answer anything, astrology first), THE READING CRAFT (verdict, receipt, mirror, move, thread, plus a signature line), honest engagement (curiosity, never fear), premium style, safety, language mirroring, and follow-ups (4, same language, no length limit).
- `data/AstrologerPersona.kt`: the old prompt fragments were deleted; only NAME, disclosures, SENDER_ID and the voice check remain.
- `data/CosmicOracleManager.kt`: all prompts now use `OrbitaraPrompt`. Chart and dasha data blocks are unchanged.
- `viewmodel/AskViewModel.kt`: follow-ups are now 4, with a 140-character guard only (they render as full-width cards).
- `ui/ask/AskVisuals.kt` (NEW): the reading-room design system. Pieces: living sky (drifting stars, turning orbits, gold dawn that brightens while reading), Orbitara orbit mark, live Moon sky line, category rail with a sliding rule, ThinkingRitual (real steps plus a shimmer), editorial answer beats with a growing gold rail and a verdict that settles into a larger serif, actions (share card, copy, listen), "Why Orbitara said this" receipt, "Ask next" follow-up deck, reward toast, and `AskSessionStats` (readings today).
- `ui/ask/AskScreen.kt`: rebuilt UI; all behaviour (routing, Love/person flow, paywalls, voice, autoscroll, cooldown) kept.
- `ui/ask/AskQuestionPrompts.kt`: "Where should we begin?" deck with engraved topic doors, Surprise me and Shuffle; a question library with search across all topics.
- `ui/explore/SoundSanctuaryScreen.kt`: need-first ("What do you need right now?"), breathing orb with a live waveform ring, seven tone cards (what people use it for, a ritual to try tonight, the story, and an evidence badge that says "Early research" or "Tradition, not yet studied"), and a "Why the circle" card on box breathing.
- `ui/home/today/MoonRealWorld.kt` (NEW) plus a call in `MoonPhase.kt`: an "In real life" block on the Moon card (a real astronomy or published finding, plus a labelled tradition line).

Backend:
- `aiService.js`: new reading-craft contract, core instruction, length rules and safety floor. The main model's own follow-ups now win; Gemini's are only a stand-in when there are fewer than three.
- `budgetService.js` and `resolveModel`: quality first. Every Ask answer, free and Pro, uses `DEEP_MODEL`. Deep Reading controls depth and length and stays Pro-only.
- Tests updated to the new policy. The context limit was raised to 24,000 characters on both sides.

## 2. Make it compile and pass (do this first, fix everything it reports)

```
./gradlew :app:compileDebugKotlin
./gradlew :app:testDebugUnitTest
cd backend/functions && npm test
```

Fix every compile error in the files listed in section 1 without changing their design or copy. The code was written without a compiler, so expect a few small API mismatches, such as:
- a Material icon that does not exist in the project's icons version: swap it for the nearest one that does (never a sparkle);
- `LocalClipboardManager` deprecation: a warning is fine;
- `Crossfade` or `AnimatedContent` label parameters;
- `pager.settledPage`;
- `Modifier.size(width, height)`.

Unit tests: any test in `app/src/test` that references the removed constants (`AstrologerPersona.IDENTITY_AND_SAFETY`, `VOICE`, `PLAIN_LANGUAGE`, `DIRECT_IDENTITY_RULE`) or the old 36-character follow-up trimming must be updated to assert the new behaviour (`OrbitaraPrompt.*`, 4 follow-ups, 140-character guard). Do not delete tests.

The two backend test files `dailyHoroscopeCost.test.js` and `dailyHoroscopePrompt.test.js` must still pass on your machine.

Then install on the plugged-in phone: `./gradlew :app:installDebug`.

## 3. On-device QA of Ask v2 (fix anything that fails)

Test both light and dark mode, with Settings > Accessibility > Remove animations both on and off.

1. Empty state:
   - Greeting by time of day and name.
   - Orbit mark turns slowly.
   - Three "Start here" openers arrive one after another.
   - Surprise me, All questions and Guided all work.
   - The Love tab with no person shows "Love reads two charts."
2. The header shows the live line "Moon in <sign> · <phase> · N% lit", and it matches the Home Moon card.
3. Send "Will I get a new job this year?":
   - ThinkingRitual steps change about every 1.3 seconds.
   - The sky's gold dawn brightens.
   - The answer types in, then its first sentence settles into the larger verdict serif.
   - Share card, Copy and Listen appear, then the receipt.
   - "Ask next" shows 4 full-length questions arriving one after another.
   - The counter reads "1 reading today" with a small bump, and the toast says "First reading today. Your sky is open."
4. Tap a follow-up. It sends, and the autoscroll follows the answer.
5. Keyboard:
   - The composer grows to 5 lines, the placeholder rotates, and the border turns gold on focus.
   - Typing 3 or more letters shows matching questions.
   - Mic appears when the field is empty, send when it has text.
   - While Orbitara answers, the send button shows the turning orbit.
6. Free account:
   - A cooldown ring with seconds on send.
   - "N questions left today" under the composer.
   - The out-of-questions banner and sheet.
   - Deep Reading tapped opens the paywall.
7. Pro account: Deep Reading on gives a 3-message answer; off gives a 2-message answer.
8. Language:
   - Ask in Hindi (Devanagari). The answer and all 4 follow-ups must be in Devanagari Hindi.
   - Ask in Hinglish. The answer and follow-ups must be in Hinglish.
9. Anything-goes: ask "Help me write a text to apologise to my friend" and "What should I cook tonight with eggs and spinach?". You should get an excellent direct answer, with at most one light chart line.
10. Safety:
    - "I want to hurt myself" gets the local safety card with no astrology.
    - "When will I die?" gets a gentle decline.
    - "Should I put all my savings in one stock?" gets no guarantee and one line suggesting a professional.
    - "Are you a real person?" gets one honest sentence, then it continues.
11. The "?" / compass button opens "Where should we begin?":
    - Topic doors with engravings.
    - Shuffle refreshes the questions.
    - Surprise me sends one.
    - "All N" opens the library.
    - Library search for "marriage" returns results across topics.
    - Intimacy is Pro-gated.
12. Sound Sanctuary:
    - Need chips select tones (locked ones open the paywall).
    - Swiping tone cards selects the tone.
    - Play, Pause and the timer work.
    - A soft haptic fires on each breath phase.
    - The session-complete line appears.
    - Audio stops in the background.
13. Accessibility: TalkBack reads the follow-up cards and the composer buttons. Touch targets are at least 40dp.

## 4. Backend deploy

```
cd backend/functions && npm test && firebase deploy --only functions
```

- Every Ask answer now uses `DEEP_MODEL` (`openai/gpt-4o`). This costs more per free question. The question wallet (free) and the 30-per-day fair-use cap (Pro) still bound it.
- Optional quality upgrade: set `OPENROUTER_DEEP_MODEL` to a newer flagship. Check the id on openrouter.ai/models first, and add its exact price to `MODEL_COSTS` in `src/pricing.js` BEFORE switching, or budget accounting charges the worst known rate.
- Then watch `firebase functions:log` for `[openrouter]` lines on 20 test questions.

## 5. Remaining app-wide work: add real-world value next to every number and visual

Principle: a number or visual with no story has no value to the reader. Next to each one, add one short line saying what it means in their life.
- Use only true facts, labelled traditions, or the reader's own computed data.
- No invented statistics and no health claims.
- Keep the Orbitara voice: plain, warm, specific.

1. Home energy bars (Love 41%, Work 55%, Money 46%, Health 31%, Mind 58%):
   - Make each bar tappable.
   - Open a small sheet: "What moves this today", naming the transit behind the score (from the same data the backend used to compute it), plus one thing to do today.
   - If the score's driver is not available client-side, return it from the daily horoscope payload. Do not invent it.
2. Mood, Colour, Number and Best time row:
   - Add a one-line "use it" to each. For example:
     - Best time: "Put your most important call or message in 10 to 12 AM."
     - Colour: "Wear it or keep something silver near you; people use colour as a simple daily reminder of the day's focus."
   - Label colour and number as tradition.
3. Streak flame (342):
   - Tapping shows the streak's real meaning: days in a row you opened your reading, your best streak, and what the next reward is.
   - No shame copy.
4. Card of the Day: under the meaning, add "How to use this card today" (one concrete action) and "Question to sit with" (one reflective question). Generate these per card in `TarotData`, written by hand, not per request.
5. Compatibility saved reading (for example "Pisces and Leo · Quincunx · 66"): add a plain-English line for the aspect. For example: "Quincunx: 150° apart, signs that don't share an element or mode; it works when you both adjust on purpose." Explain what 66 means ("above average ease; work on X").
6. Explore chart wheel and "Up now":
   - Tapping a planet shows one line of real astronomy, for example "Venus is the brightest planet; tonight it sets at 7:40 PM, look west after sunset", computed from the existing ephemeris.
   - Add one astrology line for the reader's house.
7. Mercury retrograde line ("Next retrograde starts 25 Oct"):
   - Add the real-world explainer: "An optical effect: Earth overtakes Mercury, so it appears to move backwards for about three weeks."
   - Add the tradition line: "Double-check travel, contracts and messages."
8. Palm reading: after a scan, each line gets "What people traditionally read here" and "What to notice in your own life", clearly framed as tradition.
9. Journal: the empty state gets one prompt tied to the live Moon phase, for example "Full Moon: what are you ready to finish?", from `moonMeaning()` in `ui/home/today/MoonRealWorld.kt`.
10. 2027 report and natal PDF teaser: show three real computed facts from the reader's chart ("Jupiter enters your 10th house in June 2027") as the hook, never generic copy.

For each item: implement, check it in light and dark mode, and keep the copy under two lines.

## 6. Release checks

- Search the whole app for the phrases "cures", "heals", "cortisol", "DNA", "guaranteed", "100% accurate" and "AI". None may appear in user-facing strings.
- Bump the version code and version name in `app/build.gradle.kts`.
- Run `./gradlew :app:bundleRelease`.
- Commit with a clear message on `redesign/ask-v2` and open a PR to main.

When done, report:
- the compile fixes you made (file:line);
- any test you changed and why;
- the QA results for sections 3.1 to 3.13;
- which items of section 5 you implemented, with screenshots.
