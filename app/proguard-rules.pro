# Preserve kotlinx.serialization metadata
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.personalcontrol.center.**$$serializer { *; }
-keepclassmembers class com.personalcontrol.center.** {
    *** Companion;
}
-keepclasseswithmembers class com.personalcontrol.center.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep class com.personalcontrol.center.core.navigation.AppDestination** { *; }
