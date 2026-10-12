# Antigravity — Round 8: deploy backend, build 2.3.0 (86), ship to internal testing

Work only in `/Users/adarshupadhyay/Downloads/Astrology 2` on branch `main`. Everything below is
already committed there. Do not redesign screens or rewrite copy; this round is deploy, build,
upload and on-device verification. If something fails, fix the cause, do not skip the step.

## 0. Ground rules (keep these exactly)

- Do not add generated-sounding UI or copy: no icon tiles, check-circle bullet lists, Roman
  numerals, boxed date cards, dot-rail timelines, arrows ("→", "›"), "tap to…" hints, gradient
  promo cards, or words like cosmic, universe, journey, manifest, energy, sacred, unlock your.
- Never show a number that is not computed or returned by a real source (no fallback scores).
- Prices only from Google Play / RevenueCat in the store's local currency. Nothing hard-coded.

## 1. Deploy the backend (Firebase project `astrocat-22bb8`, Node 22)

```bash
cd "/Users/adarshupadhyay/Downloads/Astrology 2/backend/functions"
npm ci
npm test
firebase use astrocat-22bb8
firebase deploy --only functions
```

All tests must pass before deploying. This deploy ships:

- **Palm metrics:** `/palmistry` now asks the model for per-area `metrics`
  (`clarity`, `strength`, `length`) and `normalizePalmReading` validates them
  (`src/services/palmReading.js`). Without this deploy the app shows palm readings with no
  percentages.
- **7-day reading archive:** `/horoscope/daily` serves dates 2–8 days back **read-only** from
  stored `dailyHoroscopes/{date}_{sign}` documents (`isArchiveDate`, `readArchivedHoroscope` in
  `dailyHoroscope.js`). It must never generate a reading for those dates; missing → 404.
- **Follow-up voice rule:** Ask follow-ups are concrete, first-person and decision-oriented
  (`ASK_FOLLOW_UP_RULES` in `src/services/aiService.js`).

### Verify after deploy (replace TOKEN with a real Firebase ID token from a test account)

```bash
BASE=<the deployed functions base URL used as BACKEND_URL in local.properties>
# yesterday (servable window) and 4 days ago (archive): both 200 or 404, never 400
curl -s -H "Authorization: Bearer TOKEN" "$BASE/horoscope/daily?sign=pisces&date=$(date -v-1d +%F)" | head -c 300; echo
curl -s -H "Authorization: Bearer TOKEN" "$BASE/horoscope/daily?sign=pisces&date=$(date -v-4d +%F)" | head -c 300; echo
# 30 days ago must be refused
curl -s -o /dev/null -w "%{http_code}\n" -H "Authorization: Bearer TOKEN" "$BASE/horoscope/daily?sign=pisces&date=$(date -v-30d +%F)"   # expect 400
```

Then in the app: scan a palm and confirm the "Palm signature" percentages appear; open Today and
confirm the Timeline shows readings for earlier days (not only yesterday).

## 2. Version

`local.properties` in the main folder is already set to:

```
VERSION_CODE=86
VERSION_NAME=2.3.0
```

Open Play Console → Orbitara → Test and release → App bundle explorer and check the highest
version code ever uploaded on any track. If it is **86 or higher**, use the next free number,
either by editing `VERSION_CODE` or at build time with `-PversionCode=<n> -PversionName=2.3.0`.

## 3. Build the signed AAB

```bash
cd "/Users/adarshupadhyay/Downloads/Astrology 2"
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
./gradlew clean :app:testDebugUnitTest
./gradlew :app:bundleRelease
```

- The release preflight (`releaseBlockers()` in `app/build.gradle.kts`) refuses to package with a
  RevenueCat `test_` key, missing signing values and similar. If it blocks, fix `local.properties`
  (use the `goog_` key, the release keystore values) — do not disable the check.
- Output: `app/build/outputs/bundle/release/app-release.aab`. Confirm version with
  `bundletool dump manifest --bundle app-release.aab | grep -E "versionCode|versionName"`.

## 4. Upload to Play internal testing

Play Console → Testing → Internal testing → Create new release → upload the AAB.

Release notes (en-US):

```
• A new Pro page: clearer plans in your local currency, and everything Pro includes.
• Timeline on Today: pick any day this week and read it again, word for word.
• Palm reading: your lines traced on your photo, with how clearly each one shows.
• Voice: ask out loud and see your words as you speak.
• Four new home-screen widgets: Today, the Moon, a question a day, and your number.
• Real-life questions in every topic, and simpler wording everywhere.
• Fixes: sign-in prompt shown to signed-in users, Compatibility opening from Profile.
```

## 5. On-device checklist (Realme RMX3870 + one other phone), light AND dark theme

Install the internal-testing build from Play (not a debug build). Check, and screenshot anything
that looks wrong:

1. **Pro paywall** (Profile → Orbitara Pro, and Ask when out of questions): plans pinned above the
   button, prices in ₹, per-day figures in ₹, "What Pro opens" list readable, no "Google Play" or
   "Restore" text. Buy the monthly plan with a licence tester account; confirm Pro activates and the
   success screen appears, then cancel in Play.
2. **Profile:** big three row (tap one → Ask opens with the question typed, not sent), Library first,
   "Compatibility readings" opens the readings hub (new reading + saved ones).
3. **Today:** Timeline date row + one reading; the Moon "Last 7 nights" sheet opens without
   jumping; "Add the Moon widget" / "Put today's reading on your home screen" links.
4. **Widgets:** add all four from the launcher's widget picker; each shows real content within a few
   seconds, follows the system theme, and opens the right screen when tapped. "Another" on Ask today
   changes the question.
5. **Voice:** Ask → mic → speak → words appear live → it sends after the short countdown; "Edit" puts
   the words in the box instead. Test with Wi-Fi off too (it should say so plainly).
6. **Palm reading as a free user:** heart, head and life lines with percentages; Mounts and the overall
   signature show as Pro.
7. **Notifications** (Settings → notifications fully on): about 7:00 a morning line arrives; during the
   day 3–6 in total (Monday 3, midweek 4, Friday/Saturday 5, Sunday 6) spaced at least 90 minutes
   apart. Tapping an Ask notification opens Ask **and sends** that question (free users spend one
   question, or see the paywall at 0). A compatibility notification opens the matcher. At night: the
   streak warning only if you haven't opened the app that day, otherwise a journal prompt. To test
   quickly, use the Admin Panel's notification tools rather than waiting a day.
8. **Sign-in prompt:** with a signed-in account, toggle airplane mode briefly, then ask a question —
   it must show the connection message, never "Sign in to ask".

## 6. Report back

A short list: deploy result, test counts, the AAB version code, the Play release link, and for each
checklist item "OK" or a screenshot of what is wrong. Do not change UI to "fix" taste issues; report
them instead.
