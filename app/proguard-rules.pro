# Keep kotlinx.serialization DTOs and generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.booknest.android.data.remote.**$$serializer { *; }
-keepclassmembers class com.booknest.android.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class com.booknest.android.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}
