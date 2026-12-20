# Pixel Island ProGuard / R8 Rules

# Keep manifest entry points
-keep public class com.pixelisland.app.MainActivity { *; }
-keep public class com.pixelisland.app.service.PixelIslandAccessibilityService { *; }
-keep public class com.pixelisland.app.service.IslandNotificationListenerService { *; }

# Keep Parcelable / Notification helpers & lifecycle annotations
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# DataStore Preferences safety
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
}
