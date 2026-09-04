package com.orbitara.astrology

import android.app.Application
import com.orbitara.astrology.data.AppCheckProvider
import com.orbitara.astrology.data.ClientIdProvider
import com.orbitara.astrology.data.FirebaseAuthTokenProvider
import com.orbitara.astrology.data.BackendApiClient
import com.orbitara.astrology.data.UserManager
import com.google.firebase.auth.FirebaseAuth
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class CosmicApplication : Application() {
    override fun onCreate() {
        super.onCreate()

        // Explicitly initialize Firebase if not already initialized
        try {
            com.google.firebase.FirebaseApp.initializeApp(this)
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "FirebaseApp initialize failed", e)
        }

        // Must run before any backend call so requests carry x-client-id and are
        // throttled per user rather than per shared carrier IP. Cheap and synchronous:
        // it only stores the application context.
        try {
            ClientIdProvider.initialize(this)
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "ClientIdProvider initialize failed", e)
        }

        // Before any backend call, and before the RevenueCat early-return below: a build
        // with no billing key still talks to the backend, and without this the requests
        // would carry no attestation. Cheap and non-blocking — installing the provider
        // does not itself fetch a token.
        try {
            AppCheckProvider.initialize(this)
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "AppCheckProvider initialize failed", e)
        }

        // Housekeeping first, and before the RevenueCat early-return below — a missing
        // billing key must not also mean the cache grows forever. Off the main thread:
        // this opens an encrypted prefs file and reads every key.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                UserManager.pruneStaleDailyCache(this@CosmicApplication)
                FirebaseAuthTokenProvider.uid()
                BackendApiClient.refreshAccountState()
            } catch (e: Throwable) {
                android.util.Log.e("CosmicApplication", "Startup background housekeeping failed", e)
            }
        }

        if (BuildConfig.REVENUECAT_API_KEY == "NO_API_KEY" || BuildConfig.REVENUECAT_API_KEY.isBlank()) {
            return
        }

        try {
            if (BuildConfig.DEBUG) {
                Purchases.logLevel = LogLevel.DEBUG
                if (BuildConfig.REVENUECAT_API_KEY.startsWith("test_")) {
                    android.util.Log.w("CosmicApplication",
                        "RevenueCat is configured with a TEST STORE key ('test_...'). " +
                        "Purchases will be simulated. Products must be configured in the " +
                        "RevenueCat Test Store dashboard, or use a 'goog_…' key for real " +
                        "Google Play purchases.")
                }
            }
            val configuration = PurchasesConfiguration.Builder(this, BuildConfig.REVENUECAT_API_KEY)
            try {
                FirebaseAuth.getInstance().currentUser?.uid
                    ?.takeIf { it.isNotBlank() }
                    ?.let(configuration::appUserID)
            } catch (_: Throwable) {}
            Purchases.configure(configuration.build())
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "RevenueCat configure failed", e)
        }
    }
}
