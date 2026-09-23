# Orbitara — asset credits and licences

Every third-party image, video, animation, icon or font used in the app is listed here
with its source and licence, so the app is safe at Play review and for later audits.

| File in app | Source (URL) | Author | Licence | Attribution required? |
|---|---|---|---|---|
| res/drawable/real_moon_hd.webp | unknown — VERIFY before launch | — | — | — |

## Zodiac engravings (Home backdrop)
- Files: app/src/main/res/drawable-nodpi/engraving_<sign>.webp (night) and engraving_<sign>_ink.webp (day)
- Source: Johannes Hevelius, *Firmamentum Sobiescianum sive Uranographia* (Gdańsk, 1690). Public domain.
- Scans: U.S. Naval Observatory / Space Telescope Science Institute (U.S. government works), as cleaned for the
  Stellarium Hevelius sky culture by Mark Crossley; taken from github.com/mdoege/Hevelius-Stellarium.
- Required credit line (show in the app's About/credits): "Hevelius images courtesy of U.S. Naval Observatory and the Space Telescope Science Institute."
- Processing: converted to single-channel alpha masks (night: figure light; day: engraved line ink), 720px, WebP.
- paper_grain.webp: generated noise tile, original.

## Engraved sky (all screens)
- Plates for Cygnus (Ask), Pegasus (Journal), Argo Navis (Explore), Cassiopeia (Profile), Draco (Tarot) and
  Orion (all other screens), same source and processing as the zodiac engravings above.
- res/raw/sky_charts.json: star positions (to magnitude 5.2) and constellation lines from d3-celestial
  (github.com/ofrohn/d3-celestial, BSD-3-Clause; stars from the Yale Bright Star / Hipparcos catalogues),
  projected onto each plate using the three anchor stars from Stellarium's Hevelius sky culture.

## Explore feature plates
- engraving_{hounds,dove,hercules,unicorn,phoenix,dolphin,lyra}(_ink).webp: Canes Venatici, Columba, Hercules,
  Monoceros, Phoenix, Delphinus and Lyra from the same Hevelius atlas (public domain), same processing as above.
