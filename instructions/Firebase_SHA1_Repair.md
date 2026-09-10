# Firebase SHA-1 / Google Sign-In Repair Instructions

This guide provides the exact steps required to fix the authentication regression ("Google Sign-In isn't set up for this build yet") caused by missing SHA-1/SHA-256 fingerprints in the Firebase Console. Since the agent does not have access to your Firebase Console, Google Cloud Console, or keystore passwords, follow these exact instructions to complete the setup.

## 1. Extract the Release Keystore Fingerprints
You must extract the actual SHA-1 and SHA-256 fingerprints from the keystore used to sign the production AAB.
1. Locate your release keystore (e.g., `release.keystore` or `orbitara.jks`).
2. Run the `keytool` command to print the certificates:
   ```bash
   keytool -list -v -keystore path/to/your/release.keystore -alias your_key_alias
   ```
3. Enter the keystore password.
4. Note down the **SHA-1** and **SHA-256** certificate fingerprints.

## 2. Add Fingerprints to Firebase Console
1. Go to the [Firebase Console](https://console.firebase.google.com/).
2. Select the **Orbitara** project.
3. Click the gear icon next to "Project Overview" and select **Project settings**.
4. Scroll down to the **Your apps** section and select the Orbitara Android app (`com.orbitara.astrology`).
5. Under "SHA certificate fingerprints", click **Add fingerprint**.
6. Paste the **SHA-1** fingerprint and click Save.
7. Click **Add fingerprint** again, paste the **SHA-256** fingerprint, and click Save.

## 3. Verify Google Cloud OAuth Client
When you add the SHA-1 to Firebase, it automatically provisions an OAuth 2.0 Client ID in Google Cloud. Let's verify it:
1. Go to the [Google Cloud Console -> Credentials](https://console.cloud.google.com/apis/credentials).
2. Look under "OAuth 2.0 Client IDs".
3. Verify there is an "Android client for com.orbitara.astrology" matching your new SHA-1 fingerprint.
4. Verify the **Web client (auto created by Google Service)** is present (this is the `default_web_client_id` used by Credential Manager in the code).

## 4. Re-download google-services.json
1. In the Firebase Console (Project settings > Your apps), click **google-services.json** to download the updated file.
2. Replace the existing file in your Android project at `app/google-services.json`.

## 5. Build and Verify
1. Clean the project and build the Release AAB/APK:
   ```bash
   ./gradlew clean
   ./gradlew assembleRelease
   ```
2. Install the release APK on a physical test device.
3. Tap "Continue with Google".
4. The Google Sign-In flow should now execute successfully without the SHA-1 setup warning.
