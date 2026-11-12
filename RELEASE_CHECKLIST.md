# Orbitara — Play Store release checklist

Everything here is **console-side**: it cannot be fixed by changing code in this
repository, and the app is not shippable until each item is done. Verified against the
working tree, `app/keystore.jks` and `app/google-services.json` on 2026-08-08.

Package: `com.orbitara.astrology` · Firebase project: `astrocat-22bb8`

---

## 1. Signing certificates registered with Firebase — BLOCKER

Google Sign-In and Play Integrity both match the calling app by *package name +
signing certificate SHA-1*. A certificate that is not registered does not fail loudly;
sign-in just returns an error the user reads as "the app is broken".

Current state of `app/google-services.json`:

| Package | Registered SHA-1 | Status |
| --- | --- | --- |
| `com.orbitara.astrology` | `5FB93724968C2966A282149F25A74E33478EE2C0` | Correct — this is the release upload key in `app/keystore.jks`, alias `orbitara` |
| `com.example.cosmicpath` | `D2D0FA6469F2DD8C6D941CAD8CB4C60590FCEF3F` | Dead package from before the rename. Harmless, but this is the *debug* certificate, registered against a package that no longer exists |

### 1a. Play App Signing certificate — required before public release

New apps are uploaded as an AAB and Google **re-signs them with its own key**. The
certificate that reaches users' devices is therefore *not* the one in
`app/keystore.jks`, and its SHA-1 is not registered anywhere yet. Until it is, Google
Sign-In fails for every production user and Play Integrity cannot attest the app.

1. Upload the AAB to the Play Console (internal testing track is enough).
2. **Release → Setup → App signing** → copy both the SHA-1 and SHA-256 of the
   *app signing key certificate* (not the upload key certificate).
3. Firebase console → Project settings → `com.orbitara.astrology` → **Add fingerprint**
   → add both.
4. Download the regenerated `google-services.json` and replace `app/google-services.json`.
   Do not hand-edit that file; the console rewrites it.
5. Rebuild and re-upload.

### 1b. Debug certificate — blocks development, not release

There is no SHA-1 registered for `com.orbitara.astrology` matching the local debug
keystore, so Google Sign-In fails on every debug build. (This is the most likely reason
the legacy `GoogleSignInClient` fallback exists — see `app/build.gradle.kts:218`.)

Add this fingerprint to `com.orbitara.astrology` in the Firebase console:

```
D2:D0:FA:64:69:F2:DD:8C:6D:94:1C:AD:8C:B4:C6:05:90:FC:EF:3F
```

`~/.android/debug.keystore` is per-developer. Each machine that needs working sign-in on
a debug build must add its own, obtained with:

```bash
keytool -list -v -keystore ~/.android/debug.keystore -storepass android -alias androiddebugkey
```

---

## 2. Release keystore custody — BLOCKER if lost

`app/keystore.jks` (alias `orbitara`, valid to 2053-12-22) is the **upload key**. If it
is lost, no further update to this listing can ever be published; recovery requires a
Play Support key reset. It is git-ignored along with its passwords in
`local.properties`.

- [ ] Backed up off this machine, encrypted, in at least two locations
- [ ] `RELEASE_STORE_PASSWORD` / `RELEASE_KEY_PASSWORD` stored in a password manager
- [ ] Play App Signing enrolment confirmed (gives Google the distribution key, so only
      the upload key is irreplaceable)

---

## 3. App Check enforcement — BLOCKER

`BACKEND_API_KEY` is compiled into the release APK and can be read by anyone who unzips
the download, so on its own it authenticates nothing. The staged rollout — register the
Play Integrity provider, confirm tokens are arriving, only then set
`APPCHECK_REQUIRED=true` — is written up in `backend/DEPLOY_FIREBASE.md` step 4.

The Play Integrity provider also needs the **SHA-256** from item 1a. Registering only
the SHA-1 leaves attestation failing.

- [ ] App Check registered with the Play Integrity provider
- [ ] Function logs confirm valid tokens from a production build
- [ ] `APPCHECK_REQUIRED=true` set and redeployed

---

## 4. RevenueCat product configuration

The app reads every price from the store; nothing is hardcoded. Each identifier below
must exist in RevenueCat *and* in the Play Console, or the corresponding paywall shows
no price and the purchase button does nothing.

| Constant (`data/SubscriptionManager.kt`) | Value | Play product type |
| --- | --- | --- |
| `PREMIUM_ENTITLEMENT_ID` | `pro` | Subscription (monthly + annual) |
| `NATAL_CHART_ENTITLEMENT_ID` | `natal_chart` | — entitlement |
| `NATAL_CHART_PRODUCT_ID` | `orbitara_natal_chart_lifetime` | One-time, **non-consumable** |
| `COMPAT_REPORT_PRODUCT_ID` | `orbitara_compatibility_report` | One-time, **consumable** |

`orbitara_compatibility_report` being a *consumable* is what makes repeat purchases
possible; if it is configured as non-consumable, a user can buy exactly one extra report
ever and the second purchase is rejected by Play.

### The annual subscription product id must contain "annual" or "year"

`BillingManager.handleCustomerInfo` decides the size of the monthly credit grant by
string-matching the entitlement's product identifier
(`app/.../data/BillingManager.kt:298`):

```kotlin
val isAnnual = productId.contains("annual") || productId.contains("year") ||
    _yearlyProductDetails.value?.product?.id?.lowercase() == productId
```

An annual product named e.g. `orbitara_pro_12mo` matches neither substring. The fallback
comparison against the resolved yearly package covers it *only* once offerings have
loaded — on a cold start where the entitlement is known from cache but offerings are not
yet fetched, it does not. The subscriber then receives 300 credits a month instead of the
360 the paywall promised.

This fails toward under-granting, so it is not a revenue leak — but it is a promise the
listing makes and the app does not keep. Name the annual product with `annual` or `year`
in the identifier.

---

## 5. Store listing and policy

- [ ] Privacy policy URL live and reachable (required: the app collects birth date,
      birth time, birth location and camera images)
- [ ] Data safety form matches the table "Play Data Safety answers" in
      `docs/audit/production-audit-2026-11-09.md`: name and email; birth date, time and
      place (as "Other info", **not** Location; the app never reads device location);
      purchase history; palm photo (processed, not stored); questions and answers
      ("Other in-app messages"); journal entries and reading reports; app interactions;
      crash logs and diagnostics; device IDs (FCM, App Check). Audio: **not** collected
      (Android's speech recognizer returns text only). Encrypted in transit; deletion
      in-app and on the web. Nothing is shared.
- [ ] Ads declaration set to **No** (Orbitara is 100% ad-free)
- [ ] Content rating questionnaire completed
- [ ] Target audience: not directed to children (personalised astrology content)
- [ ] Zero ads SDKs or advertising identifiers needed

---

## 6. Version bump before each upload

`app/build.gradle.kts` currently declares `versionCode = 2`, `versionName = "1.0"` —
correct for the first submission. Play rejects any subsequent upload that does not
increase `versionCode`.

---

## 7. Local build verification — not performed in this repo's audit sandbox

Gradle could not be executed during the code audit: the sandbox denies local socket
binding, which the Gradle daemon requires. The following were therefore **never run**
and must pass on a real machine before upload. Nothing below is known-broken; it is
unverified.

```bash
./gradlew :app:testReleaseUnitTest
```

```bash
./gradlew :app:lintRelease
```

```bash
./gradlew :app:bundleRelease
```

Then install the release build on a physical device and confirm, at minimum: Google
sign-in, one rewarded-ad grant, one purchase in a Play licence-tester account, and
restore-purchases on a second device.
