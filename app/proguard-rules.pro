# Keep Kotlin metadata and Compose / ViewModel classes
-keepattributes *Annotation*
-keep class com.ampbt.control.viewmodel.** { *; }
-keep class com.ampbt.control.model.** { *; }
-dontwarn kotlinx.coroutines.**
