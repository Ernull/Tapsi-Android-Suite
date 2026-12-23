# Keep WebView and JSON classes intact
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
