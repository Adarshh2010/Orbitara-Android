# Orbitara birth-chart reveal

Onboarding step 5 (`PAGE_SKY_ASSEMBLY`). Brand line: astrology meets mathematics. The reveal
works through the arithmetic that places the reader's Rising, Moon and Sun, using their own
birth moment. It then hands its ring to the Big Three without a page swap.

## Principles

- **Every number is real.** Values come from the reader's birth date, time and place, the
  geocode's historical UTC offset, and the cast chart. `ChartMath` does the arithmetic and
  `ChartReveal.facts` assembles it. The film never shows a value it doesn't have.
- **Western first.** The main path is tropical: JD → GMST → LST → ASC → sign. Precession
  (the Lahiri ayanamsa) only appears in the Vedic frame. In the Western frame, the sidereal
  sign is a secondary line inside each chapter's "Read more".
- **The clock is a presentation clock.** It never speeds up because the data came back early,
  and it never pretends to progress while the data is late.
- **One canvas, one gold hairline.** The hairline is a single 181-point polyline that is only
  ever reshaped. It starts as the rule under the birth details, becomes the birth latitude,
  then the day-count line, the sidereal dial, the ecliptic and the zodiac ring. At the end it
  straightens back into the same rule on the Big Three.

## Storyboard

Times are for a known birth time; totals are 25.0 s of film plus a 1.1 s hand-off (26.1 s).
Without a birth time the film runs 22.1 s (+1.1 s): Turn is 3.2 s and Horizon is 4.4 s.

| Stage | Time | Canvas | Working (ledger) | Copy |
| --- | --- | --- | --- | --- |
| Coordinates | 0–4 s | Date, time and place appear stacked and collapse into one tabular line ("14 Mar 1996 · 06:42 · 28.61°N 77.21°E"). The hairline grows under it. Once the place resolves (no earlier than 1.8 s), an orthographic graticule centred on the birthplace draws in with PathMeasure, the hairline descends onto the birth latitude, the place name crossfades into coordinates, and a pin settles (1.02). | Place; the clock offset on that date; the birth moment in UT. | "A moment has coordinates." |
| Days | 4–9 s | The graticule fades. The latitude straightens into a day-count line with year ticks between birth and J2000.0. The pin becomes the birth tick. "D = … days" appears. | Meeus 7.1, term by term, highlighted left to right: Y, M; D; ⌊365.25(Y+4716)⌋; ⌊30.6001(M+1)⌋; B; −1524.5. The date digits roll into the real JD. | "First, your birth as a count of days." |
| Turn | 9–14 s | The line curls into a sidereal dial (0° at nine o'clock, counter-clockwise). The GMST arc sweeps in with slow-in/out, the longitude arc adds, and the LST marker settles (1.02). | D = JD − 2451545.0; GMST ≈ 280.4606 + 360.98565·D (full Meeus 12.4 computed); + east longitude; θ = LST. | "Then, how far the sky had turned." |
| Horizon | 14–19.5 s | The dial turns until the ascendant sits on the eastern (left) horizon and flattens into the ecliptic. The LST marker moves to the meridian. The equator appears, tilted by the real ε. The horizon wipes in from the east behind a DstIn mask (its own layer), and the sky below it is veiled. ASC is marked. Sun and Moon drop onto their real longitudes (1.02 settle). Vedic frame only: the zodiac ticks rotate by −ayanamsa. | ε = 23.4393 − 0.0000004·D; φ; ASC = atan2(cos θ, −(sin θ·cos ε + tan φ·sin ε)); Sun and Moon. Vedic only: − ayanamsa, sidereal ASC. | "Where your horizon met the Sun's path." then, Western: "Counted from the March equinox, as Western astrology does." Vedic: "Adjusted for precession: −24.2°." |
| Resolve | 19.5–25 s | The ellipse opens into the ring. Twelve 30° sectors tick in one by one, 180 ms apart, with a light haptic on each. The three markers lift out. | Rising, Moon, Sun: "355.93° → ⌊355.93 ÷ 30⌋ = 11" dissolves into "Pisces 25° 55′". | "Twelve parts of 30°. Three are yours." then "The first impression is only part of your story." |
| Hand-off | +1.1 s | `ChartRevealHandoff` flies the resolved ring into the Big Three emblem. The hairline peels off it and straightens into the Big Three rule, which sits exactly where the film's rule began. The page fades in from 35 %. | — | — |

Skip appears at 1.5 s. It goes straight to the Big Three when the chart is ready (a 600 ms
crossfade), or to a waiting line until it is.

### Without a birth time

The film says less. Days uses the noon reference and labels it. Turn shows the dial and the
daily rate, with "Hour of birth: not given". Horizon has no horizon line and no ASC. Resolve
shows Rising as "needs a birth time". The Big Three never states a Rising sign, and the Moon
carries an honest noon note that names the neighbouring sign when it is within 7.7° of an edge.

## State machine

`RevealScene` (in `ChartRevealFilm.kt`):

- `Stage`: `Coordinates`, `Days`, `Turn`, `Horizon`, `Resolve`. One `Animatable` clock each,
  played by one `LaunchedEffect` driver with sequential `animateTo` (linear). All
  choreography inside a stage is computed from that clock in draw, layout or graphics-layer
  lambdas.
- `Waiting(holding, next)`: holds `holding`'s final frame with a truthful line ("Finding Delhi
  and the time zone in use on …", "Calculating where the Sun and Moon stood at that moment.";
  after 8 s, "This can take a little longer on a slow connection."). Gates:
  - Coordinates → Days needs the geocode (lat/lon/offset). The globe draws itself in as soon as
    the coordinates exist.
  - Turn → Horizon needs the cast positions.
  - Skip → Reveal needs the positions.
- `Reveal(continuous)`: `true` at the end of the film (ring hand-off), `false` after Skip or
  with reduced motion (crossfade).
- `Error(result, holding)`: the frame dims to 30 % behind "We couldn't finish your chart."
  with **Try again** (re-casts, new timeline) and **Continue for now** (the previous
  behaviour).

### Data flow

`CosmicProfileBuildingScreen` keeps its public signature. It runs the unchanged pipeline:
`getNatalChart` (memory cache, `ChartCacheManager.restore`, Firestore, `GeoLocationProvider`
geocode with the historical offset, `AstrologyApiClient`, `LocalNatalChart` fallback,
`ChartCacheManager.persist`). `ChartReveal.withBirthInputs` backfills the stored inputs on older
saved charts. When the cast reports `CalculatingPositions` (it has geocoded), the screen asks
`GeoLocationProvider.getCoordinates` with the same key. That call is answered from the cache,
so the film gets coordinates while the ephemeris call is still in flight.

Displayed positions are the cast chart's. Western values come from `westernView` and Vedic
values from the raw sidereal chart. The formula ASC must agree with the chart's within 1°.
If it doesn't, the ledger shows "ASC, from your cast chart" and hides the formula.

## Math sources

- Julian Day: Meeus, *Astronomical Algorithms* 2nd ed., eq. 7.1 (Gregorian). Check:
  2000-01-01 12:00 UT = 2451545.0.
- GMST: Meeus eq. 12.4. Checks: examples 12.a (197.693195°) and 12.b (128.7378734°).
- LST = GMST + east longitude. ε ≈ 23.4393° − 0.0000004°·D.
- Ascendant: `atan2(cos θ, −(sin θ·cos ε + tan φ·sin ε))`. The `atan2(−cos θ, …)` form gives
  the descendant. Check: θ = 75.996°, φ = 41.9028°, ε = 23.4393° → 169.02° (Virgo). It agrees
  with `PlanetaryTransitEngine.ascendantSiderealDeg` plus its ayanamsa to within 0.05°.
- Lahiri ayanamsa: 23.85306° + 0.0139552°/yr from J2000 (≈ 50.2″/yr, ≈ 24.2° in 2026). This
  is the same model `PlanetaryTransitEngine` uses.
- Sign = ⌊λ / 30⌋, 0 = Aries.

## Big Three

`BigThreeReading.from(facts)` is pure and unit-tested. `BigThreeRevealView` renders one
scrolling story in three chapters, with hairline separators and no nested cards:

1. **Rising**, "How you come across in a room".
2. **Moon**, "What feels private, inward".
3. **Sun**, "Your core drive".

Each chapter shows the English Western sign (Sanskrit second only in the Vedic frame) and the
degree, then a mechanism line ("The sign rising in the east at 06:42 over Delhi."). After that
come the `SignReadings` lead and portrait, and the honest notes. A Rising within 2° of an edge
gets: "A 10-minute birth-time difference would change this." "Read more" expands with
`expandVertically` into the longer read:

- Where you might notice it (`SignReadings`)
- Strengths, Blind spots, In love, At work (`BigThreeDepth`, new)
- What it needs, A practice (`PlacementInterpretations`; `BigThreeDepth` for Rising)
- The Vedic zodiac: one line with the sidereal sign and the ~24° difference

"Show less" collapses the chapter. Body text is 17 sp. Continue keeps the onboarding wiring.

## Locale

The date uses the localized medium style ("Mar 14, 1996" in en-US, "14 Mar 1996" in en-GB).
The birth time follows the device's 12/24-hour setting. Coordinates are always written as
°N/°S and °E/°W. UT stays on the 24-hour clock.

## Reduced motion

`ChartRevealStill` puts every ledger on one card, under a static resolved ring, with Continue.
State changes crossfade in 250 ms and the Big Three crossfades in. Chapters expand without
animation.

## Birth place is compulsory

On `BirthPlaceScreen`, Continue needs a place chosen from the results and real coordinates
for it. Free text is refused with a calm hint, and a failed lookup asks for the nearest larger
city. Local suggestions no longer fall back to Amsterdam's coordinates. Quick picks are
international. `OnboardingScreen` sends any resumed draft without a place back to the place
step.

## Tests

- `ChartMathTest` (JVM): Meeus JD table values, Jan/Feb shift, GMST 12.a/12.b, LST wrap, ASC
  169.02° and the descendant trap, the Delhi sunrise case, agreement with the engine, ayanamsa
  ≈ 24.2° in 2026 and its yearly rate, sign mapping, formatting.
- `ChartRevealTest` (Robolectric): facts from real inputs, coordinates before positions,
  formula/chart disagreement, chapter order and notes, the sign-edge warning, no Rising
  without a time, the Vedic frame, locale formatting, and depth copy rules (complete,
  distinct, no banned words). Also carries over the saved-chart backfill and serialization
  tests.
- `ChartRevealExperienceTest` (Robolectric + Roborazzi): the full film plays out even with data
  ready; Skip timing; skip-while-waiting; holding before Horizon; Retry/Continue; the
  reduced-motion card at 2× text; scene renders in both themes from the real clock; Big Three
  expand/collapse at 2×; no Rising without a time.
