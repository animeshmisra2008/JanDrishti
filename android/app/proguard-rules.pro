# Keep kotlinx.serialization generated serializers for DTOs.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.jandrishti.app.core.network.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.jandrishti.app.core.network.** {
    kotlinx.serialization.KSerializer serializer(...);
}
