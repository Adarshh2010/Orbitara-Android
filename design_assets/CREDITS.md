# Orbitara — asset credits and licences

Every third-party image, video, animation, icon or font used in the app is listed here
with its source and licence, so the app is safe at Play review and for later audits.

| File in app | Source (URL) | Author | Licence | Attribution required? |
|---|---|---|---|---|
| `res/drawable/real_moon_hd.webp` | https://svs.gsfc.nasa.gov/5587 | NASA's Scientific Visualization Studio / Ernie Wright | Public domain (US Government) | Yes (credited in App) |
| `res/drawable-nodpi/paper_grain.webp` | ambientCG / Procedural generation | ambientCG / Orbitara | CC0 1.0 Universal / Public Domain | No |
| `res/raw/wellness_sky_loop.mp4` | https://cdn.eso.org/videos/ultra_hd_h265/uhd_bt_paranal_04.mkv | ESO / Babak Tafreshi | CC BY 4.0 (creativecommons.org/licenses/by/4.0) | Yes ("Sky: ESO/B. Tafreshi (CC BY 4.0)") |
| `res/drawable-nodpi/engraving_*.webp` | Wikimedia Commons / University of Tartu Library | Johannes Hevelius (1690) | Public domain | Yes (credited in App) |
| `res/drawable-nodpi/engraving_*_ink.webp` | Wikimedia Commons / University of Tartu Library | Johannes Hevelius (1690) | Public domain | Yes (credited in App) |
| `res/raw/sky_charts.json` | https://github.com/ofrohn/d3-celestial | Olaf Frohn (d3-celestial) / Yale Bright Star & Hipparcos | BSD-3-Clause | Yes (credited in App) |
| `res/drawable-nodpi/orbitara_pro_webb.webp` | https://www.nasa.gov/image-article/webb-opens-treasure-chest/ | NASA, ESA, CSA, STScI / M. Reiter | Public domain (NASA / STScI guidelines) | Yes |
| `res/drawable-nodpi/paywall_*.jpg` | NASA / STScI Archive | NASA, ESA | Public domain | Yes |
| `res/raw/calculation_coastlines.json` | https://github.com/nvkelso/natural-earth-vector/blob/master/geojson/ne_110m_land.geojson | Natural Earth | Public domain (https://www.naturalearthdata.com/about/terms-of-use/) | No |
| `res/drawable/planet_*.jpg` | NASA / JPL-Caltech Solar System Exploration | NASA / JPL-Caltech | Public domain | No |
| `res/font/cinzel_regular.ttf` | https://fonts.google.com/specimen/Cinzel | Natanael Gama | SIL Open Font License 1.1 | Yes (in notices) |
| `res/font/cormorantgaramond_regular.ttf` | https://fonts.google.com/specimen/Cormorant+Garamond | Christian Thalmann (Catharsis Fonts) | SIL Open Font License 1.1 | Yes (in notices) |
| `res/font/dmsans_regular.ttf` | https://fonts.google.com/specimen/DM+Sans | Colophon Foundry, Jonny Pinhorn | SIL Open Font License 1.1 | Yes (in notices) |
| `res/raw/freq_*.mp3` | Orbitara Sound Sanctuary | Orbitara Audio Lab | Proprietary / All rights reserved | No |
| `res/raw/orba_piano.mp3` | Orbitara Sound Sanctuary | Orbitara Audio Lab | Proprietary / All rights reserved | No |
| `res/raw/celestial_ambient.mp3` | Orbitara Sound Sanctuary | Orbitara Audio Lab | Proprietary / All rights reserved | No |
| `res/raw/sfx_*.ogg` | Orbitara Sound Design | Orbitara Audio Lab | Proprietary / All rights reserved | No |
| `res/drawable/avatar_*.webp` | Orbitara Visual Design | Orbitara Design Team | Proprietary / All rights reserved | No |
| `res/drawable-nodpi/celestial_toggle_*.png` | Orbitara UI Design | Orbitara Design Team | Proprietary / All rights reserved | No |

## Zodiac & Sky Engravings
- Files: `app/src/main/res/drawable-nodpi/engraving_<sign|constellation>.webp` (figure mask) and `engraving_<sign|constellation>_ink.webp` (ink mask)
- Source: Johannes Hevelius, *Firmamentum Sobiescianum sive Uranographia* (Gdańsk, 1690). Public domain.
- Scans: University of Tartu Library (DSpace repository, bitstreams r_xii_603_1 & r_xii_603_2) & Wikimedia Commons / U.S. Naval Observatory / Space Telescope Science Institute.
- Credit line in App: "Star-atlas engravings: Johannes Hevelius, Firmamentum Sobiescianum sive Uranographia (Gdańsk, 1690), public domain, via Wikimedia Commons / University of Tartu Library. Hevelius images courtesy of U.S. Naval Observatory and the Space Telescope Science Institute."
- Processing: extracted from lossless plate scans, cleaned, levels-adjusted, and rasterized to 1200px dual-polarity WebP alpha masks.

## Moon Imagery
- Files: `app/src/main/res/drawable/real_moon_hd.webp`
- Source: NASA's Scientific Visualization Studio (SVS 5587, Lunar Reconnaissance Orbiter / Ernie Wright).
- Credit line in App: "Moon imagery: NASA's Scientific Visualization Studio (public domain)."
- Processing: extracted from 5760x3240 high-resolution frame (moon.0059.tif), centered circular alpha feather mask, resized to 1024x1024 WebP.

## Night-Sky Video Loop
- Files: `app/src/main/res/raw/wellness_sky_loop.mp4`
- Source: European Southern Observatory (ESO), "Night sky over Paranal" (UHD BT Paranal 04).
- Author: Babak Tafreshi / ESO.
- Licence: Creative Commons Attribution 4.0 International (CC BY 4.0).
- Credit line in App: "Night sky over Paranal: ESO/B. Tafreshi (CC BY 4.0)" (shown on Orba).
- Processing: 10-second seamless loop, 720x1280 portrait crop, 1-second crossfade, muted H.264 profile high CRF 28.

## Paper Texture & Grain
- Files: `app/src/main/res/drawable-nodpi/paper_grain.webp`
- Source: ambientCG Paper 001 (CC0) / procedural Gaussian noise synthesis.
- Licence: CC0 1.0 Universal (Public Domain).

## Star Positions & Sky Charts
- Files: `app/src/main/res/raw/sky_charts.json`
- Source: d3-celestial by Olaf Frohn (github.com/ofrohn/d3-celestial).
- Licence: BSD-3-Clause.
- Catalogues: Yale Bright Star Catalogue (5th Revised Ed.) & Hipparcos Catalogue.


## Calculation globe
- Natural Earth 1:110m land coastline, public domain. Outer rings with at least 12 vertices are retained; coordinates rounded to 0.001 degrees.
- The globe uses orthographic projection, showing the visible hemisphere around the resolved birthplace. Geographic outlines are decorative; they do not supply birth coordinates or alter calculation results.

## Sound Sanctuary cover
- File: `res/drawable-nodpi/sanctuary_water.webp`
- Source: NASA Earth Observatory, “Ocean Revealed” — https://science.nasa.gov/earth/earth-observatory/ocean-revealed-81814/
- Original: https://assets.science.nasa.gov/content/dam/science/esd/eo/images/imagerecords/81000/81814/RedSea_am0_2013210_lrg.jpg
- NASA Earth Observatory / MODIS ocean surface image; public domain US government imagery. Source acknowledged in the listening guide.
- Processing: resized to 1100 pixels wide, WebP quality 86. No generated imagery or altered geographical content.
