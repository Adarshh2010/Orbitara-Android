# Antigravity: build, test, deploy (Ask v3 + store prices + paywall + app polish)

Claude made every code change. They are uncommitted in the working tree (plus 3 new fonts in
app/src/main/res/font/). Your job: build, fix ONLY compile errors (smallest possible edit, no
redesign, no copy changes), test on a device, commit, deploy. Read ANTIGRAVITY_ASK_V3.md too.

## 1. Build
1. `./gradlew :app:compileDebugKotlin` — fix only compile errors. Unused-import warnings are fine.
2. `./gradlew :app:testDebugUnitTest`
3. `cd backend/functions && npm test` → must be 222/222.

## 2. Check on a real phone (install from the Play internal testing track, signed in as a
##    license tester — Play only returns prices to builds Play knows about)
- Paywall: Yearly, Monthly, Weekly always visible with real ₹ prices from Play, "Best value"
  on Yearly, Restore top-right, button reads "Continue · <price>/year".
- Question packs, Birth chart PDF, Compatibility report, Your 2027, extra person change:
  each shows its real Play price.
- Buy Pro with a test card → the app becomes Pro (Pro member badge in Ask, 15 a day).
- Profile: grouped lists (You / Readings / Plan / Settings / Log out), small links at the bottom.
- Sound Sanctuary: works in light and dark theme, simple list of tones, play/pause/timer work.
- Onboarding from a fresh install in BOTH themes: no dark bands, no bouncing, no fake Moon/Rising
  if birthplace lookup fails.
- Home moon calendar: dates are real (compare the next full moon with any calendar).
- Logcat tag BillingManager shows "store inapp: asked=... got=..." and "store subs: ..."
  listing every product. If any product is missing there, its ID in Play Console does not match:
  orbitara_pro_weekly, orbitara_pro_monthly, orbitara_pro_annual, orbitara_questions_4_, orbitara_questions_12, orbitara_questions_20, orbitara_questions_40,
  orbitara_natal_chart_lifetime, orbitara_compatibility_report, orbitara_forecast_2027,
  orbitara_partner_change.

## 3. Commit (never commit local.properties or keys; delete .sync/ and .askv3/ first)
`git add -A && git commit -m "Ask v3, store prices, new paywall, app polish"`

## 4. Deploy backend
`cd backend && firebase deploy --only hosting,functions`
If asked to delete `dailyCreditRenewal`, answer YES.

## 5. Release
Bump versionCode/versionName, build the AAB as before, upload to Play.
