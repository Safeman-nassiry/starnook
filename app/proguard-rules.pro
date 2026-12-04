# StarNook Release ProGuard / R8 Rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.starnook.app.**$$serializer { *; }
-keepclassmembers class com.starnook.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.starnook.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room Database Entities & DAOs
-keep class com.starnook.app.data.local.** { *; }
-dontwarn androidx.room.**

# MapLibre Native SDK & Annotations
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Coil 3 & OkHttp
-dontwarn coil3.**
-dontwarn okhttp3.**
-dontwarn okio.**

# WorkManager & ExifInterface
-keepnames class * extends androidx.work.ListenableWorker
-keepclassmembers class * extends androidx.work.WorkerParameters { *; }
-dontwarn androidx.work.**
-keep class com.starnook.app.core.** { *; }
-keep class com.starnook.app.data.repository.VerifiedBackupEnvelope { *; }

# Google Play Core In-App Review KTX compile-time annotation
-dontwarn com.google.android.gms.common.annotation.NoNullnessRewrite
