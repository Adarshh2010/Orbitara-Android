# Birth-chart calculation film

The 14.5-second presentation has its own clock, independent of backend progress. It
uses the existing Orbitara palette and typography, without changing requests, chart
calculations, caching, birth inputs, or the main navigation.

| Chapter | Time | Instrument and result |
| --- | --- | --- |
| Coordinates | 0–2.18 s | Real Natural Earth coastlines on an orthographic globe settle on the resolved birthplace. |
| Moment | 2.18–4.64 s | The same calibrated rim holds clock hands derived from the resolved UTC time; Julian-date conversion appears below. |
| Sun | 4.64–6.96 s | A photographed Sun and a moving longitude mark resolve the sign and degree. |
| Moon | 6.96–9.28 s | A detailed NASA Moon photograph replaces the Sun inside the same instrument. |
| Geometry | 9.28–11.60 s | The dial divides into twelve sectors as real chart positions are plotted. |
| Birth chart | 11.60–14.50 s | Sun and Moon move from their chart coordinates into the three-placement reveal, beneath “Where astrology meets mathematics.” |

`CalculationInstrument.kt` owns one persistent Canvas. The calibrated rim survives the
first five chapters; only the internal drawing transforms. Heading and equation changes
have separate crossfades, so the main graphic does not disappear with each text change.
Each movement finishes early enough to leave a reading pause. The finale opens from
actual chart coordinates; it does not launch arbitrary particles or simulated planets.
A single light haptic accompanies the final chapter. Next-chapter hints arrive after
the current result. There are no numbered chapter labels, technical footer, segmented
progress track, or Skip animation button.

The globe uses public-domain Natural Earth 1:110m land outlines, documented in
`design_assets/CREDITS.md`. The bundled asset is about 76 KB. Geography and graticule
unit vectors are prepared once. Drawing reuses a path and projects primitive coordinates
without per-point object allocations. Existing Sun and high-resolution Moon assets are
reused. Instruments describe angles and chronology, not a physical orbital simulation.

The film waits at geometry for a late backend response, then gives the finale its full
2.9 seconds. Failed calculations retain Retry and Continue for now. Results are never
fabricated. Unknown birth time retains noon-reference explanations and withholds Rising.
The copy makes no accuracy guarantee.

Remove Animations shows a static result and Continue. Short screens and large text can
scroll. Decorative drawings are hidden from accessibility semantics. Both themes have
purposeful ink contrast, and the shared graphic has a stable layout at normal text size.

`CalculationExperienceTest` covers timing, single completion, no skip, late results,
failure recovery, unknown time, large type, and six scenes in both themes. Recording mode
renders 228 frames from the actual animation clock (64 ms per frame) for a local video
review without a device or emulator.
