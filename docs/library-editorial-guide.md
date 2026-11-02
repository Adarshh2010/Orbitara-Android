# Orbitara library · November 2026

The library ships with 225 reads and works offline. New articles can join it through the existing Control Center, without an app release. The bundled catalog and discovery rules are mirrored in the shared Kotlin core; the Android interface is implemented here. The separate iPhone app still needs its own native interface and network/cache integration.

## What is included

| Collection | Reads |
| --- | ---: |
| Original signs, planets, houses, aspects and sky essays | 51 |
| Seven planets across twelve signs | 84 |
| Twelve rising signs | 12 |
| Chart lessons | 24 |
| Practical exercises | 24 |
| Intermediate Moon phases | 6 |
| Sourced reference lessons and sky field notes | 24 |
| **Bundled total** | **225** |

The placement pages reuse the existing individual placement interpretations, deepen Sun and Moon entries with the existing sign readings, and add twelve distinct practical experiments. They are not presented as 96 independently commissioned essays. The lessons, exercises and intermediate-phase reflections are original additions. Competitor prose has not been copied.

The daily practice pool also grows from 40 to 100 general actions, with ten additional actions for each of the five focus categories. Existing focus, age and region weighting and the fourteen-day repeat exclusion remain in place.

## Discovery and continuity

- Search covers titles, descriptions, article text, subjects and aliases such as career/work and ascendant/rising.
- Filter by subject, article kind, saved reads or unread reads.
- Nine ordered paths cover learning a chart, connection, direction, the lunar cycle, overload, resources, discernment, advanced concepts and the real sky.
- Daily suggestions use the full catalog, the reader's focus, supported placements, completed reads and the last fourteen days of opened reads. When personal picks are exhausted, the selection moves into the wider library. If the whole eligible catalog has been consumed, older reads become available again.
- Personal placement recommendations use the matching cached tropical chart. An unknown birth time does not supply a Moon or Rising recommendation. Missing chart data is not invented, and the library does not trigger a chart network request.
- Saving and completing are separate actions. Opening a read does not mark it complete. The last unfinished article is offered again as a continuation.
- Reading state is local and account scoped, and is cleared with the existing sign-out/account-deletion cleanup. It does not currently sync between devices.
- Source links explain whether they support sky mechanics or an interpretive convention. They are not offered as validation of personality predictions.

## Publish an article

Use the existing Control Center content editor. Choose type **article**, locale **en**, supply a title and a body of at least sixty words, then use the existing publish or schedule action. This task does not publish anything to production. The existing live article feed was checked and returned HTTP 200 with an empty article list on 1 November 2026.

Plain article bodies work without special metadata. Blank-line-separated paragraphs become reading sections. Tags participate in search. Optional metadata goes inside the content item's `data` field:

```json
{
  "library": {
    "kind": "PRACTICE",
    "eyebrow": "Ten minutes · Connection",
    "topics": ["love", "mind"],
    "reflectionPrompt": "What could you ask for more clearly this week?",
    "related": ["practice_request", "practice_listening", "planet_venus"],
    "sections": [
      { "heading": "Start here", "body": "The complete section text goes here. The combined article must contain at least sixty words." }
    ],
    "sources": [
      { "title": "Name of the source", "url": "https://example.org/source", "scope": "Precisely which facts this source supports" }
    ]
  }
}
```

Allowed kinds are `GUIDE`, `PRACTICE` and `MOTION`. Subjects are `self`, `love`, `work`, `money`, `mind` and `path`. Sections are optional when the normal body is supplied. An article's total text is bounded to 20,000 characters; the feed is bounded to 1 MiB and 500 items. Unsupported source-link schemes are discarded. Stable IDs use `editorial_` plus the content record's ID; published content cannot override a bundled article.

The app requests `/content/published?type=article&locale=en` during startup and on entering Explore/library, with a five-minute minimum interval. It caches the last valid response. Network or parsing failures keep the last valid articles and the bundled library. A successful empty feed withdraws previously published additions, and a changed article replaces its previous content and search text. The latest published additions receive a visible section in the library.

## Extending the bundled edition

Keep Android and shared `data/readables` files identical. Add a stable ID, specific prose, a reflection where useful, relevant subjects, and valid related IDs. Add source scopes only for claims those sources actually support. Quotes are optional; do not add one solely to meet a format.

Run the catalog, parity and daily-practice tests after edits. The catalog audit writes `shared/build/library-audit/inventory.json` with the actual counts, word counts, links and per-article inventory. The UI tests cover search/save flows, paths, explicit completion, source display, normal and double text sizes, and day/night themes. The Android storage tests cover separate account histories and restoration.

User preference over competing apps needs product testing. Catalog size alone cannot establish it. Useful follow-up measures are returning readers, distinct articles opened, path completion, saves, and feedback about whether the content was specific and helpful.
