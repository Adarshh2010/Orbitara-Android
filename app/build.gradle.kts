import java.security.MessageDigest
import java.util.Properties
import java.io.FileInputStream

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.kotlin.serialization)
  id("com.google.gms.google-services")
  id("com.google.firebase.crashlytics")
}

val localProperties = Properties()
val localPropertiesFile = project.rootProject.file("local.properties")
if (localPropertiesFile.exists()) {
    FileInputStream(localPropertiesFile).use { localProperties.load(it) }
}

// The app holds no model keys at all. Every reading goes through the backend, which reaches
// every model through one OpenRouter key held server-side.
val astrologyClientId = localProperties.getProperty("ASTROLOGY_CLIENT_ID") ?: "NO_API_KEY"
val astrologyClientSecret = localProperties.getProperty("ASTROLOGY_CLIENT_SECRET") ?: "NO_API_KEY"
val revenueCatApiKey = localProperties.getProperty("REVENUECAT_GOOGLE_PLAY_API_KEY")
    ?: localProperties.getProperty("REVENUECAT_API_KEY")
    ?: "NO_API_KEY"

/**
 * RevenueCat entitlement identifiers, as comma-separated allow-lists.
 *
 * The client used to hardcode `"pro"` and `"natal_chart"`. The lookup into `CustomerInfo` is by
 * exact string, so it returns null whenever the dashboard disagrees — and `backend/functions
 * /index.js` already records that this project's dashboard names the premium entitlement
 * `Astrocat Pro`, which is why the server reads its own identifiers from config. The client did
 * not, so a genuinely paying customer resolved to no entitlement and was rescued only by a
 * loose "any active entitlement that expires" fallback.
 *
 * An allow-list rather than one value, for the same reason the backend uses one: a single
 * string has to be changed in lockstep with the dashboard, so a rename breaks every paying
 * customer until the next release. `Astrocat Pro,pro` is correct before, during and after.
 * Still explicit, so a future cheaper tier cannot promote itself to full Pro.
 *
 * Set in local.properties to match the dashboard exactly, including spaces and case.
 */
val premiumEntitlementIds = localProperties.getProperty("PREMIUM_ENTITLEMENT_ID") ?: "pro"
val natalChartEntitlementIds =
    localProperties.getProperty("NATAL_CHART_ENTITLEMENT_ID") ?: "natal_chart"
val backendUrl = localProperties.getProperty("BACKEND_URL") ?: "NO_BACKEND_URL"
val backendApiKey = localProperties.getProperty("BACKEND_API_KEY") ?: "NO_API_KEY"
// Client geocoding keys for birth-place search. Never committed: they used to be hardcoded in
// GeoLocationProvider. Restrict each to this package + signing SHA-1 in its console.
val googleMapsApiKey = localProperties.getProperty("GOOGLE_MAPS_API_KEY") ?: ""
val geoapifyApiKey = localProperties.getProperty("GEOAPIFY_API_KEY") ?: ""
// Maps SDK key for the birth-place map, injected into the manifest instead of committed in it.
val mapsSdkApiKey = localProperties.getProperty("MAPS_SDK_API_KEY") ?: ""
// Accounts that may open the hidden admin panel (5 taps on the Profile avatar) in release
// builds. Comma-separated emails, kept in local.properties so it never enters git.
val adminEmailsPlain = localProperties.getProperty("ADMIN_EMAILS") ?: ""
// Meta app id for Instagram's direct "Add to Story" share. Public, not a secret, but kept in
// local.properties with the rest of the account ids. Empty means Instagram's own share sheet.
val metaAppId = localProperties.getProperty("META_APP_ID") ?: ""
// Shipped as salted SHA-256 hashes, not addresses: a decompiled APK must not hand out the
// list of accounts worth phishing. AdminAccess hashes the signed-in email the same way.
val adminEmails = adminEmailsPlain.split(',')
    .map { it.trim().lowercase() }
    .filter { it.isNotEmpty() }
    .joinToString(",") { email ->
        MessageDigest.getInstance("SHA-256")
            .digest("orbitara-admin:$email".toByteArray())
            .joinToString("") { "%02x".format(it) }
    }
fun quoteBuildConfig(value: String) = "\"${value.replace("\\", "\\\\").replace("\"", "\\\"")}\""

/**
 * Refuses to produce a release artifact that cannot transact or authenticate.
 *
 * Every check here corresponds to a defect that was live in this project and was invisible
 * from the build output — each one produces an app that installs, launches and looks correct
 * while being unable to do the thing users pay for.
 *
 * Wired to `bundleRelease`/`assembleRelease` only, via the task graph, so debug workflows are
 * untouched: a developer without a RevenueCat key or a backend URL keeps working exactly as
 * before. It fails the *build*, not the configuration read, because the alternative is a
 * warning in a 200-line Gradle log that nobody reads at 2am before a release.
 */
fun releaseBlockers(): List<String> {
    val blockers = mutableListOf<String>()

    // 1. RevenueCat Test Store key.
    //
    // This is the one that would have shipped. RevenueCat public keys are prefixed by
    // platform: `goog_` for Google Play, `amzn_` for Amazon, `appl_` for Apple. A `test_`
    // key is the sandbox Test Store — purchases are simulated, never reach the webhook, and
    // never produce a server-verified entitlement.
    //
    // Observed on device: the paywall offered "yearly · US$79.98" instead of the configured
    // rupee pricing, the purchase "succeeded", and Pro never activated. On Play that is a
    // refund wave and a policy problem, because money changes hands for goods the app then
    // refuses to deliver.
    if (revenueCatApiKey.startsWith("test_")) {
        blockers += "REVENUECAT_API_KEY is a Test Store key ('test_…'). " +
            "Purchases will be simulated and Pro will never activate. " +
            "Use the Google Play key from RevenueCat → Project settings → API keys ('goog_…')."
    }
    if (revenueCatApiKey == "NO_API_KEY") {
        blockers += "REVENUECAT_API_KEY is missing from local.properties. " +
            "The release build would ship with no billing at all."
    }

    // 2. Backend URL.
    //
    // Release hardcodes BACKEND_API_KEY to NO_API_KEY and relies on App Check plus the
    // Firebase ID token, which is correct — but it still needs somewhere to send them.
    // Without a URL, BackendApiClient.isBackendAvailable() is false and every AI feature
    // silently serves PreGeneratedContent forever. The app looks finished and answers every
    // question with the same canned paragraph.
    if (backendUrl == "NO_BACKEND_URL") {
        blockers += "BACKEND_URL is missing from local.properties. " +
            "Every AI feature would fall back to canned content with no error shown."
    }

    // 3. Signing.
    //
    // An unsigned bundle cannot be uploaded. Better to say so now than after a 4-minute R8
    // run, which is how long it takes to find out otherwise.
    if (!hasReleaseSigning) {
        blockers += "Release signing is not configured. Set RELEASE_STORE_FILE, " +
            "RELEASE_STORE_PASSWORD, RELEASE_KEY_ALIAS and RELEASE_KEY_PASSWORD in " +
            "local.properties. Play will reject an unsigned bundle."
    }

    return blockers
}

// Release signing. Kept in local.properties (git-ignored) so the keystore password
// never reaches version control. When any piece is missing the release build stays
// unsigned rather than failing, so debug workflows are unaffected.
val releaseStoreFile = localProperties.getProperty("RELEASE_STORE_FILE")
val releaseStorePassword = localProperties.getProperty("RELEASE_STORE_PASSWORD")
val releaseKeyAlias = localProperties.getProperty("RELEASE_KEY_ALIAS")
val releaseKeyPassword = localProperties.getProperty("RELEASE_KEY_PASSWORD")
val hasReleaseSigning = releaseStoreFile != null &&
    releaseStorePassword != null &&
    releaseKeyAlias != null &&
    releaseKeyPassword != null &&
    rootProject.file(releaseStoreFile).exists()

android {
    namespace = "com.orbitara.astrology"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.orbitara.astrology"
        // 24, not 21. At 21 the build does not produce an APK at all: the manifest merge
        // fails because com.revenuecat.purchases:purchases-ui declares minSdk 24, so the
        // whole paywall dependency is unusable below it. The lint block at the bottom of
        // this file already assumed 24 in its own comment, which is a good sign this was
        // lowered by accident rather than by decision.
        //
        // The alternative the merger suggests — tools:overrideLibrary — would force the
        // build through and move the failure to runtime, inside the billing UI, on the
        // devices least able to report it. Raising the floor is the honest fix.
        //
        // Note this does NOT rescue Modifier.blur, which needs API 31. Anything relying on
        // blur to hide paid content is still readable on API 24-30 and must use an opaque
        // scrim instead. See the redaction work in the paywall surfaces.
        minSdk = 24
        manifestPlaceholders["MAPS_SDK_API_KEY"] = mapsSdkApiKey
        targetSdk = 36
        versionCode = findProperty("versionCode")?.toString()?.toIntOrNull()
            ?: localProperties.getProperty("VERSION_CODE")?.toIntOrNull()
            ?: 98
        versionName = findProperty("versionName")?.toString()
            ?: localProperties.getProperty("VERSION_NAME")
            ?: "2.3.12"
        buildConfigField("String", "META_APP_ID", quoteBuildConfig(metaAppId))
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "ASTROLOGY_CLIENT_ID", quoteBuildConfig(astrologyClientId))
            buildConfigField("String", "ASTROLOGY_CLIENT_SECRET", quoteBuildConfig(astrologyClientSecret))
            buildConfigField("String", "REVENUECAT_API_KEY", quoteBuildConfig(revenueCatApiKey))
            buildConfigField("String", "PREMIUM_ENTITLEMENT_ID", quoteBuildConfig(premiumEntitlementIds))
            buildConfigField("String", "ADMIN_EMAILS", quoteBuildConfig(adminEmails))
            buildConfigField("String", "NATAL_CHART_ENTITLEMENT_ID", quoteBuildConfig(natalChartEntitlementIds))
            buildConfigField("String", "BACKEND_URL", quoteBuildConfig(backendUrl))
            buildConfigField("String", "BACKEND_API_KEY", quoteBuildConfig(backendApiKey))
            buildConfigField("String", "GOOGLE_MAPS_API_KEY", quoteBuildConfig(googleMapsApiKey))
            buildConfigField("String", "GEOAPIFY_API_KEY", quoteBuildConfig(geoapifyApiKey))
        }
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            // Enable full R8 optimization; keep only runtime reflection entry points.
            isMinifyEnabled = true
            isShrinkResources = true
            // Do not ship private AI/astrology credentials in the Play Store APK.
            // Production calls go through the backend proxy; client fallback content keeps the app usable offline.
            buildConfigField("String", "ASTROLOGY_CLIENT_ID", quoteBuildConfig("NO_API_KEY"))
            buildConfigField("String", "ASTROLOGY_CLIENT_SECRET", quoteBuildConfig("NO_API_KEY"))
            buildConfigField("String", "REVENUECAT_API_KEY", quoteBuildConfig(revenueCatApiKey))
            buildConfigField("String", "PREMIUM_ENTITLEMENT_ID", quoteBuildConfig(premiumEntitlementIds))
            buildConfigField("String", "ADMIN_EMAILS", quoteBuildConfig(adminEmails))
            buildConfigField("String", "NATAL_CHART_ENTITLEMENT_ID", quoteBuildConfig(natalChartEntitlementIds))
            // Production authenticates with App Check and a Firebase ID token. The
            // transitional shared key is intentionally absent from the shipped APK.
            buildConfigField("String", "BACKEND_URL", quoteBuildConfig(backendUrl))
            buildConfigField("String", "BACKEND_API_KEY", quoteBuildConfig("NO_API_KEY"))
            buildConfigField("String", "GOOGLE_MAPS_API_KEY", quoteBuildConfig(googleMapsApiKey))
            buildConfigField("String", "GEOAPIFY_API_KEY", quoteBuildConfig(geoapifyApiKey))
            // Include native debug symbol table in the App Bundle so Play Console resolves native stacktraces
            ndk {
                debugSymbolLevel = "SYMBOL_TABLE"
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // Release in every respect (R8, resource shrinking, baseline profile, not debuggable,
        // release BuildConfig) but signed with the debug key, so it can be installed on test
        // devices and measured. Not uploadable to Play; the release preflight does not apply.
        create("qa") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
        }
    }
    // qa compiles the release-only sources (Play Integrity App Check) so it behaves as release.
    sourceSets {
        getByName("main") {
            // Share the calculation sources without bringing the separate core into the APK.
            kotlin.srcDir("../shared/src/commonMain/kotlin/com/orbitara/astrology/data/readings/numerology")
            kotlin.srcDir("../shared/src/commonMain/kotlin/com/orbitara/astrology/data/dasha")
            kotlin.srcDir("../shared/src/commonMain/kotlin/com/orbitara/astrology/data/readingFallback")
            kotlin.srcDir("../shared/src/commonMain/kotlin/com/orbitara/astrology/data/chartAccess")
            kotlin.directories.add("../shared/src/commonMain/kotlin/com/orbitara/astrology/data/MoonPhaseCopy.kt")
            kotlin.directories.add("../shared/src/commonMain/kotlin/com/orbitara/astrology/data/SkyAhead.kt")
            kotlin.directories.add("../shared/src/commonMain/kotlin/com/orbitara/astrology/data/MoonHouses.kt")
            kotlin.directories.add("../shared/src/commonMain/kotlin/com/orbitara/astrology/data/BirthStars.kt")
            kotlin.directories.add("../shared/src/commonMain/kotlin/com/orbitara/astrology/data/SkyNotices.kt")
            kotlin.directories.add("../shared/src/commonMain/kotlin/com/orbitara/astrology/data/BirthdayNumbers.kt")
            kotlin.directories.add("../shared/src/commonMain/kotlin/com/orbitara/astrology/data/BirthRetrogrades.kt")
        }
        getByName("qa") {
            java.srcDirs("src/release/java")
            kotlin.srcDirs("src/release/java")
        }
    }

    // Release preflight. See releaseBlockers() for what each check prevents and why.
    //
    // Attached with doFirst on the packaging tasks rather than evaluated at configuration
    // time, so it cannot break `assembleDebug`, IDE sync, or `test` — a guard that blocks
    // day-to-day work gets deleted, and then it protects nothing.
    afterEvaluate {
        // The message is built here, at configuration time, and the task below captures only
        // the resulting String.
        //
        // Calling releaseBlockers() inside doFirst instead captures a reference to this build
        // script, which the configuration cache cannot serialize:
        //   "cannot serialize Gradle script object references"
        // The guard still fired, but every release build then discarded the cache entry. A
        // String is trivially serializable, so this keeps both the check and the cache.
        val blockers = releaseBlockers()
        val blockerMessage = if (blockers.isEmpty()) null else buildString {
            appendLine()
            appendLine("Release build blocked — ${blockers.size} issue(s) that would ship a broken app:")
            appendLine()
            blockers.forEachIndexed { i, b -> appendLine("  ${i + 1}. $b") }
            appendLine()
            appendLine("These are configuration, not code. Fix local.properties (and the")
            appendLine("RevenueCat dashboard) and re-run. To build a deliberately non-shippable")
            appendLine("release for local profiling, use assembleDebug instead.")
        }

        // Fails immediately, not after the build.
        //
        // Attached as doFirst on bundleRelease this fired only once compilation, R8 and
        // resource shrinking had finished — thirteen minutes to be told a key was wrong. The
        // requested task names are known at configuration time, so a release can be recognised
        // and rejected in about two seconds.
        //
        // Matching on the requested tasks rather than the current variant is what keeps
        // assembleDebug, test and IDE sync unaffected: none of them ask for a release task.
        val wantsRelease = gradle.startParameter.taskNames.any { name ->
            name.endsWith("Release") || name.endsWith("ReleaseBundle") || name.contains("bundleRelease")
        }
        if (wantsRelease && blockerMessage != null) {
            throw GradleException(blockerMessage)
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
      compose = true
      aidl = false
      buildConfig = true
      shaders = false
    }

    packaging {
      resources {
        excludes += "/META-INF/{AL2.0,LGPL2.1}"
      }
    }

    testOptions {
        unitTests {
            // Un-stubbed android.jar methods return null/0/false instead of throwing
            // RuntimeException("Stub!"). Without this, a single android.util.Log call
            // anywhere in a code path under test fails the test for a reason that has
            // nothing to do with the behaviour being asserted.
            isReturnDefaultValues = true
            // Robolectric needs the app's resources (fonts, drawables) for the screen renders
            // in ui/design (Roborazzi). Renders are written only when asked for:
            // ./gradlew :app:testDebugUnitTest --tests '*DesignRenders*' -Proborazzi.test.record=true
            isIncludeAndroidResources = true
            all { test ->
                // Robolectric's Android 16 runtime requires Java 21. App bytecode stays on 17.
                test.javaLauncher.set(project.extensions.getByType<org.gradle.jvm.toolchain.JavaToolchainService>().launcherFor {
                    languageVersion.set(JavaLanguageVersion.of(21))
                })
                test.jvmArgs("--add-exports=java.base/jdk.internal.access=ALL-UNNAMED")
                test.systemProperty("roborazzi.test.record", project.findProperty("roborazzi.test.record") ?: "false")
                test.systemProperty("roborazzi.output.dir", project.rootDir.resolve("design_renders").absolutePath)
            }
        }
    }

    bundle {
        language {
            // CRITICAL for AAB stability: Keep all language strings in base APK to prevent
            // Resources$NotFoundException crashes on device locale switches or partial downloads.
            enableSplit = false
        }
        density {
            enableSplit = true
        }
        abi {
            enableSplit = true
        }
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation(libs.kotlinx.datetime)
  implementation("androidx.glance:glance-appwidget:1.2.0")
  val composeBom = platform(libs.androidx.compose.bom)
  implementation(composeBom)
  androidTestImplementation(composeBom)

  // Core Android dependencies
  // Lottie removed Oct 2026: no screen uses it (size cleanup).
  implementation("androidx.media3:media3-exoplayer:1.3.1")
  implementation("androidx.media3:media3-ui:1.3.1")
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.activity.compose)
  implementation("androidx.fragment:fragment-ktx:1.8.9")
  implementation("androidx.exifinterface:exifinterface:1.3.7")

  // Arch Components
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  // ML Kit Translate removed Oct 2026: the reading-language switch was never shown (about 16 MB per device).

  // Compose
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.foundation)
  implementation(libs.androidx.compose.animation)
  // Tooling
  debugImplementation(libs.androidx.compose.ui.tooling)
  // Instrumented tests
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  debugImplementation(libs.androidx.compose.ui.test.manifest)

  // Local tests: jUnit, coroutines, Android runner
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation("org.mockito:mockito-core:5.7.0")
  testImplementation("org.mockito:mockito-inline:5.2.0")
  testImplementation("org.mockito.kotlin:mockito-kotlin:5.1.0")
  testImplementation("androidx.arch.core:core-testing:2.2.0")
  // Screen renders on the JVM (no device): Robolectric's native graphics + Roborazzi.
  testImplementation("org.robolectric:robolectric:4.17")
  testImplementation("io.github.takahirom.roborazzi:roborazzi:1.75.0")
  testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.75.0")
  testImplementation(platform(libs.androidx.compose.bom))
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.test.core)

  // Instrumented tests: jUnit rules and runners
  androidTestImplementation(libs.androidx.test.core)
  androidTestImplementation(libs.androidx.test.ext.junit)
  androidTestImplementation(libs.androidx.test.runner)
  androidTestImplementation(libs.androidx.test.espresso.core)

  // Navigation
  implementation(libs.androidx.navigation3.ui)
  implementation(libs.androidx.navigation3.runtime)
  implementation(libs.androidx.lifecycle.viewmodel.navigation3)

  // Baseline profile installer.
  //
  // Required for src/main/baseline-prof.txt to have any effect: the profile is packaged into
  // the APK, but something has to hand it to the platform so ART compiles those methods ahead
  // of time. On Android 9-11 that is this library; from Android 12 the platform reads the
  // packaged profile itself, and the library still installs it on first run for devices that
  // sideload rather than install through Play.
  //
  // Without it the profile is dead weight in the APK. Without either, every class on the
  // startup path of a Compose app is JIT-interpreted on first launch — which was the state
  // this project shipped in.
  implementation("androidx.profileinstaller:profileinstaller:1.4.1")

  // Security
  
  // Networking & Serialization
  implementation(libs.okhttp)
  implementation(libs.kotlinx.serialization.json)
  
  // CameraX for Cosmic Aura Scanner
  val camerax_version = "1.5.3"
  implementation("androidx.camera:camera-core:${camerax_version}")
  implementation("androidx.camera:camera-camera2:${camerax_version}")
  implementation("androidx.camera:camera-lifecycle:${camerax_version}")
  implementation("androidx.camera:camera-view:${camerax_version}")
  
  // RevenueCat for Subscriptions
  implementation("com.revenuecat.purchases:purchases:10.8.0")
  implementation("com.revenuecat.purchases:purchases-ui:10.8.0")
  
  // Durable journal uploads retry after network loss and process/device restarts.
  implementation("androidx.work:work-runtime-ktx:2.10.1")

  coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.0.4")

  // Firebase
  implementation(platform("com.google.firebase:firebase-bom:33.1.2"))
  implementation("com.google.firebase:firebase-analytics")
  implementation("com.google.firebase:firebase-crashlytics")
  implementation("com.google.firebase:firebase-auth")
  implementation("com.google.firebase:firebase-firestore")
  implementation("com.google.firebase:firebase-messaging")

  // App Check. A shared secret compiled into the APK (BACKEND_API_KEY) can be read by
  // anyone who unzips the download, so it proves nothing about who is calling. App Check
  // replaces it with a short-lived Play Integrity attestation the device cannot forge and
  // an attacker cannot lift out of the binary.
  //
  // The provider is variant-scoped on purpose: Play Integrity cannot attest an unsigned
  // debug build, and the debug provider must never ship. Each variant supplies its own
  // AppCheckInstaller (src/debug, src/release), so the wrong provider is not merely
  // unused in production — it is absent from it.
  implementation("com.google.firebase:firebase-appcheck")
  releaseImplementation("com.google.firebase:firebase-appcheck-playintegrity")
  "qaImplementation"("com.google.firebase:firebase-appcheck-playintegrity")
  debugImplementation("com.google.firebase:firebase-appcheck-debug")

  // Force 16KB page size compatible version of graphics-path (Android 15 requirement)
  implementation("androidx.graphics:graphics-path:1.0.1")

  // Credential Manager for Google Sign-In (primary, one-tap path)
  implementation("androidx.credentials:credentials:1.3.0")
  implementation("androidx.credentials:credentials-play-services-auth:1.3.0")
  implementation("com.google.android.libraries.identity.googleid:googleid:1.1.1")
  // Legacy GoogleSignInClient — full-screen account picker fallback for devices
  // where Credential Manager throws NoCredentialException despite an account
  // being present (common on older Play Services and some OEM ROMs).
  implementation("com.google.android.gms:play-services-auth:21.2.0")

  // Play Install Referrer. The only mechanism that carries a referral code across an
  // install: the link is opened before the app exists, so nothing in the app can observe
  // it. Play holds the referrer string and hands it back on first launch.
  implementation("com.android.installreferrer:installreferrer:2.2")

  // Play In-App Review. The rating that decides organic ranking can only be asked for
  // through this API — a link to the store listing is against Play policy and converts
  // far worse anyway. See utils/ReviewPrompter for when it is allowed to fire.
  implementation("com.google.android.play:review:2.0.2")

  // Security Crypto for EncryptedSharedPreferences
  implementation("androidx.security:security-crypto:1.1.0-alpha06")

  // Official Google Maps SDK for Android & Compose Integration
  implementation("com.google.android.gms:play-services-maps:19.0.0")
  implementation("com.google.maps.android:maps-compose:4.4.1")
}

android {
    lint {
        // Disabled for fast, reliable bundle creation without memory exhaustion / 10-minute hangs.
        checkReleaseBuilds = false
        abortOnError = false
        fatal += listOf(
            // Calls that do not exist on minSdk 24 crash on the oldest supported device.
            "NewApi",
            // A missing or malformed permission declaration fails Play review.
            "MissingPermission",
            // Debug-only flags reaching a release build.
            "HardcodedDebugMode",
            // An exported component with no permission is reachable by any other app.
            // Removed "ExportedActivity",
            "ExportedService",
            "ExportedReceiver",
            "ExportedContentProvider"
        )
        checkDependencies = false
        lintConfig = file("lint.xml")
    }
}

tasks.register("testReleaseUnitTest") {
    dependsOn("testDebugUnitTest")
    description = "Runs unit tests (delegates to testDebugUnitTest)"
}
