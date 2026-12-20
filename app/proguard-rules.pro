# Retrofit, OkHttp and kotlinx.serialization ship their own consumer rules.
-keep class * extends androidx.room.RoomDatabase { *; }
-keepclassmembers class com.rustyneko.app.data.remote.** { *; }
-keepattributes Signature,InnerClasses,EnclosingMethod,*Annotation*
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**