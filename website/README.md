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

- **Forms.** Both forms post to the `waitlist` Cloud Function (`backend/functions/src/waitlist.js`). The beta form saves an email and phone type to `waitlist/`. The investor form saves a name and an email or phone to `partner_interest/`. Each address is stored once. Deploy it with the backend (`firebase deploy --only functions:waitlist`) before the site goes live, or both forms show "Something went wrong". On `localhost` the site posts to the Functions emulator instead (port 5001).
- **Allowed sites.** The function only accepts sign-ups from `myorbitara.app`, `www.myorbitara.app` and the Firebase Hosting domains. Add any other domain the site is served from to `ALLOWED_ORIGINS` in `waitlist.js`.
- **Email.** Investor and support links go to `support@myorbitara.app`. Make sure that mailbox exists.

## Deploy

Upload the whole folder to any static host (Cloudflare Pages, Netlify, Vercel or Firebase Hosting) and point `orbitara.app` at it.

## What's real on the page

- **Live planet positions.** They're calculated in the browser (`assets/astro.js`) from NASA JPL's "Approximate Positions of the Planets" orbital elements. The Moon uses the Meeus ch. 47 terms. Both were checked against PyEphem and agree to about 0.1°.
- **Moon phase and next full/new Moon.** Calculated the same way. The dates were checked against PyEphem to within a few minutes.
- **Your birth sky.** A birth date gives the Sun's sign and degree and the Moon's sign at noon UT that day, from the same formulas, then draws that sign's Hevelius plate with its Yale Bright Star Catalogue stars. It runs in the browser and the date is never sent. The email field under it posts to the same beta list as the Beta form.
- **The Today phone.** It is built from the real Moon sign and each sign's ruler's real position. It's labelled as a sample.
- **Skies.** They are the app's `EngravedSky`, ported:
  - Hevelius's 1690 plates;
  - real star positions (`sky_charts.json`, Yale Bright Star Catalogue);
  - the same alphas, trace timing and slow turn as in the app.
- **Brand.** The mark, wordmark (vector from `ic_splash_wordmark.xml`), fonts (Cormorant Garamond, DM Sans, Cinzel), colours and day/night switch are the app's own.
- **No prices.** Prices are never shown on the site.
