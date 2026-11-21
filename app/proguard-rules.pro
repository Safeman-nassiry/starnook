# StarNook Release ProGuard / R8 Rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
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
