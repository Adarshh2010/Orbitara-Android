# Antigravity — V1 Final (shareables, paywall, profile, ask, notifications)

You are working on Orbitara (Android, Kotlin + Jetpack Compose). A large polish pass just
landed in commits `74c12ca` … `13c5868` (the last two are the notification system). None of it has been seen on a device yet.
Your job is to **verify it on real devices, fix what looks wrong, and finish the items
below**. Read `BRAND.md` §2 and §8 first. Section 6 covers the new notification loop.

Build: `JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" ./gradlew :app:compileDebugKotlin`

---

## 0. What changed (read before you start)

| Area | Files | What was done |
|---|---|---|
| Fonts (global) | `theme/Type.kt` | DM Sans and Cormorant are **variable** fonts. Each weight now pins `wght` (and DM Sans `opsz` 14; `OrbitaraDisplaySansFamily` uses `opsz` 32). Before this, every SemiBold/Bold in the app was a synthetic smear of the 9pt caption cut, and Cormorant rendered Light 300. |
| Share cards | `utils/ShareCardKit.kt`, `utils/ShareCards.kt`, `utils/ShareUtils.kt`, `ui/components/ShareableDailyStoryCard.kt` | One design system for all 8 cards (reading, daily, match, synastry, natal, tarot, streak, reflection). 1080×1920, IG/WA safe zones (readable content between y=250 and y=1580), grain + orbit stock, rendered off the main thread. Natal chart now has a share button (`ui/natal/NatalWheelScreen.kt`). |
| Pro paywall | `ui/premium/PremiumScreen.kt` | Rebuilt: stacked full-width plan rows, tabular display prices, drawn glyph set, grouped benefits, "Still locked in your chart" card (real placements from the reader's cached chart in Pro-only houses), yearly anchored against real weekly×52 (struck through), per-day reframing, trial timeline only when the store has a trial, working **Restore**. |
| Profile | `ui/profile/ProfileScreen.kt` | iOS grouped page colour, bottom fade behind the floating tab bar, gold icon tiles on rows, iOS switch for dark mode, theme-correct dialogs (they were hard-coded dark in light mode), pull-to-refresh does real work, Help copies the address when no mail app exists. |
| Ask | `ui/ask/AskScreen.kt`, `AskVisuals.kt`, `AskQuestionPrompts.kt` | "Why Orbitara said this" card removed. "Where should we begin?" is now a `ModalBottomSheet` (scrolls, covers the tab bar, drag to dismiss). Starter + follow-up questions share one grouped-list design. "Your sky is open" toast removed. |

**Non-negotiable product rules** (from BRAND.md — keep them):
- No fake countdowns, no fake scarcity, no invented user counts/ratings/reviews, no "was"
  prices that aren't real store prices. Every number comes from code or the store.
- Never invent chart data. If data is missing, omit the element.
- No emoji in designed surfaces; zodiac glyphs always with U+FE0E (text presentation).
- No Material `Icons.*` in new UI — use `OrbitaraIcons` or draw on a Canvas.

---

## 1. Device QA pass (most important — do this first)

Test on a small phone (≤ 360dp wide, e.g. Pixel 4a / Galaxy A-series) and a large one, in
**both light and dark theme**, font scale 1.0 and 1.3.

### 1a. Global font change
Walk every main tab, the paywalls, onboarding, and sheets. Real weights change metrics
slightly. Fix any text that now truncates, wraps to an extra line, or collides. If
Cormorant at real weight 400 looks too heavy anywhere it was designed at Light, set that
style's `fontWeight = FontWeight.Light` explicitly rather than reverting `Type.kt`.

### 1b. Pro paywall (`PremiumScreen`)
- All three plan rows fully visible, prices on one line, "SAVE xx%" badge not clipped by the
  row above. Long currencies (₹1,999.00, R$ 149,90, ¥) must fit; if not, drop `ProPrice` to
  19sp on widths < 360dp.
- Footer CTA + charge line + Restore · Terms · Privacy always visible above the nav bar.
- "Still locked in your chart" shows only when a cached chart exists **and** birth time is
  known; verify the planet/house pairs match the Profile chart.
- Restore: with no purchases → note "No previous purchases…"; with Pro → paywall closes.
- Tap every element: plans, CTA, Restore, Terms, Privacy, Close, back gesture. Nothing dead.

### 1c. Profile
- Bottom fade behind the floating tab bar looks like iOS (content dims under the bar, no
  hard band). Last group ("Log out / Delete account") fully reachable above the bar.
- Every row does something or is clearly informational (no chevron). Tap them all.
- All dialogs (name, language, help, logout, delete, birth details saved) correct in light
  theme. Replace the remaining Material `AlertDialog` buttons with an iOS-style alert
  (title, body, hairline-separated text buttons) — one shared `OrbitaraAlert` composable in
  `ui/components/`, used by every dialog on this screen.
- Avatar picker sheet: replace `Icons.Rounded.Close`/`Check` with `OrbitaraIcons`.

### 1d. Ask
- Open "Not sure what to ask?" (ideas button in the composer): sheet opens fully, scrolls,
  topics switch, Surprise / Shuffle / All N work, picking a question sends it and closes
  the sheet, Pro topic opens the Pro gate, drag down dismisses.
- After an answer: "Keep going" list (max 3) appears, tapping sends. Starter list on the
  empty state uses the same component.
- Share card from an answer still prints the evidence receipt on the image.

### 1e. Share cards
Build a **debug-only** gallery `ui/debug/ShareCardGallery.kt` (behind `BuildConfig.DEBUG`,
reachable from the Admin panel) rendering all 8 cards with fixtures plus a stress set:
- names: "", "Li", "Anastasia-Konstantina", "आदर्श उपाध्याय" (Devanagari must not tofu —
  add a `Typeface.CustomFallbackBuilder` fallback on API 29+ if it does)
- reading body: 20 chars, 400 chars, 2,000 chars with `**bold**`, `- bullets`, `#`
- compatibility with no `reading` (facets empty), score 0 and 100
- streak 1, 7, 365, 1200; tarot Major 0 (The Fool) and a court card
Fix any overlap, clipping or awkward ellipsis. Check zodiac glyphs are monochrome text
(not emoji) on Samsung and Pixel. Commit screenshots to `design_assets/share_cards/`.

---

## 2. Share preview sheet (new)

`ui/components/SharePreviewSheet.kt` — `ModalBottomSheet` that every share goes through:
- the rendered card (rounded 20dp, shadow) at ~60% screen height
- format toggle **Story 9:16** / **Post 4:5** (1080×1350). Parameterise `ShareCardKit`
  (`H`, `BODY_TOP`, `BODY_BOTTOM`, safe zones; 4:5 has no overlays, 96px margins).
- actions in this order, drawn line icons: **Instagram Story**, **WhatsApp**, **Save**, **More**
  - Instagram: `Intent("com.instagram.share.ADD_TO_STORY")`, `setDataAndType(uri,"image/png")`,
    `putExtra("source_application", <FB App ID from RemoteAppConfig>)`, grant URI permission
    to `com.instagram.android`; fallback to chooser.
  - WhatsApp: `setPackage("com.whatsapp")` with image + caption (existing message + link);
    fallback `com.whatsapp.w4b`, then chooser.
  - Save: `DownloadSaver` → Pictures/Orbitara, toast "Saved to Photos".
  - Hide targets that aren't installed; add `<queries>` for both packages in the manifest.
- Route `ShareUtils.*` and `ImageShareHelper.shareBitmap` through it. Log `share_target`.

Remaining off-system shares:
- `PalmistryScanner.kt` uses screen capture → make `ShareCards.palm(...)` (never put the
  palm photo on the card).
- `RichCards.kt:123` passes sign names as people names to `shareMatchCard` — pass the real
  user and partner names when known.
- Add share buttons where users expect one: year forecast result, numerology result, moon card.

---

## 3. Paywall — next experiments (wire, don't guess)

These are honest levers; implement behind `RemoteAppConfig` flags so they can be A/B tested
from Control Center:
1. `paywall_show_locked_chart` (default on) — the locked-placements card.
2. `paywall_default_plan` — `annual` | `monthly`.
3. `paywall_cta_style` — `first_person` ("Unlock Orbitara Pro") vs `neutral` ("Continue").
4. A one-time **post-onboarding paywall** variant that leads with the reader's Big Three and
   the locked card above the fold (benefit list collapses to 3 rows).
5. Log `paywall_plan_selected` on every plan tap and `paywall_scroll_depth` (did they reach
   the plans?). Without these the experiments can't be read.
Do **not** add timers, fake discounts, "X people joined today", or fabricated reviews.

---

## 4. Ask — polish still open

- The composer "ideas" button: make its icon our own drawn glyph (four-point sparkle in a
  circle), 20dp, so it reads as "questions" not "magic".
- Follow-ups: when the reader has 0 free questions left, show the list dimmed with a small
  "Tomorrow, or with Pro" caption instead of letting a tap hit the limit sheet cold.
- Typing suggestions box (`autoSuggestions`): match the grouped-list style used by
  "Keep going" (same radius, hairlines, serif text).

---

## 6. Notifications — the daily loop

### What was built
| File | Role |
|---|---|
| `notifications/DailyLoop.kt` | Plans each day: 1–5 beats (Glance, Card, Sky, Person, Ask thread, Streak, Journal, Week ahead, Win-back), times them ~20 min before the hour this user usually opens the app, budget from frequency setting × engagement (daily users up to 5, drifting users 1, 14+ days away every other day), Thompson-sampling bandit for the variable slots, re-checks every gate at fire time, posts with the right channel, action label, deep link, auto-timeout at midnight. |
| `notifications/NotificationSignals.kt` | On-device memory: open-hour histogram, active days, recent questions (sensitive topics never echoed), the follow-up left untapped (open loop), sends/opens per beat. |
| `notifications/LoopCopy.kt` | Hand-written fallback lines + `acceptable()` guard (length, banned "AI" words, no emoji/!). |
| `backend/functions/src/services/notificationCopyService.js` + route `POST /notification-copy` | Gemini Flash writes the day's lines from the facts the app sends (name, gender for grammar only, sign, Moon, person, recent question, language, country, events). Cached per user/day in `notification_copy/{uid}_{date}`. 6 tests pass. |
| `data/DeepLinkRouter.kt` | Links land on the exact screen: `sky?event=` opens that event, `tarot`, `natal` (wheel), `natal/pdf` (unlock), `compatibility` (opens the tool), `year-2027` (its own paywall, not Pro). |
| Retired | the 6 fixed slots and the 3-alarms-per-event cosmic scheduler (it ignored caps and quiet hours). Their alarms are cancelled on upgrade. |

### QA on device (do all of these)
1. Fresh install → onboarding ritual time → grant permission → `adb shell dumpsys alarm | grep orbitara` shows up to 5 `LOOP_BEAT` alarms for today and the midnight rollover; no `SHOW_NOTIFICATION_SLOT` or `CELESTIAL_EVENT` alarms.
2. Force each beat: add a debug-only "Fire beat now" list in the Admin panel calling
   `DailyLoop.fire(context, i, null)` for each planned item (bypass spacing in debug only).
   Check every one: icon is the white orbit mark (not a square), title ≤ 1 line on a small
   phone, body fully visible collapsed, action button label right, tap lands on the exact
   screen (sky event sheet opens the named event; Ask has the question **prefilled, not sent**).
3. Gates: app in foreground → nothing; opened within the last hour → nothing (except morning
   glance); opened today → glance and streak cancelled; quiet hours → nothing; category off →
   nothing; "1 a day" → only the glance; "Off" → nothing.
4. Privacy mode PRIVATE/MINIMAL → lock screen shows "Orbitara · Something new for you today".
5. Backend: deploy, then with a real account check `notification_copy/{uid}_{date}` is written
   once per day and the plan's items switch to `src: llm`. Set a **Firestore TTL policy** on
   `notification_copy.expireAt`.
6. Time zone change and reboot → plan and alarms are rebuilt.

### Still to build
- **Admin "Notification lab"** (debug): today's plan, per-beat sends/opens, fire-now, reset signals.
- **Second-chance permission ask** for users who skipped it: a quiet card on Today after their
  3rd visit ("Get your Today glance at 8:05 — turn on"), opening the system setting if denied
  twice. Never a modal.
- **Control Center campaigns** (`MyFirebaseMessagingService`) should count against the same
  daily budget and 90-minute spacing as the loop (write `DailyLoop`'s `last_sent_ms`).
- **Weekly "best day"**: when a weekly score exists, let WEEK_AHEAD name the actual best day.
- Analytics dashboard: open rate per beat and per source (`preset` vs `llm`), and opt-out rate
  per budget level. If opt-outs rise for budget 5, cap at 4.
- Rules that stay: no fake urgency, no "don't miss", no emoji, nothing private on the lock
  screen, never more than 5 a day, nothing while the app is open.

---

## 5. Done means

- `compileDebugKotlin` passes; no new warnings in touched files.
- Every item in §1 checked on two devices × two themes, with screenshots in
  `design_assets/qa_v1/` (paywall, profile top + bottom, ask empty + answer + sheet).
- Share gallery stress set clean; one real Instagram story + one WhatsApp chat share
  screenshotted.
- `grep -rn "Icons\.\(Rounded\|Default\|Filled\)\." app/src/main/java/com/orbitara/astrology/ui/{premium/PremiumScreen.kt,profile/ProfileScreen.kt,ask}` returns nothing.
