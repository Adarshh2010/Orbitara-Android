package com.orbitara.astrology.data

import android.app.Application
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Debug App Check provider.
 *
 * Play Integrity cannot attest a locally-signed debug build, so development would be
 * blocked outright by the release provider. The debug provider prints a token to logcat
 * on first run which must be registered in the Firebase console (App Check > Apps >
 * Manage debug tokens) for local builds to reach the backend.
 *
 * This lives in `src/debug` so it cannot reach a production binary — see the release
 * variant of this file for why that separation matters rather than a runtime branch.
 */
object AppCheckInstaller {
    fun install(application: Application) {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            DebugAppCheckProviderFactory.getInstance()
        )
    }
}
