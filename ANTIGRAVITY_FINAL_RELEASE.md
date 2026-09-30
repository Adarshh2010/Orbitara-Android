# Antigravity: FINAL production release (build, test, deploy, AAB)

Claude has made every code change. They are uncommitted in the working tree (plus 3 new fonts in
app/src/main/res/font/: dmsans_medium.ttf, dmsans_semibold.ttf, dmsans_bold.ttf).
Your job: build, test, deploy, release. Fix ONLY compile errors with the smallest possible edit.
Do not redesign, rewrite copy, rename product IDs or change prices.
Never commit or print local.properties, keystore passwords or API keys.

## 0. Before you start
- `git status` should show ~80 modified files plus the 3 fonts. Delete the `.sync/` and `.askv3/` folders.
- Store products (already set up in Play Console + RevenueCat; do not change them):
  - Subscriptions:
    - orbitara_pro_weekly:weekly
    - orbitara_pro_monthly:monthly
    - orbitara_pro_annual:yearly
  - Question packs:
    - orbitara_questions_4_ (note the trailing underscore)
    - orbitara_questions_12
    - orbitara_questions_20
    - orbitara_questions_40
  - One-time products:
    - orbitara_natal_chart_lifetime
    - orbitara_compatibility_report
    - orbitara_forecast_2027
    - orbitara_partner_change
  - RevenueCat entitlement "pro" is attached to the 3 subscriptions.
  - RevenueCat offering "default" has Weekly, Monthly and Yearly packages.

## 1. Build and unit tests
1. `./gradlew clean :app:compileDebugKotlin`. Fix compile errors only; unused-import warnings are fine.
2. `./gradlew :app:testDebugUnitTest`: all green.
3. `cd backend/functions && npm ci && npm test`: must be 222/222.
4. `./gradlew :app:lintRelease`: fix only fatal/error-level issues.

## 2. Deploy backend FIRST (the new app needs it)
`cd backend && firebase deploy --only hosting,functions`
- If Firebase asks to delete the old function `dailyCreditRenewal`, answer YES.
- After deploy, check that the `/account-state` response contains `proDaily` for a Pro account.
- Check that `/question-packs` lists orbitara_questions_4_.

## 3. Release build
1. Bump versionCode by 1 and versionName to 2.0.0 in app/build.gradle.kts.
2. `./gradlew :app:bundleRelease` with the existing upload keystore (same signing as before).
3. Keep the R8/proguard settings from v1.9.4 (the launch-crash fix). Also keep RevenueCat,
   kotlinx.serialization and Firebase classes; the existing keep rules already cover them.
4. Install the release build on a real phone:
   `bundletool build-apks --connected-device`, or upload it to Internal testing and install from Play.
   It must open without crashing.

## 4. Upload to Internal testing and test on a real phone
Use a Google account listed under Play Console > Settings > License testing.
Install from the Play internal testing link; prices only load for Play-installed builds.

Test every item, in BOTH light and dark theme:
- **Onboarding** (fresh install):
  - smooth, no bouncing, no dark bands in light mode
  - birth date/time/place work; a year before 1950 can be picked
  - the chart reveal shows real signs
- **Home:**
  - today's reading loads
  - moon calendar dates are real
  - no dark patches in light mode
- **Ask:**
  - the answer comes as ONE card: bold first line, readable text, a "When" timeline with real
    dates, and a "Your move" checklist (tick circles work)
  - "Ask next" cards have tags (Next step, Timing, What if, About you)
  - Free user: "N questions left" pill; Deep Reading opens the paywall
  - Pro user: "Pro member" badge with a check, "N of 15 questions left today", and the count
    goes down after each answer
- **Paywall:**
  - Yearly / Monthly / Weekly are all visible with real local prices
  - "Best value" on Yearly; Restore top-right
  - the button reads "Continue · <price>/year"
- **Test purchases** (license tester, test card):
  - buy Pro Weekly → becomes Pro
  - buy the 4-question pack → +4 questions
  - buy Birth chart PDF, Compatibility report, Your 2027, extra person change → each unlocks
  - Restore purchases works after reinstall
- **Profile:**
  - grouped lists (You / Readings / Plan / Settings / Log out)
  - small links at the bottom, Appearance toggle works
- **Sound Sanctuary:**
  - works in light and dark
  - tone list, play/pause, timer
- **Mystery boxes:** the streak roadmap shows day 15 and day 30 boxes.
- **Logcat, tag BillingManager:** the "store inapp" and "store subs" lines list every product
  above. If any is missing, report it; do NOT change IDs in code.

## 5. Commit and tag
```
git add -A
git commit -m "v2.0.0: Ask v3, store prices, new paywall, app-wide polish"
git tag v2.0.0
```

## 6. Production
1. Promote the tested internal build to Production, with a staged rollout starting at 20%.
2. Release notes (en-US): "A cleaner, calmer Orbitara. Straight answers with real dates, a new
   plan picker, simpler Profile and Sound Sanctuary, and lots of polish."
3. Watch Play Console > Android vitals (crashes/ANRs) and Firebase Crashlytics for 24h before
   raising the rollout to 100%.

Report back: build result, test checklist with pass/fail per line, and anything you had to fix.
