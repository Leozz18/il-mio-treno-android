# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class it.ilmiotreno.app.**$$serializer { *; }
-keepclassmembers class it.ilmiotreno.app.** {
    *** Companion;
}
-keepclasseswithmembers class it.ilmiotreno.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**

# Android 16+ Notification.ProgressStyle accessed via reflection on API 36+
# when compiled against SDK 35 (safe no-op fallback on older SDKs).
-dontwarn android.app.Notification$ProgressStyle
-dontwarn android.app.Notification$ProgressStyle$Segment
-dontwarn android.app.Notification$ProgressStyle$Point
-keepclassmembers class android.app.Notification$Builder {
    public android.app.Notification$Builder setRequestPromotedOngoing(boolean);
    public android.app.Notification$Builder setShortCriticalText(java.lang.CharSequence);
}

# Koin
-keep class org.koin.** { *; }
-dontwarn org.koin.**
