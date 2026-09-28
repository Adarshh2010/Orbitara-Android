# Orbitara: visual asset sourcing (verified 24 Sep 2026)

Art direction is an editorial observatory: Hevelius engravings, ivory paper in light mode, deep night in dark mode, gold hairlines. Nothing on this list is AI-generated, stock nebula, glitter or neon.

## How the links were checked

- **Verified** means the page was fetched during this research and its licence or rights text was read on the page.
- **Indexed** means the URL appears in search results and on public-domain mirrors (PICRYL/GetArchive), but the host could not be fetched from the research sandbox. `commons.wikimedia.org`, `upload.wikimedia.org`, `wikipedia.org`, `ambientcg.com`, `loc.gov`, `e-rara.ch` and `archive.org` bulk files were blocked or cache-only there. Open each one in a browser before shipping; section 8 has a one-line API check.
- Licence key: **PD** = public domain, **PDM** = Public Domain Mark 1.0, **CC0**, **CC BY** (attribution required and must be shown in the app).

---

## 0. Licence risk in the engravings you use now

`github.com/mdoege/Hevelius-Stellarium` has **no LICENSE file** (verified). Its README says it is based on "the Hevelius sky culture by Mark Crossley". Crossley's write-up ([badlyhonedbytes, 2010](https://badlyhonedbytes.wordpress.com/2010/07/27/hevelius/), verified) says the images are **scans from STScI HubbleSOURCE / U.S. Naval Observatory**, plus lower-resolution scans from other places. HubbleSOURCE originally limited them to non-commercial use. In the [Stellarium forum thread](https://sourceforge.net/p/stellarium/discussion/278769/thread/cd32110e/) (verified), STScI later cleared reuse with this credit line:

> "Hevelius images courtesy of U.S. Naval Observatory and the Space Telescope Science Institute."

The 1690 engravings are public domain everywhere. Under US law (Bridgeman v. Corel) and current UK IPO guidance, faithful flat scans of them attract no new copyright. For a paid app, though, **either add that credit line to Settings → About → Image credits, or swap the images for the PD/PDM scans in section 1** (the better choice). The HubbleSOURCE site is gone: `hubblesource.stsci.edu` now redirects to science.nasa.gov (verified).

---

## 1. Hevelius, *Firmamentum Sobiescianum sive Uranographia* (Gdańsk, 1690)

### 1a. Complete atlas at high resolution (best master source)

| Title | Direct URL | Resolution / size | Licence | Attribution | Where it goes in the app | Status |
|---|---|---|---|---|---|---|
| University of Tartu Library: *Firmamentum Sobiescianum* **Vol. 3 (the 56 plates)** | https://dspace.ut.ee/bitstreams/1dcef0da-054f-4989-9688-5d479dc86679/download (record: https://dspace.ut.ee/handle/10062/47595) | PDF, **878.85 MB** (full-page plate scans; extract at 400 dpi for roughly 6000 px plates) | PD by age. The record gives no rights statement. | Optional: "Hevelius, 1690. Tartu University Library." | Master source for all 19 constellations. Crop each figure and alpha-mask it as in section 7. | Verified (record and bitstream URLs) |
| Tartu Vols 1–2 (text and catalogue) | .../bitstreams/8712a403-dfdc-4bc7-9c3c-d9cae0f89790/download (128 MB); .../6c977214-a9ad-45c4-96b8-75b4dad7f3e3/download (95 MB) | PDF | PD | none | Title page and frontispiece ornaments (Urania, instruments) for splash or about screens | Verified |
| ETH-Bibliothek e-rara: *Prodromus astronomiae* 1690, the full set incl. *Firmamentum* | https://www.e-rara.ch/zut/doi/10.3931/e-rara-456 | Per-page JPEG/IIIF, usually 3000–6000 px | e-rara PD works carry **PDM**. ETH Library says PDM data "can be reused without restriction" (verified on library.ethz.ch). | Courtesy credit requested: "ETH-Bibliothek Zürich, Rar …" | Alternative master source. IIIF lets you fetch a single plate at full size. | Indexed (robots.txt blocked the fetch) |

### 1b. Wikimedia Commons single-plate files (`Tavola` series)

Every file below is in [Category:Firmamentum Sobiescianum, sive uranographia](https://commons.wikimedia.org/wiki/Category:Firmamentum_Sobiescianum,_sive_uranographia). PICRYL mirrors mark them **PDM 1.0**. One mirrored example (Tavola FFF) is **4461 × 3607 px**, so the set is roughly 4000–4500 px wide.
Direct original file (a stable redirect to upload.wikimedia.org): `https://commons.wikimedia.org/wiki/Special:FilePath/<File name>`
File-name prefix: `Johannes Hevelius - Prodromus Astronomia - Volume III "Firmamentum Sobiescianum, sive uranographia" - `

| Constellation | Commons file (suffix after the prefix, or a full name) | Mirror that confirms PD | Where it goes in the app |
|---|---|---|---|
| Taurus | `Tavola CC - Taurus.jpg` | [PICRYL](https://picryl.com/media/johannes-hevelius-prodromus-astronomia-volume-iii-firmamentum-sobiescianum-ef9966) | Sign hero (Taurus), 1440 px WebP with alpha |
| Gemini | `Tavola DD - Gemini.jpg`; also `Gemini Hevelius.jpg` | [PICRYL](https://picryl.com/media/johannes-hevelius-prodromus-astronomia-volume-iii-firmamentum-sobiescianum-c0592c) | Sign hero |
| Cancer | `Tavola EE - Cancer.jpg`; also `Cancer Hevelius.jpg` | [PICRYL](https://picryl.com/media/johannes-hevelius-prodromus-astronomia-volume-iii-firmamentum-sobiescianum-9f0d8c) | Sign hero |
| Leo | `Tavola FF - Leo.jpg`; also `Leo Hevelius2.jpg` | [PICRYL](https://picryl.com/media/johannes-hevelius-prodromus-astronomia-volume-iii-firmamentum-sobiescianum-992864) | Sign hero |
| Virgo | `Tavola GG - Virgo.jpg`; also `Virgo Hevelius.jpg` | [GetArchive](https://jenikirbyhistory.getarchive.net/media/virgo-hevelius-f32f79) | Sign hero |
| Libra | `Libra Hevelius.jpg` ([Commons page](https://commons.wikimedia.org/wiki/File:Libra_Hevelius.jpg)); the Tavola is probably HH | [GetArchive](https://jenikirbyhistory.getarchive.net/media/libra-hevelius-664a75) | Sign hero |
| Scorpius | `Tavola II - Scorpius.jpg`; also `Scorpio Hevelius.jpg` | [PICRYL](https://picryl.com/media/johannes-hevelius-prodromus-astronomia-volume-iii-firmamentum-sobiescianum-893599) | Sign hero |
| Sagittarius | `Sagittarius Hevelius2.jpg` ([Commons page](https://commons.wikimedia.org/wiki/File:Sagittarius_Hevelius2.jpg)); the Tavola is probably KK | [GetArchive](https://jenikirbyhistory.getarchive.net/media/sagittarius-hevelius2-0cffd2) | Sign hero |
| Capricornus | `Tavola LL - Capricornus.jpg`; also `Capricorn Hevelius.jpg` | [GetArchive](https://timelessmoon.getarchive.net/amp/media/johannes-hevelius-prodromus-astronomia-volume-iii-firmamentum-sobiescianum-76d383) | Sign hero |
| Aquarius | `Tavola MM - Aquarius.jpg` | [PICRYL](https://picryl.com/media/johannes-hevelius-prodromus-astronomia-volume-iii-firmamentum-sobiescianum-e0d6d0) | Sign hero |
| Pisces | `Tavola NN - Pisces.jpg` | [PICRYL](https://picryl.com/media/johannes-hevelius-prodromus-astronomia-volume-iii-firmamentum-sobiescianum-c5842f) | Sign hero |
| Aries | Not confirmed in the index; the Tavola letter comes just before CC (Taurus). Find it with the category API in section 8. | none yet | Sign hero |
| Orion | `Tavola QQ - Orion.jpg`; also `Johannes Hevelius - Prodromus Astronomia, volume III - Firmamentum Sobiescianum, sive Uranographia, table QQ - Orion, 1690.jpg` and `Johannes Hevelius - Uranographia (1687) - Orion.jpg` | [PICRYL](https://picryl.com/media/johannes-hevelius-prodromus-astronomia-volume-iii-firmamentum-sobiescianum-d5d8c6) | Onboarding or Home dark backdrop, 1440 px WebP with alpha |
| Cassiopeia | `Tavola N - Cassiopeia.jpg` | [PICRYL](https://picryl.com/media/johannes-hevelius-prodromus-astronomia-volume-iii-firmamentum-sobiescianum-3604b7) | Section divider or empty state |
| Argo Navis | `Tavola EEE - Argo Navis.jpg`; also `Argo Navis Hevelius.jpg` | [PICRYL](https://picryl.com/media/johannes-hevelius-prodromus-astronomia-volume-iii-firmamentum-sobiescianum-6ad496) | Wide banner (journey or compatibility), 1800 px wide |
| Lyra | `Johannes Hevelius - Lyra.jpg` ([Commons page](https://commons.wikimedia.org/wiki/File:Johannes_Hevelius_-_Lyra.jpg)) | Commons (indexed) | Small ornament (audio or meditation) |
| Pegasus | `Johannes Hevelius - Pegasus.jpg` ([Commons page](https://commons.wikimedia.org/wiki/File:Johannes_Hevelius_-_Pegasus.jpg)) | Commons (indexed) | Onboarding illustration |
| Draco | `Draco Hevelius.jpg` ([Commons page](https://commons.wikimedia.org/wiki/File:Draco_Hevelius.jpg)) | Commons (indexed) | Paywall or premium backdrop, very low opacity |
| Cygnus | Not confirmed as a single file. Crop it from the Tartu Vol. 3 PDF or find it with the category API. | none yet | Onboarding or loading state |

Licence for every Commons Hevelius file: **PD (PDM 1.0)**. No attribution is legally required. A courtesy credit is good practice: "Johannes Hevelius, *Uranographia* (1690), public domain, via Wikimedia Commons."
Avoid: [Category:Uranographia (colored)](https://commons.wikimedia.org/wiki/Category:Uranographia_(colored)) (modern colouring, off-brand), the WallHapp catalogue (claims its own rights), and Alamy or Getty copies (paid).

---

## 2. Other public-domain celestial atlases that match the style

| Title | Direct URL | Resolution / size | Licence | Attribution | Where it goes in the app | Status |
|---|---|---|---|---|---|---|
| **Doppelmayr, *Atlas Coelestis* (1742), Rijksmuseum album** | https://www.rijksmuseum.nl/en/collection/RP-P-AO-29-5 | "Download image" on the page. Rijksmuseum downloads are usually around 4000–6000 px. | **PDM 1.0** (verified) | Optional: "Rijksmuseum, Amsterdam" | Planisphere and orbit diagrams for Learn / Transits explainer headers | Verified |
| Doppelmayr, *Atlas Coelestis* (1742), UB Freiburg | http://dl.ub.uni-freiburg.de/diglit/doppelmayr1742 | Full PDF about 41 MB, plus per-page zoom | **PDM 1.0** (verified) | Optional: "UB Freiburg" | Hemisphere plates as the "Sky tonight" backdrop | Verified |
| Doppelmayr, *Atlas Coelestis* (1742), Internet Archive | https://archive.org/details/johann-gabriel-doppelmayr-atlas-coelestis-1742 | JPEG set, PDF 97.9 MB, item 304.5 MB | PD by age; no rights statement (verified) | none | Backup source | Verified |
| Avoid: `archive.org/details/dr_*` Doppelmayr items | e.g. https://archive.org/details/dr_hemisphaerium-coeli-boreale-12129022 | n/a | The `dr_` prefix marks **David Rumsey** mirrors, normally CC BY-NC-SA, so **not for commercial use** | n/a | Do not use | Indexed |
| **Bayer, *Uranometria* (1603), ETH e-rara** | https://www.e-rara.ch/zut/doi/10.3931/e-rara-309 | Per-page IIIF, high resolution | **PDM** (ETH open-data policy) | Courtesy: "ETH-Bibliothek Zürich" | Alternative sign plates (Bayer's figures are drawn from inside the sphere, so they face the other way from Hevelius's). Use for the "Learn" section. | Indexed (robots blocked) |
| Bayer, *Uranometria* (1603), Internet Archive (ETH copy) | https://archive.org/details/uranometria-omnium-asterismorum-continens-schemata | PDF / JPEG set | PD by age | none | Backup | Verified |
| **Flamsteed, *Atlas Coelestis* (1729)**, Commons | https://commons.wikimedia.org/wiki/Category:Atlas_Coelestis_by_John_Flamsteed_(1729), e.g. `Atlas Coelestis by John Flamsteed (1729) 024.jpg` | Commons originals, typically 3000–6000 px | PD | Courtesy only | Fine-line star-chart textures behind cards (low-opacity gold) | Indexed |
| Flamsteed, *Atlas Coelestis* (1729), Internet Archive (Wellesley College copy) | https://archive.org/details/atlascoelestis00flam | JP2 set, 204.7 MB | PD by age | Optional: "Wellesley College Library" | Backup | Verified |
| Flamsteed (1795 Fortin edition), Public Domain Review | https://publicdomainreview.org/collection/the-celestial-atlas-of-flamsteed-1795/ | Links out to the source scans | PD | none | Smaller, cleaner figures: good for widgets | Indexed |
| ***Urania's Mirror* (c. 1824), Library of Congress** | https://www.loc.gov/item/2013645050/ (set); single cards e.g. https://loc.gov/pictures/item/2011645258/ (Cancer), https://www.loc.gov/pictures/item/2002695394/ (Draco & Ursa Minor), https://www.loc.gov/pictures/item/2002695500/ (Auriga), https://loc.gov/pictures/item/2002695502/ (Ursa Major) | LoC offers TIFF (often 5000+ px) and JPEG | LoC P&P: "No known restrictions on publication" | Courtesy: "Library of Congress, Prints & Photographs Division" | Hand-coloured cards: premium "collectible sign card" shareables. Desaturate them to fit the palette. | Indexed (loc.gov returned 403 to the fetcher) |
| *Urania's Mirror*, Public Domain Image Archive (LoC scans) | e.g. Capricorn: https://pdimagearchive.org/images/2d1e72bf-98aa-4bae-b796-23f9ebbf6308/ → https://images.pdimagearchive.org/collections/uranias-mirror-or-a-view-of-the-heavens/dec2019-14.jpg | 1200 × 830 preview (higher resolution at LoC) | "Public Domain Worldwide", "No known restrictions" (verified) | none | Quick previews and mood boards | Verified |
| Avoid for commercial use: BnF Gallica (e.g. Scheiner's *Rosa Ursina*) | https://gallica.bnf.fr/ark:/12148/btv1b2600028c.item | n/a | Free for non-commercial use only; commercial use needs a BnF licence or fee | n/a | Do not use | Indexed |

---

## 3. Real Moon imagery (NASA SVS, public domain)

SVS policy (verified at https://svs.gsfc.nasa.gov/help/): *"All of our content is in the public domain (unless otherwise noted) … free to download, use, and redistribute for whatever purposes you see fit."* Licensed music is the exception, so use the **plain** versions, which have no audio. Credit: **"NASA's Scientific Visualization Studio."** The credit is requested but not legally required. Do not use the NASA logo.

| Title | Direct URL | Resolution / size | Licence | Attribution | Where it goes in the app | Status |
|---|---|---|---|---|---|---|
| **Moon Phase and Libration, 2026** (SVS 5587), page | https://svs.gsfc.nasa.gov/5587/ | 8,760 hourly frames (one per hour of 2026) | PD | "NASA's Scientific Visualization Studio" (visualiser: Ernie Wright, USRA) | Moon-phase element: pick the frame for the current UTC hour | Verified |
| 730 × 730 plain moon frames (ideal size for the app) | `https://svs.gsfc.nasa.gov/vis/a000000/a005500/a005587/frames/730x730_1x1_30p/moon.NNNN.jpg`, where **NNNN = hours since 1 Jan 2026 00:00 UT + 1**. Tested: `moon.0001.jpg` and `moon.0059.jpg` exist. | 730 × 730 JPEG, about 50–100 KB each | PD | as above | Bundle 30 frames (one per lunar day) or fetch at runtime. 512 px WebP on a transparent circle. | Verified (exists; a missing file returns 404) |
| **Single high-res full moon** (3 Jan 2026 10:00 UT, 99.86 % illuminated per `mooninfo_2026.json`) | https://svs.gsfc.nasa.gov/vis/a000000/a005500/a005587/frames/5760x3240_16x9_30p/plain/moon.0059.tif | 5760 × 3240 TIFF, with the moon about 2000 px across in the middle | PD | as above | Hero moon (Moon tab), cropped to about 1800 px, WebP | Verified (the file exists) |
| Phase metadata | https://svs.gsfc.nasa.gov/vis/a000000/a005500/a005587/mooninfo_2026.json | JSON, hourly: phase %, age, diameter, distance, position angle | PD | none | Choose the right frame, rotate by `posangle`, show "91 % waxing gibbous" | Verified |
| Plain 4K animation (no music) | `https://svs.gsfc.nasa.gov/vis/a000000/a005500/a005587/phases_2026_plain_2160p30.mp4` (the page lists 300.5 MB); 1080p is `phases_2026_plain_1080p30.mp4` (92.2 MB) | 3840 × 2160 / 1920 × 1080 | PD | as above | Scrub through a few seconds for a phase-transition animation (optional) | Verified (page listing) |
| 2025 edition (SVS 5415) for comparison | https://svs.gsfc.nasa.gov/5415 | 5760 × 3240 frames | PD | as above | none | Verified |
| **CGI Moon Kit: colour map 2 K** | https://svs.gsfc.nasa.gov/vis/a000000/a004700/a004720/lroc_color_2k.jpg | 2048 × 1024, 447 KB | PD | "NASA's Scientific Visualization Studio" | Texture for a rotating 3D / shader moon | Verified |
| CGI Moon Kit: 16-bit sRGB 4K / 8K / 16K | `.../a004720/lroc_color_16bit_srgb_4k.tif` (4096 × 2048, 59 MB); `_8k.tif` (8192 × 4096, 232 MB); `_16k.tif` (16384 × 8192, 909 MB) | see left | PD | as above | Master for a custom moon render | Verified |
| CGI Moon Kit: 2019 poles version | `.../a004720/lroc_color_poles_4k.tif` (4096 × 2048, 12.5 MB); `_8k.tif` (48.3 MB); `lroc_color_poles_1k.jpg` (1024 × 512, 136 KB) | see left | PD | as above | Lighter 8-bit alternative | Verified |
| CGI Moon Kit: elevation | `.../a004720/ldem_64.tif` (23040 × 11520, 1012 MB); 4 and 16 ppd versions on the page | see left | PD | as above | Normal map for engraved-look shading | Verified |
| Kit page | https://svs.gsfc.nasa.gov/4720 | none | PD | none | none | Verified |

---

## 4. Paper texture and film grain

| Title | Direct URL | Resolution / size | Licence | Attribution | Where it goes in the app | Status |
|---|---|---|---|---|---|---|
| **ambientCG Paper 001** (white paper, also on cc0-textures.com) | https://download.cc0-textures.com/cc0t/Paper001_4K-JPG.zip (page https://cc0-textures.com/t/cc0t-paper-001); original https://ambientcg.com/view?id=Paper001 | 4K JPG set | **CC0.** ambientCG licence page (verified): "You can copy, modify, distribute … even for commercial purposes, all without asking permission." | None (credit optional) | Light-mode background: take the Color map, tint it to ivory (#F4EEDF), make a 1024 px seamless tile, WebP q80, 6–10 % multiply | Verified (cc0-textures page and ambientCG licence) |
| ambientCG Paper 003 / 005 / 006 | https://ambientcg.com/view?id=Paper003, `?id=Paper005`, `?id=Paper006`. Download pattern: `https://ambientcg.com/get?file=Paper006_2K-JPG.zip` | 1K–8K | CC0 | none | Try these alternatives for more fibre or tooth | Indexed (ambientcg.com timed out) |
| **Rawpixel "Natural beige paper background"** | https://www.rawpixel.com/image/5906899/photo-image-background-paper-texture | 2950 × 2094 px (HD) | **CC0**: "Free for Personal and Business use" (verified) | none | Ivory paper for card surfaces (warm, not stained) | Verified (a free rawpixel login may be needed for HD) |
| Rawpixel "Free white paper image" | https://www.rawpixel.com/image/5904240/photo-image-background-paper-texture | 4750 × 6865 px (HD) | **CC0** (verified) | none | Full-bleed onboarding paper (tall format suits phones) | Verified |
| Rawpixel "Free blank old paper image" | https://www.rawpixel.com/image/5914719/image-paper-texture-public-domain | 3000 × 2005 px | **CC0** (verified) | none | Aged edge vignette for share cards only (too stained for the main background) | Verified |
| **Film grain: generate it yourself (recommended)** | No download. The ImageMagick recipe is in section 7. | 512 × 512 tile, about 40 KB | You own it | none | Global overlay on dark mode, 3–5 % opacity, screen blend | n/a |
| Avoid: "free" film-grain packs (HolyGrain, Motion Array, Gumroad, Behance) | e.g. https://www.holygrain.com/free-film-grain-download/ | n/a | No clear licence for bundling in an app (verified: HolyGrain states none) | n/a | Do not bundle | Verified |

---

## 5. Ambient night-sky video loops

ESO licence (verified at https://www.eso.org/public/copyright/): **CC BY 4.0, commercial use allowed**. The credit must be "clear and readable", "not hidden or disassociated from the image", and linked when shown online. There are two exceptions: the **ESO logo** may not be used, and footage with **identifiable people** may not be used commercially. CC BY therefore means an **on-screen credit is mandatory**. Put it in Settings → Credits and in a small caption on any screen where the video plays.

| Title | Direct URL | Resolution / size | Licence | Attribution (exact) | Where it goes in the app | Status |
|---|---|---|---|---|---|---|
| **Night sky beauty over Paranal** (21 s, Magellanic Clouds, UHD expedition) | 4K H.265: https://cdn.eso.org/videos/ultra_hd_h265/uhd_bt_paranal_04.mkv (**13.0 MB**); 1080p: https://cdn.eso.org/videos/hd_1080p25_screen/uhd_bt_paranal_04.mp4 (54.9 MB); 4K H.264: https://cdn.eso.org/videos/ultra_hd/uhd_bt_paranal_04.mp4 (130.4 MB); page https://www.eso.org/public/videos/uhd_bt_paranal_04/ | 3840 × 2160 / 1920 × 1080 | **CC BY 4.0** | "ESO/B. Tafreshi" | Dark-mode Home backdrop: crop the sky only, 720 × 1280, 8–12 s loop, about 1.5 MB | Verified |
| **Star trails at Paranal** (33 s) | 1080p: https://cdn.eso.org/videos/hd_1080p25_screen/paranal_timelapse_rw4.mp4 (81.0 MB); HD: https://cdn.eso.org/videos/hd_and_apple/paranal_timelapse_rw4.m4v (21.4 MB); page https://www.eso.org/public/videos/paranal_timelapse_rw4/ | 1920 × 1080 | **CC BY 4.0** | "R. Wesson/ESO" | Streak or "keep going" screen: slow arcs behind the flame, 10 % opacity | Verified |
| Star trails over the Paranal Residencia (32 s) | page https://www.eso.org/public/videos/paranal_timelapse_rw5/ (Full HD 77.3 MB; HD 16.7 MB; the CDN pattern matches the one above, `.../hd_1080p25_screen/paranal_timelapse_rw5.mp4`) | 1920 × 1080 | **CC BY 4.0** | "R. Wesson/ESO" | Alternative. Crop out the building. | Verified (page) |
| A whole night on Paranal / Night falling on Paranal | https://www.eso.org/public/videos/p12paranal/, https://www.eso.org/public/videos/vltdistviewtimelapse/ | page | CC BY 4.0 | per page | Dusk transition for the light-to-dark theme switch | Indexed |
| **PD alternative: NASA Deep Star Maps 2020** (still image; animate a slow pan in code) | https://svs.gsfc.nasa.gov/4851; files `https://svs.gsfc.nasa.gov/vis/a000000/a004800/a004851/starmap_2020_4k.exr` (4096 × 2048, 34.3 MB), `hiptyc_2020_4k.exr` (bright stars only, 20.3 MB), `milkyway_2020_4k.exr` (34.7 MB) | EXR, 4K–64K | NASA part PD, but it includes **Gaia DR2 data** | "NASA/Goddard Space Flight Center Scientific Visualization Studio. Gaia DR2: ESA/Gaia/DPAC" (credit as given on the page; treat it as required) | Real star field for the dark-mode backdrop without ESO's credit obligation: tone-map it, crop about 2000 × 1000 of the sky, and pan it at 0.5 px/s | Verified |
| Avoid: ISS time-lapses (eol.jsc.nasa.gov) | https://eol.jsc.nasa.gov/BeyondThePhotography/CrewEarthObservationsVideos/ | none | PD | none | Earth limb, city lights and ISS hardware are all off-brand | Verified |

---

## 6. Engraved sun and flame (inspiration for the streak flame)

| Title | Direct URL | Resolution / size | Licence | Attribution | Where it goes in the app | Status |
|---|---|---|---|---|---|---|
| **Kircher, *Mundus subterraneus* (1665): 64 plates incl. the engraved Sun ("Corpus Solare") and the fire-channel plate "Systema ideale pyrophylaciorum"** | https://digital.sciencehistory.org/works/48i3cct (ZIP of full-res JPGs and a per-image "Download" menu) | Up to **9008 × 7308 px** (19.4 MB JPG / 188 MB TIFF) | **PDM 1.0** (verified) | Courtesy: "Science History Institute" | Reference for the streak flame: trace the hatched flame tongues of the Sun plate as a vector. Also a Sun-sign ornament. | Verified |
| Same Sun plate on Commons | https://en.wikipedia.org/wiki/File:Kircher_Mundus_Subterraneus_illustration_of_the_Sun.jpg | Commons original | PD | none | Quick reference | Indexed |
| Kircher, *Mundus subterraneus*, Internet Archive | https://archive.org/details/athanasiikircher12kirc | JP2 / PDF | PD by age | none | Backup | Indexed |
| Rijksmuseum print collection (search "zon", "vuur", "embleem") | https://www.rijksmuseum.nl/en/collection | Usually 4000+ px | PDM or CC0 per object (check each object page) | none | 17th-century emblem flames (burning heart, lamp) as streak-milestone badges | Collection verified (licence confirmed on RP-P-AO-29-5) |
| Hevelius's own Sun | In the Tartu PDFs above (*Prodromus* Vol. 1–2 title vignettes) | from the PDF | PD | none | Keeps a single visual source | Verified (PDFs) |

---

## 7. How to process

Tools: ImageMagick 7 (`magick`), `cwebp` / `libwebp`, `ffmpeg`, `pdfimages` (poppler) and `oiiotool` (OpenImageIO, for EXR).

### 7.1 Engraving → transparent line-art (same method as the current engravings)
```bash
# 0) From the Tartu PDF, extract the embedded page images losslessly
pdfimages -j -p Firmamentum_vol3.pdf plates/     # native scan resolution

# 1) Crop the figure and convert to 16-bit greyscale
magick in.jpg -crop WxH+X+Y +repage -colorspace Gray -depth 16 g.tif

# 2) Flatten the paper: divide by a heavy blur to remove foxing and tone
magick g.tif \( +clone -blur 0x40 \) -compose Divide_Src -composite flat.tif

# 3) Levels: paper to pure white, ink to black (tune 55%/88% per plate)
magick flat.tif -level 55%,88% -gamma 0.9 lv.tif

# 4) Ink becomes alpha: negate the greyscale to get a mask, then colour with the theme ink
magick lv.tif -negate -blur 0x0.4 mask.png       # soft 1 px anti-alias
magick -size $(magick identify -format %wx%h mask.png) xc:'#2B2118' \
       mask.png -alpha off -compose CopyOpacity -composite ink_light.png   # light-mode sepia ink
magick -size $(magick identify -format %wx%h mask.png) xc:'#C9A96A' \
       mask.png -alpha off -compose CopyOpacity -composite ink_dark.png    # dark-mode gold ink

# 5) Clean speckles (optional): remove isolated specks smaller than 3 px
magick mask.png -morphology Open Disk:1 mask_clean.png

# 6) Export sizes as WebP with alpha
for w in 480 960 1440; do
  magick ink_dark.png -resize ${w}x -strip png:- | cwebp -q 82 -alpha_q 90 -m 6 -o hero_${w}.webp -- -
done
```
Better still, **ship only the mask** (single-channel `ALPHA_8`, WebP lossless) and tint it at runtime with `ColorFilter` / Compose `tint`. One file then serves both themes.

Hevelius drew the sky as seen from outside the celestial globe, so the figures are mirrored compared with the real sky. If you overlay real star positions, flip with `-flop`. Bayer and Doppelmayr are drawn from inside, so they need no flip.

### 7.2 Target sizes (Android density buckets)
| Use | Master | Ship |
|---|---|---|
| Sign hero / Home backdrop | 2880 px long edge | 1440 px (xxhdpi) plus 960 px; WebP q82 with alpha, aim ≤ 180 KB |
| Card ornament / divider | 1200 px | 480 px, ≤ 40 KB |
| Moon phase | 730 px SVS frame | 512 px circle, WebP q85; cut out with a circular alpha and 1 px feather |
| Hero full moon | 5760 × 3240 TIFF | 1800 px square crop, WebP q85, about 250 KB |
| Paper tile | 4K texture | 1024 × 1024 seamless tile, WebP q80, ≤ 120 KB |
| Grain tile | generated | 512 × 512 greyscale, WebP lossless, ≤ 60 KB |

### 7.3 Paper (light mode)
```bash
magick Paper001_4K_Color.jpg -colorspace Gray -resize 2048x2048^ -gravity center -extent 2048x2048 \
  -level 30%,100% +level-colors '#E9DFC8','#F6F1E4' -resize 1024x1024 paper.png
# Make it seamless: offset by half, check the seams, patch them
magick paper.png -roll +512+512 paper_roll.png
cwebp -q 80 paper.png -o paper_ivory.webp
```
Use it as a repeating `ImageShader`, or a full-bleed image at 100 % under the ivory surface colour, multiplied at 6–10 %.

### 7.4 Film grain (generated, fully owned)
```bash
magick -size 512x512 xc:gray50 -seed 7 +noise Gaussian -attenuate 0.6 \
  -colorspace Gray -blur 0x0.35 -level 35%,65% -virtual-pixel tile grain.png
cwebp -lossless grain.png -o grain.webp
```
Overlay it on the dark theme at 3–5 % (Screen) and on the light theme at 2–3 % (Multiply). Offset the tile by a random (x, y) every 80–120 ms for a living grain, or leave it static to save battery.

### 7.5 Ambient video (ESO) to a small loop
```bash
ffmpeg -ss 2 -t 10 -i uhd_bt_paranal_04.mkv \
  -vf "crop=ih*9/16:ih:(iw-ih*9/16)/2:0,scale=720:1280,eq=brightness=-0.15:saturation=0.6,format=yuv420p" \
  -an -c:v libx264 -profile:v high -crf 28 -preset slow -movflags +faststart home_sky.mp4
# Seamless loop: make a crossfade copy and join it to the start
ffmpeg -i home_sky.mp4 -filter_complex "[0]split[a][b];[b]trim=0:1,setpts=PTS-STARTPTS[s];[a][s]xfade=transition=fade:duration=1:offset=9" -an home_sky_loop.mp4
```
Aim for 1–2 MB, no audio. Play at 15–25 % opacity under the night gradient. Pause when the screen is not visible or battery saver is on, and respect "remove animations" (show a still frame instead).

### 7.6 NASA star map (PD backdrop, no CC BY needed except the Gaia credit)
```bash
oiiotool hiptyc_2020_4k.exr --colorconvert linear sRGB --mulc 2.0 --ch R,G,B -o stars_4k.tif
magick stars_4k.tif -crop 2000x1000+1100+400 -colorspace Gray -level 3%,60% -resize 1440x stars_dark.png
cwebp -q 80 stars_dark.png -o stars_dark.webp
```

### 7.7 Moon frame at runtime
`frame = floor((utcNow − 2026-01-01T00:00Z) / 1 h) + 1` → `moon.%04d.jpg`. Rotate by `posangle` from `mooninfo_2026.json` only if you want a north-up display; the frames are already correct for a Northern Hemisphere view. Southern-hemisphere users (AU) should flip 180°, or use SVS 5588 "South Up". For offline use, bundle 30 frames and choose the nearest by `age`. Download the 2027 edition when SVS publishes it, usually around November.

---

## 8. Verify Commons files and resolution (run from your own machine)
```bash
# Every file in the category, with pixel size and direct URL
curl -s "https://commons.wikimedia.org/w/api.php?action=query&generator=categorymembers&gcmtitle=Category:Firmamentum_Sobiescianum,_sive_uranographia&gcmtype=file&gcmlimit=500&prop=imageinfo&iiprop=url|size|extmetadata&iiextmetadatafilter=LicenseShortName&format=json" \
 | jq -r '.query.pages[] | [.title, .imageinfo[0].width, .imageinfo[0].height, .imageinfo[0].extmetadata.LicenseShortName.value, .imageinfo[0].url] | @tsv' | sort
```
Keep only files ≥ 2000 px wide whose `LicenseShortName` is "Public domain" or PDM. The same call on `Category:Atlas_Coelestis_by_John_Flamsteed_(1729)` and `Category:Uranometria` covers section 2.

---

## 9. Credits screen text (paste into Settings → About → Image credits)
```
Star-atlas engravings: Johannes Hevelius, Firmamentum Sobiescianum sive Uranographia (Gdańsk, 1690), public domain.
[If you keep the current Stellarium set:] Hevelius images courtesy of U.S. Naval Observatory and the Space Telescope Science Institute.
Moon imagery: NASA's Scientific Visualization Studio (public domain).
Star map: NASA/Goddard Space Flight Center Scientific Visualization Studio. Gaia DR2: ESA/Gaia/DPAC.
Night-sky video: ESO/B. Tafreshi; R. Wesson/ESO. Licensed under CC BY 4.0 (creativecommons.org/licenses/by/4.0).
Additional plates: Rijksmuseum, Amsterdam; Science History Institute; ETH-Bibliothek Zürich; Library of Congress (all public domain).
Paper texture: ambientCG / rawpixel (CC0).
```
