# Orbitara — Google Play screenshot campaign

Eight phone screenshots, 1440 × 2560 (9:16), opaque 24-bit PNG. Upload in this order.

| # | File | Label | Headline | Screen shown (current app, v1.8.0) | Theme |
|---|------|-------|----------|-------------------------------------|-------|
| 1 | `01_Orbitara_PlayStore_Hero.png` | Orbitara wordmark | Your sky, *read closely.* | Home: greeting + today's reading | ivory frame, light UI |
| 2 | `02_Orbitara_Natal.png` | Birth chart | Born under *this sky.* | Your birth chart: sidereal wheel | night frame, light UI |
| 3 | `03_Orbitara_Horoscope.png` | Today | Know the day *before it starts.* | Home › Read the full day: Lean into / Let go of, Love·Work·Money bars, One thing to do | ivory frame, dark UI |
| 4 | `04_Orbitara_Compatibility.png` | Compatibility | Two skies. *One story.* | Compatibility: Karl & Hen, trine result | rose-night frame, light UI |
| 5 | `05_Orbitara_Tarot.png` | Tarot | Pull a card. *Sit with it.* | Card of the Day | ivory frame, dark UI |
| 6 | `06_Orbitara_Wellness.png` | Orbitara Wellness | Breathe. *Then begin.* | Orba + Sound Sanctuary (528 Hz) | night frame, dark UI |
| 7 | `07_Orbitara_Ask.png` | Ask Orbitara | Ask what's on *your mind.* | Ask: "How can I stop spending money impulsively?" | ivory frame, dark UI |
| 8 | `08_Orbitara_DeepDive.png` | Explore | There's always *more sky.* | Explore: Love and connection, Readings, Orbitara Wellness | night frame, light UI |

## Brand story
Most astrology apps shout: purple nebulae, glowing crystals, promises of certainty. Orbitara is
quiet and exact. It looks like an engraved star atlas (parchment by day, obsidian by night, with
champagne gold for the moments that matter) and it talks like a perceptive friend who reads charts.
The gallery tells one small, true-to-life day: the reading flags an impulsive-spending evening
(Moon in Aries, the money house for a Pisces), the full day says *wait a day before any purchase
you didn't plan*, and later Karl asks Orbitara how to stop spending on impulse.

## Where every pixel comes from
- **Rendered from the current `main` code** (Robolectric native graphics, `app/src/test/.../storeshots`):
  Home, Today (full day), Birth chart, Compatibility, Tarot, Ask, Explore. The demo account is
  **Karl** (partner **Hen**) so no real name appears.
- **Your latest device screenshots** (`screenshots/` on main): Sound Sanctuary 528 Hz
  (`photo_6185813673427801018`) and Orba (`photo_6185813673427801017`). The phone status bar
  was cropped off and replaced by a clean one.
- Seeded content: the daily reading, the Ask answer and the partner are demo data in the
  backend's own format; everything else (chart, Moon, tarot text, UI) is computed by the app.

Re-capture: `./gradlew :app:testDebugUnitTest --tests '*storeshots*' -PstoreshotsOut=<dir>
-ProbolectricRepo=https://maven-central.storage-download.googleapis.com/maven2`, then
`python3 play_store/source/gen2.py && node play_store/source/render.js <out>` (fonts: Cormorant
Garamond and DM Sans, SIL OFL, from github.com/google/fonts).

## Play policy check
No ratings, rankings, "#1/Best/New", prices, CTAs or testimonials in the artwork. Taglines are
well under 20% of each image. One risk to decide on: the Sound Sanctuary screen shows the app's
own line "Can ease period cramps and body tension". That is a health claim, and Play can reject
listings that make unsupported health claims. The headline copy avoids it ("crampy evenings"
is a use case, not a treatment claim).
