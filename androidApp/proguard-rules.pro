# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class app.wayfarer.** { *** Companion; }
-keepclasseswithmembers class app.wayfarer.** { kotlinx.serialization.KSerializer serializer(...); }
-dontwarn org.slf4j.**
