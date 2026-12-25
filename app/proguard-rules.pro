# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class edu.zzu.campushelper.**$$serializer { *; }
-keepclassmembers class edu.zzu.campushelper.** {
    *** Companion;
}
-keepclasseswithmembers class edu.zzu.campushelper.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Google ML Kit Text Recognition
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.odml.**
