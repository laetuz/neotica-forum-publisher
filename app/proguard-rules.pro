# Keep kotlinx.serialization generated serializers for our DTOs.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class id.neotica.forumpublisher.data.github.** {
    *** Companion;
}
-keepclasseswithmembers class id.neotica.forumpublisher.data.github.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Markwon's image plugin ships optional SVG (androidsvg) and GIF (gif-drawable) decoders.
# We do not bundle those libraries, so silence R8's missing-class checks for them.
-dontwarn com.caverock.androidsvg.SVG
-dontwarn com.caverock.androidsvg.SVGParseException
-dontwarn pl.droidsonroids.gif.GifDrawable
