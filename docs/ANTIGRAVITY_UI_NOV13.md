# Antigravity: motion and Today ending (13 Nov 2026)

## Rules
- Never print, log or commit `.env`, `local.properties`, keystores or service accounts.
- Never force-push. Emulators only, never the owner's phone.
- Report only what you ran and saw.

## 0. Files in this change
- `app/src/main/java/com/orbitara/astrology/ui/components/PageMotion.kt` (new): `PageMotion.enter/exit` and `PredictiveBackPage`.
- `app/src/main/java/com/orbitara/astrology/ui/home/today/TodayColophon.kt` (new): the end of Today.
- `app/src/main/java/com/orbitara/astrology/ui/home/TodayHomeScreen.kt`: colophon added after the questions; dock clearance 140 → 128 dp.
- `app/src/main/java/com/orbitara/astrology/ui/explore/ExploreScreen.kt`: Metrics, Palm, Compatibility and Sound pages use PageMotion and PredictiveBackPage.
- `app/src/main/java/com/orbitara/astrology/ui/explore/SoulMetricsScreen.kt`, `SoundSanctuaryScreen.kt`: their own BackHandler removed (the wrapper owns Back now).
- `app/src/main/java/com/orbitara/astrology/ui/profile/ProfileScreen.kt`: Compatibility, Saved compatibility and Journal pages, same treatment.
- `app/src/main/java/com/orbitara/astrology/ui/main/MainScreen.kt`: tab bar slides on CosmicMotion timing; Back to an adjacent tab now slides like going forward.

## 1. Build and tests (JDK 21)
```
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```
Fix only real compile errors and list each with file and line.

## 2. Check on emulators (API 34 and 36 with gesture navigation, plus API 28 with 3-button)
**Predictive back:** in Explore open Compatibility, Palm, Sound and Metrics; in Profile open Compatibility, Saved readings and Journal. On each, start a back swipe from the left edge and hold: the page shrinks slightly, moves right and rounds its corners. Release: the page closes. Drag back and release: it settles to full size and stays open.
- Sound with the paywall open: Back closes the paywall first, not Sound.
- Compatibility showing a result: Back returns to the form first (its own handler), then a second Back closes the page.
- 3-button navigation and API 28: Back closes the page normally.
- Settings → Accessibility → Remove animations: pages only cross-fade; Back still works.

**Opening pages:** they fade up a short distance and settle; they no longer rise the full screen height.

**Tabs:** go Home → Ask → Journal, then Back twice. Each Back slides one tab, as going forward did.

**Today:** scroll to the very end. Under the questions: the Orbitara mark, "That's your day, {first name}." and a line such as "Full Moon in 3 days · A new reading tomorrow". Nothing is cut off by the tab bar. Check light, dark and font scale 2.0.

Screenshots to send back: the Today ending (light and dark), and a mid-gesture predictive back on Compatibility. A screen recording of opening and closing Sound is ideal.

## 3. Commit
Already committed to `main` on 13 Nov together with the type-scale pass (see `git log`); nothing to add.
The device checks in step 2 are still to be run. Push only when they pass:
```
git push origin main
```

## 4. Also changed on 13 Nov (check on the same emulators)
- One type scale app-wide (12, 13, 15, 16, 18, 21, 24, 30, 40, 44 sp). Look for clipped or wrapped labels in chips, badges and buttons, especially at font scale 1.3 and 2.0.
- Today: Sun / Moon / Rising is three serif words over a sliding gold rule.
- Ask: the empty page opens on "Go on, {first name}. Ask it."
- Profile: the birth chart wheel is drawn on the page with no white card; side margins are 24 dp.
- Every tab ends the same distance above the tab bar (`mainDockClearance()`).
- Tabs: a jump of more than one tab (Home to Profile) fades through; neighbours still slide.
- Bottom sheets: every sheet shows the same short grab handle. Open a few (the reading "i" sheet, Moon history, an offer, Ask ideas) and check nothing sits too close to the top edge.
- Onboarding: birth time and birth place use the same large headline as the other steps. On a small phone (360 x 640) check "I don't know my exact birth time" is reachable above Continue. The place step has no city chips.
- Word tabs: Sun/Moon/Rising on Today, Wheel/North Indian on the birth chart and the Library filters. Check font scale 1.3 and 2.0 (three words must not clip).
- Every tab ends on the Orbitara mark. With three-button navigation the mark and the last line must sit clear above the tab bar.
- Compatibility result: "93 / 100" and "chart alignment" sit inside the heart without touching its outline.
- Numerology, the planet sheet and On record read in the serif reading face.

## 5. Added on 14 Nov after the Co-Star / CHANI / The Pattern comparison (not yet seen on a device)
- Today, Explore and Profile: sections below the first screen fade up as they are scrolled to, once per visit. Scroll slowly and with a fast fling; nothing may stay blank, and coming back to the tab must not replay it. With "Remove animations" on, nothing moves.
- Today: the Moon sweeps to tonight's phase when it scrolls into view, not while the page opens.
- Today: when the reading's reason names the Moon's sign, the line under the reading ends with how long it lasts, such as "In Virgo until 4:12 PM tomorrow, then Libra." Otherwise the Moon section carries it: "18% lit, in Capricorn until 4:12 PM tomorrow." It must never appear twice on the page.
- Explore: the For you line ends with the same window, such as "Until 4:12 PM tomorrow."
- Ask, under an answer: Save, Share and Copy are plain words (no pills), then one line "Was this reading useful?  Yes, it helped  Not this time", then one "Keep going" block whose first row is "Read this deeper" in gold. Everything shares the answer's left edge. Check font scale 1.3 and 2.0 (the words may wrap to a second line, never clip), and that the flag at the end of the word row still opens the report sheet.
- Ask: two paragraphs inside one answer have a clear gap between them.
- Explore, Love and connection: three tiles (Compatibility, Intimacy, Your person). Intimacy carries a small gold PRO at the top right of its figure; nothing hangs under its caption. Your person opens the Your person page.
- Ask, out of questions: the notice reads "Pro gives you 10 questions every day, and Deep Readings." with Get Pro and Add questions; no "0 questions remaining" line.
- Intimacy under 18: "18+" over soft blurred bars with no visible box or hard edge behind them. On a phone below Android 12 (no blur) the bars are plain; nothing readable either way.
- Today, Your person: the line under "Someone on your mind?" (or under "You & {name}") wraps to a second line and is never cut off with "…".

## 6. Added on 16 Nov (not yet seen on a device)
- Streak page (tap the flame on Today, or Current streak in Profile): rebuilt in Today's style. Check on a real account: the count line ("12 days in a row"), the rule between the last and next milestone, the three ledger lines, the month (opened days in ink with a gold dot, today ringed), "Going away?" with 3, 7 and 14 days as gold words, End hold while on hold, and each milestone line. A reached, unclaimed milestone shows "Claim reward" (day 30: "Open it"); claiming still grants the questions. With a lost streak, "Your N-day streak can come back" and its Restore button appear under the count. Light, dark and font scale 1.3.
- Today, More for today: "One thing to do" is in the reading serif; "Share today's reading" is a plain word under Mood and Number, not a second pill.
- A sign's page (Explore, The twelve signs): Personality, Life theme and the lists are in the reading serif.
- After a purchase (Pro, questions, a report): the page is the Orbitara mark, a gold eyebrow, a large serif headline, ticked lines between two hairlines and one black button. Buy a test product on the emulator and check each kind; the button must still take the reader to the right place and Done must close it.
- Explore, Coming up in the sky: dates are open type (month over day, no box) and titles are serif.
- Today with no birth date on the profile: "Your reading starts with your birthday", left-aligned, no icon.

## 7. No bounce anywhere (16 Nov, not yet seen on a device)
The owner reported pages and sheets bouncing, on more than one device. Three causes were removed; check each on a small phone with three-button navigation, a large phone with gesture navigation, and Android 15 or later:
- Every spring in the app now settles without overshoot (page slides between screens, tab bar, word tabs, the day/night switch, Ask rows, pull to refresh, More for today opening). Open and close any full page: it must arrive and stop, with no sliver of the page behind showing at the edge and no settle-back.
- Bottom sheets: open each long one (a planet from Explore's All planets, On record, Moon history, a sky event, the reading "i" sheet). The sheet must stop short of the status bar with a strip of the page above it, scroll inside itself, and never jump or bounce when the list is flung.
- Planet sheet: swipe between planets. The sheet keeps one height; it must not grow or shrink per planet.
`NoBounceAuditTest` fails the build if an under-damped spring or a back/bounce/elastic curve is added again.
- Sheets (17 Nov): the birth chart's planet and house readings, Report this answer, the offer sheets, Today's question is used, What moves this today and the reviews sheets now scroll inside themselves and stop short of full height. Open each at font scale 2.0 on a small phone: every line must be reachable by scrolling and the sheet must not bounce.
- Birth chart readings (tap a planet or a house): the reading is in the serif reading face; there is no "usual reading… can change" note; "· SAHAJA BHAVA" style Sanskrit house names appear only on the kundali chart (Profile, and the North Indian style), not on the Western wheel.
- Ask, empty page (17 Nov): the three starting questions are different each time the tab is opened, each time the topic (Self, Love, Work, Social) is changed, and each time the app comes back from the background. Open Ask five times: the three must not be the same every time. They must not change while the page is simply sitting open.
- Palm reading: the line filter (All lines, Heart line, Head line, Life line, Mounts) is words with a short gold rule under the chosen one, not filled pills; "Long" beside a line's name has no border.
- A sky event's page (Explore, Coming up in the sky, tap one): "What's happening" and "In astrology" are in the reading serif.
- Journal, writing page: the mood row (Happy, Calm, Stressed, Sad, Mixed) is plain words with a gold rule under the chosen one; no tinted pills. Pick each and save: the entry must keep the mood.
- Birth chart report page ("Unlock your full chart"): "What's inside" is five ticked lines with no icons and no small text under them.
- Pro paywall (17 Nov): "What Pro opens" lists twelve lines, one per real gate: questions a day, no wait, longer questions, Deep Readings, Intimacy, whole birth chart, every planet's story, three-card tarot, full palm reading, Life Path / Soul Urge / Destiny in full, all sound frequencies, a lost streak back free. "Today's full reading" is gone because today's reading is free for everyone. Buy Pro on a test account and check each line really opens.
- Yale Bright Star Catalogue (17 Nov): named on the first onboarding screen ("Every star is a real one, from the Yale Bright Star Catalogue."), under Today's reading ("NASA/JPL orbits · Yale Bright Star Catalogue") and as chapter 03 "The stars" in The mathematics of your sky. Check the welcome text fits above Slide to begin on a 360 x 640 phone at font scale 1.3.
