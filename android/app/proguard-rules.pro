# JNA native bridge rules (required by UniFFI Kotlin)
-dontwarn java.awt.**
-dontwarn com.sun.jna.**
-keep class com.sun.jna.** { *; }
-keep class * implements com.sun.jna.** { *; }
-keepattributes *Annotation*,EnclosingMethod,Signature,InnerClasses

# UniFFI generated bindings & exceptions
-keep class uniffi.** { *; }
