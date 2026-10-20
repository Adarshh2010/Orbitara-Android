# Reading continuation — 20 October 2026

Continued the saved Claude checkout on `claude/paywall-profile-palmistry-enhance-81fefd`. The original three files in `data/match` and the existing copy edits in this checkout were retained and developed. Nothing was pushed or deployed.

## Editorial direction

Quality and clarity come first. There is no requirement to put an everyday scene or a cliffhanger in every paragraph. Use concrete language when it helps, allow different subjects different rhythms, and remove repetitive flattery or artificial suspense. Names should feel natural, not be inserted into every sentence. All new prose is original; references informed the traditional categories and reading structure, rather than supplying passages to copy.

## Research consulted

- [CHANI — Astrological key terms](https://chaninicholas.substack.com/p/astrological-key-terms): checked the cardinal/fixed/mutable groupings and how their roles differ. The compatibility writing uses those traditional differences to distinguish pace and responses to change.
- [CHANI — The app](https://www.chani.com/app): reviewed its editorial presentation and readable, personal approach. Orbitara keeps its own type, palette and components.
- [The Pattern — What are Bonds?](https://thepattern.zendesk.com/hc/en-us/articles/360046292451-What-are-Bonds): reviewed the progression from a brief overview to deeper relationship material. The new free reading expands on the result without spending a report allowance.
- [Numerology.com — Your Core Numbers](https://www.numerology.com/articles/your-numerology-chart/core-numbers-numerology/): checked the distinction between Life Path, Soul Urge and Expression/Destiny, and support for 1–9, 11, 22 and 33. Existing calculations remain unchanged; new writing distinguishes direction, private desire and contribution. Calculations use the profile name already supplied to the app.
- [Cheiro — Palmistry for All, Project Gutenberg](https://www.gutenberg.org/cache/epub/20480/pg20480-images.html): consulted the historical vocabulary for visible lines, the heart line and mounts. Used as traditional source material, not evidence of medical or lifespan claims. The photo reader must describe visible features and must not invent personal history.
- [Android — Save UI state in Compose](https://developer.android.com/develop/ui/compose/state-saving): checked saveable reader visibility and scroll state. The chapter list uses `rememberLazyListState`, and reading visibility is keyed to the two people/signs.

## Delivered behavior

### Compatibility

The existing illustrated result remains. A separate free reading opens eight chapters, selected from twelve sign profiles, element pairings, modality pairings, sign separation and the existing four facet scores. It is deterministic and offline. The reading has a contents menu, an estimated reading time, a bounded reading width, larger body type and light/dark colors. Report generation remains behind the existing report action and purchase/allowance flow. The offer describes the actual report: attraction, feelings, communication, love, repair and the long run.

Sign-to-sign themes are not presented as calculated natal house placements. Names and sign casing are normalized; an unknown sign does not produce a fabricated story.

### Numerology

All entry points now open a preview. Every available number and its original opening are visible. Pro adds the deeper paragraph, a practical idea, and the combined reading. There are 36 distinct openings and 36 distinct deeper passages/practices across twelve numbers and three reading types. Repeated numbers retain different treatment in different chapters. Missing inputs never get replacement birth dates or names. Calculation details can be expanded.

### Palmistry

Everyone sees all available metric rows and the overall scorecard. Heart and head readings are free; life and mounts are Pro. All selection paths use the same gate, including taps on scorecard rows and an already-selected paid line after an entitlement change. Missing metrics remain missing. Longer server text is displayed as paragraphs.

The local backend prompt asks for 130–170 words per clearly visible area, with distinct subjects, concrete observations and restrained personal language. Poor visibility gets a short honest description. The existing request limit, charging, replay/refund behavior and image geometry validation remain intact. The response budget is 2,800 tokens, with each field still bounded by the existing validator. This prompt change requires a later backend deployment before live scans receive the new writing; existing saved readings remain as written.

## Local verification

See `docs/qa/story-readings-2026-10-20.md` for the final checks and render locations.

## Follow-up (Claude, same day)

- Compatibility prose restored to the vivid hand-written version; the hedged rewrite read as generic advice.
- The match read gained a reading-progress bar, a line at the end of each chapter that opens the next, "You'll recognise this" moments for each sign, and one true fact about the stars behind each sign (Aldebaran, the Beehive, Regulus, Spica, Antares, Sagittarius A* and so on), all original writing.
- The report offer is set as the final contents page of the book: chapters IX–XII (Dark secrets, What they love, What you love, How long you last), a fading excerpt and one ink button. The paid report's prompts and fallback titles now cover exactly those chapters.
- Caution notes ("only your Sun signs", "not a measured probability", "for reflection") were removed from reader-facing copy across the app.
- Numerology's tap-swallowing overlay no longer merges the whole page into one screen-reader node.
