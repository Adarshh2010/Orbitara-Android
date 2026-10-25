# Ask personal connection, 22 October 2026

Ask now asks for a relevant detail, concern or goal to shape every reply. Personal
readings include one brief everyday observation based on the user's words or a
tentative traditional interpretation of a supplied placement. Straightforward factual
answers stay concise. The server applies this after client context, including older
installed clients, so the change does not require an Android update.

The instructions distinguish user statements from inferred traits, accept corrections,
avoid repeating observations, and prohibit invented memories, superiority claims and
dependency hooks. The rewrite attempt now preserves missing-data honesty. Planet and
sign names follow the selected language instead of always using English names.

The direct-voice revision states supplied facts plainly. Interpretations use one natural
attribution such as “My read is…” or “Meri reading mein…”, then a clear conclusion instead
of repeating “might”, “maybe”, “shayad” and “ho sakta hai”. Material uncertainty remains
when information is missing or an answer concerns a future event or private intentions.

## Verification

- Final prompt version: `ask@88cd6ccd` (including the direct-voice and chart-field checks).
- Full backend suite: 346/346 passing with test concurrency set to 1.
- Focused prompt/provider tests after adding regression assertions: 34/34 passing.
- The initial parallel run had two timing failures: a local HTTP timeout in the report
  preview test and the primary winning a timer-sensitive fallback race. Both passed
  in the sequential full runs; no timeout thresholds or production routing were changed.
- Multilingual live provider run: 14 synthetic cases on the configured standard model,
  `openai/gpt-6-luna`; all returned HTTP 200 with complete responses.
- English, Hinglish, Hindi, Spanish, French, German and Portuguese: responses and four
  follow-ups used the selected language despite a conflicting older client language block.
- Arabic without an app language setting: response and four follow-ups used Arabic.
- No-data personality comparison: did not assert superiority. Correction: acknowledged
  the mistaken interpretation and dropped it. Arithmetic: returned 408 without inventing
  a personality observation.
- Career answers in English and Hinglish opened with named strongest fits. The no-date
  case did not invent a confirmed job month when explicitly asked to do so.
- An additional five-case tone check exposed a house-label error in one career answer.
  The final grounding rule now explicitly distinguishes a house's lord, that lord's sign,
  and that lord's occupied house, and avoids deriving unsupplied house signs. Four final
  live cases covered Hinglish personal interpretation, English/Hinglish careers and missing
  dates; all completed, used the correct supplied house-lord fields, and did not invent a
  confirmed job date. The final full backend suite also passed 346/346.
- The multilingual run's provider-reported cost was $0.011577. Synthetic answers are saved
  beside this note. These calls evaluated prompt generation at the provider, not a signed-in
  production account or its credit ledger.

## Limits

Prompt instructions improve behavior but cannot guarantee every generated statement.
This was a small sample, not exhaustive native-speaker review or verification of
astrological interpretations as personality measurements. Some outputs still selected
gendered language for an unspecified friend or reader, particularly Arabic; the prompt
requests neutral phrasing, but compliance is imperfect. Individual modal phrases can still
occur even with a more direct overall tone. Chart calculation code was not
changed. These tests check use of supplied synthetic data, not astronomical recalculation.

## Deployment

Target: Firebase project `astrocat-22bb8`, function `api`, region `us-central1`.
Firebase confirmed a successful update operation and deployment completion. The local
discovery timeout was raised to 120 seconds for the deployment after the default
10-second startup check timed out; this does not change the live request timeout.

Post-deployment checks at 23:02 IST on 22 October 2026:

- `GET /health`: HTTP 200, `{"status":"ok"}`.
- Unauthenticated `POST /ask`: HTTP 401, as expected.

The live signed-in chat flow is left for the user's existing app session to exercise;
no user account, wallet or personal chat history was used for the synthetic evaluations.

## Decisive readings across categories

The next revision, `ask@604acd4d`, asks for one strongest supported conclusion across
career, relationships, study, relocation, money, family and other personal questions.
Agreeing supplied chart signals produce a direct conclusion and reason; conflicting
signals produce a main theme with the one material competing signal or condition.
Astrology is not turned into measured odds, numerical probabilities or confirmed future
facts. Factual questions use factual evidence, and tarot/numerology retain their own inputs.

The full backend suite passed 346/346. Six live provider cases completed: career timing
(English), marriage timing (Hinglish), relocation (English), financial risk (Hinglish), tarot
(English), and a request for a confirmed month with no supplied dates (Hinglish). The first
four led with a specific conclusion or window using the supplied placements and periods;
tarot used the drawn cards without invented planetary support or dates. The no-date case
did not fabricate a confirmed month. Cost: $0.004386. Synthetic outputs are saved in
`ask-decisive-categories-2026-10-22.json`. This is a small behavioral sample, not exhaustive
language testing or validation of future outcomes.

The subsequent verdict-opening release `ask@69f202b6` includes this revision and was
successfully deployed on 23 October 2026. Health and authentication checks passed;
see `ask-verdict-openings-2026-10-23.md` for the final release validation.

Rollback: restore the previous `aiService.js` prompt revision and redeploy `functions:api`
if normal questions stop returning answers or metadata, or the endpoint fails its health
check. No migration or feature-flag change is involved.
