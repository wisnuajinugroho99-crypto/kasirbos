# Kasir KU Release ProGuard / R8 Rules

# Keep Domain, Data, Sync, and Room Entities
-keep class com.example.data.remote.** { *; }
-keep class com.example.data.local.** { *; }
-keep class com.example.domain.model.** { *; }
-keep class com.example.sync.** { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-keep @androidx.room.Database class * { *; }

# Firebase AI Logic, App Check & reCAPTCHA
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keep class com.google.android.recaptcha.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.recaptcha.**

# Kotlinx Serialization (used internally by Firebase AI Logic SDK)
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.google.firebase.ai.**$$serializer { *; }
-dontwarn kotlinx.serialization.**

# Retrofit & OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn retrofit2.**
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Google Play Services Auth & ML Kit Barcode & CameraX
-keep class com.google.android.gms.auth.** { *; }
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn androidx.camera.**

# ZXing & Coil
-keep class com.google.zxing.** { *; }
-dontwarn coil.**
