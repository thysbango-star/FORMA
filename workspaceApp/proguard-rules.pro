# The page calls this bridge by name to save files it made (exports from the editors).
-keepclassmembers class com.rovian.workspace.SaveBridge { @android.webkit.JavascriptInterface <methods>; }
