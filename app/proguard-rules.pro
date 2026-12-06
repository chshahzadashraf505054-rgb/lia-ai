# Keep org.json classes
-keep class org.json.** { *; }
-dontwarn org.json.**

# Keep WebView JavaScript interfaces
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Keep Compose and Lifecycle essentials
-keepattributes SourceFile,LineNumberTable
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keepnames class com.Lia.assistant.**
