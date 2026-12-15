# Keep DeviceAdminReceiver and BroadcastReceivers referenced in AndroidManifest.xml
-keep class com.childguard.dpc.ChildGuardAdminReceiver { *; }
-keep class com.childguard.dpc.RelockReceiver { *; }
