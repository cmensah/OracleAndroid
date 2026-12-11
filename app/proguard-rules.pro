-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.oracle.observatoire.data.model.**$$serializer { *; }
-keepclassmembers class app.oracle.observatoire.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class app.oracle.observatoire.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
