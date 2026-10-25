# Ask verdict openings, 23 October 2026

Prompt `ask@69f202b6` adds an explicit first-sentence verdict for binary questions.
Questions such as “Will I ever be rich?” and “Will I own my dream car?” begin with Yes,
No, Most likely, Not yet or a natural equivalent in the selected language. The chart
reason and any supported timing follow the conclusion. This supplements the decisive
readings revision across categories and applies to older installed app clients too.

Future ownership and a purchase decision now have distinct instructions. A positive
astrological reading does not establish affordability. Purchase recommendations use
supplied financial facts and do not invent income, savings or borrowing capacity.
Missing evidence does not trigger an automatic Yes. When, why and which questions,
crisis responses and medical questions are not forced into a binary opening.

## Validation

- Full backend suite: 346/346 passing.
- Five live provider calls with synthetic fixtures: all HTTP 200 and complete responses.
- English wealth and eventual car ownership: opened with Yes and a chart attribution.
- Hinglish wealth: opened with Haan and a chart attribution.
- Hinglish buy-now question without budget information: opened with Abhi nahi.
- Purchase with supplied unaffordable costs: opened with Not yet and used the actual
  budget arithmetic instead of fabricated chart evidence.
- First-sentence verdict checks passed 5/5. Provider-reported cost: $0.003882.
- Synthetic responses are saved in the adjacent JSON. No user account, wallet or real
  chat history was used. This is a small behavior sample, not a guarantee for every output
  or validation of future outcomes.

## Release

Target: Firebase project `astrocat-22bb8`, function `api`, region `us-central1`.
Firebase confirmed a successful API update and deployment completion. Post-deployment
checks at 14:26 IST on 23 October 2026 passed: `GET /health` returned HTTP 200 with
`{"status":"ok"}`, and unauthenticated `POST /ask` returned HTTP 401 as expected.
The signed-in chat experience remains for testing in the user's existing app session.

Rollback: restore the previous prompt revision and redeploy `functions:api` if ordinary
questions stop producing complete answers or expected metadata, or health checks fail.
No database migration or app update is required.
