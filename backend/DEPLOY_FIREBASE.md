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

These live in Google Secret Manager and are never exposed to the client app. The
astrology credentials are required: without them the app has no source of real
chart data, and it will show pre-generated fallback content instead.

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
firebase functions:secrets:set BACKEND_API_KEY
```

`BACKEND_API_KEY` is a transitional credential only — see Step 4.

```bash
firebase functions:secrets:set REVENUECAT_WEBHOOK_SECRET
```

```bash
firebase functions:secrets:set REVENUECAT_SECRET_KEY
```

```bash
firebase functions:secrets:set PUSH_ADMIN_SECRET
```

`PUSH_ADMIN_SECRET` is only for trusted notification automation. Send it as
`x-push-admin-secret`; never include it in the Android app.

---

### Step 3: Deploy functions and Firestore rules

The rules are not optional. They are what stops one user writing Pro entitlement
or credits into another user's document, and what stops a user granting themselves
Pro by editing their own backup. Deploying functions without them leaves the
database open.

Run both test suites first. The API tests boot every route against an in-memory
database; the rules tests run `firestore.rules` in the real Firestore emulator (needs Java).

```bash
(cd functions && npm test)
(cd rules-test && npm install && npm test)
firebase deploy --only functions,firestore:rules
```

**Streak milestones and existing users.** Milestone rewards are now paid against the
number of distinct days the server has seen each account open the app
(`users/{uid}/progress/streak`). Accounts created before `STREAK_TRACKING_LAUNCH`
(default `2026-10-01T00:00:00Z`) get a one-time seed from their account age, capped by
the streak their device reports, so people mid-streak at deploy time are not reset.
Set `STREAK_TRACKING_LAUNCH` to the actual deploy date if it differs.

**Rules are an allowlist.** Clients may write only `fcmToken` and `lastTokenUpdate` on
their own `users/{uid}` document. Add a field to `clientWritableUserKeys()` in
`firestore.rules` before shipping any app version that writes a new one, or the write
will be refused.

---

### Step 4: Enable App Check enforcement (required before public release)

`BACKEND_API_KEY` is compiled into the APK. Anyone who downloads the app from Play
can unzip it and read the key, so on its own it does not identify a caller — it
only adds a step. App Check replaces it with a per-device Play Integrity
attestation that cannot be extracted from the binary.

1. In the Firebase console, open **App Check** and register the Android app with
   the **Play Integrity** provider.
2. For local development, run a debug build once and copy the debug token it
   prints to logcat into **App Check > Apps > Manage debug tokens**.
3. Deploy a build of the app that sends `X-Firebase-AppCheck` (any build from this
   revision onward does) and confirm in the function logs that requests are
   arriving with valid tokens.
4. Only then close the legacy path — add this line to `backend/functions/.env`:

```properties
APPCHECK_REQUIRED=true
```

and redeploy:

```bash
firebase deploy --only functions
```

Once set, a request with no valid App Check token is rejected with 401 and the
embedded key stops being sufficient.

Do not set `APPCHECK_REQUIRED=true` before step 3 is confirmed working: it will
reject every request from every installed client, including released ones.

---

### Endpoint URL

Deployment prints the production HTTPS URL:
`https://us-central1-YOUR_FIREBASE_PROJECT_ID.cloudfunctions.net/api`

Put it in the Android project's `local.properties` (git-ignored):

```properties
BACKEND_URL=https://us-central1-YOUR_FIREBASE_PROJECT_ID.cloudfunctions.net/api
```
