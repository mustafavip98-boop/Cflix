# Keep Kotlin Serialization generated serializers & descriptors
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.ciflix.app.**$$serializer { *; }
-keepclassmembers class com.ciflix.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.ciflix.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.ciflix.app.update.UpdateManifest { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**

# CloudStream CS3 Runtime Compatibility Layer (loaded dynamically by DexClassLoader)
-keep class com.lagradost.** { *; }
-keep interface com.lagradost.** { *; }
-keep enum com.lagradost.** { *; }
-keep class org.jsoup.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-keep class androidx.preference.** { *; }
-keep class androidx.fragment.app.** { *; }
-keep class com.google.android.material.bottomsheet.** { *; }
-dontwarn org.jsoup.**
-dontwarn com.fasterxml.jackson.**
