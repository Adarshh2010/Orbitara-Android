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

        // Must run before any backend call so requests carry x-client-id and are
        // throttled per user rather than per shared carrier IP. Cheap and synchronous:
        // it only stores the application context.
        ClientIdProvider.initialize(this)

        // Before any backend call, and before the RevenueCat early-return below: a build
        // with no billing key still talks to the backend, and without this the requests
        // would carry no attestation. Cheap and non-blocking — installing the provider
        // does not itself fetch a token.
        AppCheckProvider.initialize(this)

        // Housekeeping first, and before the RevenueCat early-return below — a missing
        // billing key must not also mean the cache grows forever. Off the main thread:
        // this opens an encrypted prefs file and reads every key.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            UserManager.pruneStaleDailyCache(this@CosmicApplication)
            FirebaseAuthTokenProvider.uid()
            BackendApiClient.refreshAccountState()
        }

        if (BuildConfig.REVENUECAT_API_KEY == "NO_API_KEY" || BuildConfig.REVENUECAT_API_KEY.isBlank()) {
            return
        }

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
        FirebaseAuth.getInstance().currentUser?.uid
            ?.takeIf { it.isNotBlank() }
            ?.let(configuration::appUserID)
        Purchases.configure(configuration.build())

    }
}
