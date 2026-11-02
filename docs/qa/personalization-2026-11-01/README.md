# Personalization and the refined Today note

The app now has 168 authored short experiences alongside the 225 longer library reads. The matching engine selects by actual profile/context inputs: exact age, supplied identity, supplied work/study situation, chosen focus, local part of day, weekday, calendar month, birthday, available-duration metadata, calculated lunar phase, computed Mercury/Venus/Mars retrogrades, and supported natal contacts.

The matching/data files are mirrored in the shared core. Android implements the context adapter, local history, Today presentation and contextual library recommendations. This does not implement a separate native iPhone screen.

## Matching rules

| Input | Behaviour and limit |
| --- | --- |
| Age | Calculated from full birth date against the local date. Invalid or incomplete dates leave age unknown. Birthday, leap-day and timezone boundaries are tested. |
| Gender | Six optional identity-related reflections for supplied man/woman/nonbinary values. Unspecified and other values are not guessed. Gender does not determine planetary positions, capabilities or outcomes. |
| Work/study | Uses the situation supplied on the profile. It does not infer employment, retirement or caring roles from age or gender. |
| Time | Morning 05:00–11:59, afternoon 12:00–16:59, evening 17:00–21:59, night otherwise. The device's current local zone supplies the date and hour. Birthplace is not treated as current location. |
| Time of year | Twelve civil-calendar reflections. No hemisphere, climate, festival or workweek is invented. |
| Duration | Notes retain one-, three-, five- and ten-minute metadata. The UI uses a five-minute eligibility cap quietly; the rejected duration controls were removed. |
| Sky | Uses on-device calculations for the actual instant. Lunar phases are shared sky facts, not fabricated individual differences. Retrograde notes require the relevant calculated motion. |
| Natal contacts | Requires a complete date, known birth time and matching cached chart. Current sidereal positions are converted to the same tropical frame as the displayed natal chart. Placeholder/invalid natal positions are excluded. Contacts are approximate, not exact predictions. |
| Variety | Account/daypart plans remain steady across openings. Recent shown notes are avoided when suitable alternatives exist. Changed context cannot reuse a pinned note that no longer fits. Old plans are pruned after 45 days. |
| Privacy | Local plans/history are keyed per account and cleared through existing sign-out/deletion cleanup. No new network request or permission is needed to compute the note. |

Counts by primary matching dimension: part of day 40, focus 40, age 20, work/study 20, gender 6, birthday 2, month 12, weekday 7, Moon phase 8, retrograde 6 and natal contact 7. This is 168 authored entries, not a claim of millions of independent readings.

## UI pattern: a single editorial note

The user rejected the activity-card treatment and requested a disciplined, iOS-themed Orbitara interface. The final presentation follows the continuous Today page: one hairline, a local-time eyebrow, a heading, one short paragraph, optional quiet chart basis and one reading link.

| Existing primitive | Use |
| --- | --- |
| `TodayHairline` | Section separation, without a surrounding box |
| `TodayEyebrow` | This morning / This afternoon / This evening / Tonight |
| `OrbitaraTitle` | Upright serif heading |
| `TodayReading` | Orbitara's Newsreader reading paragraph |
| `TodayCaption` | Quiet factual basis when a sky condition is involved |
| `ReadableLink` | The existing reading interaction and reader dialog |
| `ReadingLayout.ParagraphGap` and theme colours | Existing spacing and colour vocabulary |

Removed from the rejected version: the oversized bordered card, Material filter chips, time picker, checklist, completion button, extra question, alternative-angle button and coaching instructions. Matching and duration metadata stay behind the presentation. The user sees one note per context period, not a shuffled activity menu.

Loading/context changes temporarily omit the note rather than showing data from a previous account. The clock stops updating while the hosting lifecycle is stopped and catches up on return. Read-more uses the existing minimum-touch-height link, opens the existing reader, and wraps naturally at large text sizes. No text is truncated to enforce a fixed card height.

## Verification

- The complete shared JVM suite covers the new catalog, matching parity and existing features.
- Matching tests exercise 2,000 combinations of age, supplied identity, status, focus, local hour, month, weekday, sky condition and duration. They check eligibility, three distinct choices, stable plans and platform parity.
- Android tests cover timezone travel across midnight, exact birthday age changes, missing birth times, coordinate-frame integrity, invalid chart positions, local history and account separation.
- UI tests verify the one reading link opens the existing reader and that rejected controls are absent. Day/night layouts at normal and double text size are rendered and inspected.
- The core catalog export is copied here as `catalog.json`. It includes all authored text, eligibility keys, duration metadata and related read IDs.

The main daily horoscope remains its existing sign-level product. The new Today note and contextual library recommendations supply additional per-person/per-moment content; no astrology text is represented as a scientific guarantee. Neither the release nor a native iPhone UI was published in this task.
