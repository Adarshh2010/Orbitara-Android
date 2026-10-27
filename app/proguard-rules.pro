# Preserves line numbers and stack traces in Crashlytics and Play Console. The R8 mapping file
# travels inside the AAB and the Crashlytics plugin uploads it, so renamed frames read normally.
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

-keepclassmembers class androidx.startup.** { *; }
-keep class androidx.work.** { *; }
-keepclassmembers class androidx.work.** { *; }
-keep class androidx.room.** { *; }
-keepclassmembers class androidx.room.** { *; }
-keep class * extends androidx.work.ListenableWorker { *; }
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class androidx.savedstate.** { *; }
-keepclassmembers class androidx.savedstate.** { *; }
-keep class androidx.lifecycle.** { *; }
-keepclassmembers class androidx.lifecycle.** { *; }

# ============================================================================
# Orbitara Application Core (CRITICAL for Stability, Reflection & Navigation)
# ============================================================================
# Preserves all app classes, navigation routes, models, serializers, and entry points.
-keep class com.orbitara.astrology.** { *; }
-keepclassmembers class com.orbitara.astrology.** { *; }
-dontwarn com.orbitara.astrology.**

# Firestore maps these DTOs through property names and a no-argument constructor.
-keep class com.orbitara.astrology.data.NatalChartData { *; }
-keep class com.orbitara.astrology.data.PlanetPosition { *; }

# ============================================================================
# AndroidX Navigation 3 & NavigationKeys (CRITICAL for App Launch)
# ============================================================================
-keep interface androidx.navigation3.runtime.NavKey { *; }
-keep class * implements androidx.navigation3.runtime.NavKey { *; }
-keep class androidx.navigation3.** { *; }
-keepclassmembers class androidx.navigation3.** { *; }

# ============================================================================
# Compose Runtime
# ============================================================================
-keep class androidx.compose.runtime.** { *; }
-keepclassmembers class androidx.compose.runtime.** { *; }

# ============================================================================
# kotlinx.serialization
# ============================================================================
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keep @kotlinx.serialization.Serializable class * { *; }
-keep class * implements kotlinx.serialization.KSerializer { *; }
-keepclassmembers class * {
    *** Companion;
}
-keepclassmembers class * {
    *** serializer(...);
}
-keepclassmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class *$$serializer { *; }
-keepclassmembers class *$$serializer { *; }
-keep class * implements kotlinx.serialization.internal.GeneratedSerializer { *; }
-keepclassmembers class * implements kotlinx.serialization.internal.GeneratedSerializer { *; }

# ============================================================================
# Kotlin Coroutines
# ============================================================================
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# ============================================================================
# RevenueCat SDK
# ============================================================================
-keep class com.revenuecat.purchases.** { *; }
-keepclassmembers class com.revenuecat.purchases.** { *; }
-dontwarn com.revenuecat.purchases.**

# ============================================================================
# Firebase & Google Play Services
# ============================================================================
-keep class com.google.firebase.** { *; }
-keepclassmembers class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

-keep class com.google.android.gms.** { *; }
-keepclassmembers class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**

-keep class com.google.android.libraries.identity.googleid.** { *; }
-keepclassmembers class com.google.android.libraries.identity.googleid.** { *; }
-dontwarn com.google.android.libraries.identity.googleid.**

# ============================================================================
# RootBeer (Native Root Detection)
# ============================================================================
-keep class com.scottyab.rootbeer.** { *; }
-keepclassmembers class com.scottyab.rootbeer.** { *; }
-dontwarn com.scottyab.rootbeer.**

# ============================================================================
# Play Integrity & App Check
# ============================================================================
-keep class com.google.firebase.appcheck.playintegrity.** { *; }
-keepclassmembers class com.google.firebase.appcheck.playintegrity.** { *; }

# ============================================================================
# Reflective entry points & Enums
# ============================================================================
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
    public static **[] entries;
    public static ** getEntries();
}
-keep enum * { *; }

-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

-keep class * implements java.io.Serializable { *; }

# ============================================================================
# Media3 / ExoPlayer (CRITICAL - prevents reflection crash on startup audio/video)
# ============================================================================
-keep class androidx.media3.exoplayer.** { *; }
-keep class androidx.media3.common.** { *; }
-keep class androidx.media3.ui.** { *; }
-keep class androidx.media3.extractor.** { *; }
-keep class androidx.media3.datasource.** { *; }
-keep class androidx.media3.decoder.** { *; }
-dontwarn androidx.media3.**

# ============================================================================
# Lottie Animations (CRITICAL - JSON reflection deserialization)
# ============================================================================
-keep class com.airbnb.lottie.** { *; }
-dontwarn com.airbnb.lottie.**

# ============================================================================
# Glance AppWidget (CRITICAL - RemoteViews workers & receivers)
# ============================================================================
-keep class androidx.glance.** { *; }
-keepclassmembers class androidx.glance.** { *; }
-dontwarn androidx.glance.**

# ============================================================================
# Play In-App Review & Install Referrer
# ============================================================================
-keep class com.google.android.play.core.review.** { *; }
-keep class com.google.android.play.core.common.** { *; }
-dontwarn com.google.android.play.core.review.**
-keep class com.android.installreferrer.** { *; }
-dontwarn com.android.installreferrer.**

# ============================================================================
# Security Crypto & Google Tink (EncryptedSharedPreferences)
# ============================================================================
-keep class androidx.security.crypto.** { *; }
-keep class com.google.crypto.tink.** { *; }
-keepclassmembers class * extends com.google.crypto.tink.shaded.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn androidx.security.crypto.**
-dontwarn com.google.crypto.tink.**

# ============================================================================
# CameraX
# ============================================================================
-keep class androidx.camera.core.** { *; }
-keep class androidx.camera.camera2.** { *; }
-keep class androidx.camera.lifecycle.** { *; }
-keep class androidx.camera.view.** { *; }
-dontwarn androidx.camera.**

# ============================================================================
# Credential Manager
# ============================================================================
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** {
  *;
}

# ============================================================================
# Google Maps Compose & OkHttp
# ============================================================================
-keep class com.google.maps.android.** { *; }
-keepclassmembers class com.google.maps.android.** { *; }
-dontwarn com.google.maps.android.**
-dontwarn okhttp3.**
-dontwarn okio.**

# ============================================================================
# Warning suppression
# ============================================================================
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.codehaus.mojo.animal_sniffer.**

# Persisted journal work must retain its class name across app updates.
-keep class com.orbitara.astrology.data.JournalSyncWorker { *; }
