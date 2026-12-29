# Keep kotlinx.serialization generated serializers for our DTOs.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class id.neotica.forumpublisher.data.github.** {
    *** Companion;
}
-keepclasseswithmembers class id.neotica.forumpublisher.data.github.** {
    kotlinx.serialization.KSerializer serializer(...);
}
