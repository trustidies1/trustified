# Android Studio Mobile ProGuard Rules
-keep class com.rvkedition.androidstudiomobile.backend.** { *; }
-keep class com.rvkedition.androidstudiomobile.engine.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-dontwarn okhttp3.**
-dontwarn okio.**
