# Proguard rules for PyMentor AI

# Jetpack Compose
-keepclassmembers class * extends androidx.activity.ComponentActivity {
    <init>(...);
}

# Kotlin Serialization
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}

# MobileLLM Native Bridge & JNI Exports
-keep class com.pymentor.ai.runtime.MobileLlmNativeBridge {
    native <methods>;
}
-keep class com.pymentor.ai.runtime.NativeTokenCallback { *; }

# Room SQLite
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
