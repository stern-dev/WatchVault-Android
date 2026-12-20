# Project-specific R8 / ProGuard keep rules for WatchVault

# Glance widget action callbacks (instantiated by reflection)
-keep class * implements androidx.glance.appwidget.action.ActionCallback {
    public <init>();
}

# WorkManager Workers instantiated via reflection
-keep class com.example.notifications.*Worker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Firestore @Keep & @IgnoreExtraProperties models
-keep @androidx.annotation.Keep class com.example.model.** { *; }
-keepclassmembers class com.example.model.** {
    public <init>(...);
    <fields>;
}

# Moshi @JsonClass DTOs and Retrofit service interface
-keep @com.squareup.moshi.JsonClass class com.example.data.tmdb.** { *; }
-keep interface com.example.data.tmdb.TmdbApi { *; }
-keepclassmembers interface com.example.data.tmdb.TmdbApi { *; }

# Strip debug/verbose logs in release builds
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
}
