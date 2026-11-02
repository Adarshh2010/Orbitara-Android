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
        com.orbitara.astrology.data.ChartCacheManager.initialize(this)
        // The real logo for printed charts and report PDFs (a 320x248 PNG).
        try {
            com.orbitara.astrology.utils.BrandLogo.prepare(this)
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "BrandLogo prepare failed", e)
        }

        // Global safety net: ensure non-fatal background thread crashes do not terminate the process,
        // and record any fatal exceptions to logcat and disk for post-mortem diagnostics.
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            android.util.Log.e("CosmicApplication", "FATAL CRASH on thread ${thread.name}", throwable)
            try {
                val crashFile = java.io.File(filesDir, "last_crash.log")
                crashFile.writeText("Thread: ${thread.name}\n${android.util.Log.getStackTraceString(throwable)}")
            } catch (_: Throwable) {}
            // If the crash occurred on an asynchronous background thread (e.g. coroutines, OkHttp, WorkManager),
            // prevent taking down the entire UI process unless it's on the main thread.
            if (thread.name != "main" && !thread.name.contains("main", ignoreCase = true)) {
                android.util.Log.w("CosmicApplication", "Recovered from background thread crash on ${thread.name}")
                // Swallowed so a background failure does not take the app down, but never
                // silently: without this, Crashlytics (whose handler sits behind this one)
                // never saw a background crash, so they were invisible in production.
                runCatching {
                    com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance().apply {
                        setCustomKey("recovered_thread", thread.name)
                        recordException(throwable)
                    }
                }
                return@setDefaultUncaughtExceptionHandler
            }
            defaultHandler?.uncaughtException(thread, throwable)
        }

        // Explicitly initialize Firebase if not already initialized
        try {
            com.google.firebase.FirebaseApp.initializeApp(this)
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "FirebaseApp initialize failed", e)
        }

        com.orbitara.astrology.data.JournalCloudSync.initialize(this)

        // Must run before any backend call so requests carry x-client-id and are
        // throttled per user rather than per shared carrier IP. Cheap and synchronous:
        // it only stores the application context.
        try {
            com.orbitara.astrology.theme.ThemePreferences.init(this)
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "ThemePreferences initialize failed", e)
        }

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

        // Control Center: public app config (flags, maintenance, forced update, paywall copy)
        // and batched ops telemetry. Both are non-blocking: they read their small caches and
        // network on a background dispatcher, and default to current behaviour when offline.
        try {
            com.orbitara.astrology.data.RemoteAppConfig.initialize(this)
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "RemoteAppConfig initialize failed", e)
        }
        try {
            com.orbitara.astrology.data.PublishedLibrary.initialize(this)
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "PublishedLibrary initialize failed", e)
        }
        try {
            com.orbitara.astrology.data.OpsTelemetry.initialize(this)
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "OpsTelemetry initialize failed", e)
        }

        // Report artwork (engraving plates, paper grain, typefaces) loads lazily from this.
        try {
            com.orbitara.astrology.utils.report.ReportArt.init(this)
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "ReportArt init failed", e)
        }

        // Initialize UI sound pool for interactive micro-haptics (without background music)
        try {
            com.orbitara.astrology.utils.SoundEffectEngine.init(this)
        } catch (e: Throwable) {
            android.util.Log.e("CosmicApplication", "SoundEffectEngine initialize failed", e)
        }

        // Housekeeping first, and before the RevenueCat early-return below — a missing
        // billing key must not also mean the cache grows forever. Off the main thread:
        // this opens an encrypted prefs file and reads every key.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // English by default everywhere; a saved Profile language takes precedence.
                UserManager.ensureDefaultLanguage(this@CosmicApplication)
                UserManager.removePersistedAskHistory(this@CosmicApplication)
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
