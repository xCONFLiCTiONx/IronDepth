# Keep kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.xfalloutbunker.irondepth.data.**$$serializer { *; }
-keepclassmembers class com.xfalloutbunker.irondepth.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.xfalloutbunker.irondepth.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
