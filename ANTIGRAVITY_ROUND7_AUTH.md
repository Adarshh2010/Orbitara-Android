# Antigravity round 7: login and sign-up that work in the Play (AAB) build

Project: `~/Downloads/Astrology 2`. There is a new commit on top of your `8d7ee84`, `9d853ef` and `becdff7`:

```
241a0e8 Auth: email login works with enumeration protection, login never creates or fakes an account, calm errors
```

It keeps your single-sheet flow. What it fixes:

1. **Email log in said "No account found" to real users.**
   - Cause: `fetchSignInMethodsForEmail` always returns an empty list when Firebase email-enumeration protection is on, which is the default for new projects.
   - Fix: the pre-check is removed and Firebase's own error decides.
2. **Google log in linked the anonymous session.** A brand-new Google account could therefore become an account through **Log in**. Log in now never links; only sign up does.
3. **`[16] Account reauth failed` was treated as a silent cancel.** The sheet closed and nothing happened.
   - This error comes after the person picks an account. On a Play-installed build it almost always means Google doesn't accept this build's signing key.
   - It is now logged with the signing SHA-1 and shown as an error.
   - Only Google's "too many cancelled prompts" cool-down opens the classic picker.
4. **Login invented a birth chart** (1 Jan 2000, 12:00, New Delhi) for an account without one, and uploaded it. That's fake data. The screen now returns to onboarding instead.
5. **Error text.** Release builds show calm sentences. The SHA-1 detail appears only in debug builds and in logcat (`GOOGLE_SIGNIN_CONFIG`).

## Rules

- Never print or commit `local.properties` or `backend/functions/.env`.
- Don't commit `TodayHeader.kt`, `WelcomeScreen.kt`, `review_screens/` or version bumps.
- **Firebase MCP: read-only.** Do not change any Firebase, Google Cloud or Play setting yourself. If something must change, stop and tell Adarsh exactly what and where.
- Never add fake or default profile data anywhere.

## 1. Build

```bash
./gradlew clean :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Fix compile errors with the smallest change. Don't bring back the `fetchSignInMethodsForEmail` pre-check or the fallback profile.

## 2. Check the configuration with Firebase MCP (read-only)

Report each of these:

1. **Registered fingerprints.** List the SHA-1 and SHA-256 certificates registered on the Android app `com.orbitara.astrology` (app id `1:707810943785:android:ead91e62e2ef88fe320d38`, project `astrocat-22bb8`).
2. **Google provider.** Confirm that Google is **enabled** under Authentication sign-in methods, and that Email/Password and Anonymous are enabled too.
3. **Enumeration protection.** Report whether email-enumeration protection is on. It's fine either way now.

## 3. Find the key the AAB is actually signed with

This is the real cause of "works in the APK, fails in the AAB". An AAB installed from Play is **re-signed by Google with the App Signing key**, which is not your upload key.

Build the bundle:

```bash
./gradlew :app:bundleRelease -PversionCode=44 -PversionName=1.6.1
keytool -printcert -jarfile app/build/outputs/bundle/release/app-release.aab | grep -E "SHA1|SHA256"
```

The bundle itself should be signed with the upload key, SHA-1 `5F:B9:37:24:…`.

**Test A: local AAB install (upload key).**

```bash
bundletool build-apks --bundle=app/build/outputs/bundle/release/app-release.aab \
  --output=/tmp/orbitara.apks --connected-device \
  --ks=<release keystore from the signing config> --ks-key-alias=<alias> \
  --ks-pass=<from local.properties; don't print it> --overwrite
bundletool install-apks --apks=/tmp/orbitara.apks
```

Run the test matrix in step 4.

**Test B: install from Play.**

1. If Adarsh has an internal-testing track, ask him to upload this AAB there. Don't upload it yourself.
2. Install it on the phone from the Play Store link.
3. Read the key the installed app is really signed with:

   ```bash
   adb shell pm path com.orbitara.astrology            # first line: package:/data/app/.../base.apk
   adb pull <that base.apk path> /tmp/play_base.apk
   keytool -printcert -jarfile /tmp/play_base.apk | grep -E "SHA1|SHA256"
   ```

4. Compare that SHA-1 with the list from step 2.1.
   - **If it's missing from Firebase, that is the whole bug.** Tell Adarsh to add both of these fingerprints to Firebase › Project settings › Android app `com.orbitara.astrology`:
     - that SHA-1;
     - the SHA-256 printed alongside it by the same `keytool` command.

     He should then download the new `google-services.json`, and you rebuild.
   - Either way, the phone's logcat shows it: after a failed Google attempt, look for `GOOGLE_SIGNIN_CONFIG … signingSha1=…`.

## 4. Test matrix

Run this on each build: debug, the local AAB (Test A) and the Play install (Test B).

Keep this running throughout:

```bash
adb logcat -s CosmicAuth:* | tee review_screens/qa_round7/auth_<build>.txt
```

Start each "new account" row from a Google account that has never used Orbitara. To reset between runs, delete that test user in Firebase Auth, but **only after asking Adarsh**, since that is production data.

| # | Flow | Expected |
|---|---|---|
| 1 | Onboarding → sign up → Continue with Google → new account | One sheet. Account created; lands on Home with the details entered during onboarding |
| 2 | Log out → Log in → Continue with Google → same account | One sheet. Home loads with their saved chart, never a default one |
| 3 | Log in → Google → an account with **no** Orbitara account | One sheet, then: "There's no Orbitara account for this Google account yet. Go back and slide to begin…". Nothing is created in Firebase Auth |
| 4 | Sign up → Google → an account that **already** exists | Signs them in; they land on Home with their existing chart |
| 5 | Dismiss the Google sheet | Nothing opens again, no error, and the button works right away |
| 6 | Double-tap the Google button | One sheet only |
| 7 | Email sign up (new), log out, email log in | Both work |
| 8 | Email log in, wrong password | "That email and password don't match. If you joined with Google, tap Continue with Google." |
| 9 | Email log in with an email that has no account | A clear, calm message. Never a raw Firebase error |
| 10 | Email sign up with an email that already exists | "An account with this email already exists. Please log in instead." |
| 11 | Forgot password | Confirmation shown |
| 12 | Airplane mode → Google, then email | Network message; both work once back online |
| 13 | Everything above in light and dark mode | Error text readable in both; spinner stops after every outcome |

Row 3 depends on how Firebase is set up. If the project uses "Create multiple accounts for each identity provider", or if deleting the temporary user fails, report exactly what you see.

Save screenshots to `review_screens/qa_round7/`.

## 5. Release outputs

Only once every row passes on Test A, and on Test B too if it was run:

```bash
./gradlew clean :app:assembleRelease :app:bundleRelease -PversionCode=44 -PversionName=1.6.1
```

- Build a universal APK, using splits `universalApk` or `bundletool build-apks --mode=universal`.
- Copy the outputs to:
  - `~/Downloads/Orbitara-1.6.1-release.apk`
  - `~/Downloads/Orbitara-1.6.1-release.aab`

## 6. Report back

- **Build results** and every fix you made (file plus one line).
- **Firebase MCP results:** the registered SHA-1/SHA-256 list, which providers are enabled, and whether enumeration protection is on.
- **Signing keys:**
  - the SHA-1 the AAB is signed with;
  - the SHA-1 of the Play-installed `base.apk`, and whether it is registered in Firebase.
- **The test matrix:** pass or fail for each row and each build, with every `GOOGLE_SIGNIN_CONFIG` line you saw.
- **Output files:** the APK and AAB paths, sizes and SHA-256.
