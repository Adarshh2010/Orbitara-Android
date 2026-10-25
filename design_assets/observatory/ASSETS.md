# Observatory edition · 23 October 2026

The constellation images are the existing Hevelius engravings in `app/src/main/res/drawable-nodpi`,
with star geometry in `app/src/main/res/raw/sky_charts.json`.
The existing star catalogue, trace and drift are reused through `EngravedSky`; no competitor
artwork or new icon pack is included. Existing source credits remain in `design_assets/CREDITS.md`.

New font files, copied without modification from Google Fonts:

| App asset | Source | License |
| --- | --- | --- |
| `notosansdevanagari_variable.ttf` | https://github.com/google/fonts/tree/main/ofl/notosansdevanagari | SIL OFL 1.1, original notice alongside this file |
| `notoserifdevanagari_variable.ttf` | https://github.com/google/fonts/tree/main/ofl/notoserifdevanagari | SIL OFL 1.1, original notice alongside this file |

The fonts support Hindi reading text and original question editions. No font service is needed
at runtime. Constellation geometry and the calculation trace remain native drawings, with
reduced-motion alternatives. No NASA insignia is used.
