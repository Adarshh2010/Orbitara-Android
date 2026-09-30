# Antigravity: Ask v3 — test and deploy only (do not rewrite code)

Claude already made every code change (uncommitted in the working tree, plus 3 new font files
in app/src/main/res/font/: dmsans_medium.ttf, dmsans_semibold.ttf, dmsans_bold.ttf).
Your job: build, test, fix only compile errors, commit, deploy. Do not redesign anything.

## 1. Build and test
1. `./gradlew :app:compileDebugKotlin` — if a compile error appears, fix the smallest thing
   (a missing import, a type mismatch). Do not change behaviour, copy or layout.
2. `./gradlew :app:testDebugUnitTest` — must pass (ReadingTrustTest, SubscriptionManagerTest changed).
3. `cd backend/functions && npm test` — must be 220/220.

## 2. Manual checks on a device
- Ask as a FREE user: header shows "N questions left" pill and "Get Pro · 15 a day".
  Tap "Deep Reading" → paywall opens.
- Ask as PRO: header shows gold "Pro member" badge with a check, and "N of 15 questions left
  today" with a 15-segment meter. After each answer the count drops by one.
- An answer arrives as ONE card (not 2–3 bubbles): bold first sentence, readable body text
  (DM Sans, not the thin serif), then a "WHEN" timeline with real dates and a "YOUR MOVE"
  checklist whose circles tick with a haptic.
- "ASK NEXT" cards each have a small tag: NEXT STEP / TIMING / WHAT IF / ABOUT YOU.
- Ask the same kind of question twice: openings must differ.

## 3. Commit
`git add -A && git commit -m "Ask v3: real-life answers, one answer card, Pro 15/day"`
(Do not commit local.properties or any keys. Delete the `.askv3/` folder first.)

## 4. Deploy backend
`cd backend && firebase deploy --only hosting,functions`
If Firebase asks to delete the old function `dailyCreditRenewal`, answer YES (credits are gone).

## 5. Release build
Bump versionCode/versionName in app/build.gradle.kts, build the AAB as before, upload to Play.
