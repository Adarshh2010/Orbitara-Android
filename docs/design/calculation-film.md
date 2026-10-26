# Birth-chart calculation film

The 30-second presentation has its own clock, independent of backend progress. It
uses the existing Orbitara palette and typography, without changing requests, chart
calculations, caching, birth inputs, or the main navigation. It ends on “See what’s
inside” and advances to the expandable Big Three only after a tap. There are no
pause, replay, seek, or skip-animation controls.

| Chapter | Time | Instrument and result |
| --- | --- | --- |
| Coordinates | 0–3.6 s | Natural Earth coastlines rotate toward the resolved birthplace. Latitude and longitude become the actual coordinates; the pin settles. |
| Moment | 3.6–8 s | Clock hands resolve to the UTC birth moment. The Julian-date equation substitutes the actual epoch milliseconds and returns the actual Julian date. |
| Sun | 8–14.4 s | The longitude arc draws around the photographed Sun. A unit-circle projection resolves x/y and the actual longitude, then the sign and a sign-specific question arrive. |
| Moon | 14.4–20.8 s | The Moon photograph replaces the Sun inside the same rim. Actual Sun/Moon longitude differences resolve to their shortest angular separation, followed by the Moon sign and its question. |
| Rising | 20.8–27.2 s | The dial divides into twelve sectors, chart positions assemble, and the actual Ascendant sector is highlighted. Sign-index arithmetic resolves its sign and degree before a Rising-specific question. |
| Birth chart | 27.2–30 s | Actual positions open out into Sun, Moon and Rising over the existing sign engraving. “There’s more to you” leads to the persistent invitation. |

`CalculationInstrument.kt` owns one persistent Canvas. The calibrated rim survives the
first five chapters; only the internal drawing transforms. Heading and equation changes
have separate crossfades, so the main graphic does not disappear with each text change.
Each movement finishes early enough to leave a still reading interval. The finale opens from
actual chart coordinates; it does not launch arbitrary particles or simulated planets.
A single light haptic accompanies the final chapter. Formulas, substitutions, results
and questions arrive at separate moments. There are no numbered chapter labels,
technical footer, or segmented progress track. Questions are original astrological
reflection, selected from twelve Sun, twelve Moon and twelve Rising prompts. They are
not presented as personality measurements or knowledge of private events.

The globe uses public-domain Natural Earth 1:110m land outlines, documented in
`design_assets/CREDITS.md`. The bundled asset is about 76 KB. Geography and graticule
unit vectors are prepared once. Drawing reuses a path and projects primitive coordinates
without per-point object allocations. Existing Sun and high-resolution Moon assets are
reused. Instruments describe angles and chronology, not a physical orbital simulation.

The sequence waits at the end of Moment for a late chart result, with a subtle moving
trace and an actual waiting status. Once the result arrives, the complete remaining
22 seconds run. Normal timing is 30 seconds; genuinely slow calculation can extend it.
There is no fabricated progress percentage. The numerical derivations illustrate
already supplied chart coordinates; they are not a transcript of the ephemeris solver.
No invented equations, NASA endorsement or numerical personality claims are added.
Failed calculations retain Retry and Continue for now. Unknown birth time retains
noon-reference explanations and withholds Rising and its personalized question.

Remove Animations shows the still invitation as soon as a real result is ready, without
the mandatory presentation wait. Short screens and large text can scroll. Decorative
drawings are hidden from accessibility semantics. The animation clock runs only while
the screen is resumed and its value survives state restoration. Completion is guarded
against double taps. The clock itself never invokes navigation.

`CalculationExperienceTest` covers manual completion, absence of playback controls,
late results, failure recovery, unknown time, formula/result ordering, large type,
short screens and six scenes in both themes. Recording mode renders 241 frames from
the actual animation clock (128 ms per frame) for local review without a device or
emulator. It is not a device frame-rate benchmark. `CalculationStoryTest` verifies the
projection and wrapped shortest-angle arithmetic.

## Motion research

The retained instrument and layered transitions apply the continuity principle in
[Material motion](https://m3.material.io/styles/motion). Formula changes use small
vertical moves and opacity transitions; geometry is drawn within a stable canvas.
Draw-phase progress reads follow the performance guidance in the
[Compose animation guide](https://developer.android.com/develop/ui/compose/animation/quick-guide).

[Apple’s loading guidance](https://developer.apple.com/design/human-interface-guidelines/loading)
informs the immediate first screen, useful birth details and honest waiting state.
The user explicitly requested a longer editorial sequence, so the presentation has
its own timing and does not claim that every second represents backend work.

[JPL’s approximate-position documentation](https://ssd.jpl.nasa.gov/planets/approx_pos.html)
distinguishes orbital elements, solving and coordinate conversion. This UI illustrates
coordinate conversion and chart arithmetic from existing results; its formulas are
not claimed to implement JPL’s full solver or establish astrological predictive accuracy.
