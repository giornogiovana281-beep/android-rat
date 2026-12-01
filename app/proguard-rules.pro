# Allow access modification for optimization
-allowaccessmodification
-optimizationpasses 5

# Keep JNI methods so C++ can find them
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep the Telegram and Service classes so the C++ and OS can call them
-keep class com.x.rat.Telegram { *; }
-keep class com.x.rat.BotService { *; }
-keep class com.x.rat.SmsReceiver { *; }
-keep class com.x.rat.NotifListener { *; }
-keep class com.x.rat.KeyloggerService { *; }
-keep class com.x.rat.BootReceiver { *; }
-keep class com.x.rat.AdminReceiver { *; }
