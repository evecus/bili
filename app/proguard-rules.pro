# ===== kotlinx.serialization =====
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.bili.**$$serializer { *; }
-keepclassmembers class com.bili.** {
    *** Companion;
}
-keepclasseswithmembers class com.bili.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ===== protobuf-javalite =====
-keep class com.google.protobuf.** { *; }
-keep class * extends com.google.protobuf.GeneratedMessageLite { *; }
-dontwarn com.google.protobuf.**
-dontwarn java.nio.file.Files
-dontwarn java.nio.file.Path
-dontwarn java.nio.file.OpenOption

# ===== OkHttp =====
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# ===== Coroutines =====
-dontwarn kotlinx.coroutines.debug.**

# ===== 保留崩溃堆栈可读性（行号/源文件）=====
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ===== DanmakuFlameMaster =====
-keep class master.flame.danmaku.** { *; }
-keep class tv.cjump.jni.** { *; }
-dontwarn tv.cjump.jni.**
