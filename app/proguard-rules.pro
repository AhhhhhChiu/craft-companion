# Keep kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ahhhhhchiu.craftcompanion.data.api.**$$serializer { *; }
-keepclassmembers class com.ahhhhhchiu.craftcompanion.data.api.** {
    *** Companion;
}
