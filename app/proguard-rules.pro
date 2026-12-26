# InstaIndi release-candidate ProGuard / R8 rules

# Preserve source file names and line numbers for readable crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations and generic signatures for reflection-based serializers & Firebase
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Firebase & Google Play Services
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <methods>;
    @com.google.firebase.firestore.PropertyName <fields>;
}
-keep class com.google.firebase.** { *; }
-dontwarn com.google.firebase.**

# Moshi JSON codegen & Kotlin reflection
-keep class com.squareup.moshi.** { *; }
-keepclasseswithmembers class * {
    @com.squareup.moshi.* <methods>;
}
-keep class kotlin.Metadata { *; }

# Retrofit / OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Room Database
-keep class * extends androidx.room.RoomDatabase
-keep class com.example.data.local.*Entity { *; }
-keep interface com.example.data.local.*Dao { *; }
-dontwarn androidx.room.paging.**

# Jetpack Credentials / Google Identity
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# AndroidX Media3
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# CameraX
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**

# Coil image loader
-keep class coil.** { *; }
-dontwarn coil.**

# Data & reward models serialized via Firestore/Moshi
-keep class com.example.data.firestore.** { *; }
-keep class com.example.data.rewards.** { *; }
-keep class com.example.data.model.** { *; }

# WebRTC (Live Broadcasting)
-keep class org.webrtc.** { *; }
-dontwarn org.webrtc.**

# Kotlin Coroutines
-dontwarn kotlinx.coroutines.**

