# Libraries ship their own consumer rules. Do not keep entire SDKs or disable R8.
-keepattributes SourceFile,LineNumberTable,Signature,*Annotation*,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile

# Firestore maps these two DTOs through property names and a no-argument constructor.
-keep,allowoptimization class com.orbitara.astrology.data.NatalChartData { *; }
-keep,allowoptimization class com.orbitara.astrology.data.PlanetPosition { *; }

# Navigation keys can be stored as Java Serializable in saved activity state.
# Preserve their names and fields across obfuscated releases; @SerialName also pins JSON names.
-keep,allowoptimization class com.orbitara.astrology.** implements androidx.navigation3.runtime.NavKey { *; }

# kotlinx.serialization supplies rules for ordinary companions/generated serializers.
# Keep named companion accessors used by reflective serializer lookup.
-keepclassmembers class com.orbitara.astrology.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Optional TLS providers referenced by OkHttp, absent from Android's classpath.
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**

# WorkManager persists class names in its database across app upgrades.
-keepnames class com.orbitara.astrology.** extends androidx.work.ListenableWorker
-keepclassmembers class com.orbitara.astrology.** extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
