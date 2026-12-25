# Project-specific R8 / ProGuard keep rules for WatchVault

# Preserve generic signatures and annotations for Retrofit / Moshi / Coroutines
-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, AnnotationDefault

# Glance widget receivers & action callbacks (instantiated by reflection)
-keep class * extends androidx.glance.appwidget.GlanceAppWidget {
    public <init>();
}
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver {
    public <init>();
}
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# WorkManager Workers instantiated via reflection
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Firestore @Keep & @IgnoreExtraProperties models
-keep @androidx.annotation.Keep class com.example.model.** { *; }
-keepclassmembers class com.example.model.** {
    public <init>(...);
    <fields>;
}

# Moshi @JsonClass DTOs and Retrofit service interfaces
-keep @com.squareup.moshi.JsonClass class com.example.data.tmdb.** { *; }
-keep @com.squareup.moshi.JsonClass class com.example.data.backup.** { *; }
-keep class * extends com.squareup.moshi.JsonAdapter {
    public <init>(...);
}
-keep interface com.example.data.tmdb.TmdbApi { *; }
-keepclassmembers interface com.example.data.tmdb.TmdbApi { *; }
-keep interface com.example.data.backup.DriveApi { *; }
-keepclassmembers interface com.example.data.backup.DriveApi { *; }

# Keep YouTube player WebView JavaScript bridge intact
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.pierfrancescosoffritti.androidyoutubeplayer.** { *; }

# Credential Manager & Google Identity Services reflection hooks
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Suppress benign warnings from optional transitive references in Retrofit/OkHttp/Firebase
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn retrofit2.**

# Strip debug/verbose logs in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
