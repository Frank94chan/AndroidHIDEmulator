# Keep HID data classes, models and constants
-keep class io.github.frank94chan.androidhidemulator.model.** { *; }
-keep class io.github.frank94chan.androidhidemulator.hid.** { *; }
-keep class io.github.frank94chan.androidhidemulator.transport.** { *; }
-keep class io.github.frank94chan.androidhidemulator.service.** { *; }

# Keep Bluetooth callbacks and framework listeners
-keepclassmembers class * extends android.bluetooth.BluetoothHidDevice$Callback { *; }
-keepclassmembers class * implements android.bluetooth.BluetoothProfile$ServiceListener { *; }

# Compose runtime rules
-keepclassmembers class * {
    @androidx.compose.runtime.Composable *;
}


