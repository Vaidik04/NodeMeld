# SwarmOS ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Kotlinx Serialization
-keepattributes RuntimeVisibleAnnotations
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class org.swarmos.protocol.**$$serializer { *; }
-keep,includedescriptorclasses class org.swarmos.domain.**$$serializer { *; }
-keepclassmembers class org.swarmos.protocol.** { *** Companion; }
-keepclassmembers class org.swarmos.domain.** { *** Companion; }

# Room & Entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Google Play Services Nearby & ML Kit
-dontwarn com.google.android.gms.**
-dontwarn com.google.mlkit.**
-keep class com.google.mlkit.vision.text.** { *; }
