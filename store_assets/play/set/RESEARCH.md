# Play Store set — research and decisions (14 October 2026)

The first six screenshots of 37 current Google Play listings were read side by side: Co–Star,
The Pattern, CHANI, Sanctuary, Nebula, Daily Horoscope, Moonly, AstroSage, Astrotalk,
TimePassages, Labyrinthos, Astroline, Calm, Headspace, Balance, Stoic, Finch, Rise, Day One,
How We Feel, Oura, Flo, Clue, Claude, ChatGPT, Gemini, Perplexity, Otter, Duolingo, Airbnb,
Revolut, Opal, Structured, Insight Timer, Waking Up, Hinge, Tinder.

## What reads as designed

- One idea per frame, set large; three to six words.
- One consistent system across the strip (Labyrinthos, Clue, Opal, Revolut).
- Real UI, big. The best show the screen full-bleed (Duolingo, Airbnb, Co–Star) or in a slim
  phone that runs off the edge (Hinge, Tinder).
- One real detail lifted out of the screen with a shadow (Hinge's prompt row, Tinder's
  "Learning your type", Rise's Peak/Dip, Gemini's spoken question).
- A single typographic accent: italic serif words (Tinder, Perplexity, Clue).

## What reads as template

Purple–blue gradients, tilted 3D phones, stickers and emoji, all-caps everywhere, star-rating
and laurel spam, small category labels above the headline, decorative dots.

## The set

Full-screen frames: the real screen edge to edge, the headline on that screen's own
background, centred serif with an italic gold second line. Frame 1 is the approved brand page.
Hooks, all checked against the code: five free questions (`STARTING_QUESTIONS: 5`), a real
ex/reconnect question with dated timing, a love question spoken aloud, the compatibility
bars, Mercury retrograde with planet positions from NASA JPL orbital elements
(`PlanetaryTransitEngine`), "One thing to do", "Tap any planet or house to read what it means".

Not claimed: Swiss Ephemeris. The chart provider is Prokerala and no primary source confirms
its engine; the app's own provenance notes decline arc-second claims.

Render: `node store_assets/play/set/render_set.mjs` (Chrome + ImageMagick) writes the eight
2160 x 3840 PNGs to `~/Downloads/Orbitara Play Screenshots`. Captures in `captures/` are real
app screens; `voice.png` is rendered from the voice sheet's code values.
