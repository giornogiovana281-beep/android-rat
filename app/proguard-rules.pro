# Obfuscate everything
-repackagename
-allowaccessmodification

# Keep JNI methods so C++ can find them
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class com.x.rat.Telegram { *; }
-keep class com.x.rat.BotService { *; }
