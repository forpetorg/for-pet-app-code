# forpet ProGuard / R8 rules

# Keep data models used with Firestore reflection / serialization
-keep class com.forpet.app.data.model.** { *; }

# Keep Kotlin coroutines & serialization metadata
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}

# Keep osmdroid classes referenced via reflection
-keep class org.osmdroid.** { *; }
-dontwarn org.osmdroid.**

# Keep ZXing QR code generator
-keep class com.google.zxing.** { *; }

# Keep Firebase & Google Play Services / In-App Updates
-keep class com.google.firebase.** { *; }
-keep class com.google.android.play.core.** { *; }
-dontwarn com.google.errorprone.annotations.**
