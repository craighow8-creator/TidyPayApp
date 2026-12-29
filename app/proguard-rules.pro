# TidyPay Release ProGuard / R8 Rules
# Hardened for production R8 code + resource shrinking (isMinifyEnabled = true, isShrinkResources = true).

# Preserve readable crash stack traces in Google Play Console
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room Database entities, DAOs, migrations, and generated database classes
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep class com.example.data.** { *; }

# Android App Widgets, BroadcastReceivers, and WorkManager workers instantiated by reflection
-keep class com.example.widget.** { *; }
-keep class com.example.notifications.** { *; }
-keep class * extends androidx.work.Worker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Google Play Services (opt-in Drive AppData backup & offline Nearby Connections)
-keep class com.google.android.gms.common.** { *; }
-keep class com.google.android.gms.nearby.** { *; }
-keep class com.google.android.gms.auth.** { *; }
-dontwarn com.google.android.gms.**

# OkHttp / Okio optional platform & Conscrypt/BouncyCastle warnings
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# AndroidX Biometric & Google Play In-App Review callbacks
-keep class androidx.biometric.** { *; }
-keep class com.google.android.play.core.review.** { *; }
-dontwarn com.google.android.play.core.**
