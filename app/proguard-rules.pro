# R8 / ProGuard Optimization Rules for TiviPro

# Android Components
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Application
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider

# Keep ViewModels
-keep public class * extends androidx.lifecycle.ViewModel

# Keep Data Models and JSON DTOs
-keep class com.tivipro.model.** { *; }
-keep class com.tivipro.data.trakt.** { *; }
-keepclassmembers class * {
    @com.squareup.moshi.Json *;
    @com.squareup.moshi.JsonClass *;
}

# Preserve Reflection & Annotation Attributes
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Moshi & Retrofit
-dontwarn com.squareup.moshi.**
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}

# Media3 & OkHttp
-dontwarn okhttp3.**
-dontwarn androidx.media3.**

# WorkManager & Room (requerido internamente por WorkManager)
-keep class * extends androidx.room.RoomDatabase
-keep class androidx.work.impl.WorkDatabase { *; }
-keep class androidx.work.impl.**_Impl { *; }
-dontwarn androidx.room.**
-dontwarn androidx.work.**
