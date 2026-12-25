# 保护 libxposed 接口
-dontwarn io.github.libxposed.annotation.**
-adaptresourcefilecontents META-INF/xposed/java_init.list
-keep,allowoptimization,allowobfuscation public class * extends io.github.libxposed.api.XposedModule {
    public <init>();
}

# --- Shizuku User Service ---
-keep,allowoptimization class com.lidesheng.hyperlyric.service.utils.shizuku.PrivilegedServiceImpl {
    public <init>();
}

# --- SuperLyric API ---
-keepattributes RuntimeVisibleAnnotations,AnnotationDefault
-keep class com.hchen.superlyricapi.** { *; }
-keep interface com.hchen.superlyricapi.** { *; }
-dontwarn android.os.ServiceManager

# --- Lyricon API (Central / Subscriber / Contract) ---
-keep interface io.github.proify.lyricon.** extends android.os.IInterface { *; }
-keep class * implements android.os.IInterface { *; }
-keep class io.github.proify.lyricon.**.ProviderInfo { *; }
-keep class io.github.proify.lyricon.**.SubscriberInfo { *; }
-keep class io.github.proify.lyricon.lyric.model.** { *; }

# --- AppFunctions ---
-keep @androidx.appfunctions.AppFunctionSerializable class com.lidesheng.hyperlyric.appfunction.** { *; }
-keep class com.lidesheng.hyperlyric.appfunction.HyperLyricAppFunctionServiceImpl {
    public <init>();
}
