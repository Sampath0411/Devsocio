# Keep Firebase / Firestore model classes and generic signatures.
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.devsocio.devsocio.core.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
