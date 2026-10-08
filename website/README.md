# orbitara.app

The Orbitara website. It's one page with no build step: plain HTML, CSS and JavaScript.

## Run it on your Mac

```bash
cd ~/Downloads/"Astrology 2"/website
python3 -m http.server 4321
```

Then open http://localhost:4321.

Use a local server rather than double-clicking `index.html`. Browsers block the engraving masks on `file://` pages.

## Before going live

- **Contact & Web3Forms.** Web3Forms API key is integrated for both investor inquiries and free beta access (`bead05c4-5355-4e96-a094-a5100b55fa29`).
- **Support email.** All inquiries and notifications route to `support@myorbitara.app`.

## Deploy

Upload the whole folder to any static host (Cloudflare Pages, Netlify, Vercel or Firebase Hosting) and point `orbitara.app` at it.

## What's real on the page

- **Live planet positions.** They're calculated in the browser (`assets/astro.js`) from NASA JPL's "Approximate Positions of the Planets" orbital elements. The Moon uses the Meeus ch. 47 terms. Both were checked against PyEphem and agree to about 0.1°.
- **Moon phase and next full/new Moon.** Calculated the same way. The dates were checked against PyEphem to within a few minutes.
- **The Today phone.** It is built from the real Moon sign and each sign's ruler's real position. It's labelled as a sample.
- **Skies.** They are the app's `EngravedSky`, ported:
  - Hevelius's 1690 plates;
  - real star positions (`sky_charts.json`, Yale Bright Star Catalogue);
  - the same alphas, trace timing and slow turn as in the app.
- **Brand.** The mark, wordmark (vector from `ic_splash_wordmark.xml`), fonts (Cormorant Garamond, DM Sans, Cinzel), colours and day/night switch are the app's own.
- **No prices.** Prices are never shown on the site.
