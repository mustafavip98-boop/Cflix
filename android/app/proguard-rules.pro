# Keep Kotlin Serialization generated serializers & descriptors
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontnote kotlinx.serialization.SerializationKt
-keep,includedescriptorclasses class com.ciflix.app.**$$serializer { *; }
-keepclassmembers class com.ciflix.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.ciflix.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.ciflix.app.update.UpdateManifest { *; }

# OkHttp / Okio (keep public runtime surface for dynamically loaded CS3 plugins)
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-keep class okio.** { *; }
-keep interface okio.** { *; }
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

# Kotlin Standard Library & Coroutines APIs resolved dynamically by .cs3 DEX plugins
-keep class kotlin.Metadata { *; }
-keep class kotlin.Unit { *; }
-keep class kotlin.Pair { *; }
-keep class kotlin.Triple { *; }
-keep class kotlin.TuplesKt { *; }
-keep class kotlin.Result { *; }
-keep class kotlin.Result$** { *; }
-keep class kotlin.ResultKt { *; }
-keep class kotlin.Lazy { *; }
-keep class kotlin.LazyKt* { *; }
-keep class kotlin.ExceptionsKt* { *; }
-keep class kotlin.StandardKt* { *; }
-keep class kotlin.PreconditionsKt* { *; }
-keep class kotlin.NumbersKt* { *; }
-keep class kotlin.KotlinNothingValueException { *; }
-keep class kotlin.NotImplementedError { *; }
-keep enum kotlin.* { *; }
-keep class kotlin.collections.** { *; }
-keep interface kotlin.collections.** { *; }
-keep class kotlin.text.** { *; }
-keep interface kotlin.text.** { *; }
-keep class kotlin.ranges.** { *; }
-keep interface kotlin.ranges.** { *; }
-keep class kotlin.sequences.** { *; }
-keep interface kotlin.sequences.** { *; }
-keep class kotlin.comparisons.** { *; }
-keep class kotlin.enums.** { *; }
-keep interface kotlin.enums.** { *; }
-keep class kotlin.io.** { *; }
-keep class kotlin.math.** { *; }
-keep class kotlin.random.** { *; }
-keep class kotlin.time.** { *; }
-keep class kotlin.coroutines.** { *; }
-keep interface kotlin.coroutines.** { *; }
-keep class kotlin.jvm.** { *; }
-keep interface kotlin.jvm.** { *; }
-keep class kotlin.reflect.** { *; }
-keep interface kotlin.reflect.** { *; }
-keep class kotlinx.coroutines.** { *; }
-keep interface kotlinx.coroutines.** { *; }
-keep class kotlinx.serialization.** { *; }
-keep interface kotlinx.serialization.** { *; }
