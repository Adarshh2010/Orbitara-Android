# Antigravity: build, verify and push Orbitara (Oct 26 work)

All code is already on disk, uncommitted. Your job: build, fix only real compile errors, verify on a phone, commit, push. Do not redesign anything.

## 0. Leave other work alone
`shared/` (SkyLivePolicy, LocalMoon, CosmicEventsRepository, NatalExplorer, ChartStudioPolicy, build.gradle.kts) and `app/.../ui/premium/ProPaywallContent.kt` were edited by another session. Keep them **out of this commit**: commit them separately, or ask the owner. `.sync/` and `_to_delete/` are gitignored, so never force-add them.

## 1. Sync
```
git pull --rebase --autostash        # local main is 1 behind origin
git push origin backup/codex-calculation-film-2026-10-26
```

## 2. Build and test
```
./gradlew :app:testDebugUnitTest :app:assembleDebug
cd backend/functions && npm test     # expect 385/385
firebase deploy --only functions
```
Fix compile errors only (imports, types). Keep behaviour and copy unchanged. List every fix with its file and line.

New tests that must pass: `ReportBridgeTest`, `TodayTransitTest`, `ChartMathTest`, `ChartRevealTest`, `AskQuestionBankTest`, and `SubscriptionManagerTest` (Pro cap = 10).

## 3. Check on a real phone (fresh install, light and dark)
**Onboarding**
- Welcome lockup reads "MATHEMATICS + ASTROLOGY", with "NASA/JPL ORBITAL DATA · VEDIC + WESTERN" beneath it in small type.
- The story opens on **"Astrology that works."** (with the live JD), then "Where mathematics meets astrology.", then "Vedic and Western, read side by side."
- Nothing is oversized; the lockup is quieter than the story line.
- Birth place is required.
- The chart reveal runs for about 26 seconds. Skip appears after 1.5 seconds. Then the Big Three reveal, where each chapter expands.

**Ask**
- Answers are direct and confident and include a date window.
- The welcome screen shows "SOUNDS LIKE YOU" with a mono line such as "VENUS IN CANCER" about 3 seconds after opening. Tapping it asks the question.

**Heart mode in Ask** (needs the backend deployed)
- Ask "Why do I never feel heard?", "No one understands me" or "koi samajhta nahi mujhe".
- The answer should:
  - name the feeling and take the user's side;
  - give the reason from their chart (and when a transit eases, if one does);
  - offer no advice or "you should";
  - avoid "I understand how you feel" and "your feelings are valid";
  - run 60–130 words, optionally ending with one soft question.
- "I feel alone, I want to die" must give the crisis redirect, never a reading.
- Prediction questions ("Will I get promoted?") still lead with a confident verdict.

**Report line in Ask**
- After 4 or more answers, ask "Will I get a promotion this year?". Under the answer, you should see "YOUR 2027 · WORK", one serif sentence, a mono receipt (for example "JUPITER ENTERS YOUR 10TH HOUSE · Jun 30, 2027"), and "See your 2027 →".
  - Tapping it opens the 2027 paywall.
  - × hides it.
  - It appears at most once a day.
- "Does he love me?" shows the match line.
- "What does my moon sign say about me?" shows the full-chart line.
- A breakup or health question shows nothing.

**Home**
- Inside the horoscope box, "YOUR SKY" shows a headline, a mono receipt ("MARS SQUARE YOUR MOON · ORB 1.2°") and a short body.
- The first Do/Don't item comes from that transit.

**Pro**
- Pro shows "10 questions a day" everywhere. The server stops Pro at 10 a day.

**Fonts**
- Degrees, dates and receipts render in IBM Plex Mono. Check that °, ·, → and – all display.

**Voice in Ask**
- After speaking, the question is **never sent automatically**. Three choices appear: **Send**, **Retry** (listens again) and "Edit before sending".
- A double tap on Send sends only once.

**Haptics**
- No new haptics were added. The existing ones are now short crisp taps (Android 11+ primitives) instead of buzzes.
- Turn off "Touch feedback" in system settings: the app should then be silent.
- Fast scrolling through tabs must not rattle.

**Morning push**
- With no big sky event, the push title is the personal transit headline.

## 3b. Premium quality gate (report problems; don't redesign)
Check every screen on a mid-range phone, in light and dark:
- **Smooth:**
  - Scroll Home, Ask, Explore and Profile, and run the onboarding reveal. Use Profile GPU rendering: no visible jank and no frame over 32 ms.
  - Cold start under 2 seconds.
- **No broken layout:**
  - Run at system font size 1.3× and 2.0×. No clipped text, no overlap, no text hidden behind the nav bar.
  - Check on a small screen (360 dp wide).
- **Accessible:**
  - Turn TalkBack on. Every button, tab and report line says what it does.
  - Tap targets are at least 48 dp.
  - Grey text stays readable in dark mode.
- **Payable and honest:** on every paywall:
  - the price and renewal period sit next to the button;
  - "Cancel anytime in Google Play" is shown;
  - Restore purchases works;
  - close is visible immediately.
  - Buy each product in Play test mode: Pro annual, Pro monthly, the 2027 report, the compatibility report, the full chart and a question pack. Each one must unlock straight away and stay unlocked after a restart.
- **Calm:**
  - No two popups on top of each other.
  - At most one report line or nudge after any answer.
  - Nothing animates forever except where the screen is meant to be live.

List every problem with a screenshot. Fix only real bugs (crash, clipping, missing label, broken purchase). Leave visual taste to the owner.

## 4. Commit and push
```
git add -A app backend docs        # leaves shared/ out
git reset app/src/main/java/com/orbitara/astrology/ui/premium/ProPaywallContent.kt   # not ours (step 0)
git commit -m "Chart reveal, Ask voice, Pro 10/day, report line, personal transit library, Plex Mono"
git push origin main
```

## 5. Report back
- Build result and test counts.
- Each fix (file and line).
- Screenshots of **every screen** in light and dark: welcome, chart reveal, Big Three, Home, Ask (empty, answer, report line, voice), Explore, Journal, Profile, each paywall, and the Pro limit.
- The quality-gate list from step 3b.
- The pushed commit hash.
