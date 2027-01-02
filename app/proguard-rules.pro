# AudioWave ProGuard / R8 rules

# NewPipeExtractor Rhino JS engine
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter
-dontwarn org.mozilla.javascript.tools.**
-dontwarn org.schabi.newpipe.extractor.**

# Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.pafleraf.auraaudiowave.core.**$$serializer { *; }
-keepclassmembers class com.pafleraf.auraaudiowave.core.** {
    *** Companion;
}
-keepclasseswithmembers class com.pafleraf.auraaudiowave.core.** {
    kotlinx.serialization.KSerializer serializer(...);
}
