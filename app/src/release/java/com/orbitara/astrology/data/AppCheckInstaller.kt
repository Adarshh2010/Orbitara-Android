package com.orbitara.astrology.data

import android.app.Application
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/**
 * Release App Check provider: Play Integrity.
 *
 * Play Integrity attests that the caller is a genuine, unmodified build of this app
 * installed from Play, on a device that passes integrity checks. That is the property
 * `BACKEND_API_KEY` was standing in for and could never actually provide — a string in
 * the APK is readable by anyone who downloads it, so it identified nothing.
 *
 * This class exists per variant rather than behind a `BuildConfig.DEBUG` branch so the
 * debug provider is not merely unreachable in production but absent from the binary.
 * A shipped debug provider would accept a registered debug secret as proof of integrity,
 * which is exactly the bypass this replaces.
 */
object AppCheckInstaller {
    fun install(application: Application) {
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
            PlayIntegrityAppCheckProviderFactory.getInstance()
        )
    }
}
