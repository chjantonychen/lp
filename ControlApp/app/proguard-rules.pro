# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Keep MQTT classes
-keep class org.eclipse.paho.** { *; }

# Keep model classes
-keep class com.location.control.model.** { *; }

# Gson
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.** { *; }

# 高德地图
-keep class com.amap.api.** { *; }
-keep class com.autonavi.** { *; }
