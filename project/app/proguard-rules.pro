-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# kotlinx.serialization
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-dontwarn kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.deepseek.studyhelper.data.model.** { *; }
-keep class com.deepseek.studyhelper.network.** { *; }

# Custom Views inflated from XML
-keep class com.deepseek.studyhelper.overlay.FocusableOverlayContainer { *; }
-keep class com.deepseek.studyhelper.overlay.MaxHeightScrollView { *; }
-keep class com.deepseek.studyhelper.overlay.RegionCropView { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# CameraX
-keep class androidx.camera.** { *; }

# Tink / Security Crypto
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.crypto.**

# Markwon
-dontwarn io.noties.markwon.**
