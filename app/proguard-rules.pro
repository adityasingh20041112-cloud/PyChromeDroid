# ProGuard rules for PyChromeDroid
-keep class com.app.pychromedroid.** { *; }
-keep class fi.iki.elonen.** { *; }
-keep class org.apache.commons.compress.** { *; }
-keep class kotlinx.coroutines.** { *; }
-keep class androidx.compose.** { *; }

# Keep enums
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
