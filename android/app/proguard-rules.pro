# Models are read from JSON by kotlinx.serialization.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.apticks.app.** { *** Companion; }
-keepclasseswithmembers class com.apticks.app.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.apticks.app.**$$serializer { *; }
# AndroidSVG draws the question figures.
-keep class com.caverock.androidsvg.** { *; }
-dontwarn com.caverock.androidsvg.**
