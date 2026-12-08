-dontwarn io.github.libxposed.annotation.**
-keep,allowoptimization,allowobfuscation public class * extends io.github.libxposed.api.XposedModule {
    public <init>();
}
-adaptresourcefilecontents META-INF/xposed/java_init.list
-keep class io.tesoro.telemetrydisabler.hook.** { *; }
-keep class io.tesoro.telemetrydisabler.data.** { *; }
