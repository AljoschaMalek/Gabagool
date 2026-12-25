# Keep Kotlinx Serialization generated classes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.gabagool.app.**$$serializer { *; }
-keepclassmembers class com.gabagool.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.gabagool.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
