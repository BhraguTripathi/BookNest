# Keep kotlinx.serialization DTOs, domain models, and generated serializers
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.booknest.android.**$$serializer { *; }
-keepclassmembers class com.booknest.android.data.remote.** {
    *** Companion;
}
-keepclasseswithmembers class com.booknest.android.data.remote.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.booknest.android.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.booknest.android.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class com.booknest.android.data.repository.** {
    *** Companion;
}
-keepclasseswithmembers class com.booknest.android.data.repository.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep WebView JavaScriptInterface bridge methods intact under R8
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Hilt assisted WorkManager workers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(...);
}
