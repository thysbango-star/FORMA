# Rovian Forma
-keep class com.rovian.forma.** { *; }
-keepclassmembers class com.rovian.forma.** { *** Companion; }
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn kotlinx.serialization.**
