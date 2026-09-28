# Antigravity round 6: Google sign-in, then the release AAB

Project: `~/Downloads/Astrology 2`. New commit on top of yours:

```
6901023 Google sign-in: recover from throttled prompts, stop on config errors, log the signing SHA-1
```

It also replaces `app/google-services.json` with Adarsh's new file. The file has three Android clients (SHA-1 `5fb93724…` upload key, `35f43d0a…`, `d2d0fa64…`) and the same web client ID as before (`707810943785-3sl0p6g0…`).

## Rules

- Never print or commit `local.properties` or `backend/functions/.env`.
- Don't commit `TodayHeader.kt`, `WelcomeScreen.kt`, `review_screens/` or version bumps.
- Don't change any console (Firebase, Google Cloud, Play, RevenueCat). If a console change is needed, stop and tell Adarsh exactly what to change.
- No fake data, no hardcoded prices, never revert a feature.

## 1. Build

```bash
cd backend/functions && npm ci && npm test
cd ../.. && ./gradlew clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

`androidx.credentials` moved from `1.3.0-rc01` to `1.3.0` stable. If that version won't resolve, go back to `rc01` and say so.

The likely compile spots, all in `data/AuthManager.kt`:

- `GetCredentialInterruptedException` import;
- `signingInfo?.apkContentsSigners`;
- `private const val` inside the object;
- labelled `continue@attemptsLoop` / `break@attemptsLoop` inside `try/catch`;
- the `Mutex` from `kotlinx.coroutines.sync`.

## 2. Google sign-in, on the USB phone

Before testing, open Settings › Google › "Sign in with Google" on the phone and clear any "blocked" or cool-down state for Orbitara, or just wait. Then check each path below in **light and dark**, starting each one from a fresh install: `adb uninstall com.orbitara.astrology`, then install.

Keep this running in a second terminal the whole time:

```bash
adb logcat -s CosmicAuth:* | tee review_screens/qa_round6/auth_logcat.txt
```

| # | Build | Flow | Expected |
|---|---|---|---|
| 1 | debug (`installDebug`) | Sign up → Continue with Google → pick account | Signed in; onboarding or home loads |
| 2 | debug | Log out → Log in → Continue with Google | Signed straight back in to the same account; data restored |
| 3 | debug | Dismiss the sheet | Nothing happens, no error, button usable again |
| 4 | debug | Double-tap Google fast | Only one sheet opens |
| 5 | debug | Airplane mode → Google | Network message; works once back online |
| 6 | debug | Email sign up, log out, email log in, Forgot password | All work with human messages |
| 7 | **release APK** (sideload) | Repeat 1–2 | Same as debug |

If any Google attempt fails, the log now contains a line starting with **`GOOGLE_SIGNIN_CONFIG`**. It gives the reason and the exact `signingSha1` of the build on the phone.

- **SHA-1 not registered:** if that SHA-1 isn't one of the three above, stop and send it to Adarsh. He adds it in Firebase › Project settings › Android app `com.orbitara.astrology`.
- **Provider or consent screen:**
  - A reason of "Google provider disabled" means the Google provider is off in Firebase Authentication.
  - `12500` usually means the OAuth consent screen is in Testing or is missing its support email.
  - Report either to Adarsh; do not change it yourself.
- **Anything else:** report the full `CosmicAuth` lines for the failure.

## 3. Release APK and AAB

Only once rows 1–7 pass:

```bash
./gradlew clean :app:assembleRelease :app:bundleRelease -PversionCode=44 -PversionName=1.6.1
```

- Build a universal APK, using splits `universalApk` or `bundletool build-apks --mode=universal`.
- Copy the outputs to:
  - `~/Downloads/Orbitara-1.6.1-release.apk`
  - `~/Downloads/Orbitara-1.6.1-release.aab`
- Check the AAB's signer:

  ```bash
  keytool -printcert -jarfile ~/Downloads/Orbitara-1.6.1-release.aab | grep SHA1
  ```

  It must be `5F:B9:37:24:…` (the upload key). If it isn't, stop and report.
- Install the release APK and run the regression pass below on it.

### Regression pass on the release APK

- **Home:** streak flame, no black corners, daily horoscope loads.
- **Explore:** overlays don't let taps through.
- **Ask:**
  - free user: gpt-4o-mini;
  - Pro with Deep Reading: gpt-4o;
  - Deep Reading resets to off on every tab visit;
  - the question icon and popup, category routing, and the Love gate that opens Your person.
- **Your person:** save, the pencil confirm, and the 2-changes-in-15-days limit, after which the partner change paywall opens.
- **Paywalls:** Pro, Natal PDF, Compatibility, Your 2027 and Partner change.
  - Real prices only, and none shown until they load.
  - Yearly is marked "Most popular" with the "Save X%" badge.
  - Restore, Terms and Privacy links are present.
  - Light and dark both look right.
- **Paid reports:** the writing arrives, then the preview (3 pages free), then Download works.
- **Profile:** account state, restore purchases, delete account.

## 4. Report back

- The build and test results, and every fix you made (file plus one line).
- The table from step 2 with pass or fail for each row, and every `GOOGLE_SIGNIN_CONFIG` line you saw.
- The APK and AAB paths, sizes, SHA-256, and the AAB signer's SHA-1.
- The regression pass results, with screenshots in `review_screens/qa_round6/`.

---

## For Adarsh: left before launch (these are yours, not Antigravity's)

1. **Play App Signing key.** After the first AAB upload, open Play Console › Test and release › App integrity › App signing. Copy the **App signing key** SHA-1 and SHA-256 and add both to Firebase for `com.orbitara.astrology`, then download `google-services.json` again.
   - Without this step, Google sign-in fails for everyone who installs from Play, even though it works on the sideloaded APK.
2. **Google sign-in console checks:**
   - Firebase › Authentication › Sign-in method: Google is **Enabled** and a support email is set.
   - Google Cloud › OAuth consent screen: status **In production**, or your testers added as test users.
3. **Products.** Create these in Play Console, then add them to RevenueCat:
   - `orbitara_pro_weekly`, `orbitara_pro_monthly`, `orbitara_pro_annual`, with entitlement `pro` and an offering holding the three packages;
   - `orbitara_natal_chart_lifetime`;
   - `orbitara_compatibility_report` (consumable);
   - `orbitara_forecast_2027`;
   - `orbitara_partner_change` (consumable).
4. **App Check.** Register the Play Integrity provider. Once the release build shows valid tokens in the App Check metrics, set `APPCHECK_REQUIRED=true` and redeploy the functions.
5. **Store listing:**
   - short and full description;
   - feature graphic;
   - screenshots (send the raw ones and I'll make the agency-grade set);
   - privacy policy URL;
   - Data safety form;
   - content rating;
   - target audience 18+.
6. **Back up the keystore.** Put `app/keystore.jks` and its passwords somewhere safe, off this Mac.
7. **Closed test.** At least 12 testers opted in for 14 days in a row, then apply for production.
