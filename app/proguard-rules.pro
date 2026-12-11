# Keep Firestore model classes and @PropertyName annotations for R8/ProGuard
-keepattributes *Annotation*
-keep class com.example.ictopms.data.model.** { *; }
-keepclassmembers class com.example.ictopms.data.model.** { *; }
