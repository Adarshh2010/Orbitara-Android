# Birth-chart calculation film

The calculation presentation is an isolated 14.5-second sequence in `CalculationFilm.kt`.
It keeps the existing Orbitara palette and serif/sans/monospace typography. There are no
changes to chart generation, requests, caching, onboarding input, or the main app design.

| Chapter | Time | Instrument and result |
| --- | --- | --- |
| Coordinates | 0–2.18 s | An orthographic globe settles on the resolved birthplace; latitude and longitude appear. |
| Moment | 2.18–4.64 s | An engraved clock accompanies local-to-UTC and Julian-date formulas; the resolved Julian date appears. |
| Sun | 4.64–6.96 s | A real Sun photograph inside a longitude instrument; sign and degree arithmetic. |
| Moon | 6.96–9.28 s | A real Moon photograph with the same longitude treatment; sign and degree arithmetic. |
| Geometry | 9.28–11.60 s | Chart positions populate a twelve-sector wheel; the rising sign is resolved when birth time is known. |
| Birth chart | 11.60–14.50 s | “Where astrology meets mathematics.” The Sun, Moon, and Rising results accompany the closing line. |

The presentation has its own clock, not a fictional backend percentage. Each chapter
crossfades over 700 ms with a short delay and a very small vertical movement. Results
arrive after their equations using opacity and a 6 dp settling movement. The globe and
instruments share the presentation clock; there are no independent perpetual animations,
flashes, particle effects, or per-frame layout changes. Only the final arrival has haptic
feedback. Existing NASA/JPL image assets are reused; no extra assets are downloaded.

There is no Skip animation button. When the real result is late, the film waits at chart
geometry and then gives the finale its full 2.9 seconds. Failed calculations offer Retry
and the existing Continue for now recovery action. Results are never fabricated. Unknown
birth time retains the noon-reference explanation and withholds Rising. The copy makes
no accuracy guarantee. The technical source footer and segmented progress track are
omitted; the instruments and chapter transitions carry the sequence.

Remove Animations shows a static result and a Continue action. Large text and short
screens scroll, results wrap, and decorative instruments are hidden from accessibility
semantics. Both palettes use the existing theme tokens.

Verification: `CalculationExperienceTest` covers duration, no animation skip, single
completion, late results, failure recovery, unknown time, large type, and all six scenes
in both themes. With `-Proborazzi.test.record=true`, it also renders 228 frames from the
actual animation clock (64 ms per frame) for a local video review, without an emulator.

Anticipation is created by revealing the equation before its answer, then quietly naming
the next chapter after the current result settles. Longitude markers travel with their
arcs. In the finale, the connecting line draws across the three instruments while Sun,
Moon, and Rising appear 348 ms apart, with matching labels. A single light haptic marks
the final chapter. This timing remains disabled with Remove Animations.
