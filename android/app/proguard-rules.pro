# Keep line numbers and source names for readable crash logs (lastExitProblem in Settings).
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# Native JNI bridges: native C/C++ libraries look up classes, fields and methods by exact name.
-keep class com.k2fsa.sherpa.onnx.** { *; }
-keep class ai.onnxruntime.** { *; }
-keep class com.google.ai.edge.litertlm.** { *; }
-keep class net.zetetic.** { *; }
-keep class net.sqlcipher.** { *; }
-keep class com.google.mlkit.** { *; }

# Keep all classes declaring native methods and their native methods.
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Kotlinx Serialization: keep @Serializable classes, companions and generated serializers.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.acxelin.hisaabsaathi.core.**$$serializer { *; }
-keepclassmembers class com.acxelin.hisaabsaathi.core.** {
    *** Companion;
}
-keepclasseswithmembers class com.acxelin.hisaabsaathi.core.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class * { *; }

# Room database, DAOs, entities and WorkManager workers.
-keep class com.acxelin.hisaabsaathi.data.LedgerDb** { *; }
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Android entry points (also kept by AAPT2, explicit here for separate-process services & receivers).
-keep class com.acxelin.hisaabsaathi.HisaabApp
-keep class com.acxelin.hisaabsaathi.ui.MainActivity
-keep class com.acxelin.hisaabsaathi.speech.VoiceService
-keep class com.acxelin.hisaabsaathi.ai.LlmService
-keep class com.acxelin.hisaabsaathi.work.ReminderReceiver

# Keep enum values()/valueOf() used in serialization and Room converters.
-keepclassmembers enum com.acxelin.hisaabsaathi.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Optional desktop/JVM references inside third-party jars that are never reached on Android.
-dontwarn java.lang.instrument.**
-dontwarn sun.misc.**
-dontwarn javax.naming.**
-dontwarn org.slf4j.**
-dontwarn com.google.errorprone.annotations.**
