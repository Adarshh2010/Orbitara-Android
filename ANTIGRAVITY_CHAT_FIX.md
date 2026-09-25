# Antigravity: chat fix, Cloud Functions deploy, and a check of every API

Project: `~/Downloads/Astrology 2`. Three new commits sit on top of what you had:

```
2489dbe Ask: recover when the app thinks Pro but the server does not
85197c4 Fix chat: App Check honoured as staged, Deep Reading picks the model, no silent fallbacks
```

## Rules

- Never print or commit `local.properties` or `backend/functions/.env`.
- Don't commit `TodayHeader.kt`, `WelcomeScreen.kt`, `review_screens/` or version bumps.
- Keep your own uncommitted work (engraving assets and so on). Commit it separately with clear messages, as before.

## Why chat was broken

Since 13 Sep the server's `verifyAppCheck` enforced App Check even though `APPCHECK_REQUIRED=false`. App Check has no registered provider yet, so every `/ask`, `/palmistry`, `/report-writing` and `/compatibility-report` call was refused with **401 before it reached OpenRouter**. The daily horoscope uses a softer check, which is why it kept working.

The fix is on the server: App Check is now in monitor mode until `APPCHECK_REQUIRED=true`. **It does nothing until the functions are deployed.**

## 1. Build and test

```bash
cd backend/functions && npm ci && npm test        # 157/157 expected
cd ../.. && ./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Fix any compile error in `data/BackendApiClient.kt`. The Ask retry logic uses `Response.peekBody(...)` and re-executes the call. Keep the behaviour.

## 2. Deploy Cloud Functions

Adarsh has approved this deploy by sending you this prompt. Deploy functions only.

```bash
cd backend/functions && firebase deploy --only functions
```

Do **not** change `APPCHECK_REQUIRED`, Firestore data, RevenueCat or any console setting.

After it deploys:

```bash
firebase functions:log --only api -n 50      # watch for "[ask] failed:" or "App Check verification failed (monitor)"
```

The monitor-mode lines are expected and harmless. Any `[ask] failed: <message>` line is the real cause of a failed question: fix it, or report it.

## 3. Check the OpenRouter connection and the models

- `backend/functions/.env` must contain `OPENROUTER_API_KEY` and `GEMINI_API_KEY`. Check that the names exist; never print the values.
- Model rules now in the code:
  - **Ask:** Pro with **Deep Reading on** uses `openai/gpt-4o`. Everything else uses `openai/gpt-4o-mini`. A free account can never reach GPT-4o through Ask.
  - **Deep Reading switch:** off every time Ask or any tab is opened, and on every app start. Only a tap turns it on.
    - A free user's tap opens the paywall ("Deep Reading" feature gate).
    - A Pro user's tap toggles it.
  - **Daily horoscope:** GPT-4o, one shared reading per sign per day.
  - **Follow-up chips:** Gemini Flash.
  - **Palm reading:** GPT-4o vision for Pro, GPT-4o mini for free users (who spend a question).
  - **Paid reports (`/report-writing`):** GPT-4o.
- Every `/ask` reply now includes `model`. The app logs it as the breadcrumb `ask answered by <model> (deep=…)`. Watch for it with:

  ```bash
  adb logcat | grep -i "ask answered by\|ask /ask"
  ```

## 4. Test every API end to end on the phone

Install the debug build with `./gradlew :app:installDebug` and sign in with a real account.

For **Pro**, use a real subscription bought with a Play **licence tester** account. The debug "Pro" toggle is client-side only: the server will still treat that account as free. Chat now recovers from that mismatch, but it isn't a real Pro test.

Run each check below. Record pass or fail, plus the model from logcat where it applies.

| # | Flow | Expected |
|---|---|---|
| 1 | **Ask, free user** ("Will I get a new job this year?") | Answer arrives. Model `gpt-4o-mini`. Starts with a verdict, cites a placement, ends with one step. One question is spent. |
| 2 | **Ask, free user, tap Deep Reading** | Paywall opens. The switch stays off. |
| 3 | **Ask, Pro, Deep Reading off** | Model `gpt-4o-mini`, short answer. |
| 4 | **Ask, Pro, Deep Reading on** | Model `gpt-4o`, deeper answer of up to about 220 words. |
| 5 | Switch tab and come back to Ask; kill and reopen the app | Deep Reading is **off** both times. |
| 6 | Ask a follow-up ("what about next month?") | Uses the previous turn. Follow-up chips appear. |
| 7 | Free user with 0 questions left | The "You've used all your questions" notice appears. No crash and no fake answer. |
| 8 | Airplane mode, then ask | The retry notice appears. **No canned answer.** Retry works once back online. |
| 9 | **Daily horoscope** on Home | Loads for the user's sign. |
| 10 | **Palm reading** (free and Pro) | A reading comes back from a real palm photo. A non-palm photo is rejected politely. |
| 11 | **Compatibility** quick insight (free user) | The two-sentence insight appears. **No paywall pops up.** |
| 12 | **Compatibility report** paywall | Status check works. After purchase or allowance the writing arrives. The allowance drops by exactly one. |
| 13 | **Your 2027** paywall | After purchase, "Writing your year…" appears, then the written pages. Download works. |
| 14 | **Streak** claim, restore and day-30 reveal | Works. The reveal shows a real reading or a "try again" line. **No crash.** |
| 15 | **Account state / restore purchases** in Profile | Works. Pro and report ownership show correctly. |
| 16 | **Vedic chart and transits** (`/astrology/*` proxy to Prokerala) | The chart loads. If it fails, check the Prokerala keys (names only) and the logs. |
| 17 | **Referral claim** (if reachable in the UI) | Works, or gives a clear message. |
| 18 | Transit notification | If you can trigger one from the admin panel, check that its wording arrives and nothing crashes. |

For any failure, read `firebase functions:log --only api` and `adb logcat` together, fix the cause, and re-test. Do not add fallbacks that show canned or fake text instead of a real answer.

## 5. Release APK

Once every row above passes:

```bash
./gradlew clean :app:assembleRelease :app:bundleRelease -PversionCode=43 -PversionName=1.6.0
```

Produce a universal APK (via splits `universalApk` or `bundletool --mode=universal`). Copy the files to:

- `~/Downloads/Orbitara-1.6.0-release.apk`
- `~/Downloads/Orbitara-1.6.0-release.aab`

Install the release APK on the phone and repeat checks 1, 4, 9 and 13 on it.

## 6. Report back

- Test results and the deploy output.
- The table above, filled in with pass/fail and the model seen.
- Every fix you made.
- The APK and AAB paths, sizes and SHA-256.
