# Keep TDLib and reflection-driven Telegram bindings available in optimized builds.
-keep class org.drinkless.tdlib.** { *; }
-keep class it.tdlight.** { *; }
-keepclassmembers class * {
    native <methods>;
}
