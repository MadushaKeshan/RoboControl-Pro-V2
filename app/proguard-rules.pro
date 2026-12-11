# Preserve source file and line numbers for crash stack traces
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve annotations & generic signatures for Gson / Retrofit reflection
-keepattributes Signature
-keepattributes *Annotation*

# Keep data models used with Gson / Retrofit
-keep class com.darkbrotherz.rcrobocontrolpro.data.model.** { *; }

# Retrofit 2
-keepattributes Exceptions,InnerClasses,Signature
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-dontwarn kotlin.Unit
-dontwarn retrofit2.Platform
-dontwarn retrofit2.Platform$Java8
-dontwarn okhttp3.**
-dontwarn okio.**

# Gson
-keep class com.google.gson.stream.** { *; }
-keepclassmembers class * extends com.google.gson.TypeAdapter {
    <init>(...);
}

# USB Serial for Android
-keep class com.hoho.android.usbserial.** { *; }
-dontwarn com.hoho.android.usbserial.**

# Glide
-keep public class * implements com.bumptech.glide.module.GlideModule
-keep class * extends com.bumptech.glide.module.AppGlideModule {
    <init>(...);
}
-keep public enum com.bumptech.glide.load.ImageHeaderParser$** {
    **[] $VALUES;
    public *;
}
