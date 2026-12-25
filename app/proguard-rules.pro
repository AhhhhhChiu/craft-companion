# Keep kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.ahhhhhchiu.craftcompanion.**$$serializer { *; }
-keepclassmembers class com.ahhhhhchiu.craftcompanion.** {
    *** Companion;
}
-keep @kotlinx.serialization.Serializable class com.ahhhhhchiu.craftcompanion.** { *; }

# Keep AppWidget provider entry point
-keep class com.ahhhhhchiu.craftcompanion.ui.widget.QuickCaptureWidgetProvider { *; }
