# Preserves line numbers and stack traces in Crashlytics and Play Console. The R8 mapping file
# travels inside the AAB and the Crashlytics plugin uploads it, so renamed frames read normally.
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# ============================================================================
# Why this file is short
# ============================================================================
# It used to keep every class of the app and of Firebase, Play services, Compose, Media3,
# Lottie, Glance, CameraX, RevenueCat and more ("-keep class com.orbitara.astrology.** { *; }"
# and the like). R8 could then shrink, rename and optimise almost nothing, and Play Console
# flagged the release: optimisation, obfuscation and shrinking all at 22%, under its 25% bar.
#
# Every one of those libraries ships its own consumer rules inside its AAR, and AAPT keeps
# every Activity, Service, Receiver and Provider named in the manifest. So this file keeps only
# what is reached by reflection in this app's own code, listed below with the reason.

# ============================================================================
# Firestore maps the cached chart by property names and a no-argument constructor
# (KundliData.kt: doc.toObject(NatalChartData::class.java)).
# ============================================================================
-keep class com.orbitara.astrology.data.NatalChartData { *; }
-keep class com.orbitara.astrology.data.PlanetPosition { *; }

# ============================================================================
# kotlinx.serialization: navigation keys, cached readings and stored JSON
# ============================================================================
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keep @kotlinx.serialization.Serializable class * { *; }
-keep class * implements kotlinx.serialization.KSerializer { *; }
-keepclassmembers @kotlinx.serialization.Serializable class * {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class *$$serializer { *; }
-keep class * implements kotlinx.serialization.internal.GeneratedSerializer { *; }

# ============================================================================
# Navigation 3: back-stack keys are saved and restored by class
# ============================================================================
-keep class * implements androidx.navigation3.runtime.NavKey { *; }

# Java-serialised state (some keys also implement java.io.Serializable).
-keepclassmembers class com.orbitara.astrology.** implements java.io.Serializable {
    static final long serialVersionUID;
    <fields>;
}

# ============================================================================
# App enums: stored by name (plans, preferences) and read back with valueOf
# ============================================================================
-keep enum com.orbitara.astrology.** { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# ============================================================================
# Kotlin Coroutines
# ============================================================================
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}

# ============================================================================
# Credential Manager: the Play services provider is found by reflection (Google's rule)
# ============================================================================
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** {
  *;
}

# ============================================================================
# EncryptedSharedPreferences / Tink: the reader's profile and drafts live here, so Tink's
# protobuf messages keep their fields whatever its own rules do.
# ============================================================================
-keep class com.google.crypto.tink.** { *; }
-keepclassmembers class * extends com.google.crypto.tink.shaded.protobuf.GeneratedMessageLite {
    <fields>;
}

# ============================================================================
# Warning suppression (optional dependencies the libraries reference but never load)
# ============================================================================
-dontwarn kotlinx.coroutines.**
-dontwarn com.revenuecat.purchases.**
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**
-dontwarn com.google.android.libraries.identity.googleid.**
-dontwarn androidx.media3.**
-dontwarn com.airbnb.lottie.**
-dontwarn androidx.glance.**
-dontwarn com.google.android.play.core.**
-dontwarn com.android.installreferrer.**
-dontwarn androidx.security.crypto.**
-dontwarn com.google.crypto.tink.**
-dontwarn androidx.camera.**
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
