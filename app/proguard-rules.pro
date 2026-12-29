# Keep domain models for Gson serialization in release builds
-keep class com.ploza.app.domain.** { *; }
-keepattributes Signature, InnerClasses, EnclosingMethod
