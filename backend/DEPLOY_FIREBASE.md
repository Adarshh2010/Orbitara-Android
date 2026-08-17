# Deploying the Orbitara backend

Run every command below from the `backend/` directory.

---

### Step 1: Firebase CLI and login

```bash
npm install -g firebase-tools
```

```bash
firebase login
```

---

### Step 2: Set the server-side secrets

These live in Google Secret Manager and are never exposed to the client app. The v2
function declarations explicitly bind them at runtime. Missing astrology credentials
make live chart endpoints return an unavailable response; they never generate substitute
planetary positions.

```bash
firebase functions:secrets:set OPENROUTER_API_KEY
```

```bash
firebase functions:secrets:set GEMINI_API_KEY
```

```bash
firebase functions:secrets:set ASTROLOGY_CLIENT_ID
```

```bash
firebase functions:secrets:set ASTROLOGY_CLIENT_SECRET
```

```bash
firebase functions:secrets:set REVENUECAT_WEBHOOK_SECRET
```

```bash
firebase functions:secrets:set REVENUECAT_SECRET_KEY
```

```bash
firebase functions:secrets:set ADMOB_REWARDED_AD_UNIT_ID
```

Set the rewarded ad unit's server-side verification callback in AdMob to:
`https://us-central1-YOUR_FIREBASE_PROJECT_ID.cloudfunctions.net/api/admob-reward`.

---

### Step 3: Deploy functions and Firestore rules

The rules are not optional. They are what stops one user writing Pro entitlement
or credits into another user's document, and what stops a user granting themselves
Pro by editing their own backup. Deploying functions without them leaves the
database open.

```bash
firebase deploy --only functions,firestore:rules
```

---

### Step 4: Verify mandatory App Check (required before public release)

Orbitara does not ship a shared backend key. The API requires a per-device App Check
attestation backed by Play Integrity.

1. In the Firebase console, open **App Check** and register the Android app with
   the **Play Integrity** provider.
2. For local development, run a debug build once and copy the debug token it
   prints to logcat into **App Check > Apps > Manage debug tokens**.
3. Deploy a build of the app that sends `X-Firebase-AppCheck` (any build from this
   revision onward does) and confirm in the function logs that requests are
   arriving with valid tokens.
4. Redeploy and verify that requests without App Check return 401:

```bash
firebase deploy --only functions
```

App Check is enforced in code; there is no environment flag or shared-key bypass. Do not deploy
this backend until step 3 is confirmed working, because clients without valid attestation are
intentionally rejected with 401.

---

### Endpoint URL

Deployment prints the production HTTPS URL:
`https://us-central1-YOUR_FIREBASE_PROJECT_ID.cloudfunctions.net/api`

Put it in the Android project's `local.properties` (git-ignored):

```properties
BACKEND_URL=https://us-central1-YOUR_FIREBASE_PROJECT_ID.cloudfunctions.net/api
```
