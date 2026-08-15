# ============================================================================
# Crash reporting
# ============================================================================
# Without these, every Crashlytics stack trace from a release build arrives with
# no file and no line number — the crashes you actually ship with become the ones
# you cannot read. `-renamesourcefileattribute` keeps that from leaking original
# file names into the binary: the attribute is emitted as the literal "SourceFile"
# and the real name is recovered from the uploaded mapping file.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Generic signatures and annotations. kotlinx.serialization resolves element types
# reflectively at runtime, and a stripped Signature attribute turns List<Planet>
# into a raw List — which fails at parse time, in release only.
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

# ============================================================================
# kotlinx.serialization
# ============================================================================
-keepclassmembers class * {
    @kotlinx.serialization.SerialName <fields>;
}
-keep,allowobfuscation,allowshrinking @kotlinx.serialization.Serializable class *
-keepclassmembers class * {
    *** Companion;
}
-keepclassmembers class * {
    *** serializer(...);
}

# ============================================================================
# App data layer
# ============================================================================
# Deliberately broad. This package mixes @Serializable API models (KundliData,
# ZodiacData, PlanetTransitStory) with plain logic objects (SubscriptionManager,
# BillingManager) in one namespace, so a narrower rule risks stripping a model
# field and breaking JSON parsing in release only — the exact failure a debug
# build cannot reveal.
#
# The cost is that the monetization classes ship with readable names, which makes
# static tampering easier to attempt. It does not make it succeed: entitlement is
# decided by RevenueCat receipt verification and re-reconciled on every launch, so
# patching a local boolean grants nothing that survives the next handleCustomerInfo.
#
# Narrowing this to only the @Serializable models is worth doing, but it must be
# validated against a real release build with live API responses before it lands.
-keep class com.orbitara.astrology.data.** { *; }

# ============================================================================
# WorkManager — intentionally absent
# ============================================================================
# The app no longer depends on androidx.work (see the note in app/build.gradle.kts).
# If it is ever reintroduced, restore:
#
#   -keep class * extends androidx.work.ListenableWorker { public <init>(...); }
#
# Workers are instantiated reflectively — WorkManager persists the worker's class NAME
# as a string in its own database and calls Class.forName on it at execution time. R8 is
# free to pick a different obfuscated name on the next release, at which point periodic
# work already scheduled on a user's device fails to instantiate: the feature stops
# silently for everyone who upgrades, while a fresh install works perfectly.

# ============================================================================
# Third-party SDKs
# ============================================================================
-keep class com.revenuecat.purchases.** { *; }
-keep class com.google.firebase.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# ============================================================================
# Reflective entry points
# ============================================================================
# Enum valueOf() is called reflectively by kotlinx.serialization when deserialising an
# enum-typed field.
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

-keepclassmembers class * implements android.os.Parcelable {
    public static final ** CREATOR;
}

# ============================================================================
# Warning suppression
# ============================================================================
# OkHttp compiles against optional BouncyCastle/Conscrypt/OpenJSSE providers and
# Animal Sniffer annotations that are absent on Android. These are OkHttp's own
# documented warnings, not unresolved references in this app.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
