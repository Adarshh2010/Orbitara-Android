# Orbitara setup and release guide

Orbitara uses one production architecture: Android calls the authenticated Firebase Functions
backend; private AI and astronomy credentials remain in Google Secret Manager. There is no
supported direct-from-Android provider path.

## Android development

Use JDK 17, then add only public/client configuration to the git-ignored `local.properties`:

```properties
BACKEND_URL=https://us-central1-YOUR_PROJECT.cloudfunctions.net/api
REVENUECAT_API_KEY=goog_YOUR_PUBLIC_REVENUECAT_KEY
PREMIUM_ENTITLEMENT_ID=pro
NATAL_CHART_ENTITLEMENT_ID=natal_chart
```

Private Gemini, OpenRouter, and astrology-provider credentials do not belong in
`local.properties`; they are never compiled into either build variant.

Build and verify:

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :app:lintDebug
./gradlew :app:compileDebugAndroidTestKotlin
```

Debug builds use Firebase App Check's debug provider. Register the token printed to logcat in
Firebase Console > App Check > Apps > Manage debug tokens. Release uses Play Integrity.

## Backend development and deployment

The only backend package is `backend/functions`. Run package and Firebase commands from
`backend/` unless a command explicitly changes directory:

```bash
cd backend/functions
npm ci
cd ..
firebase emulators:start --only functions,firestore
```

For local emulation, put private values in git-ignored `backend/functions/.secret.local`.
Non-secret runtime settings can remain in `backend/functions/.env`.

Set every production secret in Google Secret Manager through Firebase:

```bash
firebase functions:secrets:set OPENROUTER_API_KEY
firebase functions:secrets:set GEMINI_API_KEY
firebase functions:secrets:set ASTROLOGY_CLIENT_ID
firebase functions:secrets:set ASTROLOGY_CLIENT_SECRET
firebase functions:secrets:set REVENUECAT_SECRET_KEY
firebase functions:secrets:set REVENUECAT_WEBHOOK_SECRET
firebase functions:secrets:set ADMOB_REWARDED_AD_UNIT_ID
```

The v2 HTTP and scheduled functions explicitly bind these secrets. Missing secrets fail the
affected operation closed.

Keep non-secret values in `backend/functions/.env`:

```properties
PREMIUM_ENTITLEMENT_ID=pro
NATAL_CHART_ENTITLEMENT_ID=natal_chart
GEMINI_MODEL=your-current-supported-flash-model
```

Deploy functions and rules together:

```bash
cd backend
firebase deploy --only functions,firestore:rules
```

App Check is mandatory in the backend. Register debug tokens for development and verify Play
Integrity before production rollout; the release APK contains no shared backend key or provider
credential.

Configure RevenueCat's webhook Authorization header as
`Bearer <REVENUECAT_WEBHOOK_SECRET>`. Configure AdMob rewarded SSV to
`https://us-central1-YOUR_PROJECT.cloudfunctions.net/api/admob-reward`.

## Release configuration

Add the signing properties to git-ignored `local.properties`:

```properties
RELEASE_STORE_FILE=/absolute/path/to/upload-key.jks
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=...
RELEASE_KEY_PASSWORD=...
```

The release Gradle preflight blocks Test Store RevenueCat keys, missing backend configuration,
and missing signing. Before rollout, verify purchase, cancellation, pending purchase, restore,
renewal, expiration, reinstall, and account-switch behavior with Play's license testers.

## Required console checks

- Firebase App Check enforcement is enabled for the Functions backend after Play Integrity is live.
- Firestore rules from `backend/firestore.rules` are deployed.
- RevenueCat entitlement identifiers exactly match Android and backend configuration.
- The RevenueCat webhook returns 2xx for a signed test event and 401 for a bad signature.
- The AdMob production unit matches `ADMOB_REWARDED_AD_UNIT_ID` on the server.
- Crashlytics, Analytics, and FCM use the production Firebase project.
